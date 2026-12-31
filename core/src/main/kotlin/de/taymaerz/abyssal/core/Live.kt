package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/*
 * Die laufende Schlacht. Im eigenen Spielstand steht sie unter „fight“ und geht nach dem Laden genau dort weiter
 * ([fightJson]). Mitwächter im Koop bekommen die schlankere Fassung unter „live“: Der Mitwächter rechnet die Zeit
 * zwischen zwei Ständen selbst weiter, entscheidet aber nichts ([Game.mirror]).
 */

private const val MAX_LIVE = 400

/** Der Spielstand samt laufender Schlacht. */
fun saveLive(g: Game, nowMs: Long): String = SaveGame.save(g, nowMs) { it.remove("fight"); it.put("live", liveJson(g)) }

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
        if (h.burn > 0f) put("burn", r(h.burn)); if (h.poison > 0f) put("poison", r(h.poison)); if (h.chill > 0f) put("chill", r(h.chill)); if (h.wet > 0f) put("wet", r(h.wet))
        h.look?.let { put("look", it.name) }; h.chief?.let { put("chief", it.name) }; h.twist?.let { put("twist", it.name) }; h.grudge?.let { put("grudge", it.first) }
        h.gear?.let { put("gear", it.name); put("style", h.siegeStyle.name) }; h.trinket?.let { put("trinket", it.name) }
        h.mind.say?.takeIf { h.mind.sayLeft >= 0.01f }?.let { put("say", it.take(120)); put("sayLeft", r(h.mind.sayLeft)) }
    } }))
    put("units", JSONObject().apply { for (c in g.creatures) if (!c.allied && c.state == CreatureState.AKTIV && c.hp < c.maxHp - 0.02f) put(c.id.toString(), r(c.hp)) })
    put("allies", JSONArray(g.creatures.filter { it.allied && it.fighting && it.hp > 0f }.take(20).map { JSONObject().put("id", it.id).put("called", it.called).put("b", it.body.name).put("x", r(it.x)).put("y", r(it.y)).put("hp", r(it.hp)).put("xp", r(it.xp)).put("bulwark", r(it.bulwark)) }))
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
        h.burn = e.f("burn"); h.poison = e.f("poison"); h.chill = e.f("chill"); h.wet = e.f("wet")
        h.look = e.pick<Body>("look"); h.chief = e.pick<Chief>("chief"); h.twist = e.pick<WaveTwist>("twist"); h.grudge = g.grudges.firstOrNull { it.first == e.optString("grudge") }
        h.gear = e.pick<SiegeGear>("gear"); h.siegeStyle = e.pick<Faction>("style") ?: Faction.MENSCHEN; h.trinket = e.pick<Trinket>("trinket")
        if (e.has("say")) { h.mind.say = e.optString("say").take(120); h.mind.sayLeft = e.f("sayLeft").coerceIn(0f, 10f) }
        g.heroes += h
    } }
    o.optJSONObject("units")?.let { u -> for (c in g.creatures) if (u.has(c.id.toString())) c.hp = u.f(c.id.toString(), c.hp).coerceIn(0.01f, c.maxHp) }
    o.optJSONArray("allies")?.let { a -> for (i in 0 until minOf(a.length(), 20)) {
        val e = a.optJSONObject(i) ?: continue
        val body = e.pick<Body>("b") ?: continue
        // Dieselbe Kennung wie zuvor, sofern sie frei ist
        val next = g.nextCreatureId; val id = e.optInt("id", -1).takeIf { n -> n in 0 until next && g.creatures.none { it.id == n } }
        val hatched = g.hatchEvents
        if (id != null) g.nextCreatureId = id
        val c = g.spawnCreature(body); c.allied = true; c.called = e.optBoolean("called")
        if (id != null) g.nextCreatureId = next
        g.hatchEvents = hatched
        if (g.inside(e.f("x").toInt(), e.f("y").toInt())) { c.x = e.f("x"); c.y = e.f("y") }; c.xp = e.f("xp").coerceAtLeast(0f); c.bulwark = e.f("bulwark", 1f).coerceIn(1f, 2f); c.hp = e.f("hp", c.maxHp).coerceIn(0.01f, c.maxHp)
    } }
}

