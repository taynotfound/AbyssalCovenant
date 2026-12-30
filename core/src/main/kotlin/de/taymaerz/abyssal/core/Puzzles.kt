package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.random.Random

/** Kleine Rätsel, die der Rätselstein stellt. Alle entstehen aus einem Startwert und sind immer lösbar. */
enum class PuzzleKind(private val labelRaw: String, private val ruleRaw: String, val tries: Int) {
    LICHTER("Neun Runen|Nine Runes", "Bring alle neun Runen zum Leuchten. Jeder Druck schaltet auch die Nachbarn oben, unten, links und rechts um.|Light all nine runes. Each press also flips the neighbours above, below, left and right.", 1),
    KISTEN("Drei Kisten|Three Chests", "In einer Kiste liegt der Preis. Von den drei Aufschriften ist genau eine wahr.|One chest holds the prize. Exactly one of the three inscriptions is true.", 1),
    WAAGE("Die Waage|The Scales", "Leg Steine auf die Waage, bis das Gewicht genau stimmt.|Put stones on the scales until the weight is exactly right.", 2),
    FOLGE("Merk dir das|Remember This", "Präg dir die Runen ein und tippe sie in derselben Reihenfolge nach.|Memorise the runes and tap them back in the same order.", 2),
    SPHINX("Die Frage|The Question", "Eine Frage, vier Antworten, ein Versuch. Der Stein hält sich für sehr klug.|One question, four answers, one try. The stone thinks itself very clever.", 1),
    REIHE("Grubba zählt|Grubba Counts", "Grubba hat gezählt und ist eingeschlafen. Welche Zahl kommt als Nächstes?|Grubba was counting and fell asleep. Which number comes next?", 2);
    val label: String get() = bi(labelRaw)
    val rule: String get() = bi(ruleRaw)
}

enum class PuzzlePrize(private val raw: String) {
    GOLD("Gold|Gold"), ESSENZ("Essenz|Essence"), FORSCHUNG("Forschung|Research"), ARTEFAKT("Ein Artefakt|An artefact"), RELIKT("Ein Relikt|A relic");
    val label: String get() = bi(raw)
}

enum class PuzzleStep { WEITER, FALSCH, GELOEST, VERPATZT }

/** Aufschrift einer Kiste: Der Preis liegt (nicht) in Kiste [chest]. */
class ChestLine(val chest: Int, val positive: Boolean) {
    fun holds(prize: Int) = (chest == prize) == positive
    fun text(own: Int): String = when {
        chest == own && positive -> tr("Der Preis liegt hier drin.", "The prize is in here.")
        chest == own -> tr("Hier ist nichts drin. Ehrlich.", "Nothing in here. Honest.")
        positive -> tr("Der Preis liegt in Kiste ${chest + 1}.", "The prize is in chest ${chest + 1}.")
        else -> tr("In Kiste ${chest + 1} liegt er nicht.", "It is not in chest ${chest + 1}.")
    }
}

class Puzzle(val kind: PuzzleKind, val seed: Int, val level: Int, val x: Int, val y: Int) {
    val prize: PuzzlePrize
    var tries = kind.tries
        internal set
    /** Lichter: Bitmaske der leuchtenden Runen. Waage: Bitmaske der aufgelegten Steine. Folge: schon getroffene Runen. */
    var state = 0
        internal set
    /** Lichter: verbleibende Züge. */
    var moves = 0
        internal set
    /** Folge: Reihenfolge der Runen (0–3). Waage: Gewichte. Reihe: die sichtbaren Zahlen. */
    val values: List<Int>
    /** Waage: Zielgewicht. Kisten, Frage, Reihe: Nummer der richtigen Antwort. */
    val goal: Int
    val chests: List<ChestLine>
    val riddle: Riddle?
    /** Reihe: Zahlen zur Wahl. Frage: Reihenfolge der Antworten (0 ist die richtige). */
    val options: List<Int>

