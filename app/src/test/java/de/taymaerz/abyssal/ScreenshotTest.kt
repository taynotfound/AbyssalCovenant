package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Effect
import de.taymaerz.abyssal.core.EffectKind
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.TrapType
import org.junit.Assert.assertNull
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
 * Echte Bildschirmfotos ohne Gerät: Robolectric zeichnet das Spielfeld mit nativer Grafik
 * (Skia) in ein Bitmap. Die PNGs landen in `docs/screenshots/` und gehören ins README.
 *
 * Aufruf: `./gradlew :app:testDebugUnitTest --tests '*Screenshot*'`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    private class ShotHost(override val game: Game, private val height: Int) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = height.toFloat()
        override fun highlightTiles(): List<Int> = emptyList()
    }

    @Test
    fun renderScreenshots() {
        val ctx = RuntimeEnvironment.getApplication()
        Settings.load(ctx.getSharedPreferences("abyssal-shots", Context.MODE_PRIVATE))
        Music.enabled = false
        Sfx.enabled = false
        Lang.english = false
        Pal.init(ctx)

        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        // Etwas flacher als ein echtes Telefon, damit im README kein halber Bildschirm Fels steht.
        val h = (dm.heightPixels * 0.72f).toInt()
        assertTrue("Anzeige zu klein: ${w}x$h", w > 200 && h > 400)

        val out = File("../docs/screenshots").apply { mkdirs() }
        val game = scene()
        val view = GameView(ctx, ShotHost(game, h))
        view.paused = true
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)

        shoot(view, w, h, File(out, "base.png"), 12f, 16.2f)
        shoot(view, w, h, File(out, "wave.png"), 12.6f, 5.4f)

        // Die vier sagenhaften Wesen in der Halle: Schein, Funken und Edelstein über dem Kopf
        g_legends(game)
        shoot(view, w, h, File(out, "legends.png"), 12.5f, 15.4f)

        // Das Update-Popup als drittes Bild fürs README
        val release = Updater.Release(
            versionCode = Updater.installed + 42,
            notes = "Neue Fraktionen: bayerische und lateinamerikanische Fabelwesen.\n" +
                "Acht Wellen, drei Siegwege und eine angreifbare Basis mit Reparatur.\n" +
                "Die Figuren atmen, hüpfen und tanzen jetzt im Leerlauf.",
            apkUrl = "https://github.com/taynotfound/AbyssalCovenant/releases/download/latest/abyssal-covenant-poc.apk",
            pageUrl = Updater.PAGE,
        )
        val popup = UpdatePopup(ctx, release, Updater.installed, onDownload = {}, onLater = {})
        popup.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        popup.layout(0, 0, w, h)
        val shot = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        popup.draw(Canvas(shot))
        FileOutputStream(File(out, "update.png")).use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shot.recycle()
        assertTrue("update.png ist leer", File(out, "update.png").length() > 10_000)

        // Kein schwarzes Bild: das PNG muss viele verschiedene Farben enthalten.
        val decoded = BitmapFactory.decodeFile(File(out, "base.png").path)
        assertTrue("base.png lässt sich nicht lesen", decoded != null)
        val colors = HashSet<Int>()
        for (y in 0 until decoded.height step 7) for (x in 0 until decoded.width step 7) colors += decoded.getPixel(x, y)
        assertTrue("Bild ist (fast) einfarbig: ${colors.size} Farben", colors.size > 40)
    }

    private fun shoot(view: GameView, w: Int, h: Int, file: File, fx: Float, fy: Float) {
        view.focus(fx, fy)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        assertTrue("Screenshot ${file.name} fehlt", file.exists())
        assertTrue("Screenshot ${file.name} ist leer (${file.length()} Bytes)", file.length() > 20_000)
        println("Screenshot: ${file.absolutePath} (${file.length()} Bytes, ${w}x$h)")
    }

    /** Eine gut gefüllte Basis: Räume, Bauten, Fallen, Gefolge, Vorbote – und eine Heldenwelle im Gang. */
    private fun scene(): Game {
        val g = Game(20261206L)
        g.chooseFaction(Faction.BUND)
        g.basalt = 4000f; g.gold = 4000f; g.food = 500f; g.essence = 150f
        g.techs += Tech.STOLLENBAU
        g.techs += Tech.FALLENBAU
        g.day = 3
        g.dream = 42f
        g.baseIntegrity = 86f

        // Kammer unter dem Riss freilegen
        for (y in 12..19) for (x in 5..19) if (g.inside(x, y) && g.tiles[g.idx(x, y)] in listOf(Tile.ROCK, Tile.WASSER)) g.tiles[g.idx(x, y)] = Tile.FLOOR

        room(g, 5, 13, 3, 3, RoomType.FARM)
        room(g, 5, 16, 3, 3, RoomType.BRUT)
        room(g, 8, 17, 3, 3, RoomType.WERKSTATT)
        room(g, 15, 17, 3, 3, RoomType.SCHATZ)
        room(g, 8, 12, 3, 3, RoomType.TEMPEL)
        room(g, 15, 12, 3, 3, RoomType.ALTAR)

        g.placeBuilding(11, 16, BuildingType.MAHNMAL)
        g.placeBuilding(12, 16, BuildingType.WACHTURM)
        g.placeBuilding(13, 16, BuildingType.SPORENHALLE)
        g.placeBuilding(14, 16, BuildingType.SCHENKE)

        // Belagerungsspuren fürs Bild: ein angeschlagener Turm (Risse), ein zerschlagenes Mahnmal (Trümmer)
        g.structureHp[g.idx(12, 16)] = 30f
        g.building[g.idx(11, 16)] = -1
        g.structureLost[g.idx(11, 16)] = true

        // Fallen in den Gang vom Tor (x = 12, y 1..6 und die Kurve nach rechts)
        // Die Karte ändert sich (breite Gänge, Biome): freie Gangfelder in der Nähe suchen statt fester Stellen.
        val free = (0 until g.tiles.size).filter { i -> g.tiles[i] == Tile.FLOOR && g.room[i] < 0 && g.building[i] < 0 && g.trap[i] < 0 }
            .sortedBy { i -> val dx = i % g.W - 12; val dy = i / g.W - 5; dx * dx + dy * dy }
        val spots = free.take(3)
        assertTrue("zu wenig freie Gangfelder", spots.size == 3)
        assertNull("Spießgrube im Gang", g.placeTrap(spots[0] % g.W, spots[0] / g.W, TrapType.SPIESS))
        assertNull("Spießgrube im Gang", g.placeTrap(spots[1] % g.W, spots[1] / g.W, TrapType.SPIESS))
        assertNull("Funkenfeld im Gang", g.placeTrap(spots[2] % g.W, spots[2] / g.W, TrapType.FUNKEN))

        // Gefolge und Vorbote in Stellung
        // Verteidiger am Gang und in der Halle
        g.spawnCreature(Body.ROTZAHN).apply { x = 13.6f; y = 6.4f; hp = maxHp * 0.7f }
        g.spawnCreature(Body.MOOSSPAEHER).apply { x = 15.4f; y = 6.4f }
        g.spawnCreature(Body.SCHLACKENHAND).apply { x = 17.5f; y = 7.6f; hp = maxHp * 0.5f }
        g.spawnCreature(Body.ROTZAHN).apply { x = 12.5f; y = 13.4f; xp = 900f }
        g.champion?.apply { x = 13.6f; y = 15.4f }

        // Die Welle steht im Gang
        g.waveIndex = 2
        g.waveActive = true
        g.heroes += Hero(HeroType.KNAPPE, 12f, 2.4f)
        g.heroes += Hero(HeroType.SCHILDRITTER, 12.2f, 3.6f)
        g.heroes += Hero(HeroType.BOGEN, 12.4f, 4.6f)
        g.heroes += Hero(HeroType.PRIESTERIN, 11.6f, 1.6f)
        for (hero in g.heroes) hero.hp *= 0.8f

        g.effects += Effect(EffectKind.HIT, 12.2f, 5.2f, 0f, 0f, 0xFFFFC040.toInt(), 0.9f)
        g.effects += Effect(EffectKind.HIT, 12.6f, 6.6f, 0f, 0f, 0xFFE5503C.toInt(), 0.9f)
        g.mapVersion++
        return g
    }

    /** Einhorn, Dschinn, Phönix und Leviathan nebeneinander für ein Bild. */
    private fun g_legends(g: Game) {
        g.spawnCreature(Body.LEG_EINHORN).apply { x = 9.5f; y = 15.6f }
        g.spawnCreature(Body.LEG_DSCHINN).apply { x = 11.5f; y = 15.6f }
        g.spawnCreature(Body.LEG_PHOENIX).apply { x = 13.6f; y = 15.9f }
        g.spawnCreature(Body.LEG_LEVIATHAN).apply { x = 15.8f; y = 16.2f }
        g.mapVersion++
    }

    private fun room(g: Game, x: Int, y: Int, w: Int, h: Int, type: RoomType) {
        for (yy in y until y + h) for (xx in x until x + w) g.paintRoom(xx, yy, type)
    }
}
