package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.*
import java.io.File
import java.net.ProxySelector
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BattleShotTest {
    @Test
    fun bigFight() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val g = Game(3).also { it.chooseFaction(Faction.ORKS) }; a.game = g; a.startTemplate = Game(3); a.titleView.visibility = View.GONE; a.gameView.paused = true
            repeat(12) { i -> g.spawnCreature(rosterOf(Faction.ORKS)[i % 6]).also { it.x = g.heartX - 1.5f + i % 5; it.y = g.heartY - 2f + i / 5 * 0.6f } }
            g.waveIndex = 5; g.startWave(); g.update(0.1f, 0L)
            var n = 0; var t = 0
            while (n < 3 && t++ < 4000 && !g.gameOver) {
                g.heroes.forEachIndexed { i, h -> if (t == 30) { h.x = g.heartX - 1.5f + i % 5; h.y = g.heartY - 3.2f - i / 5 * 0.5f } }
                g.heartHp = g.heartMax; g.update(0.05f, t * 50L); g.cards.clear()
                if (t > 30 && g.effects.count { it.kind == EffectKind.TEXT } >= 5 && t % 12 == 0) {
                    a.gameView.focus(g.heartX + 0.5f, g.heartY - 2f); ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
                    val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m))
                    File("build/battle-${n++}.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        } finally { ProxySelector.setDefault(old) }
    }

    /** Viele Zahlen und Rufe auf einem Fleck: keine liegt über einer anderen, nichts ragt aus dem Bild, kein Text springt umher. */
    @Test
    fun worldTextsKeepApart() {
        val g = Game(3); val r = Renderer(); val tile = 96f; val bmp = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888)
        fun text(x: Float, y: Float, s: String, ttl: Float = 0.7f) { g.effects += Effect(EffectKind.TEXT, x, y, 0f, 0f, 0xFFFFFFFF.toInt(), ttl, 0f, s) }
        val last = HashMap<String, Float>()
        for (step in 0 until 24) {
            if (step < 8) { text(5f + step % 3 * 0.1f, 9f, "${7 + step * 13}"); if (step % 3 == 0) text(5f, 8.4f, "Hoppla. Kopf ab. $step", 1.4f) }
            if (step == 2) { text(0.2f, 5f, "Gemetzel ×7  +40", 1.6f); text(11.1f, 5f, "Bekehrter Schildritter!", 1.6f) }
            val c = DrawnTextTest.Reader(bmp); r.drawTexts(c, g, tile, 0f, 0f, 0f, 0f)
            val l = c.lines.distinctBy { it.s }
            for (k in l) {
                assertTrue("${k.s} ragt hinaus: ${k.r}", k.r.left >= -tile * 0.1f && k.r.right <= 1080 + tile * 0.1f)
                last[k.s]?.let { assertTrue("${k.s} springt", kotlin.math.abs(it - k.r.centerX()) < 12f) }; last[k.s] = k.r.centerX()
            }
            for (i in l.indices) for (j in i + 1 until l.size) {
                val a = l[i].r; val b = l[j].r; val w = minOf(a.right, b.right) - maxOf(a.left, b.left); val h = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
                assertTrue("Schritt $step: '${l[i].s}' über '${l[j].s}'", w <= 0 || h <= 0 || w * h < 0.3f * minOf(a.width() * a.height(), b.width() * b.height()))
            }
            if (step == 7) assertTrue("alle da: ${l.map { it.s }}", l.size >= 12)
            for (e in g.effects) e.ttl -= 0.05f; g.effects.removeAll { it.ttl <= 0f }
        }
    }

    /** Alle zehn besonderen Wellen nebeneinander, und die Vorschau im Siege-Menü. */
    @Test
    fun twistsLookDifferent() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val g = Game(3).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.waveIndex = 4 }; a.game = g; a.startTemplate = Game(3); a.titleView.visibility = View.GONE; a.gameView.paused = true
            val types = HeroType.entries.filter { it != HeroType.ALDRIC }
            WaveTwist.entries.forEachIndexed { i, t -> g.heroes += Hero(if (t == WaveTwist.PROZESSION) HeroType.SCHILDRITTER else if (t == WaveTwist.SCHUETZENFEST) HeroType.BOGEN else if (t == WaveTwist.GOLDTRANSPORT) HeroType.PALADIN else types[i % types.size], g.heartX - 1.9f + i % 5 * 1.2f, g.heartY - 3f + i / 5 * 1.4f).also { it.twist = t } }
            g.creatures.clear(); a.gameView.focus(g.heartX + 0.5f, g.heartY - 2f)
            fun shot(n: String) { ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m)); File("build/twist-$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            shot("karte"); a.screens.goals(); shot("ziele")
        } finally { ProxySelector.setDefault(old) }
    }

    /** Reden mehrere auf einem Fleck, verdeckt keine Blase den Text einer anderen. */
    @Test
    fun speechBubblesKeepApart() {
        val g = Game(3); val r = Renderer(); val tile = 96f; val bmp = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888)
        val lines = listOf("Ich habe eine Liste. Ihr steht alle drauf.", "Mein Fuß! Wo ist mein Fuß?", "Die Hütte hat Hühnerbeine.", "Aua.", "Wer hat das Bier getrunken und den Krug dagelassen?")
        lines.forEachIndexed { i, s -> g.heroes += Hero(HeroType.KNAPPE, 5f + i * 0.4f, 12f + i % 2 * 0.3f).also { it.mind.say = s; it.mind.sayLeft = 9f } }
        val c = DrawnTextTest.Reader(bmp); r.drawSpeech(c, g, tile, 0f, 0f, 0f, 0f)
        assertTrue("verdeckt: ${c.covered}", c.covered.isEmpty())
        val said = c.lines.joinToString(" ") { it.s }; for (s in lines) assertTrue("$s fehlt in $said", s in said)
        for (i in c.lines.indices) for (j in i + 1 until c.lines.size) assertTrue("'${c.lines[i].s}' über '${c.lines[j].s}'", !android.graphics.RectF.intersects(c.lines[i].r, c.lines[j].r))
    }

    /** Die fünf Hauptleute auf der Karte, mit Lebensleiste, und im Siege-Menü. */
    @Test
    fun chiefsHaveFaces() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val g = Game(3).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.waveIndex = 9 }; a.game = g; a.startTemplate = Game(3); a.titleView.visibility = View.GONE; a.gameView.paused = true
            Chief.entries.forEachIndexed { i, b -> g.heroes += Hero(HeroType.ALDRIC, g.heartX - 1.9f + i % 5 * 1.2f, g.heartY - 3f + i % 2 * 0.8f).also { it.chief = b; it.hp *= 0.8f; it.enraged = i == 0 } }
            g.creatures.clear(); a.gameView.focus(g.heartX + 0.5f, g.heartY - 2f)
            fun shot(n: String) { ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m)); File("build/chief-$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            shot("karte"); a.screens.goals(); shot("ziele")
        } finally { ProxySelector.setDefault(old) }
    }

    /** Köpfe am Herzstein und das Regal im Profil. */
    @Test
    fun trophiesOnDisplay() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val g = Game(3).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS) }; a.game = g; a.startTemplate = Game(3); a.titleView.visibility = View.GONE; a.gameView.paused = true
            for (t in Trophy.entries) if (t != Trophy.LINKER_STIEFEL) g.stats.trophies[t] = 1 + t.ordinal % 3
            g.creatures.clear(); a.gameView.focus(g.heartX + 0.5f, g.heartY - 1f); a.inGame = true
            fun shot(n: String) { ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m)); File("build/trophy-$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            shot("karte"); a.screens.profile(3); shot("regal")
        } finally { ProxySelector.setDefault(old) }
    }

    /** Mitwächter im Koop: Stand um Stand wird ausgetauscht, niemand taucht dabei neu auf. */
    @Test
    fun watcherPictureIsSteady() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val g = Game(3).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.waveIndex = 12 }
            g.startWave(); var n = 0; fun host(s: Int) = repeat(s * 10) { g.heartHp = g.heartMax; g.update(0.1f, n++ * 100L) }
            host(16); assertTrue(g.waveActive && g.heroes.size > 3)
            a.titleView.visibility = View.GONE; a.gameView.paused = true; a.inGame = true
            val swap = MainActivity::class.java.getDeclaredMethod("replaceCoopGame", Game::class.java).also { it.isAccessible = true }
            val sounds = ArrayList<String>(); val m = Bitmap.createBitmap(900, 1600, Bitmap.Config.ARGB_8888)
            fun frame() { ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS); a.gameView.draw(Canvas(m)) }
            swap.invoke(a, Coop.unpack(Coop.pack(g))); frame(); frame()
            val was = a.gameView.renderer.onSound; a.gameView.renderer.onSound = { sounds += it }
            for (k in 0 until 4) {
                val before = g.heroes.size; repeat(10) { a.game.update(0.1f, k * 1000L + it * 100L); g.heartHp = g.heartMax; g.update(0.1f, n++ * 100L) }
                val fresh = (g.heroes.size - before).coerceAtLeast(0) + 1
                sounds.clear(); swap.invoke(a, Coop.unpack(Coop.pack(g))); frame()
                assertTrue("Stand $k: $sounds", sounds.count { it == "hero" } <= fresh + 1 && sounds.count { it == "spawn" } <= 1)
            }
            a.gameView.renderer.onSound = was
            a.gameView.focus(g.heroes[0].x, g.heroes[0].y); frame()
            File("build/coop-gast.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally { ProxySelector.setDefault(old) }
    }

    @Test
    fun interruptedMatchIsOffered() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val dir = org.robolectric.RuntimeEnvironment.getApplication().filesDir
            val g = Game(42, 4, 0, 2).also { it.chooseFaction(Faction.ORKS) }
            val t0 = System.nanoTime(); val save = de.taymaerz.abyssal.core.SaveGame.save(g, 0L); println("MATCH ${save.length} Zeichen, ${(System.nanoTime() - t0) / 1000000} ms")
            MatchFile.write(dir, org.json.JSONObject().put("server", "http://127.0.0.1:9").put("code", "ABCD").put("token", "x"), save, System.currentTimeMillis(), true)
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS); assertTrue(a.sheet != null)
            val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m)); File("build/match-angebot.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
            MatchFile.write(dir, org.json.JSONObject(), "x", System.currentTimeMillis() - MatchFile.KEEP_MS - 1000L, true); assertTrue(a.keptMatch() == null)
        } finally { ProxySelector.setDefault(old) }
    }

    /** Ein Kampf im Stand wird geladen; stürzt das Spiel dabei ab, beginnt die Welle beim nächsten Mal von vorn. */
    @Test
    fun aFightThatCrashesIsDroppedNextTime() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val prefs = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().prefs
            val g = Game(7).also { it.chooseFaction(Faction.ORKS); it.waveIndex = 5; it.startWave(); repeat(60) { n -> it.heartHp = it.heartMax; it.update(0.1f, n * 100L) } }; assertTrue(g.waveActive)
            prefs.edit().putString("save", de.taymaerz.abyssal.core.SaveGame.save(g, System.currentTimeMillis())).commit()
            fun start() = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = start(); assertTrue(a.get().game.waveActive && a.get().game.heroes.size == g.heroes.size)
            assertTrue("nach einem Absturz ohne Kampf", !start().get().game.waveActive)
            val c = start(); assertTrue(c.get().game.waveActive); c.pause(); assertTrue("ordentlich verlassen", start().get().game.waveActive)
        } finally { ProxySelector.setDefault(old) }
    }

    /** Jede Schadensart fliegt und trifft anders. */
    @Test
    fun everyDamageTypeLooksDifferent() {
        val types = de.taymaerz.abyssal.core.DamageType.entries; val g = Game(3).also { it.chooseFaction(Faction.ORKS) }
        for (y in 4..18) for (x in 2..14) g.tiles[g.idx(x, y)] = de.taymaerz.abyssal.core.Tile.FLOOR
        fun frame(far: Boolean, k: Float, sheet: Boolean, only: Int = -1): Bitmap {
            val r = Renderer(); g.effects.clear(); g.heroes.clear()
            types.forEachIndexed { i, t -> if (only >= 0 && i != only) return@forEachIndexed; val y = if (only >= 0) 10f else 5.5f + i * 1.1f; g.effects += Effect(EffectKind.HIT, 4f, y, if (far) 10f else 5f, y, 0xFFE0E8FF.toInt(), 1f, type = t).also { it.ttl = 1f - k } }
            if (far && sheet) de.taymaerz.abyssal.core.Missile.entries.forEachIndexed { i, m -> g.effects += Effect(EffectKind.HIT, 11f, 6f + i * 2f, 14f, 6f + i * 2f, -1, 1f, missile = m).also { it.ttl = 1f - k } }
            val b = Bitmap.createBitmap(16 * 14, 16 * 14, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(16f, 16f); c.translate(-2f, -4f)
            Renderer::class.java.getDeclaredMethod("drawEffects", Canvas::class.java, Game::class.java, Float::class.java).also { it.isAccessible = true }.invoke(r, c, g, 0.3f); return b
        }
        // Jede Zeile hat ihr eigenes Bild, im Flug wie im Nahkampf
        for (far in listOf(true, false)) {
            val rows = types.indices.map { i -> val b = frame(far, 0.5f, false, i); val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); px.toList() }
            assertTrue("nichts leer", rows.all { r -> r.any { it != 0 } }); if (!far) assertTrue("alle verschieden", rows.toSet().size == rows.size) else assertTrue("nur Hieb und Stich teilen den Pfeil", rows.toSet().size >= rows.size - 1)
        }
        val out = Bitmap.createBitmap(224 * 4 * 2, 224 * 4 * 2, Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF3A302A.toInt())
        listOf(true to 0.35f, true to 0.9f, false to 0.45f, false to 0.85f).forEachIndexed { n, (far, k) -> c.drawBitmap(frame(far, k, true), null, android.graphics.RectF(n % 2 * 896f, n / 2 * 896f, n % 2 * 896f + 896f, n / 2 * 896f + 896f), android.graphics.Paint().apply { isFilterBitmap = false }) }
        File("build/geschosse.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Man sieht jedem Helden an, was ihm anhaftet. */
    @Test
    fun ailmentsShow() {
        val states = listOf<(Hero) -> Unit>({}, { it.burn = 3f }, { it.poison = 3f }, { it.chill = 3f }, { it.wet = 3f }, { it.slow = 3f }, { it.healBlock = 3f })
        val out = Bitmap.createBitmap(1400, 600, Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF4A4038.toInt()); val seen = HashSet<List<Int>>()
        states.forEachIndexed { i, set -> for ((row, type) in listOf(HeroType.KNAPPE, HeroType.PALADIN, HeroType.PRIESTERIN).withIndex()) {
            val h = Hero(type, 1f, 1f).also(set); val b = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888); val k = Canvas(b); k.scale(16f, 16f); Renderer().drawHero(k, h, 0.1f)
            c.drawBitmap(b, null, android.graphics.RectF(i * 200f, row * 200f, i * 200f + 200f, row * 200f + 200f), android.graphics.Paint().apply { isFilterBitmap = false })
            if (row == 0) { val px = IntArray(1024); b.getPixels(px, 0, 32, 0, 0, 32, 32); seen += px.toList() }
        } }
        File("build/leiden.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }; assertTrue("${seen.size}", seen.size == states.size)
    }

    /** Sammelpunkt: Fahne auf der Karte, Schalter unter Kreaturen. */
    @Test
    fun rallyFlagShows() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); val g = Game(1); g.chooseFaction(Faction.ORKS); g.cards.clear(); a.game = g; a.enterGame(); g.cards.clear(); a.sheet?.close()
            val i = g.tiles.indices.filter { g.own(it % g.W, it / g.W) && g.walkable(it) && g.dist(it % g.W + 0f, it / g.W + 0f, g.heartX + 0f, g.heartY + 0f) in 3f..7f }.first { g.setRally(it % g.W, it / g.W) == null }
            a.setMode(Mode.Rally); a.gameView.focus(i % g.W + 0.5f, i / g.W + 0.5f)
            fun shot(n: String): Bitmap { ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); r.draw(Canvas(m)); File("build/sammel-$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }; return m }
            shot("karte"); g.holdLine = true; shot("halten"); a.setMode(Mode.Hand); a.screens.creatures(); shot("kreaturen"); assertTrue(a.sheet != null)
        } finally { ProxySelector.setDefault(old) }
    }
}
