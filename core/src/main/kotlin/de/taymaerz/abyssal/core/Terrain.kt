package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/**
 * Gelände, das mitkämpft: Nischen im Fels (zu einem Drittel ausgehöhlt, mit Wandfallen), Fallen im tiefen
 * Wasser, der Heilkräutergarten, Burggräben, die jede Einheit zuschütten kann, und Fährkähne.
 */
object Terrain {
    /** Eine Nische kostet ein Drittel der Arbeit und bringt ein Drittel des Basalts; der Rest folgt beim Ausgraben. */
    const val NICHE_SHARE = 1f / 3f
    /** So nah muss ein Held einer Wasserfalle kommen. */
    const val WATER_REACH = 1.7f
    const val WATER_COOLDOWN = 4f
    /** Schüttleistung je Sekunde: watende Angreifer (Belagerer doppelt) und der eigene Schütttrupp. */
    const val WADE_FILL = 8f
    const val CREW_FILL = 12f
    const val CREW = 3
    const val HERB_REACH = 3f
    /** Jede Fähre besteht aus vier Kähnen, jeder Kahn trägt eine Einheit. */
    const val SEATS_PER_FERRY = 4
}

// ---------------------------------------------------------------- Nischen

fun Game.isNiche(i: Int): Boolean = i in tiles.indices && tiles[i] == Tile.NISCHE

/** Markiert ein einzelnes Felsfeld zum Aushöhlen (oder nimmt die Markierung zurück). Liefert den Grund, wenn es nicht geht. */
fun Game.markNiche(x: Int, y: Int, mark: Boolean): String? {
    if (!inside(x, y)) return null
    locked(x, y)?.let { return it }
    if (!own(x, y)) return tr("Nischen gehen nur im eigenen Gebiet.", "Niches only work in your own territory.")
    val i = idx(x, y)
    if (!mark) { if (nicheMark[i]) { nicheMark[i] = false; digMark[i] = false }; return null }
    if (tiles[i] == Tile.NISCHE) return tr("Hier ist schon eine Nische. Tippe sie mit der Hand an, um sie zu bestücken.", "There is already a niche here. Tap it with the hand to fit it out.")
    if (tiles[i] != Tile.ROCK) return tr("Nischen gehen nur in gewöhnlichem Fels.", "Niches only work in ordinary rock.")
    nicheMark[i] = true; digMark[i] = true
    return null
}

/** Der Wichtel ist mit dem Drittel fertig. */
internal fun Game.nicheDug(i: Int) {
    tiles[i] = Tile.NISCHE
    nicheMark[i] = false; digMark[i] = false
    wallParts[i] = 0; wallCd[i] = 0f
    basalt += Balance.BASALT_PER_DIG * Terrain.NICHE_SHARE
    effects += Effect(EffectKind.DIG, i % W + 0.5f, i / W + 0.5f, 0f, 0f, 0xFFB090D0.toInt(), 0.4f, 0.6f)
    mapVersion++
    clampResources()
}

// ---------------------------------------------------------------- Gräben

fun Game.isMoat(i: Int): Boolean = building.getOrElse(i) { -1 }.let { it >= 0 && BuildingType.entries[it].trampled }

/** Bestellt einen Schütttrupp für das Grabenfeld oder schickt ihn wieder weg. */
fun Game.orderFill(i: Int): String? {
    if (!isMoat(i)) return tr("Hier ist kein Graben.", "There is no moat here.")
    fillMark[i] = !fillMark[i]
    crewTimer = 0f
    return null
}

/** Dasselbe für den ganzen zusammenhängenden Graben. */
fun Game.orderFillRun(i: Int): String? {
    if (!isMoat(i)) return tr("Hier ist kein Graben.", "There is no moat here.")
    for (k in wallRun(i)) fillMark[k] = true
    crewTimer = 0f
    return null
}

/** Schaufelt [amount] in den Graben. Ist er voll, wird daraus ein Gang. */
internal fun Game.fillMoat(i: Int, amount: Float, foe: Boolean) {
    structureHp[i] -= amount
    if (structureHp[i] > 0f) return
    building[i] = -1; structureHp[i] = 0f; wallParts[i] = 0; fillMark[i] = false
    mapVersion++; buildEvents++
    effects += Effect(EffectKind.DIG, i % W + 0.5f, i / W + 0.5f, 0f, 0f, 0xFF8E7660.toInt(), 0.5f, 0.8f)
    effects += Effect(EffectKind.TEXT, i % W + 0.5f, i / W + 0.2f, 0f, 0f, 0xFFD8B080.toInt(), 1.3f, 0f, tr("Zugeschüttet!", "Filled in!"))
    if (foe) log(tr("Die Angreifer haben ein Stück Graben zugeschüttet.", "The attackers have filled in a stretch of moat."))
}

