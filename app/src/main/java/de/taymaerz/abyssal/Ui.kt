package de.taymaerz.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

fun Context.dp(v: Float): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()
fun Context.dpf(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

/** Kleine Leinwand für Vorschaubilder in Menüs. */
@SuppressLint("ViewConstructor")
class PreviewView(context: Context, private val animate: Boolean = false, private val draw: (Canvas, Float, Float, Float) -> Unit) : View(context) {
    private val start = System.nanoTime()
    override fun onDraw(canvas: Canvas) {
        val t = (System.nanoTime() - start) / 1e9f
        draw(canvas, width.toFloat(), height.toFloat(), t)
        if (animate) postInvalidateOnAnimation()
    }
}

class IconView(context: Context, var icon: Icon, var tint: Int? = null, var alphaValue: Int = 255) : View(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val def = context.dp(20f)
        setMeasuredDimension(resolveSize(def, widthMeasureSpec), resolveSize(def, heightMeasureSpec))
    }
    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        Icons.draw(canvas, icon, width / 2f, height / 2f, s, tint ?: Icons.color(icon), alphaValue)
    }
}

object Ui {
    /** Pixel-Rahmen statt runder Verläufe. Kleine Elemente (Radius < 10) bekommen den dünnen Rahmen. */
    @Suppress("UNUSED_PARAMETER")
    fun panelBg(ctx: Context, radius: Float = 14f, top: Int = Pal.PANEL, bottom: Int = Pal.PANEL2, border: Int = Pal.BORDER, strokeDp: Float = 1.2f): android.graphics.drawable.Drawable =
        PixelFrameDrawable(top, border, thin = radius < 10f)

    private val MARK = Regex("\\*\\*(.+?)\\*\\*")

    /** `**Wort**` wird golden hervorgehoben statt mit Sternchen gezeigt. */
    fun marked(s: CharSequence): CharSequence {
        if ("**" !in s) return s
        val out = android.text.SpannableStringBuilder(); var from = 0
        for (m in MARK.findAll(s)) {
            out.append(s.subSequence(from, m.range.first)); val at = out.length
            out.append(m.groupValues[1]); out.setSpan(android.text.style.ForegroundColorSpan(Pal.GOLD), at, out.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            from = m.range.last + 1
        }
        return out.append(s.subSequence(from, s.length))
    }

    fun text(ctx: Context, s: CharSequence, sp: Float = 14f, color: Int = Pal.TEXT, bold: Boolean = false, serif: Boolean = false): TextView = FitText(ctx).apply {
        text = marked(s)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (serif) sp else sp * Pal.textScale)
        setTextColor(color)
        typeface = when { serif -> Pal.SERIF; bold -> Pal.SANS_BOLD; else -> Pal.SANS }
        setLineSpacing(0f, 1.12f)
    }

