package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** Wer ein Artefakt tragen kann: eigene Kreaturen ebenso wie ihre Gegner. */
interface Bearer {
    var x: Float
    var y: Float
    var hp: Float
    var trinket: Trinket?
    /** Zeit bis zur nächsten Wirkung und Zähler der Schläge. */
    var trinketTimer: Float
    var trinketHits: Int
}

/**
 * Artefakte: getragene Einzelstücke mit absurder Wirkung. Keine Relikte (die weiht man) und keine Kleinode der
 * Markthalle (die liegen im Berg und wirken still). Stirbt der Träger, fällt das Artefakt zu Boden, und die nächste
 * Einheit hebt es auf – auch eine feindliche.
 */
enum class Trinket(private val labelRaw: String, val price: Int, val color: Int, private val infoRaw: String) {
    GUMMIHUHN("Gummihuhn der Verdammnis|Rubber Chicken of Doom", 140, 0xFFFFE060.toInt(),
        "Jeder dritte Schlag quietscht so laut, dass der Getroffene vergisst, wo er ist.|Every third blow squeaks so loudly that the target forgets where they are."),
    SCHNAPSFASS("Bodenloses Whiskyfass|Bottomless Whisky Barrel", 150, 0xFFC08040.toInt(),
        "+40 % Schaden, aber jeder sechste Schlag geht am Gegner vorbei. Der Träger sieht zwei davon.|+40 % damage, but every sixth blow misses. The bearer sees two of them."),
    TASCHENVULKAN("Taschenvulkan|Pocket Volcano", 170, 0xFFFF6020.toInt(),
        "Fällt der Träger, bricht der Vulkan aus: 45 Feuerschaden für alle Gegner ringsum. Hosentasche inklusive.|When the bearer falls the volcano erupts: 45 fire damage to all foes around. Trousers included."),
    SEKUNDENKLEBER("Harnisch aus Sekundenkleber|Superglue Harness", 160, 0xFFE8F0F8.toInt(),
        "Wer den Träger im Nahkampf schlägt, klebt kurz an ihm fest.|Whoever strikes the bearer in melee sticks to them for a moment."),
    EINHORNPUPS("Eingemachter Einhornpups|Bottled Unicorn Fart", 180, 0xFFFF90E0.toInt(),
        "Zieht eine Regenbogenwolke hinter sich her, die Verbündete heilt. Fragen verboten.|Trails a rainbow cloud that heals allies. No questions allowed."),
    TASCHENLOCH("Loch zum Mitnehmen|Portable Hole", 190, 0xFF303048.toInt(),
        "Jeder vierte Treffer fällt einfach durch das Loch im Bauch.|Every fourth hit simply falls through the hole in the belly."),
    HASENHERZ("Angsthasenpfote|Scaredy-Rabbit's Foot", 110, 0xFFF0E8E0.toInt(),
        "Unter halbem Leben rennt der Träger doppelt so schnell und schlägt dabei wild um sich (+25 %).|Below half health the bearer runs twice as fast, flailing wildly (+25 %)."),
    WECKER("Wecker des Schläfers|The Sleeper's Alarm Clock", 200, 0xFFFFD040.toInt(),
        "Klingelt alle acht Sekunden: Alle Gegner in der Nähe erschrecken und erstarren.|Rings every eight seconds: all foes nearby startle and freeze."),
    GOLDESEL("Goldesel im Rucksack|Gold Donkey in a Backpack", 180, 0xFFFFC020.toInt(),
        "Jeder vierte Schlag kitzelt den Esel: +3 Gold. Tragen ihn Gegner, stiehlt er es dir.|Every fourth blow tickles the donkey: +3 gold. Carried by foes, it steals from you."),
    ZEITKEKS("Keks von gestern|Yesterday's Cookie", 220, 0xFFD0A060.toInt(),
        "Rettet einmal vor dem Tod: Der Träger beißt ab und ist wieder der von gestern (halbes Leben). Dann ist er aufgegessen.|Saves from death once: the bearer takes a bite and is yesterday's self again (half health). Then it is eaten."),
    FERNFAUST("Faust an der Feder|Fist on a Spring", 170, 0xFFE04040.toInt(),
        "Alle fünf Sekunden schlägt sie irgendwen auf der ganzen Karte. Niemand weiß, wen.|Every five seconds it punches someone, anywhere on the map. Nobody knows whom."),
    SCHWIEGERMUTTER("Schwiegermutter im Glas|Mother-in-Law in a Jar", 190, 0xFFB090D0.toInt(),
        "Hat zu allem eine Meinung: 3 Schallschaden je Sekunde an allen Gegnern in Hörweite.|Has an opinion on everything: 3 sonic damage per second to all foes within earshot."),
    WAHNWUERFEL("Würfel des Wahnsinns|Dice of Madness", 130, 0xFFFFFFFF.toInt(),
        "Jeder Schlag wird ausgewürfelt: null- bis dreifacher Schaden.|Every blow is rolled: zero to triple damage."),
    RIESENSOCKE("Getragene Riesensocke|Worn Giant's Sock", 120, 0xFF90B060.toInt(),
        "Gegner in der Nähe laufen nur noch halb so schnell. Sie wollen eigentlich weg.|Foes nearby move at half speed. They would actually like to leave."),
    QUIETSCHEENTE("Quietscheente des Blutbads|Bloodbath Rubber Duck", 160, 0xFFFFE020.toInt(),
        "Nach jedem Sieg nimmt der Träger ein Bad und heilt sich um 30 %.|After every kill the bearer takes a bath and heals 30 %."),
    KNALLFROSCH("Kette Knallfrösche|String of Firecrackers", 170, 0xFFE05080.toInt(),
        "Wer durch den Träger fällt, platzt: 18 Feuerschaden an allen, die danebenstehen.|Whoever falls to the bearer pops: 18 fire damage to everyone standing next to them."),
    TARNKAPPE("Deckel der Peinlichkeit|Lid of Embarrassment", 150, 0xFFA0C0D0.toInt(),
        "Ein Topf auf dem Kopf. Alle schauen betreten weg: 30 % weniger Schaden.|A pot on the head. Everyone looks away awkwardly: 30 % less damage taken."),
    KAUGUMMI("Gekauter Kaugummi der Ewigkeit|Pre-chewed Gum of Eternity", 130, 0xFFFF80B0.toInt(),
        "Getroffene ziehen Fäden: Sie werden langsamer und lassen sich nicht heilen.|Those hit trail strings: they slow down and cannot be healed.");

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    companion object { fun byName(n: String): Trinket? = entries.firstOrNull { it.name == n } }
}

