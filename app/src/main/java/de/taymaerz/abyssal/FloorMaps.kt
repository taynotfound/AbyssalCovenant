package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import de.taymaerz.abyssal.core.CreatureState
import de.taymaerz.abyssal.core.Floors
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.floorHeight
import de.taymaerz.abyssal.core.floorOf
import de.taymaerz.abyssal.core.floorOpen
import de.taymaerz.abyssal.core.floorTop
import de.taymaerz.abyssal.core.tr

/** Die kleinen Karten am linken Rand: je Etage eine. Antippen wechselt die Etage und springt an die Stelle. */
class FloorMaps(private val density: Float) {
    var open = true
    val bounds = RectF()
    private val head = RectF()
    private val cells = Array(Floors.MAX) { RectF() }
    private val maps = arrayOfNulls<Bitmap>(Floors.MAX)
    private val stamp = LongArray(Floors.MAX)
    private val fill = Paint(0)
    private val line = Paint(0).apply { style = Paint.Style.STROKE }
    private val blit = Paint(0).apply { isFilterBitmap = false }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Pal.SANS_BOLD }
    private val r = RectF()

    private fun color(g: Game, i: Int): Int = when {
        g.building[i] >= 0 || g.rivalBuilding[i] >= 0 -> 0xFFE0B060.toInt()
        g.trap[i] >= 0 -> 0xFFB04A4A.toInt()
        g.room[i] >= 0 || g.rivalRoom[i] >= 0 -> 0xFF8A62B8.toInt()
        else -> when (g.tiles[i]) {
            Tile.HARD -> 0xFF120D0B.toInt()
            Tile.ROCK, Tile.NISCHE -> if (g.digMark[i]) 0xFF7A6428.toInt() else 0xFF33281F.toInt()
            Tile.GOLD -> 0xFFC79A2C.toInt()
            Tile.CRYSTAL -> 0xFFB060D8.toInt()
            Tile.HEART -> 0xFFFF7A2A.toInt()
            Tile.TREPPE, Tile.GATE -> 0xFFF4EBD8.toInt()
            Tile.WASSER -> 0xFF2C5C96.toInt()
            Tile.NEUTRUM -> 0xFF4A2A38.toInt()
            else -> 0xFF9A8468.toInt()
        }
    }

    private fun map(g: Game, f: Int): Bitmap {
        val w = g.W; val h = g.floorHeight(f); val top = g.floorTop(f)
        val now = System.currentTimeMillis()
        val b = maps[f]?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { maps[f] = it; stamp[f] = 0 }
        if (now - stamp[f] > 500) {
            stamp[f] = now
            b.setPixels(IntArray(w * h) { color(g, top * w + it) }, 0, w, 0, 0, w, h)
        }
        return b
    }

    /** [view]: sichtbarer Ausschnitt in Feldern. */
    fun draw(c: Canvas, g: Game, x: Float, y0: Float, bottom: Float, view: RectF, floor: Int, time: Float) {
        bounds.setEmpty(); head.setEmpty(); cells.forEach { it.setEmpty() }
        if (g.floors == 1) return
        val d = density; val w = 44 * d
        head.set(x, y0, x + w, y0 + 20 * d)
        Px.frame(c, head, Pal.PANEL, Pal.BORDER)
        tp.textSize = 10.5f * d; tp.color = Pal.TEXT
        c.drawText(tr("Et. ${floor + 1}/${g.floors}", "Fl. ${floor + 1}/${g.floors}"), head.centerX(), head.centerY() + 4 * d, tp)
        bounds.set(head)
        if (!open) return
        val deepest = (0 until g.floors).last { g.floorOpen(it) }
        val shown = 0..minOf(g.floors - 1, deepest + 1)
        // Reicht der Platz nicht, schrumpfen alle Karten gemeinsam.
        val each = ((bottom - head.bottom) / shown.count() - 4 * d).coerceIn(24 * d, 62 * d)
        var y = head.bottom + 3 * d
        for (f in shown) {
            val cell = cells[f]
            if (!g.floorOpen(f)) {
                cell.set(x, y, x + w, y + minOf(each, 26 * d)); Px.frame(c, cell, 0xFF15100D.toInt(), Pal.BORDER)
                Icons.draw(c, Icon.LOCK, cell.centerX(), cell.centerY(), 13 * d, Pal.MUTED)
            } else {
                cell.set(x, y, x + w, y + each)
                Px.frame(c, cell, 0xFF120D0B.toInt(), if (f == floor) Pal.GOLD else Pal.BORDER)
                val m = map(g, f); val inner = 3 * d
                val k = minOf((w - 2 * inner) / m.width, (each - 2 * inner) / m.height)
                r.set(cell.centerX() - m.width * k / 2, cell.centerY() - m.height * k / 2, cell.centerX() + m.width * k / 2, cell.centerY() + m.height * k / 2)
                c.drawBitmap(m, null, r, blit)
                val top = g.floorTop(f); val p = maxOf(1.6f * d, k)
                fun dot(wx: Float, wy: Float, col: Int) { if (g.floorOf(wy.toInt()) != f) return; fill.color = col; val px = r.left + wx * k; val py = r.top + (wy - top) * k; c.drawRect(px - p / 2, py - p / 2, px + p / 2, py + p / 2, fill) }
                for (ch in g.chests) if (g.tiles[g.idx(ch.x, ch.y)] == Tile.FLOOR) dot(ch.x + 0.5f, ch.y + 0.5f, 0xFFFFE070.toInt())
                for (cr in g.creatures) if (cr.state == CreatureState.AKTIV) dot(cr.x, cr.y, Pal.GOOD)
                if ((time * 3f).toInt() % 3 != 0) for (h in g.heroes) dot(h.x, h.y, Pal.DANGER)
                if (f == floor) {
                    line.color = Color.WHITE; line.strokeWidth = d
                    c.drawRect((r.left + view.left * k).coerceIn(r.left, r.right), (r.top + (view.top - top) * k).coerceIn(r.top, r.bottom), (r.left + view.right * k).coerceIn(r.left, r.right), (r.top + (view.bottom - top) * k).coerceIn(r.top, r.bottom), line)
                }
            }
            y = cell.bottom + 4 * d
        }
        bounds.bottom = y
    }

    /** Was ein Tipp bewirkt; [go] bekommt Etage und Feld. */
    fun hit(g: Game, x: Float, y: Float, go: (Float, Float) -> Unit, locked: (Int) -> Unit): (() -> Unit)? {
        if (head.contains(x, y)) return { open = !open }
        for ((f, cell) in cells.withIndex()) if (!cell.isEmpty && cell.contains(x, y)) {
            if (!g.floorOpen(f)) return { locked(f) }
            val m = maps[f] ?: return null
            val k = minOf((cell.width() - 6 * density) / m.width, (cell.height() - 6 * density) / m.height)
            val wx = ((x - cell.centerX()) / k + m.width / 2f).coerceIn(0f, m.width - 0.1f); val wy = ((y - cell.centerY()) / k + m.height / 2f).coerceIn(0f, m.height - 0.1f)
            return { go(wx, g.floorTop(f) + wy) }
        }
        return null
    }
}
