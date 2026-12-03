package com.taynotfound.abyssal

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/** Farben und Schriften des Bundes: Violett-Schwarz mit Glutorange, Pilzgrün und Hingabe-Gelb. */
object Pal {
    // Erdige Kerker-Palette: Ruß, Stein, Messing, Fackelglut, Pilzgrün, Blut
    val BG0 = Color.parseColor("#0D0A09")
    val BG1 = Color.parseColor("#1A1512")
    val PANEL = Color.parseColor("#2B2320")
    val PANEL2 = Color.parseColor("#1F1916")
    val BORDER = Color.parseColor("#54463B")
    val BORDER_HI = Color.parseColor("#8A735E")
    val GOLD = Color.parseColor("#E8B04A")
    val EMBER = Color.parseColor("#F07828")
    val FUNGUS = Color.parseColor("#8CC152")
    val VIOLET = Color.parseColor("#A986D8")
    val TEXT = Color.parseColor("#F1E6D0")
    val DIM = Color.parseColor("#BCA98E")
    val MUTED = Color.parseColor("#7D6E5E")
    val DANGER = Color.parseColor("#E5503C")
    val GOOD = Color.parseColor("#8CC152")
    val BLUE = Color.parseColor("#6FA0D8")
    val OUTLINE = Color.parseColor("#0A0706")

    var SERIF: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); private set
    var SANS: Typeface = Typeface.create("sans-serif", Typeface.NORMAL); private set
    var SANS_BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD); private set
    var SANS_MED: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); private set

    /** Lädt die Spielschriften (Jersey 10, Jacquard 12; beide SIL Open Font License). */
    fun init(ctx: android.content.Context) {
        try {
            SANS = Typeface.createFromAsset(ctx.assets, "fonts/pixel.ttf")
            SANS_MED = SANS
            SANS_BOLD = Typeface.createFromAsset(ctx.assets, "fonts/pixel.ttf")
            SERIF = Typeface.createFromAsset(ctx.assets, "fonts/gothic.ttf")
        } catch (_: Exception) {
            // Nur für Bildschirmfotos in der Testumgebung: Schriften direkt aus dem Quellordner
            val dir = System.getProperty("abyssal.fonts") ?: return
            try {
                SANS = Typeface.createFromFile("$dir/pixel.ttf"); SANS_MED = SANS
                SANS_BOLD = Typeface.createFromFile("$dir/pixel.ttf")
                SERIF = Typeface.createFromFile("$dir/gothic.ttf")
            } catch (_: Exception) {}
        }
    }
}

enum class Icon {
    GOLD, BASALT, FOOD, ESSENCE, RELIC, RESEARCH, HEART, DEVOTION, FEAR, FOLLOWERS, IMP, CREATURE,
    SUN, MOON, SWORD, HAND, PICK, HAMMER, SPELL, FUSION, BOOK, EYE, MAP, MENU, PAUSE, PLAY, CLOSE, LOCK, CHECK,
    TABLET, STAR, SHIELD, FIRE, SKULL, CANDLE, MUSHROOM, EGG, ANVIL, TRAP, TOWER, BRAIN, TRASH,
}

/**
 * Selbst gezeichnete Icons, damit alles einheitlich aussieht (keine Emojis auf dem Spielfeld oder in der Leiste).
 * Jedes Icon füllt ein Quadrat der Kantenlänge [s] um den Mittelpunkt [cx],[cy].
 */
