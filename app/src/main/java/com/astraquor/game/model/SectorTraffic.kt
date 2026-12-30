package com.astraquor.game.model

import kotlin.math.*

/** Positions in absolute sector metres, unaffected by camera or player motion. */
data class TrafficPoint(val x:Double,val y:Double,val z:Double){
    operator fun plus(b:TrafficPoint)=TrafficPoint(x+b.x,y+b.y,z+b.z)
    operator fun minus(b:TrafficPoint)=TrafficPoint(x-b.x,y-b.y,z-b.z)
    operator fun times(n:Double)=TrafficPoint(x*n,y*n,z*n)
    fun length()=sqrt(x*x+y*y+z*z)
    fun distance(b:TrafficPoint)=(this-b).length()
    fun lerp(b:TrafficPoint,t:Double)=this+(b-this)*t
    fun altitude(h:Double)=copy(y=h)
    fun dot(b:TrafficPoint)=x*b.x+y*b.y+z*b.z
    fun unit():TrafficPoint{val n=length();return if(n>.000001)this*(1.0/n) else TrafficPoint(0.0,0.0,1.0)}
}

data class TrafficHull(val length:Int,val width:Double,val height:Double){
    val size=ShipSizeClass.forLength(length)
    init{require(width>0&&height>0)}
}

/** Clearance dimensions belong to the actual model opening, not its icon.
 * Dock capacity is the exterior swept envelope, not the small docking adapter. */
data class TrafficPort(val station:Int,val number:Int,val size:ShipSizeClass,
    val centre:TrafficPoint,val inward:TrafficPoint,val approach:TrafficPoint,val departure:TrafficPoint,
    val width:Double,val height:Double,val length:Double){
    val key get()=Triple(station,size.internal,number)
    val label get()=(if(size.internal)"Ангар " else "Док ")+number
    fun accepts(hull:TrafficHull)=size==hull.size&&hull.width+8.0<=width&&hull.height+8.0<=height&&hull.length+8.0<=length
    /** Hangar centre, or the hull centre with its bow precisely on the docking contact plane. */
    fun berth(hull:TrafficHull)=if(size.internal)centre else centre-inward*(hull.length*.5)
}

enum class TrafficPhase(val label:String){
    SERVICE("Обслуживание"), DEPARTURE("Отправление"), TRANSIT("В пути"), APPROACH("Стыковка"), MINING("Добыча руды")
}

data class TrafficContact(
    val id:Int,val name:String,val civilian:Boolean,val modelIndex:Int,val hull:TrafficHull,
    val position:TrafficPoint,val yaw:Float,val pitch:Float,val phase:TrafficPhase,
    val station:Int,val portLabel:String,val operation:String,val waiting:Boolean=false,val freightKg:Long=0L,val loadout:NpcLoadout?=null,
    val hullFraction:Float=1f,val armorPoints:Int=loadout?.maxArmor?:0,val shieldPoints:Int=loadout?.maxShield?:0,
    val repairState:String="",val upgrades:Int=0,val platesNeeded:Int=0,val repairedPoints:Long=0L,val mineId:Int?=null,val miningActive:Boolean=false,val miningElapsed:Double=0.0,val droneStopElapsed:Double?=null,
    val velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0),
    val faction:Int=loadout?.key?.faction?:SectorTraffic.OWNER_FACTION,
    val squadId:Int?=null,val squadSize:Int=0,val squadRole:String="",val tacticalTarget:Int?=null,val squadLeader:Boolean=false,val withdrawing:Boolean=false,val jumpDestination:String="",val missileMask:Int=(1 shl (loadout?.missiles?.size?.coerceAtMost(4)?:0))-1,
    val pirate:Boolean=false,val pirateHostile:Boolean=false,val roll:Float=0f
){
    fun rotation()=FlightAttitude.rotation(-yaw,pitch,roll)
    val combatRating get()=loadout?.combatRating
    val defenseFraction get()=loadout?.let{DefenseMeters.hullArmor(hullFraction*it.maxHull,it.maxHull,armorPoints,it.maxArmor)}?:hullFraction.coerceIn(0f,1f)
    val shieldFraction get()=DefenseMeters.shield(shieldPoints,loadout?.maxShield?:0)
    fun distance(pose:FlightMotion.Pose)=position.distance(TrafficPoint(pose.x,pose.y,pose.z))
    val status get()=when{
        pirate->operation
        waiting->"Ожидание дока"
        phase==TrafficPhase.SERVICE->repairState.ifEmpty{operation}
        withdrawing->"Отступление · на базу"
        jumpDestination.isNotEmpty()->"Сбор · "+jumpDestination
        phase==TrafficPhase.TRANSIT&&squadSize>1->"Э-"+((squadId?:MilitaryPatrols.FIRST_ID)-MilitaryPatrols.FIRST_ID+1)+" · "+(if(squadLeader)"Ведущий" else squadRole)
        platesNeeded>0->"К станции · ремонт"
        phase==TrafficPhase.MINING&&!miningActive->"Добыча завершена"
        else->phase.label
    }
}

