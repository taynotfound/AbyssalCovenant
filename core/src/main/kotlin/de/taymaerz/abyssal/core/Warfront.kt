package de.taymaerz.abyssal.core

import java.util.PriorityQueue
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// =====================================================================
// Die Front im PvP: Stollen, Wachen und Herzstein des Kults im Neutrum
// =====================================================================

/**
 * Der Kult im Neutrum ist **direkt angebunden**: Von seiner Treppe aus führen gewundene Stollen durch das Niemandsland
 * in jedes Spielergebiet. Seine Trupps laufen sichtbar hindurch, und durch dieselben Stollen ziehen deine Kreaturen und
 * die Söldner der Gilde zu seiner Halle. Dort stehen seine **Wachen** wirklich – sie halten die Halle und schlagen zurück.
 *
 * Alles hier hängt nur am gemeinsamen Startwert, damit jedes Gerät dieselben Stollen gräbt.
 */
object Warfront {
    /** Schaden, den ein Raubzug der Gilde am Herzstein anrichten will, bevor er mit der Beute heimkehrt. */
    const val GUILD_SIEGE_DAMAGE = 120f
    /** So weit verfolgen Wachen Eindringlinge von ihrem Posten aus. */
    const val GUARD_LEASH = 6f
    /** Ein Feldzug kehrt um, wenn alle Lebenden unter diesen Anteil ihres Lebens fallen. */
    const val RETREAT_AT = 0.25f
    /** Höchstens so viele Kreaturen ziehen auf einen Feldzug. */
    const val SORTIE_MAX = 9
    /** Eindringlinge eines Mitspielers tragen [INVADER_BAND] + Sitz als Kennung (KI-Dörfer nur ihren Sitz). */
    const val INVADER_BAND = 100
    /** So lange wartet ein Heer vor einem fremden Herzstein höchstens auf die Antwort des Verteidigers. */
    const val INVADE_WAIT = 240f

    /** Kreatur → Heldentyp, der sie im fremden Dorf darstellt (Rüstung und Rolle passen ungefähr). */
    fun heroFor(b: Body): HeroType = when (b.stats.role) {
        Role.FERN -> HeroType.BOGEN
        Role.STUETZE -> HeroType.PRIESTERIN
        Role.BELAGERER -> HeroType.PALADIN
        Role.FRONT -> if (b.stats.armor == ArmorClass.SCHWER) HeroType.SCHILDRITTER else HeroType.KNAPPE
    }

    /**
     * Gräbt die Stollen von der Treppe des Kults zu jedem Gebiet. Der Weg sucht den günstigsten Pfad mit verrauschten
     * Kosten (so windet er sich jedes Mal anders), meidet möglichst Grenzgestein, dazu fremde Neutren und fremde Gebiete und
     * überbrückt Wasser. Jeder Stollen ist zwei Felder breit.
     */
    fun carveTunnels(g: Game, n: Npc) {
        val l = g.pvp ?: return
        val r = Random(g.layoutSeed xor 0x7E77E1L xor n.index * 0x3C6EF372L)
        val noise = FloatArray(g.W * g.H) { r.nextFloat() * 2.5f }
        val start = g.idx(n.stairX, n.stairY)
        for (t in l.territories) {
            val path = route(g, l, n, t, start, noise) ?: continue
            for (i in path) {
                open(g, i)
                // Zweite Spur: das Nachbarfeld rechts oder unten, wo es dieselbe Zone hat.
                val x = i % g.W; val y = i / g.W
                val side = if ((x + y) % 2 == 0) g.idx(min(g.W - 2, x + 1), y) else g.idx(x, min(g.H - 2, y + 1))
                if (l.zoneId(side % g.W, side / g.W) == l.zoneId(x, y) && passable(g, l, n, t, side)) open(g, side)
            }
        }
        g.mapVersion++
    }

