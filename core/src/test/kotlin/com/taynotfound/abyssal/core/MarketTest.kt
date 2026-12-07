package com.taynotfound.abyssal.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Markthalle: Brett, Post, Gesuche, Sammlung und der Spielstand. */
class MarketTest {
    private fun openMarket(g: Game) {
        g.waveIndex = Market.UNLOCK_WAVE
        g.gold = 5000f
        g.ensureMarket()
    }

    @Test
    fun hallIsClosedBeforeTheFirstWave() {
        val g = Game(7)
        assertTrue(!g.marketOpen)
        g.ensureMarket()
        assertTrue(g.marketListings.isEmpty(), "Vor der ersten Welle darf nichts aushängen")
        assertNotNull(g.placeOrder(Artifact.SCHERBE, 1f))
        assertTrue(g.marketOrders.isEmpty())
        assertNotNull(g.buyListing(MarketListing(Artifact.KRONJUWEL, null, "Test", 10f, g.day)))
    }

    @Test
    fun theBoardOffersMissingArtifactsAndMercenaries() {
        val g = Game(11)
        openMarket(g)
        assertTrue(g.marketListings.isNotEmpty())
        assertTrue(g.marketListings.all { it.price > 0f })
        assertTrue(g.marketListings.filter { it.artifact != null }.none { it.artifact!! in g.artifacts })
        assertTrue(g.marketListings.any { it.body != null }, "Es muss auch Söldner geben")
        assertTrue(g.marketListings.size <= Market.BOARD_ARTIFACTS + Market.BOARD_HEROES)
    }

    @Test
    fun buyingAnArtifactCostsGoldAndGivesItsBonus() {
        val g = Game(3)
        openMarket(g)
        val listing = MarketListing(Artifact.KRONJUWEL, null, "Test", 100f, g.day)
        g.marketListings += listing
        val gold0 = g.gold
        val bonus0 = g.mods.gold
        assertNull(g.buyListing(listing))
        assertTrue(Artifact.KRONJUWEL in g.artifacts)
        assertTrue(abs((gold0 - 100f) - g.gold) < 0.01f, "Kauf muss 100 Gold kosten")
        assertTrue(g.mods.gold > bonus0, "Das Artefakt muss seinen Vorteil geben")
        assertTrue(listing !in g.marketListings)
    }

    @Test
    fun aPurchaseWithoutGoldChangesNothing() {
        val g = Game(3)
        openMarket(g)
        g.gold = 10f
        val listing = MarketListing(Artifact.TRAUM, null, "Test", 500f, g.day)
        g.marketListings += listing
        assertNotNull(g.buyListing(listing))
        assertTrue(Artifact.TRAUM !in g.artifacts)
        assertEquals(10f, g.gold, 0.01f)
        assertTrue(listing in g.marketListings)
    }

    @Test
    fun aMercenaryJoinsTheCave() {
        val g = Game(3)
        openMarket(g)
        val body = rosterOf(Faction.ASCHE).first { it.tier == 1 }
        val listing = MarketListing(null, body, "Test", 50f, g.day)
        g.marketListings += listing
        val before = g.creatures.size
        assertNull(g.buyListing(listing))
        assertEquals(before + 1, g.creatures.size)
        assertTrue(g.creatures.any { it.body == body && it.state == CreatureState.AKTIV })
    }

    @Test
    fun anOrderAtAGoodPriceFills() {
        val g = Game(5)
        openMarket(g)
        val a = Artifact.TIEFENPERLE
        assertNull(g.placeOrder(a, 1.6f))
        assertTrue(g.gold < 5000f, "Das Gold muss hinterlegt sein")
        var filled = false
        repeat(8) {
            if (!filled) {
                g.marketNewDay()
                filled = a in g.artifacts
            }
        }
        assertTrue(filled, "Ein Gesuch zum doppelten Marktwert muss erfüllt werden")
        assertTrue(g.marketOrders.none { it.artifact == a })
    }

