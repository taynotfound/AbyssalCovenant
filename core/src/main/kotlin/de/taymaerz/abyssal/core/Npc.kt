package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Der feindliche NPC im Modus „Multiplayer PvP“: ein computergesteuerter Kult, der in einem zufällig
 * gewählten Neutrum haust und allen menschlichen Spielern feindlich gesinnt ist.
 *
 * - Er hat einen eigenen Herzstein mit einer **Treppe** daneben.
 * - Er baut **nur sein eigenes Gebiet** ab und aus: erst eine Halle um den Herzstein mit Räumen, dann wächst er
 *   Ring um Ring durch sein Neutrum. Graben geht bei ihm [DIG_SPEED]-mal so schnell wie bei einem Wichtel.
 * - Seine Trupps steigen aus der **Treppe an deinem Herzstein** und werden mit jedem Tag stärker.
 * - Deine Kreaturen greifen ihn ebenfalls über die Treppe an ([assaultNpc]). Fällt sein Herzstein,
 *   wählst du: übernehmen, Marionettenstaat oder Vernichtung.
 *
 * Welches Neutrum er nimmt und welche Fraktion er hat, hängt nur vom gemeinsamen Startwert ab: Alle Spieler
 * haben denselben NPC. Jedes Gerät rechnet ihn für sich.
 */
class Npc(val home: PvpLayout.Rect, seed: Long, val seat: Int = -1) {
    /** Ein KI-Dorf auf einem freien Sitz (statt des Kults im Neutrum): baut sein Gebiet aus, greift an, kann erobert werden. */
    val village: Boolean get() = seat >= 0
    enum class State {
        /** Feindlich: baut aus und schickt Trupps. */
        HOSTILE,
        /** Herzstein zerstört, du musst wählen. */
        DEFEATED,
        /** Übernommen: Gebiet, Truppen, Forschung und Fraktion gehören dir. */
        ANNEXED,
        /** Marionettenstaat: dir freundlich, deinen Feinden feindlich. */
        PUPPET,
        /** Vernichtet, Entscheidung über einen neuen Herzstein steht aus. */
        RUINS,
        /** Vernichtet, Gebiet ist deins. */
        YOURS,
        /** Vernichtet, leerer Herzstein wartet auf einen Helden. */
        VACANT,
        /** Ein Held hat den leeren Herzstein besetzt und eine eigene Freistatt gegründet: allen gegenüber neutral. */
        NEUTRAL,
        /** PvP: Ein Mitspieler hat den Kult besiegt; was daraus wurde, steht in [foreignKind] und [foreignOwner]. */
        FOREIGN,
    }

    // ---------- PvP: ein Kult für alle ----------
    /** Stand des gemeinsamen Datensatzes: Fassung, Sitz des Urhebers und der Zustand aus seiner Sicht. */
    var shareVer = 0
    var shareSeat = -1
    var sharedState = State.HOSTILE
    /** Gehört der Kult einem Mitspieler: was er daraus gemacht hat und wer er ist. */
    var foreignKind = State.HOSTILE
    var foreignOwner = -1
    var foreignName = ""
    /** Schaden, den dieser Spieler insgesamt am Herzstein angerichtet hat, und was die Mitspieler gemeldet haben. */
    var dealt = 0f
    val peerDealt = HashMap<Int, Float>()

    /** Woher der Held kommt, der einen leeren Herzstein besetzt. */
    enum class Founder(private val labelRaw: String) {
        /** Dein eigener Held: Es entsteht ein Marionettenstaat, Loyalität −30 % + Beliebtheit. */
        PLAYER("dein Held|your hero"),
        /** Ein Held des Kults: neutrale Freistatt, Loyalität −20 % + Beliebtheit. */
        NPC("ein Held des Kults|a cult hero"),
        /** Ein Held aus den Wellen der Lichtwacht: neutrale Freistatt, Loyalität −50 % + Beliebtheit. */
        WAVE("ein Held der Lichtwacht|a Lightwatch hero");
        val label: String get() = bi(labelRaw)
    }