    private fun open(g: Game, i: Int) {
        when (g.tiles[i]) {
            Tile.WASSER -> g.tiles[i] = Tile.BRUECKE
            Tile.ROCK, Tile.NISCHE, Tile.GOLD, Tile.CRYSTAL, Tile.NEUTRUM, Tile.GRENZE -> g.tiles[i] = Tile.FLOOR
            else -> {}
        }
        g.npcDug[i] = true
    }

    private fun passable(g: Game, l: PvpLayout, n: Npc, t: PvpLayout.Rect, i: Int): Boolean {
        val x = i % g.W; val y = i / g.W
        if (x <= 0 || y <= 0 || x >= g.W - 1 || y >= g.H - 1) return false
        val z = l.zoneId(x, y)
        if (z >= PvpLayout.NEUTRUM_ID && z != n.home.id) return false
        if (z in l.territories.indices && z != t.id) return false
        return when (g.tiles[i]) { Tile.HARD, Tile.HEART -> false; else -> true }
    }

    private fun route(g: Game, l: PvpLayout, n: Npc, t: PvpLayout.Rect, start: Int, noise: FloatArray): List<Int>? {
        // Ziel: nur Felder, die mit dem Herzstein des Gebiets verbunden sind (keine abgeschlossene Höhle).
        val linked = BooleanArray(g.W * g.H)
        val front = ArrayDeque<Int>()
        val seed = l.heartOf(t).let { (hx, hy) -> g.idx(hx, if (l.behind && t.id != l.seat) hy + 2 else hy - 2) }
        if (g.walkable(seed)) { linked[seed] = true; front += seed }
        while (front.isNotEmpty()) {
            val i = front.removeFirst()
            for ((dx, dy) in Lichtwacht.NEIGHBORS) {
                val x = i % g.W + dx; val y = i / g.W + dy
                if (!g.inside(x, y)) continue
                val j = g.idx(x, y)
                if (!linked[j] && g.walkable(j) && l.zoneId(x, y) == t.id) { linked[j] = true; front += j }
            }
        }
        val cost = FloatArray(g.W * g.H) { Float.MAX_VALUE }
        val prev = IntArray(g.W * g.H) { -1 }
        val pq = PriorityQueue<Long>()
        fun push(i: Int, c: Float) { cost[i] = c; pq.add((java.lang.Float.floatToIntBits(c).toLong() shl 32) or i.toLong()) }
        push(start, 0f)
        var end = -1
        while (pq.isNotEmpty()) {
            val e = pq.poll()
            val i = (e and 0xffffffffL).toInt()
            val c = java.lang.Float.intBitsToFloat((e ushr 32).toInt())
            if (c > cost[i]) continue
            val x = i % g.W; val y = i / g.W
            // Ziel: ein begehbares Feld im Gebiet (sein Gang).
            if (linked[i]) { end = i; break }
            for ((dx, dy) in Lichtwacht.NEIGHBORS) {
                val nx = x + dx; val ny = y + dy
                if (!g.inside(nx, ny)) continue
                val j = g.idx(nx, ny)
                if (!passable(g, l, n, t, j)) continue
                val step = when {
                    g.tiles[j] == Tile.WASSER -> 6f
                    // Durch Grenzgestein bricht der Stollen nur, wenn es keinen Weg darum herum gibt.
                    g.tiles[j] == Tile.GRENZE -> 60f
                    // Vorhandene Stollen werden mitbenutzt.
                    g.npcDug[j] -> 0f
                    l.zoneId(nx, ny) == t.id -> 2f
                    else -> 1f
                } + noise[j]
                if (c + step < cost[j]) { prev[j] = i; push(j, c + step) }
            }
        }
        if (end < 0) return null
        val out = ArrayList<Int>()
        var c = end
        while (c >= 0 && c != start) { out += c; c = prev[c] }
        return out
    }

    /** Ein freies Feld vor dem Herzstein des Kults – dorthin marschieren Angreifer. */
    fun approach(g: Game, n: Npc): Int {
        for (dy in 2..4) for (dx in listOf(0, -1, 1, -2, 2)) {
            val x = n.heartX + dx; val y = n.heartY + n.ahead * dy
            if (g.inside(x, y) && g.walkable(x, y)) return g.idx(x, y)
        }
        return g.idx(n.stairX, n.stairY)
    }

