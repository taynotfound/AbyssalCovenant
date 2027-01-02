package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * Übungen eines Bataillons. Welche eines beherrscht, folgt aus der Sage seiner Kreaturen (siehe [Power.drill] und
 * [Body.drills]): die erste ab 3 Einheiten, die zweite ab 6, „Unerschütterlich“ nur voll besetzt.
 * [duration] 0 heißt: wirkt sofort.
 */
enum class BattalionAbility(
    private val labelRaw: String,
    private val infoRaw: String,
    val duration: Float,
    val cooldown: Float,
    val color: Int,
) {
    SCHILDWALL("Schilde hoch|Shields Up", "10 s lang −40 % Schaden, aber 40 % langsamer.|For 10 s −40 % damage taken, but 40 % slower.", 10f, 40f, 0xFF80B0FF.toInt()),
    STURMANGRIFF("Sturmangriff|Charge", "6 s lang +60 % Tempo und +30 % Schaden.|For 6 s +60 % speed and +30 % damage.", 6f, 45f, 0xFFFF7040.toInt()),
    SALVE("Salve|Volley", "Jede Einheit feuert sofort einen Schuss mit anderthalbfacher Wucht.|Every unit fires one shot at once with one and a half times the force.", 0f, 30f, 0xFFFFE080.toInt()),
    SCHNELLFEUER("Schnellfeuer|Rapid Fire", "10 s lang schießen alle ein Drittel schneller.|For 10 s everyone shoots a third faster.", 10f, 50f, 0xFFFFB040.toInt()),
    SAMMELN("Sammeln|Rally", "Alle Einheiten des Bataillons und ihre Nachbarn heilen 25 % ihres Lebens.|All units of the battalion and their neighbours heal 25 % of their health.", 0f, 45f, 0xFF60E080.toInt()),
    KRIEGSTROMMEL("Kriegstrommel|War Drum", "10 s lang schlagen alle Kreaturen nahe dem Bataillon 15 % härter.|For 10 s all creatures near the battalion strike 15 % harder.", 10f, 50f, 0xFFE06060.toInt()),
    BOMBARDEMENT("Bombardement|Bombardment", "Jede Einheit beschießt den nächsten Helden und alles um ihn herum.|Every unit shells the nearest hero and everything around him.", 0f, 40f, 0xFFFFA040.toInt()),
    STELLUNG("Stellung beziehen|Dig In", "12 s lang stehen sie still und schlagen 40 % härter.|For 12 s they stand still and strike 40 % harder.", 12f, 50f, 0xFFC0A080.toInt()),
    GIFTWOLKE("Giftwolke|Poison Cloud", "Vergiftet alle Helden in der Nähe; ihre Wunden schließen sich 6 s lang nicht.|Poisons all heroes nearby; their wounds do not close for 6 s.", 0f, 40f, 0xFF80D040.toInt()),
    FLAMMENWAND("Flammenwand|Wall of Flame", "Setzt alle Helden in der Nähe 2 s lang in Brand.|Sets all heroes nearby on fire for 2 s.", 0f, 45f, 0xFFFF6020.toInt()),
    EISSTURM("Eissturm|Ice Storm", "Friert alle Helden in der Nähe kurz ein und bremst sie 5 s lang.|Briefly freezes all heroes nearby and slows them for 5 s.", 0f, 45f, 0xFFA0E0FF.toInt()),
    SCHRECKENSRUF("Schreckensruf|Dread Call", "Alle Helden in der Nähe irren 2 s lang umher und schlagen danach schwächer zu.|All heroes nearby wander about for 2 s and strike weaker afterwards.", 0f, 50f, 0xFFB080E0.toInt()),
    BLUTMAHL("Blutmahl|Blood Feast", "Jede Einheit beißt zu und heilt ein Fünftel ihres Lebens.|Every unit bites and heals a fifth of its health.", 0f, 45f, 0xFFD03050.toInt()),
    VERSTEINERN("Zu Stein|Turn to Stone", "6 s lang stehen sie wie Fels und nehmen nur ein Drittel des Schadens.|For 6 s they stand like rock and take only a third of the damage.", 6f, 45f, 0xFFB0B0A0.toInt()),
    SCHATTENSCHRITT("Schattenschritt|Shadow Step", "6 s lang geht jeder zweite Angriff ins Leere.|For 6 s every second attack misses.", 6f, 45f, 0xFF8070C0.toInt()),
    KLINGENSTURM("Klingensturm|Blade Storm", "Jede Einheit trifft alle Helden in Reichweite auf einmal.|Every unit hits all heroes in range at once.", 0f, 40f, 0xFFE0E8FF.toInt()),
    UNERSCHUETTERLICH("Unerschütterlich|Unbreakable", "Nur volle Bataillone: 8 s lang fällt keine Einheit.|Full battalions only: for 8 s no unit falls.", 8f, 75f, 0xFFFFFFFF.toInt());

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val instant: Boolean get() = duration <= 0f
}

