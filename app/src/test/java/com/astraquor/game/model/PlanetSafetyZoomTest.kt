package com.astraquor.game.model

import com.astraquor.game.render.ViewLook
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class PlanetSafetyZoomTest{
    private val planet=AltairSystem.Body("Планета",0.0,0.0,100_000.0,30_000.0)
    private val p=FlightProfile.LEGACY
    @Test fun sweptPlanetBoundaryIsTwentyKilometresAndAllowsLeaving(){
        val outside=FlightMotion.Pose(z=40_000.0)
        val inside=outside.copy(z=60_000.0)
        val hit=CelestialApproach.firstIntersection(outside,inside,listOf(planet))!!
        assertEquals(.5,hit.fraction,.000001)
        assertEquals(20_000.0,CelestialApproach.clearance(planet),0.0)
        assertNull(CelestialApproach.firstIntersection(inside,outside,listOf(planet)))
        val tangent=outside.copy(x=60_000.0)
        assertNull(CelestialApproach.approachLimit(tangent,p,listOf(planet)))
        assertNull(CelestialApproach.approachLimit(inside,p,listOf(planet),true))
    }
    @Test fun accelerationIsLimitedAndApproachStopsAtBoundary(){
        val m=FlightMotion()
        m.profile=p
        var pose=m.stationPose(FlightMotion.Pose(z=45_000.0,speed=900))
        m.thrust=100
        var brakingSeen=false
        repeat(1000){
            val limit=CelestialApproach.approachLimit(pose,m.profile,listOf(planet))
            if(limit!=null&&limit.speed<pose.speed)brakingSeen=true
            if(limit?.speed==0f&&abs(pose.speed)<=1)m.stop()
            val next=m.advance(.1f,speedLimit=limit?.speed?:Float.POSITIVE_INFINITY)
            val hit=CelestialApproach.firstIntersection(pose,next,listOf(planet))
            if(hit!=null){
                val f=(hit.fraction-.0001).coerceAtLeast(0.0)
                pose=m.restoreStopped(next.copy(z=pose.z+(next.z-pose.z)*f))
            }else pose=next
            assertTrue(planet.surfaceDistance(pose)>=19_999.999)
        }
        assertTrue(brakingSeen)
        assertEquals(0,pose.speed)
        assertTrue(planet.surfaceDistance(pose) in 20_000.0..20_010.0)
    }
    @Test fun planetaryAutopilotStopsAtTwentyNotTwentyOnePointFive(){
        val m=FlightMotion()
        m.profile=p
        var pose=m.restoreStopped(FlightMotion.Pose(z=45_000.0))
        val route=PlanetRoute()
        assertTrue(route.start(planet,pose,m))
        repeat(1500){
            if(route.active)route.command("Альтаир-7",pose,m,emptyList(),false,true,p,false)
            val limit=CelestialApproach.approachLimit(pose,m.profile,listOf(planet))
            pose=m.advance(.1f,speedLimit=limit?.speed?:Float.POSITIVE_INFINITY)
            assertTrue(planet.surfaceDistance(pose)>=20_000.0)
        }
        assertEquals("ПРИБЫТИЕ",route.status)
        assertEquals(0,pose.speed)
        assertTrue(planet.surfaceDistance(pose) in 20_000.0..20_070.0)
    }
    @Test fun anomAndStationApproachesAreNotMadeTwentyKm(){
        for(system in GalaxyCatalog.systems)for(site in system.researchSites){
            assertEquals(ResearchSite.SAFE_CLEARANCE,CelestialApproach.clearance(site.body),0.0)
            assertFalse(CelestialApproach.isPlanetEnvelope(site.body))
        }
        assertEquals(500.0,CelestialApproach.clearance(AltairSystem.stations.first()),0.0)
    }
    @Test fun zoomUsesSharedOpticalMagnification(){
        val base=46f
        assertEquals(base,ViewLook.opticalFov(base,1f),.0001f)
        for(zoom in listOf(.45f,.7f,1.3f,1.65f)){
            val fov=ViewLook.opticalFov(base,zoom)
            val ratio=tan(base*Math.PI/360.0)/tan(fov*Math.PI/360.0)
            assertEquals(zoom.toDouble(),ratio,.00001)
        }
    }
}
