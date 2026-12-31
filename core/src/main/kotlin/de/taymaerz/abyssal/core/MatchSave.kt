package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject

/*
 * Was ein PvP-Spiel über den gewöhnlichen Spielstand hinaus braucht, damit man nach einem Neustart der App
 * wieder einsteigen kann: Kulte, KI-Dörfer, Gebiete der anderen, Niemandsland und der Austausch von Taten.
 */

/** Nach dem Wiedereinstieg springen die Nummern eigener Taten vor: Was nach dem letzten Sichern noch hinausging, behält seine. */
private const val ACT_JUMP = 1000

private fun bits(b: BooleanArray) = String(CharArray(b.size) { if (b[it]) '1' else '0' })
private fun readBits(s: String, into: BooleanArray) { if (s.length == into.size) for (i in s.indices) into[i] = s[i] == '1' }

internal fun matchJson(g: Game) = JSONObject().apply {
    put("ai", g.villages.size); put("cults", JSONArray(g.npcs.map { it.toJson() })); put("villages", JSONArray(g.villages.map { it.toJson() }))
    put("npcDug", bits(g.npcDug)); put("nmlDug", bits(g.nmlDug))
    put("rooms", JSONArray(g.rivalRoom.toList())); put("buildings", JSONArray(g.rivalBuilding.toList()))
    put("seen", JSONArray(g.pvpSeen.toList())); put("out", JSONArray(g.pvpOutbox.map { it.toJson() })); put("act", g.nextActId)
    put("winner", g.matchWinner); put("conquered", g.conquered); put("fallenTo", g.fallenTo)
    put("beasts", JSONArray(g.beasts.map { JSONObject().put("k", it.kind.name).put("x", it.x).put("y", it.y).put("hp", it.hp.toDouble()).put("d", it.assaultDay) }))
    put("sites", JSONArray(g.sites.map { JSONObject().put("f", it.found).put("r", it.resolved).put("t", it.timer.toDouble()).put("m", JSONArray(it.team)) }))
    val n = g.noMans
    put("noMans", JSONObject().put("portal", n.portalOpen).put("days", n.portalDays).put("giants", n.giantPact).put("mid", n.midrealm).put("plague", n.plague).put("poison", n.poisonWaves).put("wave", n.lastWave))
}

/** Liest [matchJson]; Karte und Startwert müssen schon stehen. */
internal fun readMatch(g: Game, o: JSONObject) {
    fun list(k: String): List<JSONObject> = o.optJSONArray(k)?.let { a -> (0 until minOf(a.length(), 500)).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
    readBits(o.optString("npcDug"), g.npcDug); readBits(o.optString("nmlDug"), g.nmlDug)
    fun kinds(k: String, into: IntArray, n: Int) { o.optJSONArray(k)?.let { a -> if (a.length() == into.size) for (i in into.indices) into[i] = a.optInt(i, -1).coerceIn(-1, n - 1) } }
    kinds("rooms", g.rivalRoom, RoomType.entries.size); kinds("buildings", g.rivalBuilding, BuildingType.entries.size)
    list("cults").zip(g.npcs).forEach { (j, n) -> n.readJson(g, j) }
    list("villages").zip(g.villages).forEach { (j, n) -> n.readJson(g, j) }
    g.pvpSeen.clear(); o.optJSONArray("seen")?.let { a -> for (i in 0 until a.length()) g.pvpSeen += a.optString(i) }
    g.pvpOutbox.clear(); g.pvpOutbox += list("out").map { PvpAct.read(it) }.takeLast(PvpSync.OUTBOX)
    g.nextActId = o.optInt("act", 1).coerceIn(1, 900_000) + ACT_JUMP
    val seats = -1 until (g.pvp?.players ?: 0)
    fun seat(k: String) = o.optInt(k, -1).takeIf { it in seats } ?: -1
    g.matchWinner = seat("winner"); g.conquered = seat("conquered"); g.fallenTo = seat("fallenTo")
    val beasts = list("beasts").mapNotNull { j -> Mythic.entries.firstOrNull { it.name == j.optString("k") }?.takeIf { g.inside(j.optInt("x", -1), j.optInt("y", -1)) }
        ?.let { k -> Beast(k, j.optInt("x"), j.optInt("y")).also { it.hp = j.optDouble("hp", 0.0).toFloat().coerceIn(0f, k.hp); it.assaultDay = j.optInt("d", -1) } } }
    if (o.has("beasts")) { g.beasts.clear(); g.beasts += beasts }
    list("sites").zip(g.sites).forEach { (j, s) ->
        s.found = j.optBoolean("f"); s.resolved = j.optBoolean("r"); s.timer = j.optDouble("t", 0.0).toFloat()
        s.team = j.optJSONArray("m")?.let { a -> (0 until minOf(a.length(), 20)).map { a.optInt(it) } } ?: emptyList()
    }
    o.optJSONObject("noMans")?.let { j -> val n = g.noMans
        n.portalOpen = j.optBoolean("portal"); n.portalDays = j.optInt("days"); n.giantPact = j.optBoolean("giants"); n.midrealm = j.optBoolean("mid")
        n.plague = j.optInt("plague"); n.poisonWaves = j.optInt("poison"); n.lastWave = j.optInt("wave") }
}
