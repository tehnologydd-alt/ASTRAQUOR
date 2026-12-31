package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.StationPortLayout

/** One game-thread simulation for finite station stocks, shipyard orders
 * and port traffic. The original fourteen routes retain their clocks and
 * manifests. Reinforcements join through compatible, temporarily reserved
 * ports and retain their own serial/fit, route and cargo in the save. */
class AltairWorld(private val factory:()->SectorTraffic={AltairTraffic.create()}){
    val market=StationEconomy(plannedProduction=true)
    var shipyard=ShipyardProduction()
        private set
    private val route by lazy{factory()}
    private val clocks=DoubleArray(14)
    private val manifests=Array(14){IntArray(CargoItem.values().size)}
    private val referenceDeposits by lazy{SectorSurvey().all("Альтаир-7")}
    private data class Reinforcement(var craft:TrafficCraft,var route:SectorTraffic,
        var clock:Double=0.0,val manifest:IntArray=IntArray(CargoItem.values().size),var miningCarry:Double=0.0,var droneStopElapsed:Double?=null)
    private val reinforcements=mutableListOf<Reinforcement>()
    private val maintenance=mutableMapOf<Int,NpcMaintenance>()
    private fun condition(c:TrafficCraft):NpcMaintenance?=c.loadout?.let{fit->maintenance.getOrPut(c.id){NpcMaintenance(fit)}}
    private fun vessels()=route.craft+reinforcements.map{it.craft}
    private fun manifestFor(id:Int)=if(id in SectorTraffic.FIRST_ID until SectorTraffic.FIRST_ID+manifests.size)manifests[index(id)] else reinforcements.firstOrNull{it.craft.id==id}?.manifest
    internal fun cargoManifest(id:Int)=manifestFor(id)?.copyOf()
    internal fun jettisonCargo(id:Int):IntArray?{
        val goods=manifestFor(id)?:return null
        val result=goods.copyOf();goods.fill(0)
        contacts=contacts.map{if(it.id==id)it.copy(freightKg=0L) else it}
        return result
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int{
        val c=vessels().firstOrNull{it.id==id}?:return 0
        val health=condition(c)?:return 0
        val lost=health.drainShield(amount)
        if(lost>0)contacts=contacts.map{if(it.id==id)it.copy(shieldPoints=health.shield) else it}
        return lost
    }
    fun damage(id:Int,amount:Int):Boolean{
        val c=vessels().firstOrNull{it.id==id}?:return false
        val health=condition(c)?:return false
        val destroyed=health.damage(amount)
        if(destroyed){
            contacts=contacts.filter{it.id!=id}
            if(id in SectorTraffic.FIRST_ID until SectorTraffic.FIRST_ID+manifests.size)manifests[index(id)].fill(0)
            else reinforcements.firstOrNull{it.craft.id==id}?.manifest?.fill(0)
        }
        else contacts=contacts.map{if(it.id==id)it.copy(hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield,platesNeeded=health.platesNeeded,missileMask=health.missileMask) else it}
        return destroyed
    }
    internal fun launchMissile(id:Int,cell:Int):MissileType?{
        if(contacts.none{it.id==id&&!it.civilian&&it.phase==TrafficPhase.TRANSIT})return null
        val craft=vessels().firstOrNull{it.id==id}?:return null
        val health=condition(craft)?:return null
        val type=health.launchMissile(cell)?:return null
        contacts=contacts.map{if(it.id==id)it.copy(missileMask=health.missileMask) else it}
        return type
    }
    internal fun collectFleet(counts:Array<FleetCensus>){
        counts[SectorTraffic.OWNER_FACTION].recordMarket(market)
        for(c in vessels()){
            val h=condition(c)?:continue
            counts[h.fit.key.faction].record(h)
        }
    }
    internal fun lostSlots():List<FleetLoss> = vessels().mapNotNull{c->
        val h=condition(c)?:return@mapNotNull null
        if(h.alive)null else FleetLoss(0,c.id,requireNotNull(c.loadout).key)
    }
    internal fun deployReplacement(loss:FleetLoss,blocked:Set<Triple<Int,Boolean,Int>> = emptySet()):Boolean{
        if(loss.home!=0)return false
        val c=vessels().firstOrNull{it.id==loss.slot&&it.loadout?.key==loss.key}?:return false
        if(condition(c)?.alive!=false||c.source.key in blocked||!canReserve(c.source))return false
        val fit=requireNotNull(c.loadout)
        maintenance[c.id]=NpcMaintenance(fit)
        val r=reinforcements.firstOrNull{it.craft.id==c.id}
        val path=r?.route?:route
        val clock=path.homeServiceClock(c.id)
        val manifest=if(r==null){clocks[index(c.id)]=clock;manifests[index(c.id)]}
            else{r.clock=clock;r.miningCarry=0.0;r.droneStopElapsed=null;r.manifest}
        manifest.fill(0)
        if(started)load(c,c.source.station,manifest)
        val p=path.sample(c.id,clock).copy(freightKg=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]})
        contacts=contacts.filter{it.id!=c.id}+p
        return true
    }
    // Isolated test menu can request deliberate maintenance damage.
    fun testMaintenance():Int{
        val selected=vessels().filter{condition(it)?.alive==true}.groupBy{it.civilian}
        var count=0
        for(group in selected.values){
            val c=group.firstOrNull{v->contacts.any{it.id==v.id&&it.phase==TrafficPhase.SERVICE}}?:group.first()
            val h=condition(c)?:continue
            if(!h.damaged){
                h.damage(h.shield+((h.armor*100)/(100-h.fit.armorResistance).coerceAtLeast(1))+h.fit.maxHull/4)
                count++
            }
        }
        return count
    }
    fun serviceRequirements(station:Int):Map<CargoItem,Int>{
        val result=mutableMapOf<CargoItem,Int>()
        fun collect(c:TrafficCraft,path:SectorTraffic,clock:Double){
            val h=condition(c)?:return
            if(path.sample(c.id,clock).station!=station)return
            h.requirements(station).forEach{(item,n)->result[item]=(result[item]?:0)+n}
        }
        for(c in route.craft)collect(c,route,clocks[index(c.id)])
        for(r in reinforcements)collect(r.craft,r.route,r.clock)
        return result
    }
    private fun requests(station:Int):Map<CargoItem,Int>{
        val repair=serviceRequirements(station)
        val yard=if(station==ShipyardProduction.STATION)shipyard.requirements(market) else emptyMap()
        val replacement=market.constructionDemand(station)
        val demand=(repair.keys+yard.keys+replacement.keys).associateWith{
            (repair[it]?:0)+(yard[it]?:0)+(replacement[it]?:0)
        }.toMutableMap()
        for((item,inputs) in ShipyardProduction.componentInputs.entries.toList().asReversed()){
            val need=((repair[item]?:0)-market.quantity(station,item)).coerceAtLeast(0)
            if(need>0)for((input,n) in inputs)demand[input]=(demand[input]?:0)+n*need
        }
        return demand
    }
    private var started=false
    var contacts:List<TrafficContact> = emptyList()
        private set
    private fun index(id:Int)=id-SectorTraffic.FIRST_ID
    private fun other(c:TrafficCraft,station:Int)=if(c.source.station==station)c.destination.station else c.source.station
    private fun capacity(c:TrafficCraft)=FleetBlueprints.cargo(
        FleetHullKey(SectorTraffic.OWNER_FACTION,c.civilian,c.modelIndex),c.hull.size)
    private fun load(c:TrafficCraft,station:Int,manifest:IntArray){
        val cargo=capacity(c)
        if(!cargo.freight||c.mine!=null)return
        val dest=other(c,station)
        market.load(station,dest,manifest,cargo.massKg,cargo.volumeLitres,
            requests(dest).mapValues{(item,n)->(n-market.quantity(dest,item)).coerceAtLeast(0)},
            requests(station))
    }
    private fun service(c:TrafficCraft,station:Int,manifest:IntArray){
        if(!capacity(c).freight)return
        if(c.mine!=null&&station!=c.destination.station)return
        market.unload(station,manifest)
        load(c,station,manifest)
    }
    private fun berth(c:TrafficCraft,p:TrafficContact):TrafficPort?=
        if(p.phase==TrafficPhase.TRANSIT||p.phase==TrafficPhase.MINING)null else if(p.station==c.source.station)c.source else c.destination

    /** A berth is reserved from entry into approach until the vessel has
     * cleared the departure lane. Both fleets use this same gate. */
    private fun occupancy():MutableMap<Triple<Int,Boolean,Int>,Int>{
        val result=mutableMapOf<Triple<Int,Boolean,Int>,Int>()
        for(c in route.craft.filter{condition(it)?.alive!=false})berth(c,route.sample(c.id,clocks[index(c.id)]))?.let{result[it.key]=c.id}
        for(r in reinforcements.filter{condition(it.craft)?.alive!=false})berth(r.craft,r.route.sample(r.craft.id,r.clock))?.let{result[it.key]=r.craft.id}
        return result
    }
    fun canReserve(port:TrafficPort):Boolean=port.key !in occupancy()

    private fun craftFor(order:YardOrder,source:TrafficPort,dest:TrafficPort,mine:MiningSite?=null):Reinforcement{
        val key=order.key
        val h=AltairTraffic.hull(AltairTraffic.ship(key.civilian,key.index))
        val fit=order.loadout
        val c=TrafficCraft(order.serial,order.name+" · "+order.serial,key.civilian,key.index,h,
            fit.cruiseSpeed.toDouble(),if(key.mining)"Обслуживание добытчика" else if(key.civilian)"Погрузка / разгрузка" else "Обслуживание патруля",source,dest,fit,mine)
        return Reinforcement(c,SectorTraffic(listOf(c),initialOffsets=false,
            laneBase=14+order.serial-ShipyardProduction.FIRST_SERIAL))
    }
    private fun miningInbound(c:TrafficCraft):IntArray{
        val inbound=IntArray(6)
        for(r in reinforcements){
            if(r.craft.id==c.id||r.craft.mine==null||r.craft.destination.station!=c.destination.station||condition(r.craft)?.alive==false)continue
            for(i in inbound.indices)inbound[i]+=r.manifest[i]
        }
        return inbound
    }
    private fun dispatch(occupied:MutableMap<Triple<Int,Boolean,Int>,Int>,playerPort:TrafficPort?,deposits:List<Deposit>,blockedMines:Set<Int>){
        for(order in shipyard.ready){
            val key=order.key
            val h=AltairTraffic.hull(AltairTraffic.ship(key.civilian,key.index))
            val source=StationPortLayout.allPorts.firstOrNull{
                it.station==ShipyardProduction.STATION&&it.accepts(h)&&it.key !in occupied&&it.key!=playerPort?.key
            }?:continue
            val destinations=if(key.mining)listOf(1) else if(key.civilian)listOf(1,2,3) else listOf(3,2,1)
            val dest=destinations.asSequence().flatMap{station->StationPortLayout.ports(station).asSequence()}
                .firstOrNull{it.accepts(h)&&it.key!=playerPort?.key}?:continue
            val mine=if(key.mining)NpcMining.chooseForStation(deposits,market,dest.station,reinforcements.filter{condition(it.craft)?.alive!=false}.mapNotNull{it.craft.mine?.id}.toSet()+blockedMines)?:continue else null
            val r=craftFor(order,source,dest,mine)
            if(!shipyard.markDeployed(order.serial))continue
            reinforcements.add(r)
            occupied[source.key]=r.craft.id
            load(r.craft,source.station,r.manifest)
        }
    }
    fun advance(seconds:Float,playerPort:TrafficPort?=null,deposits:List<Deposit> = referenceDeposits,
        externalHulls:List<ShipCollision.Body> = emptyList(),onImpact:((ShipCollision.Hit)->Unit)?=null,
        blockedPorts:Set<Triple<Int,Boolean,Int>> = emptySet(),blockLegacyYard:Boolean=false,blockedMines:Set<Int> = emptySet()){
        val dt=if(seconds.isFinite())seconds.coerceIn(0f,.1f).toDouble() else 0.0
        step(dt,playerPort,deposits,externalHulls,onImpact,blockedPorts,blockLegacyYard,blockedMines)
    }
    /** Retain Altair's shipyard, port reservations and maintenance. Its
     * smaller one-second internal step keeps construction/repair timers exact. */
    internal fun advanceUnobserved(seconds:Double,deposits:List<Deposit>,blockedPorts:Set<Triple<Int,Boolean,Int>> = emptySet(),
        blockLegacyYard:Boolean=false,blockedMines:Set<Int> = emptySet()){
        var left=seconds
        while(left>1e-8){
            val slice=minOf(1.0,left)
            step(slice,null,deposits,emptyList(),null,blockedPorts,blockLegacyYard,blockedMines)
            left-=slice
        }
    }
    private fun step(dt:Double,playerPort:TrafficPort?,deposits:List<Deposit>,
        externalHulls:List<ShipCollision.Body>,onImpact:((ShipCollision.Hit)->Unit)?,blockedPorts:Set<Triple<Int,Boolean,Int>>,blockLegacyYard:Boolean,blockedMines:Set<Int>){
        if(!started){
            for(c in route.craft){
                val p=route.sample(c.id,clocks[index(c.id)])
                val cargo=capacity(c)
                if(cargo.freight&&condition(c)?.alive!=false){
                    val origin=if(p.phase==TrafficPhase.SERVICE||p.phase==TrafficPhase.DEPARTURE)p.station else other(c,p.station)
                    load(c,origin,manifests[index(c.id)])
                }
            }
            started=true
        }
        market.advance(dt,::serviceRequirements)
        shipyard.advance(dt,market,!blockLegacyYard)
        val occupied=occupancy()
        for(key in blockedPorts)if(key !in occupied)occupied[key]=-1
        val bodies=mutableMapOf<Int,ShipCollision.Body>()
        if(onImpact!=null){
            for(c in route.craft.filter{condition(it)?.alive!=false})bodies[c.id]=ShipCollision.traffic(route.sample(c.id,clocks[index(c.id)]))
            for(r in reinforcements.filter{condition(it.craft)?.alive!=false})bodies[r.craft.id]=ShipCollision.traffic(r.route.sample(r.craft.id,r.clock))
            for(t in contacts)bodies[t.id]?.let{bodies[t.id]=it.copy(velocity=t.velocity)}
        }
        fun advanceCraft(c:TrafficCraft,path:SectorTraffic,clock:Double,manifest:IntArray,miner:Reinforcement?=null,saveClock:(Double)->Unit):TrafficContact{
            val previous=path.sample(c.id,clock)
            val health=condition(c)
            health?.recover(dt)
            val hold=previous.phase==TrafficPhase.SERVICE&&health?.service(previous.station,dt,market)==true
            if(previous.phase!=TrafficPhase.SERVICE)health?.leave()
            val standard=path.sample(c.id,clock+dt)
            val scaled=if(previous.phase==TrafficPhase.TRANSIT&&standard.phase==TrafficPhase.TRANSIT&&health!=null)
                dt*(health.fit.cruiseSpeed/c.cruiseSpeed).coerceIn(.75,1.3) else dt
            val step=if(scaled==dt||path.sample(c.id,clock+scaled).phase==standard.phase)scaled else dt
            val proposed=path.sample(c.id,clock+step)
            val before=berth(c,previous)
            val next=berth(c,proposed)
            val owner=next?.let{occupied[it.key]}
            // Only entry into a reserved lane is blocked. Ships already
            // departing keep their reservation until outside the port.
            val portWaiting=next!=null&&before?.key!=next.key&&
                (playerPort?.key==next.key||owner!=null&&owner!=c.id)
            val impact=if(!portWaiting&&!hold&&onImpact!=null&&health?.alive!=false){
                ShipCollision.firstHit(ShipCollision.traffic(previous),ShipCollision.traffic(proposed),
                    externalHulls+bodies.values,dt.toFloat())
            }else null
            if(impact!=null)onImpact?.invoke(impact)
            val waiting=portWaiting||impact!=null
            val p=if(waiting||hold||health?.alive==false)previous else {
                saveClock((clock+step)%path.cycleSeconds(c.id))
                if(before!=null&&before.key!=next?.key&&occupied[before.key]==c.id)occupied.remove(before.key)
                if(next!=null)occupied[next.key]=c.id
                if(previous.phase!=TrafficPhase.SERVICE&&proposed.phase==TrafficPhase.SERVICE)
                    service(c,proposed.station,manifest)
                proposed
            }
            val ore=if(p.phase==TrafficPhase.MINING||previous.phase==TrafficPhase.MINING)
                deposits.firstOrNull{it.id==c.mine?.id} else null
            val cargo=capacity(c)
            val inbound=if(c.mine!=null&&ore!=null)miningInbound(c) else null
            val heavy=miner!=null&&c.modelIndex==5&&c.mine!=null
            if(heavy&&miner!=null){
                if(previous.phase!=TrafficPhase.MINING)miner.droneStopElapsed=null
                if(ore!=null&&previous.phase==TrafficPhase.MINING){
                    val elapsed=if(p.phase==TrafficPhase.MINING)p.miningElapsed else NpcMiningDroneOps.WINDOW
                    if(miner.droneStopElapsed==null&&!NpcMining.canExtractForMarket(ore,manifest,cargo,market,c.destination.station,inbound))
                        miner.droneStopElapsed=previous.miningElapsed
                    val landings=NpcMiningDroneOps.landings(previous.miningElapsed,elapsed,miner.droneStopElapsed)
                    NpcMining.takeForMarket(ore,manifest,cargo,landings*MiningFleet.CAPACITY,market,c.destination.station,inbound)
                    if(miner.droneStopElapsed==null&&!NpcMining.canExtractForMarket(ore,manifest,cargo,market,c.destination.station,inbound))
                        miner.droneStopElapsed=elapsed
                }
                if(p.phase==TrafficPhase.MINING&&miner.droneStopElapsed==null&&
                    (ore==null||!NpcMining.canExtractForMarket(ore,manifest,cargo,market,c.destination.station,inbound)))miner.droneStopElapsed=p.miningElapsed
                if(p.phase!=TrafficPhase.MINING)miner.droneStopElapsed=null
            }else if(previous.phase==TrafficPhase.MINING&&p.phase==TrafficPhase.MINING&&ore!=null&&miner!=null){
                miner.miningCarry+=dt*NpcMining.rate(c.modelIndex)
                val units=miner.miningCarry.toInt()
                miner.miningCarry-=units
                NpcMining.takeForMarket(ore,manifest,cargo,units,market,c.destination.station,inbound)
            }
            val dronesActive=heavy&&p.phase==TrafficPhase.MINING&&
                NpcMiningDroneOps.flights(p.miningElapsed,miner?.droneStopElapsed).any{it.phase!=MiningFleet.Phase.DOCKED}
            val velocity=if(dt>0.0)(p.position-previous.position)*(1.0/dt) else TrafficPoint(0.0,0.0,0.0)
            if(onImpact!=null){
                if(health?.alive==false)bodies.remove(c.id)
                else bodies[c.id]=ShipCollision.traffic(p.copy(velocity=velocity))
                if(impact!=null&&vessels().firstOrNull{it.id==impact.other.id}?.let{condition(it)?.alive==false}==true)bodies.remove(impact.other.id)
            }
            return p.copy(velocity=velocity,miningActive=if(heavy)dronesActive else p.phase==TrafficPhase.MINING&&ore!=null&&NpcMining.canExtractForMarket(ore,manifest,cargo,market,c.destination.station,inbound),
                droneStopElapsed=miner?.droneStopElapsed,waiting=waiting,freightKg=CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]},
                loadout=health?.fit?:p.loadout,hullFraction=health?.hullFraction?:1f,
                armorPoints=health?.armor?:p.loadout?.maxArmor?:0,shieldPoints=health?.shield?:p.loadout?.maxShield?:0,
                repairState=health?.state.orEmpty(),upgrades=health?.upgrades?:0,platesNeeded=health?.platesNeeded?:0,
                repairedPoints=health?.repairedPoints?:0L)
        }
        val live=route.craft.filter{condition(it)?.alive!=false}.map{c->
            val i=index(c.id)
            advanceCraft(c,route,clocks[i],manifests[i]){clocks[i]=it}
        }.toMutableList()
        dispatch(occupied,playerPort,deposits,blockedMines)
        for(r in reinforcements.filter{condition(it.craft)?.alive!=false}){
            val c=r.craft
            val p=r.route.sample(c.id,r.clock)
            if(c.mine!=null&&p.phase==TrafficPhase.SERVICE&&p.station==c.source.station&&
                (c.mine.id in blockedMines||deposits.none{it.id==c.mine.id&&NpcMining.needs(it,market,c.destination.station,miningInbound(c))})){
                val mine=NpcMining.chooseForStation(deposits,market,c.destination.station,reinforcements.filter{it!==r&&condition(it.craft)?.alive!=false}.mapNotNull{it.craft.mine?.id}.toSet()+blockedMines,miningInbound(c))
                if(mine!=null){
                    r.craft=c.copy(mine=mine)
                    r.route=SectorTraffic(listOf(r.craft),initialOffsets=false,laneBase=14+c.id-ShipyardProduction.FIRST_SERIAL)
                    r.clock=0.0;r.miningCarry=0.0;r.droneStopElapsed=null
                }else{
                    condition(c)?.recover(dt)
                    live.add(p.copy(loadout=condition(c)?.fit?:p.loadout,waiting=true))
                    continue
                }
            }
            live.add(advanceCraft(r.craft,r.route,r.clock,r.manifest,r){r.clock=it})
        }
        val healthById=vessels().associateBy{it.id}
        contacts=live.mapNotNull{p->
            val h=healthById[p.id]?.let{condition(it)}
            if(h?.alive==false)null else if(h==null)p else p.copy(hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,platesNeeded=h.platesNeeded,missileMask=h.missileMask)
        }
    }
    /** Original comma-separated traffic state remains readable. New state
     * appends the yard and each reinforcement's manifest to the same atomic
     * Preferences save as the station economy. */
    fun encodeTraffic():String{
        val original=(listOf(if(started)"1" else "0")+clocks.map{it.toString()}+
            manifests.flatMap{row->row.map{it.toString()}}).joinToString(",")
        val extra=reinforcements.joinToString(";"){r->
            listOf(r.craft.id,r.craft.source.number,r.craft.destination.station,r.craft.destination.number,r.clock)
                .joinToString(":")+":"+r.manifest.joinToString(",")+(r.craft.mine?.let{":${it.id}:${r.miningCarry}"}?:"")+
                (if(r.craft.mine!=null&&r.craft.modelIndex==5)":${r.droneStopElapsed?:-1.0}" else "")
        }
        val services=maintenance.entries.sortedBy{it.key}.joinToString(";"){(id,h)->"$id:"+h.encode()}
        return original+"|"+shipyard.encode()+"|"+extra+"|"+services
    }
    fun restoreTraffic(value:String):Boolean{
        val sections=value.split('|')
        if(sections.size !in listOf(1,3,4))return false
        val p=sections[0].split(',')
        val n=clocks.size
        val items=(p.size-1-n)/n
        if(!CargoItem.validSavedCount(items)||p.size!=1+n+n*items||p[0] !in listOf("0","1"))return false
        val times=p.drop(1).take(n).map{it.toDoubleOrNull()?.takeIf{v->v.isFinite()&&v in 0.0..100_000.0}?:return false}
        val goods=p.drop(1+n).map{it.toIntOrNull()?.takeIf{v->v in 0..StationEconomy.LIMIT}?:return false}
        val yard=ShipyardProduction()
        val extra=mutableListOf<Reinforcement>()
        if(sections.size>=3){
            if(!yard.restore(sections[1]))return false
            val tokens=if(sections[2].isEmpty())emptyList() else sections[2].split(';')
            if(tokens.size!=yard.deployed||tokens.size>ShipyardProduction.wave.size)return false
            for(token in tokens){
                val v=token.split(':')
                if(v.size !in listOf(6,8,9))return false
                val serial=v[0].toIntOrNull()?:return false
                val order=yard.orders.firstOrNull{it.serial==serial&&it.phase==YardPhase.DEPLOYED}?:return false
                if(extra.any{it.craft.id==serial})return false
                val h=AltairTraffic.hull(AltairTraffic.ship(order.key.civilian,order.key.index))
                val source=StationPortLayout.allPorts.firstOrNull{it.station==ShipyardProduction.STATION&&
                    it.number==v[1].toIntOrNull()&&it.accepts(h)}?:return false
                val dest=StationPortLayout.allPorts.firstOrNull{it.station!=source.station&&
                    it.station==v[2].toIntOrNull()&&it.number==v[3].toIntOrNull()&&it.accepts(h)}?:return false
                if(order.key.mining!=(v.size>=8)||v.size==9&&order.key.index!=5)return false
                val site=if(order.key.mining){
                    if(dest.station!=1)return false
                    referenceDeposits.firstOrNull{it.id==v[6].toIntOrNull()}?.let{MiningSite.from(it)}?:return false
                }else null
                val r=craftFor(order,source,dest,site)
                if(site!=null)r.miningCarry=v[7].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<1.0}?:return false
                if(v.size==9){
                    val cutoff=v[8].toDoubleOrNull()?.takeIf{it.isFinite()&&(it==-1.0||it in 0.0..NpcMiningDroneOps.WINDOW)}?:return false
                    r.droneStopElapsed=cutoff.takeIf{it>=0}
                }
                r.clock=v[4].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0&&it<=r.route.cycleSeconds(serial)}?:return false
                val manifest=CargoItem.restoreLots(v[5])?:return false
                if(site!=null&&manifest.drop(6).any{it>0})return false
                val cargo=capacity(r.craft)
                if(CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}>cargo.massKg||
                    CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}>cargo.volumeLitres||
                    !cargo.freight&&manifest.any{it>0})return false
                manifest.forEachIndexed{i,count->r.manifest[i]=count}
                extra.add(r)
            }
        }
        val restoredMaintenance=mutableMapOf<Int,NpcMaintenance>()
        if(sections.size==4&&sections[3].isNotEmpty()){
            val fleet=(route.craft+extra.map{it.craft}).associateBy{it.id}
            for(token in sections[3].split(';')){
                val fields=token.split(':',limit=2)
                if(fields.size!=2)return false
                val id=fields[0].toIntOrNull()?:return false
                val fit=fleet[id]?.loadout?:return false
                if(id in restoredMaintenance)return false
                val health=NpcMaintenance(fit)
                if(!health.restore(fields[1]))return false
                restoredMaintenance[id]=health
            }
        }
        // Restore only after all sections have been validated.
        started=p[0]=="1";times.forEachIndexed{i,v->clocks[i]=v};manifests.forEach{it.fill(0)};goods.forEachIndexed{i,v->manifests[i/items][i%items]=v}
        shipyard=yard;reinforcements.clear();reinforcements.addAll(extra)
        maintenance.clear();maintenance.putAll(restoredMaintenance)
        contacts=emptyList()
        return true
    }
}
