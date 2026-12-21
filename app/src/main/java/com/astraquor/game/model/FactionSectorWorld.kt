package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic

/** Independent local routes, finite station stocks and persistent freight.
 * This is the active-sector economy only: no off-screen or intersystem
 * simulation is introduced here. Altair retains its existing world. */
class FactionSectorWorld(val sector:String,private val route:SectorTraffic=FactionTraffic.create(sector)){
    private val system=GalaxyCatalog.get(sector)
    private val roles=system.stations.indices.map{system.stationKind(it)}
    var market=StationEconomy(roles,plannedProduction=true)
        private set
    private val clocks=route.craft.associate{it.id to 0.0}.toMutableMap()
    private val conditions=route.craft.associate{it.id to NpcMaintenance(requireNotNull(it.loadout))}
    private val manifests=route.craft.associate{it.id to IntArray(CargoItem.values().size)}
    private var started=false
    val craft get()=route.craft
    var contacts=sampleAll()
        private set
    private fun capacity(c:TrafficCraft)=FleetBlueprints.cargo(requireNotNull(c.loadout).key,c.hull.size)
    private fun other(c:TrafficCraft,station:Int)=if(station==c.source.station)c.destination.station else c.source.station
    private fun destination(c:TrafficCraft,p:TrafficContact)=
        if(p.phase==TrafficPhase.SERVICE||p.phase==TrafficPhase.DEPARTURE)other(c,p.station) else p.station
    private fun freightMass(id:Int)=CargoItem.values().sumOf{it.kg.toLong()*manifests.getValue(id)[it.ordinal]}
    private fun load(c:TrafficCraft,station:Int){
        val cap=capacity(c)
        if(!cap.freight)return
        val dest=other(c,station)
        if(dest==station)return
        // Also account for shipments already directed to the same destination.
        val inbound=IntArray(CargoItem.values().size)
        for(v in craft){
            if(v.id==c.id||!conditions.getValue(v.id).alive)continue
            val p=route.sample(v.id,clocks.getValue(v.id))
            if(destination(v,p)!=dest)continue
            val cargo=manifests.getValue(v.id)
            for(i in cargo.indices)inbound[i]+=cargo[i]
        }
        market.loadForDemand(station,dest,manifests.getValue(c.id),cap,
            CargoItem.values().associateWith{inbound[it.ordinal]})
    }
    private fun initializeFreight(){
        if(started)return
        for(c in craft.filter{conditions.getValue(it.id).alive}){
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
    private fun decorate(c:TrafficContact,waiting:Boolean=false,velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0)):TrafficContact{
        val h=conditions.getValue(c.id)
        return c.copy(hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            waiting=waiting,platesNeeded=h.platesNeeded,velocity=velocity,freightKg=freightMass(c.id))
    }
    private fun sampleAll()=route.craft.filter{conditions.getValue(it.id).alive}.map{
        decorate(route.sample(it.id,clocks.getValue(it.id)))
    }
    private fun berth(c:TrafficContact):Triple<Int,Boolean,Int>?{
        if(c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING)return null
        return c.portLabel.substringAfterLast(' ').toIntOrNull()?.let{Triple(c.station,c.hull.size.internal,it)}
    }
    fun canReserve(port:TrafficPort)=contacts.none{berth(it)==port.key}
    fun damage(id:Int,amount:Int):Boolean{
        val h=conditions[id]?:return false
        if(!h.alive)return false
        val destroyed=h.damage(amount)
        // Wrecked cargo is lost once, not credited to any station.
        if(destroyed)manifests.getValue(id).fill(0)
        contacts=contacts.mapNotNull{c->if(c.id!=id)c else if(destroyed)null else decorate(c,c.waiting,c.velocity)}
        return destroyed
    }
    fun advance(seconds:Float,externalHulls:List<ShipCollision.Body> = emptyList(),onImpact:((ShipCollision.Hit)->Unit)?=null){
        val dt=if(seconds.isFinite())seconds.coerceIn(0f,.1f) else 0f
        initializeFreight()
        market.advance(dt.toDouble()){station->
            // The yard manufactures parts in response to its planned stock
            // level; other stations do not invent a production workshop.
            if(market.role(station)==StationKind.SHIPYARD)market.targetStock(station).filterKeys{it in ShipyardProduction.componentInputs}
            else emptyMap()
        }
        val bodies=contacts.associate{it.id to ShipCollision.traffic(it)}.toMutableMap()
        val result=mutableListOf<TrafficContact>()
        for(c in craft){
            val h=conditions.getValue(c.id)
            if(!h.alive)continue
            h.recover(dt.toDouble())
            val clock=clocks.getValue(c.id)
            val previous=route.sample(c.id,clock)
            val proposed=route.sample(c.id,clock+dt)
            val impact=if(onImpact!=null&&dt>0f&&previous.position!=proposed.position)
                ShipCollision.firstHit(ShipCollision.traffic(previous),ShipCollision.traffic(proposed),
                    externalHulls+bodies.values,dt) else null
            if(impact!=null)onImpact?.invoke(impact)
            if(!h.alive){bodies.remove(c.id);continue}
            val p=if(impact==null){
                clocks[c.id]=(clock+dt)%route.cycleSeconds(c.id)
                if(previous.phase!=TrafficPhase.SERVICE&&proposed.phase==TrafficPhase.SERVICE)service(c,proposed.station)
                proposed
            }else previous
            val velocity=if(dt>0f)(p.position-previous.position)*(1.0/dt) else TrafficPoint(0.0,0.0,0.0)
            val contact=decorate(p,impact!=null,velocity)
            bodies[c.id]=ShipCollision.traffic(contact)
            result.add(contact)
        }
        contacts=result.filter{conditions.getValue(it.id).alive}.map{decorate(it,it.waiting,it.velocity)}
    }
    fun encode():String="2|${market.encode()}|${if(started)1 else 0}|"+craft.joinToString(";"){c->
        "${c.id}:${clocks.getValue(c.id)}:${conditions.getValue(c.id).encode()}:${manifests.getValue(c.id).joinToString(",")}"
    }
    fun restore(value:String):Boolean{
        // Migrate 0.1.242/243 fleet-only saves without resetting clock,
        // condition or destroyed IDs. New cargo stocks are seeded once.
        val v2=value.startsWith("2|")
        val candidate=StationEconomy(roles,plannedProduction=true)
        val startedValue:Boolean
        val fleet:String
        if(v2){
            val fields=value.split('|',limit=4)
            if(fields.size!=4||fields[2] !in setOf("0","1")||!candidate.restore(fields[1]))return false
            startedValue=fields[2]=="1";fleet=fields[3]
        }else{startedValue=false;fleet=value}
        val records=fleet.split(';')
        if(records.size!=craft.size)return false
        val updated=mutableMapOf<Int,Double>()
        val health=mutableMapOf<Int,NpcMaintenance>()
        val cargo=mutableMapOf<Int,IntArray>()
        for(record in records){
            val p=record.split(':',limit=4)
            if(p.size!=(if(v2)4 else 3))return false
            val id=p[0].toIntOrNull()?:return false
            val c=craft.firstOrNull{it.id==id}?:return false
            val time=p[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<route.cycleSeconds(id)}?:return false
            if(id in updated)return false
            val h=NpcMaintenance(requireNotNull(c.loadout))
            if(!h.restore(p[2]))return false
            val items=if(v2){
                val lots=p[3].split(',')
                if(lots.size!=CargoItem.values().size)return false
                val values=IntArray(lots.size)
                for(i in lots.indices)values[i]=lots[i].toIntOrNull()?.takeIf{it in 0..StationEconomy.LIMIT}?:return false
                values
            }else IntArray(CargoItem.values().size)
            val cap=capacity(c)
            if((!h.alive||!cap.freight||!startedValue)&&items.any{it>0})return false
            if(CargoItem.values().any{!it.tradeable&&items[it.ordinal]>0})return false
            if(CargoItem.values().sumOf{it.kg.toLong()*items[it.ordinal]}>cap.massKg||
                CargoItem.values().sumOf{it.litres.toLong()*items[it.ordinal]}>cap.volumeLitres)return false
            updated[id]=time;health[id]=h;cargo[id]=items
        }
        clocks.putAll(updated)
        for((id,h) in health)conditions.getValue(id).restore(h.encode())
        for((id,items) in cargo)items.copyInto(manifests.getValue(id))
        market=candidate;started=startedValue
        contacts=sampleAll()
        return true
    }
}
