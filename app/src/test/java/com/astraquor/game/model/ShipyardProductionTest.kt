package com.astraquor.game.model

import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class ShipyardProductionTest{
    private fun stocked():StationEconomy=StationEconomy().apply{fill(this)}
    private fun fill(m:StationEconomy){
        for(item in CargoItem.values().filter{it.tradeable})assertTrue(m.put(0,item,500))
    }
    @Test fun reservationIsAtomicAndNoPlayerOrStationMoneyIsDebited(){
        val market=stocked()
        val steel=market.quantity(0,CargoItem.STEEL)
        assertFalse(market.takeBatch(0,mapOf(CargoItem.STEEL to 1,CargoItem.COBALT_ALLOY to StationEconomy.LIMIT)))
        assertEquals(steel,market.quantity(0,CargoItem.STEEL))
        val before=CargoItem.values().associateWith{market.quantity(0,it)}
        val funds=market.balance(0)
        val yard=ShipyardProduction()
        repeat(8){yard.advance(1.0,market)}
        val first=yard.orders.single()
        assertEquals(YardPhase.HULL,first.phase)
        assertEquals(funds,market.balance(0))
        for(item in CargoItem.values())assertEquals(before.getValue(item)-(first.recipe.total[item]?:0),market.quantity(0,item))
        repeat(first.recipe.hullSeconds.toInt()){yard.advance(1.0,market)}
        assertEquals(YardPhase.SYSTEMS,yard.orders.first().phase)
        repeat(first.recipe.systemSeconds.toInt()){yard.advance(1.0,market)}
        assertEquals(YardPhase.READY,yard.orders.first().phase)
        assertEquals(first.loadout,yard.ready.first().loadout)
        assertEquals(funds,market.balance(0))
        assertTrue(yard.markDeployed(first.serial));assertFalse(yard.markDeployed(first.serial))
    }
    @Test fun shortageBlocksProductionAndFabricationUsesRealInputs(){
        val m=StationEconomy()
        CargoItem.values().forEach{item->val n=m.quantity(0,item);if(n>0)assertTrue(m.take(0,item,n))}
        val y=ShipyardProduction()
        repeat(60){y.advance(1.0,m)}
        assertEquals(ShipyardProduction.wave.size,y.waiting);assertEquals(0,y.building)
        assertTrue(y.missing(y.orders.first(),m).isNotEmpty())
        assertEquals(0,m.quantity(0,CargoItem.CELL))
        assertFalse(m.fabricate(0,CargoItem.CELL,mapOf(CargoItem.NICKEL_ALLOY to 1,CargoItem.COPPER to 1)))
        assertTrue(m.put(0,CargoItem.NICKEL_ALLOY,1));assertTrue(m.put(0,CargoItem.COPPER,1))
        assertTrue(m.fabricate(0,CargoItem.CELL,mapOf(CargoItem.NICKEL_ALLOY to 1,CargoItem.COPPER to 1)))
        assertEquals(1,m.quantity(0,CargoItem.CELL));assertEquals(0,m.quantity(0,CargoItem.COPPER))
        assertEquals(0,m.quantity(0,CargoItem.NICKEL_ALLOY))
    }
    @Test fun saveDuringConstructionDoesNotReserveTwice(){
        val a=ShipyardProduction();val ma=stocked()
        repeat(15){a.advance(1.0,ma)}
        val b=ShipyardProduction();val mb=StationEconomy()
        assertTrue(b.restore(a.encode()));assertTrue(mb.restore(ma.encode()))
        repeat(110){a.advance(1.0,ma);b.advance(1.0,mb)}
        assertEquals(a.encode(),b.encode());assertEquals(ma.encode(),mb.encode())
        assertEquals(a.orders.map{it.loadout},b.orders.map{it.loadout})
    }
    @Test fun completedShipWaitsForFreePortThenJoinsRealTraffic(){
        val a=AltairWorld();fill(a.market)
        val port=StationPortLayout.ports(0).first{it.size==ShipSizeClass.S}
        repeat(450){a.advance(.1f,port)}
        val order=a.shipyard.orders.first()
        assertEquals(YardPhase.READY,order.phase)
        assertFalse(a.contacts.any{it.id==order.serial})
        repeat(20){a.advance(.1f)}
        assertEquals(YardPhase.DEPLOYED,a.shipyard.orders.first().phase)
        val contact=a.contacts.first{it.id==order.serial}
        assertEquals(order.loadout,contact.loadout)
        assertEquals(ShipSizeClass.S,contact.hull.size)
        assertEquals(0,contact.station)
        assertFalse(a.canReserve(port))
        // Both original and new units use the same berth gate. Save the
        // launched vessel with exact clock, material stocks and equipment.
        val b=AltairWorld()
        assertTrue(b.market.restore(a.market.encode()))
        assertTrue(b.restoreTraffic(a.encodeTraffic()))
        repeat(1000){
            a.advance(.1f);b.advance(.1f)
            assertEquals(a.contacts,b.contacts)
            val busy=a.contacts.filter{it.phase!=TrafficPhase.TRANSIT&&it.phase!=TrafficPhase.MINING}.map{it.station to it.portLabel}
            assertEquals(busy.size,busy.distinct().size)
        }
        assertEquals(a.market.encode(),b.market.encode())
        assertEquals(a.encodeTraffic(),b.encodeTraffic())
        assertTrue(a.contacts.size in 15..(14+ShipyardProduction.wave.size))
    }
    @Test fun oldTrafficSaveIsStillReadable(){
        val a=AltairWorld();a.advance(.1f)
        val old=a.encodeTraffic().substringBefore('|')
        val b=AltairWorld()
        assertTrue(b.restoreTraffic(old))
        assertTrue(b.shipyard.orders.isEmpty())
        assertEquals(old,b.encodeTraffic().substringBefore('|'))
    }
    @Test fun freighterDoesNotExportReservedComponents(){
        val m=StationEconomy()
        val count=m.quantity(0,CargoItem.FRAME)
        val manifest=IntArray(CargoItem.values().size)
        m.load(0,2,manifest,120_000L,reserved=mapOf(CargoItem.FRAME to count))
        assertEquals(0,manifest[CargoItem.FRAME.ordinal])
        assertEquals(count,m.quantity(0,CargoItem.FRAME))
    }
}
