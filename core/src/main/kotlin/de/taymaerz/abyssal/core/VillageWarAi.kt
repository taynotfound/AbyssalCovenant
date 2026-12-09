package de.taymaerz.abyssal.core

import kotlin.random.Random

/**
 * Computergegner für „Krieg der Dörfer“.
 *
 * Rein und deterministisch: gleiche Lage, gleicher Zug. Die KI benutzt **nie** den Würfel des
 * Krieges, sondern einen eigenen, aus Seed und Spielstand abgeleiteten – so kann online jedes Gerät
 * einen KI-Zug berechnen, ohne dass die Spielstände auseinanderlaufen.
 *
 * **Stufen** ([VillageWar.AiLevel]):
 * - Leicht: wählt Ziele halb zufällig, holt keine Gefallenen zurück, mustert erst spät.
 * - Normal: wägt Stärke, Beute und Führung ab.
 * - Schwer: schätzt jede Razzia vorher durch und verrät Verbündete, wenn sich die Eroberung lohnt.
 *
 * **Wesen** nach Fraktionssystem: Glut greift an, Stille verschanzt sich, Stimmung sucht Bündnisse
 * und fällt über die Schwächsten her.
 */
object VillageWarAi {

    private data class Temper(
        /** Unter diesem Lebensanteil wird gemustert. */
        val musterBelow: Float,
        /** Lust auf Angriff: Gewicht der eigenen Stärke. */
        val aggression: Float,
        /** Neigung zu Bündnissen. */
        val diplomacy: Float,
        /** Wie sehr schwache Ziele gesucht werden. */
        val predator: Float,
    )

    private fun temper(f: Faction): Temper = when (f.systemKind) {
        FactionSystem.EMBER -> Temper(musterBelow = 0.32f, aggression = 7.5f, diplomacy = 0.3f, predator = 0.8f)
        FactionSystem.SILENCE -> Temper(musterBelow = 0.6f, aggression = 5f, diplomacy = 0.7f, predator = 1f)
        FactionSystem.MOOD -> Temper(musterBelow = 0.45f, aggression = 6f, diplomacy = 1f, predator = 1.4f)
    }

    /** Der nächste Zug für das Dorf, das gerade am Zug ist (oder null, wenn das Spiel vorbei ist). */
    fun decide(war: VillageWar, level: VillageWar.AiLevel = war.rules.ai): VillageWar.Move? {
        if (war.over || war.villages.isEmpty()) return null
        val me = war.current
        if (war.waitingForUnits) return VillageWar.Move.Pick(pick(me.faction))
        val t = temper(me.faction)
        val dice = Random(war.seed xor (war.log.size.toLong() * 7919L) xor (war.turn.toLong() shl 20))

        val alive = me.aliveWarriors
        val health = if (alive.isEmpty()) 0f else alive.sumOf { it.hp.toDouble() }.toFloat() / alive.sumOf { it.maxHp.toDouble() }.toFloat()
        val dead = me.warriors.count { !it.alive }
        val musterBelow = if (level == VillageWar.AiLevel.EASY) 0.25f else t.musterBelow
        val canMuster = me.gold >= VillageWar.MUSTER_COST
        val canRecruit = dead > 0 && me.gold >= VillageWar.RECRUIT_COST && level != VillageWar.AiLevel.EASY

        // Ohne Krieger kein Angriff: zuerst jemanden zurückholen.
        if (alive.isEmpty()) {
            if (dead > 0 && me.gold >= VillageWar.RECRUIT_COST) return VillageWar.Move.Recruit
            if (canMuster) return VillageWar.Move.Muster
        } else {
            if (canRecruit && me.gold >= VillageWar.RECRUIT_COST + VillageWar.MUSTER_COST) return VillageWar.Move.Recruit
            if (health < musterBelow && canMuster) return VillageWar.Move.Muster
            if (me.walls < VillageWar.MAX_WALLS * 0.25f && health < 0.7f && canMuster && level != VillageWar.AiLevel.EASY) return VillageWar.Move.Muster
        }

        pactMove(war, me, t, level)?.let { return it }

        val target = when (level) {
            VillageWar.AiLevel.EASY -> easyTarget(war, dice)
            else -> bestTarget(war, t, level == VillageWar.AiLevel.HARD)
        }
        if (target != null) return VillageWar.Move.Attack(target)
        // Kein angreifbares Ziel (nur Verbündete in Reichweite, oder ohne Krieger).
        return when {
            canMuster -> VillageWar.Move.Muster
            else -> war.villages.indices.firstOrNull { war.check(war.turn, VillageWar.Move.Attack(it)) == null }?.let { VillageWar.Move.Attack(it) }
                ?: VillageWar.Move.Muster
        }
    }

