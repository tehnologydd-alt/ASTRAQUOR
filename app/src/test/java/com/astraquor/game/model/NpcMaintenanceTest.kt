package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

class NpcMaintenanceTest{
    private fun stocked()=StationEconomy().apply{
        for(station in 0..3)for(item in CargoItem.values().filter{it.tradeable})put(station,item,500)
    }
    @Test fun legacySavesPreserveDamageFractionAndFiniteAmmoAcrossFactionBalance(){
        for(faction in 0..3){
            val f=NpcShipyard.commission(4701,FleetHullKey(faction,false,5))
            val oldArmor=f.baseMaxArmor*3/5
            val oldShield=f.baseMaxShield*2/5
            val oldHull=f.maxHull*3/4
            val oldLedger=listOf(0,oldHull,oldArmor,oldShield,1.5,0.0,0.0,0.0,0.0,0,12,0)
            val h=NpcMaintenance(f)
            assertTrue(h.restore(oldLedger.joinToString(",")))
            assertEquals(oldHull,h.hull)
            assertEquals((oldArmor.toDouble()*f.maxArmor/f.baseMaxArmor).roundToInt(),h.armor)
            assertEquals((oldShield.toDouble()*f.maxShield/f.baseMaxShield).roundToInt(),h.shield)
            assertEquals(12L,h.repairedPoints)
            assertEquals(0,h.missilesRemaining)
            // The new tagged ledger must not be scaled a second time.
            val saved=h.encode()
            val loaded=NpcMaintenance(f)
            assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
            // A full pre-balance ship is still full after migration. Old 11-field
            // records predate finite ammo and retain their previous compatibility.
            val full=listOf(0,f.maxHull,f.baseMaxArmor,f.baseMaxShield,0,0,0,0,0,0,0)
            assertTrue(loaded.restore(full.joinToString(",")))
            assertEquals(f.maxShield,loaded.shield);assertEquals(f.maxArmor,loaded.armor)
            assertEquals(f.missiles.size.coerceAtMost(4),loaded.missilesRemaining)
            val dead=listOf(0,0,0,0,0,0,0,0,0,0,0,0)
            assertTrue(loaded.restore(dead.joinToString(",")))
            assertFalse(loaded.alive);assertEquals(0,loaded.hull)
        }
    }
    @Test fun repairConsumesOnlyRealPlatesAndNeverRevivesDestroyedShips(){
        val f=NpcShipyard.commission(41,FleetHullKey(2,true,1))
        val m=stocked()
        val h=NpcMaintenance(f)
        val money=m.balance(1)
        h.damage(f.maxShield+f.maxArmor*100/(100-f.armorResistance)+800)
        assertTrue(h.damaged);assertTrue(h.hull<f.maxHull)
        val need=h.platesNeeded
        val before=m.quantity(1,CargoItem.ARMOR_PANEL)
        repeat(need*16+10){h.service(1,.1,m)}
        assertEquals(f.maxHull,h.hull);assertEquals(f.maxArmor,h.armor)
        assertEquals(before-need,m.quantity(1,CargoItem.ARMOR_PANEL))
        assertEquals(money,m.balance(1))
        assertTrue(h.damage(Int.MAX_VALUE))
        repeat(100){h.service(1,.1,m)}
        assertFalse(h.alive);assertEquals(0,h.hull)
    }
    @Test fun missingPartsLeaveDamageAndBoundedWait(){
        val fit=NpcShipyard.commission(212,FleetHullKey(2,false,2))
        val h=NpcMaintenance(fit);val m=StationEconomy()
        val n=m.quantity(0,CargoItem.ARMOR_PANEL);assertTrue(m.take(0,CargoItem.ARMOR_PANEL,n))
        h.damage(fit.maxShield+300)
        assertTrue(h.damaged)
        val armor=h.armor
        assertTrue(h.service(0,.1,m))
        repeat(160){h.service(0,.1,m)}
        assertFalse(h.service(0,.1,m));assertEquals(armor,h.armor)
        assertTrue(m.put(0,CargoItem.ARMOR_PANEL,1))
        repeat(16){h.service(0,.1,m)}
        assertTrue(h.armor>armor||!h.damaged)
    }
    @Test fun allFortyHullTypesKeepSlotsAndMirrorBanksThroughRefits(){
        for(faction in 0..3)for(civilian in listOf(true,false))for(i in 0..5){
            val bp=FleetBlueprints.get(faction,civilian,i)
            val base=NpcShipyard.commission(901+i,bp.key)
            var current=base
            var count=0
            while(true){
                val job=NpcRefits.next(current)?:break
                val fit=job.fit
                assertNotEquals(current,fit);assertTrue(job.materials.values.all{it>0})
                assertEquals(base.key,fit.key);assertEquals(base.size,fit.size)
                assertEquals(base.missiles,fit.missiles);assertEquals(base.weapons.keys,fit.weapons.keys)
                assertEquals(base.shields.size,fit.shields.size);assertEquals(base.reactors.size,fit.reactors.size)
                assertEquals(base.armor.size,fit.armor.size);assertEquals(base.drives.size,fit.drives.size)
                assertEquals(base.scanners.size,fit.scanners.size)
                bp.turretSlots.forEach{assertTrue(it.accepts(fit.weapon(it.id)!!))}
                bp.turretSlots.groupBy{it.bank}.values.forEach{bank->assertEquals(1,bank.map{fit.weapon(it.id)}.distinct().size)}
                if(fit.size<ShipSizeClass.L){
                    assertFalse(EngineType.HEAVY in fit.drives);assertFalse(ArmorPlate.HEAVY in fit.armor)
                    assertFalse(ReactorType.HEAVY in fit.reactors);assertFalse(ShieldGenerator.HEAVY in fit.shields)
                }
                current=fit
                assertTrue(++count<=64)
            }
        }
    }
    @Test fun refitDebitsBillOnceAndSurvivesSave(){
        val fit=(1..50).map{NpcShipyard.commission(it,FleetHullKey(2,false,4))}.first{NpcRefits.next(it)!=null}
        val first=NpcRefits.next(fit)!!
        val a=NpcMaintenance(fit);val market=stocked()
        val before=first.materials.keys.associateWith{market.quantity(0,it)}
        val cash=market.balance(0)
        repeat(30){assertTrue(a.service(0,.1,market))}
        val b=NpcMaintenance(fit);val copy=StationEconomy()
        assertTrue(b.restore(a.encode()));assertTrue(copy.restore(market.encode()))
        repeat(220){a.service(0,.1,market);b.service(0,.1,copy)}
        assertEquals(first.fit,a.fit);assertEquals(1,a.upgrades)
        assertEquals(a.encode(),b.encode());assertEquals(market.encode(),copy.encode())
        first.materials.forEach{(item,n)->assertEquals(before.getValue(item)-n,market.quantity(0,item))}
        assertEquals(cash,market.balance(0))
    }
    @Test fun actualTrafficDamageSurvivesSaveAndRepairKeepsBerth(){
        val world=AltairWorld()
        world.advance(.1f)
        val ships=world.contacts.filter{it.phase==TrafficPhase.SERVICE}
        assertTrue(ships.isNotEmpty())
        val c=ships.first();val fit=c.loadout!!
        world.damage(c.id,fit.maxShield+fit.maxArmor*100/(100-fit.armorResistance)+fit.maxHull/5)
        world.advance(.1f)
        val damaged=world.contacts.first{it.id==c.id};assertTrue(damaged.hullFraction<1f)
        assertEquals(TrafficPhase.SERVICE,damaged.phase)
        assertEquals(c.position,damaged.position)
        val restored=AltairWorld()
        assertTrue(restored.market.restore(world.market.encode()))
        assertTrue(restored.restoreTraffic(world.encodeTraffic()))
        repeat(20){world.advance(.1f);restored.advance(.1f)}
        assertEquals(world.encodeTraffic(),restored.encodeTraffic())
        assertEquals(world.market.encode(),restored.market.encode())
    }
}
