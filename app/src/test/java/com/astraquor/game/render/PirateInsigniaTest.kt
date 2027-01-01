package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class PirateInsigniaTest {
    @Test fun skullUsesSharedGeometryAndOpenEyeSockets(){
        assertTrue(PirateInsignia.rectangles.isNotEmpty())
        assertEquals(PirateInsignia.rectangles.size*2,PirateInsignia.triangles.size)
        fun filled(x:Float,y:Float)=PirateInsignia.rectangles.any{x>it.x0&&x<it.x1&&y>it.y0&&y<it.y1}
        assertFalse(filled(-.23f,-.04f))
        assertFalse(filled(.23f,-.04f))
        assertTrue(filled(0f,-.30f))
    }
    @Test fun pirateHullKeepsFlightConfiguration(){
        val hull=AltairTraffic.ship(false,0,0)
        val pirate=PirateLivery.apply(hull)
        assertEquals(hull.lengthMeters,pirate.lengthMeters)
        assertEquals(hull.nozzles,pirate.nozzles)
        assertEquals(hull.hardpoints,pirate.hardpoints)
        assertEquals(hull.missileCells,pirate.missileCells)
        assertTrue(pirate.faces.any{it.surface==VektarFleet.Surface.MARK})
    }
}
