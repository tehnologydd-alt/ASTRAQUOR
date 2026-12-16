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
    @Test fun automaticSlotsCanFireAtDifferentTargets(){
        val s=GameState();s.beginBattle()
        repeat(65){s.combat.advance(s,.1f)}
        assertTrue(s.targeting.targets.count{it.hp<it.maxHp}>=2)
        assertTrue(s.energy in 0..1250)
        assertTrue(s.combat.turrets.cooldowns.any{it>0f})
    }
    @Test fun manualLockCooldownAndModuleGate(){
        val s=GameState();s.beginBattle();s.combat.automatic=false;s.targeting.select(3)
        assertFalse(s.combat.action(s,1))
        assertFalse(s.combat.action(s,0))
        repeat(15){s.combat.advance(s,.1f)}
        assertTrue(s.combat.action(s,0))
        assertFalse(s.combat.action(s,0))
        val damage=s.combat.turrets.lastFired?.damage?:0
        assertEquals(16500,s.enemyHp)
        assertEquals(1,s.combat.activeVolleys)
        repeat(12){s.combat.advance(s,.1f)}
        assertEquals(16500-damage,s.enemyHp)
        assertEquals(16500,s.targeting.targets.first{it.id==1}.hp)
        s.retreat();assertFalse(s.combat.action(s,0))
    }
}
