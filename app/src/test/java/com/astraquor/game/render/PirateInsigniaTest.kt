package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class PirateInsigniaTest {
    @Test fun skullUsesSharedGeometryAndOpenEyeSockets(){
        assertTrue(PirateInsignia.triangles.isNotEmpty())
        fun filled(x:Float,y:Float)=PirateInsignia.triangles.any{t->
            fun side(a:VektarInsignia.Point,b:VektarInsignia.Point)=(b.x-a.x)*(y-a.y)-(b.y-a.y)*(x-a.x)
            side(t.a,t.b)>=-1e-6f&&side(t.b,t.c)>=-1e-6f&&side(t.c,t.a)>=-1e-6f
        }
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
