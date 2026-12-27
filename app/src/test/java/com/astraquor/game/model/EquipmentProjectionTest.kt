package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class EquipmentProjectionTest {
    @Test fun projectionMatchesActualEquipmentAfterSwap(){
        val s=GameState()
        assertTrue(s.buyEngine(EngineType.MANEUVER));assertTrue(s.equipEngine(EngineType.MANEUVER));assertTrue(s.upgradeEngine())
        assertTrue(s.buyArmor(ArmorPlate.HEAVY));assertTrue(s.equipArmor(ArmorPlate.HEAVY));assertTrue(s.upgradeArmor())
        assertTrue(s.buyShield(ShieldGenerator.HEAVY));assertTrue(s.equipShield(ShieldGenerator.HEAVY));assertTrue(s.upgradeShield())
        assertTrue(s.buyEngine(EngineType.CRUISE));assertTrue(s.buyArmor(ArmorPlate.CERAMIC));assertTrue(s.buyShield(ShieldGenerator.RAPID))
        val credits=s.credits
        val engine=s.flightProfileFor(EngineType.CRUISE)
        val armor=s.armorCapacityFor(ArmorPlate.CERAMIC)
        val capacity=s.shieldCapacityFor(ShieldGenerator.RAPID)
        val recovery=s.shieldRecoveryFor(ShieldGenerator.RAPID)
        assertEquals(EngineType.MANEUVER,s.engine)
        assertEquals(ArmorPlate.HEAVY,s.armorPlate)
        assertEquals(ShieldGenerator.HEAVY,s.shieldGenerator)
        assertEquals(credits,s.credits)
        assertTrue(s.equipEngine(EngineType.CRUISE));assertEquals(engine,s.flightProfile)
        assertTrue(s.equipArmor(ArmorPlate.CERAMIC));assertEquals(armor,s.maxArmor)
        assertTrue(s.equipShield(ShieldGenerator.RAPID));assertEquals(capacity,s.maxShield);assertEquals(recovery,s.shieldRecoveryRate)
        assertEquals(credits,s.credits)
    }
}
