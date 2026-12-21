package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ResourceRecoveryTest {
    private val a="Альтаир-7"
    private val b=VegaStations.SECTOR
    @Test fun activeSectorNeverRefillsAndQuickReturnPreservesPartialTimer(){
        val s=SectorSurvey()
        s.enterSector(a)
        val d=s.all(a).first{it.capacity(0)>0}
        val cap=d.capacity(0)
        val delay=s.recoveryDelay(a,d.id,0)
        assertTrue(delay in 1200.0..2400.0)
        d.remaining[0]=0
        s.advanceTime(delay*2)
        assertEquals(0,d.remaining[0])
        s.enterSector(b);s.advanceTime(delay/2)
        s.enterSector(a)
        assertEquals(0,d.remaining[0])
        s.enterSector(b);s.advanceTime(delay/2)
        s.enterSector(a)
        val batch=(cap+9)/10
        assertEquals(batch,d.remaining[0])
        s.advanceTime(300.0)
        assertEquals(batch,d.remaining[0])
        s.enterSector(b);s.advanceTime(300.0)
        s.enterSector(a)
        assertEquals(minOf(cap,batch*2),d.remaining[0])
        s.enterSector(b);s.advanceTime(100_000.0);s.enterSector(a)
        assertEquals(cap,d.remaining[0])
    }
    @Test fun rareOreAndAbsenceTimeSurviveSaveWithoutInstantReplenishment(){
        val s=SectorSurvey();s.enterSector(a)
        val d=s.all(a).first{it.capacity(5)>0}
        d.remaining[5]=0
        val delay=s.recoveryDelay(a,d.id,5)
        assertTrue(delay in 3600.0..5400.0)
        s.enterSector(b);s.advanceTime(delay/3)
        val encoded=s.encodeRecovery(a)
        val loaded=SectorSurvey()
        loaded.all(a).first{it.id==d.id}.remaining[5]=0
        loaded.restoreClock(s.activeSeconds,b)
        loaded.restoreRecovery(a,encoded)
        loaded.enterSector(a)
        assertEquals(0,loaded.all(a).first{it.id==d.id}.remaining[5])
        loaded.enterSector(b);loaded.advanceTime(delay-delay/3+1)
        loaded.enterSector(a)
        assertEquals((d.capacity(5)+9)/10,loaded.all(a).first{it.id==d.id}.remaining[5])
        val restoredStock=loaded.all(a).first{it.id==d.id}.remaining[5]
        loaded.enterSector(b);loaded.enterSector(a)
        assertEquals(restoredStock,loaded.all(a).first{it.id==d.id}.remaining[5])
    }
    @Test fun gameSectorSwitchUsesActiveClockAndNewGameClearsIt(){
        val state=GameState()
        val a=state.sector
        val d=state.survey.all(a).first{it.capacity(0)>0}
        d.remaining[0]=0
        val before=state.altairWorld.encodeTraffic()
        state.sector=b
        state.survey.advanceTime(45.0)
        state.sector=a
        // The hidden fleet progresses, but a short absence cannot refill ore.
        assertNotEquals(before,state.altairWorld.encodeTraffic())
        assertEquals(0,d.remaining[0])
        state.newGame()
        assertEquals(0.0,state.survey.activeSeconds,0.0)
        assertEquals(d.capacity(0),state.survey.all(a).first{it.id==d.id}.remaining[0])
    }
}
