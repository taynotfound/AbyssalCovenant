package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/**
 * Was eine Kreatur kann. Jede hat ihre Kräfte aus der eigenen Sage, nicht aus ihrer Rolle: Der Tengu weicht aus,
 * der Zmey schlägt mit drei Köpfen, die Glucke wärmt alle um sich herum.
 *
 * [dps] und [ehp] sagen, wie viel mehr Schaden oder Leben die Kraft im Schnitt wert ist, [flat] sind feste
 * Balancepunkte für alles, was anderen hilft. Daraus errechnet [BalancePoints] Nahrung, Gold und Dauer der Ausbildung.
 * [drill] ist die Übung, die ein Bataillon solcher Kreaturen beherrscht.
 */
enum class Power(
    private val labelRaw: String, private val ruleRaw: String,
    val dps: Float = 1f, val ehp: Float = 1f, val flat: Float = 0f,
    val drill: BattalionAbility? = null,
) {
    // ---------- Was ein Treffer anrichtet ----------
    GIFTZAHN("Giftzahn|Venom fang", "Ihr Gift wirkt länger und stärker, je härter sie zuschlägt|Its venom lasts longer and bites harder the stronger the blow", dps = 1.25f, drill = BattalionAbility.GIFTWOLKE),
    BRAND("Brandstifter|Fire starter", "Jeder sechste Treffer setzt das Ziel in Brand|Every sixth hit sets the target on fire", dps = 1.25f, drill = BattalionAbility.FLAMMENWAND),
    SEUCHE("Faule Wunden|Festering wounds", "Getroffene lassen sich 4 s lang nicht heilen|Those hit cannot be healed for 4 s", dps = 1.1f, drill = BattalionAbility.GIFTWOLKE),
    BETAEUBEN("Betäuben|Stun", "Jeder sechste Treffer betäubt 1 s lang|Every sixth hit stuns for 1 s", ehp = 1.2f, drill = BattalionAbility.SCHRECKENSRUF),
    BLENDEN("Blenden|Blind", "Jeder siebte Treffer blendet gut 1 s lang|Every seventh hit blinds for a good second", ehp = 1.15f, drill = BattalionAbility.SCHATTENSCHRITT),
    VERWIRREN("Verwirren|Bewilder", "Jeder achte Treffer verwirrt 2 s lang, der Held irrt umher|Every eighth hit confuses for 2 s, the hero wanders about", ehp = 1.2f, drill = BattalionAbility.SCHRECKENSRUF),
    VEREISEN("Vereisen|Freeze", "Treffer bremsen 2,5 s lang auf halbes Tempo, jeder zehnte friert fest|Hits slow to half speed for 2.5 s, every tenth freezes solid", ehp = 1.2f, drill = BattalionAbility.EISSTURM),
    FLUCH("Fluch|Curse", "Getroffene schlagen 4 s lang ein Viertel schwächer zu|Those hit strike a quarter weaker for 4 s", ehp = 1.2f, drill = BattalionAbility.SCHRECKENSRUF),
    RUECKSTOSS("Rückstoß|Knockback", "Jeder vierte Treffer wirft das Ziel ein Feld zurück|Every fourth hit throws the target back one tile", ehp = 1.15f, drill = BattalionAbility.STURMANGRIFF),
    LEBENSRAUB("Lebensraub|Life steal", "Heilt sich um ein Viertel des Schadens|Heals itself for a quarter of the damage", ehp = 1.2f, drill = BattalionAbility.BLUTMAHL),
    SEELENFRESSER("Seelenfresser|Soul eater", "Jeder erschlagene Held heilt ein Viertel des Lebens und bringt 1 Essenz|Every slain hero restores a quarter of its health and yields 1 essence", ehp = 1.1f, flat = 2f, drill = BattalionAbility.BLUTMAHL),
    GOLDGIER("Goldgier|Greed", "Jeder erschlagene Held bringt 4 Gold extra|Every slain hero yields 4 extra gold", flat = 3f),
    // ---------- Wie sie zuschlägt ----------
    FLAECHE("Flächenschaden|Area damage", "Halber Schaden an alle Helden im Umkreis 1,2 um das Ziel|Half damage to every hero within 1.2 of the target", dps = 1.4f, drill = BattalionAbility.BOMBARDEMENT),
    SPALTHIEB("Spalthieb|Cleave", "Ein zweiter Held neben dem Ziel nimmt halben Schaden|A second hero next to the target takes half damage", dps = 1.25f, drill = BattalionAbility.KLINGENSTURM),
    MEHRFACH("Viele Köpfe|Many heads", "Trifft bis zu zwei weitere Helden in Reichweite mit einem Drittel|Hits up to two more heroes in range for a third", dps = 1.28f, drill = BattalionAbility.SALVE),
    KETTENBLITZ("Kettenblitz|Chain lightning", "Der Treffer springt auf bis zu zwei Helden über|The hit leaps to up to two more heroes", dps = 1.25f, drill = BattalionAbility.KLINGENSTURM),
    VOLLSTRECKER("Vollstrecker|Executioner", "+60 % Schaden gegen Helden unter 40 % Leben|+60 % damage against heroes below 40 % health", dps = 1.2f, drill = BattalionAbility.STURMANGRIFF),
    RIESENTOETER("Riesentöter|Giant slayer", "+35 % Schaden gegen schwere Rüstung und Anführer|+35 % damage against heavy armour and leaders", dps = 1.15f, drill = BattalionAbility.STURMANGRIFF),
    HINTERHALT("Hinterhalt|Ambush", "Der erste Schlag gegen ein neues Ziel trifft fast doppelt|The first blow against a new target hits almost twice as hard", dps = 1.2f, drill = BattalionAbility.SCHATTENSCHRITT),
    SCHARFSCHUETZE("Scharfschütze|Sharpshooter", "Jeder fünfte Schuss trifft doppelt|Every fifth shot hits twice as hard", dps = 1.2f, drill = BattalionAbility.SALVE),
    BLUTRAUSCH("Blutrausch|Blood frenzy", "Unter halbem Leben +50 % Schaden|Below half health +50 % damage", dps = 1.2f, drill = BattalionAbility.STURMANGRIFF),
    RUDEL("Rudel|Pack", "+7 % Schaden je Artgenosse im Umkreis 3, höchstens +35 %|+7 % damage per fellow within 3, at most +35 %", dps = 1.15f, drill = BattalionAbility.KRIEGSTROMMEL),
    MAUERBRECHER("Mauerbrecher|Wall breaker", "+80 % Schaden gegen Belagerungsgerät und fremde Herzsteine|+80 % damage against siege engines and enemy Heartstones", dps = 1.1f, drill = BattalionAbility.STELLUNG),
    // ---------- Was sie aushält ----------
    STEINHAUT("Steinhaut|Stone skin", "Nimmt ein Fünftel weniger Schaden|Takes a fifth less damage", ehp = 1.25f, drill = BattalionAbility.VERSTEINERN),
    DORNEN("Dornen|Thorns", "Wirft 20 % des Nahkampfschadens zurück|Returns 20 % of melee damage", dps = 1.12f, drill = BattalionAbility.SCHILDWALL),
    AUSWEICHEN("Ausweichen|Dodge", "Jeder fünfte Angriff geht ins Leere|Every fifth attack misses", ehp = 1.25f, drill = BattalionAbility.SCHATTENSCHRITT),
    GESPENST("Körperlos|Incorporeal", "Ein Drittel aller Hiebe, Stiche und Stöße geht hindurch|A third of all cuts, stabs and blows pass right through", ehp = 1.2f, drill = BattalionAbility.SCHATTENSCHRITT),
    REGENERATION("Nachwachsen|Regrowth", "Heilt auch im Kampf 1,5 % ihres Lebens je Sekunde|Regrows 1.5 % of its health per second, even in battle", ehp = 1.2f, drill = BattalionAbility.SAMMELN),
    WIEDERKEHR("Wiederkehr|Return", "Steht einmal je Welle mit 40 % Leben wieder auf|Rises once per wave with 40 % health", ehp = 1.4f, drill = BattalionAbility.SAMMELN),
    TODESKNALL("Letzter Knall|Last bang", "Explodiert beim Fallen und trifft alle Helden im Umkreis 1,8|Explodes when it falls, hitting every hero within 1.8", dps = 1.1f, drill = BattalionAbility.FLAMMENWAND),
    SPOTT("Spott|Taunt", "Helden in Reichweite schlagen zuerst nach ihr|Heroes in range strike at it first", ehp = 1.05f, drill = BattalionAbility.SCHILDWALL),
    ABSTAND("Flinke Füße|Light feet", "Weicht Nahkämpfern aus, statt sich stellen zu lassen|Steps away from melee fighters instead of being caught", ehp = 1.25f, drill = BattalionAbility.SCHNELLFEUER),
    // ---------- Was sie für andere tut ----------
    HEILEN("Heilen|Heal", "4 Leben je Sekunde für den schwächsten Verbündeten im Umkreis 2,5|4 health per second to the weakest ally within 2.5", flat = 4f * BalancePoints.FIGHT_SECONDS * HP_POINTS, drill = BattalionAbility.SAMMELN),
    HEILAURA("Wärmende Nähe|Warming presence", "1,5 Leben je Sekunde für alle Verwundeten im Umkreis 3|1.5 health per second to all wounded within 3", flat = 1.5f * 3f * BalancePoints.FIGHT_SECONDS * HP_POINTS, drill = BattalionAbility.SAMMELN),
    KRIEGSGESANG("Kriegsgesang|War chant", "Verbündete im Umkreis 3 schlagen 12 % härter zu|Allies within 3 strike 12 % harder", flat = 6f, drill = BattalionAbility.KRIEGSTROMMEL),
    SCHUTZAURA("Schutzzeichen|Warding sign", "Verbündete im Umkreis 3 nehmen 12 % weniger Schaden|Allies within 3 take 12 % less damage", flat = 6f, drill = BattalionAbility.SCHILDWALL),
    FURCHTAURA("Furcht|Dread", "Helden im Umkreis 2,5 schlagen 15 % schwächer zu|Heroes within 2.5 strike 15 % weaker", flat = 5f, drill = BattalionAbility.SCHRECKENSRUF),
    FROSTAURA("Eiseskälte|Bitter cold", "Helden im Umkreis 2,2 bewegen sich nur halb so schnell|Heroes within 2.2 move at half speed", flat = 5f, drill = BattalionAbility.EISSTURM),
    GENUEGSAM("Genügsam|Frugal", "Isst nur die Hälfte|Eats only half", flat = 3f),
    SCHATZSUCHER("Goldspinner|Gold spinner", "Bringt laufend etwas Gold ein|Keeps bringing in a little gold", flat = 4f),
    // ---------- Nur sagenhafte und angeworbene Wesen ----------
    LICHTHEILUNG("Heilendes Licht|Healing light", "9 Leben je Sekunde für alle Verletzten im Umkreis 3,5|9 health per second to all wounded within 3.5", flat = 9f * 3f * BalancePoints.FIGHT_SECONDS * HP_POINTS, drill = BattalionAbility.SAMMELN),
    WUNSCH("Wunsch|Wish", "Schenkt laufend Essenz, gut 100 am Tag|Keeps giving essence, about 100 a day", flat = 30f),
    AUFERSTEHUNG("Auferstehung|Rebirth", "Steht einmal mit 60 % Leben aus der Asche auf|Rises from the ashes once with 60 % health", ehp = 1.6f),
    BEKEHREN("Bekehren|Convert", "Dreht geschwächte Helden auf die eigene Seite|Turns weakened heroes to your side", flat = 15f);

    val label: String get() = bi(labelRaw)
    val rule: String get() = bi(ruleRaw)
    internal val bit: Long get() = 1L shl ordinal

    /** Was die Kraft an einer Einheit mit diesen Werten in Balancepunkten wert ist. */
    fun points(s: UnitStats): Float = BalancePoints.boost(s, dps, ehp) + flat
}

