package com.taynotfound.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.taynotfound.abyssal.core.Aspect
import com.taynotfound.abyssal.core.BuildingType
import com.taynotfound.abyssal.core.CreatureState
import com.taynotfound.abyssal.core.EffectKind
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.HeroType
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Slot
import com.taynotfound.abyssal.core.Spell
import com.taynotfound.abyssal.core.Tile
import com.taynotfound.abyssal.core.TrapType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

sealed class Mode(val label: String) {
    data object Look : Mode("Ansicht")
    data object Dig : Mode("Graben: Felder ziehen")
    data class Room(val type: RoomType?) : Mode(if (type == null) "Raum entfernen" else "Raum: ${type.label} – Felder bemalen")
    data class Build(val type: BuildingType) : Mode("Bauen: ${type.label} – Gangfeld antippen")
    data class Trap(val type: TrapType) : Mode("Falle: ${type.label} – Gangfeld antippen")
    data class Cast(val spell: Spell) : Mode("Zauber: ${spell.label} – Ziel antippen")
    data object Demolish : Mode("Abreißen – Feld antippen")
}

/** Darstellung: liest den Zustand der Simulation und schickt Befehle. */
@SuppressLint("ViewConstructor")
class GameView(context: Context, private val host: Host) : View(context) {

    interface Host {
        val game: Game
        fun onFrame()
        fun toast(msg: String)
    }

    var mode: Mode = Mode.Look
    var speed = 1f
    var paused = false

    private var tile = 40f
    private var camX = 0f
    private var camY = 0f
    private var lastFrame = 0L
    private var fitted = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val path = Path()

    private val outline = Color.parseColor("#120818")

    // ---------------------------------------------------------------- Zeichnen

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (!fitted && w > 0) {
            fitted = true
            tile = w / 15f
            camX = (Game.W * tile - w) / 2f
            camY = Game.H * tile - h + tile * 0.5f
            clampCam()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val g = host.game
        val nowNs = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else ((nowNs - lastFrame) / 1e9f).coerceAtMost(0.25f)
        lastFrame = nowNs
        if (!paused) g.update(dt * speed, System.currentTimeMillis())
        host.onFrame()

        canvas.drawColor(Color.parseColor("#0D0612"))
        canvas.save()
        canvas.translate(-camX, -camY)
        canvas.scale(tile, tile)
        stroke.strokeWidth = 0.07f

        drawTiles(canvas, g)
        drawHeart(canvas, g)
        drawImps(canvas, g)
        drawCreatures(canvas, g)
        drawHeroes(canvas, g)
        drawEffects(canvas, g)

        canvas.restore()

        // Abenddämmerung
        val p = g.dayTime / com.taynotfound.abyssal.core.Balance.DAY_SECONDS
        val dusk = if (g.waveActive) 0.25f else if (p > 0.85f) 0.35f else if (p > 0.6f) 0.15f else 0f
        if (dusk > 0f) canvas.drawColor(Color.argb((dusk * 255).toInt(), 20, 0, 40))

        // Modus-Hinweis
        if (mode != Mode.Look) {
            text.textSize = 13f * resources.displayMetrics.density
            text.color = Color.parseColor("#FFD040")
            text.setShadowLayer(4f, 0f, 0f, Color.BLACK)
            canvas.drawText(mode.label, width / 2f, text.textSize * 1.6f, text)
            text.clearShadowLayer()
        }
        if (paused) {
            text.textSize = 22f * resources.displayMetrics.density
            text.color = Color.WHITE
            canvas.drawText("⏸ Pause", width / 2f, height / 2f, text)
        }
        postInvalidateOnAnimation()
    }

    private fun hash(i: Int): Int { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return x xor (x ushr 16) }

