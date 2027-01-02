package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Der Wehrgang: Mauern besetzen sich von selbst, tragen Anbauten und Türme mit Geschützen, und Angreifer rücken mit
 * Leitern, Rammen und Belagerungstürmen an.
 *
 * - **Besatzung:** Naht ein Feind, steigen Fernkämpfer von allein auf die nächsten Mauern, dazu ein Teil der
 *   Nahkämpfer, die von oben Steine werfen. Nahkämpfer unten erreichen sie nicht – die müssen erst die Mauer brechen.
 * - **Anbauten** ([WallPart]): je Mauerfeld einer. Geschütztürme und Pechnasen wirken nur, wenn jemand oben steht.
 * - **Baustil** ([WallStyle]): Jede Fraktion baut anders, mit eigenem Vorteil.
 */
enum class WallStyle(private val labelRaw: String, private val infoRaw: String, val color: Int, val dark: Int, val accent: Int) {
    HOLZ("Holzbau|Timber", "Anbauten kosten 30 % weniger|Fittings cost 30 % less", 0xFF9A6A3A.toInt(), 0xFF5A3A1E.toInt(), 0xFFD8B070.toInt()),
    STEIN("Steinbau|Masonry", "Mauern halten 25 % mehr aus|Walls take 25 % more punishment", 0xFF8E8A84.toInt(), 0xFF55514C.toInt(), 0xFFD8D2C4.toInt()),
    KNOCHEN("Knochenbau|Bonework", "Treffer vom Turm sperren Heilung für 3 s|Tower hits block healing for 3 s", 0xFFD8D0B8.toInt(), 0xFF7A7264.toInt(), 0xFF9AB0E0.toInt()),
    GLUT("Glutbau|Emberwork", "Geschosse vom Turm setzen in Brand|Tower shots set enemies alight", 0xFF6A3A34.toInt(), 0xFF38201E.toInt(), 0xFFFF8A30.toInt()),
    LEBEND("Lebender Bau|Living Work", "Mauern wachsen von selbst nach|Walls regrow by themselves", 0xFF5E8A4A.toInt(), 0xFF35502C.toInt(), 0xFFB8E070.toInt()),
    MECHANIK("Mechanik|Clockwork", "Turmgeschütze laden 25 % schneller|Tower engines reload 25 % faster", 0xFFA8803C.toInt(), 0xFF5C4422.toInt(), 0xFF7ED0D8.toInt());

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

val Faction.wallStyle: WallStyle
    get() = when (this) {
        Faction.ORKS, Faction.TIERMENSCHEN, Faction.HUEHNER, Faction.TAUBEN, Faction.VIETNAM, Faction.BAYERN, Faction.SLAWEN, Faction.PFOTENREICH -> WallStyle.HOLZ
        Faction.MENSCHEN, Faction.ZWERGE, Faction.GARGOYLE, Faction.GOLEMS, Faction.NORDEN, Faction.INDIEN, Faction.AEGYPTEN -> WallStyle.STEIN
        Faction.GRAB, Faction.UNTOTE, Faction.LOVECRAFT -> WallStyle.KNOCHEN
        Faction.ASCHE, Faction.DAEMONEN, Faction.DRACHEN, Faction.LATEINAMERIKA -> WallStyle.GLUT
        Faction.BUND, Faction.ELFEN, Faction.IRLAND, Faction.MAERCHEN, Faction.LIEBESWESEN, Faction.PFUETZLINGE -> WallStyle.LEBEND
        Faction.GNOME, Faction.GREMLINS, Faction.JAPAN -> WallStyle.MECHANIK
    }

/** Wie die Fraktion ihren Belagerungsturm nennt. */
val Faction.siegeTowerName: String
    get() = when (this) {
        Faction.BUND -> tr("Wandernder Riesenpilz", "Walking Giant Mushroom")
        Faction.ASCHE -> tr("Glutgerüst", "Ember Scaffold")
        Faction.GRAB -> tr("Stummer Katafalk", "Silent Catafalque")
        Faction.UNTOTE -> tr("Rippenturm", "Rib Tower")
        Faction.DAEMONEN -> tr("Kettenpranger", "Chain Pillory")
        Faction.ORKS -> tr("Krachkarre", "Bash Wagon")
        Faction.MENSCHEN -> tr("Wappenturm", "Heraldic Tower")
        Faction.ELFEN -> tr("Schreitende Esche", "Striding Ash")
        Faction.NORDEN -> tr("Drachenbug", "Dragon Prow")
        Faction.INDIEN -> tr("Tempelwagen", "Temple Car")
        Faction.VIETNAM -> tr("Bambusstelze", "Bamboo Stilt")
        Faction.SLAWEN -> tr("Haus auf Beinen", "House on Legs")
        Faction.JAPAN -> tr("Rollende Pagode", "Rolling Pagoda")
        Faction.MAERCHEN -> tr("Wandernder Zopfturm", "Wandering Braid Tower")
        Faction.IRLAND -> tr("Regenbogenleiter", "Rainbow Stair")
        Faction.LOVECRAFT -> tr("Winkel, der nicht sein darf", "Angle That Must Not Be")
        Faction.GNOME -> tr("Dampfturm Nr. 7", "Steam Tower No. 7")
        Faction.ZWERGE -> tr("Rollender Stollen", "Rolling Adit")
        Faction.DRACHEN -> tr("Schuppenhorst", "Scale Roost")
        Faction.TIERMENSCHEN -> tr("Hornturm", "Horn Tower")
        Faction.GREMLINS -> tr("Fast fertiger Turm", "Nearly Finished Tower")
        Faction.GARGOYLE -> tr("Kletternder Giebel", "Climbing Gable")
        Faction.GOLEMS -> tr("Schulterriese", "Shoulder Giant")
        Faction.HUEHNER -> tr("Rollender Hühnerstall", "Rolling Henhouse")
        Faction.TAUBEN -> tr("Taubenschlag auf Rädern", "Dovecote on Wheels")
        Faction.LIEBESWESEN -> tr("Balkon der Sehnsucht", "Balcony of Longing")
        Faction.LATEINAMERIKA -> tr("Stufenpyramide auf Rollen", "Step Pyramid on Rollers")
        Faction.BAYERN -> tr("Bierwagen mit Aufbau", "Beer Cart with Extras")
        Faction.PFOTENREICH -> tr("Kratzbaum auf Rollen", "Scratching Post on Wheels")
        Faction.AEGYPTEN -> tr("Sonnenbarke auf Rollen", "Sun Barge on Rollers")
        Faction.PFUETZLINGE -> tr("Sprungturm", "Diving Tower")
    }

/** Was sich an einem Mauerfeld anbringen lässt. [crew]: wirkt nur mit Besatzung. */
enum class WallPart(
    private val labelRaw: String, private val infoRaw: String,
    val basalt: Int, val gold: Int, val requires: Tech?, val crew: Boolean, val tower: Boolean = false,
) {
    HURDE("Hurde|Hoarding", "Überdachter Wehrgang: Wer oben steht, nimmt 40 % weniger Schaden als sonst auf der Mauer|Covered wall-walk: whoever stands above takes 40 % less damage than usual on the wall",
        15, 0, Tech.PFAHLBAU, false),
    STACHELN("Mauerstacheln|Wall Spikes", "Verletzen jeden Feind, der direkt an der Mauer steht, und werfen Leitern öfter um|Hurt every enemy right at the wall and topple ladders more often",
        12, 5, Tech.PFAHLBAU, false),
    BANNER("Banner|Banner", "Wer im Umkreis von 3 Feldern auf der Mauer steht, schlägt 15 % härter und erholt sich langsam|Whoever mans the wall within 3 tiles hits 15 % harder and slowly recovers",
        10, 20, null, false),
    PECHNASE("Pechnase|Machicolation", "Gießt alle 12 s siedendes Pech auf Feinde am Mauerfuß|Pours boiling pitch on enemies at the foot of the wall every 12 s",
        30, 20, Tech.PECHSIEDEREI, true),
    BALLISTENTURM("Ballistenturm|Ballista Tower", "Turm mit Speerschleuder obenauf: schwere Bolzen, weite Sicht, +300 Leben|Tower topped by a bolt thrower: heavy bolts, long sight, +300 health",
        70, 50, Tech.GESCHUETZBAU, true, true),
    KATAPULTTURM("Katapultturm|Catapult Tower", "Turm mit Steinwerfer obenauf: trifft Gruppen in großer Entfernung, +300 Leben|Tower topped by a rock hurler: strikes distant groups, +300 health",
        100, 70, Tech.WURFMASCHINEN, true, true),
    FALLBEIL("Fallbeil|Drop Blade", "Saust alle 5 s auf den nächsten Feind davor herab: 24 Schaden|Drops on the nearest enemy in front every 5 s: 24 damage",
        28, 15, Tech.FALLENBAU, false),
    PFEILSCHLITZ("Pfeilschlitz|Arrow Slit", "Schießt von selbst bis 4 Felder weit: 8 Schaden alle 1,5 s|Shoots by itself up to 4 tiles: 8 damage every 1.5 s",
        24, 15, Tech.PFAHLBAU, false),
    PFLOECKE("Pflöcke|Stakes", "Angespitzte Pflöcke unter Wasser: 7 Schaden je Sekunde für jeden, der hindurchwatet|Sharpened stakes under water: 7 damage per second to everyone wading through",
        10, 0, null, false),
    KROKODIL("Krokodil|Crocodile", "Heißt Schnuffi. Beißt alle 6 s zu: 26 Schaden und 1,2 s Schreck|Is called Snuggles. Bites every 6 s: 26 damage and a 1.2 s fright",
        10, 45, null, false);

    /** Was in einen Burggraben gehört. */
    val moat: Boolean get() = this == PFLOECKE || this == KROKODIL
    /** Was in eine Felsnische passt. In der Nische hockt ein Wichtel und bedient alles selbst. */
    val niche: Boolean get() = this == STACHELN || this == PECHNASE || this == FALLBEIL || this == PFEILSCHLITZ

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Womit ein Angreifer gegen Mauern zieht. */
enum class SiegeGear(private val labelRaw: String, val speed: Float) {
    LEITER("Sturmleiter|Scaling Ladder", 0.95f), RAMME("Rammbock|Battering Ram", 0.75f), TURM("Belagerungsturm|Siege Tower", 0.6f);
    val label: String get() = bi(labelRaw)
}

object Walls {
    /** So nah muss ein Feind sein, damit die Mauer besetzt wird. */
    const val ALARM = 12f
    /** Höchstens dieser Anteil der Nahkämpfer steigt mit hinauf. */
    const val MELEE_SHARE = 3
    const val STONE_RANGE = 3f
    const val HURDE_COVER = 0.6f
    const val TOWER_HP = 300f
    /** Ab so vielen Mauerfeldern bringen Angreifer Belagerungsgerät mit. */
    const val SIEGE_FROM = 4
    const val LADDER_TIME = 2.5f
    const val LADDER_STAYS = 20f
    /** Belagerungsturm für den eigenen Feldzug. */
    const val TOWER_BASALT = 80
    const val TOWER_GOLD = 40
    const val TOWER_SHIELD = 400f
}

internal fun Game.isWall(i: Int): Boolean {
    val b = building.getOrElse(i) { -1 }
    if (b < 0) return false
    val e = BuildingType.entries[b].engine
    return e == Engine.WALL || e == Engine.GATEHOUSE
}
fun Game.wallCount(): Int = building.indices.count { isWall(it) }
fun Game.wallPart(i: Int): WallPart? = wallParts.getOrElse(i) { 0 }.takeIf { it > 0 }?.let { WallPart.entries.getOrNull(it - 1) }?.takeIf { partFits(i, it) }
/** Passt der Anbau an diesen Untergrund: Mauer, Graben oder Nische? */
fun Game.partFits(i: Int, p: WallPart): Boolean = when {
    isWall(i) -> !p.moat
    isMoat(i) -> p.moat
    else -> isNiche(i) && p.niche
}
/** Steht hier jemand oben? */
fun Game.manned(i: Int): Boolean = creatures.any { it.post == i && it.posted && it.fighting }
/** Ein angedockter Turm oder eine stehende Leiter macht das Feld für Angreifer überwindbar. */
internal fun Game.bridged(i: Int): Boolean = ladders.containsKey(i) || heroes.any { it.docked == i }

/** Zusammenhängende Mauer oder zusammenhängender Graben, zu dem [i] gehört (auch schräg). */
fun Game.wallRun(i: Int): List<Int> {
    if (isNiche(i)) return listOf(i)
    val moat = isMoat(i)
    if (!isWall(i) && !moat) return emptyList()
    val seen = linkedSetOf(i); val queue = ArrayDeque(listOf(i))
    while (queue.isNotEmpty()) {
        val c = queue.removeFirst()
        for (dy in -1..1) for (dx in -1..1) {
            val x = c % W + dx; val y = c / W + dy
            if (inside(x, y) && (if (moat) isMoat(idx(x, y)) else isWall(idx(x, y))) && seen.add(idx(x, y))) queue += idx(x, y)
        }
    }
    return seen.toList()
}

fun Game.wallPartCost(p: WallPart): Pair<Int, Int> {
    val f = if (faction.wallStyle == WallStyle.HOLZ) 0.7f else 1f
    return (p.basalt * f).toInt() to (p.gold * f).toInt()
}

fun Game.wallPartProblem(i: Int, p: WallPart): String? {
    if (!isWall(i) && !isMoat(i) && !isNiche(i)) return tr("Anbauten gehören an Mauern und Torhäuser, in Gräben oder Nischen.", "Fittings belong on walls and gatehouses, in moats or niches.")
    if (!partFits(i, p)) return tr("${p.label} passt hier nicht hin.", "${p.label} does not fit here.")
    if (wallPart(i) == p) return tr("Schon angebracht.", "Already fitted.")
    if (p.tower && BuildingType.entries[building[i]].engine == Engine.GATEHOUSE) return tr("Auf ein Torhaus passt kein Turm.", "No tower fits on a gatehouse.")
    p.requires?.let { if (!has(it)) return tr("Braucht Forschung: ${it.label}.", "Needs research: ${it.label}.") }
    val (b, g) = wallPartCost(p)
    if (basalt < b || gold < g) return tr("Braucht $b Basalt und $g Gold.", "Needs $b basalt and $g gold.")
    return null
}

/** Bringt einen Anbau an; ein vorhandener wird ersetzt. */
fun Game.mountWallPart(i: Int, p: WallPart): String? {
    wallPartProblem(i, p)?.let { return it }
    val (b, g) = wallPartCost(p)
    basalt -= b; gold -= g
    val before = structureMax(i)
    wallParts[i] = p.ordinal + 1
    if (building[i] >= 0) structureHp[i] = (structureHp[i] + structureMax(i) - before).coerceIn(1f, structureMax(i))
    wallCd[i] = 0f
    mapVersion++; buildEvents++
    return null
}

/** Derselbe Anbau auf der ganzen Mauer, solange der Vorrat reicht. Gibt die Zahl der Felder zurück. */
fun Game.mountWallRun(i: Int, p: WallPart): Pair<Int, String?> {
    var n = 0; var last: String? = null
    for (k in wallRun(i)) if (wallPart(k) == null) { val e = mountWallPart(k, p); if (e == null) n++ else { last = e; if (basalt < wallPartCost(p).first || gold < wallPartCost(p).second) break } }
    return n to (if (n == 0) last ?: tr("Alle Felder tragen schon etwas.", "Every tile already carries something.") else null)
}

// ---------------------------------------------------------------- Besatzung

/** Verteilt freie Kreaturen auf die Mauern nahe am Feind. Einmal je Sekunde. */
internal fun Game.updateGarrison(dt: Float) {
    if (ladders.isNotEmpty()) { ladders.replaceAll { _, t -> t - dt }; ladders.values.removeAll { it <= 0f } }
    garrisonTimer -= dt
    if (garrisonTimer > 0f) return
    garrisonTimer = 1f
    fun release(c: Creature) { if (c.post >= 0) { c.post = -1; c.posted = false; c.path = emptyList() } }
    val near = if (!autoMan || heroes.isEmpty()) emptyList() else building.indices.filter { isWall(it) && !bridged(it) }
        .map { i -> i to heroes.minOf { dist(it.x, it.y, i % W + 0.5f, i / W + 0.5f) } }
        .filter { it.second <= Walls.ALARM }
        .sortedBy { it.second - (if (wallPart(it.first)?.crew == true) 4f else 0f) }.map { it.first }
    if (near.isEmpty()) { creatures.forEach(::release); return }
    val open = near.toHashSet()
    for (c in creatures) if (c.post >= 0) { if (!c.fighting || c.post !in open || (battalionOf(c)?.duty == Duty.ANGRIFF && wallPart(c.post)?.crew != true) || !open.remove(c.post)) release(c) }
    val free = creatures.filter { it.fighting && it.post < 0 && !it.isHerald && it.stats.role != Role.STUETZE }.toMutableList()
    val melee = creatures.filter { it.fighting && !it.isHerald && it.stats.range < 2.2f }
    var meleeLeft = melee.size / Walls.MELEE_SHARE - melee.count { it.post >= 0 }
    for (i in near) {
        if (i !in open || free.isEmpty()) continue
        val x = i % W + 0.5f; val y = i / W + 0.5f
        // Angriffs-Bataillone steigen nur an Geschütze und Pechnasen, und auch das nur, wenn sonst niemand da ist.
        val crew = wallPart(i)?.crew == true
        val c = free.filter { (it.stats.range >= 2.2f || meleeLeft > 0) && (crew || battalionOf(it)?.duty != Duty.ANGRIFF) }
            .minByOrNull { dist(it.x, it.y, x, y) + (if (it.stats.range < 2.2f) 20f else 0f) - (when (battalionOf(it)?.duty) { Duty.VERTEIDIGUNG -> 10f; Duty.ANGRIFF -> -30f; null -> 0f }) } ?: continue
        val from = tileOf(c.x, c.y)
        if (from != i && bfsPath(from, i).isEmpty()) continue
        free -= c
        if (c.stats.range < 2.2f) meleeLeft--
        c.post = i; c.posted = false; c.path = emptyList(); c.repath = 0f
    }
}

/** Zug einer Kreatur mit Posten. true: erledigt. */
internal fun Game.manWall(c: Creature, dt: Float): Boolean {
    val i = c.post
    if (!isWall(i)) { c.post = -1; c.posted = false; return false }
    val x = i % W + 0.5f; val y = i / W + 0.5f
    if (!c.posted) {
        // Unterwegs angegriffen: erst wehren.
        if (heroes.any { it.docked < 0 && dist(it.x, it.y, c.x, c.y) < 1f }) return false
        if (dist(c.x, c.y, x, y) < 0.35f) { c.posted = true; c.x = x; c.y = y; c.path = emptyList() }
        else {
            if (c.path.isEmpty() || c.path.last() != i) c.path = bfsPath(tileOf(c.x, c.y), i, ferryFree(c)).ifEmpty { listOf(i) }
            if (moveAlong(c.path.first(), c.speed * 1.2f, dt, c.x, c.y) { nx, ny -> if (nx != c.x) c.facing = if (nx > c.x) 1f else -1f; c.x = nx; c.y = ny }) c.path = c.path.drop(1)
            return true
        }
    }
    c.x = x; c.y = y; c.onWall = true
    val thrower = c.stats.range < 2.2f
    val reach = if (thrower) max(c.range, Walls.STONE_RANGE) else c.range
    val t = heroes.filter { dist(it.x, it.y, x, y) <= reach }.minByOrNull { it.hp } ?: return true
    c.facing = if (t.x >= c.x) 1f else -1f
    if (c.cooldown > 0f) return true
    c.cooldown = c.stats.cooldown * (if (thrower) 1.6f else 1f)
    c.attackAnim = 0.25f
    val banner = building.indices.any { wallPart(it) == WallPart.BANNER && dist(it % W + 0.5f, it / W + 0.5f, x, y) <= 3f }
    val stone = thrower && dist(t.x, t.y, x, y) > c.range
    if (stone) effects += Effect(EffectKind.HIT, x, y - 0.4f, t.x, t.y, 0xFFB0A898.toInt(), 0.3f, missile = Missile.STEIN)
    val force = c.attack * hitMight(c) * (if (stone) 0.5f else powerMight(c, t)) * (if (banner) 1.15f else 1f)
    strikeHero(t, force, if (stone) DamageType.HIEB else c.damageType, c)
    if (!stone) powerStrike(c, t, force)
    return true
}

/** Die Mauer bricht: Wer oben stand, fällt. */
internal fun Game.wallFalls(i: Int) {
    wallParts[i] = 0
    ladders.remove(i)
    for (h in heroes) if (h.docked == i) h.docked = -1
    for (c in creatures) if (c.post == i) {
        val fell = c.posted
        c.post = -1; c.posted = false; c.cooldown = 1.5f
        if (fell) { effects += Effect(EffectKind.TEXT, c.x, c.y - 1f, 0f, 0f, 0xFFFF9060.toInt(), 1.2f, 0f, tr("Aaah!", "Aaah!")); damageCreature(c, 12f, DamageType.HIEB, null) }
    }
}

// ---------------------------------------------------------------- Anbauten

/** Wirkung des Anbaus auf Mauerfeld [i]; [mult] ist Ausbau mal Forschung. Alle 0,25 s. */
internal fun Game.wallPartActs(i: Int, span: Float, mult: Float, fire: Boolean) {
    val style = faction.wallStyle
    if (style == WallStyle.LEBEND && structureHp[i] > 0f) structureHp[i] = min(structureMax(i), structureHp[i] + 3f * span)
    val p = wallPart(i) ?: return
    val x = i % W + 0.5f; val y = i / W + 0.5f
    wallCd[i] -= span
    fun hit(h: Hero, dmg: Float, type: DamageType) {
        if (style == WallStyle.KNOCHEN) h.healBlock = max(h.healBlock, 3f)
        if (style == WallStyle.GLUT) h.burn = max(h.burn, 2f)
        hurtHero(h, dmg, type)
    }
    when (p) {
        WallPart.HURDE -> {}
        WallPart.STACHELN -> if (wallCd[i] <= 0f) {
            val foes = heroes.filter { it.docked < 0 && dist(it.x, it.y, x, y) <= 1.3f }.ifEmpty { return }
            wallCd[i] = 1f
            foes.forEach { blaming(Fatality.AUFGESPIESST) { hurtHero(it, 4f * mult, DamageType.STICH) } }
        }
        WallPart.BANNER -> for (c in creatures) if (c.posted && c.fighting && dist(c.x, c.y, x, y) <= 3f) c.hp = min(c.maxHp, c.hp + 1.5f * span)
        WallPart.PECHNASE -> if (wallCd[i] <= 0f && (isNiche(i) || manned(i))) {
            val foes = heroes.filter { dist(it.x, it.y, x, y) <= 1.8f }.ifEmpty { return }
            wallCd[i] = 12f
            effects += Effect(EffectKind.SPELL, x, y, 0f, 0f, if (fire) 0xFFFF6020.toInt() else 0xFF3A2418.toInt(), 0.8f, 1.8f)
            foes.forEach { it.slow = max(it.slow, 3f); if (fire) it.burn = max(it.burn, 4f); blaming(Fatality.BRATHUHN) { hit(it, 16f * mult * (if (fire) 1.6f else 1f), DamageType.FEUER) } }
        }
        WallPart.FALLBEIL -> if (wallCd[i] <= 0f) {
            val h = heroes.filter { it.docked < 0 && dist(it.x, it.y, x, y) <= 1.4f }.minByOrNull { dist(it.x, it.y, x, y) } ?: return
            wallCd[i] = 5f
            effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFFD0D4DC.toInt(), 0.35f, 0.7f)
            blaming(Fatality.KOPFLOS) { hit(h, 24f * mult, DamageType.HIEB) }
        }
        WallPart.PFEILSCHLITZ -> if (wallCd[i] <= 0f) {
            val h = heroes.filter { dist(it.x, it.y, x, y) <= 4f }.minByOrNull { dist(it.x, it.y, x, y) } ?: return
            wallCd[i] = 1.5f
            effects += Effect(EffectKind.HIT, x, y, h.x, h.y, if (fire) 0xFFFF8030.toInt() else 0xFFE8DCC2.toInt(), 0.2f)
            blaming(Fatality.NADELKISSEN) { hit(h, 8f * mult * (if (fire) 1.25f else 1f), if (fire) DamageType.FEUER else DamageType.STICH) }
        }
        WallPart.PFLOECKE, WallPart.KROKODIL -> {}
        WallPart.BALLISTENTURM -> if (wallCd[i] <= 0f && manned(i)) {
            val h = heroes.filter { dist(it.x, it.y, x, y) <= 7.5f }.maxByOrNull { it.hp } ?: return
            wallCd[i] = if (style == WallStyle.MECHANIK) 1.7f else 2.2f
            effects += Effect(EffectKind.HIT, x, y - 0.8f, h.x, h.y, if (fire) 0xFFFF8030.toInt() else style.accent, 0.3f)
            blaming(Fatality.ANGENAGELT) { hit(h, 24f * mult * (if (fire) 1.25f else 1f), if (fire) DamageType.FEUER else DamageType.STICH) }
        }
        WallPart.KATAPULTTURM -> if (wallCd[i] <= 0f && manned(i)) {
            val h = heroes.filter { dist(it.x, it.y, x, y) in 2.5f..9.5f }.maxByOrNull { o -> heroes.count { dist(it.x, it.y, o.x, o.y) < 1.4f } } ?: return
            wallCd[i] = if (style == WallStyle.MECHANIK) 3f else 4f
            effects += Effect(EffectKind.HIT, x, y - 0.8f, h.x, h.y, style.accent, 0.45f, missile = Missile.STEIN)
            effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFF8E7660.toInt(), 0.5f, 1.4f)
            for (o in heroes.toList()) if (dist(o.x, o.y, h.x, h.y) < 1.4f) { o.stun = max(o.stun, 0.4f); blaming(Fatality.KEGELN) { hit(o, 18f * mult, DamageType.WUCHT) } }
        }
    }
}