    fun button(ctx: Context, label: String, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit): TextView = FitText(ctx).apply {
        text = label
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * Pal.textScale)
        typeface = Pal.SANS_BOLD
        val (top, bottom, border, fg) = when {
            !enabled -> listOf(Color.parseColor("#2E2925"), Color.parseColor("#221E1B"), Pal.BORDER, Pal.MUTED)
            primary -> listOf(Color.parseColor("#C8902F"), Color.parseColor("#C8902F"), Color.parseColor("#F0C868"), Color.parseColor("#2A1406"))
            else -> listOf(Color.parseColor("#3F352D"), Color.parseColor("#312821"), Pal.BORDER_HI, Pal.TEXT)
        }
        setTextColor(fg)
        background = panelBg(ctx, 12f, top, bottom, border)
        setPadding(ctx.dp(16f), ctx.dp(12f), ctx.dp(16f), ctx.dp(12f))
        minHeight = ctx.dp(48f)
        isEnabled = enabled
        pressFeedback(this)
        setOnClickListener { if (enabled) { Sfx.ui(Sfx.S.CLICK); it.buzz(android.view.HapticFeedbackConstants.VIRTUAL_KEY); onClick() } else Sfx.ui(Sfx.S.DENY) }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun pressFeedback(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                // Pixel-Druck: ganzer Knopf rutscht einen Rahmenpixel nach unten und wird dunkler – kein unscharfes Skalieren
                MotionEvent.ACTION_DOWN -> { view.translationY = Px.u; view.alpha = 0.86f; Sfx.ui(Sfx.S.PRESS) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { view.translationY = 0f; view.alpha = 1f }
            }
            false
        }
    }

    /** Kostenchip: Icon + Zahl, rot wenn zu teuer. */
    fun cost(ctx: Context, icon: Icon, amount: Int, affordable: Boolean) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = panelBg(ctx, 10f, Color.parseColor("#28231E"), Color.parseColor("#1F1B17"), if (affordable) Pal.BORDER else Color.parseColor("#7A2A3A"), 1f)
        setPadding(ctx.dp(6f), ctx.dp(2f), ctx.dp(8f), ctx.dp(2f))
        addView(IconView(ctx, icon), LinearLayout.LayoutParams(ctx.dp(16f), ctx.dp(16f)))
        addView(text(ctx, amount.toString(), 12f, if (affordable) Pal.TEXT else Pal.DANGER, bold = true).apply { setPadding(ctx.dp(4f), 0, 0, 0) })
    }

    fun chip(ctx: Context, label: String, color: Int, fill: Boolean = false) = text(ctx, label, 11.5f, if (fill) Color.parseColor("#1A0E08") else color, bold = true).apply {
        // Deckend gemischt statt durchscheinend: Sonst liegt der Rahmen unter der ganzen Fläche, und die Schrift versinkt darin.
        fun mix(t: Float) = Renderer.lerpColor(Color.parseColor("#1C1613"), color, t)
        background = panelBg(ctx, 9f, if (fill) color else mix(0.16f), if (fill) color else mix(0.09f), mix(0.6f), 1f)
        setPadding(ctx.dp(8f), ctx.dp(3f), ctx.dp(8f), ctx.dp(3f))
    }

    fun row(ctx: Context, vararg views: View, spacingDp: Float = 6f) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        views.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (i > 0) leftMargin = ctx.dp(spacingDp)
            })
        }
    }

    fun column(ctx: Context) = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    /** Ab so vielen Zeichen klappt der Text einer Karte ein. */
    private const val LONG_TEXT = 110
    /** Kurze Menüs: Abschnitte zu, lange Texte gekürzt. Nur der Texttest schaltet das ab, um alles zu lesen. */
    internal var brief = true
    /** Merkmal hervorgehobener Karten: Ihr Abschnitt bleibt offen. */
    const val HIGHLIGHT = "hervorgehoben"

    fun section(ctx: Context, title: String) = text(ctx, title.uppercase(), 12f, Pal.GOLD, bold = true).apply {
        letterSpacing = 0.12f
        setPadding(ctx.dp(4f), ctx.dp(14f), 0, ctx.dp(6f))
    }

    fun bar(ctx: Context, frac: () -> Float, color: Int, heightDp: Float = 8f, marker: (() -> Float)? = null) = object : View(ctx) {
        val p = Paint(0); val r = RectF()
        override fun onDraw(c: Canvas) {
            val h = height.toFloat(); val w = width.toFloat()
            r.set(0f, 0f, w, h); Px.bar(c, r, frac(), color)
            marker?.let { m ->
                p.color = Color.WHITE; val mx = w * m().coerceIn(0f, 1f); c.drawRect(mx - ctx.dpf(1.2f), -2f, mx + ctx.dpf(1.2f), h + 2f, p)
            }
        }
    }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(heightDp)) }

    /**
     * Auswahlkarte: Vorschau links, Titel, Beschreibung, Kosten, rechts optional ein Zustand.
     */
    fun card(
        ctx: Context, preview: View?, title: String, desc: CharSequence?, costs: List<View> = emptyList(),
        state: View? = null, enabled: Boolean = true, highlighted: Boolean = false, sound: Boolean = true, onClick: (() -> Unit)?,
    ): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = panelBg(
                ctx, 14f,
                if (highlighted) Color.parseColor("#443A32") else Color.parseColor("#2C251F"),
                if (highlighted) Color.parseColor("#332A23") else Color.parseColor("#221C17"),
                if (highlighted) Pal.GOLD else Pal.BORDER, if (highlighted) 1.6f else 1.1f,
            )
            setPadding(ctx.dp(10f), ctx.dp(10f), ctx.dp(12f), ctx.dp(10f))
            alpha = if (enabled) 1f else 0.55f
        }
        preview?.let {
            val frame = FrameLayout(ctx).apply { background = panelBg(ctx, 12f, Color.parseColor("#15110E"), Color.parseColor("#0D0B09"), Pal.BORDER, 1f) }
            frame.addView(it, FrameLayout.LayoutParams(ctx.dp(48f), ctx.dp(48f), Gravity.CENTER))
            root.addView(frame, LinearLayout.LayoutParams(ctx.dp(56f), ctx.dp(56f)).apply { rightMargin = ctx.dp(12f) })
        }
        val col = column(ctx)
        col.addView(text(ctx, title, 15.5f, Pal.TEXT, bold = true).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END })
        desc?.takeIf { it.isNotEmpty() }?.let {
            val t = text(ctx, it, 12.5f, Pal.DIM).apply { setPadding(0, ctx.dp(2f), 0, 0) }
            col.addView(t)
            // Lange Erklärungen zeigen erst zwei Zeilen; wer es wissen will, tippt auf „mehr“.
            if (brief && it.length > LONG_TEXT && !highlighted) {
                t.maxLines = 2; t.ellipsize = TextUtils.TruncateAt.END
                col.addView(text(ctx, de.taymaerz.abyssal.core.tr("mehr …", "more …"), 11.5f, Pal.GOLD).apply {
                    setPadding(0, ctx.dp(4f), ctx.dp(24f), ctx.dp(4f))
                    setOnClickListener { Sfx.ui(Sfx.S.TAB); t.maxLines = Int.MAX_VALUE; visibility = View.GONE }
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
        }
        if (highlighted) root.tag = HIGHLIGHT
        if (costs.isNotEmpty()) col.addView(row(ctx, *costs.toTypedArray()).apply { setPadding(0, ctx.dp(6f), 0, 0) })
        root.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        state?.let {
            // Ein breiter Zustand ließe dem Titel kaum Platz: Dann steht er unter dem Text.
            it.measure(0, 0)
            if (it.measuredWidth > ctx.resources.displayMetrics.widthPixels * 0.3f) col.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(6f) })
            else root.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = ctx.dp(8f) })
        }
        if (onClick != null) {
            pressFeedback(root)
            root.setOnClickListener { if (sound) Sfx.ui(if (enabled) Sfx.S.SELECT else Sfx.S.DENY); onClick() }
        }
        root.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = ctx.dp(8f) }
        return root
    }

    /** Reiter; viele passen nicht nebeneinander, dann stehen sie in zwei Reihen. */
    fun segmentedRows(ctx: Context, names: List<String>, selected: Int, onPick: (Int) -> Unit) = column(ctx).apply {
        val per = if (names.size > 5) (names.size + 1) / 2 else names.size.coerceAtLeast(1)
        names.chunked(per).forEachIndexed { r, part ->
            addView(segmented(ctx, part, selected - r * per) { onPick(it + r * per) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    fun segmented(ctx: Context, options: List<String>, selected: Int, onPick: (Int) -> Unit) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        background = panelBg(ctx, 12f, Color.parseColor("#1F1A16"), Color.parseColor("#181410"), Pal.BORDER, 1f)
        setPadding(ctx.dp(3f), ctx.dp(3f), ctx.dp(3f), ctx.dp(3f))
        options.forEachIndexed { i, o ->
            val on = i == selected
            val t = text(ctx, o, 13f, if (on) Color.parseColor("#2A1406") else Pal.DIM, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(ctx.dp(6f), ctx.dp(9f), ctx.dp(6f), ctx.dp(9f))
                if (on) background = panelBg(ctx, 10f, Color.parseColor("#C8902F"), Color.parseColor("#C8902F"), Color.parseColor("#F0C868"), 1f)
                setOnClickListener { Sfx.ui(Sfx.S.TAB); onPick(i) }
                if (!on) Ui.pressFeedback(this)
            }
            addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }
}

/** Text, der sich etwas verkleinert, statt ein Wort mittendrin umzubrechen (schmale Handys, große Systemschrift). */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class FitText(context: Context) : TextView(context) {
    private var base = 0f
    private var fitting = false

    override fun setTextSize(unit: Int, size: Float) { super.setTextSize(unit, size); if (!fitting) base = textSize }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = MeasureSpec.getSize(widthMeasureSpec) - compoundPaddingLeft - compoundPaddingRight
        if (base > 0f && room > 0 && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val p = android.text.TextPaint(paint).apply { textSize = base }
            val widest = text.split(' ', '\n').maxOfOrNull { p.measureText(it) } ?: 0f
            val size = if (widest <= room) base else (base * (room - 1) * 0.95f / widest).coerceAtLeast(base * 0.5f)
            if (kotlin.math.abs(size - textSize) > 0.2f) { fitting = true; setTextSize(TypedValue.COMPLEX_UNIT_PX, size); fitting = false }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

/**
 * Ein Menü als Blatt, das von unten hereingleitet. Dunkelt das Spielfeld ab, schließt bei Tipp daneben.
 */
@SuppressLint("ViewConstructor")
class Sheet(context: Context, private val host: FrameLayout, private val bottomInset: Int, private val onClosed: () -> Unit) : FrameLayout(context) {
    val content: LinearLayout = Ui.column(context)
    private val panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val header = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val tabs = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    private val scroll = ScrollView(context)
    var closed = false
        private set
    /** Wahr nur beim ersten Füllen, nicht bei Aktualisierungen. */
    var isNew = true
    /** Lange Seiten zeigen ihre Abschnitte zugeklappt. */
    var folding = false
    /** Überschrift des Blatts ohne Zahlen: Schlüssel für gemerkte Abschnitte. */
    var page = ""
        private set

    init {
        setBackgroundColor(Color.argb(160, 6, 4, 2))
        isClickable = true
        setOnClickListener { close() }
        panel.background = PixelFrameDrawable(Pal.PANEL2, Pal.BORDER_HI)
        panel.isClickable = true
        panel.setPadding(context.dp(16f), context.dp(8f), context.dp(16f), bottomInset + context.dp(12f))
        // Griff
        panel.addView(View(context).apply {
            background = Ui.panelBg(context, 3f, Pal.BORDER_HI, Pal.BORDER_HI, Pal.BORDER_HI, 0f)
        }, LinearLayout.LayoutParams(context.dp(40f), context.dp(4f)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = context.dp(8f) })
        panel.addView(header)
        panel.addView(tabs, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(8f) })
        scroll.addView(content)
        scroll.isVerticalScrollBarEnabled = false
        panel.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(8f) })
        addView(panel, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = MeasureSpec.getSize(heightMeasureSpec)
        (panel.layoutParams as LayoutParams).height = ViewGroup.LayoutParams.WRAP_CONTENT
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val max = (h * 0.82f).toInt()
        if (panel.measuredHeight > max) {
            (panel.layoutParams as LayoutParams).height = max
            (scroll.layoutParams as LinearLayout.LayoutParams).apply { height = 0; weight = 1f }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    fun header(icon: Icon, title: String, subtitle: String?) {
        page = title.filterNot { it.isDigit() }
        header.removeAllViews()
        header.addView(IconView(context, icon), LinearLayout.LayoutParams(context.dp(34f), context.dp(34f)).apply { rightMargin = context.dp(10f) })
        val col = Ui.column(context)
        col.addView(Ui.text(context, title, 21f, Pal.GOLD, serif = true))
        subtitle?.let { col.addView(Ui.text(context, it, 12.5f, Pal.DIM)) }
        header.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(IconView(context, Icon.CLOSE, Pal.DIM).apply {
            setPadding(context.dp(6f), context.dp(6f), context.dp(6f), context.dp(6f))
            setOnClickListener { close() }
        }, LinearLayout.LayoutParams(context.dp(30f), context.dp(30f)))
    }

    fun setTabs(names: List<String>, selected: Int, onPick: (Int) -> Unit) {
        tabs.removeAllViews()
        tabs.addView(Ui.segmentedRows(context, names, selected, onPick), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun show() {
        host.addView(this, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        alpha = 0f
        animate().alpha(1f).setDuration(160).start()
        panel.translationY = context.dpf(400f)
        panel.animate().translationY(0f).setDuration(260).setInterpolator(DecelerateInterpolator(2f)).start()
        Sfx.ui(Sfx.S.OPEN)
        staggerIn(120L)
    }

    fun close() {
        if (closed) return
        closed = true
        Sfx.ui(Sfx.S.CLOSE)
        panel.animate().translationY(panel.height.toFloat()).setDuration(180).start()
        animate().alpha(0f).setDuration(180).withEndAction { host.removeView(this); onClosed() }.start()
    }

    fun scrollToTop() = scroll.scrollTo(0, 0)

    /** Einträge rutschen nacheinander in Pixelschritten herein. */
    fun staggerIn(delay: Long = 0L) {
        for (i in 0 until minOf(content.childCount, 12)) {
            val v = content.getChildAt(i)
            v.alpha = 0f; v.translationY = Px.u * 4
            v.animate().alpha(1f).translationY(0f).setStartDelay(delay + i * 35L).setDuration(140)
                .setUpdateListener { _ -> v.translationY = kotlin.math.floor(v.translationY / Px.u) * Px.u }.start()
        }
    }
}
