package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class TacticalSectorMapTest{
    private val origin=TrafficPoint(0.0,0.0,0.0)
    @Test fun playerIconPointsAlongTheRealBowOnBothMaps(){
        for(heading in listOf(0f,45f,90f,135f,180f,225f,270f,315f))
            for(pitch in listOf(-40f,0f,35f))for(roll in listOf(-25f,0f,20f)){
                val q=FlightAttitude.rotation(heading,pitch,roll)
                val pose=FlightMotion.Pose(q.x,q.y,q.z,q.w,heading=heading.toInt())
                val bow=TacticalSectorMap.playerBow(pose)
                val angle=TacticalSectorMap.courseAngle(bow)
                assertEquals(0f,FlightAttitude.wrap(angle+heading),.001f)
                for(azimuth in listOf(0.0,25.0,90.0,180.0))for(tilt in listOf(0.0,46.0)){
                    val route=TacticalSectorMap.project(origin+bow*1000.0,origin,azimuth,tilt)
                    val actual=Math.toRadians(TacticalSectorMap.courseAngle(bow,azimuth,tilt).toDouble())
                    val length=kotlin.math.hypot(route.x,route.y)
                    if(length>.1){
                        assertEquals(route.x/length,kotlin.math.sin(actual),.00001)
                        assertEquals(route.y/length,-kotlin.math.cos(actual),.00001)
                    }
                }
            }
        val q=FlightAttitude.rotation(110f,90f,0f)
        val p=FlightMotion.Pose(q.x,q.y,q.z,q.w,heading=110)
        assertEquals(-110f,TacticalSectorMap.courseAngle(TacticalSectorMap.playerBow(p),
            fallback=TacticalSectorMap.compassBow(110.0)),.001f)
    }
    @Test fun tacticalProjectionIgnoresAltitude(){
        val a=TacticalSectorMap.project(TrafficPoint(300.0,500.0,200.0),origin,0.0,0.0)
        assertEquals(300.0,a.x,.001)
        assertEquals(-200.0,a.y,.001)
    }
    @Test fun spatialProjectionPreservesAltitudeAndAzimuth(){
        val a=TacticalSectorMap.project(TrafficPoint(0.0,1000.0,0.0),origin,0.0,30.0)
        assertEquals(-500.0,a.y,.001)
        val b=TacticalSectorMap.project(TrafficPoint(0.0,0.0,1000.0),origin,90.0,0.0)
        assertEquals(-1000.0,b.x,.001)
        assertEquals(0.0,b.y,.001)
    }
    @Test fun centreIsWorldPosition(){
        val p=TrafficPoint(123.0,-50.0,90.0)
        val q=TacticalSectorMap.project(p,p,22.0,46.0)
        assertEquals(0.0,q.x,.001)
        assertEquals(0.0,q.y,.001)
    }
    @Test fun independentLayersDoNotRemovePlayer(){
        assertTrue(TacticalSectorMap.visible(MapKind.PLAYER,MapRelation.ALLIED,emptySet()))
        assertTrue(TacticalSectorMap.visible(MapKind.SHIPYARD,null,setOf(MapLayer.ECONOMY)))
        assertFalse(TacticalSectorMap.visible(MapKind.DEPOSIT,null,setOf(MapLayer.FLEET)))
        assertTrue(TacticalSectorMap.visible(MapKind.UNKNOWN,MapRelation.UNKNOWN,setOf(MapLayer.TACTICS)))
        assertFalse(TacticalSectorMap.visible(MapKind.UNKNOWN,MapRelation.UNKNOWN,setOf(MapLayer.FLEET)))
        assertTrue(TacticalSectorMap.visible(MapKind.MILITARY,MapRelation.HOSTILE,setOf(MapLayer.TACTICS)))
        assertFalse(TacticalSectorMap.visible(MapKind.MILITARY,MapRelation.HOSTILE,setOf(MapLayer.FLEET)))
    }
    @Test fun sensorThresholdChangesWithScanner(){
        assertFalse(TacticalSectorMap.identified(25_000.0,1))
        assertTrue(TacticalSectorMap.identified(25_000.0,2))
        assertFalse(TacticalSectorMap.identified(55_000.0,3))
        assertTrue(TacticalSectorMap.identified(50_000.0,3))
    }
}
