package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Wehr: Mauern, Torhäuser und Geschütze.
 *
 * - Mauern und Tore halten Helden auf – sie schlagen erst darauf ein, bevor sie weiterkommen.
 * - Wehrgang: Eigene Kreaturen, die direkt an einer Mauer oder einem Torhaus stehen, kämpfen
 *   von oben – mehr Reichweite und Deckung.
 * - Die Speerschleuder trifft weit und hart, der Steinwerfer trifft ganze Gruppen.
 * - Der Wassergraben lässt Helden waten; dabei können sie nicht schlagen.
 * - Der Pechkessel gießt siedendes Pech; ein Feuerbecken oder Feuerkorb in der Nähe entzündet es,
 *   das Feuerbecken lässt außerdem Bolzen und Pfeile brennen.
 * - Wehrbauten lassen sich in drei Stufen ausbauen; Mauern zieht man als ganze Linie.
 */
object Defenses {
    /** Wie weit ein Feuerbecken reicht. */
    const val BRAZIER_REACH = 4f
    /** Wehrgang: Reichweite +1,5 Felder, nur 60 % Schaden. */
    const val WALL_RANGE = 1.5f
    const val WALL_COVER = 0.6f
    const val MAX_LEVEL = 3
    /** Je Ausbaustufe: +35 % Schaden, +25 % Lebenspunkte. */
    const val LEVEL_DAMAGE = 0.35f
    const val LEVEL_HP = 0.25f
    /** Höchstens so viele Felder auf einmal beim Ziehen einer Mauerlinie. */
    const val LINE_MAX = 24

    fun upgradeCost(type: BuildingType, level: Int): Pair<Int, Int> =
        (type.basalt * (level + 1)) to (max(10, type.gold) * (level + 1))
}

/** Wie viel ein Bauwerk oder Raumfeld aushält (mit Forschung und Ausbaustufe). */
fun Game.structureMax(i: Int): Float {
    if (i !in building.indices) return 0f
    val b = building[i]
    if (b < 0) return if (room[i] >= 0) Balance.STRUCTURE_HP_ROOM else 0f
    val t = BuildingType.entries[b]
    val wall = if (t.engine == Engine.WALL || t.engine == Engine.GATEHOUSE) 1f + mods.wall else 1f
    return (t.hp + (if (wallPart(i)?.tower == true) Walls.TOWER_HP else 0f)) * wall * (if (isWall(i) && faction.wallStyle == WallStyle.STEIN) 1.25f else 1f) * (1f + engineLevel[i] * Defenses.LEVEL_HP)
}

private val Game.engineTimers: FloatArray get() = engineCd

