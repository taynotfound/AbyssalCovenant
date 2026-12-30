package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

// =====================================================================
// Etagen
// =====================================================================

/**
 * Bis zu vier Etagen unter dem Berg. Alle liegen im selben Feldraster: Unter dem Hauptgebiet folgen, durch [GAP] Reihen
 * harten Fels getrennt, weitere Gebiete der Größe [Game.TW] × [Game.TH]. So gelten Graben, Räume, Fallen, Kampf und
 * Spielstand unten genauso wie oben. Verbunden sind sie nur über Treppen ([Game.shafts]), auch in der Wegsuche.
 *
 * Jede tiefere Etage hat alte Gänge mit Truhen und ein eigenes Loch, aus dem die Lichtwacht steigt, sobald du seine
 * Gänge an dein Reich anschließt.
 */
object Floors {
    const val MAX = 4
    /** Mehr als jede Reichweite: Niemand schießt durch die Decke. */
    const val GAP = 14
    /** Kennung in [Game.stairQueue] und [Hero.stair]: ab hier Löcher der Etagen statt Kulte. */
    const val HOLE = 100
    /** Mindestabstand zweier Treppen auf derselben Etage. */
    const val APART = 3
    fun name(f: Int): String = when (f) {
        0 -> tr("Die Halle", "The Hall")
        1 -> tr("Moosgrotten", "Moss Grottoes")
        2 -> tr("Tropfende Hallen", "Dripping Halls")
        else -> tr("Das glühende Herz", "The Glowing Heart")
    }
    fun info(f: Int): String = when (f) {
        0 -> tr("Dein Herzstein und das Oberwelttor.", "Your Heartstone and the surface gate.")
        1 -> tr("Weicher, nahrhafter Grund. Nahrung +40 %, wo Moos wächst.", "Soft, nourishing ground. Food +40 % where moss grows.")
        2 -> tr("Säulen, Pfützen und viele Kristalle.", "Pillars, puddles and many crystals.")
        else -> tr("Uraltes, zähes Gestein voller Gold. Graben dauert, lohnt aber.", "Ancient, tough stone full of gold. Digging takes long but pays off.")
    }
    fun gold(f: Int) = 30f + 40f * f
    fun basalt(f: Int) = 40f + 40f * f
    /** Anteil einer Welle, der zusätzlich aus dem Loch von Etage [f] steigt. */
    fun share(f: Int) = 0.2f + 0.08f * f
    /** Gewöhnlicher Fels wird unten zum Gestein der Etage. */
    internal fun rock(f: Int) = when (f) { 1 -> Biome.MOOS; 2 -> Biome.TROPFSTEIN; else -> Biome.KERN }
    internal fun second(f: Int) = when (f) { 1 -> Biome.TUEMPEL; 2 -> Biome.TUEMPEL; else -> Biome.HOELLE }
}

/** Eine alte Truhe in den Gängen einer tieferen Etage. */
class Chest(val x: Int, val y: Int)

/** Etage einer Zeile: 0 ist die Halle mit dem Herzstein. */
fun Game.floorOf(y: Int): Int = if (floors == 1 || y < baseH) 0 else min(floors - 1, 1 + (y - baseH) / (Floors.GAP + Game.TH))
/** Erste Zeile und Höhe einer Etage. */
fun Game.floorTop(f: Int): Int = if (f == 0) 0 else baseH + Floors.GAP + (f - 1) * (Floors.GAP + Game.TH)
fun Game.floorHeight(f: Int): Int = if (f == 0) baseH else Game.TH
/** Liegt das Feld auf einer tieferen Etage (und nicht in der Decke dazwischen)? */
fun Game.onDeepFloor(x: Int, y: Int): Boolean = floors > 1 && y >= baseH && x in ox until ox + Game.TW && y >= floorTop(floorOf(y))
/** Führt schon eine Treppe dorthin? */
fun Game.floorOpen(f: Int): Boolean = f == 0 || shafts.keys.any { floorOf(it / W) == f }

