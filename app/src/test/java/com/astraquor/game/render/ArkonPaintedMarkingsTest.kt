package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ArkonPaintedMarkingsTest {
    @Test fun registrationsAndServiceNamesArePartOfArmorOnBothSides(){
        for(ship in listOf(ArkonM7.flightHull,ArkonM7.ship)){
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ARKON_BADGE_BACK})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.MARK})
            for(stencil in ArkonExpedition.stencils){
                val faces=ship.faces.filter{it.surface==stencil.surface}
                for(side in listOf(-1,1)){
                    val flank=faces.filter{it.a.x*side>0f&&it.b.x*side>0f&&it.c.x*side>0f}
                    assertTrue(stencil.surface.name,flank.isNotEmpty())
                    for(face in flank){
                        assertTrue(abs(face.normal().x)>.5f)
                        for(p in listOf(face.a,face.b,face.c)){
                            assertTrue(abs(p.z-stencil.z)<=stencil.halfZ+.0001f)
                            assertTrue(abs(p.y-stencil.y)<=stencil.halfY+.0001f)
                            val uv=ArkonExpedition.uv(stencil.surface,p.x,p.y,p.z)
                            assertTrue(uv.u in 0f..1f)
                            assertTrue(uv.v in 0f..1f)
                        }
                    }
                }
            }
        }
    }
    @Test fun allThreePaintStripsContainInk(){
        val texture=ArkonExpedition.pixels
        for(stencil in ArkonExpedition.stencils){
            val start=stencil.atlasY*ArkonExpedition.WIDTH
            val end=start+106*ArkonExpedition.WIDTH
            assertTrue(texture.sliceArray(start until end).toSet().size>20)
        }
    }
}
