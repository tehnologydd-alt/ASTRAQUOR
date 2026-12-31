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
                    val u0=(ArkonExpedition.STENCIL_X+2f)/ArkonExpedition.WIDTH
                    val u1=(ArkonExpedition.STENCIL_X+ArkonExpedition.STENCIL_WIDTH-2f)/ArkonExpedition.WIDTH
                    assertEquals(u0,uv.minOf{it.u},.004f)
                    assertEquals(u1,uv.maxOf{it.u},.004f)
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
    @Test fun serviceStencilsHaveReadableMarginsAndCopperAccents(){
        val texture=ArkonExpedition.pixels
        val w=ArkonExpedition.WIDTH
        val x0=ArkonExpedition.STENCIL_X
        for(stencil in ArkonExpedition.stencils){
            var ink=0
            var copper=0
            for(y in 0 until ArkonExpedition.STENCIL_HEIGHT)for(x in 0 until w){
                val color=texture[(stencil.atlasY+y)*w+x]
                if(color==0xff252e34.toInt()){
                    ink++
                    assertTrue(x-x0 in 80..325)
                    assertTrue(y in 30..76)
                }
                if(color==0xffc16b2b.toInt()){
                    copper++
                    assertTrue(x-x0 in 43..79)
                    assertTrue(y in 33..74)
                }
            }
            assertTrue("Solid letter strokes",ink>3000)
            assertTrue("Copper marking",copper>200)
        }
    }
}
