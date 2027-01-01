package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import kotlin.random.Random

enum class ScannerType(val label:String,val role:String,val resolution:Int,val cost:Int,val price:Int){
    BASIC("Штатный","Оценка запасов с округлением до 100 т",1,80,0),
    DETAILED("Геологический","Оценка запасов с округлением до 10 т",2,120,22000),
    PRECISE("Спектральный","Точные объёмы всех обнаруженных ресурсов",3,150,38000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
data class SurveyBearing(val distance:Double,val yaw:Float,val pitch:Float)
class Deposit(val id:Int,val name:String,val x:Double,val y:Double,val z:Double,val remaining:IntArray){
    /** Original geological capacity is fixed even in a depleted save. */
    private val original=remaining.copyOf()
    fun capacity(index:Int)=original[index]
    // Elapsed time outside the observed sector, separately for each mineral.
    internal val recovery=DoubleArray(remaining.size)
    // Physical geometry is stable and independent of depleted ore or scanner upgrades.
    val mineralType get()=id%6
    val radiusMetres get()=180f+((id*73+mineralType*31)%240)
    val depleted get()=remaining.all{it<=0}
    val safetyRadius get()=radiusMetres+AsteroidApproach.SHIP_CLEARANCE
    val droneRange get()=safetyRadius+1000f
    fun surfaceDistance(p:FlightMotion.Pose)=(bearing(p).distance-radiusMetres).coerceAtLeast(0.0)
    fun canDispatchDrones(p:FlightMotion.Pose):Boolean{
        val distance=bearing(p).distance
        return !depleted&&distance.isFinite()&&distance>=safetyRadius-1&&p.speed==0
    }
    fun readyForDrones(p:FlightMotion.Pose):Boolean{
        val distance=bearing(p).distance
        return !depleted&&distance>=safetyRadius-1&&distance<=droneRange&&abs(p.speed)<=10
    }
    fun snapshot()=AsteroidSnapshot(id,x,y,z,radiusMetres,mineralType,depleted)
    fun bearing(p:FlightMotion.Pose):SurveyBearing{
        val dx=x-p.x;val dy=y-p.y;val dz=z-p.z
        val local=Vector3(dx.toFloat(),dy.toFloat(),dz.toFloat())
        FlightAttitude.transformVector(p.rotation().conjugate(),local)
        val yaw=Math.toDegrees(atan2(local.x.toDouble(),local.z.toDouble())).toFloat()
        val pitch=Math.toDegrees(atan2(local.y.toDouble(),hypot(local.x.toDouble(),local.z.toDouble()))).toFloat()
        return SurveyBearing(sqrt(dx*dx+dy*dy+dz*dz),yaw,pitch)
    }
}
data class ResourceContact(val deposit:Deposit,val distance:Double,val need:Map<CargoItem,Int>,val useful:Int,val deliverable:Int)
/** Stable fictional sector data. Discovery does not generate cargo; resources are finite. */
class SectorSurvey{
    companion object{
        fun depositCount(sector:String)=if(GalaxyCatalog.find(sector)?.type==SystemType.BELT)24 else 12
    }
    private val sectors=mutableMapOf<String,List<Deposit>>()
    val generatedSectors get()=(sectors.keys+resolutions.keys).toList()
    private val levels=mutableMapOf<String,MutableMap<Int,Int>>()
    private val resolutions=mutableMapOf<String,Int>()
    private val destinations=mutableMapOf<String,Int>()
    private val awaySince=mutableMapOf<String,Double>()
    private var observed:String?=null
    var activeSeconds=0.0
        private set
    fun reset(){sectors.clear();levels.clear();resolutions.clear();destinations.clear();awaySince.clear();observed=null;activeSeconds=0.0}
    /** The game calls this once per active simulation frame, never on a timer
     * while paused or closed. No device wall clock is consulted. */
    fun advanceTime(seconds:Double){
        if(seconds.isFinite()&&seconds>0)activeSeconds+=seconds
    }
    fun enterSector(sector:String){
        if(observed==sector)return
        observed?.let{previous->if(previous in sectors)awaySince[previous]=activeSeconds}
        recoverUnobserved(sector)
        awaySince.remove(sector)
        observed=sector
    }
    internal fun registerUnobserved(sector:String,since:Double){
        // Keep the first absence watermark; compatible with Android API 23.
        if(sector!=observed&&sector !in awaySince)awaySince[sector]=since.coerceIn(0.0,activeSeconds)
    }
    /** Recover only up to the simulated instant, never from future time. */
    fun recoverUnobserved(sector:String,through:Double=activeSeconds){
        if(sector==observed)return
        val since=awaySince[sector]?:return
        val end=through.coerceAtMost(activeSeconds)
        if(end<=since)return
        awaySince[sector]=end
        val elapsed=end-since
        for(d in all(sector))for(i in d.remaining.indices){
            val cap=d.capacity(i)
            if(cap<=0||d.remaining[i]>=cap){d.recovery[i]=0.0;continue}
            val delay=recoveryDelay(sector,d.id,i)
            val interval=if(i==5)900.0 else 300.0
            val progress=d.recovery[i]+elapsed
            if(progress<delay){d.recovery[i]=progress;continue}
            // A small initial replenishment, then staggered batches. Never
            // spawn fresh ore in the system the player is looking at.
            val batch=maxOf(1,(cap+9)/10)
            val rounds=(1.0+floor((progress-delay)/interval)).coerceAtMost(cap.toDouble()).toInt()
            d.remaining[i]+=minOf(cap-d.remaining[i],rounds*batch)
            d.recovery[i]=if(d.remaining[i]>=cap)0.0 else progress-rounds*interval
        }
    }
    fun recoveryDelay(sector:String,deposit:Int,mineral:Int):Double{
        val hash=(sector.hashCode() xor (deposit*73856093) xor (mineral*19349663)) and Int.MAX_VALUE
        return if(mineral==5)3600.0+hash%1801 else 1200.0+hash%1201
    }
    fun encodeRecovery(sector:String):String=(listOf((awaySince[sector]?:-1.0).toString())+
        all(sector).flatMap{d->d.recovery.map{it.toString()}}).joinToString(",")
    fun restoreClock(seconds:Double,sector:String){
        activeSeconds=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
        observed=sector;awaySince.clear()
    }
    fun restoreRecovery(sector:String,value:String){
        val deposits=all(sector)
        val fields=value.split(',')
        val count=1+deposits.sumOf{it.recovery.size}
        if(fields.size!=count)return
        val values=fields.map{it.toDoubleOrNull()?.takeIf{n->n.isFinite()}?:return}
        val since=values[0]
        if(since< -1.0||since>activeSeconds||values.drop(1).any{it<0.0||it>5400.0})return
        if(sector!=observed)awaySince[sector]=if(since>=0.0)since else activeSeconds
        var k=1
        for(d in deposits)for(i in d.recovery.indices)d.recovery[i]=values[k++]
    }
    /** Old saves retain depletion and start their first absence timer now. */
    fun registerLegacyRecovery(sector:String){if(sector!=observed)awaySince[sector]=activeSeconds}

    fun all(sector:String):List<Deposit> = sectors.getOrPut(sector){
        val random=Random(sector.hashCode() xor 0x41535452)
        val deposits=MutableList(12){id->
            val angle=id*2*PI/12+random.nextDouble(-.13,.13)
            val range=random.nextDouble(3600.0,24000.0)
            val amount=IntArray(6)
            val primary=id%6
            amount[primary]=if(primary==5)random.nextInt(12,121) else random.nextInt(150,1201)
            repeat(2){
                val secondary=random.nextInt(6)
                if(secondary!=primary&&(secondary!=5||random.nextInt(5)==0))
                    amount[secondary]=if(secondary==5)random.nextInt(5,41) else random.nextInt(40,401)
            }
            val y=random.nextDouble(-2200.0,2200.0)
            if(GalaxyCatalog.find(sector)?.type==SystemType.BELT)for(i in amount.indices)amount[i]=(amount[i]*1.8).toInt()
            Deposit(id,"М-"+(id+1).toString().padStart(2,'0'),sin(angle)*range,y,cos(angle)*range,amount)
        }
        // Keep the original twelve deposits (IDs, locations and quantities)
        // for existing saves. Rich belts get twelve additional physical rocks,
        // forming two outlying clusters, with the same mining/collision rules.
        if(depositCount(sector)>12){
            val extra=Random(sector.hashCode() xor 0x42454c54)
            val orientation=extra.nextDouble(0.0,2*PI)
            for(id in 12 until depositCount(sector)){
                val cluster=(id-12)/6
                val slot=(id-12)%6
                val a=orientation+cluster*PI+(slot-2.5)*.105+extra.nextDouble(-.018,.018)
                val range=43_000.0+cluster*32_000.0+slot*2100.0+extra.nextDouble(-400.0,400.0)
                val amount=IntArray(6)
                val primary=id%6
                amount[primary]=if(primary==5)extra.nextInt(45,181) else extra.nextInt(650,2101)
                val secondary=(primary+1+extra.nextInt(5))%6
                amount[secondary]=if(secondary==5)extra.nextInt(8,42) else extra.nextInt(90,501)
                deposits.add(Deposit(id,"М-"+(id+1).toString().padStart(2,'0'),sin(a)*range,
                    extra.nextDouble(-5200.0,5200.0),cos(a)*range,amount))
            }
        }
        deposits.toList()
    }
    fun resolution(sector:String)=resolutions[sector]?:0
    fun resolution(sector:String,id:Int)=levels[sector]?.get(id)?:0
    private fun record(sector:String,ids:List<Int>,level:Int):Int{
        if(ids.isEmpty())return 0
        val known=levels.getOrPut(sector){mutableMapOf()}
        val precision=level.coerceIn(1,3)
        var added=0
        for(id in ids){
            val old=known[id]?:0
            if(old==0)added++
            known[id]=maxOf(old,precision)
        }
        resolutions[sector]=maxOf(resolution(sector),precision)
        return added
    }
    /** An explicit full survey, e.g. an intelligence exchange, not the ship scanner. */
    fun discover(sector:String,level:Int){record(sector,all(sector).map{it.id},level)}
    fun discoverNear(sector:String,origin:TrafficPoint,range:Double,level:Int):Int{
        if(!range.isFinite()||range<=0)return 0
        return record(sector,all(sector).filter{
            TrafficPoint(it.x,it.y,it.z).distance(origin)<=range
        }.map{it.id},level)
    }
    fun discoverFromScout(sector:String,origin:TrafficPoint):Int=
        discoverNear(sector,origin,ScoutRecon.RANGE_METRES,2)
    fun encodeDiscovered(sector:String)=levels[sector]?.toSortedMap()?.entries?.joinToString(","){"${it.key}:${it.value}"}
    fun known(sector:String)=levels[sector]?.let{ids->all(sector).filter{it.id in ids}}?:emptyList()
    fun restore(sector:String,level:Int,selected:Int,discovered:String?=null){
        levels.remove(sector);resolutions.remove(sector);destinations.remove(sector)
        if(level in 1..3){
            // Older saves either stored all deposits implicitly or a comma-separated list of IDs.
            if(discovered==null)discover(sector,level)
            else{
                val valid=all(sector).map{it.id}.toSet()
                discovered.split(',').forEach{entry->
                    val parts=entry.split(':')
                    val id=parts.firstOrNull()?.toIntOrNull()
                    val precision=if(parts.size==1)level else if(parts.size==2)parts[1].toIntOrNull() else null
                    if(id!=null&&id in valid&&precision!=null&&precision in 1..3)record(sector,listOf(id),precision)
                }
            }
        }
        select(sector,selected)
    }
    fun select(sector:String,id:Int):Boolean{
        if(known(sector).none{it.id==id})return false
        destinations[sector]=id;return true
    }
    fun clearSelection(sector:String){destinations.remove(sector)}
    fun selected(sector:String)=known(sector).firstOrNull{it.id==destinations[sector]}
    fun quantityText(sector:String,amount:Int):String=quantityAtResolution(resolution(sector),amount)
    fun quantityText(sector:String,id:Int,amount:Int):String=quantityAtResolution(resolution(sector,id),amount)
    private fun quantityAtResolution(level:Int,amount:Int):String=when(level){
        3->amount.toString()
        2->if(amount<10)"<10" else "≈ "+((amount+5)/10*10)
        else->if(amount<100)"<100" else "≈ "+((amount+50)/100*100)
    }
    fun contacts(sector:String,pose:FlightMotion.Pose,deficits:Map<CargoItem,Int>,hold:CargoHold):List<ResourceContact>{
        return known(sector).map{deposit->
            val needs=deficits.filter{(item,n)->item.ordinal<6&&n>0&&deposit.remaining[item.ordinal]>0}
            val useful=needs.entries.sumOf{(item,n)->minOf(n,deposit.remaining[item.ordinal])}
            val deliverable=needs.entries.sumOf{(item,n)->minOf(n,deposit.remaining[item.ordinal],hold.freeUnits(item))}
            ResourceContact(deposit,deposit.bearing(pose).distance,needs,useful,deliverable)
        }.sortedWith(compareByDescending<ResourceContact>{it.deliverable>0}.thenByDescending{it.useful>0}.thenByDescending{it.deliverable/(1+it.distance/1000)}.thenBy{it.distance}.thenBy{it.deposit.id})
    }
}
