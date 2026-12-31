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
    private val localPortFree:(String,TrafficPort)->Boolean,
    private val navigation:TerritoryNavigation=TerritoryNavigation()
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
        val prices=IntArray(CargoItem.values().size)
        var reparationId=0L
        val held get()=if(reparationId!=0L)0L else manifest.indices.sumOf{manifest[it].toLong()*prices[it]}
        val foreign get()=route.isNotEmpty()&&destination.stationFaction!=home.stationFaction
        val capacity=FleetBlueprints.cargo(health.fit.key,hull.size)
        var phase=Phase.IDLE
        var clock=0.0
        var route:List<GalaxySystem> = emptyList()
        var travelAt=-1
        var jumpTarget=-1
        var source:TrafficPort?=null
        var target:TrafficPort?=null
        var homePath:SectorTraffic?=null
        var destPath:SectorTraffic?=null
        val destination get()=route.last()
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}
        val volume get()=CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}
        fun clearMission(){
            phase=if(health.alive)Phase.IDLE else Phase.LOST
            clock=0.0;route=emptyList();source=null;target=null;homePath=null;destPath=null;travelAt=-1;jumpTarget=-1;prices.fill(0);reparationId=0L
        }
    }
    private data class Offer(val route:List<GalaxySystem>,val source:TrafficPort,val target:TrafficPort,
        val mass:Long,val reparationId:Long=0L)
    private val homes by lazy{GalaxyCatalog.systems.filter{it.stationFaction!=null&&it.stations.isNotEmpty()}}
    private val ships=mutableMapOf<Int,Ship>()
    private val hulls=mutableMapOf<Int,TrafficHull>()
    private val portCache=mutableMapOf<Int,List<TrafficPort>>()
    private val factionMarket=FactionMarket()
    private var peace=PeaceTreaties(factionMarket)
    fun treasury(faction:Int)=factionMarket.balance(faction)
    fun escrow(faction:Int)=ships.values.filter{it.foreign&&it.destination.stationFaction==faction}.sumOf{it.held}
    val foreignKg get()=factionMarket.exchangedKg
    val foreignCredits get()=factionMarket.paidCredits
    internal fun purchaseMinedOre(seller:Int,system:GalaxySystem,market:StationEconomy,station:Int,manifest:IntArray):Long{
        if(!navigation.marketAllowed(seller,system)||system.stationFaction==seller)return 0L
        return factionMarket.purchaseOre(seller,requireNotNull(system.stationFaction),market,station,manifest)
    }
    fun peaceTreaty(a:Int,b:Int)=peace.treaty(a,b)
    fun peaceActive(a:Int,b:Int)=peace.active(a,b)
    /** Use only actual already-known warehouses to estimate affordable
     * agreed lots. A future route may still be blocked, so delivery is
     * conditional and an undeliverable balance has a fixed deadline. */
    fun negotiatePeace(outcome:WarOutcome):PeaceTreaty{
        val surplus=LongArray(CargoItem.values().size)
        val need=LongArray(surplus.size)
        if(outcome.winner>=0)for(system in homes){
            val faction=system.stationFaction
            if(faction!=outcome.loser&&faction!=outcome.winner)continue
            val m=peekMarket(system.name)?:continue
            for(station in 0 until m.stationCount){
                val target=m.targetStock(station)
                for(item in CargoItem.values().filter{it.tradeable&&it.price>0}){
                    val q=m.quantity(station,item)
                    if(faction==outcome.loser)surplus[item.ordinal]+=(q-maxOf(20,target[item]?:0)).coerceAtLeast(0).toLong()
                    else need[item.ordinal]+=((target[item]?:0)-q).coerceAtLeast(0).toLong()
                }
            }
        }
        return peace.sign(outcome,LongArray(surplus.size){minOf(surplus[it],need[it])})
    }
    private fun pendingReparations(id:Long):IntArray{
        val pending=IntArray(CargoItem.values().size)
        for(s in ships.values)if(s.reparationId==id&&s.phase in listOf(Phase.DEPART_HOME,Phase.JUMP_OUT,Phase.WAIT_DEST,Phase.ARRIVE_DEST))
            for(i in pending.indices)pending[i]+=s.manifest[i]
        return pending
    }
    private fun reparationsAllowed(s:Ship)=s.reparationId==0L||
        peace.permits(s.reparationId,s.health.fit.key.faction,requireNotNull(s.destination.stationFaction))
    private fun treatyFor(from:Int,to:Int?):PeaceTreaty?=to?.let{peace.treaty(from,it)?.takeIf{t->t.active&&t.loser==from&&t.winner==to}}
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
    /** Transit and delivery permissions are evaluated separately.
     * Only own and allied markets accept freight from this faction. */
    internal fun routes(home:GalaxySystem):List<List<GalaxySystem>>{
        val faction=home.stationFaction?:return emptyList()
        if(!navigation.ownStation(faction,home))return emptyList()
        return navigation.paths(home,faction,true,MAX_HOPS).filter{
            navigation.marketAllowed(faction,it.last())
        }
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
    private data class Contract(val lots:Map<CargoItem,Int>,val prices:Map<CargoItem,Int>){
        val bill get()=lots.entries.sumOf{(item,n)->n.toLong()*(prices[item]?:0)}
    }
    private fun plan(source:StationEconomy,a:Int,dest:StationEconomy,b:Int,capacity:FleetCargo,inbound:IntArray,buyer:Int?,reparationLots:IntArray?=null):Contract{
        var mass=capacity.massKg;var volume=capacity.volumeLitres
        var funds=buyer?.let{factionMarket.spendable(it)}?:Long.MAX_VALUE
        val reserve=source.targetStock(a)
        val result=linkedMapOf<CargoItem,Int>()
        val prices=linkedMapOf<CargoItem,Int>()
        val targets=dest.targetStock(b)
        for((item,shortage) in targets.mapValues{(item,n)->(n-dest.quantity(b,item)).coerceAtLeast(0)}.filterValues{it>0}.entries.sortedWith(compareByDescending<Map.Entry<CargoItem,Int>>{it.value}.thenBy{it.key.ordinal})){
            if(!item.tradeable)continue
            val price=if(reparationLots!=null)item.price else if(buyer!=null)factionMarket.quoteFromStock(item,source.quantity(a,item),reserve[item]?:1,dest.quantity(b,item),targets.getValue(item)) else 0
            val surplus=(source.quantity(a,item)-maxOf(20,reserve[item]?:0,if(buyer!=null||reparationLots!=null)source.protectedStock(a,item) else 0)).coerceAtLeast(0)
            val wanted=minOf((shortage-inbound[item.ordinal]).coerceAtLeast(0),reparationLots?.get(item.ordinal)?:Int.MAX_VALUE)
            val affordable=if(price>0&&reparationLots==null)funds/price else Long.MAX_VALUE
            val n=minOf(surplus.toLong(),wanted.toLong(),mass/item.kg,volume/item.litres,
                dest.room(b,item).toLong(),affordable).toInt()
            if(n<=0)continue
            result[item]=n
            if(price>0){prices[item]=price;if(reparationLots==null)funds-=n.toLong()*price}
            mass-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
        }
        return Contract(result,prices)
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
            val buyer=destination.stationFaction?.takeIf{it!=home.stationFaction}
            val treaty=treatyFor(requireNotNull(home.stationFaction),buyer)
            val treatyLots=treaty?.let{peace.remainingGoods(it.id,pendingReparations(it.id))}?.takeIf{lots->lots.any{it>0}}
            for((a,choices) in sourcePorts)for((b,targets) in targetPorts){
                val pending=inbound(destination,b)
                val compensation=treatyLots?.let{plan(sourceMarket,a,destMarket,b,s.capacity,pending,null,it)}
                if(compensation!=null&&compensation.lots.isNotEmpty()){
                    offers.add(Offer(route,choices.first(),targets.first(),mass(compensation.lots),requireNotNull(treaty).id))
                }else{
                    val manifest=plan(sourceMarket,a,destMarket,b,s.capacity,pending,buyer)
                    val kg=mass(manifest.lots)
                    if(kg>=MIN_LOAD_KG)offers.add(Offer(route,choices.first(),targets.first(),kg))
                }
            }
        }
        if(offers.isEmpty())return false
        // Bring stocks to the present only for promising endpoints; unseen
        // systems are initialized by the staggered local economy scheduler.
        val sourceNow=syncMarket(home.name)?:return false
        val candidates=offers.sortedWith(compareByDescending<Offer>{it.reparationId!=0L}.thenByDescending{it.mass.toDouble()/it.route.size*(if(it.route.last().stationFaction==home.stationFaction)1.15 else 1.0)}.thenBy{it.route.last().id})
        for(offer in candidates.take(12)){
            val source=sourcePorts.getValue(offer.source.station).firstOrNull{free(home,it)}?:continue
            val dest=offer.route.last()
            val destNow=syncMarket(dest.name)?:continue
            if(!navigation.marketAllowed(requireNotNull(home.stationFaction),dest))continue
            val buyer=dest.stationFaction?.takeIf{it!=home.stationFaction}
            val reparation=offer.reparationId!=0L
            if(reparation&&!peace.permits(offer.reparationId,requireNotNull(home.stationFaction),requireNotNull(buyer)))continue
            val lots=if(reparation)peace.remainingGoods(offer.reparationId,pendingReparations(offer.reparationId)) else null
            val contract=plan(sourceNow,source.station,destNow,offer.target.station,s.capacity,inbound(dest,offer.target.station),
                if(reparation)null else buyer,lots)
            if(contract.lots.isEmpty()||!reparation&&mass(contract.lots)<MIN_LOAD_KG)continue
            if(!reparation&&buyer!=null&&!factionMarket.holdTrade(buyer,contract.bill))continue
            if(!sourceNow.takeBatch(source.station,contract.lots)){
                if(!reparation&&buyer!=null)factionMarket.refund(buyer,contract.bill)
                continue
            }
            s.reparationId=offer.reparationId
            for((item,n) in contract.lots)s.manifest[item.ordinal]=n
            for((item,price) in contract.prices)s.prices[item.ordinal]=price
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
            operation=if(s.reparationId!=0L)"Репарации · "+s.destination.name
                else if(currentSystem(s)==s.home&&s.phase==Phase.DEPART_HOME)(if(s.foreign)"Торговый рейс · " else "Доставка · ")+s.destination.name
                else if(s.phase in listOf(Phase.WAIT_DEST,Phase.ARRIVE_DEST,Phase.DEPART_DEST))"Доставка из "+s.home.name else "Возврат · "+s.home.name,
            freightKg=s.mass,loadout=h.fit,hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            platesNeeded=h.platesNeeded,velocity=if(waiting||s.phase==Phase.HOME_SERVICE)TrafficPoint(0.0,0.0,0.0)
                else (p.position-previous.position)*10.0)
    }
    fun contacts(sector:String):List<TrafficContact> = ships.values.mapNotNull{
        if(it.health.alive&&currentSystem(it)?.name==sector)contact(it) else null
    }
    fun owns(id:Int)=id-FIRST_ID in ships
    internal fun cargoManifest(id:Int)=ships[id-FIRST_ID]?.manifest?.copyOf()
    internal fun jettisonCargo(id:Int):IntArray?{
        val s=ships[id-FIRST_ID]?:return null
        val result=s.manifest.copyOf()
        cancelTrade(s);s.manifest.fill(0)
        return result
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int=ships[id-FIRST_ID]?.health?.drainShield(amount)?:0
    fun damage(id:Int,amount:Int):Boolean{
        val s=ships[id-FIRST_ID]?:return false
        if(!s.health.alive)return false
        if(!s.health.damage(amount))return false
        cancelTrade(s);s.manifest.fill(0);s.clearMission()
        return true
    }
    internal fun collectFleet(counts:Array<FleetCensus>){
        for(s in ships.values)counts[s.health.fit.key.faction].record(s.health)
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
    private fun cancelTrade(s:Ship){
        if(s.foreign&&s.held>0)factionMarket.refund(requireNotNull(s.destination.stationFaction),s.held)
        s.prices.fill(0);s.reparationId=0L
    }
    private fun beginJump(s:Ship,from:GalaxySystem,returning:Boolean){
        if(returning)cancelTrade(s)
        s.phase=if(returning)Phase.JUMP_HOME else Phase.JUMP_OUT
        s.clock=0.0;s.travelAt=from.id;s.jumpTarget=-1
    }
    /** Complete individual links. If a permit is revoked before arrival,
     * turn back from that link and search again; never deliver in closed
     * space or discard the cargo. With no permitted route, hold and retry. */
    private fun advanceJump(s:Ship,dt:Double){
        val faction=s.health.fit.key.faction
        val at=GalaxyCatalog.systems[s.travelAt]
        val returning=s.phase==Phase.JUMP_HOME
        val goal=if(returning)s.home else s.destination
        if(!returning&&(!navigation.marketAllowed(faction,goal)||!reparationsAllowed(s))){
            beginJump(s,at,true);return
        }
        if(s.jumpTarget>=0&&!navigation.canEnter(faction,true,GalaxyCatalog.systems[s.jumpTarget])){
            s.jumpTarget=-1;s.clock=0.0
        }
        if(s.jumpTarget<0){
            if(at==goal){
                s.phase=if(returning)Phase.WAIT_HOME else Phase.WAIT_DEST
                s.travelAt=-1;s.clock=RETRY
                return
            }
            if(s.clock>0.0){s.clock=(s.clock-dt).coerceAtLeast(0.0);return}
            val safe=navigation.path(at,goal,faction,true)
            if(safe.size<2){
                if(!returning)beginJump(s,at,true) else s.clock=RETRY
                return
            }
            s.jumpTarget=safe[1].id;s.clock=0.0
        }
        s.clock+=dt
        if(s.clock+1e-8>=JUMP_SECONDS){
            s.travelAt=s.jumpTarget;s.jumpTarget=-1;s.clock=0.0
        }
    }
    private fun waitForPort(s:Ship,home:Boolean){
        val system=if(home)s.home else s.destination
        if(!home&&(!navigation.marketAllowed(s.health.fit.key.faction,system)||!reparationsAllowed(s))){
            beginJump(s,system,true);return
        }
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
        if(!(if(home)navigation.ownStation(s.health.fit.key.faction,system) else navigation.marketAllowed(s.health.fit.key.faction,system)&&reparationsAllowed(s))){
            // Complete the safe departure lane if a permit was withdrawn
            // during approach; never transfer the manifest to a foreign market.
            if(!home){cancelTrade(s);s.phase=Phase.DEPART_DEST;s.clock=0.0}
            return
        }
        val before=s.held
        val compensation=!home&&s.reparationId!=0L
        val kg=if(compensation){
            val due=peace.remainingGoods(s.reparationId)
            val wanted=market.demand(port.station)
            val accepted=IntArray(s.manifest.size){i->
                minOf(s.manifest[i],due[i],wanted[CargoItem.values()[i]]?:0)
            }
            val rest=accepted.copyOf()
            val delivered=market.unload(port.station,rest)
            for(i in accepted.indices){accepted[i]-=rest[i];s.manifest[i]-=accepted[i]}
            check(peace.deliver(s.reparationId,s.health.fit.key.faction,requireNotNull(system.stationFaction),accepted))
            delivered
        }else market.unload(port.station,s.manifest)
        if(!home){
            deliveredKg+=kg
            if(s.foreign){
                if(!compensation)factionMarket.settle(requireNotNull(s.home.stationFaction),before-s.held,kg)
                // Unsold goods return to their original owner. Release any
                // unused buyer credits immediately, not on a later jump.
                cancelTrade(s)
            }
        }
        if(home){
            if(s.mass==0L)s.clearMission() else{s.phase=Phase.HOME_SERVICE;s.clock=0.0}
        }else{s.phase=Phase.DEPART_DEST;s.clock=0.0}
    }
    private fun advanceShip(s:Ship,dt:Double,active:String,obstacles:()->List<ShipCollision.Body>,onImpact:((ShipCollision.Hit)->Unit)?){
        if(!s.health.alive)return
        s.health.recover(dt)
        when(s.phase){
            Phase.IDLE,Phase.LOST->return
            Phase.JUMP_OUT,Phase.JUMP_HOME->advanceJump(s,dt)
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
                        beginJump(s,system,s.phase==Phase.DEPART_DEST)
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
    fun reset(){ships.clear();cursor=0;dispatchIn=55.0;deliveredKg=0L;factionMarket.reset();peace.reset()}
    fun encode():String="4|"+cursor+"|"+dispatchIn+"|"+deliveredKg+"|"+factionMarket.encode()+"|"+peace.encode()+"|"+ships.values.sortedBy{it.home.id}.joinToString(";"){s->
        listOf(s.home.id,s.phase.name,s.clock,s.health.encode(),s.manifest.joinToString(","),
            s.route.joinToString(","){it.id.toString()},s.source?.station?:-1,s.source?.number?:-1,
            s.target?.station?:-1,s.target?.number?:-1,s.travelAt,s.jumpTarget,s.prices.joinToString(","),s.reparationId).joinToString(":")
    }
    /** Atomic restore: validate all manifests, routes, reservations and fits
     * before installing any saved freight. No stock is debited/reloaded. */
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val fields=value.split('|')
        if(fields[0] !in listOf("1","2","3","4"))return false
        val legacy=fields[0]=="1"
        val treatyVersion=fields[0]=="4"
        val trade=fields[0]=="3"||treatyVersion
        if(fields.size!=(if(treatyVersion)7 else if(trade)6 else 5))return false
        val candidatePeace=PeaceTreaties(factionMarket)
        if(!candidatePeace.restore(if(treatyVersion)fields[5] else null))return false
        val c=fields[1].toIntOrNull()?.takeIf{it in homes.indices}?:return false
        val timer=fields[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..55.0}?:return false
        val delivered=fields[3].toLongOrNull()?.takeIf{it>=0}?:return false
        val restored=mutableMapOf<Int,Ship>()
        val reservations=mutableSetOf<Pair<Int,Triple<Int,Boolean,Int>>>()
        for(record in fields.last().split(';').filter{it.isNotEmpty()}){
            val r=record.split(':')
            if(r.size!=(if(legacy)10 else if(treatyVersion)14 else if(trade)13 else 12))return false
            val home=r[0].toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?.takeIf{it in homes}?:return false
            if(home.id in restored)return false
            val phase=Phase.values().firstOrNull{it.name==r[1]}?:return false
            val clock=r[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}?:return false
            val s=newShip(home)
            if(!s.health.restore(r[3])||(phase==Phase.LOST)==s.health.alive)return false
            val counts=CargoItem.restoreLots(r[4])?:return false
            if(CargoItem.values().any{!it.tradeable&&counts[it.ordinal]>0})return false
            counts.copyInto(s.manifest)
            if(trade){
                val prices=r[12].split(',')
                if(prices.size!=s.prices.size)return false
                for(i in prices.indices){
                    val item=CargoItem.values()[i]
                    s.prices[i]=prices[i].toIntOrNull()?.takeIf{it in 0..(item.price*2)&& (it==0||item.tradeable)}?:return false
                }
            }
            if(treatyVersion){
                s.reparationId=r[13].toLongOrNull()?.takeIf{it==0L||candidatePeace.isHistorical(it)}?:return false
            }
            if(s.mass>s.capacity.massKg||s.volume>s.capacity.volumeLitres)return false
            s.phase=phase;s.clock=clock
            if(phase==Phase.IDLE||phase==Phase.LOST){
                if(s.mass!=0L||clock!=0.0||r[5].isNotEmpty()||r.subList(6,if(trade)12 else r.size).any{it!="-1"}||s.prices.any{it!=0}||s.reparationId!=0L)return false
            }else{
                val route=r[5].split(',').map{n->n.toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?:return false}
                if(route.size !in 2..(MAX_HOPS+1)||route.first()!=home||
                    route.last().stationFaction==null||(!trade&&route.last().stationFaction!=home.stationFaction)||route.last().stations.isEmpty()||
                    route.distinct().size!=route.size||!route.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(a.name,b.name)})return false
                s.route=route
                val outward=phase in listOf(Phase.DEPART_HOME,Phase.JUMP_OUT,Phase.WAIT_DEST,Phase.ARRIVE_DEST)
                if(s.foreign&&outward){
                    if(s.manifest.indices.any{s.manifest[it]>0&&s.prices[it]<=0})return false
                    if(s.reparationId!=0L){
                        val t=candidatePeace.find(s.reparationId)
                        if(t!=null&&(t.loser!=home.stationFaction||t.winner!=s.destination.stationFaction))return false
                        if(s.manifest.indices.any{i->s.manifest[i]>0&&s.prices[i]!=CargoItem.values()[i].price})return false
                    }
                }else if(s.prices.any{it!=0}||s.reparationId!=0L)return false
                fun port(system:GalaxySystem,a:Int,b:Int)=ports(system).firstOrNull{it.station==a&&it.number==b&&it.accepts(s.hull)}
                s.source=port(home,r[6].toIntOrNull()?:return false,r[7].toIntOrNull()?:return false)?:return false
                s.target=port(s.destination,r[8].toIntOrNull()?:return false,r[9].toIntOrNull()?:return false)?:return false
                s.homePath=path(s,home,s.source!!);s.destPath=path(s,s.destination,s.target!!)
                val jumping=phase==Phase.JUMP_OUT||phase==Phase.JUMP_HOME
                if(legacy&&jumping){
                    if(clock>JUMP_SECONDS*(route.size-1))return false
                    val ordered=if(phase==Phase.JUMP_OUT)route else route.asReversed()
                    val index=(clock/JUMP_SECONDS).toInt().coerceAtMost(ordered.lastIndex)
                    s.travelAt=ordered[index].id
                    s.jumpTarget=ordered.getOrNull(index+1)?.id?:-1
                    s.clock=if(s.jumpTarget<0)0.0 else clock-index*JUMP_SECONDS
                }else if(!legacy){
                    s.travelAt=r[10].toIntOrNull()?:return false
                    s.jumpTarget=r[11].toIntOrNull()?:return false
                }
                if(jumping){
                    val at=GalaxyCatalog.systems.getOrNull(s.travelAt)?:return false
                    if(s.jumpTarget>=0){
                        val next=GalaxyCatalog.systems.getOrNull(s.jumpTarget)?:return false
                        if(!GalaxyCatalog.canJump(at.name,next.name))return false
                    }else if(s.jumpTarget != -1)return false
                }else if(s.travelAt!=-1||s.jumpTarget!=-1)return false
                val p=currentPath(s)
                val valid=when(phase){
                    Phase.DEPART_HOME,Phase.DEPART_DEST->p!=null&&clock<=p.waypointSeconds(s.id)
                    Phase.ARRIVE_HOME,Phase.ARRIVE_DEST->p!=null&&clock in p.waypointSeconds(s.id)..p.cycleSeconds(s.id)
                    Phase.JUMP_OUT,Phase.JUMP_HOME->s.clock<=if(s.jumpTarget>=0)JUMP_SECONDS else RETRY
                    Phase.WAIT_HOME,Phase.WAIT_DEST,Phase.HOME_SERVICE->clock<=RETRY
                    else->false
                }
                if(!valid)return false
                reservedPort(s)?.let{if(!reservations.add(requireNotNull(currentSystem(s)).id to it.key))return false}
            }
            restored[home.id]=s
        }
        for((id,fleet) in restored.values.filter{it.reparationId!=0L}.groupBy{it.reparationId}){
            val t=candidatePeace.find(id)?:continue
            if(t.active&&t.goods.indices.any{i->fleet.sumOf{it.manifest[i]}>t.goods[i]-t.received[i]})return false
        }
        if(!factionMarket.restore(if(trade)fields[4] else null,restored.values.sumOf{it.held}))return false
        peace=candidatePeace
        ships.clear();ships.putAll(restored);cursor=c;dispatchIn=timer;deliveredKg=delivered
        return true
    }
}
