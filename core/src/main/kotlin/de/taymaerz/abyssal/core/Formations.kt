package de.taymaerz.abyssal.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Formationen eines Bataillons. [front]/[flank]: Faktor auf erlittenen Schaden von vorn bzw. von der Seite und
 * hinten, [shots]: zusätzlicher Faktor gegen Fernkämpfer, [might]: eigener Schaden, [pace]: Tempo,
 * [reach]: so viel weiter schlagen die hinteren Glieder.
 */
enum class Formation(
    private val labelRaw: String, private val infoRaw: String, val roles: Set<Role>,
    val front: Float, val flank: Float, val shots: Float, val might: Float, val pace: Float, val reach: Float = 0f,
) {
    LOSE("Lose|Loose", "Jeder kämpft, wie er will.|Everyone fights as they please.", Role.entries.toSet(), 1f, 1f, 1f, 1f, 1f),
    SCHILDWALL("Schildwall|Shield Wall", "Zwei Glieder, Schild an Schild. Von vorn −30 % Schaden, das vordere Glied deckt das hintere. Langsam.|Two ranks, shield to shield. −30 % damage from the front, the front rank covers the rear. Slow.",
        setOf(Role.FRONT), 0.7f, 1f, 0.85f, 1f, 0.75f, 0.5f),
    PHALANX("Phalanx|Phalanx", "Drei Glieder mit langen Spießen: Alle stechen zugleich, +20 % Wucht, von vorn −25 % Schaden. Von der Seite +25 % Schaden.|Three ranks of long pikes: everyone stabs at once, +20 % force, −25 % damage from the front. +25 % damage from the side.",
        setOf(Role.FRONT), 0.75f, 1.25f, 1f, 1.2f, 0.6f, 1.2f),
    SCHILDKROETE("Schildkröte|Tortoise", "Schilde ringsum und über den Köpfen: Geschosse machen nur noch 35 % Schaden. Kriecht und schlägt 35 % schwächer.|Shields all around and overhead: missiles deal only 35 % damage. Crawls and strikes 35 % weaker.",
        setOf(Role.FRONT), 0.85f, 0.85f, 0.41f, 0.65f, 0.45f, 0.4f),
    KEIL("Keil|Wedge", "Der Bannerträger an der Spitze: +25 % Wucht, +15 % Tempo, dafür +10 % Schaden.|The banner bearer at the tip: +25 % force, +15 % speed, but +10 % damage taken.",
        setOf(Role.FRONT), 1.1f, 1.1f, 1f, 1.25f, 1.15f),
    PLAENKLER("Plänklerkette|Skirmish Line", "Weit auseinander: Geschosse treffen ein Drittel schlechter, +10 % Tempo.|Spread wide: missiles do a third less, +10 % speed.",
        setOf(Role.FERN), 1f, 1f, 0.67f, 1f, 1.1f, 9f),
    STAFFEL("Staffelfeuer|Rank Fire", "Drei Glieder schießen im Wechsel: +15 % Schaden, aber +15 % erlittener Schaden.|Three ranks shoot in turn: +15 % damage, but +15 % damage taken.",
        setOf(Role.FERN, Role.BELAGERER), 1.15f, 1.15f, 1f, 1.15f, 0.85f, 9f),
    IGEL("Igel|Hedgehog", "Ein Ring ohne Rücken: −15 % Schaden von überall. Langsam.|A ring without a back: −15 % damage from everywhere. Slow.",
        Role.entries.toSet(), 0.85f, 0.85f, 1f, 1f, 0.6f, 0.8f);

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    /** Platz Nummer [k] von [n], relativ zum Bannerträger (Platz 0): (vorwärts, seitwärts) in Feldern. */
    internal fun slot(k: Int, n: Int): Pair<Float, Float> {
        /** Reihen zu [w] Mann, von der Mitte nach außen gefüllt. */
        fun ranks(w: Int, gap: Float, deep: Float) = Pair(-(k / w) * deep, wing(k % w) * gap)
        return when (this) {
            LOSE -> 0f to 0f
            SCHILDWALL -> ranks((n + 1) / 2, 0.55f, 0.55f)
            PHALANX -> ranks(3, 0.6f, 0.6f)
            SCHILDKROETE -> ranks(3, 0.45f, 0.45f)
            KEIL -> { var row = 0; var first = 0; while (k >= first + row * 2 + 1) { first += row * 2 + 1; row++ }; Pair(-row * 0.6f, wing(k - first) * 0.6f) }
            PLAENKLER -> ranks(5, 1f, 1f)
            STAFFEL -> ranks(3, 0.75f, 0.75f)
            IGEL -> if (k == 0) 0f to 0f else { val a = 2f * PI.toFloat() * (k - 1) / (n - 1).coerceAtLeast(1); cos(a) * 0.8f to sin(a) * 0.8f }
        }
    }
    /** 0, 1, −1, 2, −2 … */
    private fun wing(i: Int): Float = if (i == 0) 0f else (if (i % 2 == 1) (i + 1) / 2 else -(i / 2)).toFloat()

    /** Steht Platz [k] im vorderen Glied? */
    fun frontRank(k: Int, n: Int): Boolean = slot(k, n).first > -0.1f

    companion object {
        /** Die Paradeformation eines Volks: Jedes Volk hat eine, die ihm liegt. */
        fun signature(f: Faction): Formation = when (f) {
            Faction.NORDEN, Faction.MENSCHEN, Faction.UNTOTE, Faction.SLAWEN, Faction.BAYERN, Faction.IRLAND, Faction.GARGOYLE, Faction.TIERMENSCHEN -> SCHILDWALL
            Faction.ELFEN, Faction.VIETNAM, Faction.INDIEN, Faction.GRAB, Faction.JAPAN, Faction.LATEINAMERIKA, Faction.LIEBESWESEN, Faction.MAERCHEN, Faction.AEGYPTEN -> PHALANX
            Faction.ZWERGE, Faction.GNOME, Faction.GOLEMS, Faction.GREMLINS, Faction.HUEHNER, Faction.PFOTENREICH, Faction.PFUETZLINGE -> SCHILDKROETE
            Faction.BUND, Faction.ASCHE, Faction.DAEMONEN, Faction.ORKS, Faction.LOVECRAFT, Faction.DRACHEN, Faction.TAUBEN -> KEIL
        }

        /** Was ein Bataillon beherrscht: Lose, Igel, Keil und die Paradeformation; geübte Völker auch den Schildwall. */
        fun known(b: Body): List<Formation> = entries.filter { f ->
            b.stats.role in f.roles && (b.stats.role != Role.FRONT || f in COMMON || f == signature(b.faction) || f == SCHILDWALL && signature(b.faction) != KEIL)
        }
        private val COMMON = setOf(LOSE, KEIL, IGEL)
    }

    /** Manche Völker nennen dieselbe Formation anders. */
    fun nameFor(f: Faction): String = when {
        this == SCHILDKROETE && f == Faction.PFOTENREICH -> tr("Kuschelhaufen", "Cuddle Pile")
        this == SCHILDKROETE && f == Faction.PFUETZLINGE -> tr("Laichballen", "Spawn Clump")
        this == PHALANX && f == Faction.AEGYPTEN -> tr("Warteschlange", "Queue")
        this == SCHILDKROETE && f == Faction.HUEHNER -> tr("Legebatterie", "Battery Cage")
        this == KEIL && f == Faction.TAUBEN -> tr("Zugvogelkeil", "Migration Wedge")
        this == SCHILDWALL && f == Faction.BAYERN -> tr("Stammtischwall", "Regulars' Table Wall")
        this == PHALANX && f == Faction.LIEBESWESEN -> tr("Spalier", "Guard of Honour")
        this == KEIL && f == Faction.ORKS -> tr("Alle drauf", "All At 'Em")
        else -> label
    }
}