    init {
        val r = Random(seed)
        prize = PuzzlePrize.entries[listOf(0, 0, 0, 1, 1, 2, 2, 3, 3, 4).random(r)]
        var v = emptyList<Int>(); var g = 0; var ch = emptyList<ChestLine>(); var rd: Riddle? = null; var op = emptyList<Int>()
        when (kind) {
            PuzzleKind.LICHTER -> {
                state = FULL
                val n = (3 + level / 3).coerceAtMost(6)
                for (cell in (0..8).shuffled(r).take(n)) state = flip(state, cell)
                moves = n + 6
            }
            PuzzleKind.KISTEN -> {
                g = r.nextInt(3)
                do ch = List(3) { ChestLine(r.nextInt(3), r.nextBoolean()) } while ((0..2).filter { w -> ch.count { it.holds(w) } == 1 } != listOf(g))
            }
            PuzzleKind.WAAGE -> {
                v = (2..(12 + level).coerceAtMost(24)).shuffled(r).take(6)
                g = v.shuffled(r).take(3).sum()
            }
            PuzzleKind.FOLGE -> v = List((4 + level / 3).coerceAtMost(7)) { r.nextInt(4) }
            PuzzleKind.SPHINX -> { rd = Riddle.entries[r.nextInt(Riddle.entries.size)]; op = (0..3).shuffled(r); g = op.indexOf(0) }
            PuzzleKind.REIHE -> {
                val a = r.nextInt(1, 6); val b = r.nextInt(2, 6)
                val all: List<Int> = when (r.nextInt(5)) {
                    0 -> List(6) { a + b * it }
                    1 -> List(6) { n -> a + (0 until n).sumOf { b + it } }
                    2 -> generateSequence(a) { it * 2 }.take(6).toList()
                    3 -> generateSequence(a to a + b) { it.second to it.first + it.second }.map { it.first }.take(6).toList()
                    else -> List(6) { (it + a) * (it + a) }
                }
                v = all.take(5)
                val next = all[5]
                op = (listOf(next) + listOf(next + 1, next - 1, next + b + 1, next - b - 1, next + 10).filter { it > v.last() }.shuffled(r).take(3)).shuffled(r)
                g = op.indexOf(next)
            }
        }
        values = v; goal = g; chests = ch; riddle = rd; options = op
    }

    val weight: Int get() = values.indices.sumOf { if (state shr it and 1 == 1) values[it] else 0 }

    /** Ein Tipp: Rune, Kiste, Stein oder Antwort Nummer [n]. Bei der Waage prüft [WEIGH] das Gewicht. */
    internal fun press(n: Int): PuzzleStep = when (kind) {
        PuzzleKind.LICHTER -> if (n !in 0..8) PuzzleStep.WEITER else {
            state = flip(state, n); moves--
            if (state == FULL) PuzzleStep.GELOEST else if (moves <= 0) miss() else PuzzleStep.WEITER
        }
        PuzzleKind.WAAGE -> if (n == WEIGH) { if (weight == goal) PuzzleStep.GELOEST else miss() } else {
            if (n in values.indices) state = state xor (1 shl n)
            PuzzleStep.WEITER
        }
        PuzzleKind.FOLGE -> if (values[state] != n) { state = 0; miss() } else { state++; if (state == values.size) PuzzleStep.GELOEST else PuzzleStep.WEITER }
        else -> if (n == goal) PuzzleStep.GELOEST else miss()
    }

    private fun miss(): PuzzleStep { tries--; return if (tries <= 0) PuzzleStep.VERPATZT else PuzzleStep.FALSCH }

    companion object {
        const val FULL = 511
        const val WEIGH = 99
        fun flip(s: Int, cell: Int): Int {
            var out = s xor (1 shl cell)
            if (cell >= 3) out = out xor (1 shl (cell - 3))
            if (cell < 6) out = out xor (1 shl (cell + 3))
            if (cell % 3 > 0) out = out xor (1 shl (cell - 1))
            if (cell % 3 < 2) out = out xor (1 shl (cell + 1))
            return out
        }
        /** Ein Rätsel erscheint am dritten und vierten Tag, dann an zwei von drei Tagen; nie, wenn der Händler da ist. */
        fun appears(day: Int) = day >= 3 && !TrinketTrader.visits(day)
    }
}

