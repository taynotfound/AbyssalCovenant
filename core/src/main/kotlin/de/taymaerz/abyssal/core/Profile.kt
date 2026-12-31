package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min
import kotlin.random.Random

/** Die sechs Äste des Spieler-Skilltrees. */
enum class SkillBranch(private val raw: String) {
    BERG("Berg|Mountain"), HORT("Hort|Hoard"), HEER("Heer|Host"), FALLEN("Fallen|Traps"), GEIST("Geist|Mind"), VOLK("Volk|People");
    val label: String get() = bi(raw)
}

/**
 * Dauerhafte Fertigkeiten des Spielers: kleine Boni für jede Partie gegen Computergegner. Je Ast fünf
 * übereinander; ein Skill steht erst zur Wahl, wenn der darunter mindestens einen Punkt hat.
 * [mods] gilt je Punkt, [special] ist ein eigener Wert je Punkt (siehe die Abfragen unten).
 */
enum class PlayerSkill(val branch: SkillBranch, private val labelRaw: String, private val infoRaw: String, val mods: Mods = Mods(), val special: Float = 0f) {
    SCHWIELEN(SkillBranch.BERG, "Schwielen|Calluses", "Graben +2 %|Digging +2 %", Mods(dig = 0.02f)),
    BAUSTOFF(SkillBranch.BERG, "Steinvorrat|Stone Reserve", "+10 Basalt zum Start|+10 basalt at the start", special = 10f),
    MOERTEL(SkillBranch.BERG, "Zäher Mörtel|Tough Mortar", "Mauern halten 3 % mehr aus|Walls withstand 3 % more", Mods(wall = 0.03f)),
    HERZWACHE(SkillBranch.BERG, "Herzwache|Heart Guard", "Herzstein +15 Leben|Heartstone +15 health", special = 15f),
    HERZSCHLAG(SkillBranch.BERG, "Ruhiger Puls|Steady Pulse", "Der Herzstein heilt zwischen den Wellen 0,1 je Sekunde|The Heartstone heals 0.1 per second between waves", Mods(heartRegen = 0.1f)),

    SPARSTRUMPF(SkillBranch.HORT, "Sparstrumpf|Sock Savings", "+15 Gold zum Start|+15 gold at the start", special = 15f),
    ZINSEN(SkillBranch.HORT, "Zins und Zinseszins|Compound Interest", "Gold +2 %|Gold +2 %", Mods(gold = 0.02f)),
    VORRAT(SkillBranch.HORT, "Volle Speisekammer|Full Larder", "+12 Nahrung zum Start|+12 food at the start", special = 12f),
    PILZHAND(SkillBranch.HORT, "Grüner Daumen|Green Thumb", "Nahrung +2 %|Food +2 %", Mods(food = 0.02f)),
    TRESOR(SkillBranch.HORT, "Doppelter Boden|False Bottom", "Lager +20|Storage +20", special = 20f),

    KLINGE(SkillBranch.HEER, "Scharfe Klingen|Sharp Blades", "Kreaturen +1 % Schaden|Creatures +1 % damage", Mods(creatureDamage = 0.01f)),
    LEDERHAUT(SkillBranch.HEER, "Lederhaut|Leather Hide", "Kreaturen nehmen 1 % weniger Schaden|Creatures take 1 % less damage", Mods(creatureArmor = 0.01f)),
    KRAFTBRUEHE(SkillBranch.HEER, "Kraftbrühe|Strong Broth", "Kreaturen +1,5 % Leben|Creatures +1.5 % health", special = 0.015f),
    LEICHTFUSS(SkillBranch.HEER, "Leichtfuß|Light Feet", "Kreaturen +1 % Tempo|Creatures +1 % speed", special = 0.01f),
    BEUTEZUG(SkillBranch.HEER, "Beutezug|Plunder", "Feldzüge +2 % Kampfkraft|Raids +2 % fighting power", Mods(raid = 0.02f)),

