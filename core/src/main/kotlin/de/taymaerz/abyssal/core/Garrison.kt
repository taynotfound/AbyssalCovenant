package de.taymaerz.abyssal.core

import kotlin.math.max

/**
 * Die Grundgarnison: An jedem Eingang stehen zuerst [Game.sentriesPerGate] Kreaturen auf Posten. Sie bleiben defensiv,
 * auch wenn du selbst angreifst – erst was darüber hinaus bereitsteht, darf auf einen Feldzug.
 */
object Garrison {
    const val DEFAULT = 2
    const val MAX = 5
    /** So nah muss ein Feind kommen, damit eine Wache ihren Posten verlässt. */
    const val ALERT = 5f
    /** So viele Felder hinter dem Eingang stehen die Wachen. */
    const val INSIDE = 7
    /** Auf Posten kämpft es sich aus der Deckung. */
    const val COVER = 0.85f
    const val COVER_RANGE = 5f
}

/** Ein Eingang in dein Gebiet: das Feld, durch das der Feind kommt, und die Posten dahinter. */
class Entrance(val tile: Int, val posts: List<Int>)

/** Alle Eingänge deines Gebiets: das Tor und alles, worüber ein Feind sonst zu deinem Herzstein kommt. Gecacht je Kartenstand. */
fun Game.entrances(): List<Entrance> {
    if (entranceVersion == mapVersion) return entranceCache
    val heart = idx(heartX, heartY - 2)
    val from = buildList {
        add(idx(gateX, gateY)); if (versus) add(idx(stairX, stairY))
        for (n in npcs + villages) if (n.hostile && n.hallDone) add(idx(n.stairX, n.stairY))
        for (f in openHoles()) add(holes[f])
    }
    val out = mutableListOf<Entrance>()
    for (i in from) {
        if (i !in tiles.indices || !walkable(i)) continue
        val inside = (listOf(i) + bfsPath(i, heart)).dropWhile { !own(it % W, it / W) }
        if (inside.size < 2 || inside.last() != heart) continue
        val door = inside.first()
        if (out.any { e -> dist(e.tile % W + 0f, e.tile / W + 0f, door % W + 0f, door / W + 0f) < 4f }) continue
        val at = Garrison.INSIDE.coerceAtMost((inside.size - 1) / 2)
        val near = inside.subList(max(0, at - 1), (at + Garrison.MAX).coerceAtMost(inside.size))
        out += Entrance(door, near)
    }
    entranceVersion = mapVersion; entranceCache = out
    return out
}

/** So viele Wachen verlangt die Grundgarnison insgesamt. */
fun Game.garrisonNeed(): Int = entrances().size * sentriesPerGate

/** Kann [c] auf Posten stehen? */
private fun Game.canGuard(c: Creature) = c.state == CreatureState.AKTIV && !c.isHerald && !c.allied && c.hp > 0f

/** Alle, die gerade Wache schieben. */
fun Game.sentries(): List<Creature> = creatures.filter { it.sentry >= 0 && canGuard(it) }

/** Jede Sekunde: Posten besetzen. Zäh vor zerbrechlich, freie Kreaturen vor Bataillonen, Angriffstrupps zuletzt. */
fun Game.postSentries() {
    val doors = if (sentriesPerGate == 0) emptyList() else entrances()
    for (c in creatures) if (c.sentry >= 0 && (!canGuard(c) || c.post >= 0 || doors.none { it.tile == c.sentry })) c.sentry = -1
    fun rank(c: Creature) = (when (battalionOf(c)?.duty) { Duty.ANGRIFF -> 2000f; Duty.VERTEIDIGUNG -> 500f; null -> 0f }) +
        (when (c.stats.role) { Role.FRONT -> 0f; Role.FERN -> 200f; Role.STUETZE -> 400f; Role.BELAGERER -> 300f }) - c.maxHp * 0.1f
    for (d in doors) {
        val here = creatures.filter { it.sentry == d.tile }
        if (here.size > sentriesPerGate) here.sortedBy(::rank).drop(sentriesPerGate).forEach { it.sentry = -1 }
    }
    // Reihum, damit kein Eingang leer bleibt, solange ein anderer schon zwei hat.
    val free = creatures.filter { canGuard(it) && it.sentry < 0 && it.post < 0 && it.held.not() }.sortedBy(::rank).toMutableList()
    for (k in 1..sentriesPerGate) for (d in doors) {
        if (free.isEmpty()) return
        if (creatures.count { it.sentry == d.tile } < k) free.removeAt(0).also { it.sentry = d.tile; it.path = emptyList() }
    }
}

