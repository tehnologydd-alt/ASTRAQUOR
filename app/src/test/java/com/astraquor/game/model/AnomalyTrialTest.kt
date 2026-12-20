package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class AnomalyTrialTest {
    @Test fun directTestArrivalOnlyInTestMode(){
        val s=GameState()
        val all=GalaxyCatalog.systems.flatMap{it.researchSites}
        val originalSector=s.sector
        val originalPose=s.pose
        assertFalse(s.prepareAnomalyTest(all.first(),false))
        assertEquals(originalSector,s.sector)
        assertEquals(originalPose,s.pose)
        assertEquals(0,s.research.signatures)
        for(site in all){
            assertTrue(s.prepareAnomalyTest(site,true))
            assertEquals(GalaxyCatalog.systems[site.systemId].name,s.sector)
            val expected=if(site.kind==ResearchKind.ION_STORM)IonStormField.OBSERVE_DISTANCE else 9000.0
            assertEquals(expected,site.body.surfaceDistance(s.pose),.001)
            assertEquals(0,s.pose.speed)
            assertEquals(0,s.motion.thrust)
            assertTrue(s.knownBody(site.body))
            assertTrue(s.canStudy(site))
            assertTrue(s.external)
        }
        assertEquals(30,s.research.signatures)
        assertEquals(0,s.homeCampaign.progress)
    }
    @Test fun visitsPreserveOtherCrystalsAndRepeatResetsOnlyOne(){
        val s=GameState()
        val sites=GalaxyCatalog.systems.flatMap{it.researchSites}.filter{it.kind==ResearchKind.BLACK_HOLE}.take(2)
        for(site in sites){
            assertTrue(s.prepareAnomalyTest(site,true))
            assertTrue(s.study(site))
        }
        assertEquals(2,s.homeCampaign.progress)
        assertTrue(s.prepareAnomalyTest(sites[0],true))
        assertFalse(s.canStudy(sites[0]))
        assertTrue(s.prepareAnomalyTest(sites[0],true,true))
        assertTrue(s.canStudy(sites[0]))
        assertTrue(s.research.complete(sites[1]))
        assertEquals(1,s.homeCampaign.progress)
        assertTrue(s.study(sites[0]))
        assertEquals(2,s.homeCampaign.progress)
    }
}
