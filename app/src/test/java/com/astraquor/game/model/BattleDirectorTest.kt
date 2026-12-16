package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class BattleDirectorTest{
    @Test fun formationThenMotionAndAutoFire(){
        val s=GameState();s.beginBattle()
        val start=s.targeting.targets.first()
        repeat(10){s.combat.advance(s,.1f)}
        assertEquals(start,s.targeting.targets.first())
        repeat(40){s.combat.advance(s,.1f)}
        assertNotEquals(start.x,s.targeting.targets.first().x)
        assertTrue(s.targeting.targets.any{it.hp<it.maxHp})
        assertTrue(s.shield<6200)
    }
    @Test fun manualLockCooldownAndModuleGate(){
        val s=GameState();s.beginBattle();s.combat.automatic=false;s.targeting.select(3)
        assertFalse(s.combat.action(s,1))
        assertFalse(s.combat.action(s,0))
        repeat(15){s.combat.advance(s,.1f)}
        assertTrue(s.combat.action(s,0))
        assertFalse(s.combat.action(s,0))
        assertEquals(16500-(s.combat.turrets.lastFired?.damage?:0),s.enemyHp)
        assertEquals(16500,s.targeting.targets.first{it.id==1}.hp)
        s.retreat();assertFalse(s.combat.action(s,0))
    }
}
