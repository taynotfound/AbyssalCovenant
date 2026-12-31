package de.taymaerz.abyssal

import android.graphics.Color
import de.taymaerz.abyssal.core.DamageType
import de.taymaerz.abyssal.core.Effect
import de.taymaerz.abyssal.core.Missile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Geschosse und Einschläge: Jede Schadensart fliegt und trifft anders, erkennbar an Form und Farbe.
 * Gezeichnet wird in Kunstpixeln über [px] (Feldkoordinaten, Farbe, Kantenlänge) und [spr] (Bild mittig).
 */
internal class Missiles(private val p: Float, private val px: (Float, Float, Int, Int) -> Unit, private val spr: (String, Float, Float) -> Unit) {
    enum class Look { PFEIL, SPEER, STEIN, WASSER, FEUER, DUNKEL, FROST, GIFT, BLITZ, HEILIG, SCHALL, HIEB, STICH, WUCHT }

    companion object {
        /** Ab dieser Entfernung fliegt etwas, darunter wird zugeschlagen. */
        const val FAR = 1.6f
        private fun h(v: Long) = v.toInt()
        private val WHITE = h(0xFFFFFFFF); private val ICE = h(0xFFB8ECFF); private val COLD = h(0xFF58B0E8); private val SLIME = h(0xFF80E040); private val MOSS = h(0xFF3E8A28)
        private val VOLT = h(0xFFFFF060); private val AMP = h(0xFFB0A0FF); private val HALO = h(0xFFFFE8A0); private val GOLD = h(0xFFFFC040); private val NOTE = h(0xFFFF90D0)
        private val VOID = h(0xFFB060FF); private val INK = h(0xFF5A2890); private val EMBER = h(0xFFFF8030); private val ASH = h(0xFF9A3A18); private val DROP = h(0xFF60C0E0)
        private val STEEL = h(0xFFD8DCE4); private val WOOD = h(0xFF8A5E34); private val STONE = h(0xFFB0A898); private val SHADE = h(0xFF6E665C); private val DUST = h(0xFFD0A070)

        fun far(e: Effect) = hypot(e.x2 - e.x, e.y2 - e.y) > FAR

        fun look(e: Effect): Look {
            val far = far(e)
            when (e.missile) { Missile.SPEER -> return if (far) Look.SPEER else Look.STICH; Missile.STEIN -> return if (far) Look.STEIN else Look.WUCHT; Missile.WASSER -> return Look.WASSER; null -> {} }
            val r = Color.red(e.color); val g = Color.green(e.color); val b = Color.blue(e.color)
            return when (e.type ?: DamageType.entries.firstOrNull { it.color == e.color }) {
                DamageType.HIEB -> if (far) Look.PFEIL else Look.HIEB
                DamageType.STICH -> if (far) Look.PFEIL else Look.STICH
                DamageType.WUCHT -> if (far) Look.STEIN else Look.WUCHT
                DamageType.FEUER -> Look.FEUER; DamageType.DUNKEL -> Look.DUNKEL; DamageType.FROST -> Look.FROST; DamageType.GIFT -> Look.GIFT
                DamageType.BLITZ -> Look.BLITZ; DamageType.HEILIG -> Look.HEILIG; DamageType.SCHALL -> Look.SCHALL
                // Ohne Angabe: Helles sind Pfeile, Rotes ist Feuer, alles übrige Magie.
                null -> when { r > 190 && g > 190 && b > 150 -> if (far) Look.PFEIL else Look.HIEB; r > 130 && b < 120 -> Look.FEUER; b > 180 && g > 170 -> Look.FROST; g > r && g > b -> Look.GIFT; else -> Look.DUNKEL }
            }
        }

        /** Farbe des Lichts, das ein Geschoss wirft; null heißt: es leuchtet nicht. */
        fun glow(l: Look): Int? = when (l) { Look.FEUER -> EMBER; Look.DUNKEL -> VOID; Look.FROST -> ICE; Look.BLITZ -> VOLT; Look.HEILIG -> HALO; Look.GIFT -> SLIME; else -> null }

        /** Farbe der Splitter beim Einschlag. */
        fun chip(l: Look): Int = when (l) {
            Look.FEUER -> EMBER; Look.DUNKEL -> VOID; Look.FROST -> ICE; Look.GIFT -> SLIME; Look.BLITZ -> VOLT; Look.HEILIG -> HALO; Look.SCHALL -> NOTE; Look.WASSER -> DROP
            Look.STEIN, Look.WUCHT -> DUST; else -> STEEL
        }
    }

