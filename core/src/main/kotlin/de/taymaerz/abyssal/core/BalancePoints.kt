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
    /** BP eines nackten Rotzahns (82 Leben, 9 Hieb alle 1,2 s, leicht, Tempo 1). */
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

    /** Was die Kräfte einer Kreatur zusammen wert sind (siehe [Power]). */
    fun powerPoints(b: Body): Float = b.powers.sumOf { it.points(b.stats).toDouble() }.toFloat()

    /** Gesamt-BP einer Einheit. */
    fun of(b: Body): Float = core(b.stats) + powerPoints(b)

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
            BattalionAbility.GIFTWOLKE, BattalionAbility.FLAMMENWAND -> boost(base, dpsMult = 1f + 2f / hitsPerCooldown)
            BattalionAbility.KLINGENSTURM -> boost(base, dpsMult = 1f + 1.5f / hitsPerCooldown)
            BattalionAbility.EISSTURM, BattalionAbility.SCHRECKENSRUF -> boost(base, ehpMult = 1f + 3f / a.cooldown)
            BattalionAbility.BLUTMAHL -> 0.2f * base.hp * perHealedHp * (FIGHT_SECONDS / a.cooldown) + boost(base, dpsMult = 1f + 1f / hitsPerCooldown)
            BattalionAbility.VERSTEINERN -> timed(ehp = 3f)
            BattalionAbility.SCHATTENSCHRITT -> timed(ehp = 2f)
        }
    }
}
