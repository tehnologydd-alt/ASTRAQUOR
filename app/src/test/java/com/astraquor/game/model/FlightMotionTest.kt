package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class FlightMotionTest{
    @Test fun forwardReverseAndBrake(){
        val m=FlightMotion()
        m.thrust=100;repeat(50){m.advance(.1f)}
        assertEquals(900,m.pose().speed);assertTrue(m.pose().z>0)
        m.stop();repeat(6){m.advance(.1f)}
        assertEquals(0,m.pose().speed)
        val z=m.pose().z;m.thrust=-100;repeat(20){m.advance(.1f)}
        assertEquals(-300,m.pose().speed);assertTrue(m.pose().z<z)
    }
    @Test fun localPitchYawAndRoll(){
        val m=FlightMotion();m.pitchInput=1f;repeat(20){m.advance(.1f)}
        assertTrue(m.pose().pitch>45)
        m.releaseSteering();m.thrust=100;repeat(30){m.advance(.1f)}
        assertTrue(m.pose().y>0)
        m.rollInput=1f;repeat(10){m.advance(.1f)}
        assertTrue(kotlin.math.abs(m.pose().roll)>20)
        val n=FlightMotion();n.yawInput=1f;repeat(10){n.advance(.1f)}
        assertTrue(n.pose().heading in 30..34)
    }
}
