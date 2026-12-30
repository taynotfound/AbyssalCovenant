package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Formationen, begrenzte Wurfspeere und Kriegselefanten. */
class FormationTest {
    private val now = 1_800_000_000_000L

    /** Eine leere Halle um den Herzstein mit [n] Einheiten. */
    private fun game(body: Body, n: Int): Game {
        val g = Game(90); g.creatures.clear(); g.cards.clear()
        for (y in g.heartY - 12..g.heartY - 1) for (x in g.heartX - 7..g.heartX + 7) g.tiles[g.idx(x, y)] = Tile.FLOOR
        repeat(n) { g.spawnCreature(body) }
        g.regroupBattalions()
        return g
    }
    private fun Game.line(b: Battalion, f: Formation) {
        b.autoFormation = false; b.formation = f; b.dirX = 0f; b.dirY = -1f
        val banner = bannerOf(b)!!; banner.x = heartX + 0.5f; banner.y = heartY - 5.5f
        for (c in creatures) if (c !== banner) { c.x = banner.x; c.y = banner.y + 0.5f }
        repeat(80) { for (c in creatures) keepRank(c, 0.05f, null) }
    }

    @Test
    fun everyFormationHasItsOwnPlaceForEveryone() {
        for (f in Formation.entries) if (f != Formation.LOSE) for (n in 3..9)
            assertEquals(n, (0 until n).map { k -> f.slot(k, n).let { Math.round(it.first * 100) to Math.round(it.second * 100) } }.toSet().size, "$f mit $n")
        for (b in Body.entries.filter { it.roster }) assertTrue(Formation.known(b).size >= 2, b.name)
        for (f in Faction.entries) { val b = rosterOf(f).first { it.stats.role == Role.FRONT }; assertTrue(Formation.signature(f) in Formation.known(b), f.name) }
    }

    @Test
    fun theShieldWallCoversTheRearRankAndTheTortoiseStopsArrows() {
        val g = game(Body.MENSCH_RITTER, 6); val b = g.battalions.single(); g.line(b, Formation.SCHILDWALL)
        val banner = g.bannerOf(b)!!
        val rear = g.creatures.maxByOrNull { it.y }!!
        assertTrue(rear.y > banner.y + 0.4f)
        val ahead = Hero(HeroType.KNAPPE, banner.x, banner.y - 2f); val behind = Hero(HeroType.KNAPPE, banner.x, banner.y + 3f)
        assertTrue(g.formationGuard(rear, ahead) < g.formationGuard(banner, ahead), "das vordere Glied deckt das hintere")
        assertTrue(g.formationGuard(banner, ahead) < g.formationGuard(banner, behind))
        val z = game(Body.ZWERG_EISEN, 9); val zb = z.battalions.single(); z.line(zb, Formation.SCHILDKROETE)
        val bow = Hero(HeroType.BOGEN, z.bannerOf(zb)!!.x, z.bannerOf(zb)!!.y - 3f)
        assertTrue(z.creatures.count { z.formationGuard(it, bow) < 0.4f } >= 8)
    }

    @Test
    fun theFormationSurvivesSaving() {
        val g = game(Body.ELF_SILBERWAECHTER, 5); val b = g.battalions.single(); b.autoFormation = false; b.formation = Formation.PHALANX
        val l = SaveGame.load(SaveGame.save(g, now)).first.battalions.single()
        assertEquals(Formation.PHALANX, l.formation); assertFalse(l.autoFormation)
    }

    @Test
    fun spearsRunOutAndComeBackAfterTheWave() {
        val g = game(Body.ORK_PLAENKLER, 1); val c = g.creatures.single(); val far = c.range
        assertEquals(6, c.spears); assertTrue(far > 3f)
        c.spears = 0
        assertEquals(Spears.BLADE, c.range)
        c.onWall = true; assertTrue(c.range > 3f, "auf der Mauer liegt Nachschub"); c.onWall = false
        repeat(3) { g.update(0.1f, now) }
        assertEquals(6, c.spears)
        val k = game(Body.MENSCH_LANDSKNECHT, 1); val l = k.creatures.single(); val h = Hero(HeroType.PALADIN, l.x, l.y - 3f); k.heroes += h
        assertTrue(k.throwSpear(l, h, 3f)); assertEquals(1, l.spears); assertTrue(h.hp < h.maxHp)
        l.cooldown = 0f; assertFalse(k.throwSpear(l, h, 1f), "zu nah zum Werfen")
    }

    @Test
    fun elephantsTrampleAndRunAmok() {
        val g = game(Body.INDIEN_ELEFANT, 1); val e = g.creatures.single(); val h = Hero(HeroType.PALADIN, e.x + 0.4f, e.y); g.heroes += h
        g.trample(e, 0.1f)
        assertTrue(h.hp < h.maxHp && h.stun > 0f)
        val friend = g.spawnCreature(Body.INDIEN_GARUDA).also { it.x = e.x; it.y = e.y }
        g.heroes.clear(); e.hp = e.maxHp * 0.2f; e.trampleTimer = 0f
        g.trample(e, 0.1f); assertTrue(e.amok > 0f)
        g.trample(e, 0.1f); assertTrue(friend.hp < friend.maxHp)
    }
}
