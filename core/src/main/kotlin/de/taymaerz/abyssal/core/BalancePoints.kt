package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Balancepunkte (BP): eine Zahl für die Kampfkraft einer Einheit. Leben, Rüstung, Schaden, Schlagtempo,
 * Reichweite, Laufgeschwindigkeit und Fähigkeiten werden in dieselbe Währung umgerechnet. Daraus ergeben
 * sich Brutkosten und Brutzeit, so dass jede Einheit genau so viel kostet, wie sie leistet.
 *
 * Grundidee (Lanchester): Wer doppelt so viel aushält ODER doppelt so viel austeilt, ist etwa √2-mal so viel
 * wert; wer beides doppelt kann, doppelt. Deshalb
 *
 *     Kern-BP = K · √(wirksamer Schaden je Sekunde · wirksames Leben) · Reichweitenfaktor · Tempofaktor
 *
 * K ist so gewählt, dass ein Rotzahn ohne Fähigkeiten genau [REFERENCE] BP hat.
 */
object BalancePoints {
    /** BP eines nackten Rotzahns (70 Leben, 8 Hieb alle 1,2 s, leicht, Tempo 1). */
    const val REFERENCE = 20f

    /** Bezugsdauer eines Gefechts in Sekunden: so lange wirken Heilung und Dauerfähigkeiten. */
    const val FIGHT_SECONDS = 20f

    // ------------------------------------------------------------------ Gegnermischung

    /** Alle Helden aller Wellen, einmal gezählt. Nach ihnen richtet sich, was Schadensart und Rüstung wert sind. */
    private val heroMix: List<HeroType> = Waves.list.flatten()

    /** Anteil am Heldenleben je Rüstungsklasse: so oft trifft ein Schlag auf Leicht, Schwer oder Geist. */
    private val armorShare: Map<ArmorClass, Float> = run {
        val total = heroMix.sumOf { it.stats.hp.toDouble() }.toFloat()
        ArmorClass.entries.associateWith { a -> heroMix.filter { it.stats.armor == a }.sumOf { it.stats.hp.toDouble() }.toFloat() / total }
    }

    /** Anteil am Heldenschaden je Schadensart. */
    private val incomingShare: Map<DamageType, Float> = run {
        fun dps(h: HeroType) = h.stats.attack / h.stats.cooldown
        val total = heroMix.sumOf { dps(it).toDouble() }.toFloat()
        DamageType.entries.associateWith { t -> heroMix.filter { it.stats.damageType == t }.sumOf { dps(it).toDouble() }.toFloat() / total }
    }

    /** Durchschnittlicher Faktor einer Schadensart gegen die Helden. */
    fun damageFactor(t: DamageType): Float = ArmorClass.entries.sumOf { (DamageTable.factor(t, it) * armorShare.getValue(it)).toDouble() }.toFloat()

    /** Durchschnittlicher Faktor, mit dem Heldenschaden eine Rüstungsklasse trifft (kleiner = zäher). */
    fun armorFactor(a: ArmorClass): Float = DamageType.entries.sumOf { (DamageTable.factor(it, a) * incomingShare.getValue(it)).toDouble() }.toFloat()

    // ------------------------------------------------------------------ Kern

    fun dps(s: UnitStats): Float = s.attack / s.cooldown * damageFactor(s.damageType)
    fun ehp(s: UnitStats): Float = s.hp / armorFactor(s.armor)

    /** Wer weiter reicht, trifft früher und steht hinter der Front: +8 % je Feld über Nahkampf, höchstens +35 %. */
    fun rangeFactor(range: Float): Float = 1f + (0.08f * (range - 1.1f)).coerceIn(0f, 0.35f)

    /** Tempo bringt die Einheit schneller ans Ziel: Tempo 1 = 1,0, Tempo 0,5 = 0,9, Tempo 1,6 = 1,12. */
    fun speedFactor(speed: Float): Float = 0.8f + 0.2f * speed

    private fun raw(s: UnitStats): Float = sqrt(dps(s) * ehp(s)) * rangeFactor(s.range) * speedFactor(s.speed)

    private val K: Float = REFERENCE / raw(Body.ROTZAHN.stats)

    /** Kern-BP aus den nackten Werten. */
    fun core(s: UnitStats): Float = K * raw(s)

    /** BP, die ein Faktor auf Schaden ([dpsMult]) und Leben ([ehpMult]) einer Einheit wert ist. */
    fun boost(s: UnitStats, dpsMult: Float = 1f, ehpMult: Float = 1f): Float = core(s) * (sqrt(dpsMult * ehpMult) - 1f)

