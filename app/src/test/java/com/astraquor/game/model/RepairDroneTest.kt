package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class RepairDroneTest{
    @Test fun repairsHullAndArmorWithoutEnergyCost(){
        val s=GameState();s.hp=24750;s.armor=s.maxArmor-20;s.energy=100
        assertEquals(50,RepairDrone.repairStep(s));assertEquals(24800,s.hp);assertEquals(100,s.energy)
        assertEquals(20,RepairDrone.repairStep(s));assertEquals(s.maxArmor,s.armor);assertEquals(100,s.energy)
        assertEquals(0,RepairDrone.repairStep(s));assertEquals(100,s.energy)
    }
    @Test fun zeroEnergyDoesNotPreventRepair(){
        val s=GameState();s.hp=24000;s.energy=0
        assertTrue(s.canLaunchRepair)
        assertEquals(120,RepairDrone.repairStep(s));assertEquals(24120,s.hp);assertEquals(0,s.energy)
        s.battle=true;assertEquals(0,RepairDrone.repairStep(s));assertEquals(24120,s.hp);assertEquals(0,s.energy)
    }
    @Test fun fullyRepairedShipCannotLaunch(){
        val s=GameState();s.hp=24800;s.armor=s.maxArmor
        assertFalse(s.canLaunchRepair);assertFalse(s.toggleRepairDrone())
    }
}
