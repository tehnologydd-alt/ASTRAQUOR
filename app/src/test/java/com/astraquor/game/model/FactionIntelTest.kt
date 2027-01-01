package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class FactionIntelTest {
    @Test fun observationsPersistAndPiratesRemainSeparate(){
        val a=FactionIntel()
        assertFalse(a.pirateKnown)
        a.observeShip(2,false,3)
        a.observeShip(1,false,2,true)
        a.observeShip(2,true,1)
        a.observeStation(2,3)
        val b=FactionIntel();b.restore(a.encode())
        assertEquals(listOf(3),b.ships(2,false))
        assertEquals(listOf(1),b.ships(2,true))
        assertEquals(emptyList<Int>(),b.ships(1,false))
        assertEquals(listOf(FactionIntel.Hull(1,false,2)),b.pirateHulls())
        assertEquals(listOf(3),b.stations(2))
        assertTrue(b.pirateKnown);assertFalse(b.pirateBaseKnown)
        b.reset();assertFalse(b.pirateKnown);assertTrue(b.ships(2,false).isEmpty())
    }
    @Test fun baseDiscoveryAndOldSaves(){
        val a=FactionIntel();a.restore(null);assertFalse(a.pirateKnown)
        a.discoverPirateBase()
        val b=FactionIntel();b.restore(a.encode());assertTrue(b.pirateBaseKnown);assertTrue(b.pirateKnown)
    }
}