    FEDERZUG(SkillBranch.FALLEN, "Federzug|Spring Tension", "Fallen +2 % Schaden|Traps +2 % damage", Mods(trap = 0.02f)),
    ZIELWASSER(SkillBranch.FALLEN, "Zielwasser|Aiming Water", "Geschütze +2 % Schaden|Artillery +2 % damage", Mods(tower = 0.02f)),
    WUNDSALZ(SkillBranch.FALLEN, "Salz in der Wunde|Salt in the Wound", "Helden heilen 2 % weniger|Heroes heal 2 % less", Mods(heroHeal = -0.02f)),
    SCHRECKRUF(SkillBranch.FALLEN, "Übler Ruf|Bad Reputation", "+2 Furcht zum Start|+2 fear at the start", special = 2f),
    FALLENKUNST(SkillBranch.FALLEN, "Meister der Mechanik|Master of Mechanics", "Fallen und Geschütze +1,5 %|Traps and artillery +1.5 %", Mods(trap = 0.015f, tower = 0.015f)),

    NEUGIER(SkillBranch.GEIST, "Neugier|Curiosity", "Forschung +2 %|Research +2 %", Mods(research = 0.02f)),
    KERZENREST(SkillBranch.GEIST, "Kerzenreste|Candle Stubs", "+4 Essenz zum Start|+4 essence at the start", special = 4f),
    TIEFENTRAUM(SkillBranch.GEIST, "Tiefer Traum|Deep Dream", "Essenz +2 %|Essence +2 %", Mods(essence = 0.02f)),
    VORWISSEN(SkillBranch.GEIST, "Vorwissen|Prior Knowledge", "+2 Forschung zum Start|+2 research at the start", special = 2f),
    FUSIONSGESPUER(SkillBranch.GEIST, "Ruhige Hand|Steady Hand", "Fusion kostet 2 % weniger|Fusion costs 2 % less", Mods(fusionCost = -0.02f)),

    HANDSCHLAG(SkillBranch.VOLK, "Fester Händedruck|Firm Handshake", "+1 Anhänger zum Start|+1 follower at the start", special = 1f),
    FLEISS(SkillBranch.VOLK, "Fleiß|Diligence", "Arbeit +1 %|Work +1 %", Mods(work = 0.01f)),
    ENGE_STUBEN(SkillBranch.VOLK, "Zusammenrücken|Squeeze In", "+1 Anhängerplatz|+1 follower slot", Mods(followerCap = 1)),
    KUNDSCHAFT(SkillBranch.VOLK, "Alte Karten|Old Maps", "Expeditionen +1 % Erfolg|Expeditions +1 % success", Mods(expedition = 0.01f)),
    LIEBLING(SkillBranch.VOLK, "Publikumsliebling|Crowd Favourite", "Beliebtheit +0,2|Popularity +0.2", Mods(popularity = 0.2f));

    val label: String get() = bi(labelRaw)
    /** Wirkung eines Punkts. */
    val info: String get() = bi(infoRaw)
    /** Der Skill darunter, ohne den dieser nicht zur Wahl steht. */
    val below: PlayerSkill? get() = entries.getOrNull(ordinal - 1)?.takeIf { it.branch == branch }

    companion object { const val MAX = 5 }
}

/** Was gezählt wird: je Partie und, aufaddiert (oder als Bestwert), über alle Partien. */
enum class Stat(private val raw: String, val best: Boolean = false) {
    WELLEN("Wellen abgewehrt|Waves repelled"), HELDEN("Helden besiegt|Heroes defeated"),
    VERLUSTE("Eigene gefallen|Own units fallen"), GEBAEUDE("Gebäude und Mauern|Buildings and walls"),
    RAEUME("Raumfelder|Room tiles"), FALLEN("Fallen gestellt|Traps set"), GEGRABEN("Felder gegraben|Tiles dug"),
    AUSGEBRUETET("Ausgebrütet|Hatched"), FUSIONEN("Fusionen|Fusions"), ZAUBER("Zauber gewirkt|Spells cast"),
    GOLD("Gold eingenommen|Gold earned"), FORSCHUNG("Technologien|Technologies"),
    BEKEHRT("Helden bekehrt|Heroes converted"), SPIONE("Spione ausgesandt|Spies sent"),
    SERIE("Beste Siegesserie|Best streak", true), TAGE("Tage|Days"), MINUTEN("Spielzeit (Minuten)|Play time (minutes)"), RAETSEL("Rätsel gelöst|Riddles solved"),
    KOMBO("Längste Kombo|Longest combo", true),
    GROLL("Rechnungen beglichen|Grudges settled"),
    REAKTIONEN("Kettenreaktionen|Chain reactions");
    val label: String get() = bi(raw)
}

