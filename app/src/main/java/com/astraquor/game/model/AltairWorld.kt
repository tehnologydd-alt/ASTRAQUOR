package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic

/** Simulation is owned by the game thread, not by the render rate. A saved
 * clock and cargo manifest per vessel preserve traffic and stock exactly. */
class AltairWorld(private val factory:()->SectorTraffic={AltairTraffic.create()}){
    val market=StationEconomy()
    private val route by lazy{factory()}
    private val clocks=DoubleArray(14)
    private val manifests=Array(14){IntArray(CargoItem.values().size)}
    private var started=false
    var contacts:List<TrafficContact> = emptyList()
        private set
    private fun index(id:Int)=id-SectorTraffic.FIRST_ID
    private fun other(c:TrafficCraft,station:Int)=if(c.source.station==station)c.destination.station else c.source.station
    private fun capacity(c:TrafficCraft)=FleetBlueprints.cargo(
        FleetHullKey(SectorTraffic.OWNER_FACTION,c.civilian,c.modelIndex),c.hull.size)
    private fun service(c:TrafficCraft,station:Int){
        val cargo=capacity(c)
        if(!cargo.freight)return
        val manifest=manifests[index(c.id)]
        market.unload(station,manifest)
        market.load(station,other(c,station),manifest,cargo.massKg,cargo.volumeLitres)
    }
    private fun reserved(c:TrafficCraft,p:TrafficContact,port:TrafficPort):Boolean=
        p.station==port.station&&listOf(c.source,c.destination).any{it.key==port.key}
    fun canReserve(port:TrafficPort):Boolean{
        // An NPC already on final approach, in berth or backing out has
        // priority. A cruising NPC may hold outside the approach corridor.
        return route.craft.none{c->
            val p=route.sample(c.id,clocks[index(c.id)])
            p.phase!=TrafficPhase.TRANSIT&&reserved(c,p,port)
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
                    market.load(origin,other(c,origin),manifests[index(c.id)],cargo.massKg,cargo.volumeLitres)
                }
            }
            started=true
        }
        market.advance(dt)
        contacts=route.craft.map{c->
            val i=index(c.id)
            val previous=route.sample(c.id,clocks[i])
            val proposed=route.sample(c.id,clocks[i]+dt)
            // Gate closes at the beginning of approach (on the outer
            // cruise lane), never leaving a ship stalled inside a hangar.
            val waiting=playerPort!=null&&previous.phase==TrafficPhase.TRANSIT&&proposed.phase==TrafficPhase.APPROACH&&reserved(c,proposed,playerPort)
            val p=if(waiting)previous else {
                clocks[i]=(clocks[i]+dt)%route.cycleSeconds(c.id)
                if(previous.phase!=TrafficPhase.SERVICE&&proposed.phase==TrafficPhase.SERVICE)service(c,proposed.station)
                proposed
            }
            p.copy(waiting=waiting,freightKg=CargoItem.values().sumOf{it.kg.toLong()*manifests[i][it.ordinal]})
        }
    }
    fun encodeTraffic():String=(listOf(if(started)"1" else "0")+clocks.map{it.toString()}+
        manifests.flatMap{row->row.map{it.toString()}}).joinToString(",")
    fun restoreTraffic(value:String):Boolean{
        val p=value.split(',')
        val n=clocks.size
        val items=CargoItem.values().size
        if(p.size!=1+n+n*items||p[0] !in listOf("0","1"))return false
        val times=p.drop(1).take(n).map{it.toDoubleOrNull()?.takeIf{v->v.isFinite()&&v in 0.0..100_000.0}?:return false}
        val goods=p.drop(1+n).map{it.toIntOrNull()?.takeIf{v->v in 0..StationEconomy.LIMIT}?:return false}
        started=p[0]=="1";times.forEachIndexed{i,v->clocks[i]=v};goods.forEachIndexed{i,v->manifests[i/items][i%items]=v}
        contacts=emptyList()
        return true
    }
}