/** Zug einer Wache. true: erledigt – sie steht oder geht auf Posten. */
internal fun Game.standGuard(c: Creature, dt: Float): Boolean {
    if (c.sentry < 0) return false
    val e = entrances().firstOrNull { it.tile == c.sentry } ?: return false
    val k = creatures.filter { it.sentry == c.sentry }.indexOf(c).coerceAtLeast(0)
    val to = e.posts[k % e.posts.size]; val x = to % W + 0.5f; val y = to / W + 0.5f
    if (heroes.isNotEmpty()) {
        if (patience.gone) return false
        if (heroes.any { dist(it.x, it.y, c.x, c.y) <= max(Garrison.ALERT, c.range) || dist(it.x, it.y, x, y) <= Garrison.ALERT || dist(it.x, it.y, heartX + 0.5f, heartY + 0.5f) <= Duty.HOLD }) return false
    } else { c.spears = Spears.of(c.body); c.amok = 0f; c.hp = minOf(c.maxHp, c.hp + 5f * dt) }
    c.camp = -1
    if (dist(c.x, c.y, x, y) < 0.3f) { c.path = emptyList(); return true }
    c.repath -= dt
    if (c.path.isEmpty() || c.path.last() != to && c.repath <= 0f) { c.repath = 1f; c.path = bfsPath(tileOf(c.x, c.y), to, ferryFree(c)) }
    // Kein Weg dorthin: Dann ist sie so frei wie alle anderen.
    val next = c.path.firstOrNull() ?: if (tileOf(c.x, c.y) == to) to else return false
    if (moveAlong(next, c.speed, dt, c.x, c.y) { nx, ny -> if (nx != c.x) c.facing = if (nx > c.x) 1f else -1f; c.x = nx; c.y = ny }) c.path = c.path.drop(1)
    return true
}

/** Wer nahe seinem Posten kämpft, steckt weniger ein. */
internal fun Game.sentryGuard(c: Creature): Float {
    if (c.sentry < 0) return 1f
    return if (entrances().any { e -> e.tile == c.sentry && e.posts.any { dist(it % W + 0.5f, it / W + 0.5f, c.x, c.y) <= Garrison.COVER_RANGE } }) Garrison.COVER else 1f
}

/** Erst die Grundgarnison, dann der Angriff: Warum [team] noch nicht losdarf, sonst null. */
fun Game.garrisonProblem(team: List<Creature>): String? {
    val need = garrisonNeed()
    if (need == 0) return null
    val stay = creatures.count { canGuard(it) && it !in team }
    if (stay >= need) return null
    return tr("Erst die Grundgarnison: $sentriesPerGate je Eingang, also $need Kreaturen, müssen daheim bleiben. Dann wären es nur $stay.",
        "Base garrison first: $sentriesPerGate per entrance, so $need creatures must stay home. Only $stay would remain.")
}

/** Steht [h] noch vor deinem Gebiet? Dann lässt ihn die Truppe erst einmal kommen. */
internal fun Game.beyondGate(h: Hero): Boolean = pvp?.behind == true && h.x.toInt().let { x -> val y = h.y.toInt(); !own(x, y) && dist(h.x, h.y, gateX + 0.5f, gateY + 0.5f) > 2.5f }
