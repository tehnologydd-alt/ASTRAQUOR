package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import com.astraquor.game.model.CargoItem.*

class WorkshopScheduleTest{
    private fun emptyShip()=GameState().apply{cargo.fill(0);warehouse.fill(0)}
    @Test fun inspectionExplainsActiveProcessingAndMissingMaterials(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=2
        assertEquals(1,s.manufacture(STEEL,1))
        val first=s.workshop.inspect(s,0)
        assertEquals("В работе",first.state)
        assertEquals(1.0,first.remaining,.01)
        s.advanceWorkshop(.1f)
        assertTrue(s.workshop.inspect(s,0).remaining<first.remaining)
        s.cargo[IRON_ORE.ordinal]=0
        val blocked=s.workshop.inspect(s,0)
        assertEquals("Ожидает",blocked.state)
        assertEquals(2L,blocked.materials.single().missing)
    }
    @Test fun commandMenuRunsProductionWithReactorAndHonoursManualPause(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=4
        assertEquals(2,s.manufacture(STEEL,2))
        s.energy=s.maxEnergy/10
        val pose=s.pose
        s.workshop.togglePause(0)
        repeat(20){s.advanceWorkshopInMenu(.1f)}
        assertEquals(0,s.workshop.job!!.progressMs)
        assertTrue(s.energy>s.maxEnergy/10)
        s.workshop.togglePause(0)
        repeat(30){s.advanceWorkshopInMenu(.1f)}
        assertNull(s.workshop.job)
        assertEquals(2,s.warehouse[STEEL.ordinal])
        assertEquals(0,s.cargo[IRON_ORE.ordinal])
        assertEquals(pose,s.pose)
        repeat(20){s.advanceWorkshopInMenu(.1f)}
        assertEquals(2,s.warehouse[STEEL.ordinal])
    }
    @Test fun allRecipesHaveRatesAndHeavierAircraftTakeLonger(){
        assertTrue(ProductionPlanner.targets.all{WorkshopSchedule.rate(it)!=null})
        val light=WorkshopSchedule.rate(LIGHT_FIGHTER)!!
        val heavy=WorkshopSchedule.rate(HEAVY_FIGHTER)!!
        assertTrue(light.milliseconds>WorkshopSchedule.rate(PROBE)!!.milliseconds)
        assertTrue(heavy.milliseconds>light.milliseconds)
        assertTrue(heavy.batchEnergy>light.batchEnergy)
    }
    @Test fun timedBatchDebitsEnergyGraduallyAndConsumesStockOnlyAtCompletion(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=2
        val rate=WorkshopSchedule.rate(STEEL)!!
        val energy=s.energy
        assertEquals(1,s.manufacture(STEEL,1))
        repeat(9){s.advanceWorkshop(.1f)}
        assertEquals(900,s.workshop.job!!.progressMs)
        assertEquals(2,s.cargo[IRON_ORE.ordinal]);assertEquals(0,s.warehouse[STEEL.ordinal])
        assertEquals(energy-rate.energyAt(900),s.energy)
        s.advanceWorkshop(.1f)
        assertNull(s.workshop.job)
        assertEquals(1,s.warehouse[STEEL.ordinal]);assertEquals(0,s.cargo[IRON_ORE.ordinal])
        assertEquals(energy-rate.batchEnergy,s.energy)
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(1,s.warehouse[STEEL.ordinal])
    }
    @Test fun pausesOnEnergyReserveAndBattleAndResumesSavedProgressWithoutDuplicateOutput(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=2
        assertEquals(1,s.manufacture(STEEL,1))
        s.energy=s.maxEnergy/10
        repeat(10){s.advanceWorkshop(.1f)}
        assertEquals(0,s.workshop.job!!.progressMs)
        s.energy=s.maxEnergy
        repeat(4){s.advanceWorkshop(.1f)}
        s.battle=true
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(400,s.workshop.job!!.progressMs)
        assertEquals(2,s.cargo[IRON_ORE.ordinal])
        val saved=s.workshop.encode();val loaded=emptyShip()
        s.cargo.copyInto(loaded.cargo);s.warehouse.copyInto(loaded.warehouse);loaded.energy=s.energy
        loaded.workshop.restore(saved)
        assertEquals(400,loaded.workshop.job!!.progressMs)
        repeat(6){loaded.advanceWorkshop(.1f)}
        assertNull(loaded.workshop.job)
        assertEquals(1,loaded.warehouse[STEEL.ordinal])
        assertEquals(0,loaded.cargo[IRON_ORE.ordinal])
        assertEquals(loaded.maxEnergy-WorkshopSchedule.rate(STEEL)!!.batchEnergy,loaded.energy)
        repeat(20){loaded.advanceWorkshop(.1f)}
        assertEquals(1,loaded.warehouse[STEEL.ordinal])
    }
    @Test fun cancelAndMissingMaterialsHaveNoInventoryDebit(){
        val s=emptyShip();s.cargo[COPPER_ORE.ordinal]=2
        assertEquals(1,s.manufacture(COPPER,1));s.advanceWorkshop(.1f)
        val remainingEnergy=s.energy
        s.cargo[COPPER_ORE.ordinal]=0
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(100,s.workshop.job!!.progressMs)
        assertEquals(remainingEnergy,s.energy)
        s.cargo[COPPER_ORE.ordinal]=2
        s.stopProduction()
        assertEquals(2,s.cargo[COPPER_ORE.ordinal]);assertEquals(0,s.warehouse[COPPER.ordinal])
        assertEquals(remainingEnergy,s.energy)
        assertNull(s.workshop.job)
        s.workshop.restore("1;1;CHIP;99999999;0;1")
        assertNull(s.workshop.job);assertFalse(s.workshop.manualPlan)
    }
    @Test fun automaticJobPausesWhenDisabledAndDoesNotOverproduceIfGoalAlreadyFilled(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=10;s.setProductionGoal(STEEL,1)
        s.automaticManufacturing=true
        repeat(4){s.advanceWorkshop(.1f)}
        assertEquals(400,s.workshop.job!!.progressMs)
        s.automaticManufacturing=false
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(400,s.workshop.job!!.progressMs)
        s.warehouse[STEEL.ordinal]=1
        s.automaticManufacturing=true
        repeat(20){s.advanceWorkshop(.1f)}
        assertNull(s.workshop.job)
        assertEquals(1,s.warehouse[STEEL.ordinal]);assertEquals(10,s.cargo[IRON_ORE.ordinal])
    }
    @Test fun shieldPriorityIsRespectedAndNewGameClearsJobs(){
        val s=emptyShip();s.cargo[IRON_ORE.ordinal]=2
        assertEquals(1,s.manufacture(STEEL,1))
        s.shield=0;s.energyPriority=EnergyPriority.SHIELDS
        s.energy=s.maxEnergy/4+s.maxEnergy/10
        s.advanceWorkshop(.1f)
        assertEquals(0,s.workshop.job!!.progressMs)
        s.energyPriority=EnergyPriority.BALANCED
        s.advanceWorkshop(.1f)
        assertEquals(100,s.workshop.job!!.progressMs)
        s.newGame();assertNull(s.workshop.job);assertFalse(s.workshop.manualPlan)
    }
}