// ---------------------------------------------------------------- Belagerungsgerät

/** Was die Welle [wave] gegen [walls] Mauerfelder mitbringt. */
internal fun siegeTrain(wave: Int, walls: Int): List<SiegeGear> = if (walls < Walls.SIEGE_FROM) emptyList() else buildList {
    if (wave >= 1) repeat(1 + wave / 3) { add(SiegeGear.LEITER) }
    if (wave >= 2) add(SiegeGear.RAMME)
    if (wave >= 3) repeat(if (wave >= 6) 2 else 1) { add(SiegeGear.TURM) }
}

/** Gibt einem frisch angekommenen Angreifer eine Leiter oder schickt Ramme und Turm mit ihm los. */
internal fun Game.equipSiege(h: Hero, train: MutableList<SiegeGear>, style: Faction, hpMult: Float) {
    h.siegeStyle = style
    if (h.type == HeroType.KNAPPE && train.remove(SiegeGear.LEITER)) { h.gear = SiegeGear.LEITER; return }
    val big = train.firstOrNull { it != SiegeGear.LEITER } ?: return
    if (heroes.size < 2) return
    train.remove(big)
    heroes += siegeEngine(big, h.x, h.y, style, hpMult).also { it.npc = h.npc; it.band = h.band; it.stair = h.stair }
}

