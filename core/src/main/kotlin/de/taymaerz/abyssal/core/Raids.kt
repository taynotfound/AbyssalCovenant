package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// Raubzüge der Söldnergilde: echte Truppen auf der Karte
// =====================================================================

/**
 * Der Raubzug läuft in vier Abschnitten:
 * - [OUT]: Die Söldner ziehen von der Gilde zum Tor und bekämpfen unterwegs jeden Helden in der Nähe.
 * - [AWAY]: Jenseits des Tors kämpfen sie im Feindesland.
 * - [HOME]: Sie rennen zurück zur Gilde.
 * - Zurück in der Gilde wird die Beute verteilt.
 *
 * Sie kämpfen, bis ein feindliches Bauwerk fällt oder fünf feindliche Einheiten tot sind; dann kehren sie um.
 */
enum class RaidPhase { OUT, AWAY, HOME }

class Raid(val target: String) {
    var phase = RaidPhase.OUT
    val members = mutableListOf<Creature>()
    var kills = 0
    var buildings = 0
    /** Marktwert in Gold von allem, was sie erschlagen oder zerstört haben. */
    var value = 0f
    var awayLeft = 0f
    /** Sicherung gegen festgefahrene Trupps. */
    var stuck = 0f
    var heroes: Int = 0
    /** Ziel im PvP: Sitz des Mitspielers, sonst -1. */
    var seat = -1

    val alive: List<Creature> get() = members.filter { it.hp > 0f }
    val done: Boolean get() = kills >= Raids.KILLS || buildings >= 1
    val power: Float get() = alive.sumOf { (it.body.goldValue / 20f * (1f + it.level * 0.2f) * (if (it.mercName != null) 4f else 1f)).toDouble() }.toFloat()

    fun toJson(): JSONObject = JSONObject().apply {
        put("target", target); put("phase", phase.name); put("kills", kills); put("buildings", buildings)
        put("value", value.toDouble()); put("away", awayLeft.toDouble()); put("heroes", heroes); put("seat", seat)
        put("members", JSONArray(members.filter { it.hp > 0f }.map { c ->
            JSONObject().apply {
                put("body", c.body.name); put("x", c.x.toDouble()); put("y", c.y.toDouble()); put("hp", c.hp.toDouble()); put("xp", c.xp.toDouble())
                c.mercName?.let { put("merc", it) }
            }
        }))
    }

    companion object {
        fun read(o: JSONObject): Raid {
            val r = Raid(o.optString("target", ""))
            r.phase = runCatching { RaidPhase.valueOf(o.getString("phase")) }.getOrDefault(RaidPhase.OUT)
            r.kills = o.optInt("kills"); r.buildings = o.optInt("buildings"); r.heroes = o.optInt("heroes"); r.seat = o.optInt("seat", -1)
            r.value = o.optDouble("value", 0.0).toFloat(); r.awayLeft = o.optDouble("away", 0.0).toFloat()
            val a = o.optJSONArray("members") ?: JSONArray()
            for (i in 0 until a.length()) {
                val m = a.getJSONObject(i)
                val body = runCatching { Body.valueOf(m.getString("body")) }.getOrNull() ?: continue
                val c = Creature(-1 - i, body)
                c.xp = m.optDouble("xp", 0.0).toFloat()
                if (m.has("merc")) { c.mercName = m.getString("merc"); c.hybridHp = 3.5f; c.hybridDamage = 2.8f }
                c.x = m.optDouble("x", 0.0).toFloat(); c.y = m.optDouble("y", 0.0).toFloat()
                c.hp = m.optDouble("hp", c.maxHp.toDouble()).toFloat()
                r.members += c
            }
            return r
        }
    }
}

object Raids {
    const val KILLS = 5
    const val AWAY_SECONDS = 25f
    /** So nah müssen Helden sein, damit die Söldner sich ihnen zuwenden. */
    const val ENGAGE = 4f
    const val STUCK_SECONDS = 60f
}

