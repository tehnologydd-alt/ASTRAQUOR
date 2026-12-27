package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import com.astraquor.game.model.M7Recycling.Key
import com.astraquor.game.model.M7Recycling.Source

class M7EquipmentBlueprintsTest {
    @Test fun stockEngineIsRealAndCanBeRecycledThenRebuilt(){
        val s=GameState()
        val key=Key(Source.ENGINE,EngineType.BASIC.ordinal)
        assertNull(M7Recycling.preview(s,key,1))
        assertTrue(s.buyEngine(EngineType.BALANCED))
        assertTrue(s.equipEngine(EngineType.BALANCED))
        assertEquals(1,s.engineStock[EngineType.BASIC.ordinal])
        assertTrue(M7Recycling.recycle(s,key,1))
        assertFalse(s.equipEngine(EngineType.BASIC))
        assertFalse(M7Recycling.recycle(s,key,1))
        val b=M7EquipmentBlueprints.find(key)!!
        for((item,n) in b.inputs)s.warehouse[item.ordinal]=n
        val credits=s.credits
        assertTrue(M7EquipmentBlueprints.assemble(s,key))
        assertEquals(credits,s.credits)
        assertEquals(EngineType.BALANCED,s.engine)
        assertTrue(s.equipEngine(EngineType.BASIC))
        assertEquals(0,s.engineStock[0])
    }
    @Test fun allModelsHaveDistinctPhysicalBlueprints(){
        val expected=TurretType.values().size+ArmorPlate.values().size+ShieldGenerator.values().size+
            ReactorType.values().size+EngineType.values().size+ScannerType.values().size+4
        val all=M7EquipmentBlueprints.all
        assertEquals(expected,all.size)
        assertEquals(expected,all.map{it.key}.distinct().size)
        for(b in all){
            assertTrue(b.inputs.isNotEmpty())
            val e=M7Recycling.Entry(b.key,b.label,b.icon,1,1)
            val returns=M7Recycling.outputs(e,1)
            assertTrue(returns.isNotEmpty())
            for((item,n) in returns)assertTrue(n<b.inputs.getValue(item))
        }
    }
    @Test fun missingOrReservedPartsNeverDebited(){
        val s=GameState()
        val b=M7EquipmentBlueprints.find(Key(Source.ARMOR,0))!!
        for((item,n) in b.inputs)s.warehouse[item.ordinal]=n
        assertTrue(s.setProductionGoal(CargoItem.ARMOR_PANEL,b.inputs.getValue(CargoItem.ARMOR_PANEL)))
        val before=s.warehouse.copyOf();val energy=s.energy
        assertFalse(M7EquipmentBlueprints.assemble(s,b.key))
        assertArrayEquals(before,s.warehouse)
        assertEquals(energy,s.energy)
        assertEquals(0,s.armorStock[0])
    }
    @Test fun basicShieldAndArmorAreRetainedAndCanBeUpgradedWithMaterials(){
        val s=GameState()
        assertTrue(s.buyShield(ShieldGenerator.BALANCED));assertTrue(s.equipShield(ShieldGenerator.BALANCED))
        assertTrue(s.buyArmor(ArmorPlate.REINFORCED));assertTrue(s.equipArmor(ArmorPlate.REINFORCED))
        assertEquals(1,s.shieldStock[0]);assertEquals(1,s.armorStock[0])
        assertTrue(s.equipArmor(ArmorPlate.BASIC))
        for((item,n) in s.upgradeRecipe(2))s.warehouse[item.ordinal]=n
        val max=s.maxArmor;val credits=s.credits
        assertTrue(s.upgradeModule(2,true))
        assertTrue(s.maxArmor>max);assertEquals(credits,s.credits)
    }
}
