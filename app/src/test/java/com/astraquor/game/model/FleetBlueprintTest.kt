package com.astraquor.game.model

import com.astraquor.game.render.CivilianFleet
import com.astraquor.game.render.RaceFleet
import org.junit.Assert.*
import org.junit.Test

class FleetBlueprintTest{
    @Test fun allFortyEightBlueprintsMatchPhysicalModelsAndInstalledWeapons(){
        val keys=mutableSetOf<FleetHullKey>()
        for(faction in 0..3)for(civilian in listOf(false,true)){
            val models=if(civilian)CivilianFleet.ships(faction) else RaceFleet.ships(faction)
            models.forEachIndexed{i,ship->
                val bp=FleetBlueprints.get(faction,civilian,i)
                keys.add(bp.key)
                assertEquals(ship.name,bp.name)
                assertEquals(ship.lengthMeters,bp.length)
                assertEquals(ShipSizeClass.forLength(bp.length),bp.size)
                assertTrue(bp.beam>0&&bp.height>0&&bp.role.isNotBlank())
                assertEquals(ship.hardpoints.size,bp.turretSlots.size)
                assertEquals(ship.missileCells.size,bp.missileCells)
                assertEquals(ship.nozzles.size,bp.nozzles)
                assertEquals(ship.hardpoints.count{!it.inverted},bp.upperTurrets)
                assertEquals(ship.hardpoints.count{it.inverted},bp.lowerTurrets)
                bp.turretSlots.forEachIndexed{n,slot->
                    assertEquals(ship.hardpoints[n].id,slot.id)
                    val expected=if(civilian)CivilianFleet.weapons(i)[n] else ship.hardpoints[n].type
                    assertEquals(expected,slot.standard)
                    assertTrue(TurretType.values().filter{slot.accepts(it)}.all{it.mount==slot.mount})
                    assertTrue(slot.accepts(slot.standard))
                }
                assertEquals(bp.size.ordinal+1,bp.slots(FleetSystem.SHIELD))
                assertEquals(bp.systemSlots.size,bp.systemSlots.map{it.id}.distinct().size)
                assertTrue(bp.systemSlots.all{it.hullClass==bp.size})
                assertTrue(bp.slots(FleetSystem.REACTOR)>0&&bp.slots(FleetSystem.DRIVE)>0)
                assertTrue(bp.missileCells<=4)
            }
        }
        assertEquals(48,keys.size)
    }
    @Test fun freightRemainsCompatibleAndOtherStorageIsNotFreight(){
        for(f in 0..3){
            val shuttle=FleetBlueprints.get(f,true,0)
            val transport=FleetBlueprints.get(f,true,1)
            val hauler=FleetBlueprints.get(f,true,2)
            val liner=FleetBlueprints.get(f,true,3)
            assertEquals(120_000L,transport.cargo.massKg)
            assertEquals(600_000L,hauler.cargo.massKg)
            assertTrue(transport.cargo.freight&&hauler.cargo.freight)
            assertFalse(shuttle.cargo.freight);assertFalse(liner.cargo.freight)
            assertTrue(shuttle.passengers>0&&liner.passengers>shuttle.passengers)
            assertTrue(transport.cargo.volumeLitres>0&&hauler.cargo.volumeLitres>transport.cargo.volumeLitres)
            for(i in 0..5)assertFalse(FleetBlueprints.get(f,false,i).cargo.freight)
        }
        assertEquals(0L,FleetBlueprints.get(1,false,0).cargo.massKg)
        assertTrue(FleetBlueprints.get(1,false,4).flightDeck)
    }
    @Test fun activeRoutesUseBlueprintSpeedAndFreightCapacities(){
        val route=com.astraquor.game.render.AltairTraffic.create()
        val world=AltairWorld{route}
        world.advance(.1f)
        for(c in route.craft){
            val bp=FleetBlueprints.get(SectorTraffic.OWNER_FACTION,c.civilian,c.modelIndex)
            assertEquals(c.loadout!!.cruiseSpeed.toDouble(),c.cruiseSpeed,.001)
            assertEquals(bp.key,c.loadout.key)
            val contact=world.contacts.first{it.id==c.id}
            assertTrue(contact.freightKg<=(if(bp.cargo.freight)bp.cargo.massKg else 0L))
        }
    }
}
