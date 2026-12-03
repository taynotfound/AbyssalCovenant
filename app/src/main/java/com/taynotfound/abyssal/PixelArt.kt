package com.taynotfound.abyssal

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
