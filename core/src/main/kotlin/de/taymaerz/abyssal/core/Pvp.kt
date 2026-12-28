package de.taymaerz.abyssal.core

import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Karte im Modus „Multiplayer PvP“ – für alle Spieler dieselbe, aus dem gemeinsamen Startwert:
 *
 * - Jeder Spieler hat ein **Gebiet** mit so vielen Feldern wie die normale Karte ([Game.TW] × [Game.TH]),
 *   jedes **Neutrum** [NEUTRUM] × [NEUTRUM] Felder. Die Umrisse sind **frei geformt**: Ausbuchtungen hier,
 *   Einbuchtungen dort, die Felderzahl bleibt gleich.
 * - Zwischen je zwei Zonen liegt **Niemandsland**, mindestens [BAND] Felder breit. Ist alles gelegt, umschließt ein
 *   Quadrat aus Niemandsland die ganze Karte, und alles Freie darin wird ebenfalls Niemandsland.
 * - Pro Spieler kommt ein Gebiet und ein Neutrum dazu; ab zwei Spielern wird die Zahl der Neutren mal 1,5 genommen
 *   und abgerundet ([neutrumCount]: 2 Spieler → 3, 3 → 4, 4 → 6).
 *
 * Die Zonen liegen in einem Raster, abwechselnd Gebiet und Neutrum (nach Sitz), so grenzt jedes Gebiet an Neutren.
 */
class PvpLayout(val players: Int, val seat: Int = 0, seed: Long = 0L) {
    init { require(players in 1..MAX_PLAYERS && seat in 0 until players) }

    /** Kernrechteck einer Zone; [id] ist ihre Kennung in der Zonenkarte. */
    data class Rect(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val id: Int = -1) {
        fun contains(x: Int, y: Int) = x in x0 until x1 && y in y0 until y1
    }

    /** Seitenlänge der quadratischen Karte. */
    val size: Int
    val width: Int get() = size
    val height: Int get() = size
    /** Gebiete nach Sitz. */
    val territories: List<Rect>
    /** Alle Neutren (gleiche Reihenfolge für alle Spieler). */
    val neutra: List<Rect>
    /** Zonenkarte: [NIEMAND], Sitz 0… für Gebiete, [NEUTRUM_ID] + j für Neutren. */
    private val mask: IntArray

    init {
        val n = neutrumCount(players)
        // Reihenfolge im Raster: Gebiet, Neutrum, Gebiet, Neutrum, … übrige Neutren hinten an.
        val order = mutableListOf<Int>()
        // Wer welchen Platz im Raster bekommt und wie die Neutren verteilt sind, wird je Partie ausgelost.
        val shuffle = Random(seed xor 0x5EA75L)
        val seats = (0 until players).shuffled(shuffle)
        val ns = (0 until n).shuffled(shuffle)
        for ((k, s) in seats.withIndex()) { order += s; if (k < n) order += NEUTRUM_ID + ns[k] }
        for (k in players until n) order += NEUTRUM_ID + ns[k]
        val cols = ceil(sqrt(order.size.toDouble())).toInt().coerceAtLeast(1)
        val rows = (order.size + cols - 1) / cols
        val cw = NEUTRUM + SPACING; val ch = Game.TH + SPACING
        size = maxOf(cols * cw, rows * ch) + 2 * MARGIN
        val gx = (size - cols * cw) / 2; val gy = (size - rows * ch) / 2
        val rects = HashMap<Int, Rect>()
        for ((k, id) in order.withIndex()) {
            val cx = gx + (k % cols) * cw + cw / 2; val cy = gy + (k / cols) * ch + ch / 2
            val (w, h) = if (id >= NEUTRUM_ID) NEUTRUM to NEUTRUM else Game.TW to Game.TH
            rects[id] = Rect(cx - w / 2, cy - h / 2, cx - w / 2 + w, cy - h / 2 + h, id)
        }
        territories = (0 until players).map { rects.getValue(it) }
        neutra = (0 until n).map { rects.getValue(NEUTRUM_ID + it) }
        mask = IntArray(size * size) { NIEMAND }
        val r = Random(seed xor 0x5A0E5L)
        for (rect in territories + neutra) shape(rect, r)
    }