/** Welche Etagen erschlossen sind: Was darunter liegt, zählt noch nicht zum Reich. */
internal fun Game.openedFloors(): BooleanArray = BooleanArray(floors) { floorOpen(it) }

// ---------- Anlage ----------

internal fun Game.floorRandom(f: Int) = Random(layoutSeed xor (0xE7A6E5L * (f + 1)))

/** Alte Gänge, Kammern, Truhen und das Loch der Etage [f]. */
internal fun Game.carveFloor(f: Int) {
    val r = floorRandom(f); val y0 = floorTop(f); val tw = Game.TW; val th = Game.TH
    for (y in 1 until th - 1) for (x in 1 until tw - 1) tiles[idx(ox + x, y0 + y)] = Tile.ROCK
    fun dig(x: Int, y: Int) { if (x in 2..tw - 3 && y in 2..th - 3) tiles[idx(ox + x, y0 + y)] = Tile.FLOOR }
    fun lane(ax: Int, ay: Int, bx: Int, by: Int) { for (y in min(ay, by)..max(ay, by) + 1) for (x in min(ax, bx)..max(ax, bx) + 1) dig(x, y) }
    // Abwechselnd oben und unten: Wer tiefer will, muss einmal quer durch.
    val down = f % 2 == 1
    val points = mutableListOf(4 + r.nextInt(tw - 8) to if (down) th - 5 else 4)
    val n = 4 + r.nextInt(2)
    var left = r.nextBoolean()
    for (k in 1..n) {
        val d = k * (th - 14) / n
        points += (if (left) 4 + r.nextInt(5) else tw - 5 - r.nextInt(5)) to (if (down) th - 5 - d else 4 + d)
        left = !left
    }
    for ((a, b) in points.zipWithNext()) if (r.nextBoolean()) { lane(a.first, a.second, b.first, a.second); lane(b.first, a.second, b.first, b.second) } else { lane(a.first, a.second, a.first, b.second); lane(a.first, b.second, b.first, b.second) }
    // Kammern an den Knicken, in jeder zweiten steht eine Truhe.
    for ((k, p) in points.withIndex()) if (k > 0) {
        for (dy in -1..2) for (dx in -1..2) dig(p.first + dx, p.second + dy)
        if (k % 2 == 0) chests += Chest(ox + p.first, y0 + p.second)
    }
    // Verschüttete Kammern ohne Zugang, je tiefer desto mehr.
    var left2 = 1 + f; var tries = 0
    while (left2 > 0 && tries++ < 80) {
        val cx = 4 + r.nextInt(tw - 8); val cy = 5 + r.nextInt(th - 10)
        if ((-3..3).any { dy -> (-3..3).any { dx -> inside(ox + cx + dx, y0 + cy + dy) && tiles[idx(ox + cx + dx, y0 + cy + dy)] == Tile.FLOOR } }) continue
        for (dy in -1..1) for (dx in -1..1) dig(cx + dx, cy + dy)
        chests += Chest(ox + cx, y0 + cy); left2--
    }
    val h = points[0]; val hole = idx(ox + h.first, y0 + h.second)
    tiles[hole] = Tile.TREPPE; holes[f] = hole
}

/** Gestein der Etage: das übliche Muster, nur ohne gewöhnlichen Fels. */
internal fun Game.floorBiomes(f: Int) {
    val b = Biome.generate(Game.TW, Game.TH, layoutSeed + 7919L * f, emptyList()); val y0 = floorTop(f)
    for (y in 0 until Game.TH) for (x in 0 until Game.TW) {
        val k = Biome.entries[b[y * Game.TW + x].toInt()]
        // Zwei Drittel der Bezirke gehören dem Gestein der Etage.
        val t = when (k.ordinal % 3) { 0 -> Floors.rock(f); 1 -> Floors.second(f); else -> if (k == Biome.SEE) Biome.TUEMPEL else k }
        biome[idx(ox + x, y0 + y)] = t.ordinal.toByte()
    }
}

