package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pixel-Rahmen im Stil alter Dungeon-Spiele: harte Kanten, abgeschnittene Ecken, Lichtkante oben links,
 * Schattenkante unten rechts. Keine Verläufe, keine runden Ecken.
 */
object Px {
    /** Größe eines „Rahmenpixels“ in Bildschirmpixeln. */
    var u = 3f
        private set

    fun init(ctx: Context) {
        u = max(2f, (ctx.resources.displayMetrics.density * 1.15f).roundToInt().toFloat())
    }

    private val p = Paint(0).apply { isFilterBitmap = false } // ohne Kantenglättung
    private val r = RectF()

    fun lighten(c: Int, t: Float) = Renderer.lerpColor(c, Color.argb(Color.alpha(c), 255, 240, 210), t)
    fun darken(c: Int, t: Float) = Renderer.lerpColor(c, Color.argb(Color.alpha(c), 0, 0, 0), t)

    private fun rect(c: Canvas, l: Float, t: Float, rr: Float, b: Float, color: Int) {
        if (rr <= l || b <= t) return
        p.color = color
        c.drawRect(l, t, rr, b, p)
    }

    /**
     * Rahmen um [rect]: schwarze Kontur, Randfarbe [border], Füllung [fill] mit Lichtkante.
     * [alpha] blendet alles gemeinsam aus.
     */
    fun frame(c: Canvas, rect: RectF, fill: Int, border: Int = Pal.BORDER, alpha: Int = 255, outline: Int = Pal.OUTLINE, thin: Boolean = false) {
        val u = if (thin) max(2f, this.u - 1f) else this.u
        val l = floor(rect.left); val t = floor(rect.top); val rr = floor(rect.right); val b = floor(rect.bottom)
        fun a(col: Int) = Renderer.withAlpha(col, Color.alpha(col) * alpha / 255)
        // Kontur mit abgeschnittenen Ecken
        rect(c, l + u, t, rr - u, b, a(outline))
        rect(c, l, t + u, rr, b - u, a(outline))
        // Randring
        rect(c, l + u, t + u, rr - u, b - u, a(border))
        // Füllung
        rect(c, l + 2 * u, t + 2 * u, rr - 2 * u, b - 2 * u, a(fill))
        // Lichtkante oben/links, Schatten unten/rechts
        rect(c, l + 2 * u, t + 2 * u, rr - 2 * u, t + 3 * u, a(lighten(fill, 0.13f)))
        rect(c, l + 2 * u, t + 3 * u, l + 3 * u, b - 3 * u, a(lighten(fill, 0.07f)))
        rect(c, l + 2 * u, b - 3 * u, rr - 2 * u, b - 2 * u, a(darken(fill, 0.32f)))
        rect(c, rr - 3 * u, t + 3 * u, rr - 2 * u, b - 3 * u, a(darken(fill, 0.22f)))
        // Nieten in den Ecken des Randrings
        if (!thin && rr - l > 10 * u && b - t > 6 * u) {
            val rivet = a(lighten(border, 0.35f))
            rect(c, l + u, t + u, l + 2 * u, t + 2 * u, rivet)
            rect(c, rr - 2 * u, t + u, rr - u, t + 2 * u, rivet)
        }
    }

    /** Leerer Pixel-Umriss (für Markierungen). */
    fun outline(c: Canvas, rect: RectF, color: Int, width: Float = u) {
        val l = floor(rect.left); val t = floor(rect.top); val rr = floor(rect.right); val b = floor(rect.bottom)
        rect(c, l + width, t, rr - width, t + width, color)
        rect(c, l + width, b - width, rr - width, b, color)
        rect(c, l, t + width, l + width, b - width, color)
        rect(c, rr - width, t + width, rr, b - width, color)
    }

    /** Verlauf ohne Verlauf: feste Stufen aus Pixelbändern, von [opaqueTop] deckend zum anderen Ende durchsichtig. */
    fun scrim(c: Canvas, l: Float, t: Float, rr: Float, b: Float, color: Int, opaqueTop: Boolean, steps: Int = 4) {
        val band = 2 * u
        val fade = min(steps * band, b - t)
        val solidT = if (opaqueTop) t else t + fade
        val solidB = if (opaqueTop) b - fade else b
        rect(c, l, floor(solidT), rr, floor(solidB), color)
        for (i in 0 until steps) {
            val a = Color.alpha(color) * (steps - i) / (steps + 1)
            val col = Renderer.withAlpha(color, a)
            if (opaqueTop) rect(c, l, floor(solidB + i * band), rr, floor(solidB + (i + 1) * band), col)
            else rect(c, l, floor(solidT - (i + 1) * band), rr, floor(solidT - i * band), col)
        }
    }

