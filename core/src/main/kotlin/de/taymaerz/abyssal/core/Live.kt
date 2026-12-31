package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/*
 * Laufende Schlacht für Mitwächter im Koop. Der gewöhnliche Spielstand kennt keine Helden (eine Welle beginnt
 * beim Laden von vorn); hier kommt dazu, was gerade auf der Karte steht. Der Mitwächter rechnet die Zeit
 * zwischen zwei Ständen selbst weiter, entscheidet aber nichts ([Game.mirror]).
 */

private const val MAX_LIVE = 400

/** Der Spielstand samt laufender Schlacht. */
fun saveLive(g: Game, nowMs: Long): String = SaveGame.save(g, nowMs) { it.put("live", liveJson(g)) }

/** Gegenstück zu [saveLive]; das Ergebnis ist ein Abbild. */
fun loadLive(json: String): Game = SaveGame.load(json).first.also { g ->
    g.mirror = true
    JSONObject(json).optJSONObject("live")?.let { readLive(g, it) }
}

private fun r(v: Float) = Math.round(v * 100f) / 100.0

private fun liveJson(g: Game) = JSONObject().apply {
    for (h in g.heroes) if (h.uid == 0) h.uid = g.nextHeroUid++
    put("wave", g.waveActive); put("queue", JSONArray(g.waveQueue.take(MAX_LIVE).map { it.name })); put("stairs", g.stairQueue.size + g.echoes.size)
    put("heroes", JSONArray(g.heroes.take(MAX_LIVE).map { h -> JSONObject().apply {
        put("u", h.uid); put("t", h.type.name); put("x", r(h.x)); put("y", r(h.y)); put("hp", r(h.hp)); put("max", r(h.maxHp))
        if (h.atk != 1f) put("atk", r(h.atk)); if (h.facing < 0f) put("left", true)
        if (h.npc) put("npc", true); if (h.echo) put("echo", true); if (h.enraged) put("mad", true)
        if (h.stair != -1) put("stair", h.stair); if (h.band != -1) put("band", h.band)
        if (h.stun > 0f) put("stun", r(h.stun)); if (h.blind > 0f) put("blind", r(h.blind)); if (h.hexed > 0f) put("hex", r(h.hexed)); if (h.slow > 0f) put("slow", r(h.slow))
        h.look?.let { put("look", it.name) }; h.chief?.let { put("chief", it.name) }; h.twist?.let { put("twist", it.name) }; h.grudge?.let { put("grudge", it.first) }
        h.gear?.let { put("gear", it.name); put("style", h.siegeStyle.name) }; h.trinket?.let { put("trinket", it.name) }
        h.mind.say?.takeIf { h.mind.sayLeft > 0f }?.let { put("say", it.take(120)); put("sayLeft", r(h.mind.sayLeft)) }
    } }))
    put("units", JSONObject().apply { for (c in g.creatures) if (!c.allied && c.state == CreatureState.AKTIV && c.hp < c.maxHp) put(c.id.toString(), r(c.hp)) })
    put("allies", JSONArray(g.creatures.filter { it.allied }.take(20).map { JSONObject().put("b", it.body.name).put("x", r(it.x)).put("y", r(it.y)).put("hp", r(it.hp)) }))
}

private inline fun <reified E : Enum<E>> JSONObject.pick(k: String): E? = optString(k).let { n -> enumValues<E>().firstOrNull { it.name == n } }

