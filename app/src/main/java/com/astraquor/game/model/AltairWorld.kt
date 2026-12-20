package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.StationPortLayout

/** One game-thread simulation for finite station stocks, shipyard orders
 * and port traffic. The original fourteen routes retain their clocks and
 * manifests. Reinforcements join through compatible, temporarily reserved
 * ports and retain their own serial/fit, route and cargo in the save. */
class AltairWorld(private val factory:()->SectorTraffic={AltairTraffic.create()}){
    val market=StationEconomy()
    var shipyard=ShipyardProduction()
        private set
    private val route by lazy{factory()}
    private val clocks=DoubleArray(14)
    private val manifests=Array(14){IntArray(CargoItem.values().size)}
    private data class Reinforcement(val craft:TrafficCraft,val route:SectorTraffic,
        var clock:Double=0.0,val manifest:IntArray=IntArray(CargoItem.values().size))
    private val reinforcements=mutableListOf<Reinforcement>()
    private var started=false
    var contacts:List<TrafficContact> = emptyList()
        private set
    private fun index(id:Int)=id-SectorTraffic.FIRST_ID
    private fun other(c:TrafficCraft,station:Int)=if(c.source.station==station)c.destination.station else c.source.station
    private fun capacity(c:TrafficCraft)=FleetBlueprints.cargo(
        FleetHullKey(SectorTraffic.OWNER_FACTION,c.civilian,c.modelIndex),c.hull.size)
    private fun load(c:TrafficCraft,station:Int,manifest:IntArray){
        val cargo=capacity(c)
        if(!cargo.freight)return
        val dest=other(c,station)
        market.load(station,dest,manifest,cargo.massKg,cargo.volumeLitres,
            if(dest==ShipyardProduction.STATION)shipyard.demand(market) else emptyMap(),
            if(station==ShipyardProduction.STATION)shipyard.requirements(market) else emptyMap())
    }
    private fun service(c:TrafficCraft,station:Int,manifest:IntArray){
        if(!capacity(c).freight)return
        market.unload(station,manifest)
        load(c,station,manifest)
    }
    private fun berth(c:TrafficCraft,p:TrafficContact):TrafficPort?=
        if(p.phase==TrafficPhase.TRANSIT)null else if(p.station==c.source.station)c.source else c.destination

    /** A berth is reserved from entry into approach until the vessel has
     * cleared the departure lane. Both fleets use this same gate. */
    private fun occupancy():MutableMap<Triple<Int,Boolean,Int>,Int>{
        val result=mutableMapOf<Triple<Int,Boolean,Int>,Int>()
        for(c in route.craft)berth(c,route.sample(c.id,clocks[index(c.id)]))?.let{result[it.key]=c.id}
        for(r in reinforcements)berth(r.craft,r.route.sample(r.craft.id,r.clock))?.let{result[it.key]=r.craft.id}
        return result
    }
    fun canReserve(port:TrafficPort):Boolean=port.key !in occupancy()

