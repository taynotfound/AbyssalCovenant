package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Großfallen: je Fraktion eine. Wichtel bauen sie in drei Stufen auf, sie liegen verborgen im Gang und lösen
 * erst aus, wenn genug Helden in der Falle stehen – oder wenn du sie antippst. Danach stehen sie als Trümmer da
 * und müssen neu aufgebaut werden. Heilerinnen der Gegner können sie aufspüren und entschärfen.
 */
enum class GrandKind(private val labelRaw: String, private val infoRaw: String) {
    ROLLE("Walze|Roller", "Rollt bis zu 8 Felder weit dorthin, wo die meisten Helden stehen|Rolls up to 8 tiles towards the most heroes"),
    PENDEL("Pendel|Pendulum", "Schwingt viermal durch einen Umkreis von 1,9 Feldern|Swings four times through a radius of 1.9 tiles"),
    STURZ("Sturz|Drop", "Kracht herab: in der Mitte voller Schaden, am Rand halber, 1,5 s Betäubung|Crashes down: full damage in the middle, half at the edge, 1.5 s stun"),
    AUSBRUCH("Ausbruch|Eruption", "Bricht 3 s lang aus dem Boden, Umkreis 2,2 Felder|Erupts from the floor for 3 s, radius 2.2 tiles"),
    MEUTE("Meute|Pack", "5 s lang hetzt die Meute bis zu vier Helden im Umkreis von 5 Feldern|For 5 s the pack hunts up to four heroes within 5 tiles"),
    FLUT("Wucht|Surge", "Schleudert alle im Umkreis von 3 Feldern davon und bremst sie|Hurls everyone within 3 tiles away and slows them"),
    KOEDER("Köder|Lure", "Lockt Helden aus 3,5 Feldern 2 s lang herbei und schnappt dann zu|Lures heroes from 3.5 tiles for 2 s, then snaps shut");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

class GrandPlan(val kind: GrandKind, val damage: DamageType)

object GrandTraps {
    const val MAX = 4
    /** So viele Arbeitsschritte der Wichtel braucht der Aufbau. */
    const val STAGES = 3
    const val REACH = 8
    const val SPOT_REACH = 2.5f
    const val SPOT_SECONDS = 4f
    /** Ab so vielen Helden löst sie von selbst aus (oder wenn alle verbliebenen drinstehen, oder ein Anführer). */
    const val CROWD = 3

