package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ResourceSelectionTest{
    @Test fun clearingSelectedAsteroidStopsItsRouteButKeepsSurveyAndBookmark(){
        val s=GameState()
        s.survey.discover(s.sector,1)
        val ore=s.survey.known(s.sector).first()
        val ref=RouteBookmark.deposit(s.sector,ore.id)
        val remaining=ore.remaining.copyOf()
        assertTrue(s.markResourceTarget(ore.id))
        assertTrue(s.toggleBookmark(ref))
        assertTrue(s.startAutopilot())
        assertTrue(s.autopilot.active)
        assertTrue(s.clearResourceSelection())
        assertNull(s.navigationContact)
        assertFalse(s.autopilot.active)
        assertEquals(ResourceAutopilot.Phase.OFF,s.autopilot.phase)
        assertEquals(0,s.motion.thrust)
        assertTrue(ref in s.routeBookmarks)
        assertEquals(ore,s.survey.known(s.sector).first{it.id==ore.id})
        assertArrayEquals(remaining,ore.remaining)
        assertFalse(s.clearResourceSelection())
        assertTrue(s.markResourceTarget(ore.id))
        assertEquals(ore.id,s.navigationContact?.id)
    }
    @Test fun clearingOldOreMarkerDoesNotStopLiveShipRoute(){
        val s=GameState()
        // Populate live contacts through the same tick as the game.
        s.advanceTraffic(0.1f)
        s.survey.discover(s.sector,1)
        assertTrue(s.markResourceTarget(s.survey.known(s.sector).first().id))
        val ship=s.trafficContacts.first{it.hullFraction>0f}
        assertTrue(s.startShipRoute(ship.id))
        s.motion.thrust=37
        assertTrue(s.clearResourceSelection())
        assertTrue(s.shipApproach.active)
        assertEquals(ship.id,s.shipApproach.targetId)
        assertEquals(37,s.motion.thrust)
    }
}
