package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class AsteroidApproachTest{
    @Test fun geometrySurvivesDepletion(){
        val d=SectorSurvey().all(Catalog.sectors.first()).first()
        val r=d.radiusMetres;val before=d.snapshot()
        d.remaining.fill(0)
        assertTrue(d.depleted);assertEquals(r,d.radiusMetres,0f)
        assertEquals(before.x,d.snapshot().x,0.0)
        assertEquals(before.radiusMetres,d.snapshot().radiusMetres,0f)
    }
    @Test fun sweptCollisionAndEscape(){
        val d=Deposit(0,"М-01",0.0,0.0,2000.0,IntArray(6){100})
        val hit=AsteroidApproach.firstIntersection(FlightMotion.Pose(),FlightMotion.Pose(z=4000.0),listOf(d))!!
        assertEquals((2000.0-d.safetyRadius)/4000.0,hit.fraction,1e-7)
        assertNull(AsteroidApproach.firstIntersection(FlightMotion.Pose(x=2000.0),FlightMotion.Pose(x=2000.0,z=4000.0),listOf(d)))
        assertNull(AsteroidApproach.firstIntersection(FlightMotion.Pose(z=1900.0),FlightMotion.Pose(z=1800.0),listOf(d)))
    }
    @Test fun droneOperatingEnvelopeRequiresStoppedShipAndOre(){
        val d=Deposit(0,"М-01",0.0,0.0,0.0,IntArray(6){100})
        val p=FlightMotion.Pose(z=(d.safetyRadius+100).toDouble())
        assertTrue(d.readyForDrones(p))
        assertFalse(d.readyForDrones(p.copy(speed=40)))
        assertFalse(d.readyForDrones(p.copy(z=50.0)))
        assertFalse(d.readyForDrones(p.copy(z=8000.0)))
        d.remaining.fill(0);assertFalse(d.readyForDrones(p))
    }
}
