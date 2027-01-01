package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CruiseDriveTest{
    private val profile=EngineType.BASIC.profile(0)
    @Test fun speedEnvelopeAndExit(){
        val boost=CruiseDrive.boostProfile(profile)
        assertEquals(profile.forward*8,boost.forward,0f)
        assertEquals(profile.forward.toDouble(),CruiseDrive.cruiseSpeed(profile,2500.0),.01)
        assertTrue(CruiseDrive.cruiseSpeed(profile,20000.0)>profile.forward*4)
        val exit=CruiseDrive.exitProfile(profile,3000)
        assertEquals(profile.forward,exit.forward,0f)
        assertTrue(exit.acceleration>profile.acceleration)
    }
    @Test fun longRouteUsesCruiseAndStopsInMiningZone(){
        val motion=FlightMotion().apply{this.profile=this@CruiseDriveTest.profile}
        val deposit=Deposit(0,"M-1",0.0,0.0,24000.0,intArrayOf(100,0,0,0,0,0))
        val pilot=ResourceAutopilot()
        var pose=motion.pose();var peak=0
        assertTrue(pilot.start("A",deposit,pose,motion,false,true))
        repeat(4000){
            if(pilot.active){
                pilot.command("A",deposit,pose,motion,listOf(deposit),false,true,profile,true)
                val next=motion.advance(.05f)
                assertNull(AsteroidApproach.firstIntersection(pose,next,listOf(deposit)))
                pose=next;peak=maxOf(peak,pose.speed)
            }
        }
        assertTrue("Cruise must materially exceed ordinary speed",peak>profile.forward*3)
        assertEquals(ResourceAutopilot.Phase.ARRIVED,pilot.phase)
        assertTrue(deposit.readyForDrones(pose))
        assertEquals(0,pose.speed)
    }
    @Test fun distantRouteMaintainsCruiseDuringCourseCorrection(){
        val motion=FlightMotion().apply{this.profile=this@CruiseDriveTest.profile}
        val deposit=Deposit(0,"Аномалия",0.0,0.0,1_620_000.0,intArrayOf(1))
        val pilot=ResourceAutopilot()
        var pose=motion.pose()
        assertTrue(pilot.start("A",deposit,pose,motion,false,true))
        repeat(200){
            pilot.command("A",deposit,pose,motion,emptyList(),false,true,profile,true)
            pose=motion.advance(.05f)
        }
        assertTrue(pilot.cruising)
        assertTrue(pose.speed>profile.forward*6)
        val q=FlightAttitude.rotation(12f,0f,0f)
        pose=motion.stationPose(pose.copy(qx=q.x,qy=q.y,qz=q.z,qw=q.w,heading=12))
        repeat(2000){
            pilot.command("A",deposit,pose,motion,emptyList(),false,true,profile,true)
            assertTrue("Normal correction must not drop cruise",pilot.cruising)
            assertTrue("No periodic braking on a clear route",motion.thrust>=99)
            pose=motion.advance(.05f)
            assertTrue(pose.speed>profile.forward*6)
        }
        pilot.command("A",deposit,pose,motion,emptyList(),false,true,profile,false)
        assertFalse(pilot.cruising)
        assertTrue(pilot.active)
    }
    @Test fun shortRouteAndManualExit(){
        val motion=FlightMotion().apply{this.profile=this@CruiseDriveTest.profile}
        val deposit=Deposit(0,"M-1",0.0,0.0,5000.0,intArrayOf(100,0,0,0,0,0))
        val pilot=ResourceAutopilot()
        assertTrue(pilot.start("A",deposit,motion.pose(),motion,false,true))
        pilot.command("A",deposit,motion.pose(),motion,listOf(deposit),false,true,profile,true)
        assertFalse(pilot.cruising)
        assertTrue(pilot.start("A",Deposit(1,"M-2",0.0,0.0,24000.0,intArrayOf(100,0,0,0,0,0)),motion.pose(),motion,false,true))
        pilot.cancel(motion)
        assertFalse(pilot.active);assertFalse(pilot.cruising)
    }
}
