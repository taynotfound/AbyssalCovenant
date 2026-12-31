package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// Werft: Schiffe
// =====================================================================

/** Schiffe aus der Werft. Je Werft fasst der Hafen [Works.SHIPS_PER_YARD] Schiffe. */
enum class ShipType(private val labelRaw: String, private val infoRaw: String, val basalt: Int, val gold: Int) {
    FISCHERBOOT("Fischerboot|Fishing Boat", "Fängt jeden Morgen Fisch: +1 Nahrung je 3 Wasserfelder (höchstens 25).|Catches fish every morning: +1 food per 3 water tiles (at most 25).", 30, 20),
    HANDELSSCHIFF("Handelsschiff|Merchant Ship", "Fährt über die unterirdischen Seen: +30 Gold jeden Morgen.|Sails the underground lakes: +30 gold every morning.", 50, 80),
    GALEERE("Galeere|Galley", "Beschießt Helden bis 3 Felder vom Ufer: 8 Schaden je Sekunde.|Shoots heroes up to 3 tiles from the shore: 8 damage per second.", 80, 100),
    FAEHRE("Fährkähne|Ferry Punts", "Vier Kähne tragen je eine Einheit über den See der Werft. Kreaturen und Hauptheld steigen von selbst ein, wenn der Wasserweg kürzer ist|Four punts each carry one unit across the shipyard's lake. Creatures and your hero board by themselves whenever the water route is shorter", 40, 30);

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Handelsgüter des Markts und ihr Wert in Gold. */
enum class Ware(private val labelRaw: String, val value: Float) {
    BASALT("Basalt|Basalt", 1.2f), NAHRUNG("Nahrung|Food", 1.5f), ESSENZ("Essenz|Essence", 4f),
    FORSCHUNG("Forschung|Research", 2.5f), RELIKT("Relikt|Relic", 150f);
    val label: String get() = bi(labelRaw)
}

/** Gerüchte aus der Taverne. */
enum class Rumour(private val labelRaw: String, private val infoRaw: String, val gold: Int) {
    FUNDORT("Von verborgenen Fundorten|Of hidden sites", "Verrät einen Fundort im Niemandsland samt Ort.|Reveals a site in the no man's land and its place.", 60),
    FEINDESLAND("Vom Feindesland|Of enemy land", "Lüftet 10 Sekunden lang den Nebel über einem fremden Gebiet.|Lifts the fog over a foreign territory for 10 seconds.", 40),
    WELLE("Von der Lichtwacht|Of the Lightwatch", "Zählt die nächste Welle genau durch, nachzulesen beim Tippen auf die Wellenuhr oben.|Counts the next wave exactly; tap the wave clock at the top to look it up.", 25);
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

object Works {
    const val SHIPS_PER_YARD = 3
    const val HATCH_SECONDS = 90f
    const val HATCH_FOOD = 15f
    /** Höchstens so viele Wassergeschöpfe je Brutplatz. */
    const val WATER_PER_HATCHERY = 2
    const val REVEAL_SECONDS = 10f
    /** Aufschlag beim Kauf, Abschlag beim Verkauf. */
    const val BUY = 1.25f
    const val SELL = 0.8f

