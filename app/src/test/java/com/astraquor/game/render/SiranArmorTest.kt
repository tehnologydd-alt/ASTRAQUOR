package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class SiranArmorTest {
    @Test fun tileContainsReliefContrastAndWarmDetails(){
        val a=SiranArmor.pixels
        assertEquals(512*512,a.size)
        assertTrue(a.any{it ushr 24<70})
        assertTrue(a.any{it ushr 24>180})
        assertTrue(a.any{((it ushr 16)and 255)-(it and 255)>75})
        assertTrue(a.map{it and 0xffffff}.distinct().size>500)
        assertEquals(SiranArmor.sample(.25f,.5f),SiranArmor.sample(.25f,.5f))
    }
    @Test fun emissiveSurfacesAndWhiteMarksDoNotUseArmor(){
        assertFalse(SiranArmor.applies(VektarFleet.Surface.MARK))
        assertFalse(SiranArmor.applies(VektarFleet.Surface.SIRAN_LIGHT))
        assertFalse(SiranArmor.applies(VektarFleet.Surface.SIRAN_ENGINE))
        assertTrue(SiranArmor.applies(VektarFleet.Surface.PLATE))
        assertTrue(SiranArmor.applies(VektarFleet.Surface.HULL))
    }
    @Test fun texturedRasterRemainsOpaque(){
        val b=ShipDepthBuffer(24,24);b.clear(0)
        b.triangle(ShipDepthBuffer.Vertex(2f,2f,1f,0f,0f),
            ShipDepthBuffer.Vertex(20f,2f,1f,1f,0f),
            ShipDepthBuffer.Vertex(2f,20f,1f,0f,1f),0xffffff,true,true)
        assertTrue(b.pixels.all{it ushr 24==255})
        assertTrue(b.pixels.distinct().size>10)
    }
}