internal fun siegeEngine(gear: SiegeGear, x: Float, y: Float, style: Faction, hpMult: Float): Hero = Hero(HeroType.SCHILDRITTER, x, y).also {
    it.gear = gear; it.siegeStyle = style
    it.maxHp = (if (gear == SiegeGear.TURM) 260f else 180f) * hpMult; it.hp = it.maxHp
}

/** Nächste intakte, noch nicht überbrückte Mauer in Griffweite. */
private fun Game.wallAt(h: Hero, reach: Float, gates: Boolean): Int = building.indices
    .filter { isWall(it) && !bridged(it) && (gates || BuildingType.entries[building[it]].engine == Engine.WALL) && dist(it % W + 0.5f, it / W + 0.5f, h.x, h.y) <= reach }
    .minByOrNull { dist(it % W + 0.5f, it / W + 0.5f, h.x, h.y) } ?: -1

/** Zug eines Angreifers mit Gerät. true: Er bleibt, wo er ist. */
internal fun Game.siegeStep(h: Hero, dt: Float): Boolean {
    when (h.gear ?: return false) {
        SiegeGear.LEITER -> {
            val w = wallAt(h, 1.6f, gates = false)
            if (w < 0) { h.climb = 0f; return false }
            h.climb += dt
            if (h.climb < Walls.LADDER_TIME) return true
            h.climb = 0f
            val push = (if (manned(w)) 0.45f else 0f) + (if (wallPart(w) == WallPart.STACHELN) 0.25f else 0f)
            if (rng.nextFloat() < push) {
                h.stun = 3f
                effects += Effect(EffectKind.TEXT, h.x, h.y - 1f, 0f, 0f, 0xFFFFD040.toInt(), 1.4f, 0f, tr("Leiter umgeworfen!", "Ladder toppled!"))
                blaming(Fatality.ABSTURZ) { hurtHero(h, 14f, DamageType.WUCHT) }
                return true
            }
            h.gear = null
            ladders[w] = Walls.LADDER_STAYS
            topple(w)
            log(tr("Eine Leiter steht an der Mauer!", "A ladder stands against the wall!"))
            return true
        }
        SiegeGear.RAMME -> {
            val w = wallAt(h, 1.6f, gates = true)
            if (w < 0) return false
            h.facing = if (w % W + 0.5f >= h.x) 1f else -1f
            if (h.cooldown <= 0f) {
                h.cooldown = 2.5f; h.attackAnim = 0.3f
                effects += Effect(EffectKind.IMPACT, w % W + 0.5f, w / W + 0.5f, 0f, 0f, 0xFFC8A070.toInt(), 0.4f, 0.8f)
                damageStructure(w, 120f, h)
            }
            return true
        }
        SiegeGear.TURM -> {
            if (h.docked >= 0) { if (isWall(h.docked)) return true; h.docked = -1 }
            val w = wallAt(h, 1.6f, gates = false)
            if (w < 0) return false
            h.docked = w
            topple(w)
            // Drei Mann stürmen über die Brücke auf die andere Seite.
            val ox = (2 * (w % W + 0.5f) - h.x); val oy = (2 * (w / W + 0.5f) - h.y)
            val ok = inside(ox.toInt(), oy.toInt()) && walkable(ox.toInt(), oy.toInt())
            repeat(3) { k ->
                heroes += Hero(HeroType.KNAPPE, (if (ok) ox else w % W + 0.5f) + (k - 1) * 0.2f, if (ok) oy else w / W + 0.5f).also {
                    it.npc = h.npc; it.band = h.band; it.stair = h.stair; it.maxHp *= h.maxHp / 260f; it.hp = it.maxHp
                }
            }
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.6f, 0f, 0f, 0xFFFF6050.toInt(), 1.8f, 0f, tr("Brücke runter!", "Bridge down!"))
            log(tr("${h.siegeStyle.siegeTowerName}: Die Brücke fällt auf deine Mauer!", "${h.siegeStyle.siegeTowerName}: the bridge drops onto your wall!"))
            return true
        }
    }
}

