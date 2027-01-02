package de.taymaerz.abyssal.core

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

class Creature(val id: Int, val body: Body) : Bearer {
    override var trinket: Trinket? = null
    override var trinketTimer = 0f
    override var trinketHits = 0
    /** Klebt an Kaugummi oder riecht die Riesensocke: halbes Tempo, so lange. */
    var gummed = 0f
    /** Feld, zu dem die Einheit nach der Welle zurückkehrt, -1 = keines. */
    @Transient var camp = -1
    /** Waffe und Rüstung aus der Schmiede (siehe [Gear]) und der Gang dorthin. */
    var arms: Gear? = null
    var mail: Gear? = null
    @Transient var errand: Gear? = null
    @Transient var errandWait = 0f
    val aspects = mutableListOf<Aspect>()
    var trait: Trait? = null
    override var x = 0f
    override var y = 0f
    override var hp = body.stats.hp
    var state = CreatureState.AKTIV
    var timer = 0f
    var cooldown = 0f
    var path: List<Int> = emptyList()
    var repath = 0f
    /** Echtzeit-Ende einer Verletzung aus einer Expedition (ms, Systemzeit). */
    var injuredUntilMs = 0L
    var pendingAspects: List<Aspect> = emptyList()
    var frenzy = 0f
    /** Schutzzauber: so lange 40 % weniger Schaden. */
    var ward = 0f
    /** Durch einen Zauber gerufen; geht mit dem Ende der Welle. */
    @Transient var called = false
    /** Gefühle, Worte, Rausch und Zufriedenheit (siehe [Moods]). */
    val mind = Mind()
    var held = false
    var prodCooldown = 0f
    var facing = 1f
    var attackAnim = 0f
    /** Erfahrung aus Kämpfen; bestimmt die Stufe (siehe [Veterancy]). */
    var xp = 0f
    /** Gehört zum Gefolge des Vorboten (wird nicht ausgebrütet, sondern angeworben). */
    var herald = false
    /** Leihgabe eines Marionettenstaats für die Dauer einer Welle. */
    var allied = false
    /** Zuletzt angegriffener Held: Der Hinterhalt zählt nur beim ersten Schlag. */
    @Transient internal var prey: Hero? = null
    /** Hat sein eines Wiederaufstehen schon verbraucht (Phönix, Skelette, Mumien). */
    var revived = false
    /** Pause bis zum nächsten Bekehrungsversuch dieses Bekehrers. */
    var convertTimer = 0f
    /** Ein Söldnerheld aus der Gilde trägt einen eigenen Namen. */
    var mercName: String? = null
    /** Aus dem Kreaturenlabor: Entwurf, Inventar und Gaben. */
    var craft: Crafted? = null
    /** Grundwerte: die des Körpers oder die aus den gebastelten Teilen. */
    val stats: UnitStats get() = craft?.base?.stats ?: body.stats
    private fun gift(k: GiftKind): Float = craft?.gift(k) ?: 0f
    /** Kam als bekehrter Held in die Höhle (nur für Text und Karten). */
    var defected = false
    /** Zweiter Körper einer Verschmelzung (z. B. Zombie + Goblin). */
    var hybrid: Body? = null
    /** Zusatzfaktoren aus der Verschmelzung. */
    var hybridHp = 1f
    var hybridDamage = 1f

    /** Name des Körpers, bei einer Verschmelzung beide Namen (gleiche Körper nur einmal). */
    val displayLabel: String
        get() = hybrid?.let { if (it == body) body.label else "${body.label} ${it.label}" } ?: body.label

    val isHerald: Boolean get() = body == Body.VORBOTE
    /** Vom Spiel gesetzt: Segen des Schläfers für Leben und Tempo. */
    var hpMult = 1f
    var speedMult = 1f
    /** Gekaufte Verbesserungen dieser Einheit (siehe [UnitUpgrades]). */
    var upHp = 1f
    /** Verbündete vom Schlag „Bollwerk“ halten mehr aus; bleibt, wenn Verbesserungen neu verteilt werden. */
    var bulwark = 1f
    var upDamage = 1f
    var upSpeed = 1f
    var upRange = 0f
    /** Steht gerade auf dem Wehrgang einer Mauer oder eines Torhauses (mehr Reichweite, Deckung). */
    @Transient var onWall = false
    /** Zugewiesenes Mauerfeld (-1: keins) und ob sie schon oben steht. */
    @Transient var post = -1
    /** Eingang, den sie als Teil der Grundgarnison bewacht, sonst -1 (siehe Garrison.kt). */
    @Transient var sentry = -1
    @Transient var posted = false
    /** Wurfspeere, die noch übrig sind (siehe [Spears]); nach der Welle gibt es neue. */
    @Transient var spears = Spears.of(body)
    /** Kriegselefanten: Pause zwischen zwei Tritten und Rest des Amoklaufs. */
    @Transient var trampleTimer = 0f
    @Transient var amok = 0f
    @Transient var panicked = false

