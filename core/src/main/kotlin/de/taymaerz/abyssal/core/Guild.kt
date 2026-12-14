package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Die Söldnergilde in drei Stufen:
 * 1. **Söldnergilde:** drei zufällige Einheiten zum Anheuern, zu obszönen Preisen.
 * 2. **Prunkvolle Söldnergilde** (Ausbau): dreizehn zur Wahl. Dazu schickt die Gilde regelmäßig eigene Truppen
 *    ins Feindesland. Sie kämpfen, bis ein feindliches Bauwerk fällt oder fünf feindliche Einheiten tot sind, und
 *    kehren dann zurück. Ein Viertel des ursprünglichen Werts der Beute wird zu Gold (Marktwert); davon gehen
 *    30 % an dich und 70 % an die Gilde.
 * 3. **Große Söldnergilde** (nach [Guild.RUNS_TO_GRAND] erfolgreichen Raubzügen): doppelt so viele Truppen auf
 *    zufälligen Stufen und mindestens zwei Helden. Dazu: drei Stufe-3-Kreaturen dauerhaft zum Training (Wert × 10),
 *    einmal die Woche ein neuer Held zu absurden Preisen.
 *
 * Mit hohem diplomatischem Ruf und einer Gilde mindestens der gleichen Stufe lassen sich feindliche Helden für
 * [Guild.POACH_GOLD] Gold abwerben – aber nur, wenn die eigene Beliebtheit höher ist als die des Ziels. Feinde mit
 * großer Gilde und hohem Ruf können dasselbe bei dir versuchen. Je höher der Ruf, desto billiger die Söldner.
 */
class Guild {
    companion object {
        const val RUNS_TO_GRAND = 15
        const val UPGRADE_GOLD = 1500
        const val POACH_GOLD = 2000
        const val HERO_GOLD = 4000
        /** Ab diesem Ruf gilt er als hoch (zum Abwerben). */
        const val HIGH_REPUTATION = 50
        const val RAID_SECONDS = 120f
        const val RAID_EVERY_DAYS = 2
        const val HIRE_MULT = 5f
        const val TRAIN_MULT = 10f
        const val LOOT_SHARE = 0.25f
        const val PLAYER_SHARE = 0.30f

        /** Namen für Söldnerhelden. */
        val HERO_NAMES = listOf(
            "Ardo Schwarzhand|Ardo Blackhand", "Selka die Graue|Selka the Grey", "Morn Dreifinger|Morn Threefinger",
            "Isbe Hohlauge|Isbe Hollow-eye", "Garrow Kettenbrecher|Garrow Chainbreaker", "Tilde Rostzahn|Tilde Rustfang",
            "Vurk der Lange|Vurk the Tall", "Henne Silberspeer|Henne Silverspear", "Oswin Blutpfand|Oswin Bloodpledge",
            "Raska Nachtfell|Raska Nightpelt", "Bero Eisenbart|Bero Ironbeard", "Lyss Funkenhand|Lyss Sparkhand",
        )
    }

    /** 0 = keine Gilde, 1 = Söldnergilde, 2 = prunkvoll, 3 = groß. */
    var tier = 0
    val offers = mutableListOf<Body>()
    var offerDay = -1
    val elite = mutableListOf<Body>()
    var runs = 0
    var treasury = 0f
    var raid: Raid? = null
    var nextRaidDay = 0
    var heroOffer: HeroOffer? = null
    var heroOfferDay = -100
    val poached = mutableSetOf<String>()

    val label: String
        get() = when (tier) {
            3 -> tr("Große Söldnergilde", "Grand Mercenary Guild")
            2 -> tr("Prunkvolle Söldnergilde", "Splendid Mercenary Guild")
            else -> tr("Söldnergilde", "Mercenary Guild")
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("tier", tier); put("offers", JSONArray(offers.map { it.name })); put("offerDay", offerDay)
        put("elite", JSONArray(elite.map { it.name })); put("runs", runs); put("treasury", treasury.toDouble())
        put("nextRaid", nextRaidDay); put("heroDay", heroOfferDay); put("poached", JSONArray(poached.toList()))
        raid?.let { r -> put("raid", JSONObject().apply { put("troops", JSONArray(r.troops.map { it.name })); put("levels", JSONArray(r.levels)); put("heroes", r.heroes); put("left", r.left.toDouble()); put("target", r.target) }) }
        heroOffer?.let { h -> put("hero", JSONObject().apply { put("name", h.name); put("look", h.look.name); put("price", h.price) }) }
    }

