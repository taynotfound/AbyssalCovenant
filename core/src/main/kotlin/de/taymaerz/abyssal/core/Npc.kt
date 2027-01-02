package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ein NPC im Neutrum: ein computergesteuerter Kult mit zufälliger Fraktion, allen Spielern feindlich gesinnt.
 * In jedem Neutrum haust einer – im Mehrspieler wie im Einzelspiel.
 *
 * - Er hat einen eigenen Herzstein mit einer **Treppe** daneben.
 * - Er baut **nur sein eigenes Gebiet** ab und aus: erst eine Halle um den Herzstein mit Räumen, dann wächst er
 *   Ring um Ring durch sein Neutrum. Graben geht bei ihm [DIG_SPEED]-mal so schnell wie bei einem Wichtel.
 * - Seine Trupps steigen aus der **Treppe an deinem Herzstein** und werden mit jedem Tag stärker.
 * - Deine Kreaturen greifen ihn ebenfalls über die Treppe an ([assaultNpc]). Fällt sein Herzstein,
 *   wählst du: übernehmen, Marionettenstaat oder Vernichtung.
 *
 * Welche Fraktion er hat, hängt nur vom gemeinsamen Startwert ab: Alle Spieler haben dieselben NPCs in derselben
 * Reihenfolge ([index]). Jedes Gerät rechnet sie für sich.
 */
class Npc(val home: PvpLayout.Rect, seed: Long, val seat: Int = -1, val index: Int = 0, val mirrored: Boolean = false) {
    /** Kennung seiner Krieger ([Hero.band]): der Sitz eines Dorfs, sonst −1 − Nummer des Kults. */
    val band: Int get() = if (seat >= 0) seat else -1 - index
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
        /** Vernichtet und platt gemacht: Das Land ist deins. Du kannst noch einen neuen Herzstein zulassen. */
        RUINS,
        /** Vernichtet, Gebiet ist endgültig deins. */
        YOURS,
        /** Vernichtet, leerer Herzstein wartet auf einen Helden. */
        VACANT,
        /** Ein Held hat den leeren Herzstein besetzt und eine eigene Freistatt gegründet: allen gegenüber neutral. */
        NEUTRAL,
        /** PvP: Ein Mitspieler hat den Kult besiegt; was daraus wurde, steht in [foreignKind] und [foreignOwner]. */
        FOREIGN,
        /** Waffenruhe im Einzelspiel: lebt unter eigenem Herzstein, greift dich aber nicht an (siehe [Alliance]). */
        TRUCE,
        /** Verbündeter im Einzelspiel: hilft bei jeder Welle und schlägt gegen deine Feinde. */
        ALLY,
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

    val faction: Faction = Faction.entries[Random(seed xor 0x46414354L xor (seat + 1L) * 0x9E37L xor index * 0x5851F42DL).nextInt(Faction.entries.size)]
    /** Name des KI-Anführers eines Dorfs. */
    val chief: String = if (seat >= 0) AI_NAMES[Random(seed xor (seat + 7L) * 0x51EDL).nextInt(AI_NAMES.size)] else AI_NAMES.shuffled(Random(seed xor 0x4B554C54L))[index % AI_NAMES.size]
    /** Wer den leeren Herzstein besetzt hat – null, solange es der alte Kult ist. */
    var founder: Founder? = null
    val name: String get() = when {
        founder != null -> tr("Freistatt von $ruler", "Free hold of $ruler")
        village -> tr("Dorf von $chief (${faction.label})", "Village of $chief (${faction.label})")
        else -> tr("Kult von $chief (${faction.label})", "Cult of $chief (${faction.label})")
    }

    val heartX = if (seat >= 0) home.x0 + Game.HEART_X else home.x0 + PvpLayout.NEUTRUM / 2
    val heartY = if (mirrored) home.y1 - 1 - Game.HEART_Y else if (seat >= 0) home.y0 + Game.HEART_Y else home.y1 - 6
    /** Richtung vom Herzstein zur Halle: sonst nach oben (−1), gespiegelt nach unten. */
    val ahead = if (mirrored) 1 else -1
    /** Felder der Halle [d] Schritte vor dem Herzstein. */
    private fun row(d: Int) = heartY + ahead * d
    val stairX = heartX + 2
    val stairY = heartY

