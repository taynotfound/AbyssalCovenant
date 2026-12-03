package com.taynotfound.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Vollbild-Szenen: Titelbild, Geschichte (seitenweise) und Spielende.
 * Zeichnet einen eingestürzten Berg, darunter glüht der Herzstein, Glut steigt auf.
 */
@SuppressLint("ViewConstructor")
class TitleView(context: Context, private val listener: Listener) : View(context) {

    interface Listener {
        fun onTitleButton(id: String)
        fun onStoryDone()
    }

    sealed class Scene {
        data class Title(val canContinue: Boolean) : Scene()
        data class Story(val pages: List<Pair<String, String>>, val finalLabel: String = "Tiefer!") : Scene()
        data class End(val victory: Boolean, val title: String, val text: String) : Scene()
    }

    var scene: Scene = Scene.Title(false)
        set(v) { field = v; page = 0; pageStart = time; invalidate() }
    var insetTop = 0
    var insetBottom = 0

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()
    private val start = System.nanoTime()
    private val time get() = (System.nanoTime() - start) / 1e9f
    private var page = 0
    private var pageStart = 0f

    private class Ember(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Float, val size: Float)
    private val embers = ArrayList<Ember>()
    private var lastT = 0f

    private class Btn(val id: String, val label: String, val primary: Boolean) { val rect = RectF() }
    private val buttons = ArrayList<Btn>()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val t = time
        val dt = (t - lastT).coerceIn(0f, 0.1f); lastT = t
        drawBackdrop(c, w, h, t, dt)
        buttons.clear()
        when (val s = scene) {
            is Scene.Title -> drawTitle(c, w, h, t, s)
            is Scene.Story -> drawStory(c, w, h, t, s)
            is Scene.End -> drawEnd(c, w, h, t, s)
        }
        postInvalidateOnAnimation()
    }

    private fun drawBackdrop(c: Canvas, w: Float, h: Float, t: Float, dt: Float) {
        fill.alpha = 255; fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#1A0F2A"), Color.parseColor("#0E0718"), Color.parseColor("#050208")), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, fill); fill.shader = null
        // Sterne
        for (i in 0 until 60) {
            val sx = Renderer.rnd(i, 1) * w; val sy = Renderer.rnd(i, 2) * h * 0.4f
            val tw = 0.5f + 0.5f * sin(t * (0.6f + Renderer.rnd(i, 3)) + i)
            fill.color = Color.argb((60 + 140 * tw).toInt(), 220, 210, 255)
            c.drawCircle(sx, sy, dp(0.6f + Renderer.rnd(i, 4) * 1.1f), fill)
        }
        // Berg mit eingestürztem Gipfel, drei Ebenen
        fun ridge(baseY: Float, amp: Float, color: Int, seed: Int, collapsed: Boolean) {
            path.reset(); path.moveTo(0f, h)
            val n = 14
            for (k in 0..n) {
                val x = w * k / n
                val center = 1f - kotlin.math.abs(k - n / 2f) / (n / 2f)
                var y = baseY - amp * center * center - Renderer.rnd(k, seed) * amp * 0.25f
                if (collapsed && k in (n / 2 - 1)..(n / 2 + 1)) y += amp * 0.35f
                path.lineTo(x, y)
            }
            path.lineTo(w, h); path.close()
            fill.color = color; c.drawPath(path, fill)
        }
        ridge(h * 0.46f, h * 0.2f, Color.parseColor("#22143A"), 7, true)
        ridge(h * 0.56f, h * 0.14f, Color.parseColor("#170C26"), 9, false)
        ridge(h * 0.66f, h * 0.08f, Color.parseColor("#0D0617"), 11, false)
        // Riss: glühende Spalte im Berg
        val gx = w * 0.5f; val gy = h * 0.42f
        stroke.color = Renderer.withAlpha(Pal.EMBER, 200); stroke.strokeWidth = dp(2.5f)
        path.reset(); path.moveTo(gx, gy); path.lineTo(gx - dp(8f), gy + dp(30f)); path.lineTo(gx + dp(6f), gy + dp(60f)); path.lineTo(gx - dp(4f), gy + dp(95f))
        c.drawPath(path, stroke)
        // Herzstein tief unten
        val hx = w / 2; val hy = min(h * 0.6f, h - insetBottom - dp(310f))
        val pulse = 0.85f + 0.15f * sin(t * 1.8f)
        fill.alpha = 255; fill.shader = RadialGradient(hx, hy, w * 0.6f * pulse, intArrayOf(Color.argb(150, 255, 122, 47), Color.argb(40, 255, 80, 20), Color.TRANSPARENT), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(hx, hy, w * 0.6f * pulse, fill); fill.shader = null
        val s = dp(34f); val by = hy + sin(t * 1.4f) * dp(5f)
        path.reset(); path.moveTo(hx, by - s * 1.5f); path.lineTo(hx + s, by); path.lineTo(hx, by + s * 1.3f); path.lineTo(hx - s, by); path.close()
        fill.alpha = 255; fill.shader = LinearGradient(hx - s, by - s, hx + s, by + s, Color.parseColor("#FFE08A"), Pal.EMBER, Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = dp(3f); c.drawPath(path, stroke)
        fill.color = Color.argb(170, 255, 250, 220)
        path.reset(); path.moveTo(hx - dp(4f), by - s * 1.2f); path.lineTo(hx - s * 0.65f, by - dp(2f)); path.lineTo(hx - dp(10f), by - dp(2f)); path.close(); c.drawPath(path, fill)
        // Runen um den Stein
        for (k in 0 until 10) {
            val a = t * 0.4f + k * 2 * PI.toFloat() / 10
            fill.color = Renderer.withAlpha(Pal.EMBER, 180)
            c.drawCircle(hx + cos(a) * s * 2.3f, by + sin(a) * s * 0.8f, dp(2.4f), fill)
        }
        // Glut
        if (embers.size < 70 && Math.random() < 0.5) embers += Ember(hx + (Math.random().toFloat() - 0.5f) * w * 0.5f, hy + dp(20f), (Math.random().toFloat() - 0.5f) * dp(14f), -dp(20f + Math.random().toFloat() * 40f), 4f, dp(1f + Math.random().toFloat() * 2f))
        val it = embers.iterator()
        while (it.hasNext()) {
            val e = it.next(); e.life -= dt; e.x += e.vx * dt + sin(t * 2f + e.y) * dp(0.3f); e.y += e.vy * dt
            if (e.life <= 0f) { it.remove(); continue }
            fill.color = Color.argb((255 * min(1f, e.life / 2f)).toInt(), 255, 160, 70)
            c.drawCircle(e.x, e.y, e.size, fill)
        }
        // Abdunkeln unten für Text
        fill.alpha = 255; fill.shader = LinearGradient(0f, h * 0.55f, 0f, h, Color.TRANSPARENT, Color.argb(220, 5, 2, 8), Shader.TileMode.CLAMP)
        c.drawRect(0f, h * 0.55f, w, h, fill); fill.shader = null
    }

    private fun centered(c: Canvas, s: String, x: Float, y: Float, sp: Float, color: Int, serif: Boolean = false, bold: Boolean = false, spacing: Float = 0f) {
        tp.textSize = sp * d; tp.color = color; tp.typeface = if (serif) Pal.SERIF else if (bold) Pal.SANS_BOLD else Pal.SANS
        tp.letterSpacing = spacing; tp.textAlign = Paint.Align.CENTER
        c.drawText(s, x, y, tp)
        tp.letterSpacing = 0f; tp.textAlign = Paint.Align.LEFT
    }

    private fun button(c: Canvas, b: Btn, x: Float, y: Float, w: Float) {
        b.rect.set(x - w / 2, y, x + w / 2, y + dp(52f))
        if (b.primary) {
            fill.alpha = 255; fill.shader = LinearGradient(0f, b.rect.top, 0f, b.rect.bottom, Color.parseColor("#F7CF6E"), Color.parseColor("#C98E2E"), Shader.TileMode.CLAMP)
            c.drawRoundRect(b.rect, dp(14f), dp(14f), fill); fill.shader = null
            stroke.color = Color.parseColor("#FFE6A0"); stroke.strokeWidth = dp(1.5f); c.drawRoundRect(b.rect, dp(14f), dp(14f), stroke)
            centered(c, b.label, x, b.rect.centerY() + dp(6f), 17f, Color.parseColor("#2A1406"), bold = true)
        } else {
            fill.color = Color.argb(200, 30, 18, 42); c.drawRoundRect(b.rect, dp(14f), dp(14f), fill)
            stroke.color = Pal.BORDER_HI; stroke.strokeWidth = dp(1.2f); c.drawRoundRect(b.rect, dp(14f), dp(14f), stroke)
            centered(c, b.label, x, b.rect.centerY() + dp(6f), 16f, Pal.TEXT, bold = true)
        }
        buttons += b
    }

    private fun drawTitle(c: Canvas, w: Float, h: Float, t: Float, s: Scene.Title) {
        val ty = insetTop + h * 0.16f
        // Titel mit Glühen
        tp.setShadowLayer(dp(16f), 0f, 0f, Renderer.withAlpha(Pal.EMBER, 200))
        centered(c, "ABYSSAL", w / 2, ty, 44f, Color.parseColor("#FFE6B0"), serif = true, spacing = 0.12f)
        centered(c, "COVENANT", w / 2, ty + dp(48f), 44f, Color.parseColor("#FFE6B0"), serif = true, spacing = 0.12f)
        tp.clearShadowLayer()
        centered(c, "Der Bund der Tiefe", w / 2, ty + dp(82f), 15f, Pal.DIM, serif = true, spacing = 0.2f)
        // Knöpfe
        var y = h - insetBottom - dp(52f) * 3 - dp(12f) * 2 - dp(54f)
        val bw = min(w - dp(64f), dp(320f))
        if (s.canContinue) { button(c, Btn("continue", "Fortsetzen", true), w / 2, y, bw); y += dp(64f) }
        button(c, Btn("new", "Neues Spiel", !s.canContinue), w / 2, y, bw); y += dp(64f)
        button(c, Btn("handbook", "Handbuch", false), w / 2, y, bw)
        centered(c, "Alpha 0.2 · „Tiefer!“ – „Und weiter!“", w / 2, h - insetBottom - dp(18f), 11f, Pal.MUTED)
    }

    private fun drawStory(c: Canvas, w: Float, h: Float, t: Float, s: Scene.Story) {
        val (title, body) = s.pages[page]
        val a = min(1f, (t - pageStart) / 0.6f)
        val alpha = (255 * a).toInt()
        val pad = dp(28f)
        val top = insetTop + h * 0.12f
        tp.setShadowLayer(dp(12f), 0f, 0f, Renderer.withAlpha(Pal.EMBER, (160 * a).toInt()))
        centered(c, title, w / 2, top, 30f, Renderer.withAlpha(Color.parseColor("#FFE6B0"), alpha), serif = true)
        tp.clearShadowLayer()
        stroke.color = Renderer.withAlpha(Pal.GOLD, (180 * a).toInt()); stroke.strokeWidth = dp(1.2f)
        c.drawLine(w / 2 - dp(60f), top + dp(16f), w / 2 + dp(60f), top + dp(16f), stroke)
        tp.textSize = 17f * d; tp.typeface = Pal.SERIF; tp.color = Renderer.withAlpha(Pal.TEXT, alpha)
        tp.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL)
        val layout = StaticLayout.Builder.obtain(body, 0, body.length, tp, (w - 2 * pad).toInt()).setLineSpacing(0f, 1.3f).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        // Halbtransparente Tafel hinter dem Text
        r.set(pad - dp(14f), top + dp(32f), w - pad + dp(14f), top + dp(52f) + layout.height + dp(20f))
        fill.color = Color.argb((150 * a).toInt(), 10, 4, 18); c.drawRoundRect(r, dp(18f), dp(18f), fill)
        c.save(); c.translate(pad, top + dp(52f)); layout.draw(c); c.restore()
        // Seitenpunkte
        val dy = h - insetBottom - dp(100f)
        for (i in s.pages.indices) {
            fill.color = if (i == page) Pal.GOLD else Pal.MUTED
            c.drawCircle(w / 2 + (i - (s.pages.size - 1) / 2f) * dp(16f), dy, dp(if (i == page) 4.5f else 3f), fill)
        }
        val last = page == s.pages.size - 1
        val bw = min(w - dp(64f), dp(300f))
        button(c, Btn("next", if (last) s.finalLabel else "Weiter", true), w / 2, h - insetBottom - dp(80f), bw)
        if (!last && s.pages.size > 1) {
            val b = Btn("skip", "Überspringen", false)
            b.rect.set(w - dp(130f), insetTop + dp(12f), w - dp(14f), insetTop + dp(46f))
            fill.color = Color.argb(150, 30, 18, 42); c.drawRoundRect(b.rect, dp(12f), dp(12f), fill)
            centered(c, b.label, b.rect.centerX(), b.rect.centerY() + dp(5f), 13f, Pal.DIM, bold = true)
            buttons += b
        }
    }

    private fun drawEnd(c: Canvas, w: Float, h: Float, t: Float, s: Scene.End) {
        val top = insetTop + h * 0.18f
        tp.setShadowLayer(dp(16f), 0f, 0f, Renderer.withAlpha(if (s.victory) Pal.GOLD else Pal.DANGER, 220))
        centered(c, if (s.victory) "SIEG" else "NIEDERLAGE", w / 2, top, 42f, if (s.victory) Color.parseColor("#FFE6B0") else Color.parseColor("#FFB0B0"), serif = true, spacing = 0.15f)
        tp.clearShadowLayer()
        centered(c, s.title, w / 2, top + dp(40f), 18f, Pal.TEXT, serif = true)
        val pad = dp(32f)
        tp.textSize = 15f * d; tp.color = Pal.DIM; tp.typeface = Pal.SANS
        val layout = StaticLayout.Builder.obtain(s.text, 0, s.text.length, tp, (w - 2 * pad).toInt()).setLineSpacing(0f, 1.25f).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        c.save(); c.translate(pad, top + dp(70f)); layout.draw(c); c.restore()
        val bw = min(w - dp(64f), dp(300f))
        button(c, Btn("new", "Neues Spiel", true), w / 2, h - insetBottom - dp(150f), bw)
        button(c, Btn("look", "Dungeon ansehen", false), w / 2, h - insetBottom - dp(86f), bw)
    }

    private var downBtn: Btn? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> downBtn = buttons.firstOrNull { it.rect.contains(e.x, e.y) }
            MotionEvent.ACTION_UP -> {
                val b = buttons.firstOrNull { it.rect.contains(e.x, e.y) }
                if (b != null && b.id == downBtn?.id) {
                    performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    click(b.id)
                } else if (b == null && scene is Scene.Story && time - pageStart > 0.6f) click("next")
            }
        }
        return true
    }

    private fun click(id: String) {
        val s = scene
        if (s is Scene.Story) {
            when (id) {
                "next" -> if (page < s.pages.size - 1) { page++; pageStart = time } else listener.onStoryDone()
                "skip" -> listener.onStoryDone()
            }
            return
        }
        listener.onTitleButton(id)
    }
}