/** Wehrbauten wirken. Alle 0,25 s. */
internal fun Game.updateEngines(dt: Float) {
    engineTick += dt
    if (engineTick < 0.25f) return
    val span = engineTick
    engineTick = 0f
    updateGarrison(span)
    // Wehrgang zuerst zurücksetzen – er gilt nur, solange die Kreatur an der Mauer steht.
    for (c in creatures) c.onWall = c.posted
    updateNiches(span)
    if (building.none { it >= 0 && BuildingType.entries[it].engine != null }) return
    val braziers = ArrayList<Int>()
    for (i in building.indices) if (building[i] == BuildingType.FEUERBECKEN.ordinal) braziers += i
    fun lit(i: Int): Boolean {
        val x = i % W + 0.5f; val y = i / W + 0.5f
        return braziers.any { dist(it % W + 0.5f, it / W + 0.5f, x, y) <= Defenses.BRAZIER_REACH }
    }
    val towerMult = (1f + mods.tower) * craftGrowth
    for (i in building.indices) {
        val b = building[i]
        if (b < 0) continue
        val type = BuildingType.entries[b]
        val e = type.engine ?: continue
        val x = i % W + 0.5f; val y = i / W + 0.5f
        val lvl = 1f + engineLevel[i] * Defenses.LEVEL_DAMAGE
        // Wehrgang: Kreaturen direkt an Mauer oder Tor kämpfen von oben.
        if (e == Engine.WALL || e == Engine.GATEHOUSE) {
            for (c in creatures) if (c.fighting && dist(c.x, c.y, x, y) <= 1.1f) c.onWall = true
            wallPartActs(i, span, towerMult * lvl, lit(i))
        }
        engineTimers[i] -= span
        when (e) {
            Engine.WALL, Engine.BRAZIER -> {}
            Engine.MOAT -> {
                val waders = heroes.filter { tileOf(it.x, it.y) == i || dist(it.x, it.y, x, y) < 0.7f }
                // Waten: langsam und ohne Schlag.
                for (h in waders) { h.slow = max(h.slow, 0.6f); h.cooldown = max(h.cooldown, 0.35f) }
                moatActs(i, span, towerMult * lvl, waders)
            }
            Engine.GATEHOUSE -> if (engineTimers[i] <= 0f) {
                val h = heroes.filter { dist(it.x, it.y, x, y) <= 3.5f }.minByOrNull { dist(it.x, it.y, x, y) } ?: continue
                engineTimers[i] = 1.2f
                val fire = lit(i)
                effects += Effect(EffectKind.HIT, x, y, h.x, h.y, if (fire) 0xFFFF8030.toInt() else 0xFFE8DCC2.toInt(), 0.2f)
                hurtHero(h, 5f * towerMult * lvl * (if (fire) 1.25f else 1f), if (fire) DamageType.FEUER else DamageType.STICH)
            }
            Engine.BALLISTA -> if (engineTimers[i] <= 0f) {
                val h = heroes.filter { dist(it.x, it.y, x, y) <= 6.5f }.maxByOrNull { it.hp } ?: continue
                engineTimers[i] = 2.2f
                val load = loadAmmo(true); load.afterHit(h)
                val fire = lit(i)
                effects += Effect(EffectKind.HIT, x, y, h.x, h.y, if (fire) 0xFFFF8030.toInt() else 0xFFB39A7C.toInt(), 0.3f, missile = if (fire) null else Missile.STEIN)
                blaming(Fatality.ANGENAGELT) { hurtHero(h, 24f * load.might() * towerMult * lvl * (if (fire) 1.25f else 1f), if (fire) DamageType.FEUER else DamageType.STICH) }
                // Der Bolzen fährt durch: wer dicht dahinter steht, bekommt den Rest ab.
                heroes.firstOrNull { it !== h && dist(it.x, it.y, h.x, h.y) < 0.9f }?.let { hurtHero(it, 10f * towerMult * lvl, DamageType.STICH) }
            }
            Engine.CATAPULT -> if (engineTimers[i] <= 0f) {
                val inReach = heroes.filter { val d = dist(it.x, it.y, x, y); d in 2f..8.5f }
                val h = inReach.maxByOrNull { o -> heroes.count { dist(it.x, it.y, o.x, o.y) < 1.4f } } ?: continue
                engineTimers[i] = 4f
                val load = loadAmmo(true)
                effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFF8E7660.toInt(), 0.45f, missile = Missile.STEIN)
                effects += Effect(EffectKind.DEATH, h.x, h.y, 0f, 0f, 0xFF8E7660.toInt(), 0.5f, 0.8f)
                for (o in heroes.toList()) if (dist(o.x, o.y, h.x, h.y) < 1.4f) {
                    o.stun = max(o.stun, 0.5f); load.afterHit(o)
                    blaming(Fatality.KEGELN) { hurtHero(o, 18f * load.might() * towerMult * lvl, DamageType.WUCHT) }
                }
            }
            Engine.PITCH -> if (engineTimers[i] <= 0f) {
                if (heroes.none { dist(it.x, it.y, x, y) <= 1.6f }) continue
                engineTimers[i] = 14f
                // Pech fängt auch am Feuerkorb der Burganlagen Feuer; Bolzen und Pfeile brauchen das Feuerbecken.
                val fire = braziers(x, y, Defenses.BRAZIER_REACH)
                effects += Effect(EffectKind.SPELL, x, y, 0f, 0f, if (fire) 0xFFFF6020.toInt() else 0xFF3A2418.toInt(), 0.8f, 1.8f)
                for (o in heroes.toList()) if (dist(o.x, o.y, x, y) <= 1.8f) {
                    o.slow = max(o.slow, 3f)
                    if (fire) { o.burn = max(o.burn, 4f); o.burnTick = 0f }
                    blaming(Fatality.BRATHUHN) { hurtHero(o, 14f * towerMult * lvl * (if (fire) 2f else 1f), DamageType.FEUER) }
                }
            }
        }
    }
}

