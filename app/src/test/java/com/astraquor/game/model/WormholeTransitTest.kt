package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class WormholeTransitTest {
    @Test fun allEightMouthsHaveOneReciprocalPartnerAndSafeExit(){
        assertEquals(4,WormholeNetwork.pairs.size)
        val sites=WormholeNetwork.pairs.flatMap{listOf(it.first,it.second)}
        assertEquals(8,sites.toSet().size)
        for(site in sites){
            val partner=WormholeNetwork.partner(site)!!
            assertNotEquals(site.systemId,partner.systemId)
            assertEquals(site,WormholeNetwork.partner(partner))
            val system=GalaxyCatalog.systems[site.systemId]
            val exit=WormholeNetwork.exitPose(site)
            assertEquals(9_000.0,site.body.surfaceDistance(exit),.01)
            assertTrue(system.bodies.all{it.distance(exit)>it.radius+CelestialApproach.clearance(it)})
            assertEquals(0,exit.speed)
        }
    }

    @Test fun researchThenConfirmThenArriveAndReturnWithoutDuplicatingCrystal(){
        val (source,target)=WormholeNetwork.pairs.first()
        val state=GameState()
        val sourceName=GalaxyCatalog.systems[source.systemId].name
        val targetName=GalaxyCatalog.systems[target.systemId].name
        state.sector=sourceName
        state.restoreFlight(WormholeNetwork.exitPose(source))
        assertFalse(state.startWormhole(source))
        state.research.discover(state.currentSystem)
        assertFalse(state.startWormhole(source))
        assertTrue(state.study(source))
        assertTrue(state.startWormhole(source))
        assertFalse(state.startWormhole(source))
        assertFalse(state.canJumpTo(GalaxyCatalog.neighbours(sourceName).first().name))
        assertFalse(state.canEnterWormhole(target))
        repeat(2000){if(state.wormhole.active)state.advanceFlight(.1f)}
        assertFalse(state.wormhole.active)
        assertEquals(targetName,state.sector)
        assertEquals(9_000.0,target.body.surfaceDistance(state.pose),.01)
        assertEquals(0,state.pose.speed)
        assertTrue(state.research.known(target))
        assertFalse(state.research.complete(target))
        assertEquals(1,state.research.entries.size)
        assertFalse(state.startWormhole(target))
        assertTrue(state.study(target))
        assertTrue(state.startWormhole(target))
        repeat(2000){if(state.wormhole.active)state.advanceFlight(.1f)}
        assertEquals(sourceName,state.sector)
        assertEquals(2,state.research.entries.size)
        assertFalse(state.study(source))
        assertFalse(state.wormhole.active)
    }

    @Test fun stopCancelsBeforeTunnelAndCannotStartFromFarAway(){
        val source=WormholeNetwork.pairs.first().first
        val state=GameState()
        state.sector=GalaxyCatalog.systems[source.systemId].name
        state.research.discover(state.currentSystem)
        state.restoreFlight(WormholeNetwork.exitPose(source))
        assertTrue(state.study(source))
        state.restoreFlight(FlightMotion.Pose())
        assertFalse(state.startWormhole(source))
        state.restoreFlight(WormholeNetwork.exitPose(source))
        assertTrue(state.startWormhole(source))
        state.advanceFlight(.1f)
        state.stopFlight()
        assertFalse(state.wormhole.active)
        assertEquals(0,state.pose.speed)
        assertEquals(source.systemId,state.currentSystem.id)
    }
}