    /** Freies Feld vor dem Herzstein eines Mitspielers (auf der eigenen Karte), oder -1. */
    fun approachPeer(g: Game, seat: Int): Int {
        val l = g.pvp ?: return -1
        val t = l.territories.getOrNull(seat) ?: return -1
        for (dy in 2..5) for (dx in listOf(0, -1, 1, -2, 2)) {
            val x = t.x0 + Game.HEART_X + dx; val y = t.y0 + Game.HEART_Y - dy
            if (g.inside(x, y) && g.walkable(x, y)) return g.idx(x, y)
        }
        return -1
    }
}

/** Eine Wache des Kults: hält ihren Posten in der Halle und stellt sich jedem Eindringling. */
class Guard(val type: HeroType, var x: Float, var y: Float, val postX: Float, val postY: Float) {
    var hp = type.stats.hp
    val maxHp = type.stats.hp
    var cooldown = 0.5f
    var attackAnim = 0f
    var facing = 1f
    var path: List<Int> = emptyList()
    /** Zeigt sie wie einen Helden (für den Renderer). */
    val look: Hero get() = Hero(type, x, y).also { it.hp = hp; it.maxHp = maxHp; it.facing = facing; it.attackAnim = attackAnim; it.npc = true }
}

/** Ist der Kult (oder ein Dorf) über einen Stollen mit dem eigenen Herzstein verbunden? (Gecacht je Kartenstand.) */
fun Game.npcLinked(n: Npc? = npc): Boolean {
    if (n == null) return false
    if (n.linkVersion == mapVersion) return n.linked
    n.linkVersion = mapVersion
    n.linked = bfsPath(idx(n.stairX, n.stairY), idx(heartX, heartY - 2)).isNotEmpty()
    return n.linked
}

/** Jede Spielsekunde: Wachen aller Kulte und Dörfer ergänzen, bewegen und zuschlagen lassen. */
internal fun Game.updateGuards(dt: Float) {
    for (n in npcs) updateGuards(n, dt)
    for (v in villages) updateGuards(v, dt)
    // Ist ein Heer eines Mitspielers ganz geschlagen, erfährt er es.
    if (invadersFrom.isNotEmpty()) for (from in invadersFrom.toList()) {
        if (heroes.none { it.band == Warfront.INVADER_BAND + from }) { invadersFrom.remove(from); sendAct(from, PvpAct.INVADE_DONE, kills = 0) }
    }
}

/** Name eines Sitzes: Mitspieler, KI-Dorf oder schlicht „Sitz n“. */
fun Game.peerName(seat: Int): String =
    peers[seat]?.name ?: villages.firstOrNull { it.seat == seat }?.name ?: tr("Sitz ${seat + 1}", "Seat ${seat + 1}")

/**
 * Ein Mitspieler meldet, wer sein Dorf eingenommen hat und welches er selbst eingenommen hat.
 * Das erste eingenommene Dorf entscheidet die Partie: Der Eroberer gewinnt, alle anderen verlieren.
 */