    /** BP je Lebenspunkt, den ein Rotzahn dazubekommt: der Wert von Heilung. */
    val perHealedHp: Float = run {
        val s = Body.ROTZAHN.stats
        core(s.copy(hp = s.hp + 1f)) - core(s)
    }

    // ------------------------------------------------------------------ Fähigkeiten

    /**
     * Eine Fähigkeit mit ihrem Wert in BP. [points] rechnet für eine bestimmte Einheit; [nominal] ist der Wert
     * für eine typische Trägerin ([sample]) und steht so in den Tabellen.
     */
    enum class Ability(private val labelRaw: String, private val ruleRaw: String, val points: (UnitStats) -> Float) {
        HEILEN("Heilen|Heal", "Unterstützer: 4 Leben/s an den schwächsten Verbündeten im Umkreis 2,5|Support: 4 health/s to the weakest ally within 2.5",
            { 4f * FIGHT_SECONDS * perHealedHp }),
        FLAECHE("Flächenschaden|Area damage", "Belagerer: halber Schaden an alle Helden im Umkreis 1,2 (im Schnitt 0,8 weitere)|Besieger: half damage to every hero within 1.2 (0.8 more on average)",
            { boost(it, dpsMult = 1f + 0.5f * 0.8f) }),
        ABSTAND("Abstand halten|Keep distance", "Fernkämpfer ab Reichweite 3 weichen Nahkämpfern aus: etwa ein Viertel weniger Treffer|Ranged from range 3 back off from melee: about a quarter fewer hits",
            { boost(it, ehpMult = 1.25f) }),
        GENUEGSAM("Genügsam|Frugal", "Halber Nahrungsunterhalt (0,015 statt 0,03 je s): spart 4,5 Nahrung am Tag|Half food upkeep: saves 4.5 food a day",
            { 3f }),
        LICHTHEILUNG("Heilende Aura|Healing aura", "Einhorn: 9 Leben/s an alle Verletzten im Umkreis 3,5 (im Schnitt 3)|Unicorn: 9 health/s to every wounded ally within 3.5 (3 on average)",
            { 9f * 3f * FIGHT_SECONDS * perHealedHp }),
        WUNSCH("Essenzquell|Essence spring", "Dschinn: 0,35 Essenz/s, gut 100 am Tag|Genie: 0.35 essence/s, about 100 a day",
            { 30f }),
        AUFERSTEHUNG("Auferstehung|Rebirth", "Phönix: steht einmal mit 60 % Leben wieder auf|Phoenix: rises once with 60 % health",
            { boost(it, ehpMult = 1.6f) }),
        BEKEHREN("Bekehren|Convert", "Bekehrer: dreht geschwächte Helden auf die eigene Seite|Converter: turns weakened heroes to your side",
            { 15f });

        val label: String get() = bi(labelRaw)
        val rule: String get() = bi(ruleRaw)
        val sample: Body get() = when (this) {
            HEILEN, GENUEGSAM -> Body.SCHLACKENHAND
            FLAECHE -> Body.SCHLEUDER
            ABSTAND -> Body.MOOSSPAEHER
            LICHTHEILUNG -> Body.LEG_EINHORN
            WUNSCH -> Body.LEG_DSCHINN
            AUFERSTEHUNG -> Body.LEG_PHOENIX
            BEKEHREN -> Body.BEKEHRER
        }
        val nominal: Float get() = points(sample.stats)
    }

    /** Welche Fähigkeiten eine Einheit wirklich im Spiel hat (Rolle, Sonderkörper). */
    fun abilitiesOf(b: Body): List<Ability> = buildList {
        val s = b.stats
        if (s.role == Role.STUETZE) add(Ability.HEILEN)
        if (s.role == Role.BELAGERER) add(Ability.FLAECHE)
        if (s.range >= 3f) add(Ability.ABSTAND)
        when (b) {
            Body.SCHLACKENHAND -> add(Ability.GENUEGSAM)
            Body.LEG_EINHORN -> add(Ability.LICHTHEILUNG)
            Body.LEG_DSCHINN -> add(Ability.WUNSCH)
            Body.LEG_PHOENIX -> add(Ability.AUFERSTEHUNG)
            Body.BEKEHRER -> add(Ability.BEKEHREN)
            else -> {}
        }
    }

    fun abilityPoints(b: Body): Float = abilitiesOf(b).sumOf { it.points(b.stats).toDouble() }.toFloat()

    /** Gesamt-BP einer Einheit. */
    fun of(b: Body): Float = core(b.stats) + abilityPoints(b)

    // ------------------------------------------------------------------ Kosten

