package com.astraquor.game.model

import org.junit.Test
import org.junit.Assert.*

class HomeCampaignTest{
    @Test fun oneFragmentForEachOfThirtySites(){
        val ledger=ResearchLedger()
        val mission=HomeCampaign(ledger)
        val systems=GalaxyCatalog.systems.filter{it.researchSites.isNotEmpty()}
        assertEquals(30,systems.size)
        assertEquals(30,systems.sumOf{it.researchSites.size})
        assertEquals(0,mission.progress)
        assertEquals(30,mission.coordinateRows().sumOf{row->row.count{it=='•'}})
        assertFalse(mission.reconstruct())
        for((index,system) in systems.reversed().withIndex()){
            val site=system.researchSites.single()
            assertFalse(ledger.finish(site))
            ledger.discover(system)
            assertTrue(ledger.finish(site))
            assertFalse(ledger.finish(site))
            assertEquals(index+1,mission.progress)
            assertEquals(29-index,mission.coordinateRows().sumOf{row->row.count{it=='•'}})
            if(index<29)assertFalse(mission.reconstruct())
        }
        assertEquals((1..30).toSet(),systems.map{mission.fragmentNumber(it.researchSites.single())}.toSet())
        assertTrue(mission.ready)
        assertTrue(mission.reconstruct())
        assertTrue(mission.completed)
        assertFalse(mission.reconstruct())
        val restored=ResearchLedger().apply{restore(ledger.encode())}
        val resumed=HomeCampaign(restored)
        assertEquals(30,resumed.progress)
        assertTrue(resumed.ready)
        resumed.restore(true)
        assertTrue(resumed.completed)
        assertEquals(mission.coordinateRows(),resumed.coordinateRows())
        restored.reset();resumed.reset()
        assertFalse(resumed.completed)
        assertEquals(0,resumed.progress)
        resumed.restore(true)
        assertFalse(resumed.completed)
    }
    @Test fun previousSurveyProgressCarriesOver(){
        val old=ResearchLedger()
        val system=GalaxyCatalog.systems.first{it.researchSites.isNotEmpty()}
        old.discover(system)
        old.finish(system.researchSites.single())
        val ledger=ResearchLedger().apply{restore(old.encode())}
        val mission=HomeCampaign(ledger)
        mission.restore(false)
        assertEquals(1,mission.progress)
        assertFalse(mission.ready)
        assertFalse(mission.completed)
        assertEquals(29,mission.coordinateRows().sumOf{row->row.count{it=='•'}})
    }
}
