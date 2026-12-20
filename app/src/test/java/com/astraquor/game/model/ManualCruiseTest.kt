package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ManualCruiseTest{
    private fun state()=GameState().apply{restoreFlight(FlightMotion.Pose(y=250_000.0))}
    @Test fun manuallyEngagesWithoutTargetAndKeepsSteering(){
        val s=state()
        s.cruiseEnabled=false // route permission does not control manual cruise
        assertNull(s.toggleManualCruise())
        assertTrue(s.manualCruise)
        assertEquals(100,s.motion.thrust)
        repeat(35){s.advanceFlight(.1f)}
        assertTrue(s.speed>s.flightProfile.forward)
        s.manualFlightInput();s.motion.yawInput=.1f;s.advanceFlight(.1f)
        assertTrue(s.manualCruise)
        assertNull(s.toggleManualCruise())
        assertFalse(s.manualCruise)
        val before=s.speed
        s.advanceFlight(.1f)
        assertTrue(s.speed<before)
    }
    @Test fun stopAndDepletedEnergyDisengage(){
        val s=state()
        assertNull(s.toggleManualCruise());s.stopFlight()
        assertFalse(s.manualCruise)
        assertNull(s.toggleManualCruise());s.energy=0;s.advanceFlight(.1f)
        assertFalse(s.manualCruise);assertEquals(0,s.motion.thrust)
        assertNotNull(s.toggleManualCruise())
    }
    @Test fun rejectsForwardObstructionButAllowsDeparture(){
        val p=FlightMotion.Pose()
        val body=AltairSystem.Body("test station",0.0,0.0,4000.0,500.0)
        val profile=EngineType.BASIC.profile(0)
        assertEquals("test station",ManualCruiseGuard.firstObstacle(p,profile,emptyList(),listOf(body),emptyList()))
        assertNull(ManualCruiseGuard.firstObstacle(p,profile,emptyList(),listOf(body.copy(z=-4000.0)),emptyList()))
    }
}
