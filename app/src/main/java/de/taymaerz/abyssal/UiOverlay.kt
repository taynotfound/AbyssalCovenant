package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.weekLeft
import de.taymaerz.abyssal.core.weekNow
import de.taymaerz.abyssal.core.inAfterlife
import de.taymaerz.abyssal.core.HeroSkill
import de.taymaerz.abyssal.core.maxPower
import de.taymaerz.abyssal.core.skillReady
import de.taymaerz.abyssal.core.title
import de.taymaerz.abyssal.core.tr
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import de.taymaerz.abyssal.core.Card
import de.taymaerz.abyssal.core.CardKind
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hint
import de.taymaerz.abyssal.core.Objectives
import de.taymaerz.abyssal.core.Spell
import de.taymaerz.abyssal.core.spellBlock
import de.taymaerz.abyssal.core.spellSlots
import kotlin.math.min
import kotlin.math.sin

enum class Dock(private val labelRaw: String, val icon: Icon) {
    HAND("Hand|Hand", Icon.HAND), BUILD("Bauen|Build", Icon.HAMMER), SPELLS("Zauber|Spells", Icon.SPELL), CREATURES("Kreaturen|Creatures", Icon.FUSION),
    RESEARCH("Forschung|Research", Icon.BOOK), CULT("Kult|Cult", Icon.EYE), CELLS("Zellen|Cells", Icon.MAP);
    val label: String get() = de.taymaerz.abyssal.core.bi(labelRaw)
}

