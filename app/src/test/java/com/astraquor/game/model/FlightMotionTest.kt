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
    @Test fun gameStartsInExternalViewAndKeepsCourseWhenSteeringIsReleased(){
        val state=GameState()
        assertTrue(state.external)
        val q=FlightAttitude.rotation(110f,-11f,-4f)
        state.restoreFlight(FlightMotion.Pose(q.x,q.y,q.z,q.w,heading=110))
        repeat(120){state.advanceFlight(.05f)}
        assertEquals(110,state.heading)
        assertEquals(-11,state.pose.pitch)
        assertEquals(0,state.pose.roll)
    }
}

