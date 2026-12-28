package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ScoutDroneTest {
    private val system=GalaxyCatalog.systems.first()
    private fun launch(d:ScoutDrone,count:Int=4)=d.start(system.name,FlightMotion.Pose(),110f,emptyList(),system,count)
    @Test fun completesSurveyAndReturns(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertEquals(4,d.airborne)
        assertFalse(launch(d))
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
        assertNull(d.snapshot())
    }
    @Test fun recallDoesNotScan(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        repeat(30){d.advance(.1f,system.name)}
        d.recall()
        repeat(100){assertFalse(d.advance(.1f,system.name))}
        assertFalse(d.active)
    }
    @Test fun sectorChangeCancelsSortie(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertFalse(d.advance(.1f,"other"))
        assertFalse(d.active)
    }
    @Test fun singleRemainingScoutCanLaunch(){
        val d=ScoutDrone()
        for(i in 1..3)d.integrity.damage(i,d.integrity.maxHull)
        assertTrue(launch(d))
        assertEquals(1,d.airborne)
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
    }
    @Test fun survivingScoutsCompleteLostRoute(){
        val d=ScoutDrone()
        assertTrue(launch(d))
        assertTrue(d.damage(0,d.integrity.maxHull))
        assertEquals(3,d.airborne)
        var scans=0
        repeat(30000){if(d.active&&d.advance(.1f,system.name))scans+=d.reports.size}
        assertTrue(scans>=system.bodies.size)
        assertFalse(d.active)
    }
    @Test fun allScoutsHaveIndependentTracks(){
        val d=ScoutDrone();assertTrue(launch(d))
        assertEquals(setOf(0,1,2,3),d.tracks(FlightMotion.Pose()).map{it.id}.toSet())
    }
    @Test fun radarCourseMatchesHeadingUp(){
        val frame=ShipRadar.Frame(FlightMotion.Pose(),20000.0)
        assertEquals(0f,frame.course(TrafficPoint(0.0,0.0,1.0),0f,0f),.01f)
        assertEquals(180f,kotlin.math.abs(frame.course(TrafficPoint(0.0,0.0,-1.0),0f,0f)),.01f)
        assertEquals(90f,frame.course(TrafficPoint(-1.0,0.0,0.0),0f,0f),.01f)
    }
    @Test fun largeExplosionRetainsHullUntilSingleBurst(){
        val fx=ShipExplosion(1,0.0,0.0,0.0,400f,0f,0f,energyBurst=true)
        assertTrue(fx.retainHull);assertTrue(fx.crossesBurst(fx.collapseTime))
        assertFalse(fx.copy(age=fx.collapseTime).retainHull)
        assertFalse(fx.copy(age=fx.collapseTime).crossesBurst(fx.duration))
        assertTrue(fx.waveRadius>fx.copy(lengthMetres=200f).waveRadius)
    }
    @Test fun combatDoesNotRecallOrBlockReconnaissance(){
        val s=GameState()
        assertTrue(launch(s.scout))
        assertTrue(s.canLaunchFighters(FighterWing.Kind.values().first()))
        s.beginBattle()
        assertTrue(s.battle)
        repeat(10){s.advanceScout(.1f)}
        assertEquals(4,s.scout.airborne)
        assertEquals(ScoutDrone.Phase.OUTBOUND,s.scout.phase)
    }
    @Test fun scoutsCanLandWhileCarrierMoves(){
        val d=ScoutDrone()
        assertTrue(launch(d,1))
        repeat(30){d.advance(.1f,system.name)}
        d.recall()
        repeat(400){tick->
            d.updateCarrier(FlightMotion.Pose(z=tick*10.0,speed=100))
            d.advance(.1f,system.name)
        }
        assertFalse(d.active)
    }
    @Test fun energyLimitedLaunch(){
        val d=ScoutDrone()
        assertTrue(launch(d,2))
        assertEquals(2,d.airborne)
    }
}