/** Ein Artefakt am Boden. */
class TrinketDrop(val trinket: Trinket, val x: Float, val y: Float) { var age = 0f }

/** Der fahrende Artefaktehändler: kommt jeden dritten Tag, bleibt einen Tag und nimmt auch Gebrauchtes. */
object TrinketTrader {
    const val EVERY = 3
    const val OFFERS = 4
    const val SELL = 0.5f
    fun visits(day: Int): Boolean = day % EVERY == 2
}

private fun Game.foesOf(b: Bearer): List<Bearer> = if (b is Hero) creatures.filter { it.fighting } else heroes.toList()
private fun Game.friendsOf(b: Bearer): List<Bearer> = if (b is Hero) heroes.toList() else creatures.filter { it.fighting }

private fun topOf(b: Bearer): Float = if (b is Hero) b.maxHp else (b as Creature).maxHp

private fun Game.burnFoe(b: Bearer, amount: Float, type: DamageType) {
    if (b is Hero) { if (b in heroes) hurtHero(b, amount, type) } else if ((b as Creature).fighting) damageCreature(b, amount, type, null)
}

/** Kurz außer Gefecht: Anführer stecken das meiste weg. */
private fun daze(b: Bearer, s: Float) {
    if (b is Hero) b.stun = max(b.stun, if (b.boss) s * 0.3f else s) else (b as Creature).cooldown = max(b.cooldown, s + 0.3f)
}

private fun slow(b: Bearer, s: Float) { if (b is Hero) b.slow = max(b.slow, s) else (b as Creature).gummed = max(b.gummed, s) }

private fun Game.shout(b: Bearer, t: Trinket, de: String, en: String) {
    effects += Effect(EffectKind.TEXT, b.x, b.y - 1f, 0f, 0f, t.color, 1.1f, 0f, tr(de, en))
}