/** Was im Graben auf Feld [i] mit den Watenden geschieht. Alle 0,25 s. */
internal fun Game.moatActs(i: Int, span: Float, mult: Float, waders: List<Hero>) {
    wallCd[i] -= span
    if (waders.isEmpty()) return
    val part = wallPart(i)
    if (part != null && wallCd[i] <= 0f) when (part) {
        WallPart.PFLOECKE -> {
            wallCd[i] = 1f
            for (h in waders) { h.slow = max(h.slow, 1.5f); blaming(Fatality.AUFGESPIESST) { hurtHero(h, 7f * mult, DamageType.STICH) } }
        }
        WallPart.KROKODIL -> {
            wallCd[i] = 6f
            val h = waders.maxBy { it.hp }
            h.stun = max(h.stun, 1.2f)
            effects += Effect(EffectKind.TEXT, h.x, h.y - 0.8f, 0f, 0f, 0xFF9BE070.toInt(), 1.1f, 0f, tr("Schnapp!", "Snap!"))
            blaming(Fatality.ZERRISSEN) { hurtHero(h, 26f * mult, DamageType.STICH) }
        }
        else -> {}
    }
    // Wer drinsteht, wirft auch gleich Schutt hinein – Belagerer doppelt.
    val shovels = waders.sumOf { if (it.hp <= 0f) 0.0 else if (it.type.stats.role == Role.BELAGERER) 2.0 else 1.0 }.toFloat()
    if (shovels > 0f) fillMoat(i, Terrain.WADE_FILL * shovels * span, foe = true)
}

/** Teilt je bestelltem Grabenfeld die nächsten freien Kreaturen ein. */
private fun Game.assignCrews() {
    fillCrew.clear()
    if (heroes.isNotEmpty() || fillMark.none { it }) return
    val free = creatures.filter { it.fighting && !it.isHerald && !it.held && it.post < 0 }.toMutableList()
    for (i in fillMark.indices) {
        if (!fillMark[i]) continue
        if (!isMoat(i)) { fillMark[i] = false; continue }
        if (free.isEmpty()) return
        val x = i % W + 0.5f; val y = i / W + 0.5f
        for (c in free.sortedBy { dist(it.x, it.y, x, y) }.take(Terrain.CREW)) { free -= c; fillCrew[c.id] = i }
    }
}

/** Zug einer Kreatur im Schütttrupp. true: beschäftigt. */
internal fun Game.fillErrand(c: Creature, dt: Float): Boolean {
    val i = fillCrew[c.id] ?: return false
    if (!isMoat(i) || !fillMark[i]) { fillCrew.remove(c.id); c.path = emptyList(); return false }
    val x = i % W + 0.5f; val y = i / W + 0.5f
    if (dist(c.x, c.y, x, y) <= 1.2f) {
        c.path = emptyList(); c.facing = if (x >= c.x) 1f else -1f
        if (c.attackAnim <= 0f) c.attackAnim = 0.4f
        fillMoat(i, Terrain.CREW_FILL / Terrain.CREW * dt, foe = false)
        return true
    }
    if (c.path.isEmpty() || c.path.last() != i) c.path = bfsPath(tileOf(c.x, c.y), i, ferryFree(c))
    if (c.path.isEmpty()) return false
    if (moveAlong(c.path.first(), c.speed, dt, c.x, c.y) { nx, ny -> if (nx != c.x) c.facing = if (nx > c.x) 1f else -1f; c.x = nx; c.y = ny }) c.path = c.path.drop(1)
    return true
}

// ---------------------------------------------------------------- Fähren

val Game.ferrySeats: Int get() = (ships[ShipType.FAEHRE] ?: 0) * Terrain.SEATS_PER_FERRY

internal fun Game.onWater(x: Float, y: Float): Boolean = tiles[tileOf(x, y)] == Tile.WASSER

/** Sitzt die Kreatur gerade im Kahn? */
fun Game.afloat(c: Creature): Boolean = onWater(c.x, c.y)

/** Seen, an denen eine eigene Werft steht: Nur dort liegen Kähne. */
internal fun Game.ferryLake(): BooleanArray {
    if (ferryVersion == mapVersion) return ferryWater
    ferryVersion = mapVersion
    ferryWater.fill(false)
    val queue = ArrayDeque<Int>()
    fun add(x: Int, y: Int) { if (!inside(x, y)) return; val n = idx(x, y); if (tiles[n] == Tile.WASSER && !ferryWater[n]) { ferryWater[n] = true; queue += n } }
    for (i in building.indices) if (building[i] == BuildingType.WERFT.ordinal) for ((x, y) in neighbors(i % W, i / W)) add(x, y)
    while (queue.isNotEmpty()) { val i = queue.removeFirst(); for ((x, y) in neighbors(i % W, i / W)) add(x, y) }
    return ferryWater
}