data class TrafficCraft(val id:Int,val name:String,val civilian:Boolean,val modelIndex:Int,
    val hull:TrafficHull,val cruiseSpeed:Double,val operation:String,val source:TrafficPort,val destination:TrafficPort,val loadout:NpcLoadout?=null,val mine:MiningSite?=null,val patrol:TrafficPoint?=null){
    init{require((source.station!=destination.station&&patrol==null||source.key==destination.key&&((patrol!=null&&mine==null)||(mine!=null&&patrol==null)))&&source.accepts(hull)&&destination.accepts(hull)&&cruiseSpeed>0)}
}

/** Continuous, deterministic round trips. Every vessel reserves one or two exclusive
 * berths, so no two NPCs can enter/occupy the same slot. Service is a dwell
 * phase, not a debit of player inventory or a simulated station economy. */
class SectorTraffic(val craft:List<TrafficCraft>,private val initialOffsets:Boolean=true,private val laneBase:Int=0,private val cruiseAltitude:Double=11_500.0,private val miningJumpLane:Boolean=false){
    private data class Attitude(val yaw:Double,val pitch:Double){
        fun lerp(b:Attitude,t:Double):Attitude{
            val delta=((b.yaw-yaw+540.0)%360.0)-180.0
            return Attitude(yaw+delta*t,pitch+(b.pitch-pitch)*t)
        }
    }
    private data class Leg(val from:TrafficPoint,val to:TrafficPoint,val start:Attitude,val end:Attitude,
        val seconds:Double,val phase:TrafficPhase,val port:TrafficPort,val curve:TrafficPoint?=null)
    private class Trip(val vessel:TrafficCraft,val legs:List<Leg>,val offset:Double,val waypointSeconds:Double?,val miningExit:Double?,val workEnd:Double?){
        val duration=legs.sumOf{it.seconds}
        fun sample(time:Double):TrafficContact{
            var t=((time+offset)%duration+duration)%duration
            var leg=legs.last()
            for(candidate in legs){
                leg=candidate
                if(t<candidate.seconds)break
                t-=candidate.seconds
            }
            val fraction=(t/leg.seconds).coerceIn(0.0,1.0)
            val eased=fraction*fraction*(3.0-2.0*fraction)
            val curve=leg.curve
            val tangent=if(curve!=null)(curve-leg.from)*(1.0-eased)+(leg.to-curve)*eased else leg.to-leg.from
            val a=if(curve!=null)orientation(tangent,leg.start.yaw) else leg.start.lerp(leg.end,eased)
            val velocity=tangent*(6.0*fraction*(1.0-fraction)/leg.seconds*(if(curve!=null)2.0 else 1.0))
            val point=if(curve!=null)leg.from.lerp(curve,eased).lerp(curve.lerp(leg.to,eased),eased) else leg.from.lerp(leg.to,eased)
            val turn=FlightAttitude.wrap((leg.end.yaw-leg.start.yaw).toFloat())
            val bank=if(leg.phase==TrafficPhase.TRANSIT)
                (-turn/leg.seconds*1.4).coerceIn(-FlightAttitude.MAX_ROUTE_BANK.toDouble(),FlightAttitude.MAX_ROUTE_BANK.toDouble())*
                    sin(PI*fraction).pow(2)*cos(Math.toRadians(a.pitch)).coerceIn(0.0,1.0) else 0.0
            return TrafficContact(vessel.id,vessel.name,vessel.civilian,vessel.modelIndex,vessel.hull,
                point,a.yaw.toFloat(),a.pitch.toFloat(),leg.phase,leg.port.station,leg.port.label,vessel.operation,loadout=vessel.loadout,mineId=vessel.mine?.id,miningElapsed=if(leg.phase==TrafficPhase.MINING)t else 0.0,velocity=velocity,roll=bank.toFloat())
        }
    }
    private class Builder(start:TrafficPoint,initial:Attitude,private val turnRate:Double){
        val legs=mutableListOf<Leg>()
        var position=start;var attitude=initial
        fun hold(seconds:Double,phase:TrafficPhase,port:TrafficPort){
            legs.add(Leg(position,position,attitude,attitude,seconds,phase,port))
        }
        fun turn(direction:TrafficPoint,phase:TrafficPhase,port:TrafficPort){
            val next=orientation(direction,attitude.yaw)
            val yawDelta=abs(((next.yaw-attitude.yaw+540.0)%360.0)-180.0)
            val angle=max(yawDelta,abs(next.pitch-attitude.pitch))
            if(angle>.01)legs.add(Leg(position,position,attitude,next,max(1.0,1.5*angle/turnRate),phase,port))
            attitude=next
        }
        fun move(to:TrafficPoint,speed:Double,phase:TrafficPhase,port:TrafficPort,keepHeading:Boolean=false){
            val delta=to-position
            val distance=delta.length()
            if(distance<.001)return
            if(!keepHeading)turn(delta,phase,port)
            // Smoothstep has a 1.5x peak derivative; this factor keeps the
            // actual peak within the requested physical speed.
            legs.add(Leg(position,to,attitude,attitude,max(1.0,1.5*distance/speed),phase,port))
            position=to
        }
    }
    init{
        require(craft.map{it.id}.distinct().size==craft.size)
        val reserved=craft.flatMap{listOf(it.source.key,it.destination.key).distinct()}
        require(reserved.distinct().size==reserved.size)
    }
    private val trips=craft.mapIndexed{i,v->
        val start=v.source.berth(v.hull)
        val builder=Builder(start,orientation(v.source.inward),NpcFlight.turnRate(v.hull,v.loadout).coerceAtMost(32.0))
        // Distinct high-altitude cruise lanes over station structures.
        val altitude=cruiseAltitude+(laneBase+i)*850.0
        var waypointSeconds:Double?=null
        var miningExit:Double?=null
        var workEnd:Double?=null
        fun journey(from:TrafficPort,to:TrafficPort){
            builder.hold(if(v.civilian)30.0+i%4*7 else 22.0+i%3*6,TrafficPhase.SERVICE,from)
            // In an external dock the ship backs away without turning into
            // the pier. Internal bays are one-way, nose toward the exit.
            val departureGate=from.berth(v.hull).let{p->
                val outward=if(from.size.internal)from.inward else from.inward*(-1.0)
                p+outward*min(350.0,p.distance(from.departure)*.4)
            }
            builder.move(departureGate,55.0,TrafficPhase.DEPARTURE,from,true)
            builder.move(from.departure,160.0,TrafficPhase.DEPARTURE,from,true)
            builder.move(from.departure.altitude(altitude),v.cruiseSpeed,TrafficPhase.TRANSIT,to)
            if(from==v.source&&v.mine!=null){
                val site=v.mine
                val out=TrafficPoint(from.centre.x,0.0,from.centre.z).unit()
                val jumpPoint=(from.centre+out*22_000.0+TrafficPoint(-out.z,0.0,out.x)*(v.id%7*700.0)).altitude(altitude)
                if(miningJumpLane){
                    builder.move(jumpPoint,v.cruiseSpeed,TrafficPhase.TRANSIT,to)
                    waypointSeconds=builder.legs.sumOf{it.seconds}
                }
                val work=site.centre+TrafficPoint(0.0,site.radius+v.hull.length*.5+450.0,0.0)
                builder.move(work.altitude(altitude),v.cruiseSpeed,TrafficPhase.TRANSIT,to)
                builder.move(work,v.cruiseSpeed*.65,TrafficPhase.TRANSIT,to)
                builder.turn(site.centre-work,TrafficPhase.TRANSIT,to)
                builder.hold(if(v.modelIndex==4)90.0 else NpcMiningDroneOps.WINDOW,TrafficPhase.MINING,to)
                workEnd=builder.legs.sumOf{it.seconds}
                builder.move(work.altitude(altitude),v.cruiseSpeed,TrafficPhase.TRANSIT,to)
                if(miningJumpLane){
                    builder.move(jumpPoint,v.cruiseSpeed,TrafficPhase.TRANSIT,to)
                    miningExit=builder.legs.sumOf{it.seconds}
                }
            }
            // A peripheral outpost can support a real patrol without
            // inventing a second station: leave, inspect a distant waypoint,
            // and return to the same assigned berth.
            v.patrol?.let{point->
                builder.move(point.altitude(altitude),v.cruiseSpeed,TrafficPhase.TRANSIT,to)
                waypointSeconds=builder.legs.sumOf{it.seconds}
            }
            builder.move(to.approach.altitude(altitude),v.cruiseSpeed,TrafficPhase.TRANSIT,to)
            builder.move(to.approach,v.cruiseSpeed*.65,TrafficPhase.APPROACH,to)
            builder.turn(to.inward,TrafficPhase.APPROACH,to)
            val berth=to.berth(v.hull)
            val gate=berth-to.inward*min(350.0,berth.distance(to.approach)*.4)
            builder.move(gate,160.0,TrafficPhase.APPROACH,to,true)
            builder.move(berth,55.0,TrafficPhase.APPROACH,to,true)
        }
        journey(v.source,v.destination)
        if(v.source.key!=v.destination.key)journey(v.destination,v.source)
        val legs=builder.legs.toMutableList()
        // Round open-space corners without changing route clocks or port paths.
        // Scheduled mining/patrol waypoints must remain exact for jump logic.
        for(j in 1 until legs.lastIndex){
            val cornerTime=legs.take(j).sumOf{it.seconds}
            if(listOfNotNull(waypointSeconds,miningExit,workEnd).any{abs(it-cornerTime)<.001})continue
            val a=legs[j-1];val b=legs[j];val c=legs[j+1]
            if(listOf(a,b,c).any{it.phase!=TrafficPhase.TRANSIT||it.curve!=null}||b.from!=b.to)continue
            val inDir=b.from-a.from;val outDir=c.to-b.to
            if(inDir.length()<100.0||outDir.length()<100.0||inDir.unit().dot(outDir.unit())<-.90)continue
            val trim=minOf(inDir.length()*.18,outDir.length()*.18,v.cruiseSpeed*b.seconds/3.0)
            val entry=b.from-inDir.unit()*trim;val exit=b.to+outDir.unit()*trim
            legs[j-1]=a.copy(to=entry)
            legs[j]=b.copy(from=entry,to=exit,curve=b.from)
            legs[j+1]=c.copy(from=exit)
        }
        // At startup some ships are servicing, some moving through port
        // approaches, and others already in transit.
        val duration=legs.sumOf{it.seconds}
        val firstDeparture=legs.takeWhile{it.phase==TrafficPhase.SERVICE}.sumOf{it.seconds}
        val offset=if(!initialOffsets)0.0 else when(i%5){0->0.0;1->firstDeparture+5.0;2->duration*.22;3->duration*.46;else->duration*.73}
        Trip(v,legs,offset,waypointSeconds,miningExit,workEnd)
    }
    fun snapshot(seconds:Double):List<TrafficContact>{
        val time=if(seconds.isFinite())seconds.coerceAtLeast(0.0) else 0.0
        return trips.map{it.sample(time)}
    }
    fun sample(id:Int,seconds:Double):TrafficContact=trips.first{it.vessel.id==id}.sample(seconds)
    fun cycleSeconds(id:Int)=trips.first{it.vessel.id==id}.duration
    internal fun homeServiceClock(id:Int):Double{
        val trip=trips.first{it.vessel.id==id}
        return ((trip.duration-trip.offset)%trip.duration+1e-6)%trip.duration
    }
    /** Split a single-port corridor into departure and arrival at its jump waypoint. */
    internal fun waypointSeconds(id:Int)=requireNotNull(trips.first{it.vessel.id==id}.waypointSeconds)
    internal fun miningExitSeconds(id:Int)=requireNotNull(trips.first{it.vessel.id==id}.miningExit)
    internal fun miningWorkEnd(id:Int)=requireNotNull(trips.first{it.vessel.id==id}.workEnd)
    companion object{
        const val FIRST_ID=3000
        const val OWNER_FACTION=2
        private fun orientation(d:TrafficPoint,fallbackYaw:Double=0.0):Attitude{
            val yaw=if(hypot(d.x,d.z)>.001)atan2(d.x,d.z)*180.0/PI else fallbackYaw
            val pitch=atan2(d.y,hypot(d.x,d.z))*180.0/PI
            return Attitude(yaw,pitch)
        }
    }
}
