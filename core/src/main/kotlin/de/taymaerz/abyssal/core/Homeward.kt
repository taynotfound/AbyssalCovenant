package de.taymaerz.abyssal.core

import kotlin.math.min
import org.json.JSONObject

/** So viele treten zusammen ein: anfangs drei, spät sechs. */
internal fun Game.squadSize(): Int = min(6, 3 + waveIndex / 10)

/**
 * Abstand bis zum nächsten Helden, wenn noch [left] warten. Die Lichtwacht kommt in Trupps: dicht hintereinander,
 * dann eine Pause. Im Schnitt so schnell wie einer nach dem anderen im Abstand [pace].
 */
internal fun Game.nextEntry(left: Int, pace: Float): Float {
    val n = squadSize(); val close = min(pace, 0.35f)
    return if (left % n == 0) pace * n - close * (n - 1) else close
}

/** Nach der Welle geht jeder dorthin zurück, wo er vorher war. Am Eingang lagert niemand: Von dort geht es zum Herzstein. */
internal const val GATE_CAMP = 6f

/** Beginn einer Welle: Jeder merkt sich seinen Platz. */
internal fun Game.rememberCamps() {
    for (c in creatures) if (c.state == CreatureState.AKTIV && c.camp < 0) c.camp = if (atEntrance(c.x, c.y)) idx(heartX, heartY - 2) else tileOf(c.x, c.y)
}

private fun Game.atEntrance(x: Float, y: Float) = dist(x, y, heartX + 0.5f, heartY + 0.5f) > GATE_CAMP && dist(x, y, gateX + 0.5f, gateY + 0.5f) < GATE_CAMP

/** Der Heimweg von [c], leer wenn er schon da ist oder nirgends hin muss. */
internal fun Game.homePath(c: Creature): List<Int> {
    if (waveActive || c.sentry >= 0) return emptyList()
    if (c.camp < 0 && c.repath <= 0f && atEntrance(c.x, c.y)) c.camp = idx(heartX, heartY - 2)
    if (rally >= 0 && !c.isHerald && battalionOf(c)?.duty != Duty.VERTEIDIGUNG && dist(rally % W + 0.5f, rally / W + 0.5f, c.x, c.y) > RALLY_ROOM) { if (c.repath <= 0f) c.camp = rally else return emptyList() }
    val to = c.camp; if (to < 0) return emptyList()
    val near = dist(to % W + 0.5f, to / W + 0.5f, c.x, c.y) < 2.5f
    val path = if (near || !walkable(to)) emptyList() else bfsPath(tileOf(c.x, c.y), to, ferryFree(c))
    if (path.isEmpty()) c.camp = -1
    return path
}

/**
 * Der selbstständige Hauptheld rennt nicht allein voraus: Er wartet, bis genug Kämpfer näher am Feind sind als er.
 * Ist ein Feind schon bei ihm oder hat er kaum Leute, kämpft er sofort.
 */
internal fun Game.staysBehind(c: Creature): Boolean {
    val foe = heroes.minByOrNull { dist(it.x, it.y, c.x, c.y) } ?: return false
    val gap = dist(foe.x, foe.y, c.x, c.y)
    if (gap <= c.range + 3f) return false
    val troops = creatures.filter { it !== c && it.fighting && !it.posted && it.post < 0 && battalionOf(it)?.duty != Duty.VERTEIDIGUNG }
    val need = min(4, troops.size / 2)
    return need > 0 && troops.count { dist(foe.x, foe.y, it.x, it.y) < gap - 1f } < need
}

// ---------------------------------------------------------------- Sammelpunkt

/** So weit verteilt sich die Truppe um den Sammelpunkt, und so nah muss der Feind kommen, damit sie losschlägt. */
internal const val RALLY_ROOM = 4f
internal const val RALLY_ALERT = 8f

/** Setzt den Sammelpunkt; noch einmal auf dasselbe Feld nimmt ihn weg. Gibt den Grund zurück, wenn es nicht geht. */
fun Game.setRally(x: Int, y: Int): String? {
    if (!inside(x, y)) return tr("Hier geht das nicht.", "Not here.")
    val i = idx(x, y)
    if (i == rally) { clearRally(); return null }
    if (!own(x, y)) return tr("Der Sammelpunkt muss in deinem Berg liegen.", "The rally point has to be inside your mountain.")
    if (!walkable(i)) return tr("Hier kann niemand stehen.", "Nobody can stand here.")
    if (atEntrance(x + 0.5f, y + 0.5f)) return tr("Zu nah am Eingang: Dort überrennt euch die Lichtwacht.", "Too close to the entrance: the Lightwatch would overrun you there.")
    if (bfsPath(idx(heartX, heartY - 2), i).isEmpty() && i != idx(heartX, heartY - 2)) return tr("Von deinem Herzstein führt kein Weg dorthin.", "No path leads there from your Heartstone.")
    rally = i
    for (c in creatures) { c.camp = -1; c.repath = 0f; if (heroes.isEmpty()) c.path = emptyList() }
    return null
}

fun Game.clearRally() {
    rally = -1
    // Wer dort stand, geht wieder zum Herzstein.
    for (c in creatures) if (!c.isHerald && c.state == CreatureState.AKTIV) c.camp = idx(heartX, heartY - 2)
}

/** Wo die Truppe steht, wenn sie die Stellung hält. */
internal fun Game.linePlace(c: Creature): Int = if (rally < 0 || battalionOf(c)?.duty == Duty.VERTEIDIGUNG) idx(heartX, heartY - 2) else rally

internal fun Game.rallyJson(): JSONObject? = if (rally < 0 && !holdLine) null else JSONObject().put("hold", holdLine).apply { if (rally >= 0) { put("x", rally % W); put("y", rally / W) } }

internal fun Game.readRally(o: JSONObject?, dx: Int, dy: Int) {
    holdLine = o?.optBoolean("hold") ?: false; rally = -1
    if (o == null || !o.has("x")) return
    val x = o.optInt("x", -1) + dx; val y = o.optInt("y", -1) + dy
    if (inside(x, y) && walkable(x, y)) rally = idx(x, y)
}

/** Steht der Feind herum und niemand kämpft, verliert die Truppe nach [LIMIT] Sekunden die Geduld und rückt aus. */
internal class Patience {
    private var quiet = 0f; private var best = 0f; private var low = Float.MAX_VALUE; private var count = 0; private var hits = 0
    var gone = false
        private set

    fun tick(g: Game, dt: Float) {
        if (g.heroes.isEmpty()) { quiet = 0f; best = 0f; low = Float.MAX_VALUE; count = 0; gone = false; return }
        if (g.heroes.size > count) low = Float.MAX_VALUE
        count = g.heroes.size
        val far = g.heroes.maxOf { g.progressOf(it) }; val now = g.heroes.sumOf { it.hp.toDouble() }.toFloat()
        // Es zählt nur ein neuer Tiefstand: Heilt ihre Priesterin weg, was ein Turm anrichtet, geht nichts voran.
        if (far > best + 0.01f || now < low - 1f || g.blows != hits) quiet = 0f else quiet += dt
        best = maxOf(best, far); low = minOf(low, now); hits = g.blows
        if (g.heroes.all { g.beyondGate(it) }) quiet = 0f
        if (quiet > LIMIT) gone = true
    }
    companion object { const val LIMIT = 15f }
}
