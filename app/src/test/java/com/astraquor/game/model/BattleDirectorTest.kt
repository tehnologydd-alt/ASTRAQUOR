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
        assertTrue(s.shield<ShieldGenerator.BASIC.capacity)
    }
    @Test fun automaticSlotsCanFireAtDifferentTargets(){
        val s=GameState();s.beginBattle()
        repeat(65){s.combat.advance(s,.1f)}
        assertTrue(s.targeting.targets.count{it.hp<it.maxHp}>=2)
        assertTrue(s.energy in 0..s.maxEnergy)
        assertTrue(s.combat.turrets.cooldowns.any{it>0f})
    }
    @Test fun kineticImpactIsDelayedAndExpires(){
        val s=GameState()
        s.turretSlots.indices.forEach{i->s.turretSlots[i]=if(i==0)TurretType.KINETIC_L else null}
        s.beginBattle();s.combat.automatic=false
        repeat(20){s.combat.advance(s,.1f)}
        assertTrue(s.combat.action(s,0))
        assertTrue(s.combat.impacts.isEmpty())
        repeat(4){s.combat.advance(s,.1f)}
        val hit=s.combat.impacts.single{!it.player}
        assertEquals(WeaponFamily.KINETIC,hit.family)
        assertEquals(BattleDirector.HitLayer.HULL,hit.layer)
        assertEquals(2,hit.tier)
        repeat(10){s.combat.advanceEffects(.1f)}
        assertTrue(s.combat.impacts.isEmpty())
    }
    @Test fun shieldAndUnshieldedHullEffectsFollowActualDamage(){
        val s=GameState();s.beginBattle();s.combat.automatic=false
        var shieldSeen=false
        repeat(65){s.combat.advance(s,.1f);shieldSeen=shieldSeen||s.combat.impacts.any{it.player&&it.layer==BattleDirector.HitLayer.SHIELD}}
        assertTrue(shieldSeen)
        s.shield=0
        var hullSeen=false
        repeat(65){s.combat.advance(s,.1f);hullSeen=hullSeen||s.combat.impacts.any{it.player&&it.layer==BattleDirector.HitLayer.HULL}}
        assertTrue(hullSeen)
    }
    @Test fun manualLockCooldownAndModuleGate(){
        val s=GameState();s.beginBattle();s.combat.automatic=false;s.targeting.select(3)
        assertFalse(s.combat.action(s,1))
        assertFalse(s.combat.action(s,0))
        repeat(15){s.combat.advance(s,.1f)}
        assertTrue(s.combat.action(s,0))
        assertFalse(s.combat.action(s,0))
        val damage=s.combat.turrets.lastFired?.damage?:0
        assertEquals(33000,s.enemyHp)
        assertEquals(1,s.combat.activeVolleys)
        repeat(12){s.combat.advance(s,.1f)}
        assertEquals(33000-damage,s.enemyHp)
        assertEquals(33000,s.targeting.targets.first{it.id==1}.hp)
        s.retreat();assertTrue(s.retreatActive);assertTrue(s.battle)
        s.retreat();assertFalse(s.retreatActive);assertTrue(s.battle)
    }
}
