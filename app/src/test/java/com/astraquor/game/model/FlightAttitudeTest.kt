package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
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
        assertEquals(-11,first.pitch)
        assertTrue(first.roll in -4..-1)
        repeat(100){m.advance(.05f,autoLevel=true)}
        val end=m.pose()
        assertEquals(110,end.heading)
        assertEquals(-11,end.pitch);assertEquals(0,end.roll)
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
        assertEquals(held,m.pose().pitch)
        assertEquals(75,m.pose().heading)
    }
    @Test fun upsideDownAndVerticalReturnWithoutNaN(){
        val inverted=motion(-45f,30f,175f)
        repeat(350){inverted.advance(.05f,autoLevel=true)}
        assertEquals(315,inverted.pose().heading)
        assertEquals(30,inverted.pose().pitch)
        assertEquals(0,inverted.pose().roll)
        val vertical=motion(70f,90f,37f)
        repeat(350){vertical.advance(.05f,autoLevel=true)}
        assertEquals(70,vertical.pose().heading)
        assertEquals(90,vertical.pose().pitch)
        assertEquals(0,vertical.pose().roll)
    }
    @Test fun bankCorrectionNeverChangesForwardVector(){
        for(pitch in listOf(-89.9f,-40f,35f,89.9f,90f)){
            val m=motion(127f,pitch,-65f)
            val initial=m.pose().rotation().transform(Vector3(0f,0f,1f))
            repeat(200){m.advance(.05f,autoLevel=true)}
            val end=m.pose()
            val forward=end.rotation().transform(Vector3(0f,0f,1f))
            assertEquals(0,end.roll)
            assertEquals(initial.x,forward.x,.0001f)
            assertEquals(initial.y,forward.y,.0001f)
            assertEquals(initial.z,forward.z,.0001f)
        }
    }
    @Test fun manualClimbAndDescentContinueAfterReleasingJoystick(){
        for(direction in listOf(-1f,1f)){
            val m=motion(123f,0f,0f)
            m.pitchInput=direction
            repeat(20){m.advance(.1f,autoLevel=true)}
            m.releaseSteering()
            repeat(20){m.advance(.05f,autoLevel=true)}
            val start=m.pose()
            assertTrue(start.pitch*direction>10f)
            m.thrust=100
            repeat(100){m.advance(.05f,autoLevel=true)}
            val end=m.pose()
            val forward=start.rotation().transform(Vector3(0f,0f,1f))
            val displacement=Vector3((end.x-start.x).toFloat(),(end.y-start.y).toFloat(),(end.z-start.z).toFloat()).nor()
            assertEquals(start.pitch,end.pitch)
            assertEquals(start.heading,end.heading)
            assertTrue((end.y-start.y)*direction>0.0)
            assertEquals(1f,displacement.dot(forward),.0001f)
        }
    }
    @Test fun manualTurnsBankInBothDirectionsWithoutChangingPitch(){
        for(direction in listOf(-1f,1f)){
            val m=motion(0f,-12f,0f)
            m.yawInput=direction*.65f
            repeat(55){m.advance(.05f,autoLevel=true)}
            val turning=m.pose()
            assertTrue(FlightAttitude.wrap(turning.heading.toFloat())*direction>15f)
            assertTrue(turning.roll*direction in 6f..11f)
            assertEquals(-12,turning.pitch)
            m.releaseSteering()
            repeat(200){m.advance(.05f,autoLevel=true)}
            assertEquals(0,m.pose().roll)
            assertTrue(FlightAttitude.wrap(m.pose().heading.toFloat())*direction>15f)
        }
    }
    @Test fun stationaryHullTurnsAroundItsCenterInBothDirections(){
        for(direction in listOf(-1f,1f)){
            val m=motion(0f,0f,0f)
            m.yawInput=.65f*direction
            repeat(40){m.advance(.05f,autoLevel=true)}
            val p=m.pose()
            val bow=p.rotation().transform(Vector3(0f,0f,7f))
            val stern=p.rotation().transform(Vector3(0f,0f,-7f))
            assertTrue(bow.x*direction<-.5f)
            assertTrue(stern.x*direction>.5f)
            assertEquals(0f,bow.x+stern.x,.0001f)
            assertEquals(0f,bow.z+stern.z,.0001f)
            assertEquals(0.0,p.x,0.0);assertEquals(0.0,p.y,0.0);assertEquals(0.0,p.z,0.0)
            assertTrue(kotlin.math.abs(p.roll)<=11)
        }
    }
    @Test fun stationaryHullPitchesAroundCenterAndKeepsAttitude(){
        for(direction in listOf(-1f,1f)){
            val m=motion(0f,0f,0f)
            m.pitchInput=.65f*direction
            repeat(40){m.advance(.05f,autoLevel=true)}
            val p=m.pose()
            val bow=p.rotation().transform(Vector3(0f,0f,7f))
            val stern=p.rotation().transform(Vector3(0f,0f,-7f))
            assertTrue(bow.y*direction>.5f);assertTrue(stern.y*direction<-.5f)
            assertEquals(0f,bow.y+stern.y,.0001f)
            assertEquals(0.0,p.x,0.0);assertEquals(0.0,p.y,0.0);assertEquals(0.0,p.z,0.0)
            m.releaseSteering()
            repeat(40){m.advance(.05f,autoLevel=true)}
            val held=m.pose()
            repeat(80){m.advance(.05f,autoLevel=true)}
            assertEquals(held.pitch,m.pose().pitch)
        }
    }
    @Test fun diagonalManeuversCombinePitchHeadingAndSmallBank(){
        for(side in listOf(-1f,1f))for(vertical in listOf(-1f,1f)){
            val m=motion(0f,0f,0f)
            val cmd=FlightStickInput.command(side,vertical)
            m.yawInput=cmd.yaw;m.pitchInput=cmd.pitch;m.rollInput=cmd.roll
            repeat(55){m.advance(.05f,autoLevel=true)}
            val p=m.pose()
            assertTrue(FlightAttitude.wrap(p.heading.toFloat())*side>5f)
            assertTrue(p.pitch*vertical>5f)
            assertTrue(p.roll*side in 3f..10f)
            m.releaseSteering()
            repeat(200){m.advance(.05f,autoLevel=true)}
            assertEquals(0,m.pose().roll)
            assertTrue(m.pose().pitch*vertical>5f)
            assertTrue(FlightAttitude.wrap(m.pose().heading.toFloat())*side>5f)
        }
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
