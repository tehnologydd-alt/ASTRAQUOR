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
    @Test fun neutralExternalCameraIsDirectlyAft(){
        val v=com.badlogic.gdx.math.Vector3()
        ViewLook.aftOffset(v,10f,0f)
        assertEquals(0f,v.x,.0001f)
        assertEquals(0f,v.y,.0001f)
        assertEquals(-10f,v.z,.0001f)
        val rotation=com.badlogic.gdx.math.Quaternion().setEulerAngles(40f,-29f,2f)
        rotation.transform(v)
        val forward=com.badlogic.gdx.math.Vector3(0f,0f,1f)
        rotation.transform(forward)
        assertEquals(-1f,v.nor().dot(forward.nor()),.0001f)
    }
    @Test fun externalLookOrbitsSymmetrically(){
        val left=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,-52f)
        val right=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,52f)
        assertEquals(-left.x,right.x,.0001f)
        assertEquals(left.z,right.z,.0001f)
        assertEquals(10f,left.len(),.0001f)
        assertEquals(10f,right.len(),.0001f)
        assertEquals(0f,left.y,.0001f)
        assertEquals(0f,right.y,.0001f)
    }
    @Test fun captainEyeBehindViewport(){
        assertTrue(ArkonBridge.EYE_Z<ArkonBridge.WINDOW_Z)
        assertTrue(ArkonBridge.EYE_Y in 1.8f..2.5f)
        assertTrue(ArkonBridge.FOV in 45f..70f)
    }
}
