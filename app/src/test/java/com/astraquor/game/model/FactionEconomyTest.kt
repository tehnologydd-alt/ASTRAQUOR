package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import org.junit.Assert.*
import org.junit.Test

class FactionEconomyTest {
    @Test fun actualRolesDetermineStocksAndDemandTransfersConserveCargo(){
        val roles=listOf(StationKind.REFINERY,StationKind.TRADE)
        val m=StationEconomy(roles,plannedProduction=true)
        val iron=CargoItem.IRON_ORE
        val original=CargoItem.values().map{m.quantity(0,it)+m.quantity(1,it)}
        assertEquals(800,m.quantity(0,iron))
        assertEquals(1800,m.quantity(1,iron))
        val cargo=IntArray(CargoItem.values().size)
        val cash=listOf(m.balance(0),m.balance(1))
        m.loadForDemand(1,0,cargo,FleetCargo(120_000,240_000,true))
        val mass=CargoItem.values().sumOf{it.kg.toLong()*cargo[it.ordinal]}
        assertTrue(mass in 1L..120_000L)
        assertTrue(cargo[iron.ordinal]<=400)
        assertEquals(original,CargoItem.values().map{m.quantity(0,it)+m.quantity(1,it)+cargo[it.ordinal]})
        assertEquals(cash,listOf(m.balance(0),m.balance(1)))
        assertEquals(mass,m.unload(0,cargo))
        assertTrue(cargo.all{it==0})
        assertEquals(original,CargoItem.values().map{m.quantity(0,it)+m.quantity(1,it)})
        val raw=m.quantity(0,iron)
        val steel=m.quantity(0,CargoItem.STEEL)
        val tradeSteel=m.quantity(1,CargoItem.STEEL)
        repeat(15){m.advance(1.0)}
        assertEquals(raw-16,m.quantity(0,iron))
        assertEquals(steel+8,m.quantity(0,CargoItem.STEEL))
        assertEquals(tradeSteel,m.quantity(1,CargoItem.STEEL))
        val restored=StationEconomy(roles,plannedProduction=true)
        assertTrue(restored.restore(m.encode()))
        assertEquals(m.encode(),restored.encode())
        assertFalse(StationEconomy().restore(m.encode()))
    }

    @Test fun freightLossAndMarketSurviveSaveAndLegacyMigration(){
        val sector=VegaStations.SECTOR
        val route=FactionTraffic.create(sector)
        val world=FactionSectorWorld(sector,route)
        val legacy=route.craft.joinToString(";"){
            "${it.id}:0.0:${NpcMaintenance(requireNotNull(it.loadout)).encode()}"
        }
        assertTrue(world.restore(legacy))
        assertTrue(world.contacts.all{it.freightKg==0L})
        world.advance(.1f)
        val cargo=world.contacts.first{it.freightKg>0}
        val initial=world.encode()
        val fields=initial.split('|',limit=4)
        val legacyIds=route.craft.map{it.id}.toSet()
        val v2="2|"+fields[1]+"|"+fields[2]+"|"+fields[3].split(';')
            .map{it.split(':')}.filter{it[0].toInt() in legacyIds}.joinToString(";"){it.take(4).joinToString(":")}
        val migrated=FactionSectorWorld(sector,route)
        assertTrue(migrated.restore(v2))
        assertEquals(world.market.encode(),migrated.market.encode())
        assertEquals(cargo.freightKg,migrated.contacts.first{it.id==cargo.id}.freightKg)
        val restored=FactionSectorWorld(sector,route)
        assertTrue(restored.restore(initial))
        assertEquals(initial,restored.encode())
        assertEquals(cargo.freightKg,restored.contacts.first{it.id==cargo.id}.freightKg)
        val market=restored.market.encode()
        assertTrue(restored.damage(cargo.id,1_000_000))
        assertEquals(market,restored.market.encode())
        assertTrue(restored.contacts.none{it.id==cargo.id})
        val saved=restored.encode()
        assertTrue(world.restore(saved))
        assertEquals(saved,world.encode())
        assertTrue(world.contacts.none{it.id==cargo.id})
    }
}