/** Faktor des Schlags von [a] auf [v]; 0 = daneben. */
internal fun Game.trinketStrike(a: Bearer?, v: Bearer): Float {
    if (a?.trinket == null && v.trinket == null) return 1f
    var f = 1f
    when (a?.trinket) {
        Trinket.SCHNAPSFASS -> if (looseRng.nextInt(6) == 0) { shout(a, Trinket.SCHNAPSFASS, "Hicks!", "Hic!"); return 0f } else f *= 1.4f
        Trinket.WAHNWUERFEL -> f *= looseRng.nextInt(7) * 0.5f
        Trinket.HASENHERZ -> if (a.hp < topOf(a) * 0.5f) f *= 1.25f
        else -> {}
    }
    when (v.trinket) {
        Trinket.TASCHENLOCH -> if (looseRng.nextInt(4) == 0) { shout(v, Trinket.TASCHENLOCH, "Durchgefallen", "Fell through"); return 0f }
        Trinket.TARNKAPPE -> f *= 0.7f
        else -> {}
    }
    return f
}

/** Nach einem Treffer von [a] auf [v]. */
internal fun Game.trinketHit(a: Bearer, v: Bearer) {
    if (a.trinket == null && v.trinket == null) return
    a.trinketHits++
    when (val t = a.trinket) {
        Trinket.GUMMIHUHN -> if (a.trinketHits % 3 == 0) {
            shout(a, t, "Quiiietsch!", "Squeeeak!")
            if (v is Hero && !v.boss) v.confused = max(v.confused, 1.5f) else daze(v, 0.8f)
        }
        Trinket.GOLDESEL -> if (a.trinketHits % 4 == 0) {
            gold = max(0f, gold + if (a is Hero) -3f else 3f)
            shout(a, t, if (a is Hero) "I-ah! −3 Gold" else "I-ah! +3 Gold", if (a is Hero) "Hee-haw! −3 gold" else "Hee-haw! +3 gold")
        }
        Trinket.KAUGUMMI -> { slow(v, 2f); if (v is Hero) v.healBlock = max(v.healBlock, 3f) }
        else -> {}
    }
    if (v.trinket == Trinket.SEKUNDENKLEBER && dist(a.x, a.y, v.x, v.y) < 1.7f && looseRng.nextInt(3) == 0) { shout(v, Trinket.SEKUNDENKLEBER, "Klebt!", "Stuck!"); daze(a, 1f) }
}

/** Letzte Rettung vor dem Tod: der Keks. true = überlebt. */
internal fun Game.trinketSaves(b: Bearer): Boolean {
    if (b.trinket != Trinket.ZEITKEKS) return false
    b.trinket = null
    b.hp = topOf(b) * 0.5f
    effects += Effect(EffectKind.SPELL, b.x, b.y, 0f, 0f, Trinket.ZEITKEKS.color, 0.8f, 1.4f)
    shout(b, Trinket.ZEITKEKS, "Mampf! Wie gestern.", "Munch! Like yesterday.")
    return true
}

/** [b] ist gefallen, [killer] hat es getan (falls jemand). */
internal fun Game.trinketFall(b: Bearer, killer: Bearer?) {
    val t = b.trinket
    if (t != null) {
        b.trinket = null
        drops += TrinketDrop(t, b.x, b.y)
        shout(b, t, "${t.label} fällt zu Boden", "${t.label} drops")
        if (t == Trinket.TASCHENVULKAN) {
            effects += Effect(EffectKind.SPELL, b.x, b.y, 0f, 0f, t.color, 1f, 2.2f)
            for (f in foesOf(b)) if (dist(f.x, f.y, b.x, b.y) <= 2.2f) burnFoe(f, 45f, DamageType.FEUER)
        }
    }
    when (killer?.trinket) {
        Trinket.QUIETSCHEENTE -> { killer.hp = min(topOf(killer), killer.hp + topOf(killer) * 0.3f); shout(killer, Trinket.QUIETSCHEENTE, "Quietsch! +30 %", "Squeak! +30 %") }
        Trinket.KNALLFROSCH -> {
            effects += Effect(EffectKind.SPELL, b.x, b.y, 0f, 0f, Trinket.KNALLFROSCH.color, 0.6f, 1.6f)
            for (f in foesOf(killer)) if (f !== b && dist(f.x, f.y, b.x, b.y) <= 1.6f) burnFoe(f, 18f, DamageType.FEUER)
        }
        else -> {}
    }
}

