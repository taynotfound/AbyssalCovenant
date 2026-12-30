package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Zwischenfälle: alberne Ereignisse, die trotzdem ins Spiel eingreifen. Jeder trifft Freund und Feind.
 * [critter]: Er läuft als Figur ([Caper]) über die Karte; sonst passiert er auf einen Schlag.
 */
enum class Mishap(private val labelRaw: String, private val infoRaw: String, val critter: Boolean, val speed: Float = 0f) {
    ZIEGE("Die Ziege|The Goat", "Eine Ziege rennt durch den Berg und rammt bis zu fünf Leute um, deine wie ihre. Umgerannte liegen 3 Sekunden, Reiter fliegen aus dem Sattel. Sie hatte keinen Grund.|A goat charges through the mountain and rams up to five people, yours and theirs. They are down for 3 seconds, riders are thrown. It had no reason.", true, 3.6f),
    FROSCH("Frosch im Gesicht|Frog in the Face", "Ein Frosch springt drei Leuten nacheinander ins Gesicht. Wer ihn trägt, sieht 4 Sekunden nichts und trifft nichts. Danach hätte er gern dich.|A frog jumps into three faces, one after another. Whoever wears it sees and hits nothing for 4 seconds. After that it would like yours.", true, 4.5f),
    ELSTER("Die Elster|The Magpie", "Eine Elster hat dein Gold gesehen und fliegt mit einem Schnabel voll davon. Tippe sie an, dann lässt sie alles fallen, auch das Gold von anderen.|A magpie has seen your gold and flies off with a beakful. Tap it and it drops everything, other people's gold included.", true, 2.6f),
    KAESE("Der große Käse|The Big Cheese", "Ein Käselaib rollt vom Herzstein los und walzt um, wer im Weg steht. Angreifer kostet das Leben, deine Leute nur die Würde. Wo er liegen bleibt, gibt es 25 Nahrung.|A wheel of cheese rolls out from the Heartstone and flattens whoever is in the way. It costs attackers health, your people only their dignity. Where it stops you get 25 food.", true, 4.2f),
    SCHWEIN("Die Sau ist los|Pig on the Loose", "Ein eingeöltes Schwein flitzt durch die Gänge. Deine Leute johlen, Angreifer rutschen 4 Sekunden lang auf der Spur aus. Tippst du es an, gibt es 20 Nahrung. Entwischt es, frisst es 15.|A greased pig races through the corridors. Your people cheer, attackers slip on its trail for 4 seconds. Tap it for 20 food. If it escapes, it eats 15.", true, 3f),
    NIESEN("Pfefferwolke|Pepper Cloud", "Jemand hat den Pfeffersack fallen lassen. Alle Angreifer niesen 1,5 Sekunden lang, die Hälfte deiner Leute auch. Betrunkene sind danach nüchtern und beleidigt.|Someone dropped the pepper sack. All attackers sneeze for 1.5 seconds, half your people do too. Drunks are sober afterwards, and offended.", false),
    DONNERBALKEN("Das Plumpsklo ist explodiert|The Outhouse Exploded", "Drei Felder im Umkreis ist nichts mehr, wie es war: Angreifer dort sind 6 Sekunden langsam und nicht zu heilen, deine Leute gekränkt. Wer weiter weg stand, lacht heute noch.|Within three tiles nothing is as it was: attackers there are slow and cannot be healed for 6 seconds, your people are hurt in their pride. Everyone farther away is still laughing.", false),
    STREIK("Wichtelstreik|Imp Strike", "Die Wichtel legen für 20 Sekunden die Arbeit nieder. Sie fordern mehr Pausen und weniger Schläge. Tippe einen an und zahle 10 Gold, dann ist sofort Ruhe.|The imps down tools for 20 seconds. They demand more breaks and fewer slaps. Tap one and pay 10 gold to settle it at once.", false);
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    companion object {
        const val FIRST = 240f
        const val PAUSE = 260f
        const val STRIKE = 20f
        const val STRIKE_GOLD = 10f
    }
}