/** Zähler einer Partie. Ereigniszähler der Simulation beginnen nach dem Laden bei null, daher die Differenzen. */
class MatchStats {
    val values = IntArray(Stat.entries.size)
    val trophies = linkedMapOf<Trophy, Int>()
    /** Die Partie steht schon im Spielerprofil. */
    var recorded = false
    internal var lossEvents = 0
    internal var spellEvents = 0
    internal var reactionEvents = 0
    private val seen = HashMap<Stat, Int>()
    private val COUNTED = listOf(Stat.GEBAEUDE, Stat.RAEUME, Stat.FALLEN, Stat.AUSGEBRUETET, Stat.FUSIONEN, Stat.BEKEHRT, Stat.SPIONE, Stat.VERLUSTE, Stat.ZAUBER, Stat.REAKTIONEN)
    private var lastGold = -1f
    private var goldRest = 0f

    operator fun get(s: Stat) = values[s.ordinal]

    fun tally(g: Game) {
        fun step(s: Stat, now: Int) { val old = seen.put(s, now) ?: 0; if (now > old) values[s.ordinal] += now - old }
        step(Stat.GEBAEUDE, g.buildEvents); step(Stat.RAEUME, g.roomEvents); step(Stat.FALLEN, g.trapEvents)
        step(Stat.AUSGEBRUETET, g.hatchEvents); step(Stat.FUSIONEN, g.fuseEvents); step(Stat.BEKEHRT, g.convertEvents)
        step(Stat.SPIONE, g.spiesSent); step(Stat.VERLUSTE, lossEvents); step(Stat.ZAUBER, spellEvents); step(Stat.REAKTIONEN, reactionEvents)
        if (lastGold >= 0f && g.gold > lastGold) { goldRest += g.gold - lastGold; val n = goldRest.toInt(); goldRest -= n; values[Stat.GOLD.ordinal] += n }
        lastGold = g.gold
        values[Stat.WELLEN.ordinal] = g.waveIndex; values[Stat.HELDEN.ordinal] = g.heroesSlain
        values[Stat.GEGRABEN.ordinal] = g.tilesDug; values[Stat.FORSCHUNG.ordinal] = g.techs.size
        values[Stat.GROLL.ordinal] = g.grudgesSettled; values[Stat.KOMBO.ordinal] = g.bestCombo; values[Stat.SERIE.ordinal] = g.bestStreak; values[Stat.TAGE.ordinal] = g.day
        values[Stat.MINUTEN.ordinal] = (g.totalTime / 60f).toInt()
    }
    /** Nach dem Laden: Was beim Wiederaufbau der Partie schon gezählt wurde, ist nichts Neues. */
    internal fun prime(g: Game) { val kept = values.copyOf(); lastGold = g.gold; tally(g); for (s in COUNTED) values[s.ordinal] = kept[s.ordinal]; values[Stat.GOLD.ordinal] = kept[Stat.GOLD.ordinal] }
    fun toJson(): JSONObject = JSONObject().apply { putStats(this, values); put("recorded", recorded); put("trophies", trophyJson(trophies)) }
    internal fun read(o: JSONObject?) { o ?: return; readStats(o, values); recorded = o.optBoolean("recorded"); readTrophies(o.optJSONObject("trophies"), trophies) }
}

private fun putStats(o: JSONObject, v: IntArray) { for (s in Stat.entries) if (v[s.ordinal] != 0) o.put(s.name, v[s.ordinal]) }
private fun readStats(o: JSONObject, v: IntArray) { for (s in Stat.entries) v[s.ordinal] = o.optInt(s.name) }

