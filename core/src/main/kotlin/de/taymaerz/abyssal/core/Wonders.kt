package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** Wem ein neutrales Gebäude gerade dient. */
enum class Holder { NIEMAND, DU, FEIND }

/**
 * Neutrale Gebäude, die über Nacht auftauchen und zwei Tage bleiben. Wer zuletzt allein davorstand, dem dienen sie:
 * dir oder den Angreifern. [info] sagt beides.
 */
enum class WonderKind(private val labelRaw: String, private val infoRaw: String) {
    JAHRMARKT("Der Wanderjahrmarkt|The Travelling Fair", "Dir bringt er 0,4 Gold je Sekunde und gute Laune im ganzen Berg. Den Feinden verkauft er Bratwurst: Jeder Angreifer heilt 1 Leben je Sekunde.|For you it earns 0.4 gold per second and good spirits throughout the mountain. To the enemy it sells sausages: every attacker heals 1 health per second."),
    HEILQUELLE("Die lauwarme Quelle|The Lukewarm Spring", "Wer zum Besitzer gehört und höchstens fünf Felder entfernt ist, heilt 3 % je Sekunde. Fragt nicht, warum sie lauwarm ist.|Anyone on the holder's side within five tiles heals 3 % per second. Don't ask why it is lukewarm."),
    KRIEGSTROMMEL("Die Trommel ohne Trommler|The Drum Without a Drummer", "Sie schlägt von selbst. Die Seite des Besitzers macht im ganzen Berg 15 % mehr Schaden.|It beats by itself. The holder's side deals 15 % more damage throughout the mountain."),
    GALGEN("Galgen mit Aussicht|Gallows with a View", "Der Gehängte erzählt jedem, wie es weitergeht. Gegner des Besitzers sind im Umkreis von sechs Feldern langsamer.|The hanged man tells everyone how it ends. Enemies of the holder are slower within six tiles."),
    HEXENHAUS("Haus auf Hühnerfüßen|The House on Chicken Legs", "Alle 15 Sekunden trifft der Blick der Alten den nächsten Gegner des Besitzers: Angreifer werden 6 Sekunden zum Huhn, deine Leute fallen 4 Sekunden um.|Every 15 seconds the old woman's gaze strikes the holder's nearest enemy: attackers become chickens for 6 seconds, your people keel over for 4."),
    GOLDESEL("Der verstopfte Goldesel|The Constipated Gold Donkey", "Dir lässt er alle 20 Sekunden 15 Gold fallen, mit Geräusch. Hält ihn der Feind, frisst er dir ebenso oft 8 Gold weg.|For you it drops 15 gold every 20 seconds, audibly. If the enemy holds it, it eats 8 of your gold just as often."),
    BLITZTURM("Turm des beleidigten Zauberers|Tower of the Offended Wizard", "Alle 4 Sekunden ein Blitz mit 22 Schaden auf den nächsten Gegner des Besitzers, bis sieben Felder weit. Gehört er niemandem, trifft es irgendwen.|Every 4 seconds a bolt of 22 damage at the holder's nearest enemy, up to seven tiles away. If nobody holds it, it hits just anybody."),
    GLUECKSRAD("Das unehrliche Glücksrad|The Dishonest Wheel of Fortune", "Gehört es dir, darfst du einmal am Tag drehen. Gewinne gibt es wirklich. Hält es der Feind, drehen sie: Nach jedem Morgengrauen fehlen dir 20 Gold.|If you hold it, you may spin once a day. There really are prizes. If the enemy holds it, they spin: after every dawn you are 20 gold short.");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    companion object {
        const val DAYS = 2
        const val REACH = 1.8f
        const val MAX = 2
        /** So viele Leute gehen los, wenn du es besetzen lässt. */
        const val PARTY = 3
        /** Nach dem zweiten Tag, danach etwa an zwei von drei Tagen. */
        internal fun appears(day: Int, roll: Int) = day >= 2 && (day == 2 || roll % 3 != 0)
    }
}

class Wonder(val kind: WonderKind, val x: Int, val y: Int, val until: Int) {
    var holder = Holder.NIEMAND
        internal set
    internal var timer = 0f
    /** Glücksrad: Tag der letzten Drehung. */
    internal var spun = 0
    /** Für die Zeichnung: Zeit seit der letzten Wirkung. */
    var since = 99f
        internal set
    val cx: Float get() = x + 0.5f
    val cy: Float get() = y + 0.5f
}

fun Game.wonderHeld(k: WonderKind, by: Holder): Boolean = wonders.any { it.kind == k && it.holder == by }

/** Trommel: Schaden der eigenen Leute und der Angreifer. */
internal fun Game.wonderMight(): Float = if (wonderHeld(WonderKind.KRIEGSTROMMEL, Holder.DU)) 1.15f else 1f
internal fun Game.wonderFoeMight(): Float = if (wonderHeld(WonderKind.KRIEGSTROMMEL, Holder.FEIND)) 1.15f else 1f