    /** Spielstil eines Marionettenstaats – bestimmt von den Fähigkeiten des Helden, der dort herrscht. */
    enum class Style(private val labelRaw: String, private val infoRaw: String) {
        HANDEL("Händler|Traders", "Zahlt täglich Tribut in Gold.|Pays tribute in gold every day."),
        HEERSCHAR("Heerschar|Host", "Schickt zu jeder Welle mehr Verbündete.|Sends more allies to every wave."),
        BOLLWERK("Bollwerk|Bulwark", "Seine Verbündeten halten mehr aus.|Its allies are tougher."),
        FURCHT("Furcht|Dread", "Verbreitet Furcht: täglich +5 Furcht.|Spreads dread: +5 fear daily."),
        HEILER("Heiler|Healers", "Heilt täglich deinen Herzstein.|Heals your Heartstone daily.");
        val label: String get() = bi(labelRaw)
        val info: String get() = bi(infoRaw)
    }

    val faction: Faction = Faction.entries[Random(seed xor 0x46414354L xor (seat + 1L) * 0x9E37L).nextInt(Faction.entries.size)]
    /** Name des KI-Anführers eines Dorfs. */
    val chief: String = AI_NAMES[Random(seed xor (seat + 7L) * 0x51EDL).nextInt(AI_NAMES.size)]
    /** Wer den leeren Herzstein besetzt hat – null, solange es der alte Kult ist. */
    var founder: Founder? = null
    val name: String get() = when {
        founder != null -> tr("Freistatt von $ruler", "Free hold of $ruler")
        village -> tr("Dorf von $chief (${faction.label})", "Village of $chief (${faction.label})")
        else -> tr("Kult der Tiefe (${faction.label})", "Cult of the Deep (${faction.label})")
    }

    val heartX = if (seat >= 0) home.x0 + Game.HEART_X else home.x0 + PvpLayout.NEUTRUM / 2
    val heartY = if (seat >= 0) home.y0 + Game.HEART_Y else home.y1 - 6
    val stairX = heartX + 2
    val stairY = heartY

    var state = State.HOSTILE
    var heartHp = HEART_HP
    /** Stärke: wächst täglich und mit jedem gegrabenen Feld, bestimmt Trupps und Abwehr. */
    var strength = 1f
    /** Seine Einheiten daheim. */
    var garrison = 3
    var dug = 0
    var digTimer = 0f
    var attackTimer = ATTACK_EVERY
    var raids = 0
    var assaultDay = -1
    var style: Style? = null
    var ruler: String? = null
    /** Loyalität dir gegenüber in Prozent (−100 … 100). Marionettenstaat unter 0: sagt sich los; Freistatt ab [JOIN_LOYALTY]: schließt sich dir an. */
    var loyalty = 100
    /** Tag des letzten Geschenks (eins pro Tag). */
    var giftDay = -1
    /** Seine Wachen in der Halle (echte Figuren, siehe [Warfront]). */
    val guards = mutableListOf<Guard>()
    var guardTimer = 0f
    /** Stollen zum eigenen Herzstein offen? (gecacht je Kartenstand) */
    var linked = false
    var linkVersion = -1
    private val plan = ArrayDeque<Int>()
    var hallDone = false
        private set

    val hostile: Boolean get() = state == State.HOSTILE
    /** Gebiet, das dir gehört (übernommen oder nach der Vernichtung behalten). */
    val yours: Boolean get() = state == State.ANNEXED || state == State.YOURS

    /** Seine Forschung: die günstigsten Technologien, deren Voraussetzungen erfüllt sind – mehr mit wachsender Stärke. */
    fun techs(): List<Tech> {
        val n = (strength / 2f).toInt().coerceIn(0, Tech.entries.size)
        val out = mutableListOf<Tech>()
        for (t in Tech.entries.sortedBy { it.cost }) {
            if (out.size >= n) break
            if (t.requires == null || t.requires in out) out += t
        }
        return out
    }

    fun defense(): Float = garrison * 2f + strength