/** Eine beendete Partie im Profil. */
class MatchRecord(val won: Boolean, val faction: Faction, val difficulty: Difficulty, val how: WinKind?, val versus: Boolean, val whenMs: Long, val values: IntArray) {
    operator fun get(s: Stat) = values[s.ordinal]
    fun toJson(): JSONObject = JSONObject().apply {
        put("won", won); put("faction", faction.name); put("difficulty", difficulty.name); put("how", how?.name ?: ""); put("versus", versus); put("at", whenMs); putStats(this, values)
    }
    companion object {
        fun read(o: JSONObject): MatchRecord? {
            val f = Faction.entries.firstOrNull { it.name == o.optString("faction") } ?: return null
            return MatchRecord(o.optBoolean("won"), f, Difficulty.entries.firstOrNull { it.name == o.optString("difficulty") } ?: Difficulty.NORMAL,
                WinKind.entries.firstOrNull { it.name == o.optString("how") }, o.optBoolean("versus"), o.optLong("at"), IntArray(Stat.entries.size).also { readStats(o, it) })
        }
    }
}

/** Meilensteine über alle Partien eines Profils. */
enum class Milestone(private val labelRaw: String, private val infoRaw: String, val goal: Int, val value: (PlayerProfile) -> Int) {
    ERSTER_SIEG("Der Berg gehört dir|The Mountain Is Yours", "Gewinne eine Partie.|Win a game.", 1, { it.wins }),
    ZEHN_SIEGE("Stammgast im Berg|Mountain Regular", "Gewinne 10 Partien.|Win 10 games.", 10, { it.wins }),
    FUENFZIG_SIEGE("Schrecken der Lichtwacht|Terror of the Lightwatch", "Gewinne 50 Partien.|Win 50 games.", 50, { it.wins }),
    LEHRGELD("Lehrgeld|Tuition", "Verliere eine Partie. Passiert.|Lose a game. It happens.", 1, { it.losses }),
    STEHAUF("Stehaufwichtel|Bounce-Back Imp", "Verliere 10 Partien und spiel weiter.|Lose 10 games and keep playing.", 10, { it.losses }),
    ERSTES_BLUT("Erstes Dutzend|First Dozen", "Besiege 12 Helden.|Defeat 12 heroes.", 12, { it.total(Stat.HELDEN) }),
    HUNDERT("Hundert Helme|A Hundred Helmets", "Besiege 100 Helden.|Defeat 100 heroes.", 100, { it.total(Stat.HELDEN) }),
    TAUSEND("Friedhofsgärtner|Graveyard Gardener", "Besiege 1000 Helden.|Defeat 1000 heroes.", 1000, { it.total(Stat.HELDEN) }),
    MAULWURF("Maulwurf ehrenhalber|Honorary Mole", "Grabe 500 Felder.|Dig 500 tiles.", 500, { it.total(Stat.GEGRABEN) }),
    TIEFER("Tiefer, immer tiefer|Deeper, Ever Deeper", "Grabe 5000 Felder.|Dig 5000 tiles.", 5000, { it.total(Stat.GEGRABEN) }),
    BAUHERR("Bauherr|Master Builder", "Errichte 100 Gebäude und Mauern.|Raise 100 buildings and walls.", 100, { it.total(Stat.GEBAEUDE) }),
    STADTPLANER("Stadtplaner ohne Lizenz|Unlicensed City Planner", "Errichte 1000 Gebäude und Mauern.|Raise 1000 buildings and walls.", 1000, { it.total(Stat.GEBAEUDE) }),
    FALLENSTELLER("Vorsicht, Stufe|Mind the Step", "Stelle 100 Fallen.|Set 100 traps.", 100, { it.total(Stat.FALLEN) }),
    BRUTPFLEGE("Brutpflege|Brood Care", "Brüte 100 Kreaturen aus.|Hatch 100 creatures.", 100, { it.total(Stat.AUSGEBRUETET) }),
    PFUSCHER("Es lebt, irgendwie|It Lives, Somehow", "Fusioniere 25 Mal.|Fuse 25 times.", 25, { it.total(Stat.FUSIONEN) }),
    ZAUBERER("Fuchtler|Arm Waver", "Wirke 100 Zauber.|Cast 100 spells.", 100, { it.total(Stat.ZAUBER) }),
    GELDSACK("Geldsack|Moneybags", "Nimm insgesamt 10000 Gold ein.|Earn 10000 gold in total.", 10000, { it.total(Stat.GOLD) }),
    ABWERBER("Personalabteilung|Human Resources", "Bekehre 10 Helden.|Convert 10 heroes.", 10, { it.total(Stat.BEKEHRT) }),
    SERIENTAETER("Serientäter|Serial Offender", "Schaffe eine Siegesserie von 10.|Reach a streak of 10.", 10, { it.total(Stat.SERIE) }),
    WELTENBUMMLER("Weltenbummler|Globetrotter", "Beende Partien mit 5 verschiedenen Fraktionen.|Finish games with 5 different factions.", 5, { it.factionsPlayed.size }),
    ALLE_VOELKER("Jeder darf mal|Everyone Gets a Turn", "Beende Partien mit 15 verschiedenen Fraktionen.|Finish games with 15 different factions.", 15, { it.factionsPlayed.size }),
    STUFE_10("Zweistellig|Double Digits", "Erreiche Spielerlevel 10.|Reach player level 10.", 10, { it.level }),
    STUFE_30("Alter Hase|Old Hand", "Erreiche Spielerlevel 30.|Reach player level 30.", 30, { it.level }),
    TAGWERK("Ein ganzer Arbeitstag|A Full Working Day", "Spiele insgesamt 8 Stunden.|Play for 8 hours in total.", 480, { it.total(Stat.MINUTEN) }),
    RATEFUCHS("Ratefuchs|Riddle Fox", "Löse 10 Rätsel des Rätselsteins.|Solve 10 of the riddle stone's riddles.", 10, { it.total(Stat.RAETSEL) }),
    STEINFLUESTERER("Steinflüsterer|Stone Whisperer", "Löse 100 Rätsel des Rätselsteins.|Solve 100 of the riddle stone's riddles.", 100, { it.total(Stat.RAETSEL) }),
    KOPFJAEGER("Kopfjäger|Headhunter", "Stelle die Köpfe aller Anführer der Lichtwacht aus.|Put the heads of all Lightwatch leaders on display.", 6, { p -> p.trophies.keys.count { it.head } }),
    KURATOR("Kurator des Grauens|Curator of Horrors", "Fülle die Trophäenkammer.|Fill the trophy room.", 16, { it.trophies.size }),
    INKASSO("Inkassobüro|Debt Collectors", "Begleiche 25 Rechnungen mit nachtragenden Helden.|Settle 25 debts with grudge-bearing heroes.", 25, { it.total(Stat.GROLL) }),
    CHEMIE("Chemieunterricht|Chemistry Class", "Löse 100 Kettenreaktionen aus. Ohne Schutzbrille.|Trigger 100 chain reactions. Without goggles.", 100, { it.total(Stat.REAKTIONEN) });

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Ein Spieler: Skills, Punkte, Statistik über alle Partien, letzte Partien und Meilensteine. */
class PlayerProfile(var name: String) {
    val skills = mutableMapOf<PlayerSkill, Int>()
    /** Unverteilte Punkte; [offer] sind die drei Skills, die für den nächsten zur Wahl stehen. */
    var points = 0
    var offer: List<PlayerSkill> = emptyList()
    var wins = 0
    var losses = 0
    val totals = IntArray(Stat.entries.size)
    /** Neueste zuerst. */
    val matches = mutableListOf<MatchRecord>()
    val milestones = linkedSetOf<Milestone>()
    val factionsPlayed = linkedSetOf<Faction>()
    val trophies = linkedMapOf<Trophy, Int>()

