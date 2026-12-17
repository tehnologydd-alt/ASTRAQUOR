package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class RepairDroneGeometryTest{
    @Test fun serviceCraftHasSingleEngineAndDistinctTools(){
        val s=DroneGeometry.repair
        assertEquals(5.6f,s.longitudinalSpan,.001f)
        assertEquals(1,s.nozzles.size)
        assertEquals(0f,s.nozzles.single().x,.001f)
        assertTrue(s.faces.size>1000)
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.MARK})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_ORANGE})
        assertTrue(s.faces.all{it.normal().len2()>.98f})
        val front=s.faces.flatMap{listOf(it.a,it.b,it.c)}.filter{it.z>2.3f}
        assertTrue(front.any{it.x<-.7f})
        assertTrue(front.any{it.x>.7f})
    }
    @Test fun galleryCanInspectRepairCraft(){
        val g=DeckGallery();g.start();g.select(DeckGallery.Craft.REPAIR);g.toggleTest()
        assertTrue(g.snapshot()!!.testing)
    }
}
