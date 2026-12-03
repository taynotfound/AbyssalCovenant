package com.taynotfound.abyssal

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
import com.taynotfound.abyssal.core.BuildingType
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Spell
import com.taynotfound.abyssal.core.TrapType
import kotlin.math.abs
import kotlin.math.sin

sealed class Mode(val label: String) {
    data object Hand : Mode("Hand des Bundes")
    data object Dig : Mode("Graben – über Fels wischen")
    data class Room(val type: RoomType?) : Mode(if (type == null) "Raum entfernen – über Boden wischen" else "${type.label} – über Boden wischen")
    data class Build(val type: BuildingType) : Mode("${type.label} – Gangfeld antippen")
    data class Trap(val type: TrapType) : Mode("${type.label} – Gangfeld antippen")
    data class Cast(val spell: Spell) : Mode("${spell.label} – Ziel antippen")
    data object Demolish : Mode("Abreißen – Feld antippen")
}

/** Spielfeld: Kamera, Gesten und Hand. Die Simulation läuft hier im Takt der Bildschirmaktualisierung. */
@SuppressLint("ViewConstructor")
class GameView(context: Context, private val host: Host) : View(context) {

    interface Host {
        val game: Game
        fun onFrame(dt: Float)
        fun toast(msg: String)
        fun viewportTop(): Float
        fun viewportBottom(): Float
        fun highlightTiles(): List<Int>
    }

    var mode: Mode = Mode.Hand
    var speed = 1f
    var paused = false
    var showDanger = false

    val renderer = Renderer()
    private var tile = 40f
    private var camX = 0f
    private var camY = 0f
    private var lastFrame = 0L
    private var fitted = false
    private val start = System.nanoTime()
    private val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val hlFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    // ---------------------------------------------------------------- Kamera

    fun focus(wx: Float, wy: Float) {
        val top = host.viewportTop(); val bottom = host.viewportBottom()
        camX = wx * tile - width / 2f
        camY = wy * tile - (top + bottom) / 2f
        clampCam()
    }

    private fun fit() {
        if (fitted || width == 0) return
        fitted = true
        tile = width / 12.5f
        focus(Game.HEART_X + 0.5f - 1f, Game.HEART_Y - 3.5f)
    }

    private fun clampCam() {
        val top = host.viewportTop(); val bottom = host.viewportBottom()
        val minX = -tile * 1.5f; val maxX = Game.W * tile - width + tile * 1.5f
        val minY = -top - tile; val maxY = Game.H * tile - bottom + tile
        camX = if (maxX < minX) (minX + maxX) / 2 else camX.coerceIn(minX, maxX)
        camY = if (maxY < minY) (minY + maxY) / 2 else camY.coerceIn(minY, maxY)
    }

    private fun worldX(sx: Float) = (sx + camX) / tile
    private fun worldY(sy: Float) = (sy + camY) / tile

    // ---------------------------------------------------------------- Zeichnen