    private fun drawTiles(c: Canvas, g: Game) {
        // sichtbarer Bereich
        val x0 = max(0, (camX / tile).toInt()); val y0 = max(0, (camY / tile).toInt())
        val x1 = min(Game.W - 1, ((camX + width) / tile).toInt()); val y1 = min(Game.H - 1, ((camY + height) / tile).toInt())
        for (y in y0..y1) for (x in x0..x1) {
            val i = g.idx(x, y)
            val l = x.toFloat(); val t = y.toFloat()
            rect.set(l, t, l + 1f, t + 1f)
            when (g.tiles[i]) {
                Tile.HARD -> { fill.color = Color.parseColor("#1A0F22"); c.drawRect(rect, fill) }
                Tile.ROCK -> {
                    fill.color = Color.parseColor("#2E1B40"); c.drawRect(rect, fill)
                    val h = hash(i)
                    fill.color = Color.parseColor("#3D2755")
                    c.drawCircle(l + 0.2f + (h and 7) / 12f, t + 0.25f + ((h shr 3) and 7) / 14f, 0.09f, fill)
                    fill.color = Color.parseColor("#24142F")
                    c.drawCircle(l + 0.3f + ((h shr 6) and 7) / 14f, t + 0.3f + ((h shr 9) and 7) / 12f, 0.07f, fill)
                    if (g.digMark[i]) {
                        fill.color = Color.argb(90, 255, 208, 64); c.drawRect(rect, fill)
                        stroke.color = Color.parseColor("#FFD040"); stroke.strokeWidth = 0.05f
                        rect.inset(0.08f, 0.08f); c.drawRect(rect, stroke)
                        c.drawLine(l + 0.3f, t + 0.7f, l + 0.7f, t + 0.3f, stroke)
                        stroke.strokeWidth = 0.07f
                    }
                }
                Tile.FLOOR, Tile.GATE, Tile.HEART -> {
                    fill.color = Color.parseColor("#4B3763"); c.drawRect(rect, fill)
                    // Fugen
                    stroke.color = Color.parseColor("#3C2A52"); stroke.strokeWidth = 0.03f
                    c.drawRect(rect, stroke); stroke.strokeWidth = 0.07f
                    // Wände zum Fels
                    fill.color = Color.parseColor("#1F1029")
                    if (y > 0 && !open(g, x, y - 1)) c.drawRect(l, t, l + 1f, t + 0.12f, fill)
                    if (y < Game.H - 1 && !open(g, x, y + 1)) c.drawRect(l, t + 0.9f, l + 1f, t + 1f, fill)
                    if (x > 0 && !open(g, x - 1, y)) c.drawRect(l, t, l + 0.1f, t + 1f, fill)
                    if (x < Game.W - 1 && !open(g, x + 1, y)) c.drawRect(l + 0.9f, t, l + 1f, t + 1f, fill)

                    val r = g.room[i]
                    if (r >= 0) {
                        val type = RoomType.entries[r]
                        val works = g.roomWorks(type)
                        fill.color = type.color; fill.alpha = if (works) 85 else 40
                        c.drawRect(l + 0.04f, t + 0.04f, l + 0.96f, t + 0.96f, fill)
                        fill.alpha = 255
                        drawIcon(c, type.icon, l + 0.5f, t + 0.5f, 0.5f, if (works) 220 else 90)
                    }
                    if (g.tiles[i] == Tile.GATE) {
                        fill.color = Color.parseColor("#E8E0B0"); fill.alpha = 120
                        c.drawRect(l + 0.15f, t, l + 0.85f, t + 1f, fill); fill.alpha = 255
                        drawIcon(c, "☀", l + 0.5f, t + 0.55f, 0.6f, 255)
                    }
                    val b = g.building[i]
                    if (b >= 0) {
                        fill.color = Color.parseColor("#2A1838")
                        c.drawCircle(l + 0.5f, t + 0.5f, 0.42f, fill)
                        stroke.color = Color.parseColor("#E8D040"); c.drawCircle(l + 0.5f, t + 0.5f, 0.42f, stroke)
                        drawIcon(c, BuildingType.entries[b].icon, l + 0.5f, t + 0.52f, 0.55f, 255)
                    }
                    val tr = g.trap[i]
                    if (tr >= 0) {
                        val broken = g.trapUses[i] <= 0
                        text.color = if (broken) Color.GRAY else Color.parseColor("#FF9040")
                        text.textSize = 0.6f
                        c.drawText(TrapType.entries[tr].icon, l + 0.5f, t + 0.72f, text)
                        if (!broken) {
                            text.textSize = 0.25f; text.color = Color.WHITE
                            c.drawText(g.trapUses[i].toString(), l + 0.85f, t + 0.3f, text)
                        }
                    }
                }
            }
        }
    }