/** Die Formation, die gerade gilt (die Fähigkeiten Stellung und Sturmangriff ändern daran nichts). */
fun Game.formationOf(c: Creature): Formation = battalionOf(c)?.takeIf { it.formation != Formation.LOSE && !c.posted && ranked(c, it) }?.formation ?: Formation.LOSE

/** Steht die Einheit nahe genug an ihrem Platz, damit die Formation für sie wirkt? */
private fun Game.ranked(c: Creature, b: Battalion): Boolean {
    val banner = bannerOf(b) ?: return false
    if (banner === c) return b.members.count { id -> id != c.id && creatures.any { it.id == id && it.fighting && dist(it.x, it.y, c.x, c.y) < 1.8f } } >= 2
    val (sx, sy) = place(c, b, banner) ?: return false
    return dist(sx, sy, c.x, c.y) < 0.9f
}

/** Der Platz einer Einheit in Feldkoordinaten; null, wenn dort Fels ist. */
private fun Game.place(c: Creature, b: Battalion, banner: Creature): Pair<Float, Float>? {
    val line = b.members.filter { id -> creatures.any { it.id == id && it.fighting && !it.posted } }
    val at = line.indexOf(c.id)
    if (at < 0) return null
    val lead = line.indexOf(banner.id)
    val k = if (at < lead) at + 1 else at
    val (f, s) = b.formation.slot(k, line.size)
    val x = banner.x + b.dirX * f - b.dirY * s; val y = banner.y + b.dirY * f + b.dirX * s
    return if (inMap(x.toInt(), y.toInt()) && walkable(x.toInt(), y.toInt())) x to y else null
}
private fun Game.inMap(x: Int, y: Int) = x in 1 until W - 1 && y in 1 until H - 1