    fun read(o: JSONObject) {
        tier = o.optInt("tier", 0)
        offers.clear(); o.optJSONArray("offers")?.let { a -> for (i in 0 until a.length()) runCatching { offers += Body.valueOf(a.getString(i)) } }
        offerDay = o.optInt("offerDay", -1)
        elite.clear(); o.optJSONArray("elite")?.let { a -> for (i in 0 until a.length()) runCatching { elite += Body.valueOf(a.getString(i)) } }
        runs = o.optInt("runs"); treasury = o.optDouble("treasury", 0.0).toFloat()
        nextRaidDay = o.optInt("nextRaid"); heroOfferDay = o.optInt("heroDay", -100)
        poached.clear(); o.optJSONArray("poached")?.let { a -> for (i in 0 until a.length()) poached += a.getString(i) }
        raid = o.optJSONObject("raid")?.let { r ->
            val t = r.getJSONArray("troops"); val l = r.getJSONArray("levels")
            Raid((0 until t.length()).mapNotNull { runCatching { Body.valueOf(t.getString(it)) }.getOrNull() }, (0 until l.length()).map { l.getInt(it) },
                r.optInt("heroes"), r.optString("target", "")).also { it.left = r.optDouble("left", 0.0).toFloat() }
        }
        heroOffer = o.optJSONObject("hero")?.let { h -> runCatching { HeroOffer(h.getString("name"), Body.valueOf(h.getString("look")), h.getInt("price")) }.getOrNull() }
    }
}

/** Ein laufender Raubzug der Gilde. */
class Raid(val troops: List<Body>, val levels: List<Int>, val heroes: Int, val target: String) {
    var left = Guild.RAID_SECONDS
    val power: Float
        get() = troops.indices.sumOf { (troops[it].goldValue / 20f * (1f + levels[it] * 0.2f)).toDouble() }.toFloat() + heroes * 15f
}

class HeroOffer(val name: String, val look: Body, val price: Int)

/** Ein feindlicher Held, den man abwerben könnte. */
class PoachTarget(val key: String, val name: String, val owner: String, val popularity: Int, val guildTier: Int)

// =====================================================================
// Ruf und Preise
// =====================================================================

/** Diplomatischer Ruf, 0…100: Ansehen, Pakte und die Beliebtheit des Helden. */
val Game.reputation: Int get() = (renown * 3 + pacts.size * 8 + herald.popularity / 3).coerceIn(0, 100)

/** Je höher der Ruf, desto billiger die Söldner (bis −40 %). Feilschen hilft auch. */
val Game.guildPriceFactor: Float get() = (1f - reputation / 250f) * (1f - herald.haggle / 2f)

fun Game.hirePrice(b: Body): Int = (b.goldValue * Guild.HIRE_MULT * guildPriceFactor).toInt()
fun Game.trainPrice(b: Body): Int = (b.goldValue * Guild.TRAIN_MULT * guildPriceFactor).toInt()
val Game.upgradePrice: Int get() = (Guild.UPGRADE_GOLD * guildPriceFactor).toInt()
val Game.poachPrice: Int get() = Guild.POACH_GOLD

private fun Game.randomUnit(tiers: IntRange): Body {
    val pool = Body.entries.filter { it.tier in tiers && it != Body.VORBOTE && it != Body.UEBERLAEUFER && !it.name.startsWith("LEG_") }
    return pool[rng.nextInt(pool.size)]
}

// =====================================================================
// Die Gilde im Spiel
// =====================================================================

/** Morgens: Angebote, Raubzüge, Wochenheld, feindliches Abwerben. */
internal fun Game.guildNewDay() {
    val g = guild
    if (buildingCount(BuildingType.SOELDNERGILDE) == 0) { if (g.tier > 0) g.tier = 0; return }
    if (g.tier == 0) g.tier = 1
    refreshOffers()
    if (g.tier >= 2 && g.raid == null && day >= g.nextRaidDay) launchRaid()
    if (g.tier >= 3) {
        while (g.elite.size < 3) g.elite += randomUnit(3..3)
        if (day - g.heroOfferDay >= 7) {
            g.heroOfferDay = day
            val name = bi(Guild.HERO_NAMES[rng.nextInt(Guild.HERO_NAMES.size)])
            val look = HeroDesign.LOOKS[rng.nextInt(HeroDesign.LOOKS.size)]
            g.heroOffer = HeroOffer(name, look, (Guild.HERO_GOLD * guildPriceFactor).toInt())
            cards.addLast(Card(tr("Ein Held bietet seine Dienste an", "A hero offers his services"),
                tr("$name wartet in der ${g.label}. Er bleibt eine Woche.", "$name waits in the ${g.label}. He stays for a week."), CardKind.INFO, "💰"))
        }
    }
    if (day % 7 == 0) enemyPoach()
}