    private fun open(g: Game, x: Int, y: Int) = g.tiles[g.idx(x, y)].let { it == Tile.FLOOR || it == Tile.GATE || it == Tile.HEART }

    private fun drawIcon(c: Canvas, icon: String, x: Float, y: Float, size: Float, alpha: Int) {
        // Emojis werden in Pixelgröße gerastert, deshalb kurz ohne Skalierung zeichnen
        c.save()
        c.scale(1f / tile, 1f / tile)
        text.textSize = size * tile
        text.color = Color.WHITE
        text.alpha = alpha
        c.drawText(icon, x * tile, y * tile + size * tile * 0.35f, text)
        text.alpha = 255
        c.restore()
    }

    private fun drawHeart(c: Canvas, g: Game) {
        val x = Game.HEART_X + 0.5f; val y = Game.HEART_Y + 0.5f
        val pulse = 0.08f * sin(System.nanoTime() / 3e8f)
        fill.color = Color.argb(70, 255, 122, 32)
        c.drawCircle(x, y, 1.5f + pulse, fill)
        path.reset()
        path.moveTo(x, y - 1.1f); path.lineTo(x + 0.85f, y); path.lineTo(x, y + 1.15f); path.lineTo(x - 0.85f, y); path.close()
        fill.color = Color.parseColor("#FF7A20"); c.drawPath(path, fill)
        stroke.color = outline; stroke.strokeWidth = 0.12f; c.drawPath(path, stroke); stroke.strokeWidth = 0.07f
        path.reset()
        path.moveTo(x, y - 0.5f); path.lineTo(x + 0.4f, y); path.lineTo(x, y + 0.55f); path.lineTo(x - 0.4f, y); path.close()
        fill.color = Color.parseColor("#FFD040"); c.drawPath(path, fill)
        val frac = g.heartHp / com.taynotfound.abyssal.core.Balance.HEART_HP
        if (frac < 1f) bar(c, x, y - 1.45f, 1.8f, frac, Color.parseColor("#FF5030"))
    }

    private fun bar(c: Canvas, cx: Float, y: Float, w: Float, frac: Float, color: Int) {
        fill.color = Color.BLACK
        c.drawRect(cx - w / 2 - 0.03f, y - 0.03f, cx + w / 2 + 0.03f, y + 0.11f, fill)
        fill.color = color
        c.drawRect(cx - w / 2, y, cx - w / 2 + w * frac.coerceIn(0f, 1f), y + 0.08f, fill)
    }

    private fun drawImps(c: Canvas, g: Game) {
        for (imp in g.imps) {
            val bob = if (imp.task >= 0 && imp.path.isEmpty()) 0.05f * sin(System.nanoTime() / 6e7f) else 0f
            fill.color = Color.parseColor("#C08A40")
            c.drawCircle(imp.x, imp.y + bob, 0.2f, fill)
            stroke.color = outline; c.drawCircle(imp.x, imp.y + bob, 0.2f, stroke)
            // Ohren
            fill.color = Color.parseColor("#A07030")
            c.drawCircle(imp.x - 0.18f, imp.y - 0.1f + bob, 0.07f, fill)
            c.drawCircle(imp.x + 0.18f, imp.y - 0.1f + bob, 0.07f, fill)
            if (imp.task >= 0 && imp.path.isEmpty()) {
                stroke.color = Color.parseColor("#D0D0D0")
                c.drawLine(imp.x + 0.15f, imp.y - 0.25f + bob, imp.x + 0.35f, imp.y - 0.05f, stroke)
            }
        }
    }

