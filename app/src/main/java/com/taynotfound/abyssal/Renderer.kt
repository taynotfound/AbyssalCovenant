package com.taynotfound.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.taynotfound.abyssal.core.Aspect
import com.taynotfound.abyssal.core.Balance
import com.taynotfound.abyssal.core.Body
import com.taynotfound.abyssal.core.BuildingType
import com.taynotfound.abyssal.core.Creature
import com.taynotfound.abyssal.core.CreatureState
import com.taynotfound.abyssal.core.Effect
import com.taynotfound.abyssal.core.EffectKind
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Hero
import com.taynotfound.abyssal.core.HeroType
import com.taynotfound.abyssal.core.Imp
import com.taynotfound.abyssal.core.MIN_ROOM_TILES
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Slot
import com.taynotfound.abyssal.core.Tile
import com.taynotfound.abyssal.core.TrapType
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Partikel nur für die Optik – die Simulation weiß nichts davon. */
class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var life: Float, val maxLife: Float, val size: Float, val color: Int, val gravity: Float = 0f, val glow: Boolean = false,
)

/**
 * Zeichnet die Welt. Alles Statische (Fels, Boden, Räume, Bauten) liegt in einem Zwischenbild,
 * das nur bei Änderungen am Raster neu gezeichnet wird. Darüber kommen Figuren, Effekte und Licht.
 */
class Renderer {
    companion object {
        const val TP = 64 // Pixel je Feld im Zwischenbild
        fun hash(i: Int, k: Int = 0): Int {
            var x = i * 374761393 + k * 668265263 + 1442695041
            x = (x xor (x ushr 13)) * 1274126177
            return x xor (x ushr 16)
        }
        fun rnd(i: Int, k: Int = 0): Float = (hash(i, k) and 0xffff) / 65535f
        fun lerpColor(a: Int, b: Int, t: Float): Int {
            val tt = t.coerceIn(0f, 1f)
            return Color.argb(
                (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * tt).toInt(),
                (Color.red(a) + (Color.red(b) - Color.red(a)) * tt).toInt(),
                (Color.green(a) + (Color.green(b) - Color.green(a)) * tt).toInt(),
                (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * tt).toInt(),
            )
        }
        fun withAlpha(c: Int, a: Int) = (c and 0x00ffffff) or (a.coerceIn(0, 255) shl 24)
    }

