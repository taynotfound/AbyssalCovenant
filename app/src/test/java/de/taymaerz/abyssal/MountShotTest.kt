package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.forge
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Formation
import de.taymaerz.abyssal.core.formationOf
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Mount
import de.taymaerz.abyssal.core.Mounts
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.assignMounts
import de.taymaerz.abyssal.core.regroupBattalions
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Alle Reittiere und berittene Einheiten im Hort. Ausgabe: `app/build/mount-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MountShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = 1100f
        override fun highlightTiles(): List<Int> = emptyList()
    }
    private val dir = File("build/mount-shots").apply { mkdirs() }
    private fun save(b: Bitmap, n: String) = File(dir, n).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun everyMountHasAPicture() {
        val b = Bitmap.createBitmap(28 * 70, 5 * 70, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF4A3A32.toInt())
        val p = android.graphics.Paint().apply { isFilterBitmap = false }
        for ((x, f) in Faction.entries.withIndex()) for ((y, k) in Mounts.of(f).withIndex()) {
            assertTrue(k.label, Sprites.has(mountSpriteName(k)) && Sprites.saddle(mountSpriteName(k)) > 0)
            c.drawBitmap(Sprites.get(mountSpriteName(k)), null, android.graphics.RectF(x * 70f + 3, y * 70f + 3, x * 70f + 67, y * 70f + 67), p)
        }
        save(b, "alle.png")
    }

    @Test
    fun ridersInTheBrood() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        for (f in listOf(Faction.BUND, Faction.MENSCHEN, Faction.BAYERN, Faction.HUEHNER, Faction.UNTOTE, Faction.GNOME)) {
            val g = Game(5L); g.chooseFaction(f)
            for (y in 6..16) for (x in 4..16) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
            for (y in 12..15) for (x in 6..14) g.room[g.idx(x, y)] = RoomType.REITTIERHORT.ordinal
            g.creatures.removeAll { !it.isHerald }
            val bodies = g.roster().filter { Mounts.rideable(it) }
            repeat(3) { g.spawnCreature(bodies[0]) }; repeat(3) { g.spawnCreature(bodies[1 % bodies.size]) }
            g.regroupBattalions()
            g.creatures.forEachIndexed { k, c -> c.x = 6f + (k % 4) * 2.4f; c.y = 8f + (k / 4) * 2f; c.path = emptyList(); c.facing = if (k % 3 == 2) -1f else 1f }
            repeat(9) { g.mounts += Mount(Mounts.of(f)[it % 5]) }
            g.assignMounts(); g.effects.clear()
            assertTrue(g.creatures.all { it.mount != null })
            val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
            v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, 1233, 1100)
            val b = Bitmap.createBitmap(1233, 1100, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); v.focus(10.5f, 11f); v.draw(Canvas(b))
            save(b, f.name.lowercase() + ".png")
        }
    }

    @Test
    fun battalionsLineUp() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        val g = Game(5L); g.chooseFaction(Faction.MENSCHEN)
        for (y in 4..17) for (x in 3..17) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        g.creatures.removeAll { !it.isHerald }
        val show = listOf(Triple(Body.MENSCH_RITTER, Formation.SCHILDWALL, 6f to 7f), Triple(Body.ELF_SILBERWAECHTER, Formation.PHALANX, 14f to 7f),
            Triple(Body.ZWERG_EISEN, Formation.SCHILDKROETE, 6f to 11f), Triple(Body.ORK_KRIEGER, Formation.KEIL, 14f to 11f), Triple(Body.HUHN_KAMPF, Formation.IGEL, 6f to 14.5f), Triple(Body.NORD_WALKYRIE, Formation.STAFFEL, 14f to 14.5f))
        for ((b, _, at) in show) repeat(9) { g.spawnCreature(b).also { c -> c.x = at.first; c.y = at.second } }
        g.regroupBattalions()
        for ((b, f, at) in show) { val w = g.battalions.first { it.body == b }; w.autoFormation = false; w.formation = f; w.members.forEachIndexed { k, id -> val c = g.creatures.first { it.id == id }; c.x = at.first + (k % 3) * 0.2f; c.y = at.second } }
        repeat(25) { g.update(0.1f, 1_800_000_000_000L) }
        g.effects.clear()
        val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1233, 1100)
        val b = Bitmap.createBitmap(1233, 1100, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10.5f, 11f); v.draw(Canvas(b)); save(b, "formationen.png")
        assertTrue(g.creatures.count { g.formationOf(it) != Formation.LOSE } > 30)
    }

    @Test
    fun moodsAndBubbles() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx); de.taymaerz.abyssal.core.Lang.english = false
        val g = Game(5L); g.chooseFaction(Faction.MENSCHEN)
        for (y in 4..17) for (x in 3..17) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        g.creatures.removeAll { !it.isHerald }
        val bodies = listOf(Body.MENSCH_RITTER, Body.HUHN_KAMPF, Body.ORK_KRIEGER, Body.PFOT_KATZE, Body.ELF_SILBERWAECHTER, Body.ZWERG_EISEN, Body.NORD_WALKYRIE, Body.UNTOT_SKELETT)
        val lines = listOf("Hast du auch das Gefühl, wir werden beobachtet?", null, "Isch liebe eusch alle, hicks!", null, "MEIN HERZ! ICH REISS EUCH ALLE AUF!", "Juhuu!", null, null)
        bodies.forEachIndexed { k, b -> val c = g.spawnCreature(b); c.x = 7f + (k % 4) * 2.3f; c.y = 9f + (k / 4) * 3.4f; c.path = emptyList(); val m = c.mind
            m.say = lines[k]; m.emote = listOf(null, de.taymaerz.abyssal.core.Emote.LIEBE, de.taymaerz.abyssal.core.Emote.RAUSCH, de.taymaerz.abyssal.core.Emote.TRAUER, de.taymaerz.abyssal.core.Emote.WUT, de.taymaerz.abyssal.core.Emote.FREUDE, de.taymaerz.abyssal.core.Emote.ANGST, null)[k]
            if (k == 2 || k == 7) m.drunk = 20f; if (k == 4) m.rage = 20f }
        val h = de.taymaerz.abyssal.core.Hero(de.taymaerz.abyssal.core.HeroType.PALADIN, 11f, 14.6f); h.mind.drunk = 9f; h.mind.say = "Stirb, Höhlenschimmel!"; g.heroes += h
        val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1.4f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1233, 1100)
        val b = Bitmap.createBitmap(1233, 1100, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10.5f, 11f); v.draw(Canvas(b)); save(b, "laune.png")
    }

    /** Alle 25 Schmiedestücke an echten Einheiten, daneben die drei neuen Bauten; dazu Schmiede und Ankleidekammer. */
    @Test
    fun smithyAndWardrobe() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        de.taymaerz.abyssal.core.Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.MENSCHEN); if (champion == null) spawnChampion(); cards.clear(); gold = 900f; basalt = 900f }
        for (y in 3..19) for (x in 3..17) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        g.creatures.removeAll { !it.isHerald }
        val near = listOf(Body.MENSCH_RITTER, Body.ORK_KRIEGER, Body.PFOT_KATZE, Body.UNTOT_SKELETT, Body.ROTZAHN)
        val far = Body.entries.filter { it.stats.range >= 2.5f && it.tier < 4 }.let { l -> List(7) { l[it * l.size / 7] } }
        de.taymaerz.abyssal.core.Gear.entries.forEachIndexed { k, p ->
            val c = g.spawnCreature(if (p.slot == de.taymaerz.abyssal.core.GearSlot.FERNKAMPF) far[k - 9] else near[k % near.size])
            c.x = 5f + (k % 7) * 1.7f; c.y = 5f + (k / 7) * 2.2f; c.path = emptyList(); if (p.weapon) c.arms = p else c.mail = p
        }
        listOf(BuildingType.WAFFENSCHMIEDE, BuildingType.PFEILMACHEREI, BuildingType.KUGELGIESSEREI).forEachIndexed { k, b -> g.building[g.idx(7 + k * 3, 14)] = b.ordinal }
        a.game = g; a.enterGame(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); a.gameView.paused = true
        val v = GameView(a, ShotHost(g)).apply { fixedTime = 1.4f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1300, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1300, 1200)
        val b = Bitmap.createBitmap(1300, 1200, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10f, 9.6f); v.draw(Canvas(b)); save(b, "schmiede_feld.png")
        val root = a.window.decorView
        fun shot(n: String) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); val i = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(i)); save(i, n) }
        g.armory.loadout(Body.MENSCH_RITTER).apply { arms = de.taymaerz.abyssal.core.Gear.ZWEIHAENDER; mail = de.taymaerz.abyssal.core.Gear.TOPFHELM }
        a.screens.openWardrobe(Body.MENSCH_RITTER); shot("ankleide.png")
        g.forge(de.taymaerz.abyssal.core.Gear.BRATPFANNE); g.forge(de.taymaerz.abyssal.core.Gear.HELLEBARDE)
        a.screens.works(BuildingType.WAFFENSCHMIEDE); shot("schmiede.png")
        a.screens.works(BuildingType.PFEILMACHEREI); shot("pfeile.png")
    }

    /** Zauberleiste mit Buch, das Buch selbst und Zauber auf dem Feld (Regen der Leitbilder, Hühnerfluch, Schutzring). */
    @Test
    fun spellbookAndCasting() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        de.taymaerz.abyssal.core.Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.HUEHNER); if (champion == null) spawnChampion(); cards.clear(); essence = 100f }
        for (y in 3..19) for (x in 3..17) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        g.techs += de.taymaerz.abyssal.core.Tech.NEBELKUNDE
        g.spellSpoils += Faction.LOVECRAFT; g.spellCasts[de.taymaerz.abyssal.core.Spell.EIERHAGEL] = 6
        a.game = g; a.enterGame(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); a.gameView.paused = true
        val root = a.window.decorView
        fun shot(n: String) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); val i = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(i)); save(i, n) }
        a.overlay.spellBarOpen = true; shot("zauberleiste.png")
        a.onSpellBook(); shot("zauberbuch.png")
        g.creatures.removeAll { !it.isHerald }
        for (k in 0 until 4) { val h = de.taymaerz.abyssal.core.Hero(de.taymaerz.abyssal.core.HeroType.PALADIN, 7f + k * 1.6f, 8f); if (k > 1) h.hexed = 5f; g.heroes += h }
        repeat(2) { val c = g.spawnCreature(Body.HUHN_KAMPF); c.x = 8f + it * 2; c.y = 11f; c.ward = 5f }
        for ((k, s) in listOf("feuer", "hex", "dunkel").withIndex()) g.effects += de.taymaerz.abyssal.core.Effect(de.taymaerz.abyssal.core.EffectKind.MOTIF, 7f + k * 3f, 14f, 0f, 0f, -1, 1.1f, 2.2f, s).also { it.ttl = 0.55f }
        val v = GameView(a, ShotHost(g)).apply { fixedTime = 1.4f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1200, 1200)
        val b = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10f, 11f); v.draw(Canvas(b)); save(b, "zauber_feld.png")
    }

    /** Neues Spiel mit Siegbedingung, Diplomatie mit Kulten und die Siegübersicht. */
    @Test
    fun alliancesAndVictoryRule() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        de.taymaerz.abyssal.core.Lang.english = false
        val g = Game(21, soloNpcs = 2).apply { chooseFaction(Faction.BUND); if (champion == null) spawnChampion(); cards.clear(); gold = 500f; winRule = de.taymaerz.abyssal.core.WinRule.VERNICHTUNG }
        g.npcs[0].regard = 80; g.npcs[0].state = de.taymaerz.abyssal.core.Npc.State.ALLY; g.npcs[1].regard = 12
        a.game = g; a.enterGame(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); a.gameView.paused = true
        val root = a.window.decorView
        fun shot(n: String) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); val i = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(i)); save(i, n) }
        a.screens.goals(); shot("siegwege.png")
        a.prefs.edit().putString("newRule", "VERNICHTUNG").apply()
        a.screens.newGameSetup { _, _, _, _, _, _ -> }; scrollTo(a, "SIEGBEDINGUNG"); shot("neues_spiel.png")
        a.screens.foes(); scrollTo(a, "NEUTRUM 1 VON 2"); shot("diplomatie.png")
    }

    private fun scrollTo(a: MainActivity, text: String) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var v: View? = find(a.window.decorView, text) ?: error("$text fehlt"); val at = IntArray(2); v!!.getLocationInWindow(at)
        while (v != null && v !is android.widget.ScrollView) v = v.parent as? View
        (v as? android.widget.ScrollView)?.let { val s = IntArray(2); it.getLocationInWindow(s); it.scrollTo(0, at[1] - s[1] + it.scrollY - 20) }
    }

    private fun find(v: View, text: String): View? {
        if (v is android.widget.TextView && v.text.toString().trim().let { it == text || it.trimStart('+', '–', ' ').substringBefore(" · ") == text }) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }

    @Test
    fun theDutySwitchWorksInTheMenu() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        de.taymaerz.abyssal.core.Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.BUND); if (champion == null) spawnChampion(); cards.clear() }
        var left = 12
        for (i in g.room.indices) if (left > 0 && g.tiles[i] == Tile.FLOOR && g.room[i] < 0 && g.building[i] < 0) { g.room[i] = RoomType.REITTIERHORT.ordinal; left-- }
        repeat(3) { g.spawnCreature(Body.ROTZAHN) }
        repeat(4) { g.mounts += Mount(Mounts.of(Faction.BUND)[it]) }
        g.regroupBattalions(); g.assignMounts()
        a.game = g; a.enterGame()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        a.gameView.paused = true
        val root = a.window.decorView
        fun shot(n: String) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(b)); save(b, n) }
        a.screens.creatures(); shot("schar.png")
        val b = g.battalions.first()
        org.junit.Assert.assertEquals(de.taymaerz.abyssal.core.Duty.ANGRIFF, b.duty)
        var v: View? = find(root, "Verteidigungs-Bataillon")
        while (v != null && !v.performClick()) v = v.parent as? View
        org.junit.Assert.assertEquals(de.taymaerz.abyssal.core.Duty.VERTEIDIGUNG, b.duty)
        shot("schar2.png")
        a.screens.openMounts(); shot("hort.png")
    }
}