    fun setUp(g: Game) {
        if (village) {
            // Ein Dorf ist schneller wach als der Kult: Es gräbt doppelt so schnell und hat eine Wache mehr.
            garrison = 4
        }
        for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.HEART
        g.tiles[g.idx(stairX, stairY)] = Tile.TREPPE
        // Erst die Halle, dann der Rest seines Neutrums – immer vom Herzstein aus nach außen.
        // Nur Felder, die ganz im Neutrum liegen: Der Rand bleibt stehen, der Kult bricht nicht ins Niemandsland durch.
        val l = g.pvp!!
        val inner = cells(g).filter { i ->
            val x = i % g.W; val y = i / g.W
            (if (village) g.tiles[i].diggable else g.tiles[i] == Tile.NEUTRUM) && listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).all { (a, b) -> l.owns(home, a, b) }
        }
        fun d(i: Int) = abs(i % g.W - heartX) + abs(i / g.W - heartY)
        fun inHall(i: Int) = abs(i % g.W - heartX) <= HALL_SIDE && (i / g.W) in heartY - HALL_UP..heartY + 2
        plan.addAll(inner.filter(::inHall).sortedBy(::d))
        plan.addAll(inner.filterNot(::inHall).sortedBy(::d))
        hallSize = inner.count(::inHall)
    }

    private var hallSize = 0

    /** Alle Felder seines (frei geformten) Neutrums. */
    private var cellCache: List<Int>? = null
    fun cells(g: Game): List<Int> = cellCache ?: PvpLayout.cells(g.pvp!!, home).also { cellCache = it }

    fun update(g: Game, dt: Float) {
        when (state) {
            State.HOSTILE -> {
                dig(g, dt) { digNext(g) }
                if (!hallDone) return
                attackTimer -= dt
                if (attackTimer <= 0f && !g.gameOver && !g.victory) { attackTimer = ATTACK_EVERY; raid(g) }
            }
            // Was dir gehört, gräbt das alte Kultvolk für dich – ebenso schnell, nur wo du markierst.
            State.ANNEXED, State.YOURS -> dig(g, dt) { digMarked(g) }
            // Marionette eines Mitspielers: dir feindlich, schickt seltener Trupps
            State.FOREIGN -> if (foreignKind == State.PUPPET && hallDone) {
                attackTimer -= dt
                if (attackTimer <= 0f && !g.gameOver && !g.victory) { attackTimer = ATTACK_EVERY * FOREIGN_RAID_SLOWER; raid(g) }
            }
            else -> {}
        }
    }

    private inline fun dig(g: Game, dt: Float, step: () -> Boolean) {
        digTimer += dt
        val perTile = Balance.DIG_SECONDS / DIG_SPEED / (if (village) 2f else 1f)
        while (digTimer >= perTile) {
            digTimer -= perTile
            if (!step()) { digTimer = 0f; break }
        }
    }

    fun newDay(g: Game) {
        when (state) {
            State.HOSTILE -> { strength += if (village) 1.4f else 1f; garrison = min(MAX_GARRISON, garrison + 1); heartHp = min(HEART_HP, heartHp + 40f) }
            State.PUPPET -> {
                // Was er abgibt, hängt an seiner Treue.
                val share = loyalty.coerceIn(0, 100) / 100f
                when (style) {
                    Style.HANDEL -> g.gold += (25f + strength * 3f) * share
                    Style.FURCHT -> g.fear = min(100f, g.fear + 5f * share)
                    Style.HEILER -> g.heartHp = min(Balance.HEART_HP, g.heartHp + 40f * share)
                    else -> g.gold += 10f * share
                }
                driftLoyalty(g)
                if (loyalty < 0) {
                    state = State.NEUTRAL
                    g.cards.addLast(Card(tr("Lossagung", "Secession"),
                        tr("$name sagt sich von dir los (Loyalität $loyalty %). Ab jetzt ist es allen gegenüber neutral.",
                            "$name breaks away from you (loyalty $loyalty %). From now on it is neutral to everyone."), CardKind.BAD, "🎭"))
                }
            }
            State.NEUTRAL -> {
                strength += 0.5f
                driftLoyalty(g)
                if (loyalty >= JOIN_LOYALTY) {
                    state = State.PUPPET
                    g.cards.addLast(Card(tr("Neuer Verbündeter", "New ally"),
                        tr("$name schließt sich dir an (Loyalität $loyalty %): ein Marionettenstaat – ${style?.label}: ${style?.info}",
                            "$name joins you (loyalty $loyalty %): a puppet state – ${style?.label}: ${style?.info}"), CardKind.GOOD, "🎭"))
                }
            }
            State.VACANT -> tryClaim(g)
            else -> {}
        }
    }

    /** Täglich: Die Treue folgt deiner Beliebtheit (Hingabe) – über 50 steigt sie, darunter sinkt sie. */
    private fun driftLoyalty(g: Game) {
        loyalty = (loyalty + ((g.devotion - 50f) / 10f).roundToInt().coerceIn(-3, 3)).coerceIn(-100, 100)
    }

    /** Ein leerer Herzstein lockt Helden an: täglich mit [CLAIM_CHANCE] besetzt ihn einer – zuerst ein Krieger des Kults, sonst einer der Lichtwacht. */
    private fun tryClaim(g: Game) {
        // Im PvP würfelt nur, wer den Herzstein freigegeben hat; die anderen erfahren es beim Abgleich.
        g.pvp?.let { if (shareSeat >= 0 && shareSeat != it.seat) return }
        val r = Random(g.day * 6151L + dug + raids)
        if (r.nextFloat() >= CLAIM_CHANCE) return
        val cultist = g.heroes.firstOrNull { it.npc && it.hp > 0f }
        val type = if (cultist != null) { g.heroes.remove(cultist); cultist.type }
            else CLAIMANTS[r.nextInt(min(CLAIMANTS.size, 1 + g.day / 3))]
        val founderKind = if (cultist != null) Founder.NPC else Founder.WAVE
        val msg = occupy(g, founderKind, type.label, styleOf(type))
        g.cards.addLast(Card(tr("Der Herzstein ist besetzt", "The Heartstone is claimed"), msg, CardKind.INFO, "💎"))
    }

    /** Ein Held besetzt den leeren Herzstein: Es entsteht eine neue Fraktion mit seinen Boni. */
    internal fun occupy(g: Game, by: Founder, rulerName: String, st: Style): String {
        founder = by
        ruler = rulerName
        style = st
        loyalty = startLoyalty(by, g.devotion)
        state = if (by == Founder.PLAYER) State.PUPPET else State.NEUTRAL
        strength = 1f; garrison = 2; heartHp = HEART_HP
        for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.HEART
        g.mapVersion++
        return if (by == Founder.PLAYER) tr("$rulerName besetzt den Herzstein: $name ist dein Marionettenstaat (${st.label} – ${st.info}). Loyalität $loyalty % (−30 % + Beliebtheit).",
            "$rulerName claims the Heartstone: $name is your puppet state (${st.label} – ${st.info}). Loyalty $loyalty % (−30 % + popularity).")
        else tr("${by.label.replaceFirstChar { it.uppercase() }} ($rulerName) besetzt den Herzstein und gründet $name – allen gegenüber neutral. Boni: ${st.label} – ${st.info} Loyalität dir gegenüber $loyalty %; ab $JOIN_LOYALTY % schließt sie sich dir an.",
            "${by.label.replaceFirstChar { it.uppercase() }} ($rulerName) claims the Heartstone and founds $name – neutral to everyone. Boons: ${st.label} – ${st.info} Loyalty towards you $loyalty %; at $JOIN_LOYALTY % it joins you.")
    }

    /** Für Tests und den Schnellstart: die Halle sofort fertig graben. */
    internal fun digHallNow(g: Game) { while (!hallDone && digNext(g)) {} }

    private fun digNext(g: Game): Boolean {
        val i = plan.removeFirstOrNull() ?: return false
        if (if (village) !g.tiles[i].diggable else g.tiles[i] != Tile.NEUTRUM) return true
        g.tiles[i] = Tile.FLOOR
        g.npcDug[i] = true
        dug++
        strength += 0.02f
        if (!hallDone && dug >= hallSize) { hallDone = true; furnish(g) }
        // Ab und zu ein Bau in seinem wachsenden Gebiet.
        if (hallDone && dug % 30 == 0) placeBuilding(g, i)
        g.mapVersion++
        return true
    }

    private fun digMarked(g: Game): Boolean {
        for (i in cells(g)) {
            if (!g.digMark[i] || !g.tiles[i].diggable) continue
            g.digMark[i] = false
            g.tiles[i] = Tile.FLOOR
            g.basalt += 1f
            g.tilesDug++
            g.mapVersion++
            return true
        }
        return false
    }

    /** Räume in der fertigen Halle – nur zum Ansehen, wie bei den Mitspielern. */
    private fun furnish(g: Game) {
        val kinds = listOf(RoomType.BRUT, RoomType.WERKSTATT, RoomType.TEMPEL)
        for (y in heartY - HALL_UP + 1..heartY - 2) for (x in heartX - HALL_SIDE + 1..heartX + HALL_SIDE - 1) {
            if (!g.pvp!!.owns(home, x, y)) continue
            val i = g.idx(x, y)
            if (g.tiles[i] != Tile.FLOOR) continue
            g.rivalRoom[i] = kinds[((x - heartX + HALL_SIDE) / 4).coerceIn(0, kinds.size - 1)].ordinal
        }
        g.mapVersion++
    }

    private fun placeBuilding(g: Game, near: Int) {
        val options = BuildingType.entries.filter { it.faction == null || it.faction == faction }
        val b = options[(dug / 30) % options.size]
        if (g.rivalRoom[near] < 0 && g.rivalBuilding[near] < 0) g.rivalBuilding[near] = b.ordinal
    }

    /** Posten der [k]-ten Wache: verteilt in der Halle vor dem Herzstein. */
    fun guardPost(g: Game, k: Int): Int {
        val spots = (heartY - HALL_UP + 1..heartY - 1).flatMap { y -> (heartX - HALL_SIDE + 1..heartX + HALL_SIDE - 1).map { x -> x to y } }
            .filter { (x, y) -> g.walkable(x, y) && g.rivalRoom[g.idx(x, y)] < 0 }
        if (spots.isEmpty()) return g.idx(stairX, stairY)
        val (x, y) = spots[(k * 7 + 3) % spots.size]
        return g.idx(x, y)
    }

    /** Ein Trupp: läuft aus seiner Halle durch den Stollen; ohne Stollen steigt er aus der Treppe an deinem Herzstein. */
    private fun raid(g: Game) {
        raids++
        val r = Random(raids * 7919L + dug)
        val n = (1 + strength / 2f).toInt().coerceIn(1, 8)
        val pool = buildList {
            add(HeroType.KNAPPE)
            if (strength >= 4f) add(HeroType.BOGEN)
            if (strength >= 6f) add(HeroType.SCHILDRITTER)
            if (strength >= 8f) add(HeroType.PRIESTERIN)
        }
        val tunnel = g.npcLinked()
        val stairs = g.tiles[g.idx(g.stairX, g.stairY)] == Tile.TREPPE
        repeat(n) { k ->
            val h = when {
                tunnel -> Hero(pool[r.nextInt(pool.size)], stairX + 0.5f + (k % 3 - 1) * 0.3f, stairY + 0.5f - (k / 3) * 0.3f)
                stairs -> Hero(pool[r.nextInt(pool.size)], g.stairX + 0.5f, g.stairY + 0.5f)
                else -> Hero(pool[r.nextInt(pool.size)], g.gateX + 0.5f, g.gateY + 0.5f)
            }
            h.npc = true
            h.band = seat
            g.heroes += h
        }
        if (tunnel) g.cards.addLast(Card(tr("Ein Trupp im Stollen", "A squad in the tunnel"),
            tr("$n Krieger von $name marschieren durch den Stollen auf deinen Herzstein zu.", "$n warriors of $name march through the tunnel towards your Heartstone."), CardKind.BAD, "⚔"))
        else g.log(tr("Ein Trupp von $name ($n) steigt aus der Treppe.", "A squad of $name ($n) climbs out of the stairs."))
    }

    // ------------------------------------------------------------------ nach dem Sieg

    internal fun annex(g: Game, nowMs: Long): String {
        state = State.ANNEXED
        claimLand(g)
        for (i in cells(g)) {
            if (g.rivalRoom[i] >= 0) { g.room[i] = g.rivalRoom[i]; g.structureHp[i] = Balance.STRUCTURE_HP_ROOM; g.rivalRoom[i] = -1 }
            if (g.rivalBuilding[i] >= 0) { g.building[i] = g.rivalBuilding[i]; g.structureHp[i] = Balance.STRUCTURE_HP_BUILDING; g.rivalBuilding[i] = -1 }
        }
        val learned = techs().filter { !g.has(it) }
        g.techs += learned
        val body = rosterOf(faction).firstOrNull { it.tier == 1 } ?: rosterOf(faction).first()
        val troops = garrison
        repeat(troops) { g.spawnCreature(body) }
        garrison = 0
        g.mapVersion++
        return tr("$name gehört jetzt dir: sein Gebiet, $troops Einheiten (${body.label}), ${learned.size} Forschungen und die Bauten, Räume und Fallen des ${faction.label}.",
            "$name is yours now: its land, $troops units (${body.label}), ${learned.size} researches and the buildings, rooms and traps of the ${faction.label}.")
    }

    internal fun makePuppet(g: Game, champion: Creature): String {
        state = State.PUPPET
        ruler = champion.name
        style = styleOf(g.herald)
        loyalty = 100
        return tr("${champion.name} herrscht nun über $name. Spielstil: ${style!!.label} – ${style!!.info} Bei jeder Welle schicken sie dir Verbündete.",
            "${champion.name} now rules $name. Style: ${style!!.label} – ${style!!.info} They send you allies with every wave.")
    }

    /** Verbündete eines Marionettenstaats zur Welle; sie ziehen nach der Welle wieder ab. */
    internal fun sendAllies(g: Game) {
        if (state != State.PUPPET) return
        val body = rosterOf(faction).firstOrNull { it.tier == 1 } ?: rosterOf(faction).first()
        if (loyalty <= 0) return
        val full = 1 + (strength / 4f).toInt().coerceAtMost(3) + if (style == Style.HEERSCHAR) 2 else 0
        // Halbherzige Verbündete schicken weniger.
        val n = if (loyalty >= 50) full else (full + 1) / 2
        repeat(n) {
            val c = g.spawnCreature(body)
            c.allied = true
            if (style == Style.BOLLWERK) { c.upHp *= 1.4f; c.hp = c.maxHp }
        }
        g.log(tr("$name schickt $n Verbündete.", "$name sends $n allies."))
    }

    internal fun destroy(g: Game): String {
        var gold = 0f; var basalt = 0f; var rooms = 0; var buildings = 0
        for (i in cells(g)) {
            if (g.rivalRoom[i] >= 0) { val t = RoomType.entries[g.rivalRoom[i]]; gold += t.goldPerTile; basalt += t.basaltPerTile; rooms++; g.rivalRoom[i] = -1 }
            if (g.rivalBuilding[i] >= 0) { val b = BuildingType.entries[g.rivalBuilding[i]]; gold += b.gold; basalt += b.basalt; buildings++; g.rivalBuilding[i] = -1 }
        }
        val r = Random(dug * 31L + raids)
        val body = rosterOf(faction).firstOrNull { it.tier == 1 } ?: rosterOf(faction).first()
        var turned = 0; var slain = 0
        repeat(garrison) { if (r.nextFloat() < TURN_CHANCE) { g.spawnCreature(body); turned++ } else { slain++; gold += UNIT_GOLD } }
        garrison = 0
        val gg = gold * SALVAGE; val bb = basalt * SALVAGE
        g.gold += gg; g.basalt += bb
        for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.FLOOR
        state = State.RUINS
        g.mapVersion++
        return tr("$rooms Raumfelder und $buildings Bauten zerstört. $turned Einheiten laufen zu dir über, $slain sind vernichtet. Ausbeute ×0,4: +${gg.toInt()} Gold, +${bb.toInt()} Basalt.",
            "$rooms room tiles and $buildings buildings destroyed. $turned units defect to you, $slain are wiped out. Salvage ×0.4: +${gg.toInt()} gold, +${bb.toInt()} basalt.")
    }

    internal fun decideHeart(g: Game, allow: Boolean): String {
        return if (allow) {
            state = State.VACANT
            for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.HEART
            g.mapVersion++
            tr("Ein leerer Herzstein glimmt im Neutrum. Ein Held – aus den Wellen, von einem NPC oder einem Spieler – kann ihn besetzen.",
                "An empty Heartstone glows in the Neutrum. A hero – from the waves, an NPC or a player – may claim it.")
        } else {
            state = State.YOURS
            claimLand(g)
            tr("Das Gebiet gehört jetzt dir. Markiere Fels zum Graben, dann kannst du es bebauen.", "The land is yours now. Mark rock to dig, then you can build on it.")
        }
    }

    /** Das Neutrum wird zu deinem Land: Neutrum wird Fels, der alte Herzstein Boden. */
    private fun claimLand(g: Game) {
        g.annexed = home
        for (i in cells(g)) {
            when (g.tiles[i]) {
                Tile.NEUTRUM -> g.tiles[i] = Tile.ROCK
                Tile.HEART -> g.tiles[i] = Tile.FLOOR
                else -> {}
            }
        }
        g.mapVersion++
    }

    companion object {
        /** Grabgeschwindigkeit des NPC im Vergleich zu einem Wichtel. */
        const val DIG_SPEED = 1.3f
        const val ATTACK_EVERY = 150f
        const val HALL_SIDE = 5
        const val HALL_UP = 6
        const val HEART_HP = 300f
        const val MAX_GARRISON = 12
        /** Vernichtung: Chance je Einheit, die Seite zu wechseln, und Anteil der Ausbeute. */
        const val TURN_CHANCE = 0.2f
        const val SALVAGE = 0.4f
        const val UNIT_GOLD = 30f
        /** Chance pro Tag, dass ein fremder Held einen leeren Herzstein besetzt. */
        const val CLAIM_CHANCE = 0.35f
        /** Ab dieser Loyalität schließt sich eine neutrale Freistatt dir an. */
        const val JOIN_LOYALTY = 75
        const val GIFT_GOLD = 100f
        const val GIFT_LOYALTY = 10
        /** Die Marionette eines Mitspielers greift seltener an als der freie Kult. */
        const val FOREIGN_RAID_SLOWER = 1.5f
        /** Anführer der KI-Dörfer. */
        val AI_NAMES = listOf("Morgra", "Bruk Eisenzahn", "Velka", "Thrain Asch", "Ossa die Graue", "Krell", "Ysolde", "Gorm Schädelspalter",
            "Nim", "Haldra", "Vorn", "Saska Rußhand", "Tibbe", "Ulla Moorauge", "Drogan", "Ilse vom Schacht")
        /** Wer aus den Wellen kommen kann – je später, desto stärker. */
        private val CLAIMANTS = listOf(HeroType.KNAPPE, HeroType.BOGEN, HeroType.SCHILDRITTER, HeroType.PRIESTERIN, HeroType.PALADIN)

        /** Startloyalität nach der Gründung: Abzug je nach Herkunft des Helden, dann kommt die aktuelle Beliebtheit dazu. */
        fun startLoyalty(by: Founder, popularity: Float): Int = (when (by) {
            Founder.PLAYER -> -30
            Founder.NPC -> -20
            Founder.WAVE -> -50
        } + popularity.roundToInt()).coerceIn(-100, 100)

        /** Die Boni eines Helden aus den Wellen oder vom Kult. */
        fun styleOf(t: HeroType): Style = when (t) {
            HeroType.KNAPPE, HeroType.ALDRIC -> Style.HEERSCHAR
            HeroType.SCHILDRITTER, HeroType.PALADIN -> Style.BOLLWERK
            HeroType.BOGEN -> Style.FURCHT
            HeroType.PRIESTERIN -> Style.HEILER
        }

        /** Welches Neutrum der NPC bezieht: gleich für alle Spieler, unabhängig von der Sicht. */
        fun homeOf(layout: PvpLayout, seed: Long): PvpLayout.Rect {
            val all = layout.neutraBySeat()
            return all[Random(seed xor 0x4E5043L).nextInt(all.size)]
        }

        /** Die Fähigkeiten des Helden prägen den Marionettenstaat. */
        fun styleOf(h: Herald): Style = when {
            h.has(HeraldAbility.GEFOLGE) || h.has(HeraldAbility.RUDELRUF) -> Style.HEERSCHAR
            h.has(HeraldAbility.WUCHT) || h.has(HeraldAbility.HORNHAUT) -> Style.BOLLWERK
            h.has(HeraldAbility.SCHRECKEN) -> Style.FURCHT
            h.has(HeraldAbility.REGEN) -> Style.HEILER
            else -> Style.HANDEL
        }
    }
}