/** Morgengrauen: Abgelaufene ziehen weiter, vielleicht steht ein neues da. */
internal fun Game.wondersNewDay() {
    for (w in wonders.filter { it.kind == WonderKind.GLUECKSRAD && it.holder == Holder.FEIND }) { gold = max(0f, gold - 20f); w.since = 0f; log(tr("Der Feind hat am Glücksrad gedreht: 20 Gold sind weg.", "The enemy spun the wheel: 20 gold are gone.")) }
    for (w in wonders.filter { it.until <= day }) { wonders -= w; log(tr("${w.kind.label} ist über Nacht weitergezogen.", "${w.kind.label} moved on overnight.")) }
    if (wonders.size < WonderKind.MAX && WonderKind.appears(day, wonderRng.nextInt(3))) raiseWonder(WonderKind.entries.filter { k -> wonders.none { it.kind == k } && k.ordinal != lastWonder }.random(wonderRng))
}

internal fun Game.raiseWonder(k: WonderKind): Wonder? {
    val spots = room.indices.filter { i ->
        val x = i % W; val y = i / W
        own(x, y) && tiles[i] == Tile.FLOOR && room[i] < 0 && building[i] < 0 && trap[i] < 0 && !(puzzle?.let { it.x == x && it.y == y } ?: false) &&
            wonders.none { dist(it.x.toFloat(), it.y.toFloat(), x.toFloat(), y.toFloat()) < 5f } && dist(x.toFloat(), y.toFloat(), heartX.toFloat(), heartY.toFloat()) in 4f..18f
    }
    val i = spots.randomOrNull(wonderRng) ?: return null
    val w = Wonder(k, i % W, i / W, day + WonderKind.DAYS)
    wonders += w; lastWonder = k.ordinal; wondersSeen++
    effects += Effect(EffectKind.SPELL, w.cx, w.cy, 0f, 0f, 0xFFFFD040.toInt(), 1.2f, 2f)
    cards.addLast(Card(tr("Über Nacht: ${k.label}", "Overnight: ${k.label}"),
        tr("${k.info}\n\nEs gehört, wer zuletzt allein davorstand. Tippe es an, um Leute hinzuschicken. In zwei Tagen ist es wieder weg.", "${k.info}\n\nIt belongs to whoever last stood before it alone. Tap it to send people. In two days it is gone."), CardKind.INFO, "🏛"))
    log(tr("Aufgetaucht: ${k.label}.", "Appeared: ${k.label}."))
    return w
}