/** Fragen des Rätselsteins; die erste Antwort ist die richtige. */
enum class Riddle(private val askRaw: String, vararg answersRaw: String) {
    LOCH("Je mehr man davon wegnimmt, desto größer wird es. Was ist es?|The more you take away, the bigger it gets. What is it?", "Ein Loch|A hole", "Die Steuer|Taxes", "Grubbas Hunger|Grubba's hunger", "Ein Käse|A cheese"),
    SCHATTEN("Es folgt dir den ganzen Tag, sagt nie ein Wort und verschwindet, sobald das Licht ausgeht.|It follows you all day, never says a word and vanishes when the light goes out.", "Dein Schatten|Your shadow", "Ein Wichtel|An imp", "Dein Mut|Your courage", "Die Rechnung|The bill"),
    ECHO("Es antwortet in jeder Sprache und hat noch nie eine gelernt.|It answers in every language and never learned one.", "Das Echo|The echo", "Ein Diplomat|A diplomat", "Der Schläfer|The Sleeper", "Ein Papagei mit Abschluss|A parrot with a degree"),
    HANDTUCH("Es wird nasser, je mehr es trocknet.|The more it dries, the wetter it gets.", "Ein Handtuch|A towel", "Der Fluss|The river", "Ein Zwerg am Zapfhahn|A dwarf at the tap", "Ein Kraken|A kraken"),
    STILLE("Wer ihren Namen ausspricht, hat sie schon zerbrochen.|Speak its name and you have already broken it.", "Die Stille|Silence", "Die gute Vase|The good vase", "Der Fluch|The curse", "Die Tür|The door"),
    SCHRITTE("Je mehr du davon machst, desto mehr lässt du zurück.|The more you make, the more you leave behind.", "Schritte|Footsteps", "Schulden|Debts", "Feinde|Enemies", "Ausreden|Excuses"),
    KERZE("Jung ist sie groß, alt ist sie klein, und sie weint bei der Arbeit.|Tall when young, short when old, and it weeps at work.", "Eine Kerze|A candle", "Eine Zwergin|A dwarf", "Ein Lehrling|An apprentice", "Eine Zwiebel|An onion"),
    KAMM("Er hat viele Zähne und beißt nie.|It has many teeth and never bites.", "Ein Kamm|A comb", "Ein höflicher Vampir|A polite vampire", "Ein altes Krokodil|An old crocodile", "Eine Säge|A saw"),
    NAME("Er gehört dir, aber die anderen benutzen ihn viel öfter.|It belongs to you, yet others use it far more often.", "Dein Name|Your name", "Dein Gold|Your gold", "Dein Bett|Your bed", "Dein Bier|Your beer"),
    BETT("Es hat vier Beine und einen Kopf, aber gehen kann es nicht.|It has four legs and a head but cannot walk.", "Ein Bett|A bed", "Ein Troll nach dem Fest|A troll after the feast", "Ein Reittier im Streik|A mount on strike", "Ein Stuhl|A chair"),
    MORGEN("Es kommt immer und ist nie da.|It is always coming and never here.", "Morgen|Tomorrow", "Die Verstärkung|The reinforcements", "Der Handwerker|The repairman", "Der Frühling|Spring"),
    BRUNNEN("Hinunter geht er leer, hinauf kommt er voll. Und er torkelt nicht einmal.|Goes down empty, comes up full. And does not even stagger.", "Der Eimer im Brunnen|The bucket in the well", "Ein Zwerg im Keller|A dwarf in the cellar", "Ein Sarg|A coffin", "Der Schatzmeister|The treasurer"),
    GEHEIMNIS("Hast du es, willst du es teilen. Teilst du es, hast du es nicht mehr.|If you have it, you want to share it. Share it and it is gone.", "Ein Geheimnis|A secret", "Einen Kuchen|A cake", "Schnupfen|A cold", "Einen Fluch|A curse"),
    ALTER("Es geht immer nur hinauf und kommt nie wieder herunter.|It only ever goes up and never comes back down.", "Dein Alter|Your age", "Der Brotpreis|The price of bread", "Ein Wichtel im Baum|An imp in a tree", "Der Rauch|Smoke");

    val ask: String get() = bi(askRaw)
    private val raw = answersRaw.toList()
    val answers: List<String> get() = raw.map { bi(it) }
}

/** Neuer Tag: Der alte Stein versinkt, vielleicht wächst anderswo ein neuer. */
internal fun Game.puzzleNewDay() {
    puzzle = null
    if (!Puzzle.appears(day)) return
    val spots = room.indices.filter { i ->
        val x = i % W; val y = i / W
        own(x, y) && tiles[i] == Tile.FLOOR && building[i] < 0 && trap[i] < 0 && dist(x.toFloat(), y.toFloat(), heartX.toFloat(), heartY.toFloat()) in 2.5f..8f
    }
    val i = spots.randomOrNull(looseRng) ?: return
    val p = Puzzle(PuzzleKind.entries.random(looseRng), looseRng.nextInt(), day, i % W, i / W)
    puzzle = p
    if (puzzlesSeen++ == 0) cards.addLast(Card(tr("Ein Stein mit Gesicht", "A Stone with a Face"),
        tr("Über Nacht ist nahe dem Herzstein ein Rätselstein aus dem Boden gewachsen. Tippe ihn an: Löst du sein Rätsel, zahlt er. Liegst du daneben, wird er albern. Morgen ist er wieder weg.",
            "Overnight a riddle stone grew from the floor near the Heartstone. Tap it: solve its riddle and it pays. Get it wrong and it turns silly. Tomorrow it is gone."), CardKind.INFO, "🗿"))
    log(tr("Ein Rätselstein ist gewachsen: ${p.kind.label}. Preis: ${p.prize.label}.", "A riddle stone has grown: ${p.kind.label}. Prize: ${p.prize.label}."))
}

