package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class RelicDecoderTest{
    private val system=GalaxyCatalog.systems.first{it.researchSites.any{site->site.kind==ResearchKind.RELIC}}
    private val site=system.researchSites.single()
    private fun at(distance:Double)=FlightMotion.Pose(x=site.body.x+site.body.radius+distance,y=site.body.y,z=site.body.z)
    private fun ready()=GameState().apply{sector=system.name;research.discover(system);restoreFlight(at(8500.0))}
    @Test fun sevenRelicsRetainTheirPersistentIds(){
        val all=GalaxyCatalog.systems.flatMap{it.researchSites}
        assertEquals(7,all.count{it.kind==ResearchKind.RELIC})
        assertEquals(30,all.map{it.systemId}.distinct().size)
    }
    @Test fun decodeForTwelveSecondsThenAwardOneCrystal(){
        val s=ready()
        val initial=s.energy
        assertTrue(s.study(site))
        assertTrue(s.relicDecoder.active)
        assertTrue(s.relicVisual!!.decoding)
        assertFalse(s.study(site))
        repeat(100){s.advanceFlight(.1f)}
        assertTrue(s.relicDecoder.active)
        assertEquals(0,s.homeCampaign.progress)
        assertEquals(initial,s.energy)
        repeat(25){s.advanceFlight(.1f)}
        assertFalse(s.relicDecoder.active)
        assertTrue(s.relicVisual!!.recovered)
        assertEquals(initial-ResearchSite.STUDY_ENERGY,s.energy)
        assertEquals(1,s.homeCampaign.progress)
        assertFalse(s.study(site))
        repeat(130){s.advanceFlight(.1f)}
        assertEquals(1,s.homeCampaign.progress)
        val loaded=ready()
        loaded.research.restore(s.research.encode())
        assertFalse(loaded.study(site))
        assertEquals(1,loaded.homeCampaign.progress)
    }
    @Test fun cancelOrMoveOrReloadDoesNotGiveReward(){
        val s=ready()
        val initial=s.energy
        assertTrue(s.study(site))
        repeat(50){s.advanceFlight(.1f)}
        s.stopFlight()
        assertFalse(s.relicDecoder.active)
        assertEquals(initial,s.energy)
        assertEquals(0,s.homeCampaign.progress)
        assertTrue(s.study(site))
        s.motion.thrust=25
        s.advanceFlight(.1f)
        assertFalse(s.relicDecoder.active)
        assertEquals(0,s.homeCampaign.progress)
        s.restoreFlight(at(13_000.0))
        assertFalse(s.study(site))
        s.restoreFlight(at(8000.0))
        assertTrue(s.study(site))
        val loaded=ready()
        loaded.research.restore(s.research.encode())
        assertFalse(loaded.relicDecoder.active)
        assertEquals(0,loaded.homeCampaign.progress)
        assertTrue(loaded.study(site))
    }
}
