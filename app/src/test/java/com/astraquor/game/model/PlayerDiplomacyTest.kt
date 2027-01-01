package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PlayerDiplomacyTest {
    @Test fun thresholdsAndIndependentRelations(){
        val d=PlayerDiplomacy()
        val cases=mapOf(-100 to PlayerStanding.ENEMY,-80 to PlayerStanding.ENEMY,-79 to PlayerStanding.HOSTILE,-40 to PlayerStanding.HOSTILE,-39 to PlayerStanding.DISTRUST,-10 to PlayerStanding.DISTRUST,-9 to PlayerStanding.NEUTRAL,9 to PlayerStanding.NEUTRAL,10 to PlayerStanding.FRIENDLY,39 to PlayerStanding.FRIENDLY,40 to PlayerStanding.TRUST,79 to PlayerStanding.TRUST,80 to PlayerStanding.ALLY,100 to PlayerStanding.ALLY)
        for((score,standing) in cases){assertEquals(standing,PlayerStanding.of(score))}
        d.change(0,-40);assertTrue(d.standing(0).hostile);assertFalse(d.standing(0).dockingAllowed)
        assertEquals(PlayerStanding.NEUTRAL,d.standing(1));assertTrue(d.standing(1).tradingAllowed)
    }
    @Test fun tradeAndMilestonesPersistWithoutFarming(){
        val d=PlayerDiplomacy()
        assertEquals(0,d.trade(2,10000));assertEquals(1,d.trade(2,10000))
        assertEquals(15,d.milestone(2,"rescue",15));assertEquals(0,d.milestone(2,"rescue",15))
        assertEquals(2,d.trade(2,10000000));assertEquals(18,d.reputation(2))
        d.trade(1,12000)
        val copy=PlayerDiplomacy();assertTrue(copy.restore(d.encode()))
        assertEquals(18,copy.reputation(2));assertEquals(0,copy.milestone(2,"rescue",15))
        assertEquals(1,copy.trade(1,8000))
        copy.reset();assertEquals(0,copy.reputation(2))
    }
    @Test fun recoveryWorksEvenWhenTradeAndDockingAreClosed(){
        val d=PlayerDiplomacy()
        d.change(2,-85)
        assertFalse(d.canDock(2));assertEquals(2,d.antiPiracy(2))
        assertTrue(d.reparationCost(2)>0)
        repeat(11){d.reparation(2)}
        assertEquals(0,d.reputation(2));assertTrue(d.canDock(2))
        assertEquals(0,d.reparation(2));assertEquals(0,d.reputation(1))
        repeat(30){d.antiPiracy(2)}
        assertEquals(39,d.reputation(2))
    }
    @Test fun relationshipGuideFollowsRealAccessWithoutImposingExtraRequirements(){
        val d=PlayerDiplomacy()
        val c=PlayerContracts()
        assertEquals(10,FactionRelationshipProgress.reputationRemaining(0))
        assertEquals(20,FactionRelationshipProgress.reputationRemaining(-10))
        assertEquals(0,FactionRelationshipProgress.reputationRemaining(10))
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,false).contains("сектор"))
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("торговое разрешение"))
        assertTrue(d.requestTradePermit(2))
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("Промышленная поставка"))
        assertTrue(d.requestAgreement(2,DiplomaticAgreement.MINING))
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("Промышленная поставка"))
        assertTrue(c.accept(FactionContract.TARGON))
        c.record(FactionContract.TARGON,20)
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("награду"))
        assertTrue(c.claim(FactionContract.TARGON))
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("20 000"))
        d.change(2,10)
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("обычным контрактам"))
        d.change(2,-20)
        assertTrue(FactionRelationshipProgress.nextStep(2,d,c,true).contains("Восстановите отношения"))
    }
}
