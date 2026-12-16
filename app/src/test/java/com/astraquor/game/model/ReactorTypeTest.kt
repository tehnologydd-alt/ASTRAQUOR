package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class ReactorTypeTest{
    @Test fun generationCapacityAndUpgrade(){
        val s=GameState();assertTrue(s.buyReactor(ReactorType.HEAVY));assertTrue(s.equipReactor(ReactorType.HEAVY))
        assertEquals(3000,s.maxEnergy);assertEquals(1250,s.energy)
        s.energy=0;repeat(10){s.advanceRecovery(.1f)};assertTrue(s.energy in 114..115)
        assertTrue(s.upgradeReactor());assertEquals(126,s.energyRecoveryRate)
        s.repairForTest();assertEquals(3000,s.energy)
        assertTrue(s.equipReactor(ReactorType.BASIC));assertEquals(1250,s.energy)
        assertEquals(1,s.reactorStock[ReactorType.HEAVY.ordinal])
    }
    @Test fun priorityProtectsActiveSystems(){
        val s=GameState();s.energy=400;s.shield=100
        s.energyPriority=EnergyPriority.SHIELDS
        assertEquals(88,s.weaponEnergy)
        assertEquals(400,s.availableEnergy(EnergyPriority.SHIELDS))
        s.shield=s.maxShield;assertEquals(400,s.weaponEnergy)
        s.beginBattle();s.energyPriority=EnergyPriority.WEAPONS
        assertEquals(88,s.availableEnergy(EnergyPriority.SHIELDS))
        s.energyPriority=EnergyPriority.ENGINES;s.motion.thrust=100
        assertEquals(88,s.weaponEnergy);assertEquals(400,s.availableEnergy(EnergyPriority.ENGINES))
    }
    @Test fun propulsionDrawAndLowEnergyLimit(){
        val s=GameState();val control=GameState();s.energy=500;control.energy=500
        s.motion.thrust=100
        repeat(20){s.advanceFlight(.1f);s.advanceRecovery(.1f);control.advanceRecovery(.1f)}
        assertTrue(s.energy<control.energy)
        s.energy=0;assertTrue(s.poweredFlightProfile().forward<s.flightProfile.forward)
        assertEquals(s.flightProfile.braking,s.poweredFlightProfile().braking,0f)
        s.newGame();assertEquals(ReactorType.BASIC,s.reactor);assertEquals(EnergyPriority.BALANCED,s.energyPriority)
    }
}
