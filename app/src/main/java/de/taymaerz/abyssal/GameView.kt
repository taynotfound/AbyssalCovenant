package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.setRally
import de.taymaerz.abyssal.core.digStairs
import de.taymaerz.abyssal.core.floorHeight
import de.taymaerz.abyssal.core.floorOf
import de.taymaerz.abyssal.core.floorTop
import de.taymaerz.abyssal.core.stairsBlocked
import de.taymaerz.abyssal.core.commandHero
import de.taymaerz.abyssal.core.trinketTraderHere
import de.taymaerz.abyssal.core.trinketTraderSpot
import de.taymaerz.abyssal.core.placeWallLine
import de.taymaerz.abyssal.core.title
import de.taymaerz.abyssal.core.tr
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Spell
import de.taymaerz.abyssal.core.castSpell
import de.taymaerz.abyssal.core.markNiche
import de.taymaerz.abyssal.core.grand
import de.taymaerz.abyssal.core.springGrand
import de.taymaerz.abyssal.core.wallPart
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.tapMishap
import kotlin.math.abs
import kotlin.math.sin

sealed class Mode(private val labelFn: () -> String) {
    val label: String get() = labelFn()
    data object Hand : Mode({ tr("Hand des Bundes", "Hand of the Covenant") })
    data object Dig : Mode({ tr("Graben – über Fels wischen", "Dig – swipe over rock") })
    data object Niche : Mode({ tr("Nische – Fels am Gang antippen", "Niche – tap rock by a corridor") })
    data object Rally : Mode({ tr("Sammelpunkt – Bodenfeld antippen", "Rally point – tap a floor tile") })
    data object Stairs : Mode({ tr("Treppe hinab – Gangfeld antippen", "Stairs down – tap a corridor tile") })
    data class Room(val type: RoomType?) : Mode({ if (type == null) tr("Raum entfernen – über Boden wischen", "Remove room – swipe over floor") else "${type.label} – " + tr("über Boden wischen", "swipe over floor") })
    data class Build(val type: BuildingType) : Mode({ "${type.label} – " + tr("Gangfeld antippen", "tap a corridor tile") })
    data class Trap(val type: TrapType) : Mode({ "${type.label} – " + (if (type.water) tr("tiefes Wasser antippen", "tap deep water") else tr("Gangfeld antippen", "tap a corridor tile")) })
    data class Cast(val spell: Spell) : Mode({ "${spell.label} – " + tr("Ziel antippen", "tap a target") })
    data object Demolish : Mode({ tr("Abreißen – Feld antippen", "Demolish – tap a tile") })
}

/** Spielfeld: Kamera, Gesten und Hand. Die Simulation läuft hier im Takt der Bildschirmaktualisierung. */
@SuppressLint("ViewConstructor")
class GameView(context: Context, private val host: Host) : View(context) {

    // ---------------------------------------------------------------- Abschluss-Sequenzen

    private val stage = FinisherStage()
    private var finish: de.taymaerz.abyssal.core.Finish? = null
    private var finishTime = 0f
    private var finishSounds = 0
    private var sinceFinish = 99f
    /** Läuft gerade eine Sequenz, die das Spiel anhält? Endkarten warten so lange. */
    val finishing: Boolean get() = finish != null

    /** Holt die nächste fällige Sequenz ab. Im Mehrspieler läuft sie klein in der Ecke, ohne die anderen warten zu lassen. */
    private fun finisherTick(g: Game, dt: Float) {
        sinceFinish += dt
        val f = finish
        if (f != null) {
            if (blocked) return
            finishTime += dt
            val at = finishTime - FinisherStage.HIT
            if (finishSounds == 0) { Sfx.play(Sfx.S.BOSS); finishSounds = 1 }
            if (finishSounds == 1 && at >= 0f) { Sfx.play(Sfx.S.THUD); Sfx.play(Sfx.S.HIT, 0); finishSounds = 2; buzz(HapticFeedbackConstants.LONG_PRESS) }
            if (finishSounds == 2 && at >= 1.1f) { Sfx.play(Sfx.S.DEATH); finishSounds = 3 }
            if (finishTime > FinisherStage.LENGTH) { finish = null; sinceFinish = 0f }
            return
        }
        val level = Settings.finishers
        while (finish == null) {
            val n = g.finishes.removeFirstOrNull() ?: break
            // „Besondere Tode“: Anführer und dein Hauptheld immer, andere höchstens alle 15 Sekunden.
            val show = when (level) { 0 -> false; 1 -> n.rank == 2 || (n.rank == 1 && sinceFinish > 15f); else -> true }
            if (show) { finish = n; finishTime = 0f; finishSounds = 0 }
        }
    }

    private fun drawFinisher(c: Canvas) {
        val f = finish ?: return
        val d = resources.displayMetrics.density
        stage.heraldLook = renderer.heraldLook
        val full = !Coop.active && !Pvp.active
        val w = if (full) width * 0.94f else width * 0.42f
        val h = w * FinisherStage.H / FinisherStage.W
        val top = if (full) (height - h) / 2 else host.viewportTop() + 8 * d
        val left = if (full) (width - w) / 2 else width - w - 8 * d
        stage.draw(c, f, finishTime, RectF(left, top, left + w, top + h), full, Settings.blood, d)
    }

