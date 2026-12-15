package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.tr
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Tech

/**
 * Technologiebaum eines Astes: sechs Ären untereinander, die Forschungen einer Ära nebeneinander.
 * Versiegelte Ären (noch nicht genug Wellen geschlagen) liegen dunkel mit Schloss.
 */
private fun toRoman(n: Int) = listOf("I", "II", "III", "IV", "V", "VI").getOrElse(n - 1) { "$n" }

@SuppressLint("ViewConstructor")
class TechTreeView(context: Context, private val game: Game, var selected: Tech?, private val branch: Int, private val onSelect: (Tech) -> Unit) : View(context) {
    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private val fill = Paint(0).apply { isFilterBitmap = false }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rects = HashMap<Tech, RectF>()
    private val techs: List<Tech> get() = Tech.entries.filter { it.branchIndex == branch && game.techAvailable(it) }
    private val rowH get() = dp(78f)
    private val rowGap get() = dp(14f)
    private val labelW get() = dp(22f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (6 * rowH + 5 * rowGap + dp(4f)).toInt())
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val gap = dp(8f)
        rects.clear()
        val list = techs
        for (era in 1..6) {
            val row = list.filter { it.tier == era }
            val y = (era - 1) * (rowH + rowGap)
            // Ärenband links: Nummer und Siegel
            val open = game.eraOpen(era)
            tp.textSize = 10f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD; tp.color = if (open) Pal.GOLD else Pal.MUTED
            c.drawText(toRoman(era), dp(2f), y + rowH / 2 + dp(4f), tp)
            if (!open) Icons.draw(c, Icon.LOCK, dp(10f), y + rowH / 2 + dp(16f), dp(12f), Pal.MUTED)
            if (row.isEmpty()) continue
            val cw = (w - labelW - gap * (row.size - 1)) / row.size
            for ((k, t) in row.withIndex()) {
                val x = labelW + k * (cw + gap)
                rects[t] = RectF(x, y, x + cw, y + rowH)
            }
        }
        // Verbindungen innerhalb des Astes
        for (t in list) for (req in listOfNotNull(t.requires, t.requires2)) {
            val a = rects[req] ?: continue
            val b = rects[t]!!
            val col = if (game.has(t)) Pal.GOLD else if (game.has(req)) Pal.BORDER_HI else Pal.BORDER
            // Pixel-Leitung mit Knick: runter, quer, runter – schwarzer Rand, farbiger Kern
            val u = Px.u
            fun q(v: Float) = kotlin.math.floor(v / u) * u
            for (pass in 0..1) {
                val o = if (pass == 0) u else 0f
                fill.color = if (pass == 0) Pal.OUTLINE else col
                if (a.top == b.top) {
                    val yy = q(a.centerY()); val xa = q(kotlin.math.min(a.right, b.right)); val xb = q(kotlin.math.max(a.left, b.left))
                    c.drawRect(kotlin.math.min(xa, xb) - o, yy - o, kotlin.math.max(xa, xb) + o, yy + u + o, fill)
                    continue
                }
                val x1 = q(a.centerX()); val x2 = q(b.centerX()); val y1 = q(a.bottom); val y2 = q(b.top); val ym = q(y2 - rowGap / 2)
                c.drawRect(x1 - o, y1, x1 + u + o, ym + u + o, fill)
                c.drawRect(kotlin.math.min(x1, x2) - o, ym - o, kotlin.math.max(x1, x2) + u + o, ym + u + o, fill)
                c.drawRect(x2 - o, ym - o, x2 + u + o, y2, fill)
            }
        }
        for (t in list) {
            val rr = rects[t] ?: continue
            val done = game.has(t)
            val can = game.canResearch(t)
            val afford = can && game.research >= game.researchCost(t)
            val sel = t == selected
            val top1 = when { done -> Color.parseColor("#4A3418"); afford -> Color.parseColor("#443A32"); can -> Color.parseColor("#302A24"); else -> Color.parseColor("#1E1A16") }
            val bot1 = when { done -> Color.parseColor("#2A1C0C"); else -> Color.parseColor("#181411") }
            @Suppress("UNUSED_VARIABLE") val unused = bot1
            Px.frame(c, rr, top1, when { sel -> Color.WHITE; done -> Pal.GOLD; afford -> Pal.GOOD; can -> Pal.BORDER_HI; else -> Pal.BORDER })
            // Name (zweizeilig)
            tp.textSize = 11.5f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD; tp.color = if (can || done) Pal.TEXT else Pal.MUTED
            val words = t.label
            val line1: String; val line2: String
            if (tp.measureText(words) > rr.width() - dp(12f) && words.contains(" ")) {
                line1 = words.substringBefore(" "); line2 = words.substringAfter(" ")
            } else { line1 = words; line2 = "" }
            while (tp.textSize > 8.5f * d && maxOf(tp.measureText(line1), tp.measureText(line2)) > rr.width() - dp(12f)) tp.textSize -= 0.5f * d
            c.drawText(TextUtils.ellipsize(line1, tp, rr.width() - dp(12f), TextUtils.TruncateAt.END).toString(), rr.left + dp(7f), rr.top + dp(20f), tp)
            if (line2.isNotEmpty()) c.drawText(TextUtils.ellipsize(line2, tp, rr.width() - dp(12f), TextUtils.TruncateAt.END).toString(), rr.left + dp(7f), rr.top + dp(35f), tp)
            // Zustand unten
            val by = rr.bottom - dp(14f)
            when {
                done -> { Icons.draw(c, Icon.CHECK, rr.left + dp(15f), by, dp(16f), Pal.GOLD); tp.color = Pal.GOLD; tp.textSize = 10.5f * d * Pal.textScale; c.drawText(tr("erforscht", "researched"), rr.left + dp(26f), by + dp(4f), tp) }
                can -> {
                    Icons.draw(c, Icon.RESEARCH, rr.left + dp(15f), by, dp(15f))
                    tp.color = if (afford) Pal.GOOD else Pal.DANGER; tp.textSize = 11f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
                    c.drawText(tr("${game.researchCost(t)} FP", "${game.researchCost(t)} RP"), rr.left + dp(26f), by + dp(4f), tp)
                }
                else -> { Icons.draw(c, Icon.LOCK, rr.left + dp(15f), by, dp(14f), Pal.MUTED); tp.color = Pal.MUTED; tp.textSize = 10f * d * Pal.textScale; c.drawText(tr("gesperrt", "locked"), rr.left + dp(26f), by + dp(4f), tp) }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            rects.entries.firstOrNull { it.value.contains(e.x, e.y) }?.let { selected = it.key; onSelect(it.key); invalidate() }
        }
        return true
    }
}