internal fun Game.updateWonders(dt: Float) {
    if (wonders.isEmpty()) return
    for (w in wonders.toList()) {
        val i = idx(w.x, w.y)
        if (tiles[i] != Tile.FLOOR || building[i] >= 0 || trap[i] >= 0 || room[i] >= 0) { wonders -= w; log(tr("${w.kind.label} wurde überbaut und geht beleidigt.", "${w.kind.label} was built over and leaves in a huff.")); continue }
        w.since += dt; w.timer += dt
        val folk = creatures.filter { it.fighting && !it.held && it.mind.dizzy <= 0f }
        contest(w, folk)
        when (w.kind) {
            WonderKind.JAHRMARKT -> when (w.holder) {
                Holder.DU -> { gold = min(max(gold, storage), gold + 0.4f * dt); for (c in folk) c.mind.cheer = min(100f, c.mind.cheer + 0.6f * dt) }
                Holder.FEIND -> for (h in heroes) if (h.healBlock <= 0f) h.hp = min(h.maxHp, h.hp + dt)
                else -> {}
            }
            WonderKind.HEILQUELLE -> when (w.holder) {
                Holder.DU -> for (c in folk) if (near(w, c.x, c.y, 5f)) c.hp = min(c.maxHp, c.hp + c.maxHp * 0.03f * dt)
                Holder.FEIND -> for (h in heroes) if (h.healBlock <= 0f && near(w, h.x, h.y, 5f)) h.hp = min(h.maxHp, h.hp + h.maxHp * 0.03f * dt)
                else -> {}
            }
            WonderKind.GALGEN -> when (w.holder) {
                Holder.DU -> for (h in heroes) if (near(w, h.x, h.y, 6f)) h.slow = max(h.slow, 0.3f)
                Holder.FEIND -> for (c in folk) if (near(w, c.x, c.y, 6f)) c.gummed = max(c.gummed, 0.3f)
                else -> {}
            }
            WonderKind.HEXENHAUS -> if (w.timer >= 15f) {
                val done = when (w.holder) {
                    Holder.DU -> foe(w, 9f) { !it.boss && it.gear == null && it.look == null && it.hexed <= 0f }?.let { it.hexed = 6f; it.mind.feel(Emote.ANGST, "Gack?|Cluck?"); spark(w, it.x, it.y, 0xFF9CE07A.toInt()) }
                    Holder.FEIND -> folk.filter { near(w, it.x, it.y, 9f) && !it.isHerald }.minByOrNull { dist(it.x, it.y, w.cx, w.cy) }?.let { it.floor(4f); it.mind.feel(Emote.ANGST, "Sie hat gezwinkert.|She winked."); spark(w, it.x, it.y, 0xFF9CE07A.toInt()) }
                    else -> null
                }
                if (done != null) w.timer = 0f
            }
            WonderKind.GOLDESEL -> if (w.timer >= 20f && w.holder != Holder.NIEMAND) {
                w.timer = 0f; w.since = 0f
                val n = if (w.holder == Holder.DU) 15f else -min(8f, gold)
                gold = if (n > 0) min(max(gold, storage), gold + n) else gold + n
                effects += Effect(EffectKind.TEXT, w.cx, w.cy - 1f, 0f, 0f, 0xFFFFD040.toInt(), 1.4f, 0f, if (n > 0) tr("PLOPP! +15", "PLOP! +15") else tr("Mampf. ${n.toInt()}", "Munch. ${n.toInt()}"))
            }
            WonderKind.BLITZTURM -> if (w.timer >= 4f) {
                val h = if (w.holder == Holder.FEIND) null else foe(w, 7f) { true }
                val c = if (w.holder == Holder.DU) null else folk.filter { near(w, it.x, it.y, 7f) }.minByOrNull { dist(it.x, it.y, w.cx, w.cy) }
                // Herrenlos trifft es nur, wenn überhaupt gekämpft wird, und dann eine Münze lang
                if (w.holder == Holder.NIEMAND && heroes.isEmpty()) {}
                else if (h != null && (c == null || wonderRng.nextBoolean())) { w.timer = 0f; spark(w, h.x, h.y, 0xFFA8CCF4.toInt()); hurtHero(h, 22f, DamageType.BLITZ) }
                else if (c != null) { w.timer = 0f; spark(w, c.x, c.y, 0xFFA8CCF4.toInt()); damageCreature(c, 22f, DamageType.BLITZ, null) }
            }
            WonderKind.KRIEGSTROMMEL, WonderKind.GLUECKSRAD -> {}
        }
    }
}

private fun Game.near(w: Wonder, x: Float, y: Float, r: Float) = dist(x, y, w.cx, w.cy) <= r
private fun Game.foe(w: Wonder, r: Float, ok: (Hero) -> Boolean) = heroes.filter { near(w, it.x, it.y, r) && ok(it) }.minByOrNull { dist(it.x, it.y, w.cx, w.cy) }
private fun Game.spark(w: Wonder, x: Float, y: Float, color: Int) { w.since = 0f; effects += Effect(EffectKind.HIT, w.cx, w.cy - 0.9f, x, y, color, 0.3f); effects += Effect(EffectKind.SPELL, x, y, 0f, 0f, color, 0.4f, 0.6f) }

/** Nur wenn eine Seite allein davorsteht, wechselt der Besitzer. */
private fun Game.contest(w: Wonder, folk: List<Creature>) {
    val mine = folk.firstOrNull { near(w, it.x, it.y, WonderKind.REACH) }; val theirs = heroes.firstOrNull { near(w, it.x, it.y, WonderKind.REACH) }
    val to = when { mine != null && theirs == null -> Holder.DU; theirs != null && mine == null -> Holder.FEIND; else -> return }
    if (to == w.holder) return
    w.holder = to; w.timer = 0f
    val mineNow = to == Holder.DU
    effects += Effect(EffectKind.TEXT, w.cx, w.cy - 1.2f, 0f, 0f, if (mineNow) 0xFF9CE07A.toInt() else 0xFFFF6050.toInt(), 1.8f, 0f, if (mineNow) tr("Unser!", "Ours!") else tr("Verloren!", "Lost!"))
    if (mineNow) mine!!.mind.feel(Emote.FREUDE, "Das gehört jetzt uns.|This is ours now.") else theirs!!.mind.feel(null, "Beschlagnahmt!|Confiscated!")
    log(if (mineNow) tr("${w.kind.label} dient jetzt dir.", "${w.kind.label} now serves you.") else tr("${w.kind.label} dient jetzt dem Feind.", "${w.kind.label} now serves the enemy."))
}

