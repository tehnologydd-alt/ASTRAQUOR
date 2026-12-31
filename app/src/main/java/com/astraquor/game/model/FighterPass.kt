package com.astraquor.game.model

import kotlin.math.*

/** A single world-space heading convention for map, ship model and flight. */
internal object NpcFlight {
    val ZERO=TrafficPoint(0.0,0.0,0.0)
    fun yaw(v:TrafficPoint,fallback:Float=0f):Float =
        if(hypot(v.x,v.z)>.001) Math.toDegrees(atan2(v.x,v.z)).toFloat() else fallback
    fun pitch(v:TrafficPoint,fallback:Float=0f):Float =
        if(v.length()>.001) Math.toDegrees(atan2(v.y,hypot(v.x,v.z))).toFloat() else fallback

    /** Positive traffic yaw turns toward +X, opposite the M7 heading sign.
     * Bank around the local +Z nose, with the same limit as M7 autopilot. */
    fun bank(previous:Float,oldYaw:Float,newYaw:Float,pitch:Float,dt:Double):Float {
        if(dt<=0.0)return previous
        val rate=FlightAttitude.wrap(newYaw-oldYaw)/dt
        val target=(-rate*1.4).coerceIn(-FlightAttitude.MAX_ROUTE_BANK.toDouble(),FlightAttitude.MAX_ROUTE_BANK.toDouble())*
            cos(Math.toRadians(pitch.toDouble())).coerceIn(0.0,1.0)
        val delta=(target-previous)*(1.0-exp(-3.0*dt))
        return (previous+delta.coerceIn(-55.0*dt,55.0*dt)).toFloat()
    }

    fun turnRate(hull:TrafficHull,fit:NpcLoadout?):Double =
        FleetMobility.forLength(hull.length).turn.toDouble()*(fit?.turnFactor?.toDouble()?:1.0).coerceIn(.65,1.5)

    fun forward(yaw:Float,pitch:Float):TrafficPoint {
        val y=Math.toRadians(yaw.toDouble());val p=Math.toRadians(pitch.toDouble())
        return TrafficPoint(sin(y)*cos(p),sin(p),cos(y)*cos(p))
    }

    /** At rest keep the nose, rather than snapping to the next waypoint. */
    fun steer(previous:TrafficPoint,yaw:Float,pitch:Float,desired:TrafficPoint,speed:Double,rate:Double,dt:Double):TrafficPoint =
        velocity(if(previous.length()>.001)previous else forward(yaw,pitch),desired,speed,rate,dt)

    /** Slow down near precise rally/stop points while actively steering. */
    fun arrival(previous:TrafficPoint,yaw:Float,pitch:Float,desired:TrafficPoint,speed:Double,rate:Double,dt:Double):TrafficPoint {
        val distance=desired.length()
        if(distance<.001||dt<=0.0)return ZERO
        val direction=steer(previous,yaw,pitch,desired,1.0,rate,dt)
        val alignment=direction.dot(desired.unit()).coerceIn(0.0,1.0)
        val cap=minOf(speed,distance/dt,maxOf(1.0,distance*rate*.015))
        return direction*(cap*alignment).coerceAtLeast(.01)
    }

    /** Steer the actual velocity, not just the rendered hull. No waypoint snap. */
    fun velocity(previous:TrafficPoint,desired:TrafficPoint,speed:Double,rate:Double,dt:Double):TrafficPoint {
        if(speed<=0.0||dt<=0.0)return ZERO
        if(desired.length()<.001)return previous.unit()*speed
        val goal=desired.unit()
        if(previous.length()<.001)return goal*speed
        val forward=previous.unit()
        val dot=forward.dot(goal).coerceIn(-1.0,1.0)
        val angle=acos(dot)
        val step=Math.toRadians(rate.coerceAtLeast(1.0))*dt
        if(angle<=step)return goal*speed
        val tangent=(goal-forward*dot).let{if(it.length()>.00001)it.unit() else {
            val right=TrafficPoint(forward.z,0.0,-forward.x)
            if(right.length()>.00001)right.unit() else TrafficPoint(1.0,0.0,0.0)
        }}
        return (forward*cos(step)+tangent*sin(step)).unit()*speed
    }
}

internal fun TrafficContact.withTravelHeading()=copy(yaw=NpcFlight.yaw(velocity,yaw),pitch=NpcFlight.pitch(velocity,pitch))
internal fun TrafficContact.withFlightVelocity(v:TrafficPoint,dt:Double):TrafficContact {
    val y=NpcFlight.yaw(v,yaw);val p=NpcFlight.pitch(v,pitch)
    return copy(velocity=v,yaw=y,pitch=p,roll=NpcFlight.bank(roll,yaw,y,p,dt))
}

