package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class FighterGeometryTest {
    @Test fun meshesHaveDistinctEnginesAndPhysicalLength(){
        val light=FighterGeometry.light;val heavy=FighterGeometry.heavy
        assertEquals(2,light.nozzles.size);assertEquals(4,heavy.nozzles.size)
        assertEquals(13f,light.longitudinalSpan,.01f);assertEquals(25f,heavy.longitudinalSpan,.01f)
        for(s in listOf(light,heavy)){
            assertTrue(s.faces.size>1500)
            assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_GLASS})
            assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_ORANGE})
            assertTrue(s.faces.any{it.surface==VektarFleet.Surface.MARK})
            assertTrue(s.faces.all{it.normal().len2()>.98f})
        }
        assertTrue(CarrierHangar.physicalSize(heavy).x>CarrierHangar.physicalSize(light).x)
    }
    @Test fun fighterGrainDoesNotCoverGlassOrEngines(){
        assertFalse(FighterMaterials.textured(VektarFleet.Surface.ARKON_GLASS))
        assertFalse(FighterMaterials.textured(VektarFleet.Surface.ARKON_ENGINE))
        assertTrue(FighterMaterials.textured(VektarFleet.Surface.ARKON_ORANGE))
    }
}