/** Schickt die drei Nächsten hin. null: sie laufen, sonst der Grund, warum nicht. */
fun Game.claimWonder(w: Wonder): String? {
    if (w !in wonders) return tr("Es ist schon weitergezogen.", "It has already moved on.")
    val goal = idx(w.x, w.y)
    val go = creatures.filter { it.fighting && !it.held && !it.isHerald && !it.allied && it.post < 0 && it.stats.role != Role.BELAGERER && it.mind.dizzy <= 0f }
        .sortedBy { dist(it.x, it.y, w.cx, w.cy) }.mapNotNull { c -> tileOf(c.x, c.y).let { at -> if (at == goal) c to emptyList() else bfsPath(at, goal).takeIf { it.isNotEmpty() }?.let { c to it } } }.take(WonderKind.PARTY)
    if (go.isEmpty()) return tr("Niemand ist frei oder kommt dorthin.", "Nobody is free or can get there.")
    for ((c, way) in go) { c.path = way; c.mind.claim = goal }
    go[0].first.mind.feel(null, "Ich zuerst!|Me first!")
    return null
}

/** Unterwegs zu einem Gebäude; Feinde in Reichweite gehen vor. */
internal fun Game.wonderErrand(c: Creature, dt: Float): Boolean {
    if (c.mind.claim < 0) return false
    val w = wonders.firstOrNull { idx(it.x, it.y) == c.mind.claim }
    if (w == null || c.path.isEmpty() || near(w, c.x, c.y, 1f) || heroes.any { dist(it.x, it.y, c.x, c.y) <= c.range + 0.5f }) { c.mind.claim = -1; c.path = emptyList(); return false }
    if (moveAlong(c.path.first(), c.speed, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) c.path = c.path.drop(1)
    return true
}

/** Einmal am Tag drehen. Ergebnis als Satz; null: du darfst gerade nicht. */
fun Game.spinWheel(w: Wonder): String? {
    if (w.kind != WonderKind.GLUECKSRAD || w !in wonders || w.holder != Holder.DU || w.spun == day) return null
    w.spun = day; w.since = 0f
    val s = when (wonderRng.nextInt(8)) {
        0 -> { gold += 60f; tr("60 Gold! Der Schausteller weint.", "60 gold! The showman weeps.") }
        1 -> { food += 40f; tr("40 Nahrung: ein sehr alter Schinken.", "40 food: a very old ham.") }
        2 -> { essence += 30f; tr("30 Essenz in einer Flasche ohne Etikett.", "30 essence in a bottle without a label.") }
        3 -> { research += 20f; tr("20 Forschung: ein Buch mit fast allen Seiten.", "20 research: a book with nearly all its pages.") }
        4 -> { for (c in creatures) c.mind.cheer = min(100f, c.mind.cheer + 15f); tr("Freibier fürs Auge: Alle sind besser gelaunt.", "A treat for the eyes: everyone is in better spirits.") }
        5 -> { val c = creatures.filter { it.fighting && !it.allied }.randomOrNull(wonderRng); c?.mind?.drunk = 15f; tr("Trostpreis: Schnaps. ${c?.name ?: "Niemand"} hat ihn schon getrunken.", "Consolation prize: liquor. ${c?.name ?: "Nobody"} has already drunk it.") }
        6 -> { gold = max(0f, gold - 15f); tr("Niete. Und das Drehen kostet 15 Gold, steht hinten drauf.", "Blank. And spinning costs 15 gold, it says so on the back.") }
        else -> { heartHp = min(heartMax, heartHp + 60f); tr("Ein Pflaster für den Herzstein: +60 Leben.", "A plaster for the Heartstone: +60 health.") }
    }
    clampResources(); log(s)
    return s
}

fun Game.canSpin(w: Wonder) = w.kind == WonderKind.GLUECKSRAD && w.holder == Holder.DU && w.spun != day

internal fun Game.wondersJson() = JSONObject().put("n", wondersSeen).put("last", lastWonder).put("on", JSONArray(wonders.map { JSONObject().put("k", it.kind.name).put("x", it.x).put("y", it.y).put("u", it.until).put("h", it.holder.name).put("s", it.spun) }))

internal fun Game.readWonders(o: JSONObject?, dx: Int, dy: Int) {
    wonders.clear()
    if (o == null) return
    wondersSeen = max(0, o.optInt("n")); lastWonder = o.optInt("last", -1)
    val a = o.optJSONArray("on") ?: return
    for (n in 0 until min(a.length(), WonderKind.MAX)) {
        val e = a.optJSONObject(n) ?: continue
        val k = WonderKind.entries.firstOrNull { it.name == e.optString("k") } ?: continue
        val x = e.optInt("x", -1) + dx; val y = e.optInt("y", -1) + dy
        if (!inside(x, y)) continue
        wonders += Wonder(k, x, y, e.optInt("u").coerceAtMost(day + WonderKind.DAYS)).also { w -> w.holder = Holder.entries.firstOrNull { it.name == e.optString("h") } ?: Holder.NIEMAND; w.spun = e.optInt("s") }
    }
}