    private fun craftFor(order:YardOrder,source:TrafficPort,dest:TrafficPort):Reinforcement{
        val key=order.key
        val h=AltairTraffic.hull(AltairTraffic.ship(key.civilian,key.index))
        val fit=order.loadout
        val c=TrafficCraft(order.serial,order.name+" · "+order.serial,key.civilian,key.index,h,
            fit.cruiseSpeed.toDouble(),if(key.civilian)"Погрузка / разгрузка" else "Обслуживание патруля",source,dest,fit)
        return Reinforcement(c,SectorTraffic(listOf(c),initialOffsets=false,
            laneBase=14+order.serial-ShipyardProduction.FIRST_SERIAL))
    }
    private fun dispatch(occupied:MutableMap<Triple<Int,Boolean,Int>,Int>,playerPort:TrafficPort?){
        for(order in shipyard.ready){
            val key=order.key
            val h=AltairTraffic.hull(AltairTraffic.ship(key.civilian,key.index))
            val source=StationPortLayout.allPorts.firstOrNull{
                it.station==ShipyardProduction.STATION&&it.accepts(h)&&it.key !in occupied&&it.key!=playerPort?.key
            }?:continue
            val destinations=if(key.civilian)listOf(1,2,3) else listOf(3,2,1)
            val dest=destinations.asSequence().flatMap{station->StationPortLayout.ports(station).asSequence()}
                .firstOrNull{it.accepts(h)&&it.key!=playerPort?.key}?:continue
            val r=craftFor(order,source,dest)
            if(!shipyard.markDeployed(order.serial))continue
            reinforcements.add(r)
            occupied[source.key]=r.craft.id
            load(r.craft,source.station,r.manifest)
        }
    }
    fun advance(seconds:Float,playerPort:TrafficPort?=null){
        val dt=if(seconds.isFinite())seconds.coerceIn(0f,.1f).toDouble() else 0.0
        if(!started){
            for(c in route.craft){
                val p=route.sample(c.id,clocks[index(c.id)])
                val cargo=capacity(c)
                if(cargo.freight){
                    val origin=if(p.phase==TrafficPhase.SERVICE||p.phase==TrafficPhase.DEPARTURE)p.station else other(c,p.station)
                    load(c,origin,manifests[index(c.id)])
                }
            }
            started=true
        }
        market.advance(dt)
        shipyard.advance(dt,market)
        val occupied=occupancy()
        fun advanceCraft(c:TrafficCraft,path:SectorTraffic,clock:Double,manifest:IntArray,saveClock:(Double)->Unit):TrafficContact{
            val previous=path.sample(c.id,clock)
            val proposed=path.sample(c.id,clock+dt)
            val before=berth(c,previous)
            val next=berth(c,proposed)
            val owner=next?.let{occupied[it.key]}
            // Only entry into a reserved lane is blocked. Ships already
            // departing keep their reservation until outside the port.
            val waiting=next!=null&&before?.key!=next.key&&
                (playerPort?.key==next.key||owner!=null&&owner!=c.id)
            val p=if(waiting)previous else {
                saveClock((clock+dt)%path.cycleSeconds(c.id))
                if(before!=null&&before.key!=next?.key&&occupied[before.key]==c.id)occupied.remove(before.key)
                if(next!=null)occupied[next.key]=c.id
                if(previous.phase!=TrafficPhase.SERVICE&&proposed.phase==TrafficPhase.SERVICE)
                    service(c,proposed.station,manifest)
                proposed
            }
            return p.copy(waiting=waiting,freightKg=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]})
        }
        val live=route.craft.map{c->
            val i=index(c.id)
            advanceCraft(c,route,clocks[i],manifests[i]){clocks[i]=it}
        }.toMutableList()
        dispatch(occupied,playerPort)
        for(r in reinforcements)live.add(advanceCraft(r.craft,r.route,r.clock,r.manifest){r.clock=it})
        contacts=live
    }
    /** Original comma-separated traffic state remains readable. New state
     * appends the yard and each reinforcement's manifest to the same atomic
     * Preferences save as the station economy. */
    fun encodeTraffic():String{
        val original=(listOf(if(started)"1" else "0")+clocks.map{it.toString()}+
            manifests.flatMap{row->row.map{it.toString()}}).joinToString(",")
        val extra=reinforcements.joinToString(";"){r->
            listOf(r.craft.id,r.craft.source.number,r.craft.destination.station,r.craft.destination.number,r.clock)
                .joinToString(":")+":"+r.manifest.joinToString(",")
        }
        return original+"|"+shipyard.encode()+"|"+extra
    }
    fun restoreTraffic(value:String):Boolean{
        val sections=value.split('|')
        if(sections.size!=1&&sections.size!=3)return false
        val p=sections[0].split(',')
        val n=clocks.size
        val items=CargoItem.values().size
        if(p.size!=1+n+n*items||p[0] !in listOf("0","1"))return false
        val times=p.drop(1).take(n).map{it.toDoubleOrNull()?.takeIf{v->v.isFinite()&&v in 0.0..100_000.0}?:return false}
        val goods=p.drop(1+n).map{it.toIntOrNull()?.takeIf{v->v in 0..StationEconomy.LIMIT}?:return false}
        val yard=ShipyardProduction()
        val extra=mutableListOf<Reinforcement>()
        if(sections.size==3){
            if(!yard.restore(sections[1]))return false
            val tokens=if(sections[2].isEmpty())emptyList() else sections[2].split(';')
            if(tokens.size!=yard.deployed||tokens.size>ShipyardProduction.wave.size)return false
            for(token in tokens){
                val v=token.split(':')
                if(v.size!=6)return false
                val serial=v[0].toIntOrNull()?:return false
                val order=yard.orders.firstOrNull{it.serial==serial&&it.phase==YardPhase.DEPLOYED}?:return false
                if(extra.any{it.craft.id==serial})return false
                val h=AltairTraffic.hull(AltairTraffic.ship(order.key.civilian,order.key.index))
                val source=StationPortLayout.allPorts.firstOrNull{it.station==ShipyardProduction.STATION&&
                    it.number==v[1].toIntOrNull()&&it.accepts(h)}?:return false
                val dest=StationPortLayout.allPorts.firstOrNull{it.station!=source.station&&
                    it.station==v[2].toIntOrNull()&&it.number==v[3].toIntOrNull()&&it.accepts(h)}?:return false
                val r=craftFor(order,source,dest)
                r.clock=v[4].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0&&it<=r.route.cycleSeconds(serial)}?:return false
                val manifest=v[5].split(',').map{it.toIntOrNull()?.takeIf{n->n in 0..StationEconomy.LIMIT}?:return false}
                if(manifest.size!=items)return false
                val cargo=capacity(r.craft)
                if(CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}>cargo.massKg||
                    CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}>cargo.volumeLitres||
                    !cargo.freight&&manifest.any{it>0})return false
                manifest.forEachIndexed{i,count->r.manifest[i]=count}
                extra.add(r)
            }
        }
        // Restore only after all sections have been validated.
        started=p[0]=="1";times.forEachIndexed{i,v->clocks[i]=v};goods.forEachIndexed{i,v->manifests[i/items][i%items]=v}
        shipyard=yard;reinforcements.clear();reinforcements.addAll(extra)
        contacts=emptyList()
        return true
    }
}