    private var cache: Bitmap? = null
    private var cacheVersion = -1
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Pal.SANS_BOLD }
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val src = Rect()
    private val dst = RectF()

    val particles = ArrayList<Particle>()
    private val seenEffects = IdentityHashMap<Effect, Boolean>()
    private var emberTimer = 0f

    // ---------- Licht ----------
    private var light: Bitmap? = null
    private var lightCanvas: Canvas? = null
    private val blob: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(32f, 32f, 32f, intArrayOf(Color.WHITE, Color.argb(160, 255, 255, 255), Color.TRANSPARENT), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        Canvas(b).drawCircle(32f, 32f, 32f, p)
    }
    private val eraser = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
    private val glowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    // =====================================================================
    // Statische Ebene
    // =====================================================================

    private fun open(g: Game, x: Int, y: Int): Boolean {
        if (!g.inside(x, y)) return false
        val t = g.tiles[g.idx(x, y)]
        return t == Tile.FLOOR || t == Tile.GATE || t == Tile.HEART
    }

    private fun rebuild(g: Game) {
        val b = cache ?: Bitmap.createBitmap(Game.W * TP, Game.H * TP, Bitmap.Config.ARGB_8888).also { cache = it }
        val c = Canvas(b)
        c.drawColor(Pal.BG0)
        c.scale(TP.toFloat(), TP.toFloat())
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            when (g.tiles[i]) {
                Tile.ROCK, Tile.HARD -> drawRock(c, g, x, y, i)
                else -> drawFloor(c, g, x, y, i)
            }
        }
        // Raumgrenzen und Ausstattung über dem Boden
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            if (g.room[i] >= 0) drawRoomProps(c, g, x, y, i, RoomType.entries[g.room[i]])
        }
        drawDais(c)
        drawGate(c)
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            if (g.trap[i] >= 0) drawTrap(c, x, y, TrapType.entries[g.trap[i]], g.trapUses[i] <= 0)
            if (g.building[i] >= 0) drawBuilding(c, x + 0.5f, y + 0.55f, BuildingType.entries[g.building[i]])
        }
        cacheVersion = g.mapVersion
    }

    private fun drawRock(c: Canvas, g: Game, x: Int, y: Int, i: Int) {
        val hard = g.tiles[i] == Tile.HARD
        val l = x.toFloat(); val t = y.toFloat()
        val faceSouth = open(g, x, y + 1)
        val topBottom = if (faceSouth) t + 0.62f else t + 1f
        val base = if (hard) Color.parseColor("#170D20") else lerpColor(Color.parseColor("#2C1A3D"), Color.parseColor("#382250"), rnd(i))
        fill.shader = null
        fill.color = base
        c.drawRect(l, t, l + 1f, t + 1f, fill)
        if (!hard) {
            // Facetten
            for (k in 0 until 3) {
                val cx = l + 0.15f + rnd(i, k * 3) * 0.7f
                val cy = t + 0.12f + rnd(i, k * 3 + 1) * (topBottom - t - 0.25f)
                val rr = 0.12f + rnd(i, k * 3 + 2) * 0.16f
                fill.color = if (k % 2 == 0) Color.parseColor("#402858") else Color.parseColor("#26163A")
                path.reset()
                path.moveTo(cx - rr, cy); path.lineTo(cx - rr * 0.3f, cy - rr * 0.8f); path.lineTo(cx + rr, cy - rr * 0.3f); path.lineTo(cx + rr * 0.5f, cy + rr * 0.7f); path.close()
                c.drawPath(path, fill)
            }
            stroke.color = Color.parseColor("#1E1029"); stroke.strokeWidth = 0.025f
            val sx = l + rnd(i, 11) * 0.8f + 0.1f
            c.drawLine(sx, t + 0.15f, sx + 0.12f, min(topBottom - 0.05f, t + 0.45f), stroke)
        }
        if (faceSouth) {
            fill.alpha = 255; fill.shader = LinearGradient(0f, topBottom, 0f, t + 1f, Color.parseColor("#22132F"), Color.parseColor("#120919"), Shader.TileMode.CLAMP)
            c.drawRect(l, topBottom, l + 1f, t + 1f, fill)
            fill.shader = null
            stroke.color = Color.parseColor("#2C1A3B"); stroke.strokeWidth = 0.03f
            for (k in 1..3) {
                val sx = l + k * 0.25f + (rnd(i, 20 + k) - 0.5f) * 0.1f
                c.drawLine(sx, topBottom + 0.05f, sx, t + 0.97f, stroke)
            }
            stroke.color = Color.parseColor("#5B3F7C"); stroke.strokeWidth = 0.045f
            c.drawLine(l, topBottom, l + 1f, topBottom, stroke)
        }
        // Kanten zu offenen Feldern: Lichtkante oben, dicke Umrisslinie
        stroke.color = Color.parseColor("#4E3570"); stroke.strokeWidth = 0.05f
        if (open(g, x, y - 1)) c.drawLine(l, t + 0.03f, l + 1f, t + 0.03f, stroke)
        if (open(g, x - 1, y)) c.drawLine(l + 0.03f, t, l + 0.03f, topBottom, stroke)
        if (open(g, x + 1, y)) c.drawLine(l + 0.97f, t, l + 0.97f, topBottom, stroke)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.07f
        if (open(g, x, y - 1)) c.drawLine(l, t, l + 1f, t, stroke)
        if (open(g, x - 1, y)) c.drawLine(l, t, l, t + 1f, stroke)
        if (open(g, x + 1, y)) c.drawLine(l + 1f, t, l + 1f, t + 1f, stroke)
        if (faceSouth) c.drawLine(l, t + 1f, l + 1f, t + 1f, stroke)
        // Kristalle und Erzadern
        if (!hard && isCrystal(g, x, y, i)) {
            val cx = l + 0.3f + rnd(i, 40) * 0.4f; val cy = topBottom - 0.18f
            for (k in 0 until 3) {
                val ox = (k - 1) * 0.12f; val hgt = 0.22f + rnd(i, 41 + k) * 0.18f
                path.reset(); path.moveTo(cx + ox - 0.06f, cy); path.lineTo(cx + ox, cy - hgt); path.lineTo(cx + ox + 0.06f, cy); path.close()
                fill.color = if (k == 1) Color.parseColor("#C89BFF") else Color.parseColor("#8A5BD8")
                c.drawPath(path, fill)
                stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.025f; c.drawPath(path, stroke)
            }
        } else if (!hard && hash(i, 50) % 29 == 0) {
            fill.color = Pal.GOLD
            for (k in 0 until 4) c.drawCircle(l + 0.2f + rnd(i, 51 + k) * 0.6f, t + 0.15f + rnd(i, 55 + k) * (topBottom - t - 0.3f), 0.035f, fill)
        }
    }

    fun isCrystal(g: Game, x: Int, y: Int, i: Int) =
        g.tiles[i] == Tile.ROCK && hash(i, 39) % 17 == 0 && open(g, x, y + 1)

    private fun drawFloor(c: Canvas, g: Game, x: Int, y: Int, i: Int) {
        val l = x.toFloat(); val t = y.toFloat()
        fill.shader = null
        fill.color = Color.parseColor("#251932")
        c.drawRect(l, t, l + 1f, t + 1f, fill)
        // Steinplatten: zwei Reihen mit versetzten Fugen
        val split = 0.35f + rnd(i, 1) * 0.3f
        val cols = listOf(Color.parseColor("#47355D"), Color.parseColor("#413052"), Color.parseColor("#4C3A64"), Color.parseColor("#3D2D4F"))
        fun slab(a: Float, b: Float, cc: Float, d: Float, k: Int) {
            rect.set(a + 0.025f, b + 0.025f, cc - 0.025f, d - 0.025f)
            fill.color = cols[(hash(i, k) and 3)]
            c.drawRoundRect(rect, 0.06f, 0.06f, fill)
            fill.color = Color.argb(28, 255, 255, 255)
            c.drawRect(rect.left + 0.03f, rect.top + 0.02f, rect.right - 0.03f, rect.top + 0.05f, fill)
        }
        slab(l, t, l + split, t + 0.5f, 2); slab(l + split, t, l + 1f, t + 0.5f, 3)
        val split2 = 0.3f + rnd(i, 4) * 0.4f
        slab(l, t + 0.5f, l + split2, t + 1f, 5); slab(l + split2, t + 0.5f, l + 1f, t + 1f, 6)
        if (hash(i, 7) % 5 == 0) {
            fill.color = Color.parseColor("#3E5A3A")
            c.drawCircle(l + rnd(i, 8) * 0.8f + 0.1f, t + rnd(i, 9) * 0.8f + 0.1f, 0.07f, fill)
            c.drawCircle(l + rnd(i, 10) * 0.8f + 0.1f, t + rnd(i, 12) * 0.8f + 0.1f, 0.05f, fill)
        }
        if (hash(i, 13) % 4 == 0) {
            fill.color = Color.parseColor("#2A1D38")
            c.drawCircle(l + rnd(i, 14) * 0.8f + 0.1f, t + rnd(i, 15) * 0.8f + 0.1f, 0.04f, fill)
        }
        // Schatten der Felswände
        if (!open(g, x, y - 1)) {
            fill.alpha = 255; fill.shader = LinearGradient(0f, t, 0f, t + 0.45f, Color.argb(170, 8, 2, 14), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(l, t, l + 1f, t + 0.45f, fill); fill.shader = null
        }
        if (!open(g, x - 1, y)) {
            fill.alpha = 255; fill.shader = LinearGradient(l, 0f, l + 0.25f, 0f, Color.argb(120, 8, 2, 14), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(l, t, l + 0.25f, t + 1f, fill); fill.shader = null
        }
        if (!open(g, x + 1, y)) {
            fill.alpha = 255; fill.shader = LinearGradient(l + 1f, 0f, l + 0.75f, 0f, Color.argb(120, 8, 2, 14), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(l + 0.75f, t, l + 1f, t + 1f, fill); fill.shader = null
        }
    }

    private fun drawRoomProps(c: Canvas, g: Game, x: Int, y: Int, i: Int, type: RoomType) {
        val l = x.toFloat(); val t = y.toFloat()
        val works = g.roomWorks(type)
        // Raumboden
        when (type) {
            RoomType.TEMPEL -> {
                fill.color = Color.parseColor("#5A1F2E"); c.drawRect(l, t, l + 1f, t + 1f, fill)
                stroke.color = Color.parseColor("#B08A3A"); stroke.strokeWidth = 0.03f
                c.drawLine(l + 0.5f, t + 0.2f, l + 0.8f, t + 0.5f, stroke); c.drawLine(l + 0.8f, t + 0.5f, l + 0.5f, t + 0.8f, stroke)
                c.drawLine(l + 0.5f, t + 0.8f, l + 0.2f, t + 0.5f, stroke); c.drawLine(l + 0.2f, t + 0.5f, l + 0.5f, t + 0.2f, stroke)
            }
            RoomType.ALTAR -> { fill.color = Color.parseColor("#26121A"); c.drawRect(l, t, l + 1f, t + 1f, fill) }
            RoomType.FARM -> { fill.color = Color.parseColor("#2D2418"); c.drawRect(l + 0.04f, t + 0.04f, l + 0.96f, t + 0.96f, fill) }
            RoomType.SCHATZ -> { fill.color = withAlpha(type.color, 40); c.drawRect(l, t, l + 1f, t + 1f, fill) }
            else -> { fill.color = withAlpha(type.color, 46); c.drawRect(l, t, l + 1f, t + 1f, fill) }
        }
        val cx = l + 0.5f; val cy = t + 0.5f
        when (type) {
            RoomType.FARM -> {
                for (k in 0 until 3) {
                    val mx = l + 0.2f + rnd(i, 60 + k) * 0.6f; val my = t + 0.3f + rnd(i, 64 + k) * 0.55f
                    mushroom(c, mx, my, 0.12f + rnd(i, 68 + k) * 0.08f, if (k == 0) Color.parseColor("#5FD3A0") else Color.parseColor("#7BD389"))
                }
            }
            RoomType.BRUT -> {
                rect.set(l + 0.15f, t + 0.45f, l + 0.85f, t + 0.85f)
                fill.color = Color.parseColor("#7A5A26"); c.drawOval(rect, fill)
                stroke.color = Color.parseColor("#A07A3A"); stroke.strokeWidth = 0.02f
                for (k in 0 until 6) { val a = rnd(i, 70 + k) * PI.toFloat(); c.drawLine(cx - cos(a) * 0.3f, t + 0.65f - sin(a) * 0.1f, cx + cos(a) * 0.3f, t + 0.65f + sin(a) * 0.1f, stroke) }
                egg(c, cx - 0.12f, t + 0.55f, 0.13f, i)
                if (hash(i, 75) % 2 == 0) egg(c, cx + 0.14f, t + 0.6f, 0.11f, i + 3)
            }
            RoomType.SCHATZ -> {
                val n = 2 + (hash(i, 80) and 1)
                for (k in 0 until n) {
                    val px = l + 0.25f + rnd(i, 81 + k) * 0.5f; val py = t + 0.35f + rnd(i, 85 + k) * 0.45f
                    for (s in 0 until 4) {
                        rect.set(px - 0.13f + s * 0.02f, py - s * 0.05f - 0.04f, px + 0.13f - s * 0.02f, py - s * 0.05f + 0.04f)
                        fill.color = if (s % 2 == 0) Pal.GOLD else Color.parseColor("#D9A23A")
                        c.drawOval(rect, fill)
                    }
                    stroke.color = Color.parseColor("#7A5210"); stroke.strokeWidth = 0.02f
                    rect.set(px - 0.13f, py - 0.08f, px + 0.13f, py + 0.04f); c.drawOval(rect, stroke)
                }
            }
            RoomType.WERKSTATT -> {
                when (hash(i, 90) % 3) {
                    0 -> Icons.draw(c, Icon.ANVIL, cx, cy + 0.05f, 0.7f)
                    1 -> {
                        rect.set(cx - 0.25f, cy - 0.15f, cx + 0.25f, cy + 0.25f); fill.color = Color.parseColor("#6A4A2A"); c.drawRect(rect, fill)
                        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.03f; c.drawRect(rect, stroke)
                        stroke.color = Color.parseColor("#3A2A1A"); c.drawLine(rect.left, rect.top, rect.right, rect.bottom, stroke); c.drawLine(rect.right, rect.top, rect.left, rect.bottom, stroke)
                    }
                    else -> {
                        stroke.color = Color.parseColor("#9A9AB0"); stroke.strokeWidth = 0.05f
                        c.drawCircle(cx, cy, 0.18f, stroke)
                        for (k in 0 until 6) { val a = k * PI.toFloat() / 3; c.drawLine(cx + cos(a) * 0.18f, cy + sin(a) * 0.18f, cx + cos(a) * 0.27f, cy + sin(a) * 0.27f, stroke) }
                    }
                }
            }
            RoomType.TEMPEL -> {
                if (hash(i, 95) % 2 == 0) for (p in candlesOf(i)) {
                    fill.color = Color.parseColor("#EDE0C8"); rect.set(l + p.first - 0.035f, t + p.second - 0.14f, l + p.first + 0.035f, t + p.second); c.drawRect(rect, fill)
                    stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.015f; c.drawRect(rect, stroke)
                }
            }
            RoomType.ALTAR -> {
                stroke.color = Color.parseColor("#9A3A1A"); stroke.strokeWidth = 0.035f
                val glyph = hash(i, 97) % 4
                when (glyph) {
                    0 -> { c.drawLine(cx - 0.2f, cy - 0.2f, cx + 0.2f, cy + 0.2f, stroke); c.drawLine(cx - 0.2f, cy + 0.2f, cx, cy, stroke) }
                    1 -> { c.drawCircle(cx, cy, 0.15f, stroke); c.drawLine(cx, cy - 0.25f, cx, cy + 0.25f, stroke) }
                    2 -> { path.reset(); path.moveTo(cx, cy - 0.22f); path.lineTo(cx + 0.2f, cy + 0.15f); path.lineTo(cx - 0.2f, cy + 0.15f); path.close(); c.drawPath(path, stroke) }
                    else -> { c.drawLine(cx - 0.22f, cy, cx + 0.22f, cy, stroke); c.drawLine(cx - 0.1f, cy - 0.18f, cx + 0.1f, cy + 0.18f, stroke) }
                }
            }
        }
        // Grenzen des Raums
        stroke.color = withAlpha(type.color, if (works) 230 else 120)
        stroke.strokeWidth = 0.06f
        stroke.pathEffect = if (works) null else android.graphics.DashPathEffect(floatArrayOf(0.12f, 0.08f), 0f)
        fun same(nx: Int, ny: Int) = g.inside(nx, ny) && g.room[g.idx(nx, ny)] == type.ordinal
        val inset = 0.05f
        if (!same(x, y - 1)) c.drawLine(l, t + inset, l + 1f, t + inset, stroke)
        if (!same(x, y + 1)) c.drawLine(l, t + 1f - inset, l + 1f, t + 1f - inset, stroke)
        if (!same(x - 1, y)) c.drawLine(l + inset, t, l + inset, t + 1f, stroke)
        if (!same(x + 1, y)) c.drawLine(l + 1f - inset, t, l + 1f - inset, t + 1f, stroke)
        stroke.pathEffect = null
    }

    fun candlesOf(i: Int): List<Pair<Float, Float>> =
        listOf(0.25f + rnd(i, 100) * 0.15f to 0.4f + rnd(i, 101) * 0.2f, 0.6f + rnd(i, 102) * 0.15f to 0.55f + rnd(i, 103) * 0.25f)

    private fun mushroom(c: Canvas, x: Float, y: Float, s: Float, color: Int) {
        fill.color = Color.parseColor("#E6D9BE"); rect.set(x - s * 0.28f, y - s * 0.6f, x + s * 0.28f, y + s * 0.4f); c.drawRoundRect(rect, s * 0.1f, s * 0.1f, fill)
        path.reset(); path.moveTo(x - s, y - s * 0.45f); path.cubicTo(x - s, y - s * 1.6f, x + s, y - s * 1.6f, x + s, y - s * 0.45f); path.close()
        fill.color = color; c.drawPath(path, fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.022f; c.drawPath(path, stroke)
        fill.color = Color.parseColor("#F0FFF0"); c.drawCircle(x - s * 0.35f, y - s * 0.95f, s * 0.14f, fill); c.drawCircle(x + s * 0.3f, y - s * 0.8f, s * 0.11f, fill)
    }

    private fun egg(c: Canvas, x: Float, y: Float, s: Float, i: Int) {
        rect.set(x - s * 0.75f, y - s, x + s * 0.75f, y + s * 0.8f)
        fill.color = Color.parseColor("#D9E8B4"); c.drawOval(rect, fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.02f; c.drawOval(rect, stroke)
        fill.color = Color.parseColor("#6FA83A"); c.drawCircle(x - s * 0.2f, y - s * 0.3f, s * 0.15f, fill); c.drawCircle(x + s * 0.25f, y + s * 0.2f, s * 0.18f, fill)
    }

    private fun drawDais(c: Canvas) {
        val x = Game.HEART_X + 0.5f; val y = Game.HEART_Y + 0.5f
        fill.alpha = 255; fill.shader = RadialGradient(x, y, 1.6f, Color.parseColor("#3A2350"), Color.parseColor("#1D1028"), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, 1.45f, fill); fill.shader = null
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.08f; c.drawCircle(x, y, 1.45f, stroke)
        stroke.color = Color.parseColor("#7A4A2A"); stroke.strokeWidth = 0.04f; c.drawCircle(x, y, 1.2f, stroke)
        for (k in 0 until 12) {
            val a = k * PI.toFloat() / 6
            stroke.color = Color.parseColor("#B0602A")
            c.drawLine(x + cos(a) * 1.22f, y + sin(a) * 1.22f, x + cos(a) * 1.38f, y + sin(a) * 1.38f, stroke)
        }
    }

    private fun drawGate(c: Canvas) {
        val x = Game.GATE_X.toFloat(); val y = 0f
        fill.alpha = 255; fill.shader = LinearGradient(0f, y, 0f, y + 1f, Color.parseColor("#FFF6D0"), Color.parseColor("#806A50"), Shader.TileMode.CLAMP)
        c.drawRect(x + 0.18f, y, x + 0.82f, y + 1f, fill); fill.shader = null
        fill.color = Color.parseColor("#5A4A60")
        c.drawRect(x - 0.05f, y, x + 0.18f, y + 1f, fill); c.drawRect(x + 0.82f, y, x + 1.05f, y + 1f, fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.06f
        c.drawRect(x - 0.05f, y, x + 0.18f, y + 1f, stroke); c.drawRect(x + 0.82f, y, x + 1.05f, y + 1f, stroke)
        stroke.color = Pal.GOLD; stroke.strokeWidth = 0.04f
        c.drawLine(x + 0.5f, y + 0.15f, x + 0.5f, y + 0.55f, stroke); c.drawLine(x + 0.3f, y + 0.3f, x + 0.7f, y + 0.3f, stroke)
    }

    private fun drawTrap(c: Canvas, x: Int, y: Int, t: TrapType, broken: Boolean) {
        val l = x.toFloat(); val tt = y.toFloat(); val cx = l + 0.5f; val cy = tt + 0.5f
        when (t) {
            TrapType.SPIESS -> {
                rect.set(l + 0.12f, tt + 0.12f, l + 0.88f, tt + 0.88f); fill.color = Color.parseColor("#120818"); c.drawRoundRect(rect, 0.08f, 0.08f, fill)
                stroke.color = Color.parseColor("#3A2A48"); stroke.strokeWidth = 0.04f; c.drawRoundRect(rect, 0.08f, 0.08f, stroke)
                fill.color = if (broken) Color.parseColor("#5A5060") else Color.parseColor("#D0D0E0")
                for (k in 0 until 3) for (m in 0 until 3) {
                    val sx = l + 0.25f + k * 0.25f; val sy = tt + 0.32f + m * 0.24f
                    path.reset(); path.moveTo(sx - 0.05f, sy + 0.06f); path.lineTo(sx, sy - (if (broken) 0.02f else 0.1f)); path.lineTo(sx + 0.05f, sy + 0.06f); path.close(); c.drawPath(path, fill)
                }
            }
            TrapType.FUNKEN -> {
                fill.color = Color.parseColor("#2A1A20"); c.drawCircle(cx, cy, 0.38f, fill)
                stroke.color = if (broken) Color.parseColor("#5A5060") else Color.parseColor("#FFB040"); stroke.strokeWidth = 0.04f
                c.drawCircle(cx, cy, 0.38f, stroke)
                path.reset(); path.moveTo(cx - 0.2f, cy - 0.15f); path.lineTo(cx + 0.05f, cy - 0.05f); path.lineTo(cx - 0.05f, cy + 0.05f); path.lineTo(cx + 0.2f, cy + 0.17f); c.drawPath(path, stroke)
            }
            TrapType.NEBEL -> {
                fill.color = Color.parseColor("#22202A"); c.drawCircle(cx, cy, 0.38f, fill)
                stroke.color = if (broken) Color.parseColor("#4A4458") else Color.parseColor("#A8B0C8"); stroke.strokeWidth = 0.04f
                c.drawCircle(cx, cy, 0.38f, stroke)
                rect.set(cx - 0.22f, cy - 0.22f, cx + 0.22f, cy + 0.22f); c.drawArc(rect, 0f, 270f, false, stroke)
                rect.set(cx - 0.11f, cy - 0.11f, cx + 0.11f, cy + 0.11f); c.drawArc(rect, 90f, 270f, false, stroke)
            }
        }
        if (broken) {
            stroke.color = Pal.DANGER; stroke.strokeWidth = 0.04f
            c.drawLine(l + 0.2f, tt + 0.2f, l + 0.8f, tt + 0.8f, stroke)
        }
    }

    fun drawBuilding(c: Canvas, cx: Float, cy: Float, b: BuildingType) {
        fill.color = Color.argb(90, 0, 0, 0); rect.set(cx - 0.4f, cy + 0.15f, cx + 0.4f, cy + 0.38f); c.drawOval(rect, fill)
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.045f
        when (b) {
            BuildingType.SCHENKE -> {
                rect.set(cx - 0.3f, cy - 0.32f, cx + 0.3f, cy + 0.28f)
                fill.alpha = 255; fill.shader = LinearGradient(rect.left, 0f, rect.right, 0f, intArrayOf(Color.parseColor("#6A3E1E"), Color.parseColor("#A0683A"), Color.parseColor("#6A3E1E")), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(rect, 0.12f, 0.12f, fill); fill.shader = null
                c.drawRoundRect(rect, 0.12f, 0.12f, stroke)
                stroke.color = Color.parseColor("#3A3A48"); stroke.strokeWidth = 0.04f
                c.drawLine(rect.left + 0.02f, cy - 0.15f, rect.right - 0.02f, cy - 0.15f, stroke); c.drawLine(rect.left + 0.02f, cy + 0.12f, rect.right - 0.02f, cy + 0.12f, stroke)
                mushroom(c, cx, cy - 0.33f, 0.14f, Pal.FUNGUS)
            }
            BuildingType.GESANG -> {
                for ((k, h) in listOf(0.45f, 0.62f, 0.52f).withIndex()) {
                    rect.set(cx - 0.3f + k * 0.2f, cy + 0.25f - h, cx - 0.12f + k * 0.2f, cy + 0.25f)
                    fill.alpha = 255; fill.shader = LinearGradient(rect.left, 0f, rect.right, 0f, Color.parseColor("#FFE7A0"), Color.parseColor("#B8862A"), Shader.TileMode.CLAMP)
                    c.drawRoundRect(rect, 0.06f, 0.06f, fill); fill.shader = null
                    c.drawRoundRect(rect, 0.06f, 0.06f, stroke)
                    fill.color = Color.parseColor("#3A2410"); c.drawCircle(rect.centerX(), rect.top + 0.1f, 0.035f, fill)
                }
            }
            BuildingType.MAHNMAL -> {
                path.reset(); path.moveTo(cx - 0.22f, cy + 0.27f); path.lineTo(cx - 0.12f, cy - 0.45f); path.lineTo(cx, cy - 0.58f); path.lineTo(cx + 0.12f, cy - 0.45f); path.lineTo(cx + 0.22f, cy + 0.27f); path.close()
                fill.alpha = 255; fill.shader = LinearGradient(cx - 0.2f, 0f, cx + 0.2f, 0f, Color.parseColor("#5A4870"), Color.parseColor("#2A1E38"), Shader.TileMode.CLAMP)
                c.drawPath(path, fill); fill.shader = null; c.drawPath(path, stroke)
                rect.set(cx - 0.1f, cy - 0.25f, cx + 0.1f, cy - 0.13f); fill.color = Color.parseColor("#E0D0FF"); c.drawOval(rect, fill)
                fill.color = Pal.VIOLET; c.drawCircle(cx, cy - 0.19f, 0.045f, fill)
            }
            BuildingType.WACHTURM -> {
                path.reset(); path.moveTo(cx - 0.24f, cy + 0.27f); path.lineTo(cx - 0.17f, cy - 0.3f); path.lineTo(cx - 0.26f, cy - 0.3f); path.lineTo(cx - 0.26f, cy - 0.5f)
                path.lineTo(cx + 0.26f, cy - 0.5f); path.lineTo(cx + 0.26f, cy - 0.3f); path.lineTo(cx + 0.17f, cy - 0.3f); path.lineTo(cx + 0.24f, cy + 0.27f); path.close()
                fill.alpha = 255; fill.shader = LinearGradient(cx - 0.25f, 0f, cx + 0.25f, 0f, Color.parseColor("#3E3050"), Color.parseColor("#1A1024"), Shader.TileMode.CLAMP)
                c.drawPath(path, fill); fill.shader = null; c.drawPath(path, stroke)
                fill.color = Color.parseColor("#120818"); rect.set(cx - 0.05f, cy - 0.15f, cx + 0.05f, cy + 0.05f); c.drawRect(rect, fill)
                path.reset(); path.moveTo(cx, cy - 0.78f); path.lineTo(cx + 0.09f, cy - 0.55f); path.lineTo(cx, cy - 0.48f); path.lineTo(cx - 0.09f, cy - 0.55f); path.close()
                fill.color = Color.parseColor("#C89BFF"); c.drawPath(path, fill)
            }
        }
    }

    // =====================================================================
    // Pro Bild
    // =====================================================================

    class Cursor(val x: Int, val y: Int, val ok: Boolean, val radius: Float = 0f)

    fun draw(
        c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, w: Int, h: Int, time: Float, dt: Float,
        heldX: Float, heldY: Float, cursor: Cursor?, showDanger: Boolean,
    ) {
        if (cacheVersion != g.mapVersion || cache == null) rebuild(g)
        c.drawColor(Pal.BG0)
        c.save()
        c.translate(-camX, -camY)
        c.scale(tile, tile)

        // statische Ebene, nur der sichtbare Ausschnitt
        val vx0 = max(0f, camX / tile); val vy0 = max(0f, camY / tile)
        val vx1 = min(Game.W.toFloat(), (camX + w) / tile); val vy1 = min(Game.H.toFloat(), (camY + h) / tile)
        if (vx1 > vx0 && vy1 > vy0) {
            src.set((vx0 * TP).toInt(), (vy0 * TP).toInt(), (vx1 * TP).toInt().coerceAtMost(Game.W * TP), (vy1 * TP).toInt().coerceAtMost(Game.H * TP))
            dst.set(src.left / TP.toFloat(), src.top / TP.toFloat(), src.right / TP.toFloat(), src.bottom / TP.toFloat())
            c.drawBitmap(cache!!, src, dst, bmpPaint)
        }

        drawDigMarks(c, g, time)
        if (showDanger) drawDanger(c, g)
        drawAnimatedProps(c, g, time)
        drawHeart(c, g, time)
        cursor?.let { drawCursor(c, it, time) }

        // Figuren nach y sortiert
        val drawables = ArrayList<Pair<Float, () -> Unit>>()
        for (imp in g.imps) if (!imp.held) drawables += imp.y to { drawImp(c, imp, time, 1f) }
        for (cr in g.creatures) if (!cr.held && cr.state != CreatureState.EXPEDITION && !(cr.state == CreatureState.VERWUNDET && cr.injuredUntilMs > 0))
            drawables += cr.y to { drawCreature(c, cr, cr.x, cr.y, 1f, time) }
        for (hero in g.heroes) drawables += hero.y to { drawHero(c, hero, time) }
        drawables.sortBy { it.first }
        drawables.forEach { it.second() }

        drawEffects(c, g, time)
        updateParticles(g, dt, time)
        drawParticles(c)

        // Gehaltenes schwebt über allem
        g.heldCreature?.let { cr ->
            shadow(c, heldX, heldY + 0.35f, 0.4f, 70)
            drawCreature(c, cr, heldX, heldY - 0.35f + sin(time * 6f) * 0.05f, 1.15f, time)
        }
        g.heldImp?.let { imp ->
            shadow(c, heldX, heldY + 0.3f, 0.3f, 70)
            val ox = imp.x; val oy = imp.y
            imp.x = heldX; imp.y = heldY - 0.3f + sin(time * 6f) * 0.05f
            drawImp(c, imp, time, 1.15f)
            imp.x = ox; imp.y = oy
        }
        c.restore()

        drawLighting(c, g, tile, camX, camY, w, h, time)
    }

    private fun drawDigMarks(c: Canvas, g: Game, time: Float) {
        val pulse = 0.5f + 0.5f * sin(time * 4f)
        for (i in g.digMark.indices) {
            if (!g.digMark[i]) continue
            val l = (i % Game.W).toFloat(); val t = (i / Game.W).toFloat()
            fill.color = Color.argb((50 + 50 * pulse).toInt(), 255, 190, 70)
            c.drawRect(l + 0.04f, t + 0.04f, l + 0.96f, t + 0.96f, fill)
            stroke.color = Color.argb(230, 255, 208, 90); stroke.strokeWidth = 0.05f
            stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(0.15f, 0.1f), time * 0.6f)
            rect.set(l + 0.08f, t + 0.08f, l + 0.92f, t + 0.92f); c.drawRect(rect, stroke)
            stroke.pathEffect = null
            Icons.draw(c, Icon.PICK, l + 0.5f, t + 0.5f, 0.42f, alpha = 200)
        }
    }

    private fun drawDanger(c: Canvas, g: Game) {
        val maxD = g.lichtwacht.maxDanger()
        for (i in g.lichtwacht.danger.indices) {
            val d = g.lichtwacht.danger[i]
            if (d < 0.2f || !g.walkable(i)) continue
            val l = (i % Game.W).toFloat(); val t = (i / Game.W).toFloat()
            fill.color = Color.argb((40 + 140 * (d / maxD)).toInt().coerceAtMost(180), 255, 60, 60)
            c.drawRect(l, t, l + 1f, t + 1f, fill)
        }
    }

    private fun drawAnimatedProps(c: Canvas, g: Game, time: Float) {
        for (i in g.room.indices) {
            val r = g.room[i]
            if (r == RoomType.TEMPEL.ordinal && Renderer.hash(i, 95) % 2 == 0) {
                val l = (i % Game.W).toFloat(); val t = (i / Game.W).toFloat()
                for ((k, p) in candlesOf(i).withIndex()) {
                    val flick = 0.8f + 0.2f * sin(time * 11f + i + k * 2f)
                    flame(c, l + p.first, t + p.second - 0.15f, 0.07f * flick)
                }
            }
        }
        // Funkelnde Kristalle
        for (i in g.tiles.indices) {
            val x = i % Game.W; val y = i / Game.W
            if (!isCrystal(g, x, y, i)) continue
            val tw = sin(time * 2.2f + i)
            if (tw > 0.7f) {
                val cx = x + 0.3f + rnd(i, 40) * 0.4f; val cy = y + 0.62f - 0.3f
                Icons.star(c, cx, cy, 0.09f * (tw - 0.7f) / 0.3f + 0.02f, 0.02f, Color.parseColor("#F0E0FF"))
            }
        }
    }

    private fun flame(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset(); path.moveTo(x, y - s * 2f); path.cubicTo(x + s, y - s * 0.5f, x + s, y + s * 0.6f, x, y + s * 0.6f); path.cubicTo(x - s, y + s * 0.6f, x - s, y - s * 0.5f, x, y - s * 2f); path.close()
        fill.color = Color.parseColor("#FFB040"); c.drawPath(path, fill)
        fill.color = Color.parseColor("#FFF4C0"); c.drawCircle(x, y + s * 0.1f, s * 0.4f, fill)
    }

    private fun drawHeart(c: Canvas, g: Game, time: Float) {
        val x = Game.HEART_X + 0.5f
        val y = Game.HEART_Y + 0.35f + sin(time * 1.6f) * 0.08f
        val frac = (g.heartHp / Balance.HEART_HP).coerceIn(0f, 1f)
        // Runenkreis
        stroke.color = withAlpha(Pal.EMBER, 150); stroke.strokeWidth = 0.05f
        for (k in 0 until 8) {
            val a = time * 0.5f + k * PI.toFloat() / 4
            c.drawCircle(Game.HEART_X + 0.5f + cos(a) * 1.05f, Game.HEART_Y + 0.5f + sin(a) * 1.05f, 0.05f, stroke)
        }
        shadow(c, Game.HEART_X + 0.5f, Game.HEART_Y + 1.05f, 0.55f, 120)
        path.reset(); path.moveTo(x, y - 0.95f); path.lineTo(x + 0.6f, y - 0.05f); path.lineTo(x, y + 0.75f); path.lineTo(x - 0.6f, y - 0.05f); path.close()
        fill.alpha = 255; fill.shader = LinearGradient(x - 0.6f, y - 0.9f, x + 0.6f, y + 0.7f, Color.parseColor("#FFD86A"), lerpColor(Color.parseColor("#7A2A10"), Pal.EMBER, frac), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.09f; c.drawPath(path, stroke)
        fill.color = Color.argb(160, 255, 250, 220)
        path.reset(); path.moveTo(x - 0.05f, y - 0.75f); path.lineTo(x - 0.4f, y - 0.08f); path.lineTo(x - 0.1f, y - 0.1f); path.close(); c.drawPath(path, fill)
        if (frac < 1f) {
            stroke.color = Color.parseColor("#2A0A05"); stroke.strokeWidth = 0.04f
            if (frac < 0.7f) c.drawLine(x + 0.1f, y - 0.5f, x + 0.25f, y + 0.1f, stroke)
            if (frac < 0.4f) c.drawLine(x - 0.2f, y + 0.1f, x + 0.05f, y + 0.45f, stroke)
            bar(c, Game.HEART_X + 0.5f, Game.HEART_Y - 0.95f, 1.6f, frac, Pal.EMBER)
        }
    }

    private fun drawCursor(c: Canvas, cur: Cursor, time: Float) {
        val col = if (cur.ok) Pal.GOOD else Pal.DANGER
        if (cur.radius > 0f) {
            fill.color = withAlpha(col, 50); c.drawCircle(cur.x + 0.5f, cur.y + 0.5f, cur.radius, fill)
            stroke.color = withAlpha(col, 200); stroke.strokeWidth = 0.05f; c.drawCircle(cur.x + 0.5f, cur.y + 0.5f, cur.radius, stroke)
        } else {
            stroke.color = withAlpha(col, (180 + 60 * sin(time * 8f)).toInt()); stroke.strokeWidth = 0.07f
            rect.set(cur.x + 0.04f, cur.y + 0.04f, cur.x + 0.96f, cur.y + 0.96f); c.drawRoundRect(rect, 0.1f, 0.1f, stroke)
        }
    }

    fun shadow(c: Canvas, x: Float, y: Float, r: Float, a: Int = 90) {
        fill.shader = null; fill.color = Color.argb(a, 0, 0, 0)
        rect.set(x - r, y - r * 0.38f, x + r, y + r * 0.38f); c.drawOval(rect, fill)
    }

    fun bar(c: Canvas, cx: Float, y: Float, w: Float, frac: Float, color: Int) {
        fill.shader = null
        fill.color = Color.argb(200, 10, 4, 16)
        rect.set(cx - w / 2 - 0.03f, y - 0.03f, cx + w / 2 + 0.03f, y + 0.1f); c.drawRoundRect(rect, 0.05f, 0.05f, fill)
        fill.color = color
        rect.set(cx - w / 2, y, cx - w / 2 + w * frac.coerceIn(0f, 1f), y + 0.07f); c.drawRoundRect(rect, 0.035f, 0.035f, fill)
    }

    // ---------- Figuren ----------

    fun drawImp(c: Canvas, imp: Imp, time: Float, scale: Float) {
        val working = imp.task >= 0 && imp.path.isEmpty() && !imp.held
        val walking = imp.path.isNotEmpty()
        val bob = if (walking) abs(sin(time * 14f + imp.x * 3f)) * 0.05f else 0f
        val x = imp.x; val y = imp.y - bob
        val s = 0.21f * scale
        shadow(c, imp.x, imp.y + s * 0.9f, s * 0.9f)
        c.save(); c.translate(x, y); c.scale(imp.facing, 1f)
        // Ohren
        fill.color = Color.parseColor("#A9672F")
        path.reset(); path.moveTo(-s * 0.6f, -s * 0.3f); path.lineTo(-s * 1.55f, -s * 0.8f); path.lineTo(-s * 0.75f, s * 0.15f); path.close()
        path.moveTo(s * 0.6f, -s * 0.3f); path.lineTo(s * 1.55f, -s * 0.8f); path.lineTo(s * 0.75f, s * 0.15f); path.close()
        c.drawPath(path, fill); stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.03f; c.drawPath(path, stroke)
        // Körper
        fill.alpha = 255; fill.shader = RadialGradient(-s * 0.3f, -s * 0.4f, s * 1.4f, Color.parseColor("#E3A66A"), Color.parseColor("#9A5A2A"), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, s, fill); fill.shader = null
        stroke.strokeWidth = 0.045f; c.drawCircle(0f, 0f, s, stroke)
        // Gesicht
        fill.color = Color.parseColor("#FFE070")
        c.drawCircle(s * 0.15f, -s * 0.15f, s * 0.2f, fill); c.drawCircle(s * 0.6f, -s * 0.15f, s * 0.17f, fill)
        fill.color = Pal.OUTLINE
        c.drawCircle(s * 0.2f, -s * 0.13f, s * 0.08f, fill); c.drawCircle(s * 0.63f, -s * 0.13f, s * 0.07f, fill)
        stroke.strokeWidth = 0.02f; c.drawLine(s * 0.2f, s * 0.35f, s * 0.6f, s * 0.3f, stroke)
        // Spitzhacke
        val swing = if (working) sin(time * 16f) * 50f else 20f
        c.save(); c.translate(s * 0.7f, s * 0.2f); c.rotate(-60f + swing)
        stroke.color = Color.parseColor("#8A5A2A"); stroke.strokeWidth = 0.04f; c.drawLine(0f, 0f, 0f, -s * 1.6f, stroke)
        stroke.color = Color.parseColor("#D8D8E8"); stroke.strokeWidth = 0.045f
        path.reset(); path.moveTo(-s * 0.7f, -s * 1.4f); path.quadTo(0f, -s * 1.85f, s * 0.7f, -s * 1.4f); c.drawPath(path, stroke)
        c.restore()
        c.restore()
        if (imp.boost > 0f) {
            stroke.color = withAlpha(Pal.GOLD, 160); stroke.strokeWidth = 0.03f
            c.drawCircle(x, y, s * 1.5f + 0.03f * sin(time * 12f), stroke)
        }
    }

    fun drawCreature(c: Canvas, cr: Creature, x: Float, y: Float, scale: Float, time: Float) {
        if (cr.state == CreatureState.VERWUNDET) {
            fill.color = Color.argb(140, 120, 120, 130); rect.set(x - 0.3f, y - 0.12f, x + 0.3f, y + 0.15f); c.drawOval(rect, fill)
            text.textSize = 0.22f; text.color = Color.argb(200, 230, 230, 255); c.drawText("z", x + 0.2f, y - 0.25f - (time % 1f) * 0.2f, text)
            return
        }
        val s = scale * when (cr.body) { Body.ROTZAHN -> 0.34f; Body.MOOSSPAEHER -> 0.28f; Body.SCHLACKENHAND -> 0.31f }
        val lunge = if (cr.attackAnim > 0f) cr.attackAnim / 0.25f * 0.15f else 0f
        val moving = cr.path.isNotEmpty()
        val bob = if (moving) abs(sin(time * 10f + cr.id)) * 0.05f else sin(time * 2f + cr.id) * 0.015f
        shadow(c, x, y + s * 0.85f, s * 0.95f)
        if (cr.frenzy > 0f) {
            fill.alpha = 255; fill.shader = RadialGradient(x, y, s * 1.8f, Color.argb(110, 255, 60, 30), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, s * 1.8f, fill); fill.shader = null
        }
        if (Aspect.GLUTPANZER in cr.aspects) {
            fill.alpha = 255; fill.shader = RadialGradient(x, y, s * 1.5f, Color.argb(120, 255, 122, 47), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, s * 1.5f, fill); fill.shader = null
        }
        c.save(); c.translate(x + lunge * cr.facing, y - bob); c.scale(cr.facing, 1f)
        // Flügel hinter dem Körper
        if (Aspect.ASCHENSCHWINGEN in cr.aspects) {
            val flap = sin(time * 9f + cr.id) * 0.15f
            fill.color = Color.parseColor("#4A2828")
            for (side in listOf(-1f, 1f)) {
                path.reset(); path.moveTo(side * s * 0.4f, -s * 0.2f)
                path.lineTo(side * s * 1.7f, -s * (1.1f + flap)); path.lineTo(side * s * 1.4f, -s * 0.2f)
                path.lineTo(side * s * 1.6f, s * 0.2f); path.lineTo(side * s * 1.1f, 0f); path.lineTo(side * s * 0.9f, s * 0.4f); path.close()
                c.drawPath(path, fill); stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.03f; c.drawPath(path, stroke)
            }
        }
        // Körper
        val bodyCol = cr.body.color
        val light = lerpColor(bodyCol, Color.WHITE, 0.35f); val dark = lerpColor(bodyCol, Color.BLACK, 0.35f)
        fill.alpha = 255; fill.shader = RadialGradient(-s * 0.3f, -s * 0.45f, s * 1.5f, light, dark, Shader.TileMode.CLAMP)
        when (cr.body) {
            Body.ROTZAHN -> { rect.set(-s * 1.05f, -s * 0.9f, s * 1.05f, s * 0.95f); c.drawOval(rect, fill) }
            Body.MOOSSPAEHER -> c.drawCircle(0f, 0f, s, fill)
            Body.SCHLACKENHAND -> { rect.set(-s * 0.95f, -s, s * 0.95f, s); c.drawRoundRect(rect, s * 0.7f, s * 0.7f, fill) }
        }
        fill.shader = null
        stroke.color = Pal.OUTLINE; stroke.strokeWidth = 0.06f * scale
        when (cr.body) {
            Body.ROTZAHN -> c.drawOval(rect, stroke)
            Body.MOOSSPAEHER -> c.drawCircle(0f, 0f, s, stroke)
            Body.SCHLACKENHAND -> c.drawRoundRect(rect, s * 0.7f, s * 0.7f, stroke)
        }
        // Körpermerkmale
        when (cr.body) {
            Body.ROTZAHN -> {
                fill.color = Color.parseColor("#F4EAD0")
                path.reset(); path.moveTo(s * 0.2f, s * 0.35f); path.lineTo(s * 0.32f, s * 0.05f); path.lineTo(s * 0.44f, s * 0.35f); path.close(); c.drawPath(path, fill)
                stroke.strokeWidth = 0.02f; c.drawPath(path, stroke)
            }
            Body.MOOSSPAEHER -> {
                fill.color = Color.parseColor("#2E6A48")
                path.reset(); path.moveTo(-s * 1.05f, -s * 0.05f); path.quadTo(-s * 0.2f, -s * 1.7f, s * 1.05f, -s * 0.05f); path.quadTo(0f, -s * 0.55f, -s * 1.05f, -s * 0.05f); path.close()
                c.drawPath(path, fill); stroke.strokeWidth = 0.03f; c.drawPath(path, stroke)
            }
            Body.SCHLACKENHAND -> {
                fill.color = Color.parseColor("#7A7A80")
                c.drawCircle(s * 0.95f, s * 0.35f, s * 0.42f, fill); stroke.strokeWidth = 0.03f; c.drawCircle(s * 0.95f, s * 0.35f, s * 0.42f, stroke)
                fill.color = Color.parseColor("#FF9040"); c.drawCircle(s * 0.95f, s * 0.35f, s * 0.12f, fill)
            }
        }
        // Augen
        val eye = if (cr.trait?.good == false) Color.parseColor("#9AD0FF") else if (cr.trait != null) Color.parseColor("#FF60D0") else Color.parseColor("#FFE040")
        fill.color = eye
        c.drawCircle(s * 0.12f, -s * 0.2f, s * 0.16f, fill); c.drawCircle(s * 0.55f, -s * 0.2f, s * 0.14f, fill)
        fill.color = Pal.OUTLINE; c.drawCircle(s * 0.17f, -s * 0.18f, s * 0.06f, fill); c.drawCircle(s * 0.59f, -s * 0.18f, s * 0.055f, fill)
        // Aspekte
        for (a in cr.aspects) when (a) {
            Aspect.HORNSCHAEDEL -> {
                fill.color = Color.parseColor("#EEDFC0")
                for (side in listOf(-1f, 1f)) {
                    path.reset(); path.moveTo(side * s * 0.25f, -s * 0.75f); path.quadTo(side * s * 0.9f, -s * 1.1f, side * s * 0.75f, -s * 1.55f)
                    path.quadTo(side * s * 0.55f, -s * 1.0f, side * s * 0.6f, -s * 0.6f); path.close()
                    c.drawPath(path, fill); stroke.strokeWidth = 0.025f; c.drawPath(path, stroke)
                }
                // Stirnplatte
                fill.color = Color.parseColor("#6A5A70"); rect.set(-s * 0.35f, -s * 0.75f, s * 0.75f, -s * 0.45f); c.drawRoundRect(rect, s * 0.1f, s * 0.1f, fill)
            }
            Aspect.FLAMMENMAUL -> {
                fill.alpha = 255; fill.shader = RadialGradient(s * 0.45f, s * 0.35f, s * 0.4f, Color.parseColor("#FFF0A0"), Pal.EMBER, Shader.TileMode.CLAMP)
                rect.set(s * 0.1f, s * 0.15f, s * 0.8f, s * 0.55f); c.drawOval(rect, fill); fill.shader = null
                stroke.strokeWidth = 0.025f; c.drawOval(rect, stroke)
            }
            Aspect.KLAUEN -> {
                stroke.color = Color.parseColor("#F4F0FF"); stroke.strokeWidth = 0.03f
                for (k in 0 until 3) c.drawLine(s * (0.8f + k * 0.08f), s * 0.35f, s * (1.15f + k * 0.08f), s * (0.65f + k * 0.05f), stroke)
            }
            Aspect.KETTENFAEUSTE -> {
                stroke.color = Color.parseColor("#8A8AA0"); stroke.strokeWidth = 0.025f
                val sw = sin(time * 4f + cr.id) * s * 0.2f
                for (k in 0 until 3) c.drawCircle(s * (1.0f + k * 0.18f), s * 0.3f + sw * k / 3f, s * 0.07f, stroke)
                fill.color = Color.parseColor("#6A4A9A"); c.drawCircle(s * 1.6f, s * 0.35f + sw, s * 0.2f, fill)
                stroke.color = Pal.OUTLINE; c.drawCircle(s * 1.6f, s * 0.35f + sw, s * 0.2f, stroke)
            }
            Aspect.GLUTPANZER -> {
                stroke.color = Pal.EMBER; stroke.strokeWidth = 0.03f
                path.reset(); path.moveTo(-s * 0.8f, -s * 0.1f); path.lineTo(-s * 0.5f, s * 0.2f); path.lineTo(-s * 0.6f, s * 0.6f); c.drawPath(path, stroke)
                path.reset(); path.moveTo(-s * 0.2f, s * 0.55f); path.lineTo(0f, s * 0.75f); c.drawPath(path, stroke)
            }
            Aspect.ASCHENSCHWINGEN -> {}
        }
        c.restore()
        if (cr.state == CreatureState.FUSION) {
            stroke.color = withAlpha(Pal.EMBER, 200); stroke.strokeWidth = 0.035f
            for (k in 0 until 6) {
                val a = time * 2.5f + k * PI.toFloat() / 3
                c.drawCircle(x + cos(a) * s * 1.6f, y + sin(a) * s * 1.0f, 0.04f, stroke)
            }
        }
        if (cr.hp < cr.maxHp && scale <= 1f) bar(c, x, y - s - 0.22f, 0.6f, cr.hp / cr.maxHp, Pal.GOOD)
    }

    fun drawHero(c: Canvas, h: Hero, time: Float) {
        val big = h.type == HeroType.PALADIN
        val s = if (big) 0.38f else 0.29f
        val moving = h.blind <= 0f && h.stun <= 0f
        val bob = if (moving) abs(sin(time * 9f + h.x * 2f)) * 0.04f else 0f
        val lunge = if (h.attackAnim > 0f) h.attackAnim / 0.25f * 0.12f else 0f
        val x = h.x + lunge * h.facing; val y = h.y - bob
        shadow(c, h.x, h.y + s * 0.85f, s * 0.95f)
        if (big) {
            fill.alpha = 255; fill.shader = RadialGradient(h.x, h.y, s * 2f, Color.argb(90, 255, 230, 150), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(h.x, h.y, s * 2f, fill); fill.shader = null
        }
        c.save(); c.translate(x, y); c.scale(h.facing, 1f)
        // Umhang
        if (big || h.type == HeroType.PRIESTERIN) {
            fill.color = if (big) Color.parseColor("#B02A2A") else Color.parseColor("#D8D0F0")
            path.reset(); path.moveTo(-s * 0.7f, -s * 0.3f); path.lineTo(-s * 1.2f, s * 1.0f); path.lineTo(s * 0.2f, s * 0.9f); path.close(); c.drawPath(path, fill)
        }
        // Rumpf
        val armor = when (h.type) {
            HeroType.PALADIN -> Color.parseColor("#F2D27A")
            HeroType.PRIESTERIN -> Color.parseColor("#FAF6FF")
            HeroType.SCHILDRITTER -> Color.parseColor("#B8C0D8")
            HeroType.BOGEN -> Color.parseColor("#6A8A5A")
            HeroType.KNAPPE -> Color.parseColor("#D0D4E4")
        }
        fill.alpha = 255; fill.shader = RadialGradient(-s * 0.3f, -s * 0.4f, s * 1.5f, Color.WHITE, lerpColor(armor, Color.BLACK, 0.3f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, s, fill); fill.shader = null
        stroke.color = Color.parseColor("#1A2A6A"); stroke.strokeWidth = 0.055f; c.drawCircle(0f, 0f, s, stroke)
        // Wappenrock
        if (h.type != HeroType.PRIESTERIN && h.type != HeroType.BOGEN) {
            fill.color = Color.parseColor("#2E4FB8"); rect.set(-s * 0.4f, s * 0.05f, s * 0.4f, s * 0.85f); c.drawRect(rect, fill)
            fill.color = Pal.GOLD; c.drawCircle(0f, s * 0.4f, s * 0.15f, fill)
        }
        // Kopf: Helm mit Sehschlitz, Kapuze oder Heiligenschein
        when (h.type) {
            HeroType.BOGEN -> {
                fill.color = Color.parseColor("#3A5A30")
                path.reset(); path.moveTo(-s, 0f); path.quadTo(0f, -s * 1.9f, s, 0f); path.quadTo(0f, -s * 0.5f, -s, 0f); c.drawPath(path, fill)
                stroke.color = Color.parseColor("#7A5A3A"); stroke.strokeWidth = 0.035f
                rect.set(s * 0.4f, -s * 1.0f, s * 1.5f, s * 1.0f); c.drawArc(rect, -80f, 160f, false, stroke)
                stroke.color = Color.parseColor("#E0E0E0"); stroke.strokeWidth = 0.012f; c.drawLine(s * 0.97f, -s * 0.98f, s * 0.97f, s * 0.98f, stroke)
            }
            HeroType.PRIESTERIN -> {
                stroke.color = Pal.GOLD; stroke.strokeWidth = 0.035f
                rect.set(-s * 0.55f, -s * 1.35f, s * 0.55f, -s * 0.95f); c.drawOval(rect, stroke)
                stroke.color = Color.parseColor("#8A6A3A"); stroke.strokeWidth = 0.04f; c.drawLine(s * 0.9f, -s * 1.1f, s * 0.9f, s * 1.0f, stroke)
                fill.color = Color.parseColor("#FFF2A0"); c.drawCircle(s * 0.9f, -s * 1.15f, s * 0.18f, fill)
            }
            else -> {
                stroke.color = Color.parseColor("#1A1A2A"); stroke.strokeWidth = 0.04f
                c.drawLine(-s * 0.1f, -s * 0.3f, s * 0.75f, -s * 0.3f, stroke)
                if (big) { fill.color = Color.parseColor("#D03030"); path.reset(); path.moveTo(-s * 0.1f, -s * 0.95f); path.quadTo(-s * 0.6f, -s * 1.6f, -s * 1.0f, -s * 1.2f); path.lineTo(-s * 0.3f, -s * 0.8f); path.close(); c.drawPath(path, fill) }
            }
        }
        // Waffe und Schild
        if (h.type == HeroType.KNAPPE || h.type == HeroType.SCHILDRITTER || big) {
            val swing = if (h.attackAnim > 0f) -50f * h.attackAnim / 0.25f else 0f
            c.save(); c.translate(s * 0.75f, s * 0.1f); c.rotate(-30f + swing)
            stroke.color = Color.parseColor("#E8ECFF"); stroke.strokeWidth = 0.045f; c.drawLine(0f, 0f, 0f, -s * (if (big) 2.0f else 1.5f), stroke)
            stroke.color = Pal.GOLD; stroke.strokeWidth = 0.04f; c.drawLine(-s * 0.25f, -s * 0.1f, s * 0.25f, -s * 0.1f, stroke)
            c.restore()
        }
        if (h.type == HeroType.SCHILDRITTER || big) {
            path.reset(); path.moveTo(-s * 1.05f, -s * 0.55f); path.lineTo(-s * 0.35f, -s * 0.55f); path.lineTo(-s * 0.35f, s * 0.3f); path.quadTo(-s * 0.7f, s * 0.95f, -s * 1.05f, s * 0.3f); path.close()
            fill.color = Color.parseColor("#2E4FB8"); c.drawPath(path, fill)
            stroke.color = Color.parseColor("#E8ECFF"); stroke.strokeWidth = 0.03f; c.drawPath(path, stroke)
            fill.color = Pal.GOLD; c.drawCircle(-s * 0.7f, -s * 0.05f, s * 0.15f, fill)
        }
        c.restore()
        // Zustände
        when {
            h.stun > 0f -> for (k in 0 until 3) {
                val a = time * 6f + k * 2.1f
                Icons.star(c, h.x + cos(a) * s * 0.9f, h.y - s - 0.15f + sin(a) * 0.06f, 0.07f, 0.03f, Pal.GOLD)
            }
            h.blind > 0f -> {
                fill.color = Color.argb(200, 40, 20, 60)
                for (k in 0 until 3) c.drawCircle(h.x - 0.15f + k * 0.15f, h.y - s - 0.15f + sin(time * 3f + k) * 0.03f, 0.12f, fill)
            }
            h.confused > 0f -> {
                stroke.color = Color.parseColor("#C0C8E0"); stroke.strokeWidth = 0.03f
                rect.set(h.x - 0.12f, h.y - s - 0.35f, h.x + 0.12f, h.y - s - 0.11f)
                c.drawArc(rect, time * 300f, 270f, false, stroke)
            }
        }
        if (h.hp < h.type.stats.hp) bar(c, h.x, h.y - s - 0.22f, if (big) 0.9f else 0.6f, h.hp / h.type.stats.hp, Pal.DANGER)
    }

    // ---------- Effekte und Partikel ----------

    private fun drawEffects(c: Canvas, g: Game, time: Float) {
        val alive = IdentityHashMap<Effect, Boolean>()
        for (e in g.effects) {
            alive[e] = true
            val k = 1f - e.ttl / e.maxTtl
            val a = (255 * (e.ttl / e.maxTtl)).toInt().coerceIn(0, 255)
            val first = seenEffects.put(e, true) == null
            when (e.kind) {
                EffectKind.HIT -> {
                    val d = hypot(e.x2 - e.x, e.y2 - e.y)
                    if (d > 1.6f) {
                        val px = e.x + (e.x2 - e.x) * k; val py = e.y + (e.y2 - e.y) * k
                        fill.color = e.color; c.drawCircle(px, py, 0.08f, fill)
                        stroke.color = withAlpha(e.color, 140); stroke.strokeWidth = 0.05f
                        val tx = px - (e.x2 - e.x) / d * 0.35f; val ty = py - (e.y2 - e.y) / d * 0.35f
                        c.drawLine(tx, ty, px, py, stroke)
                    } else {
                        stroke.color = withAlpha(e.color, a); stroke.strokeWidth = 0.06f
                        val ang = Math.toDegrees(kotlin.math.atan2((e.y2 - e.y).toDouble(), (e.x2 - e.x).toDouble())).toFloat()
                        rect.set(e.x2 - 0.3f, e.y2 - 0.3f, e.x2 + 0.3f, e.y2 + 0.3f)
                        c.drawArc(rect, ang - 60f + k * 60f, 70f, false, stroke)
                    }
                }
                EffectKind.SPELL -> {
                    if (first) burst(e.x, e.y, e.color, if (e.radius > 1f) 26 else 8, e.radius * 1.6f, glow = true)
                    val rr = e.radius * (0.3f + 0.7f * k)
                    fill.alpha = 255; fill.shader = RadialGradient(e.x, e.y, max(0.01f, rr), withAlpha(e.color, a / 2), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    c.drawCircle(e.x, e.y, rr, fill); fill.shader = null
                    stroke.color = withAlpha(e.color, a); stroke.strokeWidth = 0.06f; c.drawCircle(e.x, e.y, rr, stroke)
                }
                EffectKind.DIG -> if (first) burst(e.x, e.y, Color.parseColor("#9A80B8"), 10, 1.2f, gravity = 3f)
                EffectKind.DEATH -> {
                    if (first) burst(e.x, e.y, e.color, 14, 1.4f)
                    fill.color = withAlpha(e.color, a / 3); c.drawCircle(e.x, e.y - k * 0.6f, 0.25f * (1f - k * 0.5f), fill)
                }
                EffectKind.SLAP -> {
                    if (first) burst(e.x, e.y, Pal.GOLD, 8, 1.5f, glow = true)
                    stroke.color = withAlpha(Pal.GOLD, a); stroke.strokeWidth = 0.05f
                    for (m in 0 until 8) {
                        val ang = m * PI.toFloat() / 4
                        c.drawLine(e.x + cos(ang) * (0.2f + k * 0.3f), e.y + sin(ang) * (0.2f + k * 0.3f), e.x + cos(ang) * (0.35f + k * 0.45f), e.y + sin(ang) * (0.35f + k * 0.45f), stroke)
                    }
                    Icons.draw(c, Icon.HAND, e.x + 0.25f, e.y - 0.5f - k * 0.3f, 0.45f, alpha = a)
                }
                EffectKind.IMPACT -> {
                    if (first) burst(e.x, e.y, Color.parseColor("#C0A0FF"), 12, 2f)
                    stroke.color = withAlpha(e.color, a); stroke.strokeWidth = 0.08f * (1f - k)
                    rect.set(e.x - e.radius * k, e.y - e.radius * k * 0.5f, e.x + e.radius * k, e.y + e.radius * k * 0.5f); c.drawOval(rect, stroke)
                }
                EffectKind.TEXT -> {
                    text.textSize = if (e.text.startsWith("+")) 0.32f else 0.3f
                    val ty = e.y - k * 0.6f
                    text.style = Paint.Style.STROKE; text.strokeWidth = 0.06f; text.color = withAlpha(Pal.OUTLINE, a)
                    c.drawText(e.text, e.x, ty, text)
                    text.style = Paint.Style.FILL; text.color = withAlpha(e.color, a)
                    c.drawText(e.text, e.x, ty, text)
                }
            }
        }
        seenEffects.keys.retainAll(alive.keys)
    }

    private fun burst(x: Float, y: Float, color: Int, n: Int, speed: Float, gravity: Float = 0f, glow: Boolean = false) {
        repeat(n) {
            val a = Math.random().toFloat() * 2f * PI.toFloat()
            val sp = speed * (0.3f + Math.random().toFloat() * 0.7f)
            particles += Particle(x, y, cos(a) * sp, sin(a) * sp - gravity * 0.3f, 0.5f + Math.random().toFloat() * 0.4f, 0.9f, 0.04f + Math.random().toFloat() * 0.05f, color, gravity, glow)
        }
    }

    private fun updateParticles(g: Game, dt: Float, time: Float) {
        // Glut über dem Herzstein
        emberTimer -= dt
        if (emberTimer <= 0f) {
            emberTimer = 0.12f
            particles += Particle(
                Game.HEART_X + 0.5f + (Math.random().toFloat() - 0.5f) * 0.9f, Game.HEART_Y + 0.4f,
                (Math.random().toFloat() - 0.5f) * 0.2f, -0.5f - Math.random().toFloat() * 0.4f, 1.6f, 1.6f, 0.035f, Pal.EMBER, 0f, true,
            )
            // Fusionsfunken
            g.creatures.firstOrNull { it.state == CreatureState.FUSION }?.let { cr ->
                particles += Particle(cr.x + (Math.random().toFloat() - 0.5f) * 0.6f, cr.y + 0.2f, 0f, -0.8f, 0.8f, 0.8f, 0.03f, Color.parseColor("#FFB060"), 0f, true)
            }
        }
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) { it.remove(); continue }
            p.vy += p.gravity * dt
            p.vx *= 0.97f; p.vy *= 0.97f
            p.x += p.vx * dt; p.y += p.vy * dt
        }
        if (particles.size > 400) particles.subList(0, particles.size - 400).clear()
    }

    private fun drawParticles(c: Canvas) {
        for (p in particles) {
            val a = (255 * (p.life / p.maxLife)).toInt().coerceIn(0, 255)
            fill.color = withAlpha(p.color, a)
            c.drawCircle(p.x, p.y, p.size, fill)
        }
    }

    // ---------- Licht ----------

    private fun drawLighting(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, w: Int, h: Int, time: Float) {
        if (w <= 0 || h <= 0) return
        val scale = 3
        val lw = max(1, w / scale); val lh = max(1, h / scale)
        if (light == null || light!!.width != lw || light!!.height != lh) {
            light = Bitmap.createBitmap(lw, lh, Bitmap.Config.ARGB_8888)
            lightCanvas = Canvas(light!!)
        }
        val lc = lightCanvas!!
        val p = g.dayTime / Balance.DAY_SECONDS
        val ambient = when {
            g.waveActive -> 0.62f
            p < 0.25f -> 0.42f
            p < 0.6f -> 0.36f
            p < 0.85f -> 0.55f
            else -> 0.68f
        }
        light!!.eraseColor(Color.argb((ambient * 255).toInt(), 8, 2, 18))
        val glows = ArrayList<FloatArray>() // x, y, radius, color, strength

        fun lightAt(wx: Float, wy: Float, r: Float, color: Int, strength: Float = 1f) {
            val sx = (wx * tile - camX); val sy = (wy * tile - camY); val sr = r * tile
            if (sx + sr < 0 || sy + sr < 0 || sx - sr > w || sy - sr > h) return
            glows += floatArrayOf(sx, sy, sr, Float.fromBits(color), strength)
        }
        val pulse = 0.9f + 0.1f * sin(time * 2f)
        lightAt(Game.HEART_X + 0.5f, Game.HEART_Y + 0.3f, 5.5f * pulse, Pal.EMBER, 1f)
        lightAt(Game.GATE_X + 0.5f, 0.6f, 3.2f, Color.parseColor("#FFF4C8"), 0.9f)
        for (i in g.tiles.indices) {
            val x = i % Game.W; val y = i / Game.W
            when {
                g.room[i] == RoomType.TEMPEL.ordinal && hash(i, 95) % 2 == 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f + 0.15f * sin(time * 9f + i), Color.parseColor("#FFC060"), 0.8f)
                g.room[i] == RoomType.ALTAR.ordinal && hash(i, 98) % 3 == 0 -> lightAt(x + 0.5f, y + 0.5f, 2.2f, Pal.EMBER, 0.6f)
                g.room[i] == RoomType.FARM.ordinal && hash(i, 99) % 4 == 0 -> lightAt(x + 0.5f, y + 0.5f, 1.6f, Pal.FUNGUS, 0.45f)
                g.building[i] == BuildingType.WACHTURM.ordinal || g.building[i] == BuildingType.MAHNMAL.ordinal -> lightAt(x + 0.5f, y + 0.2f, 1.8f, Pal.VIOLET, 0.7f)
                g.building[i] >= 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f, Color.parseColor("#FFC070"), 0.7f)
                isCrystal(g, x, y, i) -> lightAt(x + 0.5f, y + 0.5f, 1.4f, Pal.VIOLET, 0.55f)
                g.digMark[i] -> lightAt(x + 0.5f, y + 0.5f, 0.9f, Pal.GOLD, 0.35f)
            }
        }
        for (hero in g.heroes) lightAt(hero.x, hero.y, 2.6f, Color.parseColor("#FFE6A0"), 0.9f) // Fackeln der Lichtwacht
        for (cr in g.creatures) if (cr.state == CreatureState.AKTIV || cr.state == CreatureState.FUSION)
            lightAt(cr.x, cr.y, if (Aspect.FLAMMENMAUL in cr.aspects || Aspect.GLUTPANZER in cr.aspects) 1.8f else 1.2f, if (cr.state == CreatureState.FUSION) Pal.EMBER else Pal.FUNGUS, 0.45f)
        for (imp in g.imps) lightAt(imp.x, imp.y, 1.0f, Color.parseColor("#FFB070"), 0.35f)
        for (e in g.effects) if (e.kind == EffectKind.SPELL || e.kind == EffectKind.SLAP || e.kind == EffectKind.IMPACT)
            lightAt(e.x, e.y, e.radius * 2.2f + 1f, e.color, e.ttl / e.maxTtl)
        for (part in particles) if (part.glow && part.life > 0.2f) lightAt(part.x, part.y, 0.35f, part.color, 0.25f)

        // Dunkelheit wegradieren
        for (gl in glows) {
            val sx = gl[0] / scale; val sy = gl[1] / scale; val sr = gl[2] / scale
            eraser.alpha = (255 * gl[4].coerceIn(0f, 1f)).toInt()
            dst.set(sx - sr, sy - sr, sx + sr, sy + sr)
            lc.drawBitmap(blob, null, dst, eraser)
        }
        dst.set(0f, 0f, w.toFloat(), h.toFloat())
        c.drawBitmap(light!!, null, dst, bmpPaint)

        // farbiger Schein
        for (gl in glows) {
            val col = gl[3].toBits()
            glowPaint.colorFilter = PorterDuffColorFilter(withAlpha(col, 255), PorterDuff.Mode.SRC_IN)
            glowPaint.alpha = (70 * gl[4].coerceIn(0f, 1f)).toInt()
            val r = gl[2] * 0.8f
            dst.set(gl[0] - r, gl[1] - r, gl[0] + r, gl[1] + r)
            c.drawBitmap(blob, null, dst, glowPaint)
        }
        glowPaint.colorFilter = null

        // Vignette
        fill.alpha = 255; fill.shader = RadialGradient(w / 2f, h / 2f, max(w, h) * 0.75f, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(170, 5, 0, 10)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fill)
        fill.shader = null
    }
}
