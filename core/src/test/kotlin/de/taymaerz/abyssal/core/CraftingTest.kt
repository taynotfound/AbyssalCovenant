package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kreaturenlabor: Teile, Gaben, Ausrüstung, Tasche. */
class CraftingTest {
    private val now = 1_800_000_000_000L

    private fun altarGame(seed: Long): Game {
        val g = Game(seed)
        // Ein funktionierender Fusionsaltar
        var n = 0
        for (i in g.tiles.indices) if (n < MIN_ROOM_TILES && g.tiles[i] == Tile.FLOOR && g.room[i] < 0 && g.building[i] < 0 && g.own(i % g.W, i / g.W)) { g.room[i] = RoomType.ALTAR.ordinal; n++ }
        g.essence = 190f; g.food = 200f; g.gold = 280f
        return g
    }

    private val scorpionBear = CreatureDesign("t1", "Skorpionbär", Faction.ORKS, Species.BAER, Species.SKORPION, setOf(PartSlot.SCHWANZ))

    @Test
    fun partsComeFromTheChosenBeast() {
        val d = scorpionBear
        assertEquals(Species.BAER, d.source(PartSlot.RUMPF))
        assertEquals(Species.SKORPION, d.source(PartSlot.SCHWANZ))
        assertNotNull(d.part(PartSlot.SCHWANZ), "der Skorpion hat einen Schwanz")
        assertNull(d.part(PartSlot.FLUEGEL), "kein Teil hat Flügel")
        val s = d.stats
        assertEquals(2, s.hands); assertEquals(1, s.heads); assertTrue(s.tail); assertFalse(s.wings)
        assertEquals(Body.TIER_BAERENSCHAMANE, d.look)
        // Gaben: Teile plus Fraktion
        val keys = d.available.map { it.key }
        assertTrue("SKORPION.SCHWANZ" in keys)
        assertTrue("faction.ORKS" in keys)
        assertFalse("SKORPION.ARME" in keys, "die Arme sind vom Bären")
        // Hydra: drei Köpfe, keine Hände, keine Beine
        val hydra = CreatureDesign("t2", "Hydra", Faction.BUND, Species.HYDRA, Species.WOLF)
        assertEquals(3, hydra.stats.heads); assertEquals(0, hydra.stats.hands); assertFalse(hydra.stats.legs)
    }

    @Test
    fun designsValidateAndPruneGifts() {
        val d = scorpionBear.copy(gifts = setOf("SKORPION.SCHWANZ", "faction.ORKS", "BAER.RUMPF"))
        assertNull(d.problem())
        assertNotNull(d.copy(gifts = d.gifts + "BAER.KOPF").problem(), "höchstens drei")
        // Schwanz wieder vom Bären: der Giftstachel fällt weg
        val back = d.copy(fromB = emptySet()).pruned()
        assertFalse("SKORPION.SCHWANZ" in back.gifts)
        assertNotNull(d.copy(name = " ").problem())
        val json = CreatureDesign.listToJson(listOf(d))
        assertEquals(listOf(d), CreatureDesign.listFromJson(json))
    }

    @Test
    fun hatchingNeedsTheAltarAndCosts() {
        val g = Game(501)
        g.essence = 190f; g.food = 200f
        assertNotNull(g.hatchDesign(scorpionBear), "ohne Altar nicht")
        val a = altarGame(502)
        val e0 = a.essence
        assertNull(a.hatchDesign(scorpionBear))
        assertEquals(e0 - scorpionBear.essenceCost, a.essence, 0.01f)
        val c = a.creatures.last()
        assertNotNull(c.craft)
        assertEquals(scorpionBear.stats.stats.hp, c.maxHp, 0.5f)
        assertFalse(c.battalionFit(), "Unikate bilden keine Bataillone")
    }

    @Test
    fun equipmentSlotsFollowTheAnatomy() {
        val hydra = Crafted(CreatureDesign("h", "Hydra", Faction.BUND, Species.HYDRA, Species.KRAKE, setOf(PartSlot.ARME)))
        val slots = hydra.slots
        assertEquals(3, slots.count { it.type == ItemSlot.HELM }, "ein Helm je Kopf")
        assertEquals(4, slots.count { it.type == ItemSlot.HAND }, "Krakenarme: vier Hände")
        assertTrue(slots.none { it.type == ItemSlot.STIEFEL }, "ohne Beine keine Stiefel")
        assertTrue(slots.any { it.type == ItemSlot.SCHWANZ })
        val wolf = Crafted(CreatureDesign("w", "Wolf", Faction.BUND, Species.WOLF, Species.WOLF))
        assertTrue(wolf.slots.none { it.type == ItemSlot.HAND || it.type == ItemSlot.HANDSCHUHE }, "Pfoten greifen nicht")
    }

