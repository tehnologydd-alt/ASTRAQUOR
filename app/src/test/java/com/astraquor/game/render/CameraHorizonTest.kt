package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class CameraHorizonTest {
    @Test fun sideOrbitWithPitchedHullKeepsScreenLevel(){
        val horizon=CameraHorizon()
        val out=Vector3()
        for(pitch in -60..60 step 5){
            for(yaw in -180..180 step 15){
                val direction=ViewLook.orbitDirection(Vector3(),yaw.toFloat(),10f,3f)
                ViewLook.followFrame(0f,pitch.toFloat()).transform(direction)
                if(abs(direction.y)>.9f)continue
                horizon.reset()
                horizon.update(direction,.016f,out)
                val expected=Vector3.Y.cpy().mulAdd(direction,-direction.y).nor()
                assertTrue(out.dot(expected)>.9999f)
                assertEquals(0f,out.dot(direction),.0001f)
                assertEquals(1f,out.len(),.0001f)
            }
        }
    }
    @Test fun crossingVerticalNeverFlipsUpBetweenFrames(){
        val horizon=CameraHorizon()
        val up=Vector3()
        val prev=Vector3()
        var direction=Vector3()
        for(degrees in 65..115){
            val a=degrees*PI/180.0
            direction=Vector3(0f,sin(a).toFloat(),cos(a).toFloat())
            horizon.update(direction,.016f,up)
            if(degrees>65)assertTrue("at pitch "+degrees,prev.dot(up)>.98f)
            assertEquals(0f,up.dot(direction),.0002f)
            assertEquals(1f,up.len(),.0002f)
            prev.set(up)
        }
        repeat(220){
            horizon.update(direction,.016f,up)
            assertTrue(prev.dot(up)>.98f)
            prev.set(up)
        }
        val expected=Vector3.Y.cpy().mulAdd(direction,-direction.y).nor()
        assertTrue(up.dot(expected)>.999f)
    }
    @Test fun headingCannotJumpWhenBowPassesPole(){
        val previous=10f
        val next=ViewLook.approachFollowHeading(previous,-170f,.05f,false)
        assertTrue(abs(ViewLook.wrap(next-previous))<=4.51f)
    }
}
