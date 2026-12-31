package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/**
 * Die Kampffähigkeiten des Haupthelden. Sie kosten **Kraft** (lädt sich von selbst auf) und laden danach nach.
 * Freigeschaltet werden sie mit der Stufe ([level]). Vier davon liegen in der Schnellleiste ([Herald.slots]);
 * kämpft der Held selbstständig, setzt er alle ein, die er kann.
 */
enum class HeroSkill(
    private val labelRaw: String, private val infoRaw: String,
    val level: Int, val cost: Int, val cooldown: Float, val color: Int,
) {
    SPALTHIEB("Spalthieb|Cleave", "Trifft alle Feinde um den Helden mit fast doppelter Wucht.|Hits every enemy around the hero with almost twice his force.",
        1, 20, 6f, 0xFFFFC060.toInt()),
    KRIEGSRUF("Kriegsruf|Battle Cry", "10 s lang schlagen alle nahen Kreaturen 30 % härter und laufen 20 % schneller.|For 10 s all nearby creatures strike 30 % harder and run 20 % faster.",
        1, 30, 22f, 0xFFFF6040.toInt()),
    STURMSPRUNG("Sturmsprung|Storm Leap", "Springt mitten in die größte Gruppe Feinde (bis 7 Felder weit) und betäubt sie 1,5 s.|Leaps into the biggest enemy group (up to 7 tiles away) and stuns it for 1.5 s.",
        2, 25, 14f, 0xFFB0D0FF.toInt()),
    LEBENSQUELL("Lebensquell|Wellspring", "Heilt den Helden und alle nahen Kreaturen um 25 % ihres Lebens.|Heals the hero and all nearby creatures for 25 % of their health.",
        3, 40, 25f, 0xFF60E080.toInt()),
    KETTENBLITZ("Kettenblitz|Chain Lightning", "Ein Blitz springt auf bis zu fünf Feinde über.|Lightning leaps between up to five enemies.",
        3, 30, 10f, 0xFF80C0FF.toInt()),
    STEINHAUT("Steinhaut|Stoneskin", "8 s lang nimmt der Held 60 % weniger Schaden.|For 8 s the hero takes 60 % less damage.",
        4, 30, 28f, 0xFFC0B090.toInt()),
    FROSTRING("Frostring|Frost Ring", "Lässt alle Feinde in 4 Feldern Umkreis 2 s erstarren und bremst sie danach.|Freezes every enemy within 4 tiles for 2 s and slows them afterwards.",
        5, 40, 24f, 0xFFA0F0FF.toInt()),
    SEELENRUF("Seelenruf|Soul Call", "Ruft drei Krieger deines Volks, die bis zum Ende der Welle mitkämpfen.|Calls three warriors of your people who fight until the wave ends.",
        6, 60, 60f, 0xFFB070FF.toInt()),
    HIMMELSSTEIN("Himmelsstein|Skystone", "Ein brennender Fels schlägt in die größte Gruppe Feinde ein.|A burning rock crashes into the biggest enemy group.",
        7, 60, 35f, 0xFFFF7A20.toInt()),
    HEERBANN("Heerbann|Call to Arms", "Alle Kreaturen im Berg werden um ein Drittel geheilt, geraten in Rausch und stürmen los; Feinde nahe dem Helden erschrecken.|Every creature in the mountain heals by a third, goes berserk and charges; enemies near the hero are shaken.",
        9, 90, 90f, 0xFFFFE060.toInt());

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Größter Kraftvorrat und wie schnell er sich füllt: Fantasie und mentale Stärke helfen. */
val Herald.maxPower: Float get() = 100f + 6f * eff(Discipline.IMAGINATION) + 4f * (level - 1)
val Herald.powerRegen: Float get() = 1.1f + 0.15f * eff(Discipline.MENTAL)

val Herald.skills: List<HeroSkill> get() = HeroSkill.entries.filter { it.level <= level }
fun Herald.skillReady(s: HeroSkill) = level >= s.level && (skillCd[s.ordinal]) <= 0f && power >= s.cost

/** Legt eine Fähigkeit auf einen Platz der Schnellleiste; lag sie schon woanders, tauschen die Plätze. */
fun Herald.setSlot(slot: Int, s: HeroSkill): String? {
    if (slot !in slots.indices) return null
    if (level < s.level) return tr("${s.label} kommt mit Stufe ${s.level}.", "${s.label} comes at level ${s.level}.")
    val other = slots.indexOf(s)
    if (other >= 0) slots[other] = slots[slot]
    slots[slot] = s
    return null
}

private const val HERO_REACH = 9f
/** Unter deiner Hand läuft er schneller – sonst zieht sich jeder Befehl. */
internal const val HERO_HASTE = 1.4f

/** Mitte der dichtesten Feindgruppe in [reach] um den Helden. */
private fun Game.enemyCluster(c: Creature, reach: Float, radius: Float): Hero? =
    heroes.filter { dist(it.x, it.y, c.x, c.y) <= reach }.maxByOrNull { h -> heroes.count { dist(it.x, it.y, h.x, h.y) <= radius } - dist(h.x, h.y, c.x, c.y) * 0.05f }

/** Der Held setzt eine Fähigkeit ein. Ziele sucht sie sich selbst, damit ein Tipp genügt. */
fun Game.useHeroSkill(s: HeroSkill): String? {
    val c = champion?.takeIf { it.fighting } ?: return tr("${herald.name} ist gerade nicht kampfbereit.", "${herald.name} is not ready to fight right now.")
    if (gameOver || victory) return null
    if (herald.level < s.level) return tr("${s.label} kommt mit Stufe ${s.level}.", "${s.label} comes at level ${s.level}.")
    val cd = herald.skillCd[s.ordinal]
    if (cd > 0f) return tr("${s.label} lädt noch ${kotlin.math.ceil(cd).toInt()} s.", "${s.label} recharges for ${kotlin.math.ceil(cd).toInt()} s.")
    if (herald.power < s.cost) return tr("Zu wenig Kraft (${herald.power.toInt()}/${s.cost}).", "Not enough power (${herald.power.toInt()}/${s.cost}).")
    fun near(r: Float) = heroes.filter { dist(it.x, it.y, c.x, c.y) <= r }
    fun ring(r: Float, x: Float = c.x, y: Float = c.y) { effects += Effect(EffectKind.SPELL, x, y, 0f, 0f, s.color, 0.6f, r) }
    val none = tr("Kein Feind in Reichweite.", "No enemy in range.")
    val force = c.attack
    when (s) {
        HeroSkill.SPALTHIEB -> {
            val hit = near(2.2f).ifEmpty { return none }
            ring(2.2f); c.attackAnim = 0.25f
            hit.forEach { strikeHero(it, force * 1.7f, c.damageType, c) }
        }
        HeroSkill.KRIEGSRUF -> { herald.cry = 10f; ring(5f) }
        HeroSkill.STURMSPRUNG -> {
            val t = enemyCluster(c, 7f, 1.8f) ?: return none
            val spot = tileOf(t.x, t.y).takeIf { walkable(it) } ?: return none
            ring(0.8f)
            c.x = spot % W + 0.5f; c.y = spot / W + 0.5f; c.path = emptyList(); herald.order = -1
            effects += Effect(EffectKind.IMPACT, c.x, c.y, 0f, 0f, s.color, 0.5f, 1.8f)
            near(1.8f).forEach { it.stun = max(it.stun, 1.5f); strikeHero(it, force * 0.8f, c.damageType, c) }
        }
        HeroSkill.LEBENSQUELL -> {
            ring(4.5f)
            for (o in creatures) if (o.fighting && dist(o.x, o.y, c.x, c.y) <= 4.5f) o.hp = min(o.maxHp, o.hp + o.maxHp * 0.25f)
        }
        HeroSkill.KETTENBLITZ -> {
            var fx = c.x; var fy = c.y
            val hit = HashSet<Hero>()
            for (k in 0 until 5) {
                val h = heroes.filter { it !in hit && dist(it.x, it.y, fx, fy) <= (if (k == 0) 6.5f else 3f) }.minByOrNull { dist(it.x, it.y, fx, fy) } ?: break
                hit += h
                effects += Effect(EffectKind.HIT, fx, fy, h.x, h.y, s.color, 0.3f)
                fx = h.x; fy = h.y
                strikeHero(h, force * (1.3f - 0.15f * k), DamageType.DUNKEL, c)
            }
            if (hit.isEmpty()) return none
        }
        HeroSkill.STEINHAUT -> { herald.stone = 8f; ring(1f) }
        HeroSkill.FROSTRING -> {
            val hit = near(4f).ifEmpty { return none }
            ring(4f)
            hit.forEach { it.stun = max(it.stun, if (it.boss) 0.7f else 2f); it.slow = max(it.slow, 6f); strikeHero(it, force * 0.4f, DamageType.DUNKEL, c) }
        }
        HeroSkill.SEELENRUF -> {
            if (!waveActive) return tr("Nur während einer Welle.", "Only during a wave.")
            val pool = roster().filter { it.tier <= 2 }.ifEmpty { return none }
            ring(2f)
            repeat(3) { k ->
                val o = spawnCreature(pool[(day + k) % pool.size])
                o.allied = true; o.x = c.x + (k - 1) * 0.3f; o.y = c.y; o.hp = o.maxHp
            }
        }
        HeroSkill.HIMMELSSTEIN -> {
            val t = enemyCluster(c, HERO_REACH, 2.3f) ?: return none
            val x = t.x; val y = t.y
            effects += Effect(EffectKind.HIT, x + 2f, y - 5f, x, y, s.color, 0.35f)
            effects += Effect(EffectKind.IMPACT, x, y, 0f, 0f, s.color, 0.7f, 2.3f); ring(2.3f, x, y)
            heroes.toList().filter { dist(it.x, it.y, x, y) <= 2.3f }.forEach { it.burn = max(it.burn, 3f); strikeHero(it, force * 2f, DamageType.FEUER, c) }
        }
        HeroSkill.HEERBANN -> {
            ring(6f)
            for (o in creatures) if (o.fighting) { o.hp = min(o.maxHp, o.hp + o.maxHp / 3f); o.frenzy = max(o.frenzy, 12f) }
            near(6f).forEach { it.confused = max(it.confused, 2.5f) }
        }
    }
    herald.power -= s.cost
    herald.skillCd[s.ordinal] = s.cooldown
    herald.skillUses++
    effects += Effect(EffectKind.TEXT, c.x, c.y - 1.2f, 0f, 0f, s.color, 1.1f, 0f, s.label)
    return null
}

/** Kraft, Ladezeiten und – wenn der Held selbstständig kämpft – der Einsatz der Fähigkeiten. */
internal fun Game.updateHeroSkills(dt: Float) {
    val h = herald
    for (k in h.skillCd.indices) if (h.skillCd[k] > 0f) h.skillCd[k] = max(0f, h.skillCd[k] - dt)
    h.power = min(h.maxPower, h.power + h.powerRegen * dt)
    if (h.cry > 0f) h.cry -= dt
    if (h.stone > 0f) h.stone -= dt
    val c = champion?.takeIf { it.fighting } ?: return
    if (heroes.isEmpty()) { h.fleeing = false; return }
    // Selbstständig: Schwer verwundet zieht er sich zum Herzstein zurück und kommt erst erholt wieder.
    val life = c.hp / c.maxHp
    h.fleeing = h.auto && (if (h.fleeing) life < 0.75f else life < 0.5f)
    if (c.x > heartX - 3f && c.x < heartX + 4f && c.y > heartY - 4f && c.y < heartY + 4f) c.hp = min(c.maxHp, c.hp + c.maxHp * 0.015f * dt)
    h.think -= dt
    if (!h.auto || h.think > 0f) return
    h.think = 1.5f
    fun close(r: Float) = heroes.count { dist(it.x, it.y, c.x, c.y) <= r }
    val hurt = creatures.count { it.fighting && it.hp < it.maxHp * 0.6f && dist(it.x, it.y, c.x, c.y) <= 4.5f }
    for (s in h.skills.sortedByDescending { it.level }) {
        if (!h.skillReady(s)) continue
        val want = when (s) {
            HeroSkill.SPALTHIEB -> close(2.2f) >= 2
            HeroSkill.KRIEGSRUF -> close(6f) >= 2
            HeroSkill.STURMSPRUNG -> !h.fleeing && life > 0.6f && close(2f) == 0 && close(7f) >= 2 && leapIsSafe(c)
            HeroSkill.LEBENSQUELL -> life < 0.5f || hurt >= 3
            HeroSkill.KETTENBLITZ -> close(6.5f) >= 2
            HeroSkill.STEINHAUT -> life < 0.6f && close(3f) >= 1
            HeroSkill.FROSTRING -> close(4f) >= 3 || (h.fleeing && close(3f) >= 1)
            HeroSkill.SEELENRUF -> waveActive && heroes.size >= 5
            HeroSkill.HIMMELSSTEIN -> close(9f) >= 3
            HeroSkill.HEERBANN -> heroes.size >= 8 && hurt >= 2
        }
        if (want && useHeroSkill(s) == null) break
    }
}

/** Allein springt niemand in einen Pulk: Am Ziel müssen fast so viele eigene Leute stehen wie Feinde, oder es sind nur wenige. */
internal fun Game.leapIsSafe(c: Creature): Boolean {
    val t = enemyCluster(c, 7f, 1.8f) ?: return false
    val foes = heroes.count { dist(it.x, it.y, t.x, t.y) <= 3.5f }
    val friends = creatures.count { it !== c && it.fighting && dist(it.x, it.y, t.x, t.y) <= 3.5f }
    return foes <= friends + 3
}

/** Selbstständig kämpfen oder deinen Befehlen folgen. */
fun Game.setHeroAuto(auto: Boolean) {
    herald.auto = auto
    herald.order = -1; herald.orderTarget = null
    champion?.path = emptyList()
}

/** Befehl an den gesteuerten Helden: Feind angreifen, sonst dorthin gehen. Gibt null zurück, wenn er gehorcht. */
fun Game.commandHero(x: Float, y: Float): String? {
    val c = champion?.takeIf { it.fighting } ?: return tr("${herald.name} ist gerade nicht kampfbereit.", "${herald.name} is not ready to fight right now.")
    val foe = heroes.minByOrNull { dist(it.x, it.y, x, y) }?.takeIf { dist(it.x, it.y, x, y) < 0.9f }
    if (foe != null) { herald.orderTarget = foe; herald.order = -1; c.path = emptyList(); return null }
    val tx = x.toInt(); val ty = y.toInt()
    if (!inside(tx, ty)) return tr("Dort geht es nicht hin.", "He cannot go there.")
    // Knapp daneben getippt? Das nächste begehbare Feld zählt.
    val goal = (0..2).firstNotNullOfOrNull { r ->
        (-r..r).flatMap { dy -> (-r..r).map { dx -> tx + dx to ty + dy } }.filter { (a, b) -> walkable(a, b) }
            .minByOrNull { (a, b) -> dist(a + 0.5f, b + 0.5f, x, y) }
    } ?: return tr("Dort ist nur Fels.", "There is only rock.")
    val i = idx(goal.first, goal.second)
    val from = tileOf(c.x, c.y)
    val path = bfsPath(from, i, ferryFree(c))
    if (path.isEmpty() && from != i) return tr("Dorthin führt kein Weg.", "No path leads there.")
    herald.order = i; herald.orderTarget = null; c.path = path
    return null
}