/** Chance, mit [team] über die Treppe in die Halle des NPC einzubrechen. */
fun Game.npcAssaultChance(team: List<Creature>): Float {
    val n = npc ?: return 0f
    val score = team.sumOf { it.power } * 6f + 4f
    return (score / (score + n.defense())).coerceIn(0.05f, 0.95f)
}

/** Angriff über die Treppe auf den Herzstein des NPC. Einmal pro Tag, 1–5 freie Kreaturen. */
fun Game.assaultNpc(team: List<Creature>, nowMs: Long): String? {
    val n = npc ?: return tr("Hier gibt es keinen feindlichen Kult.", "There is no hostile cult here.")
    if (!n.hostile) return tr("${n.name} ist kein Feind mehr.", "${n.name} is no longer an enemy.")
    if (team.isEmpty() || team.size > 5) return tr("Ein Angriff braucht 1 bis 5 Kreaturen.", "An assault needs 1 to 5 creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    if (n.assaultDay == day) return tr("Heute wurde schon angegriffen.", "An assault was already made today.")
    n.assaultDay = day
    val r = Random(day * 104729L + n.dug + team.sumOf { it.id })
    val power = team.sumOf { it.power }
    if (r.nextFloat() < npcAssaultChance(team)) {
        val dmg = 60f + 30f * power
        n.heartHp -= dmg
        n.dealt += dmg
        n.garrison = (n.garrison - (1 + team.size / 2)).coerceAtLeast(0)
        team.forEach { it.xp += 10f }
        if (n.heartHp <= 0f) defeatNpc()
        else {
            cards.addLast(Card(tr("Angriff über die Treppe", "Assault via the stairs"),
                tr("Deine Kreaturen brechen in die Halle ein und schlagen auf den Herzstein: −${dmg.toInt()} (noch ${n.heartHp.toInt()}).",
                    "Your creatures break into the hall and strike the Heartstone: −${dmg.toInt()} (${n.heartHp.toInt()} left)."), CardKind.GOOD, "⚔"))
        }
    } else {
        n.strength += 1f
        team.forEach { it.state = CreatureState.VERWUNDET; it.injuredUntilMs = nowMs + 30 * 60_000L / (if (testExpeditions) 120 else 1) }
        cards.addLast(Card(tr("Angriff abgewehrt", "Assault repelled"),
            tr("Die Wachen von ${n.name} werfen deine Kreaturen die Treppe hinunter. Sie kommen verwundet zurück.",
                "The guards of ${n.name} throw your creatures down the stairs. They return wounded."), CardKind.BAD, "⚔"))
    }
    return null
}

/** Nach dem Sieg: übernehmen. */
fun Game.annexNpc(nowMs: Long): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    cards.addLast(Card(tr("Übernommen", "Annexed"), n.annex(this, nowMs), CardKind.GOOD, "👑"))
    return null
}