/** Hält Reih und Glied. true: Der Zug ist damit erledigt. */
internal fun Game.keepRank(c: Creature, dt: Float, foe: Hero?): Boolean {
    val b = battalionOf(c) ?: return false
    if (b.formation == Formation.LOSE || c.posted || c.post >= 0) return false
    val banner = bannerOf(b) ?: return false
    if (banner === c || dist(banner.x, banner.y, c.x, c.y) > 3.5f) return false
    // Wer den Feind vor der Nase hat, tritt aus dem Glied und kämpft
    if (foe != null && dist(foe.x, foe.y, c.x, c.y) <= c.range + 1.2f) return false
    val (sx, sy) = place(c, b, banner) ?: return false
    val d = hypot(sx - c.x, sy - c.y)
    c.path = emptyList()
    if (d < 0.06f) { c.facing = if (b.dirX >= 0f) 1f else -1f; return true }
    val step = min(d, c.speed * 1.15f * biomeAt(c.x, c.y).walk * dt)
    val nx = c.x + (sx - c.x) / d * step; val ny = c.y + (sy - c.y) / d * step
    if (!walkable(nx.toInt(), ny.toInt())) return false
    if (kotlin.math.abs(nx - c.x) > 0.001f) c.facing = if (nx > c.x) 1f else -1f
    c.x = nx; c.y = ny
    return true
}

/** Schlägt weiter, wer im Glied über die Vorderen hinweg sticht. */
internal fun Game.reach(c: Creature): Float = formationOf(c).let { if (it.reach in 0.1f..2f) it.reach else 0f }

/** Faktor auf erlittenen Schaden: Richtung, Geschosse und Deckung durch das vordere Glied. */
internal fun Game.formationGuard(c: Creature, source: Hero?): Float {
    val f = formationOf(c)
    if (f == Formation.LOSE) return 1f
    val b = battalionOf(c)!!
    if (source == null) return f.flank
    val dx = source.x - c.x; val dy = source.y - c.y; val d = hypot(dx, dy).coerceAtLeast(0.01f)
    var k = if ((dx * b.dirX + dy * b.dirY) / d > 0.35f) f.front else f.flank
    if (source.type.stats.range >= 2.5f) k *= f.shots
    if (f == Formation.SCHILDWALL && dist(c.x, c.y, bannerOf(b)!!.x, bannerOf(b)!!.y) > 0.01f) {
        val back = (c.x - bannerOf(b)!!.x) * b.dirX + (c.y - bannerOf(b)!!.y) * b.dirY
        if (back < -0.3f) k *= 0.75f // zweites Glied hinter den Schilden
    }
    return k
}

/** Blickrichtung und – bei [Battalion.autoFormation] – die passende Formation, etwa alle zwei Sekunden. */
internal fun Game.steerFormation(b: Battalion, dt: Float) {
    val banner = bannerOf(b) ?: return
    val foes = heroes.filter { dist(it.x, it.y, banner.x, banner.y) < 8f }
    foes.minByOrNull { dist(it.x, it.y, banner.x, banner.y) }?.let { h ->
        val dx = h.x - banner.x; val dy = h.y - banner.y; val d = hypot(dx, dy)
        if (d > 0.3f) {
            // Die Reihe schwenkt, sie springt nicht
            val t = min(1f, dt * 4f); val nx = b.dirX + (dx / d - b.dirX) * t; val ny = b.dirY + (dy / d - b.dirY) * t; val n = hypot(nx, ny)
            if (n > 0.05f) { b.dirX = nx / n; b.dirY = ny / n } else { b.dirX = -b.dirY; b.dirY = b.dirX }
        }
    }
    b.formationTimer -= dt
    if (!b.autoFormation || b.formationTimer > 0f) return
    b.formationTimer = 2f
    val known = Formation.known(b.body)
    val shooters = foes.count { it.type.stats.range >= 2.5f }
    val want = when {
        b.role == Role.FERN -> if (shooters * 2 > foes.size) Formation.PLAENKLER else Formation.STAFFEL
        b.role == Role.BELAGERER -> Formation.STAFFEL
        b.role == Role.STUETZE -> Formation.IGEL
        foes.isEmpty() -> Formation.signature(b.body.faction)
        shooters * 2 > foes.size && Formation.SCHILDKROETE in known -> Formation.SCHILDKROETE
        foes.size >= b.size && Formation.PHALANX in known -> Formation.PHALANX
        foes.size >= b.size && Formation.SCHILDWALL in known -> Formation.SCHILDWALL
        foes.size <= 2 -> Formation.KEIL
        else -> Formation.signature(b.body.faction)
    }
    if (want in known) b.formation = want
}

