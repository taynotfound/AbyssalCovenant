package de.taymaerz.abyssal.core

import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import org.json.JSONObject

/** Echte Spielstände früherer Versionen: Sie laden, behalten ihren Bestand und lassen sich weiterspielen. */
class OldSavesTest {
    private fun check(name: String, json: String, steps: Int): List<String> {
        val bad = mutableListOf<String>(); var at = "Laden"
        try {
            val old = JSONObject(json); val g = SaveGame.load(json).first; val r = Random(5)
            fun same(what: String, a: Int, b: Int) { if (a != b) bad += "$name $what $a→$b" }
            same("Einheiten", old.getJSONArray("creatures").length(), g.creatures.size)
            same("Techniken", old.getJSONArray("techs").length(), g.techs.size)
            same("Gold", old.getDouble("gold").toInt(), g.gold.toInt())
            same("Welle", old.getInt("waveIndex"), g.waveIndex)
            fun placed(a: org.json.JSONArray): Int = (0 until a.length()).count { a.optInt(it, -1) >= 0 }
            val now = JSONObject(SaveGame.save(g, 0L))
            for (key in listOf("room", "building", "trap")) old.getJSONArray(key).let { same(key, placed(it), placed(now.getJSONArray(key))) }
            var t = 1_800_000_000_000L; g.applyOffline(t - 3_600_000L, t)
            for (n in 0 until steps) {
                if (g.gameOver || g.victory) break
                at = "Schritt $n"; if (n == 40) g.startWave(); if (n % 20 == 0) g.currentChoice()?.let { g.choose(r.nextInt(it.options.size)) }
                g.heartHp = g.heartMax; t += 200; g.update(0.2f, t)
                if (g.creatures.any { !it.x.isFinite() || !it.hp.isFinite() || !g.inside(it.x.toInt(), it.y.toInt()) }) { bad += "$name kaputte Einheit $at"; break }
            }
            at = "erneut speichern"; SaveGame.load(SaveGame.save(g, t))
        } catch (e: Throwable) { bad += "$name $at: $e ${e.stackTrace.take(4).joinToString(" < ") { "${it.fileName}:${it.lineNumber}" }}" }
        return bad
    }

    @Test
    fun oldSavesStillPlay() {
        val dir = System.getenv("OLD_SAVES")
        val files = if (dir != null) File(dir).listFiles()!!.sorted().map { it.name to it.readText() }
            else listOf("a1214-BUND", "b1215-GRAB", "c090-ORKS", "d1230-JAPAN", "e1230-LATEINAMERIKA", "f1230-AEGYPTEN", "g114-LOVECRAFT", "h117-PFOTENREICH").map { it to GZIPInputStream(javaClass.getResourceAsStream("/saves/$it.json.gz")!!).reader().readText() }
        val bad = files.flatMap { (n, s) -> check(n, s, if (dir != null) 400 else 1200) }
        println("ALTE STÄNDE ${files.size}, Fehler ${bad.size}"); bad.take(60).forEach { println("ALT $it") }
        assertTrue(bad.isEmpty(), bad.take(5).joinToString("\n"))
    }
}
