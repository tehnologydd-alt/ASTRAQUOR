package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CampaignReadinessTest{
    @Test fun missionOrderAndEquipmentRequirements(){
        assertEquals(listOf(1,2,6,5,4,3),CampaignReadiness.order)
        assertTrue(CampaignReadiness.missing(1,25,70,40,4,2).isEmpty())
        assertFalse(CampaignReadiness.missing(2,40,90,75,4,2).isEmpty())
        assertFalse(CampaignReadiness.missing(6,80,30,90,9,8).isEmpty())
        assertFalse(CampaignReadiness.missing(6,50,90,80,8,2).isEmpty())
        assertTrue(CampaignReadiness.missing(6,50,90,80,8,4).isEmpty())
    }
    @Test fun unstartedMissionsAreLockedAndStartedAreRetained(){
        val s=GameState();s.initializePrologue()
        assertNotNull(s.campaignBlock(1))
        assertNotNull(s.campaignBlock(2))
        assertNotNull(s.campaignBlock(6))
        assertNotNull(s.campaignBlock(5))
        assertNotNull(s.campaignBlock(4))
        assertNotNull(s.campaignBlock(3))
        s.prologue.restore("MINE:0")
        assertNull("Starter M7 must be capable of receiving the rescue signal",s.campaignBlock(1))
        s.storyCampaign.restore("protect")
        s.hp=1;s.armor=0
        assertNull(s.campaignBlock(1))
        assertNotNull(s.campaignBlock(2))
        s.convoyCampaign.restore("search")
        assertNull(s.campaignBlock(2))
        s.huntCampaign.unlock()
        assertNotNull(s.campaignBlock(6))
        s.huntCampaign.restore("true;refuse")
        assertNull(s.campaignBlock(6))
        assertFalse(s.acknowledgeHuntWhenReady())
    }
    @Test fun storyTabsAreRevealedByContactNotByFutureNames(){
        val s=GameState();s.initializePrologue()
        assertEquals(listOf(0),(0..6).filter{s.campaignVisible(it)})
        s.revealReadyCampaigns()
        assertFalse(s.campaignVisible(2))
        assertFalse(s.campaignVisible(3))
        s.storyCampaign.restore("protect")
        assertTrue(s.campaignVisible(1))
        assertTrue(s.convoyCampaign.offer())
        assertFalse(s.convoyCampaign.offer())
        assertTrue(s.campaignVisible(2))
        val restored=ConvoyCampaign()
        restored.restore(s.convoyCampaign.nodeId)
        assertTrue(restored.offered)
        assertEquals(ConvoyCampaign.nodes.getValue("start"),restored.current)
        s.hp=1;s.armor=0
        assertTrue(s.campaignVisible(2))
        assertTrue(MissionTracking.campaign(2) in s.activeMissionTrackingKeys())
        assertFalse(s.campaignVisible(6))
        s.huntCampaign.unlock()
        assertTrue(s.campaignVisible(6))
    }
    @Test fun completedLaterChapterDoesNotRevealFinalMissionOutOfOrder(){
        val s=GameState()
        s.falseWarCampaign.restore("true;peace;Персей;0;1;true")
        s.revealReadyCampaigns()
        assertEquals(1,s.nextStoryCampaign()?:-1)
        assertFalse(s.earthCampaignOffered)
        assertFalse(s.deadCampaign.available)
        assertFalse(s.convoyCampaign.offered)
    }
    @Test fun checklistUsesTheSameThresholdsAndNarrativeOrder(){
        val checks=CampaignReadiness.checks(2,39,100,75,6,1)
        assertEquals(5,checks.size)
        assertEquals(listOf(CampaignReadiness.Metric.RATING,CampaignReadiness.Metric.FIGHTERS),checks.filterNot{it.met}.map{it.metric})
        assertEquals(CampaignReadiness.missing(2,39,100,75,6,1),checks.filterNot{it.met}.map{it.label})
        assertEquals(6,CampaignReadiness.next{it in listOf(1,2)})
        assertNull(CampaignReadiness.next{true})
        assertEquals(3,CampaignReadiness.checks(5,40,80,65,0,0).size)
    }
}
