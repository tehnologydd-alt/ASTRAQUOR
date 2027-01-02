package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CampaignDecisionTest {
    @Test fun canSelectEitherSideOrStayNeutral(){
        val war=FalseWarCampaign()
        war.restore("true;decision;Персей;2;3;false")
        assertTrue(war.current.choices[1].text.contains("Таргоны"))
        assertTrue(war.current.choices[3].text.contains("Элиоры"))
        assertTrue(war.choose(3))
        assertEquals("sideB",war.nodeId)
        assertTrue(war.completed)
        val restored=FalseWarCampaign()
        restored.restore(war.encode())
        assertEquals("sideB",restored.nodeId)
        assertEquals(40000,restored.settle(FactionDiplomacy()))
        assertEquals(0,restored.settle(FactionDiplomacy()))
        war.restore("true;decision;Персей;2;3;false")
        assertTrue(war.choose(2))
        assertEquals("neutral",war.nodeId)
    }
    @Test fun hunterProtectionRequiresEligibleFactionAndSurvivesReload(){
        val hunt=HuntCampaign()
        hunt.unlock()
        assertTrue(hunt.choose(0))
        assertTrue(hunt.choose(2))
        val origin=GalaxyCatalog.systems.first().name
        hunt.prepareProtection(origin){null}
        assertEquals("",hunt.protectionSector)
        hunt.prepareProtection(origin){if(it.stationFaction==HuntCampaign.PURSUER_FACTION)80 else -40}
        assertEquals("",hunt.protectionSector)
        hunt.prepareProtection(origin){if(it.stationFaction==2)10 else if(it.stationFaction==0)0 else null}
        val target=hunt.protectionSector
        assertTrue(target.isNotEmpty())
        assertEquals(2,GalaxyCatalog.get(target).stationFaction)
        assertFalse(hunt.acceptProtection(target,false))
        val restored=HuntCampaign()
        restored.restore(hunt.encode())
        assertEquals(target,restored.protectionSector)
        restored.prepareProtection(origin){if(it.stationFaction==0)0 else null}
        assertEquals(0,GalaxyCatalog.get(restored.protectionSector).stationFaction)
        assertTrue(restored.abandonProtection())
        assertEquals("refuse",restored.nodeId)
        assertFalse(restored.acceptProtection(target,true))
    }
    @Test fun rejectingInvestigationDoesNotPretendEvidenceWasFound(){
        val war=FalseWarCampaign()
        war.unlock(GalaxyCatalog.systems.first().name,FactionDiplomacy())
        assertTrue(war.choose(1))
        assertEquals("neutralEarly",war.nodeId)
        assertTrue(war.completed)
        assertEquals(0,war.settle(FactionDiplomacy()))
    }
    @Test fun decisionMilestonesAreNotAwardedTwiceAfterReload(){
        val d=PlayerDiplomacy()
        assertEquals(2,d.milestone(2,"war-side",2))
        val r=PlayerDiplomacy()
        assertTrue(r.restore(d.encode()))
        assertEquals(0,r.milestone(2,"war-side",2))
        assertEquals(2,r.reputation(2))
    }
}
