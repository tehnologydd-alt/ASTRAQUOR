package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class FlightStickInputTest {
    private val zero=FlightStickInput.Command()
    @Test fun cardinalDirectionsArePureYawOrPitch(){
        assertEquals(FlightStickInput.Command(pitch=.65f),FlightStickInput.command(0f,1f))
        assertEquals(FlightStickInput.Command(yaw=.65f),FlightStickInput.command(1f,0f))
        assertEquals(FlightStickInput.Command(pitch=-.65f),FlightStickInput.command(0f,-1f))
        assertEquals(FlightStickInput.Command(yaw=-.65f),FlightStickInput.command(-1f,0f))
    }
    @Test fun allDiagonalsCombineHeadingAndPitch(){
        val d=sqrt(.5f)
        for(vertical in listOf(d,-d)){
            val right=FlightStickInput.command(d,vertical)
            val left=FlightStickInput.command(-d,vertical)
            assertEquals(.65f*d,right.yaw,.0001f)
            assertEquals(-.65f*d,left.yaw,.0001f)
            assertEquals(.65f*vertical,right.pitch,.0001f)
            assertEquals(.65f*vertical,left.pitch,.0001f)
            assertEquals(0f,right.roll,.0001f)
            assertEquals(0f,left.roll,.0001f)
        }
    }
    @Test fun radialStrengthAndSectorBoundaries(){
        val shallow=FlightStickInput.command(.2f,0f)
        val strong=FlightStickInput.command(.8f,0f)
        assertTrue(shallow.yaw>0f && shallow.yaw<strong.yaw && strong.yaw<1f)
        assertEquals(0f,FlightStickInput.command(.1f,1f).roll,0f)
        assertTrue(FlightStickInput.command(.9f,.8f).yaw>0f&&FlightStickInput.command(.9f,.8f).pitch>0f)
        assertEquals(.65f,FlightStickInput.command(12f,0f).yaw,0f)
    }
    @Test fun neutralAndInvalidInputsReleaseAllAxes(){
        assertEquals(zero,FlightStickInput.command(0f,0f))
        assertEquals(zero,FlightStickInput.command(.03f,-.04f))
        assertEquals(zero,FlightStickInput.command(Float.NaN,1f))
        assertEquals(zero,FlightStickInput.command(0f,Float.POSITIVE_INFINITY))
    }
}
