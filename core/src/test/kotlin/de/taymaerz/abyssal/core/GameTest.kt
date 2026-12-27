package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float, nowMs: Long = now) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, nowMs); t += 0.1f }
    }

    @Test
    fun impsDigMarkedRockAndDeliverBasalt() {
        val g = Game(1)
        // Fels neben dem Herzbereich markieren
        val targets = listOf(9 to 34, 9 to 35, 8 to 34)
        targets.forEach { (x, y) -> assertEquals(Tile.ROCK, g.tiles[g.idx(x, y)]); g.setDigMark(x, y, true) }
        val basalt0 = g.basalt
        run(g, 30f)
        targets.forEach { (x, y) -> assertEquals(Tile.FLOOR, g.tiles[g.idx(x, y)], "($x,$y) sollte gegraben sein") }
        assertTrue(g.basalt > basalt0)
    }

    @Test
    fun farmProducesFoodOnlyOnFloor() {
        val g = Game(2)
        val rock = g.tiles.indices.first { g.tiles[it] == Tile.ROCK }
        assertNotNull(g.paintRoom(rock % g.W, rock / g.W, RoomType.FARM)) // Fels
        g.basalt = 300f
        var painted = 0
        for (y in 33..36) for (x in 10..11) if (g.paintRoom(x, y, RoomType.FARM) == null) painted++
        for (x in 15..16) for (y in 33..34) if (g.paintRoom(x, y, RoomType.FARM) == null) painted++
        assertEquals(12, painted)
        assertTrue(g.roomWorks(RoomType.FARM))
        assertTrue(g.foodRate() > 0f)
    }

    @Test
    fun hallRoomsNeedStollenbau() {
        val g = Game(3)
        g.gold = 300f; g.basalt = 300f
        assertNotNull(g.paintRoom(10, 33, RoomType.TEMPEL))
        g.research = 100f
        assertNull(g.learn(Tech.SPITZHACKE))
        assertNull(g.learn(Tech.STOLLENBAU))
        assertNull(g.paintRoom(10, 33, RoomType.TEMPEL))
    }

    @Test
    fun techPrerequisitesAreEnforced() {
        val g = Game(4)
        g.research = 1000f
        assertNotNull(g.learn(Tech.DRITTE_BINDUNG))
        assertNull(g.learn(Tech.ERSTE_BINDUNG))
        assertNull(g.learn(Tech.ZWEITE_BINDUNG))
        assertNull(g.learn(Tech.DRITTE_BINDUNG))
        assertEquals(3, g.maxAspects)
    }

    @Test
    fun fusionAddsAspectsAfterWaiting() {
        val g = Game(5)
        g.techs += listOf(Tech.SPITZHACKE, Tech.STOLLENBAU, Tech.ERSTE_BINDUNG)
        g.gold = 300f; g.basalt = 300f; g.essence = 100f
        for (y in 33..36) for (x in 10..11) g.paintRoom(x, y, RoomType.ALTAR)
        for (x in 15..16) for (y in 33..34) g.paintRoom(x, y, RoomType.ALTAR)
        val c = g.creatures.first()
        assertNull(g.startFusion(c, listOf(Aspect.HORNSCHAEDEL, Aspect.KLAUEN)))
        assertEquals(CreatureState.FUSION, c.state)
        assertNotNull(g.startFusion(g.creatures[1], listOf(Aspect.KLAUEN, Aspect.KLAUEN)))
        run(g, 120f)
        assertEquals(CreatureState.AKTIV, c.state)
        assertEquals(listOf(Aspect.HORNSCHAEDEL, Aspect.KLAUEN), c.aspects)
        assertEquals(ArmorClass.SCHWER, c.armor)
    }

    @Test
    fun damageTableMatchesConcept() {
        assertEquals(1.25f, DamageTable.factor(DamageType.HIEB, ArmorClass.LEICHT))
        assertEquals(1.25f, DamageTable.factor(DamageType.FEUER, ArmorClass.SCHWER))
        assertEquals(1.5f, DamageTable.factor(DamageType.DUNKEL, ArmorClass.GEIST))
    }

    @Test
    fun firstWaveIsDefendedByStartingGoblins() {
        val g = Game(6)
        g.startWave()
        run(g, 120f)
        assertFalse(g.gameOver)
        assertEquals(1, g.waveIndex)
        assertFalse(g.waveActive)
    }

    @Test
    fun undefendedHeartFalls() {
        val g = Game(7)
        g.creatures.clear()
        g.startWave(); g.waveQueue.add(HeroType.PALADIN)
        run(g, 600f)
        assertTrue(g.gameOver)
    }

    @Test
    fun expeditionResolvesDeterministicallyAfterDuration() {
        fun attempt(): Pair<Float, Float> {
            val g = Game(8)
            val team = g.creatures.take(2)
            assertNull(g.startExpedition(ExpeditionTarget.HELLBACH, Stance.AUSGEWOGEN, team, now))
            assertTrue(team.all { it.state == CreatureState.EXPEDITION })
            run(g, 2f, now + 3600_000L)
            assertEquals(1, g.expeditions.size)
            run(g, 2f, now + 2 * 3600_000L + 1000)
            assertEquals(0, g.expeditions.size)
            return g.gold to g.food
        }
        assertEquals(attempt(), attempt())
    }

    @Test
    fun offlineIsCappedAndIgnoresNegativeJumps() {
        val g = Game(9)
        val gold0 = g.gold
        assertNull(g.applyOffline(now, now - 5000_000L))
        assertEquals(gold0, g.gold)
        val card = g.applyOffline(now, now + 100L * 3600_000L)
        assertNotNull(card)
        assertTrue(g.gold <= g.storage)
        val g2 = Game(9)
        g2.applyOffline(now, now + 8L * 3600_000L)
        assertEquals(g2.gold, g.gold)
    }

    @Test
    fun saveAndLoadRoundTrip() {
        val g = Game(10)
        g.setDigMark(8, 20, true)
        g.techs += Tech.FALLENBAU
        g.creatures.first().aspects += Aspect.KLAUEN
        g.gold = 123f
        val json = SaveGame.save(g, now)
        val (l, savedAt) = SaveGame.load(json)
        assertEquals(now, savedAt)
        assertEquals(123f, l.gold)
        assertTrue(l.digMark[l.idx(8, 20)])
        assertTrue(Tech.FALLENBAU in l.techs)
        assertEquals(listOf(Aspect.KLAUEN), l.creatures.first().aspects)
        assertEquals(g.tiles.toList(), l.tiles.toList())
    }

    @Test
    fun badMoodCausesUnrest() {
        val g = Game(11)
        g.devotion = 5f; g.fear = 5f
        val followers0 = g.followers
        run(g, 45f)
        assertTrue(g.followers < followers0)
    }

    @Test
    fun fullDayCycleAdvancesDayAndPostsOmen() {
        val g = Game(12)
        run(g, Balance.DAY_SECONDS + 400f)
        assertTrue(g.day >= 2, "day=${g.day} t=${g.dayTime} wave=${g.waveActive} heroes=${g.heroes.size} over=${g.gameOver}")
        assertTrue(g.cards.any { it.icon == "🔮" }, g.cards.joinToString { it.title })
    }
}

