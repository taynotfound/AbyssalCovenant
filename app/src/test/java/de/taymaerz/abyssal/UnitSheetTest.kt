package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.rosterOf
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Alle Einheiten aller Völker auf einen Blick. Ausgabe: `app/build/unit-sheet`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnitSheetTest {
    @Test
    fun sheet() {
        val dir = File("build/unit-sheet").apply { mkdirs() }; val p = android.graphics.Paint().apply { isFilterBitmap = false }
        for ((n, part) in Faction.entries.chunked(10).withIndex()) {
            val b = Bitmap.createBitmap(7 * 100, part.size * 84, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF4A4038.toInt())
            for ((y, f) in part.withIndex()) for ((x, u) in rosterOf(f).withIndex())
                c.drawBitmap(Sprites.get(bodySpriteName(u)), null, RectF(x * 100f + 10, y * 84f + 2, x * 100f + 90, y * 84f + 82), p)
            File(dir, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(File(dir, "0.png").exists())
    }

    /** Vorher und nachher nebeneinander, dazu die Lichtwacht. */
    @Test
    fun fineArt() {
        val dir = File("build/unit-sheet").apply { mkdirs() }; val p = android.graphics.Paint().apply { isFilterBitmap = false }
        val heroes = listOf("knappe", "bogen", "schild", "priest", "paladin", "aldric", "sprenger", "banner", "imp", "imp_w1")
        for ((n, part) in Faction.entries.chunked(8).withIndex()) {
            val rows = part.map { f -> rosterOf(f).map { bodySpriteName(it) } } + (if (n == 0) listOf(heroes.take(7), heroes.drop(7)) else emptyList())
            val b = Bitmap.createBitmap(7 * 140, rows.size * 132, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF4A4038.toInt())
            for ((y, r) in rows.withIndex()) for ((x, u) in r.withIndex()) c.drawBitmap(Sprites.fine(Sprites.get(u)), null, RectF(x * 140f + 6, y * 132f + 2, x * 140f + 134, y * 132f + 130), p)
            File(dir, "fein$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val a = Sprites.get("knappe"); assertTrue(Sprites.fine(a).width == a.width * 2)
    }

    @Test
    fun choicePicturesDifferAndEveryUnitHasItsOwnShape() {
        val faces = Faction.entries.map { f -> factionFaces(f).also { assertTrue(f.name, it.toSet().size == 3) }.map { bodySpriteName(it) } }
        assertTrue(faces.map { it.first() }.toSet().size == faces.size)
        // Ohne eigenes Bild trüge eine Einheit die Standardgestalt ihrer Rolle.
        val twins = Faction.entries.flatMap { rosterOf(it) }.groupBy { plainSpriteName(it) }.filter { it.value.size > 1 }
        assertTrue("teilen sich ein Bild: $twins", twins.isEmpty())
    }

    @Test
    fun tricks() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        val r = Renderer(); val n = 7
        val b = Bitmap.createBitmap(n * 96 * 2, 5 * 112, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF4A4038.toInt())
        val looks = listOf(de.taymaerz.abyssal.core.Body.HUHN_KAMPF, de.taymaerz.abyssal.core.Body.DAEMON_HETZER, de.taymaerz.abyssal.core.Body.DAEMON_FEUERFLUEGEL, de.taymaerz.abyssal.core.Body.MAER_KATER, de.taymaerz.abyssal.core.Body.ZWERG_EISEN,
            de.taymaerz.abyssal.core.Body.PFOT_KATZE, de.taymaerz.abyssal.core.Body.PFOT_MENSCH, de.taymaerz.abyssal.core.Body.LIEBE_NYMPHE, de.taymaerz.abyssal.core.Body.LIEBE_SIRENE, de.taymaerz.abyssal.core.Body.MAER_HEXENSCHUETZIN)
        for ((k, tr) in Trick.entries.withIndex()) for (i in 0 until n) {
            val cr = de.taymaerz.abyssal.core.Creature(4000 + k, looks[k]); r.forceGags[cr.id] = tr.name
            c.save(); c.translate((k / 5) * n * 96f + i * 96f + 16, (k % 5) * 112f + 40); c.scale(64f, 64f)
            r.drawCreature(c, cr, 0.5f, 0.5f, 1f, 0.1f + tr.len * i / n); c.restore()
        }
        File("build/unit-sheet").mkdirs(); File("build/unit-sheet/tricks.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun choiceScreens() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        a.game = de.taymaerz.abyssal.core.Game(5)
        fun shot(name: String, scroll: Int = 0) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS)
            val r = a.window.decorView
            fun find(v: android.view.View): android.widget.ScrollView? = if (v is android.widget.ScrollView && v.isShown) v else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
            find(r)?.scrollTo(0, scroll)
            val b = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(b)); File("build/unit-sheet/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        File("build/unit-sheet").mkdirs()
        val p = Profiles.active; val won = de.taymaerz.abyssal.core.Game(6).also { it.buildEvents = 31; it.heroesSlain = 44; it.win(de.taymaerz.abyssal.core.WinKind.SURVIVE) }
        p.skills[de.taymaerz.abyssal.core.PlayerSkill.SCHWIELEN] = 3; Profiles.record(won); Profiles.record(de.taymaerz.abyssal.core.Game(7).also { it.gameOver = true })
        a.titleView.scene = TitleView.Scene.End(true, "Der Berg ist unser", "Alle Wellen sind abgewehrt."); shot("ende"); Thread.sleep(1500); shot("ende"); a.titleView.scene = TitleView.Scene.Title(true); shot("titel")
        for (k in 0..4) { a.screens.profile(k); shot("profil$k") }
        a.game.rewardChoices = de.taymaerz.abyssal.core.WaveReward.entries.take(3); a.screens.choice(a.game.currentChoice()!!); shot("belohnung")
        a.screens.factionChoice(); shot("wahl"); shot("wahl2", 99000)
        a.screens.factionStory(Faction.PFUETZLINGE); shot("story")
    }
}