fun Hint.dock(): Dock? = when (this) {
    Hint.DIG, Hint.ROOMS, Hint.BUILDINGS, Hint.TRAPS -> Dock.BUILD
    Hint.RESEARCH -> Dock.RESEARCH
    Hint.CULT -> Dock.CULT
    Hint.CREATURES, Hint.FUSION -> Dock.CREATURES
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
        /** Das Wellenfeld in der Kopfzeile: wer kommt? */
        fun onWave() {}
        fun onSpell(s: Spell)
        /** Buch neben der Zauberleiste. */
        fun onSpellBook() {}
        fun onModeDone()
        fun onAdvisorAction()
        fun onAdvisorDismiss()
        fun onBanner(card: Card)
        fun onObjective()
        fun onMood()
        fun modeInfo(): String
        fun dockBadge(d: Dock): Boolean
        /** Heldenleiste: Porträt (zum Helden springen), Umschalter selbstständig/gesteuert, Fähigkeit auf Platz [slot]. */
        fun onHeroFocus()
        fun onHeroToggle()
        fun onHeroSkill(slot: Int)
        /** Langer Druck auf einen Platz: Belegung ändern. */
        fun onHeroSlots()
        /** Etagen: sichtbarer Ausschnitt, gezeigte Etage, Sprung auf eine Stelle. */
        fun viewRect(): RectF = RectF()
        val viewFloor: Int get() = 0
        fun onMapJump(wx: Float, wy: Float) {}
        /** Was auf eine Entscheidung wartet. */
        fun pending(): List<Pending> = emptyList()
    }

    class Pending(val icon: Icon, val label: String, val open: () -> Unit)
    private val pendingRects = ArrayList<Pair<RectF, Pending>>()

    val floorMaps = FloorMaps(context.resources.displayMetrics.density)
    var insetTop = 0
    var insetBottom = 0
    var spellBarOpen = false

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private val fill = Paint(0).apply { isFilterBitmap = false }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    // Layout-Ergebnisse
    var hudBottom = 0f; private set
    /** Unterkante der Kopfzeile samt Lebensleiste des Endgegners: Ab hier beginnen Meldungen. */
    private val LINES = Regex("\\s*\\n+\\s*")
    private var newsTop = 0f
    var dockTop = 0f; private set
    private val dockRects = Dock.entries.map { RectF() }
    private val speedRect = RectF(); private val menuRect = RectF(); private val objRect = RectF(); private val moodRect = RectF()
    private val hudRect = RectF(); private val dockRect = RectF(); private val dreamRect = RectF(); private val waveRect = RectF()
    private val modeRect = RectF(); private val modeDoneRect = RectF()
    private val spellRects = List(Spell.SLOTS + 1) { RectF() }
    private val spellBarRect = RectF()
    private val heroBarRect = RectF(); private val heroFaceRect = RectF(); private val heroModeRect = RectF()
    private val heroSkillRects = List(4) { RectF() }
    private val advisorRect = RectF(); private val advisorActionRect = RectF(); private val advisorOkRect = RectF()

    class Banner(val card: Card, val born: Long) { val rect = RectF() }
    private val banners = ArrayList<Banner>()

    fun pushBanner(card: Card) {
        banners += Banner(card, System.currentTimeMillis())
        while (banners.size > if (Settings.calm) 1 else 2) banners.removeAt(0)
    }

    // ---------------------------------------------------------------- Zwischenfälle

    private var mishap: de.taymaerz.abyssal.core.Mishap? = null
    private var mishapAt = 0L
    private val mishapRect = RectF(); private val mishapOkRect = RectF(); private val mishapMuteRect = RectF()
    private var frogAt = 0L
    private val frogRect = RectF()

    /** Geräusch immer, das kleine Fenster nur, wenn es nicht abbestellt ist. */
    fun showMishap(m: de.taymaerz.abyssal.core.Mishap) {
        Sfx.play(mishapSound(m), 0)
        if (!Settings.calm && Settings.mishapInfo && m.name !in Settings.mishapMuted) { mishap = m; mishapAt = System.currentTimeMillis() }
    }

    /** Der Frosch hat dich gemeint. */
    fun showFrog() { if (Settings.calm) return; frogAt = System.currentTimeMillis(); Sfx.play(Sfx.S.SLAP, 0); Sfx.play(Sfx.S.CROAK, 0) }

    internal val mishapOpen: Boolean get() = mishap != null
    internal fun mishapMuteCenter() = mishapMuteRect.centerX() to mishapMuteRect.centerY()

    private var comboSeen = 0
    private var comboAt = 0f

    /** Treffer am Stück, rechts unter der Kopfzeile: Die Zahl springt bei jedem Treffer und verblasst mit der Restzeit. */
    private fun drawCombo(c: Canvas, g: Game, w: Float) {
        val n = g.combo
        if (n != comboSeen) { if (n > comboSeen) comboAt = time; comboSeen = n }
        if (n < 5 || mishap != null) return
        val pop = 1f + 0.35f * (1f - ((time - comboAt) / 0.18f).coerceIn(0f, 1f))
        val col = when { n >= 120 -> Pal.DANGER; n >= 50 -> Color.parseColor("#FF9A40"); n >= 25 -> Pal.GOLD; else -> Pal.TEXT }
        val x = w - dp(14f); val y = newsTop + dp(8f) + banners.size * bannerStep() + pendingRects.size * dp(56f) + dp(34f)
        fun out(s: String, yy: Float, size: Float, color: Int) {
            for ((dx, dy) in OUTLINE) text(c, s, x + dx * dp(1.5f), yy + dy * dp(1.5f), size, Color.BLACK, bold = true, align = Paint.Align.RIGHT)
            text(c, s, x, yy, size, color, bold = true, align = Paint.Align.RIGHT)
        }
        out("$n", y, 30f * pop, col)
        out(tr("TREFFER", "HITS"), y + dp(15f), 11f, Pal.TEXT)
        de.taymaerz.abyssal.core.Charm.shout(n).let { if (it.isNotEmpty()) out(it, y + dp(32f), 12.5f, col) }
        val full = dp(64f); val left = (g.comboLeft / de.taymaerz.abyssal.core.Charm.COMBO_SECONDS).coerceIn(0f, 1f); val by = y + dp(38f)
        fill.color = Color.BLACK; c.drawRect(x - full - dp(1f), by - dp(1f), x + dp(1f), by + dp(4f), fill)
        fill.color = col; c.drawRect(x - full * left, by, x, by + dp(3f), fill)
    }

    private val OUTLINE = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, 1 to -1, -1 to 1)

    private fun drawMishap(c: Canvas, w: Float) {
        mishapRect.setEmpty()
        val m = mishap ?: return
        val age = (System.currentTimeMillis() - mishapAt) / 1000f
        if (age > 16f) { mishap = null; return }
        val inner = dp(12f); val art = dp(48f)
        val textW = (w - dp(32f) - 3 * inner - art).toInt().coerceAtLeast(10)
        tp.textSize = 12.5f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        val body = StaticLayout.Builder.obtain(m.info, 0, m.info.length, tp, textW).setLineSpacing(0f, 1.08f).build()
        val top = newsTop + dp(8f) + banners.size * bannerStep(); val btnH = dp(34f)
        val h = inner + dp(20f) + body.height + dp(10f) + btnH + inner
        mishapRect.set(dp(16f), top, w - dp(16f), top + h)
        Px.frame(c, mishapRect, Pal.PANEL, Pal.GOLD)
        val hop = if (age < 1.2f) -kotlin.math.abs(kotlin.math.sin(age * 10f)) * dp(8f) else 0f
        r.set(mishapRect.left + inner, mishapRect.top + inner + hop, mishapRect.left + inner + art, mishapRect.top + inner + art + hop)
        c.drawBitmap(Sprites.fine(Sprites.get(mishapSprite(m))), null, r, fill)
        val x = mishapRect.left + 2 * inner + art
        text(c, m.label, x, mishapRect.top + inner + dp(11f), 14f, Pal.GOLD, bold = true)
        tp.textSize = 12.5f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        c.save(); c.translate(x, mishapRect.top + inner + dp(20f)); body.draw(c); c.restore()
        val by = mishapRect.bottom - inner - btnH
        tp.textSize = 13f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        val ok = tr("Na toll", "Oh, great"); val mute = tr("Nicht mehr zeigen", "Don't show again")
        val okW = tp.measureText(ok) + dp(28f); val muteW = tp.measureText(mute) + dp(28f)
        mishapOkRect.set(mishapRect.right - inner - okW, by, mishapRect.right - inner, by + btnH)
        mishapMuteRect.set(mishapOkRect.left - dp(8f) - muteW, by, mishapOkRect.left - dp(8f), by + btnH)
        Px.frame(c, mishapOkRect, brass, brassEdge)
        text(c, ok, mishapOkRect.centerX(), mishapOkRect.centerY() + dp(4.5f), 13f, ink, bold = true, align = Paint.Align.CENTER)
        pill(c, mishapMuteRect, Color.parseColor("#453B33"), Color.parseColor("#332A23"), Pal.BORDER_HI, dp(10f))
        text(c, mute, mishapMuteRect.centerX(), mishapMuteRect.centerY() + dp(4.5f), 13f, Pal.TEXT, bold = true, align = Paint.Align.CENTER)
    }

    /** Klatscht gegen die Scheibe und rutscht quietschend ab. Antippen verscheucht ihn. */
    private fun drawFrog(c: Canvas, w: Float) {
        frogRect.setEmpty()
        val age = (System.currentTimeMillis() - frogAt) / 1000f
        if (age > 3f) return
        val u = kotlin.math.floor(w / 26f)
        val size = 16f * u * (if (age < 0.12f) 0.4f + age * 5f else 1f)
        val slide = if (age > 0.8f) (age - 0.8f) * (age - 0.8f) * height * 0.22f else 0f
        val y = height * 0.38f + slide
        frogRect.set(w / 2 - size / 2, y - size / 2, w / 2 + size / 2, y + size / 2)
        c.drawBitmap(Sprites.fine(Sprites.get(if (age < 0.8f) "ms_frosch_a" else "ms_frosch")), null, frogRect, fill)
    }

    private var toastText: String? = null
    private var toastAt = 0L
    fun toast(msg: String) { toastText = msg; toastAt = System.currentTimeMillis(); Sfx.ui(Sfx.S.POP) }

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
        heroBarRect.setEmpty()
        if (!Coop.guest && g.factionChosen && g.champion != null) y = drawHeroBar(c, g, w, y) - dp(8f)
        if (host.mode != Mode.Hand) y = drawModeChip(c, w, y) - dp(8f)
        if (spellBarOpen || g.waveActive || host.mode is Mode.Cast) y = drawSpellBar(c, g, w, y) - dp(8f)
        objRect.setEmpty()
        val adv = host.advisor
        if (adv != null) y = drawAdvisor(c, w, y, adv) - dp(8f)
        else if (g.objective != null && host.mode == Mode.Hand && !g.waveActive) y = drawQuest(c, g, w, y) - dp(8f)
        if (g.factionChosen) floorMaps.draw(c, g, dp(8f), hudBottom + dp(8f), y - dp(6f), host.viewRect(), host.viewFloor, time) else floorMaps.bounds.setEmpty()
        drawPending(c, w)
        drawCombo(c, g, w)
        drawBanners(c, w)
        drawMishap(c, w)
        drawToast(c, w, y)
        drawFrog(c, w)
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, sizeSp: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT, serif: Boolean = false) {
        tp.textSize = sizeSp * d * (if (serif) 1f else Pal.textScale)
        tp.color = color
        tp.typeface = if (serif) Pal.SERIF else if (bold) Pal.SANS_BOLD else Pal.SANS
        tp.textAlign = align
        c.drawText(s, x, y, tp)
        tp.textAlign = Paint.Align.LEFT
    }

    @Suppress("UNUSED_PARAMETER")
    private fun pill(c: Canvas, rect: RectF, top: Int = Pal.PANEL, bottom: Int = Pal.PANEL2, border: Int = Pal.BORDER, radius: Float = 0f) =
        Px.frame(c, rect, top, border)

    private val brass = Color.parseColor("#C8902F")
    private val brassEdge = Color.parseColor("#F0C868")
    private val ink = Color.parseColor("#2A1406")

    // ---------------------------------------------------------------- Kopfzeile

    private val resRects = ArrayList<Pair<RectF, String>>()
    private val resLast = HashMap<Icon, Int>()
    private val resFlash = HashMap<Icon, Pair<Float, Boolean>>()

    private fun drawHud(c: Canvas, g: Game, w: Float) {
        val pad = dp(8f)
        val gap = dp(6f)
        val row1 = dp(36f); val row2 = dp(32f)
        val h = insetTop + dp(6f) + row1 + gap + row2 + dp(8f)
        hudRect.set(0f, 0f, w, h)
        Px.scrim(c, 0f, 0f, w, h + dp(16f), Color.argb(238, 14, 10, 8), opaqueTop = true)

        // Zeile 1: alle Vorräte in einer Leiste
        var y = insetTop + dp(6f)
        r.set(pad, y, w - pad, y + row1); pill(c, r, radius = dp(12f))
        val foodRate = g.foodRate() - g.foodUse()
        data class Res(val icon: Icon, val value: String, val color: Int, val info: String)
        val items = buildList {
            add(Res(Icon.GOLD, g.gold.toInt().toString(), if (g.gold >= g.storage - 1f) Pal.EMBER else Pal.TEXT,
                tr("Gold ${g.gold.toInt()}/${g.storage.toInt()} · ${rate(g.goldRate())} aus dem Zehnt", "Gold ${g.gold.toInt()}/${g.storage.toInt()} · ${rate(g.goldRate())} from the tithe")))
            add(Res(Icon.BASALT, g.basalt.toInt().toString(), Pal.TEXT, tr("Basalt ${g.basalt.toInt()}/${g.storage.toInt()} · aus dem Graben", "Basalt ${g.basalt.toInt()}/${g.storage.toInt()} · from digging")))
            add(Res(Icon.FOOD, g.food.toInt().toString(), if (foodRate < -0.05f) Color.parseColor("#FF8A8A") else Pal.TEXT,
                tr("Nahrung ${g.food.toInt()} · ${rate(foodRate)} (Pilzfarm minus Verbrauch)", "Food ${g.food.toInt()} · ${rate(foodRate)} (mushroom farm minus upkeep)")))
            add(Res(Icon.ESSENCE, g.essence.toInt().toString(), Pal.TEXT, tr("Essenz ${g.essence.toInt()}/${g.essenceCap.toInt()} · ${rate(g.essenceRate())} aus dem Tempel", "Essence ${g.essence.toInt()}/${g.essenceCap.toInt()} · ${rate(g.essenceRate())} from the temple")))
            add(Res(Icon.RESEARCH, g.research.toInt().toString(), Pal.TEXT, tr("Forschung ${g.research.toInt()} FP · ${rate(g.researchRate())}", "Research ${g.research.toInt()} RP · ${rate(g.researchRate())}")))
            if (g.relics > 0) add(Res(Icon.RELIC, g.relics.toString(), Pal.TEXT, tr("Relikte: im Kult weihen für mehr Bindung", "Relics: consecrate in the Cult for more binding")))
        }
        resRects.clear()
        val segW = (w - 2 * pad - dp(8f)) / items.size
        items.forEachIndexed { i, it ->
            val x = pad + dp(4f) + i * segW
            resRects += RectF(x, y, x + segW, y + row1) to it.info
            tp.textSize = 14f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
            val tw = tp.measureText(it.value)
            val total = dp(20f) + dp(4f) + tw
            val sx = x + (segW - total) / 2
            // Größere Sprünge und Ausgaben: Icon hüpft einen Pixel, Zahl blinkt grün oder rot
            val v = it.value.toIntOrNull() ?: 0
            val last = resLast[it.icon]
            if (last != null && (v - last >= 5 || v < last)) resFlash[it.icon] = time to (v > last)
            resLast[it.icon] = v
            val fl = resFlash[it.icon]?.takeIf { f -> time - f.first < 0.4f }
            val hop = if (fl != null && time - fl.first < 0.15f) -Px.u else 0f
            val col = if (fl == null) it.color else if (fl.second) Color.parseColor("#9CE07A") else Pal.DANGER
            Icons.draw(c, it.icon, sx + dp(10f), y + row1 / 2 + hop, dp(19f))
            text(c, it.value, sx + dp(24f), y + row1 / 2 + dp(5f), 14f, col, bold = true)
            if (i > 0) { fill.color = Renderer.withAlpha(Pal.BORDER, 160); c.drawRect(x, y + dp(9f), x + dp(1f), y + row1 - dp(9f), fill) }
        }
        y += row1 + gap

        // Zeile 2: Tag · Welle · Stimmung · Tempo · Menü
        val menuW = dp(40f); val speedW = dp(50f); val moodW = dp(56f); val dayW = dp(74f)
        menuRect.set(w - pad - menuW, y, w - pad, y + row2)
        speedRect.set(menuRect.left - gap - speedW, y, menuRect.left - gap, y + row2)
        moodRect.set(speedRect.left - gap - moodW, y, speedRect.left - gap, y + row2)
        r.set(pad, y, pad + dayW, y + row2); pill(c, r, border = if (g.weekNow != null) Pal.VIOLET else Pal.BORDER)
        g.weekNow?.let { k -> resRects += RectF(r) to "${k.label} (${tr("noch", "left:")} ${g.weekLeft} ${tr("Tage", "days")}): ${k.effects()}" }
        val night = g.isNight
        val prog = (g.dayTime / de.taymaerz.abyssal.core.Balance.DAY_SECONDS).coerceIn(0f, 1f)
        val icx = pad + dp(16f); val icy = y + row2 / 2
        Px.pipRing(c, icx, icy, dp(11f), prog, Pal.GOLD, Px.darken(Pal.BORDER_HI, 0.35f))
        if (g.bloodMoon && night) Icons.draw(c, Icon.MOON, icx, icy, dp(13f), Pal.DANGER)
        else Icons.draw(c, if (night) Icon.MOON else Icon.SUN, icx, icy, dp(13f))
        text(c, tr("Tag ${g.day}", "Day ${g.day}"), pad + dp(31f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)

        val waveL = pad + dayW + gap; val waveR = moodRect.left - gap
        r.set(waveL, y, waveR, y + row2)
        waveRect.set(r)
        val urgent = g.waveActive || (g.secondsToWave in 0f..30f)
        val pulse = 0.5f + 0.5f * sin(time * 6f)
        if (urgent) pill(c, r, Renderer.lerpColor(Color.parseColor("#4A1420"), Color.parseColor("#6A1A28"), pulse), Color.parseColor("#2A0A12"), Pal.DANGER)
        else pill(c, r)
        Icons.draw(c, Icon.SWORD, waveL + dp(15f), y + row2 / 2, dp(15f))
        val waveText = when {
            g.victory -> tr("Sieg!", "Victory!")
            g.gameOver -> tr("Gefallen", "Fallen")
            g.waveActive && g.inAfterlife -> tr("${g.heroes.size + g.echoes.size} Kopien", "${g.heroes.size + g.echoes.size} copies")
            g.waveActive -> (g.heroes.size + g.waveQueue.size + g.stairQueue.size).let { n -> if (n == 1) tr("1 Held", "1 hero") else tr("$n Helden", "$n heroes") }
            g.secondsToWave >= 0 -> fmt(g.secondsToWave)
            else -> tr("Ruhe", "Calm")
        }
        g.widerpart?.let { o ->
            // Nachleben: das Herz des Gegenübers als Balken am unteren Rand des Feldes
            val l = waveL + dp(6f); val t = y + row2 - dp(6f); val full = waveR - dp(6f) - l
            fill.color = Color.parseColor("#1A0F22"); c.drawRect(l, t, l + full, t + dp(3f), fill)
            fill.color = Pal.VIOLET; c.drawRect(l, t, l + full * o.heart / 100f, t + dp(3f), fill)
        }
        val hpCol = if (g.heartHp < 200f) Pal.DANGER else Pal.DIM
        val hp = g.heartHp.toInt().toString()
        tp.typeface = Pal.SANS_BOLD; tp.textSize = 11.5f * d * Pal.textScale
        val hpLeft = waveR - dp(10f) - tp.measureText(hp); val heartX = hpLeft - dp(6f)
        tp.textSize = 12.5f * d * Pal.textScale
        // Schmale Handys: Passt der Text nicht neben das Herz, genügt die Zahl; passt auch die nicht, weicht das Herz.
        val textX = waveL + dp(27f)
        val shown = if (textX + tp.measureText(waveText) > heartX - dp(9f) && waveText[0].isDigit()) waveText.substringBefore(' ') else waveText
        val textEnd = textX + tp.measureText(shown)
        text(c, shown, textX, y + dp(21f), 12.5f, if (urgent) Color.WHITE else Pal.TEXT, bold = true)
        val lives = de.taymaerz.abyssal.core.Balance.BASE_LIVES
        if (textEnd < hpLeft - dp(3f)) {
            text(c, hp, waveR - dp(10f), y + dp(21f), 11.5f, hpCol, bold = true, align = Paint.Align.RIGHT)
            if (textEnd < heartX - dp(8f)) Icons.draw(c, Icon.HEART, heartX, y + row2 / 2, dp(13f))
        }
        // Basis: verbleibende Aufbauten als kleine Schilde, ohne Platz dafür als Striche am oberen Rand
        val roomy = heartX - dp(16f) - (lives - 1) * dp(11f) > textEnd + dp(3f)
        for (n in 0 until lives) {
            val col = if (n < g.baseLives) Pal.GOLD else Renderer.withAlpha(Pal.MUTED, 90)
            if (roomy) Icons.draw(c, Icon.SHIELD, heartX - dp(11f) - (lives - 1 - n) * dp(11f), y + row2 / 2, dp(10f), col)
            else { fill.color = col; val bx = waveR - dp(10f) - (lives - n) * dp(9f) + dp(2f); c.drawRect(bx, y + dp(4f), bx + dp(7f), y + dp(7f), fill) }
        }

        // Stimmung als Gesicht
        val moodColor = when { g.mood < 30f -> Pal.DANGER; g.mood > 70f -> Pal.EMBER; else -> Pal.GOOD }
        pill(c, moodRect, border = Renderer.withAlpha(moodColor, 150))
        val fx = moodRect.left + dp(15f); val fy = moodRect.centerY()
        val face = when { g.mood < 30f -> "mood_bad"; g.mood > 70f -> "mood_good"; else -> "mood_ok" }
        // Gelegentliches Blinzeln, Unmut zittert
        val blink = (time % 4.3f) < 0.12f
        val shiver = if (g.mood < 30f && (time * 8f).toInt() % 2 == 0) Px.u * 0.5f else 0f
        Px.sprite(c, Sprites.get(if (blink) "$face#blink" else face), fx + shiver, fy, dp(20f))
        text(c, g.mood.toInt().toString(), moodRect.left + dp(29f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)

        pill(c, speedRect)
        if (host.userPaused) Icons.draw(c, Icon.PAUSE, speedRect.centerX(), speedRect.centerY(), dp(14f), Pal.DANGER)
        else {
            Icons.draw(c, Icon.PLAY, speedRect.left + dp(15f), speedRect.centerY(), dp(12f), Pal.GOLD)
            text(c, "${host.speed.toInt()}×", speedRect.left + dp(25f), y + dp(21f), 12.5f, Pal.TEXT, bold = true)
        }
        pill(c, menuRect)
        Icons.draw(c, Icon.MENU, menuRect.centerX(), menuRect.centerY(), dp(17f), Pal.TEXT)

        // Traum des Schläfers: schmaler Pixelbalken am unteren Rand der Leiste, blinkt kurz vor dem Ziel
        val df = (g.dream / de.taymaerz.abyssal.core.Balance.DREAM_MAX).coerceIn(0f, 1f)
        val by = h - dp(5f); val bh = Px.u * 2
        fill.color = Color.argb(200, 20, 12, 30); c.drawRect(pad, by, w - pad, by + bh, fill)
        val ready = g.dreamChoices.isNotEmpty() || df > 0.9f
        fill.color = if (ready && sin(time * 8f) > 0f) Color.parseColor("#E8D8FF") else Pal.VIOLET
        c.drawRect(pad, by, pad + (w - 2 * pad) * (if (g.dreamChoices.isNotEmpty()) 1f else df), by + bh, fill)
        dreamRect.set(pad, by - dp(6f), w - pad, by + bh + dp(4f))

        // Bruder Aldric: große Lebensleiste unter der Leiste
        val boss = g.heroes.firstOrNull { it.boss }
        if (boss != null) {
            val bw = w * 0.7f; val bx = (w - bw) / 2; val bt = h + dp(10f)
            r.set(bx, bt, bx + bw, bt + dp(22f)); pill(c, r, Color.parseColor("#2A0A10"), Color.parseColor("#14050A"), if (boss.enraged) Pal.DANGER else Pal.GOLD)
            val inner = RectF(r.left + dp(6f), r.bottom - dp(8f), r.right - dp(6f), r.bottom - dp(4f))
            fill.color = Color.argb(255, 40, 10, 14); c.drawRect(inner, fill)
            fill.color = if (boss.enraged && sin(time * 10f) > 0f) Color.parseColor("#FF6A40") else Pal.DANGER
            c.drawRect(inner.left, inner.top, inner.left + inner.width() * (boss.hp / boss.maxHp).coerceIn(0f, 1f), inner.bottom, fill)
            text(c, boss.title.uppercase() + (if (boss.enraged) (if (boss.chief == null) tr(" · RACHESCHWUR", " · VENGEANCE") else tr(" · AUSSER SICH", " · FURIOUS")) else ""), w / 2, r.top + dp(12f), 10.5f, Pal.GOLD, bold = true, align = Paint.Align.CENTER)
        }
        hudBottom = h; newsTop = if (boss != null) h + dp(34f) else h
    }

    private fun rate(v: Float): String = if (kotlin.math.abs(v) < 0.05f) "±0/s" else (if (v > 0) "+" else "−") + String.format("%.1f/s", kotlin.math.abs(v))
    private fun fmt(s: Float): String { val t = s.toInt(); return "%d:%02d".format(t / 60, t % 60) }

    // ---------------------------------------------------------------- Leiste unten

    private fun drawDock(c: Canvas, g: Game, w: Float) {
        val h = dp(58f) + insetBottom
        dockTop = height - h
        dockRect.set(0f, dockTop, w, height.toFloat())
        Px.scrim(c, 0f, dockTop - dp(14f), w, height.toFloat(), Color.argb(248, 16, 12, 10), opaqueTop = false)
        fill.color = Pal.OUTLINE; c.drawRect(0f, kotlin.math.floor(dockTop - Px.u), w, kotlin.math.floor(dockTop), fill)
        fill.color = Renderer.withAlpha(Pal.BORDER_HI, 140); c.drawRect(0f, kotlin.math.floor(dockTop), w, kotlin.math.floor(dockTop + Px.u), fill)
        val n = Dock.entries.size
        val bw = (w - dp(8f)) / n
        val hintDock = host.advisor?.hint?.dock()
        for ((i, dk) in Dock.entries.withIndex()) {
            val x = dp(4f) + i * bw
            val rect = dockRects[i]
            rect.set(x + dp(2f), dockTop + dp(5f), x + bw - dp(2f), dockTop + dp(53f))
            val active = host.activeDock == dk
            if (active) {
                Px.frame(c, rect, Color.parseColor("#4A3D32"), Pal.GOLD)
            }
            if (hintDock == dk) {
                val p = 0.5f + 0.5f * sin(time * 5f)
                Px.outline(c, rect, Renderer.withAlpha(Pal.GOLD, (120 + 135 * p).toInt()))
                // Pfeil nach unten über dem Knopf
                val bob = if ((time * 4f).toInt() % 2 == 0) 0f else Px.u * 2
                Px.arrowDown(c, rect.centerX(), rect.top - dp(4f) - bob, Pal.GOLD)
            }
            Icons.draw(c, dk.icon, rect.centerX(), rect.top + dp(18f), dp(22f), if (active) Icons.color(dk.icon) else Renderer.lerpColor(Icons.color(dk.icon), Pal.DIM, 0.25f))
            text(c, dk.label, rect.centerX(), rect.top + dp(41f), 9.5f, if (active) Pal.GOLD else Pal.DIM, bold = active, align = Paint.Align.CENTER)
            if (host.dockBadge(dk)) {
                val bx = rect.centerX() + dp(14f); val by0 = rect.top + dp(8f); val bu = Px.u
                fill.color = Pal.OUTLINE; c.drawRect(bx - 2 * bu, by0 - 2 * bu, bx + 2 * bu, by0 + 2 * bu, fill)
                fill.color = Pal.EMBER; c.drawRect(bx - bu, by0 - bu, bx + bu, by0 + bu, fill)
            }
        }
    }

    // ---------------------------------------------------------------- über der Leiste

    private fun drawModeChip(c: Canvas, w: Float, bottom: Float): Float {
        // Die Erklärung darf bis zu drei Zeilen lang sein, dann wächst die Leiste mit.
        val room = (w - dp(20f) - dp(92f) - dp(56f)).coerceAtLeast(dp(60f))
        val about = host.modeInfo()
        tp.textSize = 11f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.DIM
        val info = StaticLayout.Builder.obtain(about, 0, about.length, tp, room.toInt()).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build()
        val h = kotlin.math.max(dp(48f), dp(28f) + info.height + dp(6f))
        modeRect.set(dp(10f), bottom - h, w - dp(10f), bottom)
        pill(c, modeRect, Color.parseColor("#382F28"), Color.parseColor("#231D18"), Pal.BORDER_HI, dp(14f))
        val icon = when (val m = host.mode) {
            Mode.Dig, Mode.Niche, Mode.Stairs -> Icon.PICK
            Mode.Rally -> Icon.SHIELD
            is Mode.Room -> roomIcon(m.type)
            is Mode.Build -> Icon.CANDLE
            is Mode.Trap -> Icon.TRAP
            is Mode.Cast -> Icon.SPELL
            Mode.Demolish -> Icon.TRASH
            Mode.Hand -> Icon.HAND
        }
        Icons.draw(c, icon, modeRect.left + dp(24f), modeRect.centerY(), dp(24f))
        modeDoneRect.set(modeRect.right - dp(92f), modeRect.centerY() - dp(17f), modeRect.right - dp(7f), modeRect.centerY() + dp(17f))
        tp.textSize = 13.5f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        val name = host.mode.label
        val sp = 13.5f * (room / tp.measureText(name)).coerceIn(0.72f, 1f)
        tp.textSize = sp * d * Pal.textScale
        text(c, TextUtils.ellipsize(name, tp, room, TextUtils.TruncateAt.END).toString(), modeRect.left + dp(46f), modeRect.top + dp(20f), sp, Pal.TEXT, bold = true)
        tp.textSize = 11f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.DIM
        c.save(); c.translate(modeRect.left + dp(46f), modeRect.top + dp(26f)); info.draw(c); c.restore()
        Px.frame(c, modeDoneRect, brass, brassEdge)
        Icons.draw(c, Icon.CHECK, modeDoneRect.left + dp(18f), modeDoneRect.centerY(), dp(16f), Color.parseColor("#2A1406"))
        text(c, tr("Fertig", "Done"), modeDoneRect.left + dp(30f), modeDoneRect.centerY() + dp(5f), 13f, Color.parseColor("#2A1406"), bold = true)
        return modeRect.top
    }

    private var skillFlash = FloatArray(4)
    private var skillWasReady = BooleanArray(4)

    /** Die Heldenleiste: links Porträt mit Leben und Kraft, daneben der Umschalter, rechts vier große Fähigkeiten. */
    private fun drawHeroBar(c: Canvas, g: Game, w: Float, bottom: Float): Float {
        val h = g.herald; val champ = g.champion ?: return bottom
        val side = dp(10f); val gap = dp(6f); val size = dp(50f)
        heroBarRect.set(side, bottom - size - dp(10f), w - side, bottom)
        pill(c, heroBarRect, Color.parseColor("#2E2620"), Color.parseColor("#1E1A15"), if (h.auto) Pal.BORDER_HI else Pal.GOLD, dp(14f))
        val top = heroBarRect.top + dp(5f)
        heroFaceRect.set(heroBarRect.left + dp(5f), top, heroBarRect.left + dp(5f) + size, top + size)
        val life = (champ.hp / champ.maxHp).coerceIn(0f, 1f)
        val danger = life < 0.35f && sin(time * 9f) > 0f
        Px.frame(c, heroFaceRect, Color.parseColor("#3A3028"), if (danger) Pal.DANGER else Pal.GOLD)
        val spr = Sprites.get(bodySpriteName(h.look))
        val k = kotlin.math.max(1f, kotlin.math.floor((size - dp(14f)) / kotlin.math.max(spr.width, spr.height)))
        r.set(heroFaceRect.centerX() - spr.width * k / 2, heroFaceRect.top + dp(3f), heroFaceRect.centerX() + spr.width * k / 2, heroFaceRect.top + dp(3f) + spr.height * k)
        c.drawBitmap(Sprites.fine(spr), null, r, spritePaint)
        fun gauge(yy: Float, f: Float, col: Int) {
            fill.color = Color.argb(230, 16, 10, 12); c.drawRect(heroFaceRect.left + dp(4f), yy, heroFaceRect.right - dp(4f), yy + dp(4f), fill)
            fill.color = col; c.drawRect(heroFaceRect.left + dp(4f), yy, heroFaceRect.left + dp(4f) + (heroFaceRect.width() - dp(8f)) * f.coerceIn(0f, 1f), yy + dp(4f), fill)
        }
        gauge(heroFaceRect.bottom - dp(12f), life, if (life < 0.35f) Pal.DANGER else Pal.GOOD)
        gauge(heroFaceRect.bottom - dp(7f), h.power / h.maxPower, Color.parseColor("#60A0FF"))
        text(c, "${h.level}", heroFaceRect.right - dp(5f), heroFaceRect.top + dp(13f), 11f, Pal.GOLD, bold = true, align = Paint.Align.RIGHT)

        heroModeRect.set(heroFaceRect.right + gap, top, heroFaceRect.right + gap + dp(56f), top + size)
        Px.frame(c, heroModeRect, if (h.auto) Color.parseColor("#332A23") else brass, if (h.auto) Pal.BORDER else brassEdge)
        Icons.draw(c, if (h.auto) Icon.BRAIN else Icon.HAND, heroModeRect.centerX(), heroModeRect.top + dp(18f), dp(20f), if (h.auto) Pal.DIM else ink)
        text(c, if (h.auto) tr("Selbst", "Auto") else tr("Du", "You"), heroModeRect.centerX(), heroModeRect.bottom - dp(8f), 11f, if (h.auto) Pal.TEXT else ink, bold = true, align = Paint.Align.CENTER)

        val from = heroModeRect.right + gap; val cell = (heroBarRect.right - dp(5f) - from - 3 * gap) / 4
        for ((i, s) in h.slots.withIndex()) {
            val rr = heroSkillRects[i]
            rr.set(from + i * (cell + gap), top, from + i * (cell + gap) + cell, top + size)
            val locked = h.level < s.level
            val cd = h.skillCd[s.ordinal]
            val ready = h.skillReady(s) && champ.fighting
            if (ready && !skillWasReady[i]) skillFlash[i] = time
            skillWasReady[i] = ready
            val fresh = ready && time - skillFlash[i] < 0.5f && time > 1f
            Px.frame(c, rr, Renderer.lerpColor(Color.parseColor("#17130F"), s.color, if (locked) 0.06f else if (ready) 0.42f else 0.16f), if (fresh) Color.WHITE else Renderer.withAlpha(s.color, if (locked) 70 else if (ready) 255 else 130))
            if (locked) {
                Icons.draw(c, Icon.LOCK, rr.centerX(), rr.centerY() - dp(6f), dp(16f), Pal.MUTED)
                text(c, tr("St. ${s.level}", "Lv ${s.level}"), rr.centerX(), rr.bottom - dp(7f), 10f, Pal.MUTED, bold = true, align = Paint.Align.CENTER)
                continue
            }
            Icons.draw(c, skillIcon(s), rr.centerX(), rr.centerY() - dp(5f), dp(24f), alpha = if (ready) 255 else 90)
            if (cd > 0f) {
                // Ladezeit: Der dunkle Vorhang sinkt nach unten weg, dazu die Sekunden
                fill.color = Color.argb(150, 8, 6, 10)
                val f = (cd / s.cooldown).coerceIn(0f, 1f)
                c.drawRect(rr.left + dp(2f), rr.bottom - dp(2f) - (rr.height() - dp(4f)) * f, rr.right - dp(2f), rr.bottom - dp(2f), fill)
                text(c, "${kotlin.math.ceil(cd).toInt()}", rr.centerX(), rr.centerY() + dp(6f), 17f, Color.WHITE, bold = true, align = Paint.Align.CENTER)
            } else text(c, "${s.cost}", rr.centerX(), rr.bottom - dp(6f), 10f, if (h.power >= s.cost) Color.parseColor("#A0C8FF") else Pal.DANGER, bold = true, align = Paint.Align.CENTER)
        }
        return heroBarRect.top
    }

    /** Für Tests: Mitte des Umschalters und eines Fähigkeitsfelds. */
    internal val heroModeCenter get() = heroModeRect.centerX() to heroModeRect.centerY()
    internal fun heroSkillCenter(i: Int) = heroSkillRects[i].centerX() to heroSkillRects[i].centerY()

    fun skillIcon(s: HeroSkill): Icon = when (s) {
        HeroSkill.SPALTHIEB -> Icon.SWORD
        HeroSkill.KRIEGSRUF -> Icon.FOLLOWERS
        HeroSkill.STURMSPRUNG -> Icon.HAMMER
        HeroSkill.LEBENSQUELL -> Icon.HEART
        HeroSkill.KETTENBLITZ -> Icon.SPELL
        HeroSkill.STEINHAUT -> Icon.SHIELD
        HeroSkill.FROSTRING -> Icon.ESSENCE
        HeroSkill.SEELENRUF -> Icon.SKULL
        HeroSkill.HIMMELSSTEIN -> Icon.FIRE
        HeroSkill.HEERBANN -> Icon.STAR
    }

    private fun drawSpellBar(c: Canvas, g: Game, w: Float, bottom: Float): Float {
        val list = g.spellSlots(); val cells = list.size + 1
        val gap = dp(8f)
        val size = min(dp(54f), (w - dp(40f) - (cells - 1) * gap) / cells)
        val total = cells * size + (cells - 1) * gap + dp(24f)
        spellBarRect.set(w / 2 - total / 2, bottom - size - dp(24f), w / 2 + total / 2, bottom)
        pill(c, spellBarRect, Color.parseColor("#332A23"), Color.parseColor("#1E1A15"), Pal.BORDER_HI, dp(18f))
        spellRects.forEach { it.setEmpty() }
        for (i in 0 until cells) {
            val s = list.getOrNull(i)
            val x = spellBarRect.left + dp(12f) + i * (size + gap)
            val rr = spellRects[if (s == null) Spell.SLOTS else i]
            rr.set(x, spellBarRect.top + dp(6f), x + size, spellBarRect.top + dp(6f) + size)
            r.set(rr.left, rr.top, rr.right, rr.bottom - dp(8f))
            if (s == null) {
                Px.frame(c, r, Color.parseColor("#17130F"), Pal.BORDER_HI)
                spellIcon(c, "book", rr.centerX(), rr.centerY() - dp(4f), dp(32f), 255)
                text(c, tr("Buch", "Book"), rr.centerX(), rr.bottom + dp(12f), 10.5f, Pal.DIM, bold = true, align = Paint.Align.CENTER)
                continue
            }
            val locked = g.spellBlock(s) != null
            val affordable = g.essence >= s.essence
            val selected = (host.mode as? Mode.Cast)?.spell == s
            Px.frame(c, r, Renderer.lerpColor(Color.parseColor("#17130F"), s.color, if (locked) 0.05f else if (selected) 0.4f else 0.16f), if (selected) Pal.GOLD else Renderer.withAlpha(s.color, if (locked) 90 else 255))
            if (locked) Icons.draw(c, Icon.LOCK, rr.centerX(), rr.centerY() - dp(4f), dp(18f), Pal.MUTED)
            else spellIcon(c, s.motif, rr.centerX(), rr.centerY() - dp(4f), dp(32f), if (affordable) 255 else 110)
            text(c, "${s.essence}", rr.centerX(), rr.bottom + dp(12f), 10.5f, if (affordable) Color.parseColor("#E0B0FF") else Pal.DANGER, bold = true, align = Paint.Align.CENTER)
        }
        return spellBarRect.top
    }

    private var typedMsg: AdvisorMsg? = null
    private var typedStart = 0L
    private var typing = false
    private var lastBlip = -1

    /** Kurze Fassung: lange Reden zeigen nur den Arbeitsauftrag (letzter Absatz). */
    private fun advisorText(msg: AdvisorMsg): String =
        if (msg.text.length <= 200 || !msg.text.contains("\n\n")) msg.text else msg.text.substringAfterLast("\n\n")

    private fun drawAdvisor(c: Canvas, w: Float, bottom: Float, msg: AdvisorMsg): Float {
        val pad = dp(10f)
        val inner = dp(12f)
        val textLeft = pad + inner + dp(46f)
        val textW = (w - textLeft - pad - inner).toInt().coerceAtLeast(10)
        val full = advisorText(msg)
        if (msg !== typedMsg) { typedMsg = msg; typedStart = System.currentTimeMillis() }
        val shown = ((System.currentTimeMillis() - typedStart) * Settings.typeRate).toInt().coerceAtMost(Int.MAX_VALUE / 2)
        typing = shown < full.length
        // Grubba brabbelt: eine Silbe je drei Buchstaben, Pausen bei Leerzeichen und Satzzeichen
        if (typing && shown / 3 != lastBlip) { lastBlip = shown / 3; if (full.getOrNull(shown - 1)?.isLetter() == true) Sfx.voice(goblin = true) }
        val body = full
        tp.textSize = 13.5f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        val layout = StaticLayout.Builder.obtain(body, 0, body.length, tp, textW).setLineSpacing(0f, 1.08f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        val btnH = dp(34f)
        val h = inner + dp(18f) + layout.height + dp(10f) + btnH + inner
        advisorRect.set(pad, bottom - h, w - pad, bottom)
        pill(c, advisorRect, Color.parseColor("#302A24"), Color.parseColor("#1E1A15"), Renderer.withAlpha(Pal.GOLD, 150), dp(16f))
        drawGrubba(c, pad + inner + dp(19f), advisorRect.top + inner + dp(19f), dp(17f))
        val head = if (msg.id.startsWith("obj")) host.game.objective?.let { tr("Ziel ${host.game.objectiveIndex + 1}/${Objectives.list.size} · ${it.title}", "Goal ${host.game.objectiveIndex + 1}/${Objectives.list.size} · ${it.title}") } ?: "Grubba" else "Grubba"
        tp.textSize = 12f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        text(c, TextUtils.ellipsize(head, tp, textW.toFloat(), TextUtils.TruncateAt.END).toString(), textLeft, advisorRect.top + inner + dp(11f), 12f, Pal.GOLD, bold = true)
        c.save(); c.translate(textLeft, advisorRect.top + inner + dp(18f))
        tp.textSize = 13.5f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Pal.TEXT
        if (typing) {
            // Nur den schon „gesprochenen“ Teil zeigen; Höhe bleibt die des ganzen Texts.
            val part = full.substring(0, shown.coerceIn(0, full.length))
            StaticLayout.Builder.obtain(part, 0, part.length, tp, textW).setLineSpacing(0f, 1.08f).build().draw(c)
        } else layout.draw(c)
        c.restore()
        // Knöpfe rechts unten, kompakt
        val by = advisorRect.bottom - inner - btnH
        tp.textSize = 13f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        val okW = tp.measureText("OK") + dp(36f)
        advisorOkRect.set(advisorRect.right - inner - okW, by, advisorRect.right - inner, by + btnH)
        advisorActionRect.setEmpty()
        if (msg.action != null) {
            val aw = tp.measureText(msg.action) + dp(32f)
            advisorActionRect.set(advisorOkRect.left - dp(8f) - aw, by, advisorOkRect.left - dp(8f), by + btnH)
            Px.frame(c, advisorActionRect, brass, brassEdge)
            text(c, msg.action, advisorActionRect.centerX(), advisorActionRect.centerY() + dp(4.5f), 13f, Color.parseColor("#2A1406"), bold = true, align = Paint.Align.CENTER)
        }
        pill(c, advisorOkRect, Color.parseColor("#453B33"), Color.parseColor("#332A23"), Pal.BORDER_HI, dp(10f))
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
        Icons.draw(c, Icon.STAR, cx, cy + if ((time * 2f).toInt() % 2 == 0) 0f else -Px.u, dp(16f), Pal.GOLD)
        text(c, "${g.objectiveIndex + 1}/${Objectives.list.size}", objRect.left + dp(32f), cy + dp(4.5f), 12f, Pal.GOLD, bold = true)
        tp.textSize = 13f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        val title = TextUtils.ellipsize(o.title, tp, objRect.width() - dp(110f), TextUtils.TruncateAt.END).toString()
        text(c, title, objRect.left + dp(68f), cy + dp(4.5f), 13f, Pal.TEXT, bold = true)
        text(c, "?", objRect.right - dp(16f), cy + dp(5f), 15f, Pal.GOLD, bold = true, align = Paint.Align.CENTER)
        return objRect.top
    }

    /** Grubba Rotzahn: grüner Goblinkopf mit Hauer und misstrauischem Blick. */
    fun drawGrubba(c: Canvas, x: Float, y: Float, s: Float) {
        r.set(x - s * 1.25f, y - s * 1.25f, x + s * 1.25f, y + s * 1.25f)
        Px.frame(c, r, Color.parseColor("#3A3028"), Pal.GOLD)
        // Handgesetztes Pixelporträt, ganzzahlig vergrößert
        val frame = when {
            typing && (time * 7f).toInt() % 2 == 0 -> "grubba_talk"
            (time % 3.7f) < 0.14f -> "grubba_blink"
            else -> "grubba"
        }
        val bmp = Sprites.get(frame)
        val k = kotlin.math.max(1f, kotlin.math.floor(s * 2.3f / bmp.width))
        val half = bmp.width * k / 2f
        val l = kotlin.math.floor(x - half); val t = kotlin.math.floor(y - half)
        r.set(l, t, l + bmp.width * k, t + bmp.height * k)
        c.drawBitmap(Sprites.fine(bmp), null, r, spritePaint)
        r.set(x - s * 1.25f, y - s * 1.25f, x + s * 1.25f, y + s * 1.25f)
    }

    private val spritePaint = Paint(0).apply { isFilterBitmap = false }

    private fun drawToast(c: Canvas, w: Float, bottom: Float) {
        val msg = toastText ?: return
        val age = (System.currentTimeMillis() - toastAt) / 1000f
        if (age > 2.6f) { toastText = null; return }
        val a = (255 * min(1f, (2.6f - age) / 0.4f)).toInt()
        tp.textSize = 13f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
        val maxW = (w - dp(48f)).toInt()
        val layout = StaticLayout.Builder.obtain(msg, 0, msg.length, tp, maxW).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        var lw = 0f
        for (i in 0 until layout.lineCount) lw = kotlin.math.max(lw, layout.getLineWidth(i))
        val tr = RectF(w / 2 - lw / 2 - dp(16f), bottom - layout.height - dp(22f), w / 2 + lw / 2 + dp(16f), bottom - dp(4f))
        Px.frame(c, tr, Pal.PANEL2, Pal.BORDER_HI, a)
        tp.color = Renderer.withAlpha(Pal.TEXT, a)
        c.save(); c.translate(w / 2 - maxW / 2f, tr.top + dp(9f)); layout.draw(c); c.restore()
    }

    // ---------------------------------------------------------------- Meldungen

    private fun bannerStep() = if (Settings.calm) dp(40f) else dp(52f)

    /** Kleine Zeichen am rechten Rand: Hier wartet etwas auf dich. */
    private fun drawPending(c: Canvas, w: Float) {
        pendingRects.clear()
        var y = newsTop + dp(8f) + banners.size * bannerStep()
        for (p in host.pending()) {
            val rr = RectF(w - dp(66f), y, w - dp(10f), y + dp(50f))
            Px.frame(c, rr, Pal.PANEL, Renderer.lerpColor(Pal.BORDER_HI, Pal.GOLD, 0.5f + 0.5f * sin(time * 3f)))
            Icons.draw(c, p.icon, rr.centerX(), rr.top + dp(18f), dp(22f))
            text(c, p.label, rr.centerX(), rr.bottom - dp(8f), 10f, Pal.GOLD, bold = true, align = Paint.Align.CENTER)
            pendingRects += rr to p
            y += dp(56f)
        }
    }

    private fun drawBanners(c: Canvas, w: Float) {
        val now = System.currentTimeMillis()
        banners.removeAll { now - it.born > 4200 }
        var y = newsTop + dp(8f)
        // Neben den Etagenkarten, nicht darüber
        val left = if (floorMaps.bounds.isEmpty) dp(16f) else kotlin.math.max(dp(16f), floorMaps.bounds.right + dp(6f))
        for (b in banners) {
            val age = (now - b.born) / 1000f
            val inT = min(1f, age / 0.25f)
            val outT = if (age > 3.7f) (age - 3.7f) / 0.5f else 0f
            val a = (255 * (1f - outT)).toInt().coerceIn(0, 255)
            val h = if (Settings.calm) dp(34f) else dp(46f)
            val off = (1f - inT) * -dp(24f)
            b.rect.set(left, y + off, w - dp(16f), y + off + h)
            val accent = when (b.card.kind) {
                CardKind.GOOD -> Pal.GOOD
                CardKind.BAD -> Pal.DANGER
                CardKind.MAJOR, CardKind.STORY -> Pal.GOLD
                CardKind.INFO -> Pal.VIOLET
            }
            Px.frame(c, b.rect, Pal.PANEL, accent, a)
            val icon = iconFor(b.card)
            Icons.draw(c, icon, b.rect.left + dp(24f), b.rect.centerY(), if (Settings.calm) dp(18f) else dp(22f), alpha = a)
            if (Settings.calm) {
                // Eine schmale Zeile; wer mehr wissen will, tippt darauf.
                tp.textSize = 12.5f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
                text(c, TextUtils.ellipsize(b.card.title, tp, b.rect.width() - dp(56f), TextUtils.TruncateAt.END).toString(), b.rect.left + dp(44f), b.rect.centerY() + dp(4.5f), 12.5f, Renderer.withAlpha(Pal.TEXT, a), bold = true)
                y += h + dp(6f); continue
            }
            tp.textSize = 13f * d * Pal.textScale; tp.typeface = Pal.SANS_BOLD
            val title = TextUtils.ellipsize(b.card.title, tp, b.rect.width() - dp(56f), TextUtils.TruncateAt.END).toString()
            text(c, title, b.rect.left + dp(44f), b.rect.top + dp(19f), 13f, Renderer.withAlpha(Pal.TEXT, a), bold = true)
            tp.textSize = 11f * d * Pal.textScale; tp.typeface = Pal.SANS
            val body = TextUtils.ellipsize(b.card.text.trim().replace(LINES, " · "), tp, b.rect.width() - dp(56f), TextUtils.TruncateAt.END).toString()
            text(c, body, b.rect.left + dp(44f), b.rect.top + dp(35f), 11f, Renderer.withAlpha(Pal.DIM, a))
            y += h + dp(6f)
        }
    }

    fun iconFor(card: Card): Icon = when (card.icon) {
        "👑" -> Icon.SKULL
        "🎖" -> Icon.STAR
        "💤" -> Icon.EYE
        "📜" -> Icon.BOOK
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
    private var downAt = 0L
    private var downSkill = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTarget = hit(x, y)
                downAt = System.currentTimeMillis()
                downSkill = !heroBarRect.isEmpty && heroSkillRects.any { it.contains(x, y) }
                if (downTarget != null) Sfx.ui(Sfx.S.PRESS)
                downInside = downTarget != null || heroBarRect.contains(x, y) || hudRect.contains(x, y) || dockRect.contains(x, y) ||
                    pendingRects.any { it.first.contains(x, y) } || modeRect.contains(x, y) || spellBarRect.contains(x, y) || advisorRect.contains(x, y) || mishapRect.contains(x, y) || frogRect.contains(x, y) || objRect.contains(x, y) || floorMaps.bounds.contains(x, y) || banners.any { it.rect.contains(x, y) }
                return downInside
            }
            MotionEvent.ACTION_UP -> {
                if (downInside) {
                    val t = if (downSkill && System.currentTimeMillis() - downAt > 450) ({ host.onHeroSlots() }) else hit(x, y)
                    if (t != null && t === downTarget || (t != null && downTarget != null)) {
                        buzz(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        Sfx.ui(Sfx.S.CLICK)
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
        if (frogRect.contains(x, y)) return { frogAt = 0L; toast(tr("Der Frosch ist beleidigt, aber weg.", "The frog is offended, but gone.")) }
        if (!mishapRect.isEmpty && mishapRect.contains(x, y)) return when {
            mishapMuteRect.contains(x, y) -> ({ mishap?.let { Settings.muteMishap(it.name) }; mishap = null; toast(tr("Ab jetzt nur noch das Geräusch. Zurück geht es in den Einstellungen.", "From now on only the sound. You can undo this in the settings.")) })
            mishapOkRect.contains(x, y) -> ({ mishap = null })
            else -> null
        }
        for ((i, rr) in dockRects.withIndex()) if (rr.contains(x, y)) return { host.onDock(Dock.entries[i]) }
        if (speedRect.contains(x, y)) return { host.onSpeed() }
        if (menuRect.contains(x, y)) return { host.onMenu() }
        if (waveRect.contains(x, y)) return { host.onWave() }
        for ((rr, info) in resRects) if (rr.contains(x, y)) return { toast(info) }
        if (dreamRect.contains(x, y)) return {
            val g = host.game
            toast(if (g.dreamChoices.isNotEmpty()) tr("Der Schläfer träumt – wähle einen Segen!", "The Sleeper dreams – choose a boon!")
            else tr("Traum des Schläfers ${g.dream.toInt()}/100 · gefallene Helden, Wellen und Seelenkristalle füllen ihn. Segen: ${g.boons.size}", "Sleeper's dream ${g.dream.toInt()}/100 · fallen heroes, waves and soul crystals fill it. Boons: ${g.boons.size}"))
        }
        if (!objRect.isEmpty && objRect.contains(x, y)) return { host.onObjective() }
        if (moodRect.contains(x, y)) return { host.onMood() }
        if (!modeDoneRect.isEmpty && modeRect.contains(x, y) && modeDoneRect.contains(x, y)) return { host.onModeDone() }
        if (!heroBarRect.isEmpty && heroBarRect.contains(x, y)) {
            if (heroFaceRect.contains(x, y)) return { host.onHeroFocus() }
            if (heroModeRect.contains(x, y)) return { host.onHeroToggle() }
            for ((i, rr) in heroSkillRects.withIndex()) if (rr.contains(x, y)) return { host.onHeroSkill(i) }
        }
        if (!spellBarRect.isEmpty) for ((i, rr) in spellRects.withIndex()) if (!rr.isEmpty && rr.contains(x, y)) return { if (i == Spell.SLOTS) host.onSpellBook() else host.game.spellSlots().getOrNull(i)?.let { host.onSpell(it) } }
        if (!advisorRect.isEmpty) {
            if (typing && advisorRect.contains(x, y)) return { typedStart = 0L }
            if (!advisorActionRect.isEmpty && advisorActionRect.contains(x, y)) return { host.onAdvisorAction() }
            if (advisorOkRect.contains(x, y)) return { host.onAdvisorDismiss() }
        }
        pendingRects.firstOrNull { it.first.contains(x, y) }?.let { return it.second.open }
        for (b in banners.reversed()) if (b.rect.contains(x, y)) return { banners.remove(b); host.onBanner(b.card) }
        if (floorMaps.bounds.contains(x, y)) return floorMaps.hit(host.game, x, y, { wx, wy -> host.onMapJump(wx, wy) }) { f ->
            toast(tr("Etage ${f + 1} ist noch verschlossen. Bauen → Graben → Treppe hinab.", "Floor ${f + 1} is still sealed. Build → Dig → Stairs down."))
        }
        return null
    }

    fun roomIcon(t: de.taymaerz.abyssal.core.RoomType?): Icon = when (t) {
        null -> Icon.TRASH
        de.taymaerz.abyssal.core.RoomType.BRUT, de.taymaerz.abyssal.core.RoomType.REITTIERHORT -> Icon.EGG
        de.taymaerz.abyssal.core.RoomType.FARM -> Icon.MUSHROOM
        de.taymaerz.abyssal.core.RoomType.SCHATZ -> Icon.GOLD
        de.taymaerz.abyssal.core.RoomType.WERKSTATT -> Icon.ANVIL
        de.taymaerz.abyssal.core.RoomType.TEMPEL -> Icon.CANDLE
        de.taymaerz.abyssal.core.RoomType.ALTAR -> Icon.FUSION
        de.taymaerz.abyssal.core.RoomType.GLUTGARTEN -> Icon.CANDLE
        de.taymaerz.abyssal.core.RoomType.GRUFTMOOS -> Icon.MUSHROOM
        de.taymaerz.abyssal.core.RoomType.HEILGARTEN -> Icon.HEART
        else -> Icon.MUSHROOM
    }
}

internal fun mishapSprite(m: de.taymaerz.abyssal.core.Mishap): String = when (m) {
    de.taymaerz.abyssal.core.Mishap.ZIEGE -> "ms_ziege"; de.taymaerz.abyssal.core.Mishap.FROSCH -> "ms_frosch"; de.taymaerz.abyssal.core.Mishap.ELSTER -> "ms_elster"
    de.taymaerz.abyssal.core.Mishap.KAESE -> "ms_kaese"; de.taymaerz.abyssal.core.Mishap.SCHWEIN -> "ms_schwein"; de.taymaerz.abyssal.core.Mishap.NIESEN -> "ms_pfeffer"
    de.taymaerz.abyssal.core.Mishap.DONNERBALKEN -> "ms_klo"; de.taymaerz.abyssal.core.Mishap.STREIK -> "ms_schild"
}

internal fun mishapSound(m: de.taymaerz.abyssal.core.Mishap): Sfx.S = when (m) {
    de.taymaerz.abyssal.core.Mishap.ZIEGE -> Sfx.S.GOAT; de.taymaerz.abyssal.core.Mishap.FROSCH -> Sfx.S.CROAK; de.taymaerz.abyssal.core.Mishap.ELSTER -> Sfx.S.CAW
    de.taymaerz.abyssal.core.Mishap.KAESE -> Sfx.S.CHEESE; de.taymaerz.abyssal.core.Mishap.SCHWEIN -> Sfx.S.OINK; de.taymaerz.abyssal.core.Mishap.NIESEN -> Sfx.S.SNEEZE
    de.taymaerz.abyssal.core.Mishap.DONNERBALKEN -> Sfx.S.PLUMPS; de.taymaerz.abyssal.core.Mishap.STREIK -> Sfx.S.STRIKE
}
