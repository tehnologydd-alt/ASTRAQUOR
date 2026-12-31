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
}
