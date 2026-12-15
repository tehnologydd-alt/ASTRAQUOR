package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class ShipDepthBufferTest {
    private fun layer(b:ShipDepthBuffer,z:Float,color:Int,reverse:Boolean=false){
        val a=ShipDepthBuffer.Vertex(2f,2f,z)
        val c=ShipDepthBuffer.Vertex(2f,20f,z)
        val d=ShipDepthBuffer.Vertex(20f,2f,z)
        if(reverse)b.triangle(a,d,c,color) else b.triangle(a,c,d,color)
    }
    @Test fun opaqueDepthDoesNotDependOnDrawOrder(){
        val b=ShipDepthBuffer(24,24)
        b.clear(0)
        layer(b,1f,0xffffff);layer(b,0f,0x123456,true)
        val first=b.pixels.copyOf()
        b.clear(0)
        layer(b,0f,0x123456,true);layer(b,1f,0xffffff)
        assertArrayEquals(first,b.pixels)
        assertEquals(0xffffffff.toInt(),b.pixels[5*24+5])
        assertTrue(b.pixels.all{it ushr 24==255})
    }
    @Test fun farMarkIsOccludedByArmor(){
        val b=ShipDepthBuffer(24,24)
        b.clear(0)
        layer(b,0f,0xffffff);layer(b,1f,0x39414e)
        assertEquals(0xff39414e.toInt(),b.pixels[5*24+5])
    }
    @Test fun intersectingFacesUsePerPixelDepth(){
        val b=ShipDepthBuffer(24,24)
        b.clear(0)
        layer(b,0f,0xffffff)
        b.triangle(ShipDepthBuffer.Vertex(2f,2f,1f),ShipDepthBuffer.Vertex(20f,2f,-1f),
            ShipDepthBuffer.Vertex(2f,20f,1f),0x123456)
        assertEquals(0xff123456.toInt(),b.pixels[4*24+4])
        assertEquals(0xffffffff.toInt(),b.pixels[4*24+15])
    }
}