object Icons {
    private val f = Paint(0).apply { isFilterBitmap = false }
    private val st = Paint(0).apply { isFilterBitmap = false; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private const val GRID = 16
    private val cache = HashMap<Long, android.graphics.Bitmap>()
    private val blit = Paint(0).apply { isFilterBitmap = false }
    private val dstR = RectF()

    /** Zeichnet das Icon als Pixelgrafik (16 × 16), zwischengespeichert je Icon und Farbe. */
    fun draw(c: Canvas, icon: Icon, cx: Float, cy: Float, s: Float, tint: Int = color(icon), alpha: Int = 255) {
        val key = (icon.ordinal.toLong() shl 32) or (tint.toLong() and 0xffffffffL)
        val bmp = cache.getOrPut(key) {
            android.graphics.Bitmap.createBitmap(GRID, GRID, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
                drawVector(Canvas(b), icon, GRID / 2f, GRID / 2f, GRID.toFloat(), tint, 255)
            }
        }
        blit.alpha = alpha
        dstR.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
        c.drawBitmap(bmp, null, dstR, blit)
    }
    private val p = Path()
    private val r = RectF()

    fun color(icon: Icon): Int = when (icon) {
        Icon.GOLD -> Pal.GOLD
        Icon.BASALT -> Color.parseColor("#C9BDB3")
        Icon.FOOD, Icon.MUSHROOM -> Pal.FUNGUS
        Icon.ESSENCE, Icon.SPELL, Icon.FUSION -> Color.parseColor("#D27BFF")
        Icon.RELIC -> Color.parseColor("#E0A060")
        Icon.RESEARCH, Icon.BOOK -> Color.parseColor("#8FC1FF")
        Icon.HEART, Icon.FIRE -> Pal.EMBER
        Icon.DEVOTION, Icon.CANDLE -> Color.parseColor("#FFE07A")
        Icon.FEAR, Icon.SKULL -> Color.parseColor("#B08CFF")
        Icon.SWORD, Icon.SHIELD -> Color.parseColor("#F8F3EF")
        else -> Pal.TEXT
    }

    private fun drawVector(c: Canvas, icon: Icon, cx: Float, cy: Float, s: Float, tint: Int, alpha: Int) {
        val u = s / 24f
        c.save()
        c.translate(cx - s / 2, cy - s / 2)
        c.scale(u, u)
        f.color = tint; f.alpha = alpha; f.shader = null; f.style = Paint.Style.FILL
        st.color = tint; st.alpha = alpha; st.strokeWidth = 2.2f
        val ol = Pal.OUTLINE
        when (icon) {
            Icon.GOLD -> {
                f.shader = RadialGradient(10f, 9f, 11f, Color.parseColor("#FFF1B0"), tint, Shader.TileMode.CLAMP)
                c.drawCircle(12f, 12f, 9f, f); f.shader = null
                st.color = ol; st.alpha = alpha; c.drawCircle(12f, 12f, 9f, st)
                st.color = Color.parseColor("#B07D1A"); st.strokeWidth = 1.6f
                c.drawCircle(12f, 12f, 5.5f, st)
            }
            Icon.BASALT -> {
                p.reset(); p.moveTo(4f, 17f); p.lineTo(7f, 7f); p.lineTo(14f, 4f); p.lineTo(20f, 9f); p.lineTo(21f, 17f); p.lineTo(13f, 21f); p.close()
                f.shader = LinearGradient(0f, 4f, 0f, 21f, Color.parseColor("#E6DDD6"), Color.parseColor("#7E7369"), Shader.TileMode.CLAMP)
                c.drawPath(p, f); f.shader = null
                st.color = ol; c.drawPath(p, st)
                st.strokeWidth = 1.2f; st.color = Color.parseColor("#584E45")
                c.drawLine(7f, 7f, 13f, 12f, st); c.drawLine(13f, 12f, 20f, 9f, st); c.drawLine(13f, 12f, 13f, 21f, st)
            }
            Icon.FOOD, Icon.MUSHROOM -> mushroom(c, tint, alpha)
            Icon.ESSENCE -> {
                p.reset(); p.moveTo(12f, 2f); p.cubicTo(18f, 9f, 19f, 13f, 19f, 15f); p.cubicTo(19f, 19f, 16f, 22f, 12f, 22f)
                p.cubicTo(8f, 22f, 5f, 19f, 5f, 15f); p.cubicTo(5f, 13f, 6f, 9f, 12f, 2f); p.close()
                f.shader = RadialGradient(12f, 15f, 9f, Color.parseColor("#FFE0FF"), tint, Shader.TileMode.CLAMP)
                c.drawPath(p, f); f.shader = null
                st.color = ol; c.drawPath(p, st)
            }
            Icon.RELIC -> {
                p.reset(); p.moveTo(8f, 4f); p.lineTo(16f, 4f); p.lineTo(15f, 7f); p.cubicTo(20f, 9f, 20f, 18f, 16f, 21f); p.lineTo(8f, 21f)
                p.cubicTo(4f, 18f, 4f, 9f, 9f, 7f); p.close()
                c.drawPath(p, f); st.color = ol; c.drawPath(p, st)
                st.color = Color.parseColor("#7A4A20"); st.strokeWidth = 1.5f; c.drawLine(7f, 13f, 17f, 13f, st)
            }
            Icon.RESEARCH, Icon.BOOK -> {
                r.set(4f, 4f, 20f, 20f); f.color = tint; c.drawRoundRect(r, 2f, 2f, f)
                st.color = ol; c.drawRoundRect(r, 2f, 2f, st)
                f.color = Color.parseColor("#F4EBD0"); f.alpha = alpha; c.drawRect(7f, 7f, 17f, 17f, f)
                st.color = Color.parseColor("#867C74"); st.strokeWidth = 1.2f
                c.drawLine(9f, 10f, 15f, 10f, st); c.drawLine(9f, 12.5f, 15f, 12.5f, st); c.drawLine(9f, 15f, 13f, 15f, st)
            }
            Icon.HEART -> {
                p.reset(); p.moveTo(12f, 2f); p.lineTo(20f, 12f); p.lineTo(12f, 22f); p.lineTo(4f, 12f); p.close()
                f.shader = LinearGradient(0f, 2f, 0f, 22f, Color.parseColor("#FFD06A"), tint, Shader.TileMode.CLAMP)
                c.drawPath(p, f); f.shader = null
                st.color = ol; c.drawPath(p, st)
                f.color = Color.parseColor("#FFF0B0"); f.alpha = alpha
                p.reset(); p.moveTo(12f, 7f); p.lineTo(15f, 12f); p.lineTo(12f, 16f); p.lineTo(9f, 12f); p.close(); c.drawPath(p, f)
            }
            Icon.DEVOTION, Icon.CANDLE -> {
                f.color = Color.parseColor("#EDE0C8"); f.alpha = alpha; c.drawRect(9f, 11f, 15f, 21f, f)
                st.color = ol; st.strokeWidth = 1.6f; c.drawRect(9f, 11f, 15f, 21f, st)
                f.shader = RadialGradient(12f, 7f, 6f, Color.WHITE, tint, Shader.TileMode.CLAMP)
                p.reset(); p.moveTo(12f, 1.5f); p.cubicTo(16f, 6f, 15f, 10f, 12f, 10f); p.cubicTo(9f, 10f, 8f, 6f, 12f, 1.5f); c.drawPath(p, f); f.shader = null
            }
            Icon.FEAR, Icon.SKULL -> {
                c.drawCircle(12f, 10f, 8f, f); c.drawRect(8f, 14f, 16f, 20f, f)
                st.color = ol; st.strokeWidth = 1.6f; c.drawCircle(12f, 10f, 8f, st)
                f.color = ol; f.alpha = alpha
                c.drawCircle(9f, 10f, 2.2f, f); c.drawCircle(15f, 10f, 2.2f, f)
                c.drawRect(10.5f, 17f, 11.5f, 20f, f); c.drawRect(12.5f, 17f, 13.5f, 20f, f)
            }
            Icon.FOLLOWERS -> {
                f.color = Color.parseColor("#A99583"); f.alpha = alpha
                c.drawCircle(7f, 9f, 3.5f, f); c.drawCircle(17f, 9f, 3.5f, f)
                r.set(2f, 13f, 12f, 22f); c.drawRoundRect(r, 4f, 4f, f); r.set(12f, 13f, 22f, 22f); c.drawRoundRect(r, 4f, 4f, f)
                f.color = tint; f.alpha = alpha
                c.drawCircle(12f, 8f, 4.5f, f); r.set(5.5f, 13f, 18.5f, 23f); c.drawRoundRect(r, 5f, 5f, f)
                st.color = ol; st.strokeWidth = 1.4f; c.drawCircle(12f, 8f, 4.5f, st)
            }
            Icon.IMP -> {
                f.color = Color.parseColor("#C98A4B"); f.alpha = alpha
                p.reset(); p.moveTo(3f, 7f); p.lineTo(8f, 11f); p.lineTo(6f, 13f); p.close(); p.moveTo(21f, 7f); p.lineTo(16f, 11f); p.lineTo(18f, 13f); p.close()
                c.drawPath(p, f); c.drawCircle(12f, 14f, 7f, f)
                st.color = ol; st.strokeWidth = 1.6f; c.drawCircle(12f, 14f, 7f, st)
                f.color = Color.parseColor("#FFE070"); c.drawCircle(9.5f, 13f, 1.4f, f); c.drawCircle(14.5f, 13f, 1.4f, f)
            }
            Icon.CREATURE -> {
                f.color = Color.parseColor("#7BC043"); f.alpha = alpha; c.drawCircle(12f, 14f, 8f, f)
                st.color = Color.parseColor("#F0E0C0"); st.strokeWidth = 2f
                c.drawLine(7f, 8f, 4f, 3f, st); c.drawLine(17f, 8f, 20f, 3f, st)
                st.color = ol; st.strokeWidth = 1.6f; c.drawCircle(12f, 14f, 8f, st)
                f.color = Color.parseColor("#FFE040"); c.drawCircle(9f, 13f, 1.6f, f); c.drawCircle(15f, 13f, 1.6f, f)
                f.color = Color.WHITE; p.reset(); p.moveTo(10f, 17f); p.lineTo(11f, 20f); p.lineTo(12f, 17f); p.close(); c.drawPath(p, f)
            }
            Icon.SUN -> {
                f.color = Color.parseColor("#FFD46A"); f.alpha = alpha; c.drawCircle(12f, 12f, 5f, f)
                st.color = Color.parseColor("#FFD46A"); st.alpha = alpha
                for (i in 0 until 8) {
                    val a = i * Math.PI.toFloat() / 4f
                    c.drawLine(12f + cos(a) * 8f, 12f + sin(a) * 8f, 12f + cos(a) * 10.5f, 12f + sin(a) * 10.5f, st)
                }
            }
            Icon.MOON -> {
                f.color = Color.parseColor("#E8DBCF"); f.alpha = alpha
                p.reset(); p.addCircle(12f, 12f, 9f, Path.Direction.CW)
                val cut = Path().apply { addCircle(16f, 9f, 7.5f, Path.Direction.CW) }
                p.op(cut, Path.Op.DIFFERENCE); c.drawPath(p, f)
            }
            Icon.SWORD -> {
                st.color = tint; st.strokeWidth = 3f
                c.drawLine(5f, 19f, 18f, 6f, st)
                st.color = Pal.GOLD; st.alpha = alpha; st.strokeWidth = 2.5f
                c.drawLine(4f, 14f, 10f, 20f, st)
                st.color = Color.parseColor("#7A4A20"); c.drawLine(3f, 21f, 6f, 18f, st)
            }
            Icon.HAND -> {
                f.color = Color.parseColor("#E9C7A8"); f.alpha = alpha
                r.set(6f, 10f, 18f, 22f); c.drawRoundRect(r, 4f, 4f, f)
                for ((i, h) in listOf(5f, 3f, 4f, 6f).withIndex()) { r.set(6f + i * 3f, h, 9f + i * 3f, 14f); c.drawRoundRect(r, 1.5f, 1.5f, f) }
                r.set(2f, 12f, 8f, 16f); c.drawRoundRect(r, 2f, 2f, f)
                st.color = ol; st.strokeWidth = 1.2f; st.alpha = alpha; r.set(6f, 10f, 18f, 22f); c.drawRoundRect(r, 4f, 4f, st)
            }
            Icon.PICK -> {
                st.color = Color.parseColor("#A0703A"); st.strokeWidth = 2.6f; c.drawLine(6f, 20f, 16f, 8f, st)
                st.color = Color.parseColor("#E4E0DC"); st.strokeWidth = 2.8f
                p.reset(); p.moveTo(8f, 4f); p.quadTo(16f, 3f, 21f, 11f); c.drawPath(p, st)
            }
            Icon.HAMMER -> {
                st.color = Color.parseColor("#A0703A"); st.strokeWidth = 2.6f; c.drawLine(6f, 20f, 14f, 10f, st)
                f.color = Color.parseColor("#D4D0CC"); f.alpha = alpha
                c.save(); c.rotate(-40f, 15f, 8f); r.set(9f, 5f, 21f, 11f); c.drawRoundRect(r, 1.5f, 1.5f, f)
                st.color = ol; st.strokeWidth = 1.2f; c.drawRoundRect(r, 1.5f, 1.5f, st); c.restore()
            }
            Icon.SPELL, Icon.STAR -> star(c, 12f, 12f, 10f, 4.2f, tint, alpha)
            Icon.FUSION -> {
                st.strokeWidth = 2.4f
                st.color = Pal.FUNGUS; st.alpha = alpha
                p.reset(); p.moveTo(7f, 3f); p.cubicTo(19f, 9f, 5f, 15f, 17f, 21f); c.drawPath(p, st)
                st.color = Pal.EMBER; st.alpha = alpha
                p.reset(); p.moveTo(17f, 3f); p.cubicTo(5f, 9f, 19f, 15f, 7f, 21f); c.drawPath(p, st)
                f.color = Color.parseColor("#D27BFF"); f.alpha = alpha; c.drawCircle(12f, 12f, 2.5f, f)
            }
            Icon.EYE -> {
                p.reset(); p.moveTo(12f, 3f); p.lineTo(22f, 20f); p.lineTo(2f, 20f); p.close()
                f.color = Color.parseColor("#453A31"); f.alpha = alpha; c.drawPath(p, f)
                st.color = Pal.GOLD; st.alpha = alpha; st.strokeWidth = 1.8f; c.drawPath(p, st)
                f.color = Color.parseColor("#F4EBD0"); r.set(7f, 11f, 17f, 17f); c.drawOval(r, f)
                f.color = Pal.EMBER; c.drawCircle(12f, 14f, 2.3f, f)
            }
            Icon.MAP -> {
                p.reset(); p.moveTo(3f, 6f); p.lineTo(9f, 4f); p.lineTo(15f, 6f); p.lineTo(21f, 4f); p.lineTo(21f, 18f); p.lineTo(15f, 20f); p.lineTo(9f, 18f); p.lineTo(3f, 20f); p.close()
                f.color = Color.parseColor("#E8D9B0"); f.alpha = alpha; c.drawPath(p, f)
                st.color = ol; st.strokeWidth = 1.4f; c.drawPath(p, st); c.drawLine(9f, 4f, 9f, 18f, st); c.drawLine(15f, 6f, 15f, 20f, st)
                st.color = Pal.DANGER; st.strokeWidth = 1.8f; c.drawLine(16f, 9f, 19f, 12f, st); c.drawLine(19f, 9f, 16f, 12f, st)
            }
            Icon.MENU -> { st.strokeWidth = 2.4f; c.drawLine(5f, 7f, 19f, 7f, st); c.drawLine(5f, 12f, 19f, 12f, st); c.drawLine(5f, 17f, 19f, 17f, st) }
            Icon.PAUSE -> { r.set(6f, 5f, 10f, 19f); c.drawRoundRect(r, 1f, 1f, f); r.set(14f, 5f, 18f, 19f); c.drawRoundRect(r, 1f, 1f, f) }
            Icon.PLAY -> { p.reset(); p.moveTo(7f, 5f); p.lineTo(19f, 12f); p.lineTo(7f, 19f); p.close(); c.drawPath(p, f) }
            Icon.CLOSE -> { st.strokeWidth = 2.4f; c.drawLine(6f, 6f, 18f, 18f, st); c.drawLine(18f, 6f, 6f, 18f, st) }
            Icon.LOCK -> {
                st.strokeWidth = 2.2f; r.set(7.5f, 4f, 16.5f, 14f); c.drawArc(r, 180f, 180f, false, st)
                c.drawLine(7.5f, 9f, 7.5f, 11f, st); c.drawLine(16.5f, 9f, 16.5f, 11f, st)
                r.set(5f, 10f, 19f, 21f); c.drawRoundRect(r, 2f, 2f, f)
            }
            Icon.CHECK -> { st.strokeWidth = 3f; p.reset(); p.moveTo(5f, 12.5f); p.lineTo(10f, 17.5f); p.lineTo(19f, 7f); c.drawPath(p, st) }
            Icon.TABLET -> {
                p.reset(); p.moveTo(5f, 21f); p.lineTo(5f, 8f); p.cubicTo(5f, 2f, 19f, 2f, 19f, 8f); p.lineTo(19f, 21f); p.close()
                f.color = Color.parseColor("#9D938B"); f.alpha = alpha; c.drawPath(p, f)
                st.color = ol; st.strokeWidth = 1.6f; c.drawPath(p, st)
                st.color = Pal.GOLD; st.alpha = alpha; st.strokeWidth = 1.4f
                for (y in listOf(9f, 12f, 15f, 18f)) c.drawLine(8f, y, 16f, y, st)
            }
            Icon.SHIELD -> {
                p.reset(); p.moveTo(12f, 2f); p.lineTo(20f, 5f); p.cubicTo(20f, 14f, 17f, 19f, 12f, 22f); p.cubicTo(7f, 19f, 4f, 14f, 4f, 5f); p.close()
                f.color = Color.parseColor("#3E63C8"); f.alpha = alpha; c.drawPath(p, f)
                st.color = Color.parseColor("#F8F3EF"); st.alpha = alpha; st.strokeWidth = 1.8f; c.drawPath(p, st)
                f.color = Pal.GOLD; f.alpha = alpha; c.drawCircle(12f, 11f, 3.2f, f)
            }
            Icon.FIRE -> {
                p.reset(); p.moveTo(12f, 2f); p.cubicTo(20f, 9f, 20f, 21f, 12f, 22f); p.cubicTo(4f, 21f, 4f, 13f, 9f, 9f); p.cubicTo(9f, 12f, 10f, 13f, 11f, 13f); p.cubicTo(10f, 9f, 11f, 5f, 12f, 2f); p.close()
                f.shader = LinearGradient(0f, 2f, 0f, 22f, Color.parseColor("#FFE070"), tint, Shader.TileMode.CLAMP); c.drawPath(p, f); f.shader = null
                st.color = ol; st.strokeWidth = 1.4f; c.drawPath(p, st)
            }
            Icon.EGG -> {
                r.set(6f, 3f, 18f, 21f); f.color = Color.parseColor("#D8E8B0"); f.alpha = alpha; c.drawOval(r, f)
                st.color = ol; st.strokeWidth = 1.5f; c.drawOval(r, st)
                f.color = Color.parseColor("#6FA83A"); c.drawCircle(10f, 10f, 1.6f, f); c.drawCircle(14f, 15f, 2f, f); c.drawCircle(13f, 8f, 1.1f, f)
            }
            Icon.ANVIL -> {
                p.reset(); p.moveTo(3f, 8f); p.lineTo(21f, 8f); p.lineTo(18f, 12f); p.lineTo(15f, 12f); p.lineTo(16f, 18f); p.lineTo(19f, 20f); p.lineTo(5f, 20f); p.lineTo(8f, 18f); p.lineTo(9f, 12f); p.lineTo(6f, 12f); p.close()
                f.color = Color.parseColor("#AAA5A0"); f.alpha = alpha; c.drawPath(p, f); st.color = ol; st.strokeWidth = 1.5f; c.drawPath(p, st)
            }
            Icon.TRAP -> {
                f.color = Color.parseColor("#2A2520"); f.alpha = alpha; r.set(3f, 14f, 21f, 21f); c.drawRect(r, f)
                f.color = Color.parseColor("#E4E0DC"); f.alpha = alpha
                p.reset(); for (i in 0 until 4) { val x = 4f + i * 4.5f; p.moveTo(x, 17f); p.lineTo(x + 2f, 5f); p.lineTo(x + 4f, 17f); p.close() }
                c.drawPath(p, f); st.color = ol; st.strokeWidth = 1.2f; c.drawPath(p, st)
            }
            Icon.TOWER -> {
                p.reset(); p.moveTo(7f, 22f); p.lineTo(8f, 8f); p.lineTo(6f, 8f); p.lineTo(6f, 3f); p.lineTo(18f, 3f); p.lineTo(18f, 8f); p.lineTo(16f, 8f); p.lineTo(17f, 22f); p.close()
                f.color = Color.parseColor("#413A33"); f.alpha = alpha; c.drawPath(p, f); st.color = Pal.VIOLET; st.alpha = alpha; st.strokeWidth = 1.5f; c.drawPath(p, st)
                f.color = Pal.VIOLET; c.drawCircle(12f, 11f, 2f, f)
            }
            Icon.BRAIN -> {
                f.color = Color.parseColor("#DAC7B6"); f.alpha = alpha
                c.drawCircle(9f, 10f, 5f, f); c.drawCircle(15f, 10f, 5f, f); c.drawCircle(9f, 15f, 4.5f, f); c.drawCircle(15f, 15f, 4.5f, f)
                st.color = Color.parseColor("#847160"); st.alpha = alpha; st.strokeWidth = 1.3f; c.drawLine(12f, 5f, 12f, 19f, st)
                p.reset(); p.moveTo(6f, 11f); p.quadTo(8f, 9f, 10f, 12f); p.moveTo(14f, 13f); p.quadTo(16f, 11f, 18f, 14f); c.drawPath(p, st)
            }
            Icon.TRASH -> {
                st.strokeWidth = 2f; c.drawLine(4f, 6f, 20f, 6f, st); c.drawLine(9f, 6f, 10f, 3f, st); c.drawLine(15f, 6f, 14f, 3f, st)
                p.reset(); p.moveTo(6f, 8f); p.lineTo(7.5f, 21f); p.lineTo(16.5f, 21f); p.lineTo(18f, 8f); c.drawPath(p, st)
            }
        }
        c.restore()
    }

    private fun mushroom(c: Canvas, tint: Int, alpha: Int) {
        f.color = Color.parseColor("#EDE0C8"); f.alpha = alpha
        r.set(9.5f, 11f, 14.5f, 21f); c.drawRoundRect(r, 2f, 2f, f)
        f.shader = RadialGradient(12f, 6f, 10f, Color.parseColor("#C8FFD0"), tint, Shader.TileMode.CLAMP)
        p.reset(); p.moveTo(3f, 12f); p.cubicTo(3f, 1f, 21f, 1f, 21f, 12f); p.close(); c.drawPath(p, f); f.shader = null
        st.color = Pal.OUTLINE; st.alpha = alpha; st.strokeWidth = 1.6f; c.drawPath(p, st); c.drawRoundRect(r, 2f, 2f, st)
        f.color = Color.parseColor("#F4FFF0"); c.drawCircle(9f, 7f, 1.4f, f); c.drawCircle(15f, 8f, 1.1f, f); c.drawCircle(12f, 5f, 0.9f, f)
    }

    fun star(c: Canvas, cx: Float, cy: Float, ro: Float, ri: Float, color: Int, alpha: Int = 255) {
        p.reset()
        for (i in 0 until 10) {
            val a = -Math.PI.toFloat() / 2 + i * Math.PI.toFloat() / 5
            val rad = if (i % 2 == 0) ro else ri
            if (i == 0) p.moveTo(cx + cos(a) * rad, cy + sin(a) * rad) else p.lineTo(cx + cos(a) * rad, cy + sin(a) * rad)
        }
        p.close()
        f.shader = null; f.color = color; f.alpha = alpha
        c.drawPath(p, f)
    }
}