/** Die Figur eines Zwischenfalls. */
class Caper(val kind: Mishap, var x: Float, var y: Float) {
    internal var path: List<Int> = emptyList()
    /** Zielfelder oder Opfer, die noch kommen. */
    internal var left = 5
    internal val met = HashSet<Any>()
    var facing = 1f
        internal set
    var age = 0f
        internal set
    /** Elster: Beute im Schnabel. */
    var loot = 0f
        internal set
    internal var done = false
}

/** So lange liegt, niest oder sucht eine Einheit und tut sonst nichts. */
internal fun Creature.floor(seconds: Float) { mind.dizzy = max(mind.dizzy, seconds); path = emptyList() }

/** Reiter abwerfen: Das Tier sucht sich danach selbst jemanden, der netter ist. */
private fun Game.throwOff(c: Creature): Boolean {
    if (c.mount == null) return false
    c.floor(1f)
    assignMounts()
    return true
}

private fun Game.pop(x: Float, y: Float, de: String, en: String, color: Int = 0xFFFFE080.toInt()) {
    effects += Effect(EffectKind.TEXT, x, y - 0.9f, 0f, 0f, color, 1.4f, 0f, tr(de, en))
}

private fun Game.floorTiles(): List<Int> {
    val from = neighbors(heartX, heartY).firstOrNull { (x, y) -> walkable(x, y) } ?: return emptyList()
    // Nur, was vom Herzstein aus zu Fuß erreichbar ist
    val seen = LinkedHashSet<Int>().apply { add(idx(from.first, from.second)) }; val q = ArrayDeque(seen)
    while (q.isNotEmpty()) { val i = q.removeFirst(); for ((x, y) in neighbors(i % W, i / W)) if (walkable(x, y) && own(x, y) && seen.add(idx(x, y))) q.add(idx(x, y)) }
    return seen.toList()
}

/** In Partien gegen andere ruht der Unfug: Dort soll niemand wegen einer Ziege verlieren. */
internal fun Game.updateMishaps(dt: Float) {
    if (strike > 0f) strike -= dt
    caper?.let { moveCaper(it, dt); if (it.done) caper = null }
    if (versus || !factionChosen) return
    mishapTimer -= dt
    if (mishapTimer > 0f || caper != null) return
    mishapTimer = Mishap.PAUSE + mishapRng.nextFloat() * 200f
    val k = Mishap.entries.filter { it.ordinal != lastMishap }.shuffled(mishapRng).firstOrNull { startMishap(it) }
    if (k == null) mishapTimer = 20f
}

