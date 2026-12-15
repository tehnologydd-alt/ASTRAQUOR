package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class VektarMetalTest {
    @Test fun tileIsDeterministicAndBounded(){
        val values=(0 until VektarMetal.SIZE).flatMap{x->(0 until VektarMetal.SIZE).map{y->
            val n=VektarMetal.intensity(x,y)
            assertEquals(n,VektarMetal.intensity(x+VektarMetal.SIZE,y-VektarMetal.SIZE))
            assertTrue(n in 155..255)
            n
        }}
        assertTrue(values.distinct().size>20)
    }
    @Test fun markingsAndEmittersRemainUntouched(){
        assertFalse(VektarMetal.applies(VektarFleet.Surface.MARK))
        assertFalse(VektarMetal.applies(VektarFleet.Surface.ENGINE))
        assertFalse(VektarMetal.applies(VektarFleet.Surface.LIGHT))
        assertTrue(VektarMetal.applies(VektarFleet.Surface.PLATE))
        assertTrue(VektarMetal.applies(VektarFleet.Surface.RED))
    }
}