    /** Das Reittier unter dem Sattel (vom Spiel gesetzt, siehe [Mounts]). */
    @Transient var mount: MountKind? = null

    val level: Int get() = Veterancy.level(xp)
    val rankName: String get() = Veterancy.names[level]
    private val levelMult: Float get() = 1f + 0.12f * level

    val name: String get() = buildString {
        mercName?.let { append(it).append(" · "); }
        if (level > 0) append(rankName).append(' ')
        append(displayLabel)
        if (aspects.isNotEmpty()) append(tr(" mit ", " with ")).append(aspects.joinToString(", ") { it.label })
    }

    val maxHp: Float get() = (stats.hp + (craft?.itemHp ?: 0f) + (if (Aspect.HORNSCHAEDEL in aspects) 25f else 0f)) * (1f + gift(GiftKind.LEBEN)) * levelMult * hpMult * upHp * bulwark * hybridHp * (1f + (arms?.hp ?: 0f) + (mail?.hp ?: 0f)) * (mount?.trait?.hp ?: 1f)
    val armor: ArmorClass get() = if (Aspect.HORNSCHAEDEL in aspects) ArmorClass.SCHWER else stats.armor
    val speed: Float get() = (stats.speed + (if (Aspect.ASCHENSCHWINGEN in aspects) 0.6f else 0f)) * speedMult * upSpeed * (1f + (arms?.spd ?: 0f) + (mail?.spd ?: 0f)) * (mount?.trait?.speed ?: 1f) *
        (1f + gift(GiftKind.FLINK) + (craft?.itemSpd ?: 0f)).coerceAtLeast(0.3f) * trinketPace(this) * (if (gummed > 0f) 0.5f else 1f) * mind.haste
    val damageType: DamageType get() = when {
        Aspect.FLAMMENMAUL in aspects -> DamageType.FEUER
        Aspect.KETTENFAEUSTE in aspects -> DamageType.DUNKEL
        gift(GiftKind.FEUER) > 0f -> DamageType.FEUER
        gift(GiftKind.DUNKEL) > 0f -> DamageType.DUNKEL
        arms?.type != null -> arms!!.type!!
        else -> stats.damageType
    }
    val range: Float get() = if (spears <= 0 && !onWall && Spears.isThrower(body)) Spears.BLADE else maxOf(
        stats.range + gift(GiftKind.REICHWEITE) + (craft?.itemRange ?: 0f),
        if (Aspect.FLAMMENMAUL in aspects) 3f else 0f,
        if (Aspect.KETTENFAEUSTE in aspects) 2f else 0f,
    ) + upRange + (arms?.reach ?: 0f) + (if (onWall) Defenses.WALL_RANGE else 0f)
    val attack: Float get() {
        var a = stats.attack + (craft?.itemAtk ?: 0f)
        if (!posted) a *= mount?.trait?.damage ?: 1f // oben auf der Mauer bleibt das Tier unten
        a *= 1f + gift(GiftKind.WUCHT) + gift(GiftKind.FEUER) + gift(GiftKind.DUNKEL)
        if (Aspect.KLAUEN in aspects) a += 6f
        if (Aspect.FLAMMENMAUL in aspects) a += 4f
        if (Aspect.KETTENFAEUSTE in aspects) a += 3f
        when (trait) {
            Trait.WAHNSINNSBLICK -> a *= 1.25f
            Trait.SCHUECHTERN -> a *= 0.7f
            else -> {}
        }
        return a * levelMult * upDamage * hybridDamage * (1f + (arms?.atk ?: 0f) + (mail?.atk ?: 0f))
    }
    val dodge: Float get() = (if (Aspect.ASCHENSCHWINGEN in aspects) 0.2f else 0f) + (if (has(Power.AUSWEICHEN)) 0.2f else 0f) + gift(GiftKind.AUSWEICHEN)
    val reflect: Float get() = (if (Aspect.GLUTPANZER in aspects) 0.3f else 0f) + (if (has(Power.DORNEN)) 0.2f else 0f) + gift(GiftKind.DORNEN)
    val upkeepFood: Float get() = (if (has(Power.GENUEGSAM)) 0.015f else 0.03f) * (if (trait == Trait.HUNGRIG) 2f else 1f)
    val power: Int get() = 1 + aspects.size + level / 2
    val instability: Int get() = aspects.sumOf { it.instability }
    val available: Boolean get() = state == CreatureState.AKTIV && !held
    val fighting: Boolean get() = state == CreatureState.AKTIV && !held
}

