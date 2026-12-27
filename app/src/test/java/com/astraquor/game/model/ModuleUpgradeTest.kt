package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ModuleUpgradeTest {
    @Test fun materialUpgradeIsAtomicAndRespectsProductionReserve(){
        val s=GameState()
        s.restoreArmorPlate(ArmorPlate.REINFORCED)
        s.credits=0
        val plate=CargoItem.ARMOR_PANEL
        val alloy=CargoItem.NICKEL_ALLOY
        s.warehouse[plate.ordinal]=2
        s.cargo[alloy.ordinal]=1
        assertTrue(s.setProductionGoal(plate,2))
        assertFalse(s.canUpgradeModule(2,true))
        assertFalse(s.upgradeModule(2,true))
        assertEquals(2,s.warehouse[plate.ordinal])
        assertEquals(1,s.cargo[alloy.ordinal])
        assertEquals(0,s.upgrades[2])
        s.warehouse[plate.ordinal]=4
        assertTrue(s.canUpgradeModule(2,true))
        assertTrue(s.upgradeModule(2,true))
        assertEquals(2,s.warehouse[plate.ordinal])
        assertEquals(0,s.cargo[alloy.ordinal])
        assertEquals(0,s.credits)
        assertEquals(1,s.upgrades[2])
        assertFalse(s.upgradeModule(2,true))
    }
    @Test fun creditsStillWorkAndEquipmentHasLevelCap(){
        val s=GameState()
        assertFalse(s.upgradeArmor())
        s.restoreArmorPlate(ArmorPlate.REINFORCED)
        val balance=s.credits
        assertTrue(s.upgradeArmor())
        assertEquals(balance-500,s.credits)
        assertEquals(1,s.upgrades[2])
        s.battle=true
        assertFalse(s.upgradeModule(2,false))
        s.battle=false
        s.upgrades[2]=10
        assertFalse(s.canUpgradeModule(2,false))
        assertFalse(s.canUpgradeModule(2,true))
    }
    @Test fun weaponCalibrationUsesSavedLevelsAndRequiresInstalledSystems(){
        val s=GameState()
        assertEquals(1000,s.upgradedWeaponDamage(1000,0))
        assertTrue(s.upgradeModule(0,false))
        assertEquals(1030,s.upgradedWeaponDamage(1000,0))
        assertEquals(1000,s.upgradedWeaponDamage(1000,1))
        s.installed[1]=false
        assertFalse(s.canUpgradeModule(1,false))
        s.installed[1]=true
        assertTrue(s.upgradeModule(1,false))
        assertEquals(1030,s.upgradedWeaponDamage(1000,1))
    }
}
