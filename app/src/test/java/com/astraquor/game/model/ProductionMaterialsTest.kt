package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ProductionMaterialsTest{
    @Test fun requiredAndMissingRespectBatchCountAndReservations(){
        val cargo=IntArray(CargoItem.values().size)
        val warehouse=cargo.copyOf()
        val reserved=cargo.copyOf()
        cargo[CargoItem.STEEL.ordinal]=4
        warehouse[CargoItem.STEEL.ordinal]=3
        reserved[CargoItem.STEEL.ordinal]=2
        warehouse[CargoItem.NICKEL_ALLOY.ordinal]=1
        val needs=M7Workshop.materialsFor(CargoItem.ARMOR_PANEL,3,cargo,warehouse,reserved).associateBy{it.item}
        assertEquals(6L,needs.getValue(CargoItem.STEEL).required)
        assertEquals(5L,needs.getValue(CargoItem.STEEL).available)
        assertEquals(1L,needs.getValue(CargoItem.STEEL).missing)
        assertEquals(2L,needs.getValue(CargoItem.NICKEL_ALLOY).missing)
        assertEquals(4,cargo[CargoItem.STEEL.ordinal])
        assertEquals(3,warehouse[CargoItem.STEEL.ordinal])
        assertEquals(1,M7Workshop.maxBatches(CargoItem.ARMOR_PANEL,cargo,warehouse,reserved))
    }
    @Test fun fulfilledGoalDoesNotNeedAProductionOrder(){
        val s=GameState()
        s.warehouse[CargoItem.ARMOR_PANEL.ordinal]=14
        assertTrue(s.setProductionGoal(CargoItem.ARMOR_PANEL,10))
        assertTrue(s.productionPlan().craft.isEmpty())
        assertTrue(s.productionPlan().raw.isEmpty())
        assertFalse(s.canStartProductionPlan())
    }
}
