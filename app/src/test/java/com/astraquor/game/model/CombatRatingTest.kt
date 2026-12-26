package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CombatRatingTest{
    private fun bounded(r:CombatRating){
        assertTrue(r.level in 1..100)
        assertTrue(r.firepower in 0.0..45.0)
        assertTrue(r.defense in 0.0..35.0)
        assertTrue(r.mobility in 0.0..10.0)
        assertTrue(r.support in 0.0..10.0)
    }
    @Test fun ratingTracksActualM7EquipmentNotDamageCreditsOrExperience(){
        val s=GameState();val initial=s.combatRating
        bounded(initial)
        s.hp=1;s.armor=0;s.shield=0;s.energy=0;s.credits=0;s.kills+=100
        assertEquals(initial,s.combatRating)
        s.turretStock[TurretType.PLASMA_L.ordinal]=100
        assertEquals(initial,s.combatRating)
        s.turretSlots.indices.forEach{s.turretSlots[it]=null}
        assertTrue(s.combatRating.firepower<initial.firepower)
        assertTrue(s.combatRating.level<initial.level)
        s.restoreArmorPlate(ArmorPlate.HEAVY);s.upgrades[2]=10
        assertTrue(s.combatRating.defense>initial.defense)
        s.restoreEngine(EngineType.HEAVY);s.upgrades[5]=10
        assertTrue(s.combatRating.mobility>initial.mobility)
        s.restoreReactor(ReactorType.HEAVY);s.upgrades[4]=10
        assertTrue(s.combatRating.support>initial.support)
    }
    @Test fun scientificScannerDoesNotChangeCombatRating(){
        val s=GameState();val initial=s.combatRating
        s.restoreScanner(ScannerType.values().maxByOrNull{it.resolution}!!)
        s.upgrades[6]=10
        assertEquals(initial,s.combatRating)
    }
    @Test fun missileReserveIsCappedAndUninstalledWeaponsDoNotCount(){
        val s=GameState();val initial=s.combatRating
        s.missileStock[MissileType.HEAVY.ordinal]=8
        assertEquals(initial,s.combatRating)
        s.installed[1]=true
        val armed=s.combatRating
        assertTrue(armed.firepower>initial.firepower)
        s.missileStock[MissileType.HEAVY.ordinal]=999
        assertEquals(armed,s.combatRating)
        s.missileCells.indices.forEach{s.missileCells[it]=null};s.missileStock.fill(0)
        assertEquals(initial,s.combatRating)
        s.fighters.restoreHull(FighterWing.Kind.HEAVY,0,0)
        assertTrue(s.combatRating.firepower<initial.firepower)
    }
    @Test fun npcUsesActualFittingAndDoesNotScaleWithM7(){
        val key=FleetHullKey(1,false,5)
        val fit=NpcShipyard.commission(1200,key)
        val before=fit.combatRating
        bounded(before)
        assertEquals(before,NpcShipyard.assemble(fit.serial,FleetBlueprints.get(key.faction,key.civilian,key.index)).combatRating)
        assertTrue(fit.copy(weapons=emptyMap(),missiles=emptyList()).combatRating.firepower<before.firepower)
        val low=fit.copy(shields=fit.shields.map{ShieldGenerator.BASIC},armor=fit.armor.map{ArmorPlate.BASIC})
        val high=fit.copy(shields=fit.shields.map{ShieldGenerator.HEAVY},armor=fit.armor.map{ArmorPlate.HEAVY})
        assertTrue(high.combatRating.defense>low.combatRating.defense)
        val s=GameState();s.restoreReactor(ReactorType.HEAVY);s.upgrades[4]=10
        assertEquals(before,fit.combatRating)
        assertNull(CombatTarget(1,"Учебная цель",0f,0f,0f).combatRating)
    }
    @Test fun fullyEquippedM7OutranksSampledIndividualMilitaryFits(){
        val s=GameState()
        val initial=s.combatRating
        s.restoreArmorPlate(ArmorPlate.HEAVY);s.upgrades[2]=10
        s.restoreShieldGenerator(ShieldGenerator.HEAVY);s.upgrades[3]=10
        s.restoreReactor(ReactorType.HEAVY);s.upgrades[4]=10
        s.restoreEngine(EngineType.HEAVY);s.upgrades[5]=10
        s.restoreScanner(ScannerType.values().maxByOrNull{it.resolution}!!)
        s.installed[0]=true;s.installed[1]=true;s.installed[9]=true;s.installed[10]=true
        s.missileStock[MissileType.HEAVY.ordinal]=8
        s.turretSlots.indices.forEach{i->
            s.turretSlots[i]=TurretType.values().filter{WeaponLayout.compatible(i,it)}.maxByOrNull{it.damagePerSecond}
        }
        val rated=s.combatRating
        assertTrue(rated.level>initial.level)
        for(f in 0..3)for(i in 0..5)for(serial in 1..4){
            val fit=NpcShipyard.commission(serial,FleetHullKey(f,false,i))
            assertTrue("M7 ${rated.level}, NPC ${fit.key}: ${fit.combatRating.level}",rated.points>fit.combatRating.points)
        }
    }
    @Test fun allFactionFitsHaveBoundedRatings(){
        val player=GameState().combatRating
        for(f in 0..3)for(civil in listOf(false,true))for(i in 0..5)for(serial in 1..4){
            val fit=NpcShipyard.commission(serial,FleetHullKey(f,civil,i))
            bounded(fit.combatRating)
            if(!civil&&fit.size==ShipSizeClass.S)assertTrue(fit.combatRating.level<player.level)
        }
    }
}
