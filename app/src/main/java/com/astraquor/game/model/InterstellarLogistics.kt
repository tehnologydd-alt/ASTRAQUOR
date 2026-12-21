package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.StationPortLayout

/**
 * A finite initial charter fleet: one persistent medium freighter per
 * inhabited home system. No local vessel is copied or removed from its route.
 * Cargo exists exactly once: source warehouse, manifest, or destination.
 */
internal class InterstellarLogistics(
    private val peekMarket:(String)->StationEconomy?,
    private val syncMarket:(String)->StationEconomy?,
    private val localPortFree:(String,TrafficPort)->Boolean
){
    companion object{
        const val FIRST_ID=70000
        const val MODEL=1
        const val JUMP_SECONDS=45.0
        private const val MAX_HOPS=3
        private const val RETRY=3.0
        private const val MIN_LOAD_KG=5_000L
    }
    internal enum class Phase{
        IDLE,DEPART_HOME,JUMP_OUT,WAIT_DEST,ARRIVE_DEST,DEPART_DEST,
        JUMP_HOME,WAIT_HOME,ARRIVE_HOME,HOME_SERVICE,LOST
    }
    private class Ship(val home:GalaxySystem,val hull:TrafficHull,val health:NpcMaintenance){
        val id get()=FIRST_ID+home.id
        val manifest=IntArray(CargoItem.values().size)
        val capacity=FleetBlueprints.cargo(health.fit.key,hull.size)
        var phase=Phase.IDLE
        var clock=0.0
        var route:List<GalaxySystem> = emptyList()
        var source:TrafficPort?=null
        var target:TrafficPort?=null
        var homePath:SectorTraffic?=null
        var destPath:SectorTraffic?=null
        val destination get()=route.last()
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}
        val volume get()=CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}
        fun clearMission(){
            phase=if(health.alive)Phase.IDLE else Phase.LOST
            clock=0.0;route=emptyList();source=null;target=null;homePath=null;destPath=null
        }
    }
    private data class Offer(val route:List<GalaxySystem>,val source:TrafficPort,val target:TrafficPort,
        val mass:Long)
    private val homes by lazy{GalaxyCatalog.systems.filter{it.stationFaction!=null&&it.stations.isNotEmpty()}}
    private val ships=mutableMapOf<Int,Ship>()
    private val hulls=mutableMapOf<Int,TrafficHull>()
    private val portCache=mutableMapOf<Int,List<TrafficPort>>()
    private val routeCache=mutableMapOf<Int,List<List<GalaxySystem>>>()
    private var cursor=0
    private var dispatchIn=55.0
    var deliveredKg=0L
        private set
    private fun hull(faction:Int)=hulls.getOrPut(faction){AltairTraffic.hull(AltairTraffic.ship(true,MODEL,faction))}
    private fun ports(system:GalaxySystem)=portCache.getOrPut(system.id){
        if(system.id==0)StationPortLayout.allPorts else FactionTraffic.ports(system.name)
    }
    private fun newShip(home:GalaxySystem):Ship{
        val faction=requireNotNull(home.stationFaction)
        return Ship(home,hull(faction),NpcMaintenance(NpcShipyard.commission(FIRST_ID+home.id,FleetHullKey(faction,true,MODEL))))
    }
    /** Up to three actual adjacent jumps, wholly inside one faction's territory. */
    internal fun routes(home:GalaxySystem):List<List<GalaxySystem>> = routeCache.getOrPut(home.id){
        if(home.stationFaction==null)return@getOrPut emptyList()
        val queue=java.util.ArrayDeque<List<GalaxySystem>>()
        val seen=mutableSetOf(home.id)
        val result=mutableListOf<List<GalaxySystem>>()
        queue.add(listOf(home))
        while(queue.isNotEmpty()){
            val path=queue.removeFirst()
            if(path.size>MAX_HOPS)continue
            for(next in GalaxyCatalog.neighbours(path.last().name)){
                if(next.stationFaction!=home.stationFaction||next.stations.isEmpty()||!seen.add(next.id))continue
                val route=path+next
                result.add(route);queue.add(route)
            }
        }
        result
    }
    private fun path(ship:Ship,system:GalaxySystem,port:TrafficPort):SectorTraffic{
        val station=system.stations[port.station]
        // Existing one-way hangar geometry and cruise lanes, split at a
        // distinct outer jump waypoint. No teleport inside a station.
        val outward=TrafficPoint(station.x,0.0,station.z).unit()
        val lateral=TrafficPoint(-outward.z,0.0,outward.x)
        val waypoint=TrafficPoint(station.x,station.y,station.z)+outward*18_000.0+
            lateral*((ship.home.id%11-5)*1100.0)
        val craft=TrafficCraft(ship.id,"Межзвёздный Т2-"+(ship.home.id+1).toString().padStart(3,'0'),
            true,MODEL,ship.hull,ship.health.fit.cruiseSpeed.toDouble(),"Межсистемная доставка",
            port,port,ship.health.fit,patrol=waypoint)
        return SectorTraffic(listOf(craft),initialOffsets=false,laneBase=18+ship.home.id%13,
            cruiseAltitude=system.stations.maxOf{it.y+it.radius}+4500.0)
    }
    private fun currentSystem(s:Ship):GalaxySystem?=when(s.phase){
        Phase.DEPART_HOME,Phase.WAIT_HOME,Phase.ARRIVE_HOME,Phase.HOME_SERVICE->s.home
        Phase.WAIT_DEST,Phase.ARRIVE_DEST,Phase.DEPART_DEST->s.destination
        else->null
    }
    private fun currentPath(s:Ship)=if(currentSystem(s)==s.home)s.homePath else s.destPath
    private fun reservedPort(s:Ship):TrafficPort?=when(s.phase){
        Phase.DEPART_HOME,Phase.ARRIVE_HOME,Phase.HOME_SERVICE->s.source
        Phase.ARRIVE_DEST,Phase.DEPART_DEST->s.target
        else->null
    }
    fun blockedPorts(sector:String):Set<Triple<Int,Boolean,Int>> =
        ships.values.mapNotNull{s->if(currentSystem(s)?.name==sector)reservedPort(s)?.key else null}.toSet()
    private fun free(system:GalaxySystem,port:TrafficPort)=port.key !in blockedPorts(system.name)&&localPortFree(system.name,port)
    private fun inbound(dest:GalaxySystem,station:Int):IntArray{
        val totals=IntArray(CargoItem.values().size)
        for(s in ships.values){
            if(s.phase !in listOf(Phase.DEPART_HOME,Phase.JUMP_OUT,Phase.WAIT_DEST,Phase.ARRIVE_DEST))continue
            if(s.destination!=dest||s.target?.station!=station)continue
            for(i in totals.indices)totals[i]+=s.manifest[i]
        }
        return totals
    }
    private fun plan(source:StationEconomy,a:Int,dest:StationEconomy,b:Int,capacity:FleetCargo,inbound:IntArray):Map<CargoItem,Int>{
        var mass=capacity.massKg;var volume=capacity.volumeLitres
        val reserve=source.targetStock(a)
        val result=linkedMapOf<CargoItem,Int>()
        for((item,shortage) in dest.demand(b).entries.sortedWith(compareByDescending<Map.Entry<CargoItem,Int>>{it.value}.thenBy{it.key.ordinal})){
            if(!item.tradeable)continue
            val surplus=(source.quantity(a,item)-maxOf(20,reserve[item]?:0)).coerceAtLeast(0)
            val wanted=(shortage-inbound[item.ordinal]).coerceAtLeast(0)
            val n=minOf(surplus.toLong(),wanted.toLong(),mass/item.kg,volume/item.litres,
                dest.room(b,item).toLong()).toInt()
            if(n<=0)continue
            result[item]=n;mass-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
        }
        return result
    }
    private fun mass(cargo:Map<CargoItem,Int>)=cargo.entries.sumOf{(item,n)->item.kg.toLong()*n}
    internal fun dispatch(home:GalaxySystem):Boolean{
        if(home.stationFaction==null||home.stations.isEmpty())return false
        if(ships[home.id]?.phase?.let{it!=Phase.IDLE}==true)return false
        val sourceMarket=peekMarket(home.name)?:return false
        val s=ships.getOrPut(home.id){newShip(home)}
        if(!s.health.alive)return false
        val sourcePorts=ports(home).filter{it.accepts(s.hull)}.groupBy{it.station}
        val offers=mutableListOf<Offer>()
        for(route in routes(home)){
            val destination=route.last()
            val destMarket=peekMarket(destination.name)?:continue
            val targetPorts=ports(destination).filter{it.accepts(s.hull)}.groupBy{it.station}
            for((a,choices) in sourcePorts)for((b,targets) in targetPorts){
                val manifest=plan(sourceMarket,a,destMarket,b,s.capacity,inbound(destination,b))
                val kg=mass(manifest)
                if(kg>=MIN_LOAD_KG)offers.add(Offer(route,choices.first(),targets.first(),kg))
            }
        }
        if(offers.isEmpty())return false
        // Bring stocks to the present only for promising endpoints; unseen
        // systems are initialized by the staggered local economy scheduler.
        val sourceNow=syncMarket(home.name)?:return false
        val candidates=offers.sortedWith(compareByDescending<Offer>{it.mass.toDouble()/it.route.size}.thenBy{it.route.last().id})
        for(offer in candidates.take(12)){
            val source=sourcePorts.getValue(offer.source.station).firstOrNull{free(home,it)}?:continue
            val dest=offer.route.last()
            val destNow=syncMarket(dest.name)?:continue
            val manifest=plan(sourceNow,source.station,destNow,offer.target.station,s.capacity,inbound(dest,offer.target.station))
            if(mass(manifest)<MIN_LOAD_KG||!sourceNow.takeBatch(source.station,manifest))continue
            for((item,n) in manifest)s.manifest[item.ordinal]=n
            s.source=source;s.target=offer.target;s.route=offer.route
            s.homePath=path(s,home,source);s.destPath=path(s,dest,offer.target)
            s.phase=Phase.DEPART_HOME;s.clock=0.0
            ships[home.id]=s
            return true
        }
        return false
    }
    private fun contact(s:Ship,time:Double=s.clock):TrafficContact?{
        val path=currentPath(s)?:return null
        val end=path.cycleSeconds(s.id)
        val waiting=s.phase==Phase.WAIT_HOME||s.phase==Phase.WAIT_DEST
        val sampleTime=when{
            waiting->path.waypointSeconds(s.id)
            s.phase==Phase.HOME_SERVICE->0.0
            else->time.coerceIn(0.0,end)
        }
        val p=path.sample(s.id,sampleTime)
        val h=s.health
        val previous=path.sample(s.id,(sampleTime-.1).coerceAtLeast(0.0))
        return p.copy(phase=if(waiting)TrafficPhase.TRANSIT else p.phase,waiting=waiting,
            operation=if(currentSystem(s)==s.home&&s.phase==Phase.DEPART_HOME)"Доставка · "+s.destination.name
                else if(s.phase in listOf(Phase.WAIT_DEST,Phase.ARRIVE_DEST,Phase.DEPART_DEST))"Доставка из "+s.home.name else "Возврат · "+s.home.name,
            freightKg=s.mass,loadout=h.fit,hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            platesNeeded=h.platesNeeded,velocity=if(waiting||s.phase==Phase.HOME_SERVICE)TrafficPoint(0.0,0.0,0.0)
                else (p.position-previous.position)*10.0)
    }
    fun contacts(sector:String):List<TrafficContact> = ships.values.mapNotNull{
        if(it.health.alive&&currentSystem(it)?.name==sector)contact(it) else null
    }
    fun owns(id:Int)=id-FIRST_ID in ships
    fun damage(id:Int,amount:Int):Boolean{
        val s=ships[id-FIRST_ID]?:return false
        if(!s.health.alive)return false
        if(!s.health.damage(amount))return false
        s.manifest.fill(0);s.clearMission()
        return true
    }
    internal fun lostSlots(home:Int):List<FleetLoss>{
        val s=ships[home]?:return emptyList()
        return if(s.phase==Phase.LOST&&!s.health.alive)listOf(FleetLoss(home,s.id,s.health.fit.key)) else emptyList()
    }
    internal fun deployReplacement(loss:FleetLoss):Boolean{
        if(loss !in lostSlots(loss.home))return false
        val previous=ships.getValue(loss.home)
        ships[loss.home]=newShip(previous.home)
        return true
    }
    private fun waitForPort(s:Ship,home:Boolean){
        val system=if(home)s.home else s.destination
        val requested=requireNotNull(if(home)s.source else s.target)
        syncMarket(system.name)?:return
        val port=ports(system).firstOrNull{it.station==requested.station&&it.accepts(s.hull)&&free(system,it)}?:return
        val p=path(s,system,port)
        if(home){s.source=port;s.homePath=p;s.phase=Phase.ARRIVE_HOME}
        else{s.target=port;s.destPath=p;s.phase=Phase.ARRIVE_DEST}
        s.clock=p.waypointSeconds(s.id)
    }
    private fun unload(s:Ship,home:Boolean){
        val system=if(home)s.home else s.destination
        val port=requireNotNull(if(home)s.source else s.target)
        val market=syncMarket(system.name)?:return
        val kg=market.unload(port.station,s.manifest)
        if(!home)deliveredKg+=kg
        if(home){
            if(s.mass==0L)s.clearMission() else{s.phase=Phase.HOME_SERVICE;s.clock=0.0}
        }else{s.phase=Phase.DEPART_DEST;s.clock=0.0}
    }
    private fun advanceShip(s:Ship,dt:Double,active:String,obstacles:()->List<ShipCollision.Body>,onImpact:((ShipCollision.Hit)->Unit)?){
        if(!s.health.alive)return
        s.health.recover(dt)
        when(s.phase){
            Phase.IDLE,Phase.LOST->return
            Phase.JUMP_OUT,Phase.JUMP_HOME->{
                s.clock+=dt
                if(s.clock+1e-8>=JUMP_SECONDS*(s.route.size-1)){
                    s.phase=if(s.phase==Phase.JUMP_OUT)Phase.WAIT_DEST else Phase.WAIT_HOME
                    s.clock=RETRY
                }
            }
            Phase.WAIT_DEST,Phase.WAIT_HOME->{
                s.clock+=dt
                if(s.clock>=RETRY){s.clock=0.0;waitForPort(s,s.phase==Phase.WAIT_HOME)}
            }
            Phase.HOME_SERVICE->{
                s.clock+=dt
                if(s.clock>=RETRY){s.clock=0.0;unload(s,true)}
            }
            else->{
                val p=currentPath(s)?:return
                val departure=s.phase==Phase.DEPART_HOME||s.phase==Phase.DEPART_DEST
                val limit=if(departure)p.waypointSeconds(s.id) else p.cycleSeconds(s.id)
                val proposed=minOf(limit,s.clock+dt)
                val system=requireNotNull(currentSystem(s))
                if(system.name==active&&onImpact!=null&&dt>0){
                    val previous=contact(s)!!
                    val next=contact(s,proposed)!!
                    if(previous.position!=next.position){
                        val hit=ShipCollision.firstHit(ShipCollision.traffic(previous),ShipCollision.traffic(next),obstacles(),dt.toFloat())
                        if(hit!=null){onImpact(hit);return}
                    }
                }
                s.clock=proposed
                if(proposed>=limit){
                    if(departure){
                        // Catch local clocks up with the port still reserved,
                        // then release it exactly once at the jump point.
                        syncMarket(system.name)
                        s.phase=if(s.phase==Phase.DEPART_HOME)Phase.JUMP_OUT else Phase.JUMP_HOME
                        s.clock=0.0
                    }else unload(s,s.phase==Phase.ARRIVE_HOME)
                }
            }
        }
    }
    fun advance(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},onImpact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0.0)return
        advanceMissions(dt,active,obstacles,onImpact)
        dispatchIn-=dt
        if(dispatchIn<=0.0&&homes.isNotEmpty()){
            val home=homes[cursor];cursor=(cursor+1)%homes.size;dispatchIn=1.0
            dispatch(home)
        }
    }
    internal fun advanceMissions(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},
        onImpact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0.0)return
        for(s in ships.values)advanceShip(s,dt,active,obstacles,onImpact)
    }
    fun reset(){ships.clear();cursor=0;dispatchIn=55.0;deliveredKg=0L}
    fun encode():String="1|"+cursor+"|"+dispatchIn+"|"+deliveredKg+"|"+ships.values.sortedBy{it.home.id}.joinToString(";"){s->
        listOf(s.home.id,s.phase.name,s.clock,s.health.encode(),s.manifest.joinToString(","),
            s.route.joinToString(","){it.id.toString()},s.source?.station?:-1,s.source?.number?:-1,
            s.target?.station?:-1,s.target?.number?:-1).joinToString(":")
    }
    /** Atomic restore: validate all manifests, routes, reservations and fits
     * before installing any saved freight. No stock is debited/reloaded. */
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val fields=value.split('|',limit=5)
        if(fields.size!=5||fields[0]!="1")return false
        val c=fields[1].toIntOrNull()?.takeIf{it in homes.indices}?:return false
        val timer=fields[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..55.0}?:return false
        val delivered=fields[3].toLongOrNull()?.takeIf{it>=0}?:return false
        val restored=mutableMapOf<Int,Ship>()
        val reservations=mutableSetOf<Pair<Int,Triple<Int,Boolean,Int>>>()
        for(record in fields[4].split(';').filter{it.isNotEmpty()}){
            val r=record.split(':')
            if(r.size!=10)return false
            val home=r[0].toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?.takeIf{it in homes}?:return false
            if(home.id in restored)return false
            val phase=Phase.values().firstOrNull{it.name==r[1]}?:return false
            val clock=r[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}?:return false
            val s=newShip(home)
            if(!s.health.restore(r[3])||(phase==Phase.LOST)==s.health.alive)return false
            val counts=r[4].split(',')
            if(counts.size!=s.manifest.size)return false
            for((i,n) in counts.withIndex()){
                s.manifest[i]=n.toIntOrNull()?.takeIf{it>=0&&(it==0||CargoItem.values()[i].tradeable)}?:return false
            }
            if(s.mass>s.capacity.massKg||s.volume>s.capacity.volumeLitres)return false
            s.phase=phase;s.clock=clock
            if(phase==Phase.IDLE||phase==Phase.LOST){
                if(s.mass!=0L||clock!=0.0||r[5].isNotEmpty()||r.drop(6).any{it!="-1"})return false
            }else{
                val route=r[5].split(',').map{n->n.toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?:return false}
                if(route !in routes(home))return false
                s.route=route
                fun port(system:GalaxySystem,a:Int,b:Int)=ports(system).firstOrNull{it.station==a&&it.number==b&&it.accepts(s.hull)}
                s.source=port(home,r[6].toIntOrNull()?:return false,r[7].toIntOrNull()?:return false)?:return false
                s.target=port(s.destination,r[8].toIntOrNull()?:return false,r[9].toIntOrNull()?:return false)?:return false
                s.homePath=path(s,home,s.source!!);s.destPath=path(s,s.destination,s.target!!)
                val p=currentPath(s)
                val valid=when(phase){
                    Phase.DEPART_HOME,Phase.DEPART_DEST->p!=null&&clock<=p.waypointSeconds(s.id)
                    Phase.ARRIVE_HOME,Phase.ARRIVE_DEST->p!=null&&clock in p.waypointSeconds(s.id)..p.cycleSeconds(s.id)
                    Phase.JUMP_OUT,Phase.JUMP_HOME->clock<=JUMP_SECONDS*(route.size-1)
                    Phase.WAIT_HOME,Phase.WAIT_DEST,Phase.HOME_SERVICE->clock<=RETRY
                    else->false
                }
                if(!valid)return false
                reservedPort(s)?.let{if(!reservations.add(requireNotNull(currentSystem(s)).id to it.key))return false}
            }
            restored[home.id]=s
        }
        ships.clear();ships.putAll(restored);cursor=c;dispatchIn=timer;deliveredKg=delivered
        return true
    }
}
