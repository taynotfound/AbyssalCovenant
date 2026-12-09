package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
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
 * Zeichnet die drei Phasen der Dorfkrieg-Oberfläche (Aufbau, Einheitenwahl, Zug) mit nativer Grafik.
 * So fällt ein leerer oder kaputter Bildschirm sofort auf – ohne Gerät.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VillageWarPopupTest {

    @Test
    fun allPhasesRender() {
        val ctx = RuntimeEnvironment.getApplication()
        Settings.load(ctx.getSharedPreferences("abyssal-war-shots", Context.MODE_PRIVATE))
        Music.enabled = false
        Sfx.enabled = false
        Lang.english = false
        Pal.init(ctx)
        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        val h = (dm.heightPixels * 0.9f).toInt()
        assertTrue("Anzeige zu klein: ${w}x$h", w > 200 && h > 400)

        val out = File("../docs/screenshots").apply { mkdirs() }
        val popup = VillageWarPopup(ctx) {}
        shot(popup, w, h, File(out, "villagewar.png"), "Aufbau")

        popup.prepareForTest(12)
        shot(popup, w, h, File(out, "villagewar-choose.png"), "Einheitenwahl")

        popup.prepareForTest(6, withUnits = true, ai = 3)
        shot(popup, w, h, File(out, "villagewar-play.png"), "Zug")

        // Online-Lobby: Code, Gastgeber, ein Mitspieler, ein KI-Sitz, ein freier Sitz.
        val lobby = VillageWarPopup(ctx) {}
        lobby.prepareLobbyForTest(Online.Room("K7QMX", 1L, false, listOf(
            Online.Seat(0, "Tay", ai = false, taken = true),
            Online.Seat(1, "Mia", ai = false, taken = true),
            Online.Seat(2, "KI", ai = true, taken = false),
            Online.Seat(3, "", ai = false, taken = false),
        ), 0, 0, emptyList()), seat = 0)
        shot(lobby, w, h, File(out, "villagewar-online.png"), "Online-Lobby")

        // Das Titelbild mit dem neuen Knopf für den Mehrspielermodus.
        val title = TitleView(ctx, object : TitleView.Listener {
            override fun onTitleButton(id: String) {}
            override fun onStoryDone() {}
        })
        title.scene = TitleView.Scene.Title(false)
        // Titel und Knöpfe rutschen ein – kurz warten, sonst fotografieren wir das erste Bild der Animation.
        Thread.sleep(1200)
        shot(title, w, h, File(out, "title.png"), "Titel")
    }

    private fun shot(view: View, w: Int, h: Int, file: File, label: String) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val colors = HashSet<Int>()
        for (y in 0 until h step 9) for (x in 0 until w step 9) colors += bmp.getPixel(x, y)
        bmp.recycle()
        assertTrue("$label: ${file.name} ist fast einfarbig (${colors.size} Farben)", colors.size > 20)
        assertTrue("$label: ${file.name} ist leer", file.length() > 8_000)
        println("Screenshot: ${file.absolutePath} (${file.length()} Bytes, $label)")
    }
}
