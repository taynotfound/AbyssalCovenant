package de.taymaerz.abyssal

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import de.taymaerz.abyssal.core.tr
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

/**
 * Die Feedback-Box: Einträge gehen an den Raumserver, der sie an Discord weiterreicht. Die Discord-Adresse
 * kennt nur der Server – in der App könnte sie jeder auslesen. Ohne Netz warten Einträge auf dem Gerät.
 */
object Feedback {
    enum class Kind(val id: String) {
        IDEA("idea"), BUG("bug"), BALANCE("balance"), PRAISE("praise");

        val label get() = when (this) {
            IDEA -> tr("Idee", "Idea")
            BUG -> tr("Fehler", "Bug")
            BALANCE -> "Balance"
            PRAISE -> tr("Lob", "Praise")
        }
    }

    const val MAX_TEXT = 1500
    const val MIN_TEXT = 3
    private const val MAX_WAITING = 50
    private const val KEY = "feedbackQueue"
    private val main = Handler(Looper.getMainLooper())
    private var sending = false

    fun entry(kind: Kind, text: String, name: String, info: String): JSONObject = JSONObject()
        .put("id", UUID.randomUUID().toString()).put("kind", kind.id).put("text", text.trim().take(MAX_TEXT))
        .put("name", name.trim()).put("info", info)

    internal fun queue(prefs: SharedPreferences): List<JSONObject> = runCatching {
        val a = JSONArray(prefs.getString(KEY, null) ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }
    }.getOrDefault(emptyList())

    private fun store(prefs: SharedPreferences, list: List<JSONObject>) =
        prefs.edit().putString(KEY, JSONArray(list).toString()).apply()

    /** Falsch, wenn schon zu viele Einträge auf Netz warten. */
    fun enqueue(prefs: SharedPreferences, e: JSONObject): Boolean {
        val q = queue(prefs)
        if (q.size >= MAX_WAITING) return false
        store(prefs, q + e)
        return true
    }

    /** Schickt alles Wartende. [done] meldet auf dem Hauptthread, ob die Warteschlange danach leer ist. */
    fun flush(prefs: SharedPreferences, server: String = Online.DEFAULT_SERVER, done: (Boolean) -> Unit = {}) {
        val list = queue(prefs)
        if (list.isEmpty()) return done(true)
        if (sending) return done(false)
        sending = true
        Thread {
            val gone = sendAll(server, list)
            main.post {
                sending = false
                val rest = queue(prefs).filter { it.optString("id") !in gone }
                store(prefs, rest)
                done(rest.isEmpty())
            }
        }.apply { isDaemon = true }.start()
    }

    /** Synchron; liefert die Kennungen, die erledigt sind (angenommen oder endgültig abgelehnt). */
    internal fun sendAll(server: String, list: List<JSONObject>): Set<String> {
        val gone = mutableSetOf<String>()
        for (e in list) {
            try {
                Online.request(server, "POST", "/feedback", e)
                gone += e.optString("id")
            } catch (f: Online.Failure) {
                // 400 wird nie besser; alles andere (alter Server, voll, gebremst) später noch einmal.
                if (f.status != 400) break
                gone += e.optString("id")
            } catch (x: Exception) {
                break
            }
        }
        return gone
    }
}

/**
 * Der halb durchsichtige Knopf am rechten Rand, immer über allem. Tippen öffnet die Feedback-Box,
 * senkrecht ziehen schiebt ihn aus dem Weg; die Höhe wird gemerkt.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class FeedbackButton(context: Context, private val prefs: SharedPreferences, onOpen: () -> Unit) : FrameLayout(context) {
    var insetTop = 0
    var insetBottom = 0
    private var frac = prefs.getFloat("feedbackY", 0.36f)
    private var downY = 0f
    private var startY = 0f
    private var dragging = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    init {
        val face = FrameLayout(context).apply { background = Ui.panelBg(context, 9f, Pal.PANEL, Pal.PANEL2, Pal.GOLD, 1f) }
        face.addView(IconView(context, Icon.BOOK), LayoutParams(context.dp(22f), context.dp(22f), Gravity.CENTER))
        addView(face, LayoutParams(context.dp(34f), context.dp(38f), Gravity.END or Gravity.CENTER_VERTICAL))
        alpha = IDLE
        // Über später geöffneten Blättern und Pop-ups zeichnen, ohne Schatten.
        translationZ = context.dpf(8f)
        outlineProvider = null
        isClickable = true
        languageChanged()
        setOnClickListener { Sfx.ui(Sfx.S.CLICK); it.buzz(android.view.HapticFeedbackConstants.VIRTUAL_KEY); onOpen() }
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; startY = y; dragging = false; alpha = 1f }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawY - downY) > slop) dragging = true
                    if (dragging) moveTo(startY + e.rawY - downY)
                }
                MotionEvent.ACTION_UP -> {
                    alpha = IDLE
                    if (dragging) prefs.edit().putFloat("feedbackY", frac).apply() else performClick()
                }
                MotionEvent.ACTION_CANCEL -> alpha = IDLE
            }
            true
        }
    }

    /** Bei offenem Menü ragt nur ein Streifen herein: Er verdeckt keinen Text und bleibt antippbar. */
    var tucked = false
        set(v) { field = v; translationX = if (v) context.dpf(25f) else 0f }

    fun languageChanged() { contentDescription = tr("Feedback geben", "Give feedback") }

    private fun range(): Pair<Float, Float> {
        val h = (parent as? View)?.height ?: 0
        val min = insetTop.toFloat()
        return min to (h - insetBottom - height).toFloat().coerceAtLeast(min)
    }

    private fun moveTo(target: Float) {
        val (min, max) = range()
        y = target.coerceIn(min, max)
        if (max > min) frac = (y - min) / (max - min)
    }

    /** Setzt den Knopf auf die gemerkte Höhe (nach Layout und neuen Rändern). */
    fun place() {
        val (min, max) = range()
        y = min + (max - min) * frac.coerceIn(0f, 1f)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!dragging) place()
    }

    companion object { const val IDLE = 0.5f }
}

