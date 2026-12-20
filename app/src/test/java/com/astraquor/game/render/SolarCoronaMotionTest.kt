package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SolarCoronaMotionTest{
    @Test fun visiblyChangesWithinSeconds(){
        val start=SolarCoronaMotion.sample(0f,0f)
        val later=SolarCoronaMotion.sample(2f,0f)
        assertTrue(later.rotationDegrees-start.rotationDegrees>5f)
        assertNotEquals(start.opacity,later.opacity)
        assertNotEquals(start.scale,later.scale)
        assertNotEquals(later,SolarCoronaMotion.sample(2f,137f))
    }
    @Test fun clockWrapIsContinuous(){
        val start=SolarCoronaMotion.sample(0f,23f)
        for(seconds in listOf(120f,7200f)){
            val end=SolarCoronaMotion.sample(seconds,23f)
            assertEquals(start,end)
        }
        for(i in 0..1200){
            val s=SolarCoronaMotion.sample(i*.1f,74f)
            assertTrue(s.scale in .974f..1.026f)
            assertTrue(s.opacity in .819f..1.001f)
        }
        val near=SolarCoronaMotion.sample(119.999f,23f)
        assertEquals(sin(start.cycle),sin(near.cycle),.001f)
        assertEquals(cos(start.cycle),cos(near.cycle),.001f)
        assertEquals(start.scale,near.scale,.001f)
        assertEquals(start.opacity,near.opacity,.001f)
    }
}
