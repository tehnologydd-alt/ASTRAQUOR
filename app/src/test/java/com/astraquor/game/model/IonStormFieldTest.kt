package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class IonStormFieldTest {
    private val system=GalaxyCatalog.systems.first{it.researchSites.any{site->site.kind==ResearchKind.ION_STORM}}
    private val site=system.researchSites.single()
    private val body=site.body
    private fun at(surface:Double)=FlightMotion.Pose(x=body.x+body.radius+surface,y=body.y,z=body.z)
    private fun local(surface:Double)=IonStormField.local(system.researchSites,at(surface))!!

    @Test fun sevenStormsAndThirtyUniqueSites(){
        val all=GalaxyCatalog.systems.flatMap{it.researchSites}
        assertEquals(30,all.size)
        assertEquals(30,all.map{it.systemId}.toSet().size)
        assertEquals(7,all.count{it.kind==ResearchKind.ION_STORM})
        assertNull(IonStormField.local(system.researchSites,at(18_001.0)))
        assertNull(IonStormField.local(all.filter{it.kind!=ResearchKind.ION_STORM},at(6_000.0)))
    }

    @Test fun dischargesAreLocalPeriodicAndStrongerNearCore(){
        val outer=local(IonStormField.OBSERVE_DISTANCE)
        val inner=local(6_000.0)
        assertEquals(0f,outer.shieldStress,.001f)
        assertTrue(inner.strength>outer.strength)
        val farField=IonStormField()
        val nearField=IonStormField()
        val farPulses=List(23){farField.advance(outer,.1f)}.filterNotNull()
        val nearPulses=List(23){nearField.advance(inner,.1f)}.filterNotNull()
        assertEquals(1,farPulses.size)
        assertEquals(1,nearPulses.size)
        assertEquals(0,farPulses.single().shield)
        assertTrue(nearPulses.single().shield>0)
        assertTrue(nearPulses.single().energy>farPulses.single().energy)
        assertTrue(farField.flashing)
        assertTrue(List(75){farField.advance(outer,.1f)}.filterNotNull().size in 2..3)
        assertNull(farField.advance(null,.1f))
        assertFalse(farField.flashing)
        assertNull(farField.advance(outer,.1f))
    }

    @Test fun safeStudyAndDamageAreIndependent(){
        val state=GameState()
        state.sector=system.name
        state.restoreFlight(at(IonStormField.OBSERVE_DISTANCE))
        state.research.discover(system)
        assertFalse(state.canStartManualCruise)
        assertFalse(state.canStartPlanetRoute(body))
        val initialShield=state.shield
        val initialEnergy=state.energy
        repeat(23){state.advanceFlight(.1f)}
        assertTrue(state.energy<initialEnergy)
        assertEquals(initialShield,state.shield)
        assertEquals(0,state.homeCampaign.progress)
        assertTrue(state.study(site))
        assertFalse(state.study(site))
        assertEquals(1,state.homeCampaign.progress)
        assertFalse(state.battle)
        state.restoreFlight(at(6_000.0))
        state.energy=10
        state.shield=5
        val initialHull=state.hp
        val initialArmor=state.armor
        repeat(23){state.advanceFlight(.1f)}
        assertEquals(0,state.energy)
        assertEquals(0,state.shield)
        assertEquals(initialHull,state.hp)
        assertEquals(initialArmor,state.armor)
        assertTrue(state.recovery.shieldDelayRemaining>0f)
        assertFalse(state.battle)
        assertEquals(1,state.homeCampaign.progress)
        state.restoreFlight(at(20_000.0))
        assertNull(state.ionField)
        assertFalse(state.ionDischargeActive)
        state.energy=state.maxEnergy
        assertTrue(state.canStartPlanetRoute(body))
    }
}