    /** Drei Einheiten: die stärksten der Schar, gemessen an Angriff und Leben. */
    fun pick(faction: Faction): List<Body> =
        Body.entries.filter { it.roster && it.faction == faction }
            .sortedWith(compareByDescending<Body> { it.stats.attack * 3f + it.stats.hp * 0.25f }.thenBy { it.ordinal })
            .take(VillageWar.PICK)

    // ------------------------------------------------------------------ Bündnisse

    private fun pactMove(war: VillageWar, me: VillageWar.Village, t: Temper, level: VillageWar.AiLevel): VillageWar.Move? {
        if (!war.rules.pacts || level == VillageWar.AiLevel.EASY) return null
        val living = war.living
        if (living.size <= 2) return null
        val my = war.indexOf(me)
        // Ein Angebot an mich annehmen, wenn der Anbietende stark und kein Verräter ist.
        val suitors = living.filter { it !== me && my in it.offers && !war.allied(me, it) && it.betrayals == 0 }
        val best = suitors.maxByOrNull { war.strike(it) }
        if (best != null && war.strike(best) >= war.strike(me) * (1.1f - 0.3f * t.diplomacy)) return VillageWar.Move.Pact(war.indexOf(best))
        // Selbst anbieten: höchstens ein Bündnis, an den stärksten Nachbarn, wenn ich schwächer bin.
        if (me.allies.isNotEmpty() || me.offers.isNotEmpty()) return null
        if (war.round < 2 || t.diplomacy < 0.5f) return null
        val strongest = war.neighbours(me).filter { it.betrayals == 0 && !war.allied(me, it) }.maxByOrNull { war.strike(it) } ?: return null
        return if (war.strike(strongest) > war.strike(me) * 1.25f && war.check(war.turn, VillageWar.Move.Pact(war.indexOf(strongest))) == null)
            VillageWar.Move.Pact(war.indexOf(strongest)) else null
    }

    // ------------------------------------------------------------------ Ziele

    private fun easyTarget(war: VillageWar, dice: Random): Int? {
        val me = war.current
        val options = war.neighbours(me).filter { !war.allied(me, it) }.ifEmpty { war.neighbours(me) }
        if (options.isEmpty()) return null
        return war.indexOf(options[dice.nextInt(options.size)])
    }

    /** Index des lohnendsten Ziels. */
    private fun bestTarget(war: VillageWar, t: Temper, hard: Boolean): Int? {
        val me = war.current
        val reach = war.neighbours(me)
        val leader = war.living.filter { it !== me }.maxByOrNull { it.might + it.gold * 0.2f }
        var best: Int? = null
        var bestScore = Float.NEGATIVE_INFINITY
        val myStrike = war.strike(me)
        for (target in reach) {
            val ally = war.allied(me, target)
            val defense = target.walls + target.aliveWarriors.sumOf { it.hp.toDouble() }.toFloat()
            val threat = war.strike(target)
            var score = myStrike * t.aggression - defense - threat * 2f + target.gold * 0.5f
            if (target.walls <= 0f) score += 40f * t.predator
            if (target.aliveWarriors.size <= 1) score += 25f * t.predator
            if (target === leader) score += 15f
            if (hard) {
                // Durchschätzen: Was richte ich in einer vollen Razzia an, was kostet sie mich?
                val dealt = myStrike * (if (ally) 1f + VillageWar.BETRAYAL_BONUS else 1f) * VillageWar.MAX_TICKS * 0.5f
                val conquerable = dealt >= defense
                if (conquerable) score += 60f + target.gold
                val taken = threat * VillageWar.MAX_TICKS * 0.5f
                val myHp = me.aliveWarriors.sumOf { it.hp.toDouble() }.toFloat()
                if (taken > myHp * 1.5f && !conquerable) score -= 50f
                // Verrat nur, wenn die Eroberung sicher ist.
                if (ally) score = if (conquerable && war.living.size > 2) score - 10f else Float.NEGATIVE_INFINITY
            } else if (ally) {
                score = Float.NEGATIVE_INFINITY
            }
            if (score > bestScore) { bestScore = score; best = war.indexOf(target) }
        }
        return if (bestScore == Float.NEGATIVE_INFINITY) null else best
    }
}