/** Balancepunkte je geheiltem Lebenspunkt (siehe [BalancePoints.perHealedHp]; der Test hält beide gleich). */
internal const val HP_POINTS = 0.1213f

/** Gebastelte Wesen haben keine Sage, nur ein Handwerk. */
private val CRAFTED_HEALER = Power.HEILEN.bit
private val CRAFTED_SIEGE = Power.FLAECHE.bit

/** Kräfte dieser Kreatur als Bitmaske; Verschmolzene haben die beider Körper. */
internal fun powerMask(c: Creature): Long = when {
    c.craft != null -> when (c.stats.role) { Role.STUETZE -> CRAFTED_HEALER; Role.BELAGERER -> CRAFTED_SIEGE; else -> 0L }
    else -> c.body.powerBits or (c.hybrid?.powerBits ?: 0L)
}

fun Creature.has(p: Power): Boolean = powerMask(this) and p.bit != 0L
val Creature.powers: List<Power> get() = Power.entries.filter { has(it) }

/** Die Übungen eines Bataillons: erst was die Sage hergibt, dann was die Rolle lehrt. */
val Body.drills: List<BattalionAbility>
    get() = (powers.mapNotNull { it.drill } + when (stats.role) {
        Role.FRONT -> listOf(BattalionAbility.STURMANGRIFF, BattalionAbility.SCHILDWALL)
        Role.FERN -> listOf(BattalionAbility.SCHNELLFEUER, BattalionAbility.SALVE)
        Role.STUETZE -> listOf(BattalionAbility.KRIEGSTROMMEL, BattalionAbility.SAMMELN)
        Role.BELAGERER -> listOf(BattalionAbility.STELLUNG, BattalionAbility.BOMBARDEMENT)
    }).distinct().take(2) + BattalionAbility.UNERSCHUETTERLICH