    interface Host {
        val game: Game
        fun onFrame(dt: Float)
        fun toast(msg: String)
        fun viewportTop(): Float
        fun viewportBottom(): Float
        fun highlightTiles(): List<Int>
        /** Öffnet das Menü eines Hauses (Werft, Markt, …); false, wenn es keins hat. */
        fun openBuilding(b: BuildingType): Boolean = false
        /** Der Artefaktehändler wurde angetippt. */
        fun openTrinkets() {}
        /** Der Rätselstein wurde angetippt. */
        fun openPuzzle() {}
        /** Ein neutrales Gebäude wurde angetippt. */
        fun openWonder(w: de.taymaerz.abyssal.core.Wonder) {}
        /** Wehrbau auf Feld [i]: Stufe, Leben, Ausbau. */
        fun openEngine(i: Int): Boolean = false
        /** Öffnet das Menü eines Raums (Fusionsaltar → Fusion); false, wenn es keins hat. */
        fun openRoom(r: RoomType): Boolean = false
    }

    var mode: Mode = Mode.Hand
        set(v) { field = v; lineAnchor = -1 }
    /** Anfang einer Mauerlinie (Feldindex) oder −1. */
    var lineAnchor = -1
    var speed = 1f
    var paused = false
    /** Etwas liegt über dem Spielfeld: Sequenzen warten, bis man sie sieht. */
    var blocked = false
    var showDanger = false

    val renderer = Renderer()
    private var tile = 48f
    /** Gewünschte Zoomstufe; [tile] ist davon das nächste ganze Vielfache von 16 (ein Kunstpixel = S Bildschirmpixel). */
    private var zoom = 48f
    private fun snapTile(z: Float): Float { val n = z / 16f
        // Ab Stufe 4 nur gerade: Dann ist auch ein halber Kunstpixel ein ganzer Bildpunkt.
        return 16f * (if (n < 3.5f) kotlin.math.max(2, kotlin.math.round(n).toInt()) else kotlin.math.round(n / 2f).toInt() * 2) }
    private var camX = 0f
    private var camY = 0f
    private var lastFrame = 0L
    private var fitted = false
    private val start = System.nanoTime()
    private val hl = Paint(0).apply { isFilterBitmap = false }
    private val hlFill = Paint(0).apply { isFilterBitmap = false }
    private val rect = RectF()

    // ---------------------------------------------------------------- Kamera

    /** Etage, die gerade zu sehen ist. */
    var floor = 0; private set
    /** Sichtbarer Ausschnitt in Feldern. */
    fun viewRect() = RectF(worldX(0f), worldY(host.viewportTop()), worldX(width.toFloat()), worldY(host.viewportBottom()))

    fun focus(wx: Float, wy: Float) {
        floor = host.game.floorOf(wy.toInt())
        val top = host.viewportTop(); val bottom = host.viewportBottom()
        camX = wx * tile - width / 2f
        camY = wy * tile - (top + bottom) / 2f
        clampCam()
    }

    fun centerX() = worldX(width / 2f)
    fun centerY() = worldY((host.viewportTop() + host.viewportBottom()) / 2f)

    private fun fit() {
        if (fitted || width == 0) return
        fitted = true
        zoom = width / 10f
        tile = snapTile(zoom)
        focus(host.game.heartX + 0.5f - 1f, host.game.heartY - 3.5f)
    }

    private fun clampCam() {
        val top = host.viewportTop(); val bottom = host.viewportBottom()
        val g = host.game
        if (floor >= g.floors) floor = 0
        // Tiefere Etagen sind so breit wie das eigene Gebiet; der Blick bleibt auf der gewählten.
        val x0 = if (floor == 0) 0 else g.ox; val x1 = if (floor == 0) g.W else g.ox + Game.TW
        val y0 = g.floorTop(floor); val y1 = y0 + g.floorHeight(floor)
        val minX = x0 * tile - tile * 1.5f; val maxX = x1 * tile - width + tile * 1.5f
        val minY = y0 * tile - top - tile; val maxY = y1 * tile - bottom + tile
        camX = if (maxX < minX) (minX + maxX) / 2 else camX.coerceIn(minX, maxX)
        camY = if (maxY < minY) (minY + maxY) / 2 else camY.coerceIn(minY, maxY)
    }

    private fun worldX(sx: Float) = (sx + camX) / tile
    private fun worldY(sy: Float) = (sy + camY) / tile

    // ---------------------------------------------------------------- Zeichnen

    /** Für Bildschirmfotos und Animationsbilder: feste Uhrzeit statt der laufenden. */
    internal var fixedTime: Float? = null

    private var low: android.graphics.Bitmap? = null
    private var lowCanvas: Canvas? = null
    private val lowDst = RectF()
    private val blitPaint = Paint(0).apply { isFilterBitmap = false }

