package com.taynotfound.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Tech

/** Technologiebaum: vier Äste nebeneinander, drei Ären untereinander. */
@SuppressLint("ViewConstructor")
class TechTreeView(context: Context, private val game: Game, var selected: Tech?, private val onSelect: (Tech) -> Unit) : View(context) {
    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private val branches = listOf("Grabung", "Kult", "Fusion", "Krieg")
    private val eras = listOf("Erwachen", "Ausbau", "Erhebung")
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rects = HashMap<Tech, RectF>()
    private val branchIcons = listOf(Icon.PICK, Icon.EYE, Icon.FUSION, Icon.SWORD)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (dp(28f) + 3 * dp(92f) + 2 * dp(16f)).toInt())
    }

    private fun pos(t: Tech): Pair<Int, Int> = branches.indexOf(t.branch) to eras.indexOf(t.era)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val gap = dp(8f)
        val cw = (w - gap * 3) / 4
        val ch = dp(92f)
        val top = dp(28f)
        for ((i, b) in branches.withIndex()) {
            val x = i * (cw + gap)
            Icons.draw(c, branchIcons[i], x + dp(10f), dp(12f), dp(16f))
            tp.textSize = 11f * d; tp.typeface = Pal.SANS_BOLD; tp.color = Pal.GOLD
            c.drawText(b.uppercase(), x + dp(22f), dp(16f), tp)
        }
        rects.clear()
        for (t in Tech.entries) {
            val (col, row) = pos(t)
            val x = col * (cw + gap); val y = top + row * (ch + dp(16f))
            rects[t] = RectF(x, y, x + cw, y + ch)
        }
        // Verbindungen
        for (t in Tech.entries) {
            val req = t.requires ?: continue
            val a = rects[req]!!; val b = rects[t]!!
            stroke.color = if (game.has(t)) Pal.GOLD else if (game.has(req)) Pal.BORDER_HI else Pal.BORDER
            stroke.strokeWidth = dp(3f)
            c.drawLine(a.centerX(), a.bottom, b.centerX(), b.top, stroke)
        }
        for (t in Tech.entries) {
            val rr = rects[t]!!
            val done = game.has(t)
            val can = game.canResearch(t)
            val afford = can && game.research >= game.researchCost(t)
            val sel = t == selected
            val top1 = when { done -> Color.parseColor("#4A3418"); afford -> Color.parseColor("#3A2650"); can -> Color.parseColor("#2A1C38"); else -> Color.parseColor("#1A1222") }
            val bot1 = when { done -> Color.parseColor("#2A1C0C"); else -> Color.parseColor("#150D1C") }
            fill.alpha = 255; fill.shader = LinearGradient(0f, rr.top, 0f, rr.bottom, top1, bot1, Shader.TileMode.CLAMP)
            c.drawRoundRect(rr, dp(12f), dp(12f), fill); fill.shader = null
            stroke.color = when { sel -> Color.WHITE; done -> Pal.GOLD; afford -> Pal.GOOD; can -> Pal.BORDER_HI; else -> Pal.BORDER }
            stroke.strokeWidth = dp(if (sel) 2.4f else 1.3f)
            c.drawRoundRect(rr, dp(12f), dp(12f), stroke)
            // Name (zweizeilig)
            tp.textSize = 11.5f * d; tp.typeface = Pal.SANS_BOLD; tp.color = if (can || done) Pal.TEXT else Pal.MUTED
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
                done -> { Icons.draw(c, Icon.CHECK, rr.left + dp(15f), by, dp(16f), Pal.GOLD); tp.color = Pal.GOLD; tp.textSize = 10.5f * d; c.drawText("erforscht", rr.left + dp(26f), by + dp(4f), tp) }
                can -> {
                    Icons.draw(c, Icon.RESEARCH, rr.left + dp(15f), by, dp(15f))
                    tp.color = if (afford) Pal.GOOD else Pal.DANGER; tp.textSize = 11f * d; tp.typeface = Pal.SANS_BOLD
                    c.drawText("${game.researchCost(t)} FP", rr.left + dp(26f), by + dp(4f), tp)
                }
                else -> { Icons.draw(c, Icon.LOCK, rr.left + dp(15f), by, dp(14f), Pal.MUTED); tp.color = Pal.MUTED; tp.textSize = 10f * d; c.drawText("gesperrt", rr.left + dp(26f), by + dp(4f), tp) }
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