internal fun Game.readConquest(seat: Int, who: String, peerFallenTo: Int, peerConquered: Int) {
    if (victory || gameOver) return
    val me = pvp?.seat ?: return
    when {
        peerFallenTo == me -> { conquered = seat; matchWinner = me; win(WinKind.CONQUEST) }
        // Verbündeter Sieg: Nimmt ein Verbündeter ein Dorf ein, gewinnst du mit.
        peerConquered >= 0 && peerConquered != me && allied(seat) -> { matchWinner = seat; win(WinKind.CONQUEST) }
        peerConquered >= 0 && peerConquered != me -> {
            gameOver = true
            matchWinner = seat
            cards.addLast(Card(tr("Die Partie ist entschieden", "The Match Is Decided"),
                tr("$who hat das Dorf von ${peerName(peerConquered)} eingenommen und gewinnt.", "$who has taken the village of ${peerName(peerConquered)} and wins."), CardKind.MAJOR, "👑"))
        }
        peerFallenTo >= 0 && allied(peerFallenTo) -> { matchWinner = peerFallenTo; win(WinKind.CONQUEST) }
        peerFallenTo >= 0 -> {
            // Ein KI-Dorf hat einen Mitspieler eingenommen: die KI gewinnt.
            gameOver = true
            matchWinner = peerFallenTo
            cards.addLast(Card(tr("Die Partie ist entschieden", "The Match Is Decided"),
                tr("${peerName(peerFallenTo)} hat das Dorf von $who eingenommen und gewinnt.", "${peerName(peerFallenTo)} has taken the village of $who and wins."), CardKind.MAJOR, "👑"))
        }
    }
}

/** Ein Heer eines Mitspielers steht vor deinem Dorf: Es bricht in seiner Halle auf und läuft durch den Stollen herein. */
internal fun Game.receiveInvasion(from: Int, who: String, act: PvpAct) {
    val n = npc
    val sx = (n?.stairX ?: stairX) + 0.5f; val sy = (n?.stairY ?: stairY) + 0.5f
    var count = 0
    for ((k, part) in act.name.split(';').withIndex()) {
        val f = part.split(':')
        if (f[0] == "TURM") {
            val style = runCatching { Faction.valueOf(f[2]) }.getOrDefault(Faction.MENSCHEN)
            heroes += siegeEngine(SiegeGear.TURM, sx, sy, style, ((f.getOrNull(1)?.toFloatOrNull() ?: 260f) / 260f).coerceIn(0.2f, 3f)).also { it.npc = true; it.band = Warfront.INVADER_BAND + from }
            continue
        }
        val body = runCatching { Body.valueOf(f[0]) }.getOrNull() ?: continue
        val type = Warfront.heroFor(body)
        val h = Hero(type, sx + (k % 3 - 1) * 0.3f, sy - (k / 3) * 0.3f)
        h.maxHp = f.getOrNull(1)?.toFloatOrNull()?.coerceIn(10f, 5000f) ?: type.stats.hp
        h.hp = h.maxHp
        h.atk = ((f.getOrNull(2)?.toFloatOrNull() ?: type.stats.attack) / type.stats.attack).coerceIn(0.2f, 10f)
        h.npc = true; h.band = Warfront.INVADER_BAND + from; h.look = body
        heroes += h
        count++
    }
    if (count == 0) return
    invadersFrom += from
    cards.addLast(Card(tr("Angriff von $who!", "Attack from $who!"),
        tr("Ein Heer von $who ($count Kreaturen) marschiert durch den Stollen auf deinen Herzstein zu. Fällt er, ist dein Dorf eingenommen.",
            "An army of $who ($count creatures) marches through the tunnel towards your Heartstone. If it falls, your village is taken."), CardKind.BAD, "⚔"))
}

/** Die Antwort des Verteidigers: so viele aus dem Heer kehren heim, die anderen sind gefallen (verwundet). */
internal fun Game.invasionReturned(from: Int, survivors: Int) {
    val r = sortie ?: return
    if (r.seat != from || r.phase != RaidPhase.AWAY) return
    finishInvasion(r, survivors)
}

internal fun Game.finishInvasion(r: Raid, survivors: Int) {
    val keep = r.members.sortedByDescending { it.hp }.take(survivors.coerceAtLeast(0))
    for (c in r.members) if (c !in keep) c.hp = 0f
    if (keep.isEmpty()) log(tr("Das Heer ist vor dem Dorf von ${r.target} gefallen.", "The army fell before the village of ${r.target}."))
    r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
}

