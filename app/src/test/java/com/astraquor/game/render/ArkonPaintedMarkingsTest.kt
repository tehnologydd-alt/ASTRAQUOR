package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class ArkonPaintedMarkingsTest {
    @Test fun serviceNamesOccupyExactlyOneExistingUpperArmorTilePerSide(){
        for(ship in listOf(ArkonM7.flightHull,ArkonM7.ship)){
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.MARK})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ARKON_BADGE_BACK})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ARKON_EXP_SERVICE})
            for(stencil in ArkonExpedition.stencils){
                val faces=ship.faces.filter{it.surface==stencil.surface}
                assertEquals(4,faces.size)
                for(side in listOf(-1,1)){
                    val flank=faces.filter{it.a.x*side>0f&&it.b.x*side>0f&&it.c.x*side>0f}
                    assertEquals(stencil.surface.name,2,flank.size)
                    val points=flank.flatMap{listOf(it.a,it.b,it.c)}
                    val uv=points.map{ArkonExpedition.uv(stencil.surface,it.x,it.y,it.z)}
                    assertTrue(uv.minOf{it.u}<.01f)
                    assertTrue(uv.maxOf{it.u}>.99f)
                    assertTrue((uv.maxOf{it.v}-uv.minOf{it.v})>.09f)
                    for(face in flank){
                        assertTrue("Marking must face outward",face.normal().x*side>.5f)
                        assertTrue(face.normal().y>.3f)
                    }
                    for(q in points){
                        assertTrue(q.z in (stencil.z0-.003f)..(stencil.z1+.003f))
                        assertTrue(q.y>0f)
                    }
                }
            }
        }
    }
    @Test fun serviceStencilsHaveLargeDarkLettering(){
        val texture=ArkonExpedition.pixels
        for(stencil in ArkonExpedition.stencils){
            val start=stencil.atlasY*ArkonExpedition.WIDTH
            val end=start+106*ArkonExpedition.WIDTH
            val region=texture.sliceArray(start until end)
            assertTrue(region.count{it==0xff252e34.toInt()}>20000)
        }
    }
}