/** Löst einen Zwischenfall aus; false, wenn dafür gerade niemand da ist. */
internal fun Game.startMishap(k: Mishap): Boolean {
    val folk = creatures.filter { it.fighting && !it.held && !it.allied }
    val r = mishapRng
    if (k == Mishap.STREIK) { if (imps.isEmpty()) return false; strike = Mishap.STRIKE; for (i in imps) i.path = emptyList() }
    else if (k == Mishap.ELSTER) {
        if (gold < 20f) return false
        caper = Caper(k, ox + 1f, oy + 1f + r.nextInt(6))
    } else {
        if (folk.isEmpty()) return false
        val floor = floorTiles(); if (floor.size < 12) return false
        fun far(x: Float, y: Float) = floor.shuffled(r).take(12).maxBy { dist(it % W + 0.5f, it / W + 0.5f, x, y) }
        when (k) {
            Mishap.ZIEGE, Mishap.SCHWEIN, Mishap.FROSCH -> {
                val v = folk.random(r); val s = far(v.x, v.y)
                caper = Caper(k, s % W + 0.5f, s / W + 0.5f).also { if (k == Mishap.FROSCH) it.left = 3; if (k == Mishap.SCHWEIN) it.left = 4 }
            }
            Mishap.KAESE -> {
                val s = floor.first(); val end = floor.last() // der Weg wächst nach außen: das letzte Feld ist das fernste
                caper = Caper(k, s % W + 0.5f, s / W + 0.5f).also { it.path = bfsPath(s, end); if (it.path.isEmpty()) return false }
            }
            Mishap.NIESEN -> {
                for (h in heroes) { if (!h.boss) h.stun = max(h.stun, 1.5f); h.mind.drunk = 0f }
                for (c in folk) { if (r.nextBoolean()) { c.floor(1.5f); if (r.nextInt(3) == 0) c.mind.feel(null, "HATSCHI!|ACHOO!", 2f) }; if (c.mind.drunk > 0f) { c.mind.drunk = 0f; c.mind.feel(Emote.WUT, "Wer hat mich nüchtern gemacht?!|Who sobered me up?!") } }
                pop(folk[0].x, folk[0].y, "HATSCHI!", "ACHOO!")
            }
            Mishap.DONNERBALKEN -> {
                val v = heroes.randomOrNull(r)?.let { it.x to it.y } ?: folk.random(r).let { it.x to it.y }
                effects += Effect(EffectKind.SPELL, v.first, v.second, 0f, 0f, 0xFF6B4A1E.toInt(), 1.2f, 3f)
                effects += Effect(EffectKind.IMPACT, v.first, v.second, 0f, 0f, 0xFF6B4A1E.toInt(), 0.5f, 2f)
                pop(v.first, v.second, "PLATSCH!", "SPLAT!", 0xFFB07850.toInt())
                for (h in heroes) if (dist(h.x, h.y, v.first, v.second) <= 3f) { h.slow = max(h.slow, 6f); h.healBlock = max(h.healBlock, 6f); h.mind.feel(Emote.TRAUER, "Mund zu! MUND ZU!|Mouth shut! MOUTH SHUT!") }
                var said = false
                for (c in folk) if (dist(c.x, c.y, v.first, v.second) <= 3f) { c.mind.cheer = max(0f, c.mind.cheer - 6f); c.mind.feel(Emote.TRAUER, if (said) null else "Ich war noch nicht fertig.|I wasn't finished."); said = true }
                    else { c.mind.cheer = min(100f, c.mind.cheer + 4f); if (r.nextInt(3) == 0) c.mind.feel(Emote.FREUDE) }
            }
            else -> return false
        }
    }
    lastMishap = k.ordinal
    mishapsSeen++
    if (mishapNews.size < 3) mishapNews.addLast(k)
    log(tr("Zwischenfall: ${k.label}.", "Mishap: ${k.label}."))
    return true
}

private fun Game.moveCaper(m: Caper, dt: Float) {
    m.age += dt
    if (m.age > 40f) { leave(m); return }
    if (m.kind == Mishap.ELSTER) { flyMagpie(m, dt); return }
    if (m.path.isEmpty()) nextGoal(m)
    if (m.done) return
    val goal = m.path.firstOrNull() ?: return
    if (step(m, goal % W + 0.5f, goal / W + 0.5f, dt)) {
        m.path = m.path.drop(1)
        if (m.path.isEmpty() && m.kind == Mishap.KAESE) {
            food += 25f; clampResources(); m.done = true
            pop(m.x, m.y, "+25 Nahrung. Leicht staubig.", "+25 food. Slightly dusty."); return
        }
    }
    val dx = m.facing * 1f
    for (c in creatures.toList()) if (c.fighting && !c.held && !c.posted && c !in m.met && dist(c.x, c.y, m.x, m.y) < 0.6f) { m.met += c; bump(m, c, dx) }
    for (h in heroes.toList()) if (h.gear == null && h !in m.met && dist(h.x, h.y, m.x, m.y) < 0.6f) { m.met += h; bump(m, h, dx) }
}

/** Ein Stück auf (x, y) zu; true, wenn angekommen. */
private fun Game.step(m: Caper, x: Float, y: Float, dt: Float): Boolean {
    val dx = x - m.x; val dy = y - m.y; val d = hypot(dx, dy); val s = m.kind.speed * dt
    if (abs(dx) > 0.05f) m.facing = if (dx > 0) 1f else -1f
    if (d <= s) { m.x = x; m.y = y; return true }
    m.x += dx / d * s; m.y += dy / d * s
    return false
}