/** Ein Feldzug gegen das Dorf eines Mitspielers: durch die Stollen bis vor seinen Herzstein. */
fun Game.marchOnPeer(team: List<Creature>, seat: Int): String? {
    val p = peers[seat] ?: return tr("Diesen Mitspieler gibt es nicht.", "There is no such player.")
    if (p.left) return tr("${p.name} hat die Partie verlassen.", "${p.name} has left the match.")
    allyShield(seat)?.let { return it }
    if (sortie != null) return tr("Ein Feldzug ist schon unterwegs.", "A campaign is already under way.")
    if (team.isEmpty() || team.size > Warfront.SORTIE_MAX) return tr("Ein Feldzug braucht 1 bis ${Warfront.SORTIE_MAX} Kreaturen.", "A campaign needs 1 to ${Warfront.SORTIE_MAX} creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    garrisonProblem(team)?.let { return it }
    val goal = Warfront.approachPeer(this, seat)
    if (goal < 0 || bfsPath(idx(heartX, heartY - 2), goal).isEmpty()) return tr("Kein Stollen führt zu ${p.name}.", "No tunnel leads to ${p.name}.")
    val r = Raid(p.name)
    r.own = true; r.seat = seat; r.goal = goal
    for (c in team) { c.state = CreatureState.EXPEDITION; c.sentry = -1; c.path = emptyList(); r.members += c }
    sortie = r
    log(tr("Feldzug: ${team.size} Kreaturen ziehen gegen das Dorf von ${p.name}.", "Campaign: ${team.size} creatures march on the village of ${p.name}."))
    return null
}

/** Das Heer steht vor dem fremden Herzstein: Der Verteidiger kämpft es auf seinem Gerät aus. */
internal fun Game.invade(r: Raid) {
    val army = r.members.filter { it.hp > 0f }.joinToString(";") { "${it.body.name}:${it.maxHp.toInt()}:${(it.attack * (1f + mods.raid)).toInt().coerceAtLeast(1)}" } +
        (if (r.tower > 0f) ";TURM:${r.tower.toInt()}:${faction.name}" else "")
    sendAct(r.seat, PvpAct.INVADE, name = army)
    r.phase = RaidPhase.AWAY
    r.awayLeft = Warfront.INVADE_WAIT
    log(tr("Das Heer bricht in das Dorf von ${r.target} ein.", "The army breaks into the village of ${r.target}."))
}

private fun Game.updateGuards(n: Npc, dt: Float) {
    if (!n.hostile || !n.hallDone) { if (n.guards.isNotEmpty() && !n.hostile) n.guards.clear(); return }
    // Ergänzen: so viele Wachen wie Garnison, nur wenn gerade kein Kampf in der Halle tobt.
    n.guardTimer -= dt
    val intruders = intruders()
    if (n.guardTimer <= 0f) {
        n.guardTimer = 6f
        if (n.guards.size < n.garrison && intruders.none { dist(it.x, it.y, n.heartX + 0.5f, n.heartY + 0.5f) < 9f }) {
            val r = Random(n.dug * 31L + n.guards.size + day)
            val type = when {
                n.strength >= 9f && r.nextInt(3) == 0 -> HeroType.PALADIN
                n.strength >= 6f && r.nextInt(3) == 0 -> HeroType.SCHILDRITTER
                n.strength >= 4f && r.nextInt(2) == 0 -> HeroType.BOGEN
                else -> HeroType.KNAPPE
            }
            val spot = n.guardPost(this, n.guards.size)
            n.guards += Guard(type, spot % W + 0.5f, spot / W + 0.5f, spot % W + 0.5f, spot / W + 0.5f)
        }
    }
    for (gd in n.guards) {
        gd.cooldown -= dt
        if (gd.attackAnim > 0f) gd.attackAnim -= dt
        val foe = intruders.filter { dist(it.x, it.y, gd.postX, gd.postY) <= Warfront.GUARD_LEASH }.minByOrNull { dist(it.x, it.y, gd.x, gd.y) }
        val st = gd.type.stats
        val goal = if (foe != null) {
            val d = dist(foe.x, foe.y, gd.x, gd.y)
            if (d <= st.range + 0.2f) {
                gd.facing = if (foe.x > gd.x) 1f else -1f
                if (gd.cooldown <= 0f) {
                    gd.cooldown = st.cooldown; gd.attackAnim = 0.25f
                    // Ein mitgeführter Belagerungsturm fängt die Hälfte ab, solange er steht.
                    val shield = sortie?.takeIf { it.tower > 0f && foe in it.members }
                    val dealt = st.attack * DamageTable.factor(st.damageType, foe.armor) * foe.abroadGuard()
                    foe.hp -= if (shield != null) dealt * 0.5f else dealt
                    if (shield != null) { shield.tower = max(0f, shield.tower - dealt * 0.5f); if (shield.tower <= 0f) log(tr("${faction.siegeTowerName} ist zerschlagen.", "${faction.siegeTowerName} is smashed.")) }
                    effects += Effect(EffectKind.HIT, gd.x, gd.y, foe.x, foe.y, 0xFFFFE080.toInt(), 0.2f, type = st.damageType)
                }
                continue
            }
            tileOf(foe.x, foe.y)
        } else tileOf(gd.postX, gd.postY)
        if (tileOf(gd.x, gd.y) == goal) continue
        if (gd.path.isEmpty() || gd.path.last() != goal) gd.path = bfsPath(tileOf(gd.x, gd.y), goal).take(8)
        val next = gd.path.firstOrNull() ?: continue
        if (moveAlong(next, st.speed, dt, gd.x, gd.y) { x, y -> if (x != gd.x) gd.facing = if (x > gd.x) 1f else -1f; gd.x = x; gd.y = y }) gd.path = gd.path.drop(1)
    }
}

/** Alle, die gerade gegen den Kult unterwegs sind: Söldner der Gilde und eigene Kreaturen auf Feldzug. */
internal fun Game.intruders(): List<Creature> =
    (guild.raid?.members.orEmpty() + sortie?.members.orEmpty()).filter { it.hp > 0f }

/** Treffer auf eine Wache; fällt sie, schrumpft die Garnison. */
internal fun Game.strikeGuard(n: Npc, gd: Guard, amount: Float, type: DamageType, source: Creature?): Boolean {
    val dmg = amount * DamageTable.factor(type, gd.type.stats.armor)
    gd.hp -= dmg
    if (source != null) effects += Effect(EffectKind.HIT, source.x, source.y, gd.x, gd.y, 0xFFFFFFFF.toInt(), 0.2f, type = type)
    effects += Effect(EffectKind.TEXT, gd.x, gd.y - 0.4f, 0f, 0f, 0xFFFFFFFF.toInt(), 0.7f, 0f, dmg.toInt().coerceAtLeast(1).toString())
    if (gd.hp > 0f) return false
    n.guards.remove(gd)
    n.garrison = max(0, n.garrison - 1)
    effects += Effect(EffectKind.DEATH, gd.x, gd.y, 0f, 0f, 0xFFFFE080.toInt(), 0.6f, 0.6f)
    return true
}

/** Schlag auf den Herzstein eines Kults oder Dorfs. Fällt er, ist es besiegt. */
internal fun Game.strikeNpcHeart(n: Npc, amount: Float, by: Creature?): Float {
    if (!n.hostile) return 0f
    val dmg = min(n.heartHp, amount * (if ((sortie?.tower ?: 0f) > 0f && by != null && by in sortie!!.members) 1.3f else 1f))
    n.heartHp -= dmg
    n.dealt += dmg
    if (by != null) effects += Effect(EffectKind.HIT, by.x, by.y, n.heartX + 0.5f, n.heartY + 0.5f, 0xFFB060FF.toInt(), 0.2f)
    if (n.heartHp <= 0f) defeatNpc(n) else maybePlead(n)
    return dmg
}

/** Der Herzstein ist gefallen: Wachen fliehen. Ein Dorf ist erobert (Sieg), beim Kult entscheidest du über sein Schicksal. */
internal fun Game.defeatNpc(n: Npc? = npc) {
    if (n == null) return
    n.heartHp = 0f
    n.state = Npc.State.DEFEATED
    n.guards.clear()
    heroes.removeAll { it.npc && it.band == n.band }
    gainRenown(5)
    shatterHeart(n.faction)
    regardAfterFall(n)
    if (n.village) {
        for (y in n.heartY - 1..n.heartY + 1) for (x in n.heartX - 1..n.heartX + 1) tiles[idx(x, y)] = Tile.FLOOR
        mapVersion++
        if (solo) {
            // Sein Land gehört jetzt dir. Bei „Vernichtung“ geht es weiter, bis auch die Kulte gefallen sind.
            n.state = Npc.State.RUINS
            annexed += n.home
            if (winRule == WinRule.VERNICHTUNG) { checkVictory(); return }
        }
        conquered = n.seat
        matchWinner = pvp?.seat ?: -1
        win(WinKind.CONQUEST)
        return
    }
    cards.addLast(Card(tr("Der Herzstein des Kults ist zerstört!", "The cult's Heartstone is destroyed!"),
        tr("${n.name} liegt am Boden. Entscheide über sein Schicksal: Marionettenstaat, Vernichtung oder Übernahme.",
            "${n.name} lies broken. Decide its fate: puppet state, annihilation or annexation."), CardKind.GOOD, "👑"))
    checkVictory()
}

// ---------------------------------------------------------------------
// Feldzug: eigene Kreaturen marschieren durch den Stollen zum Kult
// ---------------------------------------------------------------------

/** Ein Feldzug ist möglich: feindlicher Kult oder Dorf, Stollen offen, kein anderer Feldzug unterwegs. */
fun Game.sortieProblem(team: List<Creature>, n: Npc? = npc): String? {
    if (n == null) return tr("Hier gibt es keinen feindlichen Kult.", "There is no hostile cult here.")
    if (!n.hostile) return tr("${n.name} ist kein Feind mehr.", "${n.name} is no longer an enemy.")
    if (n.pactDay == day) return tr("Bis heute Nacht gilt der alte Pakt noch.", "The old pact still holds until tonight.")
    if (sortie != null) return tr("Ein Feldzug ist schon unterwegs.", "A campaign is already under way.")
    if (!npcLinked(n)) return tr("Kein Stollen führt dorthin.", "No tunnel leads there.")
    if (team.isEmpty() || team.size > Warfront.SORTIE_MAX) return tr("Ein Feldzug braucht 1 bis ${Warfront.SORTIE_MAX} Kreaturen.", "A campaign needs 1 to ${Warfront.SORTIE_MAX} creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    garrisonProblem(team)?.let { return it }
    return null
}

/** Schickt [team] durch den Stollen gegen die Halle des Kults oder eines KI-Dorfs. */
fun Game.marchOnNpc(team: List<Creature>, target: Npc? = npc): String? {
    sortieProblem(team, target)?.let { return it }
    val n = target!!
    val r = Raid(n.name)
    r.own = true; r.siege = true; r.foe = n
    r.goal = Warfront.approach(this, n)
    for (c in team) { c.state = CreatureState.EXPEDITION; c.sentry = -1; c.path = emptyList(); r.members += c }
    sortie = r
    log(tr("Feldzug: ${team.size} Kreaturen ziehen durch den Stollen gegen ${n.name}.", "Campaign: ${team.size} creatures march through the tunnel against ${n.name}."))
    return null
}

/** Ruft den Feldzug zurück: alle kehren um. */
fun Game.recallSortie(): String? {
    val r = sortie ?: return tr("Kein Feldzug unterwegs.", "No campaign under way.")
    if (r.phase == RaidPhase.HOME) return tr("Sie sind schon auf dem Heimweg.", "They are already on their way home.")
    r.phase = RaidPhase.HOME; r.stuck = 0f; r.members.forEach { it.path = emptyList() }
    return null
}
