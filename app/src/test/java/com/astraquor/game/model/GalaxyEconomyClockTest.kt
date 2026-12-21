package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import org.junit.Assert.*
import org.junit.Test

class GalaxyEconomyClockTest {
    @Test fun allSystemsAdvanceInStaggeredSlotsAndNeverDoubleCount(){
        val names=(0 until 82).map{"system-$it"}
        val clock=GalaxyEconomyClock(names)
        val totals=mutableMapOf<String,Double>()
        val advance:(String,Double,Double)->Unit={name,start,end->
            assertEquals(totals[name]?:0.0,start,1e-8)
            assertTrue(end-start<=GalaxyEconomyClock.QUANTUM+1e-8)
            totals[name]=end
        }
        for(i in 1..600){
            val now=i/10.0
            clock.observed(names[0],now)
            val before=totals.values.sum()
            clock.tick(now,names[0],advance)
            assertTrue(totals.values.sum()-before<=30.0+1e-8)
        }
        assertEquals(81,totals.size)
        assertFalse(names[0] in totals)
        assertTrue(totals.values.all{it>=30.0&&it<=60.0})
        val saved=clock.encode()
        val restored=GalaxyEconomyClock(names)
        restored.restore(saved,60.0)
        assertEquals(saved,restored.encode())
        for(name in names.drop(1)){
            restored.catchUp(name,60.0,advance)
            restored.catchUp(name,60.0,advance)
            assertEquals(60.0,totals.getValue(name),0.0)
        }
        restored.restore(null,60.0)
        assertEquals(60.0,restored.time(names[1]),0.0)
        restored.catchUp(names[1],60.0){_,_,_->fail("Old save must not replay elapsed gameplay")}
    }

    @Test fun coarseProductionUsesEntireTickAndPreservesRecipes(){
        val market=StationEconomy(listOf(StationKind.REFINERY),plannedProduction=true)
        val before=market.quantity(0,CargoItem.IRON_ORE)
        val steel=market.quantity(0,CargoItem.STEEL)
        repeat(6){market.advanceCoarse(5.0){emptyMap()}}
        assertEquals(before-32,market.quantity(0,CargoItem.IRON_ORE))
        assertEquals(steel+16,market.quantity(0,CargoItem.STEEL))
    }

    @Test fun unseenPopulatedSectorsUseRealFleetAndSavedInventory(){
        val state=GameState()
        state.sector=GalaxyCatalog.systems.first{it.stations.isEmpty()}.name
        repeat(600){state.advanceTraffic(.1f)}
        assertTrue(FactionTraffic.sectors.all{state.encodeFactionTraffic(it)!=null})
        val name=VegaStations.SECTOR
        val before=state.encodeFactionTraffic(name)
        state.sector=name
        assertNotEquals(before,state.encodeFactionTraffic(name))
        val world=state.encodeFactionTraffic(name)!!
        val clock=state.encodeGalaxyEconomyClock()
        val copy=GameState()
        copy.sector=name
        copy.survey.restoreClock(state.survey.activeSeconds,name)
        for(rock in state.survey.all(name)){
            rock.remaining.copyInto(copy.survey.all(name).first{it.id==rock.id}.remaining)
        }
        copy.restoreFactionTraffic(name,world)
        copy.restoreGalaxyEconomyClock(clock)
        assertEquals(world,copy.encodeFactionTraffic(name))
        copy.trafficContacts
        assertEquals(world,copy.encodeFactionTraffic(name))
        assertEquals(clock,copy.encodeGalaxyEconomyClock())
        copy.newGame()
        assertNull(copy.encodeFactionTraffic(name))
        assertEquals(0.0,copy.survey.activeSeconds,0.0)
    }
}
