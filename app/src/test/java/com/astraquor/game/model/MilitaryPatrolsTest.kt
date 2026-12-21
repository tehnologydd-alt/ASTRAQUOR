package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class MilitaryPatrolsTest{
    private class Fixture{
        val diplomacy=FactionDiplomacy()
        val navigation=TerritoryNavigation(diplomacy)
        val markets=mutableMapOf<String,StationEconomy>()
        var free=true
        fun engine()=MilitaryPatrols({name->
            val system=GalaxyCatalog.get(name)
            if(system.stations.isEmpty())null else markets.getOrPut(name){StationEconomy(system.stations.indices.map{system.stationKind(it)})}
        },{_,_->free},navigation)
        fun deployed(e:MilitaryPatrols)=GalaxyCatalog.systems.first{s->
            s.stationFaction!=null&&GalaxyCatalog.neighbours(s.name).any{it.initialOwner!=s.initialOwner}&&e.dispatch(s)
        }
        fun foreign(e:MilitaryPatrols,home:GalaxySystem):TrafficContact?=
            GalaxyCatalog.systems.asSequence().filter{it.stationFaction!=home.stationFaction}
                .mapNotNull{e.contacts(it.name).firstOrNull()}.firstOrNull()
    }
    @Test fun militaryVisitsForeignSystemsWithPersistentDamageAndReplacement(){
        val f=Fixture();val e=f.engine()
        val home=f.deployed(e)
        val id=MilitaryPatrols.FIRST_ID+home.id
        val launch=e.contacts(home.name).single()
        assertFalse(launch.civilian)
        assertEquals(home.stationFaction,launch.faction)
        assertEquals(1,e.blockedPorts(home.name).size)
        assertFalse(e.dispatch(home))
        repeat(3000){if(f.foreign(e,home)==null)e.advanceMissions(1.0,"")}
        val contact=f.foreign(e,home)?:error("Patrol never reached foreign system")
        assertEquals(id,contact.id)
        assertEquals(home.stationFaction,contact.faction)
        assertEquals(-1,contact.station)
        assertTrue(e.blockedPorts(home.name).isEmpty())
        assertFalse(e.damage(id,1))
        val damaged=f.foreign(e,home)!!
        assertTrue(damaged.shieldPoints<contact.shieldPoints||damaged.armorPoints<contact.armorPoints||
            damaged.hullFraction<contact.hullFraction)
        val saved=e.encode()
        val loaded=f.engine()
        assertTrue(loaded.restore(saved))
        assertEquals(saved,loaded.encode())
        assertEquals(damaged,f.foreign(loaded,home))
        assertTrue(loaded.damage(id,1_000_000))
        val loss=loaded.lostSlots(home.id).single()
        assertEquals(id,loss.slot)
        assertFalse(loss.key.civilian)
        assertFalse(loaded.dispatch(home))
        assertTrue(loaded.deployReplacement(loss))
        assertTrue(loaded.lostSlots(home.id).isEmpty())
        assertTrue(loaded.dispatch(home))
    }
    @Test fun mobilizedPatrolsPreferAReachableCommonObjectiveAndPreserveTheirFits(){
        val f=Fixture();val e=f.engine()
        val homes=GalaxyCatalog.systems.filter{s->s.stationFaction!=null&&s.stations.isNotEmpty()&&
            (s.id<=3||GalaxyCatalog.neighbours(s.name).any{it.initialOwner!=s.initialOwner})}
        // Find two actual frontier bases whose military routes overlap.
        var matched:Pair<GalaxySystem,GalaxySystem>?=null
        var objective:GalaxySystem?=null
        search@ for(home in homes){
            val faction=home.stationFaction!!
            val paths=e.routes(home)
            for(enemy in 0..3){
                if(enemy==faction)continue
                val goal=paths.firstOrNull{it.last().stationFaction==enemy}?.last()?:continue
                val peers=homes.filter{it!=home&&it.stationFaction==faction&&e.routes(it).any{route->route.last()==goal}}
                if(peers.isEmpty())continue
                f.diplomacy.set(faction,enemy,FactionRelation.WAR)
                for(peer in peers){
                    e.reset()
                    if(e.dispatch(home)&&e.dispatch(peer)){
                        matched=home to peer;objective=goal
                        break@search
                    }
                }
                f.diplomacy.set(faction,enemy,FactionRelation.NEUTRAL)
            }
        }
        val (first,second)=matched?:error("No compatible frontier patrols for a shared objective")
        val target=objective!!
        fun outboundDestination(id:Int,save:String):Int{
            val fields=save.substringAfterLast('|').split(';').map{it.split(':')}
                .single{it[0].toInt()==id}
            val route=fields[6].split(',').map{it.toInt()}
            return route[route.lastIndex/2]
        }
        val saved=e.encode()
        assertEquals(target.id,outboundDestination(first.id,saved))
        assertEquals(target.id,outboundDestination(second.id,saved))
        val loaded=f.engine()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        for(home in listOf(first,second)){
            val c=loaded.contacts(home.name).single()
            assertEquals(c.modelIndex,e.contacts(home.name).single().modelIndex)
            assertTrue(loaded.damage(c.id,1_000_000))
            val loss=loaded.lostSlots(home.id).single()
            assertEquals(c.modelIndex,loss.key.index)
            assertTrue(loaded.deployReplacement(loss))
        }
    }
    @Test fun patrolWaitsOutsideHomeWhenBerthIsOccupied(){
        val f=Fixture();val e=f.engine()
        val home=f.deployed(e)
        f.free=false
        repeat(6000){e.advanceMissions(1.0,"")}
        assertTrue(e.contacts(home.name).single().waiting)
        assertTrue(e.blockedPorts(home.name).isEmpty())
        val saved=e.encode()
        val loaded=f.engine()
        assertTrue(loaded.restore(saved))
        assertEquals(saved,loaded.encode())
        f.free=true
        repeat(3000){loaded.advanceMissions(1.0,"")}
        assertTrue(loaded.contacts(home.name).isEmpty())
        assertTrue(loaded.blockedPorts(home.name).isEmpty())
        assertTrue(loaded.dispatch(home))
    }
}
