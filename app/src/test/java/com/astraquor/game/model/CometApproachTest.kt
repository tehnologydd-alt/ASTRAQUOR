package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class CometApproachTest{
    @Test fun sweptGuardAllowsDeparture(){
        val comet=CelestialEvents.Comet(TrafficPoint(0.0,0.0,15_000.0),TrafficPoint(0.0,0.0,-500.0),TrafficPoint(0.0,0.0,1.0),500.0,52_000.0,1f,0f)
        val before=FlightMotion.Pose(speed=1000);val list=listOf(comet)
        assertNotNull(CometApproach.danger(before,list))
        assertNotNull(CometApproach.firstIntersection(before,before.copy(z=10_000.0),list,.1f))
        assertNull(CometApproach.firstIntersection(before,before.copy(z=-10_000.0),list,.1f))
        val close=before.copy(z=3_000.0)
        assertNotNull(CometApproach.firstIntersection(close,close.copy(z=4_000.0),list,.1f))
        assertNull(CometApproach.firstIntersection(close,close.copy(z=2_000.0),list,.1f))
    }
}
