package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class ArkonBridgeTest{
    @Test fun telemetryLimits(){
        assertEquals(0f,ArkonBridge.normalized(-5,900),.001f)
        assertEquals(.5f,ArkonBridge.normalized(450,900),.001f)
        assertEquals(1f,ArkonBridge.normalized(1200,900),.001f)
        assertEquals(355,ArkonBridge.course(-5))
        assertEquals(0,ArkonBridge.course(360))
        assertEquals(10,ArkonBridge.course(730))
    }
    @Test fun cameraLookIsBoundedAndReturnsToCenter(){
        assertEquals(52f,ViewLook.drag(0f,-1000f,500f),.001f)
        assertEquals(-52f,ViewLook.drag(0f,1000f,500f),.001f)
        assertEquals(26f,ViewLook.drag(0f,-125f,500f),.001f)
        assertEquals(0f,ViewLook.clamp(Float.NaN),.001f)
        assertEquals(52f,ViewLook.clamp(90f),.001f)
        assertEquals(-52f,ViewLook.clamp(-90f),.001f)
        var yaw=52f
        repeat(100){yaw=ViewLook.approach(yaw,0f,.016f)}
        assertEquals(0f,yaw,.1f)
    }
    @Test fun captainEyeBehindViewport(){
        assertTrue(ArkonBridge.EYE_Z<ArkonBridge.WINDOW_Z)
        assertTrue(ArkonBridge.EYE_Y in 1.8f..2.5f)
        assertTrue(ArkonBridge.FOV in 45f..70f)
    }
}
