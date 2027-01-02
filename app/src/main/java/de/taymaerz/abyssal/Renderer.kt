package de.taymaerz.abyssal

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
import de.taymaerz.abyssal.core.Trophy
import de.taymaerz.abyssal.core.Chief
import de.taymaerz.abyssal.core.floorOf
import de.taymaerz.abyssal.core.wallPart
import de.taymaerz.abyssal.core.afloat
import de.taymaerz.abyssal.core.grand
import de.taymaerz.abyssal.core.grandStage
import de.taymaerz.abyssal.core.GrandKind
import de.taymaerz.abyssal.core.GrandRun
import de.taymaerz.abyssal.core.GrandTraps
import de.taymaerz.abyssal.core.ferrySeats
import de.taymaerz.abyssal.core.WallPart
import de.taymaerz.abyssal.core.wallStyle
import de.taymaerz.abyssal.core.Aspect
import de.taymaerz.abyssal.core.Balance
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Creature
import de.taymaerz.abyssal.core.CreatureState
import de.taymaerz.abyssal.core.Effect
import de.taymaerz.abyssal.core.EffectKind
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.visible
import de.taymaerz.abyssal.core.bannerOf
import de.taymaerz.abyssal.core.battalionOf
import de.taymaerz.abyssal.core.formationOf
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Imp
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.ShipType
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.trinketTraderHere
import de.taymaerz.abyssal.core.trinketTraderSpot
import de.taymaerz.abyssal.core.structureMax
import de.taymaerz.abyssal.core.DefenseKind
import de.taymaerz.abyssal.core.TrapEffect
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.diggable
import de.taymaerz.abyssal.core.tone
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
        private val PLAYER_COLORS = intArrayOf(0xFF4F9BFF.toInt(), 0xFFFF5A4A.toInt(), 0xFF5FD068.toInt(), 0xFFFFD040.toInt())
        /** Farbe eines Besitzers (siehe Game.ownerAt): Spieler 1–4 blau, rot, grün, gelb; Neutrum violett. */
        fun ownerColor(o: Int): Int = if (o in PLAYER_COLORS.indices) PLAYER_COLORS[o] else 0xFFB070FF.toInt()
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

        private val PIKES = floatArrayOf(-1.1f, 1.1f, -1.7f, 1.7f, -2.3f, 2.3f)
        private const val P = 1f / TP // ein Kunstpixel in Feldeinheiten
        private fun snap(v: Float) = floor(v * TP) / TP
        private fun col(v: Long) = v.toInt()
        private fun scale(c: Int, f: Float) = Color.rgb(
            (Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))
    }

    private val fill = Paint(0).apply { isFilterBitmap = false }
    private val stroke = Paint(0).apply { isFilterBitmap = false; style = Paint.Style.STROKE; strokeCap = Paint.Cap.SQUARE; strokeJoin = Paint.Join.MITER }
    private val bmpPaint = Paint(0).apply { isFilterBitmap = false }
    private val wreckPaint = Paint(0).apply { isFilterBitmap = false;
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.45f); postConcat(ColorMatrix(floatArrayOf(0.82f, 0f, 0f, 0f, 4f, 0f, 0.78f, 0f, 0f, 4f, 0f, 0f, 0.76f, 0f, 4f, 0f, 0f, 0f, 1f, 0f))) }) }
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
    /** Geräusche zu Dingen, die nur der Renderer bemerkt: "hero", "spawn", "soul". */
    var onSound: ((String) -> Unit)? = null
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
        c.drawBitmap(Sprites.fine(bmp), null, dst, paint)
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
        return t == Tile.FLOOR || t == Tile.GATE || t == Tile.HEART || t == Tile.TREPPE || t == Tile.BRUECKE
    }

    // =====================================================================
    // Statische Ebene: Fels, Boden, Räume, Ausstattung – Pixel für Pixel
    // =====================================================================

    private var cache: Bitmap? = null
    private var cacheVersion = -1
    private var mw = 0
    private var mh = 0
    private var pix = IntArray(0)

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

    /** Was ein Feld im statischen Bild ausmacht – ändert es sich, wird das Feld (samt Nachbarn) neu gezeichnet. */
    private var sig = IntArray(0)
    private fun sigOf(g: Game, i: Int): Int =
        g.tiles[i].ordinal + 32 * (g.room[i] + 1) + 32 * 128 * (g.rivalRoom[i] + 1) + (ownerCode(g, i) shl 20) + (if (g.own(i % g.W, i / g.W)) 1 shl 30 else 0) +
            (if (g.road[i]) 1 shl 29 else 0) + (if (g.pvp != null && !g.visible(i % g.W, i / g.W)) 1 shl 28 else 0)

    private fun ownerCode(g: Game, i: Int): Int = if (g.pvp == null) 0 else when (val o = g.ownerAt(i % g.W, i / g.W)) { Game.OWNER_NONE -> 0; Game.OWNER_NEUTRUM -> 7; else -> 1 + o }

    /** Jedes Feld trägt die Farbe seines Besitzers: ein leichter Hauch auf der Fläche, eine klare Linie an der Grenze. */
    private fun ownerTint(g: Game, x: Int, y: Int) {
        val o = g.ownerAt(x, y)
        if (o == Game.OWNER_NONE) return
        val col = ownerColor(o)
        val r = Color.red(col); val gr = Color.green(col); val b = Color.blue(col)
        fun edge(nx: Int, ny: Int) = !g.inside(nx, ny) || g.ownerAt(nx, ny) != o
        val l = edge(x - 1, y); val t = edge(x, y - 1); val ri = edge(x + 1, y); val bo = edge(x, y + 1)
        for (py in 0 until TP) for (px in 0 until TP) {
            val k = (y * TP + py) * mw + x * TP + px
            val line = (l && px == 0) || (t && py == 0) || (ri && px == TP - 1) || (bo && py == TP - 1)
            val f = if (line) 0.8f else 0.13f
            val p = pix[k]
            pix[k] = Color.rgb((Color.red(p) * (1 - f) + r * f).toInt(), (Color.green(p) * (1 - f) + gr * f).toInt(), (Color.blue(p) * (1 - f) + b * f).toInt())
        }
    }

    private fun rebuild(g: Game) {
        // Die Karte ist im PvP größer als im normalen Spiel: Puffer und Bild wachsen mit.
        var full = cache == null
        if (mw != g.W * TP || mh != g.H * TP) {
            mw = g.W * TP; mh = g.H * TP
            pix = IntArray(mw * mh)
            cache = null
            full = true
        }
        val b = cache ?: Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888).also { cache = it }
        val n = g.W * g.H
        if (sig.size != n) { sig = IntArray(n) { -1 }; full = true }
        // Nur geänderte Felder neu zeichnen: Auf großen PvP-Karten wäre jedes gegrabene Feld sonst ein ganzes Bild.
        var x0 = g.W; var y0 = g.H; var x1 = -1; var y1 = -1
        val dirty = BooleanArray(n)
        var count = 0
        for (i in 0 until n) {
            val v = sigOf(g, i)
            if (v == sig[i] && !full) continue
            sig[i] = v
            val x = i % g.W; val y = i / g.W
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx !in 0 until g.W || ny !in 0 until g.H) continue
                val j = ny * g.W + nx
                if (!dirty[j]) { dirty[j] = true; count++ }
            }
            x0 = min(x0, x - 1); y0 = min(y0, y - 1); x1 = max(x1, x + 1); y1 = max(y1, y + 1)
        }
        if (count > 0) {
            x0 = x0.coerceAtLeast(0); y0 = y0.coerceAtLeast(0); x1 = x1.coerceAtMost(g.W - 1); y1 = y1.coerceAtMost(g.H - 1)
            render(g, dirty, x0, y0, x1, y1)
            b.setPixels(pix, y0 * TP * mw + x0 * TP, mw, x0 * TP, y0 * TP, (x1 - x0 + 1) * TP, (y1 - y0 + 1) * TP)
        }
        cacheVersion = g.mapVersion
    }

    /** Zeichnet die markierten Felder im Rechteck (x0, y0) … (x1, y1) neu – in derselben Reihenfolge wie das ganze Bild. */
    private fun render(g: Game, dirty: BooleanArray, x0: Int, y0: Int, x1: Int, y1: Int) {
        fun each(f: (Int, Int, Int) -> Unit) { for (y in y0..y1) for (x in x0..x1) { val i = g.idx(x, y); if (dirty[i]) f(x, y, i) } }
        each { x, y, i ->
            when (g.tiles[i]) {
                Tile.ROCK, Tile.HARD, Tile.GOLD, Tile.CRYSTAL -> rockTile(g, x, y, i)
                Tile.NISCHE -> nicheTile(g, x, y, i)
                Tile.NEUTRUM -> neutrumTile(x, y)
                Tile.TREPPE -> { floorTile(g, x, y, i); stairTile(x, y, i in g.holes, g.shafts[i]?.let { it < i } == true) }
                Tile.WASSER -> waterTile(g, x, y, i)
                Tile.BRUECKE -> { waterTile(g, x, y, i); bridgeTile(g, x, y) }
                Tile.GRENZE -> borderStoneTile(x, y, i)
                else -> floorTile(g, x, y, i)
            }
        }
        if (g.floors > 1) each { x, y, i -> depthTile(g, x, y, i) }
        biomeTint(g, dirty, x0, y0, x1, y1)
        each { x, y, i -> biomeDecor(g, x, y, i) }
        each { x, y, i ->
            if (g.room[i] >= 0 && open(g, x, y)) roomTile(g, x, y, i, RoomType.entries[g.room[i]])
            else if (g.rivalRoom[i] >= 0 && open(g, x, y)) roomTile(g, x, y, i, RoomType.entries[g.rivalRoom[i]], rival = true)
        }
        each { x, y, i -> if (g.road[i]) roadTile(g, x, y) }
        // Fremde Gebiete leicht abgedunkelt, Niemandsland fahl und rötlich: sichtbar, aber nicht deins.
        g.pvp?.let { l ->
            each { x, y, _ ->
                val zone = l.zone(x, y)
                if (zone == de.taymaerz.abyssal.core.PvpLayout.Zone.RIVAL || (zone == de.taymaerz.abyssal.core.PvpLayout.Zone.NIEMANDSLAND && !g.own(x, y))) {
                    for (py in 0 until TP) for (px in 0 until TP) {
                        val k = (y * TP + py) * mw + x * TP + px
                        val p = pix[k]
                        pix[k] = if (zone == de.taymaerz.abyssal.core.PvpLayout.Zone.RIVAL) scale(p, 0.78f)
                        else Color.rgb((Color.red(p) * 0.86f + 10).toInt().coerceAtMost(255), (Color.green(p) * 0.74f).toInt(), (Color.blue(p) * 0.72f).toInt())
                    }
                }
            }
        }
        if (g.pvp != null) each { x, y, _ -> ownerTint(g, x, y) }
        // Nebel des Krieges (PvP): Was du nicht siehst, liegt im Dunkeln.
        if (g.pvp != null) each { x, y, _ ->
            if (!g.visible(x, y)) for (py in 0 until TP) for (px in 0 until TP) {
                val k = (y * TP + py) * mw + x * TP + px
                pix[k] = scale(pix[k], 0.32f)
            }
        }
        if (g.heartX + 2 >= x0 && g.heartX - 2 <= x1 && g.heartY + 2 >= y0 && g.heartY - 2 <= y1) dais(g)
    }

    /** Brücke: Holzplanken quer über das Wasser, mit dunklen Fugen und Geländer an den Wasserseiten. */
    private fun bridgeTile(g: Game, x: Int, y: Int) {
        val plank = intArrayOf(col(0xFF6A4A2C), col(0xFF7A5634), col(0xFF5E4026)); val gap = col(0xFF2A1A10); val rail = col(0xFF3E2A18)
        fun water(xx: Int, yy: Int) = g.inside(xx, yy) && g.tiles[g.idx(xx, yy)] == Tile.WASSER
        val vertical = water(x - 1, y) || water(x + 1, y)
        for (py in 1 until TP - 1) for (px in 1 until TP - 1) {
            val along = if (vertical) py else px
            val across = if (vertical) px else py
            val c = when {
                across <= 1 || across >= TP - 2 -> rail
                along % 4 == 0 -> gap
                else -> plank[(along / 4 + x * 3 + y) % 3]
            }
            put(x * TP + px, y * TP + py, c)
        }
    }

    /** Straße: gepflasterte Steine über Gang oder Brücke. */
    /**
     * Straße: helles Kopfsteinpflaster aus runden Steinen in sandigem Fugenbett. Zu Nachbarstraßen läuft das
     * Pflaster ohne Kante durch, sonst säumt es ein dunkler Bordstein.
     */
    private fun roadTile(g: Game, x: Int, y: Int) {
        val stone = intArrayOf(col(0xFFB3A48A), col(0xFFA39478), col(0xFFC2B396)); val lit = col(0xFFD8CCB0)
        val bed = col(0xFF7A6A52); val curb = col(0xFF4A3F33)
        fun road(nx: Int, ny: Int) = g.inside(nx, ny) && g.road[g.idx(nx, ny)]
        val l = road(x - 1, y); val r = road(x + 1, y); val t = road(x, y - 1); val b = road(x, y + 1)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val edge = (!l && px == 0) || (!r && px == TP - 1) || (!t && py == 0) || (!b && py == TP - 1)
            if (edge) { put(gx, gy, curb); continue }
            // Steine 6×4 in versetzten Reihen (Weltkoordinaten: das Muster läuft über Feldgrenzen weiter)
            val row = gy / 4; val off = if (row % 2 == 0) 0 else 3
            val cx = (gx + off) / 6; val lx = (gx + off) % 6; val ly = gy % 4
            val c = when {
                ly == 3 || lx == 5 || (ly == 0 && (lx == 0 || lx == 4)) -> bed
                ly == 0 -> lit
                else -> stone[((cx * 7 + row * 13) and 0x7fffffff) % 3]
            }
            put(gx, gy, c)
        }
    }

    private fun put(gx: Int, gy: Int, c: Int) { if (gx in 0 until mw && gy in 0 until mh) pix[gy * mw + gx] = c }

    /** Nische: Fels mit einer dunklen Höhlung, die sich zum nächsten Gang hin öffnet und mit Balken gestützt ist. */
    private fun nicheTile(g: Game, x: Int, y: Int, i: Int) {
        rockTile(g, x, y, i)
        val down = open(g, x, y + 1); val up = open(g, x, y - 1); val left = open(g, x - 1, y); val right = open(g, x + 1, y)
        var x0 = 3; var x1 = TP - 4; var y0 = 3; var y1 = TP - 4
        when { down -> y1 = TP - 1; up -> y0 = 0; left -> x0 = 0; right -> x1 = TP - 1 }
        val dark = col(0xFF17110F); val back = col(0xFF2A211C); val beam = col(0xFF7A5634); val beamLit = col(0xFF9A7046); val k = Sprites.PALETTE['k']!!
        for (py in y0..y1) for (px in x0..x1) {
            val side = (px == x0 && !(left && !down && !up)) || (px == x1 && !(right && !down && !up && !left))
            val top = (py == y0 && !(up && !down)) || (py == y1 && !down)
            put(x * TP + px, y * TP + py, when {
                side || top -> if (py == y0 || px == x0) beamLit else beam
                py <= y0 + 2 -> k
                hash((x * TP + px) * 7 + y * TP + py, 21) % 9 == 0 -> back
                else -> dark
            })
        }
    }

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
        // Echte Adern: viel Gold oder ein großer Seelenkristall – lohnt sich zu graben
        if (g.tiles[i] == Tile.GOLD) {
            val gU = Sprites.PALETTE['U']!!; val gv = Sprites.PALETTE['v']!!; val gu = Sprites.PALETTE['u']!!; val gk = Sprites.PALETTE['k']!!
            for (k in 0 until 7) {
                val px = x * TP + 2 + (hash(i, 151 + k) % 11); val py = y * TP + 3 + (hash(i, 161 + k) % 9)
                put(px - 1, py, gk); put(px + 2, py, gk); put(px, py + 1, gk); put(px + 1, py + 1, gk)
                put(px, py, gU); put(px + 1, py, gu); put(px, py - 1, gv)
            }
            return
        }
        if (g.tiles[i] == Tile.CRYSTAL) {
            val cx = x * TP + 5; val base = y * TP + 12
            val cP = Sprites.PALETTE['P']!!; val cc = Sprites.PALETTE['c']!!; val ck = Sprites.PALETTE['k']!!; val cp = Sprites.PALETTE['p']!!; val cW = Sprites.PALETTE['W']!!
            for ((k, hgt) in listOf(5, 9, 6).withIndex()) {
                val sx = cx + (k - 1) * 3
                for (d in 0 until hgt) {
                    val yy = base - d
                    put(sx - 1, yy, ck); put(sx + 2, yy, ck)
                    put(sx, yy, if (d >= hgt - 2) cc else cP); put(sx + 1, yy, if (d == hgt - 1) cW else cp)
                }
                put(sx, base - hgt, ck); put(sx + 1, base - hgt, ck)
            }
            return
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
    /** Farbstich je tieferer Etage: Rot, Grün, Blau. */
    private val DEPTH = arrayOf(floatArrayOf(0.84f, 1.08f, 0.82f), floatArrayOf(0.78f, 0.98f, 1.24f), floatArrayOf(1.22f, 0.82f, 0.76f))

    /**
     * Tiefere Etagen haben ihr eigenes Gestein: Moosgrotten grün mit Polstern und Leuchtpilzen, Tropfende Hallen blau mit
     * Pfützen und Zapfen, das glühende Herz rot mit Rissen, in denen es leuchtet.
     */
    private fun depthTile(g: Game, x: Int, y: Int, i: Int) {
        val f = g.floorOf(y)
        if (f == 0) return
        val t = g.tiles[i]
        if (t == Tile.WASSER || t == Tile.BRUECKE || t == Tile.TREPPE || t == Tile.GOLD || t == Tile.CRYSTAL) return
        val floor = open(g, x, y); val tone = DEPTH[(f - 1).coerceIn(0, DEPTH.size - 1)]
        for (py in 0 until TP) for (px in 0 until TP) {
            val k = (y * TP + py) * mw + x * TP + px; val p = pix[k]
            pix[k] = Color.rgb((Color.red(p) * tone[0]).toInt().coerceAtMost(255), (Color.green(p) * tone[1]).toInt().coerceAtMost(255), (Color.blue(p) * tone[2]).toInt().coerceAtMost(255))
        }
        val gx = x * TP; val gy = y * TP; val h = hash(i, 301)
        when (f) {
            1 -> {
                val dark = col(0xFF2F4A26); val mid = col(0xFF4C7034); val hi = col(0xFF7A9C48)
                if (floor && h % 3 == 0) {
                    // Moospolster, unregelmäßig gerundet
                    val cx = 4 + (hash(i, 302) and 7); val cy = 5 + (hash(i, 303) % 7); val r = 3f + hash(i, 304) % 3
                    for (py in 0 until TP) for (px in 0 until TP) { val q = hypot((px - cx) * 0.8f, (py - cy) * 1.2f) + (hash(gx + px, gy + py) % 3) * 0.5f; if (q < r) put(gx + px, gy + py, if (q > r - 1.2f) dark else if (hash(px + gx, py) % 4 == 0) hi else mid) }
                }
                if (!floor && h % 7 == 0) {
                    // Leuchtpilze an der Wand
                    for (n in 0..1) { val cx = 3 + n * 6 + hash(i, 305 + n) % 3; val cy = 6 + hash(i, 307 + n) % 5
                        put(gx + cx, gy + cy + 2, col(0xFFC8C8A0)); put(gx + cx, gy + cy + 1, col(0xFFC8C8A0))
                        for (d in -1..1) put(gx + cx + d, gy + cy, col(0xFF7CE8C0)); put(gx + cx, gy + cy - 1, col(0xFFC8FFE8)) }
                }
            }
            2 -> {
                if (floor && h % 4 == 0) {
                    val cx = 7; val cy = 8 + hash(i, 302) % 3; val r = 4f + hash(i, 304) % 3
                    for (py in 0 until TP) for (px in 0 until TP) { val q = hypot((px - cx) * 0.75f, (py - cy) * 1.5f); if (q < r) put(gx + px, gy + py, if (q > r - 1f) col(0xFF1E2E40) else if (py == cy - 2 && px in cx - 2..cx + 1) col(0xFFB8DCEC) else col(0xFF35587A)) }
                }
                if (!floor && open(g, x, y + 1) && h % 2 == 0) for (n in 0..2) {
                    // Zapfen über dem Gang
                    val cx = 2 + n * 5 + hash(i, 305 + n) % 2; val len = 3 + hash(i, 308 + n) % 4
                    for (l in 0 until len) { put(gx + cx, gy + TP - 7 + l, col(0xFF9CB4C4)); if (l < len / 2) put(gx + cx + 1, gy + TP - 7 + l, col(0xFF5C7488)) }
                }
            }
            else -> if (h % (if (floor) 4 else 6) == 0) {
                // Riss: ein Zickzack quer durchs Feld, in der Mitte am hellsten
                var py = 4 + hash(i, 302) % 8
                for (px in 1 until TP - 1) {
                    if (px % 2 == 0) py = (py + hash(i, 310 + px) % 3 - 1).coerceIn(2, TP - 3)
                    val mid = px in 5..10
                    put(gx + px, gy + py, if (mid) col(0xFFFFD060) else col(0xFFE8662A)); put(gx + px, gy + py + 1, if (mid) col(0xFFE8662A) else col(0xFF7A2418)); put(gx + px, gy + py - 1, col(0xFF3A1410))
                }
            }
        }
    }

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

    /**
     * Biome färben Fels und Boden. Die Farbe wird zwischen den Feldmitten weich verlaufen gelassen,
     * so gehen die Biome natürlich ineinander über statt an harten Kanten.
     */
    private fun biomeTint(g: Game, dirty: BooleanArray, rx0: Int, ry0: Int, rx1: Int, ry1: Int) {
        val n = g.W * g.H
        val tr = FloatArray(n); val tg = FloatArray(n); val tb = FloatArray(n); val ta = FloatArray(n)
        for (i in 0 until n) {
            val c = g.biomeAt(i).tint
            val a = if (c == 0 || g.tiles[i] == Tile.NEUTRUM || g.tiles[i] == Tile.WASSER || g.tiles[i] == Tile.BRUECKE) 0f else 1f
            tr[i] = Color.red(c) * a; tg[i] = Color.green(c) * a; tb[i] = Color.blue(c) * a; ta[i] = a
        }
        for (gy in ry0 * TP until (ry1 + 1) * TP) {
            val fy = (gy + 0.5f) / TP - 0.5f
            val y0 = floor(fy).toInt().coerceIn(0, g.H - 1); val y1 = (y0 + 1).coerceAtMost(g.H - 1); val wy = (fy - y0).coerceIn(0f, 1f)
            for (gx in rx0 * TP until (rx1 + 1) * TP) {
                if (!dirty[(gy / TP) * g.W + gx / TP]) continue
                val fx = (gx + 0.5f) / TP - 0.5f
                val x0 = floor(fx).toInt().coerceIn(0, g.W - 1); val x1 = (x0 + 1).coerceAtMost(g.W - 1); val wx = (fx - x0).coerceIn(0f, 1f)
                val i00 = y0 * g.W + x0; val i10 = y0 * g.W + x1; val i01 = y1 * g.W + x0; val i11 = y1 * g.W + x1
                fun lerp(v: FloatArray) = (v[i00] * (1 - wx) + v[i10] * wx) * (1 - wy) + (v[i01] * (1 - wx) + v[i11] * wx) * wy
                val a = lerp(ta)
                if (a <= 0.01f) continue
                val tile = g.tiles[(gy / TP) * g.W + gx / TP]
                if (tile == Tile.NEUTRUM || tile == Tile.WASSER || tile == Tile.BRUECKE) continue
                val strength = a * (if (tile == Tile.FLOOR || tile == Tile.TREPPE) 0.2f else 0.32f)
                val p = pix[gy * mw + gx]
                val r = lerp(tr) / a; val gg = lerp(tg) / a; val bb = lerp(tb) / a
                // Farbstich: Helligkeit des Pixels bleibt, Farbe zieht zum Biom.
                val lum = (Color.red(p) * 0.3f + Color.green(p) * 0.59f + Color.blue(p) * 0.11f) / 255f
                val tintR = r * lum * 1.6f; val tintG = gg * lum * 1.6f; val tintB = bb * lum * 1.6f
                pix[gy * mw + gx] = Color.rgb(
                    (Color.red(p) + (tintR - Color.red(p)) * strength).toInt().coerceIn(0, 255),
                    (Color.green(p) + (tintG - Color.green(p)) * strength).toInt().coerceIn(0, 255),
                    (Color.blue(p) + (tintB - Color.blue(p)) * strength).toInt().coerceIn(0, 255))
            }
        }
    }

    /** Kleine Kennzeichen je Biom: Moospolster, Eisglanz, Glutrisse, Tropfsteinzapfen, Pfützen, Sandkörner. */
    private fun biomeDecor(g: Game, x: Int, y: Int, i: Int) {
        val t = g.tiles[i]
        val floor = t == Tile.FLOOR
        val rock = t == Tile.ROCK || t == Tile.HARD || t == Tile.NISCHE
        if (!floor && !rock) return
        if (g.room[i] >= 0 || g.building[i] >= 0) return
        val bx = x * TP; val by = y * TP
        when (g.biomeAt(i)) {
            de.taymaerz.abyssal.core.Biome.MOOS -> if (hash(i, 201) % 2 == 0) {
                val m1 = col(0xFF3E7A30); val m2 = col(0xFF6EA040)
                repeat(3) { k ->
                    val cx = bx + 2 + (hash(i, 202 + k) and 11); val cy = by + 3 + (hash(i, 205 + k) and 9)
                    put(cx, cy, m2); put(cx + 1, cy, m1); put(cx, cy + 1, m1)
                }
            }
            de.taymaerz.abyssal.core.Biome.EIS -> if (hash(i, 211) % 3 == 0) {
                val w = col(0xFFE8F8FF); val b = col(0xFF9AD0F0)
                val cx = bx + 3 + (hash(i, 212) and 9); val cy = by + 3 + (hash(i, 213) and 9)
                put(cx, cy, w); put(cx + 1, cy + 1, b); put(cx - 1, cy + 1, b); put(cx, cy + 2, b)
            }
            de.taymaerz.abyssal.core.Biome.HOELLE -> if (hash(i, 221) % 3 == 0) {
                val e = col(0xFFFF7020); val d = col(0xFFB02810)
                var cx = bx + 2 + (hash(i, 222) and 7); var cy = by + 4 + (hash(i, 223) and 7)
                repeat(5) { put(cx, cy, if (it % 2 == 0) e else d); cx += 1; cy += if (hash(i, 224 + it) % 2 == 0) 1 else -1 }
            }
            de.taymaerz.abyssal.core.Biome.TROPFSTEIN -> if (rock && open(g, x, y + 1) && hash(i, 231) % 2 == 0) {
                // Zapfen hängen an der Felskante über dem Gang.
                val c1 = col(0xFFD8D0C0); val c2 = col(0xFF8A8070)
                val cx = bx + 3 + (hash(i, 232) and 7)
                for (d in 0 until 4) { put(cx, by + TP - 1 + d, if (d == 0) c1 else c2); if (d < 2) put(cx + 1, by + TP - 1 + d, c2) }
            } else if (floor && hash(i, 233) % 3 == 0) {
                val c1 = col(0xFFC8C0B0); val c2 = col(0xFF7A7060)
                val cx = bx + 4 + (hash(i, 234) and 7); val base = by + 12
                for (d in 0 until 3) { put(cx, base - d, if (d == 2) c1 else c2) }
            }
            de.taymaerz.abyssal.core.Biome.TUEMPEL -> if (floor && hash(i, 241) % 2 == 0) {
                val w1 = col(0xFF2A5A70); val w2 = col(0xFF5A9AB0)
                val cx = bx + 3 + (hash(i, 242) and 7); val cy = by + 4 + (hash(i, 243) and 7)
                for (dx in 0 until 5) { put(cx + dx, cy, w1); if (dx in 1..3) put(cx + dx, cy + 1, w1) }
                put(cx + 1, cy, w2)
            }
            de.taymaerz.abyssal.core.Biome.SANDSTEIN -> if (hash(i, 251) % 2 == 0) {
                val s1 = col(0xFFE0C080); val s2 = col(0xFFA08050)
                repeat(4) { k -> put(bx + 2 + (hash(i, 252 + k) and 11), by + 2 + (hash(i, 256 + k) and 11), if (k % 2 == 0) s1 else s2) }
            }
            de.taymaerz.abyssal.core.Biome.KERN -> if (rock && hash(i, 261) % 4 == 0) {
                val v = col(0xFFC060A0)
                val cx = bx + 3 + (hash(i, 262) and 9); val cy = by + 3 + (hash(i, 263) and 9)
                put(cx, cy, v); put(cx + 1, cy, v)
            }
            de.taymaerz.abyssal.core.Biome.SEE -> if (floor && hash(i, 271) % 4 == 0) {
                put(bx + 4 + (hash(i, 272) and 7), by + 6 + (hash(i, 273) and 5), col(0xFF4A8AC0))
            }
            else -> {}
        }
    }

    /** Grenzgestein: schwarz glänzende, zackige Blöcke – unzerstörbar. */
    private fun borderStoneTile(x: Int, y: Int, i: Int) {
        val c0 = col(0xFF08070A); val c1 = col(0xFF1A1622); val c2 = col(0xFF3A3448); val glint = col(0xFF8A80A8)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val facet = ((px + hash(i, 301) % 5) / 5 + (py + hash(i, 302) % 4) / 4) % 3
            var c = when (facet) { 0 -> c0; 1 -> c1; else -> c2 }
            if ((px + py * 2 + hash(i, 303)) % 13 == 0) c = glint
            put(gx, gy, c)
        }
    }

    /** Tiefes Wasser eines Höhlensees: dunkles Blau mit hellen Wellenstrichen, Ufer heller. */
    private fun waterTile(g: Game, x: Int, y: Int, i: Int) {
        val deep = col(0xFF0E2A4A); val mid = col(0xFF16406A); val crest = col(0xFF4A86B8); val shore = col(0xFF2A5A80)
        fun water(xx: Int, yy: Int) = g.inside(xx, yy) && g.tiles[g.idx(xx, yy)].let { it == Tile.WASSER || it == Tile.BRUECKE }
        val nT = !water(x, y - 1); val nB = !water(x, y + 1); val nL = !water(x - 1, y); val nR = !water(x + 1, y)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            var c = if (noise(gx, gy, 6, 5) > 0.55f) mid else deep
            if ((gx + gy * 3) % 11 == 0 && (gy % 4 == 1)) c = crest
            if ((nT && py < 2) || (nB && py > TP - 3) || (nL && px < 2) || (nR && px > TP - 3)) c = shore
            put(gx, gy, c)
        }
    }

    /** Neutrum: blasser, glatter Grund mit Rautenmuster – hier lässt sich nichts abbauen oder bebauen. */
    private val neutrumCols = intArrayOf(col(0xFF2B3138), col(0xFF333A42), col(0xFF4A5560))
    private fun neutrumTile(x: Int, y: Int) {
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val d = (abs(px - 8) + abs(py - 8))
            val c = when {
                d == 7 -> neutrumCols[2]
                (gx + gy) % 2 == 0 && hash(gx * 37 + gy, 3) % 9 == 0 -> neutrumCols[0]
                else -> neutrumCols[1]
            }
            put(gx, gy, c)
        }
    }

    /** Treppe: Stufen, die nach unten ins Dunkel führen – hier steigen Wellen und Trupps herauf. */
    /** [hole]: das Loch einer tieferen Etage, dunkel und rot umrandet; [up]: führt hinauf, die Stufen werden nach oben breiter. */
    private fun stairTile(x: Int, y: Int, hole: Boolean = false, up: Boolean = false) {
        if (hole) {
            for (py in 0 until TP) for (px in 0 until TP) {
                val q = hypot(px - 7.5f, (py - 7.5f) * 1.15f)
                if (q < 5f) put(x * TP + px, y * TP + py, col(0xFF070406)) else if (q < 6.2f) put(x * TP + px, y * TP + py, col(0xFF5A1A20)) else if (q < 7.4f && hash(x * 31 + px, py) % 3 != 0) put(x * TP + px, y * TP + py, col(0xFF6A5644))
            }
            return
        }
        // Heller Steinrand, darin Stufen: hinab werden sie dunkler, hinauf heller.
        for (py in 0 until TP) for (px in 0 until TP) {
            val edge = px == 0 || py == 0 || px == TP - 1 || py == TP - 1
            val rim = px == 1 || py == 1 || px == TP - 2 || py == TP - 2
            val c = if (edge) col(0xFF0E0A09) else if (rim) col(if (px == 1 || py == 1) 0xFFC2AE8E else 0xFF8A7560) else {
                val step = (py - 2) / 3; val part = (py - 2) % 3
                val light = if (up) 0.55f + 0.13f * (3 - step) else 1f - 0.24f * step
                if (part == 2) col(0xFF0E0A09) else scale(if (part == 0) col(0xFFD8C6A4) else col(0xFF8E7A60), light.coerceIn(0.12f, 1.1f))
            }
            put(x * TP + px, y * TP + py, c)
        }
    }

    /** Bodenmuster der Nahrungsräume: jedes Volk legt seinen Boden anders aus. */
    private enum class Floor { PLANKS, FURROWS, TATAMI, MOSAIC, LAVA, SULFUR, ICE, MOSS, GRASS, STRAW, COBBLE, PLATES, MUD, WATER, CARPET, GRAVE, GINGER, GLOW }

    private fun floorStyle(t: RoomType): Floor? = when (t) {
        RoomType.GLUTGARTEN, RoomType.GLUTNEST -> Floor.LAVA
        RoomType.SCHWEFELBEET -> Floor.SULFUR
        RoomType.GRUFTMOOS, RoomType.WALDBEET -> Floor.MOSS
        RoomType.GRABGARTEN -> Floor.GRAVE
        RoomType.WURZELGRUBE, RoomType.KORNFELD, RoomType.WURZELGARTEN, RoomType.MAISFELD -> Floor.FURROWS
        RoomType.DATTELHAIN -> Floor.MOSAIC
        RoomType.LINSENTEICH -> Floor.MOSS
        RoomType.STERNENHAIN, RoomType.KLEEANGER, RoomType.HEILGARTEN -> Floor.GRASS
        RoomType.FROSTBEET -> Floor.ICE
        RoomType.SOMAHAIN -> Floor.MOSAIC
        RoomType.REISTERRASSE -> Floor.WATER
        RoomType.REISFELD -> Floor.TATAMI
        RoomType.PFEFFERKUCHENHAUS -> Floor.GINGER
        RoomType.TIEFENBEET -> Floor.GLOW
        RoomType.PILZKELLER, RoomType.BREZNSTUBE, RoomType.LECKERLIKUECHE -> Floor.PLANKS
        RoomType.BEERENGEHEGE, RoomType.KORNSTREU -> Floor.STRAW
        RoomType.SCHROTTBEET -> Floor.PLATES
        RoomType.STEINMOOSBANK, RoomType.KRUEMELPLATZ -> Floor.COBBLE
        RoomType.LEHMGRUBE -> Floor.MUD
        RoomType.NEKTARGARTEN -> Floor.CARPET
        else -> null
    }

    /**
     * Rissnetz: Abstand zur Grenze zwischen zwei Zellen eines verwackelten Gitters (Zellgröße [size]).
     * Klein heißt: auf einem Riss. Ergibt zusammenhängende, unregelmäßige Schollen.
     */
    private fun crackDist(gx: Int, gy: Int, size: Int, salt: Int): Float {
        val cx = Math.floorDiv(gx, size); val cy = Math.floorDiv(gy, size)
        var d1 = 1e9f; var d2 = 1e9f
        for (oy in -1..1) for (ox in -1..1) {
            val hx = hash((cx + ox) * 92837111 xor (cy + oy) * 689287499, salt) and 0x7fffffff
            val px = (cx + ox) * size + (hx % size); val py = (cy + oy) * size + ((hx / size) % size)
            val d = kotlin.math.sqrt(((gx - px) * (gx - px) + (gy - py) * (gy - py)).toFloat())
            if (d < d1) { d2 = d1; d1 = d } else if (d < d2) d2 = d
        }
        return d2 - d1
    }

    /** Ein Bodenpixel im Muster [st]; [c] ist der eingefärbte Grundboden, gx/gy die Weltpixel. */
    private fun styledFloor(st: Floor, c: Int, px: Int, py: Int, gx: Int, gy: Int): Int {
        val pal = Sprites.PALETTE
        fun h(a: Int, b: Int, salt: Int) = hash(a * 73856093 xor b * 19349663, salt) and 0x7fffffff
        return when (st) {
            Floor.PLANKS -> {
                // Dielen, vier Pixel breit, versetzte Stöße, Nagelköpfe
                val board = gy / 4
                val shade = if (h(board, gx / 16, 1) % 2 == 0) 1.06f else 0.94f
                val joint = (gx + board * 7) % 16 == 0
                when {
                    gy % 4 == 3 -> scale(c, 0.62f)
                    joint -> scale(c, 0.7f)
                    (gx + board * 7) % 16 == 1 && gy % 4 == 1 -> pal['L']!!
                    (gx * 3 + board) % 11 == 0 -> scale(c, shade * 0.9f) // Maserung
                    else -> scale(c, shade)
                }
            }
            Floor.FURROWS -> when ((gy + (gx / 8) % 2) % 4) {
                // Ackerfurchen: Kamm, Hang, Rinne
                0 -> scale(c, 1.16f); 1 -> c; 2 -> scale(c, 0.72f)
                else -> if (h(gx, gy, 2) % 9 == 0) scale(c, 1.05f) else scale(c, 0.88f)
            }
            Floor.TATAMI -> {
                // Matten von 8 × 16, im Wechsel quer und längs, dunkler Rand und Strohlinien
                val horiz = ((gx / 16) + (gy / 16)) % 2 == 0
                val mx = if (horiz) gx % 16 else gx % 8; val my = if (horiz) gy % 8 else gy % 16
                val mw = if (horiz) 16 else 8; val mh = if (horiz) 8 else 16
                val straw = lerpColor(c, col(0xFFC8B878), 0.45f)
                when {
                    mx == 0 || my == 0 || mx == mw - 1 || my == mh - 1 -> lerpColor(col(0xFF2E3A22), c, 0.3f)
                    (if (horiz) my else mx) % 2 == 0 -> scale(straw, 1.06f)
                    else -> straw
                }
            }
            Floor.MOSAIC -> {
                // Fliesen von 4 × 4 mit goldenen Fugen, zwei Farbtöne im Wechsel, Blüte je Feld
                when {
                    gx % 4 == 0 || gy % 4 == 0 -> lerpColor(c, pal['U']!!, 0.45f)
                    abs(px - 8) + abs(py - 8) == 2 -> lerpColor(c, pal['R']!!, 0.4f)
                    ((gx / 4) + (gy / 4)) % 2 == 0 -> scale(c, 1.12f)
                    else -> lerpColor(c, pal['b']!!, 0.18f)
                }
            }
            Floor.LAVA, Floor.SULFUR -> {
                // Verkohlte Schollen, dazwischen glühende Risse; die Glut ist in der Mitte der Risse am hellsten
                val d = crackDist(gx, gy, 7, 21)
                val glow = if (st == Floor.LAVA) pal['o']!! else pal['y']!!
                val glowHi = if (st == Floor.LAVA) pal['O']!! else pal['v']!!
                val dark = scale(c, 0.5f)
                when {
                    d < 0.7f -> glowHi
                    d < 1.5f -> glow
                    d < 2.3f -> lerpColor(dark, glow, 0.25f)
                    h(gx, gy, 5) % 13 == 0 -> scale(c, 0.68f)
                    else -> dark
                }
            }
            Floor.ICE -> {
                val ice = lerpColor(c, pal['j']!!, 0.42f)
                when {
                    (px - py + 32) % 9 == 0 && py < 12 -> lerpColor(ice, pal['W']!!, 0.55f) // Glanzstreifen
                    crackDist(gx, gy, 11, 23) < 0.8f -> lerpColor(ice, pal['b']!!, 0.55f) // Riss im Eis
                    h(gx, gy, 7) % 13 == 0 -> scale(ice, 1.08f)
                    else -> ice
                }
            }
            Floor.MOSS, Floor.GRASS -> {
                // Moospolster in Flecken bzw. Grashalme mit hellen Spitzen
                val blob = h(gx / 3, gy / 3, 8) % 5
                val green = lerpColor(c, if (st == Floor.MOSS) pal['z']!! else pal['h']!!, if (blob < 3) 0.5f else 0.25f)
                when {
                    st == Floor.GRASS && h(gx, gy, 9) % 6 == 0 -> lerpColor(green, pal['q']!!, 0.6f)
                    st == Floor.GRASS && h(gx, gy - 1, 9) % 6 == 0 -> scale(green, 0.75f)
                    st == Floor.MOSS && blob == 0 && h(gx, gy, 10) % 4 == 0 -> lerpColor(green, pal['Z']!!, 0.5f)
                    blob == 4 -> scale(green, 0.82f)
                    else -> green
                }
            }
            Floor.GLOW -> {
                // Tiefseeboden: dunkel, mit leuchtenden Sporen
                val deep = lerpColor(scale(c, 0.6f), pal['i']!!, 0.35f)
                when (h(gx, gy, 11) % 29) {
                    0 -> pal['j']!!
                    1 -> lerpColor(deep, pal['c']!!, 0.6f)
                    2, 3 -> scale(deep, 1.25f)
                    else -> if (h(gx / 4, gy / 4, 12) % 3 == 0) scale(deep, 0.85f) else deep
                }
            }
            Floor.STRAW -> {
                val straw = lerpColor(c, pal['U']!!, 0.28f)
                when {
                    h(gx, gy, 13) % 7 == 0 || h(gx - 1, gy + 1, 13) % 7 == 0 -> lerpColor(straw, pal['v']!!, 0.5f)
                    h(gx, gy, 14) % 9 == 0 -> scale(straw, 0.78f)
                    else -> straw
                }
            }
            Floor.COBBLE -> {
                // Pflaster: Steine von 6 × 5, versetzt, Fugen dunkel, Glanz oben links
                val row = gy / 5; val sx = (gx + (row % 2) * 3) % 6; val sy = gy % 5
                when {
                    sy == 4 || sx == 5 -> scale(c, 0.55f)
                    sx == 0 && sy == 0 -> scale(c, 1.25f)
                    sy == 0 || sx == 0 -> scale(c, 1.1f)
                    h((gx + (row % 2) * 3) / 6, row, 15) % 3 == 0 -> scale(c, 0.92f)
                    else -> c
                }
            }
            Floor.PLATES -> {
                // Blechplatten 8 × 8 mit Nieten und Rostflecken
                val mx = gx % 8; val my = gy % 8
                val metal = lerpColor(c, pal['m']!!, 0.45f)
                when {
                    mx == 7 || my == 7 -> scale(metal, 0.55f)
                    (mx == 1 || mx == 5) && (my == 1 || my == 5) -> pal['M']!!
                    my == 0 -> scale(metal, 1.18f)
                    h(gx / 2, gy / 2, 16) % 11 == 0 -> lerpColor(metal, pal['e']!!, 0.55f)
                    else -> metal
                }
            }
            Floor.MUD -> {
                // Getrockneter Lehm: Schollen mit dunklen Rissen und hellem Rand
                val d = crackDist(gx, gy, 6, 22)
                when {
                    d < 1.0f -> scale(c, 0.55f)
                    d < 1.8f -> scale(c, 1.12f)
                    h(gx, gy, 18) % 11 == 0 -> scale(c, 0.9f)
                    else -> c
                }
            }
            Floor.WATER -> {
                // Überfluteter Reisboden: Wasser mit wandernden Wellenstrichen
                val w = lerpColor(c, pal['b']!!, 0.48f)
                when {
                    gy % 4 == 0 && (gx + gy * 3) % 8 < 2 -> lerpColor(w, pal['j']!!, 0.6f)
                    gy % 4 == 2 && (gx + gy * 3 + 4) % 8 < 1 -> scale(w, 1.15f)
                    h(gx, gy, 19) % 21 == 0 -> scale(w, 0.8f)
                    else -> w
                }
            }
            Floor.CARPET -> {
                // Teppich mit Rautenmuster und Goldfaden
                val d = abs(px - 8) + abs(py - 8)
                val base = lerpColor(c, pal['r']!!, 0.35f)
                when {
                    d == 7 || d == 3 -> lerpColor(base, pal['U']!!, 0.6f)
                    d == 5 -> lerpColor(base, pal['n']!!, 0.45f)
                    d < 2 -> pal['R']!!
                    else -> base
                }
            }
            Floor.GRAVE -> {
                // Dunkle Graberde mit Knochensplittern
                val earth = lerpColor(scale(c, 0.7f), pal['t']!!, 0.3f)
                when (h(gx, gy, 20) % 31) {
                    0 -> pal['w']!!; 1 -> pal['l']!!
                    2, 3, 4 -> scale(earth, 0.8f)
                    else -> earth
                }
            }
            Floor.GINGER -> {
                // Lebkuchenplatten mit Zuckergussrand und Perlen
                val mx = gx % 8; val my = gy % 8
                val dough = lerpColor(c, pal['e']!!, 0.5f)
                when {
                    mx == 0 || my == 0 -> if ((gx + gy) % 2 == 0) pal['W']!! else pal['w']!!
                    mx == 4 && my == 4 -> pal['R']!!
                    (mx == 2 || mx == 6) && (my == 2 || my == 6) -> scale(dough, 0.8f)
                    my == 1 -> scale(dough, 1.12f)
                    else -> dough
                }
            }
        }
    }

    private fun roomTile(g: Game, x: Int, y: Int, i: Int, type: RoomType, rival: Boolean = false) {
        val works = rival || g.roomWorks(type)
        val (tint, k) = when (type) {
            RoomType.TEMPEL -> col(0xFF6A2232) to 0.55f
            RoomType.ALTAR -> col(0xFF3A1420) to 0.5f
            RoomType.FARM -> col(0xFF4A3420) to 0.6f
            else -> type.color to (if (floorStyle(type) != null) 0.58f else 0.24f)
        }
        fun same(nx: Int, ny: Int) = g.inside(nx, ny) && (if (rival) g.rivalRoom else g.room)[g.idx(nx, ny)] == type.ordinal
        val bT = !same(x, y - 1); val bB = !same(x, y + 1); val bL = !same(x - 1, y); val bR = !same(x + 1, y)
        val border = lerpColor(type.color, Color.WHITE, 0.15f)
        val borderDark = scale(type.color, 0.45f)
        for (py in 0 until TP) for (px in 0 until TP) {
            val gx = x * TP + px; val gy = y * TP + py
            val idx = gy * mw + gx
            var c = lerpColor(pix[idx], tint, k)
            if (type == RoomType.FARM && hash(gx * 17 + gy, 5) % 3 == 0) c = scale(c, 0.85f)
            floorStyle(type)?.let { st -> c = styledFloor(st, c, px, py, gx, gy) }
            if (type == RoomType.TEMPEL && (abs(px - 8) + abs(py - 8) == 5)) c = col(0xFF9A7432)
            val edge = (bT && py == 1) || (bB && py == TP - 2) || (bL && px == 1) || (bR && px == TP - 2)
            val outer = (bT && py == 0) || (bB && py == TP - 1) || (bL && px == 0) || (bR && px == TP - 1)
            if (edge && (works || ((px + py) / 2) % 2 == 0)) c = border
            else if (outer && works) c = borderDark
            pix[idx] = c
        }
    }

    private fun dais(g: Game) {
        val cx = g.heartX * TP + 8f; val cy = g.heartY * TP + 8f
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

    // =====================================================================
    // Ausstattung: Fallen, Gebäude, Raumschmuck, Tor – alles animiert
    // =====================================================================

    /** Eine Falle als Vorschau im Baumenü, auf Feld (0, 0). */
    fun drawTrapPreview(c: Canvas, t: TrapType, time: Float) = if (t.grand != null) drawGrand(c, 0, 0, t, GrandTraps.STAGES, t.faction!!.wallStyle, time) else drawTrap(c, 0, 0, t, false, time)

    private fun drawTrap(c: Canvas, x: Int, y: Int, t: TrapType, broken: Boolean, time: Float) {
        val i = y * Game.TW + x
        // Ausgelöst sieht man die Wirkung: Spieße fahren alle drei Sekunden aus, Funken und Brand flackern,
        // Nebel wabert, Ketten und Netze ziehen sich zu
        val active = !broken && when (t.effect) {
            TrapEffect.SPIKES -> ((time + rnd(i) * 3f) % 3f) < 1.1f
            TrapEffect.SPARK -> sin(time * 9f + i) > 0f
            TrapEffect.MIST -> sin(time * 1.5f + i) > 0.6f
            TrapEffect.CHAIN -> sin(time * 4f + i) > 0.7f
            TrapEffect.BURN -> sin(time * 7f + i) > 0f
            TrapEffect.SNARE -> sin(time * 3f + i) > 0.5f
            TrapEffect.PITCH -> sin(time * 2f + i) > 0.4f
            TrapEffect.FROST -> sin(time * 2.5f + i) > 0.5f
            TrapEffect.GRAND -> false
        }
        val own = "t_" + t.name.lowercase()
        // Jede Fraktionsfalle hat ihr eigenes Bild; die allgemeinen nutzen eines von sechs Bildern je Wirkung.
        val name = if (Sprites.has(own)) (if (active && Sprites.has(own + "_a")) own + "_a" else own) else when (t.effect) {
            TrapEffect.SPIKES -> if (active) "spiess" else "spiess2"
            TrapEffect.SPARK -> if (active) "funken" else "funken#cool"
            TrapEffect.MIST -> if (active) "nebel#hot" else "nebel"
            TrapEffect.CHAIN -> if (active) "ketten#hot" else "ketten"
            TrapEffect.BURN -> if (active) "funken#hot" else "funken"
            TrapEffect.SNARE -> if (active) "ketten#cool" else "ketten"
            TrapEffect.PITCH -> if (active) "nebel#cool" else "nebel"
            TrapEffect.FROST -> if (active) "funken#cool" else "nebel#cool"
            TrapEffect.GRAND -> "spiess2"
        }
        blit(c, Sprites.get(name), x.toFloat(), y.toFloat(), paint = if (broken) dimPaint else bmpPaint)
        if (broken) {
            val red = Pal.DANGER; val k = Sprites.PALETTE['k']!!
            for (n in 4..11) { dot(c, x.toFloat(), y.toFloat(), n, n + 1, k); dot(c, x.toFloat(), y.toFloat(), 15 - n, n + 1, k) }
            for (n in 4..11) { dot(c, x.toFloat(), y.toFloat(), n, n, red); dot(c, x.toFloat(), y.toFloat(), 15 - n, n, red) }
        }
    }

    /**
     * Großfalle in Ruhe: Rahmen im Baustil der Fraktion, darin das Leitbild. Im Aufbau wächst sie über drei Stufen:
     * Baustelle, Gerüst, fast fertig.
     */
    private fun drawGrand(c: Canvas, x: Int, y: Int, t: TrapType, stage: Int, st: de.taymaerz.abyssal.core.WallStyle, time: Float) {
        val ox = x.toFloat(); val oy = y.toFloat(); val k = Sprites.PALETTE['k']!!
        fun px(dx: Int, dy: Int, w: Int, h: Int, col: Int) = dot(c, ox, oy, dx, dy, col, w, h)
        val name = "t_" + t.name.lowercase()
        // Grundplatte
        px(-1, 13, 18, 4, k); px(0, 14, 16, 2, st.dark); for (n in 0..3) px(n * 4, 14, 3, 1, st.color)
        if (stage <= 0) { // Baustelle: Bretter und Schutt
            px(2, 10, 9, 2, st.color); px(4, 8, 8, 2, st.dark); px(11, 11, 3, 2, st.accent); return
        }
        val full = stage >= GrandTraps.STAGES
        when (t.grand!!.kind) {
            GrandKind.STURZ, GrandKind.PENDEL -> { // Galgen
                px(-1, -5, 3, 20, k); px(0, -4, 1, 18, st.color); px(14, -5, 3, 20, k); px(15, -4, 1, 18, st.color)
                if (stage >= 2) { px(-1, -7, 18, 3, k); px(0, -6, 16, 1, st.accent) }
            }
            GrandKind.ROLLE -> { px(-1, 8, 3, 7, k); px(0, 9, 1, 5, st.color); px(14, 8, 3, 7, k); px(15, 9, 1, 5, st.color) }
            else -> { px(-1, 10, 3, 5, k); px(0, 11, 1, 3, st.accent); px(14, 10, 3, 5, k); px(15, 11, 1, 3, st.accent) }
        }
        if (stage == 1) { px(4, 9, 8, 1, st.color); px(5, 11, 6, 1, st.dark); return }
        val up = if (t.grand!!.kind == GrandKind.STURZ) -2 else if (t.grand!!.kind == GrandKind.PENDEL) -1 else -1
        // Fertig wippt sie ungeduldig; unfertig steht sie blass im Gerüst.
        val bob = if (full && sin(time * 2.6f + x * 1.7f + y) > 0.6f) 1 else 0
        blit(c, Sprites.get(name), ox, oy + (up - bob) * P, paint = if (full) bmpPaint else dimPaint)
        if (!full) { px(1, 3, 1, 11, st.accent); px(14, 3, 1, 11, st.accent); px(1, 8, 14, 1, st.accent) }
    }

    /** Eine Großfalle in Bewegung. */
    private fun drawGrandRun(c: Canvas, r: GrandRun) {
        val bmp = Sprites.get("t_" + r.type.name.lowercase())
        val col = r.plan.damage.color
        fun at(x: Float, y: Float, s: Float, turn: Int = 0, alpha: Int = 255) {
            c.save()
            if (turn != 0) c.rotate(turn * 90f, x, y)
            blit(c, bmp, x - 0.5f * s, y - 0.5f * s, s, alpha = alpha)
            c.restore()
        }
        when (r.plan.kind) {
            GrandKind.ROLLE -> {
                shadow(c, r.x, r.y + 0.55f, 0.8f)
                for (n in 1..3) { fill.color = col; fill.alpha = 150 - n * 40; val d = n * 0.45f; c.drawRect(r.x - r.dx * d - 2 * P, r.y - r.dy * d + 0.4f - (n % 2) * 3 * P, r.x - r.dx * d + 2 * P, r.y - r.dy * d + 0.4f + 2 * P, fill); fill.alpha = 255 }
                // Hüpft über die Fugen
                at(r.x, r.y - kotlin.math.abs(sin(r.t * 9f)) * 0.15f, 1.75f, (r.t * 7f).toInt() * (if (r.dx < 0) -1 else 1))
            }
            GrandKind.PENDEL -> {
                val a = sin(r.t * PI.toFloat() / 0.75f) * 1.15f
                val hx = r.x0; val hy = r.y0 - 1.7f; val bx = hx + sin(a) * 2f; val by = hy + kotlin.math.cos(a) * 1.75f
                fill.color = Sprites.PALETTE['k']!!
                for (n in 0..14) { val f = n / 14f; val lx = snap(hx + (bx - hx) * f); val ly = snap(hy + (by - hy) * f); c.drawRect(lx - P, ly - P, lx + P, ly + P, fill) }
                shadow(c, bx, r.y0 + 0.5f, 0.7f); at(bx, by, 1.6f)
            }
            GrandKind.STURZ -> {
                val f = (r.t / 0.45f).coerceAtMost(1f)
                shadow(c, r.x, r.y + 0.5f, 0.3f + f * 0.9f)
                at(r.x, r.y - 0.4f - (1f - f * f) * 4f + (if (r.t in 0.45f..0.6f) 0.1f else 0f), 2.4f, alpha = if (r.t > 1.3f) ((1.6f - r.t) / 0.3f * 255).toInt().coerceIn(0, 255) else 255)
            }
            GrandKind.AUSBRUCH -> {
                at(r.x, r.y - 0.35f - kotlin.math.abs(sin(r.t * 6f)) * 0.2f, 1.7f)
                for (n in 0..13) {
                    val u = (r.t * 1.3f + n * 0.157f) % 1f; val ang = n * 2.4f; val d = u * 2.1f
                    val sx = snap(r.x + kotlin.math.cos(ang) * d); val sy = snap(r.y + sin(ang) * d * 0.7f - sin(u * PI.toFloat()) * 1.5f)
                    fill.color = if (n % 3 == 0) Color.WHITE else if (n % 3 == 1) col else scale(col, 0.7f)
                    val z = (if (n % 2 == 0) 3 else 2) * P; c.drawRect(sx, sy, sx + z, sy + z, fill)
                }
            }
            GrandKind.MEUTE -> for (n in 0..6) {
                val ang = r.t * (1.6f + n * 0.13f) + n * 0.9f; val d = (r.t * 2f).coerceAtMost(1f) * (1.4f + (n % 3) * 1.1f)
                val hop = kotlin.math.abs(sin(r.t * 11f + n)) * 0.22f
                val mx = r.x + kotlin.math.cos(ang) * d; val my = r.y + sin(ang) * d * 0.75f
                shadow(c, mx, my + 0.3f, 0.35f); at(mx, my - hop, 0.9f)
            }
            GrandKind.FLUT -> {
                at(r.x, r.y - 0.5f - (if (r.t < 0.25f) r.t * 3f else 0.75f * (1f - ((r.t - 0.25f) / 0.6f).coerceAtMost(1f))), 2f)
                val u = (r.t / 0.7f).coerceAtMost(1f) * 3f
                for (n in 0..23) { val ang = n * 0.2618f; val sx = snap(r.x + kotlin.math.cos(ang) * u); val sy = snap(r.y + sin(ang) * u * 0.8f)
                    fill.color = if (n % 2 == 0) col else Color.WHITE; fill.alpha = ((1f - r.t / 1.4f) * 255).toInt().coerceIn(0, 255); c.drawRect(sx - 2 * P, sy - 2 * P, sx + 2 * P, sy + 2 * P, fill); fill.alpha = 255 }
            }
            GrandKind.KOEDER -> {
                val snap = r.t >= 2f
                if (!snap) for (n in 0..11) { // Funken strömen zum Köder
                    val u = 1f - (r.t * 0.8f + n * 0.083f) % 1f; val ang = n * 0.5236f + r.t; val sx = snap(r.x + kotlin.math.cos(ang) * u * 3.2f); val sy = snap(r.y + sin(ang) * u * 2.6f)
                    fill.color = if (n % 2 == 0) Pal.GOLD else col; c.drawRect(sx, sy, sx + 2 * P, sy + 2 * P, fill)
                }
                at(r.x, r.y - 0.2f, if (snap) 2.3f else 1.2f + (if (sin(r.t * 10f) > 0f) 0.1f else 0f))
                if (snap) { // Zähne
                    val open = ((r.t - 2f) / 0.2f).coerceAtMost(1f); val k = Sprites.PALETTE['k']!!
                    for (n in -4..4) { val tx = snap(r.x + n * 0.25f); val gap = 1.3f - open * 0.85f
                        fill.color = k; c.drawRect(tx - 2 * P, r.y - gap - 5 * P, tx + 2 * P, r.y - gap + P, fill); c.drawRect(tx - 2 * P, r.y + gap - P, tx + 2 * P, r.y + gap + 5 * P, fill)
                        fill.color = 0xFFE8E4D8.toInt(); c.drawRect(tx - P, r.y - gap - 4 * P, tx + P, r.y - gap, fill); c.drawRect(tx - P, r.y + gap, tx + P, r.y + gap + 4 * P, fill) }
                }
            }
        }
    }

    private fun Game.wallStyleAt(i: Int): Boolean = BuildingType.entries[building[i]].engine.let { it == de.taymaerz.abyssal.core.Engine.WALL || it == de.taymaerz.abyssal.core.Engine.GATEHOUSE }

    /** Wehrgang und Anbau eines Mauerfelds im Baustil der Fraktion, dazu angelehnte Sturmleitern. */
    private fun drawWallWork(c: Canvas, g: Game, x: Int, y: Int, i: Int, time: Float) {
        val st = g.faction.wallStyle; val k = Sprites.PALETTE['k']!!
        val ox = x.toFloat(); val oy = y.toFloat()
        fun px(dx: Int, dy: Int, w: Int, h: Int, col: Int) = dot(c, ox, oy, dx, dy, col, w, h)
        fun box(dx: Int, dy: Int, w: Int, h: Int, col: Int) { px(dx - 1, dy - 1, w + 2, h + 2, k); px(dx, dy, w, h, col) }
        val part = g.wallPart(i)
        if (part?.tower == true) {
            // Turm: eigener Schaft je Baustil, darauf die Plattform mit dem Geschütz
            box(2, -7, 12, 21, st.color)
            px(2, -7, 2, 21, lerpColor(st.color, Color.WHITE, 0.25f)); px(11, -7, 3, 21, st.dark)
            when (st) {
                de.taymaerz.abyssal.core.WallStyle.HOLZ -> for (n in 0..2) px(2, -3 + n * 6, 12, 1, st.dark)
                de.taymaerz.abyssal.core.WallStyle.STEIN -> for (n in 0..4) { px(2, -4 + n * 4, 12, 1, st.dark); px(if (n % 2 == 0) 6 else 9, -4 + n * 4, 1, 4, st.dark) }
                de.taymaerz.abyssal.core.WallStyle.KNOCHEN -> for (n in 0..3) { px(4, -3 + n * 4, 8, 1, st.dark); px(7, -4 + n * 4, 2, 3, st.accent) }
                de.taymaerz.abyssal.core.WallStyle.GLUT -> for (n in 0..3) px(4 + (n * 3) % 7, -4 + n * 4, 2, 2, if (sin(time * 4f + n) > 0f) st.accent else st.dark)
                de.taymaerz.abyssal.core.WallStyle.LEBEND -> for (n in 0..3) { px(3 + (n * 5) % 8, -4 + n * 4, 3, 2, st.accent); px(1, -2 + n * 5, 2, 1, st.accent) }
                de.taymaerz.abyssal.core.WallStyle.MECHANIK -> { val f = ((time * 4f).toInt() and 1); px(5, 0, 6, 6, st.dark); px(6 + f, 1, 4 - f, 4, st.accent); px(4 + f, 2, 1, 2, st.accent); px(11 - f, 2, 1, 2, st.accent) }
            }
            px(6, 9, 4, 5, k)
            box(0, -11, 16, 3, st.color); for (n in 0..3) box(n * 4 + 1, -14, 2, 3, st.accent)
            if (part == de.taymaerz.abyssal.core.WallPart.BALLISTENTURM) {
                px(7, -19, 2, 8, 0xFF6A4A2C.toInt()); px(1, -18, 14, 2, 0xFF8A6236.toInt()); px(1, -17, 1, 4, 0xFFE8DCC2.toInt()); px(14, -17, 1, 4, 0xFFE8DCC2.toInt()); px(7, -21, 2, 3, 0xFFD0D4DC.toInt())
            } else {
                val up = g.creatures.any { it.post == i && it.attackAnim > 0f }
                px(3, -16, 10, 2, 0xFF6A4A2C.toInt()); px(7, if (up) -25 else -20, 2, if (up) 10 else 6, 0xFF8A6236.toInt()); box(6, if (up) -28 else -22, 4, 3, 0xFFA09888.toInt())
            }
        } else {
            // Zinnen im Baustil
            for (n in 0..3) { px(n * 4, -1, 3, 3, k); px(n * 4, 0, 2, 2, if (n % 2 == 0) st.accent else st.color) }
            when (part) {
                de.taymaerz.abyssal.core.WallPart.HURDE -> { box(-1, -9, 18, 3, st.dark); px(-1, -9, 18, 1, st.accent); px(1, -6, 1, 6, st.dark); px(14, -6, 1, 6, st.dark) }
                de.taymaerz.abyssal.core.WallPart.STACHELN -> for (n in 0..4) { px(1 + n * 3, 13, 1, 4, 0xFFD0D4DC.toInt()); px(1 + n * 3, 17, 1, 1, 0xFFFFFFFF.toInt()) }
                de.taymaerz.abyssal.core.WallPart.BANNER -> { px(7, -13, 1, 13, 0xFF6A4A2C.toInt()); val f = if (sin(time * 5f + x) > 0f) 1 else 0; box(8, -13, 6 + f, 6, g.faction.color); px(10, -11, 2, 2, g.faction.accent) }
                de.taymaerz.abyssal.core.WallPart.PECHNASE -> { box(4, 5, 8, 5, st.dark); px(5, 10, 2, 2, 0xFF1A1210.toInt()); px(9, 10, 2, 2 + ((time * 2f).toInt() and 1), 0xFF1A1210.toInt()); px(5, 5, 6, 1, if (sin(time * 6f) > 0f) 0xFFFF9030.toInt() else 0xFF8A4020.toInt()) }
                WallPart.FALLBEIL, WallPart.PFEILSCHLITZ -> { box(3, 3, 10, 10, st.dark); drawNichePart(c, x, y, part, time) }
                else -> {}
            }
        }
        if (g.ladders.containsKey(i)) {
            for (n in 0..5) px(5, -3 + n * 4, 6, 1, 0xFFC89858.toInt())
            px(4, -4, 1, 25, 0xFF8A6236.toInt()); px(11, -4, 1, 25, 0xFF8A6236.toInt())
        }
    }

    /** Was in einer Nische oder Schießscharte steckt. */
    private fun drawNichePart(c: Canvas, x: Int, y: Int, part: WallPart, time: Float) {
        val ox = x.toFloat(); val oy = y.toFloat(); val k = Sprites.PALETTE['k']!!
        fun px(dx: Int, dy: Int, w: Int, h: Int, col: Int) = dot(c, ox, oy, dx, dy, col, w, h)
        val steel = 0xFFD0D4DC.toInt(); val iron = 0xFF8A90A0.toInt(); val wood = 0xFF8A6236.toInt(); val white = 0xFFFFFFFF.toInt()
        when (part) {
            WallPart.STACHELN -> { val out = if (((time * 0.7f + x * 0.3f) % 1f) < 0.4f) 2 else 0
                for (n in 0..3) { px(4 + n * 2 + n / 2, 5, 1, 6 + out, iron); px(4 + n * 2 + n / 2, 10 + out, 1, 2, white) } }
            WallPart.PECHNASE -> { px(4, 5, 8, 6, k); px(5, 5, 6, 5, 0xFF4A4650.toInt()); px(5, 5, 6, 1, if (sin(time * 6f) > 0f) 0xFFFF9030.toInt() else 0xFF2A1A14.toInt())
                px(7, 10, 2, 2 + ((time * 2f).toInt() and 1), 0xFF1A1210.toInt()); px(3, 6, 1, 2, iron); px(12, 6, 1, 2, iron) }
            WallPart.FALLBEIL -> { val drop = if (((time * 0.4f + y * 0.37f) % 1f) < 0.12f) 5 else 0
                px(4, 3, 1, 11, wood); px(11, 3, 1, 11, wood); px(5, 4 + drop, 6, 3, iron); px(5, 7 + drop, 6, 1, steel); px(6, 8 + drop, 5, 1, steel); px(8, 9 + drop, 3, 1, white) }
            WallPart.PFEILSCHLITZ -> { px(7, 4, 2, 8, k); px(5, 7, 6, 2, k); px(7, 7, 2, 1, steel); px(7, 8, 2, 1, 0xFFC04040.toInt())
                // Zwei Augen blinzeln aus dem Dunkel
                if ((time + x) % 4f > 0.3f) { px(6, 5, 1, 1, 0xFFFFE070.toInt()); px(9, 5, 1, 1, 0xFFFFE070.toInt()) } }
            else -> {}
        }
    }

    /**
     * Nachts blinzelt etwas aus dem Fels neben den Gängen. Kommt jemand auf drei Felder heran, ist es weg:
     * die Ahnung zählt, nicht der Anblick (docs/stil.md).
     */
    internal fun drawWatchers(c: Canvas, g: Game, time: Float, tx0: Int, ty0: Int, tx1: Int, ty1: Int): Int {
        var seen = 0
        for (y in max(1, ty0)..min(g.H - 2, ty1)) for (x in max(1, tx0)..min(g.W - 2, tx1)) {
            val i = g.idx(x, y)
            if (g.tiles[i] != Tile.ROCK || !g.visible(x, y)) continue
            val t = time / 6f + (i * 37 % 100) / 100f; val phase = t - floor(t)
            if ((i * 7919 + t.toInt() * 104729 and 0x7fffffff) % 41 != 0 || phase > 0.75f) continue
            if (listOf(i - 1, i + 1, i - g.W, i + g.W).none { g.tiles[it] == Tile.FLOOR }) continue
            if (g.creatures.any { abs(it.x - x) < 3.5f && abs(it.y - y) < 3.5f } || g.heroes.any { abs(it.x - x) < 3.5f && abs(it.y - y) < 3.5f }) continue
            seen++
            if (phase % 0.25f > 0.225f) continue
            val left = x + 0.5f - 4 * P; val top = y + 0.45f
            when (g.faction.tone) {
                de.taymaerz.abyssal.core.Tone.NIEDLICH -> for (e in 0..1) { pixel(c, left + e * 5 * P, top, 0xFFFFFFFF.toInt(), 3); pixel(c, left + (e * 5 + 1) * P, top + P, 0xFF140C0A.toInt(), 2) }
                // Drei, und nicht auf einer Höhe: Ein Gesicht soll es gerade nicht ergeben.
                de.taymaerz.abyssal.core.Tone.KOSMISCH -> { pixel(c, left, top, 0xFF8CE8D8.toInt(), 2); pixel(c, left + 4 * P, top - 3 * P, 0xFF8CE8D8.toInt()); pixel(c, left + 6 * P, top + 2 * P, 0xFF8CE8D8.toInt(), 2) }
                de.taymaerz.abyssal.core.Tone.ANZIEHEND -> for (e in 0..1) { pixel(c, left + e * 5 * P, top, 0xFFFF7AA8.toInt(), 2); pixel(c, left + (e * 5 + 2) * P, top, 0xFFFF7AA8.toInt()) }
                de.taymaerz.abyssal.core.Tone.VERTRAUT -> for (e in 0..1) pixel(c, left + e * 4 * P, top, 0xFFFFE45A.toInt(), 1)
                de.taymaerz.abyssal.core.Tone.GRAUSAM -> for (e in 0..1) { pixel(c, left + e * 5 * P, top, 0xFFD8483A.toInt(), 2); pixel(c, left + e * 6 * P, top - P, 0xFFD8483A.toInt()) }
            }
        }
        return seen
    }

    /** Pflöcke oder Krokodil im Graben, dazu die Erde, die schon drinliegt. */
    private fun drawMoatWork(c: Canvas, g: Game, x: Int, y: Int, i: Int, time: Float) {
        val ox = x.toFloat(); val oy = y.toFloat(); val k = Sprites.PALETTE['k']!!
        fun px(dx: Int, dy: Int, w: Int, h: Int, col: Int) = dot(c, ox, oy, dx, dy, col, w, h)
        when (g.wallPart(i)) {
            WallPart.PFLOECKE -> for (n in 0..3) { val dy = if (n % 2 == 0) 6 else 8
                px(1 + n * 4, dy, 3, 6, k); px(2 + n * 4, dy + 1, 1, 5, 0xFFB08850.toInt()); px(2 + n * 4, dy, 1, 1, 0xFFF0E0B0.toInt()); px(1 + n * 4, dy + 5, 3, 1, 0xFF9CD0F0.toInt()) }
            WallPart.KROKODIL -> { val s = ((sin(time * 0.6f + i) + 1f) * 1.5f).toInt(); val open = (time + i) % 5f < 0.5f
                val gr = 0xFF5A8A3A.toInt(); val hi = 0xFF86B850.toInt()
                px(1 + s, 8, 12, 5, k); px(2 + s, 9, 10, 3, gr); px(2 + s, 9, 10, 1, hi)
                px(3 + s, 7, 3, 3, k); px(4 + s, 8, 1, 1, 0xFFFFE070.toInt()); for (n in 0..2) px(7 + s + n * 2, 12, 1, 1, 0xFFFFFFFF.toInt())
                if (open) { px(6 + s, 5, 7, 3, k); px(7 + s, 6, 5, 1, hi); px(7 + s, 7, 5, 1, 0xFFC05060.toInt()) } }
            else -> {}
        }
        val full = 1f - g.structureHp[i] / g.structureMax(i).coerceAtLeast(1f)
        if (full > 0.02f) {
            val h = (full * 6f).toInt() + 1
            for (n in 0..4) { val w = 2 + hash(i + n, 71) % 3; px(1 + n * 3, 15 - h + hash(i + n, 72) % 2, w, h, if (n % 2 == 0) 0xFF7A5C40.toInt() else 0xFF96724E.toInt()) }
        }
        if (g.fillMark[i]) { val b = if (sin(time * 5f) > 0f) 1 else 0; px(7, 1 + b, 2, 6, 0xFF8A6236.toInt()); px(6, 6 + b, 4, 3, 0xFFD0D4DC.toInt()); px(7, 9 + b, 2, 1, 0xFFD0D4DC.toInt()) }
    }

    /** Rammbock und Belagerungsturm, je Baustil anders; der Turm lässt beim Andocken seine Brücke fallen. */
    private fun drawSiegeEngine(c: Canvas, h: Hero, time: Float) {
        val st = h.siegeStyle.wallStyle; val k = Sprites.PALETTE['k']!!
        val roll = if (h.docked < 0) ((time * 5f).toInt() and 1) else 0
        val ox = snap(h.x - 0.5f); val oy = snap(h.y - 0.5f) + roll * P
        fun px(dx: Int, dy: Int, w: Int, hh: Int, col: Int) = dot(c, ox, oy, dx, dy, col, w, hh)
        fun box(dx: Int, dy: Int, w: Int, hh: Int, col: Int) { px(dx - 1, dy - 1, w + 2, hh + 2, k); px(dx, dy, w, hh, col) }
        fun wheel(dx: Int, dy: Int) { box(dx, dy, 4, 4, 0xFF6A4A2C.toInt()); px(dx + 1 + ((time * 6f).toInt() and 1), dy + 1, 1, 2, 0xFFD8B070.toInt()) }
        shadow(c, h.x, h.y + 0.45f, 0.5f)
        if (h.gear == de.taymaerz.abyssal.core.SiegeGear.RAMME) {
            val push = if (h.attackAnim > 0f) 4 else 0; val dir = if (h.facing >= 0) 1 else -1
            val bx = if (dir > 0) push else -push
            box(-1 + bx, 7, 18, 3, 0xFF8A6236.toInt()); box((if (dir > 0) 17 else -4) + bx, 6, 3, 5, st.accent)
            for (n in 0..3) px(1 + n * 4, 1, 1, 7, 0xFF6A4A2C.toInt())
            box(-1, -3, 18, 4, st.color); px(-1, -3, 18, 1, st.accent); for (n in 0..4) px(1 + n * 4, -1, 1, 2, st.dark)
            wheel(1, 11); wheel(11, 11)
        } else {
            box(1, -20, 14, 32, st.color); px(1, -20, 3, 32, lerpColor(st.color, Color.WHITE, 0.2f)); px(12, -20, 3, 32, st.dark)
            for (n in 0..3) px(1, -14 + n * 7, 14, 1, st.dark)
            when (st) {
                de.taymaerz.abyssal.core.WallStyle.HOLZ -> for (n in 0..3) { px(3 + n * 2, -12 + n * 2, 2, 1, st.dark); px(4, -5 + n * 4, 7, 1, st.dark) }
                de.taymaerz.abyssal.core.WallStyle.STEIN -> { box(4, -9, 8, 9, h.siegeStyle.color); px(7, -8, 2, 7, h.siegeStyle.accent); px(5, -6, 6, 2, h.siegeStyle.accent) }
                de.taymaerz.abyssal.core.WallStyle.KNOCHEN -> { for (n in 0..4) px(3, -12 + n * 4, 10, 2, st.accent); box(5, -19, 6, 5, 0xFFE8E0CC.toInt()); px(6, -18, 1, 2, k); px(9, -18, 1, 2, k) }
                de.taymaerz.abyssal.core.WallStyle.GLUT -> { for (n in 0..4) px(3 + (n * 4) % 9, -12 + n * 4, 2, 2, if (sin(time * 5f + n) > 0f) st.accent else st.dark); px(2, -25, 2, 4, st.accent); px(12, -25, 2, 4, st.accent) }
                de.taymaerz.abyssal.core.WallStyle.LEBEND -> { box(-3, -26, 22, 6, h.siegeStyle.color); px(0, -24, 3, 2, h.siegeStyle.accent); px(8, -25, 3, 2, h.siegeStyle.accent); px(14, -23, 3, 2, h.siegeStyle.accent) }
                de.taymaerz.abyssal.core.WallStyle.MECHANIK -> { val f = ((time * 6f).toInt() and 1); box(4, -8, 8, 8, st.dark); px(5 + f, -7, 6 - f, 6, st.accent); px(12, -28, 3, 7, st.dark); px(12 + f, -31 - f, 2, 2, 0xAAE0E0E0.toInt()) }
            }
            if (st != de.taymaerz.abyssal.core.WallStyle.LEBEND) for (n in 0..3) box(1 + n * 4, -23, 2, 3, st.accent)
            // Brücke: hochgeklappt oder auf der Mauer
            if (h.docked >= 0) { val d = if (h.facing >= 0) 1 else -1; if (d > 0) box(15, -14, 14, 2, 0xFF8A6236.toInt()) else box(-13, -14, 14, 2, 0xFF8A6236.toInt()) }
            else box(3, -18, 10, 3, 0xFF8A6236.toInt())
            wheel(0, 11); wheel(12, 11)
        }
        // Lebensbalken
        val f = (h.hp / h.maxHp).coerceIn(0f, 1f); val top = if (h.gear == de.taymaerz.abyssal.core.SiegeGear.RAMME) -7 else -34
        px(1, top, 14, 2, k); px(1, top, (14 * f).toInt().coerceAtLeast(1), 2, Pal.DANGER)
    }

    /** Risse in einem beschädigten Bauwerk: erst zwei, ab einem Drittel Leben vier. */
    /** Ein Winkel wie auf einem Ärmel, die Farbe zeigt den Rang: Bronze, Silber, Gold und Violett für Türme, die schon viele Wellen gesehen haben. */
    private fun drawVeteran(c: Canvas, x: Int, y: Int, rank: Int) {
        val light = when (rank) { 1 -> col(0xFFD08A4A); 2 -> col(0xFFDCE2EA); 3 -> col(0xFFFFD860); else -> col(0xFFD8A0FF) }
        val ox = x.toFloat(); val oy = y.toFloat()
        // Je Spalte zwei Pixel hoch, schwarz umrandet, in der Ecke: So bleibt der Bau selbst frei.
        for (k in 0..4) dot(c, ox, oy, 11 + k, 11 + (if (k < 3) k else 4 - k) - 1, Color.BLACK, 1, 4)
        dot(c, ox, oy, 10, 11, Color.BLACK, 1, 2); dot(c, ox, oy, 16, 11, Color.BLACK, 1, 2)
        for (k in 0..4) dot(c, ox, oy, 11 + k, 11 + (if (k < 3) k else 4 - k), light, 1, 2)
    }

    private fun drawCracks(c: Canvas, x: Int, y: Int, severe: Boolean) {
        val k = Sprites.PALETTE['k']!!
        dot(c, x.toFloat(), y.toFloat(), 7, 9, Pal.BG0); dot(c, x.toFloat(), y.toFloat(), 8, 10, k)
        dot(c, x.toFloat(), y.toFloat(), 8, 11, Pal.BG0); dot(c, x.toFloat(), y.toFloat(), 9, 12, k)
        if (severe) {
            dot(c, x.toFloat(), y.toFloat(), 10, 10, Pal.BG0); dot(c, x.toFloat(), y.toFloat(), 11, 11, k)
            dot(c, x.toFloat(), y.toFloat(), 5, 12, Pal.BG0)
        }
    }

    /** Ruine eines zerstörten Bauwerks: der untere Teil seines eigenen Bildes, verkohlt, mit Schutt und Rauch. */
    private fun drawRuin(c: Canvas, x: Int, y: Int, b: BuildingType, time: Float) {
        val name = buildingSprite(b, 0f) + "#ruin"
        shadow(c, x + 0.5f, y + 0.91f, 0.34f)
        val (ox, oy) = unit(c, name, x + 0.5f, y + 0.97f, false)
        // Zwei Rauchfäden steigen aus dem Schutt und verwehen
        val top = Sprites.top(name)
        for (n in 0 until 2) {
            val k = (time * 0.45f + n * 0.5f + rnd(y * Game.TW + x) ) % 1f
            val sx = 5 + n * 5 + (if (sin(time * 2f + n * 3f) > 0f) 1 else 0) + (k * 2).toInt()
            val sy = top - 1 - (k * 9).toInt()
            if (k < 0.85f) dot(c, ox, oy, sx, sy, if (k < 0.35f) Sprites.PALETTE['L']!! else if (k < 0.6f) Sprites.PALETTE['S']!! else Sprites.PALETTE['s']!!, if (k < 0.5f) 1 else 2, 1)
        }
        // Glut im Schutt glimmt nach
        if (sin(time * 3f + x * 1.7f + y) > 0.4f) dot(c, ox, oy, 6 + (x + y) % 4, 13, Sprites.PALETTE['o']!!)
    }

    /** Reste eines zerstörten Raums: zertretener Schmuck in der Farbe des Raums und Schutt. */
    private fun drawRoomRuin(c: Canvas, x: Int, y: Int, type: RoomType) {
        val own = "r_" + type.name.lowercase()
        if (Sprites.has(own) && hash(y * Game.TW + x, 63) % 2 == 0) blit(c, Sprites.get("$own#rotR"), x.toFloat(), y.toFloat() + 2 * P, paint = wreckPaint)
        var h = (y * Game.TW + x) * 2654435761L
        val tint = scale(type.color, 0.55f)
        for (n in 0 until 7) {
            h = h * 6364136223846793005L + 1442695040888963407L
            dot(c, x.toFloat(), y.toFloat(), 3 + ((h ushr 9) % 10).toInt(), 9 + ((h ushr 21) % 5).toInt(), if (n % 2 == 0) tint else Pal.BG0)
        }
    }

    /** Trümmer, wo ein Bau oder Raum zerstört wurde – bleibt bis zum Wiederaufbau sichtbar. */
    private fun drawRubble(c: Canvas, x: Int, y: Int) {
        var h = (y * Game.TW + x) * 2654435761L
        for (n in 0 until 10) {
            h = h * 6364136223846793005L + 1442695040888963407L
            val dx = 3 + ((h ushr 9) % 10).toInt()
            val dy = 9 + ((h ushr 21) % 5).toInt()
            dot(c, x.toFloat(), y.toFloat(), dx, dy, if (n % 3 == 0) Pal.MUTED else Pal.BG0)
        }
    }

    private fun ownBuilding(b: BuildingType) = "b_" + b.name.lowercase()

    /** Ein Gebäude, unten mittig bei (cx, cy + 0.45). Auch für Vorschauen im Baumenü. */
    /** Bildname eines Bauwerks zur Zeit [time] (mit Animationsbild). */
    private fun buildingSprite(b: BuildingType, time: Float): String {
        val own = ownBuilding(b)
        // Eigenes Bild (b_…) mit zweitem Bild als Schleife, sonst die älteren Bauwerke
        return if (Sprites.has(own)) {
            if (Sprites.has(own + "2") && (time * 1.6f + b.ordinal * 0.37f) % 2f < 0.9f) own + "2" else own
        } else when (b) {
            BuildingType.SCHENKE -> "schenke"
            BuildingType.GESANG -> if (sin(time * 2.4f) > 0f) "gesang" else "gesang2"
            BuildingType.MAHNMAL -> if ((time % 4f) < 0.18f) "mahnmal2" else "mahnmal"
            BuildingType.WACHTURM -> if (sin(time * 3f) > 0.3f) "turm#hot" else "turm"
            BuildingType.BRUNNEN -> if (sin(time * 2f) > 0.6f) "brunnen#hot" else "brunnen"
            BuildingType.GLOCKE -> if (sin(time * 2.2f) > 0.85f) "glocke2" else "glocke"
            // Neue Bauten nutzen vorhandene Bauwerke mit eigener Einfärbung
            BuildingType.MUSTERUNG -> "turm#hot"
            BuildingType.BELAGERUNGSWERK -> "anvil#hot"
            BuildingType.GESANDTSCHAFT -> if (sin(time * 2f) > 0.5f) "gesang#cool" else "gesang"
            BuildingType.SCHREIBSTUBE -> "mahnmal#cool"
            BuildingType.WERFT -> "werft"
            BuildingType.WASSERBRUT -> if (sin(time * 2f) > 0.6f) "wasserbrut#hot" else "wasserbrut"
            BuildingType.MARKT -> "markt"
            BuildingType.TAVERNE -> if (sin(time * 1.3f) > 0.7f) "taverne#hot" else "taverne"
            BuildingType.SOELDNERGILDE -> "soeldnergilde"
            BuildingType.BRUECKE, BuildingType.STRASSE -> "mahnmal#cool"
            // Ohne eigenes Bild: ein umgefärbtes Bauwerk je Wirkung
            else -> when (b.defense) {
                DefenseKind.THORNS -> "mahnmal#hot"
                DefenseKind.TAR -> "brunnen#cool"
                DefenseKind.HEAL -> "brunnen"
                DefenseKind.SHIELD -> "turm"
                DefenseKind.VOLLEY -> "turm#hot"
                DefenseKind.DREAD -> "mahnmal#cool"
                DefenseKind.OIL, DefenseKind.BRAZIER, DefenseKind.BREATH -> "brunnen#hot"
                DefenseKind.SIEGE, DefenseKind.BOLT, DefenseKind.FIREBOLT -> "anvil#hot"
                DefenseKind.HOUNDS, DefenseKind.GATE -> "turm#cool"
                DefenseKind.LIGHTNING, DefenseKind.FROST, DefenseKind.CURSE, DefenseKind.DRAIN -> "gesang#cool"
                null -> "mahnmal"
            }
        }
    }

    fun drawBuilding(c: Canvas, cx: Float, cy: Float, b: BuildingType, time: Float = 0f) {
        val name = buildingSprite(b, time)
        shadow(c, cx, cy + 0.36f, 0.38f)
        val bob = if (b == BuildingType.WACHTURM && sin(time * 1.5f) > 0f) P else 0f
        val (ox, oy) = unit(c, name, cx, cy + 0.42f, false)
        if (b == BuildingType.WACHTURM && bob > 0f) dot(c, ox, oy, 7, 0, Sprites.PALETTE['W']!!)
        if (b == BuildingType.BRUNNEN) {
            // Blutstropfen fallen in das Becken
            val k = (time * 1.1f) % 1f
            dot(c, ox, oy, 7 + (if (k > 0.5f) 1 else 0), 5 + (k * 3).toInt(), Sprites.PALETTE['R']!!)
        }
        if (b == BuildingType.SOELDNERGILDE && sin(time * 2.5f) > 0f) {
            // Das Banner flattert
            dot(c, ox, oy, 11, 2, Sprites.PALETTE['R']!!)
        }
        if (b == BuildingType.WASSERBRUT) {
            // Blasen steigen aus dem Becken
            val k = (time * 0.9f) % 1f
            if (k < 0.7f) dot(c, ox, oy, 5 + (time.toInt() % 6), 9 - (k * 4).toInt(), Sprites.PALETTE['j']!!)
        }
        if (b == BuildingType.WAFFENSCHMIEDE) for (n in 0 until 4) {
            // Funken springen vom Amboss
            val u = (time * 1.5f + n * 0.27f) % 1f
            if (u < 0.6f) dot(c, ox, oy, 9 + ((n * 5 + (time * 1.5f).toInt() * 3) % 5) - 1, 8 - (u * 6).toInt(), Sprites.PALETTE[if (n % 2 == 0) 'y' else 'O']!!)
        }
        if (b == BuildingType.SCHENKE || b == BuildingType.TAVERNE) {
            val chimney = b == BuildingType.TAVERNE
            // Dampf über dem Krug
            for (n in 0 until 3) {
                val k = ((time * 0.8f + n / 3f) % 1f)
                val sx = (if (chimney) 7 else 13) + (if (sin(time * 3f + n * 2f) > 0f) 1 else 0); val sy = (if (chimney) 1 else 5) - (k * 6).toInt()
                if (k < 0.85f) dot(c, ox, oy, sx, sy, if (k < 0.4f) Sprites.PALETTE['w']!! else Sprites.PALETTE['A']!!)
            }
        }
    }

    /** Die Flotte liegt auf dem Wasser rund um jede eigene Werft und schaukelt in den Wellen. */
    private fun drawShips(c: Canvas, g: Game, time: Float, x0: Int, y0: Int, x1: Int, y1: Int) {
        if (g.ships.values.sum() <= 0) return
        val fleet = ShipType.entries.flatMap { t -> List(minOf(g.ships[t] ?: 0, 4)) { t } }
        for (y in y0..y1) for (x in x0..x1) {
            if (g.building[g.idx(x, y)] != BuildingType.WERFT.ordinal) continue
            val berths = mutableListOf<Int>()
            for (r in 1..3) for (dy in -r..r) for (dx in -r..r) {
                if (maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != r) continue
                val nx = x + dx; val ny = y + dy
                if (g.inside(nx, ny) && g.tiles[g.idx(nx, ny)] == Tile.WASSER) berths += g.idx(nx, ny)
            }
            for ((n, ship) in fleet.withIndex()) {
                val at = berths.getOrNull(n * 2) ?: berths.getOrNull(n) ?: break
                val sx = at % g.W; val sy = at / g.W
                val bob = if (sin(time * 1.7f + n * 1.3f) > 0f) P else 0f
                val name = when (ship) { ShipType.FISCHERBOOT -> "boot"; ShipType.HANDELSSCHIFF -> "schiff"; ShipType.GALEERE -> "galeere"; ShipType.FAEHRE -> "kahn" }
                unit(c, name, sx + 0.5f, sy + 0.8f + bob, sin(time * 0.2f + n) > 0f)
            }
        }
    }

    /** Raumschmuck je Feld, mit kleinen Bewegungen. */
    private fun drawProps(c: Canvas, g: Game, time: Float, x0: Int, y0: Int, x1: Int, y1: Int) {
        for (y in y0..y1) for (x in x0..x1) {
            val i = g.idx(x, y)
            if (g.room[i] < 0 || !open(g, x, y) || g.building[i] >= 0) continue
            val ox = x + ((hash(i, 61) and 3) - 1.5f) * P; val t = y.toFloat()
            val ph = rnd(i, 3) * 6f
            when (RoomType.entries[g.room[i]]) {
                RoomType.FARM -> if (hash(i, 60) % 3 != 0) {
                    val m = baseProp(g.faction, RoomType.FARM); blit(c, Sprites.get(if (((time + ph) % 3f) < 0.35f) "$m#hot" else m), ox, t)
                }
                RoomType.BRUT -> if (hash(i, 75) % 4 == 0 && g.clutches.none { it.tile == i } && baseProp(g.faction, RoomType.BRUT) != "egg") {
                    val cyc = (time + ph) % 5f
                    val wob = if (cyc < 0.6f) (if (sin(cyc * 30f) > 0f) P else -P) else 0f
                    val e = baseProp(g.faction, RoomType.BRUT); blit(c, Sprites.get(if (cyc in 0.2f..0.45f) (if (e == "egg") "egg_crack" else "$e#hot") else e), ox + wob, t)
                }
                RoomType.SCHATZ -> if (hash(i, 80) % 2 == 0) {
                    blit(c, Sprites.get(baseProp(g.faction, RoomType.SCHATZ)), ox, t)
                    val cyc = (time * 0.7f + ph) % 2.5f
                    if (cyc < 0.3f) {
                        val gx = ox + (5 + (hash(i, 81 + (time / 2.5f).toInt()) and 5)) * P; val gy = t + 10 * P
                        val w = Sprites.PALETTE['W']!!
                        pixel(c, gx, gy, w)
                        if (cyc in 0.08f..0.22f) { pixel(c, gx - P, gy, Sprites.PALETTE['v']!!); pixel(c, gx + P, gy, Sprites.PALETTE['v']!!); pixel(c, gx, gy - P, Sprites.PALETTE['v']!!); pixel(c, gx, gy + P, Sprites.PALETTE['v']!!) }
                    }
                }
                RoomType.WERKSTATT -> if (hash(i, 90) % 3 == 0) blit(c, Sprites.get(baseProp(g.faction, RoomType.WERKSTATT)), ox, t)
                RoomType.TEMPEL -> if (hash(i, 95) % 2 == 0) blit(c, Sprites.get(baseProp(g.faction, RoomType.TEMPEL)), ox, t)
                RoomType.ALTAR -> if (hash(i, 97) % 3 == 0) {
                    val p = sin(time * 2f + ph)
                    val a = baseProp(g.faction, RoomType.ALTAR); blit(c, Sprites.get(if (p > 0.5f) "$a#hot" else if (p < -0.5f) "$a#cool" else a), ox, t)
                }
                // Nahrungsräume der Völker: eigener Schmuck, der sich ab und zu regt
                else -> { val type = RoomType.entries[g.room[i]]; val own = "r_" + type.name.lowercase()
                    if (Sprites.has(own) && hash(i, 63) % 2 == 0) blit(c, Sprites.get(if (Sprites.has(own + "2") && ((time + ph) % 3.2f) < 0.45f) own + "2" else own), ox, t) }
            }
        }
    }

    /** Was in der Brutkammer heranwächst: wackelt, je näher der Schlupf rückt, und zeigt Fortschritt und Schaden. */
    private fun drawClutches(c: Canvas, g: Game, time: Float) {
        for (k in g.clutches) {
            val x = k.tile % g.W; val y = k.tile / g.W; val p = k.progress
            val wob = if (sin(time * (2f + 9f * p) + k.id) > 0.75f - 0.5f * p) (if (sin(time * 30f) > 0f) P else -P) else 0f
            shadow(c, x + 0.5f, y + 0.92f, 0.38f, 110)
            blit(c, Sprites.get("cl_" + k.kind.name.lowercase() + if (k.hp < k.maxHp * 0.5f && sin(time * 12f) > 0f) "#hot" else ""), x + wob, y.toFloat())
            bar(c, x + 0.5f, y + 0.02f, 0.8f, p, Pal.GOLD)
            if (k.hp < k.maxHp) bar(c, x + 0.5f, y - 0.14f, 0.8f, k.hp / k.maxHp, Pal.DANGER)
        }
    }

    private fun drawGate(c: Canvas, g: Game) {
        blit(c, Sprites.get((if (g.waveActive) "gate_open" else "gate") + factionRecolor('w', g.faction)), g.gateX.toFloat(), g.gateY.toFloat())
        g.pvp?.let { l -> if (l.behind) { if (g.foeGateX >= 0) blit(c, Sprites.get("gate"), g.foeGateX.toFloat(), g.foeGateY.toFloat()) }
            else for (s in l.rivals) l.territories[s].let { t -> blit(c, Sprites.get("gate"), (t.x0 + g.gateX - g.ox).toFloat(), t.y0.toFloat()) } }
    }

    /** Leuchtendes nach dem Licht: Fackeln am Tor, Kerzenflammen, Kristallfunkeln. */
    private fun drawEmissive(c: Canvas, g: Game, time: Float, x0: Int, y0: Int, x1: Int, y1: Int) {
        val gx = g.gateX.toFloat()
        for ((n, fx) in listOf(-4, 15).withIndex()) {
            val l = gx + fx * P; val t = 3 * P
            val k = Sprites.PALETTE['k']!!; val wood = Sprites.PALETTE['T']!!
            fill.color = k; c.drawRect(l + P, t + 5 * P, l + 4 * P, t + 9 * P, fill)
            fill.color = wood; c.drawRect(l + 2 * P, t + 5 * P, l + 3 * P, t + 8 * P, fill)
            val f = ((time * 10f).toInt() + n) % 3
            blit(c, Sprites.get("flame${f + 1}"), l, t)
        }
        val y1c = Sprites.PALETTE['y']!!; val w1 = Sprites.PALETTE['W']!!; val o1 = Sprites.PALETTE['O']!!
        for (y in y0..y1) for (x in x0..x1) {
            val i = g.idx(x, y)
            if (g.room[i] == RoomType.TEMPEL.ordinal && hash(i, 95) % 2 == 0 && open(g, x, y) && g.building[i] < 0) {
                val l = snap(x + ((hash(i, 61) and 3) - 1.5f) * P); val t = y.toFloat()
                for ((k, fx) in listOf(4, 10, 13).withIndex()) {
                    val fy = if (k == 2) 7 else 3
                    val f = sin(time * 11f + i + k * 2.3f)
                    dot(c, l, t, fx, fy, y1c); dot(c, l, t, fx, fy + 1, y1c)
                    dot(c, l, t, fx, fy - 1, if (f > 0.3f) y1c else o1)
                    if (f > 0.6f) dot(c, l, t, fx, fy - 2, w1)
                }
            }
            if (isCrystal(g, x, y, i)) {
                val tw = sin(time * 2.2f + i)
                if (tw > 0.75f) {
                    val px = x + (4 + (hash(i, 40) and 7) + 1) * P; val py = y + 3 * P
                    pixel(c, px, py, w1)
                    if (tw > 0.9f) { val cc = Sprites.PALETTE['c']!!; pixel(c, px - P, py, cc); pixel(c, px + P, py, cc); pixel(c, px, py - P, cc); pixel(c, px, py + P, cc) }
                }
            }
        }
    }

    /** Risse im Fels, während ein Wicht daran hackt. */
    private fun drawDigCracks(c: Canvas, g: Game) {
        val need = g.digSeconds()
        val k = Sprites.PALETTE['k']!!; val lite = Sprites.PALETTE['L']!!
        for (imp in g.imps) {
            if (imp.task < 0 || imp.taskIsRepair || imp.path.isNotEmpty()) continue
            val prog = (imp.work / need).coerceIn(0f, 1f)
            val n = (prog * 26).toInt()
            val tx = imp.task % g.W; val ty = imp.task / g.W
            var px = 8; var py = 6
            for (s in 0 until n) {
                dot(c, tx.toFloat(), ty.toFloat(), px, py, k)
                if (s % 3 == 0) dot(c, tx.toFloat(), ty.toFloat(), px + 1, py, lite)
                val r = hash(imp.task, s) and 7
                px = (px + if (r < 3) -1 else if (r < 6) 1 else 0).coerceIn(1, 14)
                py = (py + if (r % 2 == 0) 1 else if (r == 7) -1 else 0).coerceIn(1, 14)
                if (s == 12) { px = 8; py = 6 }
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
        if (cacheVersion != g.mapVersion || cache == null) { worldChanged(g); rebuild(g) }
        if (lastHeart >= 0f && g.heartHp < lastHeart - 0.5f) shake = max(shake, 0.3f)
        lastHeart = g.heartHp
        track(g, dt)
        c.drawColor(Pal.BG0)
        c.save()
        c.translate(-camX, -camY)
        c.scale(tile, tile)

        val vx0 = max(0f, camX / tile); val vy0 = max(0f, camY / tile)
        val vx1 = min(g.W.toFloat(), (camX + w) / tile + 1); val vy1 = min(g.H.toFloat(), (camY + h) / tile + 1)
        if (vx1 > vx0 && vy1 > vy0) {
            src.set(vx0.toInt() * TP, vy0.toInt() * TP, vx1.toInt() * TP, vy1.toInt() * TP)
            dst.set(vx0.toInt().toFloat(), vy0.toInt().toFloat(), vx1.toInt().toFloat(), vy1.toInt().toFloat())
            c.drawBitmap(cache!!, src, dst, bmpPaint)
        }
        val tx0 = vx0.toInt().coerceIn(0, g.W - 1); val ty0 = vy0.toInt().coerceIn(0, g.H - 1)
        val tx1 = (vx1.toInt()).coerceIn(0, g.W - 1); val ty1 = (vy1.toInt()).coerceIn(0, g.H - 1)

        // Beleuchtete Ebene: Raumschmuck, Fallen, Tor, Gebäude
        drawProps(c, g, time, tx0, ty0, tx1, ty1)
        drawClutches(c, g, time)
        drawDigCracks(c, g)
        if (Settings.blood) drawGore(c, g, tx0, ty0, tx1, ty1)
        drawGate(c, g)
        if (g.rally >= 0) drawRally(c, g.rally % g.W + 0.5f, g.rally / g.W + 0.5f, g.faction.color, g.holdLine, time)
        for (y in ty0..ty1) for (x in tx0..tx1) {
            val i = g.idx(x, y)
            if (g.trap[i] >= 0) TrapType.entries[g.trap[i]].let { t ->
                if (t.grand == null) drawTrap(c, x, y, t, g.trapUses[i] <= 0, time)
                else if (g.grandRuns.none { it.x0.toInt() == x && it.y0.toInt() == y }) drawGrand(c, x, y, t, g.grandStage(i), t.faction!!.wallStyle, time)
            }
            if (g.tiles[i] == Tile.NISCHE) g.wallPart(i)?.let { drawNichePart(c, x, y, it, time) }
        }
        for (y in ty0..ty1) for (x in tx0..tx1) {
            val i = g.idx(x, y)
            if (g.building[i] >= 0) {
                drawBuilding(c, x + 0.5f, y + 0.55f, BuildingType.entries[g.building[i]], time + i)
                if (g.wallStyleAt(i)) drawWallWork(c, g, x, y, i, time)
                if (BuildingType.entries[g.building[i]].trampled) drawMoatWork(c, g, x, y, i, time)
                if (g.craftRank > 0 && BuildingType.entries[g.building[i]].armed) drawVeteran(c, x, y, g.craftRank)
                // Ausbaustufe eines Wehrbaus: goldene Punkte über dem Bau.
                val lv = g.engineLevel[i]
                if (lv > 0) for (n in 0 until lv) { fill.color = Pal.GOLD; rect.set(snap(x + 0.32f + n * 0.14f), snap(y + 0.05f), snap(x + 0.32f + n * 0.14f) + 2 * P, snap(y + 0.05f) + 2 * P); c.drawRect(rect, fill) }
            }
            else if (g.rivalBuilding[i] >= 0 && g.visible(x, y)) drawBuilding(c, x + 0.5f, y + 0.55f, BuildingType.entries[g.rivalBuilding[i]], time + i)
        }
        drawShips(c, g, time, tx0, ty0, tx1, ty1)
        // Belagerungsspuren: Risse an beschädigten Bauten, Trümmer an zerstörten Stellen.
        for (y in ty0..ty1) for (x in tx0..tx1) {
            val i = g.idx(x, y)
            if (g.building[i] >= 0 && !BuildingType.entries[g.building[i]].trampled && g.structureHp[i] < g.structureMax(i) * 0.6f) {
                drawCracks(c, x, y, g.structureHp[i] < g.structureMax(i) * 0.3f)
            }
            if (g.building[i] < 0 && g.room[i] < 0 && g.structureLost[i]) {
                val lb = g.lostBuilding[i]; val lr = g.lostRoom[i]
                when {
                    lb >= 0 -> drawRuin(c, x, y, BuildingType.entries[lb], time)
                    lr >= 0 -> drawRoomRuin(c, x, y, RoomType.entries[lr])
                    else -> drawRubble(c, x, y)
                }
            }
        }
        c.restore()

        // Das Licht bleibt im groben Raster der Kunstpixel, auch wenn die Welt feiner gezeichnet wird.
        val fine = max(1, (tile / TP).toInt())
        c.save(); c.scale(fine.toFloat(), fine.toFloat())
        drawLighting(c, g, tile / fine, camX / fine, camY / fine, (w + fine - 1) / fine, (h + fine - 1) / fine, time)
        c.restore()

        // Unbeleuchtet: Lichtquellen, Markierungen, Figuren, Effekte – immer gut lesbar
        c.save()
        c.translate(-camX, -camY)
        c.scale(tile, tile)
        drawEmissive(c, g, time, tx0, ty0, tx1, ty1)
        if (g.isNight) drawWatchers(c, g, time, tx0, ty0, tx1, ty1)
        drawHeart(c, g, time)
        drawDigMarks(c, g, time)
        if (showDanger) drawDanger(c, g)
        cursor?.let { drawCursor(c, it, time) }

        bmpPaint.colorFilter = unitFilterCur
        heraldLook = g.herald.look
        val drawables = ArrayList<Pair<Float, () -> Unit>>()
        for (imp in g.imps) if (!imp.held) drawables += imp.y to { drawImp(c, imp, time, 1f) }
        for (cr in g.creatures) if (!cr.held && cr.state != CreatureState.EXPEDITION && !(cr.state == CreatureState.VERWUNDET && cr.injuredUntilMs > 0))
            // Wer die Mauer bemannt, steht oben auf dem Wehrgang.
            if (cr.posted) drawables += (cr.y + 0.6f) to { drawCreature(c, cr, cr.x, cr.y - (if (g.wallPart(cr.post)?.tower == true) 0.95f else 0.5f), 1f, time) }
            else if (g.ferrySeats > 0 && g.afloat(cr)) drawables += cr.y to {
                // Im Kahn: Die Bordwand verdeckt die Beine, das Ganze schaukelt.
                val bob = if (sin(time * 2.2f + cr.id) > 0f) P else 0f
                drawCreature(c, cr, cr.x, cr.y - 0.12f + bob, 1f, time)
                unit(c, "kahn", cr.x, cr.y + 0.5f + bob, cr.facing < 0)
            }
            else drawables += cr.y to { drawCreature(c, cr, cr.x, cr.y, 1f, time) }
        drawStable(c, g, time, drawables)
        // Söldner auf Raubzug: echte Truppen der Gilde, mit einer goldenen Münze über dem Kopf
        // Eigener Feldzug gegen den Kult: mit einem roten Banner über dem Kopf
        g.sortie?.members?.forEach { m ->
            if (m.hp > 0f) drawables += m.y to {
                drawCreature(c, m, m.x, m.y, 1f, time)
                pixel(c, snap(m.x), snap(m.y - 1.05f), Pal.DANGER); pixel(c, snap(m.x + P), snap(m.y - 1.05f), Pal.DANGER)
                pixel(c, snap(m.x), snap(m.y - 1.05f + P), Pal.DANGER)
            }
        }
        // Wachen des Kults in seiner Halle
        for (n in g.npcs) n.guards.forEach { gd -> drawables += gd.y to { drawHero(c, gd.look, time) } }
        for (v in g.villages) v.guards.forEach { gd -> drawables += gd.y to { drawHero(c, gd.look, time) } }
        g.guild.raid?.takeIf { it.phase != de.taymaerz.abyssal.core.RaidPhase.AWAY || it.goal >= 0 }?.members?.forEach { m ->
            if (m.hp > 0f) drawables += m.y to {
                drawCreature(c, m, m.x, m.y, 1f, time)
                val bob = if (sin(time * 5f + m.id) > 0f) P else 0f
                for (k in 0 until 3) pixel(c, snap(m.x - P + k * P), snap(m.y - 1.05f) + bob, Pal.GOLD)
                pixel(c, snap(m.x), snap(m.y - 1.05f - P) + bob, Pal.GOLD)
            }
        }
        for (hero in g.heroes) drawables += hero.y to { if (hero.gear != null && hero.gear != de.taymaerz.abyssal.core.SiegeGear.LEITER) drawSiegeEngine(c, hero, time) else if (hero.hexed > 0f) drawHexed(c, hero, time) else if (hero.look != null) drawInvader(c, hero, time) else drawHero(c, hero, time) }
        for (w in g.wilds) if (w.alive) drawables += w.y to { drawWild(c, w, time) }
        for (d in g.drops) if (g.visible(d.x.toInt(), d.y.toInt())) drawables += d.y to { drawDrop(c, d, time) }
        g.puzzle?.let { p -> drawables += (p.y + 0.9f) to { drawRiddleStone(c, p.x + 0.5f, p.y + 0.5f, time) } }
        if (g.trinketTraderHere) g.trinketTraderSpot().let { (x, y) -> drawables += y to { drawTrader(c, x, y, time) } }
        for (cp in corpses) drawables += cp.y to { drawCorpse(c, cp) }
        for (ch in g.chests) if (g.tiles[g.idx(ch.x, ch.y)] == Tile.FLOOR) drawables += (ch.y + 0.8f) to { drawChest(c, ch.x + 0.5f, ch.y + 0.7f, time) }
        for (w in g.wonders) if (g.visible(w.x, w.y)) drawables += (w.y + 0.85f) to { drawWonder(c, w, time) }
        g.caper?.let { m -> drawables += (m.y + 0.1f) to { drawCaper(c, m, time) } }
        if (g.strike > 0f) for ((n, imp) in g.imps.withIndex()) if (n % 2 == 0 && !imp.held) drawables += (imp.y + 0.05f) to { blit(c, Sprites.get("ms_schild"), imp.x - 0.1f, imp.y - 0.75f - (if (sin(time * 7f + n) > 0f) 2 * P else 0f), 0.8f) }
        for (r in g.grandRuns) drawables += (r.y + 0.3f) to { drawGrandRun(c, r) }
        drawables.sortBy { it.first }
        drawables.forEach { it.second() }
        bmpPaint.colorFilter = null
        drawBattalions(c, g, time)

        for (cr in g.creatures) if (cr.trinket != null && !cr.held && cr.state == CreatureState.AKTIV) drawWorn(c, cr.trinket!!, cr.x, cr.y - (if (cr.mount != null) 0.9f else 0.55f) - (if (cr.posted) 0.5f else 0f), time + cr.id)
        for (h in g.heroes) if (h.trinket != null) drawWorn(c, h.trinket!!, h.x, h.y - 0.55f, time)
        drawPoofs(c)
        drawEffects(c, g, time)
        updateParticles(g, dt, time, tx0, ty0, tx1, ty1)
        drawParticles(c)

        g.heldCreature?.let { cr ->
            shadow(c, heldX, heldY + 0.4f, 0.35f, 90)
            drawCreature(c, cr, heldX, heldY - 0.3f + (if (sin(time * 6f) > 0) P else 0f), 1f, time, held = true)
        }
        g.heldImp?.let { imp ->
            shadow(c, heldX, heldY + 0.4f, 0.28f, 90)
            val ox = imp.x; val oy = imp.y
            imp.x = heldX; imp.y = heldY - 0.3f + (if (sin(time * 6f) > 0) P else 0f)
            drawImp(c, imp, time, 1f, held = true)
            imp.x = ox; imp.y = oy
        }
        c.restore()
    }

    private val wildBodies = HashMap<de.taymaerz.abyssal.core.Wild, Creature>()

    /** Ein Bewohner: kleiner als eine Kreatur, mit Ring nach Wesen (gezähmt gold, feindselig rot). */
    private fun drawWild(c: Canvas, w: de.taymaerz.abyssal.core.Wild, time: Float) {
        if (wildBodies.size > 64) { wildBodies.keys.retainAll { it.alive }; spriteOverride.keys.retainAll { it in wildBodies.values } }
        val fake = wildBodies.getOrPut(w) { Creature(-1000 - wildBodies.size, w.kind.look).also { spriteOverride[it] = dwellerSpriteName(w.kind) } }
        fake.x = w.x; fake.y = w.y; fake.path = w.path
        val ring = when {
            w.tame -> Pal.GOLD
            w.kind.nature == de.taymaerz.abyssal.core.Nature.FEIND -> Pal.DANGER
            w.kind.nature == de.taymaerz.abyssal.core.Nature.SCHEU -> Pal.BLUE
            else -> Pal.GOOD
        }
        fill.color = (ring and 0x00FFFFFF) or 0x70000000
        rect.set(snap(w.x) - 5 * P, snap(w.y + 0.28f) - 2 * P, snap(w.x) + 5 * P, snap(w.y + 0.28f) + 2 * P)
        c.drawOval(rect, fill)
        drawCreature(c, fake, w.x, w.y, dwellerScale(w.kind), time)
        if (w.kind.nature == de.taymaerz.abyssal.core.Nature.FEIND && w.hp < w.kind.hp) bar(c, w.x, w.y - 0.6f, 0.5f, w.hp / w.kind.hp, Pal.DANGER)
    }

    private val invaderBodies = HashMap<de.taymaerz.abyssal.core.Hero, Creature>()

    private val hexBodies = HashMap<de.taymaerz.abyssal.core.Hero, Creature>()
    /** Hühnerfluch: Der Held ist gerade ein Huhn. */
    private fun drawHexed(c: Canvas, h: de.taymaerz.abyssal.core.Hero, time: Float) {
        if (hexBodies.size > 48) hexBodies.keys.retainAll { it.hp > 0f && it.hexed > 0f }
        val hen = hexBodies.getOrPut(h) { Creature(-9000 - hexBodies.size, Body.HUHN_KAMPF) }
        if (h.x != hen.x) hen.facing = if (h.x > hen.x) 1f else -1f
        hen.x = h.x; hen.y = h.y
        drawCreature(c, hen, h.x, h.y - abs(sin(time * 9f)) * 0.08f, 0.8f, time)
        h.mind.emote?.let { drawEmote(c, it, snap(h.x - 8 * P), snap(h.y - 10 * P), 2, 1f, time) }
        if (h.hp < h.maxHp) bar(c, h.x, h.y - 0.6f, 0.5f, h.hp / h.maxHp, Pal.DANGER)
    }

    /** PvP: das Heer eines Mitspielers – seine eigenen Kreaturen, mit rotem Ring und Lebensbalken. */
    private fun drawInvader(c: Canvas, h: de.taymaerz.abyssal.core.Hero, time: Float) {
        val body = h.look ?: return
        if (invaderBodies.size > 48) invaderBodies.keys.retainAll { it.hp > 0f }
        val fake = invaderBodies.getOrPut(h) { Creature(-5000 - invaderBodies.size, body) }
        fake.x = h.x; fake.y = h.y
        if (h.echo) {
            // Kopie aus dem Nachleben: durchscheinend, zieht einen Schleier hinter sich her.
            fill.color = Renderer.withAlpha(Pal.VIOLET, 90)
            for (n in 0 until 3) { val u = (time * 0.7f + n * 0.33f + (h.x + h.y) * 0.1f) % 1f; val sx = snap(h.x + sin(u * 6f + n * 2f) * 0.25f); val sy = snap(h.y + 0.25f - u * 0.9f); c.drawRect(sx, sy, sx + 2 * P, sy + 2 * P, fill) }
            val l = c.saveLayerAlpha(h.x - 1.2f, h.y - 1.6f, h.x + 1.2f, h.y + 0.8f, 165)
            drawCreature(c, fake, h.x, h.y + sin(time * 3f + h.x) * 0.04f, 1f, time)
            c.restoreToCount(l)
            if (h.hp < h.maxHp) bar(c, h.x, h.y - 0.7f, 0.5f, h.hp / h.maxHp, Pal.VIOLET)
            return
        }
        fill.color = (Pal.DANGER and 0x00FFFFFF) or 0x80000000.toInt()
        rect.set(snap(h.x) - 6 * P, snap(h.y + 0.3f) - 2 * P, snap(h.x) + 6 * P, snap(h.y + 0.3f) + 2 * P)
        c.drawOval(rect, fill)
        drawCreature(c, fake, h.x, h.y, 1f, time)
        if (h.hp < h.maxHp) bar(c, h.x, h.y - 0.7f, 0.5f, h.hp / h.maxHp, Pal.DANGER)
    }

    /** Aufsteigende Blasen und ein Krug: So sieht man, wer zu tief hineingeschaut hat. */
    private fun drunkBubbles(c: Canvas, x: Float, y: Float, time: Float, scale: Float) {
        for (n in 0 until 3) {
            val u = (time * 0.6f + n * 0.33f) % 1f
            pixel(c, snap(x + sin(u * 7f + n * 2f) * 0.18f), snap(y - (0.35f + u * 0.5f) * scale), Sprites.PALETTE[if (n == 1) 'O' else 'y']!!, if (n == 0) 2 else 1)
        }
        val mx = snap(x + 0.32f * scale); val my = snap(y + 0.02f)
        pixel(c, mx - P, my - P, Sprites.PALETTE['k']!!, 5); pixel(c, mx, my, Sprites.PALETTE['O']!!, 3)
        for (n in 0 until 3) pixel(c, mx + n * P, my - P, Sprites.PALETTE['W']!!)
    }

    /** Kleines Gefühlszeichen über dem Kopf. */
    private fun drawEmote(c: Canvas, e: de.taymaerz.abyssal.core.Emote, ox: Float, oy: Float, top: Int, scale: Float, time: Float) {
        val art = EMOTES[e.ordinal]; val bob = if (sin(time * 6f) > 0f) 1 else 0
        for ((yy, row) in art.withIndex()) for ((xx, ch) in row.withIndex()) if (ch != '.') dot(c, ox, oy, 5 + xx, top - 8 + yy - bob, Sprites.PALETTE[ch]!!, scale = scale)
    }
    private val EMOTES = listOf(
        listOf("..kkk..", ".kyyyk.", "kykykyk", "kyyyyyk", "kyWWWyk", ".kyyyk.", "..kkk.."),
        listOf("..k.k..", ".kRkRk.", "kRRkRRk", ".kk.kk.", "kRRkRRk", ".kRkRk.", "..k.k.."),
        listOf("...k...", "..kBk..", "..kBk..", ".kBBBk.", ".kWBBk.", ".kBBBk.", "..kkk.."),
        listOf(".kk.kk.", "kRRkRRk", "kRWRRRk", "kRRRRRk", ".kRRRk.", "..kRk..", "...k..."),
        listOf("..kkk..", "..kyk..", "..kyk..", "..kyk..", "..kkk..", "..kyk..", "..kkk.."),
        listOf(".kkkkk.", "kWWWWk.", "kOOOOkk", "kOWOOkk", "kOOOOkk", "kOOOOk.", ".kkkk.."),
    )

    /** Woran man die Teilnehmer einer besonderen Welle erkennt: Kerze, Feder, Strohhut, Fackel, Eisbart, Partyhut, Goldsack … */
    private fun drawTwist(c: Canvas, t: de.taymaerz.abyssal.core.WaveTwist, ox: Float, oy: Float, head: Int, flip: Boolean, time: Float, moving: Boolean) {
        // Hüte sitzen auf dem Kopf, nicht darüber
        val top = head + when (t) { de.taymaerz.abyssal.core.WaveTwist.PILGERZUG -> 2; de.taymaerz.abyssal.core.WaveTwist.EISHEILIGE, de.taymaerz.abyssal.core.WaveTwist.SCHUETZENFEST, de.taymaerz.abyssal.core.WaveTwist.AUSFLUG, de.taymaerz.abyssal.core.WaveTwist.PROZESSION -> 1; else -> 0 }
        fun d(x: Int, y: Int, color: Long, w: Int = 1, h: Int = 1) = dot(c, ox, oy, x, y, color.toInt(), w, h, flip)
        val beat = (time * 7f).toInt() % 2
        fun flame(x: Int, y: Int) { d(x, y - 2 - beat, 0xFFFFF0A0); d(x - beat, y - 1, 0xFFFFC040, 1 + beat); d(x - 1, y, 0xFFFF7A20, 3) }
        when (t) {
            de.taymaerz.abyssal.core.WaveTwist.PROZESSION -> { d(7, top - 4, 0xFF1A1210, 4, 4); d(8, top - 3, 0xFFF4EEDC, 2, 3); d(8, top - 5 - beat, 0xFFFFC040, 1, 1 + beat); d(9, top - 5, 0xFFFFF0A0) }
            de.taymaerz.abyssal.core.WaveTwist.EILMARSCH -> { d(5, top + 1, 0xFFFFB050, 7); d(3 - beat, top + 1 + beat, 0xFFFFB050, 2); d(2 - beat, top + 2, 0xFFE08A30, 2)
                if (moving) for (n in 0..2) d(1 - n * 2 - beat, 14 - n % 2, 0xFFB8A890, 2) }
            de.taymaerz.abyssal.core.WaveTwist.SCHUETZENFEST -> { d(5, top - 1, 0xFF2A5A30, 7, 2); d(6, top - 2, 0xFF3A7A40, 5); d(10, top - 5, 0xFFF4EEDC, 1, 3); d(11, top - 6, 0xFFE04040, 1, 3) }
            de.taymaerz.abyssal.core.WaveTwist.PILGERZUG -> { d(3, top, 0xFF1A1210, 11); d(3, top - 1, 0xFFD8B070, 11); d(5, top - 3, 0xFFE8C890, 7, 2); d(5, top - 2, 0xFF8A5A30, 7) }
            de.taymaerz.abyssal.core.WaveTwist.FACKELZUG -> { d(14, 5, 0xFF6A4020, 1, 7); flame(14, 4) }
            de.taymaerz.abyssal.core.WaveTwist.EISHEILIGE -> { d(4, top, 0xFFD8F4FF, 9); d(4, top + 1, 0xFF90D0F0); d(12, top + 1, 0xFF90D0F0); d(6, top + 6, 0xFFD8F4FF, 5); d(7, top + 7, 0xFFB8E4F8, 3, 2); d(8, top + 9, 0xFF90D0F0)
                if (beat == 0) d(2, top + 3, 0xFFFFFFFF) else d(13, top - 2, 0xFFFFFFFF) }
            de.taymaerz.abyssal.core.WaveTwist.AUSFLUG -> { d(6, top - 1, 0xFFF080B0, 5); d(7, top - 3, 0xFF60C0F0, 3, 2); d(8, top - 5, 0xFFF080B0, 1, 2); d(8 - beat, top - 6, 0xFFFFE060, 1 + beat) }
            de.taymaerz.abyssal.core.WaveTwist.GOLDTRANSPORT -> { d(0, 6, 0xFF1A1210, 6, 7); d(1, 7, 0xFFB08040, 4, 5); d(2, 6, 0xFF7A5020, 2); d(2, 9, 0xFFFFD040, 2, 2); if (beat == 0) d(3, 5, 0xFFFFF0A0) else d(1, 13, 0xFFFFD040) }
            de.taymaerz.abyssal.core.WaveTwist.BLUTSCHWUR -> { d(4, top + 1, 0xFFB02020, 9, 2); d(2, top + 2, 0xFFB02020, 2); d(1, top + 3 + beat, 0xFF801818, 2); d(8, top + 1, 0xFFFFFFFF) }
            de.taymaerz.abyssal.core.WaveTwist.SIECHENZUG -> { d(6, top + 4, 0xC09AC040, 5, 3); d(10, top + 5, 0xFF5A8020); d(7, top + 6, 0xFF5A8020); d(11, top + 7 + beat * 2, 0xFFB8E060)
                d(4 + beat, top - 3 - beat, 0x909AC040, 2); d(10 - beat, top - 4, 0x909AC040, 2) }
        }
    }

    /** Namensschilder der nachtragenden Helden, in voller Auflösung. */
    fun drawGrudges(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, ox: Float, oy: Float) {
        for (h in g.heroes) {
            val name = h.grudge?.name ?: continue
            sharpText.typeface = Pal.SANS_BOLD; sharpText.style = Paint.Style.FILL; sharpText.textSize = (tile * 0.24f * Pal.textScale).coerceIn(20f, 40f)
            val w = sharpText.measureText(name) + tile * 0.16f; val x = h.x * tile - camX + ox; val y = (h.y + 0.62f) * tile - camY + oy; val lh = sharpText.textSize
            if (x < -w || x > c.width + w || y < 0f || y > c.height + lh) continue
            fill.color = 0xE0200A0C.toInt(); c.drawRect(x - w / 2, y, x + w / 2, y + lh * 1.3f, fill)
            sharpText.color = 0xFFFFB8A0.toInt(); c.drawText(name, x, y + lh, sharpText)
        }
    }

    /** Sprechblasen in voller Auflösung; weit herausgezoomt bleiben nur die Gefühlszeichen. */
    fun drawSpeech(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, ox: Float, oy: Float) {
        if (!Settings.chatter || tile < 40f) return
        var left = 5; val taken = ArrayList<android.graphics.RectF>()
        fun bubble(x: Float, y: Float, line: String, hostile: Boolean, up: Boolean) {
            if (left <= 0) return
            val u = (tile / TP).coerceAtLeast(2f)
            sharpText.typeface = Pal.SANS_BOLD; sharpText.style = Paint.Style.FILL
            sharpText.textSize = (tile * 0.24f * Pal.textScale).coerceIn(22f, 44f)
            val rows = ArrayList<String>(); var row = ""
            for (w in line.split(' ')) { val n = if (row.isEmpty()) w else "$row $w"; if (row.isNotEmpty() && n.length > 20) { rows += row; row = w } else row = n }
            rows += row
            val lh = sharpText.textSize * 1.2f
            val bw = rows.maxOf { sharpText.measureText(it) } + 8 * u; val bh = rows.size * lh + 5 * u
            val tipX = x * tile - camX + ox; val tipY = (y - (if (up) 1.35f else 1.0f)) * tile - camY + oy
            if (tipX < -tile || tipY < -tile || tipX > c.width + tile || tipY > c.height + tile) return
            left--
            val l = (tipX - bw / 2).coerceIn(2 * u, (c.width - bw - 2 * u).coerceAtLeast(2 * u)); var t = tipY - bh - 3 * u
            // Reden mehrere auf einem Fleck, rückt die nächste Blase über die vorige.
            repeat(5) { taken.firstOrNull { it.left < l + bw && it.right > l && it.top < t + bh + u && it.bottom + u > t }?.let { t = it.top - bh - 2 * u } }
            taken += android.graphics.RectF(l, t, l + bw, t + bh)
            fill.color = Pal.OUTLINE
            c.drawRect(l + u, t, l + bw - u, t + bh, fill); c.drawRect(l, t + u, l + bw, t + bh - u, fill); c.drawRect(tipX - 2 * u, t + bh, tipX + 2 * u, t + bh + 2 * u, fill)
            fill.color = if (hostile) 0xFFF4D8C8.toInt() else 0xFFF6EED8.toInt()
            c.drawRect(l + u, t + u, l + bw - u, t + bh - u, fill); c.drawRect(tipX - u, t + bh - u, tipX + u, t + bh + u, fill)
            sharpText.color = 0xFF2A1A10.toInt()
            for ((n, r) in rows.withIndex()) c.drawText(r, l + bw / 2, t + 2.5f * u + lh * (n + 0.8f), sharpText)
        }
        for (cr in g.creatures) cr.mind.say?.let { if (cr.state == CreatureState.AKTIV) bubble(cr.x, cr.y, it, false, cr.mind.emote != null) }
        for (h in g.heroes) h.mind.say?.let { bubble(h.x, h.y, it, true, h.mind.emote != null) }
    }

    /** Schilde und Spieße einer Einheit, die in Reih und Glied steht. */
    private fun drawRank(c: Canvas, g: Game, cr: Creature, ox: Float, oy: Float, scale: Float, attacking: Boolean) {
        val b = g.battalionOf(cr) ?: return
        val f = g.formationOf(cr)
        if (f != de.taymaerz.abyssal.core.Formation.SCHILDWALL && f != de.taymaerz.abyssal.core.Formation.PHALANX && f != de.taymaerz.abyssal.core.Formation.SCHILDKROETE) return
        val banner = g.bannerOf(b) ?: return
        val k = Sprites.PALETTE['k']!!; val metal = Sprites.PALETTE['M']!!; val wood = Sprites.PALETTE['T']!!
        val fc = b.body.faction.color; val dark = lerpColor(fc, k, 0.45f)
        val back = (cr.x - banner.x) * b.dirX + (cr.y - banner.y) * b.dirY < -0.3f
        val left = b.dirX < 0f
        fun shield(x: Int, y: Int, w: Int, h: Int) {
            dot(c, ox, oy, x, y, k, w, h, left, scale); dot(c, ox, oy, x + 1, y + 1, fc, w - 2, h - 2, left, scale)
            dot(c, ox, oy, x + 1, y + h - 3, dark, w - 2, 2, left, scale); dot(c, ox, oy, x + w / 2 - 1, y + h / 2 - 1, metal, 2, 2, left, scale)
        }
        when (f) {
            de.taymaerz.abyssal.core.Formation.SCHILDWALL -> if (!back) shield(9, 7, 7, 9) else shield(9, 3, 6, 6)
            de.taymaerz.abyssal.core.Formation.SCHILDKROETE -> if (back) shield(2, 0, 12, 6) else { shield(2, 1, 12, 5); shield(8, 7, 8, 9) }
            else -> {
                // Langer Spieß in Blickrichtung, beim Stoß zwei Pixel weiter
                val push = if (attacking) 3f else 0f
                for (n in 0 until 20) {
                    val x = ox + 8 * P * scale + b.dirX * (n + push) * P * scale; val y = oy + 10 * P * scale + b.dirY * (n + push) * P * scale
                    pixel(c, x, y, if (n > 17) Sprites.PALETTE['W']!! else if (n > 15) metal else wood)
                    if (abs(b.dirX) > abs(b.dirY)) pixel(c, x, y + P, k) else pixel(c, x + P, y, k)
                }
            }
        }
    }

    /** Bataillone: ein Banner über dem Bannerträger (Pips = Stärke), farbige Schimmer bei wirkenden Fähigkeiten. */
    private fun drawBattalions(c: Canvas, g: Game, time: Float) {
        for (b in g.battalions) {
            val banner = g.bannerOf(b) ?: continue
            if (banner.state != CreatureState.AKTIV) continue
            val fc = b.body.faction.color
            val bx = snap(banner.x + 0.28f); val by = snap(banner.y - (if (banner.mount != null && !banner.posted) 1.45f else 0.95f))
            // Stange
            for (k in 0 until 11) pixel(c, bx, by + k * P, 0xFF5A4030.toInt())
            // Fahne, leicht wehend
            val wave = if (sin(time * 4f + b.number) > 0f) P else 0f
            for (yy in 0 until 5) for (xx in 1 until 7) pixel(c, bx + xx * P, by + yy * P + (if (xx > 3) wave else 0f), if (yy == 0 || yy == 4) Renderer.withAlpha(fc, 255) else fc)
            // Auftrag: rotes Schwert (Angriff) oder blauer Schild (Verteidigung) an der Mastspitze
            val att = b.duty == de.taymaerz.abyssal.core.Duty.ANGRIFF
            val dc = if (att) Pal.DANGER else Pal.BLUE
            if (att) { for (k in 1..4) pixel(c, bx, by - k * P, dc); pixel(c, bx - P, by - P, dc); pixel(c, bx + P, by - P, dc) }
            else { for (k in -1..1) { pixel(c, bx + k * P, by - 4 * P, dc); pixel(c, bx + k * P, by - 3 * P, dc) }; pixel(c, bx, by - 2 * P, dc) }
            // Pips: ein Punkt je Einheit, gold bei vollem Bataillon
            for (k in 0 until b.size) pixel(c, bx + (1 + k % 4) * P + P * 0.5f, by + (1 + k / 4) * P * 1.5f, if (b.full) Pal.GOLD else 0xFFFFFFFF.toInt())
            val act = b.active.keys.firstOrNull() ?: continue
            for (id in b.members) {
                val m = g.creatures.firstOrNull { it.id == id && it.state == CreatureState.AKTIV } ?: continue
                val a = time * 3f + id
                pixel(c, m.x + cos(a) * 0.35f, m.y + 0.2f + sin(a) * 0.18f, act.color, 2)
            }
        }
    }

    // =====================================================================
    // Beobachtung der Welt: Treffer, Tode, Ankünfte, Bauarbeiten
    // =====================================================================

    private class Corpse(val name: String, val x: Float, val y: Float, val flip: Boolean, var t: Float = 0f, var souled: Boolean = false)
    private class Poof(val x: Float, val y: Float, var t: Float = 0f, val big: Boolean = false)
    private class Seen(var x: Float, var y: Float, var hp: Float, var moving: Boolean = false, var flash: Float = 0f, val name: String, var facing: Float)

    private val corpses = ArrayList<Corpse>()
    private val poofs = ArrayList<Poof>()
    private val seenHeroes = IdentityHashMap<Hero, Seen>()
    private val seenCreatures = IdentityHashMap<Creature, Seen>()
    private val seenImps = IdentityHashMap<Imp, Seen>()
    private var tracking = false
    private var lastTiles: Array<Tile>? = null
    private var lastBuildings: IntArray? = null
    private var lastTraps: IntArray? = null
    private var unitTint = 1f

    private fun heroSprite(t: HeroType) = heroSpriteName(t)
    /**
     * Einheiten-Bild je Körper. Neue Fraktions-Einheiten teilen sich die drei Grundkörper und werden
     * über die Palette ihrer Fraktion eingefärbt (Spielerfarbe): Bund natürlich, Asche hell, Stille dunkel.
     */
    private fun bodySprite(b: Body): String = bodySpriteName(b)
    /** Die Gestalt des Vorboten aus der Heldenschmiede (vom Spiel jedes Bild gesetzt). */
    var heraldLook: Body = Body.VORBOTE
    private fun creatureSprite(cr: Creature): String = spriteOverride[cr] ?: mercSpriteName(cr.mercName)
        ?: if (cr.isHerald && heraldLook != Body.VORBOTE) bodySprite(heraldLook) else bodySprite(cr.body)

    /** Eigenes Bild für Figuren, die einen Einheiten-Körper nur als Vorlage nehmen (Bewohner). */
    internal val spriteOverride = HashMap<Creature, String>()
    /** Hängt eine Bildendung an den Namen, vor eventuellen Umwandlungen („knappe#cult“ → „knappe_a#cult“). */
    private fun suffix(base: String, s: String) = if ('#' in base) base.substringBefore('#') + s + "#" + base.substringAfter('#') else base + s

    /** Das laufende Spiel, für Blödsinn je nach Lage (null in Vorschauen). */
    private var world: Game? = null
    /** Jubel: nach einem Sieg über die Welle alle, nach einem erschlagenen Helden die Kreaturen in der Nähe. */
    private var celebrate = 0f
    private var wasWave = false
    private val cheers = HashMap<Int, Float>()
    /** Wo gerade jemand eine Wolke fahren lässt (x, y, Zeit) – Helden daneben halten sich die Nase zu. */
    private val farts = ArrayList<FloatArray>()

    /** Koop: Ein neuer Stand bringt neue Objekte für dieselben Figuren. Ohne Übergabe würde jede neu auftauchen. */
    fun carry(m: de.taymaerz.abyssal.core.Carried, g: Game) {
        for ((o, n) in m.heroes) seenHeroes.remove(o)?.let { seenHeroes[n] = it }
        for ((o, n) in m.creatures) seenCreatures.remove(o)?.let { seenCreatures[n] = it }
        if (m.heroes.isEmpty() && m.creatures.isEmpty() && seenCreatures.keys.none { it in g.creatures }) { seenHeroes.clear(); seenCreatures.clear(); seenImps.clear(); tracking = false }
    }

    private fun track(g: Game, dt: Float) {
        world = g
        if (wasWave && !g.waveActive && g.heroes.isEmpty() && !g.gameOver) celebrate = 6f
        wasWave = g.waveActive
        celebrate = max(0f, celebrate - dt)
        if (cheers.isNotEmpty()) { val it = cheers.entries.iterator(); while (it.hasNext()) { val e = it.next(); e.setValue(e.value - dt); if (e.value <= 0f) it.remove() } }
        // Helden: Ankunft, Bewegung, Treffer, Tod
        val alive = IdentityHashMap<Any, Boolean>()
        for (h in g.heroes) {
            alive[h] = true
            val s = seenHeroes[h]
            if (s == null) {
                seenHeroes[h] = Seen(h.x, h.y, h.hp, name = h.chief?.sprite ?: heroSprite(h.type), facing = h.facing)
                if (tracking) { poofs += Poof(h.x, h.y + 0.1f); onSound?.invoke("hero") }
            } else {
                s.moving = abs(h.x - s.x) + abs(h.y - s.y) > 0.0005f
                if (h.hp < s.hp - 0.01f) s.flash = 0.12f
                s.x = h.x; s.y = h.y; s.hp = h.hp; s.facing = h.facing
                s.flash = max(0f, s.flash - dt)
            }
        }
        val gone = seenHeroes.keys.filter { it !in alive }
        for (h in gone) {
            val s = seenHeroes.remove(h)!!
            val died = g.effects.any { it.kind == EffectKind.DEATH && abs(it.x - s.x) < 0.7f && abs(it.y - s.y) < 0.7f }
            if (died) {
                corpses += Corpse(s.name, s.x, s.y, s.facing < 0)
                for (cr in g.creatures) if (abs(cr.x - s.x) + abs(cr.y - s.y) < 2.5f) cheers[cr.id] = 1.8f
            }
        }
        for (cr in g.creatures) {
            val s = seenCreatures[cr]
            if (s == null) {
                seenCreatures[cr] = Seen(cr.x, cr.y, cr.hp, name = bodySprite(cr.body), facing = cr.facing)
                if (tracking) { poofs += Poof(cr.x, cr.y + 0.1f); onSound?.invoke("spawn") }
            } else {
                if (cr.hp < s.hp - 0.01f) s.flash = 0.12f
                s.x = cr.x; s.y = cr.y; s.hp = cr.hp
                s.flash = max(0f, s.flash - dt)
            }
        }
        seenCreatures.keys.retainAll(g.creatures.toSet())
        for (imp in g.imps) {
            if (seenImps[imp] == null) {
                seenImps[imp] = Seen(imp.x, imp.y, 0f, name = "imp", facing = imp.facing)
                if (tracking) { poofs += Poof(imp.x, imp.y + 0.1f); onSound?.invoke("spawn") }
            }
        }
        seenImps.keys.retainAll(g.imps.toSet())
        tracking = true

        val itC = corpses.iterator()
        while (itC.hasNext()) {
            val cp = itC.next(); cp.t += dt
            if (cp.t > 0.9f && !cp.souled) {
                cp.souled = true
                onSound?.invoke("soul")
                repeat(6) { particles += Particle(cp.x + (Math.random().toFloat() - 0.5f) * 0.5f, cp.y, 0f, -0.6f - Math.random().toFloat() * 0.5f, 1.2f, 1.2f, 0.04f, col(0xFFE8F0FF), 0f, true) }
            }
            if (cp.t > 1.6f) itC.remove()
        }
        val itP = poofs.iterator()
        while (itP.hasNext()) { val p = itP.next(); p.t += dt; if (p.t > 0.45f) itP.remove() }
        // Nachts wirken die Figuren etwas dunkler, bleiben aber scharf und lesbar
        val p = g.dayTime / Balance.DAY_SECONDS
        val target = if (p > 0.85f || p < 0.05f) 0.82f else if (p > 0.6f) 0.9f else 1f
        unitTint += (target - unitTint) * min(1f, dt * 2f)
        val v = (255 * unitTint).toInt().coerceIn(0, 255)
        if (v != unitTintApplied) { unitTintApplied = v; unitFilterCur = if (v >= 255) null else android.graphics.LightingColorFilter(Color.rgb(v, v, v), 0) }
    }

    private var unitTintApplied = 255
    private var unitFilterCur: android.graphics.ColorFilter? = null

    /** Beim Umbau der Karte: Staubwolken, wo gegraben, gebaut oder eine Falle gestellt wurde. */
    private fun worldChanged(g: Game) {
        val lt = lastTiles; val lb = lastBuildings; val ltr = lastTraps
        if (lt != null && lb != null && ltr != null && lt.size == g.tiles.size) {
            val dug = ArrayList<Int>(); val built = ArrayList<Int>(); val trapped = ArrayList<Int>()
            for (i in g.tiles.indices) {
                if (!g.own(i % g.W, i / g.W)) continue
                if ((lt[i].diggable || lt[i] == Tile.HARD) && g.tiles[i] == Tile.FLOOR) dug += i
                if (lb[i] < 0 && g.building[i] >= 0) built += i
                if (ltr[i] < 0 && g.trap[i] >= 0) trapped += i
            }
            // Ein neues oder geladenes Spiel ändert alles auf einmal: dann keine Wolken
            if (dug.size + built.size + trapped.size <= 8) {
                for (i in dug) {
                    val x = i % g.W + 0.5f; val y = i / g.W + 0.5f
                    poofs += Poof(x, y + 0.2f, big = true)
                    burst(x, y, col(0xFF8E7660), 8, 1.4f, gravity = 3.5f)
                    burst(x, y, col(0xFF4C3D33), 6, 1.0f, gravity = 3.5f)
                }
                for (i in built) {
                    val x = i % g.W + 0.5f; val y = i / g.W + 0.5f
                    poofs += Poof(x, y + 0.2f, big = true); burst(x, y, Pal.GOLD, 10, 1.6f, glow = true)
                }
                for (i in trapped) poofs += Poof(i % g.W + 0.5f, i / g.W + 0.6f)
                if (built.isNotEmpty()) onSound?.invoke("built")
                if (trapped.isNotEmpty()) onSound?.invoke("trap")
            }
        }
        lastTiles = g.tiles.copyOf(); lastBuildings = g.building.copyOf(); lastTraps = g.trap.copyOf()
    }

    // ---------- Figuren ----------

    /**
     * Schrittfolge: Schritt, Stand (1 Pixel hoch), Beine beisammen, Stand.
     * Im Stehen atmen sie mit Nachschwingen: erst sinkt der Oberkörper, beim Einatmen
     * hebt sich der Rumpf zuerst und der Kopf folgt einen Takt später – so wirkt er nicht festgeschraubt.
     */
    private fun cycle(base: String, moving: Boolean, time: Float, phase: Float, fps: Float = 8f): Pair<String, Float> {
        if (!moving) {
            val t = (time * 0.8f + phase) % 2f
            return when {
                t < 0.9f -> base
                t < 1.6f -> "$base#breath"
                t < 1.85f -> "$base#settle"
                else -> base
            } to 0f
        }
        return when (((time * fps + phase).toInt()) and 3) {
            0 -> suffix(base, "_w1").let { if (Sprites.has(it)) it else "$base#step1" } to 0f
            1 -> base to P
            2 -> suffix(base, "_w2").let { if (Sprites.has(it)) it else "$base#step2" } to 0f
            else -> base to P
        }
    }

    private fun flash(c: Canvas, name: String, flip: Boolean, ox: Float, oy: Float, scale: Float = 1f) {
        blit(c, if (flip) Sprites.getFlipped(name) else Sprites.get(name), ox, oy, scale, flashPaint, 220)
    }

    fun drawImp(c: Canvas, imp: Imp, time: Float, scale: Float, held: Boolean = false) {
        val working = imp.task >= 0 && imp.path.isEmpty() && !imp.held && !held
        val walking = imp.path.isNotEmpty() || held
        val phase = imp.x * 3f + imp.y * 5f
        val flip = imp.facing < 0
        val (name0, lift) = if (held) cycle("imp", true, time, phase, 14f) else cycle("imp", walking, time, phase)
        val name = name0 + (world?.let { factionRecolor('i', it.faction) } ?: "")
        if (!held) shadow(c, imp.x, imp.y + 0.36f * scale, 0.22f * scale)
        // Wichtel-Blödsinn: tanzt und hüpft, wenn gerade nichts zu tun ist – und ab und zu mehr.
        val idle = !working && !walking
        val impId = System.identityHashCode(imp)
        val gw = world
        val gag = when {
            impId in forceGags -> forced(impId, time)
            !idle -> null
            gw != null && celebrate > 0f -> looping(Gag.JUBEL, time, impId)
            gw != null && !gw.waveActive && gw.secondsToWave in 0f..10f -> looping(Gag.VERSTECKEN, time, impId)
            gw != null && gw.food <= 0f -> gagOf(impId, time, arrayOf(Gag.NAGEN, Gag.NAGEN, Gag.NICKERCHEN), 6f)
            else -> gagOf(impId, time, impGags, 7f)
        }
        var dance = if (idle && gag == null) sin(time * 6.2f + phase) * 0.7f else 0f
        var hop = if (idle && gag == null) {
            val h = (time * 0.9f + phase) % 4.1f
            if (h < 0.22f) (1f - h / 0.22f) * 2f else 0f
        } else 0f
        var body = name; var sink = 0f
        var pickAt: Triple<Float, Float, String>? = null // Hacke in der Luft: dx, dy (Kunstpixel), Bild
        var dazed = false; var asleep = false
        if (gag != null) {
            val t = gag.t
            when (gag.kind) {
                Gag.JONGLIEREN -> {
                    // Zwei Würfe: die Hacke wirbelt über dem Kopf
                    val u = (t % 0.9f) / 0.9f
                    val spin = arrayOf("pick_up", "pick_mid", "pick_down", "pick_mid#rotR")[((t * 12f).toInt()) and 3]
                    pickAt = Triple((if (flip) -1f else 1f) * sin(u * PI.toFloat()) * 2f, -4f * 10f * u * (1f - u), spin)
                    if (u < 0.12f || u > 0.9f) sink = 1f
                }
                Gag.SELBSTTREFFER -> when {
                    t < 0.35f -> pickAt = Triple(0f, 0f, "pick_up")
                    t < 0.45f -> pickAt = Triple(if (flip) 3f else -3f, -5f, "pick_down#rotL")
                    else -> { sink = if (t < 0.6f) 2f else 1f; dazed = true; dance = sin(t * 9f) * 1f }
                }
                Gag.JUBEL -> hop = abs(sin(t * PI.toFloat() * 3.6f)) * 3f
                Gag.VERSTECKEN -> {
                    // Duckt sich hinter die Hacke und schlottert
                    sink = 2f; dance = if (((t * 26f).toInt() and 1) == 1) 0.5f else -0.5f
                    pickAt = Triple(if (flip) -2f else 2f, -1f, "pick_up")
                }
                Gag.NAGEN -> {
                    // Vor Hunger an der Hacke knabbern
                    pickAt = Triple(if (flip) 3f else -3f, -3f + (if (sin(t * 40f) > 0f) 1f else 0f), "pick_mid")
                }
                Gag.NICKERCHEN -> when {
                    t < 2.4f -> { body = "imp#${if (flip) "rotL" else "rotR"}" + name.substringAfter(name0, ""); sink = 3f; asleep = true; pickAt = Triple(if (flip) -6f else 6f, 2f, "pick_mid#rotR") }
                    else -> hop = 3f
                }
                else -> gag.kind.trick?.pose(t)?.let { p -> dance = p.dx; hop = p.hop; dazed = p.dizzy }
            }
        }
        val (ox, oy) = unit(c, body, imp.x + dance * P * scale, imp.y + 0.4f * scale - lift * scale - hop * P * scale + sink * P * scale, flip, scale)
        if (dazed) stars(c, imp.x, oy + 3 * P * scale, time, 0.18f * scale)
        if (asleep) snore(c, imp.x, oy + 8 * P * scale, time + phase, scale)
        val trick = gag?.kind?.trick
        if (trick != null && gag != null) drawTrick(c, trick, gag.t, ox, oy, Sprites.top(body), flip, scale)
        pickAt?.let { (dx, dy, img) ->
            blit(c, if (flip) Sprites.getFlipped(img) else Sprites.get(img), ox + dx * P * scale, oy + dy * P * scale, scale)
        }
        // Spitzhacke: ausholen, durchziehen, zuschlagen
        val pick = if (working) {
            val p = (time * 2.2f + phase) % 1f
            if (p < 0.45f) "pick_up" else if (p < 0.6f) "pick_mid" else {
                if (p < 0.7f) {
                    val tipX = if (flip) 2 else 13
                    dot(c, ox, oy, tipX, 15, Sprites.PALETTE['L']!!, flip = false, scale = scale)
                    dot(c, ox, oy, tipX + (if (flip) -1 else 1), 14, Sprites.PALETTE['l']!!, flip = false, scale = scale)
                }
                "pick_down"
            }
        } else "pick_mid"
        if (pickAt == null && trick == null) blit(c, if (flip) Sprites.getFlipped(pick) else Sprites.get(pick), ox, oy, scale)
        if (imp.boost > 0f) {
            val k = ((time * 6f).toInt()) % 4
            val gold = Pal.GOLD
            val pts = listOf(1 to 2, 14 to 4, 2 to 12, 13 to 11)
            val (sx, sy) = pts[k]
            dot(c, ox, oy, sx, sy, Sprites.PALETTE['W']!!, scale = scale)
            dot(c, ox, oy, sx - 1, sy, gold, scale = scale); dot(c, ox, oy, sx + 1, sy, gold, scale = scale)
            dot(c, ox, oy, sx, sy - 1, gold, scale = scale); dot(c, ox, oy, sx, sy + 1, gold, scale = scale)
        }
    }

    // ---------- Gebastelte Kreaturen: Teile und Ausrüstung ----------

    private fun itemTint(i: de.taymaerz.abyssal.core.Item): Int = when {
        i.gold < 50 -> col(0xFFB07A48)
        i.gold < 150 -> col(0xFFB8C0C8)
        i.gold < 300 -> Pal.GOLD
        else -> col(0xFF7FD0FF)
    }

    /** Hinter dem Körper: Flügel, Schwanz, weitere Köpfe. */
    private fun drawCraftBack(c: Canvas, cr: de.taymaerz.abyssal.core.Crafted, ox: Float, oy: Float, flip: Boolean, scale: Float, time: Float, k: Int, base: String, gm: Geo) {
        val top = Sprites.top(base)
        val d = cr.design
        val st = cr.base
        // Umhang hinter dem Rücken: weht nach hinten, der Saum flattert
        cr.inv.worn["UMHANG#0"]?.let { u ->
            val t = scale(itemTint(u), 0.7f); val dark = scale(t, 0.7f)
            val y0 = (top + 4).coerceAtMost(gm.chestY - 1)
            val wave = if (sin(time * 3f) > 0f) 1 else 0
            dot(c, ox, oy, 2 - wave, y0, k, 11, 14 - y0, flip, scale)
            dot(c, ox, oy, 3 - wave, y0 + 1, t, 9, 12 - y0, flip, scale)
            dot(c, ox, oy, 3 - wave, 12 - wave, dark, 3, 1, flip, scale)
        }
        if (st.wings) {
            val src = d.source(de.taymaerz.abyssal.core.PartSlot.FLUEGEL)
            val wing = col(src.look.color.toLong() and 0xFFFFFFFFL).let { scale(it, 0.6f) }; val edge = scale(wing, 1.4f)
            val f = ((time * 8f).toInt()) % 3
            for (side in 0..1) {
                val fl = side == 1
                dot(c, ox, oy, 0, 2 + f, k, 4, 6 - f, fl, scale); dot(c, ox, oy, 1, 3 + f, wing, 3, 4 - f, fl, scale)
                dot(c, ox, oy, 1, 3 + f, edge, 3, 1, fl, scale)
            }
        }
        if (st.tail) {
            val src = d.source(de.taymaerz.abyssal.core.PartSlot.SCHWANZ)
            val tc = scale(src.look.color, 0.8f)
            val sway = if (sin(time * 3f) > 0f) 1 else 0
            if (src == de.taymaerz.abyssal.core.Species.SKORPION) {
                // Segmentierter Bogen mit Stachel über dem Rücken
                val pts = listOf(1 to 12, 0 to 10, 0 to 8, 1 to 6, 2 to 4, 4 to 3)
                pts.forEach { (px, py) -> dot(c, ox, oy, px + sway, py, k, 2, 2, flip, scale); dot(c, ox, oy, px + sway, py, tc, 1, 1, flip, scale) }
                dot(c, ox, oy, 5 + sway, 4, Sprites.PALETTE['y']!!, 1, 1, flip, scale)
            } else {
                for (n in 0 until 4) dot(c, ox, oy, 3 - n + (if (n > 1) sway else 0), 12 - n / 2, tc, 1, 1, flip, scale)
            }
        }
    }

    /** Weitere Häupter vor dem Rumpf (sonst verdeckt ihn der Körper). */
    private fun drawExtraHeads(c: Canvas, cr: de.taymaerz.abyssal.core.Crafted, ox: Float, oy: Float, flip: Boolean, scale: Float, time: Float, k: Int, base: String, gm: Geo) {
        val d = cr.design; val st = cr.base
        if (st.heads > 1) {
            // Weitere Häupter auf langen Hälsen, gestaffelt hinter dem ersten Kopf; jedes nickt im eigenen Takt
            val hc = d.source(de.taymaerz.abyssal.core.PartSlot.KOPF).look.color
            val light = scale(hc, 1.25f); val neck = scale(hc, 0.75f)
            val (hx, hy) = headAt(base)
            val spots = listOf(hx - 8 to hy - 3, hx - 3 to hy - 6)
            for (h in 0 until (st.heads - 1).coerceAtMost(2)) {
                val (x0, y0) = spots[h]
                val bob = if (sin(time * 4f + h * 2.1f) > 0f) 1 else 0
                // Hals: schräg vom Kopf zur Brust
                for (n in 0..4) { val nx = x0 + 2 + (7 - x0 - 2) * n / 4; val ny = y0 + 4 + bob + (gm.chestY - y0 - 4) * n / 4
                    dot(c, ox, oy, nx - 1, ny - 1, k, 4, 4, flip, scale) }
                // Geschuppter Hals: zwei Pixel breit, abwechselnd hell und dunkel
                for (n in 0..4) { val nx = x0 + 2 + (7 - x0 - 2) * n / 4; val ny = y0 + 4 + bob + (gm.chestY - y0 - 4) * n / 4
                    dot(c, ox, oy, nx, ny, neck, 2, 2, flip, scale); dot(c, ox, oy, nx, ny, if (n % 2 == 0) light else neck, 1, 1, flip, scale) }
                // Schlangenkopf mit Horn, Auge, Zähnen und züngelnder Zunge, heller als der Körper
                val y = y0 + bob
                val tongue = sin(time * 3.3f + h * 1.7f) > 0.55f
                val pal = mapOf('k' to k, 'L' to scale(hc, 1.45f), 'M' to light, 'D' to scale(hc, 0.6f),
                    'y' to Sprites.PALETTE['y']!!, 'w' to Sprites.PALETTE['W']!!, 'R' to Sprites.PALETTE['R']!!, 'h' to Sprites.PALETTE['w']!!)
                val rows = if (tongue) HYDRA_HEAD_T else HYDRA_HEAD
                for ((ry, row) in rows.withIndex()) for ((rx, ch) in row.withIndex()) {
                    val col = pal[ch] ?: continue
                    dot(c, ox, oy, x0 - 1 + rx, y - 2 + ry, col, 1, 1, flip, scale)
                }
            }
        }
    }

    /** Kopfmitte einer Figur: Mitte der Augen, sonst oben in der Mitte. */
    private val HYDRA_HEAD = listOf(
        "..k.....",
        ".khk....",
        ".kkkkk..",
        "kLLLMMk.",
        "kLykMMMk",
        "kMMMMMMk",
        "kDwDwDk.",
        ".kkkkk..",
    )
    /** Dasselbe Haupt mit gespaltener Zunge. */
    private val HYDRA_HEAD_T = HYDRA_HEAD.mapIndexed { i, r -> when (i) { 6 -> "kDwDwDkR"; 7 -> ".kkkkk.R"; else -> r } }

    private fun headAt(base: String): Pair<Int, Int> {
        val e = Sprites.eyes(base)
        return if (e.isEmpty()) 8 to Sprites.top(base) + 3 else e.sumOf { it.first } / e.size to e.minOf { it.second }
    }

    /** Waffe und Rüstung aus der Waffenschmiede: eigene Bilder, ausgerichtet an Kopf und Hand der Einheit. */
    private fun drawGear(c: Canvas, cr: Creature, base: String, ox: Float, oy: Float, headDx: Float, headDy: Float, flip: Boolean, scale: Float, attacking: Boolean) {
        if (cr.arms == null && cr.mail == null) return
        val (hx, hy) = headAt(base)
        fun put(g: de.taymaerz.abyssal.core.Gear, dx: Float, dy: Float) {
            val n = "g_" + g.name.lowercase()
            blit(c, if (flip) Sprites.getFlipped(n) else Sprites.get(n), ox + (if (flip) -dx else dx) * P * scale, oy + dy * P * scale, scale)
        }
        cr.mail?.let {
            if (it == de.taymaerz.abyssal.core.Gear.TOPFHELM) put(it, (hx - 7).toFloat() + headDx, (hy - 5).toFloat() + headDy)
            else put(it, (hx - 7).coerceIn(-1, 1).toFloat(), (hy - 6).coerceIn(-2, 3).toFloat())
        }
        cr.arms?.let { put(it, 0f, if (attacking) 2f else 0f) }
    }

    /** Ein Schmiedestück für sich, mittig (Menüs). */
    fun drawGearIcon(c: Canvas, g: de.taymaerz.abyssal.core.Gear) {
        val b = Sprites.get("g_" + g.name.lowercase())
        val m = iconShift.getOrPut(g) {
            val px = (0 until b.width * b.height).filter { Color.alpha(b.getPixel(it % b.width, it / b.width)) > 0 }
            val xs = px.map { it % b.width }; val ys = px.map { it / b.width }
            if (px.isEmpty()) 0 to 0 else (b.width - 1 - xs.min() - xs.max()) / 2 to (b.height - 1 - ys.min() - ys.max()) / 2
        }
        blit(c, b, m.first * P, m.second * P)
    }
    private val iconShift = HashMap<de.taymaerz.abyssal.core.Gear, Pair<Int, Int>>()

    /** Vor dem Körper: Helm, Waffen und Schilde in den Händen. */
    private fun drawCraftFront(c: Canvas, cr: de.taymaerz.abyssal.core.Crafted, ox: Float, oy: Float, flip: Boolean, scale: Float, time: Float, k: Int, gm: Geo, attacking: Boolean, base: String) {
        val worn = cr.inv.worn
        worn["HELM#0"]?.let { h ->
            // Der Helm sitzt über den Augen auf dem Kopf, nicht in der Luft
            val t = itemTint(h); val (hx, hy) = headAt(base)
            val x = (hx - 3).coerceIn(0, 10); val y = hy - 4
            dot(c, ox, oy, x, y, k, 7, 4, flip, scale); dot(c, ox, oy, x + 1, y + 1, t, 5, 2, flip, scale); dot(c, ox, oy, x + 1, y + 1, scale(t, 1.3f), 5, 1, flip, scale)
            dot(c, ox, oy, x, y + 3, scale(t, 0.7f), 7, 1, flip, scale)
            if (h == de.taymaerz.abyssal.core.Item.HOERNERHELM || h == de.taymaerz.abyssal.core.Item.KRONE) {
                dot(c, ox, oy, x - 1, y - 2, k, 3, 3, flip, scale); dot(c, ox, oy, x + 5, y - 2, k, 3, 3, flip, scale)
                dot(c, ox, oy, x, y - 1, t, 1, 2, flip, scale); dot(c, ox, oy, x + 6, y - 1, t, 1, 2, flip, scale)
            }
        }
        for ((n, hx) in listOf(gm.handR, gm.handL).withIndex()) {
            val item = worn["HAND#$n"] ?: continue
            val t = itemTint(item)
            if (item.slot == de.taymaerz.abyssal.core.ItemSlot.SCHILD) {
                dot(c, ox, oy, hx - 1, gm.handY - 2, k, 4, 5, flip, scale); dot(c, ox, oy, hx, gm.handY - 1, t, 2, 3, flip, scale)
            } else {
                val up = if (attacking && n == 0) 2 else 0
                dot(c, ox, oy, hx, gm.handY - 6 + up, k, 2, 7, flip, scale)
                dot(c, ox, oy, hx, gm.handY - 6 + up, t, 1, 6, flip, scale)
                dot(c, ox, oy, hx - 1, gm.handY - 1 + up, scale(t, 0.7f), 3, 1, flip, scale)
            }
        }
        worn["RUESTUNG#0"]?.let { a -> dot(c, ox, oy, 6, gm.chestY, scale(itemTint(a), 0.85f), 4, 2, flip, scale) }
        worn["UMHANG#0"]?.let { u -> dot(c, ox, oy, 5, gm.chestY - 1, k, 6, 1, flip, scale); dot(c, ox, oy, 7, gm.chestY - 1, Pal.GOLD, 2, 1, flip, scale) }
    }

    private class Geo(val eyes: List<Pair<Int, Int>>, val mouthY: Int, val handL: Int, val handR: Int, val handY: Int, val chestY: Int)
    private val geo = mapOf(
        Body.ROTZAHN to Geo(listOf(5 to 6, 10 to 6), 8, 1, 14, 11, 10),
        Body.MOOSSPAEHER to Geo(listOf(7 to 6, 10 to 6), 7, 3, 12, 11, 9),
        Body.SCHLACKENHAND to Geo(listOf(5 to 5, 10 to 5), 7, 2, 13, 11, 9),
        Body.UEBERLAEUFER to Geo(listOf(6 to 5, 8 to 5), 8, 2, 13, 10, 9),
    )

    /** Neue Körper (Asche, Stille) nutzen dieselben Ankerpunkte wie die Goblins. */
    private val defaultGeo = Geo(listOf(6 to 6, 9 to 6), 8, 2, 13, 11, 10)

    private enum class Gag(val len: Float, val trick: Trick? = null) {
        // Kunststücke mit Requisiten (für alle, siehe [Trick])
        BAELLE(Trick.BAELLE.len, Trick.BAELLE), FACKELN(Trick.FACKELN.len, Trick.FACKELN), FEUERSPUCKEN(Trick.FEUERSPUCKEN.len, Trick.FEUERSPUCKEN), KARTEN(Trick.KARTEN.len, Trick.KARTEN), WHISKY(Trick.WHISKY.len, Trick.WHISKY),
        SEILSPRINGEN(Trick.SEILSPRINGEN.len, Trick.SEILSPRINGEN), JOJO(Trick.JOJO.len, Trick.JOJO), SEIFENBLASEN(Trick.SEIFENBLASEN.len, Trick.SEIFENBLASEN), FLOETE(Trick.FLOETE.len, Trick.FLOETE), ZAUBERHUT(Trick.ZAUBERHUT.len, Trick.ZAUBERHUT),
        // Kreaturen
        KOPFWURF(1.6f), KOPFLOS(2.6f), DRIBBELN(3.0f), PIROUETTE(0.9f), HINFALLEN(1.8f), TANZ(1.2f), EINSCHLAFEN(3.2f), NIESEN(1.3f), FURZ(1.6f),
        // Wichtel
        // Kreaturen je nach Lage
        JUBEL(99f), ZITTERN(99f), MAGEN(2.0f), KRUEMEL(2.2f), SCHMOLLEN(2.0f), HEULEN(1.8f), SCHWITZEN(1.8f),
        // Wichtel
        JONGLIEREN(1.8f), SELBSTTREFFER(1.6f), NICKERCHEN(3.0f), VERSTECKEN(99f), NAGEN(1.6f),
        // Helden
        KAEMMEN(1.6f), POSE(1.0f), STOLPERN(1.2f), SCHLOTTERN(99f), NASE(99f),
    }
    private class GagNow(val kind: Gag, val t: Float)
    private val tricks = Gag.entries.filter { it.trick != null }.toTypedArray()
    private val bonyGags = tricks + arrayOf(Gag.KOPFWURF, Gag.KOPFLOS, Gag.KOPFLOS, Gag.DRIBBELN, Gag.PIROUETTE, Gag.TANZ, Gag.EINSCHLAFEN, Gag.FURZ)
    private val plainGags = tricks + arrayOf(Gag.PIROUETTE, Gag.HINFALLEN, Gag.TANZ, Gag.EINSCHLAFEN, Gag.NIESEN, Gag.FURZ)
    private val impGags = arrayOf(Gag.WHISKY, Gag.KARTEN, Gag.SEILSPRINGEN, Gag.FLOETE, Gag.JONGLIEREN, Gag.SELBSTTREFFER, Gag.NICKERCHEN)
    private val heroGags = arrayOf(Gag.BAELLE, Gag.KARTEN, Gag.WHISKY, Gag.JOJO, Gag.ZAUBERHUT, Gag.KAEMMEN, Gag.POSE, Gag.STOLPERN)
    private fun bonyPool(bony: Boolean) = if (bony) bonyGags else plainGags

    /** Eine Lage-Animation, die durchläuft, solange die Lage anhält. */
    private fun looping(kind: Gag, time: Float, id: Int) = GagNow(kind, (time + (id and 0xFF) * 0.37f) % 4f)

    /**
     * Blödsinn je nach Lage: Jubel nach Siegen, Zittern vor der Welle; bei Hunger, schlechter Stimmung,
     * Blutmond oder im Biom (Eis, Hölle, Moos) werden die passenden Gags häufiger.
     */
    /**
     * Für Animationsbilder (Tests): erzwingt einen Gag je Figur. Schlüssel ist die Kreatur-ID bzw. für Wichtel und
     * Helden der identityHashCode, Wert der Name des Gags. Der Gag läuft dann in Schleife mit kurzer Pause.
     */
    internal val forceGags = HashMap<Int, String>()
    private fun forced(key: Int, time: Float): GagNow? {
        val name = forceGags[key] ?: return null
        val kind = Gag.valueOf(name)
        val len = if (kind.len > 10f) 3f else kind.len
        val t = time % (len + 0.6f)
        return if (t < len) GagNow(kind, t) else null
    }

    private fun creatureGag(cr: Creature, time: Float, bony: Boolean): GagNow? {
        if (cr.id in forceGags) return forced(cr.id, time)
        val g = world
        if (g != null) {
            if (celebrate > 0f || cr.id in cheers) return looping(Gag.JUBEL, time, cr.id)
            if (!g.waveActive && g.secondsToWave in 0f..10f) return looping(Gag.ZITTERN, time, cr.id)
        }
        val extra = ArrayList<Gag>(4)
        if (g != null) {
            if (g.food <= 0f) extra += if (bony) Gag.KRUEMEL else Gag.MAGEN
            if (g.mood < 30f) extra += Gag.SCHMOLLEN
            if (g.bloodMoon) extra += Gag.HEULEN
            when (g.biomeAt(cr.x, cr.y)) {
                de.taymaerz.abyssal.core.Biome.EIS -> extra += Gag.HINFALLEN
                de.taymaerz.abyssal.core.Biome.HOELLE -> extra += Gag.SCHWITZEN
                de.taymaerz.abyssal.core.Biome.MOOS -> extra += Gag.NIESEN
                else -> {}
            }
        }
        val pool = bonyPool(bony)
        // Lage-Gags kommen dreifach in den Topf und öfter dran
        return if (extra.isEmpty()) gagOf(cr.id, time, pool)
        else gagOf(cr.id, time, (pool.toList() + extra + extra + extra).toTypedArray(), 6f)
    }

    /** Etwa alle 20 s macht eine Figur Blödsinn; welchen, hängt von Runde und Figur ab. */
    private fun gagOf(id: Int, time: Float, pool: Array<Gag>, every: Float = 9f): GagNow? {
        val period = every + (id and 3) * 1.5f
        val local = time + (id and 0xFFFF) * 2.3f
        val n = floor(local / period).toInt()
        if (((n * 13 + id) and 1) == 1) return null
        val kind = pool[((n * 7919 + id * 31) and 0x7fffffff) % pool.size]
        val t = local - n * period
        return if (t < kind.len) GagNow(kind, t) else null
    }

    /** Requisiten eines Kunststücks rund um eine Figur, deren Bild bei ([ox], [oy]) beginnt. */
    private fun drawTrick(c: Canvas, tr: Trick, t: Float, ox: Float, oy: Float, top: Int, flip: Boolean, scale: Float = 1f) =
        tr.draw(t, top) { dx, dy, col, w, h -> dot(c, ox, oy, dx, dy, Sprites.PALETTE.getValue(col), w, h, flip, scale) }

    /** Sternchen kreisen über einem Kopf. */
    private fun stars(c: Canvas, x: Float, y: Float, time: Float, r: Float = 0.22f) {
        for (n in 0 until 3) {
            val a = time * 6f + n * 2.1f
            pixel(c, x + cos(a) * r, y + sin(a) * 0.08f, if (n == 1) Pal.GOLD else Sprites.PALETTE['y']!!)
        }
    }

    /** Schnarch-Zs steigen auf. */
    private fun snore(c: Canvas, x: Float, y: Float, time: Float, scale: Float = 1f) {
        val k = time * 1.2f % 1f
        blit(c, Sprites.get("zz"), x + 0.1f + (if (k > 0.5f) P else 0f), y - 0.35f - k * 0.3f, scale, alpha = if (k < 0.8f) 255 else 120)
    }

    /** Ein Glitzerstern (Bling). */
    private fun bling(c: Canvas, x: Float, y: Float, big: Boolean) {
        val w = Sprites.PALETTE['W']!!; val g = Pal.GOLD
        pixel(c, x, y, w)
        pixel(c, x - P, y, g); pixel(c, x + P, y, g); pixel(c, x, y - P, g); pixel(c, x, y + P, g)
        if (big) { pixel(c, x - 2 * P, y, w); pixel(c, x + 2 * P, y, w); pixel(c, x, y - 2 * P, w); pixel(c, x, y + 2 * P, w) }
    }

    /** Zeichnet die Zutaten der Lage-Gags rund um eine Figur (Werte < 0 = aus). */
    private fun drawSituation(c: Canvas, base: String, x: Float, ox: Float, oy: Float, scale: Float, dir: Float, time: Float,
                              confetti: Float, sweat: Float, thought: Float, crumbs: Float, cloud: Float, pebble: Float, howl: Float, steam: Float) {
        val top = Sprites.top(base)
        val k = Sprites.PALETTE['k']!!; val w = Sprites.PALETTE['w']!!
        if (confetti >= 0f) {
            val cols = charArrayOf('R', 'y', 'B', 'Z', 'P', 'O')
            for (n in 0 until 6) {
                val f = (confetti * 0.9f + n * 0.17f) % 1f
                val cx = x + (((n * 37) % 11) - 5) * 0.05f * scale + sin(confetti * 4f + n) * 0.05f
                pixel(c, cx, oy + (top - 6 + f * 12f) * P * scale, Sprites.PALETTE[cols[n]]!!)
            }
        }
        if (sweat >= 0f) {
            val f = (sweat * 1.6f) % 1f
            dot(c, ox, oy, 12, top + 1 + (f * 4f).toInt(), Sprites.PALETTE['j']!!, scale = scale, flip = dir < 0)
            if (f > 0.5f) dot(c, ox, oy, 3, top + 2 + (f * 3f).toInt(), Sprites.PALETTE['j']!!, scale = scale, flip = dir < 0)
        }
        if (thought >= 0f) {
            // Denkblase mit Hähnchenkeule
            dot(c, ox, oy, 11, top - 1, w, scale = scale, flip = dir < 0)
            if (thought > 0.7f) dot(c, ox, oy, 12, top - 3, w, 2, 2, scale = scale, flip = dir < 0)
            if (thought > 0.9f) {
                dot(c, ox, oy, 10, top - 10, k, 7, 6, scale = scale, flip = dir < 0); dot(c, ox, oy, 11, top - 9, w, 5, 4, scale = scale, flip = dir < 0)
                dot(c, ox, oy, 12, top - 8, Sprites.PALETTE['T']!!, 2, 2, scale = scale, flip = dir < 0); dot(c, ox, oy, 14, top - 7, Sprites.PALETTE['W']!!, scale = scale, flip = dir < 0)
            }
        }
        if (crumbs >= 0f) {
            // Das Skelett isst – die Krümel fallen durch die Rippen auf den Boden
            for (n in 0 until 5) {
                val u = crumbs - 0.3f - n * 0.15f
                if (u < 0f) continue
                val cy = minOf(15f, top + 6 + u * 16f).toInt()
                dot(c, ox, oy, 7 + (n % 3), cy, if (n % 2 == 0) Sprites.PALETTE['T']!! else Sprites.PALETTE['O']!!, scale = scale)
            }
        }
        if (cloud >= 0f) {
            // Eine kleine Regenwolke über dem Schmollenden
            dot(c, ox, oy, 5, top - 5, Sprites.PALETTE['m']!!, 6, 2, scale = scale); dot(c, ox, oy, 6, top - 6, Sprites.PALETTE['m']!!, 3, 1, scale = scale)
            for (n in 0 until 2) dot(c, ox, oy, 6 + n * 3, top - 3 + (((cloud * 5f + n * 0.5f) % 1f) * 3f).toInt(), Sprites.PALETTE['B']!!, scale = scale)
        }
        if (pebble in 0f..0.8f) {
            val u = pebble / 0.8f
            pixel(c, x - dir * (0.1f + u * 0.6f) * scale, oy + 15 * P * scale - 4f * 0.15f * u * (1f - u) * scale, Sprites.PALETTE['S']!!)
        }
        if (howl >= 0f) {
            // Heulen: eine Wellenlinie steigt aus dem Maul
            for (n in 0 until 5) {
                val f = (howl * 1.5f + n * 0.2f) % 1f
                pixel(c, x + dir * (0.2f + n * 0.04f) * scale + sin(f * 9f) * 0.03f, oy + (top + 2 - f * 6f) * P * scale, Sprites.PALETTE['c']!!)
            }
        }
        if (steam >= 0f) for (n in 0 until 3) {
            val f = (steam * 1.2f + n * 0.33f) % 1f
            pixel(c, x + (n - 1) * 0.1f * scale + sin(f * 6f + n) * 0.03f, oy + (top - f * 6f) * P * scale, if (f < 0.5f) Sprites.PALETTE['A']!! else Sprites.PALETTE['a']!!)
        }
    }

    private var mountedPass = false

    /** Reiter und Reittier: das Tier läuft, der Reiter wippt mit und schlägt vom Sattel aus zu. */
    private fun drawRider(c: Canvas, cr: Creature, m: de.taymaerz.abyssal.core.MountKind, x: Float, y: Float, s: Float, time: Float) {
        val moving = cr.path.isNotEmpty()
        val phase = ((time * 8f + cr.id * 0.7f).toInt()) and 3
        val bob = if (moving) (if (phase and 1 == 1) P else 0f) else if (sin(time * 2f + cr.id) > 0.6f) P else 0f
        val ms = s * MOUNT_SCALE
        shadow(c, x, y + 0.4f * s, 0.46f * s)
        val back = Sprites.saddle(mountSpriteName(m))
        // Sattelhöhe: Beine des Reiters verschwinden hinter dem Rücken des Tiers.
        val lift = (15 - back) * P * ms - 1.5f * P * s
        val dir = if (cr.facing < 0) -1f else 1f
        drawCreature(c, cr, x - dir * P * s, y - lift - bob, s, time)
        val lunge = if (cr.attackAnim > 0.06f) dir * P else 0f
        val name = mountSpriteName(m) + if (moving) (when (phase) { 0 -> "#step1"; 2 -> "#step2"; else -> "" }) else ""
        unit(c, name, x + lunge, y + 0.42f * s - (if (moving) bob * 0.5f else 0f), cr.facing < 0, ms)
    }

    /** Reittiere ohne Reiter stehen im Hort, jedes auf seinem Platz. */
    private fun drawStable(c: Canvas, g: Game, time: Float, drawables: MutableList<Pair<Float, () -> Unit>>) {
        val free = g.mounts.filter { it.rider < 0 }
        if (free.isEmpty()) return
        val tiles = g.room.indices.filter { g.room[it] == RoomType.REITTIERHORT.ordinal && g.building[it] < 0 }
        if (tiles.isEmpty()) return
        for ((n, m) in free.withIndex()) {
            val i = tiles[(n * 4 + 1) % tiles.size]
            val x = i % g.W + 0.5f; val y = i / g.W + 0.5f
            drawables += y to {
                shadow(c, x, y + 0.4f, 0.42f)
                val hop = if ((time + n * 1.3f) % 3.7f < 0.2f) P else 0f
                unit(c, mountSpriteName(m.kind), x, y + 0.42f - hop, sin(time * 0.4f + n * 2f) > 0f, MOUNT_SCALE)
            }
        }
    }

    fun drawCreature(c: Canvas, cr: Creature, x: Float, y: Float, s0: Float, time: Float, held: Boolean = false) {
        // Stufe 3 steht ein Stück größer da (18 statt 16 Kunstpixel), Belagerungsgerät ausgenommen
        val scale = if (cr.body.tier == 3 && cr.body.stats.role != de.taymaerz.abyssal.core.Role.BELAGERER) s0 * 1.125f else s0
        // Im Sattel: erst der Reiter, davor das Tier, das seine Beine verdeckt.
        val steed = cr.mount?.takeIf { !cr.posted && !held && cr.state == CreatureState.AKTIV }
        if (steed != null && !mountedPass) {
            mountedPass = true
            try { drawRider(c, cr, steed, x, y, s0, time) } finally { mountedPass = false }
            return
        }
        val base = creatureSprite(cr)
        // Blödsinn im Leerlauf: alle paar Sekunden schaut die Kreatur zur anderen Seite.
        val idle = cr.path.isEmpty() && cr.attackAnim <= 0.06f && !held && !mountedPass
        val bony = base.startsWith("skelett") || cr.body.faction == de.taymaerz.abyssal.core.Faction.UNTOTE || cr.body.faction == de.taymaerz.abyssal.core.Faction.GRAB
        val tipsy = cr.mind.drunk > 0f && !held
        // Betrunken: Alle paar Sekunden gibt der Boden nach
        if (tipsy && !mountedPass && cr.state == CreatureState.AKTIV && (time + cr.id * 1.3f) % 4.6f < 0.8f) {
            shadow(c, x, y + 0.3f * scale, 0.36f * scale)
            unit(c, "$base#rotR", x, y + 0.45f * scale, cr.facing < 0, scale)
            stars(c, x, y + 0.1f, time, 0.22f * scale); drunkBubbles(c, x, y, time, scale)
            return
        }
        val merry = cr.mind.emote == de.taymaerz.abyssal.core.Emote.FREUDE
        val gag = if (idle && !tipsy && !merry && cr.craft == null && cr.state != CreatureState.VERWUNDET) creatureGag(cr, time, bony) else null
        val lookAround = gag == null && idle && ((time * 0.31f + cr.id * 0.37f) % 3.4f) < 0.5f
        var flip = if (lookAround) cr.facing >= 0 else cr.facing < 0
        val seen = seenCreatures[cr]
        if (cr.state == CreatureState.VERWUNDET) {
            // Niedergestreckt: liegt auf der Seite, dunkel, schnarcht
            shadow(c, x, y + 0.3f * scale, 0.36f * scale)
            unit(c, "$base#rotR", x, y + 0.45f * scale, flip, scale, dimPaint)
            val z = Sprites.get("zz")
            val k = ((time * 1.2f + cr.id) % 1f)
            blit(c, z, x + 0.1f + (if (k > 0.5f) P else 0f), y - 0.35f - k * 0.3f, scale, alpha = if (k < 0.8f) 255 else 120)
            return
        }
        val gm = geo[cr.body] ?: defaultGeo
        val moving = (cr.path.isNotEmpty() && !mountedPass) || held
        val attacking = cr.attackAnim > 0.06f
        var (frame, lift) = when {
            attacking -> (if (cr.body == Body.SCHLACKENHAND || (cr.body == Body.VORBOTE && heraldLook == Body.VORBOTE)) "schlacke#hot" else suffix(base, "_a").let { if (Sprites.has(it)) it else "$base#lunge" }) to 0f
            held -> cycle(base, true, time, cr.id.toFloat(), 14f)
            else -> cycle(base, moving, time, cr.id * 1.7f)
        }
        // Blödsinn: Kopf werfen, Kopf verlieren, Pirouette, Hinfallen, Tanzen
        var head: String? = null; var headDx = 0f; var headDy = 0f; var headFlip = false
        var gagHop = 0f; var gagDy = 0f; var gagDx = 0f; var dizzy = false; var zz = false; var alarm = false
        var sneeze = -1f; var fart = -1f
        var confetti = -1f; var sweat = -1f; var thought = -1f; var crumbs = -1f; var cloud = -1f; var pebble = -1f; var howl = -1f; var steam = -1f
        val dir = if (cr.facing < 0) -1f else 1f
        if (merry) gagHop = kotlin.math.floor(abs(sin(time * 9f + cr.id)) * 5f)
        if (tipsy) { gagDx = kotlin.math.floor(sin(time * 2.3f + cr.id) * 3f + 0.5f); dizzy = true; if (sin(time * 1.1f + cr.id) > 0.6f) flip = !flip }
        if (gag != null) {
            val t = gag.t
            frame = base; lift = 0f
            when (gag.kind) {
                Gag.KOPFWURF -> {
                    // Den Schädel hochwerfen, er dreht sich in der Luft und landet wieder auf dem Hals
                    frame = "$base#nohead"; head = "$base#headonly"
                    val u = ((t - 0.15f) / 1.1f).coerceIn(0f, 1f)
                    headDy = -4f * 13f * u * (1f - u) - (if (t < 0.15f) 1f else 0f)
                    headDx = sin(u * PI.toFloat()) * 2f * dir
                    headFlip = u in 0.01f..0.99f && ((t * 9f).toInt() and 1) == 1
                    if (t in 1.25f..1.4f) gagDy = 1f // Plumps
                }
                Gag.KOPFLOS -> {
                    // Der Kopf fällt ab, rollt weg, der Körper sucht ihn und setzt ihn wieder auf
                    frame = "$base#nohead"; head = "$base#headonly"
                    val drop = Sprites.headDrop(base).toFloat()
                    when {
                        t < 0.45f -> { val u = t / 0.45f; headDy = drop * u * u; headDx = 3f * u * dir; headFlip = ((t * 12f).toInt() and 1) == 1 }
                        t < 0.65f -> { val u = (t - 0.45f) / 0.2f; headDy = drop - 4f * 2f * u * (1f - u); headDx = (3f + u) * dir }
                        t < 1.8f -> { headDy = drop; headDx = 4f * dir; flip = ((t * 2.8f).toInt() and 1) == 1 }
                        t < 2.25f -> { val u = (t - 1.8f) / 0.45f; headDy = drop * (1f - u) - 4f * 7f * u * (1f - u); headDx = 4f * (1f - u) * dir; headFlip = ((t * 10f).toInt() and 1) == 1 }
                        else -> { gagHop = if (t < 2.4f) 2f else 0f }
                    }
                }
                Gag.PIROUETTE -> {
                    flip = ((t * 10f).toInt() and 1) == 1
                    if (t > 0.65f) gagHop = sin((t - 0.65f) / 0.25f * PI.toFloat()).coerceAtLeast(0f) * 3f
                }
                Gag.HINFALLEN -> when {
                    // Stolpern, längs hinschlagen, Sternchen sehen, aufrappeln
                    t < 0.15f -> { gagDy = 0f; headDx = 0f; frame = base; gagHop = 1f }
                    t < 1.3f -> { frame = "$base#${if (cr.facing < 0) "rotL" else "rotR"}"; gagDy = 3f; dizzy = t > 0.35f }
                    t < 1.55f -> gagHop = sin((t - 1.3f) / 0.25f * PI.toFloat()).coerceAtLeast(0f) * 3f
                }
                Gag.TANZ -> {
                    gagHop = abs(sin(t * PI.toFloat() * 2.5f)) * 3f
                    flip = ((t * 2.5f).toInt() and 1) == 1
                }
                Gag.DRIBBELN -> {
                    // Den eigenen Schädel wie einen Ball prellen
                    frame = "$base#nohead"; head = "$base#headonly"
                    val drop = Sprites.headDrop(base).toFloat()
                    when {
                        t < 0.4f -> { val u = t / 0.4f; headDy = drop * u * u; headDx = 3f * u * dir }
                        t < 2.2f -> {
                            val u = (t - 0.4f) / 0.6f; val b = u.toInt(); val f = u - b
                            val hgt = floatArrayOf(7f, 5f, 3f).getOrElse(b) { 0f }
                            headDy = drop - 4f * hgt * f * (1f - f); headDx = 3f * dir
                            if (f < 0.12f) gagDy = 1f // Arm drückt nach
                            headFlip = (b and 1) == 1
                        }
                        t < 2.7f -> { val u = (t - 2.2f) / 0.5f; headDy = drop * (1f - u) - 4f * 6f * u * (1f - u); headDx = 3f * (1f - u) * dir }
                        else -> gagHop = 1f
                    }
                }
                Gag.EINSCHLAFEN -> when {
                    // Einnicken, umkippen, schnarchen, hochschrecken, verlegen umsehen
                    t < 0.8f -> frame = if (t % 0.4f < 0.2f) "$base#breath" else "$base#settle"
                    t < 2.4f -> { frame = "$base#${if (cr.facing < 0) "rotL" else "rotR"}"; gagDy = 3f; zz = true }
                    t < 2.6f -> { gagHop = 4f; alarm = true }
                    else -> flip = ((t * 7f).toInt() and 1) == 1
                }
                Gag.NIESEN -> when {
                    t < 0.6f -> { frame = "$base#breath"; gagDx = -dir * (if (t > 0.3f) 2f else 1f) }
                    t < 0.75f -> { gagDx = 2f * dir; gagHop = 1f; sneeze = t - 0.6f }
                    t < 1.1f -> { sneeze = t - 0.6f }
                    else -> flip = ((t * 8f).toInt() and 1) == 1
                }
                Gag.FURZ -> {
                    if (t < 0.3f) frame = "$base#breath"
                    if (t >= 0.3f) fart = t - 0.3f
                    if (t in 0.3f..0.55f) gagHop = 3f
                    if (t in 0.55f..1.1f) flip = !flip // erschrocken zurückschauen
                    if (t > 1.1f) gagDx = (if (sin(t * 30f) > 0f) 1f else 0f) * dir // wedelt weg
                }
                Gag.JUBEL -> {
                    gagHop = abs(sin(t * PI.toFloat() * 3.2f)) * 4f
                    flip = ((t * 3.2f).toInt() and 1) == 1
                    confetti = t
                    if (bony) { frame = "$base#nohead"; head = "$base#headonly"; headDy = -gagHop * 0.8f } // der Schädel fliegt vor Freude mit
                }
                Gag.ZITTERN -> {
                    val j = ((t * 28f).toInt() and 1).toFloat()
                    gagDx = j; sweat = t
                    if (bony) { frame = "$base#nohead"; head = "$base#headonly"; headDx = -j } // Zähneklappern
                }
                Gag.MAGEN -> {
                    if (t < 0.5f) { frame = "$base#breath"; gagDx = if (sin(t * 40f) > 0f) 1f else 0f }
                    else thought = t
                }
                Gag.KRUEMEL -> { crumbs = t; if (t > 1.4f) flip = ((t * 5f).toInt() and 1) == 1 }
                Gag.SCHMOLLEN -> {
                    flip = !flip; cloud = t
                    if (t in 0.8f..0.95f) gagDx = dir
                    if (t > 0.85f) pebble = t - 0.85f
                }
                Gag.HEULEN -> {
                    frame = "$base#nohead"; head = "$base#headonly"
                    val up = if (t < 0.3f) t / 0.3f else if (t > 1.5f) (1.8f - t) / 0.3f else 1f
                    headDy = -up; headDx = -dir * up
                    if (t in 0.3f..1.5f) howl = t - 0.3f
                }
                Gag.SCHWITZEN -> { sweat = t; if (t in 0.5f..1.3f) flip = ((t * 9f).toInt() and 1) == 1; steam = t }
                else -> gag.kind.trick?.pose(t)?.let { p -> gagDx = p.dx * dir; gagDy = p.dy; gagHop = p.hop; if (p.turn) flip = !flip; dizzy = p.dizzy }
            }
        }
        val lunge = if (attacking) (cr.facing * 2 * P) else 0f
        val legendary = cr.body.tier == 4
        if (!held && !mountedPass) shadow(c, x, y + 0.36f * scale, if (legendary) 0.4f * scale else 0.3f * scale)
        if (legendary) {
            // Sagenhafter Schein: ein weiter, pulsierender Ring in der Farbe des Wesens und Funken darum.
            val r = if (sin(time * 2.2f + cr.id) > 0f) 11 else 12
            val lc = cr.body.color
            fill.color = Color.argb(if (sin(time * 2.2f + cr.id) > 0f) 85 else 55, Color.red(lc), Color.green(lc), Color.blue(lc))
            rect.set(snap(x) - r * P * scale, snap(y + 0.32f * scale) - (r - 3) * P * scale, snap(x) + r * P * scale, snap(y + 0.32f * scale) + (r - 3) * P * scale)
            c.drawOval(rect, fill)
            for (n in 0 until 5) {
                val a = time * 1.7f + n * (2f * PI.toFloat() / 5f)
                pixel(c, x + cos(a) * 0.55f * scale, y - 0.05f + sin(a) * 0.34f * scale, if (n % 2 == 0) lc else Pal.GOLD)
            }
        }
        // Spielerfarbe: jede Fraktion markiert ihre Einheiten mit einem farbigen Ring unter den Füßen
        val fc = if (cr.body == Body.VORBOTE) 0xFFFFD040.toInt() else cr.body.faction.color
        fill.color = (fc and 0x00FFFFFF) or 0x60000000
        rect.set(snap(x) - 6 * P * scale, snap(y + 0.34f * scale) - 2 * P * scale, snap(x) + 6 * P * scale, snap(y + 0.34f * scale) + 2 * P * scale)
        c.drawOval(rect, fill)
        // Verschmelzung: ein zweiter, kleinerer Ring in der Farbe des zweiten Körpers
        cr.hybrid?.let { hb ->
            fill.color = (hb.color and 0x00FFFFFF) or 0x60000000
            rect.set(snap(x) - 4 * P * scale, snap(y + 0.30f * scale) - 1 * P * scale, snap(x) + 4 * P * scale, snap(y + 0.30f * scale) + 1 * P * scale)
            c.drawOval(rect, fill)
        }
        // Hüpfchen: wer nichts zu tun hat, hüpft alle paar Sekunden einmal kurz auf.
        val hop = if (gag != null || merry) gagHop else if (idle) {
            val h = (time + cr.id * 1.7f) % 4.7f
            if (h < 0.24f) (1f - h / 0.24f) * 2.5f else 0f
        } else 0f
        val feet = y + 0.4f * scale - lift * scale - hop * P * scale + gagDy * P * scale
        if (cr.frenzy > 0f || Aspect.GLUTPANZER in cr.aspects) {
            val on = sin(time * 8f + cr.id) > 0f
            fill.color = if (cr.frenzy > 0f) Color.argb(if (on) 130 else 80, 255, 60, 30) else Color.argb(if (on) 100 else 60, 255, 122, 47)
            rect.set(snap(x) - 7 * P * scale, snap(y + 0.36f * scale) - 3 * P, snap(x) + 7 * P * scale, snap(y + 0.36f * scale) + 3 * P); c.drawOval(rect, fill)
        }
        // Unruhiges Wackeln: ein Kunstpixel hin und her, wenn sie ungeduldig dasteht.
        val wobble = if (gag == null && idle && sin(time * 3.1f + cr.id) > 0.75f) P else 0f
        val ox = snap(x + lunge + wobble + gagDx * P * scale - 8 * P * scale); val oy = snap(feet - 15 * P * scale)
        val k = Sprites.PALETTE['k']!!
        if (Aspect.ASCHENSCHWINGEN in cr.aspects) {
            // Flügel schlagen: drei Stellungen
            val st = ((time * 9f + cr.id).toInt()) % 3
            val wing = col(0xFF5A2A2A); val wingL = col(0xFF8A3A30)
            for (side in 0..1) {
                val f = side == 1
                val top = 3 + st
                dot(c, ox, oy, 0, top, k, 3, 6 - st, f, scale); dot(c, ox, oy, 1, top + 1, wing, 2, 4 - st, f, scale)
                dot(c, ox, oy, 1, top + 1, wingL, 1, 1, f, scale)
                if (st == 0) { dot(c, ox, oy, 0, 1, k, 2, 2, f, scale); dot(c, ox, oy, 1, 2, wing, 1, 1, f, scale) }
            }
        }
        cr.craft?.let { drawCraftBack(c, it, ox, oy, flip, scale, time + cr.id, k, base, gm) }
        val bmp = if (flip) Sprites.getFlipped(frame) else Sprites.get(frame)
        blit(c, bmp, ox, oy, scale)
        // Rangabzeichen: Stufe 2 zwei silberne, Stufe 3 drei goldene Punkte unter den Füßen
        if (cr.body.tier in 2..3) {
            val n = cr.body.tier; val pc = if (n == 3) Pal.GOLD else Sprites.PALETTE['A']!!
            val x0 = 8 - n
            dot(c, ox, oy, x0 - 1, 15, k, n * 2 + 1, 3, scale = scale)
            for (i in 0 until n) dot(c, ox, oy, x0 + i * 2, 16, pc, scale = scale)
        }
        head?.let { hn ->
            val hf = flip != headFlip
            blit(c, if (hf) Sprites.getFlipped(hn) else Sprites.get(hn), ox + headDx * P * scale, oy + headDy * P * scale, scale)
        }
        gag?.kind?.trick?.let { tr -> drawTrick(c, tr, gag.t, ox, oy, Sprites.top(base), flip, scale) }
        if (dizzy) stars(c, x, oy + (if (gag?.kind?.trick != null) Sprites.top(base) - 1 else 8) * P * scale, time, 0.22f * scale)
        if (zz) snore(c, x, oy + 10 * P * scale, time + cr.id, scale)
        if (alarm) {
            // Ausrufezeichen über dem Kopf
            val ty = Sprites.top(base) - 5
            dot(c, ox, oy, 8, ty, Sprites.PALETTE['k']!!, 3, 6, scale = scale)
            dot(c, ox, oy, 9, ty + 1, Sprites.PALETTE['y']!!, 1, 2, scale = scale); dot(c, ox, oy, 9, ty + 4, Sprites.PALETTE['y']!!, 1, 1, scale = scale)
        }
        if (sneeze >= 0f) {
            // Sprühnebel nach vorn
            for (n in 0 until 6) {
                val d = 0.18f + sneeze * (1.1f + n * 0.25f)
                pixel(c, x + dir * d * scale, oy + (5 + (n % 3)) * P * scale + (n - 2) * sneeze * 0.12f * scale, if (n % 2 == 0) Sprites.PALETTE['j']!! else Sprites.PALETTE['W']!!)
            }
        }
        drawSituation(c, base, x, ox, oy, scale, dir, time, confetti, sweat, thought, crumbs, cloud, pebble, howl, steam)
        if (fart >= 0f) { if (farts.size > 48) farts.subList(0, 24).clear(); farts += floatArrayOf(cr.x, cr.y, time) }
        if (fart >= 0f) {
            // Grüne Wolke hinter dem Hintern, wird größer und steigt auf
            val r = 0.06f + fart * 0.22f
            val bx = x - dir * (0.25f + fart * 0.1f) * scale; val by = oy + 11 * P * scale - fart * 0.2f * scale
            for (n in 0 until 6) {
                val a = n * 1.05f + fart * 2f
                pixel(c, bx + cos(a) * r * scale, by + sin(a) * r * 0.7f * scale, if (n % 3 == 0) Sprites.PALETTE['q']!! else if (n % 3 == 1) Sprites.PALETTE['Z']!! else Sprites.PALETTE['z']!!, if (fart < 0.5f) 2 else 1)
            }
        }
        if (tipsy) drunkBubbles(c, x, y, time, scale)
        if (cr.mind.rage > 0f) for (n in 0 until 6) { val u = (time * 1.4f + n * 0.17f) % 1f; dot(c, ox, oy, 2 + n * 2, (13 - u * 14).toInt(), Sprites.PALETTE[if (n % 2 == 0) 'R' else 'o']!!, 1, 2, scale = scale) }
        if (cr.ward > 0f) {
            // Schutzzauber: ein umlaufender Runenring
            for (n in 0 until 6) { val a = time * 2f + n * PI.toFloat() / 3f; pixel(c, x + cos(a) * 0.5f * scale, y + sin(a) * 0.35f * scale, Sprites.PALETTE[if (n % 2 == 0) 'B' else 'j']!!, 2) }
        }
        if (cr.mind.frog > 0f) faceFrog(c, x, oy + Sprites.top(base) * P * scale, time) else if (cr.mind.dizzy > 0f) stars(c, x, oy + Sprites.top(base) * P * scale, time, 0.22f)
        cr.mind.emote?.let { drawEmote(c, it, ox, oy, Sprites.top(base) - hop.toInt() / 9, scale, time) }
        if ("#rot" !in frame) drawGear(c, cr, base, ox, oy, headDx, headDy, flip, scale, attacking)
        world?.let { drawRank(c, it, cr, ox, oy, scale, attacking) }
        cr.craft?.let { drawExtraHeads(c, it, ox, oy, flip, scale, time + cr.id, k, base, gm); drawCraftFront(c, it, ox, oy, flip, scale, time + cr.id, k, gm, attacking, base) }
        cr.trait?.let { tr ->
            val eye = if (!tr.good) Sprites.PALETTE['j']!! else Sprites.PALETTE['W']!!
            for ((ex, ey) in Sprites.eyes(base).ifEmpty { gm.eyes }) dot(c, ox, oy, ex, ey, eye, flip = flip, scale = scale)
        }
        for (a in cr.aspects) when (a) {
            Aspect.HORNSCHAEDEL -> {
                val bone = Sprites.PALETTE['w']!!; val boneD = Sprites.PALETTE['l']!!
                dot(c, ox, oy, 4, 0, k, 3, 3, flip, scale); dot(c, ox, oy, 9, 0, k, 3, 3, flip, scale)
                dot(c, ox, oy, 5, 0, bone, 1, 2, flip, scale); dot(c, ox, oy, 10, 0, bone, 1, 2, flip, scale)
                dot(c, ox, oy, 5, 2, boneD, 1, 1, flip, scale); dot(c, ox, oy, 10, 2, boneD, 1, 1, flip, scale)
            }
            Aspect.FLAMMENMAUL -> {
                val f = ((time * 12f + cr.id).toInt()) % 3
                val cols = listOf(Sprites.PALETTE['o']!!, Sprites.PALETTE['O']!!, Sprites.PALETTE['y']!!)
                for (n in 0 until 4) dot(c, ox, oy, 6 + n, gm.mouthY, cols[(n + f) % 3], 1, 1, flip, scale)
                if (f == 0) dot(c, ox, oy, 11, gm.mouthY - 1, Sprites.PALETTE['O']!!, 1, 1, flip, scale)
                if (attacking) { dot(c, ox, oy, 12, gm.mouthY, Sprites.PALETTE['y']!!, 2, 1, flip, scale); dot(c, ox, oy, 14, gm.mouthY, Sprites.PALETTE['O']!!, 2, 1, flip, scale) }
            }
            Aspect.KLAUEN -> {
                val w = Sprites.PALETTE['W']!!
                for (hx in listOf(gm.handL, gm.handR)) {
                    dot(c, ox, oy, hx - 1, gm.handY + 1, k, 3, 2, flip, scale)
                    dot(c, ox, oy, hx - 1, gm.handY + 1, w, 1, 1, flip, scale); dot(c, ox, oy, hx + 1, gm.handY + 1, w, 1, 1, flip, scale)
                }
            }
            Aspect.KETTENFAEUSTE -> {
                val sw = if (sin(time * 4f + cr.id) > 0) 1 else -1
                val m = Sprites.PALETTE['M']!!; val md = Sprites.PALETTE['m']!!
                val bx = (gm.handR + sw).coerceIn(1, 14)
                dot(c, ox, oy, gm.handR, gm.handY + 1, md, 1, 1, flip, scale)
                dot(c, ox, oy, bx - 1, gm.handY + 2, k, 3, 3, flip, scale); dot(c, ox, oy, bx, gm.handY + 3, m, 1, 1, flip, scale)
            }
            Aspect.GLUTPANZER -> {
                val e = if (sin(time * 5f + cr.id) > 0) Sprites.PALETTE['O']!! else Sprites.PALETTE['o']!!
                dot(c, ox, oy, 6, gm.chestY, e, 1, 1, flip, scale); dot(c, ox, oy, 7, gm.chestY + 1, e, 1, 1, flip, scale)
                dot(c, ox, oy, 9, gm.chestY - 1, e, 1, 1, flip, scale); dot(c, ox, oy, 10, gm.chestY, e, 1, 1, flip, scale)
            }
            Aspect.ASCHENSCHWINGEN -> {}
        }
        if ((seen?.flash ?: 0f) > 0f) flash(c, frame, flip, ox, oy, scale)
        if (cr.state == CreatureState.FUSION) {
            for (n in 0 until 6) {
                val a = time * 2.5f + n * PI.toFloat() / 3
                pixel(c, x + cos(a) * 0.5f * scale, y + sin(a) * 0.3f * scale, if (n % 2 == 0) Pal.EMBER else Pal.GOLD)
            }
        }
        if (cr.hp < cr.maxHp && scale <= 1f && !held) bar(c, x, oy - 3 * P, 0.6f, cr.hp / cr.maxHp, Pal.GOOD)
        // Vorbote: goldene Krone über dem Kopf
        if (cr.body == Body.VORBOTE) {
            val gold = if (sin(time * 5f + cr.id) > 0f) Sprites.PALETTE['W']!! else Sprites.PALETTE['U']!!
            for (n in 0 until 3) {
                dot(c, ox, oy, 5 + n * 3, -3, k, 3, 3, scale = scale)
                dot(c, ox, oy, 6 + n * 3, -3, gold, 1, 2, scale = scale)
            }
        }
        // Sagenhafte Wesen: ein funkelnder Edelstein über dem Kopf
        if (legendary) {
            val gem = if (sin(time * 4f + cr.id) > 0f) Sprites.PALETTE['W']!! else Sprites.PALETTE['U']!!
            dot(c, ox, oy, 6, -7, k, 4, 3, scale = scale)
            dot(c, ox, oy, 7, -7, gem, 2, 1, scale = scale); dot(c, ox, oy, 7, -6, gem, 1, 1, scale = scale)
        }
        // Einhorn: ein goldenes Horn, der Dschinn: eine Rauchfahne
        if (cr.body == Body.LEG_EINHORN) {
            val horn = if (sin(time * 3f + cr.id) > 0f) Sprites.PALETTE['W']!! else Sprites.PALETTE['U']!!
            dot(c, ox, oy, 7, -5, k, 2, 4, flip, scale)
            dot(c, ox, oy, 7, -5, horn, 1, 3, flip, scale); dot(c, ox, oy, 8, -3, horn, 1, 1, flip, scale)
        }
        if (cr.body == Body.LEG_DSCHINN) {
            for (n in 0 until 3) {
                val ph = (time * 1.3f + n * 0.33f) % 1f
                pixel(c, x + (n - 1) * 0.14f * scale, y - 0.55f * scale - ph * 0.35f * scale, if (n % 2 == 0) Pal.BLUE else Pal.MUTED)
            }
        }
        // Erfahrungsstufe: goldene Pixelsterne über dem Kopf (Legende funkelt)
        if (cr.level > 0) {
            val n = cr.level
            val gold = if (n >= 4 && sin(time * 6f + cr.id) > 0.3f) Sprites.PALETTE['W']!! else Sprites.PALETTE['U']!!
            val start = 8 - n * 2
            for (s in 0 until n) {
                val sx = start + s * 4
                dot(c, ox, oy, sx, -2, k, 3, 3, scale = scale)
                dot(c, ox, oy, sx + 1, -2, gold, 1, 3, scale = scale); dot(c, ox, oy, sx, -1, gold, 3, 1, scale = scale)
            }
        }
    }

    /** Das Tuch der Bannerträgerin: weht in drei Wellen über ihr, Sonne auf Blau. */
    private fun drawBannerCloth(c: Canvas, ox: Float, oy: Float, flip: Boolean, t: Float) {
        for (n in -9..0) dot(c, ox, oy, 14, n, if (n == -9) 0xFFFFE89A.toInt() else 0xFF8F5E34.toInt(), 1, 1, flip)
        for (n in 0..9) {
            val y = -8 + Math.round(sin(t * 5f - n * 0.7f) * (0.4f + n * 0.09f)); val x = 13 - n
            val h = if (n == 9) 4 else 6
            dot(c, ox, oy, x, y - 1, Color.BLACK, 1, h + 2, flip)
            dot(c, ox, oy, x, y, if (n % 4 == 3) 0xFF4A78B8.toInt() else 0xFF5F8FD0.toInt(), 1, h, flip)
            if (n in 3..6) dot(c, ox, oy, x, y + (if (n == 3 || n == 6) 2 else 1), 0xFFFFD860.toInt(), 1, if (n == 3 || n == 6) 2 else 4, flip)
        }
        dot(c, ox, oy, 3, -8 + Math.round(sin(t * 5f - 6.3f)), Color.BLACK, 1, 4, flip)
    }

    /** Die Lunte am Fass: Sie glimmt immer, sicher ist hier nichts. */
    private fun drawFuse(c: Canvas, ox: Float, oy: Float, flip: Boolean, t: Float) {
        dot(c, ox, oy, 2, 1, 0xFFB39A7C.toInt(), 1, 1, flip); dot(c, ox, oy, 1, 0, 0xFFB39A7C.toInt(), 1, 1, flip)
        val k = (t * 9f).toInt()
        dot(c, ox, oy, 1, -1, if (k % 2 == 0) 0xFFFFE45A.toInt() else 0xFFE0701E.toInt(), 1, 1, flip)
        if (k % 3 == 0) dot(c, ox, oy, (k / 3) % 3, -2 - (k / 3) % 2, 0xFFFFB347.toInt(), 1, 1, flip)
    }

    fun drawHero(c: Canvas, h: Hero, time: Float) {
        if (h.gear == de.taymaerz.abyssal.core.SiegeGear.LEITER) {
            val lx = snap(h.x - 0.75f); val ly = snap(h.y - (if (h.climb > 0f) 0.9f else 0.62f))
            if (h.climb > 0f) { for (n in 0..5) dot(c, lx, ly, 10, n * 4, 0xFFC89858.toInt(), 5, 1); dot(c, lx, ly, 9, -1, 0xFF8A6236.toInt(), 1, 24); dot(c, lx, ly, 15, -1, 0xFF8A6236.toInt(), 1, 24) }
            else { dot(c, lx, ly, 0, 0, 0xFF8A6236.toInt(), 24, 1); dot(c, lx, ly, 0, 4, 0xFF8A6236.toInt(), 24, 1); for (n in 0..5) dot(c, lx, ly, 1 + n * 4, 1, 0xFFC89858.toInt(), 1, 3) }
        }
        if (h.type == HeroType.BANNER && h.stun <= 0f && h.confused <= 0f) {
            // So weit reicht ihr Zuspruch: ein ruhiger Kreis aus Punkten auf dem Boden.
            for (n in 0 until 20) { val a = n * 0.31416f + time * 0.15f; val r = de.taymaerz.abyssal.core.Specialists.BANNER_RADIUS
                pixel(c, h.x + cos(a) * r, h.y + 0.3f + sin(a) * r, Color.argb(if ((time * 3f + n).toInt() % 5 == 0) 190 else 90, 255, 224, 128)) }
        }
        val big = h.type == HeroType.PALADIN || h.boss
        val base = h.chief?.sprite ?: heroSprite(h.type)
        val seen = seenHeroes[h]
        val moving = (seen?.moving ?: false) && h.blind <= 0f && h.stun <= 0f
        val attacking = h.attackAnim > 0.06f
        var (frame, lift) = when {
            attacking -> (if (Sprites.has("${base}_a")) "${base}_a" else "$base#hot") to 0f
            else -> cycle(base, moving, time, h.x * 2f + h.y)
        }
        val lunge = if (attacking) h.facing * 2 * P else 0f
        var flip = h.facing < 0
        // Helden-Blödsinn im Stand: Haare richten, posieren, stolpern
        val calm = !moving && !attacking && h.stun <= 0f && h.blind <= 0f && h.confused <= 0f && h.burn <= 0f && h.poison <= 0f && !h.boss
        val hid = System.identityHashCode(h)
        if (farts.isNotEmpty()) farts.removeAll { time - it[2] > 0.25f || it[2] > time }
        val stink = farts.firstOrNull { abs(it[0] - h.x) + abs(it[1] - h.y) < 1.6f }
        val gag = when {
            hid in forceGags -> forced(hid, time)
            !calm -> null
            stink != null -> looping(Gag.NASE, time, hid)
            h.hp < h.maxHp * 0.35f -> looping(Gag.SCHLOTTERN, time, hid)
            else -> gagOf(hid, time, heroGags, 6f)
        }
        var nose = false; var shiver = false
        var gHop = 0f; var gDy = 0f; var gDx = 0f; var comb = -1f; var shine = 0; var dust = -1f
        if (gag != null) {
            val t = gag.t; val dir = if (flip) -1f else 1f
            frame = base; lift = 0f
            when (gag.kind) {
                Gag.KAEMMEN -> { comb = t; if (t in 1.0f..1.4f) shine = 1 }
                Gag.POSE -> { if (t < 0.3f) gHop = sin(t / 0.3f * PI.toFloat()) * 2f; if (t in 0.3f..0.8f) shine = 2 }
                Gag.NASE -> {
                    // Nase zuhalten, angewidert zurückweichen
                    nose = true; gDx = if (stink != null && stink[0] > h.x) -1f else 1f
                    flip = stink != null && stink[0] > h.x
                }
                Gag.SCHLOTTERN -> { shiver = true; gDx = ((t * 26f).toInt() and 1).toFloat() }
                Gag.STOLPERN -> when {
                    t < 0.15f -> gDx = dir
                    t < 0.6f -> { frame = "$base#${if (flip) "rotL" else "rotR"}"; gDy = 3f; gDx = 2f * dir; dust = t - 0.15f }
                    t < 0.8f -> gHop = 2f
                    else -> flip = ((t * 8f).toInt() and 1) == 1 // hat das wer gesehen?
                }
                else -> gag.kind.trick?.pose(t)?.let { p -> gDx = p.dx * dir; gDy = p.dy; gHop = p.hop; if (p.turn) flip = !flip }
            }
        }
        shadow(c, h.x, h.y + 0.36f, if (big) 0.36f else 0.3f)
        if (big) {
            // Heiliger Schein: pulsierender Pixelring
            val r = if (sin(time * 3f) > 0f) 9 else 10
            fill.color = if (h.enraged) Color.argb(if (sin(time * 10f) > 0f) 110 else 70, 255, 80, 40) else Color.argb(60, 255, 230, 150)
            rect.set(snap(h.x) - r * P, snap(h.y) - (r + 2) * P, snap(h.x) + r * P, snap(h.y) + (r - 2) * P); c.drawOval(rect, fill)
        }
        // Marschieren im Takt, im Stand ein ungeduldiges Wippen.
        val sway = if (moving) { if (((time * 8f + h.x * 2f + h.y).toInt()) % 2 == 0) P else -P } else 0f
        val tap = if (!moving && h.stun <= 0f && h.confused <= 0f) {
            val tp = (time * 2.6f + h.x * 3f) % 1.6f
            if (tp < 0.3f) 1f - tp / 0.3f else 0f
        } else 0f
        if (h.mind.drunk > 0f) gDx += kotlin.math.floor(sin(time * 2.3f + hid) * 3f + 0.5f)
        val (ox, oy) = unit(c, frame, h.x + lunge + sway + gDx * P, h.y + 0.4f - lift - (if (gag != null) gHop else tap) * P + gDy * P, flip)
        if ((seen?.flash ?: 0f) > 0f) flash(c, frame, flip, ox, oy)
        gag?.kind?.trick?.let { tr -> drawTrick(c, tr, gag.t, ox, oy, Sprites.top(base), flip) }
        if (h.mind.drunk > 0f) { stars(c, h.x, oy + Sprites.top(base) * P, time, 0.22f); drunkBubbles(c, h.x, h.y, time, 1f) }
        if (h.mind.frog > 0f) faceFrog(c, h.x, oy + Sprites.top(base) * P, time)
        h.mind.emote?.let { drawEmote(c, it, ox, oy, Sprites.top(base), 1f, time) }
        if (nose) {
            // Grüner Mief um den Kopf
            val top = Sprites.top(base)
            for (n in 0 until 4) {
                val a = time * 4f + n * 1.6f
                pixel(c, h.x + cos(a) * 0.25f, oy + (top + 3) * P + sin(a) * 0.1f, if (n % 2 == 0) Sprites.PALETTE['Z']!! else Sprites.PALETTE['q']!!)
            }
            dot(c, ox, oy, 10, top + 4, Sprites.PALETTE['n']!!, 2, 1, flip) // Hand an der Nase
        }
        if (shiver) {
            val f = (time * 1.6f + (hid and 7)) % 1f
            dot(c, ox, oy, 12, Sprites.top(base) + 1 + (f * 4f).toInt(), Sprites.PALETTE['j']!!, flip = flip)
        }
        if (comb >= 0f) {
            // Ein Kamm fährt über den Scheitel, hin und her
            val top = Sprites.top(base)
            val cx = 5 + ((sin(comb * 9f) + 1f) * 2.5f).toInt()
            dot(c, ox, oy, cx, top - 1, Sprites.PALETTE['k']!!, 4, 2, flip); dot(c, ox, oy, cx, top - 1, Sprites.PALETTE['T']!!, 4, 1, flip)
        }
        if (shine > 0) bling(c, ox + (if (flip) 4 else 11) * P, oy + (Sprites.top(base) + 2) * P, shine == 2)
        if (dust >= 0f) for (n in 0 until 4) {
            val d = dust * 0.6f
            pixel(c, h.x + (n - 1.5f) * (0.08f + d * 0.4f), h.y + 0.38f - d * 0.15f - (n and 1) * P, if (n % 2 == 0) Pal.MUTED else Sprites.PALETTE['L']!!)
        }
        when {
            h.stun > 0f -> for (k in 0 until 3) {
                val a = time * 6f + k * 2.1f
                val sx = h.x + cos(a) * 0.3f; val sy = oy - 2 * P + sin(a) * 0.06f
                pixel(c, sx, sy, Sprites.PALETTE['y']!!)
                pixel(c, sx - P, sy, Pal.GOLD); pixel(c, sx + P, sy, Pal.GOLD); pixel(c, sx, sy - P, Pal.GOLD); pixel(c, sx, sy + P, Pal.GOLD)
            }
            h.blind > 0f -> {
                val dark = Color.argb(230, 34, 24, 18); val k = Sprites.PALETTE['k']!!
                for (n in 0 until 3) {
                    val l = snap(h.x - 6 * P + n * 4 * P); val t = snap(oy + 2 * P + (if (sin(time * 3f + n) > 0) P else 0f))
                    fill.color = k; c.drawRect(l - P, t - P, l + 5 * P, t + 4 * P, fill)
                    fill.color = dark; c.drawRect(l, t, l + 4 * P, t + 3 * P, fill)
                }
            }
            h.confused > 0f -> {
                val a = time * 5f
                for (n in 0 until 2) {
                    val aa = a + n * PI.toFloat()
                    pixel(c, h.x + cos(aa) * 0.2f, oy - P + sin(aa) * 0.08f, Sprites.PALETTE['c']!!, 2)
                }
            }
        }
        drawAilments(c, h, oy + Sprites.top(base) * P, time + (hid and 63) * 0.13f)
        h.twist?.let { drawTwist(c, it, ox, oy, Sprites.top(base), flip, time + hid * 0.37f, moving = h.attackAnim <= 0f) }
        if (h.type == HeroType.BANNER) drawBannerCloth(c, ox, oy, flip, time + hid * 0.21f)
        if (h.type == HeroType.SPRENGMEISTER) drawFuse(c, ox, oy, flip, time + hid * 0.21f)
        h.grudge?.let { gr ->
            // Schräger Verband um den Kopf mit einem Fleck in der Farbe seiner Wunde, darüber je Groll-Stufe ein Zornzeichen
            val top = Sprites.top(base)
            for (n in 0..7) dot(c, ox, oy, 4 + n, top + 2 + n / 3, if (n % 3 == 1) 0xFFD8CDB4.toInt() else 0xFFF4EEDC.toInt(), 1, 2, flip)
            dot(c, ox, oy, 7, top + 3, gr.hardened.color, 2, 2, flip)
            for (n in 0 until gr.rank) { val px = h.x + (n - (gr.rank - 1) / 2f) * 6 * P; val py = oy - 7 * P - (if (((time * 5f).toInt() + n) % 2 == 0) P else 0f)
                pixel(c, px - P, py - P, Pal.DANGER); pixel(c, px + P, py - P, Pal.DANGER); pixel(c, px, py, Pal.DANGER); pixel(c, px - P, py + P, Pal.DANGER); pixel(c, px + P, py + P, Pal.DANGER) }
        }
        if (h.hp < h.maxHp && !h.boss) bar(c, h.x, oy - 3 * P, if (big) 0.8f else 0.6f, h.hp / h.maxHp, Pal.DANGER)
    }

    /** Gefallener Held: Aufblitzen, umkippen, liegen, zu Staub zerfallen. */
    /** Fahne am Sammelpunkt: weht in der Farbe des Volks, beim Halten lehnt ein Schild daran. */
    private fun drawRally(c: Canvas, x: Float, y: Float, color: Int, hold: Boolean, time: Float) {
        val k = Sprites.PALETTE['k']!!; val ox = x - 2 * P; val foot = y + 5 * P
        shadow(c, x, y + 0.3f, 0.25f)
        for (n in 0..17) { pixel(c, ox - P, foot - n * P, k); pixel(c, ox + P, foot - n * P, k); pixel(c, ox, foot - n * P, col(if (n % 5 == 0) 0xFFC89858 else 0xFF8A6236)) }
        pixel(c, ox, foot - 18 * P, Pal.GOLD, 2)
        for (n in 1..9) {
            val wave = (sin(time * 5f - n * 0.8f) * (0.4f + n * 0.12f) + 0.5f).toInt(); val len = if (n > 7) 3 else 5
            for (m in 0..len) pixel(c, ox + n * P, foot - (16 - m - wave) * P, if (m == 0 || m == len || n == 9) k else if (n in 3..5 && m in 2..3) Pal.GOLD else color)
        }
        if (hold) { val sx = x + 2 * P; for (m in 0..5) { val half = if (m < 4) 3 else 5 - m + 1; for (n in -half..half) pixel(c, sx + n * P, foot - (6 - m) * P, if (n == -half || n == half || m == 0) k else if (n == 0) Pal.GOLD else col(0xFF9AA4B4)) } }
    }

    /** Was einem Helden anhaftet: Flammen, Giftblasen, Eis, Tropfen, Pech und gesperrte Heilung. */
    private fun drawAilments(c: Canvas, h: Hero, top: Float, time: Float) {
        val feet = h.y + 0.36f; val tall = feet - top
        if (h.burn > 0f) for (n in 0 until 11) {
            val u = (time * 1.5f + n * 0.37f) % 1f; val x = h.x + ((n * 5) % 11 - 5.5f) * 1.2f * P * (1f - u * 0.4f) + sin(time * 9f + n * 2f) * P
            pixel(c, x, feet - 2 * P - u * tall * 0.9f, if (u < 0.3f) Sprites.PALETTE['y']!! else if (u < 0.65f) Sprites.PALETTE['O']!! else col(0xFFB03818), if (u < 0.65f) 2 else 1)
        }
        if (h.poison > 0f) for (n in 0 until 3) {
            val u = (time * 0.7f + n * 0.33f) % 1f; val x = h.x + ((n * 5) % 7 - 3) * 1.4f * P + sin(time * 4f + n) * P; val y = top + 4 * P - u * 8 * P
            if (u < 0.85f) { pixel(c, x, y, col(0xFF80E040), if (u > 0.4f) 2 else 1); if (u > 0.4f) pixel(c, x, y, col(0xFFD8FFB0)) } else { pixel(c, x - P, y, col(0xFF3E8A28)); pixel(c, x + 2 * P, y - P, col(0xFF3E8A28)) }
        }
        if (h.chill > 0f) for (n in 0 until 4) {
            // Eiszapfen wachsen um die Füße
            val x = h.x + (n * 3.2f - 5f) * P; val tallIce = 2 + (n * 7) % 3
            for (k in 0 until tallIce) pixel(c, x, feet - k * P, if (k == tallIce - 1) Color.WHITE else col(0xFF90D8FF)); pixel(c, x + P, feet, col(0xFF58B0E8))
        } else if (h.slow > 0f && h.burn <= 0f) {
            for (n in 0 until 4) pixel(c, h.x + (n * 3 - 5) * P, feet + (n and 1) * P, col(0xFF241A2A), 2)
        }
        if (h.wet > 0f) for (n in 0 until 3) { val u = (time * 1.1f + n * 0.4f) % 1f; pixel(c, h.x + (n * 4 - 4) * P, top + 3 * P + u * tall * 0.8f, if (n == 1) col(0xFFC8F0FF) else col(0xFF60C0E0)) }
        if (h.healBlock > 0f) { val x = h.x + 6 * P; val y = top - (if (sin(time * 3f) > 0f) P else 0f); val v = col(0xFFB060FF); pixel(c, x - P, y, v); pixel(c, x + P, y, v); pixel(c, x - P, y + P, v); pixel(c, x + P, y + P, v); pixel(c, x, y + 2 * P, v) }
    }

    private fun drawCorpse(c: Canvas, cp: Corpse) {
        val rot = if (cp.flip) "#rotR" else "#rotL"
        when {
            cp.t < 0.12f -> {
                val (ox, oy) = unit(c, cp.name, cp.x, cp.y + 0.4f, cp.flip)
                flash(c, cp.name, cp.flip, ox, oy)
            }
            cp.t < 0.22f -> unit(c, cp.name + "#hot", cp.x + (if (cp.flip) P else -P), cp.y + 0.4f, cp.flip)
            cp.t < 0.9f -> unit(c, cp.name + rot, cp.x, cp.y + 0.45f, cp.flip)
            else -> {
                val lvl = (((cp.t - 0.9f) / 0.6f) * 8).toInt().coerceIn(1, 7)
                unit(c, cp.name + rot + "#d$lvl", cp.x, cp.y + 0.45f, cp.flip)
            }
        }
    }

    /** Flecken und Gefallene auf dem Boden; nach einer Weile bleiben nur Knochen, dann nichts. */
    private fun drawGore(c: Canvas, g: Game, x0: Int, y0: Int, x1: Int, y1: Int) {
        fun seen(x: Float, y: Float) = x.toInt() in x0..x1 && y.toInt() in y0..y1 && g.visible(x.toInt(), y.toInt())
        for (s in g.stains) if (seen(s.x, s.y)) {
            val cols = goreColors(s.gore, true); val old = g.totalTime - s.at
            val n = (when (s.size) { 1 -> 4; 2 -> 9; else -> 20 } * (if (old > 60f) 0.5f else 1f)).toInt(); val r = s.size * 1.7f
            for (k in 0 until n) {
                val a = ((s.seed + k * 97) % 628) / 100f; val d = ((s.seed / 7 + k * 61) % 100) / 100f * r
                pixel(c, s.x + cos(a) * d * P * 1.5f, s.y + sin(a) * d * P * 0.8f, cols[if (old > 20f) 2 else k % 3], if (s.size == 3 && k % 3 == 0) 2 else 1)
            }
        }
        for (cp in g.corpses) if (seen(cp.x, cp.y)) {
            val age = g.totalTime - cp.at
            if (age < 1.2f) continue // solange läuft noch das Hinfallen
            val name = cp.body?.let { bodySprite(it) } ?: heroSprite(cp.hero); val rot = if (cp.left) "#rotR" else "#rotL"; val y = cp.y + 0.45f
            val cols = goreColors(cp.gore, true); val dir = if (cp.left) -1 else 1
            when {
                cp.cause == de.taymaerz.abyssal.core.Fatality.ASCHE || cp.gore == de.taymaerz.abyssal.core.Gore.HOLZ -> for (k in 0 until 26) {
                    val a = (k * 53 % 100) / 100f - 0.5f; pixel(c, cp.x + a * 0.7f, y - (0.5f - abs(a)) * ((k * 31 % 100) / 100f) * 0.4f, if (cp.gore == de.taymaerz.abyssal.core.Gore.HOLZ) cols[k % 3] else if (k % 3 == 0) 0xFF9A9A9A.toInt() else 0xFF50484A.toInt(), 1 + k % 2)
                }
                age > 55f -> { // Nur noch Gebein
                    for (k in 0 until 7) { fill.color = Sprites.PALETTE[if (k % 2 == 0) 'w' else 'l']!!; val bx = snap(cp.x - 0.35f + k * 0.1f); val by = snap(y - 0.05f - (k % 3) * 0.06f); c.drawRect(bx, by, bx + 3 * P, by + P, fill) }
                    fill.color = Sprites.PALETTE['w']!!; val sx = snap(cp.x + dir * 0.35f); val sy = snap(y - 0.2f); c.drawRect(sx, sy, sx + 4 * P, sy + 3 * P, fill); pixel(c, sx + P, sy + P, Sprites.PALETTE['k']!!); pixel(c, sx + 3 * P, sy + P, Sprites.PALETTE['k']!!)
                }
                cp.cause == de.taymaerz.abyssal.core.Fatality.BRIEFMARKE -> { val b = Sprites.get(name); dst.set(snap(cp.x - 0.62f), snap(y - 0.2f), snap(cp.x + 0.62f), snap(y)); c.drawBitmap(Sprites.fine(b), null, dst, bmpPaint) }
                cp.cause == de.taymaerz.abyssal.core.Fatality.KOPFLOS -> {
                    unit(c, "$name#nohead$rot", cp.x, y, cp.left, 1f, bmpPaint); unit(c, "$name#headonly", cp.x + dir * 0.55f, y + 0.25f, cp.left, 1f, bmpPaint)
                }
                cp.cause == de.taymaerz.abyssal.core.Fatality.ZERRISSEN || cp.cause == de.taymaerz.abyssal.core.Fatality.TROMMELFELL -> {
                    unit(c, "$name#nohead$rot", cp.x - 0.3f, y + 0.05f, cp.left, 0.8f, bmpPaint); unit(c, "$name#headonly", cp.x + 0.45f, y + 0.3f, !cp.left, 1f, bmpPaint)
                }
                cp.cause == de.taymaerz.abyssal.core.Fatality.EISWUERFEL && age < 25f -> { unit(c, "$name$rot#cool", cp.x, y, cp.left); for (k in 0 until 8) pixel(c, cp.x - 0.4f + k * 0.11f, y - 0.05f - (k * 7 % 5) * 0.07f, Sprites.PALETTE[if (k % 2 == 0) 'j' else 'W']!!) }
                else -> {
                    unit(c, "$name$rot", cp.x, y, cp.left, 1f, bmpPaint)
                    if (cp.cause == de.taymaerz.abyssal.core.Fatality.NADELKISSEN || cp.cause == de.taymaerz.abyssal.core.Fatality.ANGENAGELT) for (k in 0..3) { fill.color = Sprites.PALETTE['T']!!; val ax = snap(cp.x - 0.3f + k * 0.18f); val ay = snap(y - 0.75f + (k % 2) * 0.12f); c.drawRect(ax, ay, ax + P, ay + 6 * P, fill); pixel(c, ax, ay - P, Sprites.PALETTE['W']!!) }
                }
            }
        }
    }

    /** Ein Artefakt am Boden: hüpft, glänzt und will gefunden werden. */
    private fun drawDrop(c: Canvas, d: de.taymaerz.abyssal.core.TrinketDrop, time: Float) {
        val hop = (if (d.age < 0.6f) sin(d.age / 0.6f * PI.toFloat()) * 0.7f else abs(sin(time * 2.5f)) * 0.12f)
        shadow(c, d.x, d.y + 0.35f, 0.2f)
        blit(c, Sprites.get(trinketSpriteName(d.trinket)), d.x - 4 * P, d.y - 0.15f - hop)
        if ((time * 1.3f) % 1f < 0.4f) bling(c, d.x + 3 * P, d.y - 0.15f - hop, false)
    }

    /** Getragenes Artefakt schwebt klein über der Schulter. */
    private fun drawWorn(c: Canvas, t: de.taymaerz.abyssal.core.Trinket, x: Float, y: Float, time: Float) =
        blit(c, Sprites.get(trinketSpriteName(t)), x + 0.22f, y - 0.35f + (if (sin(time * 3f) > 0f) P else 0f), 0.75f)

    /** Der fahrende Artefaktehändler wippt neben seinem Teppich voller Ware. */
    private fun drawTrader(c: Canvas, x: Float, y: Float, time: Float) {
        fill.color = Sprites.PALETTE['r']!!; c.drawRect(snap(x - 0.6f), snap(y + 0.32f), snap(x + 0.6f), snap(y + 0.52f), fill)
        fill.color = Sprites.PALETTE['U']!!; c.drawRect(snap(x - 0.6f), snap(y + 0.32f), snap(x + 0.6f), snap(y + 0.32f) + P, fill)
        unit(c, "haendler_art", x, y + 0.42f - (if (sin(time * 3f) > 0.4f) P else 0f), false)
        world?.trinketOffers?.forEachIndexed { k, t -> blit(c, Sprites.get(trinketSpriteName(t)), x - 0.58f + k * 0.3f, y + 0.28f, 0.6f) }
        if ((time * 0.7f) % 1f < 0.3f) bling(c, x + 0.35f, y - 0.35f, true)
    }

    /** Der Rätselstein: brummelt mit leuchtenden Augen vor sich hin, über ihm hüpft ein Fragezeichen. */
    private fun drawRiddleStone(c: Canvas, x: Float, y: Float, time: Float) {
        shadow(c, x, y + 0.45f, 0.9f)
        val talk = (time * 0.4f) % 1f < 0.35f && sin(time * 14f) > 0f
        blit(c, Sprites.get(if (talk) "raetselstein_a" else "raetselstein"), x - 0.7f, y - 0.85f, 1.4f)
        val oy = y - 1.65f - (if (sin(time * 4f) > 0f) 2 * P else 0f); val ox = x - 2.5f * P
        val k = Sprites.PALETTE['k']!!
        val mark = listOf(0 to 1, 1 to 0, 2 to 0, 3 to 0, 4 to 1, 4 to 2, 3 to 3, 2 to 4, 2 to 6)
        fill.color = k; for ((px, py) in mark) c.drawRect(snap(ox) + (px - 1) * P, snap(oy) + (py - 1) * P, snap(ox) + (px + 2) * P, snap(oy) + (py + 2) * P, fill)
        fill.color = Pal.GOLD; for ((px, py) in mark) c.drawRect(snap(ox) + px * P, snap(oy) + py * P, snap(ox) + (px + 1) * P, snap(oy) + (py + 1) * P, fill)
    }

    private fun drawChest(c: Canvas, x: Float, y: Float, time: Float) {
        shadow(c, x, y, 0.4f)
        val l = snap(x) - 6 * P; val t = snap(y) - 9 * P
        fun box(a: Int, b: Int, w: Int, h: Int, ch: Char) { fill.color = Sprites.PALETTE[ch]!!; c.drawRect(l + a * P, t + b * P, l + (a + w) * P, t + (b + h) * P, fill) }
        box(0, 0, 12, 10, 'k'); box(1, 1, 10, 3, 'E'); box(1, 4, 10, 1, 't'); box(1, 5, 10, 4, 'T')
        for (a in intArrayOf(2, 9)) { box(a, 1, 1, 8, 'U') }
        box(5, 3, 2, 3, 'y')
        if (sin(time * 2.4f + x) > 0.8f) { box(8, 1, 1, 1, 'W'); box(7, 0, 3, 1, 'W') }
    }

    /** Neutrales Gebäude mit der Fahne dessen, dem es gerade dient: grau, grün oder rot. */
    internal fun drawWonder(c: Canvas, w: de.taymaerz.abyssal.core.Wonder, time: Float) {
        shadow(c, w.cx, w.cy + 0.42f, 0.7f)
        val busy = w.since < 0.6f; val calm = (time * (if (w.kind == de.taymaerz.abyssal.core.WonderKind.KRIEGSTROMMEL && w.holder != de.taymaerz.abyssal.core.Holder.NIEMAND) 5f else 1.6f)).toInt() % 2 == 0
        blit(c, Sprites.get("w_" + w.kind.name.lowercase() + (if (busy || calm) "_a" else "")), w.cx - 12 * P, w.cy + 0.5f - 24 * P)
        val col = when (w.holder) { de.taymaerz.abyssal.core.Holder.DU -> Pal.GOOD; de.taymaerz.abyssal.core.Holder.FEIND -> Pal.DANGER; else -> Sprites.PALETTE['M']!! }
        val fx = snap(w.cx + 11 * P); val fy = snap(w.cy + 0.45f)
        fill.color = Sprites.PALETTE['k']!!; c.drawRect(fx - P, fy - 14 * P, fx + 2 * P, fy, fill); c.drawRect(fx, fy - 14 * P, fx + 8 * P, fy - 7 * P, fill)
        fill.color = Sprites.PALETTE['T']!!; c.drawRect(fx, fy - 13 * P, fx + P, fy, fill)
        val wave = if (sin(time * 5f) > 0f) P else 0f
        fill.color = col; c.drawRect(fx + P, fy - 13 * P, fx + 4 * P, fy - 8 * P, fill); c.drawRect(fx + 4 * P, fy - 13 * P + wave, fx + 7 * P, fy - 9 * P + wave, fill)
    }

    /** Die Figur eines Zwischenfalls: rennt, hüpft, fliegt oder rollt. */
    internal fun drawCaper(c: Canvas, m: de.taymaerz.abyssal.core.Caper, time: Float) {
        val step = (time * 9f).toInt() % 2 == 0
        val name = when (m.kind) {
            de.taymaerz.abyssal.core.Mishap.ZIEGE -> "ms_ziege"; de.taymaerz.abyssal.core.Mishap.FROSCH -> "ms_frosch"
            de.taymaerz.abyssal.core.Mishap.ELSTER -> "ms_elster"; de.taymaerz.abyssal.core.Mishap.SCHWEIN -> "ms_schwein"; else -> "ms_kaese"
        }
        shadow(c, m.x, m.y + 0.38f, 0.4f)
        if (m.kind == de.taymaerz.abyssal.core.Mishap.KAESE) {
            // Rollt in Vierteldrehungen, damit die Kunstpixel gerade bleiben
            c.save(); c.rotate(m.facing * 90f * ((time * 8f).toInt() % 4), snap(m.x), snap(m.y)); blit(c, Sprites.get(name), m.x - 0.5f, m.y - 0.5f); c.restore()
            return
        }
        val hop = when (m.kind) { de.taymaerz.abyssal.core.Mishap.FROSCH -> abs(sin(time * 7f)) * 0.6f; de.taymaerz.abyssal.core.Mishap.ELSTER -> 0.5f + sin(time * 5f) * 0.1f; else -> if (step) P else 0f }
        unit(c, if (m.kind == de.taymaerz.abyssal.core.Mishap.FROSCH) (if (hop > 0.25f) "ms_frosch_a" else "ms_frosch") else if (step) name + "_a" else name, m.x, m.y + 0.42f - hop, m.facing < 0)
        if (m.loot > 0f) for (n in 0 until 3) pixel(c, m.x + m.facing * 0.42f + (n - 1) * P, m.y - 0.02f - hop + (n % 2) * P, Pal.GOLD, 2)
        if (m.kind == de.taymaerz.abyssal.core.Mishap.SCHWEIN) for (n in 0 until 4) pixel(c, m.x - m.facing * (0.5f + n * 0.16f), m.y + 0.36f + (n % 2) * P, 0x90FFE89A.toInt(), 2)
    }

    /** Der Frosch sitzt mitten im Gesicht. */
    private fun faceFrog(c: Canvas, x: Float, top: Float, time: Float) = blit(c, Sprites.get("ms_frosch"), x - 0.3f, top - 0.14f + (if (sin(time * 8f) > 0f) P else 0f), 0.6f)

    private fun drawPoofs(c: Canvas) {
        for (p in poofs) {
            val f = (p.t / 0.45f * 4).toInt().coerceIn(0, 3)
            val b = Sprites.get("puff${f + 1}")
            if (p.big) {
                for ((dx, dy) in listOf(-0.25f to 0f, 0.25f to 0.05f, 0f to -0.2f)) blit(c, b, p.x + dx - 6 * P, p.y + dy - 9 * P)
            } else blit(c, b, p.x - 6 * P, p.y - 9 * P)
        }
    }

    // ---------- Markierungen ----------

    private fun drawDigMarks(c: Canvas, g: Game, time: Float) {
        val on = sin(time * 5f) > -0.3f
        val gold = Pal.GOLD; val k = Sprites.PALETTE['k']!!
        for (i in g.digMark.indices) {
            if (!g.digMark[i]) continue
            val l = (i % g.W).toFloat(); val t = (i / g.W).toFloat()
            // Laufende Ameisen: Klammern wandern einen Pixel nach innen und zurück
            // Nischen bekommen engere, grüne Klammern
            val niche = g.nicheMark[i]
            val tone = if (niche) Pal.FUNGUS else gold
            val inset = (if (on) 1 else 2) + (if (niche) 3 else 0)
            val col = if (on) tone else scale(tone, 0.75f)
            val e = 15 - inset; val len = 4
            val br = listOf(intArrayOf(inset, inset, inset, inset), intArrayOf(e - len + 1, inset, e, inset), intArrayOf(inset, e, inset, e - len + 1), intArrayOf(e - len + 1, e, e, e - len + 1))
            for (sh in 1 downTo 0) for (q in br) {
                val cc = if (sh == 1) k else col
                dot(c, l, t, q[0], q[1] + sh, cc, len, 1); dot(c, l, t, q[2], q[3] + sh, cc, 1, len)
            }
        }
    }

    private fun drawDanger(c: Canvas, g: Game) {
        val maxD = g.lichtwacht.maxDanger()
        for (i in g.lichtwacht.danger.indices) {
            val d = g.lichtwacht.danger[i]
            if (d < 0.2f || !g.walkable(i)) continue
            val l = (i % g.W).toFloat(); val t = (i / g.W).toFloat()
            val lvl = ((d / maxD) * 3).toInt().coerceIn(0, 2)
            fill.color = Color.argb(50 + lvl * 40, 230, 50, 40)
            c.drawRect(l, t, l + 1f, t + 1f, fill)
            fill.color = Color.argb(150 + lvl * 35, 255, 80, 60)
            // Schraffur aus Pixeln, dichter je gefährlicher
            for (py in 0 until 16) for (px in 0 until 16) if ((px + py) % (6 - lvl * 2) == 0 && (px + py * 3) % 2 == 0) c.drawRect(l + px * P, t + py * P, l + (px + 1) * P, t + (py + 1) * P, fill)
        }
    }

    /** Ausschnitt mit dem Kopf im Bild eines Anführers: links, oben, rechts, unten. */
    private fun headOf(t: Trophy): Rect = when (t.chief) {
        Chief.OBERIN -> Rect(2, 1, 11, 9); Chief.KANONIKUS -> Rect(4, 1, 12, 7); Chief.HENKER -> Rect(2, 1, 9, 7)
        Chief.GLOECKNER -> Rect(6, 1, 13, 7); Chief.MINNESAENGER -> Rect(3, 0, 12, 8); null -> Rect(4, 0, 11, 6)
    }

    /** Ein Kopf auf dem Pfahl; (x, y) ist der Fuß. Ab und zu blinzelt er noch. */
    fun drawPike(c: Canvas, t: Trophy, x: Float, y: Float, time: Float, height: Int = 13) {
        val s = headOf(t); val ox = snap(x); val oy = snap(y)
        shadow(c, x, y, 0.14f)
        dot(c, ox, oy, -1, -height, 0xFF140C0A.toInt(), 3, height); dot(c, ox, oy, 0, -height, 0xFF8F5E34.toInt(), 1, height - 1)
        val nod = if ((time + t.ordinal * 1.7f) % 6f < 0.25f) 1 else 0
        val l = ox - (s.width() / 2) * P; val top = oy - (height + s.height() - 2 - nod) * P
        dst.set(l, top, l + s.width() * P, top + s.height() * P)
        src.set(s.left * 2, s.top * 2, s.right * 2, s.bottom * 2)
        c.drawBitmap(Sprites.fine(Sprites.get(t.chief?.sprite ?: "aldric")), src, dst, bmpPaint)
        dot(c, ox, oy, -2, -height + 2 + nod, 0xFF8E2A22.toInt(), 5, 1); dot(c, ox, oy, 0, -height + 3 + nod, 0xFFD8483A.toInt(), 1, 3)
    }

    /** Die Köpfe der in dieser Partie gefallenen Hauptleute stehen um den Herzstein. */
    private fun drawPikes(c: Canvas, g: Game, time: Float) {
        g.stats.trophies.keys.filter { it.head }.forEachIndexed { i, t ->
            drawPike(c, t, g.heartX + 0.5f + PIKES[i % PIKES.size], g.heartY + (if (i < 2) 0.1f else -0.25f), time)
        }
    }

    private fun drawHeart(c: Canvas, g: Game, time: Float) {
        drawPikes(c, g, time)
        drawHeartAt(c, time, g.heartX, g.heartY, (g.heartHp / Balance.HEART_HP).coerceIn(0f, 1f), "", factionRecolor('h', g.faction))
        // PvP: die Herzsteine der Mitspieler und der kalt glimmende des feindlichen Kults.
        g.pvp?.let { l -> for (s in l.rivals) {
            val v = g.villages.firstOrNull { it.seat == s }
            if (v != null && g.tiles[g.idx(v.heartX, v.heartY)] != de.taymaerz.abyssal.core.Tile.HEART) continue
            val (hx, hy) = l.heartOf(l.territories[s])
            drawHeartAt(c, time, hx, hy, v?.let { (it.heartHp / it.heartMax).coerceIn(0f, 1f) } ?: 1f, "")
        } }
        drawNoMansLand(c, g, time)
        for (it in g.npcs) if (g.tiles[g.idx(it.heartX, it.heartY)] == de.taymaerz.abyssal.core.Tile.HEART) {
            drawHeartAt(c, time, it.heartX, it.heartY, (it.heartHp / de.taymaerz.abyssal.core.Npc.HEART_HP).coerceIn(0f, 1f), if (it.state == de.taymaerz.abyssal.core.Npc.State.PUPPET || it.state == de.taymaerz.abyssal.core.Npc.State.ALLY) "" else "#cool")
        }
    }

    /** Mythische Wesen in ihren Horten (groß, mit Lebensbalken) und entdeckte Fundorte als leuchtendes Zeichen. */
    private fun drawNoMansLand(c: Canvas, g: Game, time: Float) {
        for (b in g.beasts) {
            if (!b.alive) continue
            val bob = if (sin(time * 1.2f + b.x) > 0f) 0f else P
            val spr = Sprites.get(mythicSpriteName(b.kind))
            val sc = 1.6f
            blit(c, spr, b.x + 0.5f - spr.width * P * sc / 2f, b.y + 0.9f - spr.height * P * sc + bob, sc)
            fill.color = col(0xFF200808)
            c.drawRect(b.x + 0.05f, b.y - 0.55f, b.x + 0.95f, b.y - 0.45f, fill)
            fill.color = b.kind.color
            c.drawRect(b.x + 0.05f, b.y - 0.55f, b.x + 0.05f + 0.9f * (b.hp / b.kind.hp), b.y - 0.45f, fill)
        }
        for (s in g.sites) {
            if (!s.found || s.resolved) continue
            val pulse = 0.6f + 0.4f * sin(time * 3f)
            fill.color = withAlpha(col(0xFFFFD040), (120 * pulse).toInt())
            c.drawCircle(s.x + 0.5f, s.y + 0.5f, 0.45f + 0.1f * pulse, fill)
            sharpText.textSize = 0.6f
            sharpText.color = col(0xFF000000)
            c.drawText(s.kind.icon, s.x + 0.5f, s.y + 0.72f, sharpText)
        }
    }

    private fun drawHeartAt(c: Canvas, time: Float, hx: Int, hy: Int, frac: Float, tint: String, recolor: String = "") {
        val cx = hx + 0.5f
        val beat = (time % 1.3f)
        for (k in 0 until 8) {
            val a = time * 0.5f + k * PI.toFloat() / 4
            pixel(c, cx + cos(a) * 1.05f, hy + 0.5f + sin(a) * 1.05f, if (k % 2 == 0) Pal.EMBER else Pal.GOLD)
        }
        shadow(c, cx, hy + 1.0f, 0.55f, 120)
        val bob = (if (sin(time * 1.6f) > 0.3f) -1 else if (sin(time * 1.6f) < -0.3f) 1 else 0) * P
        val name = "heart$recolor" + if (tint.isNotEmpty()) tint else when { beat < 0.1f -> "#hot#hot"; beat < 0.22f -> "#hot"; frac < 0.25f && sin(time * 8f) > 0 -> "#cool"; else -> "" }
        val heart = Sprites.get(name)
        val l = snap(cx - 1f); val t = snap(hy + 0.3f - 14 * P) + bob
        blit(c, heart, l, t)
        // Herzschlag: ein Pixelring läuft nach außen
        if (beat < 0.5f) {
            val r = 0.7f + beat * 1.4f
            stroke.color = withAlpha(Pal.EMBER, (200 * (1f - beat * 2f)).toInt()); stroke.strokeWidth = P
            rect.set(snap(cx - r), snap(hy + 0.5f - r * 0.5f), snap(cx + r), snap(hy + 0.5f + r * 0.5f)); c.drawOval(rect, stroke)
        }
        val gl = ((time * 0.7f) % 3f)
        if (gl < 1f) dot(c, l, t, 12 + (gl * 4).toInt(), 6 + (gl * 4).toInt(), Sprites.PALETTE['W']!!, spriteW = 32)
        if (frac < 1f) {
            val k = Sprites.PALETTE['k']!!
            if (frac < 0.7f) for (d in 0 until 6) dot(c, l, t, 18 + d / 2, 6 + d, k, spriteW = 32)
            if (frac < 0.4f) for (d in 0 until 7) dot(c, l, t, 11 + d / 3, 13 + d, k, spriteW = 32)
            bar(c, cx, hy - 1.0f, 1.6f, frac, Pal.EMBER)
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

    // ---------- Effekte und Partikel ----------

    private val burstCache = HashMap<Long, Bitmap>()
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** Zauberexplosion als Pixelbild: Scheibe, die zum Ring wird und gerastert zerfällt. */
    private fun burstBmp(color: Int, rPx: Int, f: Int, ring: Boolean): Bitmap {
        val key = (color.toLong() and 0xffffffffL) or (rPx.toLong() shl 32) or (f.toLong() shl 44) or ((if (ring) 1L else 0L) shl 50)
        return burstCache.getOrPut(key) {
            val size = rPx * 2 + 1
            val px = IntArray(size * size)
            val k = (f + 1) / 6f
            val outer = rPx * (0.35f + 0.65f * k)
            val inner = if (ring) max(0f, outer - 2.5f) else outer * k * k * 0.85f
            val gone = (((k - 0.45f) / 0.55f).coerceIn(0f, 1f) * 16).toInt()
            val c0 = lerpColor(color, Color.WHITE, 0.75f); val c1 = lerpColor(color, Color.WHITE, 0.3f); val c3 = scale(color, 0.55f)
            for (y in 0 until size) for (x in 0 until size) {
                val d = hypot(x - rPx.toFloat(), y - rPx.toFloat())
                if (d > outer || d < inner) continue
                if (BAYER[(y and 3) * 4 + (x and 3)] < gone) continue
                val t = if (outer - inner < 0.5f) 1f else (d - inner) / (outer - inner)
                px[y * size + x] = when { t > 0.8f -> c0; t > 0.5f -> c1; t > 0.2f -> color; else -> c3 }
            }
            Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
        }
    }

    private var shotCanvas: Canvas? = null
    private val missiles = Missiles(P, { x, y, col, s -> shotCanvas?.let { pixel(it, x, y, col, s) } }, { n, x, y -> shotCanvas?.let { c -> val b = Sprites.get(n); blit(c, b, x - b.width * P / 2f, y - b.height * P / 2f) } })
    private fun shots(c: Canvas): Missiles { shotCanvas = c; return missiles }

    private val slashes = HashMap<Long, Bitmap>()

    /** Hiebbogen, eingefärbt nach der Schadensart. */
    private fun slash(n: Int, color: Int, left: Boolean): Bitmap = slashes.getOrPut((color.toLong() and 0xffffffffL) or (n.toLong() shl 32) or ((if (left) 1L else 0L) shl 40)) {
        val b = if (left) Sprites.getFlipped("slash$n") else Sprites.get("slash$n")
        if (color == Color.WHITE) return@getOrPut b
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (i in px.indices) if (px[i] ushr 24 != 0) px[i] = lerpColor(color, Color.WHITE, if (Color.red(px[i]) > 240) 0.55f else 0f)
        Bitmap.createBitmap(px, b.width, b.height, Bitmap.Config.ARGB_8888)
    }

    private fun drawEffects(c: Canvas, g: Game, time: Float) {
        val alive = IdentityHashMap<Effect, Boolean>()
        for (e in g.effects) {
            alive[e] = true
            val k = 1f - e.ttl / e.maxTtl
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
                    val look = Missiles.look(e); val ty = e.y2 - 0.3f
                    if (Missiles.far(e)) {
                        if (k < 0.85f || look == Missiles.Look.BLITZ) shots(c).fly(e, k / 0.85f, look, time)
                        if (k > 0.75f) shots(c).impact(e.x2, ty, look, (k - 0.75f) * 4f, time)
                    } else {
                        // Hieb in drei Bildern in der Farbe der Schadensart, dann der Einschlag am Ziel
                        val f = (k * 3).toInt().coerceIn(0, 2)
                        when (look) {
                            Missiles.Look.STICH -> shots(c).thrust(e, k)
                            Missiles.Look.WUCHT -> {}
                            else -> blit(c, slash(f + 1, if (look == Missiles.Look.HIEB) Color.WHITE else Missiles.chip(look), e.x2 < e.x), e.x2 - 6 * P, ty - 6 * P)
                        }
                        if (f >= 1 || look == Missiles.Look.WUCHT) shots(c).impact(e.x2, ty, look, if (look == Missiles.Look.WUCHT) k else (k - 0.33f) * 1.5f, time)
                    }
                    if (first && Settings.particles && !Missiles.far(e) && particles.size < 250) burst(e.x2, ty, Missiles.chip(look), 3, 1.1f, gravity = 2f, glow = Missiles.glow(look) != null)
                }
                EffectKind.SPELL -> {
                    if (first) burst(e.x, e.y, e.color, if (e.radius > 1f) 22 else 8, e.radius * 1.4f, glow = true)
                    val f = (k * 6).toInt().coerceIn(0, 5)
                    val rPx = (e.radius * TP).toInt().coerceIn(4, 56)
                    blit(c, burstBmp(e.color, rPx, f, false), e.x - rPx * P, e.y - rPx * P)
                }
                EffectKind.DIG -> if (first) burst(e.x, e.y, col(0xFF8E7660), 10, 1.2f, gravity = 3f)
                EffectKind.DEATH -> if (first) burst(e.x, e.y, e.color, 14, 1.4f)
                EffectKind.SLAP -> {
                    if (first) burst(e.x, e.y, Pal.GOLD, 10, 1.6f, glow = true)
                    // Die Hand im Stil des Volks: tragend (Standard), glühend (Brandmal) oder knöchern (Griff)
                    val hand = when (world?.faction?.handStyle) {
                        de.taymaerz.abyssal.core.HandStyle.BRAND -> "hand_brand"
                        de.taymaerz.abyssal.core.HandStyle.GRIP -> "hand_grip"
                        else -> "hand"
                    }.takeIf { Sprites.has(it) } ?: "hand"
                    if (k < 0.35f) {
                        blit(c, Sprites.get(hand), e.x - 2 * P, e.y - 0.95f + k * 1.2f)
                    } else {
                        blit(c, Sprites.get("${hand}_slap"), e.x - 6 * P, e.y - 0.55f)
                        if (k < 0.7f) blit(c, Sprites.get(if (k < 0.5f) "spark1" else "spark2"), e.x - 4 * P, e.y - 0.25f)
                    }
                }
                EffectKind.IMPACT -> {
                    if (first) burst(e.x, e.y, col(0xFFC0A0FF), 12, 2f)
                    val f = (k * 6).toInt().coerceIn(0, 5)
                    val rPx = (e.radius * TP).toInt().coerceIn(4, 40)
                    blit(c, burstBmp(e.color, rPx, f, true), e.x - rPx * P, e.y - rPx * P)
                }
                EffectKind.MOTIF -> {
                    // Das Leitbild regnet gestaffelt herab, das große in der Mitte zuletzt.
                    val b = Sprites.get("s_" + e.text)
                    val n = 4 + (e.radius * 2f).toInt()
                    for (i in 0..n) {
                        val u = ((k - (if (i == n) 0.25f else i * 0.35f / n)) / 0.6f)
                        if (u <= 0f || u >= 1f) continue
                        val a = i * 2.4f; val r = if (i == n) 0f else e.radius * (0.45f + 0.4f * ((i * 7) % 5) / 5f)
                        val fall = if (u < 0.45f) (1f - u / 0.45f) else 0f
                        val s = if (i == n) 1.4f else 0.8f
                        blit(c, b, e.x + cos(a) * r - 8 * P * s, e.y + sin(a) * r * 0.8f - 8 * P * s - fall * 2.2f, s, alpha = if (u > 0.75f) ((1f - u) / 0.25f * 255).toInt() else 255)
                    }
                }
                EffectKind.TEXT -> {} // immer scharf über [drawTexts]
            }
        }
        seenEffects.keys.retainAll(alive.keys)
    }

    /** Schwebende Zahlen in voller Auflösung (Bildschirmkoordinaten). */
    /** Platz eines schwebenden Texts: beim ersten Zeichnen gesucht und dann behalten, damit nichts springt. Maße in Kacheln. */
    private class TextSpot(val dx: Float, val dy: Float, val w: Float, val h: Float, val size: Float)
    private val textSpots = java.util.IdentityHashMap<Effect, TextSpot>()
    private var spotScale = 1f

    /** Schadenszahlen wachsen mit dem Treffer, Gewinne und Rufe haben ihre feste Größe. */
    private fun textSize(s: String): Float { val n = s.toIntOrNull(); return if (n == null || s[0] == '+') (if (s[0] == '+') 0.42f else 0.38f) else (0.34f + n * 0.004f).coerceAtMost(0.62f) }
    private fun rise(e: Effect) = (1f - e.ttl / e.maxTtl) * 0.6f

    private fun spotFor(e: Effect, tile: Float): TextSpot = textSpots.getOrPut(e) {
        val size = textSize(e.text) * Pal.textScale; sharpText.textSize = tile * size
        val w = sharpText.measureText(e.text) / tile + 0.08f; val h = size * 0.86f
        fun free(dx: Float, dy: Float) = textSpots.none { (o, s) ->
            abs(o.x + s.dx - e.x - dx) < (s.w + w) / 2 && abs(o.y - rise(o) + s.dy - s.h / 2 - (e.y - rise(e) + dy - h / 2)) < (s.h + h) / 2 }
        var spot: TextSpot? = null
        // Zahlen weichen erst zur Seite aus, Rufe nach oben; jede Reihe höher ist weiter weg vom Geschehen.
        val step = if (w < 1f) w else 0f
        search@ for (row in 0..7) for (side in if (step > 0f) floatArrayOf(0f, step, -step) else floatArrayOf(0f)) if (free(side, -row * h)) { spot = TextSpot(side, -row * h, w, h, size); break@search }
        spot ?: TextSpot(0f, -8 * h, w, h, size)
    }

    fun drawTexts(c: Canvas, g: Game, tile: Float, camX: Float, camY: Float, ox: Float, oy: Float) {
        val px = tile / TP
        // Neue Schriftgröße: alle Plätze neu suchen. Verklungenes gibt seinen Platz frei.
        if (spotScale != Pal.textScale) { textSpots.clear(); spotScale = Pal.textScale }
        if (textSpots.isNotEmpty()) { val alive = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Effect, Boolean>()); alive.addAll(g.effects); textSpots.keys.retainAll(alive) }
        sharpText.typeface = Pal.SANS_BOLD
        for (e in g.effects) {
            if (e.kind != EffectKind.TEXT || e.text.isEmpty()) continue
            val s = spotFor(e, tile); val left = e.ttl / e.maxTtl
            // Bis zur Hälfte voll sichtbar, dann verblassen
            val a = (510 * left).toInt().coerceIn(0, 255)
            val half = s.w * tile / 2; val cx = (e.x + s.dx) * tile - camX; val cy = (e.y + s.dy - rise(e)) * tile - camY
            if (cx < -tile || cx > c.width + tile || cy < -tile || cy > c.height + tile) continue
            // Auf das Kunstpixelraster gerundet, damit die Zahlen mit der Welt „einrasten“; lange Rufe am Rand rücken ins Bild
            val sx = floor((if (half * 2 < c.width) cx.coerceIn(half, c.width - half) else c.width / 2f) / px) * px + ox; val sy = floor(cy / px) * px + oy
            // Treffer springen kurz auf
            sharpText.textSize = tile * s.size * (if (s.w < 1f) 1f + 0.35f * ((left - 0.88f) / 0.12f).coerceIn(0f, 1f) else 1f)
            if (sharpText.textSize * s.w / s.size > c.width) sharpText.textSize = c.width * s.size / s.w
            sharpText.style = Paint.Style.STROKE; sharpText.strokeWidth = px * 1.6f; sharpText.color = withAlpha(Pal.OUTLINE, a)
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

    private var ambTimer = 0f

    private fun updateParticles(g: Game, dt: Float, time: Float, x0: Int, y0: Int, x1: Int, y1: Int) {
        emberTimer -= dt
        if (emberTimer <= 0f) {
            emberTimer = 0.15f
            particles += Particle(
                g.heartX + 0.5f + (Math.random().toFloat() - 0.5f) * 0.9f, g.heartY + 0.2f,
                (Math.random().toFloat() - 0.5f) * 0.2f, -0.5f - Math.random().toFloat() * 0.4f, 1.6f, 1.6f, 0.035f, Pal.EMBER, 0f, true,
            )
            g.creatures.firstOrNull { it.state == CreatureState.FUSION }?.let { cr ->
                particles += Particle(cr.x + (Math.random().toFloat() - 0.5f) * 0.6f, cr.y + 0.2f, 0f, -0.8f, 0.8f, 0.8f, 0.03f, col(0xFFFFB060), 0f, true)
            }
        }
        // Umgebung: Staub im Licht, Sporen über Pilzen, Funken am Amboss, Nebel aus Fallen
        ambTimer -= dt
        if (ambTimer <= 0f && dt > 0f && Settings.particles) {
            ambTimer = 0.08f
            val x = x0 + (Math.random() * (x1 - x0 + 1)).toInt(); val y = y0 + (Math.random() * (y1 - y0 + 1)).toInt()
            if (g.inside(x, y)) {
                val i = g.idx(x, y)
                val fx = x + Math.random().toFloat(); val fy = y + Math.random().toFloat()
                when {
                    g.room[i] == RoomType.FARM.ordinal && hash(i, 60) % 3 != 0 ->
                        particles += Particle(fx, y + 0.5f, (Math.random().toFloat() - 0.5f) * 0.1f, -0.15f, 2.5f, 2.5f, 0.03f, Sprites.PALETTE['q']!!, 0f, false)
                    g.room[i] == RoomType.WERKSTATT.ordinal && hash(i, 90) % 3 == 0 && Math.random() < 0.4 ->
                        burst(x + 0.5f, y + 0.45f, Sprites.PALETTE['O']!!, 3, 0.9f, gravity = 3f, glow = true)
                    g.trap[i] >= 0 && TrapType.entries[g.trap[i]].effect == TrapEffect.MIST && g.trapUses[i] > 0 ->
                        particles += Particle(x + 0.5f, y + 0.5f, (Math.random().toFloat() - 0.5f) * 0.3f, -0.1f, 1.8f, 1.8f, 0.07f, Sprites.PALETTE['A']!!, 0f, false)
                    // Luft der Tiefe: Sporen steigen, Tropfen fallen, Glut treibt hoch
                    g.floors > 1 && g.floorOf(y) == 1 && open(g, x, y) ->
                        particles += Particle(fx, fy, (Math.random().toFloat() - 0.5f) * 0.12f, -0.12f, 3.2f, 3.2f, 0.035f, col(0xFF8CE8B0), 0f, true)
                    g.floors > 1 && g.floorOf(y) == 2 && open(g, x, y) ->
                        particles += Particle(fx, fy - 0.8f, 0f, 0.4f, 0.6f, 0.6f, 0.035f, col(0xFFA8D4F0), 3f, false)
                    g.floors > 1 && g.floorOf(y) == 3 && open(g, x, y) ->
                        particles += Particle(fx, fy, (Math.random().toFloat() - 0.5f) * 0.2f, -0.45f, 1.8f, 1.8f, 0.035f, Pal.EMBER, 0f, true)
                    open(g, x, y) ->
                        particles += Particle(fx, fy, 0.05f + (Math.random().toFloat() - 0.5f) * 0.05f, (Math.random().toFloat() - 0.5f) * 0.05f, 3f, 3f, 0.03f, col(0xFF8E7660), 0f, false)
                }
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
        // Blutmond: nachts und während der Welle färbt sich das Licht rot
        val blood = g.bloodMoon && (g.waveActive || p >= 0.6f)
        // Grundlicht leicht violett; Vignette an den Rändern
        for (yy in 0 until ch) for (xx in 0 until cw) {
            val nx = (xx * cell - w / 2f) / (w / 2f); val ny = (yy * cell - h / 2f) / (h / 2f)
            val v = 1f - 0.35f * ((sqrt(nx * nx + ny * ny) - 0.75f) / 0.6f).coerceIn(0f, 1f)
            val k = yy * cw + xx
            if (blood) { cr[k] = amb * 1.05f * v; cg[k] = amb * 0.62f * v; cb[k] = amb * 0.66f * v }
            else { cr[k] = amb * 0.92f * v; cg[k] = amb * 0.86f * v; cb[k] = amb * 1.0f * v }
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
        lightAt(g.heartX + 0.5f, g.heartY + 0.3f, 5.5f * pulse, Pal.EMBER, 1f)
        lightAt(g.gateX + 0.5f, g.gateY + 0.6f, 3.2f, col(0xFFFFF4C8), 0.9f)
        for (it in g.npcs) if (g.tiles[g.idx(it.heartX, it.heartY)] == de.taymaerz.abyssal.core.Tile.HEART) { lightAt(it.heartX + 0.5f, it.heartY + 0.3f, 4.5f * pulse, Pal.VIOLET, 0.9f) }
        for (i in g.tiles.indices) {
            val x = i % g.W; val y = i / g.W
            when {
                g.room[i] == RoomType.TEMPEL.ordinal && hash(i, 95) % 2 == 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f + (if (sin(time * 9f + i) > 0.5f) 0.15f else 0f), col(0xFFFFC060), 0.75f)
                g.room[i] == RoomType.ALTAR.ordinal && hash(i, 98) % 3 == 0 -> lightAt(x + 0.5f, y + 0.5f, 2.2f, Pal.EMBER, 0.55f)
                g.room[i] == RoomType.FARM.ordinal && hash(i, 99) % 4 == 0 -> lightAt(x + 0.5f, y + 0.5f, 1.6f, Pal.FUNGUS, 0.4f)
                g.building[i] == BuildingType.WACHTURM.ordinal || g.building[i] == BuildingType.MAHNMAL.ordinal -> lightAt(x + 0.5f, y + 0.2f, 1.8f, Pal.VIOLET, 0.6f)
                g.building[i] == BuildingType.FEUERBECKEN.ordinal -> lightAt(x + 0.5f, y + 0.2f, 3.2f + (if (sin(time * 11f + i) > 0.3f) 0.2f else 0f), col(0xFFFF9030), 0.9f)
                g.building[i] == BuildingType.PECHKESSEL.ordinal -> lightAt(x + 0.5f, y + 0.5f, 1.4f, Pal.EMBER, 0.45f)
                g.building[i] == BuildingType.BRUNNEN.ordinal -> lightAt(x + 0.5f, y + 0.5f, 2.2f, col(0xFFFF4030), 0.7f)
                g.tiles[i] == Tile.CRYSTAL -> lightAt(x + 0.5f, y + 0.6f, 1.6f, Pal.VIOLET, 0.6f)
                g.tiles[i] == Tile.GOLD && sin(time * 2f + i) > 0.7f -> lightAt(x + 0.5f, y + 0.5f, 1.0f, Pal.GOLD, 0.35f)
                g.building[i] >= 0 || g.rivalBuilding[i] >= 0 -> lightAt(x + 0.5f, y + 0.4f, 2.0f, col(0xFFFFC070), 0.6f)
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
        // Leuchtende Geschosse nehmen ihr Licht mit
        var lit = 0
        for (e in g.effects) if (e.kind == EffectKind.HIT && lit < 24 && Missiles.far(e)) Missiles.glow(Missiles.look(e))?.let { col ->
            val (x, y) = missiles.at(e, 1f - e.ttl / e.maxTtl, Missiles.look(e)); lightAt(x, y, 1.6f, col, 0.7f); lit++
        }

        // Je Pixel: bilinear zwischen Zellen, dann gerastert auf feste Stufen
        val inv = 1f / cell
        for (y in 0 until h) {
            val fy = y * inv; val yi = fy.toInt(); val ty = fy - yi
            val row0 = yi * cw; val row1 = min(ch - 1, yi + 1) * cw
            for (x in 0 until w) {
                val fx = x * inv; val xi = fx.toInt(); val tx = fx - xi
                val a = row0 + xi; val b = a + 1; val cc = row1 + xi; val d = cc + 1
                fun at(arr: FloatArray): Float {
                    val top = arr[a] + (arr[b] - arr[a]) * tx
                    val bot = arr[cc] + (arr[d] - arr[cc]) * tx
                    return (top + (bot - top) * ty).coerceIn(0f, 1f)
                }
                val lr = at(cr); val lg = at(cg); val lb = at(cb)
                // Nur die Helligkeit springt in Stufen. Je Farbkanal gerundet kippte der Farbton zwischen den Bändern (Regenbogenringe).
                val v = max(lr, max(lg, lb))
                val k = if (v <= 0f) 0f else min(1f, floor(v * levels + 0.5f) / levels) / v * 255f
                lightPx[y * w + x] = (0xFF shl 24) or (min(255, (lr * k).toInt()) shl 16) or (min(255, (lg * k).toInt()) shl 8) or min(255, (lb * k).toInt())
            }
        }
        lightBmp!!.setPixels(lightPx, 0, w, 0, 0, w, h)
        c.drawBitmap(lightBmp!!, 0f, 0f, mulPaint)
    }

    /** Kerzenpositionen eines Tempelfelds (für Licht und alte Aufrufer). */
    fun candlesOf(i: Int): List<Pair<Float, Float>> = listOf(4.5f / TP to 6f / TP, 10.5f / TP to 6f / TP)
}

/**
 * Einheiten-Bild je Körper. Neue Fraktions-Einheiten teilen sich die drei Grundkörper und werden
 * über die Palette ihrer Fraktion eingefärbt (Spielerfarbe): Bund natürlich, Asche hell, Stille dunkel.
 */
internal fun bodySpriteName(b: Body): String {
    val plain = plainSpriteName(b)
    if (b.tier !in 1..3 || b in FIXED_LOOKS || plain.startsWith("u_")) return Bestiary.mergeGear(plain)
    val gear = Bestiary.gearOf(b) { if (it in FIXED_LOOKS) "fixed:${it.name}" else plainSpriteName(it) }
    return Bestiary.mergeGear(if (gear.isEmpty()) plain else "$plain#$gear")
}

/**
 * Bewohner der Biome: 20 je Biom auf 4 Körpervorlagen. Jeder bekommt die Hautfarben seines Bioms und eine
 * eigene Abstufung (hell, dunkel, zweite Biomfarbe), dazu eine eigene Größe – so gleicht keiner dem anderen und
 * keiner den Truppen einer Fraktion.
 */
/**
 * Herzstein, Wichtel und Tor in den Farben des eigenen Volks: der Kristall in der Volksfarbe (Orange bleibt Orange),
 * die Wichtel mit der Volkshaut (der Bund behält seine braunen Wichtel), das Torholz getönt (Holzvölker behalten es).
 */
internal fun factionRecolor(src: Char, f: de.taymaerz.abyssal.core.Faction): String {
    val k = Bestiary.factionSkin(f)
    val keep = when (src) { 'h' -> k == 'O'; 'i' -> f == de.taymaerz.abyssal.core.Faction.BUND; else -> k == 'T' || k == 'G' }
    return if (keep) "" else "#rp$src$k"
}

internal fun dwellerSpriteName(k: de.taymaerz.abyssal.core.Dweller): String {
    val v = dwellerVariant(k)
    val skins = BIOME_SKINS[k.biome] ?: "WSD"
    val tone = when (v % 3) { 1 -> "#hot"; 2 -> "#cool"; else -> "" }
    return "${dwellerShape(k)}#sk${skins[(v / 3) % 3]}$tone"
}

internal fun dwellerScale(k: de.taymaerz.abyssal.core.Dweller): Float = 0.62f + 0.03f * dwellerVariant(k)

private fun dwellerShape(k: de.taymaerz.abyssal.core.Dweller) = plainSpriteName(k.look).replace(Regex("#sk."), "")

/** Laufende Nummer unter den Bewohnern des Bioms, die dieselbe Körperform haben. */
private fun dwellerVariant(k: de.taymaerz.abyssal.core.Dweller): Int {
    val shape = dwellerShape(k)
    val same = de.taymaerz.abyssal.core.Dwellers.all.filter { it.biome == k.biome && dwellerShape(it) == shape }
    return same.indexOf(k).coerceAtLeast(0)
}

/** Drei Hautfarben je Biom. */
private val BIOME_SKINS = mapOf(
    de.taymaerz.abyssal.core.Biome.SANDSTEIN to "YNO",
    de.taymaerz.abyssal.core.Biome.HOELLE to "RDP",
    de.taymaerz.abyssal.core.Biome.KERN to "OYS",
    de.taymaerz.abyssal.core.Biome.TROPFSTEIN to "SWP",
    de.taymaerz.abyssal.core.Biome.SEE to "BTS",
    de.taymaerz.abyssal.core.Biome.TUEMPEL to "TBG",
    de.taymaerz.abyssal.core.Biome.MOOS to "GTY",
    de.taymaerz.abyssal.core.Biome.EIS to "WBS",
)

private val OWN_LOOKS = mapOf(
    Body.LEG_EINHORN to "leg_einhorn", Body.LEG_DSCHINN to "leg_dschinn", Body.LEG_PHOENIX to "leg_phoenix",
    Body.LEG_LEVIATHAN to "leg_leviathan", Body.VORBOTE to "vorbote", Body.UEBERLAEUFER to "ueberlaeufer",
)

/** Reittiere sind etwas größer als ihre Reiter. */
private const val MOUNT_SCALE = 1.25f

/** Bild eines Reittiers samt Fellfarbe. */
internal fun mountSpriteName(m: de.taymaerz.abyssal.core.MountKind): String = "mt_${m.look}#sk${m.skin}"

/** Schmuck der sechs Grundräume im Stil des Volks (der Bund und Völker ohne eigenes Bild: Ei, Pilz, Gold …). */
internal fun baseProp(f: de.taymaerz.abyssal.core.Faction, room: RoomType): String {
    val own = "f_" + f.name.lowercase() + "_" + when (room) {
        RoomType.BRUT -> "brut"; RoomType.FARM -> "farm"; RoomType.SCHATZ -> "schatz"
        RoomType.WERKSTATT -> "werkstatt"; RoomType.TEMPEL -> "tempel"; RoomType.ALTAR -> "altar"; else -> return ""
    }
    if (Sprites.has(own)) return own
    return when (room) { RoomType.BRUT -> "egg"; RoomType.FARM -> "mushroom"; RoomType.SCHATZ -> "gold"; RoomType.WERKSTATT -> "anvil"; RoomType.TEMPEL -> "candles"; else -> "sigil" }
}

/** Mythische Wesen im Niemandsland: eigenes Bild, sonst die Gestalt ihres Vorbilds. */
internal fun mythicSpriteName(m: de.taymaerz.abyssal.core.Mythic): String =
    ("myth_" + m.name.lowercase()).takeIf { Sprites.has(it) } ?: bodySpriteName(m.look)

/** Einheiten mit festem Bild (Goblins des Bundes, Überläufer, Vorbote …) bekommen keine Zusatzausrüstung. */
private val FIXED_LOOKS = setOf(Body.ROTZAHN, Body.MOOSSPAEHER, Body.SCHLACKENHAND, Body.UEBERLAEUFER, Body.UNTOT_SKELETT, Body.VORBOTE)

/** Einheiten-Bild ohne Ausrüstung. */
internal fun plainSpriteName(b: Body): String {
    ("u_" + b.name.lowercase()).takeIf { it in UNITS1 || it in UNITS2 || it in NEWFOLK }?.let { return it }
    // Eigene Bilder für Sagenhafte Wesen, Vorbote und Überläufer
    OWN_LOOKS[b]?.takeIf { Sprites.has(it) }?.let { return it }
        val base = when (b) {
        Body.ROTZAHN -> "rotzahn"
        Body.MOOSSPAEHER -> "moos"
        Body.SCHLACKENHAND -> "schlacke"
        Body.UEBERLAEUFER -> "knappe#cult"
        Body.UNTOT_SKELETT -> "skelett"
        Body.VORBOTE -> "schlacke#hot"
        // Sagenhafte Wesen strahlen in Gold und Silber.
        Body.LEG_EINHORN -> "bestie#skW#hot"
        Body.LEG_DSCHINN -> "geist#purple"
        Body.LEG_PHOENIX -> "vogel#skO#hot"
        Body.LEG_LEVIATHAN -> "schleim#skB#hot"
        else -> Bestiary.shapeOf(b)?.let { return it } ?: when (b.stats.role) {
            de.taymaerz.abyssal.core.Role.FERN -> "moos"
            de.taymaerz.abyssal.core.Role.STUETZE -> "schlacke"
            else -> "rotzahn"
        }.let { return it + b.faction.tint + Bestiary.goblinMark(b.faction) }
    }
    return base + b.faction.tint
}

/** Eigenes Bild eines Tiers („a_hoehlenbaer“), sonst sein Vorlagenkörper. */
internal fun animalSpriteName(an: de.taymaerz.abyssal.core.Animal): String =
    ("a_" + an.name.lowercase()).takeIf { Sprites.has(it) } ?: bodySpriteName(an.look)

/** Eigenes Bild eines Söldnerhelden nach seinem Namen (gleich welche Sprache), sonst null. */
internal fun mercSpriteName(name: String?): String? {
    if (name == null) return null
    val i = de.taymaerz.abyssal.core.Guild.HERO_NAMES.indexOfFirst { n -> n.split('|').any { it == name } }
    return if (i >= 0) "merc_$i".takeIf { Sprites.has(it) } else null
}

internal fun trinketSpriteName(t: de.taymaerz.abyssal.core.Trinket) = "tk_" + t.name.lowercase()

/** Eigenes Bild eines Markt-Artefakts („art_kronjuwel“), sonst null. */
internal fun artifactSpriteName(art: de.taymaerz.abyssal.core.Artifact): String? =
    ("art_" + art.name.lowercase()).takeIf { Sprites.has(it) }

/** Die drei Gesichter eines Volks für die Auswahl: vorn die stärkste Frontfigur, dahinter Stütze und Fernkampf. */
internal fun factionFaces(f: de.taymaerz.abyssal.core.Faction): List<Body> {
    FACES[f]?.let { return it }
    val r = de.taymaerz.abyssal.core.rosterOf(f)
    fun pick(role: de.taymaerz.abyssal.core.Role) = r.filter { it.stats.role == role }
    val front = pick(de.taymaerz.abyssal.core.Role.FRONT).maxByOrNull { it.tier } ?: r.first()
    val back = listOfNotNull(pick(de.taymaerz.abyssal.core.Role.STUETZE).firstOrNull(), pick(de.taymaerz.abyssal.core.Role.FERN).maxByOrNull { it.tier }) + r.filter { it != front }
    return listOf(front) + back.distinct().take(2)
}

/** Völker, deren bekannteste Figur nicht die stärkste ist. */
private val FACES = mapOf(
    de.taymaerz.abyssal.core.Faction.BUND to listOf(Body.ROTZAHN, Body.MOOSSPAEHER, Body.SCHLACKENHAND),
    de.taymaerz.abyssal.core.Faction.HUEHNER to listOf(Body.HUHN_KAMPF, Body.HUHN_HAHN, Body.HUHN_GLUCKE),
    de.taymaerz.abyssal.core.Faction.LIEBESWESEN to listOf(Body.LIEBE_SUCCUBUS, Body.LIEBE_SIRENE, Body.LIEBE_NYMPHE),
    de.taymaerz.abyssal.core.Faction.PFOTENREICH to listOf(Body.PFOT_MENSCH, Body.PFOT_KATZE, Body.PFOT_MOPS),
    de.taymaerz.abyssal.core.Faction.AEGYPTEN to listOf(Body.AEGY_ANUBIS, Body.AEGY_BASTET, Body.AEGY_MUMIE),
    de.taymaerz.abyssal.core.Faction.PFUETZLINGE to listOf(Body.PFUE_KAULQUAPPE, Body.PFUE_AXOLOTL, Body.PFUE_MUTTER),
    de.taymaerz.abyssal.core.Faction.BAYERN to listOf(Body.BAY_WOLPERTINGER, Body.BAY_PERCHT, Body.BAY_MOOSMANDL),
    de.taymaerz.abyssal.core.Faction.JAPAN to listOf(Body.JAPAN_SAMURAI_ONI, Body.JAPAN_KITSUNE, Body.JAPAN_TENGU),
    de.taymaerz.abyssal.core.Faction.MAERCHEN to listOf(Body.MAER_KATER, Body.MAER_DRACHE, Body.MAER_PFEFFERKUCHEN),
    de.taymaerz.abyssal.core.Faction.GRAB to listOf(Body.GRUFTWaechter, Body.SEELENHUETER, Body.SCHATTENRUFER),
)
