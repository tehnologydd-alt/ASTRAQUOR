package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class HorizonExhaustTest {
    @Test fun whiteCoreAndColoredFringe(){
        val core=VektarExhaust.horizonColor(0f,1f,0,0,.9f)
        assertEquals(1f,core.r,0.0001f);assertEquals(1f,core.g,0.0001f);assertEquals(1f,core.b,0.0001f)
        val cyan=VektarExhaust.horizonColor(.62f,0f,0,0,.3f)
        val violet=VektarExhaust.horizonColor(.62f,0f,2,0,.3f)
        assertTrue(cyan.b>cyan.r);assertTrue(violet.r>violet.g)
        assertEquals(.3f,cyan.a,0.0001f)
    }
}
