package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.tr
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
        data class Story(val pages: List<Pair<String, String>>, val finalLabel: String = tr("Tiefer!", "Deeper!")) : Scene()
        data class End(val victory: Boolean, val title: String, val text: String) : Scene()
    }

    var scene: Scene = Scene.Title(false)
        set(v) { field = v; page = 0; pageStart = time; sceneStart = time; invalidate() }
    var insetTop = 0
    var insetBottom = 0

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private val fill = Paint(0).apply { isFilterBitmap = false }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    private val start = System.nanoTime()
    private val time get() = (System.nanoTime() - start) / 1e9f
    private var page = 0
    private var pageStart = 0f
    private var sceneStart = 0f
    /** Überschrift der gerade gezeigten Geschichtsseite (für die passende Musik). */
    val pageTitle: String? get() = (scene as? Scene.Story)?.pages?.getOrNull(page)?.first
    private var pressed: String? = null
    private var storyTyping = false
    private var lastNarr = -1
    private val version = try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }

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

    // ---------------------------------------------------------------- Pixel-Hintergrund

    private val blit = Paint(0).apply { isFilterBitmap = false }
    private var bg: Bitmap? = null
    private var bgKey = ""
    private var k = 3f          // Bildschirmpixel je Kunstpixel
    private var bw = 0; private var bh = 0
    private var heartX = 0; private var heartY = 0

    private fun col(hex: String) = Color.parseColor(hex)
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    private fun dith(x: Int, y: Int, f: Float) = BAYER[(y and 3) * 4 + (x and 3)] < (f * 16f).toInt()

    /** Ruhender Teil des Bildes (Himmel, Berg, Riss, Licht) in Kunstpixeln, einmal je Bildschirmgröße. */
    private fun buildBackdrop(w: Float, h: Float) {
        k = kotlin.math.max(2f, kotlin.math.round(w / 150f))
        bw = kotlin.math.ceil(w / k).toInt(); bh = kotlin.math.ceil(h / k).toInt()
        heartX = bw / 2
        heartY = (min(h * 0.6f, h - insetBottom - dp(310f)) / k).toInt()
        val px = IntArray(bw * bh)
        // Himmel: harte Farbstufen mit Bayer-Übergang statt Verlauf
        val sky = intArrayOf(col("#2A2019"), col("#231B15"), col("#1C1611"), col("#15110D"), col("#0E0B09"), col("#080605"))
        for (y in 0 until bh) {
            val f = y.toFloat() / bh * (sky.size - 1)
            val i = f.toInt().coerceAtMost(sky.size - 2)
            for (x in 0 until bw) px[y * bw + x] = if (dith(x, y, f - i)) sky[i + 1] else sky[i]
        }
        // Feste Sterne (blinkende kommen später dazu)
        for (i in 0 until 50) {
            val sx = (Renderer.rnd(i, 1) * bw).toInt(); val sy = (Renderer.rnd(i, 2) * bh * 0.38f).toInt()
            px[sy * bw + sx] = if (i % 5 == 0) col("#8C84A8") else col("#4E4860")
        }
        // Heller Schein um das Herz: gestufte Ringe, gerastert
        val glowR = bw * 0.55f
        val glow = intArrayOf(col("#5A2A14"), col("#3E1E10"), col("#2A160C"))
        // Bergrücken: Höhen je Spalte aus Zufallsstützpunkten, glatt interpoliert
        fun ridge(baseY: Float, amp: Float, fillC: Int, rim: Int, seed: Int, collapsed: Boolean) {
            val n = 14
            val pts = FloatArray(n + 1) { kk ->
                val center = 1f - kotlin.math.abs(kk - n / 2f) / (n / 2f)
                var y = baseY - amp * center * center - Renderer.rnd(kk, seed) * amp * 0.25f
                if (collapsed && kk in (n / 2 - 1)..(n / 2 + 1)) y += amp * 0.35f
                y
            }
            for (x in 0 until bw) {
                val f = x.toFloat() / (bw - 1) * n
                val i = f.toInt().coerceAtMost(n - 1); val tt = f - i
                // Zackiger Grat: lineare Stücke plus Pixelrauschen
                val top = ((pts[i] * (1 - tt) + pts[i + 1] * tt) / k + (Renderer.rnd(x, seed + 3) * 2f).toInt()).toInt().coerceIn(0, bh)
                for (y in top until bh) {
                    val dx = x - heartX; val dy = (y - heartY) * 1.4f
                    val dist = kotlin.math.sqrt(dx * dx + dy * dy) / glowR
                    var c = if (y == top) rim else fillC
                    // Felsrisse im Gestein
                    if (y > top + 2 && Renderer.rnd(x * 7 + y, seed) < 0.025f) c = Px.darken(fillC, 0.35f)
                    if (dist < 1f) {
                        val lvl = (1f - dist) * 3f
                        val li = lvl.toInt().coerceAtMost(2)
                        if (dith(x, y, lvl - li) || li > 0) c = Renderer.lerpColor(c, glow[2 - li], 0.55f)
                    }
                    px[y * bw + x] = c
                }
            }
        }
        ridge(h * 0.46f, h * 0.2f, col("#30261E"), col("#4A3B2E"), 7, true)
        ridge(h * 0.56f, h * 0.14f, col("#1F1913"), col("#34291F"), 9, false)
        ridge(h * 0.66f, h * 0.08f, col("#120E0B"), col("#221A14"), 11, false)
        // Glühender Riss im Berg: Zickzack aus Pixeln, heller Kern
        val gx = bw / 2; val gy = (h * 0.42f / k).toInt()
        val zig = intArrayOf(0, -3, 2, -1, 3, -2, 1)
        var cx = gx
        val len = (dp(95f) / k).toInt()
        for (j in 0 until len) {
            val seg = j * zig.size / len
            val target = gx + zig[seg] * 2
            if (j % 3 == 0) cx += Integer.signum(target - cx)
            val y = gy + j
            if (y !in 0 until bh) continue
            px[y * bw + cx] = col("#FFD27A")
            if (cx + 1 < bw) px[y * bw + cx + 1] = col("#E0701E")
            if (cx - 1 >= 0 && j % 2 == 0) px[y * bw + cx - 1] = col("#8E2A22")
        }
        // Unten dunkler für Text: gerasterte Stufen
        val dark = col("#050208")
        for (y in (bh * 0.55f).toInt() until bh) {
            val f = ((y - bh * 0.55f) / (bh * 0.45f)).coerceIn(0f, 1f) * 0.85f
            for (x in 0 until bw) if (dith(x, y, f)) px[y * bw + x] = dark
        }
        bg = Bitmap.createBitmap(px, bw, bh, Bitmap.Config.ARGB_8888)
    }

    private fun dot(c: Canvas, x: Int, y: Int, color: Int, size: Int = 1) {
        fill.color = color
        c.drawRect(x * k, y * k, (x + size) * k, (y + size) * k, fill)
    }

    private fun drawBackdrop(c: Canvas, w: Float, h: Float, t: Float, dt: Float) {
        val key = "${width}x${height}x$insetBottom"
        if (bg == null || key != bgKey) { bgKey = key; buildBackdrop(w, h) }
        r.set(0f, 0f, bw * k, bh * k)
        c.drawBitmap(bg!!, null, r, blit)
        // Blinkende Sterne als kleine Kreuze
        for (i in 0 until 9) {
            val on = sin(t * (0.7f + Renderer.rnd(i, 13)) + i * 2f) > 0.55f
            if (!on) continue
            val sx = (Renderer.rnd(i, 11) * bw).toInt(); val sy = (Renderer.rnd(i, 12) * bh * 0.32f).toInt() + 2
            dot(c, sx, sy, col("#FFF6D8"))
            for ((ox, oy) in arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) dot(c, sx + ox, sy + oy, col("#8C84A8"))
        }
        // Herzstein: handgesetztes Sprite, schlägt (Bildwechsel) und schwebt in ganzen Pixeln
        val beat = (t * 1.8f) % (2 * PI.toFloat())
        val frame = when { beat < 0.35f -> "heart#hot#hot"; beat < 0.8f -> "heart#hot"; else -> "heart" }
        val bob = kotlin.math.round(sin(t * 1.4f) * 2f).toInt()
        val hs = Sprites.get(frame)
        val scale = kotlin.math.max(2, (dp(100f) / (hs.width * k)).toInt())
        val hl = heartX - hs.width * scale / 2; val ht = heartY + bob - hs.height * scale / 2
        r.set(hl * k, ht * k, (hl + hs.width * scale) * k, (ht + hs.height * scale) * k)
        c.drawBitmap(Sprites.fine(hs), null, r, blit)
        // Runen kreisen als Pixelpunkte, vorne heller als hinten
        val rx = hs.width * scale * 1.15f; val ry = hs.height * scale * 0.38f
        for (j in 0 until 10) {
            val a = t * 0.4f + j * 2 * PI.toFloat() / 10
            val front = sin(a) > 0
            val x = (heartX + cos(a) * rx).toInt(); val y = (heartY + bob + sin(a) * ry).toInt()
            dot(c, x - 1, y - 1, Pal.OUTLINE, 3)
            dot(c, x, y, if (front) col("#FFB347") else col("#8E2A22"))
        }
        // Glut steigt auf, in ganzen Kunstpixeln, kühlt über Gelb → Orange → Rot ab
        if (embers.size < 60 && Math.random() < 0.45) embers += Ember(heartX + (Math.random().toFloat() - 0.5f) * bw * 0.5f, heartY + 6f,
            (Math.random().toFloat() - 0.5f) * 5f, -(7f + Math.random().toFloat() * 14f), 4f, if (Math.random() < 0.2) 2f else 1f)
        val it = embers.iterator()
        while (it.hasNext()) {
            val e = it.next(); e.life -= dt; e.x += e.vx * dt + sin(t * 2f + e.y * 0.3f) * 0.08f; e.y += e.vy * dt
            if (e.life <= 0f) { it.remove(); continue }
            val c0 = when { e.life > 3f -> col("#FFE45A"); e.life > 1.8f -> col("#FFB347"); e.life > 0.8f -> col("#E0701E"); else -> col("#8E2A22") }
            dot(c, e.x.toInt(), e.y.toInt(), c0, e.size.toInt())
        }
    }

    /** Text mit hartem Pixelrand und farbigem Schlagschatten statt weichem Glühen. */
    private fun glowText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, serif: Boolean, spacing: Float = 0f, alpha: Int = 255, logo: Boolean = false) {
        val o = Px.u
        val sp = fitSp(s, size, serif, spacing, width - dp(40f), logo)
        centered(c, s, x, y + 2 * o, sp, Renderer.withAlpha(glow, alpha * 3 / 4), serif = serif, spacing = spacing, logo = logo)
        for ((dx, dy) in arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, 1 to 1)) centered(c, s, x + dx * o, y + dy * o, sp, Renderer.withAlpha(Pal.OUTLINE, alpha), serif = serif, spacing = spacing, logo = logo)
        centered(c, s, x, y, sp, Renderer.withAlpha(color, alpha), serif = serif, spacing = spacing, logo = logo)
    }

    /** Verkleinert lange Überschriften (z. B. Kartentitel), bis sie in [maxW] passen. */
    private fun fitSp(s: String, sp: Float, serif: Boolean, spacing: Float, maxW: Float, logo: Boolean = false): Float {
        tp.textSize = sp * d * (if (serif) 1f else Pal.textScale); tp.typeface = if (logo) Pal.LOGO else if (serif) Pal.SERIF else Pal.SANS; tp.letterSpacing = spacing
        val m = tp.measureText(s)
        tp.letterSpacing = 0f
        return if (maxW > 0f && m > maxW) sp * maxW / m else sp
    }

    private fun centered(c: Canvas, s: String, x: Float, y: Float, sp: Float, color: Int, serif: Boolean = false, bold: Boolean = false, spacing: Float = 0f, logo: Boolean = false) {
        tp.textSize = sp * d * (if (serif) 1f else Pal.textScale); tp.color = color; tp.typeface = if (logo) Pal.LOGO else if (serif) Pal.SERIF else if (bold) Pal.SANS_BOLD else Pal.SANS
        tp.letterSpacing = spacing; tp.textAlign = Paint.Align.CENTER
        c.drawText(s, x, y, tp)
        tp.letterSpacing = 0f; tp.textAlign = Paint.Align.LEFT
    }

    private fun button(c: Canvas, b: Btn, x: Float, y: Float, w: Float, h: Float = dp(52f)) {
        // Hereinrutschen in ganzen Rahmenpixeln, nacheinander
        val idx = buttons.size
        val k = ((time - sceneStart - 0.15f - idx * 0.08f) / 0.25f).coerceIn(0f, 1f)
        if (k <= 0f) { b.rect.set(x - w / 2, y, x + w / 2, y + h); buttons += b; return }
        val ease = 1f - (1f - k) * (1f - k) * (1f - k)
        val u = Px.u
        val slide = kotlin.math.floor((1f - ease) * dp(40f) / u) * u
        val press = if (pressed == b.id) u else 0f
        b.rect.set(x - w / 2, y + slide + press, x + w / 2, y + h + slide + press)
        if (b.primary) {
            Px.frame(c, b.rect, Color.parseColor("#C8902F"), Color.parseColor("#F0C868"))
            // Glanz: alle paar Sekunden läuft ein schräger Pixelstreifen über den Knopf
            val gt = ((time + idx * 0.7f) % 3.2f) / 0.6f
            if (gt < 1f) {
                val gx = kotlin.math.floor((b.rect.left + (b.rect.width() + dp(40f)) * gt - dp(20f)) / u) * u
                fill.color = Color.argb(110, 255, 248, 210)
                for (row in 0 until ((b.rect.height() - 4 * u) / u).toInt()) {
                    val yy = b.rect.top + 2 * u + row * u
                    val xx = gx - row * u * 0.5f
                    val l = kotlin.math.max(b.rect.left + 2 * u, kotlin.math.floor(xx / u) * u); val r2 = kotlin.math.min(b.rect.right - 2 * u, l + 3 * u)
                    if (r2 > l) c.drawRect(l, yy, r2, yy + u, fill)
                }
            }
            centered(c, b.label, x, b.rect.centerY() + dp(7f), 20f, Color.parseColor("#2A1406"), bold = true)
        } else {
            Px.frame(c, b.rect, if (pressed == b.id) Px.darken(Pal.PANEL, 0.2f) else Pal.PANEL, Pal.BORDER_HI)
            centered(c, b.label, x, b.rect.centerY() + dp(7f), 19f, Pal.TEXT, bold = true)
        }
        buttons += b
    }

    private fun drawTitle(c: Canvas, w: Float, h: Float, t: Float, s: Scene.Title) {
        val ty = insetTop + h * 0.16f
        // Titel mit Glühen
        val k1 = ((t - sceneStart) / 0.5f).coerceIn(0f, 1f)
        val drop = { k: Float -> kotlin.math.floor((1f - k) * (1f - k) * -dp(30f) / Px.u) * Px.u }
        // Fraktur liest sich in gemischter Schreibung, nicht in Versalien.
        glowText(c, "Velthar", w / 2, ty + dp(30f) + drop(k1), 64f, Color.parseColor("#FFE6B0"), Pal.EMBER, true, 0.04f, alpha = (255 * k1).toInt(), logo = true)
        centered(c, "Battle of the Dungeons", w / 2, ty + dp(84f), 21f, Pal.TEXT, serif = true, spacing = 0.04f)
        val pb = Btn("profile", Profiles.active.let { p -> p.name.take(12) + " · " + p.level + (if (p.points > 0) " ★" else "") }, false)
        pb.rect.set(w - dp(190f), insetTop + dp(12f), w - dp(14f), insetTop + dp(46f))
        Px.frame(c, pb.rect, Pal.PANEL, if (Profiles.active.points > 0) Pal.GOLD else Pal.BORDER, thin = true)
        centered(c, pb.label, pb.rect.centerX(), pb.rect.centerY() + dp(6f), 15f, Pal.TEXT, bold = true)
        buttons += pb
        // Knöpfe
        var y = h - insetBottom - dp(52f) * 5 - dp(12f) * 4 - dp(54f)
        val bw = min(w - dp(64f), dp(320f))
        if (s.canContinue) { button(c, Btn("continue", tr("Fortsetzen", "Continue"), true), w / 2, y, bw); y += dp(64f) }
        button(c, Btn("new", tr("Neues Spiel", "New Game"), !s.canContinue), w / 2, y, bw); y += dp(64f)
        val half = (bw - dp(10f)) / 2
        button(c, Btn("villagewar", tr("Krieg der Dörfer", "War of Villages"), false), w / 2 - bw / 2 + half / 2, y, half)
        button(c, Btn("heroes", tr("Heldenschmiede", "Hero Forge"), false), w / 2 + bw / 2 - half / 2, y, half); y += dp(64f)
        button(c, Btn("multiplayer", tr("Mehrspieler", "Multiplayer"), false), w / 2 - bw / 2 + half / 2, y, half)
        button(c, Btn("lab", tr("Kreaturenlabor", "Creature Lab"), false), w / 2 + bw / 2 - half / 2, y, half); y += dp(64f)
        button(c, Btn("handbook", tr("Handbuch", "Handbook"), false), w / 2 - bw / 2 + half / 2, y, half)
        button(c, Btn("settings", tr("Optionen", "Options"), false), w / 2 + bw / 2 - half / 2, y, half)
        centered(c, (if (version.isEmpty()) "Alpha" else "Alpha $version") + tr(" · „Tiefer!“ – „Und weiter!“", " · “Deeper!” – “Onward!”"), w / 2, h - insetBottom - dp(18f), 13f, Pal.MUTED)
    }

    private fun drawStory(c: Canvas, w: Float, h: Float, t: Float, s: Scene.Story) {
        val (title, body) = s.pages[page]
        val a = min(1f, (t - pageStart) / 0.6f)
        val alpha = (255 * a).toInt()
        val pad = dp(28f)
        val top = insetTop + h * 0.12f
        glowText(c, title, w / 2, top, 30f, Color.parseColor("#FFE6B0"), Pal.EMBER, true, alpha = alpha)
        // Zierleiste: Pixelstrich mit Raute in der Mitte
        val u = Px.u; val ly = kotlin.math.floor(top + dp(16f))
        fill.color = Renderer.withAlpha(Pal.OUTLINE, alpha); c.drawRect(w / 2 - dp(60f), ly - u, w / 2 + dp(60f), ly + 2 * u, fill)
        fill.color = Renderer.withAlpha(Pal.GOLD, alpha); c.drawRect(w / 2 - dp(60f) + u, ly, w / 2 + dp(60f) - u, ly + u, fill)
        val mx = kotlin.math.floor(w / 2 / u) * u
        fill.color = Renderer.withAlpha(Pal.OUTLINE, alpha); c.drawRect(mx - 3 * u, ly - 2 * u, mx + 4 * u, ly + 3 * u, fill)
        fill.color = Renderer.withAlpha(Pal.GOLD, alpha); c.drawRect(mx - 2 * u, ly - u, mx + 3 * u, ly + 2 * u, fill); c.drawRect(mx - u, ly - 2 * u, mx + 2 * u, ly + 3 * u, fill)
        tp.textSize = 17f * d * Pal.textScale; tp.typeface = Pal.SANS; tp.color = Renderer.withAlpha(Pal.TEXT, alpha)
        val layout = StaticLayout.Builder.obtain(body, 0, body.length, tp, (w - 2 * pad).toInt()).setLineSpacing(0f, 1.3f).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        // Der Erzähler schreibt die Seite Buchstabe für Buchstabe und raunt dazu
        val shown = (((t - pageStart - 0.45f) * 1000f * Settings.typeRate * 0.8f).toInt()).coerceIn(0, body.length)
        storyTyping = shown < body.length
        if (storyTyping && shown / 4 != lastNarr) { lastNarr = shown / 4; if (body.getOrNull(shown - 1)?.isLetter() == true) Sfx.voice(goblin = false) }
        val visible = if (storyTyping) StaticLayout.Builder.obtain(body, 0, shown, tp, (w - 2 * pad).toInt()).setLineSpacing(0f, 1.3f).setAlignment(Layout.Alignment.ALIGN_CENTER).build() else layout
        // Halbtransparente Tafel hinter dem Text
        r.set(pad - dp(14f), top + dp(32f), w - pad + dp(14f), top + dp(52f) + layout.height + dp(20f))
        Px.frame(c, r, Renderer.withAlpha(Pal.PANEL2, 225), Pal.BORDER, (255 * a).toInt())
        c.save(); c.translate(pad, top + dp(52f)); visible.draw(c); c.restore()
        // Seitenpunkte
        val dy = h - insetBottom - dp(100f)
        for (i in s.pages.indices) {
            val u = Px.u
            val px0 = kotlin.math.floor((w / 2 + (i - (s.pages.size - 1) / 2f) * dp(16f)) / u) * u
            val py0 = kotlin.math.floor(dy / u) * u
            val rad = if (i == page) 2 * u else u
            fill.color = Pal.OUTLINE; c.drawRect(px0 - rad - u, py0 - rad - u, px0 + rad + u, py0 + rad + u, fill)
            fill.color = if (i == page) Pal.GOLD else Pal.MUTED; c.drawRect(px0 - rad, py0 - rad, px0 + rad, py0 + rad, fill)
        }
        val last = page == s.pages.size - 1
        val bw = min(w - dp(64f), dp(300f))
        button(c, Btn("next", if (last) s.finalLabel else tr("Weiter", "Next"), true), w / 2, h - insetBottom - dp(80f), bw)
        if (!last && s.pages.size > 1) {
            val b = Btn("skip", tr("Überspringen", "Skip"), false)
            b.rect.set(w - dp(130f), insetTop + dp(12f), w - dp(14f), insetTop + dp(46f))
            Px.frame(c, b.rect, Pal.PANEL, Pal.BORDER, thin = true)
            centered(c, b.label, b.rect.centerX(), b.rect.centerY() + dp(6f), 16f, Pal.DIM, bold = true)
            buttons += b
        }
    }

    private fun drawEnd(c: Canvas, w: Float, h: Float, t: Float, s: Scene.End) {
        val top = insetTop + h * 0.18f
        glowText(c, if (s.victory) tr("SIEG", "VICTORY") else tr("NIEDERLAGE", "DEFEAT"), w / 2, top, 42f, if (s.victory) Color.parseColor("#FFE6B0") else Color.parseColor("#FFB0B0"), if (s.victory) Pal.GOLD else Pal.DANGER, true, 0.15f)
        centered(c, s.title, w / 2, top + dp(40f), 18f, Pal.TEXT, serif = true)
        val pad = dp(32f)
        tp.textSize = 15f * d * Pal.textScale; tp.color = Pal.DIM; tp.typeface = Pal.SANS
        val layout = StaticLayout.Builder.obtain(s.text, 0, s.text.length, tp, (w - 2 * pad).toInt()).setLineSpacing(0f, 1.25f).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        c.save(); c.translate(pad, top + dp(70f)); layout.draw(c); c.restore()
        val bw = min(w - dp(64f), dp(300f))
        button(c, Btn("result", if (Profiles.active.points > 0) tr("Skillpunkt verteilen", "Spend Skill Point") else tr("Statistik ansehen", "View Statistics"), Profiles.active.points > 0), w / 2, h - insetBottom - dp(214f), bw)
        button(c, Btn("new", tr("Neues Spiel", "New Game"), Profiles.active.points == 0), w / 2, h - insetBottom - dp(150f), bw)
        button(c, Btn("look", tr("Dungeon ansehen", "View dungeon"), false), w / 2, h - insetBottom - dp(86f), bw)
    }

    private var downBtn: Btn? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downBtn = buttons.firstOrNull { it.rect.contains(e.x, e.y) }; pressed = downBtn?.id; if (downBtn != null) Sfx.ui(Sfx.S.PRESS) }
            MotionEvent.ACTION_CANCEL -> pressed = null
            MotionEvent.ACTION_UP -> {
                pressed = null
                val b = buttons.firstOrNull { it.rect.contains(e.x, e.y) }
                if (b != null && b.id == downBtn?.id) {
                    Sfx.ui(if (b.id == "next") Sfx.S.PAGE else if (b.primary) Sfx.S.SELECT else Sfx.S.CLICK)
                    buzz(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    click(b.id)
                } else if (b == null && scene is Scene.Story && time - pageStart > 0.6f) { Sfx.ui(Sfx.S.PAGE); click("next") }
            }
        }
        return true
    }

    private fun click(id: String) {
        val s = scene
        if (s is Scene.Story) {
            when (id) {
                // Tippen während der Erzähler schreibt: Seite sofort fertig zeigen
                "next" -> if (storyTyping) pageStart = time - 1000f
                    else if (page < s.pages.size - 1) { page++; pageStart = time } else listener.onStoryDone()
                "skip" -> listener.onStoryDone()
            }
            return
        }
        listener.onTitleButton(id)
    }
}
