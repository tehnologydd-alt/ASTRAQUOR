package com.astraquor.game.model

import com.astraquor.game.model.CargoItem.*
import kotlin.math.roundToInt

/** One industrial line aboard M7. Rates are game-balance units, independent
 * of faction factories and of how many frames the renderer draws. */
data class WorkshopRate(val milliseconds:Int,val energyPerSecond:Int){
    val seconds get()=milliseconds/1000.0
    val batchEnergy get()=milliseconds*energyPerSecond/1000
    fun energyAt(progressMs:Int)=progressMs.coerceIn(0,milliseconds)*energyPerSecond/1000
}
object WorkshopSchedule{
    private val rates=mapOf(
        STEEL to WorkshopRate(1000,55),
        NICKEL_ALLOY to WorkshopRate(1000,60),
        COBALT_ALLOY to WorkshopRate(1200,70),
        COPPER to WorkshopRate(1000,55),
        SILICON to WorkshopRate(1200,65),
        ASTRAQUOR_CRYSTAL to WorkshopRate(1600,80),
        CHIP to WorkshopRate(3000,90),
        ARMOR_PANEL to WorkshopRate(2000,95),
        FRAME to WorkshopRate(3500,100),
        MOTOR to WorkshopRate(3000,110),
        DRILL to WorkshopRate(3500,105),
        CONTROL to WorkshopRate(4000,105),
        CELL to WorkshopRate(4000,120),
        CONTAINER to WorkshopRate(2000,65),
        MINING_DRONE to WorkshopRate(12000,145),
        REPAIR_DRONE to WorkshopRate(10000,135),
        PROBE to WorkshopRate(8000,120),
        LIGHT_FIGHTER to WorkshopRate(25000,165),
        HEAVY_FIGHTER to WorkshopRate(40000,190),
        MISSILE_LIGHT to WorkshopRate(5000,70),
        MISSILE_STANDARD to WorkshopRate(8000,90),
        MISSILE_HEAVY to WorkshopRate(12000,130),
        MISSILE_ENERGY to WorkshopRate(10000,150),
        MISSILE_EMP to WorkshopRate(10000,120)
    )
    fun rate(item:CargoItem)=rates[item]
    const val MAX_MANUAL_BATCHES=1000
    fun tickMilliseconds(dt:Float)=if(dt.isFinite())(dt.coerceIn(0f,.1f)*1000f).roundToInt() else 0
}

data class WorkshopJob(val item:CargoItem,val remainingBatches:Int,val planned:Boolean,val progressMs:Int=0){
    val rate get()=WorkshopSchedule.rate(item)!!
    val percent get()=100*progressMs/rate.milliseconds
    val secondsLeft get()=(rate.milliseconds-progressMs+999)/1000
}

/** Jobs hold a processing timer, not a second copy of inventory. Consume
 * actual inputs and publish the output atomically at the end of each batch.
 * Pausing or cancelling never destroys materials; spent energy is not returned. */
