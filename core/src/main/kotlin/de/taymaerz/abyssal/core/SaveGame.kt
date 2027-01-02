package de.taymaerz.abyssal.core

import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

/** Spielstand als JSON. org.json ist auf Android eingebaut; für Tests kommt es als Abhängigkeit dazu. */
object SaveGame {
    const val VERSION = 8

    // Ein Koop-Stand kommt von einem fremden Gerät. Diese Grenzen erreicht kein echter Spielstand
    // (höchstens 12 Wichtel, wenige Hundert Kreaturen, eine Handvoll Zusatzhelden).
    private const val MAX_LIST = 1000
    private const val MAX_IMPS = 64
    private const val MAX_EXTRA_HEROES = 50
    /** Länge einer Liste im Spielstand, gedeckelt auf [MAX_LIST]. */
    private fun count(a: JSONArray): Int = minOf(a.length(), MAX_LIST)

    fun save(g: Game, nowMs: Long, more: (JSONObject) -> Unit = {}): String {
        val o = JSONObject()
        o.put("version", VERSION)
        o.put("savedAt", nowMs)
        o.put("w", g.W); o.put("h", g.H); o.put("layoutSeed", g.layoutSeed)
        o.put("surfaceStarted", g.surfaceStarted); o.put("surfaceProgress", g.surfaceProgress.toDouble()); o.put("surfaceWaves", g.surfaceWaves)
        o.put("surfaceParties", JSONArray(g.surfaceParties.map { p -> JSONObject().put("ids", JSONArray(p.ids)).put("remaining", p.remaining.toDouble()).put("power", p.power) }))
        g.pvp?.let { l ->
            if (l.solo) {
                o.put("soloNpcs", l.soloNpcs); o.put("behind", l.behind); o.put("neighbour", g.neighbour?.toJson()); o.put("npcs", JSONArray(g.npcs.map { it.toJson() }))
                o.put("npcDug", g.npcDug.joinToString("") { if (it) "1" else "0" })
                o.put("rivalRoom", JSONArray(g.rivalRoom.toList())); o.put("rivalBuilding", JSONArray(g.rivalBuilding.toList()))
            } else { o.put("pvpPlayers", l.players); o.put("pvpSeat", l.seat); o.put("match", matchJson(g)) }
        }

        if (g.floors > 1) o.put("floors", g.floorsJson())
        o.put("tiles", g.tiles.joinToString("") { it.ordinal.toString(36) })
        o.put("biome", g.biome.joinToString("") { it.toInt().toString(36) })
        o.put("room", JSONArray(g.room.toList()))
        o.put("building", JSONArray(g.building.toList()))
        o.put("trap", JSONArray(g.trap.toList()))
        o.put("trapUses", JSONArray(g.trapUses.toList()))
        o.put("engineLevel", g.engineLevel.joinToString("") { it.toString() })
        o.put("wallParts", g.wallParts.joinToString("") { it.toString(36) }); o.put("autoMan", g.autoMan); o.put("grandAuto", g.grandAuto)
        o.put("digMark", g.digMark.joinToString("") { if (it) "1" else "0" })
        fun marks(key: String, b: BooleanArray) { if (b.any { it }) o.put(key, b.joinToString("") { if (it) "1" else "0" }) }
        marks("nicheMark", g.nicheMark); marks("fillMark", g.fillMark)
        o.put("gold", g.gold.toDouble()); o.put("basalt", g.basalt.toDouble()); o.put("food", g.food.toDouble())
        o.put("essence", g.essence.toDouble()); o.put("relics", g.relics); o.put("research", g.research.toDouble())
        o.put("techs", JSONArray(g.techs.map { it.name }))
        o.put("devotion", g.devotion.toDouble()); o.put("fear", g.fear.toDouble()); o.put("followers", g.followers)
        o.put("ration", g.ration.name); o.put("tithe", g.tithe.name); o.put("pour", g.pour.name); o.put("kegSips", g.kegSips); o.put("popularity", g.popularity.toDouble()); o.put("relicBinding", g.relicBinding)
        o.put("imps", g.imps.size)
        o.put("broodBody", g.broodBody.name)
        o.put("faction", g.faction.name)
        o.put("factionChosen", g.factionChosen)
        o.put("factionMeter", g.factionMeter.toDouble())
        o.put("unitUpgrades", JSONArray(g.unitUpgrades.toList()))
        o.put("pacts", JSONArray(g.pacts.toList()))
        o.put("nextCreatureId", g.nextCreatureId)
        o.put("championId", g.championId)
        o.put("heraldLevel", g.herald.level); o.put("heraldXp", g.herald.xp.toDouble())
        o.put("heraldSpawn", g.herald.spawnTimer.toDouble())
        o.put("heroSheet", g.herald.toJson())
        o.put("mounts", g.mountsJson()); o.put("mountTimer", g.mountTimer.toDouble())
        o.put("battalions", JSONArray(g.battalions.map { it.toJson() }))
        o.put("wilds", g.wildsJson())
        o.put("pets", JSONArray(g.pets.map { it.name }))
        o.put("dwellersMet", JSONArray(g.dwellersMet.toList()))
        o.put("works", g.worksJson())
        o.put("designs", org.json.JSONArray(g.designs.map { it.toJson() }))
        // Ein laufender Feldzug wird nicht gesichert: Beim Laden stehen seine Kreaturen wieder daheim.
        g.sortie?.let { r -> o.put("sortie", JSONArray(r.members.map { it.id })); o.put("campaign", g.campaignJson()) }
        o.put("trinkets", g.trinketsJson())
        o.put("puzzle", g.puzzleJson())
        o.put("mishap", g.mishapJson())
        o.put("wonders", g.wondersJson())
        o.put("charm", g.charmJson()); o.put("tally", g.tally.json()); o.put("grudges", g.grudgeJson())
        o.put("armory", g.armory.toJson())
        g.afterlifeJson()?.let { o.put("afterlife", it) }
        o.put("clutches", g.clutchJson()); o.put("sentries", g.sentriesPerGate)
        g.rallyJson()?.let { o.put("rally", it) }
        o.put("winRule", g.winRule.name); o.put("alliedVictory", g.alliedVictory)
        if (g.versus) { o.put("allySeats", JSONArray(g.allySeats.toList())); o.put("alliedBy", JSONArray(g.alliedBy.toList())); o.put("allyBroken", JSONObject().also { m -> for ((s, d) in g.allyBroken) m.put(s.toString(), d) }) }
        o.put("spellSpoils", JSONArray(g.spellSpoils.map { it.name })); o.put("quickSpells", JSONArray(g.quickSpells.map { it.name })); o.put("heartsBroken", g.heartsBroken)
        o.put("spellCasts", JSONObject().also { m -> for ((s, n) in g.spellCasts) m.put(s.name, n) })
        o.put("creatures", JSONArray(g.creatures.filter { !it.allied }.map { c ->
            JSONObject().apply {
                put("id", c.id); put("body", c.body.name)
                put("aspects", JSONArray(c.aspects.map { it.name }))
                put("pending", JSONArray(c.pendingAspects.map { it.name }))
                put("trait", c.trait?.name ?: "")
                put("x", c.x.toDouble()); put("y", c.y.toDouble()); put("hp", c.hp.toDouble())
                put("state", c.state.name); put("timer", c.timer.toDouble()); put("injuredUntil", c.injuredUntilMs)
                put("xp", c.xp.toDouble()); put("herald", c.herald)
                put("hybrid", c.hybrid?.name ?: "")
                put("hybridHp", c.hybridHp.toDouble()); put("hybridDamage", c.hybridDamage.toDouble())
                c.mercName?.let { put("merc", it) }
                c.trinket?.let { put("trinket", it.name) }
                c.arms?.let { put("arms", it.name) }; c.mail?.let { put("mail", it.name) }
                put("cheer", c.mind.cheer.toInt()); if (c.mind.beloved >= 0) put("love", c.mind.beloved); if (c.mind.drunk > 0f) put("drunk", c.mind.drunk.toInt())
                c.craft?.let { put("craft", it.toJson()) }
            }
        }))
        o.put("expeditions", JSONArray(g.expeditions.map { e ->
            JSONObject().apply {
                put("target", e.target.name); put("stance", e.stance.name)
                put("ids", JSONArray(e.creatureIds)); put("start", e.startMs); put("duration", e.durationMs); put("seed", e.seed)
            }
        }))
        o.put("lastRaid", JSONArray(g.lastRaidMs.toList()))
        o.put("day", g.day); o.put("dayTime", g.dayTime.toDouble()); o.put("waveIndex", g.waveIndex); o.put("length", g.length.name); o.put("difficulty", g.difficulty.name)
        o.put("waveDoneToday", g.waveDoneToday); o.put("waveDelay", g.waveDelay.toDouble()); o.put("tradeUsedToday", g.tradeUsedToday)
        o.put("heartHp", g.heartHp.toDouble()); o.put("gameOver", g.gameOver); o.put("victory", g.victory)
        o.put("baseIntegrity", g.baseIntegrity.toDouble()); o.put("baseLives", g.baseLives)
        o.put("structureLost", g.structureLost.joinToString("") { if (it) "1" else "0" })
        // Was an zerstörten Stellen stand: „Feld:Bauwerk“ bzw. „Feld:Raum“ als Namen, damit neue Einträge nichts verschieben
        o.put("lostBuildings", (0 until g.W * g.H).filter { g.lostBuilding[it] >= 0 }.joinToString(",") { "$it:${BuildingType.entries[g.lostBuilding[it]].name}" })
        o.put("lostRooms", (0 until g.W * g.H).filter { g.lostRoom[it] >= 0 }.joinToString(",") { "$it:${RoomType.entries[g.lostRoom[it]].name}" })
        o.put("winKind", g.winKind?.name ?: "")
        o.put("testExpeditions", g.testExpeditions)
        o.put("commandments", JSONArray(g.commandments.map { it.name }))
        o.put("commandmentDay", g.commandmentDay); o.put("renown", g.renown)
        o.put("objectiveIndex", g.objectiveIndex); o.put("tilesDug", g.tilesDug)
        o.put("handUses", g.handUses); o.put("expeditionsSent", g.expeditionsSent)
        o.put("followerTimer", g.followerTimer.toDouble()); o.put("playTime", g.totalTime.toDouble())
        o.put("lwDanger", JSONArray(g.lichtwacht.danger.map { (it * 100).toInt() }))
        o.put("lwWeights", JSONArray(g.lichtwacht.weights.map { it.toDouble() }))
        o.put("lwWaves", g.lichtwacht.wavesLearned)
        g.rival.let { r ->
            o.put("rival", JSONObject().apply {
                put("faction", r.faction?.name ?: ""); put("strength", r.strength.toDouble()); put("renown", r.renown)
                put("hostility", r.hostility.toDouble()); put("truce", r.truceUntilDay); put("raided", r.raidedDay)
                put("crushed", r.crushed); put("pw", r.playerWins); put("rw", r.rivalWins)
            })
        }
        o.put("dream", g.dream.toDouble())
        o.put("boons", JSONArray(g.boons.map { it.name }))
        g.stats.tally(g)
        o.put("stats", g.stats.toJson())
        o.put("skills", JSONObject().apply { for ((s, n) in g.skills) put(s.name, n) })
        o.put("rewards", JSONArray(g.rewards.map { it.name })); o.put("rewardChoices", JSONArray(g.rewardChoices.map { it.name })); o.put("rewardsOwed", g.rewardsOwed)
        o.put("dreamChoices", JSONArray(g.dreamChoices.map { it.name }))
        o.put("bloodMoon", g.bloodMoon); o.put("bestStreak", g.bestStreak); o.put("heroesSlain", g.heroesSlain)
        o.put("eventsSeen", JSONArray(g.eventsSeen.toList()))
        o.put("pendingEvent", g.pendingEvent ?: ""); o.put("eventTimer", g.eventTimer.toDouble())
        o.put("extraHeroes", g.extraHeroes); o.put("sealBroken", g.sealBroken)
        o.put("artifacts", JSONArray(g.artifacts.map { it.name }))
        o.put("marketMood", g.marketMood.toDouble())
        o.put("marketDay", g.marketDay)
        o.put("artifactsBought", g.artifactsBought); o.put("artifactsSold", g.artifactsSold)
        o.put("mercenariesBought", g.mercenariesBought)
        o.put("marketListings", JSONArray(g.marketListings.map { l ->
            JSONObject().apply {
                put("artifact", l.artifact?.name ?: ""); put("body", l.body?.name ?: "")
                put("seller", l.seller); put("price", l.price.toDouble()); put("day", l.day)
            }
        }))
        o.put("marketOffers", JSONArray(g.marketOffers.map { m ->
            JSONObject().apply {
                put("artifact", m.artifact?.name ?: ""); put("body", m.body?.name ?: "")
                put("who", m.who); put("price", m.price.toDouble()); put("bid", m.bid); put("day", m.day)
            }
        }))
        o.put("marketOrders", JSONArray(g.marketOrders.map { m ->
            JSONObject().apply { put("artifact", m.artifact.name); put("price", m.price.toDouble()); put("days", m.daysLeft) }
        }))
        if (fighting(g)) o.put("fight", fightJson(g))
        more(o)
        return o.toString()
    }