/** Wohin der Raubzug geht und wie stark das Ziel ist; im PvP bevorzugt ein menschlicher Mitspieler (Sitz, sonst -1). */
internal fun Game.raidTarget(seat: Int = -2): Triple<String, Float, Int> {
    val peer = if (seat >= 0) peers[seat] else if (seat == -2) livePeers.randomOrNull(rng) else null
    if (peer != null && !peer.left) return Triple(peer.name, 20f + peer.renown * 4f + peer.guildTier * 10f, peer.seat)
    npc?.takeIf { !it.yours && it.state != Npc.State.VACANT }?.let { return Triple(it.name.ifBlank { tr("der Kult im Neutrum", "the cult in the Neutrum") }, it.strength * 8f + it.garrison * 5f, -1) }
    if (rival.active) return Triple(rival.name, rival.strength, -1)
    return Triple(tr("ein Vorposten der Lichtwacht", "an outpost of the Lightwatch"), 20f + waveIndex * 6f, -1)
}

/** Marktwert einer Einheit in Gold. */
fun marketValue(b: Body): Float = b.goldValue.toFloat()

/** Marktwert eines Bauwerks in Gold: Gold plus Basalt zum Marktpreis. */
fun marketValue(b: BuildingType): Float = b.gold + b.basalt * Ware.BASALT.value

/** Marktwert eines Helden der Lichtwacht: nach Leben und Wucht. */
fun marketValue(h: HeroType): Float = if (h == HeroType.ALDRIC) 600f else h.stats.hp * 0.5f + h.stats.attack * 4f

private val Game.guildTile: Int get() = (0 until W * H).firstOrNull { building[it] == BuildingType.SOELDNERGILDE.ordinal } ?: idx(heartX, heartY - 1)
private val Game.gateTile: Int get() = idx(gateX, gateY)

internal fun Game.launchRaid() {
    val g = guild
    val grand = g.tier >= 3
    val n = (4 + rng.nextInt(3)) * (if (grand) 2 else 1)
    val (target, _, seat) = raidTarget()
    val r = Raid(target)
    r.seat = seat
    val home = guildTile
    fun place(c: Creature) {
        c.x = home % W + 0.2f + rng.nextFloat() * 0.6f; c.y = home / W + 0.2f + rng.nextFloat() * 0.6f
        c.hp = c.maxHp
        r.members += c
    }
    repeat(n) { i ->
        val pool = Body.entries.filter { it.tier in 1..3 && it != Body.VORBOTE && it != Body.UEBERLAEUFER && !it.name.startsWith("LEG_") }
        val c = Creature(-1 - i, pool[rng.nextInt(pool.size)])
        if (grand) c.xp = Veterancy.thresholds[rng.nextInt(4)].toFloat()
        place(c)
    }
    if (grand) {
        r.heroes = 2 + rng.nextInt(2)
        repeat(r.heroes) { i ->
            val c = Creature(-100 - i, HeroDesign.LOOKS[rng.nextInt(HeroDesign.LOOKS.size)])
            c.mercName = bi(Guild.HERO_NAMES[rng.nextInt(Guild.HERO_NAMES.size)])
            c.hybridHp = 3.5f; c.hybridDamage = 2.8f
            place(c)
        }
    }
    g.raid = r
    g.nextRaidDay = day + Guild.RAID_EVERY_DAYS
    log(tr("Die Gilde zieht auf Raubzug: ${r.members.size - r.heroes} Söldner" + (if (r.heroes > 0) " und ${r.heroes} Helden" else "") + " gegen $target.",
        "The guild sets out on a raid: ${r.members.size - r.heroes} mercenaries" + (if (r.heroes > 0) " and ${r.heroes} heroes" else "") + " against $target."))
}

