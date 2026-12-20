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
    // Physical geometry is stable and independent of depleted ore or scanner upgrades.
    val mineralType get()=id%6
    val radiusMetres get()=180f+((id*73+mineralType*31)%240)
    val depleted get()=remaining.all{it<=0}
    val safetyRadius get()=radiusMetres+AsteroidApproach.SHIP_CLEARANCE
    val droneRange get()=safetyRadius+1000f
    fun surfaceDistance(p:FlightMotion.Pose)=(bearing(p).distance-radiusMetres).coerceAtLeast(0.0)
    fun readyForDrones(p:FlightMotion.Pose):Boolean{
        val distance=bearing(p).distance
        return !depleted&&distance>=safetyRadius-1&&distance<=droneRange&&abs(p.speed)<=10
    }
    fun snapshot()=AsteroidSnapshot(id,x,y,z,radiusMetres,mineralType,depleted)
    fun bearing(p:FlightMotion.Pose):SurveyBearing{
        val dx=x-p.x;val dy=y-p.y;val dz=z-p.z
        val local=Vector3(dx.toFloat(),dy.toFloat(),dz.toFloat())
        p.rotation().conjugate().transform(local)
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
    private val resolutions=mutableMapOf<String,Int>()
    private val destinations=mutableMapOf<String,Int>()
    fun reset(){sectors.clear();resolutions.clear();destinations.clear()}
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
    fun discover(sector:String,level:Int){resolutions[sector]=maxOf(resolution(sector),level.coerceIn(1,3))}
    fun known(sector:String)=if(resolution(sector)>0)all(sector) else emptyList()
    fun restore(sector:String,level:Int,selected:Int){
        if(level in 1..3)discover(sector,level)
        select(sector,selected)
    }
    fun select(sector:String,id:Int):Boolean{
        if(known(sector).none{it.id==id})return false
        destinations[sector]=id;return true
    }
    fun clearSelection(sector:String){destinations.remove(sector)}
    fun selected(sector:String)=known(sector).firstOrNull{it.id==destinations[sector]}
    fun quantityText(sector:String,amount:Int):String=when(resolution(sector)){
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