    /** Spielerlevel: eins, plus eins je verteiltem Punkt. */
    val level: Int get() = 1 + skills.values.sum()
    fun total(s: Stat) = totals[s.ordinal]
    fun rank(s: PlayerSkill) = skills[s] ?: 0
    fun open(s: PlayerSkill) = rank(s) < PlayerSkill.MAX && s.below?.let { rank(it) > 0 } != false

    /** Verbucht das Ende einer Partie genau einmal; liefert neu erreichte Meilensteine. */
    fun record(g: Game, nowMs: Long, rng: Random = Random.Default): List<Milestone> {
        if (g.stats.recorded || !g.gameOver && !g.victory) return emptyList()
        g.stats.recorded = true
        g.stats.tally(g)
        for (s in Stat.entries) totals[s.ordinal] = if (s.best) maxOf(totals[s.ordinal], g.stats[s]) else totals[s.ordinal] + g.stats[s]
        factionsPlayed += g.faction
        for ((t, n) in g.stats.trophies) trophies[t] = (trophies[t] ?: 0) + n
        if (g.victory) { wins++; points++ } else losses++
        matches.add(0, MatchRecord(g.victory, g.faction, g.difficulty, g.winKind.takeIf { g.victory }, g.versus, nowMs, g.stats.values.copyOf()))
        while (matches.size > KEEP) matches.removeAt(matches.size - 1)
        rollOffer(rng)
        return checkMilestones()
    }

