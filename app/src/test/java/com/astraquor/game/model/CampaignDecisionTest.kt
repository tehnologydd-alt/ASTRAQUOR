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
    @Test fun decisionMilestonesAreNotAwardedTwiceAfterReload(){
        val d=PlayerDiplomacy()
        assertEquals(2,d.milestone(2,"war-side",2))
        val r=PlayerDiplomacy()
        assertTrue(r.restore(d.encode()))
        assertEquals(0,r.milestone(2,"war-side",2))
        assertEquals(2,r.reputation(2))
    }
}