    /** Ring aus Pixelpunkten (z. B. Tageszeit), [frac] der Punkte leuchtet. */
    fun pipRing(c: Canvas, cx: Float, cy: Float, radius: Float, frac: Float, on: Int, off: Int, n: Int = 12) {
        val lit = (frac * n).toInt()
        for (i in 0 until n) {
            val a = -Math.PI / 2 + i * 2 * Math.PI / n
            val x = floor((cx + kotlin.math.cos(a).toFloat() * radius) / u) * u
            val y = floor((cy + kotlin.math.sin(a).toFloat() * radius) / u) * u
            rect(c, x - u, y - u, x + u, y + u, Pal.OUTLINE)
            rect(c, x - u + 1, y - u + 1, x + u - 1, y + u - 1, if (i < lit) on else off)
        }
    }

    /** Pfeil nach unten aus gestapelten Pixelreihen, Spitze bei [tipY]. */
    fun arrowDown(c: Canvas, cx: Float, tipY: Float, color: Int, rows: Int = 5) {
        val x0 = floor(cx / u) * u
        for (i in 0 until rows) {
            val half = (rows - i) * u
            val y = floor(tipY - (i + 1) * u)
            rect(c, x0 - half - u, y - u, x0 + half + u, y + u, Pal.OUTLINE)
        }
        for (i in 0 until rows) {
            val half = (rows - 1 - i) * u
            val y = floor(tipY - (i + 1) * u)
            rect(c, x0 - half, y, x0 + half + u, y + u, if (i == rows - 1) lighten(color, 0.3f) else color)
        }
    }

    private val bp = Paint(0).apply { isFilterBitmap = false }
    private val dst = RectF()

    /** Sprite ganzzahlig vergrößert zentriert zeichnen; Größe höchstens [maxSize]. */
    fun sprite(c: Canvas, bmp: android.graphics.Bitmap, cx: Float, cy: Float, maxSize: Float, alpha: Int = 255) {
        // Halbe Schritte sind erlaubt, weil die Feinzeichnung doppelt so viele Pixel hat.
        val k = max(1f, floor(maxSize * 2 / max(bmp.width, bmp.height)) / 2f)
        val l = floor(cx - bmp.width * k / 2); val t = floor(cy - bmp.height * k / 2)
        dst.set(l, t, l + bmp.width * k, t + bmp.height * k)
        bp.alpha = alpha
        c.drawBitmap(Sprites.fine(bmp), null, dst, bp)
    }

    /** Weicher Schein als gerasterte Pixelscheibe in drei Stufen (kein Verlauf). */
    fun halo(c: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val cell = u
        val n = (radius / cell).toInt()
        val x0 = floor(cx / cell); val y0 = floor(cy / cell)
        for (j in -n..n) for (i in -n..n) {
            val d = kotlin.math.sqrt((i * i + j * j).toFloat()) / n
            if (d > 1f) continue
            val step = when { d < 0.45f -> 3; d < 0.75f -> 2; else -> 1 }
            if (step == 1 && (i + j) and 1 == 1) continue
            rect(c, (x0 + i) * cell, (y0 + j) * cell, (x0 + i + 1) * cell, (y0 + j + 1) * cell, Renderer.withAlpha(color, Color.alpha(color) * step / 3))
        }
    }

    /** Pixel-Balken mit Rille, Füllung und Glanzlinie. */
    fun bar(c: Canvas, rect: RectF, frac: Float, color: Int) {
        val u = max(2f, this.u - 1f)
        rect(c, rect.left, rect.top, rect.right, rect.bottom, Pal.OUTLINE)
        rect(c, rect.left + u, rect.top + u, rect.right - u, rect.bottom - u, darken(Pal.PANEL2, 0.2f))
        val fx = rect.left + u + (rect.width() - 2 * u) * frac.coerceIn(0f, 1f)
        rect(c, rect.left + u, rect.top + u, fx, rect.bottom - u, color)
        rect(c, rect.left + u, rect.top + u, fx, rect.top + 2 * u, lighten(color, 0.35f))
    }
}

/** Pixel-Rahmen als Hintergrund für normale Views. */
class PixelFrameDrawable(private val fill: Int, private val border: Int, private val thin: Boolean = false) : Drawable() {
    private val r = RectF()
    private var a = 255
    override fun draw(canvas: Canvas) {
        r.set(bounds)
        Px.frame(canvas, r, fill, border, a, thin = thin)
    }
    override fun setAlpha(alpha: Int) { a = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