/** Auftrag eines Bataillons, vom Spieler umgeschaltet. */
enum class Duty(private val labelRaw: String, private val infoRaw: String) {
    ANGRIFF("Angriffs-Bataillon|Attack Battalion",
        "Geht dem Feind entgegen, +10 % Schaden. Steigt nur auf Mauern, wenn ein Geschütz sonst leer bliebe. Bekommt nach den Helden zuerst Reittiere.|Goes to meet the enemy, +10 % damage. Climbs walls only when an engine would otherwise stand empty. First in line for mounts after the heroes."),
    VERTEIDIGUNG("Verteidigungs-Bataillon|Defence Battalion",
        "Bleibt beim Herzstein, besetzt zuerst die Mauern und nimmt dort 10 % weniger Schaden.|Stays near the Heartstone, is first to man the walls and takes 10 % less damage there.");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    companion object {
        /** So weit vom Herzstein kämpft ein Verteidigungs-Bataillon. */
        const val HOLD = 12f
        /** So nahe darf ihm ein Feind auch draußen nicht kommen. */
        const val ALERT = 6f
    }
}

/**
 * Ein Bataillon: ab [MIN] Einheiten des gleichen Typs schließen sie sich zusammen, mit [MAX] ist es voll.
 * Es kämpft in Formation (weniger Schaden, mehr Wucht, je stärker es ist), sammelt sich um seinen
 * Bannerträger, nimmt gemeinsame Ziele und hat eigene Fähigkeiten.
 */
class Battalion(val number: Int, val body: Body) {
    companion object {
        const val MIN = 3
        const val MAX = 9
        /** So nah müssen zwei weitere Kameraden stehen, damit die Formation hält. */
        const val FORMATION = 3f
    }

    val members = mutableListOf<Int>()
    /** Fähigkeiten setzt das Bataillon von selbst ein, sobald Helden nahe sind. */
    var auto = true
    /** Angriff oder Verteidigung; ohne Zutun greifen Frontkämpfer an, alle anderen verteidigen. */
    var duty = if (body.stats.role == Role.FRONT) Duty.ANGRIFF else Duty.VERTEIDIGUNG
    /** Aufstellung (siehe [Formation]); mit [autoFormation] wählt der Bannerträger je nach Feind selbst. */
    var formation = Formation.known(body).let { k -> Formation.signature(body.faction).takeIf { it in k } ?: k.last() }
    var autoFormation = true
    internal var formationTimer = 0f
    /** Blickrichtung der Reihe. */
    var dirX = 1f; var dirY = 0f
    val active = mutableMapOf<BattalionAbility, Float>()
    val cooldowns = mutableMapOf<BattalionAbility, Float>()
    /** Das gemeinsame Ziel, vom Bannerträger gewählt. */
    @Transient var target: Hero? = null
    /** Helden, die das Bataillon erschlagen hat. */
    var kills = 0

    val size: Int get() = members.size
    val full: Boolean get() = size >= MAX
    val role: Role get() = body.stats.role

    val name: String
        get() = tr("$number. Bataillon · ${body.label}", "${ordinal(number)} Battalion · ${body.label}") +
            (honour?.let { " – $it" } ?: "")

    /** Ehrentitel nach vielen erschlagenen Helden. */
    val honour: String?
        get() = when {
            kills >= 100 -> tr("die Unsterblichen", "the Immortals")
            kills >= 50 -> tr("die Eisernen", "the Iron Ones")
            kills >= 20 -> tr("die Bewährten", "the Proven")
            else -> null
        }

    /** Formation: weniger Schaden und mehr Wucht, je mehr Einheiten mitkämpfen. */
    val guard: Float get() = 1f - 0.02f * size - (if (kills >= 50) 0.05f else 0f)
    val might: Float get() = 1f + 0.015f * size + (if (kills >= 20) 0.05f else 0f)

