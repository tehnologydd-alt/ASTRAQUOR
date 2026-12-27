package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class ArmorPlateTest{
    @Test fun baselineAbsorptionAndOverflow(){
        val s=GameState();s.armor=100
        assertEquals(0,s.absorbArmor(60));assertEquals(40,s.armor)
        assertEquals(60,s.absorbArmor(100));assertEquals(0,s.armor)
        assertEquals(50,s.absorbArmor(50))
    }
    @Test fun resistantArmorWearsLessAndDoesNotProtectBareHull(){
        val s=GameState();assertTrue(s.buyArmor(ArmorPlate.COMPOSITE));assertTrue(s.equipArmor(ArmorPlate.COMPOSITE))
        s.armor=100;assertEquals(0,s.absorbArmor(100));assertEquals(25,s.armor)
        assertEquals(67,s.absorbArmor(100));assertEquals(0,s.armor)
        assertEquals(100,s.absorbArmor(100))
    }
    @Test fun purchaseUpgradeAndReplacementPreserveDamage(){
        val s=GameState();s.armor=4000;val start=s.credits
        assertTrue(s.buyArmor(ArmorPlate.HEAVY));assertTrue(s.equipArmor(ArmorPlate.HEAVY))
        assertEquals(85000,s.maxArmor);assertEquals(4000,s.armor)
        assertTrue(s.upgradeArmor());assertEquals(89250,s.maxArmor);assertEquals(4000,s.armor)
        assertEquals(start-ArmorPlate.HEAVY.price-500,s.credits)
        s.beginBattle();assertFalse(s.equipArmor(ArmorPlate.BASIC));assertFalse(s.upgradeArmor())
        s.battle=false; // Test fixture: encounter has already ended.
        assertTrue(s.repairForTest());assertEquals(89250,s.armor)
        assertTrue(s.equipArmor(ArmorPlate.BASIC));assertEquals(44100,s.maxArmor)
        assertEquals(1,s.armorStock[ArmorPlate.HEAVY.ordinal])
        assertTrue(s.sellArmor(ArmorPlate.HEAVY));assertEquals(0,s.armorStock[ArmorPlate.HEAVY.ordinal])
    }
    @Test fun recoveryDoesNotRepairArmorAndNewGameResets(){
        val s=GameState();assertTrue(s.buyArmor(ArmorPlate.CERAMIC));assertTrue(s.equipArmor(ArmorPlate.CERAMIC))
        s.armor=100;repeat(100){s.advanceRecovery(.1f)};assertEquals(100,s.armor)
        s.newGame();assertEquals(ArmorPlate.BASIC,s.armorPlate);assertEquals(42000,s.armor);assertEquals(0,s.armorStock.sum())
    }
}
