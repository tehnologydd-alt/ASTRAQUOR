package com.astraquor.game.model

/** A permanent route/charter assignment, not the identity of a particular
 * hull. A replacement uses the same assignment and original commissioned fit. */
data class FleetLoss(val home:Int,val slot:Int,val key:FleetHullKey)
enum class ReplacementPhase(val label:String){
    WAITING("Ожидает материалы"),HULL("Сборка корпуса"),SYSTEMS("Монтаж оборудования"),
    TRANSFER("Перегон к месту службы"),READY("Ожидает назначение")
}
data class ReplacementOrder(val loss:FleetLoss,val route:List<Int>,val station:Int,
    val phase:ReplacementPhase=ReplacementPhase.WAITING,val elapsed:Double=0.0){
    val yard get()=route.last()
    val fit get()=NpcShipyard.commission(loss.slot,loss.key)
    val recipe get()=ShipyardProduction.recipe(fit)
    val transferSeconds get()=InterstellarLogistics.JUMP_SECONDS*(route.size-1)
    val progress get()=when(phase){
        ReplacementPhase.WAITING->0f
        ReplacementPhase.HULL->(.65*elapsed/recipe.hullSeconds).toFloat()
        ReplacementPhase.SYSTEMS->(.65+.35*elapsed/recipe.systemSeconds).toFloat()
        else->1f
    }.coerceIn(0f,1f)
}

/** Shared production controller. Each real yard has one assembly lane.
 * Material claims and completion are separate, persistent transitions.
 * No extra ship is created while its assigned fleet slot is alive. */
