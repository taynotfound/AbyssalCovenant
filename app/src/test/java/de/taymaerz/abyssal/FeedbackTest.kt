package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Feedback-Box: Knopf über allem, Formular, Warteschlange und Versand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackTest {

    private val prefs get() = RuntimeEnvironment.getApplication().getSharedPreferences("feedback-test", 0)

    private fun <T : View> find(v: View, type: Class<T>): T? {
        if (type.isInstance(v)) return type.cast(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), type)?.let { return it }
        return null
    }

    private fun button(v: View, label: String): View? {
        if (v is TextView && v.text.toString() == label && v.hasOnClickListeners()) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) button(v.getChildAt(i), label)?.let { return it }
        return null
    }

    private fun tap(v: View, x: Float, y: Float, toY: Float = y) {
        fun send(action: Int, py: Float) = MotionEvent.obtain(0, 0, action, x, py, 0).let { v.dispatchTouchEvent(it); it.recycle() }
        send(MotionEvent.ACTION_DOWN, y)
        if (toY != y) send(MotionEvent.ACTION_MOVE, toY)
        send(MotionEvent.ACTION_UP, toY)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }

    private fun shot(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        FileOutputStream(File("../docs/screenshots/$name").apply { parentFile!!.mkdirs() }).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun buttonStaysOnTopAndOpensTheForm() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val root = a.root
        val w = 1233; val h = 2673
        fun layout() {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
        }
        layout()
        val b = find(root, FeedbackButton::class.java)!!
        assertEquals(FeedbackButton.IDLE, b.alpha, 0.01f)
        shot(root, "feedback-button.png")

        // Auch über einem später geöffneten Blatt trifft der Tipp den Knopf.
        a.screens.settings()
        layout()
        tap(root, b.x + b.width / 2, b.y + b.height / 2)
        val popup = find(root, FeedbackPopup::class.java)
        assertNotNull("Formular öffnet sich", popup)
        assertTrue("Einstellungen bleiben offen", a.sheet != null)
        layout()

        // Leer senden geht nicht.
        button(popup!!, "Senden")!!.performClick()
        assertNotNull(find(root, FeedbackPopup::class.java))
        assertTrue(Feedback.queue(a.prefs).isEmpty())
        @Suppress("DEPRECATION")
        a.onBackPressed()
        assertNull(find(root, FeedbackPopup::class.java))
        assertTrue("Zurück schließt nur das Formular", a.sheet != null)
        a.sheet?.close()

        // Ziehen verschiebt, ohne zu öffnen.
        val before = b.y
        tap(root, b.x + b.width / 2, b.y + b.height / 2, b.y + 600f)
        assertTrue(b.y > before + 300f)
        assertNull(find(root, FeedbackPopup::class.java))
        assertTrue(a.prefs.contains("feedbackY"))

        a.showFeedback()
        val filled = find(root, FeedbackPopup::class.java)!!
        filled.fillForTest("Bitte mehr Rätsel in den Ruinen!")
        layout()
        shot(root, "feedback.png")
    }

    @Test
    fun queueSurvivesFailureAndIsSentOnce() {
        val p = prefs
        val got = mutableListOf<JSONObject>()
        var status = 404
        // Kleinster HTTP-Server: eine Anfrage je Verbindung.
        val http = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!http.isClosed) runCatching {
                http.accept().use { c ->
                    val r = c.getInputStream().buffered()
                    fun line() = buildString { while (true) { val ch = r.read(); if (ch < 0 || ch == 10) break; if (ch != 13) append(ch.toChar()) } }
                    var length = 0
                    while (true) {
                        val l = line()
                        if (l.isEmpty()) break
                        if (l.startsWith("Content-Length:", true)) length = l.substringAfter(':').trim().toInt()
                    }
                    val body = String(ByteArray(length) { r.read().toByte() })
                    if (status == 200) got += JSONObject(body)
                    c.getOutputStream().write("HTTP/1.1 $status X\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}".toByteArray())
                }
            }
        }
        try {
            val server = "http://127.0.0.1:${http.localPort}"
            assertTrue(Feedback.enqueue(p, Feedback.entry(Feedback.Kind.IDEA, " Rätsel ", "David", "")))
            assertTrue(Feedback.enqueue(p, Feedback.entry(Feedback.Kind.BUG, "Absturz", "", "")))
            // Alter Server ohne Feedback und kein Netz: nichts geht verloren.
            assertTrue(Feedback.sendAll(server, Feedback.queue(p)).isEmpty())
            assertTrue(Feedback.sendAll("http://127.0.0.1:1", Feedback.queue(p)).isEmpty())
            status = 200
            var result: Boolean? = null
            Feedback.flush(p, server) { result = it }
            repeat(200) { if (result == null) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
            assertEquals(true, result)
            assertEquals(listOf("Rätsel", "Absturz"), got.map { it.getString("text") })
            assertEquals("idea", got[0].getString("kind"))
            assertFalse(got[0].getString("id") == got[1].getString("id"))
            assertTrue(Feedback.queue(p).isEmpty())
        } finally { http.close() }
    }
}
