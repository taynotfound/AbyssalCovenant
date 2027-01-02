package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiveTest {
    private fun fight(wave: Int = 12, seconds: Int = 14): Game = Game(7).also { g ->
        g.length = GameLength.MITTEL; g.chooseFaction(Faction.ORKS); g.waveIndex = wave
        repeat(12) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 6]).also { c -> c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f } }
        g.startWave(); repeat(seconds * 10) { g.food = 200f; g.heartHp = g.heartMax; g.update(0.1f, it * 100L) }
        // Die Lichtwacht kommt in Trupps: weiter, bis genug von ihnen da sind.
        var t = seconds * 10; while (g.heroes.size <= 3 && t++ < 600) { g.food = 200f; g.heartHp = g.heartMax; g.update(0.1f, t * 100L) }
        assertTrue(g.waveActive && g.heroes.size > 3, "${g.heroes.size}")
    }

    @Test
    fun watcherSeesTheBattle() {
        val g = fight(); g.heroes[0].chief = Chief.HENKER; g.heroes[1].look = Body.ROTZAHN; g.creatures[0].hp = 5f
        val m = loadLive(saveLive(g, 0L))
        assertTrue(m.mirror && m.waveActive); assertEquals(g.heroes.size, m.heroes.size); assertEquals(g.waveQueue.toList(), m.waveQueue.toList()); assertEquals(g.stairQueue.size, m.stairQueue.size)
        for ((a, b) in g.heroes.zip(m.heroes)) { assertEquals(a.type, b.type); assertEquals(a.hp, b.hp, 0.02f); assertEquals(a.maxHp, b.maxHp, 0.02f); assertTrue(abs(a.x - b.x) + abs(a.y - b.y) < 0.03f); assertEquals(a.chief, b.chief); assertEquals(a.look, b.look); assertEquals(a.twist, b.twist) }
        assertEquals(5f, m.creatures.first { it.id == g.creatures[0].id }.hp, 0.02f)
        assertFalse(JSONObject(saveLive(g, 0L)).has("fight"))
    }

    @Test
    fun watcherDecidesNothing() {
        val m = loadLive(saveLive(fight(49), 0L)); val w = m.waveIndex; val gold = m.stats.trophies.size
        m.heroes.clear(); m.waveQueue.clear(); m.stairQueue.clear(); repeat(50) { m.update(0.1f, it * 100L) }
        assertFalse(m.victory || m.gameOver); assertEquals(w, m.waveIndex); assertTrue(m.waveActive); assertEquals(gold, m.stats.trophies.size)
        m.heartHp = 0f; m.update(0.1f, 9000L); m.win(WinKind.SURVIVE); assertFalse(m.victory || m.gameOver)
        // Keine erfundenen Wellen zwischen zwei Ständen
        val p = loadLive(saveLive(Game(7).also { it.chooseFaction(Faction.ORKS); it.dayTime += it.secondsToWave - 1f }, 0L)); repeat(100) { p.update(0.1f, it * 100L) }
        assertFalse(p.waveActive); assertTrue(p.heroes.isEmpty())
    }

    @Test
    fun nothingJumpsBetweenStates() {
        val g = fight(); val a = loadLive(saveLive(g, 0L)); repeat(12) { a.update(0.1f, it * 100L); g.update(0.1f, it * 100L) }
        val imp = a.imps.first(); val at = a.heroes.associate { it.uid to (it.x to it.y) }
        val b = loadLive(saveLive(g, 0L)); val c = b.carryOver(a)
        assertTrue(c.heroes.size >= g.heroes.size - 2 && c.creatures.size == g.creatures.count { x -> a.creatures.any { it.id == x.id } }, "${c.heroes.size}/${g.heroes.size}")
        assertTrue(b.imps.first() === imp); assertTrue(b.heroes.count { at[it.uid] == (it.x to it.y) } * 2 > b.heroes.size, "die meisten bleiben, wo sie waren")
        assertEquals(0, b.carryOver(Game(8)).heroes.size)
    }

    @Test
    fun brokenLiveDataIsHarmless() {
        val o = JSONObject(SaveGame.save(Game(7).also { it.chooseFaction(Faction.ORKS) }, 0L))
        o.put("live", JSONObject("""{"wave":true,"stairs":999999,"queue":["X",3],"heroes":[{"t":"NIX"},5,{"t":"KNAPPE","x":-5,"y":3},{"t":"KNAPPE","x":1e30,"y":3},{"t":"KNAPPE","x":5,"y":5,"hp":-4,"max":-9,"chief":"??","grudge":"wer"}],"units":{"0":-9},"allies":[{"b":"??"},{"b":"MAER_RIESE","x":9999,"y":1}]}"""))
        val m = loadLive(o.toString()); assertEquals(1, m.heroes.size); assertNull(m.heroes[0].chief); assertTrue(m.stairQueue.size <= 400); assertNotNull(m.creatures.single { it.allied })
        repeat(30) { m.update(0.1f, it * 100L) }
    }

    /** Mitten in der Welle beendet: Die Schlacht geht weiter, statt mit geheilten Leuten neu zu beginnen. */
    @Test
    fun aBattleGoesOnAfterLoading() {
        val g = fight(12, 6); g.heroes[0].chief = Chief.HENKER; g.heroes[0].pulseTimer = 2.5f; g.heroes[1].poison = 3f; g.creatures[0].hp = 5f; g.spawnTimer = 1.1f; g.stairQueue += Floors.HOLE + 99 to HeroType.KNAPPE
        g.siegeQueue += SiegeGear.entries[0]; g.waveCombo = 9; g.waveKinds += DamageType.GIFT; g.lichtwacht.recordDealt(HeroType.KNAPPE, 50f)
        val b = SaveGame.load(SaveGame.save(g, 0L)).first
        assertTrue(b.waveActive && !b.mirror); assertEquals(g.waveIndex, b.waveIndex); assertEquals(g.waveQueue.toList(), b.waveQueue.toList()); assertEquals(g.siegeQueue.toList(), b.siegeQueue.toList()); assertEquals(1.1f, b.spawnTimer, 0.01f)
        assertEquals(g.heroes.map { Triple(it.type, it.chief, it.lastTile) }, b.heroes.map { Triple(it.type, it.chief, it.lastTile) }); assertEquals(2.5f, b.heroes[0].pulseTimer, 0.01f); assertEquals(3f, b.heroes[1].poison, 0.01f)
        for ((x, y) in g.heroes.zip(b.heroes)) assertEquals(x.hp, y.hp, 0.02f)
        assertEquals(5f, b.creatures.first { it.id == g.creatures[0].id }.hp, 0.02f); assertEquals(9, b.waveCombo); assertTrue(DamageType.GIFT in b.waveKinds); assertEquals(g.heroesSlain - g.waveSlain, b.heroesSlain - b.waveSlain)
        assertTrue(b.stairQueue.isEmpty(), "Treppen, die es nicht gibt, fallen weg"); assertEquals(b.heroes.size, b.heroes.map { it.uid }.toSet().size); assertTrue(b.nextHeroUid > b.heroes.maxOf { it.uid })
        assertEquals(g.lichtwacht.waveNotes().map { a -> a.map { Math.round(it) } }, b.lichtwacht.waveNotes().map { a -> a.map { Math.round(it) } })
        // Die Welle endet wie jede andere, und genau einmal
        val wave = b.waveIndex; var n = 0
        while (b.waveActive && n++ < 6000) { b.heartHp = b.heartMax; b.food = 200f; b.creatures.forEach { it.hp = it.maxHp }; for (h in b.heroes) h.hp -= 1f; b.update(0.1f, n * 100L) }
        assertFalse(b.waveActive); assertEquals(wave + 1, b.waveIndex); assertTrue(b.waveDoneToday)
        // Notausgang und ältere Stände: die Welle beginnt von vorn
        val old = SaveGame.load(withoutFight(SaveGame.save(g, 0L))!!).first; assertFalse(old.waveActive); assertTrue(old.heroes.isEmpty()); assertNull(withoutFight(SaveGame.save(old, 0L)))
    }

    /** Wer mittendrin neu lädt, bekommt weder mehr Helden noch mehr Beute als ohne. */
    @Test
    fun reloadingEarnsNothing() {
        fun heads(reload: Boolean): Int {
            var g = fight(12, 6); val start = g.heroesSlain; var n = 0
            while (g.waveActive && n++ < 6000) {
                g.heartHp = g.heartMax; g.food = 200f; for (h in g.heroes) h.hp = minOf(h.hp, 1f); g.update(0.1f, n * 100L)
                if (reload && n % 40 == 0) g = SaveGame.load(SaveGame.save(g, n * 100L)).first
            }
            assertFalse(g.waveActive); assertEquals(13, g.waveIndex); return g.heroesSlain - start
        }
        val once = heads(false); val often = heads(true); assertTrue(abs(once - often) <= 3, "$once ohne, $often mit Laden")
    }

    @Test
    fun invadersOfAPlayerSurviveLoading() {
        val g = Game(42, 2, 0, 0).also { it.chooseFaction(Faction.ORKS); it.readPeer(1, "Mia", false, JSONObject("{}")) }
        g.receiveInvasion(1, "Mia", PvpAct(1, 0, PvpAct.INVADE, name = "ROTZAHN:80:9;ROTZAHN:80:9")); assertEquals(2, g.heroes.size)
        val b = SaveGame.load(SaveGame.save(g, 0L)).first; assertEquals(2, b.heroes.size); assertEquals(setOf(1), b.invadersFrom.toSet()); assertTrue(b.heroes.all { it.npc && it.look == Body.ROTZAHN }); assertFalse(b.waveActive)
    }

    @Test
    fun brokenFightDataIsHarmless() {
        val o = JSONObject(SaveGame.save(fight(), 0L)); val f = o.getJSONObject("fight")
        f.put("more", JSONObject.NULL).put("steps", JSONObject("""{"a":1}""")).put("siege", org.json.JSONArray("[5,\"X\"]")).put("gear", org.json.JSONArray("[1,{\"id\":-4}]")).put("worn", org.json.JSONArray("[{\"i\":-3},{\"i\":99999999,\"hp\":3}]")).put("next", 1e30).put("notes", org.json.JSONArray("[[1,2],5]")).put("show", 7)
        val g = SaveGame.load(o.toString()).first; assertTrue(g.waveActive); repeat(50) { g.update(0.1f, it * 100L) }
    }

    /** Feldzug, Raubzug und Wachen überstehen das Laden, und zwar gegen dasselbe Ziel. */
    @Test
    fun campaignsKeepMarching() {
        val g = Game(8, pvpPlayers = 2, pvpSeat = 0, pvpAi = 1); val v = g.villages.single(); v.digHallNow(g); g.chooseFaction(Faction.ORKS); v.attackTimer = 1e9f; g.sentriesPerGate = 0
        val team = List(4) { g.spawnCreature(Body.ROTZAHN) }; assertNull(g.marchOnNpc(team, v)); g.sortie!!.tower = 40f
        repeat(150) { g.heartHp = g.heartMax; g.update(0.1f, it * 100L) }; team[0].hp = 7f
        g.guild.raid = Raid(v.name).also { it.siege = true; it.foe = v; it.phase = RaidPhase.SIEGE; it.members += Creature(-1, Body.ROTZAHN).also { c -> c.x = v.heartX + 1.5f; c.y = v.heartY + 0.5f } }
        val r = g.sortie!!; assertTrue(v.guards.isNotEmpty())
        val b = SaveGame.load(SaveGame.save(g, 0L)).first; val s = assertNotNull(b.sortie)
        assertTrue(s.own && s.siege && s.foe === b.villages[0]); assertEquals(r.phase, s.phase); assertEquals(r.goal, s.goal); assertEquals(r.tower, s.tower, 0.01f)
        assertEquals(r.members.map { it.id to it.hp }, s.members.map { it.id to it.hp }); assertTrue(s.members.all { m -> b.creatures.any { it === m } && m.state == CreatureState.EXPEDITION })
        assertTrue(b.guild.raid!!.foe === b.villages[0], "die Söldner behalten ihr Ziel"); assertEquals(v.guards.map { it.type to it.hp }, b.villages[0].guards.map { it.type to it.hp })
        assertNull(b.recallSortie()); repeat(1500) { b.heartHp = b.heartMax; b.update(0.1f, it * 100L) }; assertNull(b.sortie); assertTrue(b.creatures.none { it.state == CreatureState.EXPEDITION })
        // Ältere oder beschädigte Stände: alle stehen wieder zu Hause
        for (bad in listOf<Any?>(null, JSONObject("""{"ids":[1,"x"],"foe":77}"""), JSONObject("""{"ids":5}"""), JSONObject("""{"ids":[],"goal":99999999}"""))) {
            val o = JSONObject(SaveGame.save(g, 0L)); if (bad == null) o.remove("campaign") else o.put("campaign", bad)
            val l = SaveGame.load(o.toString()).first; repeat(1500) { l.heartHp = l.heartMax; l.update(0.1f, it * 100L); if (l.sortie == null) return@repeat }
            assertTrue(l.creatures.none { it.state == CreatureState.EXPEDITION }, "$bad")
        }
    }

    /** Verbündete behalten Segen, Bollwerk und Erfahrung, beim Laden wie beim Schlüpfen anderer. */
    @Test
    fun alliesKeepTheirStrength() {
        val g = Game(5); g.chooseFaction(Faction.ORKS); val plain = g.spawnCreature(Body.entries.first { it.faction == Faction.ORKS && it.tier == 1 }).maxHp
        g.boons += Boon.ZAEHE; g.heroes += Hero(HeroType.KNAPPE, g.heartX + 3f, g.heartY - 3f); g.waveActive = true
        val a = g.spawnCreature(Body.entries.first { it.faction == Faction.ORKS && it.tier == 1 }); a.allied = true; a.bulwark = 1.4f; a.xp = 45f; a.hp = a.maxHp
        val full = a.maxHp; assertTrue(full > plain * 1.6f, "$full $plain")
        g.spawnCreature(a.body); assertEquals(full, a.maxHp, 0.01f); assertEquals(full, a.hp, 0.01f)
        val b = SaveGame.load(SaveGame.save(g, 0L)).first.creatures.single { it.allied }; assertEquals(full, b.maxHp, 0.05f); assertEquals(full, b.hp, 0.05f); assertEquals(45f, b.xp)
        a.state = CreatureState.VERWUNDET; a.hp = 0f; assertTrue(SaveGame.load(SaveGame.save(g, 0L)).first.creatures.none { it.allied }, "Gefallene stehen nicht wieder auf")
    }
}