private fun readLive(g: Game, o: JSONObject) {
    fun JSONObject.f(k: String, d: Float = 0f) = optDouble(k, d.toDouble()).toFloat().let { if (it.isFinite()) it else d }
    g.waveActive = o.optBoolean("wave")
    o.optJSONArray("queue")?.let { a -> for (i in 0 until minOf(a.length(), MAX_LIVE)) HeroType.entries.firstOrNull { it.name == a.optString(i) }?.let { g.waveQueue += it } }
    repeat(o.optInt("stairs").coerceIn(0, MAX_LIVE)) { g.stairQueue += 0 to HeroType.KNAPPE }
    o.optJSONArray("heroes")?.let { a -> for (i in 0 until minOf(a.length(), MAX_LIVE)) {
        val e = a.optJSONObject(i) ?: continue
        val h = Hero(e.pick<HeroType>("t") ?: continue, e.f("x"), e.f("y"))
        if (!g.inside(h.x.toInt(), h.y.toInt()) || h.x < 0f || h.y < 0f) continue
        h.uid = e.optInt("u"); h.maxHp = e.f("max", h.maxHp).coerceAtLeast(1f); h.hp = e.f("hp", h.maxHp).coerceIn(0.01f, h.maxHp)
        h.atk = e.f("atk", 1f); if (e.optBoolean("left")) h.facing = -1f
        h.npc = e.optBoolean("npc"); h.echo = e.optBoolean("echo"); h.enraged = e.optBoolean("mad")
        h.stair = e.optInt("stair", -1); h.band = e.optInt("band", -1)
        h.stun = e.f("stun"); h.blind = e.f("blind"); h.hexed = e.f("hex"); h.slow = e.f("slow")
        h.look = e.pick<Body>("look"); h.chief = e.pick<Chief>("chief"); h.twist = e.pick<WaveTwist>("twist"); h.grudge = g.grudges.firstOrNull { it.first == e.optString("grudge") }
        h.gear = e.pick<SiegeGear>("gear"); h.siegeStyle = e.pick<Faction>("style") ?: Faction.MENSCHEN; h.trinket = e.pick<Trinket>("trinket")
        if (e.has("say")) { h.mind.say = e.optString("say").take(120); h.mind.sayLeft = e.f("sayLeft").coerceIn(0f, 10f) }
        g.heroes += h
    } }
    o.optJSONObject("units")?.let { u -> for (c in g.creatures) if (u.has(c.id.toString())) c.hp = u.f(c.id.toString(), c.hp).coerceIn(1f, c.maxHp) }
    o.optJSONArray("allies")?.let { a -> for (i in 0 until minOf(a.length(), 20)) {
        val e = a.optJSONObject(i) ?: continue
        val c = g.spawnCreature(e.pick<Body>("b") ?: continue); c.allied = true
        if (g.inside(e.f("x").toInt(), e.f("y").toInt())) { c.x = e.f("x"); c.y = e.f("y") }; c.hp = e.f("hp", c.maxHp).coerceIn(1f, c.maxHp)
    } }
}

/** Wer im neuen Stand wer im alten war, damit das Bild nicht springt. */
class Carried(val heroes: List<Pair<Hero, Hero>>, val creatures: List<Pair<Creature, Creature>>)

/** Übernimmt vom vorigen Abbild, was der Stand nicht mitbringt: Wichtel, Leichen, Effekte und Wege. */
fun Game.carryOver(old: Game): Carried {
    if (old.W != W || old.H != H || old.heartX != heartX || old.heartY != heartY || old.layoutSeed != layoutSeed) return Carried(emptyList(), emptyList())
    // Wer nur ein paar Schritte vorausgelaufen ist, bleibt dort: Zurücksetzen sähe nach Schluckauf aus.
    fun near(ax: Float, ay: Float, bx: Float, by: Float) = abs(ax - bx) < 1.2f && abs(ay - by) < 1.2f
    for (i in 0 until minOf(imps.size, old.imps.size)) imps[i] = old.imps[i]
    val byUid = old.heroes.filter { it.uid > 0 }.associateBy { it.uid }
    val hs = heroes.mapNotNull { n -> byUid[n.uid]?.takeIf { it.type == n.type }?.to(n) }
    for ((o, n) in hs) { if (near(o.x, o.y, n.x, n.y)) { n.x = o.x; n.y = o.y }; n.cooldown = o.cooldown; n.attackAnim = o.attackAnim; n.facing = o.facing; n.lastTile = o.lastTile; n.pulseTimer = o.pulseTimer }
    val byId = old.creatures.filter { !it.allied }.associateBy { it.id }
    val cs = creatures.filter { !it.allied }.mapNotNull { n -> byId[n.id]?.takeIf { it.body == n.body }?.to(n) } +
        old.creatures.filter { it.allied }.zip(creatures.filter { it.allied }).filter { (o, n) -> o.body == n.body }
    for ((o, n) in cs) { if (o.state == n.state && near(o.x, o.y, n.x, n.y)) { n.x = o.x; n.y = o.y }; n.cooldown = o.cooldown; n.facing = o.facing }
    if (corpses.isEmpty()) corpses += old.corpses
    if (stains.isEmpty()) stains += old.stains
    effects += old.effects
    return Carried(hs, cs)
}