    /** Lädt einen Spielstand. Eine laufende Schlacht geht weiter, wo sie war; ältere Stände kennen sie nicht und beginnen die Welle von vorn. */
    fun load(json: String): Pair<Game, Long> {
        val o = JSONObject(json)
        val soloNpcs = o.optInt("soloNpcs", 0).coerceIn(0, PvpLayout.MAX_SOLO)
        // Lage und Volk der Neutren hängen am Startwert: Die Karte entsteht noch einmal genauso, dann kommt der Stand darüber.
        val floors = o.optJSONObject("floors")?.optInt("n", 1)?.coerceIn(1, Floors.MAX) ?: 1
        val g = if (soloNpcs > 0) Game(o.optLong("layoutSeed", 0L), soloNpcs = soloNpcs, floors = floors, foeBehind = o.optBoolean("behind")).also { it.rng = kotlin.random.Random(System.nanoTime()) }
        else o.optInt("pvpPlayers", 0).coerceIn(0, PvpLayout.MAX_PLAYERS).let { n -> val m = o.optJSONObject("match")
            // Die gemeinsame Karte samt Kulten und KI-Dörfern hängt am Startwert.
            if (n > 0 && m != null) Game(o.optLong("layoutSeed", 0L), n, o.optInt("pvpSeat", 0).coerceIn(0, n - 1), m.optInt("ai").coerceIn(0, n - 1), floors = floors).also { it.rng = kotlin.random.Random(System.nanoTime()) }
            else Game(pvpPlayers = n, pvpSeat = o.optInt("pvpSeat", 0).coerceIn(0, maxOf(0, n - 1)), floors = floors) }
        // Ältere Spielstände haben die Karte 24 × 24 (ohne „w“/„h“): sie kommen als unterer Teil auf die
        // größere Karte, Herzstein auf Herzstein, ein gerader Gang führt vom neuen Tor hinunter.
        val ow = o.optInt("w", 24); val oh = o.optInt("h", 24)
        val legacy = ow != g.W || oh != g.H
        val dx = if (legacy) Game.HEART_X - 12 else 0
        val dy = if (legacy) Game.HEART_Y - 21 else 0
        fun target(oi: Int): Int {
            val x = oi % ow; val y = oi / ow
            if (!legacy) return oi
            if (x < 1 || y < 1 || x >= ow - 1 || y >= oh - 1) return -1
            val nx = x + dx; val ny = y + dy
            return if (g.own(nx, ny) && nx in 1 until Game.TW - 1 && ny in 1 until g.H - 1) g.idx(nx, ny) else -1
        }
        if (legacy) {
            for (y in 1..dy) for (x in 1 until Game.TW - 1) if (g.tiles[g.idx(x, y)] == Tile.FLOOR) g.tiles[g.idx(x, y)] = Tile.ROCK
            // Vom (zufälligen) Tor hinunter und dann zum alten Eingang über dem Herzstein.
            for (y in 1..dy) g.tiles[g.idx(g.gateX, y)] = Tile.FLOOR
            for (x in minOf(g.gateX, 13)..maxOf(g.gateX, 13)) g.tiles[g.idx(x, dy)] = Tile.FLOOR
        }
        g.surfaceStarted = o.optBoolean("surfaceStarted", false)
        g.surfaceProgress = o.optDouble("surfaceProgress", 0.0).toFloat()
        g.surfaceWaves = o.optInt("surfaceWaves", 0)
        o.optJSONArray("surfaceParties")?.let { a ->
            for (k in 0 until count(a)) {
                val p = a.getJSONObject(k)
                val ids = p.getJSONArray("ids").let { x -> List(count(x)) { x.getInt(it) } }
                g.surfaceParties += SurfaceParty(ids, p.optDouble("remaining", 0.0).toFloat(), p.optInt("power", 1))
            }
        }
        val t = o.getString("tiles")
        for (oi in t.indices) { val i = target(oi); if (i >= 0) g.tiles[i] = Tile.entries[t[oi].digitToInt(36)] }
        g.readFloors(o.optJSONObject("floors"))
        // Biome: ältere Stände haben keine – dort bleibt überall Fels.
        val bs = o.optString("biome", "")
        if (bs.isEmpty()) g.biome.fill(0) else for (oi in bs.indices) { val i = target(oi); if (i >= 0) g.biome[i] = bs[oi].digitToInt(36).toByte() }
        fun ints(key: String, into: IntArray) { val a = o.getJSONArray(key); for (oi in 0 until a.length()) { val i = target(oi); if (i >= 0) into[i] = a.getInt(oi) } }
        ints("room", g.room); ints("building", g.building); ints("trap", g.trap); ints("trapUses", g.trapUses)
        val lv = o.optString("engineLevel", "")
        if (lv.length == ow * oh) for (oi in lv.indices) { val i = target(oi); if (i >= 0) g.engineLevel[i] = lv[oi].digitToInt() }
        val wp = o.optString("wallParts", "")
        if (wp.length == ow * oh) for (oi in wp.indices) { val i = target(oi); if (i >= 0) g.wallParts[i] = wp[oi].digitToInt(36) }
        g.autoMan = o.optBoolean("autoMan", true); g.grandAuto = o.optBoolean("grandAuto", true)
        // Das Tor liegt, wo es im Stand liegt (ältere Stände: Mitte oben).
        (g.ox until g.ox + Game.TW).firstOrNull { g.tiles[g.idx(it, g.gateY)] == Tile.GATE }?.let { g.gateX = it }
        g.layoutSeed = o.optLong("layoutSeed", g.layoutSeed)
        if (g.solo) {
            o.optString("npcDug", "").let { s -> if (s.length == g.npcDug.size) for (i in s.indices) g.npcDug[i] = s[i] == '1' }
            fun kinds(key: String, into: IntArray, count: Int) { o.optJSONArray(key)?.let { a -> if (a.length() == into.size) for (i in into.indices) into[i] = a.optInt(i, -1).coerceIn(-1, count - 1) } }
            kinds("rivalRoom", g.rivalRoom, RoomType.entries.size); kinds("rivalBuilding", g.rivalBuilding, BuildingType.entries.size)
            o.optJSONObject("neighbour")?.let { g.neighbour?.readJson(g, it) }
            o.optJSONArray("npcs")?.let { a -> for (k in 0 until minOf(a.length(), g.npcs.size)) a.optJSONObject(k)?.let { g.npcs[k].readJson(g, it) } }
        }
        if (g.versus && !legacy) o.optJSONObject("match")?.let { readMatch(g, it) }
        val dm = o.getString("digMark"); for (oi in dm.indices) { val i = target(oi); if (i >= 0) g.digMark[i] = dm[oi] == '1' }
        fun marks(key: String, into: BooleanArray) { val s = o.optString(key, ""); if (s.length == ow * oh) for (oi in s.indices) { val i = target(oi); if (i >= 0) into[i] = s[oi] == '1' } }
        marks("nicheMark", g.nicheMark); marks("fillMark", g.fillMark)
        // Bauten und Räume starten nach dem Laden unbeschädigt.
        for (i in g.structureHp.indices) g.structureHp[i] = when {
            g.building[i] >= 0 -> Balance.STRUCTURE_HP_BUILDING
            g.room[i] >= 0 -> Balance.STRUCTURE_HP_ROOM
            else -> 0f
        }
        g.baseIntegrity = o.optDouble("baseIntegrity", Balance.BASE_INTEGRITY.toDouble()).toFloat()
        g.baseLives = o.optInt("baseLives", Balance.BASE_LIVES)
        val lost = o.optString("structureLost", "")
        if (lost.length == ow * oh) for (oi in lost.indices) { val i = target(oi); if (i >= 0) g.structureLost[i] = lost[oi] == '1' }
        for (e in o.optString("lostBuildings", "").split(',').filter { ':' in it }) {
            val i = e.substringBefore(':').toIntOrNull()?.let { target(it) } ?: continue
            if (i >= 0) runCatching { BuildingType.valueOf(e.substringAfter(':')) }.getOrNull()?.let { g.lostBuilding[i] = it.ordinal }
        }
        for (e in o.optString("lostRooms", "").split(',').filter { ':' in it }) {
            val i = e.substringBefore(':').toIntOrNull()?.let { target(it) } ?: continue
            if (i >= 0) runCatching { RoomType.valueOf(e.substringAfter(':')) }.getOrNull()?.let { g.lostRoom[i] = it.ordinal }
        }
        g.winKind = o.optString("winKind", "").takeIf { it.isNotEmpty() }?.let { runCatching { WinKind.valueOf(it) }.getOrNull() }
        g.gold = o.getDouble("gold").toFloat(); g.basalt = o.getDouble("basalt").toFloat(); g.food = o.getDouble("food").toFloat()
        g.essence = o.getDouble("essence").toFloat(); g.relics = o.getInt("relics"); g.research = o.getDouble("research").toFloat()
        g.techs.clear()
        o.getJSONArray("techs").let { a -> for (i in 0 until a.length()) g.techs += Tech.valueOf(a.getString(i)) }
        // Mauern halten mit Forschung und Ausbau mehr aus – erst jetzt ist beides bekannt.
        for (i in g.structureHp.indices) if (g.building[i] >= 0) g.structureHp[i] = g.structureMax(i)
        g.devotion = o.getDouble("devotion").toFloat(); g.fear = o.getDouble("fear").toFloat(); g.followers = o.getInt("followers")
        g.ration = Ration.valueOf(o.getString("ration")); g.tithe = Tithe.valueOf(o.getString("tithe")); g.pour = Pour.entries.firstOrNull { it.name == o.optString("pour") } ?: Pour.NORMAL; g.kegSips = o.optInt("kegSips")
        g.popularity = o.optDouble("popularity", Popularity.START.toDouble()).toFloat()
        g.relicBinding = o.optInt("relicBinding", 0)
        g.imps.clear()
        repeat(o.getInt("imps").coerceIn(0, MAX_IMPS)) { g.imps += Imp(g.heartX + 0.5f + (it % 4 - 1.5f), g.heartY - 1.5f) }
        g.broodBody = Body.valueOf(o.getString("broodBody"))
        g.readClutches(o.optJSONObject("clutches")); g.sentriesPerGate = o.optInt("sentries", Garrison.DEFAULT).coerceIn(0, Garrison.MAX)
        g.faction = runCatching { Faction.valueOf(o.optString("faction", Faction.BUND.name)) }.getOrDefault(Faction.BUND)
        g.factionChosen = o.optBoolean("factionChosen", false)
        g.factionMeter = o.optDouble("factionMeter", 0.0).toFloat()
        o.optJSONArray("unitUpgrades")?.let { a ->
            for (i in 0 until a.length()) { val id = a.optString(i); if (UnitUpgrades.byId(id) != null) g.unitUpgrades += id }
        }
        o.optJSONArray("pacts")?.let { a ->
            for (i in 0 until a.length()) { val key = a.optString(i); if (Diplomacy.byKey(key) != null) g.pacts += key }
        }
        g.nextCreatureId = o.getInt("nextCreatureId")
        g.herald.level = o.optInt("heraldLevel", 1).coerceIn(1, Herald.MAX_LEVEL)
        g.herald.xp = o.optDouble("heraldXp", 0.0).toFloat()
        g.herald.spawnTimer = o.optDouble("heraldSpawn", 0.0).toFloat()
        o.optJSONObject("heroSheet")?.let { g.herald.readJson(it) }
            ?: run { g.herald.freePoints = (g.herald.level - 1) * Herald.POINTS_PER_LEVEL }
        o.optJSONObject("armory")?.let { g.armory.read(it) }
        g.creatures.clear()
        o.getJSONArray("creatures").let { a ->
            for (i in 0 until count(a)) {
                val co = a.getJSONObject(i)
                val c = Creature(co.getInt("id"), Body.valueOf(co.getString("body")))
                co.getJSONArray("aspects").let { x -> for (k in 0 until count(x)) c.aspects += Aspect.valueOf(x.getString(k)) }
                c.pendingAspects = co.getJSONArray("pending").let { x -> (0 until count(x)).map { Aspect.valueOf(x.getString(it)) } }
                c.trait = co.getString("trait").takeIf { it.isNotEmpty() }?.let { Trait.valueOf(it) }
                c.x = co.getDouble("x").toFloat() + dx; c.y = co.getDouble("y").toFloat() + dy; c.hp = co.getDouble("hp").toFloat()
                c.state = CreatureState.valueOf(co.getString("state")); c.timer = co.getDouble("timer").toFloat()
                c.injuredUntilMs = co.getLong("injuredUntil")
                c.xp = co.optDouble("xp", 0.0).toFloat()
                c.herald = co.optBoolean("herald", false)
                c.mercName = co.optString("merc", "").ifEmpty { null }
                c.hybrid = co.optString("hybrid", "").takeIf { it.isNotEmpty() }?.let { n -> runCatching { Body.valueOf(n) }.getOrNull() }
                c.trinket = Trinket.byName(co.optString("trinket", ""))
                c.arms = Gear.byName(co.optString("arms", ""))?.takeIf { it.weapon }; c.mail = Gear.byName(co.optString("mail", ""))?.takeIf { !it.weapon }
                c.mind.cheer = co.optDouble("cheer", 60.0).toFloat(); c.mind.beloved = co.optInt("love", -1); c.mind.drunk = co.optDouble("drunk", 0.0).toFloat()
                c.hybridHp = co.optDouble("hybridHp", 1.0).toFloat()
                c.hybridDamage = co.optDouble("hybridDamage", 1.0).toFloat()
                c.craft = co.optJSONObject("craft")?.let { Crafted.read(it) }
                if (c.state == CreatureState.AKTIV) c.hp = c.maxHp
                g.creatures += c
            }
        }
        o.getJSONArray("expeditions").let { a ->
            for (i in 0 until count(a)) {
                val e = a.getJSONObject(i)
                val ids = e.getJSONArray("ids").let { x -> (0 until count(x)).map { x.getInt(it) } }
                g.expeditions += Expedition(
                    ExpeditionTarget.valueOf(e.getString("target")), Stance.valueOf(e.getString("stance")), ids,
                    e.getLong("start"), e.getLong("duration"), e.getLong("seed"),
                )
            }
        }
        o.getJSONArray("lastRaid").let { a -> for (i in g.lastRaidMs.indices) g.lastRaidMs[i] = a.getLong(i) }
        g.day = o.getInt("day"); g.dayTime = o.getDouble("dayTime").toFloat(); g.waveIndex = o.getInt("waveIndex")
        g.length = runCatching { GameLength.valueOf(o.getString("length")) }.getOrDefault(GameLength.KLASSISCH)
        g.difficulty = runCatching { Difficulty.valueOf(o.getString("difficulty")) }.getOrDefault(Difficulty.NORMAL)
        // Erst hier: Wie viele Wellen es gibt, hängt von Spiellänge und Schwierigkeit ab.
        g.waveIndex = g.waveIndex.coerceIn(0, g.waveCount)
        g.waveDoneToday = o.getBoolean("waveDoneToday"); g.waveDelay = o.getDouble("waveDelay").toFloat()
        g.tradeUsedToday = o.getBoolean("tradeUsedToday")
        g.heartHp = o.getDouble("heartHp").toFloat(); g.gameOver = o.getBoolean("gameOver"); g.victory = o.getBoolean("victory")
        g.testExpeditions = o.optBoolean("testExpeditions", false)
        o.optJSONArray("commandments")?.let { a ->
            for (i in 0 until count(a)) runCatching { Commandment.valueOf(a.getString(i)) }.getOrNull()?.let { g.commandments += it }
        }
        g.followerTimer = o.optDouble("followerTimer", 0.0).toFloat()
        // Ältere Spielstände kennen nur die Minuten aus der Statistik.
        g.totalTime = o.optDouble("playTime", 60.0 * (o.optJSONObject("stats")?.optInt(Stat.MINUTEN.name) ?: 0)).toFloat()
        g.commandmentDay = o.optInt("commandmentDay", 0); g.renown = o.optInt("renown", 0)
        g.objectiveIndex = o.optInt("objectiveIndex", 0).coerceAtLeast(0); g.tilesDug = o.optInt("tilesDug", 0)
        g.handUses = o.optInt("handUses", 0); g.expeditionsSent = o.optInt("expeditionsSent", 0)
        o.optJSONArray("lwDanger")?.let { a -> for (oi in 0 until a.length()) { val i = target(oi); if (i >= 0) g.lichtwacht.danger[i] = a.optInt(oi) / 100f } }
        o.optJSONArray("lwWeights")?.let { a -> for (i in g.lichtwacht.weights.indices) g.lichtwacht.weights[i] = a.optDouble(i, 1.0).toFloat() }
        g.lichtwacht.wavesLearned = o.optInt("lwWaves", 0)
        o.optJSONObject("rival")?.let { j ->
            val r = g.rival
            r.faction = Faction.entries.firstOrNull { it.name == j.optString("faction") }
            r.strength = j.optDouble("strength", 14.0).toFloat(); r.renown = j.optInt("renown")
            r.hostility = j.optDouble("hostility", 20.0).toFloat(); r.truceUntilDay = j.optInt("truce"); r.raidedDay = j.optInt("raided", -1)
            r.crushed = j.optBoolean("crushed"); r.playerWins = j.optInt("pw"); r.rivalWins = j.optInt("rw")
        }
        fun names(key: String): List<String> = o.optJSONArray(key)?.let { a -> (0 until count(a)).map { a.getString(it) } } ?: emptyList()
        g.dream = o.optDouble("dream", 0.0).toFloat()
        g.readAfterlife(o.optJSONObject("afterlife"))
        g.winRule = WinRule.entries.firstOrNull { it.name == o.optString("winRule") } ?: WinRule.KLASSISCH; g.alliedVictory = o.optBoolean("alliedVictory", true)
        for ((key, into) in listOf("allySeats" to g.allySeats, "alliedBy" to g.alliedBy)) o.optJSONArray(key)?.let { a -> for (k in 0 until a.length()) into += a.optInt(k, -1) }
        o.optJSONObject("allyBroken")?.let { m -> for (k in m.keys()) k.toIntOrNull()?.let { g.allyBroken[it] = m.optInt(k) } }
        names("spellSpoils").forEach { n -> Faction.entries.firstOrNull { it.name == n }?.let { g.spellSpoils += it } }
        g.quickSpells += names("quickSpells").mapNotNull { Spell.byName(it) }; g.heartsBroken = o.optInt("heartsBroken")
        o.optJSONObject("spellCasts")?.let { m -> for (s in Spell.entries) m.optInt(s.name, 0).let { if (it > 0) g.spellCasts[s] = it } }
        names("boons").forEach { n -> runCatching { Boon.valueOf(n) }.getOrNull()?.let { g.boons += it } }
        g.stats.read(o.optJSONObject("stats"))
        o.optJSONObject("skills")?.let { j -> for (s in PlayerSkill.entries) j.optInt(s.name).let { n -> if (n > 0) g.skills[s] = min(n, PlayerSkill.MAX) } }
        fun reward(n: String) = WaveReward.entries.firstOrNull { it.name == n }
        g.rewards += names("rewards").mapNotNull(::reward); g.rewardChoices = names("rewardChoices").mapNotNull(::reward); g.rewardsOwed = o.optInt("rewardsOwed")
        g.refreshSkillMods()
        g.dreamChoices = names("dreamChoices").mapNotNull { n -> runCatching { Boon.valueOf(n) }.getOrNull() }
        g.bloodMoon = o.optBoolean("bloodMoon", false)
        g.bestStreak = o.optInt("bestStreak", 0); g.heroesSlain = o.optInt("heroesSlain", 0)
        g.eventsSeen += names("eventsSeen")
        g.pendingEvent = o.optString("pendingEvent", "").takeIf { it.isNotEmpty() && Events.byKey(it) != null }
        g.eventTimer = o.optDouble("eventTimer", 0.0).toFloat()
        g.extraHeroes = o.optInt("extraHeroes", 0).coerceIn(0, MAX_EXTRA_HEROES); g.sealBroken = o.optBoolean("sealBroken", false)
        g.artifacts.clear()
        names("artifacts").forEach { n -> runCatching { Artifact.valueOf(n) }.getOrNull()?.let { g.artifacts += it } }
        g.marketMood = o.optDouble("marketMood", 1.0).toFloat().coerceIn(0.5f, 1.5f)
        g.marketDay = o.optInt("marketDay", 0)
        g.artifactsBought = o.optInt("artifactsBought", 0); g.artifactsSold = o.optInt("artifactsSold", 0)
        g.mercenariesBought = o.optInt("mercenariesBought", 0)
        fun art(o: JSONObject): Artifact? =
            o.optString("artifact", "").takeIf { it.isNotEmpty() }?.let { n -> runCatching { Artifact.valueOf(n) }.getOrNull() }
        fun body(o: JSONObject): Body? =
            o.optString("body", "").takeIf { it.isNotEmpty() }?.let { n -> runCatching { Body.valueOf(n) }.getOrNull() }
        g.marketListings.clear()
        o.optJSONArray("marketListings")?.let { a ->
            for (i in 0 until count(a)) {
                val l = a.getJSONObject(i)
                val art = art(l); val body = body(l)
                if (art != null || body != null)
                    g.marketListings += MarketListing(art, body, l.optString("seller", "?"), l.optDouble("price", 0.0).toFloat(), l.optInt("day", g.day))
            }
        }
        g.marketOffers.clear()
        o.optJSONArray("marketOffers")?.let { a ->
            for (i in 0 until count(a)) {
                val l = a.getJSONObject(i)
                val art = art(l); val body = body(l)
                if (art != null || body != null)
                    g.marketOffers += MarketOffer(art, body, l.optString("who", "?"), l.optDouble("price", 0.0).toFloat(), l.optBoolean("bid", false), l.optInt("day", g.day))
            }
        }
        g.marketOrders.clear()
        o.optJSONArray("marketOrders")?.let { a ->
            for (i in 0 until count(a)) {
                val l = a.getJSONObject(i)
                runCatching { Artifact.valueOf(l.getString("artifact")) }.getOrNull()?.let { art ->
                    g.marketOrders += MarketOrder(art, l.optDouble("price", 0.0).toFloat(), l.optInt("days", 1))
                }
            }
        }
        g.championId = o.optInt("championId", -1)
        if (g.champion == null) {
            // Ältere Spielstände kennen keinen Vorboten: er kommt beim Laden dazu.
            g.creatures.firstOrNull { it.isHerald }?.let { g.championId = it.id } ?: g.spawnChampion()
        }
        g.applyUnitUpgrades()
        g.readBattalions(o.optJSONArray("battalions")?.takeIf { it.length() <= MAX_LIST })
        g.mountTimer = o.optDouble("mountTimer", 0.0).toFloat()
        g.readMounts(o.optJSONArray("mounts")?.takeIf { it.length() <= MAX_LIST })
        g.readWilds(o.optJSONArray("wilds")?.takeIf { it.length() <= MAX_LIST })
        g.readTrinkets(o.optJSONObject("trinkets"), dx, dy)
        g.readPuzzle(o.optJSONObject("puzzle"), dx, dy)
        g.readRally(o.optJSONObject("rally"), dx, dy)
        g.readMishaps(o.optJSONObject("mishap"))
        g.readWonders(o.optJSONObject("wonders"), dx, dy)
        g.readCharm(o.optJSONObject("charm")); g.tally.read(o.optJSONObject("tally")); g.readGrudges(o.optJSONObject("grudges"))
        g.readWorks(o.optJSONObject("works"))
        g.designs.clear()
        o.optJSONArray("designs")?.let { a -> for (i in 0 until count(a)) CreatureDesign.fromJson(a.getJSONObject(i))?.let { g.designs += it } }
        g.pets.clear(); o.optJSONArray("pets")?.let { a -> for (i in 0 until count(a)) runCatching { g.pets += Animal.valueOf(a.getString(i)) } }
        g.dwellersMet.clear(); o.optJSONArray("dwellersMet")?.let { a -> for (i in 0 until count(a)) g.dwellersMet += a.getString(i) }
        g.applyBoonStats()
        g.applyChampionStats()
        g.guild.raid?.let { g.rejoinRaid(it) }
        // Der Feldzug zieht weiter; ältere Stände kennen nur die Teilnehmer, die dann wieder zu Hause stehen.
        if (o.optJSONObject("campaign")?.let { g.readCampaign(it) } != true) o.optJSONArray("sortie")?.let { ids ->
            val set = (0 until count(ids)).map { ids.getInt(it) }.toSet()
            g.creatures.filter { it.id in set && it.state == CreatureState.EXPEDITION }.forEach { it.state = CreatureState.AKTIV; it.x = g.heartX + 0.5f; it.y = g.heartY - 1.5f }
        }
        g.creatures.filter { it.state == CreatureState.AKTIV }.forEach { it.hp = it.maxHp }
        g.stats.prime(g)
        g.mapVersion++
        // Erst jetzt stehen Skills, Forschung und Anbauten fest: heile Bauten haben ihr volles Leben.
        for (i in g.structureHp.indices) if (g.building[i] >= 0) g.structureHp[i] = g.structureMax(i)
        o.optJSONObject("fight")?.let { readFight(g, it) }
        // Kreaturen, die mitten im Kampf verwundet wurden, warten wieder ihre 30 s ab.
        return g to o.getLong("savedAt")
    }
}
