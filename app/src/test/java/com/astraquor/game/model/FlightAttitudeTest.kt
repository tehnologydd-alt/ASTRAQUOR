package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FlightAttitudeTest{
    private val profile=EngineType.BASIC.profile(0)
    private fun motion(heading:Float,pitch:Float,roll:Float):FlightMotion{
        val q=FlightAttitude.rotation(heading,pitch,roll)
        return FlightMotion().apply{
            this.profile=this@FlightAttitudeTest.profile
            restoreStopped(FlightMotion.Pose(q.x,q.y,q.z,q.w,heading=heading.toInt()))
        }
    }
    @Test fun attitudeRoundTrip(){
        val a=FlightAttitude.angles(FlightAttitude.rotation(110f,-11f,-4f))
        assertEquals(110f,a.heading,.001f)
        assertEquals(-11f,a.pitch,.001f)
        assertEquals(-4f,a.roll,.001f)
    }
    @Test fun releasedShipLevelsSmoothlyWithoutResettingCourseOrPosition(){
        val m=motion(110f,-11f,-4f)
        val first=m.advance(.1f,autoLevel=true)
        assertEquals(110,first.heading)
        assertTrue(first.pitch in -10..-1)
        assertTrue(first.roll in -4..-1)
        repeat(100){m.advance(.05f,autoLevel=true)}
        val end=m.pose()
        assertEquals(110,end.heading)
        assertEquals(0,end.pitch);assertEquals(0,end.roll)
        assertEquals(0.0,end.x,0.0);assertEquals(0.0,end.y,0.0);assertEquals(0.0,end.z,0.0)
    }
    @Test fun levelingRespectsManualPitchAndRouteAuthority(){
        val m=motion(75f,0f,0f)
        m.pitchInput=1f
        repeat(25){m.advance(.1f,autoLevel=true)}
        assertTrue(m.pose().pitch>20)
        m.releaseSteering()
        repeat(20){m.advance(.1f,autoLevel=false)}
        val held=m.pose().pitch
        assertTrue(held>20)
        repeat(120){m.advance(.05f,autoLevel=true)}
        assertEquals(0,m.pose().pitch)
        assertEquals(75,m.pose().heading)
    }
    @Test fun upsideDownAndVerticalReturnWithoutNaN(){
        val inverted=motion(-45f,30f,175f)
        repeat(350){inverted.advance(.05f,autoLevel=true)}
        assertEquals(315,inverted.pose().heading)
        assertEquals(0,inverted.pose().pitch)
        assertEquals(0,inverted.pose().roll)
        val vertical=motion(70f,90f,0f)
        repeat(350){vertical.advance(.05f,autoLevel=true)}
        assertEquals(70,vertical.pose().heading)
        assertEquals(0,vertical.pose().pitch)
        assertEquals(0,vertical.pose().roll)
    }
    @Test fun routeBanksIntoBothDirectionsAndStraightensOnCourse(){
        val neutral=FlightMotion.Pose()
        val right=FlightAttitude.routeControls(neutral,-7000.0,1000.0,-8000.0,profile)
        val left=FlightAttitude.routeControls(neutral,7000.0,-1000.0,-8000.0,profile)
        assertTrue(right.yaw>0f&&right.roll>0f&&right.pitch>0f)
        assertTrue(left.yaw<0f&&left.roll<0f&&left.pitch<0f)
        val straight=motion(90f,0f,20f).pose()
        val correction=FlightAttitude.routeControls(straight,-8000.0,0.0,0.0,profile)
        assertEquals(0f,correction.yaw,.001f)
        assertEquals(0f,correction.pitch,.001f)
        assertTrue(correction.roll<0f)
        val vertical=FlightAttitude.routeControls(neutral,0.0,10000.0,0.0,profile)
        assertEquals(0f,vertical.yaw,.001f)
        assertEquals(0f,vertical.roll,.001f)
        assertTrue(vertical.pitch>0f)
    }
}