/** Jedes Bild: die Söldner marschieren, kämpfen und kehren heim. */
internal fun Game.updateGuild(dt: Float) {
    val r = guild.raid ?: return
    r.members.removeAll { it.hp <= 0f }
    if (r.members.isEmpty()) {
        guild.raid = null
        cards.addLast(Card(tr("Raubzug gescheitert", "Raid failed"),
            tr("Keiner der Söldner kehrt zurück. ${r.target} war zu stark.", "None of the mercenaries return. ${r.target} was too strong."), CardKind.BAD, "💰"))
        return
    }
    when (r.phase) {
        RaidPhase.AWAY -> {
            r.awayLeft -= dt
            if (r.awayLeft <= 0f) fightAbroad(r)
        }
        RaidPhase.OUT, RaidPhase.HOME -> {
            val goal = if (r.phase == RaidPhase.OUT) gateTile else guildTile
            var arrived = 0
            for (c in r.members) {
                c.cooldown -= dt
                if (c.attackAnim > 0f) c.attackAnim -= dt
                sufferHeroes(c, dt)
                if (c.hp <= 0f) continue
                // Unterwegs: Helden in der Nähe werden bekämpft (auf dem Heimweg nur, wenn sie im Weg stehen).
                val reach = if (r.phase == RaidPhase.OUT) Raids.ENGAGE else c.range + 0.5f
                val foe = heroes.filter { dist(it.x, it.y, c.x, c.y) <= reach }.minByOrNull { dist(it.x, it.y, c.x, c.y) }
                if (foe != null) {
                    val d = dist(foe.x, foe.y, c.x, c.y)
                    if (d <= c.range + 0.2f) {
                        if (c.cooldown <= 0f) {
                            c.cooldown = c.stats.cooldown
                            c.attackAnim = 0.25f
                            c.facing = if (foe.x > c.x) 1f else -1f
                            strikeHero(foe, c.attack, c.damageType, c)
                            if (foe.hp <= 0f) { r.kills++; r.value += marketValue(foe.type) }
                        }
                    } else {
                        if (c.path.isEmpty() || c.repath <= 0f) { c.path = bfsPath(tileOf(c.x, c.y), tileOf(foe.x, foe.y)).take(6); c.repath = 1f }
                        c.repath -= dt
                        step(c, dt)
                    }
                    continue
                }
                if (tileOf(c.x, c.y) == goal) { arrived++; continue }
                if (c.path.isEmpty() || c.path.last() != goal) c.path = bfsPath(tileOf(c.x, c.y), goal)
                if (c.path.isEmpty()) { arrived++; continue } // kein Weg: gilt als angekommen
                step(c, dt)
            }
            r.stuck += dt
            val all = r.members.count { it.hp > 0f }
            if (r.phase == RaidPhase.OUT && r.done) {
                // Schon unterwegs genug erschlagen: umkehren.
                r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
            } else if (arrived >= all || r.stuck >= Raids.STUCK_SECONDS) {
                r.stuck = 0f
                r.members.forEach { it.path = emptyList() }
                if (r.phase == RaidPhase.OUT) {
                    r.phase = RaidPhase.AWAY
                    r.awayLeft = Raids.AWAY_SECONDS
                } else returnHome(r)
            }
        }
    }
}

