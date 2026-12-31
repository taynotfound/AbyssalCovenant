package de.taymaerz.abyssal.core

import java.util.PriorityQueue
import kotlin.math.exp
import kotlin.math.max

/**
 * Das Gedächtnis der Lichtwacht: Sie lernt aus jeder Welle.
 *
 * 1. Gefahrenkarte: Jeder Treffer und jeder Tod eines Helden erhöht die Gefahr des Feldes
 *    (und schwächer der Nachbarn). Die Wegsuche der Helden rechnet diese Gefahr als Kosten ein,
 *    vorsichtige Helden stärker als mutige. Zwischen den Wellen verblasst die Erinnerung.
 * 2. Einheitengewichte: Für jeden Heldentyp wird gemessen, wie viel Schaden er anrichtet und
 *    wie weit er kommt. Die Gewichte werden nach jeder Welle nachgeführt (gleitender Mittelwert)
 *    und bestimmen per Softmax, welche Verstärkung die nächste Welle bekommt.
 */
class Lichtwacht(private val w: Int = Game.TW, private val h: Int = Game.TH) {
    val danger = FloatArray(w * h)
    val weights = FloatArray(HeroType.entries.size) { 1f }
    private val dealt = FloatArray(HeroType.entries.size)
    private val progress = FloatArray(HeroType.entries.size)
    private val spawned = IntArray(HeroType.entries.size)
    var wavesLearned = 0

    /** Zwischenstand der laufenden Welle, damit nach dem Laden auch daraus gelernt wird. */
    internal fun waveNotes(): List<FloatArray> = listOf(dealt, progress, FloatArray(spawned.size) { spawned[it].toFloat() })
    internal fun readNotes(n: List<List<Float>>) {
        fun fill(k: Int, put: (Int, Float) -> Unit) { n.getOrNull(k)?.take(spawned.size)?.forEachIndexed { i, v -> put(i, v.coerceAtLeast(0f)) } }
        fill(0) { i, v -> dealt[i] = v }; fill(1) { i, v -> progress[i] = v }; fill(2) { i, v -> spawned[i] = v.toInt() }
    }

    fun recordHit(tile: Int, amount: Float) = learn(tile, amount * 0.05f)

    fun recordDeath(tile: Int) = learn(tile, 3f)

    private fun learn(tile: Int, v: Float) {
        if (tile !in danger.indices) return
        danger[tile] = (danger[tile] + v).coerceAtMost(12f)
        val x = tile % w; val y = tile / w
        for ((dx, dy) in NEIGHBORS) {
            val nx = x + dx; val ny = y + dy
            if (nx in 0 until w && ny in 0 until h) {
                val n = ny * w + nx
                danger[n] = (danger[n] + v * 0.35f).coerceAtMost(12f)
            }
        }
    }

    fun recordSpawn(t: HeroType) { spawned[t.ordinal]++ }
    fun recordDealt(t: HeroType, amount: Float) { dealt[t.ordinal] += amount }
    /** [fraction]: 0 = am Tor gestorben, 1 = bis zum Herzstein gekommen. */
    fun recordProgress(t: HeroType, fraction: Float) { progress[t.ordinal] += fraction }

    /** Wertet die Welle aus und liefert einen kurzen Bericht, was gelernt wurde. */
    fun endWave(): String {
        wavesLearned++
        var bestType: HeroType? = null
        var best = -1f
        for (t in HeroType.entries) {
            val n = spawned[t.ordinal]
            if (n == 0) continue
            val cost = t.stats.hp / 40f
            val score = (dealt[t.ordinal] / n / 20f + progress[t.ordinal] / n * 2f) / cost
            weights[t.ordinal] = weights[t.ordinal] * 0.6f + score.coerceIn(0.05f, 4f) * 0.4f
            if (score > best) { best = score; bestType = t }
        }
        val avoided = danger.count { it > 1.5f }
        for (i in danger.indices) danger[i] *= 0.75f
        dealt.fill(0f); progress.fill(0f); spawned.fill(0)
        return buildString {
            append(tr("Bruder Aldric wertet die Welle aus.", "Brother Aldric reviews the wave."))
            if (avoided > 0) append(tr("\nDie Lichtwacht merkt sich $avoided gefährliche Felder und sucht neue Wege.", "\nThe Lightwatch remembers $avoided dangerous tiles and looks for new paths."))
            bestType?.let { append(tr("\nAm besten schlugen sich: ${it.label}. Davon kommen mehr.", "\nThe best performers: ${it.label}. More of them will come.")) }
        }
    }

