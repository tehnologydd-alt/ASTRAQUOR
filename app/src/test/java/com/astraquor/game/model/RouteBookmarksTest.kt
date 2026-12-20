package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class RouteBookmarksTest{
    @Test fun bookmarksAreStableUniqueAndRestorable(){
        val routes=RouteBookmarks()
        val station=RouteBookmark.body(AltairSystem.planets.size)
        val ore=RouteBookmark.deposit("Альтаир-7",2)
        assertTrue(routes.add(station))
        assertTrue(routes.add(ore))
        assertFalse(routes.add(station))
        assertFalse(routes.add(RouteBookmark.body(0)))
        val restored=RouteBookmarks()
        restored.restore(routes.encode()+"\ninvalid\nАльтаир-7|DEPOSIT|99")
        assertEquals(listOf(station,ore),restored.all)
        assertTrue(restored.remove(station))
        assertFalse(station in restored)
    }
    @Test fun onlyKnownDepositsCanResolve(){
        val survey=SectorSurvey()
        val ref=RouteBookmark.deposit("Альтаир-7",2)
        assertNull(ref.deposit(survey))
        survey.discover("Альтаир-7",1)
        assertEquals(2,ref.deposit(survey)?.id)
    }
    @Test fun visibleBodiesCanBePickedByTheirOutline(){
        val far=TargetMark(1,100f,100f,25f,30f,1000f,metres=1000)
        val near=far.copy(id=2,metres=500)
        val hidden=near.copy(id=3,metres=100,edge=true)
        val marks=listOf(far,near,hidden)
        assertEquals(2,CelestialNavigation.hit(marks,110f,105f,0f)?.id)
        assertNull(CelestialNavigation.hit(marks,140f,140f,0f))
        assertNull(CelestialNavigation.hit(listOf(hidden),100f,100f,0f))
    }
    @Test fun scannerSphereFollowsShipAndKeepsWorldRange(){
        val centre=TrafficPoint(1270.0,300.0,-5100.0)
        for(resolution in 1..3){
            val range=TacticalSectorMap.identificationRange(resolution)
            for(plane in 0..2){
                val circle=TacticalSectorMap.scannerCircle(centre,range,plane)
                assertEquals(65,circle.size)
                for(point in circle)assertEquals(range,point.distance(centre),0.0001)
                assertEquals(0.0,circle.first().distance(circle.last()),0.0001)
            }
        }
    }
}