/** Das Formular: Art, Text, Name und auf Wunsch technische Angaben, die vorher sichtbar sind. */
@SuppressLint("ViewConstructor")
class FeedbackPopup(
    context: Context,
    name: String,
    private val info: String,
    private val onSend: (Feedback.Kind, String, String, String) -> Unit,
    private val onClose: () -> Unit,
) : FrameLayout(context) {
    private var kind = Feedback.Kind.IDEA
    private var withInfo = true
    private val kinds = FrameLayout(context)
    private val infoSlot = FrameLayout(context)
    private val textField = field("", tr("Was sollen wir ändern, bauen oder behalten?", "What should we change, build or keep?"), Feedback.MAX_TEXT, multi = true)
    private val nameField = field(name, tr("Name (freiwillig)", "Name (optional)"), 20, multi = false)
    private val warning = Ui.text(context, "", 12f, Pal.DANGER).apply { visibility = View.GONE }

    init {
        setBackgroundColor(Color.argb(205, 6, 4, 2))
        // Kein Schließen bei Tipp daneben: sonst wäre ein langer Text versehentlich weg.
        isClickable = true
        translationZ = context.dpf(16f) // über dem Feedback-Knopf
        outlineProvider = null

        val card = Ui.column(context).apply {
            background = Ui.panelBg(context, 14f, Pal.PANEL, Pal.PANEL2, Pal.GOLD, 1.6f)
            setPadding(context.dp(16f), context.dp(14f), context.dp(16f), context.dp(14f))
        }
        fun add(v: View, top: Float) = card.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(top) })
        add(Ui.text(context, "Feedback", 19f, Pal.GOLD, serif = true), 0f)
        add(Ui.text(context, tr("Geht direkt an die Entwickler.", "Goes straight to the developers."), 12.5f, Pal.DIM), 2f)
        add(kinds, 10f)
        add(textField, 10f)
        add(warning, 4f)
        add(nameField, 8f)
        add(infoSlot, 8f)
        val buttons = Ui.row(context)
        fun half(v: View, left: Float) = buttons.addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = context.dp(left) })
        half(Ui.button(context, tr("Abbrechen", "Cancel"), primary = false) { close() }, 0f)
        half(Ui.button(context, tr("Senden", "Send")) { submit() }, 8f)
        add(buttons, 10f)
        showKinds()
        showInfo()

        val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false; addView(card) }
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            leftMargin = context.dp(16f); rightMargin = context.dp(16f)
        })
        // Die Tastatur schiebt das Formular nach oben, statt es zu verdecken.
        setOnApplyWindowInsetsListener { _, ins ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                setPadding(0, i.top, 0, i.bottom)
            } else {
                @Suppress("DEPRECATION")
                setPadding(0, ins.systemWindowInsetTop, 0, ins.systemWindowInsetBottom)
            }
            ins
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    private fun showKinds() {
        kinds.removeAllViews()
        kinds.addView(Ui.segmented(context, Feedback.Kind.entries.map { it.label }, kind.ordinal) { kind = Feedback.Kind.entries[it]; showKinds() })
    }

    private fun showInfo() {
        infoSlot.removeAllViews()
        val state = Ui.chip(context, if (withInfo) tr("an", "on") else tr("aus", "off"), if (withInfo) Pal.GOOD else Pal.MUTED)
        infoSlot.addView(Ui.card(context, null, tr("Angaben mitschicken", "Include details"), info, state = state, sound = false) {
            withInfo = !withInfo
            Sfx.ui(if (withInfo) Sfx.S.TOGGLE_ON else Sfx.S.TOGGLE_OFF)
            showInfo()
        })
    }

    private fun submit() {
        val text = textField.text.toString().trim()
        if (text.length < Feedback.MIN_TEXT) {
            warning.text = tr("Schreib uns bitte erst etwas.", "Please write something first.")
            warning.visibility = View.VISIBLE
            return
        }
        hideKeyboard()
        onSend(kind, text, nameField.text.toString().trim(), if (withInfo) info else "")
    }

    fun close() { hideKeyboard(); onClose() }

    private fun hideKeyboard() {
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(windowToken, 0)
    }

    /** Nur für Tests und Bildschirmfotos. */
    internal fun fillForTest(text: String) = textField.setText(text)

    private fun field(value: String, hintText: String, max: Int, multi: Boolean) = EditText(context).apply {
        inputType = InputType.TYPE_CLASS_TEXT or
            if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES else InputType.TYPE_TEXT_FLAG_CAP_WORDS
        filters = arrayOf(InputFilter.LengthFilter(max))
        setText(value)
        hint = hintText
        if (multi) { minLines = 4; maxLines = 8; gravity = Gravity.TOP }
        setTextColor(Pal.TEXT); setHintTextColor(Pal.MUTED); typeface = Pal.SANS
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * Pal.textScale)
        background = Ui.panelBg(context, 10f, Color.parseColor("#1F1A16"), Color.parseColor("#181410"), Pal.BORDER, 1f)
        setPadding(context.dp(12f), context.dp(10f), context.dp(12f), context.dp(10f))
    }
}