    val abilities: List<BattalionAbility>
        get() = body.drills.filter { size >= sizeFor(it) }

    /** Ab so vielen Einheiten beherrscht das Bataillon diese Übung. */
    fun sizeFor(a: BattalionAbility): Int = when (body.drills.indexOf(a)) { 0 -> MIN; 1 -> 6; else -> MAX }

    fun ready(a: BattalionAbility) = a in abilities && (cooldowns[a] ?: 0f) <= 0f
    fun isActive(a: BattalionAbility) = (active[a] ?: 0f) > 0f

    fun toJson(): JSONObject = JSONObject().apply {
        put("n", number); put("body", body.name); put("auto", auto); put("duty", duty.name); put("form", formation.name); put("formAuto", autoFormation); put("kills", kills)
        put("m", JSONArray(members))
        put("cd", JSONObject().apply { cooldowns.filterValues { it > 0f }.forEach { (k, v) -> put(k.name, v.toDouble()) } })
    }

    private fun ordinal(n: Int) = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }
}

// =====================================================================
// Bataillone im Spiel
// =====================================================================

/** Kann diese Kreatur in einem Bataillon dienen? */
internal fun Creature.battalionFit(): Boolean =
    !isHerald && !herald && !allied && hybrid == null && mercName == null && craft == null && body.tier in 1..3 && state != CreatureState.FUSION

/**
 * Ordnet die Kreaturen neu: Ungültige Mitglieder gehen, zu kleine Bataillone lösen sich auf,
 * freie Einheiten füllen bestehende Bataillone und bilden ab [Battalion.MIN] neue.
 */
fun Game.regroupBattalions() {
    val byId = creatures.associateBy { it.id }
    for (b in battalions) b.members.retainAll { id -> byId[id]?.let { it.body == b.body && it.battalionFit() } == true }
    val gone = battalions.filter { it.size < Battalion.MIN }
    if (gone.isNotEmpty()) {
        battalions.removeAll(gone)
        gone.forEach { log(tr("${it.name} löst sich auf – zu wenige Einheiten.", "${it.name} disbands – too few units.")) }
    }
    val taken = battalions.flatMap { it.members }.toHashSet()
    val free = creatures.filter { it.battalionFit() && it.id !in taken }.groupBy { it.body }
    for ((body, list) in free) {
        val pool = list.map { it.id }.toMutableList()
        for (b in battalions.filter { it.body == body && !it.full }) {
            while (!b.full && pool.isNotEmpty()) b.members += pool.removeAt(0)
        }
        while (pool.size >= Battalion.MIN) {
            val n = (battalions.maxOfOrNull { it.number } ?: 0) + 1
            val b = Battalion(n, body)
            while (!b.full && pool.isNotEmpty()) b.members += pool.removeAt(0)
            battalions += b
            battalionEvents++
            cards.addLast(Card(tr("Neues Bataillon", "New battalion"),
                tr("${b.size} ${body.label} schließen sich zum ${b.name} zusammen. Sie kämpfen in Formation und haben eigene Fähigkeiten: ${b.abilities.joinToString(", ") { it.label }}. Mit ${Battalion.MAX} Einheiten ist es voll.",
                    "${b.size} ${body.label} join up as the ${b.name}. They fight in formation and have abilities of their own: ${b.abilities.joinToString(", ") { it.label }}. With ${Battalion.MAX} units it is full."),
                CardKind.GOOD, "⚑"))
        }
    }
    battalionIndex.clear()
    for (b in battalions) for (id in b.members) battalionIndex[id] = b
}

fun Game.battalionOf(c: Creature): Battalion? = battalionIndex[c.id]

/** Der Bannerträger: das erste kampfbereite Mitglied. */
fun Game.bannerOf(b: Battalion): Creature? = b.members.firstNotNullOfOrNull { id -> creatures.firstOrNull { it.id == id && it.fighting } }

private fun Game.membersOf(b: Battalion): List<Creature> = b.members.mapNotNull { id -> creatures.firstOrNull { it.id == id } }

/** Steht die Kreatur in Formation, also mit zwei Kameraden in der Nähe? */
private fun Game.inFormation(c: Creature, b: Battalion): Boolean =
    membersOf(b).count { it !== c && it.fighting && dist(it.x, it.y, c.x, c.y) < Battalion.FORMATION } >= 2

