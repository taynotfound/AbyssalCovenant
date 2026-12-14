package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.random.Random

/**
 * Der feindliche NPC im Modus „Multiplayer PvP“: ein computergesteuerter Kult, der in einem zufällig
 * gewählten Neutrum haust und allen menschlichen Spielern feindlich gesinnt ist.
 *
 * - Er hat einen eigenen Herzstein mit einer **Treppe** daneben. Aus ihr steigen seine Truppen.
 * - Er baut sein Gebiet aus: Erst gräbt er eine Halle um seinen Herzstein und richtet Räume ein, dann
 *   treibt er einen Stollen zu dir – durch Neutrum und Grenzfels bis an deine Gänge.
 * - Graben geht bei ihm [DIG_SPEED]-mal so schnell wie bei einem Wichtel.
 * - Steht der Durchbruch, schickt er regelmäßig Trupps, die mit jedem Tag stärker werden.
 *
 * Welches Neutrum er nimmt, hängt nur vom gemeinsamen Startwert ab: Alle Spieler haben denselben NPC.
 * Jedes Gerät rechnet ihn für sich – auf dich gräbt er sich bei dir, auf die anderen bei ihnen.
 */
class Npc(val home: PvpLayout.Rect) {
    val heartX = home.x0 + PvpLayout.NEUTRUM / 2
    val heartY = home.y1 - 6
    val stairX = heartX + 2
    val stairY = heartY

    /** Stärke: wächst täglich und mit jedem gegrabenen Feld, bestimmt die Größe der Trupps. */
    var strength = 1f
    var dug = 0
    var digTimer = 0f
    var attackTimer = ATTACK_EVERY * 0.6f
    var breached = false
    var raids = 0
    /** Was er als Nächstes gräbt (Feldindizes). */
    private val plan = ArrayDeque<Int>()
    private var tunnelPlanned = false
    private var hallDone = false

    fun setUp(g: Game) {
        for (y in heartY - 1..heartY + 1) for (x in heartX - 1..heartX + 1) g.tiles[g.idx(x, y)] = Tile.HEART
        g.tiles[g.idx(stairX, stairY)] = Tile.TREPPE
        // Die Halle: Ring um Ring vom Herzstein aus.
        val hall = mutableListOf<Int>()
        for (y in heartY - HALL_UP..heartY + 2) for (x in heartX - HALL_SIDE..heartX + HALL_SIDE) {
            if (!home.contains(x, y) || x == home.x0 || x == home.x1 - 1 || y == home.y0 || y == home.y1 - 1) continue
            if (g.tiles[g.idx(x, y)] == Tile.NEUTRUM) hall += g.idx(x, y)
        }
        hall.sortBy { abs(it % g.W - heartX) + abs(it / g.W - heartY) }
        plan.addAll(hall)
    }

    fun update(g: Game, dt: Float) {
        digTimer += dt
        val perTile = Balance.DIG_SECONDS / DIG_SPEED
        while (digTimer >= perTile) {
            digTimer -= perTile
            if (!digNext(g)) { digTimer = 0f; break }
        }
        if (!breached) return
        attackTimer -= dt
        if (attackTimer <= 0f && !g.gameOver && !g.victory) {
            attackTimer = ATTACK_EVERY
            raid(g)
        }
    }

    fun newDay() { strength += 1f }

    private fun digNext(g: Game): Boolean {
        if (plan.isEmpty()) {
            if (!hallDone) { hallDone = true; furnish(g) }
            if (!tunnelPlanned) { tunnelPlanned = true; planTunnel(g); return plan.isNotEmpty() }
            if (!breached) { breached = connected(g); if (breached) breakThrough(g) }
            return false
        }
        val i = plan.removeFirst()
        if (g.tiles[i] == Tile.FLOOR || g.tiles[i] == Tile.HEART || g.tiles[i] == Tile.TREPPE || g.tiles[i] == Tile.GATE) return true
        g.tiles[i] = Tile.FLOOR
        g.npcDug[i] = true
        // Was der Kult im eigenen Gebiet freilegt, ist für die Wichtel kein Auftrag mehr.
        g.digMark[i] = false
        dug++
        strength += 0.02f
        g.mapVersion++
        return true
    }

