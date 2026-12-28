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
