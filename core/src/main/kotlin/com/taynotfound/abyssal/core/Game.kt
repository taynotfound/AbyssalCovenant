package com.taynotfound.abyssal.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Die komplette Simulation. Kennt keine Grafik: Die Darstellung schickt Befehle
 * (dig, paintRoom, castSpell, ...) und liest den Zustand.
 */
class Game(seed: Long = System.nanoTime()) {
    companion object {
        const val W = 24
        const val H = 24
        const val GATE_X = 12
        const val HEART_X = 12
        const val HEART_Y = 21
        const val STEP = 0.1f
    }

    var rng = Random(seed)

    // ---------- Raster ----------
    val tiles = Array(W * H) { Tile.ROCK }
    val room = IntArray(W * H) { -1 }
    val building = IntArray(W * H) { -1 }
    val trap = IntArray(W * H) { -1 }
    val trapUses = IntArray(W * H)
    val digMark = BooleanArray(W * H)

    // ---------- Ressourcen ----------
    var gold = 150f
    var basalt = 80f
    var food = 60f
    var essence = 30f
    var relics = 0
    var research = 0f
    val techs = mutableSetOf<Tech>()

    // ---------- Kult ----------
    var devotion = 60f
    var fear = 30f
    var followers = 20
    var ration = Ration.NORMAL
    var tithe = Tithe.NORMAL
    var unrestTimer = 0f
    var followerTimer = 0f
    var relicBinding = 0

    // ---------- Einheiten ----------
    val imps = mutableListOf<Imp>()
    val creatures = mutableListOf<Creature>()
    val heroes = mutableListOf<Hero>()
    val effects = mutableListOf<Effect>()
    val expeditions = mutableListOf<Expedition>()
    val lastRaidMs = LongArray(ExpeditionTarget.entries.size)
    var nextCreatureId = 1
    var broodBody = Body.ROTZAHN
    var hatchTimer = 0f
    var encourageTimer = 0f
    var encourageCooldown = 0f

    // ---------- Zeit und Wellen ----------
    var day = 1
    var dayTime = 0f
    var waveIndex = 0              // Anzahl abgeschlossener Wellen
    var waveActive = false
    var waveQueue = mutableListOf<HeroType>()
    var spawnTimer = 0f
    var waveDoneToday = false
    var waveDelay = 0f
    var tradeUsedToday = false
    var heartHp = Balance.HEART_HP
    var gameOver = false
    var victory = false
    var testExpeditions = false
    var totalTime = 0f
    var lastNowMs = 0L

    val cards = ArrayDeque<Card>()
    val log = ArrayDeque<String>()

    private var accumulator = 0f
    private var secondTimer = 0f
    private var heroField = IntArray(W * H)
    private var fieldTimer = 0f

    init { newMap() }

    // =====================================================================
    // Aufbau
    // =====================================================================

    fun idx(x: Int, y: Int) = y * W + x
    fun inside(x: Int, y: Int) = x in 0 until W && y in 0 until H

