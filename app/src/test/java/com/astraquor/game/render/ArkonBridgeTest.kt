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
        assertEquals(-52f,ViewLook.drag(0f,-1000f,500f),.001f)
        assertEquals(52f,ViewLook.drag(0f,1000f,500f),.001f)
        assertEquals(-26f,ViewLook.drag(0f,-125f,500f),.001f)
        assertEquals(0f,ViewLook.clamp(Float.NaN),.001f)
        assertEquals(52f,ViewLook.clamp(90f),.001f)
        assertEquals(-52f,ViewLook.clamp(-90f),.001f)
        var yaw=52f
        repeat(100){yaw=ViewLook.approach(yaw,0f,.016f)}
        assertEquals(0f,yaw,.1f)
    }
    @Test fun verticalHeadLookClampsAtFiveDegrees(){
        assertEquals(5f,ViewLook.headTiltDrag(0f,-1000f,500f),.001f)
        assertEquals(-5f,ViewLook.headTiltDrag(0f,1000f,500f),.001f)
        assertEquals(0f,ViewLook.headPitch(Float.NaN),.001f)
    }
    @Test fun neutralExternalCameraIsCenteredAboveStern(){
        val v=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,0f)
        assertEquals(0f,v.x,.0001f)
        assertEquals(1.736482f,v.y,.0001f)
        assertEquals(-9.848078f,v.z,.0001f)
        val rotation=com.badlogic.gdx.math.Quaternion().setEulerAngles(40f,-29f,2f)
        rotation.transform(v)
        val forward=com.badlogic.gdx.math.Vector3(0f,0f,1f)
        rotation.transform(forward)
        assertEquals(-.984808f,v.nor().dot(forward.nor()),.0001f)
    }
    @Test fun chaseFramingLowersHullWithoutHorizontalOffset(){
        val position=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,0f)
        val direction=ViewLook.chaseDirection(com.badlogic.gdx.math.Vector3(),0f)
        val right=direction.cpy().crs(com.badlogic.gdx.math.Vector3.Y).nor()
        val up=right.cpy().crs(direction).nor()
        val toHull=position.cpy().scl(-1f).nor()
        assertEquals(0f,toHull.dot(right),.0001f)
        assertTrue(toHull.dot(up)<0f)
        assertEquals(.987688f,toHull.dot(direction),.0001f)
    }
    @Test fun chaseCameraFollowsNoseButDoesNotCopyBank(){
        val heading=123f;val pitch=38f
        val frame=ViewLook.followFrame(heading,pitch)
        val offset=frame.transform(ViewLook.orbitOffset(com.badlogic.gdx.math.Vector3(),10f,0f,10f))
        for(bank in listOf(-32f,0f,32f)){
            val hull=com.astraquor.game.model.FlightAttitude.rotation(heading,pitch,bank)
            val bow=hull.transform(com.badlogic.gdx.math.Vector3(0f,0f,1f))
            assertEquals(-.984808f,offset.cpy().nor().dot(bow),.0001f)
        }
        val a=com.astraquor.game.model.FlightAttitude.angles(frame)
        assertEquals(heading,a.heading,.001f);assertEquals(pitch,a.pitch,.001f);assertEquals(0f,a.roll,.001f)
    }
    @Test fun chaseLetsTheHullTurnBeforeFollowingTheStern(){
        for(direction in listOf(-1f,1f)){
            var heading=0f
            var camera=0f
            repeat(20){
                heading+=direction*.5f
                camera=ViewLook.approachFollowHeading(camera,heading,.05f,true)
            }
            assertEquals(0f,camera,.001f)
            repeat(60){
                heading+=direction*.5f
                camera=ViewLook.approachFollowHeading(camera,heading,.05f,true)
            }
            assertTrue(camera*direction>0f)
            assertTrue(ViewLook.wrap(heading-camera)*direction>=ViewLook.CHASE_TURN_LEAD)
            repeat(120){camera=ViewLook.approachFollowHeading(camera,heading,.05f,false)}
            assertEquals(heading,camera,.1f)
        }
        assertEquals(179f,ViewLook.approachFollowHeading(179f,-179f,.05f,true),.001f)
    }
    @Test fun chaseLetsTheHullPitchBeforeFollowing(){
        for(direction in listOf(-1f,1f)){
            var pitch=0f
            var camera=0f
            repeat(20){
                pitch+=direction*.5f
                camera=ViewLook.approachFollowPitch(camera,pitch,.05f,true)
            }
            assertEquals(0f,camera,.001f)
            repeat(60){
                pitch+=direction*.5f
                camera=ViewLook.approachFollowPitch(camera,pitch,.05f,true)
            }
            assertTrue(camera*direction>0f)
            assertTrue((pitch-camera)*direction>=ViewLook.CHASE_TURN_LEAD)
            repeat(120){camera=ViewLook.approachFollowPitch(camera,pitch,.05f,false)}
            assertEquals(pitch,camera,.1f)
        }
    }
    @Test fun externalLookOrbitsSymmetrically(){
        val left=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,-52f)
        val right=ViewLook.aftOffset(com.badlogic.gdx.math.Vector3(),10f,52f)
        assertEquals(-left.x,right.x,.0001f)
        assertEquals(left.z,right.z,.0001f)
        assertEquals(10f,left.len(),.0001f)
        assertEquals(10f,right.len(),.0001f)
        assertEquals(1.736482f,left.y,.0001f)
        assertEquals(left.y,right.y,.0001f)
    }
    @Test fun captainEyeBehindViewport(){
        assertTrue(ArkonBridge.EYE_Z<ArkonBridge.WINDOW_Z)
        // Captain is standing on the raised observation deck, not sitting at the old console.
        assertTrue(ArkonBridge.EYE_Y in 3.0f..3.5f)
        assertTrue(ArkonBridge.HULL_EYE_Z in -1.1f..-.85f)
        assertTrue(ArkonBridge.HULL_EYE_Y in 1.8f..2.1f)
        assertTrue(ArkonBridge.throughWindow(com.badlogic.gdx.math.Vector3(0f,0f,1f)))
        assertFalse(ArkonBridge.throughWindow(com.badlogic.gdx.math.Vector3(0f,0f,-1f)))
        assertTrue(ArkonBridge.FOV in 45f..70f)
    }
}

