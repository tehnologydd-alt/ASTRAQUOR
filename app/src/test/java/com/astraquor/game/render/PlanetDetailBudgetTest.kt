package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class PlanetDetailBudgetTest{
    @Test fun onlyUseLargeMapsWithHeapHeadroom(){
        assertEquals(1024,PlanetAppearance.nearWidth(32L*1024*1024))
        assertEquals(1536,PlanetAppearance.nearWidth(64L*1024*1024))
        assertEquals(2048,PlanetAppearance.nearWidth(96L*1024*1024))
    }
}
