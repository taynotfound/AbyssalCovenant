package de.taymaerz.abyssal

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.round

private val iconPaint = Paint(0).apply { isFilterBitmap = false }
private val iconRect = RectF()

/** Das Leitbild eines Zaubers (Leiste und Buch), in ganzen Kunstpixeln. */
internal fun spellIcon(c: Canvas, motif: String, cx: Float, cy: Float, size: Float, alpha: Int) {
    val k = max(1, round(size / 16f).toInt()) * 16f
    val l = round(cx - k / 2); val t = round(cy - k / 2)
    iconRect.set(l, t, l + k, t + k)
    iconPaint.alpha = alpha
    c.drawBitmap(Sprites.fine(Sprites.get("s_$motif")), null, iconRect, iconPaint)
}