class AlphaFeatureTest {
    private val now = 1_800_000_000_000L
    private fun run(g: Game, seconds: Float) { var t = 0f; while (t < seconds) { g.update(0.1f, now); t += 0.1f } }

    @Test
    fun commandmentsChangeEconomyAndRespectSlots() {
        val g = Game(20)
        val base = g.goldRate()
        kotlin.test.assertNull(g.proclaim(Commandment.ZEHNT))
        kotlin.test.assertTrue(g.goldRate() > base * 1.2f)
        // nur ein Platz als Anwärter
        kotlin.test.assertNotNull(g.proclaim(Commandment.PILZE))
        g.revoke(Commandment.ZEHNT)
        kotlin.test.assertTrue(g.commandments.isEmpty())
        g.renown = Rank.HOHEPRIESTER.renown
        kotlin.test.assertEquals(5, g.commandmentSlots)
    }

    @Test
    fun onlyOneNewCommandmentPerDay() {
        val g = Game(21)
        g.renown = 20; g.essence = 100f
        kotlin.test.assertNull(g.proclaim(Commandment.GESANG))
        kotlin.test.assertNotNull(g.proclaim(Commandment.FURCHT))
        g.day = 2
        kotlin.test.assertNull(g.proclaim(Commandment.FURCHT))
    }