    /** Formt eine Zone frei: Buchten nach außen und innen, am Ende genau so viele Felder wie das Rechteck. */
    private fun shape(rect: Rect, r: Random) {
        val id = rect.id
        val target = (rect.x1 - rect.x0) * (rect.y1 - rect.y0)
        for (y in rect.y0 until rect.y1) for (x in rect.x0 until rect.x1) mask[y * size + x] = id
        val territory = id < NEUTRUM_ID
        // Was wegfallen darf: nur der äußere Saum – beim Gebiet nie die obere Reihe (Tor, Gang) und nie der Herzbereich.
        fun removable(x: Int, y: Int): Boolean {
            if (!rect.contains(x, y)) return true
            val lx = x - rect.x0; val ly = y - rect.y0
            val w = rect.x1 - rect.x0; val h = rect.y1 - rect.y0
            val edge = lx < 2 || ly < 2 || lx >= w - 2 || ly >= h - 2
            if (!edge) return false
            if (territory) return ly >= 2 && ly < h - 1 && (lx < 2 || lx >= w - 2) || ly == h - 1 && (lx < 8 || lx > 18)
            return true
        }
        fun inReach(x: Int, y: Int) = x >= rect.x0 - BULGE && y >= rect.y0 - BULGE && x < rect.x1 + BULGE && y < rect.y1 + BULGE &&
            x in 1 until size - 1 && y in 1 until size - 1
        var count = target
        repeat(10 + r.nextInt(6)) {
            // Punkt auf dem Rand, dann eine runde Bucht hinein oder hinaus.
            val side = r.nextInt(4)
            val (px, py) = when (side) {
                0 -> rect.x0 + r.nextInt(rect.x1 - rect.x0) to rect.y0
                1 -> rect.x0 + r.nextInt(rect.x1 - rect.x0) to rect.y1 - 1
                2 -> rect.x0 to rect.y0 + r.nextInt(rect.y1 - rect.y0)
                else -> rect.x1 - 1 to rect.y0 + r.nextInt(rect.y1 - rect.y0)
            }
            val grow = r.nextBoolean()
            val rad = 2 + r.nextInt(2)
            for (dy in -rad..rad) for (dx in -rad..rad) {
                if (dx * dx + dy * dy > rad * rad) continue
                val x = px + dx; val y = py + dy
                if (!inReach(x, y)) continue
                val i = y * size + x
                if (grow && mask[i] == NIEMAND && !rect.contains(x, y)) { mask[i] = id; count++ }
                else if (!grow && mask[i] == id && removable(x, y)) { mask[i] = NIEMAND; count-- }
            }
        }
        // Nur die zusammenhängende Hauptfläche bleibt (vom Kern aus erreichbar), abgetrennte Streifen fallen weg.
        fun keepMain() {
            val start = (rect.y0 + (rect.y1 - rect.y0) / 2) * size + rect.x0 + (rect.x1 - rect.x0) / 2
            val seen = HashSet<Int>(); val q = ArrayDeque(listOf(start)); seen += start
            while (q.isNotEmpty()) {
                val i = q.removeFirst()
                for (j in intArrayOf(i + 1, i - 1, i + size, i - size)) if (j in mask.indices && mask[j] == id && seen.add(j)) q += j
            }
            for (y in rect.y0 - BULGE until rect.y1 + BULGE) for (x in rect.x0 - BULGE until rect.x1 + BULGE) {
                if (!inReach(x, y)) continue
                val i = y * size + x
                if (mask[i] == id && i !in seen) { mask[i] = NIEMAND; count-- }
            }
        }
        keepMain()
        // Glätten: Splitter weg, Löcher zu – so bleibt der Umriss eine geschlossene Form.
        fun zn(x: Int, y: Int) = listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).count { (a, b) -> mask[b * size + a] == id }
        repeat(3) {
            for (y in rect.y0 - BULGE until rect.y1 + BULGE) for (x in rect.x0 - BULGE until rect.x1 + BULGE) {
                if (!inReach(x, y)) continue
                val i = y * size + x
                val nb = zn(x, y)
                if (mask[i] == id && nb <= 1 && removable(x, y)) { mask[i] = NIEMAND; count-- }
                else if (mask[i] == NIEMAND && nb >= 3) { mask[i] = id; count++ }
            }
        }
        // Genau ausgleichen: Randfelder dazu oder weg – immer dort, wo ein weiches Rauschen am höchsten (dazu) oder
        // am niedrigsten (weg) ist. So wachsen und schrumpfen ganze Buchten statt einzelner Zacken.
        val ns = r.nextInt()
        fun pri(x: Int, y: Int) = Biome.noise(x * 0.22f, y * 0.22f, ns)
        fun balance() {
        var guard = 0
        while (count != target && guard++ < 2_000) {
            var best = -1; var bestV = 0f
            for (y in rect.y0 - BULGE until rect.y1 + BULGE) for (x in rect.x0 - BULGE until rect.x1 + BULGE) {
                if (!inReach(x, y)) continue
                val i = y * size + x
                val nb = zn(x, y)
                if (count < target && mask[i] == NIEMAND && nb >= 2) {
                    val v = pri(x, y) + nb * 0.3f
                    if (best < 0 || v > bestV) { best = i; bestV = v }
                } else if (count > target && mask[i] == id && removable(x, y) && nb in 2..3) {
                    val v = -pri(x, y) + (4 - nb) * 0.3f
                    if (best < 0 || v > bestV) { best = i; bestV = v }
                }
            }
            if (best < 0) break
            if (count < target) { mask[best] = id; count++ } else { mask[best] = NIEMAND; count-- }
        }
        }
        // Abwechselnd ausgleichen und Abgetrenntes entfernen, bis die Form zusammenhängt und die Zahl stimmt.
        repeat(6) { balance(); keepMain() }
        balance()
    }

    /** Kennung der Zone eines Felds ([NIEMAND] für Niemandsland, [OUTSIDE] außerhalb). */
    fun zoneId(x: Int, y: Int): Int = if (x !in 0 until size || y !in 0 until size) OUTSIDE else mask[y * size + x]

    fun owns(rect: Rect, x: Int, y: Int) = zoneId(x, y) == rect.id

    /** Wem ein Feld gehört. */
    fun zone(x: Int, y: Int): Zone {
        val id = zoneId(x, y)
        return when {
            id == OUTSIDE -> Zone.NONE
            id == NIEMAND -> Zone.NIEMANDSLAND
            id >= NEUTRUM_ID -> Zone.NEUTRUM
            id == seat -> Zone.OWN
            else -> Zone.RIVAL
        }
    }

    /** Sitz des Mitspielers, dem ein Feld gehört, sonst -1. */
    fun rivalAt(x: Int, y: Int): Int = if (zone(x, y) == Zone.RIVAL) zoneId(x, y) else -1

    /** Das eigene Gebiet (Kernrechteck). */
    val own: Rect get() = territories[seat]

    /** Die Sitze der Mitspieler. */
    val rivals: List<Int> get() = (0 until players).filter { it != seat }

    /** Alle Neutren in fester Reihenfolge – für jeden Spieler dieselbe. */
    fun neutraBySeat(): List<Rect> = neutra

    enum class Zone { OWN, NEUTRUM, RIVAL, NIEMANDSLAND, NONE }

    companion object {
        /** Seitenlänge eines Neutrums. */
        const val NEUTRUM = 28
        const val MAX_PLAYERS = 4
        /** Mindestbreite des Niemandslands zwischen zwei Zonen. */
        const val BAND = 5
        /** Wie weit eine Zone über ihr Rechteck hinaus- oder hineinwächst. */
        const val BULGE = 3
        /** Abstand der Kernrechtecke: Band plus beide Buchten. */
        const val SPACING = BAND + 2 * BULGE
        /** Rand um die Raster-Zellen: so bleibt der äußere Ring aus Niemandsland mindestens [BAND] breit. */
        const val MARGIN = BAND + BULGE + 1 - SPACING / 2 + 1
        const val NIEMAND = -1
        const val OUTSIDE = -2
        const val NEUTRUM_ID = 100

        /** Ein Neutrum je Spieler, ab zwei Spielern mal 1,5 und abgerundet: 2 → 3, 3 → 4, 4 → 6. */
        fun neutrumCount(players: Int) = if (players >= 2) players * 3 / 2 else players

        /** Ein Gebiet als kurzer Text: Felder, Räume, Bauten – für den Abgleich mit den Mitspielern. */
        fun pack(g: Game): String {
            val l = g.pvp ?: return ""
            val t = l.own
            val sb = StringBuilder(cells(l, t).size * 3 + 2)
            val cs = cells(l, t)
            for (i in cs) sb.append(g.tiles[i].ordinal.toString(36))
            sb.append('|')
            for (i in cs) sb.append(code(g.room[i]))
            sb.append('|')
            for (i in cs) sb.append(code(g.building[i]))
            // Straßen und Niemandsland kamen später dazu: ältere Fassungen lesen nur die ersten drei Teile.
            sb.append('|').append(g.packRoads(cs))
            sb.append('|').append(g.packNoMansLand())
            return sb.toString()
        }

        /** Felder einer Zone in fester Reihenfolge (zeilenweise im erweiterten Rechteck). */
        fun cells(l: PvpLayout, r: Rect): List<Int> {
            val out = ArrayList<Int>((r.x1 - r.x0 + 2 * BULGE) * (r.y1 - r.y0 + 2 * BULGE))
            for (y in r.y0 - BULGE until r.y1 + BULGE) for (x in r.x0 - BULGE until r.x1 + BULGE) if (l.owns(r, x, y)) out += y * l.size + x
            return out
        }

        /** Legt das Gebiet des Mitspielers auf Sitz [s] ([pack]) auf die eigene Karte. */
        fun unpack(g: Game, s: Int, packed: String): Boolean {
            val l = g.pvp ?: return false
            if (s !in 0 until l.players || s == l.seat) return false
            val parts = packed.split('|')
            val cs = cells(l, l.territories[s])
            if (parts.size < 3 || parts.take(3).any { it.length != cs.size }) return false
            val roads = parts.getOrNull(3)?.takeIf { it.length == cs.size }
            for ((j, i) in cs.withIndex()) {
                val t = parts[0][j].digitToIntOrNull(36)?.let { Tile.entries.getOrNull(it) } ?: return false
                // Ein Mitspieler kann sein Gebiet nicht zum Neutrum machen; der Stollen des Kults bleibt offen.
                g.tiles[i] = if (g.npcDug[i]) Tile.FLOOR else if (t == Tile.NEUTRUM) Tile.HARD else t
                g.rivalRoom[i] = decode(parts[1][j], RoomType.entries.size)
                g.rivalBuilding[i] = decode(parts[2][j], BuildingType.entries.size)
                if (roads != null) g.road[i] = roads[j] == '1'
            }
            parts.getOrNull(4)?.let { g.unpackNoMansLand(it) }
            g.mapVersion++
            return true
        }

        /** 62 Buchstaben und Ziffern, dahinter Zeichen für weitere Bauten (ohne '.' und '|'). Ältere Fassungen lesen sie als leer. */
        private const val DIGITS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!#$%&()*+,-/:;<=>?@[]^_{}~"
        /** So viele Bau- und Raumarten kann ein Gebiet übertragen. */
        const val MAX_KINDS = 88
        private fun code(v: Int) = if (v < 0 || v >= DIGITS.length) '.' else DIGITS[v]
        private fun decode(c: Char, count: Int): Int = DIGITS.indexOf(c).takeIf { it in 0 until count } ?: -1
    }
}