/** Auf Feldzügen wird vereinfacht gekämpft: Dort zählt der Durchschnittswert der Kräfte. */
internal fun Creature.abroadMight(): Float = powers.fold(1f) { f, p -> f * p.dps }
internal fun Creature.abroadGuard(): Float = powers.fold(1f) { f, p -> f / p.ehp }

private fun Hero.sturdy() = boss || gear != null

/** Alles, was den Schlag gegen genau diesen Helden verstärkt. */
internal fun Game.powerMight(c: Creature, h: Hero): Float {
    val m = powerMask(c)
    if (m == 0L) return 1f
    fun on(p: Power) = m and p.bit != 0L
    var f = 1f
    if (on(Power.VOLLSTRECKER) && h.hp < h.maxHp * 0.4f) f *= 1.6f
    if (on(Power.RIESENTOETER) && (h.boss || h.type.stats.armor == ArmorClass.SCHWER)) f *= 1.35f
    if (on(Power.BLUTRAUSCH) && c.hp < c.maxHp * 0.5f) f *= 1.5f
    if (on(Power.SCHARFSCHUETZE) && rng.nextInt(5) == 0) f *= 2f
    if (on(Power.MAUERBRECHER) && h.gear != null) f *= 1.8f
    if (on(Power.HINTERHALT) && c.prey !== h) f *= 1.8f
    if (on(Power.RUDEL)) f *= 1f + 0.07f * min(5, creatures.count { it !== c && it.fighting && it.body == c.body && dist(it.x, it.y, c.x, c.y) <= 3f })
    c.prey = h
    return f
}

