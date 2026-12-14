package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurfaceTest {
    private fun ready(): Game {
        val g = Game(61)
        g.chooseFaction(Faction.BUND)
        g.techs += Surface.CULT + Surface.MAGIC
        g.pacts += Diplomacy.offersFor(g.faction).map { it.key }
        g.gold = Surface.COST_GOLD; g.basalt = Surface.COST_BASALT; g.essence = Surface.COST_ESSENCE; g.relics = Surface.COST_RELICS
        return g
    }

    private fun step(g: Game, seconds: Float) { var t = 0f; while (t < seconds) { g.update(0.1f, 0L); t += 0.1f } }

    @Test
    fun needsCultMagicAndDiplomacy() {
        val g = Game(60)
        assertFalse(g.surfaceUnlocked())
        assertNotNull(g.startSurface())
        assertEquals(3, g.surfaceMissing().size)
    }

    @Test
    fun onePercentTakes1Point9SecondsAndStopsEvery8() {
        val g = ready()
        assertNull(g.startSurface())
        assertTrue(g.surfaceStarted)
        assertEquals(0f, g.gold, 0.01f)
        // Ressourcen hoch halten, damit nichts anderes stört
        step(g, 19f)
        // 19 s wären 10 %, aber bei 8 % ist Halt
        assertEquals(8f, g.surfaceProgress, 0.001f)
        assertTrue(g.surfaceWaiting())
        step(g, 5f)
        assertEquals(8f, g.surfaceProgress, 0.001f, "ohne Welle kein Fortschritt")
        val team = g.creatures.filter { it.available && !it.isHerald }.take(2)
        assertNull(g.sendSurfaceWave(team))
        assertTrue(team.all { it.state == CreatureState.EXPEDITION })
        step(g, 1.9f * 4)
        assertEquals(12f, g.surfaceProgress, 0.2f)
        step(g, Surface.PARTY_SECONDS)
        assertTrue(team.all { it.state == CreatureState.AKTIV }, "die Welle kehrt zurück")
        val (l, _) = SaveGame.load(SaveGame.save(g, 0L))
        assertEquals(g.surfaceProgress, l.surfaceProgress, 0.01f)
        assertEquals(1, l.surfaceWaves)
    }
}