/** Ziege und Frosch suchen sich das nächste Opfer, das Schwein irgendein fernes Feld. */
private fun Game.nextGoal(m: Caper) {
    if (m.left <= 0) { leave(m); return }
    val here = idx(m.x.toInt(), m.y.toInt())
    val spots = if (m.kind == Mishap.SCHWEIN) { m.left--; floorTiles().shuffled(mishapRng).take(6).sortedByDescending { dist(it % W + 0.5f, it / W + 0.5f, m.x, m.y) } }
        else (creatures.filter { it.fighting && !it.held && !it.posted && it !in m.met }.map { it.x to it.y } + heroes.filter { it.gear == null && it !in m.met }.map { it.x to it.y })
            .sortedBy { (x, y) -> dist(x, y, m.x, m.y) }.take(6).map { (x, y) -> idx(x.toInt(), y.toInt()) }
    m.path = spots.firstNotNullOfOrNull { s -> (if (s == here) listOf(s) else bfsPath(here, s)).takeIf { it.isNotEmpty() } } ?: run { leave(m); return }
    // Nur ein paar Schritte: Opfer laufen weiter, also öfter neu zielen
    if (m.kind != Mishap.SCHWEIN) m.path = m.path.take(3)
}

private fun Game.leave(m: Caper) {
    m.done = true
    when (m.kind) {
        Mishap.ZIEGE -> pop(m.x, m.y, "Mäh.", "Baa.")
        Mishap.FROSCH -> frogOnScreen++
        Mishap.SCHWEIN -> { food = max(0f, food - 15f); pop(m.x, m.y, "Schwein weg. −15 Nahrung", "Pig gone. −15 food", 0xFFFF8060.toInt()) }
        else -> {}
    }
}

private fun Game.shove(x: Float, y: Float, dx: Float): Float = if (walkable((x + dx).toInt(), y.toInt())) x + dx else x

private fun Game.bump(m: Caper, c: Creature, dx: Float) {
    when (m.kind) {
        Mishap.ZIEGE -> {
            val rider = throwOff(c)
            c.x = shove(c.x, c.y, dx); c.floor(3f); m.left--; m.path = emptyList()
            effects += Effect(EffectKind.SLAP, c.x, c.y, 0f, 0f, 0xFFFFFFFF.toInt(), 0.3f)
            c.mind.feel(Emote.WUT, if (rider) "Mein Pferd hat gelacht!|My mount laughed at me!" else listOf("Woher kam die?!|Where did that come from?!", "Sie hat mir in die Augen gesehen.|It looked me in the eye.", "Mein Steißbein!|My tailbone!").random(mishapRng))
        }
        Mishap.FROSCH -> { c.floor(4f); c.mind.frog = 4f; m.left--; m.path = emptyList(); c.mind.feel(null, listOf("Mpf! MPF!|Mmf! MMF!", "Es ist feucht! Warum ist es feucht?|It's moist! Why is it moist?", "Er hat mich geküsst.|It kissed me.").random(mishapRng)) }
        Mishap.KAESE -> { throwOff(c); c.floor(1.5f); if (mishapRng.nextInt(3) == 0) c.mind.feel(null, listOf("Überfahren. Von Gouda.|Run over. By Gouda.", "Mir nach, dem Käse nach!|After me, after the cheese!").random(mishapRng)) }
        Mishap.SCHWEIN -> { c.mind.cheer = min(100f, c.mind.cheer + 6f); c.mind.feel(Emote.FREUDE, if (mishapRng.nextInt(3) == 0) "HALTET DIE SAU!|CATCH THAT PIG!" else null) }
        else -> {}
    }
}

