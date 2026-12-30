package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import com.astraquor.game.model.DynamicContracts.Contract
import com.astraquor.game.model.DynamicContracts.Kind
import com.astraquor.game.model.DynamicContracts.Difficulty
import com.astraquor.game.model.DynamicContracts.Reward
import com.astraquor.game.model.DynamicContracts.Status

class RescueDepartureTest{
    @Test fun completedRescueKeepsProgressAndRewardAcrossSave(){
        val ledger=ContractLedger()
        val c=Contract(144L,Kind.RESCUE,GalaxyOwner.TARGON,"station",0,0,Difficulty.EASY,Reward(1000L,emptyMap(),emptyMap()),99999L)
        assertTrue(ledger.publish(0,0,listOf(c)))
        assertTrue(ledger.accept(c.id,1L))
        assertEquals(1000,ledger.repairRescue(c.id,1000))
        ledger.advanceRescue(c.id,321.0)
        val restored=ContractLedger()
        assertTrue(restored.restore(ledger.encode()))
        assertEquals(Status.COMPLETED,restored.all().single().status)
        assertEquals(321.0,restored.all().single().rescueTravelMetres,0.0)
        assertTrue(restored.claim(c.id){true})
        assertFalse(restored.claim(c.id){true})
    }
}
