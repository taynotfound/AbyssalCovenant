package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Fatality
import de.taymaerz.abyssal.core.Finish
import de.taymaerz.abyssal.core.Gore
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Farben eines Volks von innen; ohne Blut wird daraus Konfetti. */
internal fun goreColors(g: Gore, blood: Boolean): IntArray = if (!blood) intArrayOf(Pal.GOLD, Pal.BLUE, Pal.FUNGUS) else when (g) {
    Gore.BLUT -> chars("Rrf"); Gore.KNOCHEN -> chars("wlL"); Gore.STEIN -> chars("AaS"); Gore.SCHLEIM -> chars("qZz")
    Gore.OEL -> chars("Xkd"); Gore.FEDERN -> chars("WRw"); Gore.HOLZ -> chars("Tte")
}

private fun chars(s: String) = IntArray(s.length) { Sprites.PALETTE[s[it]]!! }

/**
 * Bühne der Abschluss-Sequenzen: 96×60 Kunstpixel, für jede [Fatality] eine eigene Nummer. Alles hängt nur an der
 * Zeit [t] seit Beginn, dadurch lässt sich jedes Bild einzeln prüfen.
 */
class FinisherStage {
    companion object {
        const val W = 96
        const val H = 60
        const val FLOOR = 48
        /** Anlauf, Schlag, Wirkung, Abspann. */
        const val HIT = 0.7f
        const val LENGTH = 3.4f
        private const val VX = 58f

        internal fun victimSprite(f: Finish): String = f.victimHero?.let { h -> f.victimBody?.let { bodySpriteName(it) } ?: f.victimChief?.sprite ?: heroSpriteName(h) }
            ?: mercSpriteName(f.merc) ?: bodySpriteName(f.victimBody ?: Body.VORBOTE)
        internal fun killerSprite(f: Finish): String? = f.killerHero?.let { h -> f.killerBody?.let { bodySpriteName(it) } ?: f.killerChief?.sprite ?: heroSpriteName(h) }
            ?: mercSpriteName(f.killerMerc) ?: f.killerBody?.let { bodySpriteName(it) }
    }

    /** Gestalt des Haupthelden aus der Heldenschmiede. */
    var heraldLook: Body = Body.VORBOTE

    private val low = Bitmap.createBitmap(W * 2, H * 2, Bitmap.Config.ARGB_8888)
    private val c = Canvas(low).apply { scale(2f, 2f) }
    private val p = Paint(0).apply { isFilterBitmap = false }
    private val shade = Paint(0).apply { isFilterBitmap = false }
    private val dst = RectF()
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    // ------------------------------------------------------------ Werkzeug

    private fun box(x: Float, y: Float, w: Float, h: Float, color: Int) { p.color = color; c.drawRect(floor(x), floor(y), floor(x) + w, floor(y) + h, p) }
    private fun px(x: Float, y: Float, color: Int, s: Float = 1f) = box(x, y, s, s, color)
    private fun pal(ch: Char) = Sprites.PALETTE[ch]!!

