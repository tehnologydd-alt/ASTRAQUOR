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
    @Test fun externalFramingMovesHullDownWithoutSidewaysDrift(){
        for(yaw in -180..180 step 30){
            val dir=ViewLook.orbitDirection(Vector3(),yaw.toFloat(),10f,0f)
            val target=dir.cpy()
            val up=CameraHorizon().update(dir,.016f,Vector3())
            val right=dir.cpy().crs(up).nor()
            ViewLook.frameBelowCentre(dir,up,46f,1f,false)
            val vertical=target.dot(up)/(target.dot(dir)*tan(46f*PI.toFloat()/360f))
            assertEquals(-.46f,vertical,.0002f)
            assertEquals(0f,target.dot(right),.0002f)
            assertEquals(0f,dir.dot(up),.0002f)
            assertEquals(1f,dir.len(),.0002f)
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
    @Test fun recordedStationaryDirectionKeepsHorizonWhileSimulationRotates(){
        // Direction immediately before and after the 0.1.305 automatic_jump.
        val direction=Vector3(-.6899601f,-.14805901f,.7085433f).nor()
        val expected=Vector3(0f,1f,0f).mulAdd(direction,-direction.y).nor()
        val up=Vector3()
        val horizon=CameraHorizon()
        val running=java.util.concurrent.atomic.AtomicBoolean(true)
        val started=java.util.concurrent.CountDownLatch(1)
        val simulation=Thread{
            val q=com.badlogic.gdx.math.Quaternion().setFromAxis(1f,0f,0f,173f)
            val v=Vector3()
            started.countDown()
            while(running.get())q.transform(v.set(.31f,.86f,-.4f))
        }
        simulation.start()
        try{
            assertTrue(started.await(2,java.util.concurrent.TimeUnit.SECONDS))
            repeat(20000){
                horizon.update(direction,.029f,up)
                assertTrue("stationary horizon flipped at frame "+it,up.dot(expected)>.9999f)
                assertEquals(0f,up.dot(direction),.0001f)
                assertEquals(1f,up.len(),.0001f)
            }
        }finally{
            running.set(false)
            simulation.join(2000)
        }
    }
    @Test fun headingCannotJumpWhenBowPassesPole(){
        val previous=10f
        val next=ViewLook.approachFollowHeading(previous,-170f,.05f,false)
        assertTrue(abs(ViewLook.wrap(next-previous))<=4.51f)
    }
}
