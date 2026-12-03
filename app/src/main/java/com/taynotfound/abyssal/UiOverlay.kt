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
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import com.taynotfound.abyssal.core.Card
import com.taynotfound.abyssal.core.CardKind
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Hint
import com.taynotfound.abyssal.core.Objectives
import com.taynotfound.abyssal.core.Spell
import kotlin.math.min
import kotlin.math.sin

enum class Dock(val label: String, val icon: Icon) {
    HAND("Hand", Icon.HAND), BUILD("Bauen", Icon.HAMMER), SPELLS("Zauber", Icon.SPELL), CREATURES("Kreaturen", Icon.FUSION),
    RESEARCH("Forschung", Icon.BOOK), CULT("Kult", Icon.EYE), CELLS("Zellen", Icon.MAP),
}

fun Hint.dock(): Dock? = when (this) {
    Hint.DIG, Hint.ROOMS, Hint.BUILDINGS, Hint.TRAPS -> Dock.BUILD
    Hint.RESEARCH -> Dock.RESEARCH
    Hint.CULT -> Dock.CULT
    Hint.CREATURES -> Dock.CREATURES
    Hint.EXPEDITIONS -> Dock.CELLS
    Hint.HAND -> Dock.HAND
    Hint.NONE -> null
}

/**
 * Alles, was über dem Spielfeld liegt und kein scrollbares Menü ist: Kopfzeile, Leiste unten,
 * Meldungen, Berater, Werkzeug-Chip und Zauberleiste. Berührungen außerhalb davon gehen an das Spielfeld.
 */
@SuppressLint("ViewConstructor")
class UiOverlay(context: Context, private val host: Host) : View(context) {

    interface Host {
        val game: Game
        val mode: Mode
        val userPaused: Boolean
        val speed: Float
        val advisor: AdvisorMsg?
        val activeDock: Dock
        fun onDock(d: Dock)
        fun onSpeed()
        fun onMenu()
        fun onSpell(s: Spell)
        fun onModeDone()
        fun onAdvisorAction()
        fun onAdvisorDismiss()
        fun onBanner(card: Card)
        fun onObjective()
        fun onMood()
        fun modeInfo(): String
        fun dockBadge(d: Dock): Boolean
    }

    var insetTop = 0
    var insetBottom = 0
    var spellBarOpen = false

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    private val path = Path()

    // Layout-Ergebnisse
    var hudBottom = 0f; private set
    var dockTop = 0f; private set
    private val dockRects = Dock.entries.map { RectF() }
    private val speedRect = RectF(); private val menuRect = RectF(); private val objRect = RectF(); private val moodRect = RectF()
    private val hudRect = RectF(); private val dockRect = RectF()
    private val modeRect = RectF(); private val modeDoneRect = RectF()
    private val spellRects = Spell.entries.map { RectF() }
    private val spellBarRect = RectF()
    private val advisorRect = RectF(); private val advisorActionRect = RectF(); private val advisorOkRect = RectF()

    class Banner(val card: Card, val born: Long) { val rect = RectF() }
    private val banners = ArrayList<Banner>()

    fun pushBanner(card: Card) {
        banners += Banner(card, System.currentTimeMillis())
        while (banners.size > 2) banners.removeAt(0)
    }

    private var toastText: String? = null
    private var toastAt = 0L
    fun toast(msg: String) { toastText = msg; toastAt = System.currentTimeMillis() }

    private val start = System.nanoTime()
    private val time get() = (System.nanoTime() - start) / 1e9f

    // =====================================================================

    override fun onDraw(c: Canvas) {
        val g = host.game
        val w = width.toFloat()
        drawHud(c, g, w)
        drawDock(c, g, w)
        var y = dockTop - dp(8f)
        modeRect.setEmpty(); spellBarRect.setEmpty(); advisorRect.setEmpty()
        if (host.mode != Mode.Hand) y = drawModeChip(c, w, y) - dp(8f)
        if (spellBarOpen || g.waveActive || host.mode is Mode.Cast) y = drawSpellBar(c, g, w, y) - dp(8f)
        objRect.setEmpty()
        val adv = host.advisor
        if (adv != null) y = drawAdvisor(c, w, y, adv) - dp(8f)
        else if (g.objective != null && host.mode == Mode.Hand && !g.waveActive) y = drawQuest(c, g, w, y) - dp(8f)
        drawBanners(c, w)
        drawToast(c, w, y)
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, sizeSp: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT, serif: Boolean = false) {
        tp.textSize = sizeSp * d
        tp.color = color
        tp.typeface = if (serif) Pal.SERIF else if (bold) Pal.SANS_BOLD else Pal.SANS
        tp.textAlign = align
        c.drawText(s, x, y, tp)
        tp.textAlign = Paint.Align.LEFT
    }

