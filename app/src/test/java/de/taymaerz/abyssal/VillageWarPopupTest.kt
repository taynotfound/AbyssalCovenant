package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.VillageWar
import de.taymaerz.abyssal.core.VillageWarAi
import org.junit.Assert.assertEquals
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

    /**
     * Züge für KI-Sitze und Säumige rechnet das Gerät selbst: Ein gefälschter Zug ändert nichts, und mit ehrlichen
     * Zügen kommt derselbe Krieg heraus wie in einer älteren App, die sie wörtlich nachspielt.
     */
    @Test
    fun forgedAiMovesAreReplacedByTheRealOnes() {
        val ctx = RuntimeEnvironment.getApplication()
        Settings.load(ctx.getSharedPreferences("abyssal-war-ai", Context.MODE_PRIVATE))
        Music.enabled = false
        Sfx.enabled = false
        Pal.init(ctx)
        val rules = VillageWar.Rules(ai = VillageWar.AiLevel.EASY) // die leichte KI würfelt, auch nach der Länge des Logs
        val honest = VillageWar(77L, rules).also { it.start(4) }
        val real = mutableListOf<Online.MoveEntry>()
        while (!honest.over && real.size < 400) {
            val seat = honest.turn
            val move = VillageWarAi.decide(honest)!!
            // Sitz 0 zieht selbst, Sitz 1 verschläft jeden Zug, 2 und 3 sind KI. Der Hinweis zählt im Log mit.
            if (seat == 1) honest.log += "Zeit abgelaufen"
            honest.play(seat, move)
            real += Online.MoveEntry(seat, move.encode(), timeout = seat == 1, ai = seat >= 2)
        }
        assertTrue(honest.over)
        val forged = real.map { if (it.ai || it.timeout) it.copy(move = "attack:0") else it }
        for (moves in listOf(real, forged)) {
            val popup = VillageWarPopup(ctx) {}
            val seats = List(4) { Online.Seat(it, "S$it", it >= 2, it < 2) }
            val room = Online.Room("K7QMX", 77L, true, seats, 0, moves.size, moves, rules = rules.encode())
            VillageWarPopup::class.java.getDeclaredMethod("onRoom", Online.Room::class.java).apply { isAccessible = true }.invoke(popup, room)
            assertEquals(honest.log.size, popup.war.log.size)
            assertEquals(honest.winner?.player, popup.war.winner?.player)
            assertEquals(honest.villages.map { v -> v.gold to v.warriors.map { it.hp } }, popup.war.villages.map { v -> v.gold to v.warriors.map { it.hp } })
        }
    }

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

        // Razzia mit Animation (Standbild am Ende), Bündnisse, Ring, Fraktionskräfte.
        val raid = VillageWarPopup(ctx) {}
        raid.prepareForTest(5, withUnits = true, rules = de.taymaerz.abyssal.core.VillageWar.Rules(ring = true))
        raid.playForTest(de.taymaerz.abyssal.core.VillageWar.Move.Pact(2))
        raid.playForTest(de.taymaerz.abyssal.core.VillageWar.Move.Attack(2))
        shot(raid, w, h, File(out, "villagewar-raid.png"), "Razzia")

        // Online-Zug mit Chat und Zugzeit.
        val chat = VillageWarPopup(ctx) {}
        chat.prepareOnlineGameForTest(4, seat = 0, lines = listOf(
            Online.ChatLine(1, "Mia", "Gnade!"), Online.ChatLine(0, "Tay", "Niemals."), Online.ChatLine(2, "Rolf", "Verräter!"),
        ), secondsLeft = 222)
        shot(chat, w, h, File(out, "villagewar-chat.png"), "Online-Zug")

        val browse = VillageWarPopup(ctx) {}
        browse.prepareBrowseForTest(listOf(
            Online.Listing("K7QMX", "Tays Krieg", false, 6, 3, 3, 300, "powers=1,pacts=1,ring=1,ai=2"),
            Online.Listing("Q2WER", "Fernpartie", true, 4, 0, 2, 86400, "powers=1,pacts=0,ring=0,ai=1"),
        ))
        shot(browse, w, h, File(out, "villagewar-browse.png"), "Offene Räume")

        val ranks = VillageWarPopup(ctx) {}
        ranks.prepareRanksForTest(listOf(Online.Rank("Mia", 1062, 9, 5), Online.Rank("Tay", 1031, 9, 3), Online.Rank("Rolf", 977, 4, 0)))
        shot(ranks, w, h, File(out, "villagewar-ranks.png"), "Rangliste")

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
