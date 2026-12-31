package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Feinzeichnung: macht aus einem Bild in Kunstpixeln eines mit doppelter Auflösung.
 * Rundungen werden geglättet, die Kontur wird innen farbig, Licht fällt immer von links oben,
 * und je nach Farbreihe bekommt die Fläche Falten, Maserung oder Glanz.
 * Gerechnet wird mit denselben Zeichen wie im Quellbild, darum passen alle Posen und Umfärbungen von selbst.
 */
internal object FineArt {
    private const val METAL = "mMaA"
    private const val GRAIN = "tTeELlSsKD"
    private const val SKIN = "nNFw"
    /** Leuchtet von selbst: bekommt weder Schatten noch Falten. */
    private const val GLOW = "yvI"

    private const val EYES = "yRjWO"
    private fun eye(at: (Int, Int) -> Char, ch: Char, x: Int, y: Int): Boolean {
        val l = x - x % 2; val t = y - y % 2
        return at(l - 1, t) != ch && at(l + 2, t) != ch && at(l, t - 1) != ch && at(l, t + 2) != ch && at(l, t) == ch && at(l + 1, t + 1) == ch
    }

    private fun mix(a: Int, b: Int, t: Float) = Renderer.lerpColor(a, b, t)
    private fun col(ch: Char) = Sprites.PALETTE[ch] ?: Color.TRANSPARENT
    /** Weiß wird im Schatten kühl, nicht gelblich. */
    private fun lite(ch: Char) = Sprites.LIGHTER[ch]?.let { col(it) } ?: mix(col(ch), Color.WHITE, 0.3f)
    private fun dark(ch: Char) = if (ch == 'W') Color.rgb(176, 186, 214) else Sprites.DARKER[ch]?.let { col(it) } ?: mix(col(ch), Color.BLACK, 0.4f)

    /** Ecken nach dem Scale2x-Verfahren runden: jedes Zeichen wird zu 2 × 2, Treppenstufen werden halbiert. */
    fun smooth(g: Array<CharArray>): Array<CharArray> {
        val h = g.size; val w = g.maxOf { it.size }
        fun at(x: Int, y: Int) = if (y in 0 until h) g[y].getOrElse(x) { '.' } else '.'
        val out = Array(h * 2) { CharArray(w * 2) { '.' } }
        for (y in 0 until h) for (x in 0 until w) {
            val p = at(x, y); val a = at(x, y - 1); val b = at(x + 1, y); val c = at(x - 1, y); val d = at(x, y + 1)
            var e0 = p; var e1 = p; var e2 = p; var e3 = p
            if (a != d && c != b) {
                if (c == a) e0 = a
                if (a == b) e1 = b
                if (c == d) e2 = c
                if (d == b) e3 = d
            }
            out[y * 2][x * 2] = e0; out[y * 2][x * 2 + 1] = e1; out[y * 2 + 1][x * 2] = e2; out[y * 2 + 1][x * 2 + 1] = e3
        }
        return out
    }

    fun render(g: Array<CharArray>): Bitmap {
        val f = smooth(g); val h = f.size; val w = f[0].size
        fun coarse(x: Int, y: Int) = if (y in g.indices) g[y].getOrElse(x) { '.' } else '.'
        fun at(x: Int, y: Int) = if (y in 0 until h && x in 0 until w) f[y][x] else '.'
        val top = f.indexOfFirst { r -> r.any { it != '.' } }.coerceAtLeast(0); val bot = f.indexOfLast { r -> r.any { it != '.' } }.coerceAtLeast(top + 1)
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val ch = f[y][x]
            if (ch == '.') continue
            px[y * w + x] = if (ch == 'k') line(::at, ::coarse, x, y) else fill(::at, ch, x, y, (y - top) / (bot - top).toFloat())
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Konturen: außen schwarz, die innere Hälfte ein sehr dunkler Ton der Farbe daneben. Augen bekommen einen Lichtpunkt. */
    private fun line(at: (Int, Int) -> Char, coarse: (Int, Int) -> Char, x: Int, y: Int): Int {
        val black = col('k'); val cx = x / 2; val cy = y / 2
        val sides = charArrayOf(coarse(cx - 1, cy), coarse(cx + 1, cy), coarse(cx, cy - 1), coarse(cx, cy + 1))
        if (coarse(cx, cy) == 'k' && sides.none { it == 'k' || it == '.' } && (sides[0] in SKIN || sides[1] in SKIN))
            return if (x % 2 == 0 && y % 2 == 0) mix(black, Color.WHITE, 0.72f) else black
        for (dy in -1..1) for (dx in -1..1) if (at(x + dx, y + dy) == '.') return black
        val near = charArrayOf(at(x, y + 1), at(x + 1, y), at(x, y - 1), at(x - 1, y)).firstOrNull { it != 'k' && it != '.' } ?: return black
        return mix(dark(near), black, 0.62f)
    }

    private fun fill(at: (Int, Int) -> Char, ch: Char, x: Int, y: Int, down: Float): Int {
        var c = col(ch)
        // Ein einzelner heller Kunstpixel im Gesicht ist ein Auge: oben links ein Glanzpunkt, unten rechts dunkler.
        if (ch in EYES && down < 0.6f && eye(at, ch, x, y))
            return if (x % 2 == 0 && y % 2 == 0) mix(c, Color.WHITE, 0.75f) else if (x % 2 == 1 && y % 2 == 1) mix(c, dark(ch), 0.6f) else c
        if (ch in GLOW) return c
        fun edge(q: Char) = q == 'k' || q == '.'
        val u = edge(at(x, y - 1)); val l = edge(at(x - 1, y)); val d = edge(at(x, y + 1)); val r = edge(at(x + 1, y))
        when {
            u && !d -> c = mix(c, lite(ch), if (l) 0.7f else 0.5f)
            d && !u -> c = mix(c, dark(ch), if (r) 0.7f else 0.5f)
            l && !r -> c = mix(c, lite(ch), 0.32f)
            r && !l -> c = mix(c, dark(ch), 0.42f)
            // Innen, wo ringsum dieselbe Farbe liegt: Material.
            at(x - 1, y) == ch && at(x + 1, y) == ch && at(x, y - 1) == ch && at(x, y + 1) == ch -> when (ch) {
                in METAL -> if ((x + y) % 11 == 0) c = mix(c, lite(ch), 0.4f) else if ((x + y) % 11 == 1) c = mix(c, dark(ch), 0.14f)
                in GRAIN -> if (y % 3 == 0 && (x * 7 + y * 13) % 5 > 1) c = mix(c, dark(ch), 0.28f)
                in SKIN -> {}
                else -> when ((x + y / 5) % 6) { 0 -> c = mix(c, dark(ch), 0.26f); 1 -> c = mix(c, lite(ch), 0.16f) }
            }
        }
        // Nach unten wird es dunkler, wie unter Fackeln an der Decke.
        return if (down < 0.35f) c else mix(c, Color.rgb(20, 12, 24), (down - 0.35f) * 0.28f)
    }
}
