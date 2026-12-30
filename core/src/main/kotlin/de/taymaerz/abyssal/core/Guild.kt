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
 *    kehren dann zurück. [Guild.LOOT_SHARE] des Marktwerts der Beute wird zu Gold (ein Bauwerk zählt mit seinen
 *    Vorräten [Guild.PLUNDER]-fach); davon geht die Hälfte an dich, der Rest in die Gildenkasse.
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
        const val RUNS_TO_GRAND = 5
        const val UPGRADE_GOLD = 1000
        /** Der Tresor der Gilde: so viel mehr Lager je Stufe (sonst wären ihre Preise unerreichbar). */
        const val VAULT_PER_TIER = 1500f
        const val POACH_GOLD = 1500
        const val HERO_GOLD = 3000
        /** Ab diesem Ruf gilt er als hoch (zum Abwerben). */
        const val HIGH_REPUTATION = 50
        const val RAID_SECONDS = 120f
        const val RAID_EVERY_DAYS = 1
        const val HIRE_MULT = 5f
        const val TRAIN_MULT = 10f
        const val LOOT_SHARE = 0.6f
        const val PLAYER_SHARE = 0.5f
        /** Ein niedergebranntes Bauwerk bringt mehr als seinen Bauwert: die Vorräte darin werden mitgeplündert. */
        const val PLUNDER = 4f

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
        raid?.let { put("raid", it.toJson()) }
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
        raid = o.optJSONObject("raid")?.let { runCatching { Raid.read(it) }.getOrNull() }
        heroOffer = o.optJSONObject("hero")?.let { h -> runCatching { HeroOffer(h.getString("name"), Body.valueOf(h.getString("look")), h.getInt("price")) }.getOrNull() }
    }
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
    if (g.tier >= 1 && g.raid == null && day >= g.nextRaidDay) launchRaid()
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
    for (n in npcs) {
        if (!n.yours && n.state != Npc.State.VACANT && n.state != Npc.State.ALLY) {
            val name = n.ruler ?: tr("Kultmeister der ${n.faction.label}", "Cult master of the ${n.faction.label}")
            add(PoachTarget(if (n.index == 0) "npc" else "npc:${n.index}", name, n.name.ifBlank { tr("Kult im Neutrum", "Cult in the Neutrum") }, (n.strength * 12f).toInt() + n.garrison * 3,
                1 + (if (n.strength >= 4f) 1 else 0) + (if (n.strength >= 8f) 1 else 0)))
        }
    }
    if (rival.active) add(PoachTarget("rival", tr("Heerführer von ${rival.name}", "Warlord of ${rival.name}"), rival.name,
        rival.renown * 4 + rival.strength.toInt(), rivalGuildTier))
    // Im PvP: die Söldnerhelden der Mitspieler.
    for (p in livePeers) if (allyShield(p.seat) == null) for (m in p.mercs) add(PoachTarget("seat:${p.seat}:$m", m, p.name, p.popularity, p.guildTier.coerceAtLeast(1)))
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
        "npc", "npc:1", "npc:2", "npc:3", "npc:4", "npc:5" -> npcs.getOrNull(key.substringAfter(':', "0").toInt())?.let { it.strength = max(0f, it.strength - 1f); it.garrison = max(0, it.garrison - 1) }
        "rival" -> { rival.strength *= 0.75f; rival.hostility = min(100f, rival.hostility + 20f) }
        else -> if (key.startsWith("seat:")) key.split(":").getOrNull(1)?.toIntOrNull()?.let { sendAct(it, PvpAct.POACH, t.name) }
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
    val bigCult = npcs.firstOrNull { !it.yours && it.state != Npc.State.PUPPET && it.strength >= 8f && (it.strength * 12f).toInt() > herald.popularity }
    val npcBig = bigCult != null
    if (!rivalBig && !npcBig) return
    val victim = mine[rng.nextInt(mine.size)]
    creatures.remove(victim)
    val who = if (rivalBig) rival.name else bigCult!!.name
    if (rivalBig) rival.strength += 15f else bigCult?.let { it.garrison += 1 }
    cards.addLast(Card(tr("Ein Held läuft über", "A hero defects"),
        tr("${victim.mercName} hat ein besseres Angebot von $who angenommen. Mehr Beliebtheit hätte ihn gehalten.",
            "${victim.mercName} accepted a better offer from $who. More popularity would have kept him."), CardKind.BAD, "💰"))
}
