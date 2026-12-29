package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PirateBaseTest {
    @Test fun onePermanentNonTradingBase(){
        val systems=GalaxyCatalog.systems.filter{it.pirateBase!=null}
        assertEquals(1,systems.size)
        val system=systems.single()
        assertEquals(GalaxyOwner.PIRATE,system.initialOwner)
        assertEquals(PirateBase.SECTOR,system.name)
        assertEquals(PirateBase.body,system.bodies.last())
        assertEquals(system.planets+system.researchBodies+system.stations,system.bodies.dropLast(1))
        assertFalse(PirateBase.body in system.stations)
        assertFalse(AltairSystem.isStation(PirateBase.body))
        assertTrue(PirateBase.body.radius>=4000.0)
    }
    @Test fun baseIsCollisionProtectedAndNotAPlanet(){
        val system=GalaxyCatalog.get(PirateBase.SECTOR)
        val b=PirateBase.body
        val before=FlightMotion.Pose(x=b.x+b.radius+3000.0,y=b.y,z=b.z)
        val end=FlightMotion.Pose(x=b.x,y=b.y,z=b.z)
        assertEquals(b,CelestialApproach.firstIntersection(before,end,system.bodies)?.body)
        assertFalse(CelestialApproach.isPlanetEnvelope(b))
    }
    @Test fun proposedGuardStrengthFallsWithDistance(){
        assertEquals(listOf(4,2,1,0),listOf(5_000.0,20_000.0,45_000.0,70_000.0).map(PirateBase::guardStrength))
    }
}