/** Steht gerade eine Schlacht auf der Karte, die der Spielstand mitnehmen kann? */
internal fun fighting(g: Game) = !g.mirror && (g.waveActive || g.heroes.isNotEmpty())

/** [liveJson] und dazu alles, was nur braucht, wer selbst weiterspielt. */
internal fun fightJson(g: Game): JSONObject = liveJson(g).apply {
    remove("stairs"); put("steps", JSONArray(g.stairQueue.take(MAX_LIVE).map { (k, t) -> JSONObject().put("k", k).put("t", t.name) }))
    put("siege", JSONArray(g.siegeQueue.map { it.name })); put("next", r(g.spawnTimer.coerceAtLeast(0f))); put("nextStep", r(g.stairTimer.coerceAtLeast(0f)))
    put("more", JSONArray(g.heroes.take(MAX_LIVE).map { h -> JSONObject().apply {
        put("cd", r(h.cooldown)); put("pulse", r(h.pulseTimer)); put("tile", h.lastTile)
        if (h.confused > 0f) put("conf", r(h.confused)); if (h.react > 0f) put("react", r(h.react)); if (h.healBlock > 0f) put("noheal", r(h.healBlock))
        if (h.docked != -1) put("dock", h.docked); if (h.climb > 0f) put("climb", r(h.climb)); h.felled?.let { put("felled", it) }
        if (h.mind.drunk > 0f) put("drunk", r(h.mind.drunk)); if (h.mind.tasted) put("tasted", true); if (h.mind.moved) put("moved", true)
    } }))
    put("gear", JSONArray(g.creatures.filter { !it.allied && it.state == CreatureState.AKTIV && (it.frenzy > 0f || it.ward > 0f || it.spears != Spears.of(it.body)) }
        .map { JSONObject().put("id", it.id).put("frenzy", r(it.frenzy)).put("ward", r(it.ward)).put("spears", it.spears) }))
    put("worn", JSONArray(g.structureHp.indices.filter { g.structureHp[it] > 0f && g.structureHp[it] < g.structureMax(it) - 0.02f }.map { JSONObject().put("i", it).put("hp", r(g.structureHp[it])) }))
    put("show", JSONObject().put("combo", g.waveCombo).put("kinds", JSONArray(g.waveKinds.map { it.name })).put("lost", g.stats.lossEvents - g.waveLosses).put("heart", r(g.waveHeart)).put("slain", g.heroesSlain - g.waveSlain))
    if (g.ladders.isNotEmpty()) put("ladders", JSONArray(g.ladders.map { (i, t) -> JSONObject().put("i", i).put("t", r(t)) }))
    if (g.inAfterlife) g.widerpart?.let { w -> put("beyond", JSONObject().put("heart", w.heart.toDouble()).put("before", w.before.toDouble()).put("pending", w.pending.toDouble()).put("losses", w.losses)
        .put("echoes", JSONArray(g.echoes.map { JSONObject().put("b", it.body.name).put("hp", r(it.hp)).put("atk", r(it.attack)) }))) }
    put("notes", JSONArray(g.lichtwacht.waveNotes().map { a -> JSONArray(a.map { r(it) }) }))
}