    @Test
    fun aCheapOrderExpiresAndPaysBack() {
        val g = Game(5)
        openMarket(g)
        val a = Artifact.TRAUM
        val gold0 = g.gold
        assertNull(g.placeOrder(a, 0.8f))
        repeat(Market.ORDER_DAYS + 1) { g.marketNewDay() }
        assertTrue(g.marketOrders.none { it.artifact == a }, "Das Gesuch muss nach drei Tagen enden")
        if (a !in g.artifacts) assertTrue(abs(g.gold - gold0) < 0.01f, "Sonst muss das Gold zurück sein")
    }

    @Test
    fun withdrawingAnOrderPaysBack() {
        val g = Game(5)
        openMarket(g)
        val gold0 = g.gold
        assertNull(g.placeOrder(Artifact.MASKE, 1f))
        val order = g.marketOrders.first { it.artifact == Artifact.MASKE }
        g.cancelOrder(order)
        assertTrue(g.marketOrders.isEmpty())
        assertTrue(abs(g.gold - gold0) < 0.01f)
    }

    @Test
    fun aBidFromTheMailSellsAnArtifact() {
        val g = Game(4)
        openMarket(g)
        g.artifacts += Artifact.SCHERBE
        val offer = MarketOffer(Artifact.SCHERBE, null, "Test", 300f, true, g.day + 1)
        g.marketOffers += offer
        val gold0 = g.gold
        assertNull(g.acceptOffer(offer))
        assertTrue(Artifact.SCHERBE !in g.artifacts)
        assertTrue(g.gold > gold0)
        assertTrue(offer !in g.marketOffers)
    }

    @Test
    fun aHeroOfferFromTheMailJoinsTheCave() {
        val g = Game(4)
        openMarket(g)
        val body = rosterOf(Faction.GRAB).last()
        val offer = MarketOffer(null, body, "Test", 200f, false, g.day + 1)
        g.marketOffers += offer
        val before = g.creatures.size
        assertNull(g.acceptOffer(offer))
        assertEquals(before + 1, g.creatures.size)
        assertTrue(g.creatures.any { it.body == body })
    }

    @Test
    fun aSaveWhoseMarketDayLagsCatchesUpItsOrders() {
        val g = Game(13)
        openMarket(g)
        assertNull(g.placeOrder(Artifact.MASKE, 1f))
        val (h, _) = SaveGame.load(SaveGame.save(g, 1L))
        h.waveIndex = Market.UNLOCK_WAVE
        h.marketDay = h.day - 5 // etwa ein Spielstand, in dem der Markttag nie nachgezogen wurde
        h.marketOrders.first().daysLeft = 1
        h.ensureMarket()
        assertEquals(h.day, h.marketDay)
        assertTrue(h.marketOrders.isEmpty(), "Beim Angleichen muss das laufende Gesuch verarbeitet werden")
    }

    @Test
    fun theMarketSurvivesSavingAndLoading() {
        val g = Game(9)
        openMarket(g)
        g.artifacts += Artifact.PILZIDOL
        assertNull(g.placeOrder(Artifact.STERNENKARTE, 1.1f))
        g.marketOffers += MarketOffer(null, rosterOf(Faction.BUND).first(), "Test", 123f, false, g.day + 2)
        val json = SaveGame.save(g, 1_800_000_000_000L)
        val (h, _) = SaveGame.load(json)
        assertTrue(Artifact.PILZIDOL in h.artifacts)
        assertEquals(1, h.marketOrders.size)
        assertTrue(h.marketOffers.any { it.price == 123f }, "Das Testangebot muss den Spielstand überstehen")
        assertTrue(h.marketListings.isNotEmpty())
        assertTrue(abs(h.marketMood - g.marketMood) < 0.001f)
        assertTrue(h.mods.food > 0f, "Der Artefakt-Vorteil muss nach dem Laden noch gelten")
    }
}