    /** Wo das Geschoss bei Fortschritt [k] steht. Schweres fliegt im Bogen. */
    fun at(e: Effect, k: Float, l: Look): Pair<Float, Float> {
        val d = hypot(e.x2 - e.x, e.y2 - e.y)
        val arc = when (l) { Look.STEIN -> 0.28f; Look.SPEER, Look.WASSER -> 0.16f; Look.GIFT -> 0.12f; Look.PFEIL -> 0.05f; else -> 0f }
        return e.x + (e.x2 - e.x) * k to e.y - 0.3f + (e.y2 - e.y) * k - sin(k * PI.toFloat()) * d.coerceAtMost(6f) * arc
    }

    private fun line(x: Float, y: Float, dx: Float, dy: Float, n: Int, col: (Int) -> Int) { for (s in 0 until n) px(x - dx * s * p, y - dy * s * p, col(s), 1) }

    fun fly(e: Effect, k: Float, l: Look, time: Float) {
        val d = hypot(e.x2 - e.x, e.y2 - e.y)
        val (x, y) = at(e, k, l)
        // Flugrichtung aus der Bahn, damit sich Pfeil und Speer im Bogen neigen
        val (bx, by) = at(e, max(0f, k - 0.05f), l); val (nx, ny) = at(e, k + 0.05f, l)
        val len = hypot(nx - bx, ny - by).coerceAtLeast(0.001f); val ux = (nx - bx) / len; val uy = (ny - by) / len
        val tick = (time * 16f).toInt()
        fun tail(n: Int, gap: Float, c0: Int, c1: Int) { for (s in 1..n) { val (tx, ty) = at(e, max(0f, k - s * gap / d), l); px(tx, ty + (if ((s + tick) and 1 == 0) p else -p), if (s <= n / 2) c0 else c1, if (s == 1) 2 else 1) } }
        when (l) {
            Look.SPEER -> line(x, y, ux, uy, 13) { s -> if (s < 3) STEEL else if (s > 10) GOLD else WOOD }
            Look.STEIN -> {
                for (dy in 0..3) for (dx in 0..3) if ((dx == 0 || dx == 3) && (dy == 0 || dy == 3)) continue else px(x + (dx - 2) * p, y + (dy - 2) * p, if (dy < 2 && dx < 3) STONE else SHADE, 1)
                tail(3, 0.22f, SHADE, SHADE)
            }
            Look.WASSER -> { px(x - p, y - p, DROP, 3); px(x - p, y - p, WHITE, 1); tail(5, 0.18f, DROP, COLD) }
            Look.FEUER -> { tail(4, 0.2f, EMBER, ASH); spr(if (tick and 1 == 0) "fire1" else "fire2", x, y) }
            Look.DUNKEL -> { tail(4, 0.2f, VOID, INK); spr(if (tick and 1 == 0) "fire1#purple" else "fire2#purple", x, y); val a = time * 14f; px(x + cos(a) * 5 * p, y + sin(a) * 5 * p, VOID, 1); px(x - cos(a) * 5 * p, y - sin(a) * 5 * p, INK, 1) }
            Look.FROST -> {
                line(x + ux * 3 * p, y + uy * 3 * p, ux, uy, 8) { s -> if (s < 3) WHITE else if (s < 6) ICE else COLD }
                line(x - uy * p, y + ux * p, ux, uy, 4) { ICE }; line(x + uy * p, y - ux * p, ux, uy, 4) { COLD }
                tail(4, 0.24f, WHITE, COLD)
            }
            Look.GIFT -> { val w = if (tick and 2 == 0) 1 else 0; px(x - 2 * p, y - p, MOSS, 4 - w); px(x - p, y - (1 + w) * p, SLIME, 3); px(x, y - p, WHITE, 1); for (s in 1..3) { val (tx, ty) = at(e, max(0f, k - s * 0.25f / d), l); px(tx, ty + s * 1.5f * p, if (s < 3) SLIME else MOSS, 1) } }
            Look.BLITZ -> bolt(e.x, e.y - 0.3f, e.x + (e.x2 - e.x) * (k * 2.5f).coerceAtMost(1f), e.y - 0.3f + (e.y2 - e.y) * (k * 2.5f).coerceAtMost(1f), tick)
            Look.HEILIG -> { tail(5, 0.18f, HALO, GOLD); for (s in -3..3) { px(x + s * p, y, if (abs(s) < 2) WHITE else HALO, 1); px(x, y + s * p, if (abs(s) < 2) WHITE else HALO, 1) }; px(x - p, y - p, HALO, 1); px(x + p, y + p, HALO, 1); px(x + p, y - p, HALO, 1); px(x - p, y + p, HALO, 1) }
            Look.SCHALL -> for (w in 0..2) {
                val r = (3 + (2 - w) * 2) * p; val cx = x - ux * w * 4 * p; val cy = y - uy * w * 4 * p
                for (s in -3..3) { val a = s * 0.28f; val c = cos(a); val si = sin(a); px(cx + (ux * c - uy * si) * r - ux * r, cy + (uy * c + ux * si) * r - uy * r, if (w == 0) WHITE else NOTE, 1) }
            }
            else -> line(x, y, ux, uy, 7) { s -> if (s < 2) STEEL else if (s < 5) WOOD else WHITE }
        }
    }

