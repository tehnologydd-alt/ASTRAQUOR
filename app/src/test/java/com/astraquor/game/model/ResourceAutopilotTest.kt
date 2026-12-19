package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ResourceAutopilotTest{
    private fun deposit(id:Int,x:Double,y:Double,z:Double)=Deposit(id,"M-"+id,x,y,z,intArrayOf(100,0,0,0,0,0))
    @Test fun turnsAndArrivesUsingRealMotion(){
        val motion=FlightMotion().apply{profile=EngineType.BASIC.profile(0)}
        val target=deposit(0,-7000.0,1800.0,-8000.0)
        val pilot=ResourceAutopilot()
        var pose=motion.pose()
        var peakBank=0
        assertTrue(pilot.start("A",target,pose,motion,false,true))
        repeat(6000){
            if(pilot.active){
                pilot.command("A",target,pose,motion,listOf(target),false,true)
                val next=motion.advance(.05f)
                assertNull(AsteroidApproach.firstIntersection(pose,next,listOf(target)))
                pose=next
                peakBank=maxOf(peakBank,pose.roll)
            }
        }
        assertTrue("Right turn must bank the physical hull",peakBank>12)
        assertTrue("Bank must settle on the route",abs(pose.roll)<=3)
        assertEquals(ResourceAutopilot.Phase.ARRIVED,pilot.phase)
        assertTrue(target.readyForDrones(pose))
        assertEquals(0,pose.speed)
    }
    @Test fun blockedRouteStopsAndManualCancellation(){
        val motion=FlightMotion().apply{profile=EngineType.BASIC.profile(0)}
        val target=deposit(0,0.0,0.0,8000.0)
        val obstacle=deposit(1,0.0,0.0,4000.0)
        val pilot=ResourceAutopilot()
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        pilot.command("A",target,motion.pose(),motion,listOf(target,obstacle),false,true)
        assertEquals(ResourceAutopilot.Phase.BLOCKED,pilot.phase)
        assertEquals(0,motion.thrust)
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        pilot.cancel(motion);assertFalse(pilot.active);assertEquals(0,motion.thrust)
    }
    @Test fun arrivalDoesNotSurviveManualDeparture(){
        val motion=FlightMotion()
        val target=deposit(0,0.0,0.0,1200.0)
        val pilot=ResourceAutopilot()
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        assertEquals(ResourceAutopilot.Phase.ARRIVED,pilot.phase)
        pilot.cancel(motion)
        assertEquals(ResourceAutopilot.Phase.OFF,pilot.phase)
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        pilot.validateArrival("A",target,motion.pose().copy(z=-2000.0),motion)
        assertEquals(ResourceAutopilot.Phase.OFF,pilot.phase)
    }
    @Test fun routeChangeAndCombatCancel(){
        val motion=FlightMotion()
        val target=deposit(0,0.0,0.0,8000.0)
        val pilot=ResourceAutopilot()
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        pilot.command("B",target,motion.pose(),motion,listOf(target),false,true)
        assertFalse(pilot.active)
        assertFalse(pilot.start("A",target,motion.pose(),motion,true,true))
        assertTrue(pilot.start("A",target,motion.pose(),motion,false,true))
        pilot.command("A",target,motion.pose(),motion,listOf(target),true,true)
        assertFalse(pilot.active)
    }
}