/** Faktor auf das Lauftempo. */
internal fun trinketPace(b: Bearer): Float = if (b.trinket == Trinket.HASENHERZ && b.hp < topOf(b) * 0.5f) 2f else 1f

private fun Game.trinketTick(b: Bearer, dt: Float) {
    val t = b.trinket ?: return
    b.trinketTimer -= dt
    if (b.trinketTimer > 0f) return
    val foes = foesOf(b)
    fun near(r: Float) = foes.filter { dist(it.x, it.y, b.x, b.y) <= r }
    when (t) {
        Trinket.EINHORNPUPS -> {
            b.trinketTimer = 1f
            val hurt = friendsOf(b).filter { dist(it.x, it.y, b.x, b.y) <= 2f && it.hp < topOf(it) }
            hurt.forEach { it.hp = min(topOf(it), it.hp + 2.5f) }
            if (hurt.isNotEmpty() && looseRng.nextInt(4) == 0) effects += Effect(EffectKind.SPELL, b.x, b.y, 0f, 0f, t.color, 0.6f, 1.2f)
        }
        Trinket.WECKER -> near(2.6f).takeIf { it.isNotEmpty() }?.let { n ->
            b.trinketTimer = 8f
            shout(b, t, "RRRRING!", "RRRRING!")
            effects += Effect(EffectKind.SPELL, b.x, b.y, 0f, 0f, t.color, 0.5f, 2.6f)
            n.forEach { daze(it, 1f) }
        }
        Trinket.FERNFAUST -> foes.randomOrNull(looseRng)?.let { f ->
            b.trinketTimer = 5f
            effects += Effect(EffectKind.HIT, b.x, b.y, f.x, f.y, t.color, 0.4f)
            burnFoe(f, 14f, DamageType.WUCHT)
        }
        Trinket.SCHWIEGERMUTTER -> { b.trinketTimer = 1f; near(2.5f).forEach { burnFoe(it, 3f, DamageType.SCHALL) } }
        Trinket.RIESENSOCKE -> { b.trinketTimer = 0.5f; near(2.4f).forEach { slow(it, 0.8f) } }
        else -> b.trinketTimer = 1f
    }
}

internal fun Game.updateTrinkets(dt: Float) {
    for (c in creatures.toList()) { if (c.gummed > 0f) c.gummed -= dt; if (c.fighting) trinketTick(c, dt) }
    for (h in heroes.toList()) if (h in heroes) trinketTick(h, dt)
    if (drops.isEmpty()) return
    for (d in drops.toList()) {
        d.age += dt
        if (d.age < 0.8f) continue
        val finder: Bearer = (creatures.filter { it.fighting && it.trinket == null } + heroes.filter { it.trinket == null && it.gear == null })
            .filter { dist(it.x, it.y, d.x, d.y) < 0.75f }.minByOrNull { dist(it.x, it.y, d.x, d.y) } ?: continue
        drops -= d
        finder.trinket = d.trinket; finder.trinketTimer = 1f; finder.trinketHits = 0
        shout(finder, d.trinket, "${d.trinket.label}!", "${d.trinket.label}!")
        if (finder is Creature) rejoice(finder)
        val who = if (finder is Hero) finder.look?.label ?: finder.type.label else if ((finder as Creature).isHerald) herald.name else finder.name
        log(if (finder is Hero) tr("$who (Gegner) hebt auf: ${d.trinket.label}", "$who (foe) picks up: ${d.trinket.label}") else tr("$who hebt auf: ${d.trinket.label}", "$who picks up: ${d.trinket.label}"))
    }
}

/** In ruhigen Zeiten holt die nächste freie Kreatur ein liegengebliebenes Artefakt: Zielfeld oder -1. */
internal fun Game.dropTarget(c: Creature): Int {
    if (drops.isEmpty() || c.trinket != null) return -1
    val d = drops.filter { it.age > 2f }.minByOrNull { dist(it.x, it.y, c.x, c.y) } ?: return -1
    val first = creatures.filter { it.available && it.trinket == null && it.post < 0 }.minByOrNull { dist(it.x, it.y, d.x, d.y) }
    return if (first === c) idx(d.x.toInt(), d.y.toInt()) else -1
}

