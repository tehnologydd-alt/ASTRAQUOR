package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class CometVisibilityTest{
    @Test fun nearScaleIsUnchangedAndDistantScaleIsBounded(){
        assertEquals(1.0,CometVisibility.scale(10_000.0),0.0)
        assertEquals(1.0,CometVisibility.scale(26_000.0),0.0)
        assertTrue(CometVisibility.scale(150_000.0)>1.1)
        assertEquals(1.55,CometVisibility.scale(1_000_000.0),.00001)
        var last=1.0
        for(d in 0..500){
            val scale=CometVisibility.scale(d*1000.0)
            assertTrue(scale>=last&&scale<=1.550001)
            last=scale
        }
    }
}