    private fun newMap() {
        for (y in 0 until H) for (x in 0 until W) {
            tiles[idx(x, y)] = if (x == 0 || y == 0 || x == W - 1 || y == H - 1) Tile.HARD else Tile.ROCK
        }
        tiles[idx(GATE_X, 0)] = Tile.GATE
        // Der Riss: ein gewundener Gang vom Tor zum Herzstein
        fun carve(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in min(y0, y1)..max(y0, y1)) for (x in min(x0, x1)..max(x0, x1)) tiles[idx(x, y)] = Tile.FLOOR
        }
        carve(12, 1, 12, 6)
        carve(12, 6, 17, 6)
        carve(17, 6, 17, 13)
        carve(17, 13, 9, 13)
        carve(9, 13, 9, 17)
        carve(9, 17, 12, 17)
        carve(12, 17, 12, 19)
        carve(9, 19, 15, 23 - 1)
        for (y in HEART_Y - 1..HEART_Y + 1) for (x in HEART_X - 1..HEART_X + 1) tiles[idx(x, y)] = Tile.HEART
        repeat(4) { imps += Imp(HEART_X + 0.5f + (it - 1.5f), HEART_Y - 1.5f) }
        repeat(2) { spawnCreature(Body.ROTZAHN) }
    }

    fun spawnCreature(body: Body): Creature {
        val c = Creature(nextCreatureId++, body)
        c.x = HEART_X + 0.5f + rng.nextFloat() * 4f - 2f
        c.y = HEART_Y - 1.5f
        creatures += c
        return c
    }

    // =====================================================================
    // Abgeleitete Werte
    // =====================================================================

    fun walkable(i: Int): Boolean = tiles[i] == Tile.FLOOR || tiles[i] == Tile.GATE
    fun walkable(x: Int, y: Int) = inside(x, y) && walkable(idx(x, y))

    fun roomTiles(type: RoomType): Int = room.count { it == type.ordinal }
    fun roomWorks(type: RoomType) = roomTiles(type) >= MIN_ROOM_TILES
    fun buildingCount(type: BuildingType) = building.count { it == type.ordinal }
    fun has(t: Tech) = t in techs

    val settlementLevel: Int get() = when {
        has(Tech.WURZELBUND) -> 3
        has(Tech.STOLLENBAU) -> 2
        else -> 1
    }
    val settlementName: String get() = listOf("Lager", "Halle", "Zitadelle")[settlementLevel - 1]

    val storage: Float get() = Balance.BASE_STORAGE + Balance.STORAGE_PER_TREASURY_TILE * roomTiles(RoomType.SCHATZ)
    val essenceCap: Float get() = 200f + 5f * roomTiles(RoomType.TEMPEL)
    val followerCap: Int get() = 15 + roomTiles(RoomType.TEMPEL) + 3 * building.count { it >= 0 }
    val maxAspects: Int get() = if (has(Tech.DRITTE_BINDUNG)) 3 else 2
    val binding: Int get() = 2 + (if (has(Tech.ZWEITE_BINDUNG)) 2 else 0) + (if (has(Tech.DRITTE_BINDUNG)) 2 else 0) +
        roomTiles(RoomType.TEMPEL) / 18 + relicBinding

    val mood: Float get() {
        val m = 0.6f * devotion + 0.4f * fear - max(0f, fear - devotion - 30f) * 0.5f
        return m.coerceIn(0f, 100f)
    }
    val workMultiplier: Float get() = 0.4f + mood / 100f
    val fanatic: Boolean get() = mood > 70f
    val moodLabel: String get() = when {
        mood < 30f -> "Unruhe"
        mood > 70f -> "Fanatisch"
        else -> "Ruhig"
    }

    val phaseName: String get() {
        if (waveActive) return "Abend – Angriff!"
        val p = dayTime / Balance.DAY_SECONDS
        return when {
            p < 0.25f -> "Morgen"
            p < Balance.WAVE_AT -> "Mittag"
            p < 0.85f -> "Abend"
            else -> "Nacht"
        }
    }
    val secondsToWave: Float get() =
        if (waveDoneToday || waveIndex >= Waves.list.size) -1f
        else max(0f, Balance.DAY_SECONDS * Balance.WAVE_AT + waveDelay - dayTime)

    // Produktionsraten pro Sekunde (auch für die Offline-Berechnung)
    fun foodRate() = roomTiles(RoomType.FARM) * 0.05f * workMultiplier
    fun essenceRate() = roomTiles(RoomType.TEMPEL) * 0.012f * (if (has(Tech.KERZENWACHS)) 1.5f else 1f) * workMultiplier
    fun goldRate() = followers * tithe.goldPerFollower * workMultiplier *
        (if (has(Tech.GESANGSKUNST)) 1.1f else 1f) * (if (fanatic) 1.2f else 1f)
    fun researchRate() = imps.size * 0.04f + roomTiles(RoomType.TEMPEL) * 0.02f
    fun foodUse() = followers * ration.foodPerFollower +
        creatures.filter { it.state != CreatureState.EXPEDITION }.sumOf { it.upkeepFood.toDouble() }.toFloat() +
        buildingCount(BuildingType.SCHENKE) * 0.05f

    fun log(msg: String) {
        log.addFirst(msg)
        while (log.size > 6) log.removeLast()
    }

    // =====================================================================
    // Befehle der Darstellung
    // =====================================================================

    fun setDigMark(x: Int, y: Int, mark: Boolean) {
        if (!inside(x, y)) return
        val i = idx(x, y)
        if (tiles[i] == Tile.ROCK) digMark[i] = mark
    }

    /** Belegt ein Feld mit einer Raumart (null = Raum entfernen). Liefert eine Fehlermeldung oder null. */
    fun paintRoom(x: Int, y: Int, type: RoomType?): String? {
        if (!inside(x, y)) return null
        val i = idx(x, y)
        if (tiles[i] != Tile.FLOOR) return "Nur auf freigelegtem Boden."
        if (type == null) {
            room[i] = -1; return null
        }
        if (room[i] == type.ordinal) return null
        if (type.needsHall && settlementLevel < 2) return "${type.label} braucht Siedlungsstufe Halle (Stollenbau)."
        if (building[i] >= 0 || trap[i] >= 0) return "Hier steht schon etwas."
        if (basalt < type.basaltPerTile || gold < type.goldPerTile) return "Nicht genug Basalt oder Gold."
        basalt -= type.basaltPerTile
        gold -= type.goldPerTile
        room[i] = type.ordinal
        return null
    }

    fun placeBuilding(x: Int, y: Int, type: BuildingType): String? {
        if (!inside(x, y)) return null
        val i = idx(x, y)
        if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) return "Braucht ein freies Gangfeld."
        type.requires?.let { if (!has(it)) return "Braucht Forschung: ${it.label}." }
        if (basalt < type.basalt || gold < type.gold) return "Nicht genug Basalt oder Gold."
        basalt -= type.basalt; gold -= type.gold
        building[i] = type.ordinal
        log("${type.label} errichtet.")
        return null
    }

    fun placeTrap(x: Int, y: Int, type: TrapType): String? {
        if (!inside(x, y)) return null
        val i = idx(x, y)
        if (!has(type.requires)) return "Braucht Forschung: ${type.requires.label}."
        if (!roomWorks(RoomType.WERKSTATT)) return "Braucht eine Werkstatt (mind. $MIN_ROOM_TILES Felder)."
        if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) return "Braucht ein freies Gangfeld."
        if (basalt < type.basalt) return "Nicht genug Basalt."
        basalt -= type.basalt
        trap[i] = type.ordinal
        trapUses[i] = type.uses
        return null
    }

    fun demolish(x: Int, y: Int) {
        if (!inside(x, y)) return
        val i = idx(x, y)
        building[i] = -1; trap[i] = -1; room[i] = -1
    }

    fun castSpell(x: Float, y: Float, spell: Spell): String? {
        spell.requires?.let { if (!has(it)) return "Braucht Forschung: ${it.label}." }
        if (essence < spell.essence) return "Nicht genug Essenz."
        essence -= spell.essence
        val color = when (spell) {
            Spell.FUNKENSTURM -> 0xFFFF7A20.toInt()
            Spell.SCHATTENSCHLEIER -> 0xFF7A40C0.toInt()
            Spell.WURZELSEGEN -> 0xFF60D060.toInt()
        }
        effects += Effect(EffectKind.SPELL, x, y, x, y, color, 0.8f, spell.radius)
        when (spell) {
            Spell.FUNKENSTURM -> heroes.filter { dist(it.x, it.y, x, y) <= spell.radius }
                .forEach { damageHero(it, 35f, DamageType.FEUER, null) }
            Spell.SCHATTENSCHLEIER -> heroes.filter { dist(it.x, it.y, x, y) <= spell.radius }.forEach { it.blind = 4f }
            Spell.WURZELSEGEN -> creatures.filter { it.state == CreatureState.AKTIV && dist(it.x, it.y, x, y) <= spell.radius }
                .forEach { it.hp = min(it.maxHp, it.hp + 40f) }
        }
        return null
    }

    fun summonImp(): String? {
        if (imps.size >= Balance.MAX_IMPS) return "Mehr Wichtel passen nicht in den Berg."
        if (gold < Balance.IMP_COST_GOLD) return "Ein Wichtel kostet ${Balance.IMP_COST_GOLD.toInt()} Gold."
        gold -= Balance.IMP_COST_GOLD
        imps += Imp(HEART_X + 0.5f, HEART_Y - 1.5f)
        log("Ein Grubenwichtel schließt sich an.")
        return null
    }

    fun encourage(): String? {
        if (encourageCooldown > 0) return "Die Wichtel brauchen eine Pause (${encourageCooldown.toInt()} s)."
        encourageTimer = 30f; encourageCooldown = 90f
        devotion = (devotion - 5f).coerceAtLeast(0f)
        log("„Tiefer!“ – „Und weiter!“ Die Wichtel arbeiten schneller.")
        return null
    }

    fun canResearch(t: Tech) = t !in techs && (t.requires == null || has(t.requires))
    fun researchCost(t: Tech): Int =
        if (t == Tech.STOLLENBAU && roomTiles(RoomType.FARM) >= 27) t.cost / 2 else t.cost

    fun learn(t: Tech): String? {
        if (!canResearch(t)) return "Voraussetzung fehlt."
        val cost = researchCost(t)
        if (research < cost) return "Zu wenig Forschungspunkte."
        research -= cost
        techs += t
        log("Erforscht: ${t.label}")
        if (t == Tech.STOLLENBAU) cards.addLast(Card("Siedlungsstufe Halle", "Der Bund wächst. Tempel und Fusionsaltar können jetzt gebaut werden."))
        return null
    }

    fun fusionPreview(c: Creature, add: List<Aspect>): Pair<Int, Float> {
        val inst = c.instability + add.sumOf { it.instability }
        val over = inst - binding
        val chance = if (over > 0) min(0.9f, 0.3f * over) else 0f
        return inst to chance
    }

    fun startFusion(c: Creature, add: List<Aspect>): String? {
        if (add.isEmpty()) return "Kein Aspekt gewählt."
        if (!roomWorks(RoomType.ALTAR)) return "Braucht einen Fusionsaltar (mind. $MIN_ROOM_TILES Felder)."
        if (!c.available) return "Die Kreatur ist nicht verfügbar."
        if (waveActive) return "Nicht während eines Angriffs."
        if (c.aspects.size + add.size > maxAspects) return "Höchstens $maxAspects Aspekte."
        val slots = (c.aspects + add).map { it.slot }
        if (slots.size != slots.toSet().size) return "Nur ein Aspekt pro Slot."
        add.forEach { if (!has(it.requires)) return "${it.label} braucht ${it.requires.label}." }
        if (c.aspects.size + add.size >= 3 && devotion < 50f) return "Eine so mächtige Kreatur verlangt mindestens 50 Hingabe."
        val cost = Balance.ESSENCE_PER_ASPECT * add.size
        if (essence < cost) return "Braucht ${cost.toInt()} Essenz."
        essence -= cost
        val speedUp = (roomTiles(RoomType.ALTAR) / MIN_ROOM_TILES.toFloat()).coerceIn(1f, 2f)
        c.state = CreatureState.FUSION
        c.timer = Balance.FUSION_SECONDS_PER_ASPECT * add.size / speedUp
        c.pendingAspects = add
        log("Fusion begonnen: ${c.body.label}")
        return null
    }

    fun startExpedition(target: ExpeditionTarget, stance: Stance, team: List<Creature>, nowMs: Long): String? {
        if (team.isEmpty() || team.size > 3) return "Eine Zelle besteht aus 1 bis 3 Kreaturen."
        if (team.any { !it.available }) return "Nicht alle Kreaturen sind verfügbar."
        if (expeditions.any { it.target == target }) return "Dort ist schon eine Zelle unterwegs."
        val hours = target.hours * 3600L * 1000L
        val duration = if (testExpeditions) hours / 120 else hours
        expeditions += Expedition(target, stance, team.map { it.id }, nowMs, duration, rng.nextLong())
        team.forEach { it.state = CreatureState.EXPEDITION }
        log("Eine Zelle bricht nach ${target.label} auf.")
        return null
    }

    fun tradeBasalt(): String? {
        if (waveIndex < 3) return "Die Eisenzunft handelt erst ab Welle 3."
        if (basalt < 100f) return "Braucht 100 Basalt."
        basalt -= 100f; gold = min(storage, gold + 60f)
        log("Die Eisenzunft kauft 100 Basalt für 60 Gold.")
        return null
    }

    fun tradeDelay(): String? {
        if (waveIndex < 3) return "Die Eisenzunft handelt erst ab Welle 3."
        if (tradeUsedToday || waveDoneToday) return "Heute nicht mehr möglich."
        if (gold < 150f) return "Braucht 150 Gold."
        gold -= 150f; waveDelay += 60f; tradeUsedToday = true
        log("Die Zwerge halten die Lichtwacht eine Minute auf.")
        return null
    }

    fun consecrateRelic(): String? {
        if (relics <= 0) return "Keine Relikte."
        if (relicBinding >= 3) return "Mehr Bindung können Relikte nicht geben."
        relics--; relicBinding++
        log("Ein Relikt wird geweiht: Bindung +1.")
        return null
    }

    // =====================================================================
    // Simulation
    // =====================================================================

    /** Treibt die Simulation um [dt] Sekunden voran. [nowMs] ist die Systemzeit für Expeditionen. */
    fun update(dt: Float, nowMs: Long) {
        lastNowMs = nowMs
        if (gameOver || victory) return
        accumulator += min(dt, 1f)
        while (accumulator >= STEP) {
            accumulator -= STEP
            step(STEP, nowMs)
            if (gameOver || victory) break
        }
        effects.forEach { it.ttl -= dt }
        effects.removeAll { it.ttl <= 0f }
    }

    private fun step(dt: Float, nowMs: Long) {
        totalTime += dt
        secondTimer += dt
        if (secondTimer >= 1f) {
            secondTimer -= 1f
            economySecond(nowMs)
        }
        if (encourageTimer > 0) encourageTimer -= dt
        if (encourageCooldown > 0) encourageCooldown -= dt
        updateDay(dt)
        imps.forEach { updateImp(it, dt) }
        updateCreatures(dt)
        updateHeroes(dt)
        updateTowers(dt)
    }

    private fun clampResources() {
        gold = gold.coerceIn(0f, storage)
        basalt = basalt.coerceIn(0f, storage)
        food = food.coerceIn(0f, storage)
        essence = essence.coerceIn(0f, essenceCap)
        devotion = devotion.coerceIn(0f, 100f)
        fear = fear.coerceIn(0f, 100f)
    }

    private fun economySecond(nowMs: Long) {
        food += foodRate() - foodUse()
        essence += essenceRate()
        gold += goldRate()
        research += researchRate()

        var dDev = ration.devotion + tithe.devotion + roomTiles(RoomType.TEMPEL) * 0.003f - 0.02f
        var dFear = -0.025f
        val fearMult = if (has(Tech.MAHNMALE)) 1.5f else 1f
        for (b in BuildingType.entries) {
            val n = buildingCount(b)
            dDev += n * b.devotion
            dFear += n * b.fear * fearMult
        }
        if (food <= 0f) dDev -= 0.3f
        devotion += dDev
        fear += dFear

        // Unruhe (Stimmung lange unter 30): Diebstahl und Abwanderung
        if (mood < 30f) {
            unrestTimer += 1f
            if (unrestTimer >= 20f) {
                unrestTimer = 0f
                if (rng.nextBoolean()) { gold *= 0.95f; log("Unruhe: Anhänger stehlen Gold.") }
                else { food *= 0.9f; log("Unruhe: Anhänger plündern die Vorräte.") }
                if (followers > 5) { followers--; log("Ein Anhänger verlässt den Bund.") }
            }
        } else unrestTimer = 0f

        followerTimer += 1f
        if (followerTimer >= 40f) {
            followerTimer = 0f
            if (mood >= 50f && followers < followerCap) { followers++; log("Ein neuer Anwärter kommt in den Berg.") }
        }

        // Brutkammer
        val brut = roomTiles(RoomType.BRUT)
        val creatureCap = 2 + brut / 3
        if (brut >= MIN_ROOM_TILES && creatures.size < creatureCap) {
            hatchTimer += 1f
            if (hatchTimer >= Balance.HATCH_SECONDS && food >= Balance.HATCH_FOOD) {
                hatchTimer = 0f
                food -= Balance.HATCH_FOOD
                val c = spawnCreature(broodBody)
                val br = room.indexOfFirst { it == RoomType.BRUT.ordinal }
                if (br >= 0) { c.x = br % W + 0.5f; c.y = br / W + 0.5f }
                log("Ein ${broodBody.label} ist geschlüpft.")
            }
        }

        // Verletzungen aus Expeditionen und Expeditionsende
        creatures.filter { it.state == CreatureState.VERWUNDET && it.injuredUntilMs > 0 && nowMs >= it.injuredUntilMs }.forEach {
            it.injuredUntilMs = 0; it.state = CreatureState.AKTIV; it.hp = it.maxHp
            it.x = HEART_X + 0.5f; it.y = HEART_Y - 1.5f
        }
        resolveExpeditions(nowMs)
        clampResources()
    }

    private fun updateDay(dt: Float) {
        if (waveActive) {
            spawnTimer -= dt
            if (waveQueue.isNotEmpty() && spawnTimer <= 0f) {
                spawnTimer = 1.6f
                val h = Hero(waveQueue.removeAt(0), GATE_X + 0.5f, 0.5f)
                heroes += h
            }
            if (waveQueue.isEmpty() && heroes.isEmpty()) finishWave()
            return
        }
        dayTime += dt
        if (!waveDoneToday && waveIndex < Waves.list.size && dayTime >= Balance.DAY_SECONDS * Balance.WAVE_AT + waveDelay) {
            startWave()
        }
        if (dayTime >= Balance.DAY_SECONDS) newDay()
    }

    fun startWave() {
        if (waveActive || waveIndex >= Waves.list.size) return
        waveActive = true
        waveQueue = Waves.list[waveIndex].toMutableList()
        spawnTimer = 0f
        log("Welle ${waveIndex + 1}: Die Lichtwacht steht am Tor!")
    }

    private fun finishWave() {
        waveActive = false
        waveDoneToday = true
        val loot = 40f + 30f * waveIndex
        gold += loot
        essence += 10f
        fear += 5f
        devotion += 4f
        val (title, text) = Lore.afterWave[waveIndex]
        waveIndex++
        cards.addLast(Card("Welle $waveIndex abgewehrt", "Beute: ${loot.toInt()} Gold, 10 Essenz.\n\n$title\n$text"))
        heartHp = min(Balance.HEART_HP, heartHp + 150f)
        if (waveIndex >= Waves.list.size) victory = true
        clampResources()
    }

    private fun newDay() {
        day++
        dayTime = 0f
        waveDoneToday = false
        tradeUsedToday = false
        waveDelay = 0f
        heartHp = Balance.HEART_HP
        val omen = Omens.list[rng.nextInt(Omens.list.size)]
        omen.apply(this)
        var text = omen.text
        if (fanatic && rng.nextFloat() < 0.35f) {
            essence = max(0f, essence - 15f); fear += 5f
            text += "\n\nWahnsinn: Ein Fanatiker hat in der Nacht 15 Essenz „dem Schläfer zurückgegeben“."
        }
        cards.addLast(Card("Tag $day – Omen: ${omen.title}", text))
        clampResources()
    }

    // ---------- Offline ----------

    /** Rechnet die Zeit seit dem letzten Speichern an (50 %, höchstens 8 Stunden, gedeckelt durch das Lager). */
    fun applyOffline(lastSaveMs: Long, nowMs: Long): Card? {
        val elapsedMs = (nowMs - lastSaveMs).coerceIn(0L, Balance.OFFLINE_MAX_MS)
        lastNowMs = nowMs
        val s = elapsedMs / 1000f
        if (s < 60f) return null
        val f = foodRate() * Balance.OFFLINE_RATE * s
        val e = essenceRate() * Balance.OFFLINE_RATE * s
        val g = goldRate() * Balance.OFFLINE_RATE * s
        val gold0 = gold; val food0 = food; val ess0 = essence
        food += f; essence += e; gold += g
        clampResources()
        val mins = (s / 60f).toInt()
        val card = Card(
            "Während du weg warst ($mins min)",
            "Die Pilzfarm, der Tempel und der Zehnt liefen gedrosselt weiter.\n\n" +
                "+${(gold - gold0).toInt()} Gold\n+${(food - food0).toInt()} Nahrung\n+${(essence - ess0).toInt()} Essenz",
        )
        resolveExpeditions(nowMs)
        return card
    }

    private fun resolveExpeditions(nowMs: Long) {
        val done = expeditions.filter { nowMs >= it.endMs }
        for (ex in done) {
            expeditions.remove(ex)
            val r = Random(ex.seed)
            val team = creatures.filter { it.id in ex.creatureIds }
            val power = team.sumOf { it.power }
            val chance = (ex.target.baseChance + ex.stance.chance + 0.03f * power).coerceIn(0.05f, 0.95f)
            val success = r.nextFloat() < chance
            val last = lastRaidMs[ex.target.ordinal]
            val refill = if (last == 0L) 1f else ((ex.startMs - last).toFloat() / Balance.REFILL_MS).coerceIn(0.1f, 1f)
            lastRaidMs[ex.target.ordinal] = ex.startMs
            val m = ex.stance.loot * refill * (if (success) 1f else 1f / 3f)
            val g = ex.target.gold * m; val b = ex.target.basalt * m; val fd = ex.target.food * m; val es = ex.target.essence * m
            var rel = if (success) ex.target.relics else 0
            if (success && ex.target == ExpeditionTarget.EISENMUND && r.nextFloat() < 0.3f) rel++
            gold += g; basalt += b; food += fd; essence += es; relics += rel
            val hurtMinutes = when {
                !success -> if (ex.stance == Stance.PLUENDERND) 60 + r.nextInt(61) else 30 + r.nextInt(31)
                ex.stance == Stance.PLUENDERND && r.nextFloat() < 0.3f -> 30
                else -> 0
            }
            val scale = if (testExpeditions) 120 else 1
            team.forEach {
                it.x = GATE_X + 0.5f; it.y = 1.5f
                if (hurtMinutes > 0) {
                    it.state = CreatureState.VERWUNDET
                    it.injuredUntilMs = nowMs + hurtMinutes * 60_000L / scale
                } else {
                    it.state = CreatureState.AKTIV; it.hp = it.maxHp
                }
            }
            val lootText = listOf(
                g.toInt() to "Gold", b.toInt() to "Basalt", fd.toInt() to "Nahrung", es.toInt() to "Essenz", rel to "Relikt(e)",
            ).filter { it.first > 0 }.joinToString("\n") { "+${it.first} ${it.second}" }
            cards.addLast(
                Card(
                    "Zelle zurück: ${ex.target.label}",
                    (if (success) "Erfolg!" else "Fehlschlag. Nur ein Drittel der Beute.") +
                        (if (refill < 1f) " (Beute erst zu ${(refill * 100).toInt()} % nachgewachsen)" else "") +
                        "\n\n$lootText" + (if (hurtMinutes > 0) "\n\nDie Zelle ist $hurtMinutes min verletzt." else ""),
                ),
            )
        }
        if (done.isNotEmpty()) clampResources()
    }

    // ---------- Wichtel ----------

    private fun digTarget(i: Int) = tiles[i] == Tile.ROCK && digMark[i]

    private fun updateImp(imp: Imp, dt: Float) {
        val speedMul = if (encourageTimer > 0) 1.5f else 1f
        val tx = imp.x.toInt(); val ty = imp.y.toInt()
        // Aufgabe abgebrochen?
        if (imp.task >= 0) {
            val valid = if (imp.taskIsRepair) trap[imp.task] >= 0 && trapUses[imp.task] <= 0 else digTarget(imp.task)
            if (!valid) { imp.task = -1; imp.path = emptyList(); imp.work = 0f }
        }
        if (imp.task < 0) {
            imp.idleTimer -= dt
            if (imp.idleTimer > 0f && imp.path.isEmpty()) return
            imp.idleTimer = 1f
            findImpTask(imp, tx, ty)
            if (imp.task < 0 && imp.path.isEmpty()) {
                // ein wenig umherwuseln
                val nx = tx + rng.nextInt(3) - 1; val ny = ty + rng.nextInt(3) - 1
                if (walkable(nx, ny)) imp.path = listOf(idx(nx, ny))
            }
        }
        if (imp.path.isNotEmpty()) {
            if (moveAlong(imp.path.first(), Balance.IMP_SPEED * speedMul, dt, imp.x, imp.y) { x, y -> imp.x = x; imp.y = y }) {
                imp.path = imp.path.drop(1)
            }
            return
        }
        if (imp.task >= 0) {
            val dx = abs(imp.task % W - tx); val dy = abs(imp.task / W - ty)
            if (dx + dy > 1) { imp.task = -1; return }
            imp.work += dt * speedMul
            if (imp.taskIsRepair) {
                if (imp.work >= 3f) {
                    if (basalt >= 10f && roomWorks(RoomType.WERKSTATT)) {
                        basalt -= 10f
                        trapUses[imp.task] = TrapType.entries[trap[imp.task]].uses
                    }
                    imp.task = -1; imp.work = 0f
                }
            } else {
                val need = Balance.DIG_SECONDS * (if (has(Tech.SPITZHACKE)) 0.75f else 1f)
                if (imp.work >= need) {
                    val t = imp.task
                    tiles[t] = Tile.FLOOR
                    digMark[t] = false
                    basalt += Balance.BASALT_PER_DIG * (if (has(Tech.TIEFENADER)) 1.25f else 1f)
                    effects += Effect(EffectKind.DIG, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFB090D0.toInt(), 0.4f, 0.6f)
                    if (rng.nextFloat() < 0.06f) {
                        essence += 5f
                        effects += Effect(EffectKind.TEXT, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFE070FF.toInt(), 1.2f, 0f, "+5 Essenz")
                    }
                    clampResources()
                    imp.task = -1; imp.work = 0f
                }
            }
        }
    }

    private fun findImpTask(imp: Imp, sx: Int, sy: Int) {
        val claimed = imps.filter { it !== imp && it.task >= 0 }.map { it.task }.toSet()
        val start = idx(sx.coerceIn(0, W - 1), sy.coerceIn(0, H - 1))
        val prev = IntArray(W * H) { -2 }
        val queue = ArrayDeque<Int>()
        prev[start] = -1
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val cx = cur % W; val cy = cur / W
            // Falle reparieren?
            if (trap[cur] >= 0 && trapUses[cur] <= 0 && cur !in claimed && roomWorks(RoomType.WERKSTATT) && basalt >= 10f) {
                // Wichtel arbeitet vom Nachbarfeld aus, also Pfad bis zum Vorgänger
                imp.task = cur; imp.taskIsRepair = true; imp.work = 0f
                imp.path = buildPath(prev, prev[cur].takeIf { it >= 0 } ?: cur)
                return
            }
            for ((nx, ny) in neighbors(cx, cy)) {
                val n = idx(nx, ny)
                if (digTarget(n) && n !in claimed) {
                    imp.task = n; imp.taskIsRepair = false; imp.work = 0f
                    imp.path = buildPath(prev, cur)
                    return
                }
            }
            for ((nx, ny) in neighbors(cx, cy)) {
                val n = idx(nx, ny)
                if (prev[n] == -2 && walkable(n)) { prev[n] = cur; queue.add(n) }
            }
        }
    }

    private fun buildPath(prev: IntArray, end: Int): List<Int> {
        val out = ArrayList<Int>()
        var c = end
        while (c >= 0) { out.add(c); c = prev[c] }
        out.reverse()
        return out
    }

    private fun neighbors(x: Int, y: Int): List<Pair<Int, Int>> =
        listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).filter { inside(it.first, it.second) }

    /** Bewegt eine Position auf die Feldmitte von [target] zu. Liefert true, wenn angekommen. */
    private inline fun moveAlong(target: Int, speed: Float, dt: Float, x: Float, y: Float, set: (Float, Float) -> Unit): Boolean {
        val gx = target % W + 0.5f; val gy = target / W + 0.5f
        val dx = gx - x; val dy = gy - y
        val d = hypot(dx, dy)
        val stepLen = speed * dt
        return if (d <= stepLen) { set(gx, gy); true } else { set(x + dx / d * stepLen, y + dy / d * stepLen); false }
    }

    private fun bfsPath(from: Int, to: Int): List<Int> {
        if (from == to) return emptyList()
        val prev = IntArray(W * H) { -2 }
        val queue = ArrayDeque<Int>()
        prev[from] = -1; queue.add(from)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == to) break
            for ((nx, ny) in neighbors(cur % W, cur / W)) {
                val n = idx(nx, ny)
                if (prev[n] == -2 && (walkable(n) || n == to)) { prev[n] = cur; queue.add(n) }
            }
        }
        if (prev[to] == -2) return emptyList()
        return buildPath(prev, to).drop(1)
    }

    // ---------- Kreaturen ----------

    private fun updateCreatures(dt: Float) {
        for (c in creatures) {
            when (c.state) {
                CreatureState.FUSION -> {
                    c.timer -= dt
                    if (c.timer <= 0f) completeFusion(c)
                }
                CreatureState.VERWUNDET -> {
                    if (c.injuredUntilMs == 0L && !waveActive) {
                        c.timer -= dt
                        if (c.timer <= 0f) {
                            c.state = CreatureState.AKTIV; c.hp = c.maxHp
                            c.x = HEART_X + 0.5f; c.y = HEART_Y - 1.5f
                        }
                    }
                }
                CreatureState.EXPEDITION -> {}
                CreatureState.AKTIV -> updateActiveCreature(c, dt)
            }
        }
    }

    private fun completeFusion(c: Creature) {
        val add = c.pendingAspects
        val (_, chaos) = fusionPreview(c, add)
        c.aspects += add
        c.pendingAspects = emptyList()
        c.state = CreatureState.AKTIV
        c.hp = c.maxHp
        var text = "Neue Kreatur: ${c.name}."
        if (chaos > 0f && rng.nextFloat() < chaos) {
            val t = Trait.entries[rng.nextInt(Trait.entries.size)]
            c.trait = t
            text += "\n\nChaos! Die Bindung hat nicht gehalten. Die Kreatur mutiert: ${t.label}."
        }
        cards.addLast(Card("Fusion abgeschlossen", text))
    }

    private fun updateActiveCreature(c: Creature, dt: Float) {
        c.cooldown -= dt
        if (heroes.isEmpty()) {
            c.hp = min(c.maxHp, c.hp + 5f * dt)
            // gemütlich umherstreifen
            if (c.path.isEmpty()) {
                c.repath -= dt
                if (c.repath <= 0f) {
                    c.repath = 2f + rng.nextFloat() * 3f
                    val tx = (c.x.toInt() + rng.nextInt(5) - 2).coerceIn(1, W - 2)
                    val ty = (c.y.toInt() + rng.nextInt(5) - 2).coerceIn(1, H - 2)
                    if (walkable(tx, ty)) c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), idx(tx, ty)).take(4)
                }
            } else if (moveAlong(c.path.first(), c.speed * 0.5f, dt, c.x, c.y) { x, y -> c.x = x; c.y = y }) {
                c.path = c.path.drop(1)
            }
            return
        }
        // Unterstützer heilen
        if (c.body == Body.SCHLACKENHAND) {
            creatures.filter { it.state == CreatureState.AKTIV && it !== c && dist(it.x, it.y, c.x, c.y) < 2.5f }
                .minByOrNull { it.hp / it.maxHp }?.let { it.hp = min(it.maxHp, it.hp + 4f * dt) }
        }
        val target = heroes.minByOrNull { dist(it.x, it.y, c.x, c.y) } ?: return
        val d = dist(target.x, target.y, c.x, c.y)
        if (d <= c.range) {
            c.path = emptyList()
            if (c.cooldown <= 0f) {
                c.cooldown = c.body.stats.cooldown
                val mult = if (fanatic) 1.2f else 1f
                val hits = if (c.trait == Trait.DOPPELSCHLAG) 2 else 1
                repeat(hits) { damageHero(target, c.attack * mult, c.damageType, c) }
            }
        } else {
            c.repath -= dt
            if (c.repath <= 0f || c.path.isEmpty()) {
                c.repath = 0.5f
                c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), idx(target.x.toInt().coerceIn(0, W - 1), target.y.toInt().coerceIn(0, H - 1)))
            }
            if (c.path.isNotEmpty() && moveAlong(c.path.first(), c.speed, dt, c.x, c.y) { x, y -> c.x = x; c.y = y }) {
                c.path = c.path.drop(1)
            }
        }
    }

    private fun damageHero(h: Hero, amount: Float, type: DamageType, source: Creature?) {
        val dmg = amount * DamageTable.factor(type, h.type.stats.armor)
        h.hp -= dmg
        val color = when (type) {
            DamageType.FEUER -> 0xFFFF8030.toInt()
            DamageType.DUNKEL -> 0xFFB060FF.toInt()
            DamageType.HIEB -> 0xFFFFFFFF.toInt()
        }
        if (source != null) effects += Effect(EffectKind.HIT, source.x, source.y, h.x, h.y, color, 0.2f)
        if (h.hp <= 0f && heroes.remove(h)) {
            gold += 8f
            effects += Effect(EffectKind.TEXT, h.x, h.y, 0f, 0f, 0xFFFFD040.toInt(), 1f, 0f, "+8 Gold")
        }
    }

    private fun damageCreature(c: Creature, amount: Float, type: DamageType, source: Hero?) {
        if (rng.nextFloat() < c.dodge) return
        val dmg = amount * DamageTable.factor(type, c.armor)
        c.hp -= dmg
        if (source != null) {
            effects += Effect(EffectKind.HIT, source.x, source.y, c.x, c.y, 0xFFE0E8FF.toInt(), 0.2f)
            if (c.reflect > 0f && dist(source.x, source.y, c.x, c.y) < 1.6f) damageHero(source, dmg * c.reflect, DamageType.FEUER, null)
        }
        if (c.hp <= 0f) {
            c.hp = 0f
            c.state = CreatureState.VERWUNDET
            c.timer = Balance.WOUNDED_SECONDS
            c.path = emptyList()
            log("${c.body.label} ist verwundet.")
        }
    }

    // ---------- Helden ----------

    /** Flussfeld: Entfernung jedes Feldes zum Herzstein (0 = direkt am Herzstein). */
    private fun computeHeroField() {
        java.util.Arrays.fill(heroField, Int.MAX_VALUE)
        val queue = ArrayDeque<Int>()
        for (i in 0 until W * H) {
            if (!walkable(i)) continue
            val x = i % W; val y = i / W
            if (neighbors(x, y).any { tiles[idx(it.first, it.second)] == Tile.HEART }) { heroField[i] = 0; queue.add(i) }
        }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for ((nx, ny) in neighbors(cur % W, cur / W)) {
                val n = idx(nx, ny)
                if (walkable(n) && heroField[n] == Int.MAX_VALUE) { heroField[n] = heroField[cur] + 1; queue.add(n) }
            }
        }
    }

    private fun updateHeroes(dt: Float) {
        if (heroes.isEmpty()) return
        fieldTimer -= dt
        if (fieldTimer <= 0f) { fieldTimer = 0.5f; computeHeroField() }
        for (h in heroes.toList()) {
            if (h !in heroes) continue
            h.cooldown -= dt
            if (h.slow > 0) h.slow -= dt
            if (h.confused > 0) h.confused -= dt
            if (h.blind > 0) { h.blind -= dt; continue }
            val stats = h.type.stats
            if (h.type.healPerSec > 0f) {
                heroes.filter { dist(it.x, it.y, h.x, h.y) < 3f }.minByOrNull { it.hp / it.type.stats.hp }
                    ?.let { it.hp = min(it.type.stats.hp, it.hp + h.type.healPerSec * dt) }
            }
            val tile = idx(h.x.toInt().coerceIn(0, W - 1), h.y.toInt().coerceIn(0, H - 1))
            if (tile != h.lastTile) { h.lastTile = tile; triggerTrap(h, tile) }
            if (h !in heroes) continue
            val target = creatures.filter { it.state == CreatureState.AKTIV }
                .minByOrNull { dist(it.x, it.y, h.x, h.y) }
            if (h.confused <= 0f && target != null && dist(target.x, target.y, h.x, h.y) <= stats.range) {
                if (h.cooldown <= 0f) { h.cooldown = stats.cooldown; damageCreature(target, stats.attack, stats.damageType, h) }
                continue
            }
            val speed = stats.speed * (if (h.slow > 0) 0.5f else 1f)
            if (h.confused > 0f) {
                if (h.wanderTarget < 0 || !walkable(h.wanderTarget)) {
                    val opts = neighbors(tile % W, tile / W).map { idx(it.first, it.second) }.filter { walkable(it) }
                    h.wanderTarget = if (opts.isEmpty()) tile else opts[rng.nextInt(opts.size)]
                }
                if (moveAlong(h.wanderTarget, speed, dt, h.x, h.y) { x, y -> h.x = x; h.y = y }) h.wanderTarget = -1
                continue
            }
            if (heroField[tile] == 0) {
                if (h.cooldown <= 0f) {
                    h.cooldown = stats.cooldown
                    heartHp -= stats.attack
                    effects += Effect(EffectKind.HIT, h.x, h.y, HEART_X + 0.5f, HEART_Y + 0.5f, 0xFFFF4040.toInt(), 0.2f)
                    if (heartHp <= 0f) {
                        gameOver = true
                        cards.addLast(Card("Der Herzstein ist gefallen", "Die Lichtwacht hat den Herzstein zerschlagen. Der Schläfer dreht sich weg.\n\nStarte ein neues Spiel über das Menü."))
                    }
                }
                continue
            }
            // Nachbarfeld mit kleinerem Abstand zum Herzstein
            var best = -1; var bestD = heroField[tile]
            for ((nx, ny) in neighbors(tile % W, tile / W)) {
                val n = idx(nx, ny)
                if (heroField[n] < bestD) { bestD = heroField[n]; best = n }
            }
            if (best >= 0) moveAlong(best, speed, dt, h.x, h.y) { x, y -> h.x = x; h.y = y }
        }
    }

    private fun triggerTrap(h: Hero, i: Int) {
        if (trap[i] < 0 || trapUses[i] <= 0) return
        val t = TrapType.entries[trap[i]]
        trapUses[i]--
        effects += Effect(EffectKind.SPELL, i % W + 0.5f, i / W + 0.5f, 0f, 0f, 0xFFFFA040.toInt(), 0.4f, 0.7f)
        when (t) {
            TrapType.SPIESS -> damageHero(h, 30f, DamageType.HIEB, null)
            TrapType.FUNKEN -> { h.slow = 3f; damageHero(h, 8f, DamageType.FEUER, null) }
            TrapType.NEBEL -> { h.confused = 4f; h.wanderTarget = -1 }
        }
    }

    private var towerTimer = 0f
    private fun updateTowers(dt: Float) {
        if (heroes.isEmpty()) return
        towerTimer -= dt
        if (towerTimer > 0f) return
        towerTimer = 1.5f
        for (i in building.indices) {
            if (building[i] != BuildingType.WACHTURM.ordinal) continue
            val x = i % W + 0.5f; val y = i / W + 0.5f
            val h = heroes.minByOrNull { dist(it.x, it.y, x, y) } ?: return
            if (dist(h.x, h.y, x, y) <= 3.5f) {
                effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFFB060FF.toInt(), 0.25f)
                damageHero(h, 6f, DamageType.DUNKEL, null)
            }
        }
    }

    fun dist(x1: Float, y1: Float, x2: Float, y2: Float) = hypot(x1 - x2, y1 - y2)
}
