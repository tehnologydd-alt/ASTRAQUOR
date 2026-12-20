package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class PlanetCratersTest {
    @Test fun seededReliefHasBowlsAndRaisedRims(){
        val a=PlanetCraters.height(256,128,12341)
        val b=PlanetCraters.height(256,128,12341)
        assertArrayEquals(a,b,0f)
        assertTrue(a.any{it<-.04f})
        assertTrue(a.any{it>.02f})
        assertTrue(a.all{it in (-.42f)..0.20f})
    }
}