fun Game.prizeGold(): Int = (80 + day * 12).coerceAtMost(260)

/** Ein Tipp im Rätsel. Ist es gelöst oder verpatzt, verschwindet der Stein und [puzzleNote] sagt, was geschah. */
fun Game.pressPuzzle(n: Int): PuzzleStep {
    val p = puzzle ?: return PuzzleStep.WEITER
    val step = p.press(n)
    if (step == PuzzleStep.GELOEST) {
        puzzlesSolved++
        stats.values[Stat.RAETSEL.ordinal]++
        val got = when (p.prize) {
            PuzzlePrize.GOLD -> { gold += prizeGold(); tr("${prizeGold()} Gold", "${prizeGold()} gold") }
            PuzzlePrize.ESSENZ -> { essence += 40f; tr("40 Essenz", "40 essence") }
            PuzzlePrize.FORSCHUNG -> { research += 30f; tr("30 Forschung", "30 research") }
            PuzzlePrize.RELIKT -> { relics++; tr("ein Relikt", "a relic") }
            PuzzlePrize.ARTEFAKT -> {
                val taken = creatures.mapNotNull { it.trinket } + drops.map { it.trinket }
                val t = Trinket.entries.filter { it !in taken }.randomOrNull(looseRng) ?: Trinket.entries.random(looseRng)
                drops += TrinketDrop(t, p.x + 0.5f, p.y + 0.5f)
                tr("${t.label} (liegt am Boden)", "${t.label} (on the floor)")
            }
        }
        clampResources()
        puzzleNote = tr("Der Stein knirscht anerkennend: $got.", "The stone grinds approvingly: $got.")
        effects += Effect(EffectKind.TEXT, p.x + 0.5f, p.y - 0.3f, 0f, 0f, 0xFFFFD040.toInt(), 2f, 0f, tr("Gelöst!", "Solved!"))
    } else if (step == PuzzleStep.VERPATZT) {
        food = max(0f, food - 10f)
        // Er prustet vor Lachen, und zwar Schnaps.
        val wet = creatures.filter { it.available && !it.allied && it.mind.drunk <= 0f }.sortedBy { dist(it.x, it.y, p.x + 0.5f, p.y + 0.5f) }.take(2)
        for (c in wet) c.mind.drunk = 12f
        puzzleNote = when (wet.size) {
            0 -> tr("Falsch. Der Stein lacht, frisst 10 Nahrung und versinkt.", "Wrong. The stone laughs, eats 10 food and sinks.")
            else -> tr("Falsch. Der Stein frisst 10 Nahrung und prustet Schnaps über: ${wet.joinToString { it.name }}.", "Wrong. The stone eats 10 food and sprays liquor over: ${wet.joinToString { it.name }}.")
        }
        effects += Effect(EffectKind.TEXT, p.x + 0.5f, p.y - 0.3f, 0f, 0f, 0xFFFF8060.toInt(), 2f, 0f, tr("Hahaha!", "Hahaha!"))
    } else return step
    log(puzzleNote)
    puzzle = null
    return step
}

internal fun Game.puzzleJson(): JSONObject = JSONObject().put("seen", puzzlesSeen).put("solved", puzzlesSolved).apply {
    puzzle?.let { p -> put("kind", p.kind.name).put("seed", p.seed).put("level", p.level).put("at", JSONArray(listOf(p.x, p.y))).put("state", p.state).put("moves", p.moves).put("tries", p.tries) }
}

internal fun Game.readPuzzle(o: JSONObject?, dx: Int, dy: Int) {
    puzzle = null; puzzlesSeen = 0; puzzlesSolved = 0
    if (o == null) return
    puzzlesSeen = max(0, o.optInt("seen")); puzzlesSolved = max(0, o.optInt("solved"))
    val k = PuzzleKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return
    val at = o.optJSONArray("at") ?: return
    val x = at.optInt(0, -1) + dx; val y = at.optInt(1, -1) + dy
    if (!inside(x, y)) return
    val p = Puzzle(k, o.optInt("seed"), o.optInt("level").coerceIn(0, 9999), x, y)
    p.state = when (k) { PuzzleKind.FOLGE -> o.optInt("state").coerceIn(0, p.values.size - 1); PuzzleKind.WAAGE -> o.optInt("state") and 63; else -> o.optInt("state") and Puzzle.FULL }
    p.moves = o.optInt("moves").coerceIn(0, 20); p.tries = o.optInt("tries", 1).coerceIn(1, k.tries)
    if (k == PuzzleKind.LICHTER && (p.moves < 1 || p.state == Puzzle.FULL)) return
    puzzle = p
}
