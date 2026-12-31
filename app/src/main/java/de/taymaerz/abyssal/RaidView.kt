package de.taymaerz.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.VillageWar
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Kleine Pixelszene einer Razzia: links die Angreifer, rechts Palisade und Verteidiger. Jeder
 * Schlagwechsel blitzt kurz auf, danach verblassen die Gefallenen. Spielt einmal ab (~2 s) und bleibt
 * dann als Standbild stehen.
 *
 * [attackers]/[defenders]: Körper und ob sie nach der Razzia noch stehen.
 */
@SuppressLint("ViewConstructor")
class RaidView(
    ctx: Context,
    private val raid: VillageWar.Raid,
    private val attackers: List<Pair<Body, Boolean>>,
    private val defenders: List<Pair<Body, Boolean>>,
    private val wallsLeft: Float,
    /** Für Bildschirmfotos: gleich das Ende zeigen. */
    private val still: Boolean = false,
) : View(ctx) {

    private val started = SystemClock.uptimeMillis()
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Pal.SANS_BOLD; textAlign = Paint.Align.CENTER }
    private val src = Rect()
    private val dst = RectF()

    private val exchanges = raid.ticks.coerceIn(1, 6)
    private val fightMs = 300L * exchanges
    private val totalMs = fightMs + 700L

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, context.dp(120f))
    }

    override fun onDraw(c: Canvas) {
        val t = if (still) totalMs else SystemClock.uptimeMillis() - started
        val w = width.toFloat(); val h = height.toFloat()
        // Boden
        paint.color = Color.parseColor("#1A130F"); c.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.parseColor("#2B1E19"); c.drawRect(0f, h * 0.78f, w, h, paint)

        val fighting = t < fightMs
        val beat = if (fighting) (t % 300L) / 300f else 1f
        val lunge = if (fighting) sin(beat * Math.PI).toFloat() else 0f
        val fade = if (t <= fightMs) 1f else (1f - (t - fightMs) / 600f).coerceIn(0.25f, 1f)

        val size = min(h * 0.42f, w / 9f)
        val baseY = h * 0.78f - size

        // Palisade des Verteidigers
        val wallX = w * 0.56f
        val wallH = h * 0.55f * (wallsLeft / VillageWar.MAX_WALLS).coerceIn(0.08f, 1f)
        paint.color = if (wallsLeft <= 0f) Color.parseColor("#4A3424") else Color.parseColor("#8F5E34")
        val stake = context.dpf(5f)
        var x = wallX
        while (x < wallX + stake * 4) { c.drawRect(x, h * 0.78f - wallH, x + stake - 2f, h * 0.78f, paint); x += stake }

        // Angreifer links, Verteidiger rechts (gespiegelt, schauen nach links).
        attackers.forEachIndexed { i, (b, alive) ->
            val px = w * 0.08f + i * size * 1.05f + lunge * size * 0.6f
            val py = baseY - (i % 2) * size * 0.15f
            sprite(c, b, px, py, size, flipped = false, alpha = if (alive) 1f else fade)
        }
        defenders.forEachIndexed { i, (b, alive) ->
            val px = w * 0.66f + i * size * 1.05f - (if (fighting && beat > 0.5f) lunge * size * 0.25f else 0f)
            val py = baseY - (i % 2) * size * 0.15f
            sprite(c, b, px, py, size, flipped = true, alpha = if (alive) 1f else fade)
        }

        // Treffer-Blitz in der Mitte
        if (fighting && abs(beat - 0.5f) < 0.18f) {
            paint.color = Color.argb(220, 255, 220, 120)
            val cx = w * 0.53f; val cy = h * 0.5f; val r = context.dpf(6f)
            c.drawRect(cx - r, cy - r / 3, cx + r, cy + r / 3, paint)
            c.drawRect(cx - r / 3, cy - r, cx + r / 3, cy + r, paint)
        }

        // Ergebnis-Schriftzug
        if (!fighting) {
            text.textSize = context.dpf(15f) * Pal.textScale
            text.color = when {
                raid.conquered -> Pal.GOOD
                raid.betrayal -> Pal.DANGER
                else -> Pal.GOLD
            }
            val label = when {
                raid.conquered -> de.taymaerz.abyssal.core.tr("Erobert! +${raid.loot} Gold", "Conquered! +${raid.loot} gold")
                raid.betrayal -> de.taymaerz.abyssal.core.tr("Verrat!", "Treachery!")
                else -> de.taymaerz.abyssal.core.tr("Abgewehrt", "Repelled")
            }
            c.drawText(label, w / 2, context.dpf(20f), text)
        } else {
            text.textSize = context.dpf(12f) * Pal.textScale
            text.color = Pal.DIM
            c.drawText("${raid.attacker}  ⚔  ${raid.defender}", w / 2, context.dpf(18f), text)
        }

        if (!still && t < totalMs) postInvalidateOnAnimation()
    }

    private fun sprite(c: Canvas, b: Body, x: Float, y: Float, size: Float, flipped: Boolean, alpha: Float) {
        val name = bodySpriteName(b)
        val bmp = Sprites.fine(if (flipped) Sprites.getFlipped(name) else Sprites.get(name))
        src.set(0, 0, bmp.width, bmp.height)
        dst.set(x, y, x + size, y + size)
        paint.alpha = (255 * alpha).toInt()
        c.drawBitmap(bmp, src, dst, paint)
        paint.alpha = 255
    }
}