/** Ob sich der Wehrbau auf Feld [i] ausbauen lässt – sonst der Grund. */
fun Game.engineUpgradeProblem(i: Int): String? {
    if (i !in building.indices || building[i] < 0) return tr("Hier steht kein Wehrbau.", "There is no defence here.")
    val type = BuildingType.entries[building[i]]
    if (type.engine == null || type.engine == Engine.MOAT || type.engine == Engine.BRAZIER) return tr("${type.label} lässt sich nicht ausbauen.", "${type.label} cannot be upgraded.")
    if (engineLevel[i] >= Defenses.MAX_LEVEL) return tr("Schon voll ausgebaut.", "Already fully upgraded.")
    val (b, g) = Defenses.upgradeCost(type, engineLevel[i])
    if (basalt < b || gold < g) return tr("Braucht $b Basalt und $g Gold.", "Needs $b basalt and $g gold.")
    return null
}

/** Baut einen Wehrbau eine Stufe aus: +35 % Schaden, +25 % Lebenspunkte, voll ausgebessert. */
fun Game.upgradeEngine(i: Int): String? {
    engineUpgradeProblem(i)?.let { return it }
    val type = BuildingType.entries[building[i]]
    val (b, g) = Defenses.upgradeCost(type, engineLevel[i])
    basalt -= b; gold -= g
    engineLevel[i]++
    structureHp[i] = structureMax(i)
    mapVersion++
    buildEvents++
    log(tr("${type.label} auf Stufe ${engineLevel[i] + 1} ausgebaut.", "${type.label} upgraded to level ${engineLevel[i] + 1}."))
    return null
}

/** Die Felder einer geraden oder schrägen Linie von (x0,y0) nach (x1,y1), höchstens [Defenses.LINE_MAX]. */
fun wallLine(x0: Int, y0: Int, x1: Int, y1: Int): List<Pair<Int, Int>> {
    val out = ArrayList<Pair<Int, Int>>()
    val n = max(abs(x1 - x0), abs(y1 - y0))
    for (k in 0..min(n, Defenses.LINE_MAX - 1)) {
        val t = if (n == 0) 0f else k.toFloat() / n
        val p = Math.round(x0 + (x1 - x0) * t) to Math.round(y0 + (y1 - y0) * t)
        if (out.lastOrNull() != p) out += p
    }
    return out
}

/** Zieht eine Mauer als Linie: setzt [type] auf jedes freie Gangfeld dazwischen. Gibt die Zahl gesetzter Felder zurück. */
fun Game.placeWallLine(x0: Int, y0: Int, x1: Int, y1: Int, type: BuildingType): Pair<Int, String?> {
    if (type.engine != Engine.WALL && !type.trampled) return 0 to tr("Als Linie gehen nur Mauern und Gräben.", "Only walls and moats can be drawn as a line.")
    var placed = 0
    var last: String? = null
    for ((x, y) in wallLine(x0, y0, x1, y1)) {
        if (!inside(x, y)) continue
        val i = idx(x, y)
        if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) continue
        val err = placeBuilding(x, y, type)
        if (err == null) placed++ else { last = err; if (basalt < type.basalt || gold < type.gold) break }
    }
    return placed to (if (placed == 0) last ?: tr("Kein freies Gangfeld auf der Linie.", "No free corridor tile on the line.") else null)
}