    override fun onDraw(canvas: Canvas) {
        fit()
        val g = host.game
        val nowNs = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else ((nowNs - lastFrame) / 1e9f).coerceAtMost(0.1f)
        lastFrame = nowNs
        val simDt = if (paused) 0f else dt * speed
        g.update(simDt, System.currentTimeMillis())
        host.onFrame(dt)
        val time = (nowNs - start) / 1e9f
        renderer.draw(canvas, g, tile, camX, camY, width, height, time, if (paused) 0f else dt, heldX, heldY, cursor, showDanger)

        // Hinweisfelder des Beraters
        val tiles = host.highlightTiles()
        if (tiles.isNotEmpty()) {
            canvas.save(); canvas.translate(-camX, -camY); canvas.scale(tile, tile)
            val p = 0.5f + 0.5f * sin(time * 4f)
            hlFill.color = Color.argb((40 + 50 * p).toInt(), 255, 210, 90)
            hl.color = Color.argb((150 + 100 * p).toInt(), 255, 220, 120); hl.strokeWidth = 0.06f
            for (i in tiles) {
                val x = (i % Game.W).toFloat(); val y = (i / Game.W).toFloat()
                rect.set(x + 0.06f, y + 0.06f, x + 0.94f, y + 0.94f)
                canvas.drawRoundRect(rect, 0.12f, 0.12f, hlFill)
                canvas.drawRoundRect(rect, 0.12f, 0.12f, hl)
            }
            canvas.restore()
        }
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
    private var holding = false
    private var grabCandidate = false
    var heldX = 0f; private set
    var heldY = 0f; private set
    private var cursor: Renderer.Cursor? = null

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val old = tile
            tile = (tile * d.scaleFactor).coerceIn(width / 24f, width / 5f)
            val k = tile / old
            camX = (camX + d.focusX) * k - d.focusX
            camY = (camY + d.focusY) * k - d.focusY
            clampCam()
            return true
        }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        val g = host.game
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                moved = false; multi = false; lastPaint = -1; holding = false
                val wx = worldX(e.x); val wy = worldY(e.y)
                grabCandidate = mode == Mode.Hand && nearUnit(wx, wy)
                when (mode) {
                    Mode.Dig -> if (g.inside(wx.toInt(), wy.toInt())) { digValue = !g.digMark[g.idx(wx.toInt(), wy.toInt())]; applyDrag(e.x, e.y) }
                    is Mode.Room -> applyDrag(e.x, e.y)
                    is Mode.Build, is Mode.Trap, is Mode.Cast, Mode.Demolish -> updateCursor(wx, wy)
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
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
                    if (g.drop(worldX(e.x), worldY(e.y))) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    else error("Nur auf freiem Boden absetzen.")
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
        val free = g.walkable(i) && g.room[i] < 0 && g.building[i] < 0 && g.trap[i] < 0 && g.tiles[i] == com.taynotfound.abyssal.core.Tile.FLOOR
        cursor = when (val m = mode) {
            is Mode.Cast -> Renderer.Cursor(tx, ty, g.essence >= m.spell.essence, m.spell.radius)
            Mode.Demolish -> Renderer.Cursor(tx, ty, g.building[i] >= 0 || g.trap[i] >= 0 || g.room[i] >= 0)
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
            Mode.Dig -> { g.setDigMark(tx, ty, digValue); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            is Mode.Room -> {
                val err = g.paintRoom(tx, ty, m.type)
                if (err != null) error(err) else performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            else -> {}
        }
    }

    private fun error(msg: String) {
        val now = System.currentTimeMillis()
        if (now - lastError > 1500) { lastError = now; host.toast(msg) }
    }

    private fun tap(sx: Float, sy: Float) {
        val g = host.game
        val wx = worldX(sx); val wy = worldY(sy)
        val tx = wx.toInt(); val ty = wy.toInt()
        val err: String? = when (val m = mode) {
            is Mode.Build -> g.placeBuilding(tx, ty, m.type)
            is Mode.Trap -> g.placeTrap(tx, ty, m.type)
            is Mode.Cast -> g.castSpell(wx, wy, m.spell)
            Mode.Demolish -> { g.demolish(tx, ty); null }
            Mode.Hand -> { handTap(wx, wy, tx, ty); return }
            else -> null
        }
        if (err != null) error(err) else performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun handTap(wx: Float, wy: Float, tx: Int, ty: Int) {
        val g = host.game
        if (nearUnit(wx, wy)) {
            val err = g.prod(wx, wy)
            if (err != null) error(err) else performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            return
        }
        val hero = g.heroes.minByOrNull { g.dist(it.x, it.y, wx, wy) }
        if (hero != null && g.dist(hero.x, hero.y, wx, wy) < 0.7f) {
            host.toast("${hero.type.label} · Leben ${hero.hp.toInt()}/${hero.type.stats.hp.toInt()} · Rüstung ${hero.type.stats.armor.label}")
            return
        }
        if (!g.inside(tx, ty)) return
        val i = g.idx(tx, ty)
        when {
            g.room[i] >= 0 -> {
                val type = RoomType.entries[g.room[i]]
                val n = g.roomTiles(type)
                host.toast("${type.label}: $n Felder" + if (n < com.taynotfound.abyssal.core.MIN_ROOM_TILES) " – zu klein, braucht 9" else " – ${type.info}")
            }
            g.building[i] >= 0 -> host.toast(BuildingType.entries[g.building[i]].let { "${it.label}: ${it.info}" })
            g.trap[i] >= 0 -> host.toast(TrapType.entries[g.trap[i]].let { "${it.label}: ${it.info} · Ladungen ${g.trapUses[i]}" })
            g.tiles[i] == com.taynotfound.abyssal.core.Tile.HEART -> host.toast("Der Herzstein: ${g.heartHp.toInt()} Leben. Fällt er, ist alles verloren.")
            g.tiles[i] == com.taynotfound.abyssal.core.Tile.GATE -> host.toast("Das Oberwelttor. Hier kommt die Lichtwacht herein.")
        }
    }
}
