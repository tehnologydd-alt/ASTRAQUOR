package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CelestialScaleTest {
    @Test fun expandedCelestialBodiesHaveSharedPhysicalDimensions(){
        val p=AltairSystem.planets
        assertEquals(listOf(300_000.0,30_000.0,90_000.0,17_000.0,150_000.0,60_000.0,14_000.0),
            p.map{it.radius*2})
        assertEquals(AltairSystem.STAR_DISTANCE,p.first().centreDistance,.01)
        for(body in p.drop(1))assertEquals(AltairSystem.PLANET_DISTANCE,body.centreDistance,.01)
        assertTrue(AltairSystem.overviewRadius>p.first().centreDistance+p.first().radius)
        assertEquals(listOf(3000.0,2000.0,2500.0,3500.0),AltairSystem.stations.map{it.radius})
    }
    @Test fun celestialSafetyEnvelopesDoNotIntersectEachOtherOrLocalTraffic(){
        val p=AltairSystem.planets
        for((i,a) in p.withIndex()){
            assertTrue(a.centreDistance-a.radius-CelestialApproach.PLANET_CLEARANCE>100_000.0)
            val centre=FlightMotion.Pose(x=a.x,y=a.y,z=a.z)
            for(b in p.drop(i+1))
                assertTrue(a.name+" / "+b.name,b.distance(centre)>a.radius+b.radius+2*CelestialApproach.PLANET_CLEARANCE)
            for(station in AltairSystem.stations)
                assertTrue(station.distance(centre)>a.radius+station.radius+CelestialApproach.PLANET_CLEARANCE)
        }
    }
    @Test fun allCelestialBodiesUseFixedTwentyKilometreSurfaceLimit(){
        for(body in AltairSystem.planets){
            assertEquals(20_000.0,CelestialApproach.clearance(body),0.0)
            fun at(clearance:Double)=FlightMotion.Pose(x=body.x,y=body.y+body.radius+clearance,z=body.z)
            val outside=at(21_000.0);val inside=at(19_000.0)
            assertNull(CelestialApproach.danger(outside))
            assertEquals(19_000.0,CelestialApproach.danger(inside)!!.distance,.01)
            assertEquals(20_000.0,AltairSystem.navigationDistance(body,at(20_000.0)),.01)
            val hit=CelestialApproach.firstIntersection(outside,inside)!!
            assertEquals(body,hit.body);assertEquals(.5,hit.fraction,.00001)
            assertNull(CelestialApproach.firstIntersection(inside,outside))
        }
    }
    @Test fun navigationBookmarksReadDistanceToNewSurface(){
        val body=AltairSystem.planets[4]
        val pose=FlightMotion.Pose(x=body.x,y=body.y+body.radius+32_000.0,z=body.z)
        assertEquals(32_000.0,RouteBookmark.body(4).distance(pose,SectorSurvey())!!,.01)
        assertTrue(PlanetRoute().canStart(body,pose))
        val near=pose.copy(y=body.y+body.radius+20_000.0)
        assertFalse(PlanetRoute().canStart(body,near))
    }
}
