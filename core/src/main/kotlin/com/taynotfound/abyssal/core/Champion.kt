package com.taynotfound.abyssal.core

/** Die Fähigkeiten des Vorboten. Jede neue Stufe schaltet die nächste frei. */
enum class HeraldAbility(private val labelRaw: String, private val infoRaw: String) {
    WUCHT("Wucht|Clout", "Der Vorbote schlägt 25 % härter.|The herald strikes 25 % harder."),
    GEFOLGE("Gefolge|Retinue", "Zwei weitere Einheiten folgen ihm.|Two more units follow him."),
    RUDELRUF("Rudelruf|Pack Call", "Kreaturen in seiner Nähe kämpfen 10 % härter.|Creatures near him fight 10 % harder."),
    HORNHAUT("Hornhaut|Hornhide", "Der Vorbote hält 30 % mehr aus.|The herald endures 30 % more."),
    SCHRECKEN("Schrecken|Dread", "Helden in seiner Nähe werden langsamer.|Nearby heroes slow down."),
    REGEN("Regeneration|Regeneration", "Der Vorbote heilt sich ständig selbst.|The herald heals itself constantly.");

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/**
 * Der Vorbote: ein Held des Bundes. Er kämpft mit, sammelt Erfahrung, steigt auf,
 * schaltet Fähigkeiten frei und wirbt fortlaufend Einheiten für sein Gefolge an.
 *
 * Die Werte gelten für die Kreatur [Body.VORBOTE]; die Stufen werden über
 * [Game.applyChampionStats] auf sie gelegt.
 */
class Herald {
    companion object {
        const val MAX_LEVEL = 10
        /** Erfahrung, ab der Stufe 1…10 erreicht ist (Index = Stufe − 1). */
        val thresholds = intArrayOf(0, 50, 120, 210, 320, 450, 600, 770, 960, 1170)
        /** So oft wirbt der Vorbote eine neue Einheit an. */
        const val SPAWN_SECONDS = 25f
        /** So lange liegt er nach einem Treffer danieder. */
        const val DOWN_SECONDS = 45f
        /** Erfahrung je Schadenspunkt und je gefallenem Helden. */
        const val XP_PER_DAMAGE = 0.35f
        const val XP_PER_KILL = 12f
    }

    var level = 1
    var xp = 0f
    /** Zeit bis zur nächsten Einheit für das Gefolge. */
    var spawnTimer = 0f

    val abilities: List<HeraldAbility>
        get() = HeraldAbility.entries.take((level - 1).coerceAtMost(HeraldAbility.entries.size))

    fun has(a: HeraldAbility) = a in abilities

    /** Wie viele Einheiten das Gefolge fasst. */
    val warbandCap: Int get() = 1 + level / 2 + (if (has(HeraldAbility.GEFOLGE)) 2 else 0)

    /** Leben und Schaden als Vielfaches der Grundwerte. */
    val hpMult: Float get() = 1f + 0.12f * (level - 1) + (if (has(HeraldAbility.HORNHAUT)) 0.3f else 0f)
    val damageMult: Float get() = 1f + 0.10f * (level - 1) + (if (has(HeraldAbility.WUCHT)) 0.25f else 0f)

    val maxed: Boolean get() = level >= MAX_LEVEL
    val levelStartXp: Float get() = thresholds[level - 1].toFloat()
    val nextLevelXp: Float get() = if (maxed) xp else thresholds[level].toFloat()

    /** Fortschritt zur nächsten Stufe, 0…1. */
    val progress: Float
        get() = if (maxed) 1f else ((xp - levelStartXp) / (nextLevelXp - levelStartXp)).coerceIn(0f, 1f)

    /** Die Fähigkeit, die als Nächste kommt (null, wenn alle frei sind). */
    val nextAbility: HeraldAbility? get() = HeraldAbility.entries.getOrNull(abilities.size)

    /** Fügt Erfahrung hinzu und gibt zurück, wie viele Stufen dabei erreicht wurden. */
    fun addXp(amount: Float): Int {
        if (maxed) return 0
        val before = level
        xp += amount
        while (level < MAX_LEVEL && xp >= thresholds[level]) level++
        return level - before
    }
}
