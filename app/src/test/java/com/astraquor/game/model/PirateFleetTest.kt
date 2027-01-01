package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PirateFleetTest{
    private val system=GalaxyCatalog.systems.first{it.initialOwner==GalaxyOwner.PIRATE}
    private val origin=TrafficPoint(0.0,0.0,0.0)
    @Test fun ransomSurvivesSaveAndRefusalMakesRaidHostile(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(240){if(!fleet.demand(system.name))fleet.advance(1.0,system,origin,true,emptyList(),debris,{null},{})}
        assertTrue(fleet.demand(system.name))
        assertTrue(fleet.contacts(system.name).all{it.pirate&&!it.pirateHostile})
        val restored=PirateFleet();restored.restore(fleet.encode())
        assertTrue(restored.demand(system.name))
        assertTrue(restored.answer(system.name,false))
        assertTrue(restored.contacts(system.name).all{it.pirateHostile})
        assertFalse(restored.answer(system.name,true))
    }
    @Test fun cargoCanBeCollectedByRaiderWithoutDuplicatingLots(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val transport=TrafficContact(123,"Транспорт",true,0,TrafficHull(120,40.0,25.0),origin,0f,0f,TrafficPhase.TRANSIT,0,"","",freightKg=12_000)
        var releases=0
        repeat(240){
            if(fleet.contacts(system.name).sumOf{it.freightKg}==12_000L)return@repeat
            fleet.advance(1.0,system,origin,true,listOf(transport),debris,{
                if(releases++==0)IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=12} else null
            },{})
        }
        assertEquals(1,releases)
        val pirateMass=fleet.contacts(system.name).sumOf{it.freightKg}
        val remaining=debris.contacts(system.id).sumOf{(it.lots[CargoItem.STEEL]?:0)*1000L}
        assertEquals(12_000L,pirateMass+remaining)
    }
    @Test fun galaxyRaidsRunInMultipleSectorsWithoutPlayer(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val current=GalaxyCatalog.systems.first()
        val visited=mutableSetOf<Int>()
        repeat(650){
            fleet.advanceGalaxy(1.0,current,origin,false,{emptyList()},debris,{_,_->null},{})
            val active=GalaxyCatalog.systems.filter{fleet.contacts(it.name).any{c->!fleet.isBaseGuard(c.id)}}
            assertTrue(active.size<=PirateFleet.MAX_GALAXY_RAIDS)
            visited.addAll(active.map{it.id})
        }
        val occupied=GalaxyCatalog.systems.filter{fleet.contacts(it.name).any{c->!fleet.isBaseGuard(c.id)}}
        assertTrue(visited.size>=2)
        val ids=occupied.flatMap{fleet.contacts(it.name).map{c->c.id}}
        assertEquals(ids.size,ids.distinct().size)
        val copy=PirateFleet();copy.restore(fleet.encode())
        assertEquals(ids,occupied.flatMap{copy.contacts(it.name).map{c->c.id}})
    }
    @Test fun newGalaxySessionCannotSpawnImmediateRaid(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(89){fleet.advanceGalaxy(1.0,system,origin,true,{emptyList()},debris,{_,_->null},{})}
        assertTrue(GalaxyCatalog.systems.all{fleet.contacts(it.name).none{c->!fleet.isBaseGuard(c.id)}})
        assertFalse(fleet.demand(system.name))
    }
    @Test fun garrisonReactByDistanceWithoutUsingRaidSlots(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val home=GalaxyCatalog.get(PirateBase.SECTOR)
        val b=PirateBase.body
        fun step(distance:Double){
            val player=TrafficPoint(b.x+b.radius+distance,b.y,b.z)
            fleet.advanceGalaxy(1.0,home,player,false,{emptyList()},debris,{_,_->null},{})
        }
        for((distance,count) in listOf(5000.0 to 4,20000.0 to 2,45000.0 to 1,70000.0 to 0)){
            step(distance)
            val guards=fleet.contacts(home.name).filter{fleet.isBaseGuard(it.id)}
            assertEquals(PirateFleet.GUARD_COUNT,guards.size)
            assertEquals(count,guards.count{it.pirateHostile})
            assertTrue(guards.all{it.pirate&&it.position.distance(TrafficPoint(b.x,b.y,b.z))>b.radius})
            assertTrue(GalaxyCatalog.systems.filter{it.name!=home.name}.none{other->fleet.contacts(other.name).any{fleet.isBaseGuard(it.id)}})
        }
    }
    @Test fun garrisonLossPersistsAndReplacementIsDelayed(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val home=GalaxyCatalog.get(PirateBase.SECTOR)
        val b=PirateBase.body
        val player=TrafficPoint(b.x+b.radius+70000.0,b.y,b.z)
        fun step(f:PirateFleet){f.advanceGalaxy(1.0,home,player,false,{emptyList()},debris,{_,_->null},{})}
        step(fleet)
        val id=PirateFleet.GUARD_FIRST_ID
        assertTrue(fleet.damage(id,Int.MAX_VALUE))
        val restored=PirateFleet();restored.restore(fleet.encode())
        assertTrue(restored.contacts(home.name).none{it.id==id})
        repeat(120){step(restored)}
        assertTrue(restored.contacts(home.name).none{it.id==id})
        repeat(121){step(restored)}
        assertTrue(restored.contacts(home.name).any{it.id==id})
    }
    @Test fun legacyRaidOnlySaveInitializesGarrisonWithoutDroppingRaids(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(240){if(!fleet.demand(system.name))fleet.advance(1.0,system,origin,true,emptyList(),debris,{null},{})}
        val save=fleet.encode().substringBeforeLast('|')
        val restored=PirateFleet();restored.restore(save)
        assertTrue(restored.demand(system.name))
        val before=fleet.contacts(system.name).map{it.id}
        assertEquals(before,restored.contacts(system.name).map{it.id})
        restored.advanceGalaxy(1.0,system,origin,false,{emptyList()},debris,{_,_->null},{})
        assertEquals(4,restored.contacts(PirateBase.SECTOR).count{restored.isBaseGuard(it.id)})
    }
    @Test fun tutorialRaidSurvivesSaveAndStaysHostileDuringBattle(){
        val fleet=PirateFleet()
        val system=GalaxyCatalog.get(PrologueProgress.START_SECTOR)
        val origin=TrafficPoint(0.0,0.0,0.0)
        assertTrue(fleet.spawnTutorial(system,origin))
        assertFalse(fleet.spawnTutorial(system,origin))
        val raider=fleet.contacts(system.name).single()
        assertEquals(PirateFleet.TUTORIAL_ID,raider.id)
        assertTrue(raider.pirateHostile)
        assertEquals(40,fleet.manifest(raider.id)!![CargoItem.ARMOR_PANEL.ordinal])
        val restored=PirateFleet();restored.restore(fleet.encode())
        val debris=CargoDebris()
        repeat(200){restored.advanceGalaxy(1.0,system,origin,false,{emptyList()},debris,{_,_->null},true,{})}
        assertTrue(restored.contacts(system.name).single().pirateHostile)
        assertTrue(restored.damage(raider.id,Int.MAX_VALUE))
        assertTrue(restored.contacts(system.name).isEmpty())
    }
    @Test fun surrenderedPirateCargoIsRemovedAndPersists(){
        val fleet=PirateFleet()
        val start=GalaxyCatalog.get(PrologueProgress.START_SECTOR)
        assertTrue(fleet.spawnTutorial(start,origin))
        val id=fleet.contacts(start.name).single().id
        val goods=fleet.manifest(id)!!
        assertTrue(goods.any{it>0})
        assertArrayEquals(goods,fleet.jettisonCargo(id)!!)
        assertTrue(fleet.manifest(id)!!.all{it==0})
        assertNull(fleet.jettisonCargo(id))
        val copy=PirateFleet();copy.restore(fleet.encode())
        assertTrue(copy.manifest(id)!!.all{it==0})
    }
    @Test fun naturalRaidDoesNotLoseHostilityWhenBattleStarts(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(240){if(!fleet.demand(system.name))fleet.advance(1.0,system,origin,true,emptyList(),debris,{null},{})}
        assertTrue(fleet.answer(system.name,false))
        repeat(10){fleet.advanceGalaxy(1.0,system,origin,false,{emptyList()},debris,{_,_->null},{})}
        assertTrue(fleet.contacts(system.name).any{it.pirateHostile})
    }
}
