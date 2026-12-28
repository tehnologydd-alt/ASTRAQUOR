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
    @Test fun movingCrewSweepsPlatingAndRecallsFromCurrentPosition(){
        val s=GameState()
        s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=100
        s.hp=s.maxHull/2
        val crew=s.repairDrone
        assertTrue(s.toggleRepairDrone())
        repeat(250){if(crew.working<RepairDrone.COUNT)crew.advance(s,.1f)}
        assertEquals(RepairDrone.COUNT,crew.working)
        val before=crew.snapshots().associateBy{it.flight.id}
        repeat(20){crew.advance(s,.1f)}
        val after=crew.snapshots().associateBy{it.flight.id}
        for((id,a) in before){
            val b=after.getValue(id)
            assertTrue(b.flight.drilling)
            val motion=com.badlogic.gdx.math.Vector3(b.flight.x-a.flight.x,b.flight.y-a.flight.y,b.flight.z-a.flight.z)
            val weld=com.badlogic.gdx.math.Vector3(b.impactX-a.impactX,b.impactY-a.impactY,b.impactZ-a.impactZ)
            assertTrue("drone "+id+" moved during repair",motion.len()>10f)
            assertTrue("laser "+id+" swept the hull",weld.len()>5f)
            assertTrue(b.flight.x*b.impactX>0f)
            assertTrue(kotlin.math.abs(b.flight.x)>kotlin.math.abs(b.impactX)+5f)
        }
        val hp=s.hp
        crew.recall()
        val recalled=crew.snapshots().associateBy{it.flight.id}
        for((id,a) in after){
            val b=recalled.getValue(id).flight
            assertFalse(b.drilling)
            assertEquals(a.flight.x,b.x,.001f)
            assertEquals(a.flight.y,b.y,.001f)
            assertEquals(a.flight.z,b.z,.001f)
        }
        crew.advance(s,.1f)
        for(b in crew.snapshots()){
            val a=recalled.getValue(b.flight.id).flight
            val d=com.badlogic.gdx.math.Vector3(b.flight.x-a.x,b.flight.y-a.y,b.flight.z-a.z)
            assertTrue(d.len()<=RepairDrone.SPEED*.1f+.01f)
        }
        repeat(800){crew.advance(s,.1f)}
        assertFalse(crew.active)
        assertEquals(hp,s.hp)
    }
    @Test fun repairsBeyondOldThirtyCycleLimitUntilHullAndArmorAreFull(){
        val s=GameState()
        val material=CargoItem.ARMOR_PANEL.ordinal
        s.warehouse[material]=1000
        s.hp=1
        s.armor=0
        s.energy=0
        assertTrue(s.toggleRepairDrone())
        val crew=s.repairDrone
        // The old limit was 30 x 2 seconds for each craft.
        repeat(850){crew.advance(s,.1f)}
        assertEquals(4,crew.working)
        assertTrue(s.hp<s.maxHull||s.armor<s.maxArmor)
        assertTrue(s.warehouse[material]>0)
        val hp=s.hp
        val armor=s.armor
        repeat(30){crew.advance(s,.1f)}
        assertTrue(s.hp>hp||s.armor>armor)
        repeat(6000){crew.advance(s,.1f)}
        assertEquals(s.maxHull,s.hp)
        assertEquals(s.maxArmor,s.armor)
        assertFalse(crew.active)
        assertTrue(s.warehouse[material]>0)
        assertEquals(0,s.energy)
    }
    @Test fun emptyRepairMaterialReturnsAllDronesEvenIfDamageRemains(){
        val s=GameState()
        val material=CargoItem.ARMOR_PANEL.ordinal
        s.warehouse[material]=3
        s.hp=s.maxHull-2000
        val initial=s.hp
        assertTrue(s.toggleRepairDrone())
        repeat(1000){s.repairDrone.advance(s,.1f)}
        assertEquals(0,s.warehouse[material])
        assertTrue(s.hp>initial&&s.hp<s.maxHull)
        assertFalse(s.repairDrone.active)
        assertEquals(0,s.repairDrone.working)
        val hp=s.hp
        repeat(100){s.repairDrone.advance(s,.1f)}
        assertEquals(hp,s.hp)
    }
}
