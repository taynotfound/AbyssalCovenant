package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import de.taymaerz.abyssal.core.*
import java.net.ProxySelector
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Liest die Texte mit, die direkt auf die Leinwand gezeichnet werden: richtige Sprache, nichts überlappt, nichts ragt hinaus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DrawnTextTest {
    private class Reader(bmp: Bitmap) : Canvas(bmp) {
        class Line(val s: String, val r: RectF)
        val lines = ArrayList<Line>(); val covered = ArrayList<String>(); private val m = android.graphics.Matrix()
        private fun note(s: String, x: Float, y: Float, p: Paint) {
            if (s.isBlank() || p.alpha < 30) return
            val w = p.measureText(s); val l = when (p.textAlign) { Paint.Align.CENTER -> x - w / 2; Paint.Align.RIGHT -> x - w; else -> x }
            val r = RectF(l, y - p.textSize * 0.68f, l + w, y); @Suppress("DEPRECATION") getMatrix(m); m.mapRect(r); lines += Line(s, r)
        }
        private fun cover(l: Float, t: Float, r: Float, b: Float, p: Paint) {
            if (p.alpha < 250 || p.style == Paint.Style.STROKE) return
            val q = RectF(l, t, r, b); @Suppress("DEPRECATION") getMatrix(m); m.mapRect(q)
            if (q.width() < 80 || q.height() < 16) return
            val it = lines.iterator()
            while (it.hasNext()) { val k = it.next(); if (q.contains(k.r)) it.remove() else if (RectF.intersects(q, k.r)) covered += k.s }
        }
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) { note(text, x, y, paint); super.drawText(text, x, y, paint) }
        override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) { note(text.substring(start, end), x, y, paint); super.drawText(text, start, end, x, y, paint) }
        override fun drawTextRun(text: CharArray, index: Int, count: Int, ci: Int, cc: Int, x: Float, y: Float, rtl: Boolean, paint: Paint) { note(String(text, index, count), x, y, paint); super.drawTextRun(text, index, count, ci, cc, x, y, rtl, paint) }
        override fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) { cover(l, t, r, b, p); super.drawRect(l, t, r, b, p) }
        override fun drawRect(r: RectF, p: Paint) { cover(r.left, r.top, r.right, r.bottom, p); super.drawRect(r, p) }
    }

    private val german = Regex("\\b(der|das|und|nicht|ist|ein|eine|einen|mit|für|von|auf|wird|dein|deine|noch|kein|keine|Stufe|Tag|alle|jede|über|wenn|aus|bei|zum|zur|nur|mehr|oder|sind|dir|du|sie|Fertig|Felder|Feld|Helden|je)\\b|[äöüß]", RegexOption.IGNORE_CASE)
    private val english = Regex("\\b(the|and|with|your|you|not|are|of|has|from|when|every|level|units|build|tiles|done)\\b", RegexOption.IGNORE_CASE)
    private val found = LinkedHashMap<String, String>()

    private fun read(v: View, bmp: Bitmap, where: String): Reader {
        ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS)
        bmp.eraseColor(Color.BLACK); val c = Reader(bmp); v.draw(c); val l = c.lines
        for (k in l) {
            if ("Battle of the Dungeons" !in k.s) (if (Lang.english) german else english).find(k.s)?.let { found.putIfAbsent("SPRACHE ${if (Lang.english) "EN" else "DE"} '${it.value}' ${k.s}", where) }
            if (k.r.left < -1 || k.r.right > v.width + 1) found.putIfAbsent("RAND ${k.s} ${k.r}", where)
            if ("…" in k.s) found.putIfAbsent("KURZ ${k.s}", where)
        }
        for (s in c.covered) found.putIfAbsent("VERDECKT $s", where)
        for (i in l.indices) for (j in i + 1 until l.size) {
            val a = l[i]; val b = l[j]; if (a.s == b.s) continue
            val w = minOf(a.r.right, b.r.right) - maxOf(a.r.left, b.r.left); val h = minOf(a.r.bottom, b.r.bottom) - maxOf(a.r.top, b.r.top)
            if (w > 2 && h > 2) found.putIfAbsent("ÜBER '${a.s}' / '${b.s}'", where)
        }
        return c
    }

    @Test
    fun drawnTextsAreReadable() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); val o = a.overlay; val bmp = Bitmap.createBitmap(o.width, o.height, Bitmap.Config.ARGB_8888)
            @Suppress("UNCHECKED_CAST") val queue = MainActivity::class.java.getDeclaredField("advisorQueue").apply { isAccessible = true }.get(a) as ArrayDeque<AdvisorMsg>
            fun field(g: Game, n: String, v: Any) = Game::class.java.getDeclaredField(n).apply { isAccessible = true }.set(g, v)
            a.gameView.paused = true
            for (en in listOf(true, false)) {
                Lang.english = en;
                val g = Game(5, floors = 4).also { it.chooseFaction(Faction.BUND) }; a.game = g; a.titleView.visibility = View.GONE; queue.clear()
                for (n in listOf("mishap", "toastText")) UiOverlay::class.java.getDeclaredField(n).apply { isAccessible = true }.set(o, null)
                (UiOverlay::class.java.getDeclaredField("banners").apply { isAccessible = true }.get(o) as MutableList<*>).clear()
                fun at(s: String) { read(o, bmp, (if (en) "EN " else "DE ") + s) }
                at("ruhe")
                for (m in listOf(Mode.Dig, Mode.Niche, Mode.Stairs, Mode.Demolish, Mode.Room(null)) + RoomType.entries.map { Mode.Room(it) } + BuildingType.entries.map { Mode.Build(it) } + TrapType.entries.map { Mode.Trap(it) } + Spell.entries.map { Mode.Cast(it) }) { a.gameView.mode = m; at("Modus $m") }
                a.gameView.mode = Mode.Hand
                for ((i, t) in Tutorial.objectiveTalk.withIndex()) { queue.clear(); queue.addLast(AdvisorMsg("obj$i", t, Hint.NONE, tr("Zeig mir", "Show me"))); at("Berater $i") }
                queue.clear()
                g.gold = 1234f; g.basalt = 1234f; g.food = 1234f; g.essence = 1234f; g.research = 1234f; g.relics = 12; at("reich")
                g.waveActive = true; repeat(12) { g.heroes += Hero(HeroType.KNAPPE, g.heartX + 0.5f, g.heartY - 4f) }; at("Welle")
                g.heroes += Hero(HeroType.ALDRIC, g.heartX + 0.5f, g.heartY - 5f); at("Endgegner")
                field(g, "combo", 130); field(g, "comboLeft", 3f); at("Treffer")
                o.pushBanner(Card(tr("Bruder Aldric fällt", "Brother Aldric falls"), tr("Sein Schwur endet hier.", "His oath ends here."), CardKind.MAJOR)); Thread.sleep(350); at("Meldung")
                for (m in Mishap.entries) { o.showMishap(m); at("Zwischenfall $m") }
                o.toast(tr("Zu wenig Gold.", "Not enough gold.")); at("Hinweis")
                val tv = a.titleView; tv.visibility = View.VISIBLE
                val scenes = listOf(TitleView.Scene.Title(true), TitleView.Scene.Story(Lore.intro), TitleView.Scene.End(true, tr("Die Tiefe gehört euch", "The deep is yours"), tr("Der Sieg ist euer.", "Victory is yours."))) + Faction.entries.map { TitleView.Scene.Story(listOf(it.label to it.story)) }
                for ((i, s) in scenes.withIndex()) { tv.scene = s; Thread.sleep(if (i < 3) 700 else 30); read(tv, bmp, (if (en) "EN" else "DE") + " Titel $i") }
            }
        } finally { ProxySelector.setDefault(old); Lang.english = false }
        val all = found.entries.joinToString("\n") { "${it.key} :: ${it.value}" }
        assertTrue(all, found.isEmpty())
    }
}