/** Faktor auf den Schaden, den eine Kreatur nimmt. */
internal fun Game.battalionGuard(c: Creature, source: Hero? = null): Float {
    val b = battalionOf(c) ?: return 1f
    var f = (if (inFormation(c, b)) b.guard else 1f) * formationGuard(c, source)
    if (b.isActive(BattalionAbility.SCHILDWALL)) f *= 0.6f
    if (b.isActive(BattalionAbility.VERSTEINERN)) f *= 0.33f
    if (b.isActive(BattalionAbility.SCHATTENSCHRITT) && source != null && rng.nextBoolean()) f = 0f
    return f
}

/** Faktor auf den Schaden, den eine Kreatur austeilt (auch die Kriegstrommel benachbarter Bataillone). */
internal fun Game.battalionMight(c: Creature): Float {
    var f = 1f
    battalionOf(c)?.let { b ->
        if (inFormation(c, b)) f *= b.might
        f *= formationOf(c).might
        if (b.isActive(BattalionAbility.STURMANGRIFF)) f *= 1.3f
        if (b.isActive(BattalionAbility.STELLUNG)) f *= 1.4f
    }
    for (o in battalions) {
        if (!o.isActive(BattalionAbility.KRIEGSTROMMEL)) continue
        if (membersOf(o).any { it.fighting && dist(it.x, it.y, c.x, c.y) < 5f }) { f *= 1.15f; break }
    }
    return f
}

internal fun Game.battalionSpeed(c: Creature): Float {
    val b = battalionOf(c) ?: return 1f
    return formationOf(c).pace * when {
        b.isActive(BattalionAbility.STELLUNG) || b.isActive(BattalionAbility.VERSTEINERN) -> 0f
        b.isActive(BattalionAbility.STURMANGRIFF) -> 1.6f
        b.isActive(BattalionAbility.SCHILDWALL) -> 0.6f
        else -> 1f
    }
}

internal fun Game.battalionCooldown(c: Creature): Float =
    if (battalionOf(c)?.isActive(BattalionAbility.SCHNELLFEUER) == true) 0.67f else 1f

/** Unerschütterlich: Die Einheit fällt nicht. */
internal fun Game.battalionUnbreakable(c: Creature): Boolean = battalionOf(c)?.isActive(BattalionAbility.UNERSCHUETTERLICH) == true

/** Erschlagene Helden zählen für den Ehrentitel. */
internal fun Game.battalionKill(c: Creature?) {
    val b = c?.let { battalionOf(it) } ?: return
    val before = b.honour
    b.kills++
    if (b.honour != before) {
        cards.addLast(Card(tr("Ehrentitel", "Battle honour"),
            tr("${b.name}: ${b.kills} Helden erschlagen. Formation und Wucht wachsen.", "${b.name}: ${b.kills} heroes slain. Formation and force grow."), CardKind.GOOD, "⚑"))
    }
}

/** Auftrag Angriff: mehr Wucht. */
internal fun Game.dutyMight(c: Creature): Float = if (battalionOf(c)?.duty == Duty.ANGRIFF) 1.1f else 1f

/** Auftrag Verteidigung: weniger Schaden nahe am Herzstein. */
internal fun Game.dutyGuard(c: Creature): Float =
    if (battalionOf(c)?.duty == Duty.VERTEIDIGUNG && dist(c.x, c.y, heartX + 0.5f, heartY + 0.5f) <= Duty.HOLD) 0.9f else 1f

