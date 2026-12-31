package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class CelestialTrialTest{
    @Test fun allModesHaveRepeatableViewsAndRealEventTimings(){
        val trial=CelestialTrial()
        trial.start()
        for(mode in CelestialTrial.Mode.values()){
            trial.select(mode)
            val start=requireNotNull(trial.snapshot())
            assertEquals(mode,start.mode)
            assertTrue(start.duration>0)
            assertTrue(start.pose.x.isFinite()&&start.pose.y.isFinite()&&start.pose.z.isFinite())
            assertNotEquals(start.focus.x to start.focus.z,start.pose.x to start.pose.z)
            var impact=false
            repeat((start.duration*10).toInt()-2){
                val frame=requireNotNull(trial.advance(.1f))
                if(frame.status.startsWith("Столкновение"))impact=true
            }
            if(mode==CelestialTrial.Mode.IMPACT||mode==CelestialTrial.Mode.RAIN)assertTrue(impact)
            trial.replay()
            assertEquals(start,trial.snapshot())
            trial.togglePause()
            val paused=trial.snapshot()
            assertEquals(paused,trial.advance(.1f))
        }
        trial.stop()
        assertNull(trial.snapshot())
    }
    @Test fun planetSelectorChangesRealBody(){
        val trial=CelestialTrial()
        trial.start();trial.select(CelestialTrial.Mode.PLANET)
        val a=trial.snapshot()
        trial.nextPlanet()
        val b=trial.snapshot()
        assertNotEquals(a?.focus,b?.focus)
        assertNotEquals(a?.title,b?.title)
    }
}
