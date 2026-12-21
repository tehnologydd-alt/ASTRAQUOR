package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FleetBalanceTest {
    private fun health(id:Int,civilian:Boolean,index:Int)=NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(2,civilian,index)))
    @Test fun realLossesRemainInCensusAndLogisticsGetPriority() {
        val counted=FleetCensus().also{it.complete=true}
        val freighter=health(71000,true,1)
        val miner=health(91000,true,4)
        val passenger=health(71001,true,0)
        assertTrue(miner.damage(1_000_000))
        counted.record(freighter);counted.record(miner);counted.record(passenger)
        val warship=health(81000,false,3)
        counted.record(warship,patrol=true,active=true)
        assertEquals(FleetPool(1,0),counted.pool(FleetRole.FREIGHT))
        assertEquals(FleetPool(0,1),counted.pool(FleetRole.MINING))
        assertEquals(FleetPool(1,0),counted.pool(FleetRole.PASSENGER))
        assertEquals(FleetPool(1,0),counted.pool(FleetRole.MILITARY))
        assertEquals(1,counted.activePatrols)
        assertEquals(0,counted.logisticsPercent)
        assertTrue(counted.replacementPriority(miner.fit.key,true)<counted.replacementPriority(warship.fit.key,true))
        val recovered=FleetCensus().also{it.complete=true}
        recovered.record(freighter);recovered.record(health(91000,true,4));recovered.record(warship,patrol=true)
        assertEquals(100,recovered.logisticsPercent)
        assertEquals(0,recovered.activePatrols)
        assertTrue(recovered.replacementPriority(warship.fit.key,true)<recovered.replacementPriority(miner.fit.key,true))
    }

    @Test fun industrialMeasureUsesRealFiniteWarehouseStock(){
        val market=StationEconomy(listOf(StationKind.REFINERY,StationKind.SHIPYARD))
        val full=FleetCensus()
        full.recordMarket(market)
        assertEquals(100,full.industrialPercent)
        for(item in CargoItem.values()){
            val n=market.quantity(1,item)
            if(n>0)assertTrue(market.take(1,item,n))
        }
        val empty=FleetCensus()
        empty.recordMarket(market)
        assertEquals(0,empty.industrialPercent)
        assertTrue(market.put(1,CargoItem.STEEL,80))
        val partial=FleetCensus()
        partial.recordMarket(market)
        assertEquals(12,partial.industrialPercent)
    }

    @Test fun mobilisationHasFiniteReserveAndDoesNotExceedAvailableBases(){
        assertEquals(0,FleetBalance.patrolLimit(0,FactionRelation.WAR))
        for(bases in 1..30){
            val peace=FleetBalance.patrolLimit(bases,FactionRelation.ALLIANCE)
            val tension=FleetBalance.patrolLimit(bases,FactionRelation.TENSION)
            val war=FleetBalance.patrolLimit(bases,FactionRelation.WAR)
            assertTrue(peace in 1..bases&&tension in peace..bases)
            assertEquals(bases,war)
        }
        assertEquals(4,FleetBalance.patrolLimit(10,FactionRelation.ALLIANCE))
        assertEquals(7,FleetBalance.patrolLimit(10,FactionRelation.TENSION))
    }

    @Test fun evenLargeFleetsCannotStartConflictWithDestroyedLogisticsOrEmptyYards(){
        val pairs=(0..3).flatMap{a->(a+1..3).map{b->a to b}}
        for(state in listOf(
            FleetReadiness(60,20,militaryTotal=100),
            FleetReadiness(90,20,militaryTotal=100,logisticsPercent=50),
            FleetReadiness(90,20,militaryTotal=100,industrialPercent=35),
            FleetReadiness(90,20,militaryTotal=100,patrolReady=0),
            FleetReadiness(90,20,militaryTotal=100,complete=false)
        )){
            val d=FactionDiplomacy();val director=DiplomacyDirector(d)
            director.advance(2400.0,{List(4){state}}){_,_,_,_->}
            assertTrue(pairs.all{(a,b)->d.relation(a,b)==FactionRelation.ALLIANCE})
        }
    }

    @Test fun depletedYardsCauseTruceEvenWithIntactMilitaryFleet(){
        val d=FactionDiplomacy();val director=DiplomacyDirector(d)
        d.set(0,1,FactionRelation.WAR)
        director.advance(200.0,{List(4){FleetReadiness(90,20,militaryTotal=100,industrialPercent=10)}}){_,_,_,_->}
        assertEquals(FactionRelation.TRUCE,d.relation(0,1))
    }
}
