package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class BlackHoleFieldTest {
    private val system=GalaxyCatalog.systems.first{it.researchSites.any{site->site.kind==ResearchKind.BLACK_HOLE}}
    private val site=system.researchSites.single()
    private val body=site.body
    private fun at(surface:Double,speed:Int=0)=FlightMotion.Pose(x=body.x+body.radius+surface,y=body.y,z=body.z,speed=speed)

    @Test fun fieldIsLocalAndDriftIsBounded(){
        assertNull(BlackHoleField.local(system.researchSites,at(30_001.0)))
        val weak=BlackHoleField.local(system.researchSites,at(25_000.0))!!
        val near=BlackHoleField.local(system.researchSites,at(7_000.0))!!
        assertTrue(near.strength>weak.strength)
        assertTrue(near.speedLimit(FlightProfile.LEGACY)<FlightProfile.LEGACY.forward)
        val stopped=near.drift(at(7_000.0),.1f)
        assertEquals(0.0,stopped.x,.001)
        val moving=near.drift(at(7_000.0,600),.1f)
        assertTrue(moving.x<0.0)
        assertTrue(moving.x>=-11.0)
        val edge=BlackHoleField.local(system.researchSites,at(5_000.5))!!
        assertTrue(edge.drift(at(5_000.5,600),.1f).x>=-.50001)
        val other=GalaxyCatalog.systems.first{it.researchSites.any{site->site.kind==ResearchKind.WORMHOLE}}
        assertNull(BlackHoleField.local(other.researchSites,at(7_000.0)))
    }
    @Test fun stationKeepingAllowsExactlyOneResearchCrystal(){
        val state=GameState()
        state.sector=system.name
        state.restoreFlight(at(9_000.0))
        assertFalse(state.canStartManualCruise)
        val initial=state.pose
        repeat(100){state.advanceFlight(.1f)}
        assertEquals(initial.x,state.pose.x,.001)
        assertEquals(initial.y,state.pose.y,.001)
        assertEquals(initial.z,state.pose.z,.001)
        state.research.discover(system)
        assertEquals(0,state.homeCampaign.progress)
        assertTrue(state.study(site))
        assertFalse(state.study(site))
        assertEquals(1,state.homeCampaign.progress)
        assertFalse(state.wormhole.active)
    }
}