/** Ein Teil der Angreifer bringt selbst ein Artefakt mit: Anführer immer, Paladine oft, andere selten. */
internal fun Game.maybeCarry(h: Hero) {
    if (waveIndex < 1) return
    val chance = when { h.boss -> 1f; h.type == HeroType.PALADIN -> 0.3f; else -> 0.05f }
    if (looseRng.nextFloat() < chance) h.trinket = Trinket.entries.random(looseRng)
}

internal fun Game.trinketNewDay() {
    trinketOffers.clear()
    if (!TrinketTrader.visits(day)) return
    val taken = creatures.mapNotNull { it.trinket } + drops.map { it.trinket }
    trinketOffers += Trinket.entries.filter { it !in taken }.shuffled(looseRng).take(TrinketTrader.OFFERS)
    if (trinketOffers.isNotEmpty()) cards.addLast(Card(tr("Der Artefaktehändler ist da", "The Artefact Trader Is Here"),
        tr("Er bleibt bis morgen, steht neben dem Herzstein und schwört, dass nichts davon verflucht ist. Tippe ihn an.",
            "He stays until tomorrow, stands beside the Heartstone and swears none of it is cursed. Tap him."), CardKind.INFO, "🎩"))
}

val Game.trinketTraderHere: Boolean get() = trinketOffers.isNotEmpty()

/** Wo der Händler steht: ein begehbares Feld neben dem Herzstein. */
fun Game.trinketTraderSpot(): Pair<Float, Float> {
    for ((dx, dy) in listOf(-2 to 0, 2 to 0, -2 to -1, 2 to -1, -2 to 1, 2 to 1, 0 to 2, 0 to -2)) {
        val x = heartX + dx; val y = heartY + dy
        if (inside(x, y) && walkable(x, y) && building[idx(x, y)] < 0) return x + 0.5f to y + 0.5f
    }
    return heartX - 0.9f to heartY + 0.5f
}

/** Kauft Angebot [t] für Kreatur [c]. */
fun Game.buyTrinket(t: Trinket, c: Creature): String? {
    if (t !in trinketOffers) return tr("Schon verkauft.", "Already sold.")
    if (c.trinket != null) return tr("${c.displayLabel} trägt schon ein Artefakt.", "${c.displayLabel} already carries an artefact.")
    if (gold < t.price) return tr("Zu wenig Gold.", "Not enough gold.")
    gold -= t.price
    trinketOffers -= t
    c.trinket = t; c.trinketTimer = 1f; c.trinketHits = 0
    log(tr("Gekauft: ${t.label}", "Bought: ${t.label}"))
    return null
}

fun Game.sellTrinket(c: Creature): String? {
    val t = c.trinket ?: return tr("Kein Artefakt.", "No artefact.")
    if (!trinketTraderHere) return tr("Der Händler ist nicht da.", "The trader is not here.")
    c.trinket = null
    gold += t.price * TrinketTrader.SELL
    return null
}

/** [c] gibt sein Artefakt an [to]; trägt der schon eines, tauschen sie. */
fun Game.passTrinket(c: Creature, to: Creature): String? {
    if (c === to || c.trinket == null) return tr("Kein Artefakt.", "No artefact.")
    if (waveActive) return tr("Nicht mitten im Kampf.", "Not in the middle of a fight.")
    val t = c.trinket; c.trinket = to.trinket; to.trinket = t
    return null
}

internal fun Game.trinketsJson(): JSONObject = JSONObject().apply {
    put("drops", JSONArray(drops.map { JSONObject().put("t", it.trinket.name).put("x", it.x.toDouble()).put("y", it.y.toDouble()) }))
    put("offers", JSONArray(trinketOffers.map { it.name }))
}

internal fun Game.readTrinkets(o: JSONObject?, dx: Int, dy: Int) {
    drops.clear(); trinketOffers.clear()
    if (o == null) return
    o.optJSONArray("drops")?.let { a ->
        for (i in 0 until min(a.length(), 100)) a.optJSONObject(i)?.let { d ->
            val x = d.optDouble("x", -1.0).toFloat() + dx; val y = d.optDouble("y", -1.0).toFloat() + dy
            val t = Trinket.byName(d.optString("t"))
            if (t != null && x >= 0f && y >= 0f && inside(x.toInt(), y.toInt())) drops += TrinketDrop(t, x, y)
        }
    }
    o.optJSONArray("offers")?.let { a -> for (i in 0 until min(a.length(), TrinketTrader.OFFERS)) Trinket.byName(a.optString(i))?.let { trinketOffers += it } }
}