// ---------- Treppen ----------

/** Warum hier keine Treppe nach unten gegraben werden kann, sonst null. */
fun Game.stairsBlocked(x: Int, y: Int): String? {
    if (!inside(x, y)) return tr("Außerhalb der Karte.", "Off the map.")
    if (floors == 1) return tr("Diese Partie hat nur eine Etage. Die Zahl der Etagen wählst du bei einem neuen Spiel.", "This match has only one floor. You choose the number of floors when starting a new game.")
    locked(x, y)?.let { return it }
    val f = floorOf(y); val i = idx(x, y)
    if (f >= floors - 1) return tr("Tiefer geht es nicht.", "There is nothing below.")
    val lx = x - ox; val ly = y - (if (f == 0) oy else floorTop(f))
    if (lx !in 2..Game.TW - 3 || ly !in 2..Game.TH - 3) return tr("Zu nah am Rand.", "Too close to the edge.")
    if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) return tr("Braucht ein freies Gangfeld.", "Needs a free corridor tile.")
    if (tiles.indices.any { tiles[it] == Tile.TREPPE && floorOf(it / W) == f && max(abs(it % W - x), abs(it / W - y)) < Floors.APART }) return tr("Zu nah an einer anderen Treppe.", "Too close to other stairs.")
    val t = tiles[landing(x, y)]
    if (t == Tile.TREPPE || t == Tile.HARD) return tr("Darunter ist kein Platz.", "There is no room below.")
    if (gold < Floors.gold(f + 1) || basalt < Floors.basalt(f + 1)) return tr("Kostet ${Floors.gold(f + 1).toInt()} Gold und ${Floors.basalt(f + 1).toInt()} Basalt.", "Costs ${Floors.gold(f + 1).toInt()} gold and ${Floors.basalt(f + 1).toInt()} basalt.")
    return null
}

/** Das Feld genau unter (x, y) auf der nächsten Etage. */
private fun Game.landing(x: Int, y: Int): Int {
    val f = floorOf(y)
    return idx(x, floorTop(f + 1) + y - (if (f == 0) oy else floorTop(f)))
}

/** Gräbt eine Treppe zur nächsten Etage. Sie ist wie jede Treppe unzerstörbar und gilt für beide Richtungen, auch für Feinde. */
fun Game.digStairs(x: Int, y: Int): String? {
    stairsBlocked(x, y)?.let { return it }
    val from = idx(x, y); val to = landing(x, y); val f = floorOf(y) + 1
    val first = !floorOpen(f)
    gold -= Floors.gold(f); basalt -= Floors.basalt(f)
    for (dy in -1..1) for (dx in -1..1) (to + dy * W + dx).let { if (tiles[it] == Tile.ROCK || tiles[it] == Tile.WASSER) { tiles[it] = Tile.FLOOR; digMark[it] = false; nicheMark[it] = false } }
    tiles[from] = Tile.TREPPE; tiles[to] = Tile.TREPPE; digMark[to] = false; road[from] = false
    shafts[from] = to; shafts[to] = from
    mapVersion++; buildEvents++
    effects += Effect(EffectKind.DIG, x + 0.5f, y + 0.5f, 0f, 0f, 0xFFB090D0.toInt(), 0.5f, 0.9f)
    log(tr("Eine Treppe führt hinab: ${Floors.name(f)}.", "Stairs lead down: ${Floors.name(f)}."))
    if (first) cards.addLast(Card(tr("Etage ${f + 1}: ${Floors.name(f)}", "Floor ${f + 1}: ${Floors.name(f)}"),
        tr("${Floors.info(f)}\n\nHier unten gibt es alte Gänge mit Truhen. Irgendwo darin ist ein Loch, und die Lichtwacht kennt es: Schließt du seine Gänge an deine an, steigt bei jeder Welle ein Trupp heraus. Die kleinen Karten am linken Rand wechseln die Etage.",
            "${Floors.info(f)}\n\nDown here are old tunnels with chests. Somewhere in them is a hole, and the Lightwatch knows it: connect its tunnels to yours and a squad climbs out with every wave. The small maps on the left edge switch floors."), CardKind.STORY, "🗺"))
    return null
}