private fun Game.refreshOffers() {
    val g = guild
    if (g.offerDay == day && g.offers.isNotEmpty()) return
    g.offerDay = day
    g.offers.clear()
    repeat(if (g.tier >= 2) 13 else 3) { g.offers += randomUnit(1..3) }
}

/** Gildenkarte für das Menü: sicherstellen, dass Angebote da sind. */
fun Game.guildOffers(): List<Body> {
    if (guild.tier > 0 && guild.offers.isEmpty()) refreshOffers()
    return guild.offers
}

fun Game.hireMercenary(b: Body): String? {
    val g = guild
    if (g.tier == 0) return tr("Dafür brauchst du eine Söldnergilde.", "You need a mercenary guild.")
    if (b !in g.offers) return tr("Dieser Söldner ist schon weg.", "This mercenary is already gone.")
    val p = hirePrice(b)
    if (gold < p) return tr("Söldner sind teuer: $p Gold.", "Mercenaries are expensive: $p gold.")
    gold -= p
    g.offers.remove(b)
    val c = spawnCreature(b)
    c.hp = c.maxHp
    log(tr("${b.label} angeheuert für $p Gold.", "${b.label} hired for $p gold."))
    return null
}

fun Game.upgradeGuild(): String? {
    val g = guild
    if (g.tier != 1) return tr("Nur die einfache Söldnergilde lässt sich so ausbauen.", "Only the plain mercenary guild can be expanded this way.")
    val p = upgradePrice
    val fromTreasury = min(g.treasury, p.toFloat())
    if (gold + fromTreasury < p) return tr("Der Ausbau kostet $p Gold (die Gildenkasse zahlt mit).", "The expansion costs $p gold (the guild chest chips in).")
    g.treasury -= fromTreasury
    gold -= p - fromTreasury
    g.tier = 2
    g.offerDay = -1; refreshOffers()
    g.nextRaidDay = day
    cards.addLast(Card(tr("Prunkvolle Söldnergilde", "Splendid Mercenary Guild"),
        tr("Marmor, Gold und dreizehn Söldner zur Wahl. Ab jetzt zieht die Gilde regelmäßig auf Raubzug ins Feindesland. Nach ${Guild.RUNS_TO_GRAND} erfolgreichen Raubzügen wird sie zur Großen Söldnergilde.",
            "Marble, gold and thirteen mercenaries to choose from. From now on the guild regularly raids enemy land. After ${Guild.RUNS_TO_GRAND} successful raids it becomes the Grand Mercenary Guild."), CardKind.GOOD, "💰"))
    return null
}

/** Wohin der Raubzug geht und wie stark das Ziel ist. */
private fun Game.raidTarget(): Pair<String, Float> {
    npc?.takeIf { !it.yours && it.state != Npc.State.VACANT }?.let { return it.name.ifBlank { tr("der Kult im Neutrum", "the cult in the Neutrum") } to (it.strength * 8f + it.garrison * 5f) }
    if (rival.active) return rival.name to rival.strength
    return tr("ein Vorposten der Lichtwacht", "an outpost of the Lightwatch") to (20f + waveIndex * 6f)
}

private fun Game.launchRaid() {
    val g = guild
    val grand = g.tier >= 3
    val n = (4 + rng.nextInt(3)) * (if (grand) 2 else 1)
    val troops = List(n) { randomUnit(1..3) }
    val levels = List(n) { if (grand) rng.nextInt(4) else 0 }
    val heroes = if (grand) 2 + rng.nextInt(2) else 0
    val (target, _) = raidTarget()
    g.raid = Raid(troops, levels, heroes, target)
    g.nextRaidDay = day + Guild.RAID_EVERY_DAYS
    log(tr("Die Gilde zieht auf Raubzug: $n Söldner" + (if (heroes > 0) " und $heroes Helden" else "") + " gegen $target.",
        "The guild sets out on a raid: $n mercenaries" + (if (heroes > 0) " and $heroes heroes" else "") + " against $target."))
}

/** Jede Sekunde: der Raubzug läuft. */
internal fun Game.updateGuild(dt: Float) {
    val r = guild.raid ?: return
    r.left -= dt
    if (r.left > 0f) return
    guild.raid = null
    resolveRaid(r)
}