private fun Game.bump(m: Caper, h: Hero, dx: Float) {
    when (m.kind) {
        Mishap.ZIEGE -> {
            h.x = shove(h.x, h.y, dx); h.stun = max(h.stun, if (h.boss) 1f else 3f); m.left--; m.path = emptyList()
            h.mind.feel(Emote.WUT, "Die haben eine ZIEGE!|They've got a GOAT!")
            blaming(Fatality.KEGELN) { hurtHero(h, 8f, DamageType.WUCHT) }
        }
        Mishap.FROSCH -> { h.blind = max(h.blind, if (h.boss) 1.5f else 4f); h.mind.frog = h.blind; m.left--; m.path = emptyList(); h.mind.feel(null, "Nimm ihn weg! NIMM IHN WEG!|Get it off! GET IT OFF!") }
        Mishap.KAESE -> { h.stun = max(h.stun, 1f); blaming(Fatality.BRIEFMARKE) { hurtHero(h, 20f, DamageType.WUCHT) } }
        Mishap.SCHWEIN -> { h.slow = max(h.slow, 4f); h.mind.feel(null, "Wer ölt denn ein Schwein ein?|Who greases a pig?") }
        else -> {}
    }
}

private fun Game.flyMagpie(m: Caper, dt: Float) {
    if (m.loot <= 0f) {
        if (!step(m, heartX + 0.5f, heartY - 0.6f, dt)) return
        m.loot = min(40f, gold * 0.1f).coerceAtMost(gold); gold -= m.loot
        if (m.loot <= 0f) m.done = true
        pop(m.x, m.y, "Meins! −${m.loot.toInt()} Gold", "Mine! −${m.loot.toInt()} gold", 0xFFFF8060.toInt())
    } else if (step(m, ox + 0.5f, oy + 0.5f, dt)) m.done = true
}

/** Finger auf eine Figur des Zwischenfalls oder einen streikenden Wichtel; null: da war nichts, sonst die Meldung. */
fun Game.tapMishap(x: Float, y: Float): String? {
    if (strike > 0f && imps.any { dist(it.x, it.y, x, y) < 0.7f }) {
        if (gold < Mishap.STRIKE_GOLD) return tr("Die Wichtel wollen Bargeld. ${Mishap.STRIKE_GOLD.toInt()} Gold.", "The imps want cash. ${Mishap.STRIKE_GOLD.toInt()} gold.")
        gold -= Mishap.STRIKE_GOLD; strike = 0f
        return tr("Einigung! Die Wichtel arbeiten wieder. Genau wie vorher.", "Settled! The imps are back at work. Exactly as before.")
    }
    val m = caper?.takeIf { dist(it.x, it.y, x, y) < 0.9f } ?: return null
    return when (m.kind) {
        Mishap.ELSTER -> {
            m.done = true; caper = null
            if (m.loot <= 0f) tr("Verscheucht, bevor sie dein Gold fand.", "Shooed off before it found your gold.")
            else { val g = (m.loot + 15f).toInt(); gold += g; clampResources(); tr("$g Gold fallen herunter. 15 davon waren nie deine.", "$g gold drops down. 15 of it was never yours.") }
        }
        Mishap.SCHWEIN -> { m.done = true; caper = null; food += 20f; clampResources(); tr("Gefangen! 20 Nahrung und sehr fettige Hände.", "Caught it! 20 food and very greasy hands.") }
        Mishap.ZIEGE -> tr("Die Ziege sieht dich an. Lass es.", "The goat looks at you. Don't.")
        Mishap.FROSCH -> tr("Quak.", "Ribbit.")
        else -> tr("Man hält einen rollenden Käse nicht auf.", "You do not stop a rolling cheese.")
    }
}

internal fun Game.mishapJson(): JSONObject = JSONObject().put("t", mishapTimer.toInt()).put("n", mishapsSeen).put("last", lastMishap)

internal fun Game.readMishaps(o: JSONObject?) {
    if (o == null) return
    mishapTimer = o.optInt("t", Mishap.FIRST.toInt()).coerceIn(0, 600).toFloat(); mishapsSeen = max(0, o.optInt("n")); lastMishap = o.optInt("last", -1)
}