    var state = State.HOSTILE
    /** Der Gegner hinter dem Neutrum hält mehr aus als ein Kult: Er ist dir ebenbürtig. */
    val heartMax: Float = if (mirrored) 2f * HEART_HP else HEART_HP
    var heartHp = heartMax
    /** Stärke: wächst täglich und mit jedem gegrabenen Feld, bestimmt Trupps und Abwehr. */
    var strength = 1f
    /** Seine Einheiten daheim. */
    var garrison = 3
    var dug = 0
    var digTimer = 0f
    var attackTimer = ATTACK_EVERY * (1 + index)
    /** Verteidigungsanlagen eines Marionettenkönigs (Felder) und ihre Ladezeit. */
    val towers = mutableListOf<Int>()
    private val towerCd = HashMap<Int, Float>()
    var raids = 0
    var assaultDay = -1
    var style: Style? = null
    var ruler: String? = null
    /** Loyalität dir gegenüber in Prozent (−100 … 100). Marionettenstaat unter 0: sagt sich los; Freistatt ab [JOIN_LOYALTY]: schließt sich dir an. */
    var loyalty = 100
    /** Tag des letzten Geschenks (eins pro Tag). */
    var giftDay = -1
    /** Was er von dir hält (−100 … 100); null, bis jemand fragt ([regardOf]). */
    var regard: Int? = null
    /** Tag, an dem du ihm den Krieg erklärt hast: Angreifen erst danach. */
    var pactDay = -1
    /** Hat schon einmal um Frieden gebeten. */
    var pleaded = false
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
    /** Gebiet, das dir gehört (übernommen oder nach der Vernichtung). */
    val yours: Boolean get() = state == State.ANNEXED || state == State.YOURS || state == State.RUINS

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
            garrison = if (mirrored) 6 else 4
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
        fun inHall(i: Int) = abs(i % g.W - heartX) <= HALL_SIDE && (i / g.W - heartY) * ahead in -2..HALL_UP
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
                // Im Einzelspiel lässt er dich die erste Welle in Ruhe überstehen.
                if (g.solo && g.waveIndex < (if (mirrored) 2 else 1)) attackTimer = maxOf(attackTimer, if (mirrored) 45f else 20f)
                if (attackTimer <= 0f && !g.gameOver && !g.victory) { attackTimer = raidPause(g); raid(g) }
            }
            // Der Marionettenkönig baut sein Land weiter aus und hält die Treppe.
            State.PUPPET -> { dig(g, dt) { digNext(g) }; shoot(g, dt) }
            State.TRUCE, State.ALLY -> dig(g, dt) { digNext(g) }
            // Was dir gehört, gräbt das alte Kultvolk für dich – ebenso schnell, nur wo du markierst.
            State.ANNEXED, State.YOURS, State.RUINS -> dig(g, dt) { digMarked(g) }
            // Marionette eines Mitspielers: dir feindlich, schickt seltener Trupps
            State.FOREIGN -> if (foreignKind == State.PUPPET && hallDone) {
                attackTimer -= dt
                if (attackTimer <= 0f && !g.gameOver && !g.victory) { attackTimer = raidPause(g) * FOREIGN_RAID_SLOWER; raid(g) }
            }
            else -> {}
        }
    }

    /** Mehrere Kulte wechseln sich ab: Im Mehrspieler bleibt der Druck gleich, im Einzelspiel wächst er mit ihrer Zahl. */
    private fun raidPause(g: Game): Float {
        if (village) return ATTACK_EVERY
        val n = g.npcs.count { it.hostile || (it.state == State.FOREIGN && it.foreignKind == State.PUPPET) }.coerceAtLeast(1)
        return ATTACK_EVERY * (if (g.solo) (1f + n) / 2f else n.toFloat())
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
            State.HOSTILE -> { strength += if (village) 1.4f else 1f; garrison = min(MAX_GARRISON, garrison + 1); heartHp = min(heartMax, heartHp + 40f) }
            State.PUPPET -> {
                // Was er abgibt, hängt an seiner Treue.
                val share = loyalty.coerceIn(0, 100) / 100f
                strength += 0.5f
                // Steuern: Wie viel er schickt, entscheidet allein der Marionettenkönig.
                val rate = 0.6f + Random(g.day * 7331L + index).nextFloat() * 0.8f
                val tax = (TAX_GOLD + strength * 2f) * rate * share; val stone = TAX_BASALT * rate * share
                g.gold += tax; g.basalt += stone
                if (tax >= 1f) g.log(tr("$ruler schickt Steuern: +${tax.toInt()} Gold, +${stone.toInt()} Basalt.", "$ruler sends taxes: +${tax.toInt()} gold, +${stone.toInt()} basalt."))
                fortify(g)
                when (style) {
                    Style.HANDEL -> g.gold += (15f + strength * 2f) * share
                    Style.FURCHT -> g.fear = min(100f, g.fear + 5f * share)
                    Style.HEILER -> g.heartHp = min(Balance.HEART_HP, g.heartHp + 40f * share)
                    else -> {}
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
            State.TRUCE, State.ALLY -> g.allianceDay(this)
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
        // Was schon offen liegt (Stollen), kostet keine Zeit, zählt aber zur Halle.
        var i: Int
        while (true) {
            i = plan.removeFirstOrNull() ?: return false
            if (if (village) g.tiles[i].diggable else g.tiles[i] == Tile.NEUTRUM) break
            if (!hallDone) { hallSize--; if (dug >= hallSize) { hallDone = true; furnish(g) } }
        }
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
        for (d in HALL_UP - 1 downTo 2) for (x in heartX - HALL_SIDE + 1..heartX + HALL_SIDE - 1) {
            val y = row(d)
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
        val spots = (HALL_UP - 1 downTo 1).map(::row).flatMap { y -> (heartX - HALL_SIDE + 1..heartX + HALL_SIDE - 1).map { x -> x to y } }
            .filter { (x, y) -> g.walkable(x, y) && g.rivalRoom[g.idx(x, y)] < 0 }
        if (spots.isEmpty()) return g.idx(stairX, stairY)
        val (x, y) = spots[(k * 7 + 3) % spots.size]
        return g.idx(x, y)
    }

    /** Ein Trupp: läuft aus seiner Halle durch den Stollen; ohne Stollen steigt er aus der Treppe an deinem Herzstein. */
    private fun raid(g: Game) {
        raids++
        val r = Random(raids * 7919L + dug)
        val n = (1 + strength / 2f).toInt().coerceIn(1, if (g.solo) SOLO_SQUAD else 8)
        val pool = buildList {
            add(HeroType.KNAPPE)
            if (strength >= 4f) add(HeroType.BOGEN)
            if (strength >= 6f) add(HeroType.SCHILDRITTER)
            if (strength >= 8f) add(HeroType.PRIESTERIN)
        }
        // Gegen Mauern bringt ein starker Kult das Belagerungsgerät seiner Fraktion mit.
        val train = siegeTrain((strength / 2f).toInt() - 1, g.wallCount()).take(2).toMutableList()
        val tunnel = g.npcLinked(this)
        val stairs = g.tiles[g.idx(g.stairX, g.stairY)] == Tile.TREPPE
        repeat(n) { k ->
            val h = when {
                tunnel -> Hero(pool[r.nextInt(pool.size)], stairX + 0.5f + (k % 3 - 1) * 0.3f, stairY + 0.5f - (k / 3) * 0.3f)
                stairs -> Hero(pool[r.nextInt(pool.size)], g.stairX + 0.5f, g.stairY + 0.5f)
                else -> Hero(pool[r.nextInt(pool.size)], g.gateX + 0.5f, g.gateY + 0.5f)
            }
            h.npc = true
            h.band = band
            if (mirrored) {
                // Er marschiert sichtbar aus seinem Tor – mit den Kreaturen seines Volks.
                h.x = g.foeGateX + 0.5f + (k % 3 - 1) * 0.3f; h.y = g.foeGateY + 0.5f - (k / 3) * 0.3f
                h.look = troop(k)
            }
            g.heroes += h
            g.equipSiege(h, train, faction, 1f)
        }
        if (mirrored) g.cards.addLast(Card(tr("$chief greift an", "$chief attacks"),
            tr("$n Krieger ziehen aus dem Tor hinter dem Neutrum auf dein Tor zu.", "$n warriors march from the gate beyond the Neutrum towards your gate."), CardKind.BAD, "⚔"))
        else if (tunnel) g.cards.addLast(Card(tr("Ein Trupp im Stollen", "A squad in the tunnel"),
            tr("$n Krieger von $name marschieren durch den Stollen auf deinen Herzstein zu.", "$n warriors of $name march through the tunnel towards your Heartstone."), CardKind.BAD, "⚔"))
        else g.log(tr("Ein Trupp von $name ($n) steigt aus der Treppe.", "A squad of $name ($n) climbs out of the stairs."))
    }

    /** Welche Einheit seines Volks den [k]-ten Krieger stellt: mit wachsender Stärke auch höhere Stufen. */
    private fun troop(k: Int): Body = rosterOf(faction).filter { it.tier <= 1 + (strength / 6f).toInt() }.let { it[(k + raids) % it.size] }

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

    /** Der Held verlässt dich und wird Marionettenkönig: ein Held weniger, ein verbündeter NPC mehr. */
    internal fun makePuppet(g: Game, champion: Creature): String {
        style = styleFor(champion)
        ruler = champion.name
        g.giveAway(champion)
        state = State.PUPPET
        heartHp = HEART_HP
        loyalty = 100
        repeat(2) { fortify(g) }
        return tr("${champion.name} herrscht nun über $name. Spielstil: ${style!!.label} – ${style!!.info} Er zahlt Steuern nach eigenem Ermessen, befestigt die Treppe und schickt dir zu jeder Welle Verbündete.",
            "${champion.name} now rules $name. Style: ${style!!.label} – ${style!!.info} He pays taxes as he sees fit, fortifies the stairs and sends you allies with every wave.")
    }

    /** Eine Speerschleuder mehr: abwechselnd um die Treppe und zu den nächsten Feinden hin. */
    private fun fortify(g: Game) {
        if (towers.size >= MAX_TOWERS) return
        val l = g.pvp ?: return
        fun center(r: PvpLayout.Rect) = (r.x0 + r.x1) / 2f to (r.y0 + r.y1) / 2f
        val here = center(home)
        val enemies = g.npcs.filter { it !== this && it.hostile }.map { center(it.home) } + l.rivals.map { center(l.territories[it]) }
        val foe = enemies.minByOrNull { g.dist(it.first, it.second, here.first, here.second) }
        val aim = if (towers.size % 2 == 1 && foe != null) foe else stairX + 0.5f to stairY + 0.5f
        val spot = cells(g).filter { i ->
            val x = i % g.W; val y = i / g.W
            (g.tiles[i] == Tile.FLOOR || (g.tiles[i] == Tile.NEUTRUM && l.owns(home, x + 1, y) && l.owns(home, x - 1, y) && l.owns(home, x, y + 1) && l.owns(home, x, y - 1))) &&
                g.rivalRoom[i] < 0 && g.rivalBuilding[i] < 0 && towers.none { t -> abs(t % g.W - x) + abs(t / g.W - y) < 2 } &&
                (abs(x - stairX) > 1 || abs(y - stairY) > 1)
        }.minByOrNull { g.dist(it % g.W + 0.5f, it / g.W + 0.5f, aim.first, aim.second) } ?: return
        if (g.tiles[spot] == Tile.NEUTRUM) { g.tiles[spot] = Tile.FLOOR; g.npcDug[spot] = true }
        g.rivalBuilding[spot] = BuildingType.SPEERSCHLEUDER.ordinal
        towers += spot
        g.mapVersion++
    }

    /** Die Speerschleudern des Marionettenkönigs schießen auf alles, was dir feindlich ist. */
    private fun shoot(g: Game, dt: Float) {
        for (t in towers) {
            val left = (towerCd[t] ?: 0f) - dt
            towerCd[t] = left
            if (left > 0f) continue
            val x = t % g.W + 0.5f; val y = t / g.W + 0.5f
            val h = g.heroes.filter { g.dist(it.x, it.y, x, y) <= TOWER_RANGE }.minByOrNull { g.dist(it.x, it.y, x, y) } ?: continue
            towerCd[t] = TOWER_PAUSE
            g.effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFFB39A7C.toInt(), 0.3f, missile = Missile.STEIN)
            g.hurtHero(h, TOWER_DAMAGE, DamageType.HIEB)
        }
    }

    /** Verbündete eines Marionettenstaats zur Welle; sie ziehen nach der Welle wieder ab. */
    internal fun sendAllies(g: Game) {
        val treue = when (state) { State.PUPPET -> loyalty; State.ALLY -> g.regardOf(this); else -> return }
        val body = rosterOf(faction).firstOrNull { it.tier == 1 } ?: rosterOf(faction).first()
        if (treue <= 0) return
        val full = 1 + (strength / 4f).toInt().coerceAtMost(3) + if (style == Style.HEERSCHAR) 2 else 0
        // Halbherzige Verbündete schicken weniger.
        val n = if (treue >= 50) full else (full + 1) / 2
        repeat(n) {
            val c = g.spawnCreature(body)
            c.allied = true
            if (style == Style.BOLLWERK) { c.bulwark = 1.4f; c.hp = c.maxHp }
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
        towers.clear()
        flatten(g)
        state = State.RUINS
        if (home !in g.annexed) g.annexed += home
        g.mapVersion++
        return tr("Alles ist platt gemacht: Das Land ist deins und frei bebaubar. $rooms Raumfelder und $buildings Bauten zerstört. $turned Einheiten laufen zu dir über, $slain sind vernichtet. Ausbeute ×0,4: +${gg.toInt()} Gold, +${bb.toInt()} Basalt.",
            "Everything is levelled: the land is yours and free to build on. $rooms room tiles and $buildings buildings destroyed. $turned units defect to you, $slain are wiped out. Salvage ×0.4: +${gg.toInt()} gold, +${bb.toInt()} basalt.")
    }

    internal fun decideHeart(g: Game, allow: Boolean): String {
        return if (allow) {
            state = State.VACANT
            g.annexed.remove(home)
            for (i in cells(g)) g.digMark[i] = false
            for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.HEART
            g.mapVersion++
            tr("Ein leerer Herzstein glimmt im Neutrum. Ein Held – aus den Wellen, von einem NPC oder einem Spieler – kann ihn besetzen.",
                "An empty Heartstone glows in the Neutrum. A hero – from the waves, an NPC or a player – may claim it.")
        } else {
            state = State.YOURS
            tr("Das Land bleibt deins.", "The land remains yours.")
        }
    }

    /** Macht alles platt: nur noch freier Boden. Einzig die Treppe übersteht das. */
    internal fun flatten(g: Game) {
        for (i in cells(g)) if (g.tiles[i] != Tile.TREPPE) g.tiles[i] = Tile.FLOOR
    }

    /** Neuer Stand aus dem Spielstand (Einzelspiel). */
    internal fun toJson(): JSONObject = JSONObject().apply {
        put("state", state.name); put("heart", heartHp.toDouble()); put("strength", strength.toDouble()); put("garrison", garrison)
        put("dug", dug); put("attack", attackTimer.toDouble()); put("raids", raids); put("assaultDay", assaultDay); put("giftDay", giftDay)
        put("loyalty", loyalty); regard?.let { put("regard", it) }; put("pactDay", pactDay); put("pleaded", pleaded); put("hall", hallDone); put("towers", JSONArray(towers))
        if (guards.isNotEmpty()) put("guards", JSONArray(guards.filter { it.hp > 0f }.map { JSONObject().put("t", it.type.name).put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("hp", it.hp.toDouble()).put("px", it.postX.toDouble()).put("py", it.postY.toDouble()) }))
        style?.let { put("style", it.name) }; ruler?.let { put("ruler", it) }; founder?.let { put("founder", it.name) }
    }

    /** Liest [toJson]; die Karte muss schon geladen sein. */
    internal fun readJson(g: Game, o: JSONObject) {
        state = runCatching { State.valueOf(o.getString("state")) }.getOrDefault(State.HOSTILE)
        heartHp = o.optDouble("heart", heartMax.toDouble()).toFloat().coerceIn(0f, heartMax)
        strength = o.optDouble("strength", 1.0).toFloat(); garrison = o.optInt("garrison", 3).coerceIn(0, MAX_GARRISON + 10)
        dug = o.optInt("dug"); attackTimer = o.optDouble("attack", ATTACK_EVERY.toDouble()).toFloat(); raids = o.optInt("raids")
        assaultDay = o.optInt("assaultDay", -1); giftDay = o.optInt("giftDay", -1); loyalty = o.optInt("loyalty", 100).coerceIn(-100, 100)
        hallDone = o.optBoolean("hall")
        regard = if (o.has("regard")) o.optInt("regard").coerceIn(-100, 100) else null; pactDay = o.optInt("pactDay", -1); pleaded = o.optBoolean("pleaded")
        style = Style.entries.firstOrNull { it.name == o.optString("style") }
        founder = Founder.entries.firstOrNull { it.name == o.optString("founder") }
        ruler = o.optString("ruler").ifEmpty { null }
        val mine = cells(g).toHashSet()
        guards.clear()
        o.optJSONArray("guards")?.let { a -> for (k in 0 until min(a.length(), MAX_GARRISON + 10)) {
            val e = a.optJSONObject(k) ?: continue; val t = HeroType.entries.firstOrNull { it.name == e.optString("t") } ?: continue
            fun at(k: String) = e.optDouble(k, -1.0).toFloat()
            if (listOf("x" to "y", "px" to "py").all { (x, y) -> at(x) >= 0f && at(y) >= 0f && g.inside(at(x).toInt(), at(y).toInt()) })
                guards += Guard(t, at("x"), at("y"), at("px"), at("py")).also { it.hp = at("hp").coerceIn(1f, it.maxHp) }
        } }
        towers.clear()
        o.optJSONArray("towers")?.let { a -> for (k in 0 until min(a.length(), MAX_TOWERS)) a.optInt(k, -1).let { if (it in mine) towers += it } }
        hallSize = dug + plan.take(hallSize).count { if (village) g.tiles[it].diggable else g.tiles[it] == Tile.NEUTRUM }
        plan.removeAll { if (village) !g.tiles[it].diggable else g.tiles[it] != Tile.NEUTRUM }
        if (yours && home !in g.annexed) g.annexed += home
    }

    /** Das Neutrum wird zu deinem Land: Neutrum wird Fels, der alte Herzstein Boden. */
    private fun claimLand(g: Game) {
        if (home !in g.annexed) g.annexed += home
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
        /** Größter Trupp eines Kults im Einzelspiel. */
        const val SOLO_SQUAD = 4
        /** Schlüssel der Wahl nach dem Sieg über einen Kult (siehe [npcChoice]). */
        const val CHOICE = "kult"
        /** Tägliche Steuern eines Marionettenkönigs (vor Laune, Stärke und Treue). */
        const val TAX_GOLD = 25f
        const val TAX_BASALT = 15f
        /** Seine Speerschleudern. */
        const val MAX_TOWERS = 10
        const val TOWER_RANGE = 6.5f
        const val TOWER_PAUSE = 2.2f
        const val TOWER_DAMAGE = 24f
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
            HeroType.KNAPPE, HeroType.ALDRIC, HeroType.SPRENGMEISTER, HeroType.BANNER -> Style.HEERSCHAR
            HeroType.SCHILDRITTER, HeroType.PALADIN -> Style.BOLLWERK
            HeroType.BOGEN -> Style.FURCHT
            HeroType.PRIESTERIN -> Style.HEILER
        }

        /** Spielstil eines Marionettenkönigs: nach seiner Rolle im Kampf. */
        fun styleFor(hero: Creature): Style = when (hero.body.stats.role) {
            Role.FRONT -> Style.BOLLWERK
            Role.FERN -> Style.FURCHT
            Role.STUETZE -> Style.HEILER
            Role.BELAGERER -> Style.HEERSCHAR
        }

        /** Welches Neutrum der erste NPC bezieht: gleich für alle Spieler, unabhängig von der Sicht. */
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
fun Game.npcAssaultChance(team: List<Creature>, n: Npc? = npc): Float {
    if (n == null) return 0f
    val score = team.sumOf { it.power } * 6f + 4f
    return (score / (score + n.defense())).coerceIn(0.05f, 0.95f)
}

/** Angriff über die Treppe auf den Herzstein des NPC. Einmal pro Tag, 1–5 freie Kreaturen. */
fun Game.assaultNpc(team: List<Creature>, nowMs: Long, n: Npc? = npc): String? {
    if (n == null) return tr("Hier gibt es keinen feindlichen Kult.", "There is no hostile cult here.")
    if (!n.hostile) return tr("${n.name} ist kein Feind mehr.", "${n.name} is no longer an enemy.")
    if (team.isEmpty() || team.size > 5) return tr("Ein Angriff braucht 1 bis 5 Kreaturen.", "An assault needs 1 to 5 creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    if (n.pactDay == day) return tr("Bis heute Nacht gilt der alte Pakt noch.", "The old pact still holds until tonight.")
    if (n.assaultDay == day) return tr("Heute wurde schon angegriffen.", "An assault was already made today.")
    n.assaultDay = day
    val r = Random(day * 104729L + n.dug + team.sumOf { it.id })
    val power = team.sumOf { it.power }
    if (r.nextFloat() < npcAssaultChance(team, n)) {
        val dmg = 60f + 30f * power
        n.heartHp -= dmg
        n.dealt += dmg
        n.garrison = (n.garrison - (1 + team.size / 2)).coerceAtLeast(0)
        team.forEach { it.xp += 10f }
        if (n.heartHp <= 0f) defeatNpc(n)
        else {
            cards.addLast(Card(tr("Angriff über die Treppe", "Assault via the stairs"),
                tr("Deine Kreaturen brechen in die Halle ein und schlagen auf den Herzstein: −${dmg.toInt()} (noch ${n.heartHp.toInt()}).",
                    "Your creatures break into the hall and strike the Heartstone: −${dmg.toInt()} (${n.heartHp.toInt()} left)."), CardKind.GOOD, "⚔"))
            maybePlead(n)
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
fun Game.annexNpc(nowMs: Long, n: Npc? = npc): String? {
    if (n == null) return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    cards.addLast(Card(tr("Übernommen", "Annexed"), n.annex(this, nowMs), CardKind.GOOD, "👑"))
    return null
}

/**
 * Wer Marionettenkönig werden kann: Söldnerhelden zuerst, dann deine erfahrensten Kämpfer ab Rang Veteran.
 * Der Vorbote nie – der Hauptheld bleibt bei dir bis zum Tod.
 */
fun Game.puppetHeroes(): List<Creature> = creatures
    .filter { !it.isHerald && !it.allied && it.state != CreatureState.EXPEDITION && it.state != CreatureState.FUSION && (it.mercName != null || it.level >= 1) }
    .sortedWith(compareByDescending<Creature> { it.mercName != null }.thenByDescending { it.xp })

/** Ein Held verlässt den Bund für immer. */
internal fun Game.giveAway(c: Creature) {
    creatures.remove(c)
    regroupBattalions()
}

/** Die Wahl nach dem Sieg über einen Kult: Marionettenstaat, Vernichtung oder Übernahme. */
fun Game.npcChoice(n: Npc): Choice {
    val heroes = puppetHeroes()
    val puppet = if (heroes.isEmpty()) listOf(ChoiceOption(tr("Marionettenstaat", "Puppet state"),
        tr("Braucht einen Helden als Marionettenkönig: einen Söldnerhelden oder einen Kämpfer ab Rang Veteran. Dein Vorbote bleibt bei dir.", "Needs a hero as puppet king: a mercenary hero or a fighter of Veteran rank or higher. Your herald stays with you."), "") { g -> g.puppetNpc(n, null) })
    else heroes.take(3).map { h ->
        val st = Npc.styleFor(h)
        ChoiceOption(tr("Marionettenstaat unter ${h.name}", "Puppet state under ${h.name}"),
            tr("Du verlierst ${h.name}: Er wird Marionettenkönig und dein Verbündeter. Er zahlt Steuern nach eigenem Ermessen und baut Verteidigung um die Treppe und gegen deine Feinde. Du steuerst ihn nicht. ${st.label}: ${st.info}",
                "You lose ${h.name}, who becomes puppet king and your ally, pays taxes as they see fit and builds defences around the stairs and against your enemies. You do not control them. ${st.label}: ${st.info}"), "") { g -> g.puppetNpc(n, h) }
    }
    return Choice(Npc.CHOICE, tr("Der Herzstein ist zerstört", "The Heartstone is shattered"), n.name, "vorbote",
        tr("${n.name} liegt am Boden. Was wird aus dem Neutrum? Die Treppe bleibt in jedem Fall stehen.", "${n.name} lies broken. What becomes of the Neutrum? The stairs remain in any case."),
        puppet + listOf(
            ChoiceOption(tr("Vernichtung", "Annihilation"),
                tr("Alles wird platt gemacht. Das Land wird deins und ist normal bebaubar. Du birgst das 0,4-fache von allem Zerstörten.",
                    "Everything is levelled. The land becomes yours and can be built on normally. You salvage 0.4× of everything destroyed."), "") { g -> g.destroyNpc(n) },
            ChoiceOption(tr("Übernahme", "Annexation"),
                tr("Das Land wird deins, mit allen Bauten, ${n.garrison} Einheiten und ${n.techs().size} Forschungen. Von den Völkern darf dort aber nur der ${n.faction.label} bauen.",
                    "The land becomes yours with all buildings, ${n.garrison} units and ${n.techs().size} researches. Of all peoples, only the ${n.faction.label} may build there."), "") { g -> g.annexNpc(0L, n) },
        ))
}

/** Nach dem Sieg: Marionettenstaat – kostet einen Helden, der dort Marionettenkönig wird. */
fun Game.puppetNpc(n: Npc? = npc, hero: Creature? = puppetHeroes().firstOrNull()): String? {
    if (n == null) return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    val c = hero?.takeIf { it in puppetHeroes() } ?: return tr("Du brauchst einen Söldnerhelden oder einen Veteranen als Marionettenkönig.", "You need a mercenary hero or a veteran as puppet king.")
    cards.addLast(Card(tr("Marionettenstaat", "Puppet state"), n.makePuppet(this, c), CardKind.GOOD, "🎭"))
    return null
}

/** Nach dem Sieg: Vernichtung – das Land ist sofort deins. Wer will, lässt später einen neuen Herzstein zu ([allowNpcHeart]). */
fun Game.destroyNpc(n: Npc? = npc): String? {
    if (n == null) return null
    if (n.state != Npc.State.DEFEATED) return tr("Erst muss sein Herzstein fallen.", "Its Heartstone must fall first.")
    cards.addLast(Card(tr("Vernichtung", "Annihilation"), n.destroy(this), CardKind.GOOD, "🔥"))
    return null
}

/** Nach der Vernichtung: neuen Herzstein zulassen (ja, gibt das Land zurück) oder das Land endgültig behalten (nein). */
fun Game.allowNpcHeart(allow: Boolean, n: Npc? = npc): String? {
    if (n == null) return null
    if (n.state != Npc.State.RUINS) return tr("Darüber ist schon entschieden.", "That has already been decided.")
    if (allow && n.cells(this).any { room[it] >= 0 || building[it] >= 0 || trap[it] >= 0 }) return tr("Dort steht schon etwas von dir.", "Something of yours already stands there.")
    cards.addLast(Card(if (allow) tr("Neuer Herzstein", "New Heartstone") else tr("Dein Land", "Your land"), n.decideHeart(this, allow), CardKind.INFO, "💎"))
    return null
}

/** Nach „Ja“ zum neuen Herzstein: deinen Helden (den Vorboten) als Herrscher einsetzen – ein Marionettenstaat entsteht. */
fun Game.occupyNpcHeart(n: Npc? = npc): String? {
    if (n == null) return null
    if (n.state != Npc.State.VACANT) return tr("Hier wartet kein leerer Herzstein.", "No empty Heartstone waits here.")
    val c = puppetHeroes().firstOrNull() ?: return tr("Du brauchst einen Söldnerhelden oder einen Veteranen.", "You need a mercenary hero or a veteran.")
    val st = Npc.styleFor(c)
    giveAway(c)
    cards.addLast(Card(tr("Herzstein besetzt", "Heartstone claimed"), n.occupy(this, Npc.Founder.PLAYER, c.name, st), CardKind.GOOD, "💎"))
    return null
}

/** Ein Geschenk an einen Marionettenstaat oder eine Freistatt: Gold gegen Loyalität, einmal pro Tag. */
fun Game.giftNpc(n: Npc? = npc): String? {
    if (n == null) return null
    if (n.state != Npc.State.PUPPET && n.state != Npc.State.NEUTRAL) return tr("Dort ist niemand, der Geschenke annimmt.", "No one there accepts gifts.")
    if (n.giftDay == day) return tr("Heute wurde schon ein Geschenk gebracht.", "A gift was already brought today.")
    if (gold < Npc.GIFT_GOLD) return tr("Dafür fehlt Gold (${Npc.GIFT_GOLD.toInt()}).", "Not enough gold (${Npc.GIFT_GOLD.toInt()}).")
    gold -= Npc.GIFT_GOLD
    n.giftDay = day
    n.loyalty = (n.loyalty + Npc.GIFT_LOYALTY).coerceAtMost(100)
    log(tr("Geschenk an ${n.name}: Loyalität ${n.loyalty} %.", "Gift to ${n.name}: loyalty ${n.loyalty} %."))
    return null
}