// =====================================================================
// Wurfspeere: begrenzt, danach geht es in den Nahkampf
// =====================================================================

object Spears {
    /** Fernkämpfer, die werfen statt schießen: Sind die Speere weg, ziehen sie die Klinge. */
    private val THROWERS = mapOf(Body.ORK_PLAENKLER to 6, Body.ORK_SPEERORK to 5, Body.NORD_WALKYRIE to 6, Body.HUHN_FEDERFLITZER to 8, Body.MAER_PFEFFERKUCHEN to 7)
    /** Frontkämpfer, die vor dem Zusammenprall ein paar Speere, Beile oder Knochen werfen. */
    private val VOLLEY = mapOf(Body.MENSCH_LANDSKNECHT to 2, Body.NORD_BERSERKER to 2, Body.INDIEN_GARUDA to 2, Body.ZWERG_KRIEGER to 2, Body.UNTOT_SKELETT to 2, Body.SLAW_BOGATYR to 1, Body.LIEBE_ERINYE to 2, Body.TIER_LOEWENMENSCH to 2)
    /** So weit fliegt ein Speer eines Frontkämpfers. */
    const val FLIGHT = 3.6f
    /** Nahkampfreichweite eines Werfers ohne Speere. */
    const val BLADE = 1.2f

    fun of(b: Body): Int = THROWERS[b] ?: VOLLEY[b] ?: 0
    fun isThrower(b: Body): Boolean = b in THROWERS
    fun isVolley(b: Body): Boolean = b in VOLLEY
}

/** Frontkämpfer werfen im Anlauf. true: gerade geworfen. */
internal fun Game.throwSpear(c: Creature, foe: Hero, d: Float): Boolean {
    if (!Spears.isVolley(c.body) || c.spears <= 0 || c.cooldown > 0f || d <= c.range + 0.5f || d > Spears.FLIGHT) return false
    if (--c.spears == 0) resupply(c)
    c.cooldown = 0.8f; c.attackAnim = 0.25f
    c.facing = if (foe.x >= c.x) 1f else -1f
    strikeHero(foe, c.attack * 1.2f * hitMight(c), DamageType.STICH, c)
    return true
}

// =====================================================================
// Kriegselefanten: trampeln, und wenn es zu viel wird, laufen sie Amok
// =====================================================================

internal val Creature.elephant: Boolean get() = body == Body.INDIEN_ELEFANT || (mount?.look == "elefant" && !posted)

internal fun Game.trample(c: Creature, dt: Float) {
    if (!c.elephant) return
    c.trampleTimer -= dt
    if (c.amok > 0f) {
        c.amok -= dt
        if (c.trampleTimer <= 0f) {
            c.trampleTimer = 0.8f
            for (o in creatures.toList()) if (o !== c && o.fighting && !o.posted && !o.isHerald && dist(o.x, o.y, c.x, c.y) < 1f) damageCreature(o, 6f, DamageType.WUCHT, null)
        }
    } else if (!c.panicked && c.hp < c.maxHp * 0.25f) {
        c.panicked = true; c.amok = 5f
        effects += Effect(EffectKind.TEXT, c.x, c.y - 1.2f, 0f, 0f, 0xFFFF6040.toInt(), 1.8f, 0f, tr("AMOK!", "AMOK!"))
        log(tr("${c.name} läuft Amok – Freund und Feind unter die Füße!", "${c.name} runs amok – friend and foe go underfoot!"))
    } else if (c.hp > c.maxHp * 0.6f) c.panicked = false
    if (c.trampleTimer > 0f) return
    val under = heroes.filter { dist(it.x, it.y, c.x, c.y) < 1.1f }
    if (under.isEmpty()) return
    c.trampleTimer = 2f
    effects += Effect(EffectKind.SPELL, c.x, c.y + 0.3f, 0f, 0f, 0xFFC0A080.toInt(), 0.35f, 1.1f)
    for (h in under) { if (!h.boss) h.stun = maxOf(h.stun, 0.5f); blaming(Fatality.BRIEFMARKE) { strikeHero(h, 9f + c.attack * 0.4f, DamageType.WUCHT, c) } }
}
