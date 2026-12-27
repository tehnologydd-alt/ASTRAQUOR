package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class GroupThreatTest{
    private fun rating(points:Double)=CombatRating(points*.45,points*.35,points*.10,points*.10)
    private val key=ThreatGroupKey(ThreatGroupKind.MISSION,1,-1,true)
    private fun member(id:Int,points:Double)=ThreatMember(id,key,rating(points))

    @Test fun allFiveThresholdsUseRelativeEquipmentPower(){
        assertEquals(ThreatTier.I,ThreatTier.forRatio(.4999))
        assertEquals(ThreatTier.II,ThreatTier.forRatio(.5))
        assertEquals(ThreatTier.II,ThreatTier.forRatio(.8499))
        assertEquals(ThreatTier.III,ThreatTier.forRatio(.85))
        assertEquals(ThreatTier.III,ThreatTier.forRatio(1.2499))
        assertEquals(ThreatTier.IV,ThreatTier.forRatio(1.25))
        assertEquals(ThreatTier.IV,ThreatTier.forRatio(1.9999))
        assertEquals(ThreatTier.V,ThreatTier.forRatio(2.0))
    }
    @Test fun groupSumsUnroundedUniqueShipsAndCanExceedOneHundred(){
        val player=rating(50.0)
        val a=ThreatAnalyzer.assess(player,listOf(member(1,24.0))).single()
        val b=ThreatAnalyzer.assess(player,listOf(member(1,24.0),member(2,24.0),member(2,24.0))).single()
        assertEquals(ThreatTier.I,a.tier)
        assertEquals(ThreatTier.III,b.tier)
        assertEquals(2,b.observedCount)
        assertEquals(48.0,b.power,.001)
        val big=ThreatAnalyzer.assess(player,(1..4).map{member(it,30.5)}).single()
        assertEquals(122.0,big.power,.001)
        assertEquals(ThreatTier.V,big.tier)
        assertEquals(big.power,ThreatAnalyzer.assess(rating(85.0),(1..4).map{member(it,30.5)}).single().power,.001)
    }
    @Test fun combinedHeaderCountsAllHostileGroupsWithoutNeutralPatrols(){
        val player=rating(50.0)
        val other=key.copy(id=2)
        val neutral=key.copy(id=3,hostile=false)
        val groups=ThreatAnalyzer.assess(player,listOf(member(1,35.0),
            ThreatMember(2,other,rating(35.0)),ThreatMember(3,neutral,rating(80.0))))
        val summary=ThreatAnalyzer.combinedHostiles(player,groups)!!
        assertEquals(setOf(1,2),summary.memberIds)
        assertEquals(70.0,summary.power,.001)
        assertEquals(ThreatTier.IV,summary.tier)
        assertNull(ThreatAnalyzer.combinedHostiles(player,groups.filter{!it.key.hostile}))
    }
    @Test fun partialScansAndMissingFitsAreNotFalseCertainty(){
        val incomplete=ThreatAnalyzer.assess(rating(50.0),
            listOf(ThreatMember(1,key,rating(30.0),4),ThreatMember(2,key,null,4))).single()
        assertEquals(ThreatTier.II,incomplete.tier)
        assertTrue(incomplete.incomplete)
        assertEquals("≥II",incomplete.rankText)
        assertEquals("2/4",incomplete.countText)
        val unknown=ThreatAnalyzer.assess(rating(50.0),listOf(ThreatMember(3,key,null))).single()
        assertNull(unknown.tier);assertNull(unknown.ratio);assertEquals("?",unknown.rankText)
    }
    @Test fun realPatrolGroupsUseOnlyDetectedLivingShipsAndNeverAlertForNeutral(){
        val fit=NpcShipyard.commission(111,FleetHullKey(1,false,1))
        fun contact(id:Int,x:Double,faction:Int=1)=TrafficContact(id,"Patrol",false,1,
            TrafficHull(60,30.0,18.0),TrafficPoint(x,0.0,0.0),0f,0f,TrafficPhase.TRANSIT,-1,"","Patrol",
            loadout=fit,faction=faction,squadId=50,squadSize=3)
        val input=listOf(contact(100,1000.0),contact(101,22000.0),contact(102,3000.0).copy(hullFraction=0f),
            contact(103,4000.0,2),contact(104,5000.0).copy(civilian=true),contact(105,5000.0).copy(phase=TrafficPhase.SERVICE))
        val groups=ThreatAnalyzer.traffic(rating(50.0),input,FlightMotion.Pose(),{false},{null})
        assertEquals(2,groups.size) // same squad ID in different factions stays separate
        assertTrue(groups.none{it.key.hostile})
        val first=groups.first{it.key.faction==1}
        assertEquals(setOf(100),first.memberIds);assertEquals("1/3",first.countText)
        assertTrue(first.incomplete)
        val detected=ThreatAnalyzer.traffic(rating(50.0),input,FlightMotion.Pose(x=3000.0),{it==100||it==101},{null})
        val foe=detected.single{it.key.hostile}
        assertEquals(setOf(100,101),foe.memberIds)
        assertEquals(2*fit.combatRating.points,foe.power,.001)
    }
    @Test fun huntThreatTracksCompositionAndUpgradesWithoutChangingEnemies(){
        val s=GameState();val p=s.pose
        s.huntCampaign.restore("true;refuse;;${s.sector};${p.x+3000.0},${p.y+1400.0},${p.z};0.0;;;true")
        val original=s.observedThreatGroups().single{it.key.hostile}
        assertEquals(4,original.observedCount)
        val before=original.power
        s.installed[0]=true
        val afterUpgrade=s.observedThreatGroups().single{it.key.hostile}
        assertEquals(before,afterUpgrade.power,.001)
        assertTrue(afterUpgrade.ratio!!<original.ratio!!)
        assertTrue(s.huntCampaign.damage(930003,1_000_000))
        val survivors=s.observedThreatGroups().single{it.key.hostile}
        assertEquals(3,survivors.observedCount)
        assertTrue(survivors.power<before)
        s.huntCampaign.restore("true;refuse;;${s.sector};${p.x+100000.0},${p.y},${p.z};0.0;;;true")
        assertTrue(s.observedThreatGroups().none{it.key.hostile})
    }
    @Test fun trainingGroupDoesNotInventStatsForVisualDummies(){
        val s=GameState()
        s.beginBattle()
        val dummy=s.observedThreatGroups().single()
        assertEquals(3,dummy.observedCount);assertNull(dummy.tier)
        s.battle=false; // Test fixture: encounter has already ended.
        
        s.beginBattle(individual=true)
        val fitted=s.observedThreatGroups().single()
        assertEquals(3,fitted.ratedCount);assertNotNull(fitted.tier)
    }
}
