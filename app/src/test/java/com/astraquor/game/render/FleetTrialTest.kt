package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class FleetTrialTest {
    @Test fun allSixShipsAdvanceAndStop(){
        val trial=FleetTrial()
        assertNull(trial.snapshot())
        trial.start()
        for(i in 0..5){
            assertEquals(i,trial.snapshot()!!.index)
            repeat(251){if(trial.snapshot()!!.index==i&&!trial.snapshot()!!.finished)trial.advance(.1f)}
        }
        val end=trial.snapshot()!!
        assertTrue(end.finished)
        assertEquals(5,end.index)
        assertEquals(25f,end.sample.time,.001f)
        trial.stop();assertNull(trial.advance(.1f))
    }
    @Test fun pauseSkipRestartAreIsolated(){
        val t=FleetTrial();t.start();repeat(10){t.advance(.1f)}
        val elapsed=t.snapshot()!!.sample.time
        t.togglePause();t.advance(.1f)
        assertEquals(elapsed,t.snapshot()!!.sample.time,0f)
        t.next();assertEquals(1,t.snapshot()!!.index)
        t.start();assertEquals(0,t.snapshot()!!.index);assertFalse(t.snapshot()!!.paused)
    }
    @Test fun maneuversHaveRealDisplacementAndThrust(){
        val start=FleetTrialPath.sample(0f)
        val full=FleetTrialPath.sample(7f)
        val turn=FleetTrialPath.sample(12.5f)
        val reverse=FleetTrialPath.sample(17.5f)
        val end=FleetTrialPath.sample(25f)
        assertEquals(0,start.speed);assertEquals(900,full.speed);assertEquals(0,end.speed)
        assertTrue(full.z>start.z)
        assertTrue(turn.x>full.x&&turn.roll<0f)
        assertTrue(reverse.y>0f&&reverse.roll>0f)
        assertTrue(end.z>full.z)
    }
}
