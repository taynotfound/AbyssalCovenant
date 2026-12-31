package de.taymaerz.abyssal.core

import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

// =====================================================================
// Nachleben
// =====================================================================

/**
 * Spielart nach dem Grundgedanken von „Afterlife“ für Battle for Wesnoth (Vasya N.): Es kommt keine Lichtwacht, sondern
 * ein Gegenüber. In jeder Runde werden alle Kämpfer beider Seiten kopiert, und die Kopien fallen beim anderen ein. Sie
 * fangen bei gut einem Drittel ihrer Stärke an und werden mit jeder Runde stärker. Wer länger steht, gewinnt.
 *
 * Eigene Zutat: Wer fällt, geht als Schatten in voller Stärke mit der nächsten Runde hinüber.
 */
class Widerpart(val faction: Faction, val name: String) {
    /** Sein Herzstein, 0 bis 100. */
    var heart = 100f
    val army = mutableListOf<Body>()
    /** Schaden, der in der laufenden Runde noch auf ihn zukommt. */
    var pending = 0f; internal set
    /** Stand vor der Runde: Lässt sich die laufende Runde nicht wieder aufstellen, beginnt sie von hier. */
    internal var before = 100f
    internal var losses = 0
    /** Was in der letzten Runde drüben geschah. */
    var lastSent = 0; internal set
    var lastHurt = 0; internal set
}

/** Eine Kopie, die noch durchs Tor muss. */
class Echo(val body: Body, val hp: Float, val attack: Float)

object Afterlife {
    const val START = 0.35f
    /** So viel Herz kann eine Runde höchstens kosten: Niemand fällt auf einen Schlag. */
    const val MAX_HURT = 20f
    const val DRIP = 25f
    const val MAX_ARMY = 26
    val NAMES = listOf("Der Andere|The Other", "Dein Vetter von drüben|Your cousin from beyond", "Tante Morgana|Aunt Morgana", "Der Vormieter|The Previous Tenant", "Du, aber mit Bart|You, but with a beard")
}

/** Gilt das Nachleben in dieser Partie? Mit Mitspielern nie. */
val Game.inAfterlife: Boolean get() = winRule == WinRule.NACHLEBEN && !versus

/** Stärke der Kopien in Runde [i] (ab 0). Kurze Partien steigen schneller. */
fun Game.echoStrength(i: Int = waveIndex): Float = Afterlife.START + i * (0.75f / max(1, waveCount - 1)).coerceIn(0.03f, 0.1f)

/** Das Gegenüber; entsteht, sobald die eigene Fraktion feststeht. */
fun Game.meetWiderpart(): Widerpart? {
    if (!inAfterlife || !factionChosen) return null
    return widerpart ?: run {
        val r = Random(layoutSeed xor 0xAF7E11FEL)
        val pool = Faction.entries.filter { it != faction && fightersOf(it).isNotEmpty() }
        Widerpart(pool[r.nextInt(pool.size)], Afterlife.NAMES[r.nextInt(Afterlife.NAMES.size)]).also { w ->
            repeat(max(2, (3 * difficulty.heroes).roundToInt())) { w.army += recruit(w, 0) }
            widerpart = w
        }
    }
}

private fun fightersOf(f: Faction) = rosterOf(f).filter { it.stats.attack > 0f && it.stats.role != Role.BELAGERER }

/** Anfangs kommen die Schwachen, später auch die Starken seiner Fraktion. */
private fun Game.recruit(w: Widerpart, i: Int): Body {
    val pool = fightersOf(w.faction).sortedBy { it.stats.hp * it.stats.attack }
    val open = (1 + i / 2 + pool.size / 3).coerceIn(1, pool.size)
    return pool[afterRng.nextInt(open)]
}

private fun Game.otherLevel(i: Int = waveIndex) = 1f + 0.05f * i
private fun might(hp: Float, atk: Float) = hp * atk

/** Wie viel Herz die eigenen Kopien drüben kosten, gemessen an Zahl und Kraft beider Heere. */
internal fun Game.echoHurt(w: Widerpart): Float {
    val p = echoStrength(); val mine = creatures.filter { it.fighting && !it.allied }
    val hp = mine.sumOf { it.maxHp.toDouble() }.toFloat() * p + shades.sumOf { it.stats.hp.toDouble() }.toFloat()
    val atk = mine.sumOf { it.attack.toDouble() }.toFloat() * p + shades.sumOf { it.stats.attack.toDouble() }.toFloat()
    val l = otherLevel()
    val wall = might(w.army.sumOf { it.stats.hp.toDouble() }.toFloat() * l, w.army.sumOf { it.stats.attack.toDouble() }.toFloat() * l) * 1.3f
    return (50f * (might(hp, atk) / max(1f, wall) - 0.1f)).coerceIn(0f, Afterlife.MAX_HURT)
}