    override fun onDraw(canvas: Canvas) {
        fit()
        val g = host.game
        val nowNs = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else ((nowNs - lastFrame) / 1e9f).coerceAtMost(0.1f)
        lastFrame = nowNs
        finisherTick(g, dt)
        val frozen = paused || (finish != null && !Coop.active && !Pvp.active)
        val simDt = if (frozen) 0f else dt * speed
        g.update(simDt, System.currentTimeMillis())
        host.onFrame(dt)
        val time = fixedTime ?: ((nowNs - start) / 1e9f)
        // Pixelgrafik: Welt in halben Kunstpixeln (32 je Feld) zeichnen und um ganze Faktoren ohne Filter vergrößern.
        // Weit herausgezoomt wäre ein halber Kunstpixel kein ganzer Bildpunkt mehr, dann genügt das grobe Raster.
        val art = tile / Renderer.TP
        val px = if (art.toInt() % 2 == 0) art / 2 else art
        val lw = (width / px).toInt() + 3; val lh = (height / px).toInt() + 3
        if (low == null || low!!.width != lw || low!!.height != lh) {
            low = android.graphics.Bitmap.createBitmap(lw, lh, android.graphics.Bitmap.Config.ARGB_8888)
            lowCanvas = Canvas(low!!)
        }
        val lcx = kotlin.math.floor(camX / px); val lcy = kotlin.math.floor(camY / px)
        renderer.shake *= kotlin.math.exp(-dt * 9f)
        val sh = if (Settings.shake) renderer.shake * tile else 0f
        val shx = if (sh > 0.5f) ((Math.random() - 0.5) * 2 * sh).toFloat() else 0f
        val shy = if (sh > 0.5f) ((Math.random() - 0.5) * 2 * sh).toFloat() else 0f
        val ox = -(camX - lcx * px) + shx; val oy = -(camY - lcy * px) + shy
        renderer.deferText = true
        renderer.draw(lowCanvas!!, g, tile / px, lcx, lcy, lw, lh, time, if (frozen) 0f else dt,
            heldX, heldY, cursor, showDanger)
        canvas.drawColor(Pal.BG0)
        lowDst.set(ox, oy, ox + lw * px, oy + lh * px)
        canvas.drawBitmap(low!!, null, lowDst, blitPaint)
        renderer.drawTexts(canvas, g, tile, camX, camY, shx, shy)
        renderer.drawGrudges(canvas, g, tile, camX, camY, shx, shy)
        renderer.drawSpeech(canvas, g, tile, camX, camY, shx, shy)

        drawNpcMarkers(canvas, g)

        // Hinweisfelder des Beraters
        val tiles = host.highlightTiles()
        if (tiles.isNotEmpty()) {
            @Suppress("NAME_SHADOWING") val px = art
            // Pixel-Eckklammern, die im Takt nach innen springen, dazu gerasterte Füllung
            val inset = if ((time * 4f).toInt() % 2 == 0) 0 else 1
            val gold = Color.rgb(255, 220, 120)
            for (i in tiles) {
                val l = kotlin.math.floor((i % host.game.W) * tile - camX + shx); val t = kotlin.math.floor((i / host.game.W) * tile - camY + shy)
                hlFill.color = Color.argb(70, 255, 210, 90)
                for (yy in 1 until 15) for (xx in 1 until 15) if ((xx + yy) % 2 == 0)
                    canvas.drawRect(l + xx * px, t + yy * px, l + (xx + 1) * px, t + (yy + 1) * px, hlFill)
                for ((cx, cy) in arrayOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) {
                    val x0 = l + (if (cx == 0) inset else 15 - inset) * px
                    val y0 = t + (if (cy == 0) inset else 15 - inset) * px
                    val dx = if (cx == 0) 1 else -1; val dy = if (cy == 0) 1 else -1
                    for (pass in 0..1) {
                        hl.color = if (pass == 0) Pal.OUTLINE else gold
                        val g0 = if (pass == 0) px else 0f
                        // waagrechter und senkrechter Schenkel, je 4 Kunstpixel
                        val hx0 = kotlin.math.min(x0, x0 + dx * 4 * px); val hx1 = kotlin.math.max(x0 + px, x0 + px + dx * 3 * px)
                        canvas.drawRect(hx0 - g0, y0 - g0, hx1 + g0, y0 + px + g0, hl)
                        val vy0 = kotlin.math.min(y0, y0 + dy * 4 * px); val vy1 = kotlin.math.max(y0 + px, y0 + px + dy * 3 * px)
                        canvas.drawRect(x0 - g0, vy0 - g0, x0 + px + g0, vy1 + g0, hl)
                    }
                }
            }
        }
        drawFinisher(canvas)
        postInvalidateOnAnimation()
    }