    val PLANS: Map<TrapType, GrandPlan> = mapOf(
        TrapType.RIESENBOVIST to GrandPlan(GrandKind.ROLLE, DamageType.GIFT),
        TrapType.SCHLACKENSCHLUND to GrandPlan(GrandKind.AUSBRUCH, DamageType.FEUER),
        TrapType.FLUESTERSARG to GrandPlan(GrandKind.KOEDER, DamageType.DUNKEL),
        TrapType.SCHAEDELWALZE to GrandPlan(GrandKind.ROLLE, DamageType.WUCHT),
        TrapType.KLEINGEDRUCKTES to GrandPlan(GrandKind.KOEDER, DamageType.FEUER),
        TrapType.DICKER_BROCKEN to GrandPlan(GrandKind.STURZ, DamageType.WUCHT),
        TrapType.GEWEIHTE_GLOCKE to GrandPlan(GrandKind.STURZ, DamageType.HEILIG),
        TrapType.PEITSCHENWEIDE to GrandPlan(GrandKind.PENDEL, DamageType.HIEB),
        TrapType.SCHNEEBALL to GrandPlan(GrandKind.ROLLE, DamageType.FROST),
        TrapType.TEMPELKOBRAS to GrandPlan(GrandKind.MEUTE, DamageType.GIFT),
        TrapType.BAMBUSSCHWINGE to GrandPlan(GrandKind.PENDEL, DamageType.STICH),
        TrapType.HUETTENTRITT to GrandPlan(GrandKind.STURZ, DamageType.WUCHT),
        TrapType.DARUMAWALZE to GrandPlan(GrandKind.ROLLE, DamageType.WUCHT),
        TrapType.OFFENER_OFEN to GrandPlan(GrandKind.KOEDER, DamageType.FEUER),
        TrapType.GOLDTOPF to GrandPlan(GrandKind.KOEDER, DamageType.BLITZ),
        TrapType.UNTERMIETER to GrandPlan(GrandKind.AUSBRUCH, DamageType.DUNKEL),
        TrapType.RIESENMAUSEFALLE to GrandPlan(GrandKind.KOEDER, DamageType.WUCHT),
        TrapType.HERRENLOSE_LORE to GrandPlan(GrandKind.ROLLE, DamageType.WUCHT),
        TrapType.NESTLING to GrandPlan(GrandKind.AUSBRUCH, DamageType.FEUER),
        TrapType.STAMPEDE to GrandPlan(GrandKind.MEUTE, DamageType.WUCHT),
        TrapType.WIRD_SCHON_HALTEN to GrandPlan(GrandKind.AUSBRUCH, DamageType.BLITZ),
        TrapType.DACHSCHMUCK to GrandPlan(GrandKind.STURZ, DamageType.STICH),
        TrapType.FAUST_VON_UNTEN to GrandPlan(GrandKind.FLUT, DamageType.WUCHT),
        TrapType.RIESENEI to GrandPlan(GrandKind.ROLLE, DamageType.WUCHT),
        TrapType.GROSSER_ABWURF to GrandPlan(GrandKind.AUSBRUCH, DamageType.GIFT),
        TrapType.BRIEF_VOM_EX to GrandPlan(GrandKind.KOEDER, DamageType.SCHALL),
        TrapType.SONNENSTEIN to GrandPlan(GrandKind.ROLLE, DamageType.HEILIG),
        TrapType.ANSTICH to GrandPlan(GrandKind.FLUT, DamageType.WUCHT),
        TrapType.HOL_DAS_STOECKCHEN to GrandPlan(GrandKind.MEUTE, DamageType.HIEB),
        TrapType.HEILIGE_MISTKUGEL to GrandPlan(GrandKind.ROLLE, DamageType.GIFT),
        TrapType.VERLORENES_QUAEPPCHEN to GrandPlan(GrandKind.KOEDER, DamageType.WUCHT),
    )
}

/** Eine Großfalle, die gerade läuft. */
class GrandRun(val type: TrapType, val x0: Float, val y0: Float, val dx: Int, val dy: Int) {
    val plan = type.grand!!
    var t = 0f
    var x = x0
    var y = y0
    internal var step = 0
    internal val hit = HashSet<Hero>()
    var done = false
}

val TrapType.grand: GrandPlan? get() = GrandTraps.PLANS[this]
fun grandTrapOf(f: Faction): TrapType = GrandTraps.PLANS.keys.first { it.faction == f }
fun Game.grandCount(): Int = trap.count { it >= 0 && TrapType.entries[it].grand != null }
/** Fertige Bauschritte einer Großfalle: 0 bis [GrandTraps.STAGES]. */
fun Game.grandStage(i: Int): Int = (trapUses[i] + GrandTraps.STAGES - 1).coerceIn(0, GrandTraps.STAGES)

private fun Game.lane(i: Int, dx: Int, dy: Int): List<Int> {
    val out = ArrayList<Int>()
    var x = i % W; var y = i / W
    repeat(GrandTraps.REACH) { x += dx; y += dy; if (!inside(x, y) || !walkable(x, y)) return out; out += idx(x, y) }
    return out
}

/** Richtung mit den meisten Helden und wie viele es sind. */
private fun Game.bestLane(i: Int): Triple<Int, Int, Int> = listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0).map { (dx, dy) ->
    val l = lane(i, dx, dy) + i
    Triple(dx, dy, heroes.count { h -> l.any { dist(it % W + 0.5f, it / W + 0.5f, h.x, h.y) <= 0.8f } } * 100 + l.size)
}.maxBy { it.third }

private fun radiusOf(k: GrandKind) = when (k) {
    GrandKind.ROLLE -> 0.8f; GrandKind.PENDEL -> 1.9f; GrandKind.STURZ -> 2.2f; GrandKind.AUSBRUCH -> 2.2f
    GrandKind.MEUTE -> 5f; GrandKind.FLUT -> 3f; GrandKind.KOEDER -> 3.5f
}

/** Wie viele Helden die Falle auf [i] jetzt träfe. */
fun Game.grandVictims(i: Int): Int {
    val p = TrapType.entries.getOrNull(trap[i])?.grand ?: return 0
    if (p.kind == GrandKind.ROLLE) return bestLane(i).third / 100
    // Die Meute wartet, bis sich das Loslassen lohnt.
    val r = if (p.kind == GrandKind.MEUTE) 3f else radiusOf(p.kind) - 0.3f
    return heroes.count { dist(it.x, it.y, i % W + 0.5f, i / W + 0.5f) <= r }
}

