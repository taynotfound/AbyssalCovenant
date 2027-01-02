package de.taymaerz.abyssal

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.Tech
import java.net.ProxySelector
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Alle Menüs auf einem kleinen Handy in beiden Sprachen: kein Text in der falschen Sprache, keine abgeschnittene Beschriftung. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguageTest {
    private val german = Regex("\\b(der|das|und|nicht|ist|ein|eine|einen|mit|für|von|auf|wird|dein|deine|noch|kein|keine|Stufe|Tag|alle|jede|über|wenn|aus|bei|zum|zur|nur|mehr|oder|sind|dir|du|sie|Kreaturen|Helden|Gold je|Felder)\\b|[äöüß]", RegexOption.IGNORE_CASE)
    private val english = Regex("\\b(the|and|with|your|you|not|is|are|of|has|per|from|when|every|level|day|units|build)\\b", RegexOption.IGNORE_CASE)
    /** Gewollt: „Build“ und „Level“ sind auch im deutschen Spiel üblich. */
    private val OK = setOf("Build", "Level")
    private val found = LinkedHashMap<String, String>()

    private fun scan(v: View, where: String) {
        if (v.visibility != View.VISIBLE) return
        if (v is TextView && v.text.isNotBlank()) {
            val s = v.text.toString().replace('\n', ' ')
            (if (Lang.english) german else english).findAll(s).firstOrNull { it.value !in OK }?.let { found.putIfAbsent("SPRACHE ${if (Lang.english) "EN" else "DE"} '${it.value}' $s".take(170), where) }
            val l = v.layout
            if (l != null && v.width > 0) {
                val cut = (0 until l.lineCount).any { l.getEllipsisCount(it) > 0 } || l.height > v.height - v.paddingTop - v.paddingBottom + 3
                val split = Regex("\\p{L}{4,}").findAll(s).firstOrNull { m -> l.getLineForOffset(m.range.first) != l.getLineForOffset(m.range.last) }?.value
                if (cut) found.putIfAbsent("CUT $s".take(120), where) else if (split != null) found.putIfAbsent("SPLIT '$split' ${v.width}px ${v.textSize} $s".take(120), where)
            }
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) scan(v.getChildAt(i), where)
    }

    private fun clickables(v: View, into: MutableList<View> = ArrayList()): List<View> {
        if (v.visibility != View.VISIBLE) return into
        if (v.hasOnClickListeners() && v.isEnabled && v.width > 0) into += v
        if (v is ViewGroup) for (i in 0 until v.childCount) clickables(v.getChildAt(i), into)
        return into
    }

    @Test
    fun everyTextFitsAndSpeaksOneLanguage() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet); val secs = System.getenv("LANG_SECONDS")?.toLong(); val end = System.nanoTime() + (secs ?: 600) * 1_000_000_000L
        try {
            Ui.brief = false // alles aufklappen: Auch verborgene Texte müssen passen.
            org.robolectric.RuntimeEnvironment.setFontScale(System.getenv("LANG_FONT")?.toFloat() ?: 1.15f)
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            for (n in 0 until if (secs == null) 2 else 1000) {
                if (System.nanoTime() > end) break
                val r = Random(n); val f = Faction.entries[n * 5 % Faction.entries.size]; Lang.english = n % 2 == 0
                val g = Game(n.toLong(), soloNpcs = 2, floors = 2).also { it.chooseFaction(f) }; g.techs += Tech.entries.shuffled(r).take(20); g.mapVersion++
                a.game = g; a.startTemplate = Game(1); a.titleView.visibility = View.GONE; a.gameView.paused = true
                val s = a.screens; s.showSecrets = true
                val screens = listOf<Pair<String, () -> Unit>>("build" to { s.build(r.nextInt(5)) }, "creatures" to { s.creatures() }, "mounts" to { s.openMounts() }, "wardrobe" to { s.openWardrobe() }, "trinkets" to { s.openTrinkets() },
                    "fusion" to { s.openFusion() }, "research" to { s.research() }, "cult" to { s.cult() }, "cells" to { s.cells() }, "spells" to { s.spells() }, "market" to { s.market() }, "menu" to { s.menu() }, "settings" to { s.settings() },
                    "lab" to { s.creatureLab() }, "forge" to { s.heroForge() }, "profile" to { s.profile(r.nextInt(3)) }, "goals" to { s.goals() }, "handbook" to { s.handbook() }, "faction" to { s.factionInfo() }, "story" to { s.factionChoice() },
                    "herald" to { s.herald() }, "newgame" to { s.newGameSetup { _, _, _, _, _, _ -> } }, "wonder" to { g.wonders.firstOrNull()?.let { s.wonder(it) } }, "show" to { g.show?.let { s.show(it) } }, "puzzle" to { s.puzzle() }, "inventory" to { g.creatures.randomOrNull(r)?.let { s.inventory(it) } }) +
                    BuildingType.entries.filter { s.hasWorksMenu(it) }.map { b -> "works $b" to { s.works(b) } }
                val lang = Lang.english
                for ((name, open) in screens) {
                    if (System.nanoTime() > end) break
                    g.gold = 280f; g.basalt = 280f; g.essence = 90f; g.food = 200f; g.heartHp = g.heartMax; a.game = g; Lang.english = lang
                    open(); var step = "$f $name"
                    for (k in 0..4) {
                        ShadowLooper.idleMainLooper(40, TimeUnit.MILLISECONDS)
                        if (Lang.english != lang) break
                        val sh = a.sheet ?: break
                        scan(sh.content, step)
                        clickables(sh.content).randomOrNull(r)?.let { v -> step += " > ${(v as? TextView)?.text ?: v.contentDescription ?: "?"}"; v.performClick() }
                    }
                    a.sheet?.close(); ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS)
                }
            }
        } finally {
            Ui.brief = true; ProxySelector.setDefault(old); Lang.english = false; org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
        val all = found.entries.joinToString("\n") { "${it.key} :: ${it.value.take(120)}" }
        println(all); assertTrue(all, found.isEmpty())
    }
}