    // ---------------------------------------------------------------- Eingabe

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var multi = false
    private var digValue = true
    private var lastPaint = -1
    private var lastError = 0L
    var holding = false
        private set
    private var grabCandidate = false
    var heldX = 0f; private set
    var heldY = 0f; private set
    private var cursor: Renderer.Cursor? = null

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val old = tile
            zoom = (zoom * d.scaleFactor).coerceIn(width / 24f, width / 5f)
            tile = snapTile(zoom)
            if (tile == old) return true
            val k = tile / old
            camX = (camX + d.focusX) * k - d.focusX
            camY = (camY + d.focusY) * k - d.focusY
            clampCam()
            return true
        }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // Tippen überspringt die Sequenz (den ersten Augenblick schützt vor versehentlichem Wegtippen).
        if (finish != null && !Coop.active && !Pvp.active) {
            if (e.actionMasked == MotionEvent.ACTION_DOWN && finishTime > 0.4f) finish = null.also { sinceFinish = 0f }
            return true
        }
        scaleDetector.onTouchEvent(e)
        val g = host.game
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                moved = false; multi = false; lastPaint = -1; holding = false
                val wx = worldX(e.x); val wy = worldY(e.y)
                grabCandidate = mode == Mode.Hand && (g.herald.auto || Coop.guest) && nearUnit(wx, wy)
                when (mode) {
                    Mode.Dig -> if (g.inside(wx.toInt(), wy.toInt())) { digValue = !g.digMark[g.idx(wx.toInt(), wy.toInt())]; applyDrag(e.x, e.y) }
                    is Mode.Room -> applyDrag(e.x, e.y)
                    is Mode.Build, is Mode.Trap, is Mode.Cast, Mode.Demolish, Mode.Niche, Mode.Stairs, Mode.Rally -> updateCursor(wx, wy)
                    else -> {}
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multi = true; lastX = focusX(e); lastY = focusY(e)
                if (holding) { g.drop(-1f, -1f); holding = false }
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = 10f * resources.displayMetrics.density
                if (!moved && abs(e.x - downX) + abs(e.y - downY) > slop) {
                    moved = true
                    if (grabCandidate && !multi && g.pickUp(worldX(downX), worldY(downY))) {
                        holding = true
                        buzz(HapticFeedbackConstants.LONG_PRESS)
                        Sfx.play(Sfx.S.PICK)
                    }
                }
                when {
                    multi || e.pointerCount > 1 -> {
                        val fx = focusX(e); val fy = focusY(e)
                        camX -= fx - lastX; camY -= fy - lastY; lastX = fx; lastY = fy
                        clampCam()
                    }
                    holding -> { heldX = worldX(e.x); heldY = worldY(e.y) }
                    mode == Mode.Dig || mode is Mode.Room -> applyDrag(e.x, e.y)
                    mode is Mode.Build || mode is Mode.Trap || mode is Mode.Cast || mode == Mode.Demolish -> updateCursor(worldX(e.x), worldY(e.y))
                    else -> { camX -= e.x - lastX; camY -= e.y - lastY; lastX = e.x; lastY = e.y; clampCam() }
                }
                if (holding) { heldX = worldX(e.x); heldY = worldY(e.y) }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val keep = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(keep); lastY = e.getY(keep)
            }
            MotionEvent.ACTION_UP -> {
                if (holding) {
                    if (g.drop(worldX(e.x), worldY(e.y))) { Coop.send(Coop.hand(worldX(downX), worldY(downY), worldX(e.x), worldY(e.y))); buzz(HapticFeedbackConstants.VIRTUAL_KEY); Sfx.play(Sfx.S.DROP) }
                    else error(tr("Nur auf freiem Boden absetzen.", "Only drop on open floor."))
                    holding = false
                } else if (!multi && (!moved || cursor != null)) tap(e.x, e.y)
                cursor = null
            }
            MotionEvent.ACTION_CANCEL -> { if (holding) g.drop(-1f, -1f); holding = false; cursor = null }
        }
        if (holding) { heldX = worldX(e.x); heldY = worldY(e.y) }
        return true
    }

    private fun nearUnit(wx: Float, wy: Float): Boolean {
        val g = host.game
        return g.creatures.any { it.fighting && g.dist(it.x, it.y, wx, wy) < 0.8f } || g.imps.any { g.dist(it.x, it.y, wx, wy) < 0.7f }
    }

    private fun updateCursor(wx: Float, wy: Float) {
        val g = host.game
        val tx = wx.toInt(); val ty = wy.toInt()
        if (!g.inside(tx, ty)) { cursor = null; return }
        val i = g.idx(tx, ty)
        val free = g.walkable(i) && g.room[i] < 0 && g.building[i] < 0 && g.trap[i] < 0 && g.tiles[i] == de.taymaerz.abyssal.core.Tile.FLOOR
        cursor = when (val m = mode) {
            is Mode.Cast -> Renderer.Cursor(tx, ty, g.essence >= m.spell.essence, m.spell.radius)
            Mode.Demolish -> Renderer.Cursor(tx, ty, g.building[i] >= 0 || g.trap[i] >= 0 || g.room[i] >= 0 || g.road[i] || g.wallPart(i) != null)
            Mode.Rally -> Renderer.Cursor(tx, ty, g.own(tx, ty) && g.walkable(i))
            Mode.Stairs -> Renderer.Cursor(tx, ty, g.stairsBlocked(tx, ty) == null)
            Mode.Niche -> Renderer.Cursor(tx, ty, g.tiles[i] == de.taymaerz.abyssal.core.Tile.ROCK && g.own(tx, ty))
            is Mode.Trap -> Renderer.Cursor(tx, ty, if (m.type.water) g.tiles[i] == de.taymaerz.abyssal.core.Tile.WASSER && g.trap[i] < 0 else free)
            is Mode.Build -> if (m.type == BuildingType.BRUECKE) Renderer.Cursor(tx, ty, g.tiles[i] == de.taymaerz.abyssal.core.Tile.WASSER)
                else if (m.type == BuildingType.STRASSE) Renderer.Cursor(tx, ty, !g.road[i] && (g.tiles[i] == de.taymaerz.abyssal.core.Tile.FLOOR || g.tiles[i] == de.taymaerz.abyssal.core.Tile.BRUECKE))
                else Renderer.Cursor(tx, ty, free)
            else -> Renderer.Cursor(tx, ty, free)
        }
    }

    private fun focusX(e: MotionEvent): Float { var s = 0f; for (i in 0 until e.pointerCount) s += e.getX(i); return s / e.pointerCount }
    private fun focusY(e: MotionEvent): Float { var s = 0f; for (i in 0 until e.pointerCount) s += e.getY(i); return s / e.pointerCount }

    private fun applyDrag(sx: Float, sy: Float) {
        if (multi) return
        val g = host.game
        val tx = worldX(sx).toInt(); val ty = worldY(sy).toInt()
        if (!g.inside(tx, ty)) return
        val i = g.idx(tx, ty)
        if (i == lastPaint) return
        lastPaint = i
        when (val m = mode) {
            Mode.Dig -> { if (!g.noMansLand(tx, ty)) g.locked(tx, ty)?.let { error(it); return }; g.markPath(tx, ty, digValue); Coop.send(Coop.dig(tx, ty, digValue)); buzz(HapticFeedbackConstants.CLOCK_TICK); Sfx.play(Sfx.S.MARK, 35) }
            is Mode.Room -> {
                val err = g.paintRoom(tx, ty, m.type)
                if (err != null) error(err) else { Coop.send(Coop.room(tx, ty, m.type)); buzz(HapticFeedbackConstants.CLOCK_TICK); Sfx.play(Sfx.S.MARK, 35) }
            }
            else -> {}
        }
    }

    private fun error(msg: String) {
        val now = System.currentTimeMillis()
        if (now - lastError > 1500) { lastError = now; host.toast(msg); Sfx.play(Sfx.S.DENY) }
    }

    // ---------------------------------------------------------------- Wegweiser zu den Neutren

    private val markerRects = ArrayList<Pair<RectF, de.taymaerz.abyssal.core.Npc>>()
    private val mk = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mkPath = android.graphics.Path()

    private fun npcLine(n: de.taymaerz.abyssal.core.Npc): String {
        val hp = tr("Herzstein ${n.heartHp.toInt()}", "Heartstone ${n.heartHp.toInt()}")
        return when (n.state) {
            de.taymaerz.abyssal.core.Npc.State.HOSTILE -> tr("${n.name}: feindlich, $hp. Angreifen im Zellen-Menü.", "${n.name}: hostile, $hp. Attack in the cells menu.")
            de.taymaerz.abyssal.core.Npc.State.PUPPET -> tr("${n.name}: dein Marionettenstaat unter ${n.ruler}, Treue ${n.loyalty} %.", "${n.name}: your puppet state under ${n.ruler}, loyalty ${n.loyalty} %.")
            de.taymaerz.abyssal.core.Npc.State.TRUCE -> tr("${n.name}: Waffenruhe. Diplomatie im Zellen-Menü.", "${n.name}: truce. Diplomacy in the cells menu.")
            de.taymaerz.abyssal.core.Npc.State.ALLY -> tr("${n.name}: dein Verbündeter.", "${n.name}: your ally.")
            else -> tr("${n.name}. Mehr im Zellen-Menü.", "${n.name}. More in the cells menu.")
        }
    }

    /** Neutren außerhalb des Bilds bekommen am Rand einen Pfeil mit Entfernung, sichtbare ihren Namen über dem Herzstein. */
    private fun drawNpcMarkers(c: Canvas, g: Game) {
        markerRects.clear()
        if (g.npcs.isEmpty() && g.neighbour == null || floor > 0) return
        val d = resources.displayMetrics.density
        val top = host.viewportTop() + 26 * d; val bottom = host.viewportBottom() - 26 * d
        val left = 26 * d; val right = width - 26 * d
        val cx = width / 2f; val cy = (top + bottom) / 2f
        for (n in g.npcs + listOfNotNull(g.neighbour?.takeIf { it.hostile })) {
            if (n.yours) continue
            val sx = (n.heartX + 0.5f) * tile - camX; val sy = (n.heartY + 0.5f) * tile - camY
            val color = if (n.state == de.taymaerz.abyssal.core.Npc.State.ALLY) Pal.GOOD else Renderer.ownerColor(if (n.state == de.taymaerz.abyssal.core.Npc.State.PUPPET) g.pvp!!.seat else Game.OWNER_NEUTRUM)
            if (sx in 0f..width.toFloat() && sy in top - 26 * d..bottom + 26 * d) {
                mk.textAlign = Paint.Align.CENTER; mk.textSize = 12f * d; mk.typeface = Pal.SANS_BOLD
                val label = n.name
                val half = mk.measureText(label) / 2 + 6 * d
                val lx = sx.coerceIn(half + 2 * d, (width - half - 2 * d).coerceAtLeast(half + 2 * d)); val ly = sy - tile * 1.6f
                mk.style = Paint.Style.FILL; mk.color = Color.argb(190, 16, 10, 20)
                c.drawRoundRect(lx - half, ly - 13 * d, lx + half, ly + 5 * d, 6 * d, 6 * d, mk)
                mk.color = color; c.drawText(label, lx, ly, mk)
                continue
            }
            val dx = sx - cx; val dy = sy - cy
            val k = kotlin.math.min(if (dx == 0f) Float.MAX_VALUE else (right - cx) / abs(dx), if (dy == 0f) Float.MAX_VALUE else (bottom - cy) / abs(dy))
            var mx = (cx + dx * k).coerceIn(left, right); var my = (cy + dy * k).coerceIn(top, bottom)
            // Liegen zwei Pfeile aufeinander, rückt der spätere zur Bildmitte hin weiter.
            for (pass in 0 until 6) {
                if (markerRects.none { abs(it.first.centerX() - mx) < 46 * d && abs(it.first.centerY() - my) < 46 * d }) break
                if (mx <= left + 1 || mx >= right - 1) my += if (my > cy) -48 * d else 48 * d else mx += if (mx > cx) -48 * d else 48 * d
            }
            val r = 19 * d
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f); val ux = dx / len; val uy = dy / len
            mk.style = Paint.Style.FILL; mk.color = color
            mkPath.reset()
            mkPath.moveTo(mx + ux * r * 1.35f, my + uy * r * 1.35f)
            mkPath.lineTo(mx - uy * r * 0.6f + ux * r * 0.75f, my + ux * r * 0.6f + uy * r * 0.75f)
            mkPath.lineTo(mx + uy * r * 0.6f + ux * r * 0.75f, my - ux * r * 0.6f + uy * r * 0.75f)
            mkPath.close(); c.drawPath(mkPath, mk)
            mk.color = Color.argb(225, 16, 10, 20); c.drawCircle(mx, my, r, mk)
            mk.style = Paint.Style.STROKE; mk.strokeWidth = 2 * d; mk.color = color; c.drawCircle(mx, my, r, mk)
            Icons.draw(c, if (n.hostile) Icon.SKULL else Icon.HEART, mx, my - 4 * d, 15 * d)
            mk.style = Paint.Style.FILL; mk.textAlign = Paint.Align.CENTER; mk.textSize = 10f * d; mk.typeface = Pal.SANS_BOLD; mk.color = Color.WHITE
            c.drawText((len / tile).toInt().toString(), mx, my + 13 * d, mk)
            markerRects += RectF(mx - 24 * d, my - 24 * d, mx + 24 * d, my + 24 * d) to n
        }
    }

    private fun tap(sx: Float, sy: Float) {
        val g = host.game
        markerRects.firstOrNull { it.first.contains(sx, sy) }?.second?.let { n ->
            focus(n.heartX + 0.5f, n.heartY + 0.5f)
            host.toast(npcLine(n)); buzz(HapticFeedbackConstants.VIRTUAL_KEY); Sfx.play(Sfx.S.SELECT)
            return
        }
        val wx = worldX(sx); val wy = worldY(sy)
        val tx = wx.toInt(); val ty = wy.toInt()
        val err: String? = when (val m = mode) {
            // Mauern und Gräben zieht man als Linie: erst Anfang, dann Ende antippen.
            is Mode.Build -> if (m.type.engine == de.taymaerz.abyssal.core.Engine.WALL || m.type.trampled) {
                if (!g.inside(tx, ty)) return
                val anchor = lineAnchor
                if (anchor < 0) { lineAnchor = g.idx(tx, ty); host.toast(tr("Anfang gesetzt – jetzt das Ende der Linie antippen.", "Start set – now tap the end of the line.")); buzz(HapticFeedbackConstants.CLOCK_TICK); return }
                lineAnchor = -1
                val (n, e) = g.placeWallLine(anchor % g.W, anchor / g.W, tx, ty, m.type)
                if (n > 0) {
                    if (Coop.guest) for ((x, y) in de.taymaerz.abyssal.core.wallLine(anchor % g.W, anchor / g.W, tx, ty)) if (g.inside(x, y) && g.building[g.idx(x, y)] == m.type.ordinal) Coop.send(Coop.build(x, y, m.type))
                    host.toast(tr("${m.type.label}: $n Felder gesetzt.", "${m.type.label}: $n tiles placed."))
                    buzz(HapticFeedbackConstants.VIRTUAL_KEY); Sfx.play(Sfx.S.BUILD)
                    return
                }
                e
            } else g.placeBuilding(tx, ty, m.type)
            is Mode.Trap -> g.placeTrap(tx, ty, m.type)
            Mode.Niche -> if (!g.inside(tx, ty)) return else g.markNiche(tx, ty, !g.nicheMark[g.idx(tx, ty)])
            Mode.Rally -> g.setRally(tx, ty)
            Mode.Stairs -> g.digStairs(tx, ty)
            is Mode.Cast -> g.castSpell(wx, wy, m.spell)
            Mode.Demolish -> g.locked(tx, ty) ?: (if (g.inside(tx, ty) && g.tiles[g.idx(tx, ty)] == de.taymaerz.abyssal.core.Tile.TREPPE) tr("Die Treppe ist unzerstörbar.", "The stairs are indestructible.") else run { g.demolish(tx, ty); null })
            Mode.Hand -> { handTap(wx, wy, tx, ty); return }
            else -> null
        }
        if (err != null) error(err) else {
            if (Coop.guest) when (val m = mode) {
                is Mode.Build -> Coop.send(Coop.build(tx, ty, m.type))
                is Mode.Trap -> Coop.send(Coop.trap(tx, ty, m.type))
                Mode.Niche -> Coop.send(Coop.niche(tx, ty, g.nicheMark[g.idx(tx, ty)]))
                is Mode.Cast -> Coop.send(Coop.cast(wx, wy, m.spell))
                Mode.Rally -> Coop.send(Coop.rally(tx, ty))
                Mode.Stairs -> Coop.send(Coop.stairs(tx, ty))
                Mode.Demolish -> Coop.send(Coop.demolish(tx, ty))
                else -> {}
            }
            buzz(HapticFeedbackConstants.VIRTUAL_KEY)
            if (mode !is Mode.Cast) Sfx.play(Sfx.S.BUILD)
        }
    }

    private fun handTap(wx: Float, wy: Float, tx: Int, ty: Int) {
        val g = host.game
        // Scharfe Großfalle, Feind im Haus: Ein Tipp löst sie aus, egal wer gerade daneben steht.
        if (g.heroes.isNotEmpty() && g.inside(tx, ty)) g.idx(tx, ty).let { i ->
            if (g.own(tx, ty) && g.trap[i] >= 0 && g.trapUses[i] > 0 && TrapType.entries[g.trap[i]].grand != null) {
                val e = g.springGrand(i)
                if (e != null) error(e) else { Coop.send(Coop.grand(tx, ty)); buzz(HapticFeedbackConstants.LONG_PRESS); Sfx.play(Sfx.S.BUILD) }
                return
            }
        }
        if (!Coop.guest) g.tapMishap(wx, wy)?.let { host.toast(it); buzz(HapticFeedbackConstants.LONG_PRESS); Sfx.play(Sfx.S.SLAP); return }
        g.wonders.minByOrNull { g.dist(it.cx, it.cy, wx, wy) }?.let { w -> if (g.dist(w.cx, w.cy - 0.3f, wx, wy) < 0.9f && !nearUnit(wx, wy)) { host.openWonder(w); return } }
        g.puzzle?.let { p -> if (g.dist(p.x + 0.5f, p.y + 0.2f, wx, wy) < 0.8f) { host.openPuzzle(); return } }
        if (g.trinketTraderHere && g.trinketTraderSpot().let { (x, y) -> g.dist(x, y, wx, wy) < 0.75f }) { host.openTrinkets(); return }
        // Du steuerst den Helden: Jeder Tipp auf die Karte ist ein Befehl an ihn.
        if (!Coop.guest && !g.herald.auto && g.champion != null) {
            val e = g.commandHero(wx, wy)
            if (e != null) error(e) else { buzz(HapticFeedbackConstants.CLOCK_TICK); Sfx.play(Sfx.S.MARK, 35) }
            return
        }
        if (nearUnit(wx, wy)) {
            val err = g.prod(wx, wy)
            if (err != null) error(err) else { Coop.send(Coop.prod(wx, wy)); buzz(HapticFeedbackConstants.VIRTUAL_KEY) }
            return
        }
        val hero = g.heroes.minByOrNull { g.dist(it.x, it.y, wx, wy) }
        if (hero != null && g.dist(hero.x, hero.y, wx, wy) < 0.7f) {
            hero.grudge?.let { host.toast(tr("${it.name} · Leben ${hero.hp.toInt()}/${hero.maxHp.toInt()} · gepanzert gegen ${it.hardened.label} · Schwäche: ${it.fears.label}", "${it.name} · Health ${hero.hp.toInt()}/${hero.maxHp.toInt()} · armoured against ${it.hardened.label} · weakness: ${it.fears.label}")); return }
            host.toast(tr("${hero.title} · Leben ${hero.hp.toInt()}/${hero.maxHp.toInt()} · Rüstung ${hero.type.stats.armor.label}", "${hero.title} · Health ${hero.hp.toInt()}/${hero.maxHp.toInt()} · Armour ${hero.type.stats.armor.label}"))
            return
        }
        val wild = g.wilds.filter { it.alive }.minByOrNull { g.dist(it.x, it.y, wx, wy) }
        if (wild != null && g.dist(wild.x, wild.y, wx, wy) < 0.6f) {
            val k = wild.kind
            host.toast("${k.label} (${k.biome.label}, ${if (wild.tame) tr("gezähmt", "tamed") else k.nature.label}): ${k.info} " + tr("Mehr im Kreaturen-Menü.", "More in the creatures menu."))
            return
        }
        if (!g.inside(tx, ty)) return
        val i = g.idx(tx, ty)
        if (!g.own(tx, ty)) {
            g.npcAt(tx, ty)?.let { n -> host.toast(npcLine(n)); return }
            val l = g.pvp
            val k = l?.rivalAt(tx, ty) ?: -1
            if (g.noMansLand(tx, ty)) {
                g.beasts.firstOrNull { it.alive && kotlin.math.abs(it.x - tx) <= 1 && kotlin.math.abs(it.y - ty) <= 1 }?.let { b ->
                    host.toast(tr("${b.kind.label}: ${b.kind.info} Leben ${b.hp.toInt()}/${b.kind.hp.toInt()}. Angreifen im Zellen-Menü.", "${b.kind.label}: ${b.kind.info} Health ${b.hp.toInt()}/${b.kind.hp.toInt()}. Attack in the cells menu."))
                    return
                }
                g.sites.firstOrNull { it.found && it.x == tx && it.y == ty }?.let { st -> host.toast("${st.kind.label}: ${st.kind.story}"); return }
            }
            if (k >= 0 && g.solo) { g.neighbour?.let { host.toast(npcLine(it)) }; return }
            host.toast(if (k >= 0) tr("Gebiet von ${Pvp.nameOf(k)}. Hier hast du nichts zu sagen.", "${Pvp.nameOf(k)}'s territory. You have no say here.")
                else g.locked(tx, ty) ?: return)
            return
        }
        g.clutches.firstOrNull { it.tile == i }?.let { k ->
            host.toast(tr("${k.kind.label}: ${k.body.label}, noch ${k.left.toInt()} s. Helden können es zertreten!", "${k.kind.label}: ${k.body.label}, ${k.left.toInt()} s left. Heroes can trample it!")); return
        }
        when {
            g.room[i] >= 0 -> {
                val type = RoomType.entries[g.room[i]]
                val n = g.roomTiles(type)
                if (n >= de.taymaerz.abyssal.core.MIN_ROOM_TILES && host.openRoom(type)) return
                host.toast(tr("${type.label}: $n Felder", "${type.label}: $n tiles") + if (n < de.taymaerz.abyssal.core.MIN_ROOM_TILES) tr(" – zu klein, braucht 9", " – too small, needs 9") else " – ${type.info}")
            }
            g.building[i] >= 0 -> BuildingType.entries[g.building[i]].let { if ((it.engine != null || it.trampled) && host.openEngine(i)) return; if (!host.openBuilding(it)) host.toast("${it.label}: ${it.info}") }
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.NISCHE -> host.openEngine(i)
            g.trap[i] >= 0 && TrapType.entries[g.trap[i]].grand != null -> g.springGrand(i)?.let { host.toast(it) }
            g.trap[i] >= 0 -> host.toast(TrapType.entries[g.trap[i]].let { tr("${it.label}: ${it.info} · Ladungen ${g.trapUses[i]}", "${it.label}: ${it.info} · Charges ${g.trapUses[i]}") })
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.HEART -> host.toast(tr("Der Herzstein: ${g.heartHp.toInt()} Leben. Fällt er, ist alles verloren. Basis: ${g.baseLives} Aufbauten übrig, Integrität ${g.baseIntegrity.toInt()} %.", "The Heartstone: ${g.heartHp.toInt()} health. If it falls, all is lost. Base: ${g.baseLives} rebuilds left, integrity ${g.baseIntegrity.toInt()} %."))
            g.shafts[i] != null -> g.shafts[i]!!.let { t -> focus(t % g.W + 0.5f, t / g.W + 0.5f); host.toast(tr("Etage ${floor + 1}: ${de.taymaerz.abyssal.core.Floors.name(floor)}", "Floor ${floor + 1}: ${de.taymaerz.abyssal.core.Floors.name(floor)}")) }
            i in g.holes -> host.toast(tr("Ein Loch in der Tiefe. Sind seine Gänge mit deinen verbunden, steigt bei jeder Welle ein Trupp heraus. Es ist unzerstörbar.", "A hole in the deep. If its tunnels are connected to yours, a squad climbs out with every wave. It is indestructible."))
            g.chests.any { it.x == tx && it.y == ty } -> host.toast(tr("Eine alte Truhe. Schick jemanden hin, dann öffnet sie sich.", "An old chest. Send someone there and it opens."))
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.TREPPE -> host.toast(tr("Die Treppe. Hier steigen die Wellen herauf. Sie ist unzerstörbar.", "The stairs. The waves climb up here. They are indestructible."))
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.GATE -> host.toast(tr("Das Oberwelttor. Hier kommt die Lichtwacht herein.", "The surface gate. This is where the Lightwatch comes in."))
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.BRUECKE -> host.toast(tr("Eine Brücke über den See." + (if (g.road[i]) " Mit Straße: +20 % Tempo, +5 % Verteidigung." else ""), "A bridge across the lake." + (if (g.road[i]) " With a road: +20 % speed, +5 % defence." else "")))
            g.road[i] -> host.toast(tr("Straße: eigene Einheiten +20 % Tempo, +5 % Verteidigung.", "Road: own units +20 % speed, +5 % defence."))
            g.tiles[i] == de.taymaerz.abyssal.core.Tile.WASSER -> host.toast(tr("Tiefes Wasser eines Höhlensees: nicht begehbar und nicht zu graben.", "Deep water of a cave lake: cannot be walked or dug."))
            g.biomeAt(i) != de.taymaerz.abyssal.core.Biome.FELS -> g.biomeAt(i).let { host.toast("${it.label}: ${it.info}") }
        }
    }
}