/** Ist für [c] noch ein Kahn frei? Wer schon schwimmt, darf immer weiter. */
internal fun Game.ferryFree(c: Creature): Boolean {
    if (afloat(c)) return true
    val seats = ferrySeats
    if (seats <= 0) return false
    return creatures.count { it !== c && it.fighting && (afloat(it) || it.path.firstOrNull()?.let { n -> tiles[n] == Tile.WASSER } == true) } < seats
}

/** Vor dem Einsteigen: Ist inzwischen alles besetzt, sucht die Kreatur einen anderen Weg. */
internal fun Game.boardOrWait(c: Creature) {
    val next = c.path.firstOrNull() ?: return
    if (tiles[next] == Tile.WASSER && !ferryFree(c)) { c.path = emptyList(); c.repath = 0f }
}

// ---------------------------------------------------------------- Takt

/** Nischen und Wasserfallen. Alle 0,25 s, zusammen mit den Wehrbauten. */
internal fun Game.updateNiches(span: Float) {
    val mult = 1f + mods.tower
    for (i in tiles.indices) when (tiles[i]) {
        // Der Burggraben bremst wie bisher weit um sich; im Graben selbst wird gewatet, gestochen und geschaufelt.
        Tile.FLOOR -> if (building[i] == BuildingType.BURGGRABEN.ordinal) {
            val waders = heroes.filter { tileOf(it.x, it.y) == i }
            for (h in waders) { h.cooldown = max(h.cooldown, 0.35f); h.wet = Reaction.WET }
            moatActs(i, span, mult, waders)
        }
        Tile.NISCHE -> if (wallParts[i] > 0) wallPartActs(i, span, mult, braziers(i % W + 0.5f, i / W + 0.5f, Defenses.BRAZIER_REACH))
        Tile.WASSER -> if (trap[i] >= 0) {
            wallCd[i] -= span
            if (trapUses[i] <= 0 || wallCd[i] > 0f) continue
            val x = i % W + 0.5f; val y = i / W + 0.5f
            val h = heroes.filter { it.hp > 0f && dist(it.x, it.y, x, y) <= Terrain.WATER_REACH }.minByOrNull { dist(it.x, it.y, x, y) } ?: continue
            wallCd[i] = Terrain.WATER_COOLDOWN
            effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFF60C0E0.toInt(), 0.3f, missile = Missile.WASSER)
            h.wet = Reaction.WET
            triggerTrap(h, i)
        }
        else -> {}
    }
}

/** Heilung je Sekunde im Umkreis des Gartens, 0 wenn er zu klein ist. */
fun Game.herbHealing(): Float = if (!roomWorks(RoomType.HEILGARTEN)) 0f else min(8f, 2f + roomTiles(RoomType.HEILGARTEN) * 0.15f)
/** Um wie viel schneller Verwundete genesen: bei 27 Feldern doppelt so schnell. */
fun Game.herbRecovery(): Float = if (!roomWorks(RoomType.HEILGARTEN)) 0f else min(1f, roomTiles(RoomType.HEILGARTEN) / 27f)

/** Jede Sekunde: Schütttrupps einteilen, Heilkräuter wirken. */
internal fun Game.updateTerrain(dt: Float) {
    crewTimer -= dt
    if (crewTimer > 0f) return
    val span = 1f - max(crewTimer, -1f)
    crewTimer = 1f
    assignCrews()
    val heal = herbHealing()
    if (heal <= 0f) return
    val more = herbRecovery()
    for (c in creatures) if (c.state == CreatureState.VERWUNDET) {
        if (c.injuredUntilMs > 0L) c.injuredUntilMs = max(1L, c.injuredUntilMs - (more * span * 1000f).toLong())
        else if (!waveActive) c.timer -= more * span
    }
    val beds = room.indices.filter { room[it] == RoomType.HEILGARTEN.ordinal }
    for (c in creatures) if (c.fighting && c.hp < c.maxHp && beds.any { dist(it % W + 0.5f, it / W + 0.5f, c.x, c.y) <= Terrain.HERB_REACH }) {
        c.hp = min(c.maxHp, c.hp + heal * span)
        if (heroes.isNotEmpty()) effects += Effect(EffectKind.TEXT, c.x, c.y - 0.7f, 0f, 0f, 0xFF80E060.toInt(), 0.7f, 0f, "+${heal.toInt()}")
    }
}

/** Morgens: Im Wasser wächst nach, was gestern zugebissen hat. */
internal fun Game.terrainNewDay() {
    for (i in trap.indices) if (trap[i] >= 0) TrapType.entries[trap[i]].let { if (it.water && trapUses[i] < it.uses) { trapUses[i] = it.uses; mapVersion++ } }
}
