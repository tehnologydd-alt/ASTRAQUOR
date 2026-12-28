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
}
