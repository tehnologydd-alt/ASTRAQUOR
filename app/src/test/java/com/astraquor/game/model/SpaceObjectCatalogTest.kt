package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class SpaceObjectCatalogTest {
    @Test fun catalogIncludesAllFlightObjectVariants(){
        val e=SpaceObjectCatalog.entries
        assertEquals(4,e.count{it.kind==SpaceObjectCatalog.Kind.SHIP_WRECK})
        assertEquals(listOf(0,1,2,3),e.filter{it.kind==SpaceObjectCatalog.Kind.SHIP_WRECK}.map{it.variant})
        assertEquals(1,e.count{it.kind==SpaceObjectCatalog.Kind.STATION_RUIN})
        assertEquals((0..5).toList(),e.filter{it.kind==SpaceObjectCatalog.Kind.ASTEROID}.map{it.variant})
        assertEquals(1,e.count{it.kind==SpaceObjectCatalog.Kind.PIRATE_BASE})
    }
}