internal class FleetProduction(
    private val markets:(Int)->StationEconomy?,
    private val losses:(Int)->List<FleetLoss>,
    private val deploy:(FleetLoss)->Boolean,
    private val legacyBusy:(Int,Int)->Boolean = {_,_->false},
    private val priority:(FleetLoss)->Int = {0}
){
    private val jobs=linkedMapOf<Int,ReplacementOrder>()
    val orders get()=jobs.values.toList()
    private val routes=mutableMapOf<Int,List<Pair<List<Int>,Int>>>()
    private val targets=mutableMapOf<Int,Map<Int,Map<CargoItem,Int>>>()
    private val homes by lazy{GalaxyCatalog.systems.filter{it.stationFaction!=null&&it.stations.isNotEmpty()}.map{it.id}}
    private var cursor=0
    private var accumulator=0.0
    private var supplyTicks=0
    var completed=0L
        private set

    /** All own-faction paths are searched, not just the freight hop limit.
     * No yard or crossing into neutral/enemy space is fabricated. */
    internal fun yards(home:Int):List<Pair<List<Int>,Int>> = routes.getOrPut(home){
        val origin=GalaxyCatalog.systems.getOrNull(home)?:return@getOrPut emptyList()
        val faction=origin.stationFaction?:return@getOrPut emptyList()
        val queue=java.util.ArrayDeque<List<Int>>()
        val seen=mutableSetOf(home)
        val available=mutableListOf<Pair<List<Int>,Int>>()
        queue.add(listOf(home))
        while(queue.isNotEmpty()){
            val path=queue.removeFirst()
            val system=GalaxyCatalog.systems[path.last()]
            for(station in system.stations.indices)if(system.stationKind(station)==StationKind.SHIPYARD)
                available.add(path to station)
            for(next in GalaxyCatalog.neighbours(system.name)){
                if(next.stationFaction==faction&&seen.add(next.id))queue.add(path+next.id)
            }
        }
        available
    }
    fun report(loss:FleetLoss):Boolean{
        if(loss.slot in jobs)return false
        val home=GalaxyCatalog.systems.getOrNull(loss.home)?:return false
        if(home.stationFaction!=loss.key.faction||loss !in losses(home.id))return false
        val yard=yards(home.id).minWithOrNull(compareBy<Pair<List<Int>,Int>>{it.first.size}
            .thenBy{candidate->jobs.values.count{j->j.yard==candidate.first.last()&&j.station==candidate.second&&j.phase in constructionPhases}}
            .thenBy{it.first.last()})?:return false
        jobs[loss.slot]=ReplacementOrder(loss,yard.first,yard.second)
        refreshTargets(yard.first.last())
        return true
    }
    private fun refreshTargets(yard:Int){
        val demand=mutableMapOf<Int,MutableMap<CargoItem,Int>>()
        for(j in jobs.values)if(j.yard==yard&&j.phase==ReplacementPhase.WAITING){
            val station=demand.getOrPut(j.station){mutableMapOf()}
            for((item,n) in j.recipe.total)station[item]=((station[item]?:0)+n).coerceAtMost(StationEconomy.LIMIT)
        }
        if(demand.isEmpty())targets.remove(yard)
        else targets[yard]=demand
    }
    fun applyTargets(system:Int,market:StationEconomy){
        market.setReplacementRequests(targets[system].orEmpty())
    }
    fun busyAt(system:Int,station:Int)=jobs.values.any{it.yard==system&&it.station==station&&it.phase in activePhases}
    private fun update(order:ReplacementOrder,next:ReplacementOrder){
        jobs[order.loss.slot]=next
        if(order.phase==ReplacementPhase.WAITING&&next.phase!=ReplacementPhase.WAITING)refreshTargets(order.yard)
    }

    private fun tick(){
        // Old saves retain already destroyed hulls; discover one populated
        // system per second rather than forcing the entire galaxy into memory.
        if(homes.isNotEmpty()){
            val home=homes[cursor]
            cursor=(cursor+1)%homes.size
            for(loss in losses(home))report(loss)
        }
        supplyTicks=(supplyTicks+1)%5
        val poll=supplyTicks==0
        val before=orders
        for(j in before){
            when(j.phase){
                ReplacementPhase.WAITING->Unit
                ReplacementPhase.HULL,ReplacementPhase.SYSTEMS->{
                    val limit=if(j.phase==ReplacementPhase.HULL)j.recipe.hullSeconds else j.recipe.systemSeconds
                    val elapsed=j.elapsed+1.0
                    if(elapsed<limit)update(j,j.copy(elapsed=elapsed))
                    else{
                        // Bring a background yard to the present while its
                        // assembly lane is still occupied by this order.
                        if(j.phase==ReplacementPhase.SYSTEMS)markets(j.yard)
                        update(j,j.copy(phase=if(j.phase==ReplacementPhase.HULL)ReplacementPhase.SYSTEMS
                            else if(j.transferSeconds>0)ReplacementPhase.TRANSFER else ReplacementPhase.READY,elapsed=0.0))
                    }
                }
                ReplacementPhase.TRANSFER->{
                    if(j.elapsed+1>=j.transferSeconds)update(j,j.copy(phase=ReplacementPhase.READY,elapsed=0.0))
                    else update(j,j.copy(elapsed=j.elapsed+1))
                }
                ReplacementPhase.READY->if(poll&&deploy(j.loss)){
                    jobs.remove(j.loss.slot);completed++
                }
            }
        }
        if(!poll)return
        // One material check per yard every five seconds. Logistics/defence
        // priorities are stable within a tier; infeasible orders never block a feasible one.
        val waiting=jobs.values.filter{it.phase==ReplacementPhase.WAITING}.groupBy{it.yard to it.station}
        for((berth,queue) in waiting){
            val (yard,station)=berth
            if(busyAt(yard,station))continue
            val market=markets(yard)?:continue
            applyTargets(yard,market)
            if(market.role(station)!=StationKind.SHIPYARD||legacyBusy(yard,station))continue
            val order=queue.sortedBy{priority(it.loss)}.firstOrNull{j->j.recipe.total.all{(item,n)->market.quantity(station,item)>=n}}?:continue
            // Loaded jobs may reference a lazily restored sector; establish
            // the actual dead assignment before consuming anything.
            if(markets(order.loss.home)==null)continue
            if(order.loss !in losses(order.loss.home)){
                jobs.remove(order.loss.slot);refreshTargets(yard);applyTargets(yard,market);continue
            }
            if(market.takeBatch(station,order.recipe.total)){
                update(order,order.copy(phase=ReplacementPhase.HULL,elapsed=0.0))
                applyTargets(yard,market)
            }
        }
    }
    fun advance(dt:Double){
        if(!dt.isFinite()||dt<=0.0)return
        accumulator+=dt
        while(accumulator>=1.0){accumulator-=1.0;tick()}
    }
    fun reset(){jobs.clear();targets.clear();cursor=0;accumulator=0.0;supplyTicks=0;completed=0}
    fun encode():String="1|"+cursor+"|"+accumulator+"|"+supplyTicks+"|"+completed+"|"+jobs.values.joinToString(";"){j->
        listOf(j.loss.home,j.loss.slot,j.loss.key.faction,if(j.loss.key.civilian)1 else 0,j.loss.key.index,
            j.route.joinToString(","),j.station,j.phase.name,j.elapsed).joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val fields=value.split('|',limit=6)
        if(fields.size!=6||fields[0]!="1")return false
        val c=fields[1].toIntOrNull()?.takeIf{it in homes.indices}?:return false
        val a=fields[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<1.0}?:return false
        val supply=fields[3].toIntOrNull()?.takeIf{it in 0..4}?:return false
        val done=fields[4].toLongOrNull()?.takeIf{it>=0}?:return false
        val candidate=linkedMapOf<Int,ReplacementOrder>()
        val active=mutableSetOf<Pair<Int,Int>>()
        for(record in fields[5].split(';').filter{it.isNotEmpty()}){
            val r=record.split(':');if(r.size!=9)return false
            val home=r[0].toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?:return false
            val slot=r[1].toIntOrNull()?.takeIf{it>=SectorTraffic.FIRST_ID}?:return false
            if(slot in candidate)return false
            val faction=r[2].toIntOrNull()?.takeIf{it in 0..3&&it==home.stationFaction}?:return false
            val civilian=when(r[3]){"1"->true;"0"->false;else->return false}
            val index=r[4].toIntOrNull()?.takeIf{it in 0..5}?:return false
            val path=r[5].split(',').map{it.toIntOrNull()?:return false}
            val station=r[6].toIntOrNull()?:return false
            if((path to station) !in yards(home.id))return false
            val phase=ReplacementPhase.values().firstOrNull{it.name==r[7]}?:return false
            val elapsed=r[8].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}?:return false
            val order=ReplacementOrder(FleetLoss(home.id,slot,FleetHullKey(faction,civilian,index)),path,station,phase,elapsed)
            val limit=when(phase){
                ReplacementPhase.HULL->order.recipe.hullSeconds
                ReplacementPhase.SYSTEMS->order.recipe.systemSeconds
                ReplacementPhase.TRANSFER->order.transferSeconds
                else->0.0
            }
            if(elapsed>limit||phase in activePhases&&!active.add(order.yard to station))return false
            candidate[slot]=order
        }
        jobs.clear();jobs.putAll(candidate);targets.clear()
        for(yard in candidate.values.map{it.yard}.distinct())refreshTargets(yard)
        cursor=c;accumulator=a;supplyTicks=supply;completed=done
        return true
    }
    companion object{
        private val activePhases=setOf(ReplacementPhase.HULL,ReplacementPhase.SYSTEMS)
        private val constructionPhases=activePhases+ReplacementPhase.WAITING
    }
}