    /** Drei verschiedene Skills zur Wahl; bleibt stehen, bis gewählt ist. */
    fun rollOffer(rng: Random = Random.Default) {
        if (points > 0 && offer.isEmpty()) offer = PlayerSkill.entries.filter { open(it) }.shuffled(rng).take(3)
    }

    /** Setzt einen Punkt; null heißt geglückt. Neue Meilensteine stehen danach in [milestones]. */
    fun learn(s: PlayerSkill, rng: Random = Random.Default): String? {
        if (points <= 0) return tr("Kein Punkt übrig. Gewinne eine Partie.", "No point left. Win a game.")
        if (s !in offer) return tr("Dieser Skill steht gerade nicht zur Wahl.", "This skill is not on offer right now.")
        points--; skills[s] = rank(s) + 1; offer = emptyList()
        rollOffer(rng); checkMilestones()
        return null
    }

    private fun checkMilestones(): List<Milestone> = Milestone.entries.filter { it !in milestones && it.value(this) >= it.goal }.also { milestones += it }

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name); put("points", points); put("wins", wins); put("losses", losses)
        put("skills", JSONObject().apply { for ((s, n) in skills) put(s.name, n) })
        put("offer", JSONArray(offer.map { it.name })); put("milestones", JSONArray(milestones.map { it.name })); put("factions", JSONArray(factionsPlayed.map { it.name }))
        put("trophies", trophyJson(trophies)); put("totals", JSONObject().also { putStats(it, totals) }); put("matches", JSONArray(matches.map { it.toJson() }))
    }

    companion object {
        /** So viele Partien bleiben einzeln nachlesbar. */
        const val KEEP = 30
        fun read(o: JSONObject): PlayerProfile = PlayerProfile(o.optString("name").ifBlank { "Velthar" }).apply {
            fun names(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
            points = o.optInt("points"); wins = o.optInt("wins"); losses = o.optInt("losses")
            o.optJSONObject("skills")?.let { j -> for (s in PlayerSkill.entries) j.optInt(s.name).let { if (it > 0) skills[s] = min(it, PlayerSkill.MAX) } }
            offer = names("offer").mapNotNull { n -> PlayerSkill.entries.firstOrNull { it.name == n } }.filter { open(it) }
            milestones += names("milestones").mapNotNull { n -> Milestone.entries.firstOrNull { it.name == n } }
            factionsPlayed += names("factions").mapNotNull { n -> Faction.entries.firstOrNull { it.name == n } }
            readTrophies(o.optJSONObject("trophies"), trophies)
            o.optJSONObject("totals")?.let { readStats(it, totals) }
            o.optJSONArray("matches")?.let { a -> for (i in 0 until a.length()) MatchRecord.read(a.getJSONObject(i))?.let { matches += it } }
            rollOffer()
        }
    }
}

// =====================================================================
// Wirkung im Spiel
// =====================================================================

internal fun Game.skillValue(s: PlayerSkill): Float = (skills[s] ?: 0) * s.special