private fun Game.resolveRaid(r: Raid) {
    val g = guild
    val (_, strength) = raidTarget()
    val chance = (r.power / (r.power + strength)).coerceIn(0.2f, 0.9f)
    if (rng.nextFloat() >= chance) {
        cards.addLast(Card(tr("Raubzug gescheitert", "Raid failed"),
            tr("Die Söldner kehren nicht zurück. ${r.target} war zu stark.", "The mercenaries do not return. ${r.target} was too strong."), CardKind.BAD, "💰"))
        return
    }
    // Sie kämpfen, bis ein Bauwerk fällt oder fünf feindliche Einheiten tot sind.
    val building = rng.nextFloat() < 0.5f
    val kills = if (building) 0 else min(5, max(1, ceil(r.power / 12f).toInt()))
    val value = if (building) 150f else kills * 70f
    val pool = value * Guild.LOOT_SHARE
    val mine = pool * Guild.PLAYER_SHARE
    gold += mine
    g.treasury += pool - mine
    g.runs++
    when {
        npc?.let { !it.yours } == true -> npc!!.let { n -> if (building) n.strength = max(0f, n.strength - 0.3f) else n.garrison = max(0, n.garrison - 1) }
        rival.active -> rival.strength = max(Rival.CRUSHED_AT - 1f, rival.strength - (if (building) 3f else kills * 0.8f))
    }
    val what = if (building) tr("ein feindliches Bauwerk niedergebrannt", "burned down an enemy building") else tr("$kills feindliche Einheiten erschlagen", "slain $kills enemy units")
    cards.addLast(Card(tr("Raubzug zurück", "Raid returns"),
        tr("Die Söldner haben bei ${r.target} $what. Beute ${pool.toInt()} Gold: ${mine.toInt()} für dich, ${(pool - mine).toInt()} für die Gilde. Erfolgreiche Raubzüge: ${g.runs}.",
            "The mercenaries $what at ${r.target}. Spoils ${pool.toInt()} gold: ${mine.toInt()} for you, ${(pool - mine).toInt()} for the guild. Successful raids: ${g.runs}."), CardKind.GOOD, "💰"))
    if (g.tier == 2 && g.runs >= Guild.RUNS_TO_GRAND) {
        g.tier = 3
        g.offerDay = -1
        cards.addLast(Card(tr("Große Söldnergilde", "Grand Mercenary Guild"),
            tr("Nach ${Guild.RUNS_TO_GRAND} erfolgreichen Raubzügen ist deine Gilde die größte im Berg: doppelte Truppen auf zufälligen Stufen, mindestens zwei Helden je Raubzug, Elitetraining und jede Woche ein neuer Held.",
                "After ${Guild.RUNS_TO_GRAND} successful raids your guild is the greatest in the mountain: twice the troops on random levels, at least two heroes per raid, elite training and a new hero every week."), CardKind.MAJOR, "💰"))
        guildNewDay()
    }
}

/** Große Gilde: eine Stufe-3-Kreatur für ihren Wert × 10 trainieren. */
fun Game.trainElite(b: Body): String? {
    val g = guild
    if (g.tier < 3) return tr("Nur die Große Söldnergilde trainiert Elitekreaturen.", "Only the Grand Mercenary Guild trains elite creatures.")
    if (b !in g.elite) return tr("Dieses Training gibt es nicht mehr.", "That training is no longer offered.")
    val p = trainPrice(b)
    if (gold < p) return tr("Elitetraining kostet $p Gold.", "Elite training costs $p gold.")
    gold -= p
    g.elite.remove(b)
    g.elite += randomUnit(3..3)
    val c = spawnCreature(b)
    c.xp = 200f; c.hp = c.maxHp
    log(tr("Die Gilde hat einen ${b.label} ausgebildet.", "The guild has trained a ${b.label}."))
    return null
}

/** Ein Söldnerheld: eine starke Kreatur mit eigenem Namen. */
private fun Game.spawnMercHero(name: String, look: Body): Creature {
    val c = spawnCreature(look)
    c.mercName = name
    c.hybridHp = 3.5f; c.hybridDamage = 2.8f
    c.hp = c.maxHp
    return c
}

fun Game.hireHero(): String? {
    val g = guild
    val h = g.heroOffer ?: return tr("Gerade bietet kein Held seine Dienste an.", "No hero is offering his services right now.")
    if (g.tier < 3) return tr("Helden kommen nur in die Große Söldnergilde.", "Heroes only come to the Grand Mercenary Guild.")
    if (gold < h.price) return tr("${h.name} verlangt ${h.price} Gold.", "${h.name} demands ${h.price} gold.")
    gold -= h.price
    g.heroOffer = null
    spawnMercHero(h.name, h.look)
    cards.addLast(Card(tr("${h.name} schließt sich an", "${h.name} joins"), tr("Ein Söldnerheld kämpft jetzt für dich.", "A mercenary hero now fights for you."), CardKind.GOOD, "💰"))
    return null
}

