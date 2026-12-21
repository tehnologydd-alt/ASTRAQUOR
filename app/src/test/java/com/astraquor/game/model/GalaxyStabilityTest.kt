package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

/** Long model runs use only active-game seconds and deterministic inputs.
 * They exercise real stock/clock/treaty code without any Android rendering. */
class GalaxyStabilityTest{
    @Test fun oneHourOfSectorSwitchesKeepsBackgroundWatermarksBounded(){
        val sectors=(0 until 82).map{"test-$it"}
        var clock=GalaxyEconomyClock(sectors)
        var active=sectors.first()
        val watermarks=sectors.associateWith{0.0}.toMutableMap()
        val advance:(String,Double,Double)->Unit={name,start,end->
            assertEquals(watermarks.getValue(name),start,1e-8)
            assertTrue(end-start in 0.0..30.0000001)
            watermarks[name]=end
        }
        for(t in 1..36000){
            val now=t/10.0
            if(t%1700==0){
                clock.observed(active,now);watermarks[active]=now
                active=sectors[(t/1700)%sectors.size]
                clock.catchUp(active,now,advance)
            }
            clock.observed(active,now);watermarks[active]=now
            clock.tick(now,active,advance)
            if(t>650)assertTrue(sectors.all{now-clock.time(it)<=65.0})
            if(t%9000==0){
                val saved=clock.encode()
                clock=GalaxyEconomyClock(sectors).apply{restore(saved,now)}
                assertEquals(saved,clock.encode())
            }
        }
        sectors.forEach{clock.catchUp(it,3600.0,advance)}
        assertTrue(watermarks.values.all{it==3600.0})
    }

    @Test fun fullyStockedRefineryStopsConsumingOreAndResumesAfterDelivery(){
        var m=StationEconomy(listOf(StationKind.REFINERY),plannedProduction=true)
        val iron=CargoItem.IRON_ORE;val steel=CargoItem.STEEL
        repeat(720){m.advanceCoarse(5.0){emptyMap()}}
        assertEquals(400,m.quantity(0,steel))
        assertEquals(480,m.quantity(0,iron))
        val saved=m.encode()
        m=StationEconomy(listOf(StationKind.REFINERY),plannedProduction=true)
        assertTrue(m.restore(saved))
        assertTrue(m.take(0,steel,80))
        repeat(30){m.advanceCoarse(5.0){emptyMap()}}
        assertEquals(400,m.quantity(0,steel))
        assertEquals(320,m.quantity(0,iron))
    }

    @Test fun simultaneousLocalMinersReserveRealStationShortage(){
        val m=StationEconomy(listOf(StationKind.REFINERY),plannedProduction=true)
        val item=CargoItem.IRON_ORE
        assertTrue(m.put(0,item,390))
        val rock=Deposit(0,"test",0.0,0.0,0.0,intArrayOf(100,0,0,0,0,0))
        val cargo=FleetCargo(100_000L,100_000L,true)
        val a=IntArray(CargoItem.values().size);val b=a.copyOf()
        assertEquals(7,NpcMining.takeForMarket(rock,a,cargo,7,m,0))
        assertEquals(3,NpcMining.takeForMarket(rock,b,cargo,50,m,0,a))
        assertFalse(NpcMining.canExtractForMarket(rock,b,cargo,m,0,a))
        assertEquals(90,rock.remaining[0])
        m.unload(0,a);m.unload(0,b)
        assertEquals(1200,m.quantity(0,item))
        assertFalse(NpcMining.needs(rock,m,0))
    }

    @Test fun workshopMakesExportableFramesAndDoesNotDrainRefinedInputs(){
        val m=StationEconomy(listOf(StationKind.SHIPYARD,StationKind.TRADE),plannedProduction=true)
        for(item in CargoItem.values().drop(6).take(6))assertTrue(m.put(0,item,10000))
        repeat(720){m.advanceCoarse(5.0){emptyMap()}}
        assertEquals(220,m.quantity(0,CargoItem.FRAME))
        for(item in CargoItem.values().drop(6).take(6))assertTrue(m.quantity(0,item)>=30)
        val manifest=IntArray(CargoItem.values().size)
        // Isolate the frame order to exercise the genuine surplus export.
        for((item,target) in m.targetStock(1)){
            val missing=target-m.quantity(1,item)
            if(missing>0)assertTrue(m.put(1,item,missing))
        }
        assertTrue(m.take(1,CargoItem.FRAME,40))
        m.loadForDemand(0,1,manifest,FleetCargo(500_000L,500_000L,true))
        assertTrue(manifest[CargoItem.FRAME.ordinal]>0)
        assertTrue(m.quantity(0,CargoItem.FRAME)>=160)
        assertTrue(m.unload(1,manifest)>0)
        assertTrue(manifest.all{it==0})
    }

    @Test fun tradeReservePreventsOverspendingAndMoneyIsConservedOverRepeatedSettlements(){
        var m=FactionMarket()
        assertFalse(m.holdTrade(0,FactionMarket.INITIAL))
        val max=m.spendable(0)
        assertTrue(m.holdTrade(0,max));m.settle(1,max,1)
        assertEquals(FactionMarket.WORKING_RESERVE,m.balance(0))
        assertFalse(m.holdTrade(0,1))
        repeat(1000){i->
            val preferred=if(i%2==0)1 else 0
            val buyer=if(m.spendable(preferred)>0L)preferred else 1-preferred
            val amount=minOf(100_000L,m.spendable(buyer))
            assertTrue(amount>0&&m.holdTrade(buyer,amount))
            if(i%3==0)m.refund(buyer,amount) else m.settle(1-buyer,amount,100L)
            assertEquals(FactionMarket.MONEY_SUPPLY,(0..3).sumOf{m.balance(it)})
            if(i%100==0){
                val saved=m.encode()
                m=FactionMarket().apply{assertTrue(restore(saved,0))}
                assertEquals(saved,m.encode())
            }
            // Make both wallets able to participate in the next iteration.
            if(m.spendable(0)==0L){assertTrue(m.holdTrade(1,100_000L));m.settle(0,100_000L,1)}
        }
    }

    @Test fun diplomacyCanRepeatCampaignsWithoutMobilizingAgainstEveryone(){
        val d=FactionDiplomacy();val director=DiplomacyDirector(d)
        var wars=0;var truces=0
        repeat(720){
            director.advance(10.0,{List(4){FleetReadiness(20,8)}}){a,b,relation,_->
                if(relation==FactionRelation.WAR){
                    wars++
                    repeat(5){director.loss(a,b)}
                }
                if(relation==FactionRelation.TRUCE)truces++
            }
            for(f in 0..3)assertTrue((0..3).count{director.enemy(f,it)}<=1)
        }
        assertTrue(wars>=2)
        assertTrue(truces>=2)
    }

    @Test fun celestialAndStationCoreOcclusionUsesFiniteSegmentNotInfiniteRay(){
        val from=TrafficPoint(0.0,0.0,0.0);val to=TrafficPoint(100.0,0.0,0.0)
        fun sphere(x:Double,y:Double)=WarOcclusion.Sphere(TrafficPoint(x,y,0.0),10.0)
        assertFalse(WarOcclusion.clear(from,to,listOf(sphere(50.0,0.0))))
        assertTrue(WarOcclusion.clear(from,to,listOf(sphere(50.0,20.0))))
        assertTrue(WarOcclusion.clear(from,to,listOf(sphere(150.0,0.0))))
    }
}