/** Kriegsgesang: Wer einen Sänger neben sich hat, schlägt härter zu (er selbst nicht). */
internal fun Game.chantMight(c: Creature): Float = if (beside(c, Power.KRIEGSGESANG)) 1.12f else 1f

/** Faktor auf den Schaden, den eine Kreatur durch eigene und fremde Kräfte noch nimmt. */
internal fun Game.powerGuard(c: Creature): Float = (if (c.has(Power.STEINHAUT)) 0.8f else 1f) * (if (beside(c, Power.SCHUTZAURA)) 0.88f else 1f)

/** Geht der Angriff durch die Kreatur hindurch? */
internal fun Game.slipsThrough(c: Creature, type: DamageType): Boolean =
    c.has(Power.GESPENST) && (type == DamageType.HIEB || type == DamageType.STICH || type == DamageType.WUCHT) && rng.nextInt(3) == 0

private fun Game.beside(c: Creature, p: Power): Boolean = creatures.any { it !== c && it.fighting && it.has(p) && dist(it.x, it.y, c.x, c.y) <= 3f }

/** Faktor auf den Schlag eines Helden: Flüche und die Furcht vor dem, was neben ihm steht. */
internal fun heroDread(h: Hero, dreadful: List<Creature>, dist: (Float, Float, Float, Float) -> Float): Float =
    (if (h.cursed > 0f) 0.75f else 1f) * (if (dreadful.any { dist(it.x, it.y, h.x, h.y) <= 2.5f }) 0.85f else 1f)