    @Test
    fun equipUnequipBuySellLikeABackpack() {
        val g = altarGame(503)
        assertNull(g.hatchDesign(scorpionBear))
        val c = g.creatures.last()
        val cr = c.craft!!
        assertEquals(Inventory.BAG, cr.inv.bag.size)
        assertNotNull(g.buyItem(c, Item.EISENSCHWERT), "ohne Markt kein Händler")
        g.basalt = 200f
        val spot = (0 until g.W * g.H).first { g.tiles[it] == Tile.FLOOR && g.room[it] < 0 && g.building[it] < 0 && g.own(it % g.W, it / g.W) && it != g.idx(g.heartX, g.heartY) }
        assertNull(g.placeBuilding(spot % g.W, spot / g.W, BuildingType.MARKT))
        g.gold = 280f
        val atk0 = c.attack
        assertNull(g.buyItem(c, Item.EISENSCHWERT))
        assertNull(g.buyItem(c, Item.HOLZSCHILD))
        assertEquals(2, Inventory.BAG - cr.inv.freeBag)
        assertNull(g.equip(c, 0))
        assertNull(g.equip(c, 1))
        assertTrue(c.attack > atk0, "das Schwert schlägt zu")
        assertEquals(2, cr.inv.worn.size, "Schwert und Schild in zwei Händen")
        assertEquals(Inventory.BAG, cr.inv.freeBag)
        // Ein dritter Handgegenstand tauscht mit dem ersten
        g.gold = 280f
        assertNull(g.buyItem(c, Item.KNOCHENKEULE))
        assertNull(g.equip(c, 0))
        assertEquals(Item.EISENSCHWERT, cr.inv.bag[0], "das alte Schwert liegt in der Tasche")
        val key = cr.inv.worn.entries.first { it.value == Item.HOLZSCHILD }.key
        assertNull(g.unequip(c, key))
        assertTrue(Item.HOLZSCHILD in cr.inv.bag)
        val g0 = g.gold
        assertNull(g.sellItem(c, 0))
        assertTrue(g.gold > g0)
        // Helme passen an einen Körper mit Kopf, Stiefel nicht an eine Hydra
        val hydra = altarGame(504)
        val hd = CreatureDesign("h", "Hydra", Faction.BUND, Species.HYDRA, Species.HYDRA)
        assertNull(hydra.hatchDesign(hd))
        val hc = hydra.creatures.last()
        hc.craft!!.inv.add(Item.LAUFSCHUHE)
        assertNotNull(hydra.equip(hc, 0))
    }

    @Test
    fun giftsWorkInBattle() {
        val g = altarGame(505)
        val d = scorpionBear.copy(gifts = setOf("SKORPION.SCHWANZ"))
        assertNull(g.hatchDesign(d))
        val c = g.creatures.last()
        val h = Hero(HeroType.PALADIN, c.x, c.y)
        g.heroes += h
        g.craftOnHit(c, h, 10f)
        assertTrue(h.burn > 0f, "der Giftstachel vergiftet")
        // Panzer senkt den Schaden
        val plain = altarGame(506)
        assertNull(plain.hatchDesign(scorpionBear))
        val p = plain.creatures.last()
        val armoured = altarGame(507)
        assertNull(armoured.hatchDesign(scorpionBear.copy(gifts = setOf("BAER.RUMPF"))))
        val q = armoured.creatures.last()
        p.hp = p.maxHp; q.hp = q.maxHp
        plain.damageCreature(p, 50f, DamageType.HIEB, null)
        armoured.damageCreature(q, 50f, DamageType.HIEB, null)
        assertTrue(q.maxHp - q.hp < p.maxHp - p.hp, "Dickes Fell hält")
    }

    @Test
    fun craftedCreaturesAndDesignsAreSaved() {
        val g = altarGame(508)
        g.designs += scorpionBear
        assertNull(g.hatchDesign(scorpionBear))
        val c = g.creatures.last()
        c.craft!!.inv.add(Item.KRONE)
        assertNull(g.equip(c, 0))
        c.craft!!.inv.add(Item.SPEER)
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        val back = l.creatures.first { it.craft != null }
        assertEquals("Skorpionbär", back.craft!!.design.name)
        assertTrue(Item.KRONE in back.craft!!.inv.worn.values)
        assertEquals(Item.SPEER, back.craft!!.inv.bag[0])
        assertEquals(listOf(scorpionBear), l.designs)
    }
}