    /** Verstärkung zusätzlich zur festen Welle, gewählt nach den gelernten Gewichten. */
    fun reinforcements(waveIndex: Int, rng: kotlin.random.Random): List<HeroType> {
        if (wavesLearned == 0) return emptyList()
        val count = when (waveIndex) { 0, 1 -> 1; 2, 3 -> 2; else -> 2 }
        val pool = listOf(HeroType.KNAPPE, HeroType.BOGEN, HeroType.SCHILDRITTER).let {
            if (waveIndex >= 3) it + HeroType.PRIESTERIN else it
        }
        val expW = pool.map { exp(weights[it.ordinal].toDouble() * 1.5).toFloat() }
        val sum = expW.sum()
        return List(count) {
            var r = rng.nextFloat() * sum
            var pick = pool.last()
            for ((i, w) in expW.withIndex()) { r -= w; if (r <= 0f) { pick = pool[i]; break } }
            pick
        }
    }

    /**
     * Kostenfeld zum Herzstein (Dijkstra). [caution] gewichtet die gelernte Gefahr:
     * 0 = ignoriert sie, 1 = meidet sie deutlich.
     */
    fun field(g: Game, caution: Float, out: FloatArray) {
        out.fill(Float.MAX_VALUE)
        val pq = PriorityQueue<Long>()
        fun push(i: Int, c: Float) { out[i] = c; pq.add((java.lang.Float.floatToIntBits(c).toLong() shl 32) or i.toLong()) }
        for (i in 0 until w * h) {
            if (!g.walkable(i)) continue
            val x = i % w; val y = i / w
            if (!g.own(x, y)) continue
            if (NEIGHBORS.any { (dx, dy) -> g.inside(x + dx, y + dy) && g.tiles[g.idx(x + dx, y + dy)] == Tile.HEART }) push(i, 0f)
        }
        while (pq.isNotEmpty()) {
            val e = pq.poll()
            val i = (e and 0xffffffffL).toInt()
            val c = java.lang.Float.intBitsToFloat((e ushr 32).toInt())
            if (c > out[i]) continue
            val x = i % w; val y = i / w
            for ((dx, dy) in NEIGHBORS) {
                val nx = x + dx; val ny = y + dy
                if (!g.inside(nx, ny)) continue
                val n = g.idx(nx, ny)
                if (!g.walkable(n)) continue
                val nc = c + 1f + caution * danger[n]
                if (nc < out[n]) push(n, nc)
            }
            // Treppen: die andere Etage liegt einen Schritt weiter.
            if (g.shafts.isNotEmpty()) g.shafts[i]?.let { n -> if (c + 1f < out[n]) push(n, c + 1f) }
        }
    }

    fun maxDanger(): Float = max(0.01f, danger.maxOrNull() ?: 0f)

    companion object {
        val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        fun caution(t: HeroType) = when (t) {
            HeroType.KNAPPE -> 0.6f
            HeroType.BOGEN -> 1.0f
            HeroType.SCHILDRITTER -> 0.3f
            HeroType.PRIESTERIN -> 1.2f
            HeroType.PALADIN -> 0.15f
            HeroType.ALDRIC -> 0.1f
            // Fallen sind sein Beruf, sie soll keine suchen.
            HeroType.SPRENGMEISTER -> 0f
            HeroType.BANNER -> 0.8f
        }
    }
}