/** Nach einem eigenen Schlag auf [h] mit der Wucht [force]: weitere Ziele und Nachwirkungen. */
internal fun Game.powerStrike(c: Creature, h: Hero, force: Float) {
    val m = powerMask(c)
    if (m == 0L) return
    fun on(p: Power) = m and p.bit != 0L
    val type = c.damageType
    val near = { r: Float -> heroes.filter { it !== h && dist(it.x, it.y, h.x, h.y) <= r }.sortedBy { dist(it.x, it.y, h.x, h.y) } }
    if (on(Power.FLAECHE)) {
        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFFA040.toInt(), 0.35f, 1.2f)
        near(1.2f).forEach { strikeHero(it, force * 0.5f, type, c) }
    }
    if (on(Power.SPALTHIEB)) near(1.5f).firstOrNull()?.let { strikeHero(it, force * 0.5f, type, c) }
    if (on(Power.MEHRFACH)) heroes.filter { it !== h && dist(it.x, it.y, c.x, c.y) <= c.range + 0.6f }.sortedBy { it.hp }.take(2).forEach { strikeHero(it, force * 0.35f, type, c) }
    if (on(Power.KETTENBLITZ)) near(2.2f).take(2).forEach {
        effects += Effect(EffectKind.HIT, h.x, h.y, it.x, it.y, DamageType.BLITZ.color, 0.25f, type = DamageType.BLITZ)
        strikeHero(it, force * 0.35f, DamageType.BLITZ, c)
    }
    if (on(Power.LEBENSRAUB) && c.fighting) c.hp = min(c.maxHp, c.hp + force * 0.25f)
    if (h !in heroes) {
        if (on(Power.SEELENFRESSER) && c.fighting) {
            c.hp = min(c.maxHp, c.hp + c.maxHp * 0.25f); essence += 1f
            effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFB080FF.toInt(), 0.5f, 0.8f)
        }
        if (on(Power.GOLDGIER)) { gold += 4f; effects += Effect(EffectKind.TEXT, c.x, c.y - 1f, 0f, 0f, 0xFFFFD040.toInt(), 1.2f, 0f, tr("+4 Gold", "+4 gold")) }
        return
    }
    if (on(Power.GIFTZAHN)) { h.poison = max(h.poison, 6f); h.venom = max(h.venom, c.attack * 0.3f) }
    if (on(Power.SEUCHE)) h.healBlock = max(h.healBlock, 4f)
    if (on(Power.FLUCH)) h.cursed = 4f
    if (on(Power.VEREISEN)) { h.slow = max(h.slow, 2.5f); h.chill = Reaction.CHILL; if (!h.sturdy() && rng.nextInt(10) == 0) h.stun = max(h.stun, 1f) }
    if (on(Power.BRAND) && rng.nextInt(6) == 0) { h.burn = max(h.burn, 1.5f); h.burnTick = 0f }
    if (h.sturdy()) return
    if (on(Power.BETAEUBEN) && rng.nextInt(6) == 0) h.stun = max(h.stun, 1f)
    if (on(Power.BLENDEN) && rng.nextInt(7) == 0) h.blind = max(h.blind, 1.2f)
    if (on(Power.VERWIRREN) && rng.nextInt(8) == 0) { h.confused = max(h.confused, 2f); h.wanderTarget = -1 }
    if (on(Power.RUECKSTOSS) && h.docked < 0 && rng.nextInt(4) == 0) knockBack(h, c)
}