/** Nach dem Sieg: Marionettenstaat – braucht einen Helden (den Vorboten) als Herrscher. */
fun Game.puppetNpc(): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    val c = champion ?: return tr("Du brauchst einen Helden als Herrscher – dein Vorbote fehlt.", "You need a hero as ruler – your herald is missing.")
    cards.addLast(Card(tr("Marionettenstaat", "Puppet state"), n.makePuppet(this, c), CardKind.GOOD, "🎭"))
    return null
}

/** Nach dem Sieg: Vernichtung. Danach steht die Frage nach einem neuen Herzstein an ([allowNpcHeart]). */
fun Game.destroyNpc(): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    cards.addLast(Card(tr("Vernichtung", "Annihilation"), n.destroy(this), CardKind.GOOD, "🔥"))
    return null
}

/** Nach der Vernichtung: neuen Herzstein zulassen (ja) oder das Gebiet selbst nehmen (nein). */
fun Game.allowNpcHeart(allow: Boolean): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.RUINS) return tr("Darüber ist schon entschieden.", "That has already been decided.")
    cards.addLast(Card(if (allow) tr("Neuer Herzstein", "New Heartstone") else tr("Dein Land", "Your land"), n.decideHeart(this, allow), CardKind.INFO, "💎"))
    return null
}

/** Nach „Ja“ zum neuen Herzstein: deinen Helden (den Vorboten) als Herrscher einsetzen – ein Marionettenstaat entsteht. */
fun Game.occupyNpcHeart(): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.VACANT) return tr("Hier wartet kein leerer Herzstein.", "No empty Heartstone waits here.")
    val c = champion ?: return tr("Du brauchst einen Helden – dein Vorbote fehlt.", "You need a hero – your herald is missing.")
    cards.addLast(Card(tr("Herzstein besetzt", "Heartstone claimed"), n.occupy(this, Npc.Founder.PLAYER, c.name, Npc.styleOf(herald)), CardKind.GOOD, "💎"))
    return null
}

/** Ein Geschenk an einen Marionettenstaat oder eine Freistatt: Gold gegen Loyalität, einmal pro Tag. */
fun Game.giftNpc(): String? {
    val n = npc ?: return null
    if (n.state != Npc.State.PUPPET && n.state != Npc.State.NEUTRAL) return tr("Dort ist niemand, der Geschenke annimmt.", "No one there accepts gifts.")
    if (n.giftDay == day) return tr("Heute wurde schon ein Geschenk gebracht.", "A gift was already brought today.")
    if (gold < Npc.GIFT_GOLD) return tr("Dafür fehlt Gold (${Npc.GIFT_GOLD.toInt()}).", "Not enough gold (${Npc.GIFT_GOLD.toInt()}).")
    gold -= Npc.GIFT_GOLD
    n.giftDay = day
    n.loyalty = (n.loyalty + Npc.GIFT_LOYALTY).coerceAtMost(100)
    log(tr("Geschenk an ${n.name}: Loyalität ${n.loyalty} %.", "Gift to ${n.name}: loyalty ${n.loyalty} %."))
    return null
}
