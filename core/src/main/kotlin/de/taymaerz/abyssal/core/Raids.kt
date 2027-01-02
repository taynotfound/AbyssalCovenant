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
enum class RaidPhase { OUT, AWAY, HOME, SIEGE }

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
    /** Feld, zu dem der Trupp wirklich marschiert (-1: nur bis zum Tor, dann wird der Kampf ausgewürfelt). */
    var goal = -1
    /** Am Ziel steht die Halle des Kults: Wachen bekämpfen, auf den Herzstein schlagen. */
    var siege = false
    /** Eigene Kreaturen (Feldzug) statt Söldner der Gilde. */
    var own = false
    /** Schaden am Herzstein des Kults. */
    var heartDealt = 0f
    /** Welcher Kult oder welches Dorf belagert wird (ohne Angabe der Kult im Neutrum). */
    var foe: Npc? = null
    /** Nur beim Laden: Kennung von [foe] ([Npc.band]), bis die Kulte stehen. */
    internal var foeBand: Int? = null
    /** Rest des mitgeführten Belagerungsturms (0: keiner). */
    var tower = 0f

    val alive: List<Creature> get() = members.filter { it.hp > 0f }
    val done: Boolean get() = if (own) false else kills >= Raids.KILLS || buildings >= 1 || heartDealt >= Warfront.GUILD_SIEGE_DAMAGE
    val power: Float get() = alive.sumOf { (it.body.goldValue / 20f * (1f + it.level * 0.2f) * (if (it.mercName != null) 4f else 1f)).toDouble() }.toFloat()

    fun toJson(): JSONObject = JSONObject().apply {
        put("target", target); put("phase", phase.name); put("kills", kills); put("buildings", buildings)
        put("value", value.toDouble()); put("away", awayLeft.toDouble()); put("heroes", heroes); put("seat", seat)
        put("goal", goal); put("siege", siege); put("heart", heartDealt.toDouble()); put("tower", tower.toDouble()); foe?.let { put("foe", it.band) }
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
            r.goal = o.optInt("goal", -1); r.siege = o.optBoolean("siege"); r.heartDealt = o.optDouble("heart", 0.0).toFloat(); r.tower = o.optDouble("tower", 0.0).toFloat()
            if (o.has("foe")) r.foeBand = o.optInt("foe")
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

/** Verbindet geladene Trupps wieder mit ihrem Ziel. Gibt es das nicht mehr, kehren sie um. */
internal fun Game.rejoinRaid(r: Raid) {
    val band = r.foeBand ?: return
    r.foeBand = null; r.foe = (npcs + villages).firstOrNull { it.band == band }
    if (r.foe == null && r.phase != RaidPhase.HOME) { r.phase = RaidPhase.HOME; r.stuck = 0f }
}

/** Der eigene Feldzug: wie ein Raubzug, nur stehen die Leute schon bei den Kreaturen und zählen über ihre Kennung. */
internal fun Game.campaignJson(): JSONObject? = sortie?.let { r -> r.toJson().apply { remove("members"); put("ids", JSONArray(r.members.map { it.id })) } }

/** Liest [campaignJson]; true, wenn der Feldzug weitergeht. */
internal fun Game.readCampaign(o: JSONObject): Boolean {
    val ids = o.optJSONArray("ids")?.let { a -> (0 until min(a.length(), 200)).map { a.optInt(it, -1) }.toSet() } ?: return false
    val byId = creatures.associateBy { it.id }
    val team = ids.mapNotNull { byId[it] }.filter { it.state == CreatureState.EXPEDITION && inside(it.x.toInt(), it.y.toInt()) }
    val r = runCatching { Raid.read(o) }.getOrNull() ?: return false
    if (team.isEmpty() || r.goal >= tiles.size || (r.seat < 0 && r.foeBand == null)) return false
    r.own = true; r.members += team; rejoinRaid(r); sortie = r
    return true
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
    val peer = if (seat >= 0) peers[seat] else if (seat == -2) livePeers.filter { allyShield(it.seat) == null }.randomOrNull(rng) else null
    if (peer != null && !peer.left) return Triple(peer.name, 20f + peer.renown * 4f + peer.guildTier * 10f, peer.seat)
    npcs.firstOrNull { it.hostile }?.let { return Triple(it.name.ifBlank { tr("der Kult im Neutrum", "the cult in the Neutrum") }, it.strength * 8f + it.garrison * 5f, -1) }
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
    // Die einfache Gilde schickt einen kleinen Trupp, die Prunkvolle einen vollen, die Große einen doppelten.
    val n = if (g.tier <= 1) 2 + rng.nextInt(2) else (4 + rng.nextInt(3)) * (if (grand) 2 else 1)
    val home = guildTile
    // Im PvP geht es bevorzugt gegen den Kult im Neutrum, wenn ein Stollen hinführt – sonst gegen einen Mitspieler.
    val cults = foes.filter { npcLinked(it) }
    val cult = cults.randomOrNull(rng)
    val (target, _, seat) = if (cult != null && (livePeers.isEmpty() || rng.nextBoolean())) Triple(cult.name, 0f, -1) else raidTarget()
    val r = Raid(target)
    r.seat = seat
    when {
        cult != null && seat < 0 && target == cult.name -> { r.siege = true; r.foe = cult; r.goal = Warfront.approach(this, cult) }
        seat >= 0 -> Warfront.approachPeer(this, seat).takeIf { it >= 0 && bfsPath(home, it).isNotEmpty() }?.let { r.goal = it }
    }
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
    g.nextRaidDay = day + Guild.RAID_EVERY_DAYS * (if (g.tier <= 1) 2 else 1)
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
    march(r, dt)
}

/** Jedes Bild: der Feldzug eigener Kreaturen. Gefallene sind verwundet und erwachen daheim. */
internal fun Game.updateSortie(dt: Float) {
    val r = sortie ?: return
    for (c in r.members.filter { it.hp <= 0f }) {
        c.state = CreatureState.VERWUNDET; c.hp = 0f
        c.timer = Balance.WOUNDED_SECONDS
        c.injuredUntilMs = 0L
        c.x = heartX + 0.5f; c.y = heartY - 1.5f
        c.path = emptyList()
    }
    r.members.removeAll { it.hp <= 0f }
    if (r.members.isEmpty()) {
        sortie = null
        cards.addLast(Card(tr("Feldzug gescheitert", "Campaign failed"),
            tr("Alle Kreaturen sind gefallen und kommen verwundet zurück. ${r.target} hält stand.", "Every creature fell and returns wounded. ${r.target} holds."), CardKind.BAD, "⚔"))
        return
    }
    // Wankt der Feldzug, kehrt er von selbst um.
    if (r.phase != RaidPhase.HOME && r.members.all { it.hp < it.maxHp * Warfront.RETREAT_AT }) {
        r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
        log(tr("Der Feldzug wankt und kehrt um.", "The campaign falters and turns back."))
    }
    march(r, dt)
}

/** Gemeinsamer Marsch: hin, am Ziel kämpfen (Halle des Kults oder ausgewürfelt), heim. */
private fun Game.march(r: Raid, dt: Float) {
    when (r.phase) {
        RaidPhase.AWAY -> {
            r.awayLeft -= dt
            // Ein eigenes Heer im fremden Dorf wartet auf die Antwort; bleibt sie aus, kehrt die Hälfte heim.
            if (r.awayLeft <= 0f) { if (r.own && r.seat >= 0) finishInvasion(r, (r.members.size + 1) / 2) else fightAbroad(r) }
        }
        RaidPhase.SIEGE -> siegeHall(r, dt)
        RaidPhase.OUT, RaidPhase.HOME -> {
            val goal = if (r.phase == RaidPhase.OUT) (if (r.goal >= 0) r.goal else gateTile) else homeTile(r)
            var arrived = 0
            val foe = r.foe ?: npc
            val guards = foe?.guards.orEmpty()
            for (c in r.members) {
                c.cooldown -= dt
                if (c.attackAnim > 0f) c.attackAnim -= dt
                sufferHeroes(c, dt)
                if (c.hp <= 0f) continue
                // Unterwegs: Helden und Kult-Trupps in der Nähe werden bekämpft (auf dem Heimweg nur, wenn sie im Weg stehen).
                val reach = if (r.phase == RaidPhase.OUT) Raids.ENGAGE else c.range + 0.5f
                val foe = heroes.filter { dist(it.x, it.y, c.x, c.y) <= reach }.minByOrNull { dist(it.x, it.y, c.x, c.y) }
                if (foe != null) {
                    val d = dist(foe.x, foe.y, c.x, c.y)
                    if (d <= c.range + 0.2f) {
                        if (c.cooldown <= 0f) {
                            c.cooldown = c.stats.cooldown
                            c.attackAnim = 0.25f
                            c.facing = if (foe.x > c.x) 1f else -1f
                            strikeHero(foe, c.attack * c.abroadMight(), c.damageType, c)
                            if (foe.hp <= 0f) { r.kills++; r.value += marketValue(foe.type); if (r.own) gainXp(c, 8f) }
                        }
                    } else {
                        if (c.path.isEmpty() || c.repath <= 0f) { c.path = bfsPath(tileOf(c.x, c.y), tileOf(foe.x, foe.y)).take(6); c.repath = 1f }
                        c.repath -= dt
                        step(c, dt)
                    }
                    continue
                }
                // Wachen, die schon vor der Halle stehen, werden ebenso bekämpft.
                val gd = guards.filter { dist(it.x, it.y, c.x, c.y) <= c.range + 0.2f }.minByOrNull { dist(it.x, it.y, c.x, c.y) }
                if (gd != null) { hitGuard(r, c, gd); continue }
                if (tileOf(c.x, c.y) == goal) { arrived++; continue }
                if (c.path.isEmpty() || c.path.last() != goal) c.path = bfsPath(tileOf(c.x, c.y), goal)
                if (c.path.isEmpty()) { arrived++; continue } // kein Weg: gilt als angekommen
                step(c, dt)
            }
            r.stuck += dt
            val all = r.members.count { it.hp > 0f }
            // Nah genug am Ziel zählt auch: ein Trupp drängt sich nicht auf ein einzelnes Feld.
            val near = r.members.count { it.hp > 0f && dist(it.x, it.y, goal % W + 0.5f, goal / W + 0.5f) < 2.5f }
            if (r.phase == RaidPhase.OUT && r.done) {
                // Schon unterwegs genug erschlagen: umkehren.
                r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
            } else if (arrived >= all || (r.phase == RaidPhase.OUT && near >= all) || r.stuck >= Raids.STUCK_SECONDS * (if (r.goal >= 0) 4 else 1)) {
                r.stuck = 0f
                r.members.forEach { it.path = emptyList() }
                if (r.phase == RaidPhase.OUT) {
                    if (r.own && r.seat >= 0) invade(r)
                    else if (r.siege && foe?.hostile == true) r.phase = RaidPhase.SIEGE
                    else { r.phase = RaidPhase.AWAY; r.awayLeft = Raids.AWAY_SECONDS }
                } else if (r.own) returnSortie(r) else returnHome(r)
            }
        }
    }
}

private fun Game.homeTile(r: Raid): Int = if (r.own) idx(heartX, heartY - 2) else guildTile

private fun Game.hitGuard(r: Raid, c: Creature, gd: Guard) {
    val n = r.foe ?: npc ?: return
    c.facing = if (gd.x > c.x) 1f else -1f
    if (c.cooldown > 0f) return
    c.cooldown = c.stats.cooldown
    c.attackAnim = 0.25f
    if (strikeGuard(n, gd, c.attack * c.abroadMight() * (if (r.own) 1f + mods.raid else 1f), c.damageType, c)) { r.kills++; r.value += marketValue(gd.type); if (r.own) gainXp(c, 10f) }
}

/** In der Halle des Kults: Wachen in der Nähe zuerst, sonst auf den Herzstein schlagen. */
private fun Game.siegeHall(r: Raid, dt: Float) {
    val n = r.foe ?: npc
    if (n == null || !n.hostile || r.done) {
        r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
        return
    }
    val hx = n.heartX + 0.5f; val hy = n.heartY + 0.5f
    for (c in r.members) {
        c.cooldown -= dt
        if (c.attackAnim > 0f) c.attackAnim -= dt
        sufferHeroes(c, dt)
        if (c.hp <= 0f) continue
        val gd = n.guards.minByOrNull { dist(it.x, it.y, c.x, c.y) }?.takeIf { dist(it.x, it.y, c.x, c.y) < 5f }
        if (gd != null) {
            if (dist(gd.x, gd.y, c.x, c.y) <= c.range + 0.2f) hitGuard(r, c, gd)
            else {
                if (c.path.isEmpty() || c.repath <= 0f) { c.path = bfsPath(tileOf(c.x, c.y), tileOf(gd.x, gd.y)).take(6); c.repath = 0.8f }
                c.repath -= dt
                step(c, dt)
            }
            continue
        }
        if (dist(hx, hy, c.x, c.y) <= c.range + 1.5f) {
            c.facing = if (hx > c.x) 1f else -1f
            if (c.cooldown <= 0f) {
                c.cooldown = c.stats.cooldown
                c.attackAnim = 0.25f
                r.heartDealt += strikeNpcHeart(n, c.attack * (if (c.has(Power.MAUERBRECHER)) 1.8f else 1f) * (if (r.own) 1f + mods.raid else 1f), c)
                if (!n.hostile) { r.value += 300f; break }
            }
        } else {
            val goal = Warfront.approach(this, n)
            if (c.path.isEmpty() || c.path.last() != goal) c.path = bfsPath(tileOf(c.x, c.y), goal)
            if (c.path.isEmpty()) { c.x = goal % W + 0.5f; c.y = goal / W + 0.5f } else step(c, dt)
        }
    }
    r.members.removeAll { !r.own && it.hp <= 0f }
}

/** Der Feldzug ist daheim: Kreaturen wieder frei, Beute für dich. */
private fun Game.returnSortie(r: Raid) {
    sortie = null
    for (c in r.members) { c.state = CreatureState.AKTIV; c.path = emptyList() }
    val loot = r.value * Guild.LOOT_SHARE
    gold += loot
    val peer = r.foe == null && r.seat >= 0
    val n = if (peer) null else r.foe ?: npc
    val text = when {
        peer -> tr("${r.members.size} kehren vom Dorf von ${r.target} heim: ${r.kills} Feinde erschlagen. Beute ${loot.toInt()} Gold.",
            "${r.members.size} return from the village of ${r.target}: ${r.kills} foes slain. Spoils ${loot.toInt()} gold.")
        n != null && !n.hostile && r.heartDealt > 0f -> tr("Der Herzstein ist gefallen! Beute ${loot.toInt()} Gold.", "The Heartstone has fallen! Spoils ${loot.toInt()} gold.")
        else -> tr("${r.members.size} kehren heim: ${r.kills} Feinde erschlagen, ${r.heartDealt.toInt()} Schaden am Herzstein (noch ${n?.heartHp?.toInt() ?: 0}). Beute ${loot.toInt()} Gold.",
            "${r.members.size} return home: ${r.kills} foes slain, ${r.heartDealt.toInt()} damage to the Heartstone (${n?.heartHp?.toInt() ?: 0} left). Spoils ${loot.toInt()} gold.")
    }
    cards.addLast(Card(tr("Feldzug zurück", "Campaign returns"), text, CardKind.GOOD, "⚔"))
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
            npcs.any { it.hostile } -> npcs.first { it.hostile }.let { n -> if (r.buildings > 0) n.strength = max(0f, n.strength - 0.3f) else n.garrison = max(0, n.garrison - 1) }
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