data class WorkshopInspection(val item:CargoItem?,val state:String,val reason:String,val materials:List<M7Workshop.MaterialAvailability>,val remaining:Double,val totalRemaining:Double)
class WorkshopLine(private val accepts:(CargoItem)->Boolean={true}){
    var job:WorkshopJob?=null
        private set
    var manualPlan=false
        private set
    var paused=false
        private set
    fun togglePause(){paused=!paused;wake()}
    private var bonusRemainder=0
    private var retryMs=0
    private var waitReason="Ожидание заказа"
    fun queue(item:CargoItem,batches:Int):Boolean{
        if(job!=null||!accepts(item)||WorkshopSchedule.rate(item)==null||batches !in 1..WorkshopSchedule.MAX_MANUAL_BATCHES)return false
        job=WorkshopJob(item,batches,false)
        waitReason="Заказ принят"
        return true
    }
    fun requestPlan(){
        manualPlan=true;retryMs=0
        if(job==null)waitReason="План запущен"
    }
    fun reset(){
        job=null;manualPlan=false;paused=false;bonusRemainder=0;retryMs=0;waitReason="Ожидание заказа"
    }
    /** Allow changes to the targets to trigger a fresh search immediately. */
    fun wake(){retryMs=0}
    fun finishPlan(){manualPlan=false}
    private fun nextPlanned(s:GameState):CargoItem?{
        val plan=s.productionPlan()
        val reserved=s.workshop.reservationsFor(this,s.productionReservations())
        val priorities=s.effectiveProductionPriorities()
        return ProductionPlanner.fabricationOrder.sortedBy{ priorities[it.ordinal] }.firstOrNull{item->
            accepts(item)&&(plan.craft[item]?:0)>s.workshop.pendingOutput(item,this)&&M7Workshop.maxBatches(item,s.cargo,s.warehouse,reserved)>0
        }
    }
    fun hasReadyPlan(s:GameState)=!paused&&nextPlanned(s)!=null
    /** A real, unpaused order or an eligible next automatic batch.
     * Unlike job!=null this also covers the gap between automatic batches,
     * but excludes jobs that cannot proceed for lack of materials or space. */
    fun hasRunnableProduction(s:GameState,items:Set<CargoItem>):Boolean{
        if(paused||!s.workshopReady)return false
        val j=job
        if(j==null)return (manualPlan||s.automaticManufacturing)&&nextPlanned(s)?.let{it in items}==true
        if(j.item !in items||j.planned&&!manualPlan&&!s.automaticManufacturing)return false
        if(j.planned&&(s.productionPlan().craft[j.item]?:0)<=0)return false
        val reserved=s.workshop.reservationsFor(this,s.productionReservations())
        return M7Workshop.maxBatches(j.item,s.cargo,s.warehouse,reserved)>0
    }
    fun inspect(s:GameState):WorkshopInspection{
        val j=job
        val reserved=s.workshop.reservationsFor(this,s.productionReservations())
        val plan=s.productionPlan()
        val priorities=s.effectiveProductionPriorities()
        val candidates=ProductionPlanner.fabricationOrder.sortedBy{priorities[it.ordinal]}.filter{accepts(it)&&(plan.craft[it]?:0)>s.workshop.pendingOutput(it,this)}
        val auto=manualPlan||s.automaticManufacturing
        val item=j?.item?:if(auto)nextPlanned(s)?:candidates.firstOrNull() else null
        val materials=item?.let{M7Workshop.materialsFor(it,1,s.cargo,s.warehouse,reserved)}?:emptyList()
        val blocked=when{
            paused->"Линия остановлена вручную"
            s.hp<=0->"Аварийное состояние М7"
            s.battle->"Ожидание завершения боя"
            !s.workshopReady->"Ожидание окончания перехода или стыковки"
            j?.planned==true&&!auto->"Автозавод выключен"
            item==null&&!auto->"Нет заказа; автозавод выключен"
            item==null->if(plan.raw.isNotEmpty())"Ожидание добычи сырья" else "Нет заказов для этой линии"
            materials.any{it.missing>0}->"Не хватает: "+materials.filter{it.missing>0}.joinToString(" · "){it.item.label+" "+it.missing+" "+it.item.unit}
            !M7Workshop.outputSpaceAvailable(item,s.warehouse)->"Недостаточно места на складе"
            s.workshopAvailableEnergy<=0->"Недостаточно свободной энергии"
            else->null
        }
        val reason=blocked?:if(j==null)"Готова к запуску партии" else "Обработка партии"
        val state=when{paused->"Пауза";item==null->"Свободна";blocked!=null->"Ожидает";j==null->"Готова";else->"В работе"}
        val rate=item?.let{WorkshopSchedule.rate(it)}
        val bonus=if(item==null)0 else s.crew.bonus(if(item.group==CargoGroup.REFINED)CrewSkill.REFINING else CrewSkill.MANUFACTURING)
        val factor=1000.0*(100+bonus)/100
        val remain=if(rate==null)0.0 else (rate.milliseconds-(j?.progressMs?:0))/factor
        val total=remain+((j?.remainingBatches?:1)-1)*(rate?.milliseconds?:0)/factor
        return WorkshopInspection(item,state,reason,materials,remain,total)
    }
    fun encode():String{
        val j=job
        return listOf("1",if(manualPlan)"1" else "0",j?.item?.name.orEmpty(),
            j?.remainingBatches?:0,if(j?.planned==true)"1" else "0",j?.progressMs?:0,if(paused)"1" else "0").joinToString(";")
    }
    fun restore(encoded:String?){
        reset()
        val p=encoded?.split(';')?:return
        if(p.size !in 6..7||p[0]!="1"||p[1] !in listOf("0","1")||p[4] !in listOf("0","1"))return
        paused=p.getOrNull(6)=="1"
        if(p[2].isEmpty()){
            if(p[3]=="0"&&p[4]=="0"&&p[5]=="0")manualPlan=p[1]=="1"
            return
        }
        val item=CargoItem.values().firstOrNull{it.name==p[2]&&accepts(it)}?:return
        val rate=WorkshopSchedule.rate(item)?:return
        val batches=p[3].toIntOrNull()?.takeIf{it in 1..WorkshopSchedule.MAX_MANUAL_BATCHES}?:return
        val progress=p[5].toIntOrNull()?.takeIf{it in 0 until rate.milliseconds}?:return
        if(p[4]=="1"&&batches!=1)return
        manualPlan=p[1]=="1";job=WorkshopJob(item,batches,p[4]=="1",progress);waitReason="Заказ сохранён"
    }
    fun status(s:GameState):String{
        val j=job
        val reason=when{
            paused->"Пауза: вручную"
            !s.workshopReady->"Пауза: аварийный режим или бой"
            j!=null&&j.planned&&!manualPlan&&!s.automaticManufacturing->"Пауза: автозавод выключен"
            j==null&&s.automaticManufacturing&&waitReason=="Ожидание заказа"->"Автозавод готов"
            else->waitReason
        }
        return if(j==null)reason else j.item.label+" · "+j.percent+"% · "+j.secondsLeft+" с · партий "+j.remainingBatches+"\n"+reason
    }
    /** True when a job starts, finishes, or is replaced; the save system
     * persists that transition together with inventory and reactor energy. */
    fun advance(s:GameState,dt:Float):Boolean{
        val ms=WorkshopSchedule.tickMilliseconds(dt)
        if(ms<=0||paused||!s.workshopReady)return false
        var changed=false
        var current=job
        if(current==null){
            if(!manualPlan&&!s.automaticManufacturing)return false
            retryMs=(retryMs-ms).coerceAtLeast(0)
            if(retryMs>0)return false
            val item=nextPlanned(s)
            if(item==null){
                val plan=s.productionPlan()
                waitReason=when{
                    plan.craft.isEmpty()->if(plan.raw.isEmpty())"Цели обеспечены" else "Ожидание сырья"
                    plan.craft.keys.any{!M7Workshop.outputSpaceAvailable(it,s.warehouse)}->"Пауза: недостаточно места на складе"
                    else->"Ожидание сырья и компонентов"
                }
                retryMs=2000
                // Other lines may still be preparing this line's inputs.
                return false
            }
            current=WorkshopJob(item,1,true)
            job=current;changed=true
        }
        val j=current?:return changed
        if(j.planned&&!manualPlan&&!s.automaticManufacturing)return changed
        val bonus=s.crew.bonus(if(j.item.group==CargoGroup.REFINED)CrewSkill.REFINING else CrewSkill.MANUFACTURING)
        val scaled=ms*(100+bonus)+bonusRemainder
        val nextMs=minOf(j.progressMs+scaled/100,j.rate.milliseconds)
        // A changed target, purchase, or newly reserved blueprint material
        // can make an unfinished automatic batch unnecessary. Never overproduce.
        if(j.planned&&(j.progressMs==0||nextMs==j.rate.milliseconds)&&
            (s.productionPlan().craft[j.item]?:0)<=0){
            job=null;retryMs=0;waitReason="План пересчитан";return true
        }
        val reserved=s.workshop.reservationsFor(this,s.productionReservations())
        if(M7Workshop.maxBatches(j.item,s.cargo,s.warehouse,reserved)<1){
            waitReason=if(!M7Workshop.outputSpaceAvailable(j.item,s.warehouse))"Пауза: недостаточно места на складе" else "Ожидание материалов"
            if(j.planned){job=null;retryMs=0;return true}
            return changed
        }
        val efficiency=100-s.crew.bonus(CrewSkill.PRODUCTION_EFFICIENCY)
        val charge=j.rate.energyAt(nextMs)*efficiency/100-j.rate.energyAt(j.progressMs)*efficiency/100
        if(s.workshopAvailableEnergy<charge||s.workshopAvailableEnergy<=0){
            waitReason="Пауза: недостаточно энергии";return changed
        }
        if(nextMs<j.rate.milliseconds){
            s.energy-=charge
            bonusRemainder=scaled%100
            job=j.copy(progressMs=nextMs);waitReason="В работе"
            return changed
        }
        // Recheck the same real stores upon completion. No material debit
        // while waiting, and no output credited if the transaction fails.
        val made=M7Workshop.produce(j.item,1,s.cargo,s.warehouse,reserved)
        if(made<=0){waitReason="Ожидание материалов";return changed}
        s.energy-=charge
        bonusRemainder=0
        job=if(j.remainingBatches>1)j.copy(remainingBatches=j.remainingBatches-1,progressMs=0) else null
        retryMs=0;waitReason=if(job!=null)"В работе" else "Партия готова"
        s.workshopCompleted(j.item,made)
        return true
    }
}


