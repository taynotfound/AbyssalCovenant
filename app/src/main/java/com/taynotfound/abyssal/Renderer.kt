package com.taynotfound.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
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
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Tile
import com.taynotfound.abyssal.core.TrapType
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Partikel nur für die Optik – die Simulation weiß nichts davon. */
class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var life: Float, val maxLife: Float, val size: Float, val color: Int, val gravity: Float = 0f, val glow: Boolean = false,
)

/**
 * Zeichnet die Welt als echte Pixelgrafik: 16 Kunstpixel je Feld, handgesetzte Sprites ([Sprites]),
 * Fels und Boden Pixel für Pixel aus einer festen Palette, Licht in gerasterten Stufen.
 * Koordinaten sind Feldeinheiten; alles wird auf ganze Kunstpixel (1/16 Feld) gerundet.
 */
class Renderer {
    companion object {
        const val TP = 16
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

        private const val P = 1f / TP // ein Kunstpixel in Feldeinheiten
        private fun snap(v: Float) = floor(v * TP) / TP
        private fun col(v: Long) = v.toInt()
        private fun scale(c: Int, f: Float) = Color.rgb(
            (Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))
    }

    private val fill = Paint(0).apply { isFilterBitmap = false }
    private val stroke = Paint(0).apply { isFilterBitmap = false; style = Paint.Style.STROKE; strokeCap = Paint.Cap.SQUARE; strokeJoin = Paint.Join.MITER }
    private val bmpPaint = Paint(0).apply { isFilterBitmap = false }
    private val dimPaint = Paint(0).apply { isFilterBitmap = false;
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.15f); postConcat(ColorMatrix(floatArrayOf(0.55f, 0f, 0f, 0f, 0f, 0f, 0.55f, 0f, 0f, 0f, 0f, 0f, 0.6f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))) })
    }
    private val flashPaint = Paint(0).apply { isFilterBitmap = false;
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, 255f, 0f, 0f, 0f, 0f, 255f, 0f, 0f, 0f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
    }
    private val sharpText = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Pal.SANS_BOLD }

    /** Schwebende Zahlen nicht in die kleine Welt zeichnen, sondern später mit [drawTexts] scharf. */
    var deferText = false
    /** Bildschirmwackeln in Feldern; die Ansicht klingt es ab. */
    var shake = 0f
    /** Wird einmal je neuem Effekt aufgerufen (für Töne). */
    var onEffect: ((EffectKind) -> Unit)? = null
    private var lastHeart = -1f

    private val rect = RectF()
    private val src = Rect()
    private val dst = RectF()

    val particles = ArrayList<Particle>()
    private val seenEffects = IdentityHashMap<Effect, Boolean>()
    private var emberTimer = 0f

    // =====================================================================
    // Hilfen
    // =====================================================================

    /** Sprite mit linker oberer Ecke an (left, top), auf Kunstpixel gerundet. */
    private fun blit(c: Canvas, bmp: Bitmap, left: Float, top: Float, scale: Float = 1f, paint: Paint = bmpPaint, alpha: Int = 255) {
        val l = snap(left); val t = snap(top)
        dst.set(l, t, l + bmp.width * P * scale, t + bmp.height * P * scale)
        paint.alpha = alpha
        c.drawBitmap(bmp, null, dst, paint)
        paint.alpha = 255
    }

    /** Sprite mittig über einem Fußpunkt; gibt die linke obere Ecke zurück (für Überlagerungen). */
    private fun unit(c: Canvas, name: String, x: Float, feet: Float, flip: Boolean, scale: Float = 1f, paint: Paint = bmpPaint, alpha: Int = 255): Pair<Float, Float> {
        val b = if (flip) Sprites.getFlipped(name) else Sprites.get(name)
        val l = snap(x - b.width * P * scale / 2f); val t = snap(feet - (b.height - 1) * P * scale)
        blit(c, b, l, t, scale, paint, alpha)
        return l to t
    }

    /** Ein Kunstpixel (oder Rechteck aus Kunstpixeln) relativ zu einer Sprite-Ecke, gespiegelt wenn nötig. */
    private fun dot(c: Canvas, ox: Float, oy: Float, dx: Int, dy: Int, color: Int, w: Int = 1, h: Int = 1, flip: Boolean = false, scale: Float = 1f, spriteW: Int = 16) {
        val x = if (flip) spriteW - dx - w else dx
        fill.color = color
        c.drawRect(ox + x * P * scale, oy + dy * P * scale, ox + (x + w) * P * scale, oy + (dy + h) * P * scale, fill)
    }

    private fun pixel(c: Canvas, x: Float, y: Float, color: Int, size: Int = 1) {
        val l = snap(x); val t = snap(y)
        fill.color = color
        c.drawRect(l, t, l + size * P, t + size * P, fill)
    }

    private fun open(g: Game, x: Int, y: Int): Boolean {
        if (!g.inside(x, y)) return false
        val t = g.tiles[g.idx(x, y)]
        return t == Tile.FLOOR || t == Tile.GATE || t == Tile.HEART
    }

    // =====================================================================
    // Statische Ebene: Fels, Boden, Räume, Ausstattung – Pixel für Pixel
    // =====================================================================

    private var cache: Bitmap? = null
    private var cacheVersion = -1
    private val mw = Game.W * TP
    private val mh = Game.H * TP
    private val pix = IntArray(mw * mh)

    private fun noise(px: Int, py: Int, cell: Int, seed: Int): Float {
        val gx = Math.floorDiv(px, cell); val gy = Math.floorDiv(py, cell)
        val fx = (px - gx * cell).toFloat() / cell; val fy = (py - gy * cell).toFloat() / cell
        fun h(x: Int, y: Int) = rnd(x * 7919 + y * 104729, seed)
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = h(gx, gy) + (h(gx + 1, gy) - h(gx, gy)) * sx
        val b = h(gx, gy + 1) + (h(gx + 1, gy + 1) - h(gx, gy + 1)) * sx
        return a + (b - a) * sy
    }

    private val rockCols = intArrayOf(col(0xFF150F0C), col(0xFF2A201B), col(0xFF332822), col(0xFF3D3029), col(0xFF54443A))
    private val hardCols = intArrayOf(col(0xFF0B0807), col(0xFF16110F), col(0xFF1C1613), col(0xFF231B17), col(0xFF30261F))
    private fun rockShade(gx: Int, gy: Int): Int {
        val v = noise(gx, gy, 8, 1) * 0.8f + noise(gx, gy, 4, 2) * 0.2f
        return if (v < 0.4f) 1 else if (v < 0.62f) 2 else 3
    }

    private fun rebuild(g: Game) {
        val b = cache ?: Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888).also { cache = it }
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            when (g.tiles[i]) {
                Tile.ROCK, Tile.HARD -> rockTile(g, x, y, i)
                else -> floorTile(g, x, y, i)
            }
        }
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            if (g.room[i] >= 0 && open(g, x, y)) roomTile(g, x, y, i, RoomType.entries[g.room[i]])
        }
        dais(g)
        b.setPixels(pix, 0, mw, 0, 0, mw, mh)

        // Ausstattung als Sprites darüber
        val c = Canvas(b)
        c.scale(TP.toFloat(), TP.toFloat())
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            if (g.room[i] < 0 || !open(g, x, y)) continue
            val ox = x + ((hash(i, 61) and 3) - 1.5f) * P
            val name = when (RoomType.entries[g.room[i]]) {
                RoomType.FARM -> if (hash(i, 60) % 3 != 0) "mushroom" else null
                RoomType.BRUT -> if (hash(i, 75) % 2 == 0) "egg" else null
                RoomType.SCHATZ -> if (hash(i, 80) % 2 == 0) "gold" else null
                RoomType.WERKSTATT -> if (hash(i, 90) % 3 == 0) "anvil" else null
                RoomType.TEMPEL -> if (hash(i, 95) % 2 == 0) "candles" else null
                RoomType.ALTAR -> if (hash(i, 97) % 3 == 0) "sigil" else null
                else -> null
            }
            if (name != null) blit(c, Sprites.get(name), ox, y.toFloat())
        }
        blit(c, Sprites.get("gate"), Game.GATE_X.toFloat(), 0f)
        for (y in 0 until Game.H) for (x in 0 until Game.W) {
            val i = g.idx(x, y)
            if (g.trap[i] >= 0) drawTrap(c, x, y, TrapType.entries[g.trap[i]], g.trapUses[i] <= 0)
            if (g.building[i] >= 0) drawBuilding(c, x + 0.5f, y + 0.55f, BuildingType.entries[g.building[i]])
        }
        cacheVersion = g.mapVersion
    }

    private fun put(gx: Int, gy: Int, c: Int) { if (gx in 0 until mw && gy in 0 until mh) pix[gy * mw + gx] = c }

    private fun rockTile(g: Game, x: Int, y: Int, i: Int) {
        val hard = g.tiles[i] == Tile.HARD
        val cols = if (hard) hardCols else rockCols
        val face = open(g, x, y + 1)
        val faceTop = 9
        val oL = open(g, x - 1, y); val oR = open(g, x + 1, y); val oT = open(g, x, y - 1)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            var c: Int
            if (face && py >= faceTop) {
                val r = py - faceTop
                c = when {
                    r == 0 -> cols[4]
                    r == 6 -> cols[0]
                    r == 3 -> cols[0]
                    else -> {
                        val course = if (r < 3) 0 else 1
                        val off = if (course == 0) 0 else 3
                        if ((gx + off) % 6 == 0) cols[0] else {
                            val brick = hash((gx + off) / 6 * 31 + gy / 3, 33)
                            val base = cols[1 + (brick and 1)]
                            if (r == 1 || r == 4) scale(base, 1.18f) else base
                        }
                    }
                }
            } else {
                val s = rockShade(gx, gy)
                val above = rockShade(gx, gy - 1)
                c = when {
                    above > s -> cols[0]
                    above < s -> cols[min(4, s + 1)]
                    else -> cols[s]
                }
                if (hash(gx * 131 + gy, 9) % 61 == 0) c = cols[0]
            }
            if ((oL && px == 0) || (oR && px == TP - 1) || (oT && py == 0)) c = Sprites.PALETTE['k']!!
            else if (oT && py == 1 && !(face && py >= faceTop)) c = cols[4]
            put(gx, gy, c)
        }
        // Erz und Kristalle
        if (!hard && isCrystal(g, x, y, i)) {
            val cx = x * TP + 4 + (hash(i, 40) and 7); val base = y * TP + faceTop + 2
            val cP = Sprites.PALETTE['P']!!; val cc = Sprites.PALETTE['c']!!; val ck = Sprites.PALETTE['k']!!; val cp = Sprites.PALETTE['p']!!
            for ((k, hgt) in listOf(4, 7, 5).withIndex()) {
                val sx = cx + (k - 1) * 3
                for (d in 0 until hgt) {
                    val yy = base - d
                    put(sx - 1, yy, ck); put(sx + 2, yy, ck)
                    put(sx, yy, if (d == hgt - 1) cc else cP); put(sx + 1, yy, if (d == hgt - 1) ck else cp)
                }
                put(sx, base - hgt, ck); put(sx + 1, base - hgt, ck)
            }
        } else if (!hard && hash(i, 50) % 23 == 0) {
            val gU = Sprites.PALETTE['U']!!; val gv = Sprites.PALETTE['v']!!; val gu = Sprites.PALETTE['u']!!
            for (k in 0 until 4) {
                val px = x * TP + 3 + (hash(i, 51 + k) and 7); val py = y * TP + 2 + (hash(i, 55 + k) and 5)
                put(px, py, gU); put(px + 1, py, gu); put(px, py - 1, gv)
            }
        }
    }

    fun isCrystal(g: Game, x: Int, y: Int, i: Int) =
        g.tiles[i] == Tile.ROCK && hash(i, 39) % 17 == 0 && open(g, x, y + 1)

    private val floorTones = intArrayOf(col(0xFF5E4D3F), col(0xFF665443), col(0xFF6E5B48))
    private val mortar = col(0xFF2E231C)

    private fun floorTile(g: Game, x: Int, y: Int, i: Int) {
        val split0 = 4 + (hash(i, 1) and 7); val split1 = 4 + (hash(i, 4) and 7)
        val nT = !open(g, x, y - 1); val nL = !open(g, x - 1, y); val nR = !open(g, x + 1, y)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val row = if (py < 8) 0 else 1
            val split = if (row == 0) split0 else split1
            val slab = row * 2 + if (px < split) 0 else 1
            var c = if (py == 7 || py == 15 || px == split - 1 || px == TP - 1) mortar else {
                val base = floorTones[(hash(i, 10 + slab) and 0x7fff) % 3]
                when {
                    py == 0 || py == 8 -> scale(base, 1.16f)
                    px == 0 || px == split -> scale(base, 1.07f)
                    hash(gx * 31 + gy, 77) % 19 == 0 -> scale(base, 0.82f)
                    else -> base
                }
            }
            // Schatten der Wände, in Stufen gerastert
            var f = 1f
            if (nT) f *= when (py) { 0 -> 0.42f; 1 -> 0.52f; 2 -> if ((px + py) % 2 == 0) 0.62f else 0.75f; 3 -> if ((px + py) % 2 == 0) 0.82f else 1f; else -> 1f }
            if (nL) f *= when (px) { 0 -> 0.6f; 1 -> if ((px + py) % 2 == 0) 0.75f else 0.9f; else -> 1f }
            if (nR) f *= when (px) { 15 -> 0.6f; 14 -> if ((px + py) % 2 == 0) 0.75f else 0.9f; else -> 1f }
            if (f < 1f) c = scale(c, f)
            put(gx, gy, c)
        }
        if (hash(i, 7) % 5 == 0) {
            val m1 = col(0xFF3E5A30); val m2 = col(0xFF5E7A3A)
            val cx = x * TP + 3 + (hash(i, 8) and 7); val cy = y * TP + 4 + (hash(i, 9) and 7)
            put(cx, cy, m1); put(cx + 1, cy, m2); put(cx - 1, cy + 1, m1); put(cx, cy + 1, m1); put(cx + 2, cy + 1, m1)
        }
    }

    private fun roomTile(g: Game, x: Int, y: Int, i: Int, type: RoomType) {
        val works = g.roomWorks(type)
        val (tint, k) = when (type) {
            RoomType.TEMPEL -> col(0xFF6A2232) to 0.55f
            RoomType.ALTAR -> col(0xFF3A1420) to 0.5f
            RoomType.FARM -> col(0xFF4A3420) to 0.6f
            else -> type.color to 0.24f
        }
        fun same(nx: Int, ny: Int) = g.inside(nx, ny) && g.room[g.idx(nx, ny)] == type.ordinal
        val bT = !same(x, y - 1); val bB = !same(x, y + 1); val bL = !same(x - 1, y); val bR = !same(x + 1, y)
        val border = lerpColor(type.color, Color.WHITE, 0.15f)
        val borderDark = scale(type.color, 0.45f)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val idx = gy * mw + gx
            var c = lerpColor(pix[idx], tint, k)
            if (type == RoomType.FARM && hash(gx * 17 + gy, 5) % 3 == 0) c = scale(c, 0.85f)
            if (type == RoomType.TEMPEL && (abs(px - 8) + abs(py - 8) == 5)) c = col(0xFF9A7432)
            val edge = (bT && py == 1) || (bB && py == TP - 2) || (bL && px == 1) || (bR && px == TP - 2)
            val outer = (bT && py == 0) || (bB && py == TP - 1) || (bL && px == 0) || (bR && px == TP - 1)
            if (edge && (works || ((px + py) / 2) % 2 == 0)) c = border
            else if (outer && works) c = borderDark
            pix[idx] = c
        }
    }

    private fun dais(g: Game) {
        val cx = Game.HEART_X * TP + 8f; val cy = Game.HEART_Y * TP + 8f
        val r0 = (1.45f * TP).toInt() + 1
        val s1 = col(0xFF3A2F28); val s2 = col(0xFF453830); val ring = col(0xFF6A3A1E); val rune = col(0xFFC86A2A); val k = Sprites.PALETTE['k']!!
        for (gy in (cy - r0).toInt()..(cy + r0).toInt()) for (gx in (cx - r0).toInt()..(cx + r0).toInt()) {
            if (!open(g, gx / TP, gy / TP)) continue
            val d = hypot(gx + 0.5f - cx, gy + 0.5f - cy) / TP
            if (d > 1.45f) continue
            val ang = ((atan2(gy + 0.5f - cy, gx + 0.5f - cx) * 180f / PI.toFloat()) + 360f) % 30f
            val c = when {
                d > 1.38f -> k
                d > 1.18f && d < 1.3f -> if (ang < 5f || ang > 25f) rune else ring
                d > 1.31f -> scale(s1, 0.8f)
                else -> if (noise(gx, gy, 4, 7) > 0.5f) s2 else s1
            }
            put(gx, gy, c)
        }
    }

    private fun drawTrap(c: Canvas, x: Int, y: Int, t: TrapType, broken: Boolean) {
        val name = when (t) { TrapType.SPIESS -> "spiess"; TrapType.FUNKEN -> "funken"; TrapType.NEBEL -> "nebel" }
        blit(c, Sprites.get(name), x.toFloat(), y.toFloat(), paint = if (broken) dimPaint else bmpPaint)
        if (broken) {
            val red = Pal.DANGER
            for (k in 3..12) { dot(c, x.toFloat(), y.toFloat(), k, k, red); dot(c, x.toFloat(), y.toFloat(), 15 - k, k, red) }
        }
    }

    /** Ein Gebäude, unten mittig bei (cx, cy + 0.45). Auch für Vorschauen im Baumenü. */
    fun drawBuilding(c: Canvas, cx: Float, cy: Float, b: BuildingType) {
        val name = when (b) {
            BuildingType.SCHENKE -> "schenke"; BuildingType.GESANG -> "gesang"
            BuildingType.MAHNMAL -> "mahnmal"; BuildingType.WACHTURM -> "turm"
        }
        shadow(c, cx, cy + 0.36f, 0.38f)
        unit(c, name, cx, cy + 0.42f, false)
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
        if (lastHeart >= 0f && g.heartHp < lastHeart - 0.5f) shake = max(shake, 0.3f)
        lastHeart = g.heartHp
        c.drawColor(Pal.BG0)
        c.save()
        c.translate(-camX, -camY)
        c.scale(tile, tile)

        val vx0 = max(0f, camX / tile); val vy0 = max(0f, camY / tile)
        val vx1 = min(Game.W.toFloat(), (camX + w) / tile + 1); val vy1 = min(Game.H.toFloat(), (camY + h) / tile + 1)
        if (vx1 > vx0 && vy1 > vy0) {
            src.set(vx0.toInt() * TP, vy0.toInt() * TP, vx1.toInt() * TP, vy1.toInt() * TP)
            dst.set(vx0.toInt().toFloat(), vy0.toInt().toFloat(), vx1.toInt().toFloat(), vy1.toInt().toFloat())
            c.drawBitmap(cache!!, src, dst, bmpPaint)
        }

        drawDigMarks(c, g, time)
        if (showDanger) drawDanger(c, g)
        drawAnimatedProps(c, g, time)
        drawHeart(c, g, time)
        cursor?.let { drawCursor(c, it, time) }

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

        g.heldCreature?.let { cr ->
            shadow(c, heldX, heldY + 0.4f, 0.35f, 90)
            drawCreature(c, cr, heldX, heldY - 0.3f + (if (sin(time * 6f) > 0) P else 0f), 1f, time)
        }
        g.heldImp?.let { imp ->
            shadow(c, heldX, heldY + 0.4f, 0.28f, 90)
            val ox = imp.x; val oy = imp.y
            imp.x = heldX; imp.y = heldY - 0.3f + (if (sin(time * 6f) > 0) P else 0f)
            drawImp(c, imp, time, 1f)
            imp.x = ox; imp.y = oy
        }
        c.restore()

        drawLighting(c, g, tile, camX, camY, w, h, time)
    }

    private fun drawDigMarks(c: Canvas, g: Game, time: Float) {
        val on = sin(time * 5f) > -0.3f
        val gold = Pal.GOLD; val k = Sprites.PALETTE['k']!!
        for (i in g.digMark.indices) {
            if (!g.digMark[i]) continue
            val l = (i % Game.W).toFloat(); val t = (i / Game.W).toFloat()
            fill.color = withAlpha(gold, if (on) 70 else 40)
            c.drawRect(l + 2 * P, t + 2 * P, l + 14 * P, t + 14 * P, fill)
            val col = if (on) gold else scale(gold, 0.7f)
            // Eckklammern mit dunklem Schlagschatten
            val br = listOf(intArrayOf(1, 1, 1, 1), intArrayOf(11, 1, 14, 1), intArrayOf(1, 14, 1, 11), intArrayOf(11, 14, 14, 11))
            for (sh in 1 downTo 0) for (q in br) {
                val cc = if (sh == 1) k else col
                dot(c, l, t, q[0], q[1] + sh, cc, 4, 1); dot(c, l, t, q[2], q[3] + sh, cc, 1, 4)
            }
            val ps = Sprites.get("imp_pick")
            blit(c, ps, l - 4 * P, t - 3 * P + (if (on) 0f else P), alpha = 230)
        }
    }

    private fun drawDanger(c: Canvas, g: Game) {
        val maxD = g.lichtwacht.maxDanger()
        for (i in g.lichtwacht.danger.indices) {
            val d = g.lichtwacht.danger[i]
            if (d < 0.2f || !g.walkable(i)) continue
            val l = (i % Game.W).toFloat(); val t = (i / Game.W).toFloat()
            val lvl = ((d / maxD) * 3).toInt().coerceIn(0, 2)
            fill.color = Color.argb(60 + lvl * 45, 230, 50, 40)
            c.drawRect(l, t, l + 1f, t + 1f, fill)
            fill.color = Color.argb(140 + lvl * 40, 255, 80, 60)
            for (k in 0 until 4) c.drawRect(l + (2 + k * 4) * P, t + (2 + k * 4) * P, l + (3 + k * 4) * P, t + (3 + k * 4) * P, fill)
        }
    }

    private fun drawAnimatedProps(c: Canvas, g: Game, time: Float) {
        val y1 = Sprites.PALETTE['y']!!; val w1 = Sprites.PALETTE['W']!!; val o1 = Sprites.PALETTE['O']!!
        for (i in g.room.indices) {
            if (g.room[i] != RoomType.TEMPEL.ordinal || hash(i, 95) % 2 != 0) continue
            val x = i % Game.W; val y = i / Game.W
            if (!open(g, x, y)) continue
            val l = x + ((hash(i, 61) and 3) - 1.5f) * P; val t = y.toFloat()
            // Flammen flackern: Spitze springt um ein Pixel
            for ((k, fx) in listOf(4, 10, 13).withIndex()) {
                val fy = if (k == 2) 7 else 3
                val f = sin(time * 11f + i + k * 2.3f)
                dot(c, snap(l), t, fx, fy - 1, if (f > 0.3f) y1 else o1)
                if (f > 0.6f) dot(c, snap(l), t, fx, fy - 2, w1)
            }
        }
        // Funkelnde Kristalle
        for (i in g.tiles.indices) {
            val x = i % Game.W; val y = i / Game.W
            if (!isCrystal(g, x, y, i)) continue
            val tw = sin(time * 2.2f + i)
            if (tw > 0.75f) {
                val px = x + (4 + (hash(i, 40) and 7) + 1) * P; val py = y + 3 * P
                pixel(c, px, py, w1)
                if (tw > 0.9f) { pixel(c, px - P, py, Sprites.PALETTE['c']!!); pixel(c, px + P, py, Sprites.PALETTE['c']!!); pixel(c, px, py - P, Sprites.PALETTE['c']!!); pixel(c, px, py + P, Sprites.PALETTE['c']!!) }
            }
        }
    }

    private fun drawHeart(c: Canvas, g: Game, time: Float) {
        val frac = (g.heartHp / Balance.HEART_HP).coerceIn(0f, 1f)
        val cx = Game.HEART_X + 0.5f
        // Runen kreisen
        val ember = Pal.EMBER
        for (k in 0 until 8) {
            val a = time * 0.5f + k * PI.toFloat() / 4
            pixel(c, cx + cos(a) * 1.05f, Game.HEART_Y + 0.5f + sin(a) * 1.05f, if (k % 2 == 0) ember else Pal.GOLD)
        }
        shadow(c, cx, Game.HEART_Y + 1.0f, 0.55f, 120)
        val bob = (if (sin(time * 1.6f) > 0.3f) -1 else if (sin(time * 1.6f) < -0.3f) 1 else 0) * P
        val heart = Sprites.get("heart")
        val l = snap(cx - 1f); val t = snap(Game.HEART_Y + 0.3f - 14 * P) + bob
        blit(c, heart, l, t)
        // Glanzpunkt wandert
        val gl = ((time * 0.7f) % 3f)
        if (gl < 1f) dot(c, l, t, 12 + (gl * 4).toInt(), 6 + (gl * 4).toInt(), Sprites.PALETTE['W']!!, spriteW = 32)
        if (frac < 1f) {
            val k = Sprites.PALETTE['k']!!
            if (frac < 0.7f) for (d in 0 until 6) dot(c, l, t, 18 + d / 2, 6 + d, k, spriteW = 32)
            if (frac < 0.4f) for (d in 0 until 7) dot(c, l, t, 11 + d / 3, 13 + d, k, spriteW = 32)
            if (frac < 0.2f && sin(time * 8f) > 0) blit(c, heart, l, t, paint = flashPaint, alpha = 60)
            bar(c, cx, Game.HEART_Y - 1.0f, 1.6f, frac, ember)
        }
    }

    private fun drawCursor(c: Canvas, cur: Cursor, time: Float) {
        val col = if (cur.ok) Pal.GOOD else Pal.DANGER
        if (cur.radius > 0f) {
            fill.color = withAlpha(col, 50); c.drawCircle(cur.x + 0.5f, cur.y + 0.5f, cur.radius, fill)
            stroke.color = col; stroke.strokeWidth = P; c.drawCircle(cur.x + 0.5f, cur.y + 0.5f, cur.radius, stroke)
        } else {
            val l = cur.x.toFloat(); val t = cur.y.toFloat()
            val k = Sprites.PALETTE['k']!!
            fill.color = withAlpha(col, 60); c.drawRect(l + P, t + P, l + 15 * P, t + 15 * P, fill)
            val inset = if (sin(time * 8f) > 0) 0 else 1
            for (o in listOf(inset, 15 - inset)) {
                dot(c, l, t, inset, o, col, 16 - inset * 2, 1); dot(c, l, t, o, inset, col, 1, 16 - inset * 2)
            }
            dot(c, l, t, inset + 1, inset + 1, k, 14 - inset * 2, 1)
        }
    }

    /** Pixeliger Schatten als flache Ellipse. */
    fun shadow(c: Canvas, x: Float, y: Float, r: Float, a: Int = 90) {
        fill.color = Color.argb(a, 0, 0, 0)
        val rx = snap(r + P / 2); val ry = max(2 * P, snap(r * 0.38f))
        rect.set(snap(x) - rx, snap(y) - ry, snap(x) + rx, snap(y) + ry); c.drawOval(rect, fill)
    }

    /** Lebensbalken aus Kunstpixeln: 1 Pixel Rand, 2 Pixel Füllung. */
    fun bar(c: Canvas, cx: Float, y: Float, w: Float, frac: Float, color: Int) {
        val pw = max(6, (w * TP).toInt())
        val l = snap(cx - pw * P / 2); val t = snap(y)
        fill.color = Sprites.PALETTE['k']!!
        c.drawRect(l - P, t - P, l + (pw + 1) * P, t + 3 * P, fill)
        fill.color = col(0xFF3A2A22)
        c.drawRect(l, t, l + pw * P, t + 2 * P, fill)
        val fw = (pw * frac.coerceIn(0f, 1f)).toInt().coerceAtLeast(if (frac > 0f) 1 else 0)
        fill.color = color
        c.drawRect(l, t, l + fw * P, t + 2 * P, fill)
        fill.color = lerpColor(color, Color.WHITE, 0.4f)
        c.drawRect(l, t, l + fw * P, t + P, fill)
    }

    // ---------- Figuren ----------

    fun drawImp(c: Canvas, imp: Imp, time: Float, scale: Float) {
        val working = imp.task >= 0 && imp.path.isEmpty() && !imp.held
        val walking = imp.path.isNotEmpty()
        val bob = if (walking && sin(time * 14f + imp.x * 3f) > 0) P else 0f
        val flip = imp.facing < 0
        shadow(c, imp.x, imp.y + 0.36f * scale, 0.22f * scale)
        val (ox, oy) = unit(c, "imp", imp.x, imp.y + 0.4f * scale - bob, flip, scale)
        // Spitzhacke: beim Arbeiten im Takt hoch und runter
        val swing = if (working && sin(time * 16f) > 0) -2 else 0
        val pick = if (flip) Sprites.getFlipped("imp_pick") else Sprites.get("imp_pick")
        blit(c, pick, ox, oy + swing * P * scale, scale)
        if (imp.boost > 0f && sin(time * 10f) > 0) {
            dot(c, ox, oy, 1, 1, Pal.GOLD, scale = scale); dot(c, ox, oy, 14, 3, Pal.GOLD, scale = scale); dot(c, ox, oy, 2, 12, Pal.GOLD, scale = scale)
        }
    }

    fun drawCreature(c: Canvas, cr: Creature, x: Float, y: Float, scale: Float, time: Float) {
        val name = when (cr.body) { Body.ROTZAHN -> "rotzahn"; Body.MOOSSPAEHER -> "moos"; Body.SCHLACKENHAND -> "schlacke" }
        val flip = cr.facing < 0
        if (cr.state == CreatureState.VERWUNDET) {
            shadow(c, x, y + 0.3f * scale, 0.3f * scale)
            unit(c, name, x, y + 0.4f * scale, flip, scale, dimPaint)
            val z = Sprites.get("zz")
            val k = ((time * 1.2f) % 1f)
            blit(c, z, x + 0.15f, y - 0.55f - k * 0.25f, scale * 0.9f, alpha = (255 * (1f - k)).toInt())
            return
        }
        val lunge = if (cr.attackAnim > 0f) (cr.facing * 2 * P) else 0f
        val moving = cr.path.isNotEmpty()
        val bob = if (moving) (if (sin(time * 10f + cr.id) > 0) P else 0f) else (if (sin(time * 2f + cr.id) > 0.6f) P else 0f)
        shadow(c, x, y + 0.36f * scale, 0.3f * scale)
        val feet = y + 0.4f * scale - bob
        // Glut unter rasenden oder brennenden Kreaturen
        if (cr.frenzy > 0f || Aspect.GLUTPANZER in cr.aspects) {
            val col = if (cr.frenzy > 0f) Color.argb(110, 255, 60, 30) else Color.argb(90, 255, 122, 47)
            fill.color = col
            rect.set(snap(x) - 7 * P * scale, snap(y + 0.36f * scale) - 3 * P, snap(x) + 7 * P * scale, snap(y + 0.36f * scale) + 3 * P); c.drawOval(rect, fill)
        }
        val ox0 = snap(x + lunge - 8 * P * scale); val oy0 = snap(feet - 15 * P * scale)
        val k = Sprites.PALETTE['k']!!
        // Flügel hinter dem Körper
        if (Aspect.ASCHENSCHWINGEN in cr.aspects) {
            val up = if (sin(time * 9f + cr.id) > 0) 1 else 0
            val wing = col(0xFF5A2A2A); val wingL = col(0xFF8A3A30)
            for (side in 0..1) {
                val f = side == 1
                dot(c, ox0, oy0, 0, 4 - up, k, 3, 6, f, scale); dot(c, ox0, oy0, 1, 5 - up, wing, 2, 4, f, scale)
                dot(c, ox0, oy0, 1, 5 - up, wingL, 1, 1, f, scale)
            }
        }
        blit(c, if (flip) Sprites.getFlipped(name) else Sprites.get(name), ox0, oy0, scale)
        val ox = ox0; val oy = oy0
        // Augenfarbe nach Wesenszug
        cr.trait?.let { tr ->
            val eye = if (!tr.good) Sprites.PALETTE['B']!! else Sprites.PALETTE['w']!!
            val eyes = when (cr.body) { Body.ROTZAHN -> listOf(5 to 5, 9 to 5); Body.MOOSSPAEHER -> listOf(7 to 6, 9 to 6); Body.SCHLACKENHAND -> listOf(6 to 5, 9 to 5) }
            for ((ex, ey) in eyes) dot(c, ox, oy, ex, ey, eye, flip = flip, scale = scale)
        }
        for (a in cr.aspects) when (a) {
            Aspect.HORNSCHAEDEL -> {
                val bone = Sprites.PALETTE['w']!!; val boneD = Sprites.PALETTE['l']!!
                dot(c, ox, oy, 3, 0, k, 2, 3, flip, scale); dot(c, ox, oy, 11, 0, k, 2, 3, flip, scale)
                dot(c, ox, oy, 3, 1, bone, 1, 2, flip, scale); dot(c, ox, oy, 12, 1, bone, 1, 2, flip, scale)
                dot(c, ox, oy, 4, 2, boneD, 1, 1, flip, scale); dot(c, ox, oy, 11, 2, boneD, 1, 1, flip, scale)
            }
            Aspect.FLAMMENMAUL -> {
                val f = sin(time * 12f + cr.id) > 0
                dot(c, ox, oy, 6, 8, Sprites.PALETTE['o']!!, 4, 1, flip, scale)
                dot(c, ox, oy, 7, 8, if (f) Sprites.PALETTE['y']!! else Sprites.PALETTE['O']!!, 2, 1, flip, scale)
                if (f) dot(c, ox, oy, 11, 7, Sprites.PALETTE['O']!!, 1, 1, flip, scale)
            }
            Aspect.KLAUEN -> {
                val w = Sprites.PALETTE['W']!!
                dot(c, ox, oy, 15, 10, w, 1, 1, flip, scale); dot(c, ox, oy, 15, 12, w, 1, 1, flip, scale); dot(c, ox, oy, 14, 13, w, 1, 1, flip, scale)
                dot(c, ox, oy, 0, 10, w, 1, 1, flip, scale); dot(c, ox, oy, 0, 12, w, 1, 1, flip, scale)
            }
            Aspect.KETTENFAEUSTE -> {
                val sw = if (sin(time * 4f + cr.id) > 0) 1 else 0
                val m = Sprites.PALETTE['M']!!; val md = Sprites.PALETTE['m']!!
                dot(c, ox, oy, 14, 12 + sw, md, 1, 1, flip, scale)
                dot(c, ox, oy, 13, 13 + sw, k, 3, 3, flip, scale); dot(c, ox, oy, 14, 14 + sw, m, 1, 1, flip, scale)
            }
            Aspect.GLUTPANZER -> {
                val e = if (sin(time * 5f + cr.id) > 0) Sprites.PALETTE['O']!! else Sprites.PALETTE['o']!!
                dot(c, ox, oy, 5, 10, e, 1, 1, flip, scale); dot(c, ox, oy, 6, 11, e, 1, 1, flip, scale)
                dot(c, ox, oy, 10, 9, e, 1, 1, flip, scale); dot(c, ox, oy, 9, 10, e, 1, 1, flip, scale)
            }
            Aspect.ASCHENSCHWINGEN -> {}
        }
        if (cr.state == CreatureState.FUSION) {
            for (n in 0 until 6) {
                val a = time * 2.5f + n * PI.toFloat() / 3
                pixel(c, x + cos(a) * 0.5f * scale, y + sin(a) * 0.3f * scale, if (n % 2 == 0) Pal.EMBER else Pal.GOLD)
            }
        }
        if (cr.hp < cr.maxHp && scale <= 1f) bar(c, x, oy - 3 * P, 0.6f, cr.hp / cr.maxHp, Pal.GOOD)
    }

    fun drawHero(c: Canvas, h: Hero, time: Float) {
        val big = h.type == HeroType.PALADIN
        val name = when (h.type) {
            HeroType.KNAPPE -> "knappe"; HeroType.BOGEN -> "bogen"; HeroType.SCHILDRITTER -> "schild"
            HeroType.PRIESTERIN -> "priest"; HeroType.PALADIN -> "paladin"
        }
        val moving = h.blind <= 0f && h.stun <= 0f
        val bob = if (moving && sin(time * 9f + h.x * 2f) > 0) P else 0f
        val lunge = if (h.attackAnim > 0f) h.facing * 2 * P else 0f
        val flip = h.facing < 0
        shadow(c, h.x, h.y + 0.36f, if (big) 0.36f else 0.3f)
        if (big) {
            fill.color = Color.argb(50, 255, 230, 150)
            rect.set(snap(h.x) - 10 * P, snap(h.y) - 12 * P, snap(h.x) + 10 * P, snap(h.y) + 8 * P); c.drawOval(rect, fill)
        }
        val (ox, oy) = unit(c, name, h.x + lunge, h.y + 0.4f - bob, flip)
        if (h.attackAnim > 0f && h.attackAnim > 0.18f) blit(c, if (flip) Sprites.getFlipped(name) else Sprites.get(name), ox, oy, paint = flashPaint, alpha = 120)
        when {
            h.stun > 0f -> for (k in 0 until 3) {
                val a = time * 6f + k * 2.1f
                pixel(c, h.x + cos(a) * 0.3f, oy - 2 * P + sin(a) * 0.06f, Pal.GOLD)
            }
            h.blind > 0f -> {
                fill.color = Color.argb(220, 40, 28, 20)
                for (k in 0 until 3) {
                    val l = snap(h.x - 5 * P + k * 3 * P); val t = snap(oy + 2 * P + (if (sin(time * 3f + k) > 0) P else 0f))
                    c.drawRect(l, t, l + 3 * P, t + 3 * P, fill)
                }
            }
            h.confused > 0f -> {
                val a = time * 5f
                pixel(c, h.x + cos(a) * 0.18f, oy - P + sin(a) * 0.08f, Sprites.PALETTE['c']!!)
                pixel(c, h.x + cos(a + PI.toFloat()) * 0.18f, oy - P + sin(a + PI.toFloat()) * 0.08f, Sprites.PALETTE['c']!!)
            }
        }
        if (h.hp < h.type.stats.hp) bar(c, h.x, oy - 3 * P, if (big) 0.8f else 0.6f, h.hp / h.type.stats.hp, Pal.DANGER)
    }

    // ---------- Effekte und Partikel ----------

    private fun drawEffects(c: Canvas, g: Game, time: Float) {
        val alive = IdentityHashMap<Effect, Boolean>()
        for (e in g.effects) {
            alive[e] = true
            val k = 1f - e.ttl / e.maxTtl
            val a = (255 * (e.ttl / e.maxTtl)).toInt().coerceIn(0, 255)
            val first = seenEffects.put(e, true) == null
            if (first) {
                onEffect?.invoke(e.kind)
                when (e.kind) {
                    EffectKind.IMPACT -> shake = max(shake, 0.22f)
                    EffectKind.SPELL -> shake = max(shake, 0.16f)
                    else -> {}
                }
            }
            when (e.kind) {
                EffectKind.HIT -> {
                    val d = hypot(e.x2 - e.x, e.y2 - e.y)
                    if (d > 1.6f) {
                        // Geschoss: 2×2 Pixel mit Spur
                        val px = e.x + (e.x2 - e.x) * k; val py = e.y + (e.y2 - e.y) * k
                        for (s in 1..3) pixel(c, px - (e.x2 - e.x) / d * s * 2 * P, py - (e.y2 - e.y) / d * s * 2 * P, withAlpha(e.color, 200 - s * 50))
                        pixel(c, px - P / 2, py - P / 2, e.color, 2)
                    } else {
                        // Hieb: drei helle Pixelstriche
                        val ang = atan2(e.y2 - e.y, e.x2 - e.x)
                        for (s in 0 until 4) {
                            val aa = ang - 0.8f + (s + k * 3) * 0.35f
                            pixel(c, e.x2 + cos(aa) * 0.28f, e.y2 + sin(aa) * 0.28f, withAlpha(if (s % 2 == 0) Color.WHITE else e.color, a))
                        }
                    }
                }
                EffectKind.SPELL -> {
                    if (first) burst(e.x, e.y, e.color, if (e.radius > 1f) 26 else 8, e.radius * 1.6f, glow = true)
                    val rr = e.radius * (0.3f + 0.7f * k)
                    stroke.color = withAlpha(e.color, a); stroke.strokeWidth = 2 * P
                    c.drawCircle(snap(e.x), snap(e.y), snap(rr), stroke)
                    stroke.color = withAlpha(e.color, a / 3); stroke.strokeWidth = P
                    c.drawCircle(snap(e.x), snap(e.y), snap(rr * 0.7f), stroke)
                }
                EffectKind.DIG -> if (first) burst(e.x, e.y, col(0xFF8E7660), 10, 1.2f, gravity = 3f)
                EffectKind.DEATH -> {
                    if (first) burst(e.x, e.y, e.color, 14, 1.4f)
                    val gy = e.y - k * 0.6f
                    fill.color = withAlpha(e.color, a / 2)
                    c.drawRect(snap(e.x) - 3 * P, snap(gy) - 3 * P, snap(e.x) + 3 * P, snap(gy) + 3 * P, fill)
                }
                EffectKind.SLAP -> {
                    if (first) burst(e.x, e.y, Pal.GOLD, 8, 1.5f, glow = true)
                    for (m in 0 until 8) {
                        val ang = m * PI.toFloat() / 4
                        val r = 0.25f + k * 0.4f
                        pixel(c, e.x + cos(ang) * r, e.y + sin(ang) * r, withAlpha(Pal.GOLD, a))
                        pixel(c, e.x + cos(ang) * (r + 0.1f), e.y + sin(ang) * (r + 0.1f), withAlpha(Pal.GOLD, a / 2))
                    }
                    blit(c, Sprites.get("hand"), e.x - 2 * P, e.y - 0.9f - k * 0.3f, alpha = a)
                }
                EffectKind.IMPACT -> {
                    if (first) burst(e.x, e.y, col(0xFFC0A0FF), 12, 2f)
                    stroke.color = withAlpha(e.color, a); stroke.strokeWidth = (if (k < 0.5f) 2 else 1) * P
                    rect.set(snap(e.x - e.radius * k), snap(e.y - e.radius * k * 0.5f), snap(e.x + e.radius * k), snap(e.y + e.radius * k * 0.5f)); c.drawOval(rect, stroke)
                }
                EffectKind.TEXT -> {} // immer scharf über [drawTexts]
            }
        }
        seenEffects.keys.retainAll(alive.keys)
    }

    /** Schwebende Zahlen in voller Auflösung (Bildschirmkoordinaten). */
    fun drawTexts(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, ox: Float, oy: Float) {
        for (e in g.effects) {
            if (e.kind != EffectKind.TEXT) continue
            val k = 1f - e.ttl / e.maxTtl
            val a = (255 * (e.ttl / e.maxTtl)).toInt().coerceIn(0, 255)
            val sx = e.x * tile - camX + ox; val sy = (e.y - k * 0.6f) * tile - camY + oy
            sharpText.textSize = tile * (if (e.text.startsWith("+")) 0.42f else 0.38f)
            sharpText.style = Paint.Style.STROKE; sharpText.strokeWidth = tile * 0.08f; sharpText.color = withAlpha(Pal.OUTLINE, a)
            c.drawText(e.text, sx, sy, sharpText)
            sharpText.style = Paint.Style.FILL; sharpText.color = withAlpha(e.color, a)
            c.drawText(e.text, sx, sy, sharpText)
        }
    }

    private fun burst(x: Float, y: Float, color: Int, n: Int, speed: Float, gravity: Float = 0f, glow: Boolean = false) {
        repeat(n) {
            val a = Math.random().toFloat() * 2f * PI.toFloat()
            val sp = speed * (0.3f + Math.random().toFloat() * 0.7f)
            particles += Particle(x, y, cos(a) * sp, sin(a) * sp - gravity * 0.3f, 0.5f + Math.random().toFloat() * 0.4f, 0.9f, 0.04f + Math.random().toFloat() * 0.05f, color, gravity, glow)
        }
    }

    private fun updateParticles(g: Game, dt: Float, time: Float) {
        emberTimer -= dt
        if (emberTimer <= 0f) {
            emberTimer = 0.15f
            particles += Particle(
                Game.HEART_X + 0.5f + (Math.random().toFloat() - 0.5f) * 0.9f, Game.HEART_Y + 0.2f,
                (Math.random().toFloat() - 0.5f) * 0.2f, -0.5f - Math.random().toFloat() * 0.4f, 1.6f, 1.6f, 0.035f, Pal.EMBER, 0f, true,
            )
            g.creatures.firstOrNull { it.state == CreatureState.FUSION }?.let { cr ->
                particles += Particle(cr.x + (Math.random().toFloat() - 0.5f) * 0.6f, cr.y + 0.2f, 0f, -0.8f, 0.8f, 0.8f, 0.03f, col(0xFFFFB060), 0f, true)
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
            val life = p.life / p.maxLife
            // Kein Ausblenden: Pixel werden dunkler und kleiner, wie früher
            val color = if (life > 0.5f) p.color else lerpColor(p.color, Color.BLACK, (0.5f - life) * 1.2f)
            pixel(c, p.x, p.y, color, if (p.size > 0.065f && life > 0.4f) 2 else 1)
        }
    }

    // ---------- Licht ----------
    // Licht wird auf einem groben Raster berechnet, dann je Kunstpixel
    // auf feste Helligkeitsstufen gerundet und multipliziert. Das ergibt die harten Lichtbänder alter Spiele.

    private var lightBmp: Bitmap? = null
    private var lightPx = IntArray(0)
    private var cr = FloatArray(0); private var cg = FloatArray(0); private var cb = FloatArray(0)
    private val cell = 4
    private val levels = 7f
    private val mulPaint = Paint(0).apply { isFilterBitmap = false; xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) }

    private fun drawLighting(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, w: Int, h: Int, time: Float) {
        if (w <= 0 || h <= 0) return
        if (lightBmp == null || lightBmp!!.width != w || lightBmp!!.height != h) {
            lightBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            lightPx = IntArray(w * h)
        }
        val cw = w / cell + 2; val ch = h / cell + 2
        if (cr.size != cw * ch) { cr = FloatArray(cw * ch); cg = FloatArray(cw * ch); cb = FloatArray(cw * ch) }
        val p = g.dayTime / Balance.DAY_SECONDS
        val amb = when {
            g.waveActive -> 0.58f
            p < 0.25f -> 0.66f
            p < 0.6f -> 0.74f
            p < 0.85f -> 0.58f
            else -> 0.46f
        }
        // Grundlicht leicht violett; Vignette an den Rändern
        for (yy in 0 until ch) for (xx in 0 until cw) {
            val nx = (xx * cell - w / 2f) / (w / 2f); val ny = (yy * cell - h / 2f) / (h / 2f)
            val v = 1f - 0.35f * ((sqrt(nx * nx + ny * ny) - 0.75f) / 0.6f).coerceIn(0f, 1f)
            val k = yy * cw + xx
            cr[k] = amb * 0.92f * v; cg[k] = amb * 0.86f * v; cb[k] = amb * 1.0f * v
        }
        fun lightAt(wx: Float, wy: Float, r: Float, color: Int, strength: Float = 1f) {
            val sx = wx * tile - camX; val sy = wy * tile - camY; val sr = r * tile
            if (sx + sr < 0 || sy + sr < 0 || sx - sr > w || sy - sr > h) return
            val rr = Color.red(color) / 255f * 0.5f + 0.5f; val gg = Color.green(color) / 255f * 0.5f + 0.5f; val bb = Color.blue(color) / 255f * 0.5f + 0.5f
            val x0 = max(0, ((sx - sr) / cell).toInt()); val x1 = min(cw - 1, ((sx + sr) / cell).toInt() + 1)
            val y0 = max(0, ((sy - sr) / cell).toInt()); val y1 = min(ch - 1, ((sy + sr) / cell).toInt() + 1)
            for (yy in y0..y1) for (xx in x0..x1) {
                val dx = xx * cell - sx; val dy = yy * cell - sy
                val d2 = (dx * dx + dy * dy) / (sr * sr)
                if (d2 >= 1f) continue
                val f = (1f - d2) * (1f - d2) * strength * 0.9f
                val k = yy * cw + xx
                cr[k] += f * rr; cg[k] += f * gg; cb[k] += f * bb
            }
        }
        val pulse = 0.92f + 0.08f * sin(time * 2f)
        lightAt(Game.HEART_X + 0.5f, Game.HEART_Y + 0.3f, 5.5f * pulse, Pal.EMBER, 1f)
        lightAt(Game.GATE_X + 0.5f, 0.6f, 3.2f, col(0xFFFFF4C8), 0.9f)
        for (i in g.tiles.indices) {
            val x = i % Game.W; val y = i / Game.W
            when {
                g.room[i] == RoomType.TEMPEL.ordinal && hash(i, 95) % 2 == 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f + (if (sin(time * 9f + i) > 0.5f) 0.15f else 0f), col(0xFFFFC060), 0.75f)
                g.room[i] == RoomType.ALTAR.ordinal && hash(i, 98) % 3 == 0 -> lightAt(x + 0.5f, y + 0.5f, 2.2f, Pal.EMBER, 0.55f)
                g.room[i] == RoomType.FARM.ordinal && hash(i, 99) % 4 == 0 -> lightAt(x + 0.5f, y + 0.5f, 1.6f, Pal.FUNGUS, 0.4f)
                g.building[i] == BuildingType.WACHTURM.ordinal || g.building[i] == BuildingType.MAHNMAL.ordinal -> lightAt(x + 0.5f, y + 0.2f, 1.8f, Pal.VIOLET, 0.6f)
                g.building[i] >= 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f, col(0xFFFFC070), 0.6f)
                isCrystal(g, x, y, i) -> lightAt(x + 0.5f, y + 0.6f, 1.4f, Pal.VIOLET, 0.5f)
                g.digMark[i] -> lightAt(x + 0.5f, y + 0.5f, 0.9f, Pal.GOLD, 0.3f)
            }
        }
        for (hero in g.heroes) lightAt(hero.x, hero.y, 2.6f, col(0xFFFFE6A0), 0.85f)
        for (cre in g.creatures) if (cre.state == CreatureState.AKTIV || cre.state == CreatureState.FUSION)
            lightAt(cre.x, cre.y, if (Aspect.FLAMMENMAUL in cre.aspects || Aspect.GLUTPANZER in cre.aspects) 1.8f else 1.2f, if (cre.state == CreatureState.FUSION) Pal.EMBER else Pal.FUNGUS, 0.35f)
        for (imp in g.imps) lightAt(imp.x, imp.y, 1.0f, col(0xFFFFB070), 0.3f)
        for (e in g.effects) if (e.kind == EffectKind.SPELL || e.kind == EffectKind.SLAP || e.kind == EffectKind.IMPACT)
            lightAt(e.x, e.y, e.radius * 2.2f + 1f, e.color, e.ttl / e.maxTtl)

        // Je Pixel: bilinear zwischen Zellen, dann gerastert auf feste Stufen
        val inv = 1f / cell
        for (y in 0 until h) {
            val fy = y * inv; val yi = fy.toInt(); val ty = fy - yi
            val row0 = yi * cw; val row1 = min(ch - 1, yi + 1) * cw
            for (x in 0 until w) {
                val fx = x * inv; val xi = fx.toInt(); val tx = fx - xi
                val a = row0 + xi; val b = a + 1; val cc = row1 + xi; val d = cc + 1
                val thr = 0.5f
                fun q(arr: FloatArray): Int {
                    val top = arr[a] + (arr[b] - arr[a]) * tx
                    val bot = arr[cc] + (arr[d] - arr[cc]) * tx
                    val v = (top + (bot - top) * ty).coerceIn(0f, 1f)
                    return (floor(v * levels + thr) / levels * 255f).toInt().coerceIn(0, 255)
                }
                lightPx[y * w + x] = (0xFF shl 24) or (q(cr) shl 16) or (q(cg) shl 8) or q(cb)
            }
        }
        lightBmp!!.setPixels(lightPx, 0, w, 0, 0, w, h)
        c.drawBitmap(lightBmp!!, 0f, 0f, mulPaint)
    }

    /** Kerzenpositionen eines Tempelfelds (für Licht und alte Aufrufer). */
    fun candlesOf(i: Int): List<Pair<Float, Float>> = listOf(4.5f / TP to 6f / TP, 10.5f / TP to 6f / TP)
}