/** Stellt die Schlacht aus [fightJson] wieder auf. Karte, Einheiten und Statistik müssen schon stehen. */
internal fun readFight(g: Game, o: JSONObject) {
    fun JSONObject.f(k: String, d: Float = 0f) = optDouble(k, d.toDouble()).toFloat().let { if (it.isFinite()) it else d }
    fun list(k: String, max: Int = MAX_LIVE): List<JSONObject?> = o.optJSONArray(k)?.let { a -> (0 until minOf(a.length(), max)).map { a.optJSONObject(it) } } ?: emptyList()
    val beyond = o.optJSONObject("beyond"); val w = g.widerpart
    if (g.inAfterlife && (beyond == null || w == null)) return
    readLive(g, o)
    if (g.inAfterlife && beyond != null && w != null) {
        w.before = beyond.f("before", 100f).coerceIn(1f, 100f); w.heart = beyond.f("heart", w.before).coerceIn(0.01f, 100f)
        w.pending = beyond.f("pending").coerceIn(0f, Afterlife.MAX_HURT); w.losses = beyond.optInt("losses").coerceIn(0, maxOf(0, w.army.size - 1))
        beyond.optJSONArray("echoes")?.let { a -> for (i in 0 until minOf(a.length(), MAX_LIVE)) { val e = a.optJSONObject(i) ?: continue; g.echoes += Echo(e.pick<Body>("b") ?: continue, e.f("hp", 1f).coerceAtLeast(1f), e.f("atk").coerceAtLeast(0f)) } }
    }
    for (e in list("ladders")) { val i = e?.optInt("i", -1) ?: continue; if (i in g.tiles.indices) g.ladders[i] = e.f("t").coerceIn(0.01f, Walls.LADDER_STAYS) }
    if (g.waveIndex >= g.waveCount) g.waveActive = false
    val known = g.heroes.associateBy { it.uid }
    o.optJSONArray("heroes")?.let { a -> list("more").forEachIndexed { i, e -> val h = known[a.optJSONObject(i)?.optInt("u") ?: 0]
        if (e != null && h != null) {
            h.cooldown = e.f("cd", 0.5f); h.pulseTimer = e.f("pulse", 6f); h.lastTile = e.optInt("tile", -1)
            h.confused = e.f("conf"); h.react = e.f("react"); h.healBlock = e.f("noheal")
            h.docked = e.optInt("dock", -1).takeIf { it in g.tiles.indices } ?: -1; h.climb = e.f("climb"); if (e.has("felled")) h.felled = e.optString("felled").take(60)
            h.mind.drunk = e.f("drunk"); h.mind.tasted = e.optBoolean("tasted"); h.mind.moved = e.optBoolean("moved")
        } } }
    g.nextHeroUid = (g.heroes.maxOfOrNull { it.uid } ?: 0) + 1
    for (e in list("steps")) { val t = e?.pick<HeroType>("t") ?: continue; val k = e.optInt("k", -1); if (k in g.npcs.indices || k - Floors.HOLE in g.holes.indices) g.stairQueue += k to t }
    o.optJSONArray("siege")?.let { a -> for (i in 0 until minOf(a.length(), 40)) SiegeGear.entries.firstOrNull { it.name == a.optString(i) }?.let { g.siegeQueue += it } }
    g.spawnTimer = o.f("next").coerceIn(0f, 5f); g.stairTimer = o.f("nextStep").coerceIn(0f, 5f)
    val units = g.creatures.associateBy { it.id }
    for (e in list("gear")) { val c = units[e?.optInt("id") ?: continue] ?: continue; c.frenzy = e.f("frenzy"); c.ward = e.f("ward"); c.spears = e.optInt("spears").coerceIn(0, Spears.of(c.body)) }
    for (e in list("worn", 5000)) { val i = e?.optInt("i", -1) ?: continue; if (i in g.structureHp.indices && g.structureHp[i] > 0f) g.structureHp[i] = e.f("hp", 1f).coerceIn(0.1f, g.structureHp[i]) }
    // Heere von Mitspielern melden sich weiterhin zurück, wenn sie geschlagen sind
    for (h in g.heroes) if (h.band >= Warfront.INVADER_BAND) g.invadersFrom += h.band - Warfront.INVADER_BAND
    o.optJSONObject("show")?.let { s ->
        g.waveCombo = s.optInt("combo"); g.waveLosses = g.stats.lossEvents - s.optInt("lost"); g.waveHeart = s.f("heart", g.heartHp); g.waveSlain = g.heroesSlain - s.optInt("slain")
        s.optJSONArray("kinds")?.let { a -> for (i in 0 until minOf(a.length(), 40)) DamageType.entries.firstOrNull { it.name == a.optString(i) }?.let { g.waveKinds += it } }
    }
    o.optJSONArray("notes")?.let { a -> g.lichtwacht.readNotes((0 until minOf(a.length(), 3)).map { k -> a.optJSONArray(k)?.let { b -> (0 until b.length()).map { b.optDouble(it, 0.0).toFloat().let { v -> if (v.isFinite()) v else 0f } } } ?: emptyList() }) }
}

/** Der Stand ohne die laufende Schlacht: Notausgang, falls sie das Spiel zum Absturz bringt. Null, wenn keine drinsteht. */
fun withoutFight(json: String): String? = JSONObject(json).let { o -> if (o.remove("fight") == null) null else o.toString() }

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
