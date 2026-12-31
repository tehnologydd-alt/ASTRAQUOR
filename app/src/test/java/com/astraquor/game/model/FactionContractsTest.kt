package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FactionContractsTest {
    @Test fun acceptsBeforeProgressAndClaimsOnce(){
        val s=PlayerContracts();val c=FactionContract.ELIOR
        assertFalse(s.record(c,99));assertEquals(0,s.progress(c))
        assertTrue(s.accept(c));assertFalse(s.accept(c))
        assertFalse(s.record(c,2));assertTrue(s.record(c,1))
        assertEquals(ContractPhase.READY,s.phase(c))
        assertTrue(s.claim(c));assertFalse(s.claim(c))
        assertFalse(s.record(c,1))
    }
    @Test fun newCampaignContractsRequireFriendlyStanding(){
        val s=GameState()
        val faction=2
        s.sector=GalaxyCatalog.systems.first{s.galaxyOwnership.owner(it.name)==GalaxyOwner.TARGON&&it.stations.isNotEmpty()}.name
        s.prologue.restore("READY:0")
        assertFalse(s.canOfferDynamicContracts(faction))
        assertTrue(s.respondFirstContact(faction,true))
        assertEquals(1,s.playerDiplomacy.reputation(faction))
        assertTrue(s.factionOfferVisible(FactionContract.TARGON))
        assertTrue(s.requestFactionTradePermit(faction))
        assertTrue(s.requestFactionAgreement(faction,DiplomaticAgreement.MINING))
        assertFalse(s.canOfferDynamicContracts(faction))
        val now=3600_000L*5
        val issuers=listOf("scout_2")
        assertTrue(s.refreshDynamicContracts(now,issuers).isEmpty())
        s.playerDiplomacy.change(faction,9)
        assertTrue(s.canOfferDynamicContracts(faction))
        val offers=s.refreshDynamicContracts(now,issuers)
        assertTrue(offers.isNotEmpty())
        s.playerDiplomacy.change(faction,-1)
        assertFalse(s.canOfferDynamicContracts(faction))
        assertTrue(s.refreshDynamicContracts(now,issuers).isEmpty())
        assertFalse(s.acceptDynamicContract(offers.first().id,now))
        assertTrue(FactionContract.values().all{it.reputation in 1..2})
        assertTrue(DynamicContracts.Difficulty.values().all{it.reputationPercent in 1..2})
    }
    @Test fun persistenceAndReset(){
        val s=PlayerContracts();val c=FactionContract.TARGON
        s.accept(c);s.record(c,7)
        val b=PlayerContracts();assertTrue(b.restore(s.encode()))
        assertEquals(7,b.progress(c));assertEquals(ContractPhase.ACTIVE,b.phase(c))
        assertTrue(b.record(c,100));assertTrue(b.claim(c))
        assertTrue(s.restore(b.encode()));assertEquals(ContractPhase.CLAIMED,s.phase(c))
        assertFalse(s.claim(c));s.reset();assertEquals(ContractPhase.AVAILABLE,s.phase(c))
    }
    @Test fun diplomacyAndNewOffersRequireLocalTerritory(){
        val s=GameState()
        val c=FactionContract.TARGON
        fun sector(owner:GalaxyOwner)=GalaxyCatalog.systems.first{s.galaxyOwnership.owner(it.name)==owner}.name
        s.sector=sector(GalaxyOwner.SIRAN)
        val credits=s.credits
        assertFalse(s.canContactFaction(c.faction))
        assertFalse(s.factionOfferVisible(c))
        assertNull(s.factionRadioMessage(c.faction))
        assertFalse(s.acceptFactionContract(c))
        assertFalse(s.requestFactionTradePermit(c.faction))
        assertFalse(s.requestFactionAgreement(c.faction,DiplomaticAgreement.MINING))
        s.sector=sector(GalaxyOwner.TARGON)
        assertTrue(s.canContactFaction(c.faction))
        assertTrue(s.factionOfferVisible(c))
        assertNotNull(s.factionRadioMessage(c.faction))
        assertTrue(s.requestFactionTradePermit(c.faction))
        assertTrue(s.requestFactionAgreement(c.faction,DiplomaticAgreement.MINING))
        assertTrue(s.acceptFactionContract(c))
        s.sector=sector(GalaxyOwner.SIRAN)
        assertTrue(s.factionOfferVisible(c))
        assertTrue(s.factionContracts.record(c,c.target))
        assertFalse(s.claimFactionContract(c))
        assertEquals(credits,s.credits)
        s.sector=sector(GalaxyOwner.TARGON)
        assertTrue(s.claimFactionContract(c))
        assertEquals(credits+c.credits,s.credits)
        assertFalse(s.claimFactionContract(c))
    }
}