class Hero(val type: HeroType, override var x: Float, override var y: Float) : Bearer {
    override var hp = type.stats.hp
    override var trinket: Trinket? = null
    override var trinketTimer = 0f
    override var trinketHits = 0
    /** Gehört zum feindlichen Kult im PvP, nicht zur Lichtwacht. */
    var npc = false
    /** Wellenheld aus der Treppe eines Neutrums: Nummer des Kults, sonst -1. */
    var stair = -1
    /** Wer ihn geschickt hat: -1 − Nummer für den Kult eines Neutrums, sonst der Sitz eines KI-Dorfs oder eines Mitspielers. */
    var band = -1
    /** Eindringling eines Mitspielers: sieht aus wie diese Kreatur. */
    var look: Body? = null
    /** Kopie aus dem Nachleben: durchscheinend. */
    var echo = false
    /** Schadensfaktor (Eindringlinge tragen die Wucht ihrer Kreatur mit). */
    var atk = 1f
    var cooldown = 0.5f
    var slow = 0f
    var blind = 0f
    var confused = 0f
    /** Brandfeld: brennt noch so lange, Schaden im halben Sekundentakt. */
    var burn = 0f
    var burnTick = 0f
    /** Gift: wirkt so lange nach, Schaden im Sekundentakt. */
    var poison = 0f
    var poisonTick = 0f
    /** Giftzahn: Schaden je Sekunde, wenn er stärker ist als gewöhnliches Gift. */
    var venom = 0f
    /** Verflucht: schlägt so lange ein Viertel schwächer zu. */
    var cursed = 0f
    /** Vereist und nass: ohne eigene Wirkung, aber Zutaten für [Reaction]. [react] ist die Pause bis zur nächsten. */
    var chill = 0f
    var wet = 0f
    var react = 0f
    /** Seelennetz: Heilung ist so lange gesperrt. */
    var healBlock = 0f
    /** Hühnerfluch: gackert so lange und schlägt kaum zu. */
    var hexed = 0f
    var lastTile = -1
    var wanderTarget = -1
    /** Wer ihn zuletzt erwischt hat: Brennen und Gift gehen auf dessen Konto. */
    @Transient var lastDealer = Dealer.REST
    var stun = 0f
    var facing = 1f
    var attackAnim = 0f
    /** Belagerungsgerät, Baustil seiner Fraktion, Mauerfeld mit heruntergelassener Brücke, Zeit an der Leiter. */
    var gear: SiegeGear? = null
    var siegeStyle: Faction = Faction.MENSCHEN
    var docked = -1
    var climb = 0f
    val mind = Mind()
    /** Nur Bruder Aldric: Zeit bis zum nächsten Lichtstoß und ob er seinen Racheschwur gesprochen hat. */
    var pulseTimer = 6f
    var enraged = false
    /** Blutmond: zähere Helden. */
    var maxHp = type.stats.hp
    val boss: Boolean get() = type == HeroType.ALDRIC
    /** Nachtragend: Er war schon einmal hier. Und wen er zuletzt niedergeschlagen hat. */
    var grudge: Grudge? = null
    /** Eigenart der besonderen Welle, mit der er gekommen ist. */
    var twist: WaveTwist? = null
    /** Hauptmann einer Bosswelle; null bei Bruder Aldric selbst und allen anderen. */
    var chief: Chief? = null
    /** Kennung für Mitwächter im Koop, 0 bis zum ersten Abgleich. */
    internal var uid = 0
    internal var felled: String? = null
}

/** MOTIF: Bilder „s_<text>“ regnen auf den Umkreis (Zauber). */
enum class EffectKind { HIT, SPELL, DIG, TEXT, SLAP, IMPACT, DEATH, MOTIF }

/** Was bei einem Treffer fliegt, wenn die Schadensart allein es nicht sagt. */
enum class Missile { SPEER, STEIN, WASSER }

/** [type] und [missile] bestimmen bei HIT Geschoss und Einschlag; ohne sie entscheidet die Farbe. */
class Effect(
    val kind: EffectKind, val x: Float, val y: Float, val x2: Float, val y2: Float, val color: Int, var ttl: Float, val radius: Float = 0f, val text: String = "",
    val type: DamageType? = null, val missile: Missile? = null,
) {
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
