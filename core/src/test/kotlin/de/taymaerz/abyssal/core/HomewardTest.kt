package de.taymaerz.abyssal.core

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomewardTest {
    private fun Game.toGate(c: Creature) = hypot(c.x - gateX - 0.5f, c.y - gateY - 0.5f)
    private fun game() = Game(1).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS) }

    @Test
    fun nobodyCampsAtTheEntrance() {
        val g = game(); val c = g.spawnCreature(rosterOf(Faction.ORKS).first()); c.x = g.gateX + 0.5f; c.y = g.gateY + 0.5f
        repeat(900) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(g.toGate(c) > GATE_CAMP, "${g.toGate(c)}")
    }

    @Test
    fun everyoneReturnsAfterTheWave() {
        val g = game(); repeat(6) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }
        g.startWave(); val camps = g.creatures.associate { it.id to it.camp }; assertTrue(camps.values.all { it >= 0 })
        var t = 0; while (g.waveActive && t++ < 3000) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(!g.waveActive); repeat(900) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(g.creatures.filter { it.available }.all { g.toGate(it) > GATE_CAMP })
    }

    /** Trupps kommen dicht hintereinander, im Schnitt aber so schnell wie einzeln. */
    @Test
    fun squadsKeepTheAveragePace() {
        val g = game(); assertEquals(3, g.squadSize()); g.waveIndex = 45; assertEquals(6, g.squadSize())
        assertEquals(1.6f * 12, (0 until 12).map { g.nextEntry(it, 1.6f) }.sum(), 0.01f); assertEquals(0.35f, g.nextEntry(1, 1.6f)); assertTrue(g.nextEntry(0, 0.2f) > 0f)
    }

    /** Spät in der Partie sieht man die Welle noch, statt dass sie am Tor verpufft. */
    @Test
    fun lateWavesReachTheDungeon() {
        val g = game(); repeat(14) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }; g.waveIndex = 15; repeat(300) { g.food = 200f; g.update(0.1f, 0L) }
        g.startWave(); val seen = HashSet<Hero>(); var life = 0f; var t = 0
        while (g.waveActive && t++ < 2500 && !g.gameOver) { g.food = 200f; g.update(0.1f, 0L); seen += g.heroes; life += g.heroes.size * 0.1f }
        assertTrue(seen.size >= 6, "${seen.size}"); assertTrue(life / seen.size > 6f, "${life / seen.size}")
    }

    /** Der selbstständige Hauptheld lässt seine Leute vor. */
    @Test
    fun theHeraldDoesNotRunAheadAlone() {
        val g = game(); val c = g.creatures.first { it.isHerald }; g.herald.auto = true; g.creatures.removeAll { it !== c }; c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f
        val foe = Hero(HeroType.PALADIN, g.gateX + 0.5f, g.gateY + 0.5f); g.heroes += foe; assertTrue(!g.staysBehind(c), "allein kämpft er sofort")
        val troop = List(8) { g.spawnCreature(rosterOf(Faction.ORKS).first()).also { o -> o.x = c.x; o.y = c.y } }; assertTrue(g.staysBehind(c))
        troop.take(4).forEach { it.x = foe.x; it.y = foe.y + 2f }; assertTrue(!g.staysBehind(c)); troop.forEach { it.x = c.x; it.y = c.y }
        foe.x = c.x; foe.y = c.y - 2f; assertTrue(!g.staysBehind(c), "steht der Feind vor ihm, kämpft er")
    }

    /** Schlüpft oder kommt jemand dazu, heilt das den Haupthelden nicht. */
    @Test
    fun newUnitsDoNotHealTheHerald() {
        val g = game(); g.herald.level = 8; g.applyChampionStats(); val c = g.champion!!; c.hp = c.maxHp * 0.7f; val hp = c.hp
        g.spawnCreature(rosterOf(Faction.ORKS).first()); assertEquals(hp, c.hp, 0.01f); g.applyUnitUpgrades(); assertEquals(hp, c.hp, 0.01f)
    }

    private fun Game.spot(): Int = tiles.indices.filter { own(it % W, it / W) && walkable(it) && hypot(it % W - heartX.toFloat(), it / W - heartY.toFloat()) in 9f..14f && bfsPath(idx(heartX, heartY - 2), it).isNotEmpty() }.maxBy { hypot(it % W - heartX.toFloat(), it / W - heartY.toFloat()) }

    @Test
    fun troopsGatherAtTheFlagAndHoldTheLine() {
        val g = game(); g.sentriesPerGate = 0; g.creatures.removeAll { !it.isHerald }; repeat(6) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }
        val troop = g.creatures.filter { !it.isHerald }; val i = g.spot(); assertEquals(null, g.setRally(i % g.W, i / g.W)); fun off(c: Creature) = hypot(c.x - i % g.W - 0.5f, c.y - i / g.W - 0.5f)
        repeat(400) { g.food = 200f; g.update(0.1f, 0L) }; assertTrue(troop.all { off(it) < RALLY_ROOM + 3f }, "${troop.map { off(it) }}")
        // Feind am Tor: Wer hält, bleibt stehen, sonst laufen sie los.
        val foe = Hero(HeroType.KNAPPE, g.gateX + 0.5f, g.gateY + 0.5f).also { it.maxHp = 9000f; it.hp = 9000f; it.stun = 99f }; g.heroes += foe; g.holdLine = true
        repeat(80) { g.food = 200f; g.update(0.1f, 0L) }; assertTrue(troop.all { off(it) < RALLY_ROOM + 3f }, "${troop.map { off(it) }}")
        g.holdLine = false; repeat(120) { g.food = 200f; g.update(0.1f, 0L) }; assertTrue(troop.count { off(it) > RALLY_ROOM + 3f } >= 4, "${troop.map { off(it) }}")
    }

    @Test
    fun heartInDangerCallsEveryone() {
        val g = game(); val i = g.spot(); g.setRally(i % g.W, i / g.W); g.holdLine = true; val c = g.spawnCreature(rosterOf(Faction.ORKS).first()); c.x = i % g.W + 0.5f; c.y = i / g.W + 0.5f
        g.heroes += Hero(HeroType.KNAPPE, g.gateX + 0.5f, g.gateY + 0.5f); assertTrue(g.holdPost(c, 0.1f)); g.heroes[0].x = g.heartX + 0.5f; g.heroes[0].y = g.heartY + 2.5f; assertTrue(!g.holdPost(c, 0.1f))
    }

    @Test
    fun theFlagIsSavedAndRefusedAtTheGate() {
        val g = game(); assertTrue(g.setRally(g.gateX, g.gateY) != null); assertTrue(g.setRally(-1, 5) != null); val i = g.spot(); g.setRally(i % g.W, i / g.W); g.holdLine = true
        val l = SaveGame.load(SaveGame.save(g, 0L)).first; assertEquals(i, l.rally); assertTrue(l.holdLine); g.setRally(i % g.W, i / g.W); assertEquals(-1, g.rally)
    }

    /** Bleiben von einer Welle nur Priesterinnen, rücken sie trotzdem vor, sonst endet die Welle nie. */
    @Test
    fun lonelyPriestessesKeepComing() {
        val g = game(); g.sentriesPerGate = 0; g.creatures.removeAll { !it.isHerald }; repeat(6) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }; g.holdLine = true
        g.waveActive = true; repeat(3) { g.heroes += Hero(HeroType.PRIESTERIN, g.gateX + 0.5f, g.gateY + 0.5f) }
        var t = 0; while (g.heroes.isNotEmpty() && t++ < 2000) { g.food = 200f; g.heartHp = g.heartMax; g.update(0.1f, 0L) }
        assertTrue(g.heroes.isEmpty(), "${g.heroes.map { it.x to it.y }}")
    }

    @Test
    fun patienceRunsOut() {
        val g = game(); g.sentriesPerGate = 0; g.creatures.removeAll { !it.isHerald }; repeat(6) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }; g.holdLine = true; g.waveActive = true
        val h = Hero(HeroType.KNAPPE, g.gateX + 0.5f, g.gateY + 0.5f).also { it.stun = 999f }; g.heroes += h; val c = g.creatures.first { !it.isHerald }
        repeat(100) { g.food = 200f; g.update(0.1f, 0L) }; assertTrue(!g.patience.gone && g.holdPost(c, 0.1f)); repeat(80) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(g.patience.gone && !g.holdPost(c, 0.1f)); g.heroes.clear(); g.update(0.1f, 0L); assertTrue(!g.patience.gone)
    }

    /** Der Hauptheld sprang allein mitten in 16 Gegner, während seine ganze Truppe noch wartete. */
    @Test
    fun heraldDoesNotLeapAloneIntoACrowd() {
        val g = game(); g.creatures.removeAll { !it.isHerald }; val c = g.champion!!
        repeat(10) { g.heroes += Hero(HeroType.PALADIN, c.x + 5f + it % 3 * 0.3f, c.y) }
        assertTrue(!g.leapIsSafe(c), "zehn Paladine")
        repeat(8) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]).also { o -> o.x = c.x + 4f; o.y = c.y } }
        assertTrue(g.leapIsSafe(c), "mit seinen Leuten springt er")
    }

    /** Heilt die Priesterin weg, was ein Turm anrichtet, darf die Welle trotzdem nicht ewig dauern. */
    @Test
    fun healedDamageIsNoProgress() {
        val g = game(); g.creatures.removeAll { !it.isHerald }; val p = Patience()
        val h = Hero(HeroType.PALADIN, g.gateX + 0.5f, g.gateY + 0.5f); g.heroes += h; val full = h.hp
        repeat(200) { h.hp = if (it % 2 == 0) full - 20f else full; p.tick(g, 0.1f) }
        assertTrue(p.gone)
        val q = Patience(); repeat(400) { g.blows += if (it % 10 == 0) 1 else 0; q.tick(g, 0.1f) }
        assertTrue(!q.gone, "wer an der Mauer hämmert, steht nicht herum")
    }

    /** Ein zweimal verwirrter Held lief quer durch den Fels zu seinem alten Ziel und blieb darin stecken: Die Welle endete nie. */
    @Test
    fun confusedHeroesStayOutOfTheRock() {
        val g = game(); g.creatures.removeAll { !it.isHerald }
        val h = Hero(HeroType.PALADIN, g.gateX + 0.5f, g.gateY + 1.5f); g.heroes += h
        val far = g.bfsPath(g.idx(g.gateX, g.gateY), g.idx(g.heartX, g.heartY - 2)).let { it[it.size / 2] }
        h.confused = 9f; h.wanderTarget = far
        repeat(60) { g.food = 200f; g.update(0.1f, 0L); assertTrue(g.walkable(h.x.toInt(), h.y.toInt()), "${h.x},${h.y}") }
        val rock = g.tiles.indices.first { g.tiles[it] == Tile.ROCK && g.outOfRock(it % g.W + 0.5f, it / g.W + 0.5f) != null }
        h.confused = 0f; h.x = rock % g.W + 0.5f; h.y = rock / g.W + 0.5f; g.update(0.1f, 0L)
        assertTrue(g.walkable(h.x.toInt(), h.y.toInt()), "aus dem Fels befreit")
    }
}