/** Ein Schritt den Pfad entlang, mit dem Straßenbonus. */
private fun Game.step(c: Creature, dt: Float) {
    val next = c.path.firstOrNull() ?: return
    val speed = c.speed * (if (onRoad(c.x, c.y)) 1.2f else 1f)
    if (moveAlong(next, speed, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) c.path = c.path.drop(1)
}

/** Helden in Reichweite schlagen zurück. */
private fun Game.sufferHeroes(c: Creature, dt: Float) {
    for (h in heroes) {
        if (dist(h.x, h.y, c.x, c.y) > h.type.stats.range + 0.3f) continue
        val dps = h.type.stats.attack / h.type.stats.cooldown
        c.hp -= dps * dt * DamageTable.factor(h.type.stats.damageType, c.armor) * (if (onRoad(c.x, c.y)) 0.95f else 1f)
    }
}

/** Jenseits des Tors: der Kampf im Feindesland. */
private fun Game.fightAbroad(r: Raid) {
    val (_, strength) = raidTarget(r.seat)
    val chance = (r.power / (r.power + strength)).coerceIn(0.2f, 0.92f)
    // Verluste: je schwächer der Trupp, desto mehr fallen.
    val losses = ((1f - chance) * r.members.size * 0.6f).toInt()
    repeat(losses) { r.members.filter { it.hp > 0f }.randomOrNull(rng)?.hp = 0f }
    if (rng.nextFloat() < chance && r.members.any { it.hp > 0f }) {
        if (rng.nextFloat() < 0.5f) {
            r.buildings++
            val b = BuildingType.entries.filter { it.faction == null && !it.overlay }.let { it[rng.nextInt(it.size)] }
            r.value += marketValue(b) * Guild.PLUNDER
        } else {
            val need = Raids.KILLS - r.kills
            val pool = Body.entries.filter { it.tier in 1..2 && it != Body.VORBOTE }
            repeat(need) { r.value += marketValue(pool[rng.nextInt(pool.size)]); r.kills++ }
        }
        when {
            r.seat >= 0 -> sendAct(r.seat, PvpAct.RAID, building = r.buildings > 0, kills = r.kills)
            npc?.let { !it.yours } == true -> npc!!.let { n -> if (r.buildings > 0) n.strength = max(0f, n.strength - 0.3f) else n.garrison = max(0, n.garrison - 1) }
            rival.active -> rival.strength = max(Rival.CRUSHED_AT - 1f, rival.strength - (if (r.buildings > 0) 3f else r.kills * 0.8f))
        }
    } else {
        // Zurückgeschlagen: wer noch lebt, rennt heim – mit dem, was sie bis dahin hatten.
        r.members.forEach { it.hp = min(it.hp, it.maxHp * 0.3f) }
    }
    val gate = gateTile
    r.members.forEach { it.x = gate % W + 0.2f + rng.nextFloat() * 0.6f; it.y = gate / W + 0.5f; it.path = emptyList() }
    r.phase = RaidPhase.HOME
}

/** Zurück in der Gilde: Beute verteilen, Söldner gehen zurück in die Gilde. */
private fun Game.returnHome(r: Raid) {
    val g = guild
    g.raid = null
    val success = r.done
    val pool = r.value * Guild.LOOT_SHARE
    val mine = pool * Guild.PLAYER_SHARE
    gold += mine
    g.treasury += pool - mine
    if (!success) {
        cards.addLast(Card(tr("Raubzug zurückgeschlagen", "Raid repelled"),
            tr("Die Söldner kommen geschlagen heim (${r.kills} erschlagen). Beute ${pool.toInt()} Gold: ${mine.toInt()} für dich.",
                "The mercenaries come home beaten (${r.kills} slain). Spoils ${pool.toInt()} gold: ${mine.toInt()} for you."), CardKind.INFO, "💰"))
        return
    }
    g.runs++
    val what = if (r.buildings > 0) tr("ein feindliches Bauwerk niedergebrannt", "burned down an enemy building") else tr("${r.kills} feindliche Einheiten erschlagen", "slain ${r.kills} enemy units")
    cards.addLast(Card(tr("Raubzug zurück", "Raid returns"),
        tr("Die Söldner haben gegen ${r.target} $what. Marktwert ${r.value.toInt()} Gold, Beute ${(Guild.LOOT_SHARE * 100).toInt()} % = ${pool.toInt()}: ${mine.toInt()} für dich, ${(pool - mine).toInt()} für die Gilde. Erfolgreiche Raubzüge: ${g.runs}.",
            "The mercenaries $what against ${r.target}. Market value ${r.value.toInt()} gold, spoils ${(Guild.LOOT_SHARE * 100).toInt()} % = ${pool.toInt()}: ${mine.toInt()} for you, ${(pool - mine).toInt()} for the guild. Successful raids: ${g.runs}."), CardKind.GOOD, "💰"))
    if (g.tier == 2 && g.runs >= Guild.RUNS_TO_GRAND) {
        g.tier = 3
        g.offerDay = -1
        cards.addLast(Card(tr("Große Söldnergilde", "Grand Mercenary Guild"),
            tr("Nach ${Guild.RUNS_TO_GRAND} erfolgreichen Raubzügen ist deine Gilde die größte im Berg: doppelte Truppen auf zufälligen Stufen, mindestens zwei Helden je Raubzug, Elitetraining und jede Woche ein neuer Held.",
                "After ${Guild.RUNS_TO_GRAND} successful raids your guild is the greatest in the mountain: twice the troops on random levels, at least two heroes per raid, elite training and a new hero every week."), CardKind.MAJOR, "💰"))
        guildNewDay()
    }
}
