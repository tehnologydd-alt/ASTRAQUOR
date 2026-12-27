package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.CarrierHangar
import kotlin.math.*

data class MiningDroneSnapshot(val id:Int,val x:Float,val y:Float,val z:Float,val dx:Float,val dy:Float,val dz:Float,val drilling:Boolean,val launching:Boolean=false,val hull:Int=1,val maxHull:Int=1)
class MiningFleet{
    companion object{const val COUNT=4;const val CAPACITY=10;const val SPEED=90f;const val CRUISE_SPEED=1800f;const val DRILL_SECONDS=15f}
    val integrity=DroneHull(COUNT,900)
    fun damage(id:Int,amount:Int):Boolean{
        if(!integrity.damage(id,amount))return false
        if(integrity[id]==0){drones.firstOrNull{it.id==id}?.let{it.phase=Phase.DOCKED;it.cargo.clear()};if(integrity.available==0)reset()}
        return true
    }
    enum class Phase{DOCKED,OUTBOUND,DRILL,RETURN}
    private class Drone(val id:Int,val path:List<Vector3>,val lengths:FloatArray){
        var phase=Phase.DOCKED;var distance=0f;var timer=0f
        val cargo=linkedMapOf<CargoItem,Int>()
        val load get()=cargo.values.sum()
        val item get()=cargo.keys.firstOrNull()
        val total get()=lengths.last()
    }
    data class Status(val id:Int,val phase:Phase,val progress:Int,val cargo:Int,val item:CargoItem?=null,val resources:Map<CargoItem,Int> = emptyMap())
    fun statuses():List<Status> = (0 until COUNT).map{i->
        val d=drones.firstOrNull{it.id==i}
        if(d==null||!active)Status(i,Phase.DOCKED,0,0) else{
            val progress=when(d.phase){
                Phase.DOCKED->0
                Phase.OUTBOUND->(100*d.distance/d.total.coerceAtLeast(1f)).toInt()
                Phase.DRILL->(100*(1-d.timer/DRILL_SECONDS)).toInt()
                Phase.RETURN->(100*(1-d.distance/d.total.coerceAtLeast(1f))).toInt()
            }
            Status(i,d.phase,progress.coerceIn(0,100),d.load,d.item,d.cargo.toMap())
        }
    }
    enum class Mode(val label:String){ALL("Все ресурсы"),SELECTED("Выборочно"),AUTO("Автоматически")}
    var mode=Mode.ALL
    val selected= CargoItem.values().take(6).toMutableSet()
    private fun allowed()=CargoItem.values().take(6).filter{mode!=Mode.SELECTED||it in selected}
    private val drones=mutableListOf<Drone>()
    private var sector=""
    var targetId=-1
        private set
    var active=false
        private set
    private var recalling=false
    var delivered=0
        private set
    private val deliveredItems=linkedMapOf<CargoItem,Int>()
    val deliverySummary get()=deliveredItems.entries.joinToString(" · "){(item,count)->"${item.label}: $count ${item.unit}"}.ifEmpty{"0 т"}
    var revision=0L
        private set
    val airborne get()=drones.count{it.phase!=Phase.DOCKED}
    private var finalStatus="Дроны в ангаре"
    val status get()=if(active)(if(recalling)"Возвращение" else "Вылет "+drones.count{it.phase==Phase.OUTBOUND}+" · бурение "+drones.count{it.phase==Phase.DRILL}+" · обратно "+drones.count{it.phase==Phase.RETURN})+"\nДоставлено:\n"+deliveredItems.entries.joinToString("\n"){(item,count)->"${item.label}: $count ${item.unit}"}.ifEmpty{"0 т"} else finalStatus
    fun hasCapacity(target:Deposit?,hold:CargoHold)=target!=null&&allowed().any{target.remaining[it.ordinal]>0&&hold.freeUnits(it)>0}
    fun start(sector:String,target:Deposit,pose:FlightMotion.Pose,unit:Float,hold:CargoHold):Boolean{
        if(active||integrity.available==0||pose.speed!=0||!target.canDispatchDrones(pose)||!hasCapacity(target,hold))return false
        drones.clear();this.sector=sector;targetId=target.id;delivered=0;deliveredItems.clear();recalling=false
        val center=Vector3((target.x-pose.x).toFloat(),(target.y-pose.y).toFloat(),(target.z-pose.z).toFloat())
        pose.rotation().conjugate().transform(center)
        val side=if(center.x<0)-1 else 1
        val berths=CarrierHangar.berths.filter{it.side==side&&it.column==CarrierHangar.COLS-1}.take(COUNT)
        for((i,b) in berths.withIndex()){
            if(integrity[i]==0)continue
            val berth=Vector3(b.x*unit,(b.y+.10f)*unit,b.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.15f)*unit,berth.y,berth.z)
            val clear=Vector3(side*520f,berth.y,berth.z)
            val normal=center.cpy().scl(-1f).nor().add(0f,(i-1.5f)*.12f,0f).nor()
            val surface=center.cpy().mulAdd(normal,target.radiusMetres+8f)
            val approach=center.cpy().mulAdd(normal,target.radiusMetres+85f)
            val path=listOf(berth,mouth,clear,approach,surface)
            val lengths=FloatArray(path.size)
            for(k in 1 until path.size)lengths[k]=lengths[k-1]+path[k].dst(path[k-1])
            drones.add(Drone(i,path,lengths).apply{timer=i*.65f})
        }
        active=drones.isNotEmpty()
        finalStatus="Дроны в ангаре"
        return active
    }
    private fun travelSpeed(d:Drone)=if(d.distance>=d.lengths[2]+150f&&d.total-d.distance>1000f)CRUISE_SPEED else SPEED
    fun recall(){
        if(!active)return
        recalling=true
        drones.forEach{if(it.phase==Phase.OUTBOUND||it.phase==Phase.DRILL)it.phase=Phase.RETURN}
    }
    fun reset(){active=false;recalling=false;drones.clear();targetId=-1;delivered=0;deliveredItems.clear();finalStatus="Дроны в ангаре"}
    private fun reserved(item:CargoItem)=drones.sumOf{it.cargo[item]?:0}
    private fun reserve(d:Drone,target:Deposit,hold:CargoHold,needs:Map<CargoItem,Int>){
        repeat(CAPACITY){
            val candidates=allowed().filter{target.remaining[it.ordinal]>reserved(it)&&hold.freeUnits(it)>reserved(it)}
            val urgent=if(mode==Mode.AUTO)candidates.filter{(needs[it]?:0)>reserved(it)} else emptyList()
            val pool=urgent.ifEmpty{candidates}
            val item=pool.minWithOrNull(compareBy<CargoItem>{
                if(urgent.isNotEmpty()) -(needs[it]?:0)+reserved(it) else 0
            }.thenBy{
                ((deliveredItems[it]?:0)+reserved(it)).toDouble()/(target.remaining[it.ordinal]+(deliveredItems[it]?:0)).coerceAtLeast(1)
            })?:return
            d.cargo[item]=(d.cargo[item]?:0)+1
        }
    }
    fun advance(dt:Float,currentSector:String,target:Deposit?,hold:CargoHold,needs:Map<CargoItem,Int>,receive:(CargoItem,Int)->Boolean){
        if(!active)return
        if(currentSector!=sector||target==null||target.id!=targetId){reset();return}
        val seconds=dt.coerceIn(0f,.10f)
        for(d in drones){
            when(d.phase){
                Phase.DOCKED->{
                    d.timer-=seconds
                    if(!recalling&&integrity[d.id]>0&&d.timer<=0f&&hasCapacity(target,hold)){
                        // Avoid empty sorties while all remaining ore is reserved.
                        if(allowed().any{target.remaining[it.ordinal]>reserved(it)&&hold.freeUnits(it)>reserved(it)})d.phase=Phase.OUTBOUND
                    }
                }
                Phase.OUTBOUND->{
                    d.distance=(d.distance+travelSpeed(d)*seconds).coerceAtMost(d.total)
                    if(d.distance>=d.total){d.phase=Phase.DRILL;d.timer=DRILL_SECONDS}
                }
                Phase.DRILL->{
                    d.timer-=seconds
                    if(d.timer<=0f){reserve(d,target,hold,needs);d.phase=Phase.RETURN}
                }
                Phase.RETURN->{
                    d.distance=(d.distance-travelSpeed(d)*seconds).coerceAtLeast(0f)
                    if(d.distance<=0f){
                        for((item,amount) in d.cargo){
                            val n=minOf(amount,target.remaining[item.ordinal],hold.freeUnits(item))
                            // Main-thread transaction: no resource debit until cargo accepts it.
                            if(n>0&&receive(item,n)){target.remaining[item.ordinal]-=n;delivered+=n;deliveredItems[item]=(deliveredItems[item]?:0)+n;revision++}
                        }
                        d.cargo.clear();d.phase=Phase.DOCKED;d.timer=1f
                    }
                }
            }
        }
        if(airborne==0&&(recalling||!hasCapacity(target,hold))){
            active=false;finalStatus=(if(recalling)"Дроны отозваны" else if(target.depleted)"Месторождение истощено" else "Нет места для сырья")+" · "+deliverySummary
        }
    }
    fun serviceDocked(warehouse:IntArray):Int =
        (0 until COUNT).filter{id->drones.none{it.id==id&&it.phase!=Phase.DOCKED}}.sumOf{integrity.repairDocked(it,warehouse)}
    fun snapshots():List<MiningDroneSnapshot>{
        if(!active)return emptyList()
        return drones.filter{it.phase!=Phase.DOCKED}.map{d->
            val k=(1 until d.lengths.size).firstOrNull{d.distance<=d.lengths[it]}?:d.lengths.lastIndex
            val f=((d.distance-d.lengths[k-1])/(d.lengths[k]-d.lengths[k-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
            val pos=d.path[k-1].cpy().lerp(d.path[k],f)
            val dir=d.path[k].cpy().sub(d.path[k-1]).nor()
            if(d.phase==Phase.RETURN)dir.scl(-1f)
            MiningDroneSnapshot(d.id,pos.x,pos.y,pos.z,dir.x,dir.y,dir.z,d.phase==Phase.DRILL,d.phase==Phase.OUTBOUND&&d.distance<d.lengths[2],integrity[d.id],integrity.maxHull)
        }
    }
}
