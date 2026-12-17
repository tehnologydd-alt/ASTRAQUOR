package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class RepairDroneTest{
    @Test fun repairsHullAndArmorWithoutEnergyCost(){
        val s=GameState();s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100;s.hp=24750;s.armor=s.maxArmor-20;s.energy=100
        assertEquals(50,RepairDrone.repairStep(s));assertEquals(24800,s.hp);assertEquals(100,s.energy)
        assertEquals(20,RepairDrone.repairStep(s));assertEquals(s.maxArmor,s.armor);assertEquals(100,s.energy)
        assertEquals(0,RepairDrone.repairStep(s));assertEquals(100,s.energy);assertEquals(98,s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
    }
    @Test fun zeroEnergyDoesNotPreventRepair(){
        val s=GameState();s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100;s.hp=24000;s.energy=0
        assertTrue(s.canLaunchRepair)
        assertEquals(120,RepairDrone.repairStep(s));assertEquals(24120,s.hp);assertEquals(0,s.energy)
        s.battle=true;assertEquals(0,RepairDrone.repairStep(s));assertEquals(24120,s.hp);assertEquals(0,s.energy)
    }
    @Test fun fullyRepairedShipCannotLaunch(){
        val s=GameState();s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100;s.hp=24800;s.armor=s.maxArmor
        assertFalse(s.canLaunchRepair);assertFalse(s.toggleRepairDrone())
    }
    @Test fun fourCraftLaunchWorkAndReturnWithoutEnergy(){
        val s=GameState();s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100;s.hp=24000;s.armor=s.maxArmor-900;s.energy=0
        assertTrue(s.toggleRepairDrone())
        val crew=s.repairDrone
        assertEquals(4,crew.airborne)
        assertEquals(4,crew.snapshots().map{it.flight.id}.toSet().size)
        assertEquals(4,crew.snapshots().map{Triple(it.impactX,it.impactY,it.impactZ)}.toSet().size)
        assertEquals(0,s.energy)
        repeat(2000){crew.advance(s,.1f)}
        assertEquals(24800,s.hp);assertEquals(s.maxArmor,s.armor)
        assertEquals(0,s.energy);assertFalse(crew.active);assertTrue(crew.snapshots().isEmpty())
    }
    @Test fun recallBeforeArrivalDoesNotRepair(){
        val s=GameState();s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100;s.hp=24000;s.energy=0
        assertTrue(s.toggleRepairDrone());s.repairDrone.recall()
        repeat(30){s.repairDrone.advance(s,.1f)}
        assertFalse(s.repairDrone.active);assertEquals(24000,s.hp);assertEquals(0,s.energy)
    }
}
