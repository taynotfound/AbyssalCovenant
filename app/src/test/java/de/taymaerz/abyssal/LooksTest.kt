package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Faction
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Jede Einheit einer Fraktion hat ein eigenes Bild: Körperform, Farbe oder Ausrüstung unterscheiden sie. */
class LooksTest {
    @Test fun everyUnitOfAFactionLooksDifferent() {
        val clashes = Body.entries.filter { it.tier in 1..3 }.groupBy { it.faction }.flatMap { (f, list) ->
            list.groupBy { bodySpriteName(it) }.filter { it.value.size > 1 }.map { (n, bs) -> "$f: $n = ${bs.joinToString { it.name }}" }
        }
        assertTrue(clashes.joinToString("\n"), clashes.isEmpty())
    }

    @Test fun higherTiersWearMore() {
        // Einheiten mit eigenem Bild („u_…“) brauchen keine Zusatzstempel. Stufe 3 trägt sonst immer Ausrüstung (Krone, Helmbusch, Hörner …), Belagerungsgerät ausgenommen
        val plain = Body.entries.filter { it.tier == 3 && it.stats.role != de.taymaerz.abyssal.core.Role.BELAGERER && !bodySpriteName(it).startsWith("u_") && "#g" !in bodySpriteName(it) }
        assertTrue(plain.joinToString { it.name + "=" + bodySpriteName(it) }, plain.isEmpty())
    }

    @Test fun everyDwellerOfABiomeLooksDifferent() {
        val clashes = de.taymaerz.abyssal.core.Dwellers.all.groupBy { it.biome }.flatMap { (b, list) ->
            list.groupBy { dwellerSpriteName(it) to dwellerScale(it) }.filter { it.value.size > 1 }.map { (n, ds) -> "$b: $n = ${ds.joinToString { it.label }}" }
        }
        assertTrue(clashes.joinToString("\n"), clashes.isEmpty())
    }

    @Test fun everyFactionDecoratesItsBaseRooms() {
        val rooms = listOf(RoomType.BRUT, RoomType.FARM, RoomType.SCHATZ, RoomType.WERKSTATT, RoomType.TEMPEL, RoomType.ALTAR)
        val missing = Faction.entries.filter { it != Faction.BUND }.flatMap { f -> rooms.filter { baseProp(f, it).startsWith("f_").not() }.map { "$f $it" } }
        assertTrue(missing.joinToString(), missing.isEmpty())
    }

    @Test fun animalsArtifactsAndMercenariesHaveOwnPictures() {
        for (an in de.taymaerz.abyssal.core.Animal.entries) assertTrue("Tier ${an.name}", animalSpriteName(an).startsWith("a_"))
        for (art in de.taymaerz.abyssal.core.Artifact.entries) assertNotNull("Artefakt ${art.name}", artifactSpriteName(art))
        for (n in de.taymaerz.abyssal.core.Guild.HERO_NAMES) for (half in n.split('|')) assertNotNull("Söldner $half", mercSpriteName(half))
    }
}
