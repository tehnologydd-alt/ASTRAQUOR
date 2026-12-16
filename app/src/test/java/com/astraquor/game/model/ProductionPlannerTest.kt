package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class ProductionPlannerTest{
    @Test fun tenArmorPanelsUseActualStockAndDoNotCreateItems(){
        val s=GameState();s.cargo.fill(0);s.warehouse.fill(0)
        s.cargo[CargoItem.IRON_ORE.ordinal]=5;s.warehouse[CargoItem.NICKEL_ORE.ordinal]=4
        val before=s.cargo.copyOf()
        assertTrue(s.setProductionGoal(CargoItem.ARMOR_PANEL,10))
        val p=s.productionPlan()
        assertEquals(15,p.raw[CargoItem.IRON_ORE])
        assertEquals(6,p.raw[CargoItem.NICKEL_ORE])
        assertEquals(4,p.withdraw[CargoItem.NICKEL_ORE])
        assertEquals(10,p.craft[CargoItem.ARMOR_PANEL])
        assertArrayEquals(before,s.cargo)
        assertTrue(s.cargoHold.allocation().sum()<=100)
    }
    @Test fun goalsReserveSharedComponentsAndBatchSurplus(){
        val s=GameState();s.cargo.fill(0);s.warehouse.fill(0)
        s.cargo[CargoItem.MOTOR.ordinal]=2
        s.setProductionGoal(CargoItem.MOTOR,2);s.setProductionGoal(CargoItem.MINING_DRONE,1)
        val p=s.productionPlan()
        assertEquals(2,p.craft[CargoItem.MOTOR])
        assertEquals(100,p.craft[CargoItem.CHIP])
        assertEquals(1,p.craft[CargoItem.MINING_DRONE])
        assertTrue(p.raw[CargoItem.ASTRAQUOR_ORE]!!>0)
    }
    @Test fun stockChangesReduceDeficitAndManualModeIsPreserved(){
        val s=GameState();s.cargo.fill(0);s.warehouse.fill(0)
        s.automaticCargo=false
        val shares=s.cargoHold.allocation()
        s.setProductionGoal(CargoItem.ARMOR_PANEL,10)
        assertArrayEquals(shares,s.cargoHold.allocation())
        assertTrue(s.receiveMinedCargo(CargoItem.IRON_ORE,10))
        assertEquals(10,s.productionPlan().raw[CargoItem.IRON_ORE])
        s.automaticCargo=true;s.refreshProductionPlan()
        assertTrue(s.cargoHold.canAdd(CargoItem.IRON_ORE,10))
        s.newGame();assertTrue(s.automaticCargo);assertTrue(s.productionPlan().raw.isEmpty())
    }
    @Test fun largeGoalsPreserveStockAndReportCapacity(){
        val s=GameState();val before=s.cargo.copyOf()
        assertTrue(s.setProductionGoal(CargoItem.MINING_DRONE,1000))
        assertFalse(s.productionPlan().fitsAllStages(s.cargoHold))
        assertArrayEquals(before,s.cargo)
        assertTrue(s.cargoHold.allocation().sum()<=100)
        CargoGroup.values().forEach{assertTrue(s.cargoHold.groupVolume(it)<=CargoHold.VOLUME_LIMIT*s.cargoHold.share(it)/100)}
    }
}