/** Legt die Skills des Spielers auf eine frische Partie. Gegen andere Menschen gelten sie nicht. */
fun Game.applySkills(p: PlayerProfile) {
    if (versus) return
    skills.clear(); skills += p.skills
    refreshSkillMods()
    gold += skillValue(PlayerSkill.SPARSTRUMPF); basalt += skillValue(PlayerSkill.BAUSTOFF); food += skillValue(PlayerSkill.VORRAT)
    essence += skillValue(PlayerSkill.KERZENREST); research += skillValue(PlayerSkill.VORWISSEN); fear += skillValue(PlayerSkill.SCHRECKRUF)
    followers += skillValue(PlayerSkill.HANDSCHLAG).toInt()
    heartHp = heartMax
}

internal fun Game.refreshSkillMods() {
    var m = Mods()
    for ((s, n) in skills) repeat(n) { m += s.mods }
    for (r in rewards) m += r.mods
    skillMods = m
}

// =====================================================================
// Belohnung nach jeder Welle
// =====================================================================

/** Nach jeder Welle steht eine von dreien zur Wahl. [mods] gilt bis zum Ende der Partie, [grant] wirkt sofort. */
enum class WaveReward(private val labelRaw: String, private val infoRaw: String, val mods: Mods = Mods(), val needsHurt: Boolean = false, val grant: (Game) -> Unit = {}) {
    GOLDTRUHE("Volle Truhe|Full Chest", "Sofort 120 Gold.|120 gold at once.", grant = { it.gold += 120f }),
    STEINLADUNG("Steinladung|Load of Stone", "Sofort 90 Basalt.|90 basalt at once.", grant = { it.basalt += 90f }),
    FESTMAHL("Leichenschmaus|Funeral Feast", "Sofort 100 Nahrung und +5 Hingabe.|100 food and +5 devotion at once.", grant = { it.food += 100f; it.devotion += 5f }),
    SEELENKRUG("Seelenkrug|Jar of Souls", "Sofort 45 Essenz.|45 essence at once.", grant = { it.essence += 45f }),
    BEUTEBUCH("Erbeutetes Lehrbuch|Looted Textbook", "Sofort 20 Forschung.|20 research at once.", grant = { it.research += 20f }),
    UEBERLAEUFER("Neue Gesichter|New Faces", "Fünf Anhänger schließen sich an.|Five followers join.", grant = { it.followers += 5 }),
    HERZFLICKEN("Herzflicken|Heart Patch", "Der Herzstein wird ganz geheilt.|The Heartstone is fully healed.", needsHurt = true, grant = { it.heartHp = it.heartMax }),
    FELDLAZARETT("Feldlazarett|Field Hospital", "Alle Verwundeten stehen wieder auf, alle Kreaturen sind geheilt.|All wounded get up, all creatures are healed.", needsHurt = true, grant = { g ->
        for (c in g.creatures) { if (c.state == CreatureState.VERWUNDET) { c.state = CreatureState.AKTIV; c.timer = 0f }; c.hp = c.maxHp } }),
    ZWEI_EIER("Zwei Eier unterm Schutt|Two Eggs in the Rubble", "Zwei Einheiten deines Volks schlüpfen sofort.|Two units of your people hatch at once.", grant = { g -> repeat(2) { g.spawnCreature(g.broodBody) } }),
    SCHLEIFSTEIN("Schleifstein|Whetstone", "Kreaturen +8 % Schaden.|Creatures +8 % damage.", Mods(creatureDamage = 0.08f)),
    HELMSAMMLUNG("Helmsammlung|Helmet Collection", "Kreaturen nehmen 6 % weniger Schaden.|Creatures take 6 % less damage.", Mods(creatureArmor = 0.06f)),
    SPITZE_STACHELN("Frisch gespitzt|Freshly Sharpened", "Fallen +15 % Schaden.|Traps +15 % damage.", Mods(trap = 0.15f)),
    ZIELFERNROHR("Geschliffene Linse|Polished Lens", "Geschütze +15 % Schaden.|Artillery +15 % damage.", Mods(tower = 0.15f)),
    MAURERLOB("Lob vom Maurer|The Mason's Praise", "Mauern +15 % Leben.|Walls +15 % health.", Mods(wall = 0.15f)),
    STEUERTRICK("Steuertrick|Tax Trick", "Gold +10 %.|Gold +10 %.", Mods(gold = 0.1f)),
    PILZDUENGER("Heldendünger|Hero Compost", "Nahrung +15 %.|Food +15 %.", Mods(food = 0.15f)),
    KERZENMEER("Kerzenmeer|Sea of Candles", "Essenz +12 %.|Essence +12 %.", Mods(essence = 0.12f)),
    SPICKZETTEL("Spickzettel|Crib Sheet", "Forschung +12 %.|Research +12 %.", Mods(research = 0.12f)),
    NEUE_SPITZHACKEN("Neue Spitzhacken|New Pickaxes", "Graben +15 %.|Digging +15 %.", Mods(dig = 0.15f)),
    GRABSCHAENDER("Gepanschtes Weihwasser|Watered-Down Holy Water", "Helden heilen 15 % weniger.|Heroes heal 15 % less.", Mods(heroHeal = -0.15f)),
    STOCKBETTEN("Stockbetten|Bunk Beds", "+4 Anhängerplätze.|+4 follower slots.", Mods(followerCap = 4)),
    FREIBIER("Freibier|Free Beer", "Beliebtheit +1.|Popularity +1.", Mods(popularity = 1f)),
    HERZPFLASTER("Pochender Splitter|Throbbing Shard", "Der Herzstein heilt zwischen den Wellen 0,5 je Sekunde.|The Heartstone heals 0.5 per second between waves.", Mods(heartRegen = 0.5f)),
    SCHLACHTPLAN("Fremder Schlachtplan|Stolen Battle Plan", "Feldzüge +12 % Kampfkraft.|Raids +12 % fighting power.", Mods(raid = 0.12f));

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val lasting: Boolean get() = mods != Mods()
}

