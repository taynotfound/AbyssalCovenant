package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Faction
import org.junit.Assert.assertTrue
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
        // Stufe 3 trägt immer Ausrüstung (Krone, Helmbusch, Hörner …), Belagerungsgerät ausgenommen
        val plain = Body.entries.filter { it.tier == 3 && it.stats.role != de.taymaerz.abyssal.core.Role.BELAGERER && "#g" !in bodySpriteName(it) }
        assertTrue(plain.joinToString { it.name + "=" + bodySpriteName(it) }, plain.isEmpty())
    }

    @Test fun everyDwellerOfABiomeLooksDifferent() {
        val clashes = de.taymaerz.abyssal.core.Dwellers.all.groupBy { it.biome }.flatMap { (b, list) ->
            list.groupBy { dwellerSpriteName(it) to dwellerScale(it) }.filter { it.value.size > 1 }.map { (n, ds) -> "$b: $n = ${ds.joinToString { it.label }}" }
        }
        assertTrue(clashes.joinToString("\n"), clashes.isEmpty())
    }

    @org.junit.Ignore("Bilder der Grundräume werden gerade gezeichnet")
    @Test fun everyFactionDecoratesItsBaseRooms() {
        val rooms = listOf(RoomType.BRUT, RoomType.FARM, RoomType.SCHATZ, RoomType.WERKSTATT, RoomType.TEMPEL, RoomType.ALTAR)
        val missing = Faction.entries.filter { it != Faction.BUND }.flatMap { f -> rooms.filter { baseProp(f, it).startsWith("f_").not() }.map { "$f $it" } }
        assertTrue(missing.joinToString(), missing.isEmpty())
    }
}