/** Four independently scheduled lines sharing the carrier inventory and reactor. */
class WorkshopComplex{
    private val lines=listOf(
        WorkshopLine{it.group==CargoGroup.REFINED},
        WorkshopLine{it.group==CargoGroup.REFINED},
        WorkshopLine{it.group==CargoGroup.COMPONENTS},
        WorkshopLine{it.group==CargoGroup.PRODUCTS}
    )
    fun pendingOutput(item:CargoItem,except:WorkshopLine):Int=lines.filter{it!==except}.sumOf{line->
        val j=line.job
        if(j?.item==item)ProductionPlanner.recipeFor(item)?.output?:0 else 0
    }
    fun reservationsFor(except:WorkshopLine?,base:IntArray):IntArray{
        val reserved=base.copyOf()
        for(line in lines){
            if(line===except)continue
            val j=line.job?:continue
            val recipe=ProductionPlanner.recipeFor(j.item)?:continue
            for((item,count) in recipe.inputs){
                reserved[item.ordinal]=(reserved[item.ordinal].toLong()+count).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        }
        return reserved
    }
    fun inspect(s:GameState,index:Int)=lines[index].inspect(s)
    fun isPaused(index:Int)=lines[index].paused
    fun togglePause(index:Int){lines[index].togglePause()}
    fun toggleAllPause(){val pause=lines.any{!it.paused};lines.filter{it.paused!=pause}.forEach{it.togglePause()}}
    val manualPlan get()=lines.any{it.manualPlan}
    val activeLineCount get()=lines.count{!it.paused&&it.job!=null}
    val requestedEnergyPerSecond get()=lines.sumOf{if(it.paused)0 else it.job?.rate?.energyPerSecond?:0}
    var lastEnergyDebit=0
        private set
    val jobs get()=lines.map{it.job}
    val job get()=jobs.firstOrNull{it!=null}
    fun freeLine(item:CargoItem):Boolean=indices(item).any{lines[it].job==null}
    private fun indices(item:CargoItem)=when(item.group){
        CargoGroup.REFINED->listOf(0,1)
        CargoGroup.COMPONENTS->listOf(2)
        CargoGroup.PRODUCTS->listOf(3)
        else->emptyList()
    }
    fun queue(item:CargoItem,batches:Int)=indices(item).any{lines[it].queue(item,batches)}
    fun requestPlan(){lines.forEach{it.requestPlan()}}
    fun reset(){lines.forEach{it.reset()}}
    fun wake(){lines.forEach{it.wake()}}
    fun hasReadyPlan(s:GameState)=lines.any{it.hasReadyPlan(s)}
    fun hasRunnableProduction(s:GameState,items:Set<CargoItem>)=lines.any{it.hasRunnableProduction(s,items)}
    fun status(s:GameState)=lines.mapIndexed{i,line->"Л"+(i+1)+" · "+line.status(s)}.joinToString("\n")
    fun encode()="2|"+lines.joinToString("|"){it.encode()}
    fun restore(encoded:String?){
        reset()
        if(encoded==null)return
        if(encoded.startsWith("2|")){
            val parts=encoded.split('|')
            if(parts.size==5)lines.forEachIndexed{i,line->line.restore(parts[i+1])}
        }else{
            val name=encoded.split(';').getOrNull(2)
            val item=CargoItem.values().firstOrNull{it.name==name}
            if(item!=null)indices(item).firstOrNull()?.let{lines[it].restore(encoded)}
            else if(encoded.split(';').getOrNull(1)=="1")requestPlan()
        }
    }
    fun advance(s:GameState,dt:Float):Boolean{
        var changed=false
        val before=s.energy
        val priorities=s.effectiveProductionPriorities()
        for(line in lines.sortedBy{it.job?.let{j->if(j.planned)priorities[j.item.ordinal] else s.productionPriorities[j.item.ordinal]}?:5}){
            if(line.advance(s,dt))changed=true
        }
        lastEnergyDebit=(before-s.energy).coerceAtLeast(0)
        if(manualPlan&&s.workshopReady&&lines.none{it.paused}&&jobs.all{it==null}&&!hasReadyPlan(s)){
            lines.forEach{it.finishPlan()};changed=true
        }
        return changed
    }
}
