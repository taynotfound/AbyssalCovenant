package de.taymaerz.abyssal.core

import kotlin.math.min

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
    if (waveActive) return emptyList()
    if (c.camp < 0 && c.repath <= 0f && atEntrance(c.x, c.y)) c.camp = idx(heartX, heartY - 2)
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