    /** Wassergeschöpfe: sie schlüpfen am Wasserbrutplatz und kämpfen am Ufer härter. */
    val AQUATIC: List<Body> = listOf(
        Body.LOVE_TIEFENWESEN, Body.INDIEN_MAKARA, Body.INDIEN_NAGA, Body.SLAW_RUSALKA, Body.VIET_RONG,
        Body.PFUE_KAULQUAPPE, Body.PFUE_SPUCKLING, Body.PFUE_AXOLOTL, Body.PFUE_SEIFE, Body.PFUE_MUTTER,
    )
}

/** Was die Werften fassen. */
val Game.shipCap: Int get() = buildingCount(BuildingType.WERFT) * Works.SHIPS_PER_YARD
val Game.shipCount: Int get() = ships.values.sum()

fun Game.buildShip(t: ShipType): String? {
    if (buildingCount(BuildingType.WERFT) == 0) return tr("Dafür brauchst du eine Werft am Wasser.", "You need a shipyard by the water.")
    if (shipCount >= shipCap) return tr("Der Hafen ist voll – baue eine weitere Werft.", "The harbour is full – build another shipyard.")
    if (basalt < t.basalt || gold < t.gold) return tr("Dafür fehlt Basalt oder Gold (${t.basalt} / ${t.gold}).", "Not enough basalt or gold (${t.basalt} / ${t.gold}).")
    basalt -= t.basalt; gold -= t.gold
    ships[t] = (ships[t] ?: 0) + 1
    buildEvents++
    log(tr("Die Werft lässt ein ${t.label} zu Wasser.", "The shipyard launches a ${t.label}."))
    return null
}

private val Game.waterTiles: Int get() {
    var n = 0; val open = openedFloors()
    for (i in 0 until W * H) if (tiles[i] == Tile.WASSER && own(i % W, i / W) && open[floorOf(i / W)]) n++
    return n
}

/** Morgens: Fischerboote und Handelsschiffe. */
internal fun Game.worksNewDay() {
    val boats = ships[ShipType.FISCHERBOOT] ?: 0
    val traders = ships[ShipType.HANDELSSCHIFF] ?: 0
    if (boats > 0) food += boats * min(25, waterTiles / 3)
    if (traders > 0) gold += traders * 30f
    terrainNewDay()
    guildNewDay()
}

/** Jede Sekunde: Galeeren schießen, Wasserbrutplätze brüten, das Gerücht über Feindesland verfliegt. */
internal fun Game.updateWorks(dt: Float) {
    worksTimer += dt
    if (revealLeft > 0f) {
        revealLeft -= dt
        if (revealLeft <= 0f) { revealRect = null; mapVersion++ }
    }
    if (worksTimer < 1f) return
    worksTimer -= 1f
    val galleys = ships[ShipType.GALEERE] ?: 0
    if (galleys > 0 && heroes.isNotEmpty()) {
        var shots = galleys
        for (h in heroes.toList()) {
            if (shots <= 0) break
            if (nearWater(h.x, h.y, 3f)) { strikeHero(h, 8f, DamageType.HIEB, null); shots-- }
        }
    }
    val yards = buildingCount(BuildingType.WASSERBRUT)
    if (yards > 0) {
        waterHatchTimer += 1f
        val water = creatures.count { it.body in Works.AQUATIC }
        if (waterHatchTimer >= Works.HATCH_SECONDS && water < yards * Works.WATER_PER_HATCHERY && food >= Works.HATCH_FOOD) {
            waterHatchTimer = 0f
            food -= Works.HATCH_FOOD
            val b = Works.AQUATIC[rng.nextInt(Works.AQUATIC.size)]
            val at = (0 until W * H).firstOrNull { building[it] == BuildingType.WASSERBRUT.ordinal }
            val c = spawnCreature(b)
            if (at != null) { c.x = at % W + 0.5f; c.y = at / W + 0.5f }
            hatchEvents++
            log(tr("Am Wasserbrutplatz schlüpft ein ${b.label}.", "A ${b.label} hatches at the water hatchery."))
        }
    }
}

/** Ist tiefes Wasser in der Nähe? */
internal fun Game.nearWater(x: Float, y: Float, r: Float): Boolean {
    val cx = x.toInt(); val cy = y.toInt(); val ri = r.toInt() + 1
    for (yy in cy - ri..cy + ri) for (xx in cx - ri..cx + ri) {
        if (!inside(xx, yy) || tiles[idx(xx, yy)] != Tile.WASSER) continue
        if (dist(xx + 0.5f, yy + 0.5f, x, y) <= r) return true
    }
    return false
}

/** Wassergeschöpfe kämpfen in Ufernähe 30 % härter. */
internal fun Game.aquaticMight(c: Creature): Float = if (c.body in Works.AQUATIC && nearWater(c.x, c.y, 2f)) 1.3f else 1f

// =====================================================================
// Markt
// =====================================================================

/** Kaufpreis für [n] Einheiten einer Ware (nach Feilschen). */
fun Game.buyPrice(w: Ware, n: Int): Int = (w.value * n * Works.BUY * (1f - herald.haggle)).toInt().coerceAtLeast(1)
/** Verkaufserlös für [n] Einheiten einer Ware (Feilschen bringt die Hälfte seines Werts). */
fun Game.sellPrice(w: Ware, n: Int): Int = (w.value * n * Works.SELL * (1f + herald.haggle / 2f)).toInt()

private fun Game.stock(w: Ware): Float = when (w) {
    Ware.BASALT -> basalt; Ware.NAHRUNG -> food; Ware.ESSENZ -> essence; Ware.FORSCHUNG -> research; Ware.RELIKT -> relics.toFloat()
}

private fun Game.addStock(w: Ware, n: Float) {
    when (w) {
        Ware.BASALT -> basalt += n; Ware.NAHRUNG -> food += n; Ware.ESSENZ -> essence = min(essenceCap, essence + n)
        Ware.FORSCHUNG -> research += n; Ware.RELIKT -> relics += n.toInt()
    }
}

fun Game.trade(w: Ware, n: Int, buy: Boolean): String? {
    if (buildingCount(BuildingType.MARKT) == 0) return tr("Dafür brauchst du einen Markt.", "You need a market.")
    if (n <= 0) return null
    if (buy) {
        val p = buyPrice(w, n)
        if (gold < p) return tr("Dafür fehlt Gold: $p.", "Not enough gold: $p.")
        gold -= p; addStock(w, n.toFloat())
        log(tr("Markt: $n ${w.label} für $p Gold gekauft.", "Market: bought $n ${w.label} for $p gold."))
    } else {
        if (stock(w) < n) return tr("Du hast nicht genug ${w.label}.", "You don't have enough ${w.label}.")
        val p = sellPrice(w, n)
        addStock(w, -n.toFloat()); gold += p
        log(tr("Markt: $n ${w.label} für $p Gold verkauft.", "Market: sold $n ${w.label} for $p gold."))
    }
    clampAfterTrade()
    return null
}

private fun Game.clampAfterTrade() {
    gold = max(0f, min(gold, storage)); basalt = max(0f, min(basalt, storage)); food = max(0f, min(food, storage))
}

// =====================================================================
// Taverne: Gerüchte
// =====================================================================

fun Game.rumourPrice(r: Rumour): Int = (r.gold * (1f - herald.haggle)).toInt()

/** Ein Gerücht kaufen; gibt den Text zurück oder einen Fehler (mit [ok] = false). */
fun Game.buyRumour(r: Rumour): Pair<Boolean, String> {
    if (buildingCount(BuildingType.TAVERNE) == 0) return false to tr("Dafür brauchst du eine Taverne.", "You need a tavern.")
    val p = rumourPrice(r)
    if (gold < p) return false to tr("Dafür fehlt Gold: $p.", "Not enough gold: $p.")
    val text: String = when (r) {
        Rumour.FUNDORT -> {
            if (!versus) return false to tr("Fundorte gibt es nur im Niemandsland (PvP).", "Sites exist only in the no man's land (PvP).")
            val s = revealSite(rng) ?: return false to tr("Der Wirt zuckt mit den Schultern: Alle Fundorte sind bekannt.", "The landlord shrugs: all sites are known.")
            tr("„Man sagt, bei (${s.x}, ${s.y}) liegt ${s.kind.label}.“", "“They say ${s.kind.label} lies at (${s.x}, ${s.y}).”")
        }
        Rumour.FEINDESLAND -> {
            val l = pvp?.takeIf { versus } ?: return false to tr("Ohne Mitspieler gibt es kein Feindesland.", "Without other players there is no enemy land.")
            val rect = l.rivals.map { l.territories[it] }.randomOrNull(rng)
                ?: return false to tr("Niemand weiß etwas.", "Nobody knows anything.")
            revealRect = rect
            revealLeft = Works.REVEAL_SECONDS
            mapVersion++
            tr("Ein Späher erzählt, was er gesehen hat – für ${Works.REVEAL_SECONDS.toInt()} Sekunden liegt das Gebiet offen.", "A scout tells what he has seen – for ${Works.REVEAL_SECONDS.toInt()} seconds the territory lies open.")
        }
        Rumour.WELLE -> {
            val next = waves.getOrNull(waveIndex) ?: return false to tr("Keine Welle mehr zu erwarten.", "No more waves to expect.")
            scoutedWave = waveIndex
            val group = next.groupingBy { it }.eachCount().entries.joinToString(", ") { "${it.value}× ${it.key.label}" }
            (twistAt()?.let { "${it.label}. " } ?: "") + tr("„Die nächste Welle? $group – und das sind nur die, von denen ich weiß.“", "“The next wave? $group – and those are just the ones I know of.”")
        }
    }
    gold -= p
    log(tr("Gerücht: ", "Rumour: ") + text)
    return true to text
}

/** Nebel des Krieges (nur PvP): Sichtbar sind das eigene Gebiet, alle Neutren, was nahe an eigenen Gängen liegt, und was ein Gerücht lüftet. */
fun Game.visible(x: Int, y: Int): Boolean {
    val l = pvp ?: return true
    // Neutren und ihre NPCs liegen immer offen, im Einzelspiel gibt es gar keinen Nebel.
    if (l.solo || own(x, y) || l.zone(x, y) == PvpLayout.Zone.NEUTRUM) return true
    revealRect?.let { if (l.owns(it, x, y)) return true }
    if (sightVersion != mapVersion) recomputeSight()
    return sight[idx(x, y)]
}

private fun Game.recomputeSight() {
    sightVersion = mapVersion
    java.util.Arrays.fill(sight, false)
    val r = 4
    for (i in 0 until W * H) {
        if (!walkable(i) || !own(i % W, i / W)) continue
        val cx = i % W; val cy = i / W
        for (yy in cy - r..cy + r) for (xx in cx - r..cx + r) if (inside(xx, yy) && (xx - cx) * (xx - cx) + (yy - cy) * (yy - cy) <= r * r) sight[idx(xx, yy)] = true
    }
    // Was man selbst im Niemandsland gegraben hat, sieht man auch.
    for (i in 0 until W * H) if (walkable(i) && noMansLand(i)) {
        val cx = i % W; val cy = i / W
        for (yy in cy - 2..cy + 2) for (xx in cx - 2..cx + 2) if (inside(xx, yy)) sight[idx(xx, yy)] = true
    }
}

internal fun Game.worksJson(): JSONObject = JSONObject().apply {
    put("ships", JSONObject().apply { ships.forEach { (k, v) -> put(k.name, v) } })
    put("road", buildString { for (b in road) append(if (b) '1' else '0') })
    put("hatch", waterHatchTimer.toDouble())
    put("guild", guild.toJson())
    put("scouted", scoutedWave)
}

internal fun Game.readWorks(o: JSONObject?) {
    if (o == null) return
    scoutedWave = o.optInt("scouted", -1)
    o.optJSONObject("ships")?.let { s -> for (k in s.keys()) runCatching { ships[ShipType.valueOf(k)] = s.getInt(k) } }
    o.optString("road", "").let { r -> for (i in 0 until min(r.length, road.size)) road[i] = r[i] == '1' }
    waterHatchTimer = o.optDouble("hatch", 0.0).toFloat()
    o.optJSONObject("guild")?.let { guild.read(it) }
}
