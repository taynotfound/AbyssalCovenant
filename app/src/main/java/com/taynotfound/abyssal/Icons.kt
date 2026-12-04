package com.taynotfound.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

    /** Überschriften und Titel (Jersey 20): pixelig, aber gut lesbar. */
    var SERIF: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); private set
    /** Nur der Schriftzug auf dem Titelbild (Jacquard 12); mit leicht lesbarer Schrift wird er zu [SERIF]. */
    var LOGO: Typeface = SERIF; private set
    var SANS: Typeface = Typeface.create("sans-serif", Typeface.NORMAL); private set
    var SANS_BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD); private set
    var SANS_MED: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); private set
    /** Faktor für alle Fließtext-Größen: die leicht lesbare Schrift läuft breiter als die Pixelschrift. */
    var textScale = 1f; private set

    private var pixel: Typeface = SANS
    private var logo: Typeface = SERIF
    private var readable: Typeface = SANS
    private var readableBold: Typeface = SANS_BOLD

    /**
     * Lädt die Spielschriften (Jersey 10, Jersey 20, Jacquard 12, Atkinson Hyperlegible; alle SIL Open Font License).
     * Die Pixelschrift ist Standard, [useReadableFont] schaltet den Fließtext auf Atkinson Hyperlegible um.
     */
    fun init(ctx: android.content.Context) {
        val load: (String) -> Typeface = try {
            Typeface.createFromAsset(ctx.assets, "fonts/pixel.ttf")
            ({ name: String -> Typeface.createFromAsset(ctx.assets, "fonts/$name") })
        } catch (_: Exception) {
            // Nur für Bildschirmfotos in der Testumgebung: Schriften direkt aus dem Quellordner
            val dir = System.getProperty("abyssal.fonts") ?: return
            ({ name: String -> Typeface.createFromFile("$dir/$name") })
        }
        try {
            pixel = load("pixel.ttf")
            SERIF = load("title.ttf")
            logo = load("logo.ttf")
            readable = load("readable.ttf")
            readableBold = load("readable_bold.ttf")
        } catch (_: Exception) {}
        useReadableFont(false)
    }

    fun useReadableFont(on: Boolean) {
        SANS = if (on) readable else pixel
        SANS_MED = SANS
        SANS_BOLD = if (on) readableBold else pixel
        textScale = if (on) 0.82f else 1f
        LOGO = if (on) SERIF else logo
    }
}

enum class Icon {
    GOLD, BASALT, FOOD, ESSENCE, RELIC, RESEARCH, HEART, DEVOTION, FEAR, FOLLOWERS, IMP, CREATURE,
    SUN, MOON, SWORD, HAND, PICK, HAMMER, SPELL, FUSION, BOOK, EYE, MAP, MENU, PAUSE, PLAY, CLOSE, LOCK, CHECK,
    TABLET, STAR, SHIELD, FIRE, SKULL, CANDLE, MUSHROOM, EGG, ANVIL, TRAP, TOWER, BRAIN, TRASH, GEAR,
}

/**
 * Selbst gezeichnete Icons, damit alles einheitlich aussieht (keine Emojis auf dem Spielfeld oder in der Leiste).
 * Jedes Icon füllt ein Quadrat der Kantenlänge [s] um den Mittelpunkt [cx],[cy].
 */
object Icons {
    private const val GRID = 16
    private val cache = HashMap<Long, Bitmap>()
    private val blit = Paint(0).apply { isFilterBitmap = false }
    private val dstR = RectF()

    /**
     * Zeichnet das handgesetzte 16×16-Icon aus [IconArt] in ganzzahliger Vergrößerung (nie verschwommen).
     * Weicht [tint] von der Grundfarbe ab, wird das Icon helligkeitstreu umgefärbt; der Umriss bleibt.
     */
    fun draw(c: Canvas, icon: Icon, cx: Float, cy: Float, s: Float, tint: Int = color(icon), alpha: Int = 255) {
        val key = (icon.ordinal.toLong() shl 32) or (tint.toLong() and 0xffffffffL)
        val bmp = cache.getOrPut(key) { build(icon, if (tint == color(icon)) null else tint) }
        val k = max(1, (s / GRID).roundToInt())
        val size = GRID * k
        val l = (cx - size / 2f).roundToInt().toFloat()
        val t = (cy - size / 2f).roundToInt().toFloat()
        blit.alpha = alpha
        dstR.set(l, t, l + size, t + size)
        c.drawBitmap(bmp, null, dstR, blit)
    }

    private fun build(icon: Icon, tint: Int?): Bitmap {
        val rows = (IconArt.SRC[icon] ?: "").trim('\n').lines()
        val px = IntArray(GRID * GRID)
        for (y in 0 until min(GRID, rows.size)) for (x in 0 until min(GRID, rows[y].length)) {
            val ch = rows[y][x]
            var col = Sprites.PALETTE[ch] ?: Color.TRANSPARENT
            if (tint != null && ch != 'k' && Color.alpha(col) != 0) col = recolor(col, tint)
            px[y * GRID + x] = col
        }
        return Bitmap.createBitmap(px, GRID, GRID, Bitmap.Config.ARGB_8888)
    }

    /** Übernimmt den Farbton von [tint], behält aber die Hell-Dunkel-Stufen des Originals. */
    private fun recolor(col: Int, tint: Int): Int {
        val l = (0.3f * Color.red(col) + 0.59f * Color.green(col) + 0.11f * Color.blue(col)) / 255f
        val f = 0.35f + 0.9f * l
        fun ch(v: Int) = (v * f).roundToInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(tint)), ch(Color.green(tint)), ch(Color.blue(tint)))
    }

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
}
