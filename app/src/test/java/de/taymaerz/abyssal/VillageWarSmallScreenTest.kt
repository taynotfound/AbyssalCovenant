package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.Lang
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Englisch auf einem kleinen Gerät (320 × 568 dp): Nichts darf über den Rand laufen. Prüft jeden
 * Text der Einrichtung, der Lobby und eines Zuges darauf, dass er in seine Breite passt.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h568dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VillageWarSmallScreenTest {

    @Test
    fun englishFitsOnASmallPhone() {
        val ctx = RuntimeEnvironment.getApplication()
        Settings.load(ctx.getSharedPreferences("abyssal-small", Context.MODE_PRIVATE))
        Music.enabled = false
        Sfx.enabled = false
        Lang.english = true
        Pal.init(ctx)
        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val out = File("../docs/screenshots").apply { mkdirs() }

        val setup = VillageWarPopup(ctx) {}
        check(setup, w, h, "setup")
        shot(setup, w, h, File(out, "villagewar-small-en.png"))

        val play = VillageWarPopup(ctx) {}
        play.prepareForTest(12, withUnits = true, ai = 6)
        check(play, w, h, "play")

        val lobby = VillageWarPopup(ctx) {}
        lobby.prepareLobbyForTest(Online.Room("K7QMX", 1L, false, (0 until 12).map { Online.Seat(it, "Player$it", it % 3 == 0 && it > 0, it % 2 == 0) }, 0, 0, emptyList(), rules = "powers=1,pacts=1,ring=1,ai=2", turnSeconds = 86400, public = true), seat = 0)
        check(lobby, w, h, "lobby")
        Lang.english = false
    }

    private fun check(v: View, w: Int, h: Int, label: String) {
        // Sehr hoch messen, damit der ganze Inhalt der ScrollView ausgelegt wird.
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val problems = mutableListOf<String>()
        walk(v) { t ->
            val layout = t.layout ?: return@walk
            // Einzeilige Knöpfe: Text muss in die Breite passen.
            if (t.maxLines == 1 || t.lineCount == 1) {
                val need = layout.getLineWidth(0)
                val have = t.width - t.paddingLeft - t.paddingRight
                if (have > 0 && need > have + 1) problems += "„${t.text}“ braucht ${need.toInt()} px, hat $have px"
            }
            // Kein Wort darf mitten im Wort umbrechen (zu schmale Spalte).
            val text = t.text
            for (line in 0 until t.lineCount - 1) {
                val end = layout.getLineEnd(line)
                if (end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()) {
                    problems += "„$text“ bricht mitten im Wort um"
                    break
                }
            }
        }
        assertTrue("$label: ${problems.joinToString("; ")}", problems.isEmpty())
    }

    private fun walk(v: View, f: (TextView) -> Unit) {
        if (v is TextView && v !is android.widget.EditText && v.text.isNotBlank()) f(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), f)
    }

    private fun shot(view: View, w: Int, h: Int, file: File) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }
}
