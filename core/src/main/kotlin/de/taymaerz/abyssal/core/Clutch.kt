package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

/**
 * Was in der Brutkammer liegt, bis daraus eine Kreatur wird. Jedes Volk hat seine eigene Art, Nachwuchs zu bekommen –
 * und jede lässt sich zerstören: Eier zerplatzen, Babys werden zertreten, Gräber eingeebnet.
 */
enum class ClutchKind(private val labelRaw: String, private val bornRaw: String, private val lostRaw: String) {
    EI("Ei|Egg", "schlüpft aus dem Ei|hatches from the egg", "Ein Ei ist zerplatzt|An egg has burst"),
    BABY("Baby|Baby", "ist groß genug zum Kämpfen|is big enough to fight", "Ein Baby ist zerquetscht|A baby has been squashed"),
    GRAB("Frisches Grab|Fresh Grave", "steigt aus dem Grab|climbs out of the grave", "Ein Grab ist eingeebnet|A grave has been levelled"),
    KOKON("Kokon|Cocoon", "bricht aus dem Kokon|breaks out of the cocoon", "Ein Kokon ist aufgeschlitzt|A cocoon has been slit open"),
    LAICH("Laich|Spawn", "schlängelt sich aus dem Laich|wriggles out of the spawn", "Der Laich ist zertreten|The spawn has been trampled"),
    SPROSS("Setzling|Sapling", "löst sich aus dem Setzling|steps out of the sapling", "Ein Setzling ist ausgerissen|A sapling has been uprooted"),
    ROHLING("Rohling|Rough Block", "ist fertig behauen|has been fully carved", "Ein Rohling ist zerschlagen|A rough block has been smashed"),
    BAUPLAN("Halbfertiges Gerät|Half-built Contraption", "läuft vom Werktisch|walks off the workbench", "Ein halbfertiges Gerät ist Schrott|A half-built contraption is scrap"),
    GLUTNEST("Glutnest|Ember Nest", "erhebt sich aus der Glut|rises from the embers", "Ein Glutnest ist ausgetreten|An ember nest has been stamped out"),
    AMPHORE("Urne|Urn", "steigt aus der Urne|rises from the urn", "Eine Urne liegt in Scherben|An urn lies in shards"),
    ZELT("Rekrutenzelt|Recruit Tent", "hat die Ausbildung bestanden|has passed basic training", "Ein Rekrutenzelt ist niedergerissen|A recruit tent has been torn down");

    val label: String get() = bi(labelRaw)
    val born: String get() = bi(bornRaw)
    val lost: String get() = bi(lostRaw)

    companion object {
        fun of(f: Faction): ClutchKind = when (f) {
            Faction.DRACHEN, Faction.HUEHNER, Faction.TAUBEN, Faction.GREMLINS, Faction.VIETNAM -> EI
            Faction.BUND, Faction.ORKS, Faction.TIERMENSCHEN, Faction.PFOTENREICH, Faction.NORDEN, Faction.BAYERN -> BABY
            Faction.UNTOTE, Faction.GRAB -> GRAB
            Faction.LIEBESWESEN, Faction.JAPAN -> KOKON
            Faction.LOVECRAFT, Faction.PFUETZLINGE -> LAICH
            Faction.ELFEN, Faction.IRLAND, Faction.MAERCHEN, Faction.SLAWEN -> SPROSS
            Faction.GOLEMS, Faction.GARGOYLE, Faction.ZWERGE -> ROHLING
            Faction.GNOME -> BAUPLAN
            Faction.ASCHE, Faction.DAEMONEN -> GLUTNEST
            Faction.AEGYPTEN, Faction.INDIEN, Faction.LATEINAMERIKA -> AMPHORE
            Faction.MENSCHEN -> ZELT
        }
    }
}

/** Ein Ei (oder Baby, Grab, Kokon …) auf Feld [tile], aus dem [body] wird. */
class Clutch(val id: Int, val body: Body, val tile: Int, val total: Float) {
    var left = total
    val maxHp: Float = Clutches.HP + Clutches.HP_PER_TIER * body.tier
    var hp = maxHp
    val kind: ClutchKind get() = ClutchKind.of(body.faction)
    /** Wie weit es ist, 0…1. */
    val progress: Float get() = (1f - left / max(1f, total)).coerceIn(0f, 1f)
}