    private fun drawCreatures(c: Canvas, g: Game) {
        for (cr in g.creatures) {
            if (cr.state == CreatureState.EXPEDITION) continue
            if (cr.state == CreatureState.VERWUNDET) {
                if (cr.injuredUntilMs > 0) continue
                // verwundet: liegt am Herzstein
                fill.color = Color.argb(120, 120, 120, 120)
                c.drawCircle(cr.x, cr.y, 0.25f, fill)
                continue
            }
            val r = 0.32f
            // Rückenteile hinter dem Körper
            cr.aspects.firstOrNull { it.slot == Slot.RUECKEN }?.let { a ->
                fill.color = if (a == Aspect.ASCHENSCHWINGEN) Color.parseColor("#5A3030") else Color.parseColor("#FF5020")
                if (a == Aspect.ASCHENSCHWINGEN) {
                    path.reset(); path.moveTo(cr.x - 0.15f, cr.y); path.lineTo(cr.x - 0.6f, cr.y - 0.35f); path.lineTo(cr.x - 0.4f, cr.y + 0.15f); path.close()
                    path.moveTo(cr.x + 0.15f, cr.y); path.lineTo(cr.x + 0.6f, cr.y - 0.35f); path.lineTo(cr.x + 0.4f, cr.y + 0.15f); path.close()
                    c.drawPath(path, fill); stroke.color = outline; c.drawPath(path, stroke)
                } else {
                    c.drawCircle(cr.x, cr.y, r + 0.08f, fill)
                }
            }
            fill.color = cr.body.color
            c.drawCircle(cr.x, cr.y, r, fill)
            stroke.color = outline; stroke.strokeWidth = 0.09f
            c.drawCircle(cr.x, cr.y, r, stroke); stroke.strokeWidth = 0.07f
            // Augen
            fill.color = if (cr.trait?.good == false) Color.parseColor("#80C0FF") else Color.parseColor("#FFE040")
            c.drawCircle(cr.x - 0.1f, cr.y - 0.06f, 0.05f, fill)
            c.drawCircle(cr.x + 0.1f, cr.y - 0.06f, 0.05f, fill)
            cr.aspects.forEach { a ->
                when (a) {
                    Aspect.HORNSCHAEDEL -> {
                        stroke.color = Color.parseColor("#F0E0C0"); stroke.strokeWidth = 0.08f
                        c.drawLine(cr.x - 0.18f, cr.y - 0.25f, cr.x - 0.3f, cr.y - 0.5f, stroke)
                        c.drawLine(cr.x + 0.18f, cr.y - 0.25f, cr.x + 0.3f, cr.y - 0.5f, stroke)
                        stroke.strokeWidth = 0.07f
                    }
                    Aspect.FLAMMENMAUL -> { fill.color = Color.parseColor("#FF7A20"); c.drawCircle(cr.x, cr.y + 0.12f, 0.1f, fill) }
                    Aspect.KLAUEN -> {
                        stroke.color = Color.parseColor("#F0F0F0")
                        c.drawLine(cr.x - 0.35f, cr.y + 0.1f, cr.x - 0.5f, cr.y + 0.3f, stroke)
                        c.drawLine(cr.x + 0.35f, cr.y + 0.1f, cr.x + 0.5f, cr.y + 0.3f, stroke)
                    }
                    Aspect.KETTENFAEUSTE -> {
                        fill.color = Color.parseColor("#9070C0")
                        c.drawCircle(cr.x - 0.42f, cr.y + 0.15f, 0.1f, fill); c.drawCircle(cr.x + 0.42f, cr.y + 0.15f, 0.1f, fill)
                    }
                    else -> {}
                }
            }
            if (cr.state == CreatureState.FUSION) {
                val pulse = 0.1f * sin(System.nanoTime() / 1.5e8f)
                stroke.color = Color.parseColor("#FF7A20")
                c.drawCircle(cr.x, cr.y, r + 0.18f + pulse, stroke)
            }
            if (cr.hp < cr.maxHp) bar(c, cr.x, cr.y - 0.55f, 0.7f, cr.hp / cr.maxHp, Color.parseColor("#60E060"))
        }
    }