/** Feindliche Helden, die man abwerben könnte. */
fun Game.poachTargets(): List<PoachTarget> = buildList {
    npc?.let { n ->
        if (!n.yours && n.state != Npc.State.VACANT) {
            val name = n.ruler ?: tr("Kultmeister der ${n.faction.label}", "Cult master of the ${n.faction.label}")
            add(PoachTarget("npc", name, n.name.ifBlank { tr("Kult im Neutrum", "Cult in the Neutrum") }, (n.strength * 12f).toInt() + n.garrison * 3,
                1 + (if (n.strength >= 4f) 1 else 0) + (if (n.strength >= 8f) 1 else 0)))
        }
    }
    if (rival.active) add(PoachTarget("rival", tr("Heerführer von ${rival.name}", "Warlord of ${rival.name}"), rival.name,
        rival.renown * 4 + rival.strength.toInt(), rivalGuildTier))
}.filter { it.key !in guild.poached }

private val Game.rivalGuildTier: Int get() = 1 + (if (rival.strength >= 40f) 1 else 0) + (if (rival.strength >= 80f) 1 else 0)

/** Warum (noch) nicht abgeworben werden kann, oder null. */
fun Game.poachProblem(t: PoachTarget): String? = when {
    guild.tier == 0 -> tr("Dafür brauchst du eine Söldnergilde.", "You need a mercenary guild.")
    reputation < Guild.HIGH_REPUTATION -> tr("Dein diplomatischer Ruf ist zu niedrig ($reputation von ${Guild.HIGH_REPUTATION}).", "Your diplomatic reputation is too low ($reputation of ${Guild.HIGH_REPUTATION}).")
    guild.tier < t.guildTier -> tr("Deine Gilde muss mindestens so groß sein wie die des Feindes (Stufe ${t.guildTier}).", "Your guild must be at least as large as the enemy's (tier ${t.guildTier}).")
    herald.popularity <= t.popularity -> tr("${t.name} ist beliebter als ${herald.name} (${t.popularity} gegen ${herald.popularity}).", "${t.name} is more popular than ${herald.name} (${t.popularity} against ${herald.popularity}).")
    gold < poachPrice -> tr("Abwerben kostet $poachPrice Gold.", "Poaching costs $poachPrice gold.")
    else -> null
}

fun Game.poach(key: String): String? {
    val t = poachTargets().firstOrNull { it.key == key } ?: return tr("Diesen Helden gibt es nicht mehr.", "That hero is gone.")
    poachProblem(t)?.let { return it }
    gold -= poachPrice
    guild.poached += key
    spawnMercHero(t.name, HeroDesign.LOOKS[rng.nextInt(HeroDesign.LOOKS.size)])
    when (key) {
        "npc" -> npc?.let { it.strength = max(0f, it.strength - 1f); it.garrison = max(0, it.garrison - 1) }
        "rival" -> { rival.strength *= 0.75f; rival.hostility = min(100f, rival.hostility + 20f) }
    }
    cards.addLast(Card(tr("Abgeworben!", "Poached!"),
        tr("${t.name} läuft von ${t.owner} zu dir über. ${t.owner} ist geschwächt – und wütend.", "${t.name} defects from ${t.owner} to you. ${t.owner} is weakened – and furious."), CardKind.MAJOR, "💰"))
    return null
}

/** Feinde mit großer Gilde und hohem Ruf werben deine Söldnerhelden ab, wenn sie beliebter sind. */
private fun Game.enemyPoach() {
    val mine = creatures.filter { it.mercName != null }
    if (mine.isEmpty()) return
    val rivalBig = rival.active && rivalGuildTier >= 3 && rival.renown >= 10 && rival.renown * 4 + rival.strength.toInt() > herald.popularity
    val npcBig = npc?.let { !it.yours && it.strength >= 8f && (it.strength * 12f).toInt() > herald.popularity } == true
    if (!rivalBig && !npcBig) return
    val victim = mine[rng.nextInt(mine.size)]
    creatures.remove(victim)
    val who = if (rivalBig) rival.name else npc!!.name
    if (rivalBig) rival.strength += 15f else npc?.let { it.garrison += 1 }
    cards.addLast(Card(tr("Ein Held läuft über", "A hero defects"),
        tr("${victim.mercName} hat ein besseres Angebot von $who angenommen. Mehr Beliebtheit hätte ihn gehalten.",
            "${victim.mercName} accepted a better offer from $who. More popularity would have kept him."), CardKind.BAD, "💰"))
}
