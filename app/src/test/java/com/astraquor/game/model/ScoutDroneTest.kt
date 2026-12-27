package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ScoutDroneTest {
    private val system=GalaxyCatalog.systems.first()
    private fun launch(d:ScoutDrone,count:Int=4)=d.start(system.name,FlightMotion.Pose(),110f,emptyList(),system,count)
    @Test fun completesSurveyAndReturns(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertEquals(4,d.airborne)
        assertFalse(launch(d))
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
        assertNull(d.snapshot())
    }
    @Test fun recallDoesNotScan(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        repeat(30){d.advance(.1f,system.name)}
        d.recall()
        repeat(100){assertFalse(d.advance(.1f,system.name))}
        assertFalse(d.active)
    }
    @Test fun sectorChangeCancelsSortie(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertFalse(d.advance(.1f,"other"))
        assertFalse(d.active)
    }
    @Test fun singleRemainingScoutCanLaunch(){
        val d=ScoutDrone()
        for(i in 1..3)d.integrity.damage(i,d.integrity.maxHull)
        assertTrue(launch(d))
        assertEquals(1,d.airborne)
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
    }
    @Test fun survivingScoutsCompleteLostRoute(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertTrue(d.damage(0,d.integrity.maxHull))
        assertEquals(3,d.airborne)
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
    }
    @Test fun energyLimitedLaunch(){
        val d=ScoutDrone()
        assertTrue(launch(d,2))
        assertEquals(2,d.airborne)
    }
}
