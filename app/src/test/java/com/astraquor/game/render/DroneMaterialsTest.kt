package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class DroneMaterialsTest{
    @Test fun subtleOpaqueGrain(){
        for(y in 0 until 256 step 7)for(x in 0 until 256 step 5){
            val n=DroneMaterials.intensity(x,y)
            assertTrue(n in 225..252)
            assertEquals(n,DroneMaterials.intensity(x+256,y))
        }
        assertFalse(DroneMaterials.textured(VektarFleet.Surface.ARKON_ENGINE))
        assertFalse(DroneMaterials.textured(VektarFleet.Surface.MARK))
        assertTrue(DroneMaterials.textured(VektarFleet.Surface.ARKON_ORANGE))
    }
    @Test fun exhaustAnchorsAreBehindHousing(){
        assertTrue(DroneGeometry.mining.nozzles.all{it.z< -5.1f})
        assertTrue(DroneGeometry.scout.nozzles.all{it.z< -5.3f})
    }
}
