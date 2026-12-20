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
    @Test fun interruptionActivatesDefenseAndLocksUntilCooldown(){
        val s=ready()
        val initial=s.energy
        val shield=s.shield
        assertTrue(s.study(site))
        repeat(50){s.advanceFlight(.1f)}
        s.stopFlight()
        assertFalse(s.relicDecoder.active)
        assertEquals(initial,s.energy)
        assertEquals(0,s.homeCampaign.progress)
        assertTrue(s.relicVisual!!.defense!!.attacking)
        assertFalse(s.study(site))
        repeat(7){s.advanceFlight(.1f)}
        assertEquals(shield-RelicDefense.DAMAGE,s.shield)
        assertTrue(s.relicVisual!!.defense!!.beams.isNotEmpty())
        repeat(75){s.advanceFlight(.1f)}
        assertEquals(shield-5*RelicDefense.DAMAGE,s.shield)
        assertFalse(s.relicVisual!!.defense!!.attacking)
        assertFalse(s.canStudy(site))
        repeat(290){s.advanceFlight(.1f)}
        assertFalse(s.canStudy(site))
        repeat(15){s.advanceFlight(.1f)}
        assertTrue(s.canStudy(site))
        assertTrue(s.study(site))
        s.motion.thrust=25
        s.advanceFlight(.1f)
        assertFalse(s.relicDecoder.active)
        assertTrue(s.relicDefense.locked(site.systemId))
        assertEquals(0,s.homeCampaign.progress)
    }
    @Test fun interruptedOrActiveSaveCannotBypassDefense(){
        val s=ready();assertTrue(s.study(site))
        val saved=s.relicDefense.encode(s.relicDecoder.target?.systemId)
        val loaded=ready();loaded.research.restore(s.research.encode());loaded.relicDefense.restore(saved)
        assertFalse(loaded.relicDecoder.active)
        assertFalse(loaded.study(site))
        assertEquals(0,loaded.homeCampaign.progress)
        s.restoreFlight(at(20_000.0))
        val shield=s.shield
        repeat(90){s.advanceFlight(.1f)}
        assertEquals(shield,s.shield)
        assertTrue(s.relicDefense.locked(site.systemId))
        assertTrue(s.prepareAnomalyTest(site,true))
        assertTrue(s.canStudy(site))
    }
    @Test fun protectionUsesSurfaceDistanceAndTicksOutsideSector(){
        val d=RelicDefense()
        d.trigger(site)
        val b=site.body
        assertTrue(d.inRange(site,TrafficPoint(b.x+b.radius+15_000.0,b.y,b.z)))
        assertFalse(d.inRange(site,TrafficPoint(b.x+b.radius+15_001.0,b.y,b.z)))
        repeat(390){assertFalse(d.advance(.1f,null))}
        assertFalse(d.locked(site.systemId))
    }
}