    /** Räume in der fertigen Halle – nur zum Ansehen, wie bei den Mitspielern. */
    private fun furnish(g: Game) {
        val kinds = listOf(RoomType.BRUT, RoomType.WERKSTATT, RoomType.TEMPEL)
        for (y in heartY - HALL_UP + 1..heartY - 2) for (x in heartX - HALL_SIDE + 1..heartX + HALL_SIDE - 1) {
            if (!home.contains(x, y)) continue
            val i = g.idx(x, y)
            if (g.tiles[i] != Tile.FLOOR) continue
            g.rivalRoom[i] = kinds[((x - heartX + HALL_SIDE) / 4).coerceIn(0, kinds.size - 1)].ordinal
        }
        g.mapVersion++
    }

    /**
     * Der Stollen: von der Halle waagerecht nach links bis an den Rand des eigenen Gebiets, durch den
     * Grenzfels, dann auf dem kürzesten Weg durch Fels bis an einen deiner Gänge.
     */
    private fun planTunnel(g: Game) {
        val y = heartY
        for (x in heartX - HALL_SIDE - 1 downTo Game.TW - 1) plan += g.idx(x, y)
        // Im eigenen Gebiet: Breitensuche durch Fels zum nächsten begehbaren Feld.
        val start = g.idx(Game.TW - 2, y)
        val prev = IntArray(g.W * Game.H) { -2 }
        val queue = ArrayDeque<Int>()
        prev[start] = -1; queue.add(start)
        var goal = -1
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val x = i % g.W; val yy = i / g.W
            if (g.walkable(i)) { goal = i; break }
            for ((dx, dy) in Lichtwacht.NEIGHBORS) {
                val nx = x + dx; val ny = yy + dy
                if (nx !in 1 until Game.TW - 1 || ny !in 1 until Game.H - 1) continue
                val n = g.idx(nx, ny)
                if (prev[n] != -2 || g.tiles[n] == Tile.HEART) continue
                prev[n] = i; queue.add(n)
            }
        }
        if (goal < 0) return
        val path = mutableListOf<Int>()
        var k = prev[goal]
        while (k >= 0) { path += k; k = prev[k] }
        plan.addAll(path.reversed())
    }

    private fun connected(g: Game): Boolean {
        val f = FloatArray(g.W * Game.H)
        g.lichtwacht.field(g, 0f, f)
        return f[g.idx(stairX, stairY)] < Float.MAX_VALUE
    }

    private fun breakThrough(g: Game) {
        g.log(tr("Der feindliche Kult hat sich zu dir durchgegraben!", "The hostile cult has dug its way through to you!"))
        g.cards.addLast(Card(tr("Durchbruch!", "Breakthrough!"),
            tr("Der Kult aus dem Neutrum hat einen Stollen bis in deinen Berg getrieben. Ab jetzt steigen seine Trupps aus seiner Treppe und marschieren zu deinem Herzstein.",
                "The cult from the Neutrum has driven a tunnel into your mountain. From now on its squads climb out of its stairs and march on your Heartstone."),
            CardKind.BAD, "⛏"))
    }

    /** Ein Trupp aus seiner Treppe: Frontkämpfer zuerst, ab Stärke 4 mit Fernkampf, ab 8 mit Heilerin. */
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
        repeat(n) {
            val h = Hero(pool[r.nextInt(pool.size)], stairX + 0.5f, stairY + 0.5f)
            h.npc = true
            g.heroes += h
        }
        g.log(tr("Ein Trupp des feindlichen Kults ($n) steigt aus seiner Treppe.", "A squad of the hostile cult ($n) climbs out of its stairs."))
    }

    companion object {
        /** Grabgeschwindigkeit des NPC im Vergleich zu einem Wichtel. */
        const val DIG_SPEED = 1.3f
        const val ATTACK_EVERY = 150f
        const val HALL_SIDE = 5
        const val HALL_UP = 6

        /** Welches Neutrum der NPC bezieht: gleich für alle Spieler, unabhängig von der Sicht. */
        fun homeOf(layout: PvpLayout, seed: Long): PvpLayout.Rect {
            val all = layout.neutraBySeat()
            val pick = Random(seed xor 0x4E5043L).nextInt(all.size)
            return all[pick]
        }
    }
}
