package de.taymaerz.abyssal

import android.graphics.Canvas
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Kunststücke für lange Wachen: jonglieren, Feuer spucken, Karten, Whisky, Seilspringen …
 * Jedes besteht aus einer Körperbewegung ([pose]) und Requisiten ([draw]) im 16er-Raster der Figur.
 */
internal enum class Trick(val len: Float) {
    BAELLE(3.2f), FACKELN(3.2f), FEUERSPUCKEN(2.6f), KARTEN(3.4f), WHISKY(4.0f), SEILSPRINGEN(3.0f), JOJO(2.8f), SEIFENBLASEN(3.0f), FLOETE(3.2f), ZAUBERHUT(3.2f);

    /** Haltung in Kunstpixeln: seitlich, nach unten, Hüpfer; dreht sich um; sieht Sterne. */
    class Pose(val dx: Float = 0f, val dy: Float = 0f, val hop: Float = 0f, val turn: Boolean = false, val dizzy: Boolean = false)

    fun pose(t: Float): Pose = when (this) {
        BAELLE, FACKELN -> Pose(dx = if (sin(t * 7f) > 0f) 1f else 0f)
        FEUERSPUCKEN -> if (t in 0.5f..0.8f) Pose(dx = -1f) else if (t in 0.8f..1.9f) Pose(dx = if (sin(t * 40f) > 0f) 1f else 0f) else Pose()
        KARTEN -> if (t > 2.7f) Pose(hop = abs(sin(t * 12f)) * 2f) else Pose()
        // Nach dem dritten Schluck schwankt der Boden
        WHISKY -> if (t < 1.8f) Pose() else Pose(dx = floor(sin(t * 4f) * 2.5f + 0.5f), hop = if (t % 0.9f < 0.12f) 2f else 0f, turn = t in 2.6f..3.1f, dizzy = t > 2.2f)
        SEILSPRINGEN -> Pose(hop = (sin(t * 2f * PI.toFloat() * 1.6f)).coerceAtLeast(0f) * 3f)
        JOJO, SEIFENBLASEN -> Pose()
        FLOETE -> Pose(hop = if (t % 0.5f < 0.12f) 1f else 0f)
        ZAUBERHUT -> if (t in 1.2f..1.4f) Pose(hop = 2f) else Pose()
    }

