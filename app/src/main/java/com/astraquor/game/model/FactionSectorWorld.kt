package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic

/** Active-sector logistics and mining on the same finite geological ledger
 * as the player. Original traffic routes are never changed by adding miners. */
class FactionSectorWorld(val sector:String,private val route:SectorTraffic=FactionTraffic.create(sector),
    private val deposits:List<Deposit> = SectorSurvey().all(sector)){
    private val system=GalaxyCatalog.get(sector)
    private val roles=system.stations.indices.map{system.stationKind(it)}
    var market=StationEconomy(roles,plannedProduction=true)
        private set
    private val templates=FactionTraffic.miners(sector,route,deposits)
    private val minerCraft=templates.associateBy{it.id}.toMutableMap()
    private fun minerPath(c:TrafficCraft)=SectorTraffic(listOf(c),initialOffsets=false,
        laneBase=route.craft.size+templates.indexOfFirst{it.id==c.id},
        cruiseAltitude=system.stations.maxOf{it.y+it.radius}+4500.0)
    private val minerPaths=templates.associate{it.id to minerPath(it)}.toMutableMap()
    val craft get()=route.craft+minerCraft.values
    private fun path(c:TrafficCraft)=minerPaths[c.id]?:route
    private val clocks=craft.associate{it.id to 0.0}.toMutableMap()
    private val conditions=craft.associate{it.id to NpcMaintenance(requireNotNull(it.loadout))}
    private val manifests=craft.associate{it.id to IntArray(CargoItem.values().size)}
    private val carry=templates.associate{it.id to 0.0}.toMutableMap()
    private val droneStop=mutableMapOf<Int,Double>()
    private var started=false
    var contacts=sampleAll()
        private set
    private fun capacity(c:TrafficCraft)=FleetBlueprints.cargo(requireNotNull(c.loadout).key,c.hull.size)
    private fun other(c:TrafficCraft,station:Int)=if(station==c.source.station)c.destination.station else c.source.station
    private fun destination(c:TrafficCraft,p:TrafficContact)=
        if(p.phase==TrafficPhase.SERVICE||p.phase==TrafficPhase.DEPARTURE)other(c,p.station) else p.station
    private fun freightMass(id:Int)=CargoItem.values().sumOf{it.kg.toLong()*manifests.getValue(id)[it.ordinal]}
    private fun load(c:TrafficCraft,station:Int){
        val cap=capacity(c)
        if(!cap.freight||c.mine!=null)return
        val dest=other(c,station)
        if(dest==station)return
        val inbound=IntArray(CargoItem.values().size)
        for(v in craft){
            if(v.id==c.id||!conditions.getValue(v.id).alive)continue
            val p=path(v).sample(v.id,clocks.getValue(v.id))
            if(destination(v,p)!=dest)continue
            val cargo=manifests.getValue(v.id)
            for(i in cargo.indices)inbound[i]+=cargo[i]
        }
        market.loadForDemand(station,dest,manifests.getValue(c.id),cap,
            CargoItem.values().associateWith{inbound[it.ordinal]})
    }
    private fun initializeFreight(){
        if(started)return
        for(c in route.craft.filter{conditions.getValue(it.id).alive}){
            val p=route.sample(c.id,clocks.getValue(c.id))
            val origin=if(p.phase==TrafficPhase.SERVICE||p.phase==TrafficPhase.DEPARTURE)p.station else other(c,p.station)
            load(c,origin)
        }
        started=true
    }
    private fun service(c:TrafficCraft,station:Int){
        if(!capacity(c).freight)return
        market.unload(station,manifests.getValue(c.id))
        load(c,station)
    }
    private fun decorate(p:TrafficContact,waiting:Boolean=false,velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0)):TrafficContact{
        val h=conditions.getValue(p.id)
        val c=minerCraft[p.id]
        val stop=droneStop[p.id]
        val ore=if(p.phase==TrafficPhase.MINING)deposits.firstOrNull{it.id==p.mineId} else null
        val mining=c!=null&&p.phase==TrafficPhase.MINING&&if(c.modelIndex==5)
            NpcMiningDroneOps.flights(p.miningElapsed,stop).any{it.phase!=MiningFleet.Phase.DOCKED}
            else ore!=null&&NpcMining.canExtractForMarket(ore,manifests.getValue(p.id),capacity(c),market,c.source.station)
        return p.copy(loadout=h.fit,missileMask=h.missileMask,hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            waiting=waiting,platesNeeded=h.platesNeeded,velocity=velocity,freightKg=freightMass(p.id),
            miningActive=mining,droneStopElapsed=stop)
    }
    private fun sampleAll()=craft.filter{conditions.getValue(it.id).alive}.map{
        decorate(path(it).sample(it.id,clocks.getValue(it.id)))
    }
    private fun berth(c:TrafficContact):Triple<Int,Boolean,Int>?{
        if(c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING)return null
        return c.portLabel.substringAfterLast(' ').toIntOrNull()?.let{Triple(c.station,c.hull.size.internal,it)}
    }
    fun canReserve(port:TrafficPort)=contacts.none{berth(it)==port.key}
    internal fun cargoManifest(id:Int)=manifests[id]?.copyOf()
    internal fun jettisonCargo(id:Int):IntArray?{
        val goods=manifests[id]?:return null
        val result=goods.copyOf();goods.fill(0)
        contacts=contacts.map{if(it.id==id)it.copy(freightKg=0L) else it}
        return result
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int{
        val h=conditions[id]?:return 0
        val lost=h.drainShield(amount)
        if(lost>0)contacts=contacts.map{if(it.id==id)it.copy(shieldPoints=h.shield) else it}
        return lost
    }
    fun damage(id:Int,amount:Int):Boolean{
        val h=conditions[id]?:return false
        if(!h.alive)return false
        val destroyed=h.damage(amount)
        if(destroyed){manifests.getValue(id).fill(0);carry[id]?.let{carry[id]=0.0};droneStop.remove(id)}
        contacts=contacts.mapNotNull{c->if(c.id!=id)c else if(destroyed)null else decorate(c,c.waiting,c.velocity)}
        return destroyed
    }
    internal fun launchMissile(id:Int,cell:Int):MissileType?{
        if(contacts.none{it.id==id&&!it.civilian&&it.phase==TrafficPhase.TRANSIT})return null
        val health=conditions[id]?:return null
        val type=health.launchMissile(cell)?:return null
        contacts=contacts.map{if(it.id==id)it.copy(missileMask=health.missileMask) else it}
        return type
    }
    internal fun collectFleet(counts:Array<FleetCensus>){
        system.stationFaction?.let{counts[it].recordMarket(market)}
        for(h in conditions.values)counts[h.fit.key.faction].record(h)
    }
    internal fun lostSlots():List<FleetLoss> = craft.mapNotNull{c->
        if(conditions.getValue(c.id).alive)null else FleetLoss(system.id,c.id,requireNotNull(c.loadout).key)
    }
    /** A fully built replacement takes the dead assignment only at its
     * actual free home berth. The old manifest and upgrades never return. */
    internal fun deployReplacement(loss:FleetLoss,blocked:Set<Triple<Int,Boolean,Int>> = emptySet()):Boolean{
        val c=craft.firstOrNull{it.id==loss.slot&&it.loadout?.key==loss.key}?:return false
        val h=conditions.getValue(c.id)
        if(loss.home!=system.id||h.alive||c.source.key in blocked||!canReserve(c.source))return false
        h.restore(NpcMaintenance(requireNotNull(c.loadout)).encode())
        clocks[c.id]=path(c).homeServiceClock(c.id)
        manifests.getValue(c.id).fill(0);carry[c.id]?.let{carry[c.id]=0.0};droneStop.remove(c.id)
        if(started)load(c,c.source.station)
        contacts=contacts.filter{it.id!=c.id}+decorate(path(c).sample(c.id,clocks.getValue(c.id)))
        return true
    }
    /** A miner returns to its actual home station and waits if the ore
     * buffer is sufficient. Selection is repeated after a delivery/depletion,
     * with exclusive claims on asteroid targets among live outbound miners. */
    private fun miningInbound(c:TrafficCraft):IntArray{
        val inbound=IntArray(6)
        for(other in minerCraft.values){
            if(other.id==c.id||other.source.station!=c.source.station||!conditions.getValue(other.id).alive)continue
            val cargo=manifests.getValue(other.id)
            for(i in inbound.indices)inbound[i]+=cargo[i]
        }
        return inbound
    }
    private fun prepareMiner(c:TrafficCraft,blockedMines:Set<Int>):Boolean{
        val id=c.id
        if(path(c).sample(id,clocks.getValue(id)).phase!=TrafficPhase.SERVICE)return true
        if(freightMass(id)>0)market.unload(c.source.station,manifests.getValue(id))
        if(freightMass(id)>0)return false
        val reserved=minerCraft.values.filter{other->
            other.id!=id&&conditions.getValue(other.id).alive&&
                (path(other).sample(other.id,clocks.getValue(other.id)).phase!=TrafficPhase.SERVICE||
                    deposits.any{it.id==other.mine?.id&&NpcMining.needs(it,market,other.source.station)})
        }.mapNotNull{it.mine?.id}.toSet()+blockedMines
        val inbound=miningInbound(c)
        val previous=deposits.firstOrNull{it.id==c.mine?.id}
        if(previous!=null&&previous.id !in reserved&&NpcMining.needs(previous,market,c.source.station,inbound))return true
        val site=NpcMining.chooseForStation(deposits,market,c.source.station,reserved,inbound)?:return false
        val updated=c.copy(mine=site)
        minerCraft[id]=updated
        minerPaths[id]=minerPath(updated)
        clocks[id]=0.0;carry[id]=0.0;droneStop.remove(id)
        return true
    }
    private fun extract(c:TrafficCraft,before:TrafficContact,after:TrafficContact){
        if(c.mine==null)return
        val id=c.id
        if(before.phase!=TrafficPhase.MINING&&after.phase!=TrafficPhase.MINING)return
        val ore=deposits.firstOrNull{it.id==c.mine.id}
        val manifest=manifests.getValue(id);val cap=capacity(c)
        val inbound=miningInbound(c)
        val heavy=c.modelIndex==5
        val start=if(before.phase==TrafficPhase.MINING)before.miningElapsed else 0.0
        val end=if(after.phase==TrafficPhase.MINING)after.miningElapsed else if(heavy)NpcMiningDroneOps.WINDOW else 90.0
        if(before.phase!=TrafficPhase.MINING){carry[id]=0.0;droneStop.remove(id)}
        if(heavy){
            if(droneStop[id]==null&&(ore==null||!NpcMining.canExtractForMarket(ore,manifest,cap,market,c.source.station,inbound)))droneStop[id]=start
            if(ore!=null){
                val landed=NpcMiningDroneOps.landings(start,end,droneStop[id])
                NpcMining.takeForMarket(ore,manifest,cap,landed*MiningFleet.CAPACITY,market,c.source.station,inbound)
                if(droneStop[id]==null&&!NpcMining.canExtractForMarket(ore,manifest,cap,market,c.source.station,inbound))droneStop[id]=end
            }
        }else if(ore!=null){
            val n=carry.getValue(id)+(end-start).coerceAtLeast(0.0)*NpcMining.rate(c.modelIndex)
            val units=n.toInt()
            carry[id]=n-units
            NpcMining.takeForMarket(ore,manifest,cap,units,market,c.source.station,inbound)
        }
        if(after.phase!=TrafficPhase.MINING){carry[id]=0.0;droneStop.remove(id)}
    }
    fun advance(seconds:Float,externalHulls:List<ShipCollision.Body> = emptyList(),onImpact:((ShipCollision.Hit)->Unit)?=null,playerPort:TrafficPort?=null,blockedPorts:Set<Triple<Int,Boolean,Int>> = emptySet(),blockedMines:Set<Int> = emptySet()){
        val dt=if(seconds.isFinite())seconds.coerceIn(0f,.1f) else 0f
        step(dt,externalHulls,onImpact,playerPort,false,blockedPorts,blockedMines)
    }
    /** Off-screen: same clocks, manifests and finite deposits; no physics or rendering. */
    internal fun advanceUnobserved(seconds:Double,blockedPorts:Set<Triple<Int,Boolean,Int>> = emptySet(),blockedMines:Set<Int> = emptySet()){
        var remaining=seconds
        while(remaining>1e-8){
            val dt=minOf(5.0,remaining)
            step(dt.toFloat(),emptyList(),null,null,true,blockedPorts,blockedMines)
            remaining-=dt
        }
        contacts=sampleAll()
    }
    private fun step(dt:Float,externalHulls:List<ShipCollision.Body>,onImpact:((ShipCollision.Hit)->Unit)?,playerPort:TrafficPort?,coarse:Boolean,blockedPorts:Set<Triple<Int,Boolean,Int>>,blockedMines:Set<Int>){
        initializeFreight()
        val demand:(Int)->Map<CargoItem,Int> = {station->
            if(market.role(station)==StationKind.SHIPYARD)market.targetStock(station).filterKeys{it in ShipyardProduction.componentInputs}
            else emptyMap()
        }
        if(coarse)market.advanceCoarse(dt.toDouble(),demand) else market.advance(dt.toDouble(),demand)
        val bodies=if(coarse)mutableMapOf<Int,ShipCollision.Body>() else contacts.associate{it.id to ShipCollision.traffic(it)}.toMutableMap()
        val result=mutableListOf<TrafficContact>()
        for(original in craft){
            val h=conditions.getValue(original.id)
            if(!h.alive)continue
            h.recover(dt.toDouble())
            val ready=original.mine==null||prepareMiner(minerCraft[original.id]?:original,blockedMines)
            val c=minerCraft[original.id]?:original
            val path=path(c)
            val clock=clocks.getValue(c.id)
            val previous=path.sample(c.id,clock)
            if(previous.phase==TrafficPhase.SERVICE)h.rearm(previous.station,market)
            val proposed=if(ready)path.sample(c.id,clock+dt) else previous
            // The player holds a real dock from braking until the end of
            // departure/abort. NPCs wait in their outer transit lane instead
            // of advancing clocks and slipping into the reserved approach.
            val nextPort=berth(proposed)
            val portWaiting=nextPort!=null&&nextPort!=berth(previous)&&
                (nextPort==playerPort?.key||nextPort in blockedPorts)
            val impact=if(!portWaiting&&onImpact!=null&&dt>0f&&previous.position!=proposed.position)
                ShipCollision.firstHit(ShipCollision.traffic(previous),ShipCollision.traffic(proposed),
                    externalHulls+bodies.values,dt) else null
            if(impact!=null)onImpact?.invoke(impact)
            if(!h.alive){bodies.remove(c.id);continue}
            val p=if(!portWaiting&&impact==null&&ready){
                clocks[c.id]=(clock+dt)%path.cycleSeconds(c.id)
                extract(c,previous,proposed)
                if(previous.phase!=TrafficPhase.SERVICE&&proposed.phase==TrafficPhase.SERVICE)service(c,proposed.station)
                proposed
            }else previous
            if(coarse)continue
            val velocity=if(dt>0f)(p.position-previous.position)*(1.0/dt) else TrafficPoint(0.0,0.0,0.0)
            val contact=decorate(p,portWaiting||impact!=null,velocity)
            bodies[c.id]=ShipCollision.traffic(contact)
            result.add(contact)
        }
        if(!coarse)contacts=result.filter{conditions.getValue(it.id).alive}.map{decorate(it,it.waiting,it.velocity)}
    }
    fun encode():String="3|${market.encode()}|${if(started)1 else 0}|"+craft.joinToString(";"){c->
        "${c.id}:${clocks.getValue(c.id)}:${conditions.getValue(c.id).encode()}:${manifests.getValue(c.id).joinToString(",")}:${c.mine?.id?:-1}:${carry[c.id]?:0.0}:${droneStop[c.id]?:-1.0}"
    }
    fun restore(value:String):Boolean{
        // Versions 1/2 keep all old routes, health and inventories. New miners
        // get deterministic serials and empty holds without debiting a stock.
        val v3=value.startsWith("3|");val v2=value.startsWith("2|")
        val candidate=StationEconomy(roles,plannedProduction=true)
        val startedValue:Boolean
        val fleet:String
        if(v2||v3){
            val fields=value.split('|',limit=4)
            if(fields.size!=4||fields[2] !in setOf("0","1")||!candidate.restore(fields[1]))return false
            startedValue=fields[2]=="1";fleet=fields[3]
        }else{startedValue=false;fleet=value}
        val expected=if(v3)route.craft+templates else route.craft
        val records=fleet.split(';')
        if(records.size!=expected.size)return false
        val updated=mutableMapOf<Int,Double>()
        val health=mutableMapOf<Int,NpcMaintenance>()
        val cargo=mutableMapOf<Int,IntArray>()
        val newMiners=templates.associateBy{it.id}.toMutableMap()
        val newPaths=templates.associate{it.id to minerPath(it)}.toMutableMap()
        val newCarry=templates.associate{it.id to 0.0}.toMutableMap()
        val newStop=mutableMapOf<Int,Double>()
        for(record in records){
            val p=record.split(':')
            if(p.size!=(if(v3)7 else if(v2)4 else 3))return false
            val id=p[0].toIntOrNull()?:return false
            val c=expected.firstOrNull{it.id==id}?:return false
            if(id in updated)return false
            if(v3){
                val site=p[4].toIntOrNull()?:return false
                val n=p[5].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<1.0}?:return false
                val stop=p[6].toDoubleOrNull()?.takeIf{it.isFinite()&&(it==-1.0||it in 0.0..NpcMiningDroneOps.WINDOW)}?:return false
                if(c.mine==null){if(site!=-1||n!=0.0||stop!=-1.0)return false}
                else{
                    val d=deposits.firstOrNull{it.id==site}?:return false
                    val miner=c.copy(mine=MiningSite.from(d))
                    newMiners[id]=miner;newPaths[id]=minerPath(miner);newCarry[id]=n
                    if(stop>=0.0){if(c.modelIndex!=5)return false;newStop[id]=stop}
                }
            }
            val path=newPaths[id]?:route
            val time=p[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<path.cycleSeconds(id)}?:return false
            val h=NpcMaintenance(requireNotNull(c.loadout))
            if(!h.restore(p[2]))return false
            val items=if(v2||v3){
                CargoItem.restoreLots(p[3])?:return false
            }else IntArray(CargoItem.values().size)
            val cap=capacity(c)
            if((!h.alive||!cap.freight||!startedValue)&&items.any{it>0})return false
            if(CargoItem.values().any{(!it.tradeable||(c.mine!=null&&it.ordinal>=6))&&items[it.ordinal]>0})return false
            if(CargoItem.values().sumOf{it.kg.toLong()*items[it.ordinal]}>cap.massKg||
                CargoItem.values().sumOf{it.litres.toLong()*items[it.ordinal]}>cap.volumeLitres)return false
            updated[id]=time;health[id]=h;cargo[id]=items
        }
        for(c in templates)if(c.id !in updated){
            updated[c.id]=0.0;health[c.id]=NpcMaintenance(requireNotNull(c.loadout));cargo[c.id]=IntArray(CargoItem.values().size)
        }
        clocks.putAll(updated)
        for((id,h) in health)conditions.getValue(id).restore(h.encode())
        for((id,items) in cargo)items.copyInto(manifests.getValue(id))
        minerCraft.clear();minerCraft.putAll(newMiners)
        minerPaths.clear();minerPaths.putAll(newPaths)
        carry.clear();carry.putAll(newCarry);droneStop.clear();droneStop.putAll(newStop)
        market=candidate;started=startedValue
        contacts=sampleAll()
        return true
    }
}
