package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min

// =====================================================================
// PvP-Abgleich: was Mitspieler voneinander wissen und einander antun
// =====================================================================

/** Was ein Mitspieler über sich veröffentlicht (für Raubzüge, Abwerben, Anzeigen). */
class PeerInfo(
    val seat: Int, val name: String, val left: Boolean,
    val renown: Int, val popularity: Int, val guildTier: Int, val reputation: Int, val heart: Int,
    /** Namen seiner Söldnerhelden (abwerbbar). */
    val mercs: List<String>,
)

/** Eine Tat gegen einen Mitspieler, die er beim nächsten Abgleich erfährt. */
class PvpAct(val id: Int, val to: Int, val kind: String, val name: String = "", val building: Boolean = false, val kills: Int = 0) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("to", to).put("kind", kind).put("name", name).put("building", building).put("kills", kills)

    companion object {
        const val POACH = "poach"
        const val RAID = "raid"
        /** Ein Heer steht vor dem Herzstein: [name] trägt die Kreaturen (Körper:Leben:Wucht;…). */
        const val INVADE = "invade"
        /** Antwort des Verteidigers: [kills] Überlebende des Heers kehren heim. */
        const val INVADE_DONE = "invres"
        /** Tribut: [name] ist die Ware, [kills] die Menge, die ankommt. */
        const val TRIBUTE = "tribute"
        fun read(o: JSONObject) = PvpAct(o.optInt("id"), o.optInt("to", -1), o.optString("kind"), o.optString("name"), o.optBoolean("building"), o.optInt("kills"))
    }
}

object PvpSync {
    /** So viele Taten bleiben im Ausgang, bis sie sicher gelesen sind. */
    const val OUTBOX = 20
}

/** Lebende, menschliche Mitspieler. */
val Game.livePeers: List<PeerInfo> get() = peers.values.filter { !it.left && it.seat != pvp?.seat }

/** Was dieser Spieler beim Abgleich mitschickt. */
fun Game.pvpInfo(): JSONObject = JSONObject().apply {
    put("day", day); put("wave", waveIndex); put("heart", heartHp.toInt()); put("renown", renown); put("over", gameOver || victory)
    put("pop", herald.popularity); put("guild", guild.tier); put("rep", reputation)
    put("mercs", JSONArray(creatures.filter { it.mercName != null }.take(12).map { it.mercName }))
    put("acts", JSONArray(pvpOutbox.takeLast(PvpSync.OUTBOX).map { it.toJson() }))
    put("ally", JSONArray(allySeats.sorted()))
    put("fallenTo", fallenTo); put("conquered", conquered)
    // Der erste Kult steht wie bisher unter „npc“, alle weiteren mit ihrer Nummer unter „npcs“.
    npcShare()?.let { put("npc", it) }
    if (npcs.size > 1) put("npcs", JSONArray(npcs.drop(1).mapNotNull { n -> npcShare(n)?.put("k", n.index) }))
}

/** Ein Mitspieler hat sich gemeldet: merken, was er über sich sagt, und seine Taten gegen uns ausführen. */
fun Game.readPeer(seat: Int, name: String, left: Boolean, info: JSONObject?) {
    val me = pvp?.seat ?: return
    if (seat == me) return
    val mercs = info?.optJSONArray("mercs")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
    peers[seat] = PeerInfo(seat, name, left, info?.optInt("renown") ?: 0, info?.optInt("pop") ?: 0, info?.optInt("guild") ?: 0,
        info?.optInt("rep") ?: 0, info?.optInt("heart") ?: 0, mercs)
    readNpcShare(seat, name, info?.optJSONObject("npc"))
    info?.optJSONArray("npcs")?.let { a ->
        for (k in 0 until min(a.length(), npcs.size)) a.optJSONObject(k)?.let { o -> npcs.getOrNull(o.optInt("k", -1))?.takeIf { it.index > 0 }?.let { readNpcShare(seat, name, o, it) } }
    }
    info?.let { o -> readAllies(seat, name, o.optJSONArray("ally")?.let { a -> (0 until a.length()).any { a.optInt(it, -1) == me } } == true) }
    info?.let { readConquest(seat, name, it.optInt("fallenTo", -1), it.optInt("conquered", -1)) }
    val acts = info?.optJSONArray("acts") ?: return
    for (k in 0 until acts.length()) {
        val act = PvpAct.read(acts.getJSONObject(k))
        if (act.to != me) continue
        if (!pvpSeen.add("$seat:${act.id}")) continue
        applyAct(seat, name, act)
    }
}

