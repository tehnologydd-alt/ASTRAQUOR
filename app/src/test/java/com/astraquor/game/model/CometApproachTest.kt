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
    @Test fun freshGestureRequiredAndRearmsAfterExit(){
        val g=CometApproach.Guard()
        g.update("A",12000.0)
        assertFalse(g.request(12000.0))
        g.stop()
        assertFalse(g.overridden)
        assertTrue(g.request(12000.0))
        assertTrue(g.overridden)
        g.update("A",15000.0)
        assertFalse(g.overridden)
        g.stop()
        g.update("B",12000.0)
        assertFalse(g.overridden)
    }
    @Test fun dustIncreasesWithDepthAndCoreHasSeparateGuard(){
        val comet=CelestialEvents.Comet(TrafficPoint(0.0,0.0,15_000.0),TrafficPoint(0.0,0.0,-500.0),TrafficPoint(0.0,0.0,1.0),500.0,52_000.0,1f,0f)
        val list=listOf(comet)
        val before=FlightMotion.Pose(speed=1000)
        assertNull(CometApproach.exposure(before,list))
        val outer=CometApproach.exposure(before.copy(z=3000.0),list)!!
        val inner=CometApproach.exposure(before.copy(z=12000.0),list)!!
        assertTrue(inner.rate>outer.rate)
        assertNull(CometApproach.firstIntersection(before,before.copy(z=10000.0),list,.1f,CometApproach.CORE_CLEARANCE))
        assertNotNull(CometApproach.firstIntersection(before,before.copy(z=15000.0),list,.1f,CometApproach.CORE_CLEARANCE))
    }
}
