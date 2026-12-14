package de.taymaerz.abyssal.core

/**
 * Karte im Modus „Multiplayer PvP“. Jeder Spieler sieht sie aus seiner Sicht, das eigene Gebiet links:
 *
 *     [ eigenes Gebiet ][ Neutrum ][ Gebiet Mitspieler 1 ][ Neutrum ][ Gebiet Mitspieler 2 ][ Neutrum ] …
 *
 * Jedes Gebiet ist so groß wie die normale Karte ([Game.TW] × [Game.H]), jedes Neutrum
 * [NEUTRUM] × [NEUTRUM] Felder, mittig zur Kartenhöhe. Ein Neutrum lässt sich weder abbauen noch
 * bebauen, fremde Gebiete gehören den Mitspielern.
 *
 * Pro Spieler kommt ein Gebiet und ein Neutrum dazu; ab zwei Spielern wird die Zahl der Neutren
 * mal 1,5 genommen und abgerundet ([neutrumCount]: 2 Spieler → 3, 3 → 4, 4 → 6). Die zusätzlichen Neutren liegen hinter den
 * Gebieten der ersten Sitzplätze – nach Sitz, nicht nach Sicht, damit alle dieselbe Karte haben.
 */
class PvpLayout(val players: Int, val seat: Int = 0) {
    init { require(players in 1..MAX_PLAYERS && seat in 0 until players) }

    data class Rect(val x0: Int, val y0: Int, val x1: Int, val y1: Int) {
        fun contains(x: Int, y: Int) = x in x0 until x1 && y in y0 until y1
    }

    /** Wie viele Neutren hinter dem Gebiet von Sitz [s] liegen. */
    fun gapAfterSeat(s: Int) = 1 + if (s < neutrumCount(players) - players) 1 else 0

    private val starts = IntArray(players)
    val neutra: List<Rect>
    /** Die Neutren hinter dem Gebiet [k] (aus eigener Sicht). */
    private val gaps: List<List<Rect>>
    val width: Int

    init {
        val per = mutableListOf<List<Rect>>()
        var x = 0
        val y0 = (Game.H - NEUTRUM) / 2
        for (k in 0 until players) {
            starts[k] = x
            x += Game.TW
            per += List(gapAfterSeat(seatOf(k))) { Rect(x, y0, x + NEUTRUM, y0 + NEUTRUM).also { x += NEUTRUM } }
        }
        gaps = per
        neutra = per.flatten()
        width = x
    }

    /** Linker Rand des Gebiets [k] (0 = das eigene, 1… = die Mitspieler in Sitzreihenfolge nach einem selbst). */
    fun territoryX(k: Int) = starts[k]

    /** Wem ein Feld gehört. */
    fun zone(x: Int, y: Int): Zone {
        if (x < 0 || x >= width || y < 0 || y >= Game.H) return Zone.NONE
        val k = territoryAt(x)
        if (k == 0) return Zone.OWN
        if (k > 0) return Zone.RIVAL
        return if (neutra.any { it.contains(x, y) }) Zone.NEUTRUM else Zone.NONE
    }

    private fun territoryAt(x: Int): Int = starts.indexOfFirst { x in it until it + Game.TW }

    /** Welches Gebiet (1…) ein Feld eines Mitspielers ist, sonst -1. */
    fun rivalAt(x: Int, y: Int): Int = if (zone(x, y) == Zone.RIVAL) territoryAt(x) else -1

    /** Sitzplatz des Gebiets [k] aus Sicht dieses Spielers. */
    fun seatOf(k: Int) = (seat + k) % players

    /** Alle Neutren nach Sitz geordnet (Sitz 0 zuerst) – für jeden Spieler dieselbe Reihenfolge. */
    fun neutraBySeat(): List<Rect> = (0 until players).flatMap { gaps[territoryOfSeat(it)] }

    /** Welches Gebiet (aus eigener Sicht) zu Sitz [s] gehört. */
    fun territoryOfSeat(s: Int) = ((s - seat) % players + players) % players

    enum class Zone { OWN, NEUTRUM, RIVAL, NONE }

    companion object {
        /** Seitenlänge eines Neutrums. */
        const val NEUTRUM = 28
        const val MAX_PLAYERS = 4

        /** Ein Neutrum je Spieler, ab zwei Spielern mal 1,5 und abgerundet: 2 → 3, 3 → 4, 4 → 6. */
        fun neutrumCount(players: Int) = if (players >= 2) players * 3 / 2 else players

        /** Ein Gebiet als kurzer Text: Felder, Räume, Bauten – für den Abgleich mit den Mitspielern. */
        fun pack(g: Game): String {
            val sb = StringBuilder(Game.TW * Game.H * 3 + 2)
            for (y in 0 until Game.H) for (x in 0 until Game.TW) sb.append(g.tiles[g.idx(x, y)].ordinal)
            sb.append('|')
            for (y in 0 until Game.H) for (x in 0 until Game.TW) sb.append(code(g.room[g.idx(x, y)]))
            sb.append('|')
            for (y in 0 until Game.H) for (x in 0 until Game.TW) sb.append(code(g.building[g.idx(x, y)]))
            return sb.toString()
        }

        /** Legt das Gebiet eines Mitspielers ([pack]) an die Stelle [k] der eigenen Karte. */
        fun unpack(g: Game, k: Int, packed: String): Boolean {
            val l = g.pvp ?: return false
            if (k !in 1 until l.players) return false
            val parts = packed.split('|')
            val n = Game.TW * Game.H
            if (parts.size != 3 || parts.any { it.length != n }) return false
            val ox = l.territoryX(k)
            for (j in 0 until n) {
                val i = g.idx(ox + j % Game.TW, j / Game.TW)
                val t = parts[0][j].digitToIntOrNull()?.let { Tile.entries.getOrNull(it) } ?: return false
                // Ein Mitspieler kann sein Gebiet nicht zum Neutrum machen; der Stollen des Kults bleibt offen.
                g.tiles[i] = if (g.npcDug[i]) Tile.FLOOR else if (t == Tile.NEUTRUM) Tile.HARD else t
                g.rivalRoom[i] = decode(parts[1][j], RoomType.entries.size)
                g.rivalBuilding[i] = decode(parts[2][j], BuildingType.entries.size)
            }
            g.mapVersion++
            return true
        }

        private const val DIGITS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        private fun code(v: Int) = if (v < 0 || v >= DIGITS.length) '.' else DIGITS[v]
        private fun decode(c: Char, count: Int): Int = DIGITS.indexOf(c).takeIf { it in 0 until count } ?: -1
    }
}