/** Ein Verteidigungs-Bataillon wartet am Herzstein, bis der Feind nahe genug ist. true: Zug erledigt. */
internal fun Game.holdPost(c: Creature, dt: Float): Boolean {
    val guard = battalionOf(c)?.duty == Duty.VERTEIDIGUNG
    // Der Feind ist noch draußen vor dem Tor: Die Truppe wartet an ihrem Platz, statt ihm entgegenzulaufen.
    val outside = heroes.isNotEmpty() && heroes.all(::beyondGate)
    if (heroes.isEmpty() || !guard && !holdLine && !outside || patience.gone || c.isHerald && !herald.auto) return false
    val place = linePlace(c); val hx = place % W + 0.5f; val hy = place / W + 0.5f
    // Am Herzstein hilft jeder, egal wo er wartet.
    if (heroes.any { dist(it.x, it.y, heartX + 0.5f, heartY + 0.5f) <= Duty.HOLD || !guard && dist(it.x, it.y, hx, hy) <= RALLY_ALERT || dist(it.x, it.y, c.x, c.y) <= maxOf(Duty.ALERT, c.range) }) {
        // Auch aus der Stellung heraus stürmt der Hauptheld nicht als Erster los.
        if (!c.isHerald || !staysBehind(c)) return false
        c.path = emptyList(); return true
    }
    if (dist(c.x, c.y, hx, hy) > 4f) {
        c.repath -= dt
        if (c.repath <= 0f || c.path.isEmpty()) { c.repath = 1f; c.path = bfsPath(tileOf(c.x, c.y), sail = ferryFree(c), to = place) }
        if (c.path.isNotEmpty() && moveAlong(c.path.first(), c.speed, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) c.path = c.path.drop(1)
    } else c.path = emptyList()
    return true
}

/** Das gemeinsame Ziel: Mitglieder in Reichweite nehmen es statt eines eigenen. */
internal fun Game.battalionTarget(c: Creature, mine: Hero): Hero {
    val b = battalionOf(c) ?: return mine
    val t = b.target?.takeIf { it in heroes } ?: return mine
    return if (dist(t.x, t.y, c.x, c.y) <= c.range + 2.5f) t else mine
}

/** Außerhalb der Kämpfe sammeln sich die Mitglieder um den Bannerträger. Gibt das Ziel zurück oder −1. */
internal fun Game.battalionRallyPoint(c: Creature): Int {
    val b = battalionOf(c) ?: return -1
    val banner = bannerOf(b) ?: return -1
    if (banner === c || dist(banner.x, banner.y, c.x, c.y) < 2.2f) return -1
    return tileOf(banner.x, banner.y)
}

/** Eine Fähigkeit einsetzen (aus dem Menü oder automatisch). */
fun Game.useBattalionAbility(b: Battalion, a: BattalionAbility): String? {
    if (a !in b.abilities) return tr("Dieses Bataillon beherrscht ${a.label} nicht.", "This battalion does not know ${a.label}.")
    if (!b.ready(a)) return tr("${a.label} lädt noch (${(b.cooldowns[a] ?: 0f).toInt()} s).", "${a.label} is still recharging (${(b.cooldowns[a] ?: 0f).toInt()} s).")
    val ms = membersOf(b).filter { it.fighting }
    if (ms.isEmpty()) return tr("Niemand aus dem Bataillon ist kampfbereit.", "No one in the battalion is ready to fight.")
    b.cooldowns[a] = a.cooldown
    fun close(r: Float) = heroes.toList().filter { h -> ms.any { dist(it.x, it.y, h.x, h.y) <= r } }
    fun bite(m: Creature, force: Float, all: Boolean) {
        val reach = heroes.filter { dist(it.x, it.y, m.x, m.y) <= m.range + 0.8f }.sortedBy { it.hp }
        for (h in if (all) reach else reach.take(1)) strikeHero(h, m.attack * force, m.damageType, m)
    }
    when (a) {
        BattalionAbility.GIFTWOLKE -> for (h in close(3f)) { h.poison = max(h.poison, 6f); h.venom = max(h.venom, ms.maxOf { it.attack } * 0.4f); h.healBlock = max(h.healBlock, 6f) }
        BattalionAbility.FLAMMENWAND -> for (h in close(3f)) { h.burn = max(h.burn, 2f); h.burnTick = 0f }
        BattalionAbility.EISSTURM -> for (h in close(3.5f)) { h.slow = max(h.slow, 5f); h.chill = Reaction.CHILL; if (!h.boss && h.gear == null) h.stun = max(h.stun, 0.8f) }
        BattalionAbility.SCHRECKENSRUF -> for (h in close(3f)) { h.cursed = 6f; if (!h.boss && h.gear == null) { h.confused = max(h.confused, 2f); h.wanderTarget = -1 } }
        BattalionAbility.BLUTMAHL -> for (m in ms) { bite(m, 1f, false); m.hp = min(m.maxHp, m.hp + m.maxHp * 0.2f) }
        BattalionAbility.KLINGENSTURM -> for (m in ms) bite(m, 0.8f, true)
        BattalionAbility.SALVE -> for (m in ms) {
            heroes.filter { dist(it.x, it.y, m.x, m.y) <= m.range + 2f }.minByOrNull { dist(it.x, it.y, m.x, m.y) }?.let { h ->
                strikeHero(h, m.attack * 1.5f, m.damageType, m)
            }
        }
        BattalionAbility.SAMMELN -> {
            val near = creatures.filter { o -> o.fighting && ms.any { dist(it.x, it.y, o.x, o.y) < 2.5f } }
            for (o in (ms + near).toSet()) o.hp = min(o.maxHp, o.hp + o.maxHp * 0.25f)
        }
        BattalionAbility.BOMBARDEMENT -> for (m in ms) {
            heroes.minByOrNull { dist(it.x, it.y, m.x, m.y) }?.takeIf { dist(it.x, it.y, m.x, m.y) <= m.range + 4f }?.let { h ->
                effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, a.color, 0.4f, 1.4f)
                heroes.toList().filter { dist(it.x, it.y, h.x, h.y) <= 1.4f }.forEach { strikeHero(it, m.attack * 0.9f, m.damageType, m) }
            }
        }
        else -> b.active[a] = a.duration
    }
    for (m in ms) effects += Effect(EffectKind.SPELL, m.x, m.y, 0f, 0f, a.color, 0.5f, 0.8f)
    battalionEvents++
    log(tr("${b.name}: ${a.label}!", "${b.name}: ${a.label}!"))
    return null
}

