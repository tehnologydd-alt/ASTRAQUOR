package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.StationPortLayout

/** Finite visiting mining fleet. It travels from a real home berth to a
 * common asteroid ledger, sells at a host refinery/terminal only when docked,
 * then returns home. There is no separate or infinite NPC deposit. */
internal class AlliedMining(
    private val navigation:TerritoryNavigation,
    private val knownMarket:(String)->StationEconomy?,
    private val syncMarket:(String)->StationEconomy?,
    private val deposits:(String)->List<Deposit>,
    private val localMines:(String)->Set<Int>,
    private val portFree:(String,TrafficPort)->Boolean,
    private val buyerFunds:(Int)->Long,
    private val sell:(Int,GalaxySystem,StationEconomy,Int,IntArray)->Long
){
    companion object{
        const val FIRST_ID=90000
        private const val MAX_HOPS=3
        private const val RETRY=3.0
        private const val INITIAL_DELAY=90.0
    }
    private enum class Phase{IDLE,DEPART,JUMP_OUT,WORK,WAIT_SALE,ARRIVE_SALE,DEPART_SALE,JUMP_HOME,WAIT_HOME,ARRIVE_HOME,HOME_SERVICE,LOST}
    internal data class Assignment(val home:GalaxySystem,val model:Int){
        val id get()=FIRST_ID+home.id*2+model-4
    }
    private class Ship(val assignment:Assignment,val hull:TrafficHull,val health:NpcMaintenance){
        val home get()=assignment.home
        val model get()=assignment.model
        val id get()=assignment.id
        val faction get()=health.fit.key.faction
        val capacity=FleetBlueprints.cargo(health.fit.key,hull.size)
        val manifest=IntArray(CargoItem.values().size)
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}
        val volume get()=CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}
        var phase=Phase.IDLE
        var route:List<GalaxySystem> = emptyList()
        val destination get()=route.last()
        var homePort:TrafficPort?=null
        var salePort:TrafficPort?=null
        var mine:MiningSite?=null
        var homePath:SectorTraffic?=null
        var workPath:SectorTraffic?=null
        var clock=0.0
        var carry=0.0
        var stop:Double?=null
        var recall=false
        var jumpAt=-1
        var jumpNext=-1
        fun clear(){
            phase=if(health.alive)Phase.IDLE else Phase.LOST
            route=emptyList();homePort=null;salePort=null;mine=null;homePath=null;workPath=null
            clock=0.0;carry=0.0;stop=null;recall=false;jumpAt=-1;jumpNext=-1
        }
    }
    private val hulls=mutableMapOf<Pair<Int,Int>,TrafficHull>()
    private val portCache=mutableMapOf<Int,List<TrafficPort>>()
    private val ships=linkedMapOf<Int,Ship>()
    private fun hull(faction:Int,model:Int)=hulls.getOrPut(faction to model){AltairTraffic.hull(AltairTraffic.ship(true,model,faction))}
    private fun ports(s:GalaxySystem)=portCache.getOrPut(s.id){if(s.id==0)StationPortLayout.allPorts else FactionTraffic.ports(s.name)}
    private fun industrial(s:GalaxySystem,p:TrafficPort)=s.stationKind(p.station) in listOf(StationKind.REFINERY,StationKind.TRADE)
    /** At most two dedicated assignments per faction, preferably at a
     * frontier with a compatible industrial berth. Not copied local ships. */
    internal val assignments:List<Assignment> by lazy{
        (0..3).flatMap{f->listOf(4,5).mapNotNull{m->
            val h=hull(f,m)
            val open=FactionDiplomacy().also{d->for(a in 0..3)for(b in a+1..3)d.set(a,b,FactionRelation.ALLIANCE)}
            val transit=TerritoryNavigation(open)
            val systems=GalaxyCatalog.systems.filter{it.stationFaction==f&&it.stations.isNotEmpty()}
                .sortedWith(compareBy<GalaxySystem>{s->
                    GalaxyCatalog.reachable(s.name,MAX_HOPS).filter{it.stationFaction!=null&&it.stationFaction!=f}
                        .minOfOrNull{GalaxyCatalog.jumpDistance(s.name,it.name)}?:999
                }.thenBy{if(it.stations.size>=2)0 else 1}.thenBy{it.id})
            systems.firstOrNull{s->ports(s).any{industrial(s,it)&&it.accepts(h)}&&
                transit.paths(s,f,true,MAX_HOPS).any{r->val dest=r.last();dest.stationFaction!=null&&dest.stationFaction!=f&&
                    ports(dest).any{industrial(dest,it)&&it.accepts(h)}}}?.let{Assignment(it,m)}
        }}
    }
    private fun newShip(a:Assignment)=Ship(a,hull(requireNotNull(a.home.stationFaction),a.model),
        NpcMaintenance(NpcShipyard.commission(a.id,FleetHullKey(requireNotNull(a.home.stationFaction),true,a.model))))
    private var cursor=0
    private var dispatchIn=INITIAL_DELAY
    var minedKg=0L
        private set
    var soldKg=0L
        private set
    private fun name(s:Ship)="Союзный добытчик Т"+(s.model-2)+"-"+s.home.id.toString().padStart(3,'0')
    private fun makeHomePath(s:Ship,p:TrafficPort):SectorTraffic{
        val station=s.home.stations[p.station]
        val outward=TrafficPoint(station.x,0.0,station.z).unit()
        val waypoint=TrafficPoint(station.x,station.y,station.z)+outward*22_000.0+
            TrafficPoint(-outward.z,0.0,outward.x)*((s.model-4)*1200.0)
        val craft=TrafficCraft(s.id,name(s),true,s.model,s.hull,s.health.fit.cruiseSpeed.toDouble(),
            "Союзная добыча",p,p,s.health.fit,patrol=waypoint)
        return SectorTraffic(listOf(craft),initialOffsets=false,laneBase=52+s.model-4,
            cruiseAltitude=s.home.stations.maxOf{it.y+it.radius}+4500.0)
    }
    private fun makeWorkPath(s:Ship,p:TrafficPort,site:MiningSite):SectorTraffic{
        val craft=TrafficCraft(s.id,name(s),true,s.model,s.hull,s.health.fit.cruiseSpeed.toDouble(),
            "Союзная добыча",p,p,s.health.fit,mine=site)
        return SectorTraffic(listOf(craft),initialOffsets=false,laneBase=58+s.model-4+s.faction*2,
            cruiseAltitude=s.destination.stations.maxOf{it.y+it.radius}+4500.0,miningJumpLane=true)
    }
    private fun system(s:Ship):GalaxySystem?=when(s.phase){
        Phase.DEPART,Phase.WAIT_HOME,Phase.ARRIVE_HOME,Phase.HOME_SERVICE->s.home
        Phase.WORK,Phase.WAIT_SALE,Phase.ARRIVE_SALE,Phase.DEPART_SALE->s.destination
        else->null
    }
    private fun allowed(s:Ship)=navigation.marketAllowed(s.faction,s.destination)&&s.destination.stationFaction!=s.faction
    fun blockedPorts(name:String)=ships.values.mapNotNull{s->
        if(system(s)?.name!=name)null else when(s.phase){
            Phase.DEPART,Phase.ARRIVE_HOME,Phase.HOME_SERVICE->s.homePort?.key
            Phase.ARRIVE_SALE,Phase.DEPART_SALE->s.salePort?.key
            else->null
        }
    }.toSet()
    fun reservedMines(name:String)=ships.values.filter{s->s.route.isNotEmpty()&&s.destination.name==name&&
        s.phase in listOf(Phase.DEPART,Phase.JUMP_OUT,Phase.WORK)}.mapNotNull{it.mine?.id}.toSet()
    private fun free(system:GalaxySystem,p:TrafficPort)=p.key !in blockedPorts(system.name)&&portFree(system.name,p)
    internal fun dispatch(a:Assignment):Boolean{
        if(a !in assignments||!navigation.ownStation(requireNotNull(a.home.stationFaction),a.home))return false
        val s=ships[a.id]?:newShip(a)
        if(s.phase!=Phase.IDLE||!s.health.alive)return false
        if((0..3).none{it!=s.faction&&navigation.diplomacy.relation(s.faction,it)==FactionRelation.ALLIANCE&&buyerFunds(it)>0})return false
        val routes=navigation.paths(a.home,s.faction,true,MAX_HOPS)
            .filter{r->r.last().stationFaction!=s.faction&&navigation.marketAllowed(s.faction,r.last())}
        for(route in routes){
            val dest=route.last()
            if(buyerFunds(requireNotNull(dest.stationFaction))<=0)continue
            // Keep a bounded number of visitors in each sector.
            if(ships.values.any{it.route.isNotEmpty()&&it.destination==dest})continue
            val preview=knownMarket(dest.name)?:continue
            val candidates=ports(dest).filter{it.accepts(s.hull)&&industrial(dest,it)}
                .sortedByDescending{p->(0..5).sumOf{NpcMining.shortage(preview,p.station,it)}}
            if(candidates.isEmpty())continue
            val m=syncMarket(dest.name)?:continue
            val ore=deposits(dest.name)
            val reserved=localMines(dest.name)+reservedMines(dest.name)
            val target=candidates.firstNotNullOfOrNull{p->NpcMining.chooseForStation(ore,m,p.station,reserved)?.let{p to it}}?:continue
            if(syncMarket(s.home.name)==null)return false
            val source=ports(s.home).firstOrNull{it.accepts(s.hull)&&industrial(s.home,it)&&free(s.home,it)}?:return false
            s.route=route;s.homePort=source;s.salePort=target.first;s.mine=target.second
            s.homePath=makeHomePath(s,source);s.workPath=makeWorkPath(s,target.first,target.second)
            s.phase=Phase.DEPART;s.clock=0.0
            ships[s.id]=s
            return true
        }
        return false
    }
    private fun contact(s:Ship,time:Double=s.clock):TrafficContact?{
        val home=system(s)==s.home
        val p=(if(home)s.homePath else s.workPath)?:return null
        val waiting=s.phase==Phase.WAIT_HOME||s.phase==Phase.WAIT_SALE
        val sampleTime=when(s.phase){
            Phase.WAIT_HOME->p.waypointSeconds(s.id)
            Phase.WAIT_SALE->p.miningExitSeconds(s.id)
            Phase.HOME_SERVICE->0.0
            else->time.coerceIn(0.0,p.cycleSeconds(s.id))
        }
        val c=p.sample(s.id,sampleTime)
        val prev=p.sample(s.id,(sampleTime-.1).coerceAtLeast(0.0))
        val digging=s.phase==Phase.WORK&&c.phase==TrafficPhase.MINING
        val active=digging&&if(s.model==5)NpcMiningDroneOps.flights(c.miningElapsed,s.stop).any{it.phase!=MiningFleet.Phase.DOCKED}
            else !s.recall&&s.stop==null
        val h=s.health
        return c.copy(phase=if(waiting)TrafficPhase.TRANSIT else c.phase,waiting=waiting,freightKg=s.mass,
            operation=if(s.recall)"Возврат · договор расторгнут" else if(s.phase==Phase.WORK)"Добыча по союзному договору" else
                if(home)"Союзная добыча · "+s.destination.name else "Продажа руды · "+s.home.name,
            loadout=h.fit,hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            platesNeeded=h.platesNeeded,repairState=h.state,upgrades=h.upgrades,repairedPoints=h.repairedPoints,mineId=if(digging)s.mine?.id else null,miningActive=active,
            droneStopElapsed=if(digging)s.stop else null,miningElapsed=if(digging)c.miningElapsed else 0.0,
            velocity=if(waiting||s.phase==Phase.HOME_SERVICE)TrafficPoint(0.0,0.0,0.0) else (c.position-prev.position)*10.0)
    }
    fun contacts(name:String)=ships.values.mapNotNull{s->if(s.health.alive&&system(s)?.name==name)contact(s) else null}
    fun owns(id:Int)=id in ships
    internal fun cargoManifest(id:Int)=ships[id]?.manifest?.copyOf()
    internal fun jettisonCargo(id:Int):IntArray?{
        val goods=ships[id]?.manifest?:return null
        val result=goods.copyOf();goods.fill(0);return result
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int=ships[id]?.health?.drainShield(amount)?:0
    fun damage(id:Int,amount:Int):Boolean{
        val s=ships[id]?:return false
        if(!s.health.damage(amount))return false
        s.manifest.fill(0);s.clear();return true
    }
    internal fun collectFleet(counts:Array<FleetCensus>){
        for(s in ships.values)counts[s.health.fit.key.faction].record(s.health)
    }
    fun lostSlots(home:Int)=ships.values.filter{it.home.id==home&&it.phase==Phase.LOST}
        .map{FleetLoss(home,it.id,it.health.fit.key)}
    fun deployReplacement(loss:FleetLoss):Boolean{
        if(loss !in lostSlots(loss.home))return false
        val old=ships.getValue(loss.slot)
        ships[loss.slot]=newShip(old.assignment)
        return true
    }
    private fun beginJump(s:Ship,at:GalaxySystem,returning:Boolean){
        s.phase=if(returning)Phase.JUMP_HOME else Phase.JUMP_OUT
        s.jumpAt=at.id;s.jumpNext=-1;s.clock=0.0
    }
    private fun advanceJump(s:Ship,dt:Double){
        val at=GalaxyCatalog.systems[s.jumpAt]
        val returning=s.phase==Phase.JUMP_HOME
        val goal=if(returning)s.home else s.destination
        if(!returning&&(!allowed(s)||s.recall)){s.recall=true;beginJump(s,at,true);return}
        if(s.jumpNext>=0&&!navigation.canEnter(s.faction,true,GalaxyCatalog.systems[s.jumpNext])){
            s.jumpNext=-1;s.clock=0.0
        }
        if(s.jumpNext<0){
            if(at==goal){
                s.phase=if(returning)Phase.WAIT_HOME else Phase.WORK
                s.clock=if(returning)RETRY else s.workPath!!.waypointSeconds(s.id)
                s.jumpAt=-1
                return
            }
            if(s.clock>0){s.clock=(s.clock-dt).coerceAtLeast(0.0);return}
            val path=navigation.path(at,goal,s.faction,true)
            if(path.size<2){
                if(returning)s.clock=RETRY else{s.recall=true;beginJump(s,at,true)}
                return
            }
            s.jumpNext=path[1].id;s.clock=0.0
        }
        s.clock+=dt
        if(s.clock+1e-8>=InterstellarLogistics.JUMP_SECONDS){
            s.jumpAt=s.jumpNext;s.jumpNext=-1;s.clock=0.0
        }
    }
    private fun waitPort(s:Ship,home:Boolean,dt:Double){
        if(!home&&(!allowed(s)||s.recall)){s.recall=true;beginJump(s,s.destination,true);return}
        s.clock=(s.clock+dt).coerceAtMost(RETRY)
        if(s.clock<RETRY)return
        s.clock=0.0
        val sector=if(home)s.home else s.destination
        val port=if(home)s.homePort!! else s.salePort!!
        if(syncMarket(sector.name)==null||!free(sector,port))return
        s.phase=if(home)Phase.ARRIVE_HOME else Phase.ARRIVE_SALE
        s.clock=if(home)s.homePath!!.waypointSeconds(s.id) else s.workPath!!.miningExitSeconds(s.id)
    }
    private fun extract(s:Ship,before:TrafficContact,after:TrafficContact){
        if(before.phase!=TrafficPhase.MINING&&after.phase!=TrafficPhase.MINING)return
        val heavy=s.model==5
        if(!heavy&&s.stop!=null)return
        val start=if(before.phase==TrafficPhase.MINING)before.miningElapsed else 0.0
        val end=if(after.phase==TrafficPhase.MINING)after.miningElapsed else if(heavy)NpcMiningDroneOps.WINDOW else 90.0
        if(s.recall||!allowed(s)){
            s.recall=true;if(s.stop==null)s.stop=start
            return
        }
        val d=deposits(s.destination.name).firstOrNull{it.id==s.mine?.id}
        val m=knownMarket(s.destination.name)
        val port=s.salePort!!
        if(d==null||m==null||!NpcMining.canExtractForMarket(d,s.manifest,s.capacity,m,port.station)){
            if(s.stop==null)s.stop=start
            return
        }
        val units=if(heavy)NpcMiningDroneOps.landings(start,end,s.stop)*MiningFleet.CAPACITY
            else{
                val n=s.carry+(end-start).coerceAtLeast(0.0)*NpcMining.rate(s.model)
                s.carry=n-n.toInt();n.toInt()
            }
        if(units<=0)return
        // Advance the host's background economy/recovery before taking
        // ore, so a later catch-up cannot restore already extracted tonnes.
        val now=syncMarket(s.destination.name)?:return
        val extracted=NpcMining.takeForMarket(d,s.manifest,s.capacity,units,now,port.station)
        minedKg+=1000L*extracted
        if(!NpcMining.canExtractForMarket(d,s.manifest,s.capacity,now,port.station)&&s.stop==null)s.stop=end
    }
    private fun unloadHome(s:Ship){
        val m=syncMarket(s.home.name)?:return
        m.unload(s.homePort!!.station,s.manifest)
        if(s.mass==0L&&s.health.platesNeeded==0){s.health.leave();s.clear()} else{s.phase=Phase.HOME_SERVICE;s.clock=0.0}
    }
    private fun advanceShip(s:Ship,dt:Double,active:String,obstacles:()->List<ShipCollision.Body>,impact:((ShipCollision.Hit)->Unit)?){
        if(!s.health.alive)return
        s.health.recover(dt)
        if(s.route.isNotEmpty()&&!allowed(s))s.recall=true
        when(s.phase){
            Phase.IDLE,Phase.LOST->return
            Phase.JUMP_OUT,Phase.JUMP_HOME->advanceJump(s,dt)
            Phase.WAIT_SALE,Phase.WAIT_HOME->waitPort(s,s.phase==Phase.WAIT_HOME,dt)
            Phase.HOME_SERVICE->{
                val market=syncMarket(s.home.name)?:return
                val station=s.homePort!!.station
                val repair=s.health.platesNeeded>0&&s.health.service(station,dt,market)
                s.clock+=dt
                if(s.clock>=RETRY){
                    s.clock=0.0;market.unload(station,s.manifest)
                    if(!repair&&s.mass==0L){s.health.leave();s.clear()}
                }
            }
            else->{
                val sector=system(s)?:return
                val path=if(sector==s.home)s.homePath!! else s.workPath!!
                val limit=when(s.phase){
                    Phase.DEPART,Phase.DEPART_SALE->path.waypointSeconds(s.id)
                    Phase.WORK->path.miningExitSeconds(s.id)
                    else->path.cycleSeconds(s.id)
                }
                val before=contact(s)!!
                var next=minOf(limit,s.clock+dt)
                if(s.phase==Phase.WORK&&before.phase==TrafficPhase.MINING){
                    if(s.recall&&s.stop==null)s.stop=before.miningElapsed
                    // Only skip the stationary work window, after all
                    // already-launched T3 drones have returned.
                    if(s.stop!=null&&(s.model==4||NpcMiningDroneOps.flights(before.miningElapsed,s.stop).all{it.phase==MiningFleet.Phase.DOCKED}))
                        next=minOf(limit,path.miningWorkEnd(s.id))
                }
                val after=contact(s,next)!!
                if(sector.name==active&&impact!=null&&before.position!=after.position){
                    val hit=ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat())
                    if(hit!=null){impact(hit);return}
                }
                if(s.phase==Phase.WORK&&!(s.stop!=null&&next-s.clock>dt+1e-6))extract(s,before,after)
                if(!s.health.alive)return
                s.clock=next
                if(next>=limit){
                    when(s.phase){
                        Phase.DEPART->{syncMarket(sector.name);beginJump(s,sector,s.recall)}
                        Phase.WORK->{if(s.recall||s.mass==0L)beginJump(s,sector,true) else{s.phase=Phase.WAIT_SALE;s.clock=RETRY}}
                        Phase.ARRIVE_SALE->{
                            val m=syncMarket(sector.name)?:return
                            if(!s.recall&&allowed(s))soldKg+=sell(s.faction,sector,m,s.salePort!!.station,s.manifest)
                            s.phase=Phase.DEPART_SALE;s.clock=0.0
                        }
                        Phase.DEPART_SALE->{syncMarket(sector.name);beginJump(s,sector,true)}
                        Phase.ARRIVE_HOME->unloadHome(s)
                        else->Unit
                    }
                }
            }
        }
    }
    fun advance(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},impact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0)return
        advanceMissions(dt,active,obstacles,impact)
        dispatchIn-=dt
        if(dispatchIn<=0.0){
            dispatchIn=6.0
            if((0..3).any{a->(a+1..3).any{b->navigation.diplomacy.relation(a,b)==FactionRelation.ALLIANCE}}&&assignments.isNotEmpty()){
                val a=assignments[cursor];cursor=(cursor+1)%assignments.size
                dispatch(a)
            }
        }
    }
    internal fun advanceMissions(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},impact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0)return
        for(s in ships.values)advanceShip(s,dt,active,obstacles,impact)
    }
    fun reset(){ships.clear();cursor=0;dispatchIn=INITIAL_DELAY;minedKg=0;soldKg=0}
    fun encode()="1|$cursor|$dispatchIn|$minedKg|$soldKg|"+ships.values.sortedBy{it.id}.joinToString(";"){s->
        listOf(s.id,s.phase.name,s.clock,s.health.encode(),s.manifest.joinToString(","),s.route.joinToString(","){it.id.toString()},
            s.homePort?.station?:-1,s.homePort?.number?:-1,s.salePort?.station?:-1,s.salePort?.number?:-1,
            s.mine?.id?:-1,s.carry,s.stop?:-1.0,if(s.recall)1 else 0,s.jumpAt,s.jumpNext).joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val f=value.split('|',limit=6)
        if(f.size!=6||f[0]!="1")return false
        val c=f[1].toIntOrNull()?.takeIf{it>=0&&(it==0||it in assignments.indices)}?:return false
        val time=f[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..INITIAL_DELAY}?:return false
        val mined=f[3].toLongOrNull()?.takeIf{it>=0}?:return false
        val sold=f[4].toLongOrNull()?.takeIf{it in 0..mined}?:return false
        val result=linkedMapOf<Int,Ship>()
        val reservations=mutableSetOf<Pair<Int,Triple<Int,Boolean,Int>>>()
        for(line in f[5].split(';').filter{it.isNotEmpty()}){
            val r=line.split(':');if(r.size!=16)return false
            val a=assignments.firstOrNull{it.id==r[0].toIntOrNull()}?:return false
            if(a.id in result)return false
            val s=newShip(a)
            s.phase=Phase.values().firstOrNull{it.name==r[1]}?:return false
            s.clock=r[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}?:return false
            if(!s.health.restore(r[3])||(s.phase==Phase.LOST)==s.health.alive)return false
            val lots=CargoItem.restoreLots(r[4])?:return false
            if(lots.drop(6).any{it>0})return false
            lots.copyInto(s.manifest)
            if(s.mass>s.capacity.massKg||s.volume>s.capacity.volumeLitres)return false
            s.carry=r[11].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..1.0}?:return false
            val stop=r[12].toDoubleOrNull()?.takeIf{it.isFinite()&&(it==-1.0||it in 0.0..NpcMiningDroneOps.WINDOW)}?:return false
            s.stop=stop.takeIf{it>=0}
            if(r[13] !in listOf("0","1"))return false
            s.recall=r[13]=="1";s.jumpAt=r[14].toIntOrNull()?:return false;s.jumpNext=r[15].toIntOrNull()?:return false
            if(s.phase in listOf(Phase.IDLE,Phase.LOST)){
                if(s.mass!=0L||s.clock!=0.0||r[5].isNotEmpty()||r.subList(6,11).any{it!="-1"}||s.jumpAt!=-1||s.jumpNext!=-1||s.recall||s.stop!=null||s.carry!=0.0)return false
            }else{
                val route=r[5].split(',').map{n->n.toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?:return false}
                if(route.size !in 2..(MAX_HOPS+1)||route.first()!=s.home||route.last().stationFaction==null||route.last().stationFaction==s.faction||
                    route.distinct().size!=route.size||!route.zipWithNext().all{(x,y)->GalaxyCatalog.canJump(x.name,y.name)})return false
                s.route=route
                fun port(sector:GalaxySystem,x:String,y:String)=ports(sector).firstOrNull{it.station==x.toIntOrNull()&&it.number==y.toIntOrNull()&&it.accepts(s.hull)&&industrial(sector,it)}
                s.homePort=port(s.home,r[6],r[7])?:return false
                s.salePort=port(s.destination,r[8],r[9])?:return false
                s.mine=deposits(s.destination.name).firstOrNull{it.id==r[10].toIntOrNull()}?.let{MiningSite.from(it)}?:return false
                s.homePath=makeHomePath(s,s.homePort!!);s.workPath=makeWorkPath(s,s.salePort!!,s.mine!!)
                val h=s.homePath!!;val w=s.workPath!!
                val jumping=s.phase in listOf(Phase.JUMP_OUT,Phase.JUMP_HOME)
                if(jumping){
                    val at=GalaxyCatalog.systems.getOrNull(s.jumpAt)?:return false
                    if(s.jumpNext>=0){
                        val n=GalaxyCatalog.systems.getOrNull(s.jumpNext)?:return false
                        if(!GalaxyCatalog.canJump(at.name,n.name))return false
                    }else if(s.jumpNext!=-1)return false
                }else if(s.jumpAt!=-1||s.jumpNext!=-1)return false
                val valid=when(s.phase){
                    Phase.DEPART->s.clock<=h.waypointSeconds(s.id)
                    Phase.WORK->s.clock in w.waypointSeconds(s.id)..w.miningExitSeconds(s.id)
                    Phase.WAIT_SALE,Phase.WAIT_HOME,Phase.HOME_SERVICE->s.clock<=RETRY
                    Phase.ARRIVE_SALE->s.clock in w.miningExitSeconds(s.id)..w.cycleSeconds(s.id)
                    Phase.DEPART_SALE->s.clock<=w.waypointSeconds(s.id)
                    Phase.ARRIVE_HOME->s.clock in h.waypointSeconds(s.id)..h.cycleSeconds(s.id)
                    Phase.JUMP_OUT,Phase.JUMP_HOME->s.clock<=(if(s.jumpNext>=0)InterstellarLogistics.JUMP_SECONDS else RETRY)
                    else->false
                }
                if(!valid)return false
                val reserved=when(s.phase){
                    Phase.DEPART,Phase.ARRIVE_HOME,Phase.HOME_SERVICE->s.home.id to s.homePort!!.key
                    Phase.ARRIVE_SALE,Phase.DEPART_SALE->s.destination.id to s.salePort!!.key
                    else->null
                }
                if(reserved!=null&&!reservations.add(reserved))return false
            }
            result[a.id]=s
        }
        ships.clear();ships.putAll(result);cursor=c;dispatchIn=time;minedKg=mined;soldKg=sold
        return true
    }
}