    private fun pill(c: Canvas, rect: RectF, top: Int = Color.parseColor("#24172F"), bottom: Int = Color.parseColor("#190F22"), border: Int = Pal.BORDER, radius: Float = rect.height() / 2) {
        fill.alpha = 255; fill.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, top, bottom, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, radius, radius, fill); fill.shader = null
        stroke.color = border; stroke.strokeWidth = dp(1f)
        c.drawRoundRect(rect, radius, radius, stroke)
    }

    // ---------------------------------------------------------------- Kopfzeile

    private val resRects = ArrayList<Pair<RectF, String>>()

    private fun drawHud(c: Canvas, g: Game, w: Float) {
        val pad = dp(8f)
        val gap = dp(6f)
        val row1 = dp(36f); val row2 = dp(32f)
        val h = insetTop + dp(6f) + row1 + gap + row2 + dp(8f)
        hudRect.set(0f, 0f, w, h)
        fill.alpha = 255; fill.shader = LinearGradient(0f, 0f, 0f, h + dp(16f), intArrayOf(Color.argb(245, 12, 6, 18), Color.argb(225, 16, 9, 24), Color.argb(0, 14, 7, 20)), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h + dp(16f), fill); fill.shader = null

        // Zeile 1: alle Vorräte in einer Leiste
        var y = insetTop + dp(6f)
        r.set(pad, y, w - pad, y + row1); pill(c, r, radius = dp(12f))
        val foodRate = g.foodRate() - g.foodUse()
        data class Res(val icon: Icon, val value: String, val color: Int, val info: String)
        val items = buildList {
            add(Res(Icon.GOLD, g.gold.toInt().toString(), if (g.gold >= g.storage - 1f) Pal.EMBER else Pal.TEXT,
                "Gold ${g.gold.toInt()}/${g.storage.toInt()} · ${rate(g.goldRate())} aus dem Zehnt"))
            add(Res(Icon.BASALT, g.basalt.toInt().toString(), Pal.TEXT, "Basalt ${g.basalt.toInt()}/${g.storage.toInt()} · aus dem Graben"))
            add(Res(Icon.FOOD, g.food.toInt().toString(), if (foodRate < -0.05f) Color.parseColor("#FF8A8A") else Pal.TEXT,
                "Nahrung ${g.food.toInt()} · ${rate(foodRate)} (Pilzfarm minus Verbrauch)"))
            add(Res(Icon.ESSENCE, g.essence.toInt().toString(), Pal.TEXT, "Essenz ${g.essence.toInt()}/${g.essenceCap.toInt()} · ${rate(g.essenceRate())} aus dem Tempel"))
            add(Res(Icon.RESEARCH, g.research.toInt().toString(), Pal.TEXT, "Forschung ${g.research.toInt()} FP · ${rate(g.researchRate())}"))
            if (g.relics > 0) add(Res(Icon.RELIC, g.relics.toString(), Pal.TEXT, "Relikte: im Kult weihen für mehr Bindung"))
        }
        resRects.clear()
        val segW = (w - 2 * pad - dp(8f)) / items.size
        items.forEachIndexed { i, it ->
            val x = pad + dp(4f) + i * segW
            resRects += RectF(x, y, x + segW, y + row1) to it.info
            tp.textSize = 14f * d; tp.typeface = Pal.SANS_BOLD
            val tw = tp.measureText(it.value)
            val total = dp(20f) + dp(4f) + tw
            val sx = x + (segW - total) / 2
            Icons.draw(c, it.icon, sx + dp(10f), y + row1 / 2, dp(19f))
            text(c, it.value, sx + dp(24f), y + row1 / 2 + dp(5f), 14f, it.color, bold = true)
            if (i > 0) { fill.color = Renderer.withAlpha(Pal.BORDER, 160); c.drawRect(x, y + dp(9f), x + dp(1f), y + row1 - dp(9f), fill) }
        }
        y += row1 + gap

        // Zeile 2: Tag · Welle · Stimmung · Tempo · Menü
        val menuW = dp(40f); val speedW = dp(50f); val moodW = dp(56f); val dayW = dp(74f)
        menuRect.set(w - pad - menuW, y, w - pad, y + row2)
        speedRect.set(menuRect.left - gap - speedW, y, menuRect.left - gap, y + row2)
        moodRect.set(speedRect.left - gap - moodW, y, speedRect.left - gap, y + row2)
        r.set(pad, y, pad + dayW, y + row2); pill(c, r)
        val night = g.phaseName == "Nacht" || g.phaseName == "Abend"
        val prog = (g.dayTime / com.taynotfound.abyssal.core.Balance.DAY_SECONDS).coerceIn(0f, 1f)
        val icx = pad + dp(16f); val icy = y + row2 / 2
        stroke.color = Renderer.withAlpha(Pal.BORDER_HI, 160); stroke.strokeWidth = dp(2f)
        c.drawCircle(icx, icy, dp(10f), stroke)
        stroke.color = Pal.GOLD; r.set(icx - dp(10f), icy - dp(10f), icx + dp(10f), icy + dp(10f))
        c.drawArc(r, -90f, 360f * prog, false, stroke)
        Icons.draw(c, if (night) Icon.MOON else Icon.SUN, icx, icy, dp(13f))
        text(c, "Tag ${g.day}", pad + dp(31f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)

        val waveL = pad + dayW + gap; val waveR = moodRect.left - gap
        r.set(waveL, y, waveR, y + row2)
        val urgent = g.waveActive || (g.secondsToWave in 0f..30f)
        val pulse = 0.5f + 0.5f * sin(time * 6f)
        if (urgent) pill(c, r, Renderer.lerpColor(Color.parseColor("#4A1420"), Color.parseColor("#6A1A28"), pulse), Color.parseColor("#2A0A12"), Pal.DANGER)
        else pill(c, r)
        Icons.draw(c, Icon.SWORD, waveL + dp(15f), y + row2 / 2, dp(15f))
        val waveText = when {
            g.victory -> "Sieg!"
            g.gameOver -> "Gefallen"
            g.waveActive -> "${g.heroes.size + g.waveQueue.size} Helden"
            g.secondsToWave >= 0 -> fmt(g.secondsToWave)
            else -> "Ruhe"
        }
        text(c, waveText, waveL + dp(27f), y + dp(21f), 12.5f, if (urgent) Color.WHITE else Pal.TEXT, bold = true)
        val hpCol = if (g.heartHp < 200f) Pal.DANGER else Pal.DIM
        text(c, g.heartHp.toInt().toString(), waveR - dp(10f), y + dp(21f), 11.5f, hpCol, bold = true, align = Paint.Align.RIGHT)
        tp.textSize = 11.5f * d; tp.typeface = Pal.SANS_BOLD
        Icons.draw(c, Icon.HEART, waveR - dp(16f) - tp.measureText(g.heartHp.toInt().toString()), y + row2 / 2, dp(13f))

        // Stimmung als Gesicht
        val moodColor = when { g.mood < 30f -> Pal.DANGER; g.mood > 70f -> Pal.EMBER; else -> Pal.GOOD }
        pill(c, moodRect, border = Renderer.withAlpha(moodColor, 150))
        val fx = moodRect.left + dp(15f); val fy = moodRect.centerY()
        fill.color = moodColor; c.drawCircle(fx, fy, dp(9f), fill)
        fill.color = Pal.OUTLINE; c.drawCircle(fx - dp(3f), fy - dp(2f), dp(1.4f), fill); c.drawCircle(fx + dp(3f), fy - dp(2f), dp(1.4f), fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = dp(1.4f)
        val bend = when { g.mood < 30f -> -dp(2.5f); g.mood > 70f -> dp(3f); else -> dp(0.8f) }
        path.reset(); path.moveTo(fx - dp(4f), fy + dp(3f)); path.quadTo(fx, fy + dp(3f) + bend, fx + dp(4f), fy + dp(3f)); c.drawPath(path, stroke)
        text(c, g.mood.toInt().toString(), moodRect.left + dp(29f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)

        pill(c, speedRect)
        if (host.userPaused) Icons.draw(c, Icon.PAUSE, speedRect.centerX(), speedRect.centerY(), dp(14f), Pal.DANGER)
        else {
            Icons.draw(c, Icon.PLAY, speedRect.left + dp(15f), speedRect.centerY(), dp(12f), Pal.GOLD)
            text(c, "${host.speed.toInt()}×", speedRect.left + dp(25f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)
        }
        pill(c, menuRect)
        Icons.draw(c, Icon.MENU, menuRect.centerX(), menuRect.centerY(), dp(17f), Pal.TEXT)
        hudBottom = h
    }

    private fun rate(v: Float): String = if (kotlin.math.abs(v) < 0.05f) "±0/s" else (if (v > 0) "+" else "−") + String.format("%.1f/s", kotlin.math.abs(v))
    private fun fmt(s: Float): String { val t = s.toInt(); return "%d:%02d".format(t / 60, t % 60) }

    // ---------------------------------------------------------------- Leiste unten

    private fun drawDock(c: Canvas, g: Game, w: Float) {
        val h = dp(58f) + insetBottom
        dockTop = height - h
        dockRect.set(0f, dockTop, w, height.toFloat())
        fill.alpha = 255; fill.shader = LinearGradient(0f, dockTop - dp(14f), 0f, height.toFloat(), intArrayOf(Color.argb(0, 14, 7, 20), Color.argb(245, 18, 10, 26), Color.argb(255, 11, 6, 16)), floatArrayOf(0f, 0.2f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, dockTop - dp(14f), w, height.toFloat(), fill); fill.shader = null
        stroke.color = Renderer.withAlpha(Pal.BORDER_HI, 120); stroke.strokeWidth = dp(1f)
        c.drawLine(0f, dockTop, w, dockTop, stroke)
        val n = Dock.entries.size
        val bw = (w - dp(8f)) / n
        val hintDock = host.advisor?.hint?.dock()
        for ((i, dk) in Dock.entries.withIndex()) {
            val x = dp(4f) + i * bw
            val rect = dockRects[i]
            rect.set(x + dp(2f), dockTop + dp(5f), x + bw - dp(2f), dockTop + dp(53f))
            val active = host.activeDock == dk
            if (active) {
                fill.alpha = 255; fill.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, Color.parseColor("#4A3066"), Color.parseColor("#2A1A3C"), Shader.TileMode.CLAMP)
                c.drawRoundRect(rect, dp(12f), dp(12f), fill); fill.shader = null
                stroke.color = Renderer.withAlpha(Pal.GOLD, 200); stroke.strokeWidth = dp(1.2f); c.drawRoundRect(rect, dp(12f), dp(12f), stroke)
            }
            if (hintDock == dk) {
                val p = 0.5f + 0.5f * sin(time * 5f)
                stroke.color = Renderer.withAlpha(Pal.GOLD, (120 + 135 * p).toInt()); stroke.strokeWidth = dp(2f + 1.5f * p)
                c.drawRoundRect(rect, dp(12f), dp(12f), stroke)
                // Pfeil nach unten über dem Knopf
                val ax = rect.centerX(); val ay = rect.top - dp(6f) - dp(6f) * p
                path.reset(); path.moveTo(ax - dp(7f), ay - dp(8f)); path.lineTo(ax + dp(7f), ay - dp(8f)); path.lineTo(ax, ay); path.close()
                fill.color = Pal.GOLD; c.drawPath(path, fill)
            }
            Icons.draw(c, dk.icon, rect.centerX(), rect.top + dp(18f), dp(22f), if (active) Icons.color(dk.icon) else Renderer.lerpColor(Icons.color(dk.icon), Pal.DIM, 0.25f))
            text(c, dk.label, rect.centerX(), rect.top + dp(41f), 9.5f, if (active) Pal.GOLD else Pal.DIM, bold = active, align = Paint.Align.CENTER)
            if (host.dockBadge(dk)) {
                fill.color = Pal.EMBER; c.drawCircle(rect.centerX() + dp(14f), rect.top + dp(8f), dp(4.5f), fill)
                stroke.color = Pal.OUTLINE; stroke.strokeWidth = dp(1.2f); c.drawCircle(rect.centerX() + dp(14f), rect.top + dp(8f), dp(4.5f), stroke)
            }
        }
    }

    // ---------------------------------------------------------------- über der Leiste

    private fun drawModeChip(c: Canvas, w: Float, bottom: Float): Float {
        val h = dp(48f)
        modeRect.set(dp(10f), bottom - h, w - dp(10f), bottom)
        pill(c, modeRect, Color.parseColor("#2E1E42"), Color.parseColor("#1E1229"), Pal.BORDER_HI, dp(14f))
        val icon = when (val m = host.mode) {
            Mode.Dig -> Icon.PICK
            is Mode.Room -> roomIcon(m.type)
            is Mode.Build -> Icon.CANDLE
            is Mode.Trap -> Icon.TRAP
            is Mode.Cast -> Icon.SPELL
            Mode.Demolish -> Icon.TRASH
            Mode.Hand -> Icon.HAND
        }
        Icons.draw(c, icon, modeRect.left + dp(24f), modeRect.centerY(), dp(24f))
        modeDoneRect.set(modeRect.right - dp(92f), modeRect.top + dp(7f), modeRect.right - dp(7f), modeRect.bottom - dp(7f))
        tp.textSize = 13.5f * d; tp.typeface = Pal.SANS_BOLD
        val title = TextUtils.ellipsize(host.mode.label, tp, modeDoneRect.left - modeRect.left - dp(56f), TextUtils.TruncateAt.END).toString()
        text(c, title, modeRect.left + dp(46f), modeRect.centerY() - dp(2f), 13.5f, Pal.TEXT, bold = true)
        tp.textSize = 11f * d; tp.typeface = Pal.SANS
        val info = TextUtils.ellipsize(host.modeInfo(), tp, modeDoneRect.left - modeRect.left - dp(56f), TextUtils.TruncateAt.END).toString()
        text(c, info, modeRect.left + dp(46f), modeRect.centerY() + dp(13f), 11f, Pal.DIM)
        fill.alpha = 255; fill.shader = LinearGradient(0f, modeDoneRect.top, 0f, modeDoneRect.bottom, Color.parseColor("#F7CF6E"), Color.parseColor("#C98E2E"), Shader.TileMode.CLAMP)
        c.drawRoundRect(modeDoneRect, dp(10f), dp(10f), fill); fill.shader = null
        Icons.draw(c, Icon.CHECK, modeDoneRect.left + dp(18f), modeDoneRect.centerY(), dp(16f), Color.parseColor("#2A1406"))
        text(c, "Fertig", modeDoneRect.left + dp(30f), modeDoneRect.centerY() + dp(5f), 13f, Color.parseColor("#2A1406"), bold = true)
        return modeRect.top
    }

    private fun drawSpellBar(c: Canvas, g: Game, w: Float, bottom: Float): Float {
        val size = dp(54f); val gap = dp(14f)
        val total = Spell.entries.size * size + (Spell.entries.size - 1) * gap + dp(24f)
        spellBarRect.set(w / 2 - total / 2, bottom - size - dp(24f), w / 2 + total / 2, bottom)
        pill(c, spellBarRect, Color.parseColor("#2A1A3C"), Color.parseColor("#1A1024"), Pal.BORDER_HI, dp(18f))
        for ((i, s) in Spell.entries.withIndex()) {
            val x = spellBarRect.left + dp(12f) + i * (size + gap)
            val rr = spellRects[i]
            rr.set(x, spellBarRect.top + dp(6f), x + size, spellBarRect.top + dp(6f) + size)
            val locked = s.requires?.let { !g.has(it) } ?: false
            val affordable = g.essence >= s.essence
            val selected = (host.mode as? Mode.Cast)?.spell == s
            val col = when (s) { Spell.FUNKENSTURM -> Pal.EMBER; Spell.SCHATTENSCHLEIER -> Pal.VIOLET; Spell.WURZELSEGEN -> Pal.FUNGUS }
            fill.alpha = 255; fill.shader = RadialGradient(rr.centerX(), rr.centerY() - dp(6f), size * 0.7f, Renderer.withAlpha(col, if (locked) 40 else 200), Color.parseColor("#140A1C"), Shader.TileMode.CLAMP)
            c.drawCircle(rr.centerX(), rr.centerY() - dp(4f), size / 2 - dp(4f), fill); fill.shader = null
            stroke.color = if (selected) Pal.GOLD else Renderer.withAlpha(col, if (locked) 70 else 220); stroke.strokeWidth = dp(if (selected) 3f else 1.6f)
            c.drawCircle(rr.centerX(), rr.centerY() - dp(4f), size / 2 - dp(4f), stroke)
            val icon = when (s) { Spell.FUNKENSTURM -> Icon.FIRE; Spell.SCHATTENSCHLEIER -> Icon.MOON; Spell.WURZELSEGEN -> Icon.MUSHROOM }
            if (locked) Icons.draw(c, Icon.LOCK, rr.centerX(), rr.centerY() - dp(4f), dp(18f), Pal.MUTED)
            else Icons.draw(c, icon, rr.centerX(), rr.centerY() - dp(4f), dp(24f), alpha = if (affordable) 255 else 110)
            text(c, "${s.essence}", rr.centerX(), rr.bottom + dp(12f), 10.5f, if (affordable) Color.parseColor("#E0B0FF") else Pal.DANGER, bold = true, align = Paint.Align.CENTER)
        }
        return spellBarRect.top
    }

    /** Kurze Fassung: lange Reden zeigen nur den Arbeitsauftrag (letzter Absatz). */
    private fun advisorText(msg: AdvisorMsg): String =
        if (msg.text.length <= 200 || !msg.text.contains("\n\n")) msg.text else msg.text.substringAfterLast("\n\n")

    private fun drawAdvisor(c: Canvas, w: Float, bottom: Float, msg: AdvisorMsg): Float {
        val pad = dp(10f)
        val inner = dp(12f)
        val textLeft = pad + inner + dp(46f)
        val textW = (w - textLeft - pad - inner).toInt().coerceAtLeast(10)
        val body = advisorText(msg)
        tp.textSize = 13.5f * d; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        val layout = StaticLayout.Builder.obtain(body, 0, body.length, tp, textW).setLineSpacing(0f, 1.08f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        val btnH = dp(34f)
        val h = inner + dp(18f) + layout.height + dp(10f) + btnH + inner
        advisorRect.set(pad, bottom - h, w - pad, bottom)
        pill(c, advisorRect, Color.parseColor("#2A1C38"), Color.parseColor("#1A1024"), Renderer.withAlpha(Pal.GOLD, 150), dp(16f))
        drawGrubba(c, pad + inner + dp(19f), advisorRect.top + inner + dp(19f), dp(17f))
        val head = if (msg.id.startsWith("obj")) host.game.objective?.let { "Ziel ${host.game.objectiveIndex + 1}/${Objectives.list.size} · ${it.title}" } ?: "Grubba" else "Grubba"
        tp.textSize = 12f * d; tp.typeface = Pal.SANS_BOLD
        text(c, TextUtils.ellipsize(head, tp, textW.toFloat(), TextUtils.TruncateAt.END).toString(), textLeft, advisorRect.top + inner + dp(11f), 12f, Pal.GOLD, bold = true)
        c.save(); c.translate(textLeft, advisorRect.top + inner + dp(18f))
        tp.textSize = 13.5f * d; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        layout.draw(c); c.restore()
        // Knöpfe rechts unten, kompakt
        val by = advisorRect.bottom - inner - btnH
        tp.textSize = 13f * d; tp.typeface = Pal.SANS_BOLD
        val okW = tp.measureText("OK") + dp(36f)
        advisorOkRect.set(advisorRect.right - inner - okW, by, advisorRect.right - inner, by + btnH)
        advisorActionRect.setEmpty()
        if (msg.action != null) {
            val aw = tp.measureText(msg.action) + dp(32f)
            advisorActionRect.set(advisorOkRect.left - dp(8f) - aw, by, advisorOkRect.left - dp(8f), by + btnH)
            fill.alpha = 255; fill.shader = LinearGradient(0f, by, 0f, by + btnH, Color.parseColor("#F7CF6E"), Color.parseColor("#C98E2E"), Shader.TileMode.CLAMP)
            c.drawRoundRect(advisorActionRect, dp(10f), dp(10f), fill); fill.shader = null
            text(c, msg.action, advisorActionRect.centerX(), advisorActionRect.centerY() + dp(4.5f), 13f, Color.parseColor("#2A1406"), bold = true, align = Paint.Align.CENTER)
        }
        pill(c, advisorOkRect, Color.parseColor("#3A2850"), Color.parseColor("#2A1A3C"), Pal.BORDER_HI, dp(10f))
        text(c, "OK", advisorOkRect.centerX(), advisorOkRect.centerY() + dp(4.5f), 13f, Pal.TEXT, bold = true, align = Paint.Align.CENTER)
        return advisorRect.top
    }

    /** Schmale Zielzeile über der Leiste; antippen holt Grubbas Erklärung zurück. */
    private fun drawQuest(c: Canvas, g: Game, w: Float, bottom: Float): Float {
        val o = g.objective ?: return bottom
        val h = dp(36f)
        objRect.set(dp(10f), bottom - h, w - dp(10f), bottom)
        pill(c, objRect, Color.parseColor("#2C1C10"), Color.parseColor("#1E130A"), Renderer.withAlpha(Pal.GOLD, 150), dp(12f))
        val cx = objRect.left + dp(18f); val cy = objRect.centerY()
        stroke.color = Pal.GOLD; stroke.strokeWidth = dp(1.6f); c.drawCircle(cx, cy, dp(7f), stroke)
        fill.color = Pal.GOLD; c.drawCircle(cx, cy, dp(2.5f), fill)
        text(c, "${g.objectiveIndex + 1}/${Objectives.list.size}", objRect.left + dp(32f), cy + dp(4.5f), 12f, Pal.GOLD, bold = true)
        tp.textSize = 13f * d; tp.typeface = Pal.SANS_BOLD
        val title = TextUtils.ellipsize(o.title, tp, objRect.width() - dp(110f), TextUtils.TruncateAt.END).toString()
        text(c, title, objRect.left + dp(68f), cy + dp(4.5f), 13f, Pal.TEXT, bold = true)
        text(c, "?", objRect.right - dp(16f), cy + dp(5f), 15f, Pal.GOLD, bold = true, align = Paint.Align.CENTER)
        return objRect.top
    }

    /** Grubba Rotzahn: grüner Goblinkopf mit Hauer und misstrauischem Blick. */
    fun drawGrubba(c: Canvas, x: Float, y: Float, s: Float) {
        fill.alpha = 255; fill.shader = RadialGradient(x, y, s * 1.3f, Color.parseColor("#3A2A50"), Color.parseColor("#1A1024"), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, s * 1.12f, fill); fill.shader = null
        stroke.color = Pal.GOLD; stroke.strokeWidth = dp(2f); c.drawCircle(x, y, s * 1.12f, stroke)
        // Ohren
        fill.color = Color.parseColor("#5E9A34")
        path.reset(); path.moveTo(x - s * 0.55f, y - s * 0.2f); path.lineTo(x - s * 1.25f, y - s * 0.75f); path.lineTo(x - s * 0.65f, y + s * 0.2f); path.close()
        path.moveTo(x + s * 0.55f, y - s * 0.2f); path.lineTo(x + s * 1.25f, y - s * 0.75f); path.lineTo(x + s * 0.65f, y + s * 0.2f); path.close()
        c.drawPath(path, fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = dp(1.5f); c.drawPath(path, stroke)
        fill.alpha = 255; fill.shader = RadialGradient(x - s * 0.2f, y - s * 0.3f, s, Color.parseColor("#A8E070"), Color.parseColor("#4E8A2A"), Shader.TileMode.CLAMP)
        c.drawCircle(x, y + s * 0.05f, s * 0.68f, fill); fill.shader = null
        c.drawCircle(x, y + s * 0.05f, s * 0.68f, stroke)
        // Augenbrauen und Augen
        fill.color = Color.parseColor("#FFE040")
        c.drawCircle(x - s * 0.25f, y - s * 0.1f, s * 0.14f, fill); c.drawCircle(x + s * 0.25f, y - s * 0.1f, s * 0.14f, fill)
        fill.color = Pal.OUTLINE
        c.drawCircle(x - s * 0.22f, y - s * 0.08f, s * 0.06f, fill); c.drawCircle(x + s * 0.28f, y - s * 0.08f, s * 0.06f, fill)
        stroke.strokeWidth = dp(2f)
        c.drawLine(x - s * 0.42f, y - s * 0.32f, x - s * 0.1f, y - s * 0.22f, stroke)
        c.drawLine(x + s * 0.42f, y - s * 0.3f, x + s * 0.1f, y - s * 0.24f, stroke)
        // Mund mit Hauer
        stroke.strokeWidth = dp(1.6f); c.drawLine(x - s * 0.25f, y + s * 0.35f, x + s * 0.25f, y + s * 0.32f, stroke)
        fill.color = Color.parseColor("#F4EAD0")
        path.reset(); path.moveTo(x + s * 0.08f, y + s * 0.34f); path.lineTo(x + s * 0.16f, y + s * 0.1f); path.lineTo(x + s * 0.24f, y + s * 0.33f); path.close(); c.drawPath(path, fill)
    }

    private fun drawToast(c: Canvas, w: Float, bottom: Float) {
        val msg = toastText ?: return
        val age = (System.currentTimeMillis() - toastAt) / 1000f
        if (age > 2.6f) { toastText = null; return }
        val a = (255 * min(1f, (2.6f - age) / 0.4f)).toInt()
        tp.textSize = 13f * d; tp.typeface = Pal.SANS_BOLD
        val maxW = (w - dp(48f)).toInt()
        val layout = StaticLayout.Builder.obtain(msg, 0, msg.length, tp, maxW).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        var lw = 0f
        for (i in 0 until layout.lineCount) lw = kotlin.math.max(lw, layout.getLineWidth(i))
        val tr = RectF(w / 2 - lw / 2 - dp(16f), bottom - layout.height - dp(22f), w / 2 + lw / 2 + dp(16f), bottom - dp(4f))
        fill.color = Color.argb(a * 235 / 255, 20, 10, 30); c.drawRoundRect(tr, dp(14f), dp(14f), fill)
        stroke.color = Renderer.withAlpha(Pal.GOLD, a * 150 / 255); stroke.strokeWidth = dp(1f); c.drawRoundRect(tr, dp(14f), dp(14f), stroke)
        tp.color = Renderer.withAlpha(Pal.TEXT, a)
        c.save(); c.translate(w / 2 - maxW / 2f, tr.top + dp(9f)); layout.draw(c); c.restore()
    }

    // ---------------------------------------------------------------- Meldungen

    private fun drawBanners(c: Canvas, w: Float) {
        val now = System.currentTimeMillis()
        banners.removeAll { now - it.born > 4200 }
        var y = hudBottom + dp(8f)
        for (b in banners) {
            val age = (now - b.born) / 1000f
            val inT = min(1f, age / 0.25f)
            val outT = if (age > 3.7f) (age - 3.7f) / 0.5f else 0f
            val a = (255 * (1f - outT)).toInt().coerceIn(0, 255)
            val h = dp(46f)
            val off = (1f - inT) * -dp(24f)
            b.rect.set(dp(16f), y + off, w - dp(16f), y + off + h)
            val accent = when (b.card.kind) {
                CardKind.GOOD -> Pal.GOOD
                CardKind.BAD -> Pal.DANGER
                CardKind.MAJOR, CardKind.STORY -> Pal.GOLD
                CardKind.INFO -> Pal.VIOLET
            }
            fill.alpha = 255; fill.shader = LinearGradient(0f, b.rect.top, 0f, b.rect.bottom, Renderer.withAlpha(Color.parseColor("#2A1C38"), a), Renderer.withAlpha(Color.parseColor("#1A1024"), a), Shader.TileMode.CLAMP)
            c.drawRoundRect(b.rect, dp(14f), dp(14f), fill); fill.shader = null
            stroke.color = Renderer.withAlpha(accent, a * 200 / 255); stroke.strokeWidth = dp(1.3f); c.drawRoundRect(b.rect, dp(14f), dp(14f), stroke)
            fill.color = Renderer.withAlpha(accent, a); c.drawRoundRect(b.rect.left, b.rect.top + dp(10f), b.rect.left + dp(4f), b.rect.bottom - dp(10f), dp(2f), dp(2f), fill)
            val icon = iconFor(b.card)
            Icons.draw(c, icon, b.rect.left + dp(24f), b.rect.centerY(), dp(22f), alpha = a)
            tp.textSize = 13f * d; tp.typeface = Pal.SANS_BOLD
            val title = TextUtils.ellipsize(b.card.title, tp, b.rect.width() - dp(56f), TextUtils.TruncateAt.END).toString()
            text(c, title, b.rect.left + dp(44f), b.rect.top + dp(19f), 13f, Renderer.withAlpha(Pal.TEXT, a), bold = true)
            tp.textSize = 11f * d; tp.typeface = Pal.SANS
            val body = TextUtils.ellipsize(b.card.text.replace("\n", " · "), tp, b.rect.width() - dp(56f), TextUtils.TruncateAt.END).toString()
            text(c, body, b.rect.left + dp(44f), b.rect.top + dp(35f), 11f, Renderer.withAlpha(Pal.DIM, a))
            y += h + dp(6f)
        }
    }

    fun iconFor(card: Card): Icon = when (card.icon) {
        "⚔" -> Icon.SWORD
        "🛡" -> Icon.SHIELD
        "🔮" -> Icon.EYE
        "🧬" -> Icon.FUSION
        "🗺" -> Icon.MAP
        "🌙" -> Icon.MOON
        "⭐" -> Icon.STAR
        "✔" -> Icon.CHECK
        "🧠" -> Icon.BRAIN
        "🏛", "🏰" -> Icon.TOWER
        else -> when (card.kind) { CardKind.GOOD -> Icon.CHECK; CardKind.BAD -> Icon.SKULL; else -> Icon.STAR }
    }

    // ---------------------------------------------------------------- Eingabe

    private var downTarget: (() -> Unit)? = null
    private var downInside = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTarget = hit(x, y)
                downInside = downTarget != null || hudRect.contains(x, y) || dockRect.contains(x, y) ||
                    modeRect.contains(x, y) || spellBarRect.contains(x, y) || advisorRect.contains(x, y) || objRect.contains(x, y) || banners.any { it.rect.contains(x, y) }
                return downInside
            }
            MotionEvent.ACTION_UP -> {
                if (downInside) {
                    val t = hit(x, y)
                    if (t != null && t === downTarget || (t != null && downTarget != null)) {
                        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        t.invoke()
                    }
                }
                downTarget = null
                return downInside
            }
        }
        return downInside
    }

    private fun hit(x: Float, y: Float): (() -> Unit)? {
        for ((i, rr) in dockRects.withIndex()) if (rr.contains(x, y)) return { host.onDock(Dock.entries[i]) }
        if (speedRect.contains(x, y)) return { host.onSpeed() }
        if (menuRect.contains(x, y)) return { host.onMenu() }
        for ((rr, info) in resRects) if (rr.contains(x, y)) return { toast(info) }
        if (!objRect.isEmpty && objRect.contains(x, y)) return { host.onObjective() }
        if (moodRect.contains(x, y)) return { host.onMood() }
        if (!modeDoneRect.isEmpty && modeRect.contains(x, y) && modeDoneRect.contains(x, y)) return { host.onModeDone() }
        if (!spellBarRect.isEmpty) for ((i, rr) in spellRects.withIndex()) if (rr.contains(x, y)) return { host.onSpell(Spell.entries[i]) }
        if (!advisorRect.isEmpty) {
            if (!advisorActionRect.isEmpty && advisorActionRect.contains(x, y)) return { host.onAdvisorAction() }
            if (advisorOkRect.contains(x, y)) return { host.onAdvisorDismiss() }
        }
        for (b in banners.reversed()) if (b.rect.contains(x, y)) return { banners.remove(b); host.onBanner(b.card) }
        return null
    }

    fun roomIcon(t: com.taynotfound.abyssal.core.RoomType?): Icon = when (t) {
        null -> Icon.TRASH
        com.taynotfound.abyssal.core.RoomType.BRUT -> Icon.EGG
        com.taynotfound.abyssal.core.RoomType.FARM -> Icon.MUSHROOM
        com.taynotfound.abyssal.core.RoomType.SCHATZ -> Icon.GOLD
        com.taynotfound.abyssal.core.RoomType.WERKSTATT -> Icon.ANVIL
        com.taynotfound.abyssal.core.RoomType.TEMPEL -> Icon.CANDLE
        com.taynotfound.abyssal.core.RoomType.ALTAR -> Icon.FUSION
    }
}