/** Drei Belohnungen ausliegen lassen; wartet schon eine Wahl, kommt diese danach. */
internal fun Game.offerReward() {
    if (rewardChoices.isNotEmpty()) { rewardsOwed++; return }
    val hurt = heartHp < heartMax * 0.8f || creatures.any { it.state == CreatureState.VERWUNDET }
    // Eigener Zufall: Die Auslage verschiebt den Ablauf der Partie nicht.
    val r = Random(layoutSeed * 31 + waveIndex * 7919L + rewards.size + rewardsOwed)
    val open = WaveReward.entries.filter { (!it.lasting || it !in rewards) && (!it.needsHurt || hurt) }.shuffled(r)
    // Mindestens eine sofortige und eine bleibende, damit die Wahl eine ist
    val pick = listOfNotNull(open.firstOrNull { it.lasting }, open.firstOrNull { !it.lasting })
    rewardChoices = (pick + (open - pick.toSet()).take(3 - pick.size)).shuffled(r)
}

internal fun Game.chooseReward(w: WaveReward): String? {
    if (w !in rewardChoices) return tr("Diese Belohnung liegt nicht mehr aus.", "That reward is no longer on offer.")
    rewardChoices = emptyList()
    if (w.lasting) { rewards += w; refreshSkillMods() }
    w.grant(this)
    log(tr("Belohnung: ${w.label}", "Reward: ${w.label}"))
    if (rewardsOwed > 0) { rewardsOwed--; offerReward() }
    return null
}

internal fun Game.rewardChoice(): Choice = Choice(
    "beute", tr("Belohnung nach der Welle", "Reward After the Wave"), tr("Grubba, bis zu den Ellbogen in Beute", "Grubba, elbow-deep in loot"), "grubba",
    tr("„Drei Sachen hab ich aus den Helden gezogen. Zwei muss ich zurücklegen, sagt mein Gewissen. Welche behalten wir?“ Die Belohnung gilt nur für diese Partie.",
        "“Pulled three things out of the heroes. Two have to go back, says my conscience. Which one do we keep?” The reward lasts for this game only."),
    rewardChoices.map { w -> ChoiceOption(w.label, w.info, "${w.label}: ${w.info}") { g -> g.chooseReward(w) } },
)
