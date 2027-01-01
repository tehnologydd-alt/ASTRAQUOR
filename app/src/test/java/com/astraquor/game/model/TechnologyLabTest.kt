package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class TechnologyLabTest{
    @Test fun oneObservationAndOneTimedProjectSurviveSave(){
        val lab=TechnologyLab()
        assertTrue(lab.observe("S1",2))
        assertFalse(lab.observe("S1",2))
        assertTrue(lab.observe("F0",2))
        assertTrue(lab.observe("A0",4))
        assertTrue(lab.observe("S2",3))
        assertEquals(11,lab.data)
        assertTrue(lab.start(TechTrack.WEAPONS))
        assertEquals(1,lab.data)
        assertFalse(lab.start(TechTrack.DEFENSE))
        repeat(80){assertNull(lab.advance(.25f))}
        val restored=TechnologyLab()
        assertTrue(restored.restore(lab.encode()))
        assertEquals(TechTrack.WEAPONS,restored.active)
        assertFalse(restored.observe("S1",2))
        assertFalse(restored.permits(M7Tech.turret(TurretType.LASER_S)))
        repeat(99){assertNull(restored.advance(.25f))}
        assertEquals(TechTrack.WEAPONS,restored.advance(.25f))
        assertTrue(restored.permits(M7Tech.turret(TurretType.LASER_S)))
        assertFalse(restored.permits(M7Tech.turret(TurretType.PLASMA_S)))
    }
    @Test fun campaignGatesProductionAndPurchasesButNotStarterRepair(){
        val s=GameState()
        s.initializePrologue()
        s.credits=100000
        assertTrue(s.techAllowed(M7Tech.turret(TurretType.KINETIC_L)))
        assertFalse(s.buyTurret(TurretType.PLASMA_S))
        assertFalse(s.buyShield(ShieldGenerator.BALANCED))
        assertFalse(s.setProductionGoal(CargoItem.HEAVY_FIGHTER,1))
        assertTrue(s.setProductionGoal(CargoItem.ARMOR_PANEL,4))
        assertTrue(s.setProductionGoal(CargoItem.REPAIR_DRONE,1))
        assertFalse(s.orderEquipment(M7EquipmentBlueprints.moduleKey(3,1)))
        s.prologue.restore("READY:0")
        s.technology.observe("S0",10)
        assertTrue(s.startTechnology(TechTrack.DEFENSE))
        repeat(180){s.technology.advance(.25f)}
        assertTrue(s.buyShield(ShieldGenerator.BALANCED))
    }
    @Test fun oldUnrestrictedGamesRetainExistingAccess(){
        val s=GameState()
        s.credits=100000
        assertTrue(s.buyTurret(TurretType.PLASMA_S))
        assertTrue(s.setProductionGoal(CargoItem.HEAVY_FIGHTER,1))
    }
    @Test fun pirateObservationCanBeUsedBeforeJumpAndPersists(){
        val s=GameState();s.initializePrologue();s.prologue.restore("SALVAGE:0")
        s.awardTechnologyData("P0",3)
        s.awardTechnologyData("P0",3)
        assertEquals(3,s.technology.data)
        assertFalse(s.canStartTechnology(TechTrack.WEAPONS))
        s.awardTechnologyData("S0",2)
        s.awardTechnologyData("F0",2)
        assertTrue(s.canStartTechnology(TechTrack.SENSORS))
        val copy=TechnologyLab();assertTrue(copy.restore(s.technology.encode()))
        assertFalse(copy.observe("P0",3))
    }
    @Test fun costsScaleByTrackWithoutChangingAcquiredLevels(){
        val lab=TechnologyLab()
        val costs=listOf(10,10,8,8,6,8)
        TechTrack.values().forEachIndexed{i,track->
            assertEquals(costs[i],lab.cost(track))
            lab.grant(TechRequirement(track,2))
            assertEquals(costs[i]*2,lab.cost(track))
        }
        assertEquals(150,costs.sum()*3)
        assertTrue(lab.restore("1|1,1,1,1,1,1|1|WEAPONS|44.75|S1"))
        assertEquals(TechTrack.WEAPONS,lab.advance(.25f))
        assertEquals(1,lab.data)
        assertEquals(2,lab.level(TechTrack.WEAPONS))
        assertEquals(20,lab.cost(TechTrack.WEAPONS))
    }
    @Test fun successfulStoryReportsAreUniqueAndSaveCompatible(){
        val s=GameState();s.initializePrologue()
        // Restore actual save records instead of accessing private setters.
        fun restoreResults(story:String,convoy:String){
            s.storyCampaign.restoreFleet("0,0,0,0;450,1000,1000,1000;0.0;"+story)
            s.convoyCampaign.restoreLocation("Персей;0;0;0;false;"+convoy)
            assertEquals(story,s.storyCampaign.missionResult)
            assertEquals(convoy,s.convoyCampaign.result)
        }
        restoreResults("Задание провалено: разведчик уничтожен","Конвой уничтожен")
        s.collectCampaignScience()
        assertEquals(0,s.technology.data)
        restoreResults("Разведчик спасён · благодарность 30 000 cr","Конвой доставлен: 3/3")
        repeat(3){s.collectCampaignScience()}
        assertEquals(4,s.technology.data)
        val restored=TechnologyLab()
        assertTrue(restored.restore(s.technology.encode()))
        assertFalse(restored.observe("C1",2))
        assertFalse(restored.observe("C2",2))
        assertFalse(restored.observe("C7",2))
    }
}