    /** [d] setzt ein Rechteck (x, y, Farbe, Breite, Höhe) im Raster der Figur; [top] ist die oberste belegte Zeile. */
    fun draw(t: Float, top: Int, d: (Int, Int, Char, Int, Int) -> Unit) {
        when (this) {
            BAELLE, FACKELN -> for (n in 0 until 3) {
                val u = (t / 1.05f + n / 3f) % 1f; val toRight = ((t / 1.05f + n / 3f).toInt() + n) % 2 == 0
                val x = (if (toRight) 2 + u * 11 else 13 - u * 11).toInt(); val y = (10 - 4f * (14 - top) * u * (1f - u)).toInt()
                if (this == BAELLE) { d(x - 1, y - 1, 'k', 4, 4); d(x, y, "RyB"[n], 2, 2); d(x, y, 'W', 1, 1) }
                else {
                    val up = ((t * 9f).toInt() + n) % 2 == 0
                    d(x - 1, y - 2, 'k', 3, 6); d(x, y - 1, 'T', 1, 4)
                    d(x - 1, if (up) y - 3 else y + 2, 'o', 3, 2); d(x, if (up) y - 4 else y + 3, 'y', 1, 2)
                }
            }
            FEUERSPUCKEN -> {
                d(13, 7, 'k', 3, 7); d(14, 9, 'T', 1, 5); d(14, 7, if (t % 0.2f < 0.1f) 'y' else 'O', 1, 2)
                if (t in 0.8f..1.9f) {
                    val far = (((t - 0.8f) * 30f).toInt()).coerceAtMost(12)
                    for (n in 0 until far) {
                        val h = 1 + n / 3; val j = ((t * 24f).toInt() + n) % 3 - 1
                        d(12 + n, 7 - h / 2 + j, if (n < 3) 'W' else if ((n + (t * 20f).toInt()) % 3 == 0) 'y' else if (n < 8) 'O' else 'o', 1, h)
                    }
                }
                if (t > 1.9f) for (n in 0 until 3) d(12 + n, 6 - ((t - 1.9f) * 8f).toInt() - n, 'a', 1, 1)
            }
            KARTEN -> {
                val held = if (t < 1.1f) 4 else if (t < 1.9f) 3 else 2
                for (n in 0 until held) { val x = 9 + n * 2; val y = 8 - (if (n in 1..2) 1 else 0); d(x, y, 'k', 4, 5); d(x + 1, y + 1, 'W', 2, 3); d(x + 1, y + 2, if (n % 2 == 0) 'R' else 'k', 1, 1) }
                // Ausgespielte Karten fliegen auf den Boden, am Ende das Ass
                for ((k, at) in listOf(1.1f, 1.9f, 2.6f).withIndex()) if (t > at) {
                    val u = ((t - at) / 0.25f).coerceAtMost(1f); val x = (12 + u * (2 + k * 3)).toInt(); val y = (9 + u * 4).toInt()
                    d(x, y, 'k', 4, 4); d(x + 1, y + 1, if (k == 2) 'v' else 'W', 2, 2); d(x + 1, y + 1, if (k == 1) 'k' else 'R', 1, 1)
                }
                if (t > 2.7f) for (n in 0 until 4) d(2 + n * 4, top - 3 - ((t * 9f).toInt() + n) % 3, if (n % 2 == 0) 'U' else 'y', 1, 1)
            }
            WHISKY -> {
                val drink = t < 1.8f && t % 0.6f > 0.2f
                if (drink) { d(9, 6, 'k', 7, 4); d(10, 7, 'w', 2, 1); d(12, 7, 'e', 3, 2); d(12, 7, 'O', 1, 1) }
                else { val y = if (t < 1.8f) 8 else 9; d(12, y - 2, 'k', 4, 7); d(13, y - 1, 'w', 1, 2); d(13, y + 1, 'e', 2, 3); d(13, y + 2, 'I', 2, 1) }
                if (t > 1.8f) for (n in 0 until 3) { val u = (t * 0.8f + n * 0.33f) % 1f; d(5 + n * 3, top - 1 - (u * 7f).toInt(), if (n == 1) 'O' else 'v', 1, 1) }
            }
            SEILSPRINGEN -> {
                val a = t * 2f * PI.toFloat() * 1.6f; val s = -kotlin.math.cos(a)
                for (x in 0..15) {
                    val bow = 1f - ((x - 7.5f) / 7.5f).let { it * it }
                    d(x, (10 + s * bow * (if (s < 0) 12 - top else 6)).toInt(), if (x % 3 == 0) 'R' else 'I', 1, 1)
                }
                d(0, 9, 'T', 1, 2); d(15, 9, 'T', 1, 2)
            }
            JOJO -> {
                val u = abs(sin(t * 3.4f)); val end = 9 + (u * 6f).toInt()
                if (t in 1.7f..2.6f) { // einmal rundherum
                    val a = (t - 1.7f) / 0.9f * 2f * PI.toFloat(); val x = (13 + sin(a) * 6f).toInt(); val y = (9 + kotlin.math.cos(a) * 6f).toInt()
                    for (n in 1..4) d(13 + (x - 13) * n / 5, 9 + (y - 9) * n / 5, 'W', 1, 1)
                    d(x - 1, y - 1, 'k', 4, 4); d(x, y, 'J', 2, 2)
                } else { d(13, 9, 'W', 1, end - 9 + 1); d(12, end, 'k', 4, 4); d(13, end + 1, if ((t * 14f).toInt() % 2 == 0) 'J' else 'Q', 2, 2) }
            }
            SEIFENBLASEN -> {
                d(11, 8, 'P', 3, 1); d(14, 7, 'P', 1, 3)
                for (n in 0 until 5) {
                    val u = t * 0.55f - n * 0.22f
                    if (u !in 0f..1f) continue
                    val x = (15 + u * 7f + sin(u * 9f + n)).toInt(); val y = (7 - u * 12f).toInt(); val r = 2 + n % 2
                    if (u > 0.93f) { d(x - 1, y, 'W', 1, 1); d(x + r + 1, y - 1, 'W', 1, 1) }
                    else { d(x, y - 1, 'j', r, 1); d(x, y + r, 'j', r, 1); d(x - 1, y, 'j', 1, r); d(x + r, y, 'j', 1, r); d(x, y, 'W', 1, 1) }
                }
            }
            FLOETE -> {
                d(9, 7, 'k', 7, 3); d(9, 8, 'E', 7, 1); d(11 + (t * 6f).toInt() % 4, 8, 't', 1, 1)
                for (n in 0 until 3) {
                    val u = (t * 0.7f + n * 0.33f) % 1f; val x = (12 + n * 2 + sin(u * 6f) * 2f).toInt(); val y = (6 - u * 10f).toInt(); val col = "yJ6"[n]
                    d(x, y, col, 1, 3); d(x - 1, y + 2, col, 1, 1); d(x + 1, y, col, 1, 1)
                }
            }
            ZAUBERHUT -> {
                // Zylinder, Hokuspokus, Kaninchen
                d(10, 10, 'k', 6, 5); d(9, 9, 'k', 8, 2); d(10, 12, 'R', 6, 1)
                if (t in 0.6f..1.4f) for (n in 0 until 5) d(9 + n * 2, 7 - ((t * 11f).toInt() + n * 2) % 5, if (n % 2 == 0) 'y' else 'c', 1, 1)
                if (t > 1.2f) {
                    val up = (((t - 1.2f) * 20f).toInt()).coerceAtMost(6) - (if (t > 2.8f) ((t - 2.8f) * 20f).toInt() else 0)
                    if (up > 0) {
                        d(10, 9 - up, 'k', 6, up); d(11, 9 - up, 'W', 1, up); d(14, 9 - up, 'W', 1, up)
                        if (up > 3) { d(11, 12 - up, 'W', 4, up - 3); d(12, 13 - up, 'R', 1, 1); d(14, 13 - up, 'R', 1, 1) }
                    }
                }
            }
        }
    }
}