/** Fly past the target, then follow a wide continuous U-turn in sector space. */
internal class FighterPass {
    data class Leg(val goal:TrafficPoint,val forward:TrafficPoint,val right:TrafficPoint,val attacking:Boolean)
    private var axis:TrafficPoint?=null
    private var exit:TrafficPoint?=null
    private var turn:TrafficPoint?=null
    private var radius=0.0
    private var arcProgress=0.0
    private var side=1.0
    private var linedUp=false
    fun reset(){axis=null;exit=null;turn=null;linedUp=false;arcProgress=0.0}
    fun leg(position:TrafficPoint,target:TrafficPoint,clearance:Double,withdraw:Double,lane:Int=0):Leg{
        val reach=maxOf(withdraw+1400.0,clearance+2400.0,6500.0)
        if(axis==null){
            axis=(target-position).unit()
            side=if(lane%2==0)1.0 else -1.0
        }
        val forward=axis!!
        val right=TrafficPoint(forward.z,0.0,-forward.x).let{if(it.length()<.01)TrafficPoint(1.0,0.0,0.0) else it.unit()}*side
        val offset=right*clearance
        val aim=target+forward*reach+offset
        if(!linedUp){
            val entry=target-forward*maxOf(1800.0,clearance*1.6)+offset
            if(position.distance(entry)<650.0||(position-target).dot(forward)>-1800.0)linedUp=true
            else return Leg(entry,forward,right,true)
        }
        if(exit==null&&(position-target).dot(forward)>=0.0)exit=aim
        val escape=exit
        if(escape!=null){
            // Start turning before the outbound waypoint; never stop on its coordinates.
            if(turn==null&&(escape-position).dot(forward)<=900.0){
                radius=maxOf(2400.0,clearance*1.5)
                turn=position+right*radius
                arcProgress=0.0
            }
            val centre=turn
            if(centre!=null){
                val radial=position-centre
                val angle=atan2(radial.dot(forward),-radial.dot(right))
                arcProgress=maxOf(arcProgress,if(angle>=0.0)angle else if(arcProgress>PI*.5)PI else 0.0)
                if(arcProgress>=PI-.24){reset();return leg(position,target,clearance,withdraw,lane)}
                val next=(arcProgress+.48).coerceAtMost(PI+.12)
                val goal=centre-right*(cos(next)*radius)+forward*(sin(next)*radius)
                val tangent=(right*sin(next)+forward*cos(next)).unit()
                val wingRight=TrafficPoint(tangent.z,0.0,-tangent.x).unit()*side
                return Leg(goal,tangent,wingRight,false)
            }
            return Leg(escape,forward,right,false)
        }
        return Leg(aim,forward,right,true)
    }
}

internal fun fighterPairTarget(index:Int,targetCount:Int):Int=if(targetCount<=0)0 else (index/2)%targetCount

internal fun fighterPatrolPoint(angle:Double,index:Int):TrafficPoint {
    val a=angle-(index/2)*.044
    val radius=10000.0+if(index%2==0)-160.0 else 160.0
    return TrafficPoint(cos(a)*radius,450.0+(index/2)*70.0,sin(a)*radius)
}

internal fun fighterEngineGain(distance:Float):Float {
    val ratio=distance.coerceAtLeast(0f)/2200f
    return 1f/(1f+ratio*ratio)
}

/** Runtime flight positions for scripted enemy aircraft; the campaign still
 * owns health, weapons, reward and persistent encounter state. */
internal class NpcFighterSorties {
    private data class Craft(val pass:FighterPass,var position:TrafficPoint,var velocity:TrafficPoint,var yaw:Float,var pitch:Float,var roll:Float)
    private val flights=mutableMapOf<Int,Craft>()
    private var sector=""
    fun reset(){flights.clear();sector=""}
    fun contacts(raw:List<TrafficContact>)=raw.map{c->
        val f=flights[c.id]?:return@map c
        val v=f.velocity
        c.copy(position=f.position,velocity=v,yaw=f.yaw,pitch=f.pitch,roll=f.roll)
    }
    fun advance(name:String,raw:List<TrafficContact>,player:TrafficPoint,seconds:Double,hostile:(Int)->Boolean){
        if(sector!=name){reset();sector=name}
        val active=raw.filter{!it.civilian&&it.modelIndex<=1&&it.hullFraction>0f&&hostile(it.id)&&it.loadout!=null}.sortedBy{it.id}
        flights.keys.retainAll(active.map{it.id}.toSet())
        val dt=seconds.coerceIn(0.0,.1)
        if(dt<=0)return
        for((group,wing) in active.groupBy{it.id/1000}){
            for((index,pair) in wing.chunked(2).withIndex()){
                val lead=pair.first()
                val leader=flights.getOrPut(lead.id){Craft(FighterPass(),lead.position,lead.velocity,lead.yaw,lead.pitch,lead.roll)}
                val leg=leader.pass.leg(leader.position,player,1200.0,4800.0,index+group)
                for((slot,c) in pair.withIndex()){
                    val f=flights.getOrPut(c.id){Craft(FighterPass(),c.position,c.velocity,c.yaw,c.pitch,c.roll)}
                    val goal=leg.goal+leg.right*(slot*360.0)-leg.forward*(slot*450.0)
                    val delta=goal-f.position
                    val speed=c.loadout!!.cruiseSpeed.toDouble()
                    f.velocity=NpcFlight.steer(f.velocity,f.yaw,f.pitch,delta,speed,NpcFlight.turnRate(c.hull,c.loadout),dt)
                    val y=NpcFlight.yaw(f.velocity,f.yaw);val p=NpcFlight.pitch(f.velocity,f.pitch)
                    f.roll=NpcFlight.bank(f.roll,f.yaw,y,p,dt);f.yaw=y;f.pitch=p
                    f.position+=f.velocity*dt
                }
            }
        }
    }
}
