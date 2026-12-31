package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class MissionTrackingTest {
    @Test fun selectionIsOptInAndSurvivesSave(){
        val s=GameState()
        val home=MissionTracking.campaign(0)
        val general=MissionTracking.general(2)
        assertTrue(s.trackedMissionKeys().isEmpty())
        assertTrue(s.toggleMissionTracking(home))
        assertTrue(s.toggleMissionTracking(general))
        assertEquals(setOf(home,general),s.trackedMissionKeys())
        val restored=GameState()
        restored.missionTracking.restore(s.missionTracking.encode())
        assertEquals(setOf(home,general),restored.trackedMissionKeys())
        assertTrue(restored.toggleMissionTracking(home))
        assertEquals(setOf(general),restored.trackedMissionKeys())
        restored.mined=500
        assertTrue(restored.trackedMissionKeys().isEmpty())
        assertFalse(restored.toggleMissionTracking(general))
        assertFalse(restored.claimed[2])
    }

    @Test fun factionCompletionRemovesTrackingWithoutClaimingReward(){
        val s=GameState()
        val c=FactionContract.SIRAN
        val key=MissionTracking.faction(c)
        assertFalse(s.toggleMissionTracking(key))
        assertTrue(s.factionContracts.accept(c))
        assertTrue(s.toggleMissionTracking(key))
        assertTrue(s.factionContracts.record(c,c.target))
        assertFalse(key in s.trackedMissionKeys())
        assertEquals(ContractPhase.READY,s.factionContracts.phase(c))
        assertTrue(s.factionContracts.claim(c))
        assertEquals(ContractPhase.CLAIMED,s.factionContracts.phase(c))
    }

    @Test fun dynamicContractMovesFromTrackedToRewardThenHistory(){
        val s=GameState()
        val c=DynamicContracts.Contract(123L,DynamicContracts.Kind.RECON,GalaxyOwner.SIRAN,
            "scout_1",0,0,DynamicContracts.Difficulty.NORMAL,
            DynamicContracts.Reward(100L,emptyMap(),emptyMap()),1000L)
        val key=MissionTracking.dynamic(c.id)
        assertTrue(s.dynamicContracts.publish(0,0,listOf(c)))
        assertFalse(s.toggleMissionTracking(key))
        assertTrue(s.dynamicContracts.accept(c.id,1L))
        assertTrue(s.toggleMissionTracking(key))
        assertTrue(s.dynamicContracts.finish(c.id,true))
        assertFalse(key in s.trackedMissionKeys())
        assertEquals(listOf(c.id),s.dynamicContracts.pendingRewards().map{it.id})
        assertFalse(s.dynamicContracts.claim(c.id){false})
        assertTrue(s.dynamicContracts.claim(c.id){true})
        assertTrue(s.dynamicContracts.pendingRewards().isEmpty())
        assertEquals(listOf(c.id),s.dynamicContracts.claimedRewards().map{it.id})
        val restored=ContractLedger()
        assertTrue(restored.restore(s.dynamicContracts.encode()))
        assertEquals(listOf(c.id),restored.claimedRewards().map{it.id})
    }
    
    @Test fun legacyAndInvalidSelectionsAreSafe(){
        val tracking=MissionTracking()
        val home=MissionTracking.campaign(0)
        tracking.restore("invalid,campaign:900,dynamic:abc,general:7,$home")
        assertEquals(setOf(home),tracking.retain(setOf(home)))
        tracking.restore(null)
        assertTrue(tracking.retain(setOf(home)).isEmpty())
    }
}
