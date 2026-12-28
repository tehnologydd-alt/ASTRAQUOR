package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ShipExplosionTest{
    @Test fun largerShipsHaveLongerAndMoreComplexExplosions(){
        val fighter=ShipExplosion(1,0.0,0.0,0.0,20f,0f,0f)
        val cruiser=fighter.copy(lengthMetres=220f)
        val carrier=fighter.copy(lengthMetres=950f)
        assertTrue(fighter.duration<cruiser.duration&&cruiser.duration<carrier.duration)
        assertTrue(fighter.bursts<cruiser.bursts&&cruiser.bursts<carrier.bursts)
        assertTrue(fighter.fragments<carrier.fragments)
        assertEquals("small",fighter.sound)
        assertEquals("large",cruiser.sound)
        assertEquals("xl",carrier.sound)
    }
    @Test fun targetDestructionIsEmittedOnce(){
        val targeting=Targeting()
        var count=0
        targeting.onDestroyed={count++}
        val id=targeting.targets.first().id
        assertTrue(targeting.damage(id,1000000))
        assertFalse(targeting.damage(id,1000000))
        assertEquals(1,count)
    }
}
