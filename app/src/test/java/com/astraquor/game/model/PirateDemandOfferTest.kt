package com.astraquor.game.model

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PirateDemandOfferTest {
    @Test fun variedDemandsUseActualStocksAndAvoidConsecutivePortraits() {
        val cargo=IntArray(CargoItem.values().size).apply{
            this[CargoItem.IRON_ORE.ordinal]=70
            this[CargoItem.COPPER.ordinal]=20
            this[CargoItem.CHIP.ordinal]=30
        }
        val speakers=(0..3).map{100+it to it}
        val random=Random(1234)
        val kinds=mutableSetOf<PirateDemandOffer.Kind>()
        val portraits=mutableSetOf<String>()
        var lastPortrait=-1;var lastKind=-1
        repeat(100){i->
            val offer=PirateDemandOffer.choose(i+1,speakers,lastPortrait,lastKind,cargo,15,random)
            assertNotEquals(lastPortrait,offer.portraitKey)
            assertNotEquals(lastKind,offer.kind.ordinal)
            assertEquals(offer,PirateDemandOffer.restore(offer.encode()))
            offer.item?.let{assertTrue(offer.amount in 1..cargo[it.ordinal])}
            if(offer.kind==PirateDemandOffer.Kind.INTEL)assertTrue(offer.amount in 1..2)
            kinds.add(offer.kind);portraits.add(offer.portrait)
            lastPortrait=offer.portraitKey;lastKind=offer.kind.ordinal
        }
        assertEquals(4,kinds.size);assertEquals(8,portraits.size)
    }
    @Test fun repeatRequestsVaryAmountsWhenStockAllows(){
        val last=IntArray(PirateDemandOffer.amountSlots)
        val cargo=IntArray(CargoItem.values().size).apply{this[CargoItem.IRON_ORE.ordinal]=80}
        val random=Random(42)
        val creditAmounts=mutableSetOf<Int>();val cargoAmounts=mutableSetOf<Int>()
        repeat(80){i->
            val offer=PirateDemandOffer.choose(i+1,listOf(10 to 1),-1,-1,cargo,0,random,last)
            assertNotEquals(last[offer.amountKey],offer.amount)
            last[offer.amountKey]=offer.amount
            if(offer.kind==PirateDemandOffer.Kind.CREDITS){
                assertTrue(offer.amount in 1500..6500);creditAmounts.add(offer.amount)
            }else{
                assertTrue(offer.amount in 1..12);cargoAmounts.add(offer.amount)
            }
        }
        assertTrue(creditAmounts.size>4);assertTrue(cargoAmounts.size>4)
    }
    @Test fun emptyHoldAndNoScienceOnlyAllowsCredits(){
        val cargo=IntArray(CargoItem.values().size)
        repeat(20){i->
            val offer=PirateDemandOffer.choose(i+1,listOf(10 to 1),-1,-1,cargo,0,Random(i))
            assertEquals(PirateDemandOffer.Kind.CREDITS,offer.kind)
            assertNull(offer.item)
        }
    }
    @Test fun realEncounterDoesNotRerollAfterReloadOrPayTwice(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val system=GalaxyCatalog.systems.first{it.initialOwner==GalaxyOwner.PIRATE}
        val point=TrafficPoint(0.0,0.0,0.0)
        repeat(240){if(!fleet.demand(system.name))fleet.advance(1.0,system,point,true,emptyList(),debris,{null},{})}
        val cargo=IntArray(CargoItem.values().size).apply{this[CargoItem.IRON_ORE.ordinal]=50}
        val offer=fleet.playerOffer(system.name,cargo,20)!!
        assertEquals(offer,fleet.playerOffer(system.name,IntArray(cargo.size),0))
        val restored=PirateFleet();restored.restore(fleet.encode())
        assertEquals(offer,restored.playerOffer(system.name,IntArray(cargo.size),0))
        assertTrue(restored.answer(system.name,true,offer))
        assertFalse(restored.answer(system.name,true,offer))
        offer.item?.let{assertEquals(offer.amount,restored.manifest(offer.speakerId)!![it.ordinal])}
    }
    @Test fun transferredScienceCannotBeEarnedAgainFromTheSameObservation(){
        val lab=TechnologyLab()
        assertTrue(lab.observe("S1",12))
        assertTrue(lab.spendData(2));assertEquals(10,lab.data)
        assertFalse(lab.spendData(11))
        val copy=TechnologyLab();assertTrue(copy.restore(lab.encode()))
        assertEquals(10,copy.data);assertFalse(copy.observe("S1",12))
    }
}
