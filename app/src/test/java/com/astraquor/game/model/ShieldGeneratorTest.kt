package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class ShieldGeneratorTest{
    @Test fun damageRestartsDelayThenRecoveryConsumesEnergy(){
        val s=GameState();s.shield=4000;s.energy=600
        val control=GameState();control.energy=600
        s.recovery.onDamage(s)
        repeat(30){s.advanceRecovery(.1f);control.advanceRecovery(.1f)}
        assertEquals(4000,s.shield)
        s.recovery.onDamage(s)
        repeat(49){s.advanceRecovery(.1f);control.advanceRecovery(.1f)}
        assertEquals(4000,s.shield)
        repeat(11){s.advanceRecovery(.1f);control.advanceRecovery(.1f)}
        assertTrue(s.shield>4000)
        assertTrue(s.energy<control.energy)
        assertEquals((s.shield-4000)/s.shieldGenerator.pointsPerEnergy,control.energy-s.energy)
        assertEquals(42000,s.armor)
    }
    @Test fun purchaseEquipRepairAndReturnOldGenerator(){
        val s=GameState();val credits=s.credits
        assertTrue(s.buyShield(ShieldGenerator.HEAVY))
        assertTrue(s.equipShield(ShieldGenerator.HEAVY))
        assertEquals(72500,s.maxShield);assertEquals(31000,s.shield)
        assertEquals(credits-ShieldGenerator.HEAVY.price,s.credits)
        assertTrue(s.upgradeShield());assertEquals(302,s.shieldRecoveryRate)
        s.repairForTest();assertEquals(72500,s.shield)
        assertTrue(s.equipShield(ShieldGenerator.BASIC));assertEquals(31000,s.shield)
        assertEquals(1,s.shieldStock[ShieldGenerator.HEAVY.ordinal])
    }
    @Test fun zeroShieldAndEnergyCanRecoverAfterQuietPeriod(){
        val s=GameState();s.shield=0;s.energy=0;s.recovery.onDamage(s)
        repeat(40){s.advanceRecovery(.1f)}
        assertEquals(0,s.shield);assertTrue(s.energy>0)
        repeat(30){s.advanceRecovery(.1f)}
        assertTrue(s.shield>0);assertTrue(s.shield<=s.maxShield)
    }
    @Test fun manualShieldCannotBypassDamageDelay(){
        val s=GameState();s.beginBattle();s.shield=0;s.recovery.onDamage(s)
        assertFalse(s.combat.action(s,2));assertEquals(0,s.shield)
    }
}
