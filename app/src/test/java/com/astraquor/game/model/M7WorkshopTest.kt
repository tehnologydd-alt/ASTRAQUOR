package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import com.astraquor.game.model.CargoItem.*

class M7WorkshopTest{
    private fun emptyShip()=GameState().apply{cargo.fill(0);warehouse.fill(0)}
    private fun stock(s:GameState,item:CargoItem)=s.productionQuantity(item)
    private fun finish(s:GameState){
        // Simulate sufficient reactor supply; separate tests check exact debit.
        repeat(100_000){
            if(s.workshop.job==null&&!s.workshop.manualPlan)return
            s.energy=s.maxEnergy;s.advanceWorkshop(.1f)
        }
        fail("Workshop did not finish the available plan")
    }

    @Test fun allRefiningAndAssemblyBlueprintsUseOneCatalogueAndDoNotCreateMass(){
        val s=emptyShip()
        for(item in ProductionPlanner.targets){
            val recipe=ProductionPlanner.recipeFor(item)!!
            assertTrue(item.name,recipe.inputs.entries.sumOf{it.key.kg.toLong()*it.value}>=item.kg.toLong()*recipe.output)
            assertTrue(s.setProductionGoal(item,1))
        }
        val plan=s.productionPlan()
        for((item,needed) in plan.raw)s.cargo[item.ordinal]=needed
        val before=s.cargoHold.massKg
        assertTrue(s.startProductionPlan());finish(s)
        for(item in ProductionPlanner.targets)assertTrue(item.name,stock(s,item)>=1)
        assertTrue(s.productionPlan().raw.isEmpty())
        assertTrue(s.productionPlan().craft.isEmpty())
        assertFalse(s.startProductionPlan())
        val after=s.cargoHold.massKg+CargoItem.values().sumOf{it.kg.toLong()*s.warehouse[it.ordinal]}
        assertTrue(after<=before)
    }
    @Test fun mixedStoreBatchIsAtomicAndUsesActualRecipe(){
        val s=emptyShip()
        s.cargo[COPPER_ORE.ordinal]=3;s.warehouse[COPPER_ORE.ordinal]=1
        assertEquals(2,s.canManufacture(COPPER))
        assertEquals(0,s.manufacture(COPPER,3))
        assertEquals(3,s.cargo[COPPER_ORE.ordinal]);assertEquals(1,s.warehouse[COPPER_ORE.ordinal])
        assertEquals(2,s.manufacture(COPPER,2))
        assertEquals(0,s.warehouse[COPPER.ordinal]);assertEquals(3,s.cargo[COPPER_ORE.ordinal])
        finish(s)
        assertEquals(0,s.cargo[COPPER_ORE.ordinal]);assertEquals(0,s.warehouse[COPPER_ORE.ordinal])
        assertEquals(2,s.warehouse[COPPER.ordinal])
        s.battle=true
        s.cargo[IRON_ORE.ordinal]=2
        assertEquals(0,s.manufacture(STEEL,1))
        assertEquals(2,s.cargo[IRON_ORE.ordinal])
    }
    @Test fun existingGoalStockIsNotConsumedForOtherOrders(){
        val s=emptyShip()
        s.setProductionGoal(ARMOR_PANEL,2);s.setProductionGoal(REPAIR_DRONE,1)
        val recipe=ProductionPlanner.recipeFor(REPAIR_DRONE)!!
        for((item,count) in recipe.inputs)s.warehouse[item.ordinal]=count
        s.warehouse[ARMOR_PANEL.ordinal]=2
        assertFalse(s.startProductionPlan())
        assertEquals(2L,stock(s,ARMOR_PANEL))
        assertEquals(0L,stock(s,REPAIR_DRONE))
        s.warehouse[ARMOR_PANEL.ordinal]=3
        assertTrue(s.startProductionPlan());finish(s)
        assertEquals(1L,stock(s,REPAIR_DRONE))
        assertEquals(2L,stock(s,ARMOR_PANEL))
        assertFalse(s.startProductionPlan())
    }
    @Test fun horizonPreparationCalculatesEveryDependencyAndPreservesNormalStock(){
        val s=emptyShip()
        assertFalse(s.setJumpDrivePreparation(true))
        for(system in GalaxyCatalog.systems.filter{it.researchSites.isNotEmpty()}){
            s.research.discover(system);s.research.finish(system.researchSites.single())
        }
        assertTrue(s.reconstructHomeRoute())
        assertTrue(s.setJumpDrivePreparation(true))
        s.setProductionGoal(ARMOR_PANEL,4)
        assertEquals(LongRangeJumpDrive.recipe.getValue(ARMOR_PANEL)+4,s.productionTarget(ARMOR_PANEL))
        for((item,count) in s.productionPlan().raw)s.cargo[item.ordinal]=count
        assertTrue(s.startProductionPlan());finish(s)
        assertTrue(s.productionPlan().craft.isEmpty())
        assertFalse(s.homeCampaign.driveInstalled)
        assertTrue(s.canAssembleJumpDrive())
        assertTrue(s.assembleJumpDrive())
        assertFalse(s.prepareJumpDrive)
        assertEquals(10,s.jumpRange)
        assertTrue(stock(s,ARMOR_PANEL)>=4)
    }
    @Test fun replenishmentRequiresBuiltAirframeAndOnlyFillsLostBerths(){
        val s=emptyShip()
        s.scout.damage(10000)
        assertEquals(1,s.lostAirframes(PROBE))
        assertEquals(0,s.replenishHangar(PROBE))
        val recipe=ProductionPlanner.recipeFor(PROBE)!!
        recipe.inputs.forEach{(item,n)->s.warehouse[item.ordinal]=n}
        assertEquals(1,s.manufacture(PROBE,1))
        assertEquals(0L,stock(s,PROBE));finish(s)
        assertEquals(3,s.scout.integrity.available)
        s.battle=true;assertEquals(0,s.replenishHangar(PROBE));s.battle=false
        assertEquals(1,s.replenishHangar(PROBE,9))
        assertEquals(4,s.scout.integrity.available)
        assertEquals(0L,stock(s,PROBE))
        val k=FighterWing.Kind.LIGHT
        s.fighters.restoreHull(k,0,0);s.fighters.restoreHull(k,1,k.maxHull-100)
        s.cargo[LIGHT_FIGHTER.ordinal]=2
        assertEquals(1,s.replenishHangar(LIGHT_FIGHTER,8))
        assertEquals(k.maxHull,s.fighters.hull(k,0))
        assertEquals(k.maxHull-100,s.fighters.hull(k,1))
        assertEquals(1L,stock(s,LIGHT_FIGHTER))
        assertEquals(0,s.replenishHangar(LIGHT_FIGHTER))
    }
    @Test fun automaticProductionOnlyWhenEnabledAndDoesNotOverproduce(){
        val s=emptyShip()
        s.setProductionGoal(STEEL,2);s.cargo[IRON_ORE.ordinal]=10
        assertFalse(s.advanceWorkshop(.1f))
        s.automaticManufacturing=true;s.battle=true
        assertFalse(s.advanceWorkshop(.1f))
        s.battle=false
        assertTrue(s.advanceWorkshop(.1f))
        assertEquals(0L,stock(s,STEEL))
        repeat(100){s.advanceWorkshop(.1f)}
        assertEquals(2L,stock(s,STEEL))
        assertEquals(6,s.cargo[IRON_ORE.ordinal])
        s.newGame()
        assertFalse(s.automaticManufacturing);assertFalse(s.prepareJumpDrive)
    }
}