/** Kräfte, die auch ohne Schlag wirken. */
internal fun Game.passivePowers(dt: Float) {
    if (dt <= 0f) return
    for (c in creatures) {
        if (c.state != CreatureState.AKTIV) continue
        val m = powerMask(c)
        if (m and PASSIVE == 0L) continue
        if (m and Power.REGENERATION.bit != 0L) c.hp = min(c.maxHp, c.hp + c.maxHp * 0.015f * dt)
        if (m and Power.HEILAURA.bit != 0L) warm(c, 3f, 1.5f * dt)
        if (m and Power.LICHTHEILUNG.bit != 0L) warm(c, 3.5f, 9f * dt)
        if (m and Power.WUNSCH.bit != 0L) essence = min(essenceCap, essence + 0.35f * dt)
        if (m and Power.SCHATZSUCHER.bit != 0L) gold = min(storage, gold + 0.04f * dt)
        if (m and Power.FROSTAURA.bit != 0L) for (h in heroes) if (dist(h.x, h.y, c.x, c.y) <= 2.2f) h.slow = max(h.slow, 0.3f)
    }
}

private val PASSIVE = Power.REGENERATION.bit or Power.HEILAURA.bit or Power.LICHTHEILUNG.bit or Power.WUNSCH.bit or Power.SCHATZSUCHER.bit or Power.FROSTAURA.bit

private fun Game.warm(c: Creature, r: Float, amount: Float) {
    for (o in creatures) if (o !== c && o.state == CreatureState.AKTIV && o.hp < o.maxHp && dist(o.x, o.y, c.x, c.y) <= r) o.hp = min(o.maxHp, o.hp + amount)
}

/** Steht die gefallene Kreatur noch einmal auf? */
internal fun Game.returns(c: Creature): Boolean {
    if (c.revived || !c.has(Power.WIEDERKEHR)) return false
    c.revived = true
    c.hp = c.maxHp * 0.4f
    effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFB0C8A0.toInt(), 0.9f, 1.2f)
    effects += Effect(EffectKind.TEXT, c.x, c.y - 1.1f, 0f, 0f, 0xFFD0E0C0.toInt(), 1.6f, 0f, tr("Noch nicht!", "Not yet!"))
    return true
}

/** Der letzte Knall einer gefallenen Kreatur. */
internal fun Game.lastBang(c: Creature) {
    if (!c.has(Power.TODESKNALL)) return
    effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFF8030.toInt(), 0.8f, 1.8f)
    heroes.toList().filter { dist(it.x, it.y, c.x, c.y) <= 1.8f }.forEach { strikeHero(it, c.attack * 2.5f, DamageType.FEUER, null) }
}

/** Nach der Welle sammeln die Wiederkehrer ihre Knochen: nächste Welle, neues Aufstehen. */
internal fun Game.powersRest() {
    for (c in creatures) { if (c.has(Power.WIEDERKEHR)) c.revived = false; c.prey = null }
}