object Clutches {
    const val HP = 24f
    const val HP_PER_TIER = 12f
    /** So viele Ausbildungen lassen sich vormerken. */
    const val QUEUE = 5
    /** Ein Held trampelt nur, was ihm direkt vor die Füße kommt. */
    const val TRAMPLE_RANGE = 1.1f
    const val TRAMPLE_DPS = 9f
}

/** So viele Gelege haben gleichzeitig Platz. */
fun Game.nests(): Int = roomTiles(RoomType.BRUT).let { if (it < MIN_ROOM_TILES) 0 else 1 + (it - MIN_ROOM_TILES) / 9 }

/** So viele Kreaturen ernährt die Brutkammer – Ungeborenes zählt mit. */
fun Game.troopCap(): Int = 2 + roomTiles(RoomType.BRUT) / 3
fun Game.troopCount(): Int = creatures.count { !it.isHerald } + clutches.size

/** Was [b] kostet, als kurzer Text. */
fun trainingCost(b: Body): String {
    val gold = BalancePoints.hatchGold(b).toInt(); val food = BalancePoints.hatchFood(b).toInt()
    return tr("$food Nahrung${if (gold > 0) " · $gold Gold" else ""}", "$food food${if (gold > 0) " · $gold gold" else ""}")
}

/** Bildet [b] aus: sofort, wenn ein Nest frei und alles bezahlbar ist, sonst vorgemerkt. Gibt den Grund zurück, wenn es gar nicht geht. */
fun Game.train(b: Body): String? {
    if (roomTiles(RoomType.BRUT) < MIN_ROOM_TILES) return tr("Dafür brauchst du eine Brutkammer mit $MIN_ROOM_TILES Feldern.", "You need a brood chamber of $MIN_ROOM_TILES tiles.")
    if (!unitUnlocked(b)) return tr("${b.label} ist noch nicht entdeckt.", "${b.label} has not been discovered yet.")
    if (trainQueue.isEmpty() && canLay(b)) { lay(b); return null }
    if (troopCount() + trainQueue.size >= troopCap()) return tr("Kein Platz mehr: Die Brutkammer versorgt höchstens ${troopCap()} Kreaturen. Vergrößere sie.", "No room left: the brood chamber supports at most ${troopCap()} creatures. Enlarge it.")
    if (trainQueue.size >= Clutches.QUEUE) return tr("Es sind schon ${Clutches.QUEUE} Ausbildungen vorgemerkt.", "${Clutches.QUEUE} trainings are already queued.")
    trainQueue.addLast(b)
    return null
}

private fun Game.canLay(b: Body) = clutches.size < nests() && troopCount() < troopCap() &&
    food >= BalancePoints.hatchFood(b) && gold >= BalancePoints.hatchGold(b) && nestTile() >= 0

/** Freies Feld der Brutkammer – möglichst mit Abstand zum nächsten Gelege. */
private fun Game.nestTile(): Int = room.indices.filter { i -> room[i] == RoomType.BRUT.ordinal && walkable(i) && clutches.none { it.tile == i } }
    .maxByOrNull { i -> clutches.minOfOrNull { dist(it.tile % W + 0f, it.tile / W + 0f, i % W + 0f, i / W + 0f) }?.let { min(it, 3f) } ?: 0f } ?: -1

internal fun Game.lay(b: Body): Clutch {
    food -= BalancePoints.hatchFood(b); gold -= BalancePoints.hatchGold(b)
    val k = Clutch(nextClutchId++, b, nestTile(), BalancePoints.hatchSeconds(b))
    clutches += k
    effects += Effect(EffectKind.TEXT, k.tile % W + 0.5f, k.tile / W + 0f, 0f, 0f, 0xFFFFE9A8.toInt(), 1.2f, 0f, "${k.kind.label}!")
    return k
}