    @Test
    fun handPicksUpAndDropsCreatures() {
        val g = Game(22)
        val c = g.creatures.first()
        kotlin.test.assertTrue(g.pickUp(c.x, c.y))
        kotlin.test.assertTrue(c.held)
        val rock = g.tiles.indices.first { g.tiles[it] == Tile.ROCK }
        kotlin.test.assertFalse(g.drop(rock % g.W + 0.5f, rock / g.W + 0.5f)) // Fels: zurück an den Platz
        kotlin.test.assertFalse(c.held)
        kotlin.test.assertTrue(g.pickUp(c.x, c.y))
        kotlin.test.assertTrue(g.drop(11.5f, 32.5f))
        kotlin.test.assertEquals(11.5f, c.x); kotlin.test.assertEquals(32.5f, c.y)
        kotlin.test.assertEquals(1, g.handUses)
    }

    @Test
    fun prodCostsMoodAndBoosts() {
        val g = Game(23)
        val imp = g.imps.first()
        val dev = g.devotion
        kotlin.test.assertNull(g.prod(imp.x, imp.y))
        kotlin.test.assertTrue(imp.boost > 0f)
        kotlin.test.assertTrue(g.devotion < dev)
        kotlin.test.assertNotNull(g.prod(imp.x, imp.y)) // Abklingzeit
    }

    @Test
    fun firstObjectiveCompletesAfterDigging() {
        val g = Game(24)
        for (x in 4..9) g.setDigMark(x, 34, true)
        run(g, 60f)
        kotlin.test.assertTrue(g.objectiveIndex >= 1, "tilesDug=${g.tilesDug}")
        kotlin.test.assertTrue(g.renown >= 1)
    }

    @Test
    fun saveKeepsCommandmentsAndObjectives() {
        val g = Game(25)
        g.proclaim(Commandment.TEILEN); g.objectiveIndex = 3; g.renown = 4
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        kotlin.test.assertEquals(listOf(Commandment.TEILEN), l.commandments)
        kotlin.test.assertEquals(3, l.objectiveIndex)
        kotlin.test.assertEquals(Rank.JUENGER, l.rank)
    }
}

class LichtwachtTest {
    private val now = 1_800_000_000_000L