/** Die Angreifer kommen oben an: Wer dort stand, wird hinuntergestoßen. */
private fun Game.topple(w: Int) {
    for (c in creatures) if (c.post == w) { val up = c.posted; c.post = -1; c.posted = false; if (up) damageCreature(c, 10f, DamageType.HIEB, null) }
}

// ---------------------------------------------------------------- Eigener Belagerungsturm

fun Game.siegeTowerProblem(): String? =
    if (basalt < Walls.TOWER_BASALT || gold < Walls.TOWER_GOLD) tr("${faction.siegeTowerName} kostet ${Walls.TOWER_BASALT} Basalt und ${Walls.TOWER_GOLD} Gold.", "${faction.siegeTowerName} costs ${Walls.TOWER_BASALT} basalt and ${Walls.TOWER_GOLD} gold.") else null

/** Gibt dem laufenden Feldzug einen Belagerungsturm mit: Er fängt Treffer ab und verstärkt den Schlag auf den Herzstein. */
fun Game.addSiegeTower(): String? {
    val r = sortie ?: return tr("Kein Feldzug unterwegs.", "No campaign under way.")
    if (r.tower > 0f) return tr("Der Turm rollt schon mit.", "The tower is already rolling along.")
    siegeTowerProblem()?.let { return it }
    basalt -= Walls.TOWER_BASALT; gold -= Walls.TOWER_GOLD
    r.tower = Walls.TOWER_SHIELD
    return null
}
