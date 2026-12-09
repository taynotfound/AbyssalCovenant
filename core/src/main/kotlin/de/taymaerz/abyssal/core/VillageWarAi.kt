package de.taymaerz.abyssal.core

/**
 * Computergegner für „Krieg der Dörfer“.
 *
 * Rein und deterministisch: gleiche Lage, gleicher Zug. Das ist wichtig fürs Online-Spiel, weil der
 * Gastgeber die KI-Züge berechnet und alle anderen Geräte sie nur nachspielen.
 *
 * Grundzüge: Wer schwer angeschlagen ist, mustert; ein gefallener Krieger wird zurückgeholt, wenn
 * Gold da ist; sonst greift die KI das Dorf an, bei dem sie am meisten ausrichtet – bevorzugt eines,
 * das sie heute erobern kann, und den Führenden, damit niemand davonzieht.
 */
object VillageWarAi {

    /** Der nächste Zug für das Dorf, das gerade am Zug ist (oder null, wenn das Spiel vorbei ist). */
    fun decide(war: VillageWar): VillageWar.Move? {
        if (war.over || war.villages.isEmpty()) return null
        val me = war.current
        if (war.waitingForUnits) return VillageWar.Move.Pick(pick(me.faction))

        val alive = me.aliveWarriors
        val health = if (alive.isEmpty()) 0f else alive.sumOf { it.hp.toDouble() }.toFloat() / alive.sumOf { it.maxHp.toDouble() }.toFloat()
        val dead = me.warriors.count { !it.alive }

        // Ohne Krieger kein Angriff: zuerst jemanden zurückholen.
        if (alive.isEmpty()) {
            return if (dead > 0 && me.gold >= VillageWar.RECRUIT_COST) VillageWar.Move.Recruit
            else if (me.gold >= VillageWar.MUSTER_COST) VillageWar.Move.Muster
            else bestTarget(war)?.let { VillageWar.Move.Attack(it) } ?: VillageWar.Move.Muster
        }
        if (dead > 0 && me.gold >= VillageWar.RECRUIT_COST + VillageWar.MUSTER_COST) return VillageWar.Move.Recruit
        if (health < 0.45f && me.gold >= VillageWar.MUSTER_COST) return VillageWar.Move.Muster
        if (me.walls < VillageWar.MAX_WALLS * 0.25f && health < 0.7f && me.gold >= VillageWar.MUSTER_COST) return VillageWar.Move.Muster

        return bestTarget(war)?.let { VillageWar.Move.Attack(it) } ?: VillageWar.Move.Muster
    }

    /** Drei Einheiten: die stärksten der Schar, gemessen an Angriff und Leben. */
    fun pick(faction: Faction): List<Body> =
        Body.entries.filter { it.roster && it.faction == faction }
            .sortedWith(compareByDescending<Body> { it.stats.attack * 3f + it.stats.hp * 0.25f }.thenBy { it.ordinal })
            .take(VillageWar.PICK)

    /** Index des lohnendsten Ziels. */
    private fun bestTarget(war: VillageWar): Int? {
        val me = war.current
        val leader = war.villages.filter { !it.fallen && it !== me }.maxByOrNull { it.might + it.gold * 0.2f }
        var best: Int? = null
        var bestScore = Float.NEGATIVE_INFINITY
        for ((i, t) in war.villages.withIndex()) {
            if (t === me || t.fallen) continue
            // Verteidigung: Palisade plus Leben der Krieger.
            val defense = t.walls + t.aliveWarriors.sumOf { it.hp.toDouble() }.toFloat()
            val threat = t.power
            var score = me.power * 6f - defense - threat * 2f + t.gold * 0.5f
            if (t.walls <= 0f) score += 40f
            if (t.aliveWarriors.size <= 1) score += 25f
            if (t === leader) score += 15f
            if (score > bestScore) { bestScore = score; best = i }
        }
        return best
    }
}