    private fun drawHeroes(c: Canvas, g: Game) {
        for (h in g.heroes) {
            val r = if (h.type == HeroType.PALADIN) 0.42f else 0.3f
            fill.color = when (h.type) {
                HeroType.PALADIN -> Color.parseColor("#F0D060")
                HeroType.PRIESTERIN -> Color.parseColor("#FFFFFF")
                HeroType.SCHILDRITTER -> Color.parseColor("#A0A8C0")
                else -> Color.parseColor("#D8D8E8")
            }
            c.drawCircle(h.x, h.y, r, fill)
            stroke.color = Color.parseColor("#3050E0"); stroke.strokeWidth = 0.09f
            c.drawCircle(h.x, h.y, r, stroke); stroke.strokeWidth = 0.07f
            when (h.type) {
                HeroType.PRIESTERIN, HeroType.PALADIN -> {
                    stroke.color = Color.parseColor("#E04040")
                    c.drawLine(h.x, h.y - 0.15f, h.x, h.y + 0.15f, stroke); c.drawLine(h.x - 0.1f, h.y - 0.05f, h.x + 0.1f, h.y - 0.05f, stroke)
                }
                HeroType.SCHILDRITTER -> { fill.color = Color.parseColor("#3050E0"); c.drawRect(h.x + 0.15f, h.y - 0.15f, h.x + 0.38f, h.y + 0.2f, fill) }
                HeroType.BOGEN -> { stroke.color = Color.parseColor("#806040"); c.drawArc(h.x - 0.1f, h.y - 0.35f, h.x + 0.45f, h.y + 0.35f, -80f, 160f, false, stroke) }
                HeroType.KNAPPE -> {}
            }
            if (h.blind > 0) drawIcon(c, "💤", h.x, h.y - 0.5f, 0.35f, 255)
            else if (h.confused > 0) drawIcon(c, "❓", h.x, h.y - 0.5f, 0.35f, 255)
            if (h.hp < h.type.stats.hp) bar(c, h.x, h.y - r - 0.2f, 0.7f, h.hp / h.type.stats.hp, Color.parseColor("#E04040"))
        }
    }