/** Jede Spielsekunde: ausbrüten, dann Vorgemerktes und – wenn gewünscht – Nachschub ansetzen. */
internal fun Game.clutchSecond() {
    for (k in clutches.toList()) {
        if (room[k.tile] != RoomType.BRUT.ordinal) { loseClutch(k); continue }
        k.left -= 1f
        if (k.left > 0f) continue
        clutches.remove(k)
        val c = spawnCreature(k.body)
        c.x = k.tile % W + 0.5f; c.y = k.tile / W + 0.5f
        effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFFE9A8.toInt(), 0.6f, 0.9f)
        log(tr("${k.body.label} ${k.kind.born}.", "${k.body.label} ${k.kind.born}."))
    }
    trainQueue.removeAll { !unitUnlocked(it) }
    while (trainQueue.isNotEmpty() && canLay(trainQueue.first())) lay(trainQueue.removeFirst())
    if (trainQueue.isEmpty() && autoTrain && unitUnlocked(broodBody) && canLay(broodBody)) lay(broodBody)
}

/** Helden zertreten, was ihnen vor die Füße kommt. */
internal fun Game.trampleClutches(dt: Float) {
    if (clutches.isEmpty() || heroes.isEmpty()) return
    for (k in clutches.toList()) {
        val x = k.tile % W + 0.5f; val y = k.tile / W + 0.5f
        val feet = heroes.count { it.docked < 0 && it.stun <= 0f && dist(it.x, it.y, x, y) <= Clutches.TRAMPLE_RANGE }
        if (feet > 0) hurtClutch(k, feet * Clutches.TRAMPLE_DPS * dt)
    }
}

internal fun Game.hurtClutch(k: Clutch, amount: Float) {
    k.hp -= amount
    if (k.hp <= 0f) loseClutch(k)
}

private fun Game.loseClutch(k: Clutch) {
    if (!clutches.remove(k)) return
    val x = k.tile % W + 0.5f; val y = k.tile / W + 0.5f
    clutchesLost++
    effects += Effect(EffectKind.DEATH, x, y, 0f, 0f, 0xFFFF8080.toInt(), 0.6f, 0.6f)
    effects += Effect(EffectKind.TEXT, x, y - 0.5f, 0f, 0f, 0xFFFF9090.toInt(), 1.4f, 0f, tr("Platsch!", "Splat!"))
    stains += Stain(x, y, Gore.of(k.body), 2, totalTime, k.id)
    log(tr("${k.kind.lost} (${k.body.label}).", "${k.kind.lost} (${k.body.label})."))
}

internal fun Game.clutchJson(): JSONObject = JSONObject().put("auto", autoTrain).put("lost", clutchesLost)
    .put("queue", JSONArray(trainQueue.map { it.name }))
    .put("list", JSONArray(clutches.map { JSONObject().put("b", it.body.name).put("i", it.tile).put("t", it.total.toDouble()).put("l", it.left.toDouble()).put("hp", it.hp.toDouble()) }))

internal fun Game.readClutches(o: JSONObject?) {
    clutches.clear(); trainQueue.clear(); autoTrain = o?.optBoolean("auto", true) ?: true; clutchesLost = o?.optInt("lost") ?: 0
    if (o == null) return
    fun body(s: String) = Body.entries.firstOrNull { it.name == s && it.roster }
    o.optJSONArray("queue")?.let { a -> for (k in 0 until min(a.length(), Clutches.QUEUE)) body(a.optString(k))?.let { trainQueue.addLast(it) } }
    o.optJSONArray("list")?.let { a -> for (k in 0 until min(a.length(), 40)) {
        val e = a.optJSONObject(k) ?: continue
        val b = body(e.optString("b")) ?: continue; val i = e.optInt("i", -1)
        if (i !in room.indices || room[i] != RoomType.BRUT.ordinal || clutches.any { it.tile == i }) continue
        val total = e.optDouble("t", 10.0).toFloat().coerceIn(1f, 600f)
        clutches += Clutch(nextClutchId++, b, i, total).also { it.left = e.optDouble("l", 1.0).toFloat().coerceIn(0f, total); it.hp = e.optDouble("hp", 1.0).toFloat().coerceIn(1f, it.maxHp) }
    } }
}
