package com.taynotfound.abyssal

import com.taynotfound.abyssal.core.tr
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
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Tech

/** Technologiebaum: vier Äste nebeneinander, drei Ären untereinander. */
@SuppressLint("ViewConstructor")
class TechTreeView(context: Context, private val game: Game, var selected: Tech?, private val onSelect: (Tech) -> Unit) : View(context) {
    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private val branches get() = if (com.taynotfound.abyssal.core.Lang.english) listOf("Digging", "Cult", "Fusion", "War") else listOf("Grabung", "Kult", "Fusion", "Krieg")
    private val eras get() = if (com.taynotfound.abyssal.core.Lang.english) listOf("Awakening", "Expansion", "Ascension") else listOf("Erwachen", "Ausbau", "Erhebung")
    private val fill = Paint(0).apply { isFilterBitmap = false }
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
            tp.textSize = 11f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD; tp.color = Pal.GOLD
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
            val col = if (game.has(t)) Pal.GOLD else if (game.has(req)) Pal.BORDER_HI else Pal.BORDER
            // Pixel-Leitung mit Knick: runter, quer, runter – schwarzer Rand, farbiger Kern
            val u = Px.u
            fun q(v: Float) = kotlin.math.floor(v / u) * u
            val x1 = q(a.centerX()); val x2 = q(b.centerX()); val y1 = q(a.bottom); val y2 = q(b.top); val ym = q((y1 + y2) / 2)
            for (pass in 0..1) {
                val o = if (pass == 0) u else 0f
                fill.color = if (pass == 0) Pal.OUTLINE else col
                c.drawRect(x1 - o, y1, x1 + u + o, ym + u + o, fill)
                c.drawRect(kotlin.math.min(x1, x2) - o, ym - o, kotlin.math.max(x1, x2) + u + o, ym + u + o, fill)
                c.drawRect(x2 - o, ym - o, x2 + u + o, y2, fill)
            }
        }
        for (t in Tech.entries) {
            val rr = rects[t]!!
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