    /** Nahrung je BP: Ein Rotzahn (20 BP + 0) kostet wie bisher 10 Nahrung. */
    const val FOOD_PER_POINT = 0.5f
    /** Gold je BP über [GOLD_FREE]: Starke Einheiten brauchen auch Gold. */
    const val GOLD_PER_POINT = 1.5f
    const val GOLD_FREE = 25f
    /** Brutzeit je BP: Ein Rotzahn braucht wie bisher 15 s. */
    const val SECONDS_PER_POINT = 0.75f

    fun hatchFood(b: Body): Float = max(5f, (of(b) * FOOD_PER_POINT).roundToInt().toFloat())
    fun hatchGold(b: Body): Float = (max(0f, of(b) - GOLD_FREE) * GOLD_PER_POINT / 5f).roundToInt() * 5f
    fun hatchSeconds(b: Body): Float = max(8f, (of(b) * SECONDS_PER_POINT).roundToInt().toFloat())

    // ------------------------------------------------------------------ Was Zusätze wert sind

    /** BP von Aspekten, auf einen Rotzahn gerechnet. */
    fun aspectPoints(a: Aspect, base: UnitStats = Body.ROTZAHN.stats): Float {
        val s = base
        val with = when (a) {
            Aspect.HORNSCHAEDEL -> core(s.copy(hp = s.hp + 25f, armor = ArmorClass.SCHWER))
            Aspect.FLAMMENMAUL -> core(s.copy(attack = s.attack + 4f, damageType = DamageType.FEUER, range = max(s.range, 3f)))
            Aspect.KLAUEN -> core(s.copy(attack = s.attack + 6f))
            Aspect.KETTENFAEUSTE -> core(s.copy(attack = s.attack + 3f, damageType = DamageType.DUNKEL, range = max(s.range, 2f)))
            Aspect.ASCHENSCHWINGEN -> core(s.copy(speed = s.speed + 0.6f)) + boost(s, ehpMult = 1f / 0.8f)
            // Wirft 30 % des Nahkampfschadens zurück: Helden teilen etwa so viel aus, wie der Rotzahn einsteckt.
            Aspect.GLUTPANZER -> core(s) + boost(s, dpsMult = 1f + 0.3f * heroDpsAgainst(s) / dps(s))
        }
        return with - core(s)
    }

    /** Was die Helden im Schnitt je Sekunde gegen diese Einheit austeilen (ein Held). */
    private fun heroDpsAgainst(s: UnitStats): Float =
        heroMix.map { it.stats.attack / it.stats.cooldown * DamageTable.factor(it.stats.damageType, s.armor) }.average().toFloat()

    fun traitPoints(t: Trait, base: UnitStats = Body.ROTZAHN.stats): Float = when (t) {
        Trait.WAHNSINNSBLICK -> boost(base, dpsMult = 1.25f)
        Trait.DOPPELSCHLAG -> boost(base, dpsMult = 2f)
        Trait.SCHUECHTERN -> boost(base, dpsMult = 0.7f)
        Trait.HUNGRIG -> -3f
    }

    /**
     * BP einer Bataillonsfähigkeit je Einheit: die Wirkung mal ihr Anteil an der Zeit (Dauer durch Abklingzeit).
     * Sofort wirkende Fähigkeiten zählen wie ein zusätzlicher Treffer bzw. eine Heilung je Abklingzeit.
     */
    fun battalionPoints(a: BattalionAbility, base: UnitStats = Body.ROTZAHN.stats): Float {
        val up = if (a.instant) 0f else a.duration / a.cooldown
        fun timed(dps: Float = 1f, ehp: Float = 1f) = boost(base, 1f + (dps - 1f) * up, 1f + (ehp - 1f) * up)
        val hitsPerCooldown = a.cooldown / base.cooldown
        return when (a) {
            BattalionAbility.SCHILDWALL -> timed(ehp = 1f / 0.6f, dps = 0.85f)
            BattalionAbility.STURMANGRIFF -> timed(dps = 1.3f * 1.15f)
            BattalionAbility.SALVE -> boost(base, dpsMult = 1f + 1.5f / hitsPerCooldown)
            BattalionAbility.SCHNELLFEUER -> timed(dps = 4f / 3f)
            BattalionAbility.SAMMELN -> 0.25f * base.hp * perHealedHp * (FIGHT_SECONDS / a.cooldown) * 2f
            BattalionAbility.KRIEGSTROMMEL -> timed(dps = 1.15f) * 2f
            BattalionAbility.BOMBARDEMENT -> boost(base, dpsMult = 1f + 1.4f / hitsPerCooldown)
            BattalionAbility.STELLUNG -> timed(dps = 1.4f)
            BattalionAbility.UNERSCHUETTERLICH -> timed(ehp = 2f)
        }
    }
}