/** Löst die Großfalle auf [i] aus. Liefert den Grund, wenn sie nicht will. */
fun Game.springGrand(i: Int): String? {
    val t = TrapType.entries.getOrNull(trap.getOrElse(i) { -1 }) ?: return null
    t.grand ?: return null
    if (trapUses[i] <= 0) return tr("${t.label}: im Aufbau (${grandStage(i)}/${GrandTraps.STAGES}). Wichtel mit Werkstatt bauen daran.", "${t.label}: under construction (${grandStage(i)}/${GrandTraps.STAGES}). Imps with a workshop are on it.")
    if (heroes.isEmpty()) return tr("${t.label} ist scharf und wartet. ${t.info}", "${t.label} is armed and waiting. ${t.info}")
    val (dx, dy, _) = bestLane(i)
    trapUses[i] = 1 - GrandTraps.STAGES
    grandRuns += GrandRun(t, i % W + 0.5f, i / W + 0.5f, dx, dy)
    effects += Effect(EffectKind.TEXT, i % W + 0.5f, i / W - 0.2f, 0f, 0f, 0xFFFFD040.toInt(), 1.6f, 0f, "${t.label.trimEnd('!')}!")
    mapVersion++; trapEvents++
    return null
}

private fun Game.grandHit(run: GrandRun, h: Hero, amount: Float) {
    if (h.hp <= 0f) return
    val type = run.plan.damage
    when (type) {
        DamageType.FEUER -> { h.burn = max(h.burn, 3f); h.burnTick = 0f }
        DamageType.GIFT -> h.poison = max(h.poison, 4f)
        DamageType.FROST -> h.slow = max(h.slow, 4f)
        DamageType.DUNKEL -> h.healBlock = max(h.healBlock, 5f)
        DamageType.SCHALL -> { h.confused = max(h.confused, 2f); h.wanderTarget = -1 }
        DamageType.BLITZ -> h.stun = max(h.stun, 0.4f)
        DamageType.HEILIG -> h.blind = max(h.blind, 2f)
        else -> {}
    }
    val cause = when (run.plan.kind) {
        GrandKind.ROLLE -> Fatality.KEGELN
        GrandKind.PENDEL, GrandKind.MEUTE -> Fatality.ZERRISSEN
        GrandKind.STURZ -> Fatality.BRIEFMARKE
        GrandKind.AUSBRUCH -> if (type == DamageType.FEUER) Fatality.ASCHE else if (type == DamageType.BLITZ) Fatality.KURZSCHLUSS else Fatality.BLUBB
        GrandKind.FLUT -> Fatality.HIMMELFAHRT
        GrandKind.KOEDER -> Fatality.SCHLUND
    }
    blaming(cause) { hurtHero(h, amount * trapMult, type) }
}

/** Zieht ([away] = false) oder stößt einen Helden, ohne ihn durch Fels zu schieben. */
private fun Game.shove(h: Hero, x: Float, y: Float, by: Float, away: Boolean) {
    var left = by
    while (left > 0f) {
        val d = dist(h.x, h.y, x, y)
        if (!away && d < 0.3f) return
        val s = min(0.2f, left) * (if (away) 1f else -1f)
        val nx = h.x + (if (d < 0.01f) 1f else (h.x - x) / d) * s; val ny = h.y + (if (d < 0.01f) 0f else (h.y - y) / d) * s
        if (!inside(nx.toInt(), ny.toInt()) || !walkable(nx.toInt(), ny.toInt())) return
        h.x = nx; h.y = ny; left -= 0.2f
    }
}

