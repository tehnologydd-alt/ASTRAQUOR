package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class M7RecyclingTest {
    private fun packed(item:CargoItem)=M7Recycling.Key(M7Recycling.Source.PACKED,item.ordinal)
    @Test fun returnsOnlyPartOfBlueprintAndChargesEnergy(){
        val s=GameState()
        val item=CargoItem.ARMOR_PANEL
        s.warehouse[item.ordinal]=10
        val energy=s.energy;val credits=s.credits
        val key=packed(item)
        val p=M7Recycling.preview(s,key,10)!!
        assertTrue(p.ready)
        assertEquals(6,p.outputs[CargoItem.STEEL])
        assertEquals(3,p.outputs[CargoItem.NICKEL_ALLOY])
        assertTrue(M7Recycling.recycle(s,key,10))
        assertEquals(0,s.warehouse[item.ordinal])
        assertEquals(6,s.warehouse[CargoItem.STEEL.ordinal])
        assertEquals(3,s.warehouse[CargoItem.NICKEL_ALLOY.ordinal])
        assertEquals(energy-10*M7Recycling.ENERGY_PER_UNIT,s.energy)
        assertEquals(credits,s.credits)
        assertFalse(M7Recycling.recycle(s,key,10))
    }
    @Test fun reservedStockAndCapacityPreventAnyPartialDebit(){
        val s=GameState()
        val item=CargoItem.ARMOR_PANEL
        s.warehouse[item.ordinal]=10
        assertTrue(s.setProductionGoal(item,8))
        val key=packed(item);val energy=s.energy
        assertFalse(M7Recycling.recycle(s,key,3))
        assertEquals(10,s.warehouse[item.ordinal])
        assertEquals(energy,s.energy)
        assertTrue(M7Recycling.recycle(s,key,2))
        assertEquals(8,s.warehouse[item.ordinal])
        val blocked=GameState()
        blocked.cargo[item.ordinal]=10
        blocked.warehouse[CargoItem.STEEL.ordinal]=5000
        assertFalse(M7Recycling.recycle(blocked,key,10))
        assertEquals(10,blocked.cargo[item.ordinal])
        assertEquals(5000,blocked.warehouse[CargoItem.STEEL.ordinal])
    }
    @Test fun onlyRemovedEquipmentCanBeRecycled(){
        val s=GameState()
        s.armorStock[ArmorPlate.REINFORCED.ordinal]=1
        assertTrue(s.equipArmor(ArmorPlate.REINFORCED))
        val key=M7Recycling.Key(M7Recycling.Source.ARMOR,ArmorPlate.REINFORCED.ordinal)
        assertNull(M7Recycling.preview(s,key,1))
        assertTrue(s.equipArmor(ArmorPlate.BASIC))
        assertTrue(M7Recycling.recycle(s,key,1))
        assertEquals(0,s.armorStock[ArmorPlate.REINFORCED.ordinal])
        assertEquals(ArmorPlate.BASIC,s.armorPlate)
        assertTrue(s.warehouse[CargoItem.ARMOR_PANEL.ordinal]>0)
    }
    @Test fun tinyLotsDoNotCreateMaterialAndLargeChipLotsWork(){
        val s=GameState()
        val key=packed(CargoItem.CHIP)
        s.warehouse[CargoItem.CHIP.ordinal]=200
        assertFalse(M7Recycling.recycle(s,key,1))
        assertEquals(200,s.warehouse[CargoItem.CHIP.ordinal])
        assertTrue(M7Recycling.recycle(s,key,200))
        assertEquals(1,s.warehouse[CargoItem.COPPER.ordinal])
        assertEquals(1,s.warehouse[CargoItem.SILICON.ordinal])
    }
    @Test fun loadedAmmunitionIsNeverConsumed(){
        val s=GameState()
        val type=MissileType.STANDARD
        val key=M7Recycling.Key(M7Recycling.Source.AMMO,type.ordinal)
        val cells=s.missileCells.toList()
        assertFalse(M7Recycling.recycle(s,key,s.missileStock[type.ordinal]+1))
        assertEquals(cells,s.missileCells)
        assertTrue(M7Recycling.recycle(s,key,10))
        assertEquals(cells,s.missileCells)
        assertEquals(6,s.missileStock[type.ordinal])
    }
}
