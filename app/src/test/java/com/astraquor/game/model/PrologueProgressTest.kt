package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PrologueProgressTest {
    @Test fun oldSavesAndTestFixturesRemainUnrestricted(){
        val progress=PrologueProgress()
        progress.restore(null)
        assertFalse(progress.active)
        assertFalse(progress.briefingPending)
        assertFalse(progress.advance(24800,24800,100,100,true,1000))
    }
    @Test fun newCampaignOnlyAdvancesAfterBriefingAndRealAchievements(){
        val p=PrologueProgress()
        p.start()
        assertEquals(PrologueProgress.Stage.INTRO,p.stage)
        p.acknowledge()
        assertEquals(PrologueProgress.Stage.REPAIR,p.stage)
        assertFalse(p.advance(24800,24800,100,100,true,10))
        p.acknowledge()
        assertFalse(p.advance(19199,24800,55,100,false,0))
        assertTrue(p.advance(19200,24800,55,100,false,0))
        assertEquals(PrologueProgress.Stage.SCAN,p.stage)
        p.acknowledge()
        assertFalse(p.advance(19200,24800,55,100,false,0))
        assertTrue(p.advance(19200,24800,55,100,true,0))
        p.acknowledge()
        assertFalse(p.advance(19200,24800,55,100,true,9))
        assertTrue(p.advance(19200,24800,55,100,true,10))
        assertEquals(PrologueProgress.Stage.PIRATES,p.stage)
        p.acknowledge()
        assertFalse(p.advance(24800,24800,100,100,true,10))
        assertTrue(p.pirateDefeated(42))
        assertEquals(PrologueProgress.Stage.SALVAGE,p.stage)
        p.acknowledge()
        assertFalse(p.advance(24800,24800,100,100,true,10))
        val restored=PrologueProgress();restored.restore(p.encode())
        assertEquals(42,restored.pirateLootId)
        assertTrue(restored.pirateLootCollected(42))
        assertFalse(restored.pirateLootCollected(42))
        assertTrue(p.pirateLootCollected(42))
        assertTrue(p.advance(24800,24800,99,100,true,10))
        assertEquals(PrologueProgress.Stage.RESTORE,p.stage)
        p.acknowledge()
        assertFalse(p.advance(24800,24800,99,100,true,10))
        assertTrue(p.advance(24800,24800,100,100,true,10))
        assertEquals(PrologueProgress.Stage.READY,p.stage)
    }
    @Test fun saveRestoresPendingBriefingWithoutRestarting(){
        val p=PrologueProgress();p.start();p.acknowledge()
        val restored=PrologueProgress();restored.restore(p.encode())
        assertEquals(p.stage,restored.stage);assertTrue(restored.briefingPending)
        restored.acknowledge()
        val again=PrologueProgress();again.restore(restored.encode())
        assertEquals(restored.stage,again.stage);assertFalse(again.briefingPending)
    }
    @Test fun starterShipIsDamagedAndStartsInNeutralTerritory(){
        val s=GameState();s.initializePrologue()
        assertEquals(GalaxyOwner.NEUTRAL,GalaxyCatalog.get(s.sector).initialOwner)
        assertEquals(0,s.credits)
        assertEquals(s.maxHull*75/100,s.hp)
        assertEquals(s.maxArmor*55/100,s.armor)
        assertEquals(0,s.shield)
        assertTrue(s.droneRosters().all{it.available==1})
        assertEquals(2,s.fighters.available(FighterWing.Kind.LIGHT))
        assertEquals(0,s.fighters.available(FighterWing.Kind.HEAVY))
        assertEquals(12,s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
        assertTrue(s.survey.known(s.sector).isEmpty())
        assertTrue(s.survey.all(s.sector).isNotEmpty())
    }
    @Test fun repairPlanUsesRealRecipesAndLeavesManualGoalsIntact(){
        val s=GameState()
        s.initializePrologue()
        s.prologue.restore("RESTORE:0")
        s.hp=s.maxHull-120
        s.armor=s.maxArmor-180
        s.cargo.fill(0);s.warehouse.fill(0)
        assertEquals(2,s.prologueRepairPlates)
        val plan=s.prologueRepairPlan()
        assertEquals(4,plan.raw[CargoItem.IRON_ORE])
        assertEquals(2,plan.raw[CargoItem.NICKEL_ORE])
        assertEquals(2,s.productionTarget(CargoItem.ARMOR_PANEL))
        assertEquals(0,s.productionGoals[CargoItem.ARMOR_PANEL.ordinal])
        assertNull(s.recommendedRepairDeposit())
        s.survey.discover(s.sector,1)
        assertNotNull(s.recommendedRepairDeposit())
        s.setProductionGoal(CargoItem.ARMOR_PANEL,5)
        assertEquals(5,s.productionTarget(CargoItem.ARMOR_PANEL))
        s.prologue.restore("READY:0")
        assertEquals(5,s.productionTarget(CargoItem.ARMOR_PANEL))
        assertEquals(0,s.prologueRepairPlates)
    }
    @Test fun chartRevealsOnlyVisitedSystemsAndNeighbours(){
        val p=PrologueProgress();p.start()
        val start=PrologueProgress.START_SECTOR
        val neighbours=GalaxyCatalog.neighbours(start)
        assertEquals(neighbours.map{it.name}.toSet()+start,p.visibleSystems(start))
        assertFalse(p.navigationUnlocked)
        val next=neighbours.first().name
        assertFalse(p.visited(next))
        assertTrue(p.visit(next));assertTrue(p.visited(next))
        assertTrue(p.visibleSystems(next).containsAll(GalaxyCatalog.neighbours(next).map{it.name}))
        val restored=PrologueProgress();restored.restore(p.encode())
        assertTrue(restored.visited(next));assertEquals(p.visibleSystems(next),restored.visibleSystems(next))
    }
    @Test fun contactIsRememberedAndDoesNotRepeat(){
        val p=PrologueProgress();p.restore("READY:0")
        assertTrue(p.navigationUnlocked);assertFalse(p.factionKnown(2))
        assertTrue(p.contact(2));assertEquals(PrologueProgress.Stage.COMPLETE,p.stage)
        assertFalse(p.contact(2))
        val restored=PrologueProgress();restored.restore(p.encode())
        assertTrue(restored.factionKnown(2));assertFalse(restored.factionKnown(0))
        assertTrue(restored.contact(0))
    }
    @Test fun rescueAndNaturalRaidAreIntegratedWithoutRestart(){
        val p=PrologueProgress();p.restore("MINE:0")
        assertFalse(p.raidReady(false,true,1200.0))
        assertFalse(p.raidReady(false,false,899.0))
        assertTrue(p.raidReady(true,false,120.0))
        assertFalse(p.advance(19200,24800,55,100,true,10,pirateReady=false))
        assertTrue(p.pirateDefeated(17))
        assertFalse(p.pirateDefeated(18))
        val copy=PrologueProgress();copy.restore(p.encode())
        assertEquals(PrologueProgress.Stage.SALVAGE,copy.stage)
        assertTrue(copy.pirateLootCollected(17))
        copy.acknowledge()
        assertTrue(copy.advance(19200,24800,55,100,true,10))
        assertEquals(PrologueProgress.Stage.RESTORE,copy.stage)
        copy.acknowledge()
        assertFalse(copy.advance(19200,24800,55,100,true,10))
    }
    @Test fun fallbackWaitPersists(){
        val p=PrologueProgress();p.restore("PIRATES:0")
        assertTrue(p.beginPirateWait(100.0))
        val copy=PrologueProgress();copy.restore(p.encode())
        assertFalse(copy.beginPirateWait(110.0))
        assertFalse(copy.pirateFallbackDue(144.9))
        assertTrue(copy.pirateFallbackDue(145.0))
    }
    @Test fun tourAndDroneLessonPersistIndependentlyAndResetForNewGame(){
        val p=PrologueProgress();p.restore("MINE:0")
        assertTrue(p.advanceTour(0));assertFalse(p.advanceTour(0))
        assertTrue(p.advanceTour(1));assertTrue(p.markMiningDroneLineSeen())
        assertTrue(p.completeMiningDroneLesson());assertFalse(p.completeMiningDroneLesson())
        val copy=PrologueProgress();copy.restore(p.encode())
        assertEquals(2,copy.tourIndex);assertTrue(copy.miningDroneLessonDone);assertTrue(copy.miningDroneLineSeen)
        copy.start();assertEquals(0,copy.tourIndex);assertFalse(copy.miningDroneLessonDone);assertFalse(copy.miningDroneLineSeen)
        assertFalse(copy.advanceTour(0))
    }
    @Test fun pirateLootMakesARealSecondMiningDroneWhileRepairIsActive(){
        val s=GameState();s.initializePrologue();s.prologue.restore("RESTORE:0:::-1:1:1")
        PirateFleet.tutorialCargo().copyInto(s.cargo)
        s.energy=s.maxEnergy
        val item=CargoItem.MINING_DRONE
        assertTrue(s.miningDroneLessonPending);assertEquals(1,s.mining.integrity.available)
        assertTrue(s.toggleRepairDrone());assertTrue(s.repairDrone.active)
        assertTrue(s.canManufacture(item)>0);assertEquals(1,s.manufacture(item,1))
        assertTrue(s.miningDroneJobActive)
        repeat(130){s.advanceWorkshop(.1f)}
        assertEquals(1L,s.unreservedPacked(item));assertFalse(s.miningDroneJobActive)
        assertEquals(1,s.mining.integrity.available)
        assertEquals(1,s.replenishHangar(item,1));assertEquals(2,s.mining.integrity.available)
        assertTrue(s.repairDrone.active);assertTrue(s.prologue.miningDroneLessonDone)
        assertFalse(s.miningDroneLessonPending);assertEquals(0L,s.unreservedPacked(item))
    }
    @Test fun repairGuideWaitsForEntireManualArmorOrder(){
        val s=GameState();s.initializePrologue();s.prologue.restore("RESTORE:0")
        s.cargo.fill(0);s.warehouse.fill(0);s.energy=s.maxEnergy
        s.cargo[CargoItem.STEEL.ordinal]=6;s.cargo[CargoItem.NICKEL_ALLOY.ordinal]=3
        assertEquals(6,s.manufacture(CargoItem.ARMOR_PANEL,3))
        assertTrue(s.repairProductionPending)
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(2,s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
        assertTrue(s.canLaunchRepair)
        assertTrue(s.repairProductionPending)
        repeat(45){s.advanceWorkshop(.1f)}
        assertEquals(6,s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
        assertFalse(s.repairProductionPending)
        assertTrue(s.canLaunchRepair)
    }
    @Test fun automaticArmorBatchGapsDoNotResumeRepairEarly(){
        val s=GameState();s.initializePrologue();s.prologue.restore("RESTORE:0")
        s.cargo.fill(0);s.warehouse.fill(0);s.energy=s.maxEnergy
        s.hp=s.maxHull-600;s.armor=s.maxArmor
        s.cargo[CargoItem.STEEL.ordinal]=8;s.cargo[CargoItem.NICKEL_ALLOY.ordinal]=4
        assertTrue(s.startProductionPlan())
        assertTrue(s.repairProductionPending)
        repeat(20){s.advanceWorkshop(.1f)}
        assertEquals(2,s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
        assertTrue(s.canLaunchRepair);assertTrue(s.repairProductionPending)
        repeat(90){s.advanceWorkshop(.1f)}
        assertTrue(s.warehouse[CargoItem.ARMOR_PANEL.ordinal]>=s.prologueRepairPlates)
        assertFalse(s.repairProductionPending)
    }
    @Test fun blockedOrPausedProductionDoesNotPreventRepair(){
        val s=GameState();s.initializePrologue();s.prologue.restore("RESTORE:0")
        s.cargo.fill(0);s.warehouse.fill(0);s.energy=s.maxEnergy
        s.cargo[CargoItem.STEEL.ordinal]=4;s.cargo[CargoItem.NICKEL_ALLOY.ordinal]=2
        assertEquals(4,s.manufacture(CargoItem.ARMOR_PANEL,2))
        repeat(20){s.advanceWorkshop(.1f)}
        assertTrue(s.repairProductionPending)
        s.workshop.togglePause(2)
        assertFalse(s.repairProductionPending);assertTrue(s.canLaunchRepair)
        s.workshop.togglePause(2)
        s.cargo[CargoItem.STEEL.ordinal]=0
        assertFalse(s.repairProductionPending);assertTrue(s.canLaunchRepair)
    }
}
