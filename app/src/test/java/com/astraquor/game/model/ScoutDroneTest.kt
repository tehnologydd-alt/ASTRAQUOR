package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ScoutDroneTest {
    @Test fun completesOneScanAndReturns(){
        val d=ScoutDrone()
        assertTrue(d.start("test",FlightMotion.Pose(),110f,emptyList()))
        assertFalse(d.start("test",FlightMotion.Pose(),110f,emptyList()))
        var scans=0
        repeat(600){if(d.advance(.1f,"test"))scans++}
        assertEquals(1,scans)
        assertFalse(d.active)
        assertNull(d.snapshot())
    }
    @Test fun recallDoesNotScan(){
        val d=ScoutDrone()
        assertTrue(d.start("test",FlightMotion.Pose(),110f,emptyList()))
        repeat(30){d.advance(.1f,"test")}
        d.recall()
        repeat(100){assertFalse(d.advance(.1f,"test"))}
        assertFalse(d.active)
    }
    @Test fun sectorChangeCancelsSortie(){
        val d=ScoutDrone()
        assertTrue(d.start("test",FlightMotion.Pose(),110f,emptyList()))
        assertFalse(d.advance(.1f,"other"))
        assertFalse(d.active)
    }
}