    /** Zackenlinie, die bei jedem Bild anders springt. */
    private fun bolt(x0: Float, y0: Float, x1: Float, y1: Float, tick: Int) {
        val d = hypot(x1 - x0, y1 - y0); if (d < p) return
        val n = max(2, (d / 0.35f).toInt()); val ox = -(y1 - y0) / d; val oy = (x1 - x0) / d
        var ax = x0; var ay = y0
        for (i in 1..n) {
            val j = if (i == n) 0f else ((((i * 31 + tick * 17) * 73) and 15) - 7.5f) / 7.5f * 0.2f
            val bx = x0 + (x1 - x0) * i / n + ox * j; val by = y0 + (y1 - y0) * i / n + oy * j
            val m = max(1, (max(abs(bx - ax), abs(by - ay)) / p).toInt())
            for (s in 0..m) { val x = ax + (bx - ax) * s / m; val y = ay + (by - ay) * s / m; px(x, y + p, AMP, 1); px(x, y, if ((i + tick) % 3 == 0) WHITE else VOLT, 1) }
            ax = bx; ay = by
        }
    }

    /** Einschlag am Ziel, [f] 0 bis 1. Zeigt, womit getroffen wurde. */
    fun impact(x: Float, y: Float, l: Look, f: Float, time: Float) {
        val s = 2 + (f * 4).toInt() // Ausdehnung in Kunstpixeln
        fun ring(n: Int, r: Int, col: Int, flat: Float = 1f, turn: Float = 0f) { for (i in 0 until n) { val a = i * 2 * PI.toFloat() / n + turn; px(x + cos(a) * r * p, y + sin(a) * r * p * flat, col, 1) } }
        when (l) {
            Look.FEUER -> { spr(if (f < 0.5f) "fire1" else "fire2", x, y - f * 0.12f); ring(5, s + 1, EMBER, turn = f) }
            Look.DUNKEL -> { ring(6, 7 - s, VOID, turn = f * 3f); ring(6, 8 - s, INK, turn = f * 3f + 0.4f); px(x, y, INK, 2) }
            Look.FROST -> for (i in 0 until 6) { val a = i * PI.toFloat() / 3; for (q in 1..s) px(x + cos(a) * q * p, y + sin(a) * q * p, if (q < 3) WHITE else ICE, 1); if (s > 3) { px(x + cos(a + 0.35f) * 4 * p, y + sin(a + 0.35f) * 4 * p, COLD, 1); px(x + cos(a - 0.35f) * 4 * p, y + sin(a - 0.35f) * 4 * p, COLD, 1) } }
            Look.GIFT -> { px(x - 3 * p, y - (s - 1) * p, SLIME, 2); px(x + 2 * p, y - s * p, SLIME, 2); px(x, y - (s + 2) * p, SLIME, 1); ring(7, s, MOSS, 0.5f) }
            Look.BLITZ -> for (i in 0 until 4) { val a = i * PI.toFloat() / 2 + 0.5f; bolt(x, y, x + cos(a) * s * 1.6f * p, y + sin(a) * s * 1.6f * p, (time * 20f).toInt() + i) }
            Look.HEILIG -> { for (q in -s - 2..s + 2) px(x, y + q * p, if (abs(q) < 3) WHITE else HALO, 1); for (q in -s..s) px(x + q * p, y - 2 * p, if (abs(q) < 2) WHITE else HALO, 1) }
            Look.SCHALL -> { ring(12, s + 1, NOTE); ring(8, max(1, s - 1), WHITE) }
            Look.WUCHT, Look.STEIN -> { for (i in 0 until 8) { val a = i * PI.toFloat() / 4; val r = if (i and 1 == 0) s + 2 else s; for (q in r - 2..r) px(x + cos(a) * q * p, y + sin(a) * q * p, if (q == r) DUST else GOLD, 1) }; if (f < 0.5f) px(x - p, y - p, WHITE, 2) }
            Look.WASSER -> { ring(8, s + 1, DROP, 0.6f); ring(5, s - 1, WHITE, 0.6f) }
            else -> spr(if (f < 0.5f) "spark1" else "spark2", x, y)
        }
    }

    /** Stich: ein gerader Stoß statt eines Bogens. */
    fun thrust(e: Effect, k: Float) {
        val d = hypot(e.x2 - e.x, e.y2 - e.y); val ux = if (d < 0.01f) 1f else (e.x2 - e.x) / d; val uy = if (d < 0.01f) 0f else (e.y2 - e.y) / d
        val reach = (sin(k.coerceIn(0f, 1f) * PI.toFloat()) * 5).toInt()
        line(e.x2 + ux * reach * p, e.y2 - 0.3f + uy * reach * p, ux, uy, 7 + reach) { s -> if (s < 3) WHITE else STEEL }
    }
}