private fun Game.advance(r: GrandRun, dt: Float) {
    r.t += dt
    fun near(rad: Float) = heroes.filter { it.hp > 0f && dist(it.x, it.y, r.x, r.y) <= rad }
    /** true genau einmal je [every] Sekunden, höchstens [n]-mal. */
    fun beat(every: Float, n: Int, first: Float = 0f): Boolean = (r.step < n && r.t >= first + r.step * every).also { if (it) r.step++ }
    when (r.plan.kind) {
        GrandKind.ROLLE -> {
            r.x += r.dx * 6f * dt; r.y += r.dy * 6f * dt
            val far = abs(r.x - r.x0) + abs(r.y - r.y0)
            if (far >= GrandTraps.REACH || !inside(r.x.toInt(), r.y.toInt()) || !walkable(r.x.toInt(), r.y.toInt())) {
                r.done = true
                effects += Effect(EffectKind.IMPACT, r.x - r.dx * 0.4f, r.y - r.dy * 0.4f, 0f, 0f, r.plan.damage.color, 0.6f, 1.4f)
            }
            for (h in near(0.8f)) if (r.hit.add(h)) { h.stun = max(h.stun, 1f); grandHit(r, h, 45f) }
        }
        GrandKind.PENDEL -> { if (beat(0.75f, 4, 0.2f)) for (h in near(1.9f)) grandHit(r, h, 15f); r.done = r.t > 3f }
        GrandKind.STURZ -> {
            if (beat(1f, 1, 0.45f)) {
                effects += Effect(EffectKind.IMPACT, r.x, r.y, 0f, 0f, r.plan.damage.color, 0.7f, 2.4f)
                for (h in near(2.2f)) { h.stun = max(h.stun, 1.5f); grandHit(r, h, if (dist(h.x, h.y, r.x, r.y) <= 1.1f) 55f else 28f) }
            }
            r.done = r.t > 1.6f
        }
        GrandKind.AUSBRUCH -> { if (beat(0.5f, 6)) { effects += Effect(EffectKind.SPELL, r.x, r.y, 0f, 0f, r.plan.damage.color, 0.45f, 2.2f); for (h in near(2.2f)) grandHit(r, h, 10f) }; r.done = r.t > 3f }
        GrandKind.MEUTE -> {
            if (beat(0.5f, 10)) for (h in near(5f).sortedBy { dist(it.x, it.y, r.x, r.y) }.take(4)) { h.slow = max(h.slow, 0.6f); grandHit(r, h, 6f) }
            r.done = r.t > 5f
        }
        GrandKind.FLUT -> {
            if (beat(1f, 1, 0.15f)) {
                for (h in near(3f)) { shove(h, r.x, r.y, 3f, away = true); h.lastTile = tileOf(h.x, h.y); h.slow = max(h.slow, 4f); grandHit(r, h, 26f) }
            }
            r.done = r.t > 1.4f
        }
        GrandKind.KOEDER -> {
            if (r.t < 2f) for (h in near(3.5f)) { h.cooldown = max(h.cooldown, 0.3f); h.slow = max(h.slow, 0.2f); shove(h, r.x, r.y, 2.2f * dt, away = false) }
            else if (beat(1f, 1, 2f)) {
                effects += Effect(EffectKind.IMPACT, r.x, r.y, 0f, 0f, r.plan.damage.color, 0.6f, 1.6f)
                for (h in near(1.4f)) { h.stun = max(h.stun, 2f); grandHit(r, h, 44f) }
            }
            r.done = r.t > 2.8f
        }
    }
}

/** Laufende Großfallen, Spürnasen und das Auslösen von selbst. */
internal fun Game.updateGrandTraps(dt: Float) {
    if (grandRuns.isNotEmpty()) { for (r in grandRuns.toList()) advance(r, dt); grandRuns.removeAll { it.done } }
    if (heroes.isEmpty()) { if (grandSniff.isNotEmpty()) grandSniff.clear(); return }
    grandTimer += dt
    if (grandTimer < 0.25f) return
    val span = grandTimer; grandTimer = 0f
    for (i in trap.indices) {
        val t = trap[i].takeIf { it >= 0 }?.let { TrapType.entries[it] } ?: continue
        if (t.grand == null || trapUses[i] <= 0) continue
        val x = i % W + 0.5f; val y = i / W + 0.5f
        // Die Heilerin kniet sich hin und schraubt – außer jemand hält sie davon ab.
        val nose = heroes.firstOrNull { it.type == HeroType.PRIESTERIN && it.hp > 0f && it.stun <= 0f && it.confused <= 0f && dist(it.x, it.y, x, y) <= GrandTraps.SPOT_REACH }
        if (nose != null) {
            val before = grandSniff[i] ?: 0f
            if (before == 0f) effects += Effect(EffectKind.TEXT, nose.x, nose.y - 0.9f, 0f, 0f, 0xFFFFE8A0.toInt(), 1.6f, 0f, tr("Da liegt was …", "Something's there …"))
            grandSniff[i] = before + span
            if (before + span >= GrandTraps.SPOT_SECONDS) {
                grandSniff.remove(i)
                trapUses[i] = 0; mapVersion++
                log(tr("Eine Heilerin hat „${t.label}“ entschärft. Ein Wichtel richtet es wieder.", "A healer disarmed “${t.label}”. An imp will fix it."))
                continue
            }
        }
        if (!grandAuto) continue
        val n = grandVictims(i)
        if (n > 0 && (n >= min(GrandTraps.CROWD, heroes.size) || heroes.any { it.boss && dist(it.x, it.y, x, y) <= 1.5f })) springGrand(i)
    }
}
