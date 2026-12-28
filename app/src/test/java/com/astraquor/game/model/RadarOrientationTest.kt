package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class RadarOrientationTest{
    @Test fun contactsFollowBowAtAllHeadingsAndAttitudes(){
        for(heading in listOf(0f,90f,180f,270f,285f))for(pitch in listOf(0f,35f,-40f,90f))for(roll in listOf(0f,10f,-20f)){
            val q=FlightAttitude.rotation(heading,pitch,roll)
            val pose=FlightMotion.Pose(q.x,q.y,q.z,q.w,heading=heading.toInt())
            val frame=ShipRadar.Frame(pose,20_000.0)
            fun contact(x:Float,y:Float,z:Float):ShipRadar.Blip{
                val world=q.transform(Vector3(x,y,z))
                return frame.project(world.x.toDouble(),world.y.toDouble(),world.z.toDouble())!!
            }
            val bow=contact(0f,0f,10_000f)
            assertEquals(0f,bow.x,.0001f);assertEquals(-.5f,bow.y,.0001f)
            val stern=contact(0f,0f,-10_000f)
            assertEquals(0f,stern.x,.0001f);assertEquals(.5f,stern.y,.0001f)
            val right=contact(-10_000f,0f,0f)
            assertEquals(.5f,right.x,.0001f);assertEquals(0f,right.y,.0001f)
            val left=contact(10_000f,0f,0f)
            assertEquals(-.5f,left.x,.0001f);assertEquals(0f,left.y,.0001f)
        }
    }
    @Test fun detectionStillUsesSpatialRange(){
        val frame=ShipRadar.Frame(FlightMotion.Pose(),20_000.0)
        assertNull(frame.project(0.0,21_000.0,0.0))
        assertNull(frame.project(Double.NaN,0.0,0.0))
        assertNotNull(frame.project(0.0,10_000.0,10_000.0))
    }
}
