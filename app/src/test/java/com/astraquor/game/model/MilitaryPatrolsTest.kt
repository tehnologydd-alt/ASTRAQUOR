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
    @Test fun woundedPatrolReversesRouteAndRepairsOnlyWithRealStock(){
        val f=Fixture();val e=f.engine();val home=f.deployed(e)
        val id=MilitaryPatrols.FIRST_ID+home.id
        fun record(engine:MilitaryPatrols)=engine.encode().substringAfterLast('|').split(':')
        // Stop at the first actual intermediate sector, even when the planned
        // objective is several jumps away.
        repeat(3000){if(record(e)[2]!="PATROL")e.advanceMissions(1.0,"")}
        val before=record(e)
        assertEquals("PATROL",before[2])
        val sector=GalaxyCatalog.systems[before[6].split(',')[before[7].toInt()].toInt()]
        val c=e.contacts(sector.name).single()
        val fit=c.loadout!!
        // Restore a precise nonlethal wounded ledger, without guessing armour resistance.
        val damaged=before.toMutableList()
        val ledger=damaged[5].split(',').toMutableList()
        ledger[1]=(fit.maxHull/4).toString();ledger[2]="0";ledger[3]="0"
        damaged[5]=ledger.joinToString(",")
        val wounded=e.encode().substringBeforeLast('|')+"|"+damaged.joinToString(":")
        assertTrue(e.restore(wounded))
        e.advanceMissions(1.0,"")
        val retreat=e.contacts(sector.name).single()
        assertTrue(retreat.withdrawing)
        assertNull(retreat.squadId)
        assertTrue(retreat.position.distance(c.position)<=fit.cruiseSpeed+1e-6)
        assertEquals(listOf(home.id,sector.id,home.id),record(e)[6].split(',').map{it.toInt()})
        val saved=e.encode()
        val loaded=f.engine()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        assertTrue(loaded.contacts(sector.name).single().withdrawing)
        // Remove all station plates before arrival; no spontaneous hull repair.
        val market=f.markets.getValue(home.name)
        for(station in 0 until market.stationCount){
            val n=market.quantity(station,CargoItem.ARMOR_PANEL)
            if(n>0)assertTrue(market.take(station,CargoItem.ARMOR_PANEL,n))
        }
        repeat(6000){if(record(loaded)[2]!="IDLE")loaded.advanceMissions(1.0,"")}
        assertEquals("IDLE",record(loaded)[2])
        assertEquals(ledger[1],record(loaded)[5].split(',')[1])
        assertFalse(loaded.dispatch(home))
        assertEquals("IDLE",record(loaded)[2])
        assertTrue(loaded.blockedPorts(home.name).isEmpty())
        // Provide plates to compatible home berths; the next service visit
        // reserves one berth and consumes actual stock before launch.
        for(station in 0 until market.stationCount)assertTrue(market.put(station,CargoItem.ARMOR_PANEL,150))
        val stock=(0 until market.stationCount).sumOf{market.quantity(it,CargoItem.ARMOR_PANEL)}
        assertFalse(loaded.dispatch(home))
        assertEquals("BASE_SERVICE",record(loaded)[2])
        assertEquals(1,loaded.blockedPorts(home.name).size)
        val service=f.engine()
        assertTrue(service.restore(loaded.encode()))
        repeat(120){service.advanceMissions(1.0,"")}
        assertTrue((0 until market.stationCount).sumOf{market.quantity(it,CargoItem.ARMOR_PANEL)}<stock)
        assertTrue(record(service)[5].split(',')[1].toInt()>ledger[1].toInt())
        assertTrue(service.blockedPorts(home.name).isEmpty())
    }

    @Test fun legacyPatrolSaveMigratesWithoutChangingAssignedHull(){
        val f=Fixture();val e=f.engine();val home=f.deployed(e)
        val current=e.encode().split('|',limit=4)
        for((version,fields) in listOf("2" to 12,"3" to 14)){
            val old=version+"|"+current[1]+"|"+current[2]+"|"+current[3].split(';').joinToString(";"){it.split(':').take(fields).joinToString(":")}
            val loaded=f.engine()
            assertTrue(loaded.restore(old))
            assertEquals(e.encode(),loaded.encode())
            assertEquals(e.contacts(home.name),loaded.contacts(home.name))
        }
    }
    @Test fun sameHopPatrolsGatherJumpAndArriveTogetherAfterSave(){
        val f=Fixture();val e=f.engine()
        val homes=GalaxyCatalog.systems.filter{s->s.stationFaction!=null&&s.stations.isNotEmpty()&&
            (s.id<=3||GalaxyCatalog.neighbours(s.name).any{it.initialOwner!=s.initialOwner})}
        data class Match(val routes:List<List<GalaxySystem>>,val steps:List<Int>)
        val paths=homes.associateWith{home->e.routes(home).map{it+it.asReversed().drop(1)}}
        var match:Match?=null
        search@ for(first in homes)for(second in homes.filter{it!=first&&it.stationFaction==first.stationFaction}){
            for(a in paths.getValue(first))for(b in paths.getValue(second).filter{it[it.lastIndex/2]==a[a.lastIndex/2]}){
                for(i in 1 until a.lastIndex)for(j in 1 until b.lastIndex){
                    if((i>a.lastIndex/2)!=(j>b.lastIndex/2))continue
                    if(a[i]!=b[j]||a[i+1]!=b[j+1]||a[i+1]==first||a[i+1]==second)continue
                    val faction=first.stationFaction!!
                    f.diplomacy.set(faction,(faction+1)%4,FactionRelation.WAR)
                    e.reset()
                    if(e.dispatch(first)&&e.dispatch(second)){
                        match=Match(listOf(a,b),listOf(i,j))
                        break@search
                    }
                    f.diplomacy.reset()
                }
            }
        }
        val selected=match?:error("No compatible patrol routes sharing an adjacent hop")
        val route=selected.routes[0];val step=selected.steps[0]
        val source=route[step];val destination=route[step+1]
        val prefix=e.encode().substringBeforeLast('|')
        // Stage two real commissioned patrols at neighbouring slots without
        // waiting through unrelated launches in this focused integration test.
        val rows=e.encode().substringAfterLast('|').split(';').map{row->
            val r=row.split(':').toMutableList()
            val index=selected.routes.indexOfFirst{it.first().id==r[0].toInt()}
            r[2]="PATROL";r[3]=if(index==0)"300.0" else "0.0"
            r[6]=selected.routes[index].joinToString(","){it.id.toString()}
            r[7]=selected.steps[index].toString()
            r[10]="${index*1000.0},30000.0,0.0"
            r[11]="0.0,0.0,0.0"
            r.joinToString(":")
        }
        assertTrue(e.restore(prefix+"|"+rows.joinToString(";")))
        e.advanceMissions(1.0,"")
        val preparing=e.contacts(source.name)
        assertEquals(2,preparing.size)
        assertTrue(preparing.all{it.jumpDestination==destination.name})
        assertEquals(1,preparing.map{it.squadId}.distinct().size)
        val loaded=f.engine()
        assertTrue(loaded.restore(e.encode()));assertEquals(e.encode(),loaded.encode())
        fun records(engine:MilitaryPatrols)=engine.encode().substringAfterLast('|').split(';').map{it.split(':')}
        repeat(100){
            if(records(loaded).any{it[2]=="PATROL"})loaded.advanceMissions(1.0,"")
        }
        val jumping=records(loaded)
        assertTrue(jumping.all{it[2]=="JUMP"&&it[3]=="0.0"&&it[14]!="-1"})
        assertEquals(1,jumping.map{it[14]}.distinct().size)
        val inTransit=f.engine()
        assertTrue(inTransit.restore(loaded.encode()))
        repeat(44){inTransit.advanceMissions(1.0,"")}
        assertTrue(inTransit.contacts(destination.name).isEmpty())
        inTransit.advanceMissions(1.0,"")
        val arrived=inTransit.contacts(destination.name)
        assertEquals(preparing.map{it.id}.toSet(),arrived.map{it.id}.toSet())
        assertTrue(arrived[0].position.distance(arrived[1].position)>500.0)
        assertTrue(arrived.all{it.jumpDestination.isEmpty()})
        assertTrue(records(inTransit).all{it[14]=="-1"&&it[2]=="PATROL"})
        for(r in records(inTransit)){
            val index=selected.routes.indexOfFirst{it.first().id==r[0].toInt()}
            assertEquals(selected.routes[index].map{it.id},r[6].split(',').map{it.toInt()})
            assertEquals(selected.steps[index]+1,r[7].toInt())
        }
    }
    @Test fun reachableReserveProtectsInvadedOwnSystemInsteadOfUnrelatedRaid(){
        val f=Fixture();val e=f.engine()
        val homes=GalaxyCatalog.systems.filter{s->s.stationFaction!=null&&s.stations.isNotEmpty()&&
            (s.id<=3||GalaxyCatalog.neighbours(s.name).any{it.initialOwner!=s.initialOwner})}
        val paths=homes.associateWith{e.routes(it)}
        var selected:Pair<List<GalaxySystem>,GalaxySystem>?=null
        search@ for(attacker in homes){
            for(path in paths.getValue(attacker)){
                val target=path.last()
                val owner=target.stationFaction?:continue
                if(owner==attacker.stationFaction)continue
                val defenders=homes.filter{it!=target&&it.stationFaction==owner&&paths.getValue(it).any{r->r.last()==target}}
                if(defenders.isEmpty())continue
                f.diplomacy.set(attacker.stationFaction!!,owner,FactionRelation.WAR)
                if(e.dispatch(attacker)){
                    selected=path to defenders.first()
                    break@search
                }
                f.diplomacy.reset()
            }
        }
        val (outbound,reserve)=selected?:error("No reachable defensive base")
        val target=outbound.last()
        val full=outbound+outbound.asReversed().drop(1)
        val row=e.encode().substringAfterLast('|').split(':').toMutableList()
        row[2]="PATROL";row[3]="0.0";row[6]=full.joinToString(","){it.id.toString()}
        row[7]=(outbound.size-1).toString();row[10]="0.0,30000.0,0.0";row[11]="0.0,0.0,0.0"
        assertTrue(e.restore(e.encode().substringBeforeLast('|')+"|"+row.joinToString(":")))
        assertTrue(e.dispatch(reserve))
        val defense=e.encode().substringAfterLast('|').split(';').map{it.split(':')}.single{it[0].toInt()==reserve.id}
        val route=defense[6].split(',').map{it.toInt()}
        assertEquals(target.id,route[route.lastIndex/2])
        assertEquals(reserve.id,route.first())
        assertEquals(reserve.id,route.last())
    }
}