/** Eine Tat eines Mitspielers trifft uns. */
private fun Game.applyAct(from: Int, who: String, act: PvpAct) {
    when (act.kind) {
        PvpAct.POACH -> {
            val victim = creatures.firstOrNull { it.mercName == act.name } ?: return
            creatures.remove(victim)
            regroupBattalions()
            cards.addLast(Card(tr("Ein Held läuft über", "A hero defects"),
                tr("${act.name} hat ein besseres Angebot von $who angenommen. $who ist beliebter als ${herald.name}.",
                    "${act.name} accepted a better offer from $who. $who is more popular than ${herald.name}."), CardKind.BAD, "💰"))
        }
        PvpAct.TRIBUTE -> receiveTribute(who, act)
        PvpAct.INVADE -> receiveInvasion(from, who, act)
        PvpAct.INVADE_DONE -> invasionReturned(from, act.kills)
        PvpAct.RAID -> {
            val what = if (act.building) {
                val own = (0 until W * H).filter { building[it] >= 0 && own(it % W, it / W) && BuildingType.entries[building[it]] != BuildingType.SOELDNERGILDE }
                own.randomOrNull(rng)?.let { i ->
                    val b = BuildingType.entries[building[i]]
                    lostBuilding[i] = building[i]; building[i] = -1; structureLost[i] = true; mapVersion++
                    tr("${b.label} niedergebrannt", "burned down your ${b.label}")
                } ?: tr("nichts gefunden, was brennt", "found nothing that burns")
            } else {
                val hit = creatures.filter { it.state == CreatureState.AKTIV && !it.isHerald }.shuffled(rng).take(min(act.kills, 5))
                hit.forEach { c -> c.hp = 0f; c.state = CreatureState.VERWUNDET; c.timer = Balance.WOUNDED_SECONDS; c.path = emptyList() }
                tr("${hit.size} deiner Kreaturen niedergestreckt", "struck down ${hit.size} of your creatures")
            }
            cards.addLast(Card(tr("Raubzug von $who", "Raid from $who"),
                tr("Die Söldner von $who haben $what.", "The mercenaries of $who $what."), CardKind.BAD, "💰"))
        }
    }
}

/** Eine Tat gegen einen Mitspieler ankündigen. */
internal fun Game.sendAct(to: Int, kind: String, name: String = "", building: Boolean = false, kills: Int = 0) {
    pvpOutbox += PvpAct(nextActId++, to, kind, name, building, kills)
    while (pvpOutbox.size > PvpSync.OUTBOX) pvpOutbox.removeAt(0)
}

// ---------- Niemandsland: gemeinsamer Fortschritt ----------

/** Was im Niemandsland gegraben, gelöst oder erschlagen ist: Felder, Fundorte, Bestien (je als x,y). */
fun Game.packNoMansLand(): String {
    val l = pvp ?: return ""
    val dug = (0 until W * H).filter { noMansLand(it) && tiles[it] == Tile.FLOOR && nmlDug[it] }
    val done = sites.filter { it.resolved }.map { it.y * l.size + it.x }
    val slain = beasts.filter { !it.alive }.map { it.y * l.size + it.x }
    return listOf(dug, done, slain).joinToString(";") { list -> list.joinToString(",") { it.toString(36) } }
}

/** Den Fortschritt eines Mitspielers übernehmen: seine Gänge, seine gelösten Fundorte, seine Beute. */
fun Game.unpackNoMansLand(s: String): Boolean {
    val l = pvp ?: return false
    val parts = s.split(';')
    if (parts.size != 3) return false
    fun ids(p: String) = p.split(',').mapNotNull { it.toIntOrNull(36) }.filter { it in 0 until W * H }
    var changed = false
    for (i in ids(parts[0])) if (noMansLand(i) && tiles[i] != Tile.FLOOR && tiles[i] != Tile.BRUECKE) {
        tiles[i] = Tile.FLOOR; digMark[i] = false; changed = true
    }
    val done = ids(parts[1]).toSet()
    sites.filter { !it.resolved && (it.y * l.size + it.x) in done }.forEach { it.resolved = true; it.found = true; changed = true }
    val slain = ids(parts[2]).toSet()
    beasts.filter { it.alive && (it.y * l.size + it.x) in slain }.forEach { it.hp = 0f; changed = true }
    if (changed) mapVersion++
    return true
}

/** Straßen des eigenen Gebiets als 0/1 je Feld (in der Reihenfolge von [PvpLayout.cells]). */
internal fun Game.packRoads(cells: List<Int>): String = buildString(cells.size) { for (i in cells) append(if (road[i]) '1' else '0') }
