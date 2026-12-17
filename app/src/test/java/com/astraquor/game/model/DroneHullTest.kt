package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class DroneHullTest{
    @Test fun individualHullSurvivesSortieReset(){
        val s=GameState()
        assertTrue(s.mining.damage(0,300))
        assertEquals(600,s.mining.integrity[0])
        assertEquals(900,s.mining.integrity[1])
        s.mining.reset()
        assertEquals(600,s.mining.integrity[0])
        s.scout.damage(1000)
        assertFalse(s.canLaunchScout)
        s.newGame()
        assertEquals(650,s.scout.integrity[0])
    }
    @Test fun noNegativeHull(){
        val r=DroneHull(4,1000)
        assertTrue(r.damage(1,5000));assertEquals(0,r[1]);assertEquals(3,r.available)
        assertFalse(r.damage(1,1));assertTrue(r.consumeChange())
    }
}