/** Eine Runde beginnt: Beide Heere werden kopiert und fallen beim anderen ein. */
internal fun Game.startExchange() {
    val w = meetWiderpart() ?: return
    if (waveActive || waveIndex >= waveCount) return
    waveCallEvents++; waveActive = true; spawnTimer = 0f
    waveQueue.clear(); stairQueue.clear(); echoes.clear()
    val p = echoStrength(); val l = otherLevel() * p
    val marching = w.army + List(extraHeroes.also { extraHeroes = 0 }) { recruit(w, waveIndex) }
    for (b in marching.sortedBy { it.stats.role.ordinal }) echoes += Echo(b, b.stats.hp * l * difficulty.hp, b.stats.attack * l)
    w.before = w.heart; w.pending = echoHurt(w)
    w.lastHurt = w.pending.roundToInt()
    w.lastSent = creatures.count { it.fighting && !it.allied } + shades.size
    w.losses = (w.army.size * w.pending / 50f).toInt().coerceAtMost(w.army.size - 1)
    val pct = (p * 100).roundToInt()
    log(tr("Runde ${waveIndex + 1}: ${echoes.size} Kopien stehen am Tor!", "Round ${waveIndex + 1}: ${echoes.size} copies are at the gate!"))
    cards.addLast(Card(tr("Runde ${waveIndex + 1}: Die Kopien kommen!", "Round ${waveIndex + 1}: the Copies Are Coming!"),
        tr("${bi(w.name)} schickt ${echoes.size} Kopien seiner Leute (${w.faction.label}) mit $pct % ihrer Kraft. Gleichzeitig fallen bei ihm ${w.lastSent} von deinen ein" + (if (shades.isEmpty()) "." else ", darunter ${shades.size} Schatten deiner Gefallenen in voller Stärke."),
            "${bi(w.name)} sends ${echoes.size} copies of their people (${w.faction.label}) at $pct % of their strength. At the same time ${w.lastSent} of yours invade them" + (if (shades.isEmpty()) "." else ", among them ${shades.size} shades of your fallen at full strength.")), CardKind.BAD, "👻"))
}

/** Lässt die nächste Kopie durchs Tor. */
internal fun Game.releaseEcho() {
    val e = echoes.removeFirstOrNull() ?: return
    val type = Warfront.heroFor(e.body)
    val h = Hero(type, gateX + 0.5f, gateY + 0.5f)
    h.look = e.body; h.echo = true
    h.maxHp = max(1f, e.hp); h.hp = h.maxHp; h.atk = e.attack / type.stats.attack
    heroes += h
}

/** Läuft während der Runde: Drüben wird zur selben Zeit gekämpft. */
internal fun Game.updateAfterlife(dt: Float) {
    if (!inAfterlife || victory || gameOver) return
    val w = meetWiderpart() ?: return
    if (!waveActive || w.pending <= 0f) return
    val hit = min(w.pending, dt * max(0.4f, w.lastHurt / Afterlife.DRIP))
    w.pending -= hit; w.heart -= hit
    if (w.heart <= 0f) { w.heart = 0f; w.pending = 0f; win(WinKind.AFTERLIFE) }
}

/** Alle Kopien sind zerschlagen. Liefert den Bericht von drüben. */
internal fun Game.endExchange(): String {
    val w = meetWiderpart() ?: return ""
    w.heart = max(0f, w.heart - w.pending); w.pending = 0f
    repeat(w.losses) { if (w.army.size > 1) w.army.removeAt(afterRng.nextInt(w.army.size)) }
    val lost = w.losses; w.losses = 0; shades.clear()
    if (w.heart > 0f) w.heart = min(100f, w.heart + 3f)
    repeat(((1.3f + waveIndex * 0.12f) * difficulty.heroes).roundToInt().coerceAtLeast(1)) { if (w.army.size < Afterlife.MAX_ARMY) w.army += recruit(w, waveIndex) }
    return tr("Deine Kopien haben ${bi(w.name)} ${w.lastHurt} Herz und $lost Leute gekostet. Sein Herzstein steht bei ${w.heart.roundToInt()} %. Die nächsten Kopien kommen mit ${(echoStrength(waveIndex + 1) * 100).roundToInt()} % Kraft, auf beiden Seiten.",
        "Your copies cost ${bi(w.name)} ${w.lastHurt} heart and $lost people. Their Heartstone stands at ${w.heart.roundToInt()} %. The next copies come at ${(echoStrength(waveIndex + 1) * 100).roundToInt()} % strength, on both sides.")
}

/** Nach der letzten Runde stehen beide noch: Dann zählt, wessen Herzstein heiler ist. */
internal fun Game.afterlifeVerdict() {
    if (victory || gameOver) return
    val w = meetWiderpart() ?: return
    val mine = heartHp / heartMax * 100f
    if (w.heart <= mine) { win(WinKind.AFTERLIFE); return }
    gameOver = true
    cards.addLast(Card(tr("Ausgezählt", "Outlasted"), tr("Alle Runden sind vorbei, und ${bi(w.name)} steht besser da: ${w.heart.roundToInt()} % Herz gegen deine ${mine.roundToInt()} %. Du ziehst um. Nach drüben.",
        "All rounds are over, and ${bi(w.name)} is better off: ${w.heart.roundToInt()} % heart against your ${mine.roundToInt()} %. You are moving. To the other side."), CardKind.MAJOR, "💀"))
}

internal fun Game.afterlifeJson(): JSONObject? = widerpart?.let { w ->
    JSONObject().apply {
        put("faction", w.faction.name); put("name", w.name); put("heart", (if (waveActive) w.before else w.heart).toDouble())
        put("army", JSONArray(w.army.map { it.name })); put("shades", JSONArray(shades.map { it.name }))
        put("sent", w.lastSent); put("hurt", w.lastHurt)
    }
}

internal fun Game.readAfterlife(o: JSONObject?) {
    o ?: return
    fun bodies(k: String) = o.optJSONArray(k)?.let { a -> (0 until min(a.length(), 60)).mapNotNull { i -> Body.entries.firstOrNull { it.name == a.optString(i) } } } ?: emptyList()
    val f = Faction.entries.firstOrNull { it.name == o.optString("faction") } ?: return
    widerpart = Widerpart(f, o.optString("name").takeIf { it in Afterlife.NAMES } ?: Afterlife.NAMES[0]).also { w ->
        w.heart = o.optDouble("heart", 100.0).toFloat().coerceIn(1f, 100f); w.army += bodies("army")
        if (w.army.isEmpty()) w.army += recruit(w, waveIndex)
        w.lastSent = o.optInt("sent"); w.lastHurt = o.optInt("hurt")
    }
    shades += bodies("shades")
}
