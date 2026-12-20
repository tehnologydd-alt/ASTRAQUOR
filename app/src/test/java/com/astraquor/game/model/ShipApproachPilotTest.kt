package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ShipApproachPilotTest{
    private val profile=EngineType.BASIC.profile(0)
    private fun contact(x:Double,z:Double)=TrafficContact(3001,"Транспорт",true,1,
        TrafficHull(140,60.0,45.0),TrafficPoint(x,0.0,z),0f,0f,
        TrafficPhase.TRANSIT,0,"Док 1","Перевозка")
    @Test fun tracksLivePositionAndTurnsPhysicalHull(){
        val motion=FlightMotion();motion.profile=profile
        val pilot=ShipApproachPilot()
        val initial=contact(0.0,6000.0)
        pilot.start(initial,motion)
        pilot.command(initial,motion.pose(),motion,profile,20_000.0,emptyList())
        assertTrue(pilot.active);assertTrue(motion.thrust>0)
        val moved=contact(6000.0,0.0)
        pilot.command(moved,motion.pose(),motion,profile,20_000.0,emptyList())
        assertEquals(moved.position,pilot.targetPoint)
        assertEquals(ShipApproachPilot.Phase.TURN,pilot.phase)
        assertTrue(kotlin.math.abs(motion.yawInput)>0f)
        assertEquals(0,motion.thrust)
    }
    @Test fun arrivalStopsAndDoesNotChaseForever(){
        val motion=FlightMotion()
        val pilot=ShipApproachPilot()
        val target=contact(0.0,1500.0)
        pilot.start(target,motion)
        pilot.command(target,motion.pose(),motion,profile,20_000.0,emptyList())
        assertEquals(ShipApproachPilot.Phase.ARRIVED,pilot.phase)
        assertFalse(pilot.active);assertEquals(0,motion.thrust)
        pilot.command(contact(0.0,9000.0),motion.pose(),motion,profile,20_000.0,emptyList())
        assertEquals(ShipApproachPilot.Phase.ARRIVED,pilot.phase)
    }
    @Test fun lostContactStopsAndManualCancellationClearsTarget(){
        val motion=FlightMotion();val pilot=ShipApproachPilot()
        val initial=contact(0.0,1000.0)
        pilot.start(initial,motion)
        pilot.command(contact(0.0,21_000.0),motion.pose(),motion,profile,20_000.0,emptyList())
        assertEquals(ShipApproachPilot.Phase.LOST,pilot.phase)
        assertEquals(0,motion.thrust)
        pilot.cancel(motion);assertNull(pilot.targetId)
    }
    @Test fun dockedNpcIsNotFollowedIntoStation(){
        val motion=FlightMotion();val pilot=ShipApproachPilot();val b=AltairSystem.stations.first()
        val docked=contact(b.x,b.z).copy(position=TrafficPoint(b.x,b.y,b.z),phase=TrafficPhase.SERVICE)
        motion.restoreStopped(FlightMotion.Pose(x=b.x,y=b.y,z=b.z+b.radius+1480.0))
        pilot.start(docked,motion)
        pilot.command(docked,motion.pose(),motion,profile,20_000.0,emptyList())
        assertEquals(ShipApproachPilot.Phase.AT_STATION,pilot.phase)
    }
    @Test fun planetWarningMeasuresSurfaceNotCentre(){
        val b=AltairSystem.planets.last()
        fun at(surface:Double)=FlightMotion.Pose(x=b.x,y=b.y,z=b.z+surface+b.radius)
        // Use isolated moon and move vertically away from all nearby bodies.
        val far=FlightMotion.Pose(x=b.x,y=b.y+10_000.0+b.radius,z=b.z)
        assertNull(CelestialApproach.danger(far))
        val near=FlightMotion.Pose(x=b.x,y=b.y+4500.0+b.radius,z=b.z)
        val warning=CelestialApproach.danger(near)
        assertNotNull(warning);assertTrue(warning!!.distance<=5000.0)
    }
}