    @Test
    fun learnedDangerReroutesCautiousHeroes() {
        val g = Game(30)
        // Fester Probeweg statt des zufälligen: Tor oben in der Mitte, Gang mit Knicken.
        for (y in 0..30) for (x in 1 until Game.TW - 1) if (g.tiles[g.idx(x, y)] != Tile.HARD) g.tiles[g.idx(x, y)] = Tile.ROCK
        g.tiles[g.idx(g.gateX, 0)] = Tile.HARD
        g.gateX = Game.GATE_X; g.tiles[g.idx(Game.GATE_X, 0)] = Tile.GATE
        fun carve(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in minOf(y0, y1)..maxOf(y0, y1)) for (x in minOf(x0, x1)..maxOf(x0, x1)) g.tiles[g.idx(x, y)] = Tile.FLOOR
        }
        carve(13, 1, 13, 7); carve(13, 7, 19, 7); carve(19, 7, 19, 15); carve(19, 15, 7, 15); carve(7, 15, 7, 23)
        carve(7, 23, 17, 23); carve(17, 23, 17, 29); carve(17, 29, 13, 29); carve(13, 29, 13, 31)
        // Zweiter Weg: vom Gangknick bei (13,7) gerade hinunter zum Quergang in Zeile 15 (Spalte 13 ist dort Fels)
        for (y in 8..14) g.tiles[g.idx(13, y)] = Tile.FLOOR
        val bold = FloatArray(g.W * g.H)
        g.lichtwacht.field(g, 0f, bold)
        // Ohne Erfahrung ist die Abkürzung über Spalte 13 der Weg
        kotlin.test.assertTrue(bold[g.idx(13, 10)] < bold[g.idx(19, 10)])
        // Viele Tode auf der Abkürzung
        repeat(4) { g.lichtwacht.recordDeath(g.idx(13, 11)) }
        val cautious = FloatArray(g.W * g.H)
        g.lichtwacht.field(g, 1.2f, cautious)
        // Vom Gangknick aus ist jetzt der lange Weg billiger als die gefährliche Abkürzung
        kotlin.test.assertTrue(cautious[g.idx(14, 7)] < cautious[g.idx(13, 8)], "Vorsichtige Helden sollten die Abkürzung meiden")
    }

    @Test
    fun weightsFavourEffectiveHeroTypes() {
        val l = Lichtwacht()
        repeat(3) { l.recordSpawn(HeroType.KNAPPE); l.recordSpawn(HeroType.BOGEN) }
        l.recordDealt(HeroType.BOGEN, 200f); l.recordProgress(HeroType.BOGEN, 2.5f)
        l.endWave()
        kotlin.test.assertTrue(l.weights[HeroType.BOGEN.ordinal] > l.weights[HeroType.KNAPPE.ordinal])
        val picks = l.reinforcements(3, kotlin.random.Random(1))
        kotlin.test.assertEquals(2, picks.size)
    }

    @Test
    fun memorySurvivesSaving() {
        val g = Game(31)
        g.lichtwacht.recordDeath(g.idx(12, 4)); g.lichtwacht.weights[2] = 2.5f; g.lichtwacht.wavesLearned = 2
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        kotlin.test.assertTrue(l.lichtwacht.danger[l.idx(12, 4)] > 2.9f)
        kotlin.test.assertEquals(2.5f, l.lichtwacht.weights[2], 0.001f)
        kotlin.test.assertEquals(2, l.lichtwacht.wavesLearned)
    }

    /** Ein Koop-Stand kommt von einem fremden Gerät: absurde Zahlen und Listen dürfen das eigene nicht lahmlegen. */
    @Test
    fun hostileSaveIsClamped() {
        val o = org.json.JSONObject(SaveGame.save(Game(5), now))
        o.put("imps", 50_000_000).put("extraHeroes", 50_000_000).put("waveIndex", -3).put("objectiveIndex", -1)
        val one = o.getJSONArray("creatures").getJSONObject(0)
        o.put("creatures", org.json.JSONArray(List(5000) { one }))
        val (g, _) = SaveGame.load(o.toString())
        assertTrue(g.imps.size <= 64)
        assertTrue(g.creatures.size <= 1001)
        assertTrue(g.extraHeroes <= 50)
        assertEquals(0, g.waveIndex)
        assertEquals(0, g.objectiveIndex)
        o.put("pvpPlayers", 4000).put("pvpSeat", 77)
        assertTrue((SaveGame.load(SaveGame.save(Game(5, 4, 3), now)).first.pvp?.players ?: 0) == 4, "ein echter PvP-Berg lädt unverändert")
        runCatching { SaveGame.load(o.toString()) }.getOrNull()?.let { assertTrue((it.first.pvp?.players ?: 0) <= 4) }
    }
}