/** Etagen, deren Loch mit dem Herzstein verbunden ist. */
fun Game.openHoles(): List<Int> = (1 until floors).filter { f -> holes[f] >= 0 && bfsPath(holes[f], idx(heartX, heartY - 2)).isNotEmpty() }

/** Trupps aus den angeschlossenen Löchern reihen sich in die Welle ein. */
internal fun Game.queueHoles(wave: List<HeroType>) {
    for (f in openHoles()) {
        val squad = wave.filter { it != HeroType.ALDRIC }.let { it.take(max(1, (it.size * Floors.share(f)).toInt())) }
        for (t in squad) stairQueue += Floors.HOLE + f to t
        log(tr("Auch aus dem Loch in Etage ${f + 1} steigen Helden!", "Heroes are climbing out of the hole on floor ${f + 1}, too!"))
    }
}

// ---------- Truhen ----------

internal fun Game.updateFloors() {
    if (chests.isEmpty()) return
    for (c in chests.toList()) {
        val near = creatures.any { it.state == CreatureState.AKTIV && dist(it.x, it.y, c.x + 0.5f, c.y + 0.5f) < 1.2f } || imps.any { dist(it.x, it.y, c.x + 0.5f, c.y + 0.5f) < 1.2f }
        if (near) openChest(c)
    }
}

private fun Game.openChest(c: Chest) {
    chests -= c
    val f = floorOf(c.y); val g = 25f + 20f * f; val e = 6f + 6f * f
    gold += g; essence += e; if (f == 3) relics++
    clampResources()
    effects += Effect(EffectKind.TEXT, c.x + 0.5f, c.y.toFloat(), 0f, 0f, 0xFFFFD040.toInt(), 1.8f, 0f, tr("Truhe! +${g.toInt()} Gold", "Chest! +${g.toInt()} gold"))
    log(tr("Eine alte Truhe in Etage ${f + 1}: +${g.toInt()} Gold, +${e.toInt()} Essenz${if (f == 3) ", 1 Relikt" else ""}.", "An old chest on floor ${f + 1}: +${g.toInt()} gold, +${e.toInt()} essence${if (f == 3) ", 1 relic" else ""}."))
}

// ---------- Spielstand ----------

internal fun Game.floorsJson() = JSONObject().apply {
    put("n", floors)
    put("shafts", JSONArray(shafts.filter { it.key < it.value }.flatMap { listOf(it.key, it.value) }))
    put("chests", JSONArray(chests.flatMap { listOf(it.x, it.y) }))
}

internal fun Game.readFloors(o: JSONObject?) {
    o ?: return
    fun ints(k: String) = o.optJSONArray(k)?.let { a -> (0 until min(a.length(), 400)).map { a.optInt(it, -1) } } ?: emptyList()
    shafts.clear(); for ((a, b) in ints("shafts").chunked(2).filter { it.size == 2 }) if (a in tiles.indices && b in tiles.indices && tiles[a] == Tile.TREPPE && tiles[b] == Tile.TREPPE) { shafts[a] = b; shafts[b] = a }
    chests.clear(); for ((x, y) in ints("chests").chunked(2).filter { it.size == 2 }) if (inside(x, y) && onDeepFloor(x, y)) chests += Chest(x, y)
    holes.fill(-1); for (i in tiles.indices) if (tiles[i] == Tile.TREPPE && i !in shafts && onDeepFloor(i % W, i / W)) holes[floorOf(i / W)] = i
}