    /** Figur mit Mitte [x] und Füßen auf [feet]; [sx]/[sy] strecken, [rot] dreht um die Mitte. */
    private fun fig(name: String, x: Float, feet: Float, flip: Boolean = false, sx: Float = 1f, sy: Float = 1f, rot: Float = 0f, tint: Int = 0, alpha: Int = 255) {
        val b = if (flip) Sprites.getFlipped(name) else Sprites.get(name)
        val w = b.width * sx; val h = b.height * sy
        shade.alpha = alpha
        shade.colorFilter = if (tint != 0) android.graphics.PorterDuffColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_ATOP) else null
        c.save()
        if (rot != 0f) c.rotate(rot, floor(x), floor(feet - h / 2))
        dst.set(floor(x - w / 2), floor(feet - h + 1), floor(x - w / 2) + floor(w), floor(feet - h + 1) + floor(h).coerceAtLeast(1f))
        c.drawBitmap(Sprites.fine(b), null, dst, shade)
        c.restore()
        shade.colorFilter = null; shade.alpha = 255
    }

    /** Spritzer: [n] Tropfen fliegen ab [u]=0 im Bogen und bleiben auf dem Boden liegen. */
    private fun spray(u: Float, x: Float, y: Float, cols: IntArray, n: Int, power: Float = 30f, up: Float = 34f, seed: Int = 1, floor: Float = FLOOR.toFloat()) {
        if (u < 0f) return
        for (i in 0 until n) {
            val r1 = ((i * 73 + seed * 31) % 100) / 100f; val r2 = ((i * 37 + seed * 17) % 100) / 100f
            val vx = (r1 - 0.5f) * 2f * power; val vy = -up * (0.4f + r2 * 0.8f)
            val land = (-vy + kotlin.math.sqrt(max(0f, vy * vy + 2 * 90f * (floor - y)))) / 90f
            val k = min(u, land)
            px(x + vx * k, y + vy * k + 45f * k * k, cols[i % cols.size], if (i % 4 == 0) 2f else 1f)
        }
    }

    private fun pool(u: Float, x: Float, cols: IntArray, size: Float = 18f) {
        if (u <= 0f) return
        val w = min(size, u * 22f)
        box(x - w / 2, FLOOR + 1f, w, 2f, cols[1]); box(x - w / 2 + 2, FLOOR.toFloat(), max(0f, w - 4), 1f, cols[0]); box(x - w / 2 + 2, FLOOR + 3f, max(0f, w - 4), 1f, cols[2])
    }

    private fun flame(x: Float, feet: Float, t: Float, s: Float = 1f, purple: Boolean = false) =
        fig((if (((t * 12f + x).toInt() and 1) == 0) "fire1" else "fire2") + (if (purple) "#purple" else ""), x, feet, sx = s, sy = s)

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, w: Float = 1f) {
        val n = max(abs(x1 - x0), abs(y1 - y0)).toInt().coerceAtLeast(1)
        for (i in 0..n) px(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, color, w)
    }

    private fun arrow(x: Float, y: Float, len: Int = 7) { box(x - len, y, len.toFloat(), 1f, pal('T')); px(x, y, pal('M')); px(x - len, y - 1, pal('W')); px(x - len, y + 1, pal('W')) }

    private fun ring(x: Float, y: Float, r: Float, color: Int) { for (i in 0 until 28) { val a = i / 28f * 2 * PI.toFloat(); px(x + cos(a) * r, y + sin(a) * r, color) } }

    // ------------------------------------------------------------ Ablauf

    /** Zeichnet das Bild zur Zeit [t] in den Rahmen [frame]; mit [full] wird der ganze Schirm abgedunkelt. */
    fun draw(out: Canvas, f: Finish, t: Float, frame: RectF, full: Boolean, blood: Boolean, density: Float) {
        scene(f, t, blood)
        if (full) out.drawColor(Color.argb((190 * min(1f, t * 5f)).toInt(), 0, 0, 0))
        p.color = Pal.OUTLINE; val b = density * 3
        out.drawRect(frame.left - b, frame.top - b, frame.right + b, frame.bottom + b, p)
        out.drawBitmap(low, null, frame, shade)
        val cx = frame.centerX(); val s = frame.width()
        fun text(str: String, y: Float, size: Float, color: Int) {
            tp.typeface = Pal.SERIF; tp.textSize = size
            val w = tp.measureText(str); if (w > s * 0.95f) tp.textSize = size * s * 0.95f / w
            tp.style = Paint.Style.STROKE; tp.strokeWidth = tp.textSize * 0.16f; tp.color = Pal.OUTLINE; out.drawText(str, cx, y, tp)
            tp.style = Paint.Style.FILL; tp.color = color; out.drawText(str, cx, y, tp)
        }
        if (t < HIT) text(tr("GIB IHM DEN REST!", "FINISH THEM!"), frame.top + s * 0.115f, s * (0.085f + 0.05f * max(0f, 0.2f - t) * 5f), Pal.DANGER)
        else if (t > 1.7f) {
            text(f.cause.label, frame.top + s * 0.105f, s * 0.085f, Pal.GOLD)
            text(f.cause.line, frame.bottom - s * 0.022f, s * 0.04f, Pal.TEXT)
        }
        if (full && s > 0) text(if (f.killer.isEmpty()) f.name else "${f.killer}  ×  ${f.name}", frame.bottom + s * 0.07f, s * 0.045f, Pal.DIM)
    }

    private fun scene(f: Finish, t: Float, blood: Boolean) {
        // Kulisse: Höhlenwand, zwei Fackeln, Steinboden
        c.drawColor(pal('x'))
        for (y in 0 until 8) for (x in 0 until 13) if ((x * 7 + y * 13) % 5 == 0) box(x * 8f + (y % 2) * 4, y * 6f, 7f, 5f, pal('d'))
        box(0f, FLOOR - 2f, W.toFloat(), 1f, pal('s')); box(0f, FLOOR - 1f, W.toFloat(), 13f, pal('K'))
        for (x in 0 until 9) for (y in 0 until 3) box(x * 12f + (y % 2) * 6 - 4, FLOOR + y * 4f, 11f, 3f, pal('D'))
        for (x in listOf(8f, 88f)) { box(x, 18f, 1f, 6f, pal('T')); flame(x + 0.5f, 18f, t) }
        val u = t - HIT
        val herald = f.victimHero == null && f.merc == null && f.victimBody == Body.VORBOTE
        val name = if (herald) bodySpriteName(heraldLook) else victimSprite(f)
        val killer = killerSprite(f)?.let { if (f.killerHero == null && f.killerMerc == null && f.killerBody == Body.VORBOTE) bodySpriteName(heraldLook) else it }
        if (killer != null) {
            val run = min(1f, t / 0.45f); val lunge = if (t in 0.5f..0.95f) 5f else 0f
            val cheer = if (u > 1.4f) abs(sin(t * 9f)) * 3f else 0f
            fig(killer + if (run < 1f) (if ((t * 10).toInt() % 2 == 0) "#step1" else "#step2") else "", -8f + 34f * run + lunge, FLOOR - cheer)
        }
        if (u < 0f) { // Das Opfer schwankt benommen
            fig(name, VX + sin(t * 9f) * 1.5f, FLOOR.toFloat(), flip = true)
            for (n in 0 until 3) px(VX + cos(t * 7f + n * 2.1f) * 6f, FLOOR - 17f + sin(t * 7f + n * 2.1f) * 1.5f, Pal.GOLD)
            return
        }
        act(f.cause, name, u, goreColors(f.gore, blood))
        if (u < 0.08f) c.drawColor(Color.argb(200, 255, 255, 255))
    }

    private fun act(k: Fatality, v: String, u: Float, g: IntArray) {
        val fl = FLOOR.toFloat()
        when (k) {
            Fatality.KOPFLOS -> {
                pool(u - 0.8f, VX, g)
                val fall = ((u - 1f) / 0.25f).coerceIn(0f, 1f)
                fig("$v#nohead", VX + fall * 3f, fl, true, rot = fall * 90f)
                if (u < 1.1f) for (i in 0 until 9) { val q = (u * 1.7f + i / 9f) % 1f; px(VX - 1 + sin(i * 2f) * q * 5f, fl - 8 - q * 13f + q * q * 16f, g[i % 3]) }
                // Der Kopf fliegt, hüpft zweimal und schaut sich um
                val hx = VX + min(u, 1.6f) * 15f
                val hop = if (u < 0.9f) 20f * sin(u / 0.9f * PI.toFloat()) else if (u < 1.3f) 6f * sin((u - 0.9f) / 0.4f * PI.toFloat()) else 0f
                fig("$v#headonly", hx, fl + 6f - hop - (if (u < 0.9f) 6f * (1 - u / 0.9f) else 0f), (u * 6).toInt() % 2 == 0, rot = min(u, 1.6f) * 450f)
            }
            Fatality.ASCHE -> {
                if (u < 1.2f) {
                    fig(v, VX + sin(u * 40f), fl, true, tint = Color.argb((min(1f, u) * 230).toInt(), 20, 12, 10))
                    for (i in -1..1) flame(VX + i * 5f, fl + 1, u + i * 0.3f, 1.4f + 0.3f * i)
                } else {
                    val h = max(3f, 14f - (u - 1.2f) * 22f)
                    for (i in 0 until h.toInt()) { val w = 16f - i * 1.4f; box(VX - w / 2, fl - i, max(2f, w), 1f, if (i % 2 == 0) pal('a') else pal('m')) }
                    // Zwei Augen blinzeln aus dem Haufen
                    if (((u * 3).toInt() and 3) != 0) { box(VX - 3, fl - 3, 2f, 2f, pal('W')); box(VX + 1, fl - 3, 2f, 2f, pal('W')); px(VX - 2, fl - 2, pal('k')); px(VX + 2, fl - 2, pal('k')) }
                }
                for (i in 0 until 5) { val q = (u * 0.7f + i * 0.2f) % 1f; px(VX + sin(i + u * 3f) * 5f, fl - 10 - q * 26f, pal('m'), 2f) }
            }
            Fatality.SCHLUND -> {
                val w = min(26f, u * 50f); val close = if (u > 1.7f) max(0f, 1f - (u - 1.7f) * 4f) else 1f
                box(VX - w * close / 2, fl - 1, w * close, 5f, pal('p')); box(VX - w * close / 2 + 2, fl, max(0f, w * close - 4), 3f, pal('k'))
                val sink = ((u - 0.6f) * 16f).coerceIn(0f, 20f)
                c.save(); c.clipRect(0f, 0f, W.toFloat(), fl + 1)
                fig(v, VX + sin(u * 30f) * (if (u in 0.5f..1.7f) 1f else 0f), fl + sink, true)
                for (i in 0 until 5) if (u > 0.25f + i * 0.08f && close > 0.2f) {
                    val x = VX - 11 + i * 5.5f; val h = min(12f, (u - 0.25f - i * 0.08f) * 40f) - max(0f, (u - 1.3f) * 30f) + sin(u * 8f + i) * 2f
                    if (h > 1f) { box(x, fl - h, 2f, h + 1, pal('P')); for (n in 0..2) box(x - 1 + n * 1.5f, fl - h - 2, 1f, 2f, pal('c')) }
                }
                c.restore()
                if (u > 1.9f) { val q = (u - 1.9f); px(VX, fl - 4 - q * 10f, pal('P'), 3f); px(VX + 4, fl - 2 - q * 14f, pal('c'), 2f) }
            }
            Fatality.NADELKISSEN -> {
                val fall = ((u - 1.7f) / 0.2f).coerceIn(0f, 1f); pool(u - 0.9f, VX, g, 24f)
                c.save(); c.rotate(fall * 88f, VX, fl - 3)
                fig(v, VX + (if (u < 1f) sin(u * 60f) else 0f), fl, true)
                val n = min(6, (u / 0.16f).toInt())
                for (i in 0 until n) { val y = fl - 13 + (i * 7) % 12; arrow(VX - 4 + (i * 3) % 7, y, 8 + i % 3) }
                c.restore()
                if (n < 6) arrow(30f + (u / 0.16f % 1f) * 24f, fl - 13 + (n * 7) % 12, 8)
                if (u in 1f..1.7f) for (i in 0 until 6) { val q = ((u - 1f) * 3f + i * 0.16f) % 1f; px(VX + 3 + q * 7f, fl - 12 + i * 2 + q * q * 8f, g[i % 3]) }
            }
            Fatality.BRIEFMARKE -> {
                // Eine riesige Faust von oben
                val y = if (u < 0.15f) -20f + u / 0.15f * (fl - 3 + 20f) else if (u < 0.8f) fl - 3 else fl - 3 - (u - 0.8f) * 80f
                if (u < 0.15f) fig(v, VX, fl, true)
                else if (u < 1.1f) { spray(u - 0.15f, VX, fl - 2, g, 22, 44f, 22f); fig(v, VX, fl + 1, true, 1.5f, 0.16f) }
                else { // Er löst sich vom Boden und segelt wie ein Blatt Papier
                    spray(2f, VX, fl - 2, g, 22, 44f, 22f)
                    val q = u - 1.1f; fig(v, VX + sin(q * 5f) * 9f, fl - 6 + min(6f, q * 5f) - sin(min(1f, q) * PI.toFloat()) * 10f, true, 1.4f, 1f, rot = 80f + sin(q * 5f) * 14f)
                }
                if (y > -20f) { box(VX - 11, y - 60, 22f, 46f, pal('b')); box(VX - 12, y - 16, 24f, 4f, pal('U')); box(VX - 10, y - 12, 20f, 13f, pal('n')); box(VX - 10, y - 1, 20f, 2f, pal('N')); for (i in 0..3) box(VX - 9 + i * 5, y - 6, 1f, 6f, pal('N')) }
            }
            Fatality.EISWUERFEL -> {
                if (u < 1.15f) {
                    val lean = if (u > 0.8f) (u - 0.8f) / 0.35f * 80f else 0f
                    c.save(); c.rotate(lean, VX + 10, fl)
                    fig(v, VX, fl, true, tint = Color.argb(120, 120, 200, 255))
                    val h = min(20f, u * 60f)
                    box(VX - 10, fl - h + 1, 20f, h, Color.argb(110, 150, 220, 255)); box(VX - 10, fl - h + 1, 20f, 1f, pal('W')); box(VX - 10, fl - h + 1, 1f, h, pal('j')); box(VX + 9, fl - h + 1, 1f, h, pal('B'))
                    if (h > 15) line(VX - 7, fl - 9, VX - 3, fl - 14, pal('W'))
                    c.restore()
                } else {
                    val q = u - 1.15f
                    spray(q, VX + 10, fl - 4, intArrayOf(pal('j'), pal('W'), pal('B')), 34, 60f, 36f)
                    spray(q, VX + 10, fl - 4, g, 8, 30f, 24f, seed = 5)
                    // Der Kopf rutscht als Eiswürfel davon
                    val x = VX + 8 + min(1f, q) * 18f; fig("$v#headonly", x, fl + 5, true, tint = Color.argb(110, 120, 200, 255)); box(x - 6, fl - 9, 12f, 10f, Color.argb(90, 170, 230, 255))
                }
            }
            Fatality.BLUBB -> {
                val green = Color.argb((min(1f, u * 1.5f) * 130).toInt(), 90, 220, 40)
                if (u < 1.3f) { val s = 1f + u * u * 0.75f; fig(v, VX + sin(u * 45f) * u, fl, true, s * (1f + 0.08f * sin(u * 25f)), s * 0.95f, tint = green); for (i in 0 until 4) ring(VX - 8 + i * 6f, fl - 14 - (u * 20f + i * 4) % 16f, 1.5f, pal('q')) }
                else {
                    val q = u - 1.3f
                    if (q < 0.12f) { p.color = pal('q'); c.drawCircle(VX, fl - 10, 20f, p) }
                    spray(q, VX, fl - 10, chars("Zqz"), 40, 60f, 46f); spray(q, VX, fl - 10, g, 14, 40f, 40f, 3)
                    // Nur die Stiefel stehen noch da und dampfen
                    for (sx in listOf(-5f, 2f)) { box(VX + sx, fl - 3, 3f, 4f, pal('t')); box(VX + sx, fl, 5f, 1f, pal('k')) }
                    pool(q, VX, chars("Zzz"), 26f)
                }
            }
            Fatality.KURZSCHLUSS -> {
                if (u < 1.2f) {
                    val x = (u * 14).toInt() % 2 == 0
                    if (x) { fig(v, VX, fl, true, tint = Color.argb(235, 10, 10, 25)); fig("skelett", VX, fl, true) } else fig("$v#hot", VX + 1, fl, true)
                    var px0 = VX + 6 * sin(u * 31f); var y0 = 0f; val rnd = (u * 14).toInt()
                    for (i in 0 until 6) { val nx = VX + ((i * 37 + rnd * 53) % 17 - 8) * (1f - i / 7f); val ny = (i + 1) * (fl - 14) / 6; line(px0, y0, nx, ny, pal('y'), 2f); line(px0, y0, nx, ny, pal('W')); px0 = nx; y0 = ny }
                    if (x) c.drawColor(Color.argb(40, 255, 255, 180))
                } else {
                    // Das Skelett fällt Knochen für Knochen zusammen
                    val q = ((u - 1.35f) * 1.6f).coerceIn(0f, 1f)
                    if (q < 1f) { c.save(); c.clipRect(0f, 0f, W.toFloat(), fl + 1); fig("skelett", VX, fl + q * 14f, true); c.restore() }
                    for (i in 0 until (q * 9).toInt()) box(VX - 8 + (i * 5) % 16, fl - i % 3, 4f, 1f, pal(if (i % 2 == 0) 'w' else 'l'))
                    for (i in 0 until 4) { val s = (u + i * 0.25f) % 1f; px(VX - 4 + i * 3 + sin(s * 6f), fl - 8 - s * 16f, pal('m'), 2f) }
                }
            }
            Fatality.HIMMELFAHRT -> {
                val open = if (u < 1.5f) min(1f, u * 4f) else max(0f, 1f - (u - 1.5f) * 4f)
                box(VX - 10 * open, 0f, 20 * open, fl + 1, Color.argb(110, 255, 240, 170)); box(VX - 5 * open, 0f, 10 * open, fl + 1, Color.argb(120, 255, 252, 220))
                val y = when { u < 1.35f -> fl - (u / 1.35f) * 34f; u < 1.5f -> fl - 34f; else -> min(fl + 3, fl - 34f + (u - 1.5f) * (u - 1.5f) * 260f) }
                val landed = u > 1.9f
                if (!landed) {
                    fig(v, VX, y, true, rot = if (u > 1.5f) 180f else sin(u * 5f) * 6f)
                    if (u < 1.5f) { box(VX - 4, y - 19, 8f, 1f, Pal.GOLD); box(VX - 5, y - 18, 1f, 1f, Pal.GOLD); box(VX + 4, y - 18, 1f, 1f, Pal.GOLD); val fw = if ((u * 8).toInt() % 2 == 0) 3f else 0f; for (d in listOf(-1, 1)) { box(VX + d * 9 - 2, y - 12 - fw, 5f, 3f, pal('W')); box(VX + d * 11 - 2, y - 10 - fw, 4f, 3f, pal('w')) } }
                } else {
                    // Loch im Boden in Opferform
                    box(VX - 7, fl, 14f, 4f, pal('k')); box(VX - 9, fl + 1, 18f, 2f, pal('k')); spray(u - 1.9f, VX, fl, chars("LSs"), 14, 30f, 26f); spray(u - 1.9f, VX, fl, g, 8, 22f, 30f, 4)
                    if (u > 2.2f) { px(VX - 1, fl - 7 - (u - 2.2f) * 4, Pal.GOLD); box(VX - 4, fl - 6 - (u - 2.2f) * 4, 8f, 1f, Pal.GOLD) }
                }
                if (u in 1.3f..1.9f) { box(VX - 14, 0f, 28f, 8f, pal('t')); box(VX - 13, 1f, 26f, 6f, pal('E')); for (i in 0..4) box(VX - 10 + i * 4.5f, 3f, 3f, 2f, pal('r')) }
            }
            Fatality.TROMMELFELL -> {
                if (u < 1.25f) {
                    for (i in 0 until 4) { val r = (u * 40f + i * 9f) % 36f; ring(30f + r * 0.6f, fl - 9, r * 0.5f, pal(if (i % 2 == 0) 'c' else 'P')) }
                    val a = u * 2.2f; fig(v, VX + (if ((u * 40).toInt() % 2 == 0) a else -a), fl, true, 1f + sin(u * 50f) * 0.12f * u, 1f - sin(u * 50f) * 0.12f * u)
                    if (u > 0.6f) for (i in 0 until 5) line(VX - 4 + i * 2, fl - 14 + i * 2, VX - 6 + i * 3, fl - 9 + i * 2, pal('W'))
                } else {
                    val q = u - 1.25f; spray(q, VX, fl - 9, g, 40, 64f, 46f); pool(q, VX, g, 22f)
                    // Einzelteile: Kopf, Rumpf und ein tanzender Notenschlüssel
                    fig("$v#headonly", VX + 18 * min(q, 1f), fl + 5 - 18 * sin(min(q, 1f) * PI.toFloat()), rot = min(q, 1f) * 540f)
                    fig("$v#nohead", VX - 12 * min(q, 1f), fl + 3 - 9 * sin(min(q, 1f) * PI.toFloat()), rot = -min(q, 1f) * 270f)
                    val ny = fl - 20 - sin(q * 7f) * 3; box(VX + 1, ny, 1f, 8f, pal('c')); box(VX - 2, ny + 7, 4f, 2f, pal('c')); box(VX + 1, ny, 4f, 2f, pal('c'))
                }
            }
            Fatality.AUFGESPIESST -> {
                val h = min(22f, u * 160f); val slide = ((u - 0.7f) * 7f).coerceIn(0f, 9f)
                for (i in -2..2) { box(VX + i * 5 - 1, fl - h * (if (i == 0) 1f else 0.6f), 2f, h, pal('M')); px(VX + i * 5, fl - h * (if (i == 0) 1f else 0.6f) - 1, pal('W')) }
                fig(v, VX, fl - h * 0.55f + slide, true, rot = sin(u * 12f) * max(0f, 8f - u * 5f))
                box(VX - 1, fl - h, 2f, 5f, pal('M')); box(VX - 1, fl - h + 4, 2f, 1f, g[0])
                spray(u, VX, fl - 14, g, 18, 30f, 30f); pool(u - 0.4f, VX, g, 20f)
                // Zwei Paprika machen das Gericht komplett
                if (u > 1.2f) { box(VX - 3, fl - h - 1 + min(0f, -(1.4f - u) * 60f).coerceAtMost(0f), 6f, 3f, pal('Z')) }
                if (u > 1.4f) box(VX - 3, fl - h - 5 + min(0f, -(1.6f - u) * 60f).coerceAtMost(0f), 6f, 3f, pal('R'))
            }
            Fatality.FEUERWERK -> {
                if (u < 0.45f) { fig(v, VX + sin(u * 70f), fl, true); for (i in 0 until 6) px(VX - 6 + (i * 5 + u * 90f) % 13f, fl - (i * 3) % 6, pal(if (i % 2 == 0) 'y' else 'O'), 2f) }
                else if (u < 1f) { val q = (u - 0.45f) / 0.55f; val y = fl - q * 42f; for (i in 0 until 9) px(VX + sin(i * 2f + u * 20f) * 2f, y + 2 + i * 3, pal(if (i % 2 == 0) 'O' else 'y'), 2f); fig(v, VX, y, true, rot = q * 40f) }
                else for (b in 0 until 3) {
                    val q = (u - 1f - b * 0.3f); if (q <= 0f) continue
                    val bx = VX + listOf(0f, -26f, 16f)[b]; val by = 15f + b * 3; val r = min(17f, q * 40f); val col = listOf(g[0], pal('y'), pal('B'))[b]
                    for (i in 0 until 16) { val a = i / 16f * 2 * PI.toFloat(); for (n in 0..2) if (r - n * 4 > 0 && (q < 0.8f || (i + (u * 12).toInt()) % 3 != 0)) px(bx + cos(a) * (r - n * 4), by + sin(a) * (r - n * 4) + q * q * 5, if (n == 0) pal('W') else col) }
                    if (b == 0) { fig("$v#headonly", VX + 6 * q, by + 12 + q * 18, rot = q * 300f) }
                }
            }
            Fatality.ZERRISSEN -> {
                val gap = if (u < 0.8f) 0f else min(24f, (u - 0.8f) * 110f)
                val b = Sprites.getFlipped(v); val half = b.width / 2f; val shake = if (u < 0.8f) sin(u * 60f) * u * 2 else 0f
                for (d in listOf(-1, 1)) {
                    val x = VX + d * gap; val fall = if (u > 1.2f) min(4f, (u - 1.2f) * 20f) else 0f
                    val hx = x + d * half
                    if (u < 1.5f) { var lx = hx; while (lx in -4f..W + 4f) { box(lx, fl - 9 + shake, 3f, 1f, pal('M')); px(lx + 1, fl - 10 + shake, pal('m')); lx += d * 4 } }
                    c.save()
                    if (d < 0) c.clipRect(x - half - 1, 0f, x, fl + 1) else c.clipRect(x, 0f, x + half + 1, fl + 1)
                    fig(v, x + shake, fl + fall, true); c.restore()
                    if (gap > 0) box(x - (if (d > 0) 0 else 1), fl - 13 + fall, 1f, 12f, g[0])
                }
                if (u > 0.8f) { spray(u - 0.8f, VX, fl - 9, g, 34, 40f, 40f); pool(u - 0.9f, VX, g, 30f) }
            }
            Fatality.SCHLINGE -> {
                val up = min(1f, u * 5f); val sw = sin(u * 4f) * 22f * max(0.25f, 1f - u * 0.3f)
                c.save(); c.rotate(sw, VX, 0f)
                box(VX, 0f, 1f, 14f * up + 8, pal('T'))
                fig(v, VX, fl - 26 * up + 8, true, rot = 180f * up)
                c.restore()
                // Erst Münzen, dann die Hose
                for (i in 0 until 5) { val q = u - 0.5f - i * 0.12f; if (q > 0) px(VX - 6 + i * 3, min(fl, 34f + q * q * 60f), Pal.GOLD, 2f) }
                val q = u - 1.5f; if (q > 0) { val y = min(fl - 5, 26f + q * 26f); box(VX - 4 + sin(q * 8f) * 3, y, 8f, 3f, pal('B')); box(VX - 4 + sin(q * 8f) * 3, y + 3, 3f, 3f, pal('b')); box(VX + 1 + sin(q * 8f) * 3, y + 3, 3f, 3f, pal('b')) }
                spray(u - 0.1f, VX, fl - 14, g, 8, 20f, 20f)
            }
            Fatality.BRATHUHN -> {
                val tar = Color.argb((min(1f, u * 2.5f) * 215).toInt(), 24, 14, 10)
                val flap = u > 1f; val x = VX + (if (flap) sin(u * 5f) * 8f else 0f); val hop = if (flap) abs(sin(u * 11f)) * 5f else 0f
                if (u < 0.5f) box(VX - 6, 0f, 12f, min(fl - 14, u * 120f), pal('k'))
                fig(v, x, fl - hop, cos(u * 5f) > 0, tint = tar)
                val n = ((u - 0.5f) * 30).toInt().coerceIn(0, 22)
                for (i in 0 until n) px(x - 6 + (i * 5) % 12, fl - hop - 1 - (i * 7) % 13, pal(if (i % 3 == 0) 'w' else 'W'), 2f)
                if (flap) { val fw = if ((u * 12).toInt() % 2 == 0) 4f else 0f; for (d in listOf(-1, 1)) box(x + d * 8 - 2, fl - hop - 9 - fw, 5f, 3f, pal('W')); box(x + (if (cos(u * 5f) > 0) -9 else 7), fl - hop - 11, 3f, 2f, pal('O')) }
                for (i in 0 until 8) { val q = (u * 0.8f + i * 0.13f) % 1f; if (u > 0.4f) px(VX - 20 + i * 6 + sin(q * 6f + i) * 3, q * fl, pal('W')) }
                if (u > 2f) flame(x, fl + 1, u, 2f)
            }
            Fatality.ANGENAGELT -> {
                val x = if (u < 0.25f) VX + u / 0.25f * 24f else VX + 24f; val y = fl - 12
                val hum = if (u > 0.25f) sin(u * 60f) * max(0f, 1.2f - u) * 2 else 0f
                if (u > 1.1f) { box(x - 12, y - 14, 24f, 25f, pal('u')); box(x - 10, y - 12, 20f, 21f, pal('w')); box(x - 10, y - 12, 20f, 1f, pal('U')) }
                fig(v, x, y + 7, true, tint = if (u > 1.1f) Color.argb(50, 120, 80, 30) else 0)
                box(x - 26, y - 1 + hum, 28f, 2f, pal('T')); box(x + 1, y - 2 + hum, 3f, 4f, pal('M')); for (i in 0..2) box(x - 26 + i * 2, y - 3 + hum, 1f, 6f, pal('R'))
                spray(u - 0.2f, x, y, g, 16, 20f, 16f); if (u > 0.3f) for (i in 0 until 3) box(x - 3 + i * 3, y + 6, 1f, min(14f, (u - 0.3f) * (7 + i * 3)), g[i])
            }
            Fatality.KEGELN -> {
                val bx = -14f + u * 105f; val hitT = 0.62f
                if (u < hitT) fig(v, VX, fl, true) else {
                    val q = u - hitT
                    fig(v, VX + min(q, 0.9f) * 34f, min(fl + 2, fl - 40 * q + 45 * q * q), true, rot = min(q, 0.9f) * 700f, sy = if (q > 0.9f) 0.5f else 1f)
                    // Kegel fliegen mit
                    for (i in 0 until 5) { val kx = VX - 6 + i * 4 + (i - 1.5f) * q * 18f; val ky = min(fl, fl - (26 + i * 5) * q + 45 * q * q); box(kx, ky - 5, 3f, 5f, pal('W')); box(kx, ky - 4, 3f, 1f, pal('R')); px(kx + 1, ky - 6, pal('W')) }
                    spray(q, VX, fl - 8, g, 24, 46f, 32f)
                }
                if (bx < W + 16) { p.color = pal('k'); c.drawCircle(bx, fl - 11, 12f, p); p.color = pal('L'); c.drawCircle(bx, fl - 11, 11f, p); p.color = pal('S'); for (i in 0 until 4) { val a = u * 8f + i * 1.6f; c.drawCircle(bx + cos(a) * 6f, fl - 11 + sin(a) * 6f, 2f, p) } }
            }
            Fatality.ABSTURZ -> {
                if (u < 0.9f) {
                    val q = u / 0.9f; val y = q * q * (fl + 4)
                    c.save(); c.rotate(q * 70f, VX + 4, y); for (n in 0..1) box(VX + n * 7, y - 26, 1f, 26f, pal('T')); for (n in 0..5) box(VX, y - 24 + n * 4, 8f, 1f, pal('e')); c.restore()
                    fig(v, VX, y, true, rot = q * 400f)
                } else {
                    val q = u - 0.9f; spray(q, VX, fl, chars("LlS"), 26, 50f, 34f); spray(q, VX, fl, g, 16, 36f, 26f, 3); pool(q, VX, g, 28f)
                    box(VX - 9, fl, 18f, 3f, pal('k'))
                    // Ein Arm winkt mit weißer Fahne und sinkt dann auch noch um
                    val lean = if (u > 2f) min(80f, (u - 2f) * 260f) else sin(u * 14f) * 14f
                    if (q > 0.35f) { c.save(); c.rotate(lean, VX, fl); box(VX - 1, fl - 9, 3f, 10f, pal('n')); box(VX, fl - 20, 1f, 12f, pal('T')); box(VX + 1, fl - 20, 8f, 5f, pal('W')); box(VX + 1, fl - 16, 8f, 1f, pal('w')); c.restore() }
                }
            }
        }
    }
}

internal fun heroSpriteName(t: HeroType): String = when (t) {
    HeroType.KNAPPE -> "knappe"; HeroType.BOGEN -> "bogen"; HeroType.SCHILDRITTER -> "schild"
    HeroType.PRIESTERIN -> "priest"; HeroType.PALADIN -> "paladin"; HeroType.ALDRIC -> "aldric"
    HeroType.SPRENGMEISTER -> "sprenger"; HeroType.BANNER -> "banner"
}
