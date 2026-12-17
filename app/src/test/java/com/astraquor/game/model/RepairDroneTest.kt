package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class RepairDroneTest{
    @Test fun repairSpendsEnergyAndNeverOverfills(){
        val s=GameState();s.hp=24750;s.armor=s.maxArmor-20;s.energy=100
        assertEquals(50,RepairDrone.repairStep(s));assertEquals(24800,s.hp);assertEquals(70,s.energy)
        assertEquals(20,RepairDrone.repairStep(s));assertEquals(s.maxArmor,s.armor);assertEquals(40,s.energy)
        assertEquals(0,RepairDrone.repairStep(s));assertEquals(40,s.energy)
    }
    @Test fun insufficientEnergyAndCombatBlockRepair(){
        val s=GameState();s.hp=24000;s.energy=29
        assertEquals(0,RepairDrone.repairStep(s));assertEquals(24000,s.hp)
        s.energy=100;s.battle=true;assertEquals(0,RepairDrone.repairStep(s));assertEquals(100,s.energy)
    }
    @Test fun fullyRepairedShipCannotLaunch(){
        val s=GameState();s.hp=24800;s.armor=s.maxArmor
        assertFalse(s.canLaunchRepair);assertFalse(s.toggleRepairDrone())
    }
}
