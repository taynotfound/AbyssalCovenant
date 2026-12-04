package com.taynotfound.abyssal.core

class Imp(var x: Float, var y: Float) {
    var path: List<Int> = emptyList()
    var task: Int = -1          // Ziel-Feld (Fels zum Graben oder Falle zum Reparieren)
    var taskIsRepair = false
    var work = 0f
    var idleTimer = 0f
    var boost = 0f
    var held = false
    var prodCooldown = 0f
    /** Blickrichtung für die Darstellung (−1 links, 1 rechts). */
    var facing = 1f
}

enum class CreatureState { AKTIV, FUSION, VERWUNDET, EXPEDITION }

class Creature(val id: Int, val body: Body) {
    val aspects = mutableListOf<Aspect>()
    var trait: Trait? = null
    var x = 0f
    var y = 0f
    var hp = body.stats.hp
    var state = CreatureState.AKTIV
    var timer = 0f
    var cooldown = 0f
    var path: List<Int> = emptyList()
    var repath = 0f
    /** Echtzeit-Ende einer Verletzung aus einer Expedition (ms, Systemzeit). */
    var injuredUntilMs = 0L
    var pendingAspects: List<Aspect> = emptyList()
    var frenzy = 0f
    var held = false
    var prodCooldown = 0f
    var facing = 1f
    var attackAnim = 0f
    /** Erfahrung aus Kämpfen; bestimmt die Stufe (siehe [Veterancy]). */
    var xp = 0f
    /** Vom Spiel gesetzt: Segen des Schläfers für Leben und Tempo. */
    var hpMult = 1f
    var speedMult = 1f

    val level: Int get() = Veterancy.level(xp)
    val rankName: String get() = Veterancy.names[level]
    private val levelMult: Float get() = 1f + 0.12f * level

    val name: String get() = buildString {
        if (level > 0) append(rankName).append(' ')
        append(body.label)
        if (aspects.isNotEmpty()) append(tr(" mit ", " with ")).append(aspects.joinToString(", ") { it.label })
    }

    val maxHp: Float get() = (body.stats.hp + (if (Aspect.HORNSCHAEDEL in aspects) 25f else 0f)) * levelMult * hpMult
    val armor: ArmorClass get() = if (Aspect.HORNSCHAEDEL in aspects) ArmorClass.SCHWER else body.stats.armor
    val speed: Float get() = (body.stats.speed + (if (Aspect.ASCHENSCHWINGEN in aspects) 0.6f else 0f)) * speedMult
    val damageType: DamageType get() = when {
        Aspect.FLAMMENMAUL in aspects -> DamageType.FEUER
        Aspect.KETTENFAEUSTE in aspects -> DamageType.DUNKEL
        else -> body.stats.damageType
    }
    val range: Float get() = maxOf(
        body.stats.range,
        if (Aspect.FLAMMENMAUL in aspects) 3f else 0f,
        if (Aspect.KETTENFAEUSTE in aspects) 2f else 0f,
    )
    val attack: Float get() {
        var a = body.stats.attack
        if (Aspect.KLAUEN in aspects) a += 6f
        if (Aspect.FLAMMENMAUL in aspects) a += 4f
        if (Aspect.KETTENFAEUSTE in aspects) a += 3f
        when (trait) {
            Trait.WAHNSINNSBLICK -> a *= 1.25f
            Trait.SCHUECHTERN -> a *= 0.7f
            else -> {}
        }
        return a * levelMult
    }
    val dodge: Float get() = if (Aspect.ASCHENSCHWINGEN in aspects) 0.2f else 0f
    val reflect: Float get() = if (Aspect.GLUTPANZER in aspects) 0.3f else 0f
    val upkeepFood: Float get() = (if (body == Body.SCHLACKENHAND) 0.015f else 0.03f) * (if (trait == Trait.HUNGRIG) 2f else 1f)
    val power: Int get() = 1 + aspects.size + level / 2
    val instability: Int get() = aspects.sumOf { it.instability }
    val available: Boolean get() = state == CreatureState.AKTIV && !held
    val fighting: Boolean get() = state == CreatureState.AKTIV && !held
}

class Hero(val type: HeroType, var x: Float, var y: Float) {
    var hp = type.stats.hp
    var cooldown = 0.5f
    var slow = 0f
    var blind = 0f
    var confused = 0f
    var lastTile = -1
    var wanderTarget = -1
    var stun = 0f
    var facing = 1f
    var attackAnim = 0f
    /** Nur Bruder Aldric: Zeit bis zum nächsten Lichtstoß und ob er seinen Racheschwur gesprochen hat. */
    var pulseTimer = 6f
    var enraged = false
    /** Blutmond: zähere Helden. */
    var maxHp = type.stats.hp
    val boss: Boolean get() = type == HeroType.ALDRIC
}

enum class EffectKind { HIT, SPELL, DIG, TEXT, SLAP, IMPACT, DEATH }

class Effect(val kind: EffectKind, val x: Float, val y: Float, val x2: Float, val y2: Float, val color: Int, var ttl: Float, val radius: Float = 0f, val text: String = "") {
    val maxTtl = ttl
}

class Expedition(
    val target: ExpeditionTarget,
    val stance: Stance,
    val creatureIds: List<Int>,
    val startMs: Long,
    val durationMs: Long,
    val seed: Long,
) {
    val endMs: Long get() = startMs + durationMs
}

enum class CardKind { STORY, INFO, GOOD, BAD, MAJOR }

data class Card(val title: String, val text: String, val kind: CardKind = CardKind.INFO, val icon: String = "")