/** Jede Spielsekunde: Zeiten, gemeinsames Ziel, automatische Fähigkeiten, hin und wieder neu ordnen. */
internal fun Game.updateBattalions(dt: Float) {
    battalionRegroup -= dt
    if (battalionRegroup <= 0f) { battalionRegroup = 1f; regroupBattalions() }
    for (b in battalions) {
        for (k in b.active.keys.toList()) { b.active[k] = b.active[k]!! - dt; if (b.active[k]!! <= 0f) b.active.remove(k) }
        for (k in b.cooldowns.keys.toList()) b.cooldowns[k] = max(0f, b.cooldowns[k]!! - dt)
        val banner = bannerOf(b)
        b.target = if (banner == null || heroes.isEmpty()) null
            else heroes.filter { dist(it.x, it.y, banner.x, banner.y) <= banner.range + 3f }.minByOrNull { it.hp }
        steerFormation(b, dt)
        if (!b.auto || banner == null || heroes.isEmpty()) continue
        val ms = membersOf(b).filter { it.fighting }
        val near = heroes.count { h -> ms.any { dist(it.x, it.y, h.x, h.y) < 4f } }
        if (near == 0) continue
        val health = ms.sumOf { (it.hp / it.maxHp).toDouble() }.toFloat() / ms.size
        for (a in b.abilities) {
            if (!b.ready(a)) continue
            val want = when (a) {
                BattalionAbility.SCHILDWALL, BattalionAbility.BLUTMAHL, BattalionAbility.SCHATTENSCHRITT -> health < 0.7f
                BattalionAbility.SAMMELN, BattalionAbility.VERSTEINERN -> health < 0.55f
                BattalionAbility.UNERSCHUETTERLICH -> health < 0.35f
                BattalionAbility.STURMANGRIFF, BattalionAbility.STELLUNG -> near >= 2
                else -> true
            }
            if (want) { useBattalionAbility(b, a); break }
        }
    }
}

internal fun Game.readBattalions(a: JSONArray?) {
    battalions.clear()
    if (a == null) return
    for (i in 0 until a.length()) {
        val o = a.getJSONObject(i)
        val body = runCatching { Body.valueOf(o.getString("body")) }.getOrNull() ?: continue
        val b = Battalion(o.optInt("n", i + 1), body)
        b.auto = o.optBoolean("auto", true)
        runCatching { Duty.valueOf(o.optString("duty")) }.getOrNull()?.let { b.duty = it }
        runCatching { Formation.valueOf(o.optString("form")) }.getOrNull()?.takeIf { it in Formation.known(body) }?.let { b.formation = it }
        b.autoFormation = o.optBoolean("formAuto", true)
        b.kills = o.optInt("kills", 0)
        o.optJSONArray("m")?.let { m -> for (k in 0 until m.length()) b.members += m.getInt(k) }
        o.optJSONObject("cd")?.let { cd -> for (k in cd.keys()) runCatching { b.cooldowns[BattalionAbility.valueOf(k)] = cd.getDouble(k).toFloat() } }
        battalions += b
    }
    regroupBattalions()
}
