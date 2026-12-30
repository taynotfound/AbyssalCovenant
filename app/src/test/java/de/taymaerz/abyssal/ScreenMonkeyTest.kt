package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Öffnet mit jedem Volk alle Menüs, tippt wahllos auf Knöpfe und Karte und zeichnet dabei. Das Netz ist gesperrt. */
/** Kein Test darf ins echte Netz: Alle Verbindungen enden an einem toten Anschluss. */
object NoNet : ProxySelector() {
    override fun select(uri: URI?) = listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1)))
    override fun connectFailed(uri: URI?, sa: SocketAddress?, e: java.io.IOException?) {}
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenMonkeyTest {
    private fun clickables(v: View, into: MutableList<View> = ArrayList()): List<View> {
        if (v.visibility != View.VISIBLE) return into
        if (v.hasOnClickListeners() && v.isEnabled) into += v
        if (v is ViewGroup) for (i in 0 until v.childCount) clickables(v.getChildAt(i), into)
        return into
    }

    @Test
    fun everyMenuSurvivesRandomTaps() {
        val secs = System.getenv("MONKEY_SECONDS")?.toLong(); val base = (System.getenv("MONKEY_SEED") ?: "10").toInt()
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        val found = LinkedHashMap<String, String>(); var runs = 0; var taps = 0
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val bmp = Bitmap.createBitmap(411, 891, Bitmap.Config.ARGB_8888); val c = Canvas(bmp); val end = System.nanoTime() + (secs ?: 600) * 1_000_000_000L
            val factions = Faction.entries; val total = if (secs == null) 3 else 100_000
            while (runs < total && System.nanoTime() < end) {
                val n = base + runs++; val r = Random(n); val f = factions[n * 7 % factions.size]; Lang.english = n % 2 == 1
                val g = Game(n.toLong(), soloNpcs = n % 3, floors = 1 + n % 4).also { it.chooseFaction(f) }
                g.techs += de.taymaerz.abyssal.core.Tech.entries.shuffled(r).take(r.nextInt(12)); g.mapVersion++
                a.game = g; a.startTemplate = Game(n.toLong(), soloNpcs = n % 3, floors = 1 + n % 4); a.titleView.visibility = View.GONE; a.gameView.paused = true
                val screens = listOf<Pair<String, () -> Unit>>(
                    "build" to { a.screens.build(r.nextInt(4)) }, "creatures" to { a.screens.creatures() }, "mounts" to { a.screens.openMounts() }, "wardrobe" to { a.screens.openWardrobe() }, "trinkets" to { a.screens.openTrinkets() },
                    "fusion" to { a.screens.openFusion() }, "research" to { a.screens.research() }, "cult" to { a.screens.cult() }, "cells" to { a.screens.cells() }, "spells" to { a.screens.spells() }, "market" to { a.screens.market() },
                    "lab" to { a.screens.creatureLab() }, "forge" to { a.screens.heroForge() }, "profile" to { a.screens.profile() }, "goals" to { a.screens.goals() }, "handbook" to { a.screens.handbook() }, "faction" to { a.screens.factionInfo() },
                    "herald" to { a.screens.herald() }, "puzzle" to { a.screens.puzzle() }, "works" to { a.screens.works(BuildingType.entries.filter { a.screens.hasWorksMenu(it) }.random(r)) }, "inventory" to { g.creatures.randomOrNull(r)?.let { a.screens.inventory(it) } },
                    "wonder" to { g.wonders.firstOrNull()?.let { a.screens.wonder(it) } }, "show" to { g.show?.let { a.screens.show(it) } },
                )
                for (k in 0 until 30) {
                    if (System.nanoTime() > end) break
                    val (name, open) = screens.random(r); var step = name
                    try {
                        g.gold = 280f; g.basalt = 280f; g.essence = 90f; g.food = 200f; g.heartHp = g.heartMax; a.game = g
                        open(); ShadowLooper.idleMainLooper(30, TimeUnit.MILLISECONDS)
                        repeat(5) { a.sheet?.let { s -> clickables(s.content).filter { it.width > 0 }.randomOrNull(r)?.let { v -> step += " > ${(v as? android.widget.TextView)?.text ?: v.contentDescription ?: v.javaClass.simpleName}"; taps++; v.performClick(); ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS) } } }
                        a.window.decorView.draw(c); a.sheet?.close(); ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS)
                        step = "$name, danach Karte ${a.mode}"
                        if (a.game !== g) a.game = g
                        repeat(4) {
                            a.gameView.focus(g.heartX + r.nextInt(-9, 10).toFloat(), if (r.nextInt(3) == 0) r.nextInt(g.H).toFloat() else g.heartY - r.nextInt(12).toFloat())
                            val t = SystemClock.uptimeMillis(); val x = r.nextInt(411).toFloat(); val y = r.nextInt(120, 780).toFloat(); val x2 = x + r.nextInt(-60, 61); val y2 = y + r.nextInt(-60, 61)
                            for ((act, px, py) in listOf(Triple(MotionEvent.ACTION_DOWN, x, y), Triple(MotionEvent.ACTION_MOVE, x2, y2), Triple(MotionEvent.ACTION_UP, x2, y2))) { val e = MotionEvent.obtain(t, t + 30, act, px, py, 0); (if (it == 3) a.overlay else a.gameView).dispatchTouchEvent(e); e.recycle() }
                            taps++; a.gameView.draw(c)
                        }
                        repeat(10) { g.update(0.5f, System.currentTimeMillis()) }
                        if (g.gameOver || g.victory) break
                    } catch (e: Throwable) {
                        val st = e.stackTrace.filter { it.className.startsWith("de.taymaerz") && !it.className.contains("Monkey") }.take(4).joinToString(" < ") { "${it.fileName}:${it.lineNumber}" }
                        found.putIfAbsent("${e::class.simpleName} ${e.message?.take(90)} @ ${st.substringBefore(" < ")}", "$f Lauf $n: $step :: $st"); runCatching { a.sheet?.close() }
                    }
                }
            }
        } finally { ProxySelector.setDefault(old); Lang.english = false }
        println("SCREENS Läufe $runs, Tipps $taps"); for ((k, v) in found) println("SCREENS $k :: $v")
        assertTrue(found.entries.joinToString("\n") { "${it.key} :: ${it.value}" }, found.isEmpty())
    }
}
