package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class PlanetRingFieldTest {
    @Test fun ringPlaneMatchesBothTilts(){
        val p=TrafficPoint(135.0,-73.0,819.0)
        assertTrue(p.distance(PlanetRingField.toPlane(PlanetRingField.toWorld(p)))<1e-8)
        assertNull(PlanetRingField.band(1.0))
        assertNotNull(PlanetRingField.band(1.4))
        assertNull(PlanetRingField.band(23.5/15))
        assertNotNull(PlanetRingField.band(2.1))
    }
    @Test fun stableBoundedPatchInRealAltairRing(){
        val system=GalaxyCatalog.systems[0]
        val planet=system.objects.first{it.rings}.body
        val centre=TrafficPoint(planet.x,planet.y,planet.z)
        val p=centre+PlanetRingField.toWorld(TrafficPoint(planet.radius*1.4,0.0,0.0))
        val a=PlanetRingField.Local()
        val r=a.sample(system,p)
        assertTrue(r.isNotEmpty()&&r.size<=PlanetRingField.MAX_ROCKS)
        assertEquals(r,PlanetRingField.Local().sample(system,p))
        for(rock in r){
            val q=PlanetRingField.toPlane(rock.centre-centre)
            assertNotNull(PlanetRingField.band(kotlin.math.hypot(q.x,q.z)/planet.radius))
            assertTrue(abs(q.y)<=390.001)
            assertTrue(rock.radius in 14.0..114.0)
            assertTrue(rock.id<0)
        }
        assertTrue(a.sample(system,centre).isEmpty())
        assertEquals(r,a.sample(system,p))
    }
}