    private fun drawEffects(c: Canvas, g: Game) {
        for (e in g.effects) {
            val a = (255 * (e.ttl / e.maxTtl)).toInt().coerceIn(0, 255)
            when (e.kind) {
                EffectKind.HIT -> {
                    stroke.color = e.color; stroke.alpha = a; stroke.strokeWidth = 0.06f
                    c.drawLine(e.x, e.y, e.x2, e.y2, stroke); stroke.alpha = 255; stroke.strokeWidth = 0.07f
                }
                EffectKind.SPELL, EffectKind.DIG -> {
                    val k = 1f - e.ttl / e.maxTtl
                    fill.color = e.color; fill.alpha = a / 2
                    c.drawCircle(e.x, e.y, e.radius * (0.4f + 0.6f * k), fill); fill.alpha = 255
                    stroke.color = e.color; stroke.alpha = a
                    c.drawCircle(e.x, e.y, e.radius * (0.4f + 0.6f * k), stroke); stroke.alpha = 255
                }
                EffectKind.TEXT -> {
                    c.save(); c.scale(1f / tile, 1f / tile)
                    text.textSize = 0.4f * tile; text.color = e.color; text.alpha = a
                    c.drawText(e.text, e.x * tile, (e.y - (1f - e.ttl / e.maxTtl)) * tile, text)
                    text.alpha = 255
                    c.restore()
                }
            }
        }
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

    private fun clampCam() {
        val maxX = Game.W * tile - width; val maxY = Game.H * tile - height
        camX = if (maxX < 0) maxX / 2 else camX.coerceIn(-tile, maxX + tile)
        camY = if (maxY < 0) maxY / 2 else camY.coerceIn(-tile * 2, maxY + tile * 2)
    }

    private fun worldX(sx: Float) = (sx + camX) / tile
    private fun worldY(sy: Float) = (sy + camY) / tile

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                moved = false; multi = false; lastPaint = -1
                val g = host.game
                val tx = worldX(e.x).toInt(); val ty = worldY(e.y).toInt()
                if (mode == Mode.Dig && g.inside(tx, ty)) {
                    digValue = !g.digMark[g.idx(tx, ty)]
                    applyDrag(e.x, e.y)
                } else if (mode is Mode.Room) applyDrag(e.x, e.y)
            }
            MotionEvent.ACTION_POINTER_DOWN -> { multi = true; lastX = focusX(e); lastY = focusY(e) }
            MotionEvent.ACTION_MOVE -> {
                if (abs(e.x - downX) + abs(e.y - downY) > 12f * resources.displayMetrics.density) moved = true
                if (multi || e.pointerCount > 1) {
                    val fx = focusX(e); val fy = focusY(e)
                    camX -= fx - lastX; camY -= fy - lastY; lastX = fx; lastY = fy
                    clampCam()
                } else if (mode == Mode.Dig || mode is Mode.Room) {
                    applyDrag(e.x, e.y)
                } else {
                    camX -= e.x - lastX; camY -= e.y - lastY; lastX = e.x; lastY = e.y
                    clampCam()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // verbleibenden Finger als neuen Bezug nehmen
                val keep = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(keep); lastY = e.getY(keep)
            }
            MotionEvent.ACTION_UP -> if (!moved && !multi) tap(e.x, e.y)
        }
        return true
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
            Mode.Dig -> g.setDigMark(tx, ty, digValue)
            is Mode.Room -> g.paintRoom(tx, ty, m.type)?.let { error(it) }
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
        when (val m = mode) {
            is Mode.Build -> g.placeBuilding(tx, ty, m.type)?.let { error(it) }
            is Mode.Trap -> g.placeTrap(tx, ty, m.type)?.let { error(it) }
            is Mode.Cast -> g.castSpell(wx, wy, m.spell)?.let { error(it) }
            Mode.Demolish -> g.demolish(tx, ty)
            Mode.Look -> {
                val cr = g.creatures.filter { it.state == CreatureState.AKTIV || it.state == CreatureState.FUSION }
                    .minByOrNull { g.dist(it.x, it.y, wx, wy) }
                if (cr != null && g.dist(cr.x, cr.y, wx, wy) < 0.7f) {
                    host.toast("${cr.name}\nLeben ${cr.hp.toInt()}/${cr.maxHp.toInt()} · ${cr.damageType.label} · ${cr.armor.label}" +
                        (cr.trait?.let { "\n${it.label}" } ?: ""))
                    return
                }
                val h = g.heroes.minByOrNull { g.dist(it.x, it.y, wx, wy) }
                if (h != null && g.dist(h.x, h.y, wx, wy) < 0.7f) {
                    host.toast("${h.type.label} · Leben ${h.hp.toInt()} · Rüstung ${h.type.stats.armor.label}")
                    return
                }
                if (g.inside(tx, ty)) {
                    val r = g.room[g.idx(tx, ty)]
                    if (r >= 0) {
                        val type = RoomType.entries[r]
                        val n = g.roomTiles(type)
                        host.toast("${type.label}: $n Felder" + if (n < com.taynotfound.abyssal.core.MIN_ROOM_TILES) " (zu klein, mind. 9)" else " – ${type.info}")
                    }
                }
            }
            else -> {}
        }
    }
}
