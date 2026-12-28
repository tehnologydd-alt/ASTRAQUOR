package com.astraquor.game.model

import kotlin.math.*

/** Staged fly-through in sector metres, never a circling target lock. */
internal class FighterPass {
    data class Leg(val goal:TrafficPoint,val forward:TrafficPoint,val right:TrafficPoint,val attacking:Boolean)
    private var axis:TrafficPoint?=null
    private var exit:TrafficPoint?=null
    private var turn:TrafficPoint?=null
    private var side=1.0
    private var linedUp=false
    fun reset(){axis=null;exit=null;turn=null;linedUp=false}
    fun leg(position:TrafficPoint,target:TrafficPoint,clearance:Double,withdraw:Double,lane:Int=0):Leg{
        val reach=maxOf(withdraw,clearance+1600.0)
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
            if(position.distance(entry)<180.0||(position-target).dot(forward)>-850.0)linedUp=true
            else return Leg(entry,forward,right,true)
        }
        if(exit==null&&(position-target).dot(forward)>=0.0)exit=aim
        val escape=exit
        if(escape!=null){
            if(turn==null&&position.distance(escape)<180.0)turn=escape+right*maxOf(1100.0,clearance)
            val pivot=turn
            if(pivot!=null&&position.distance(pivot)<180.0){reset();return leg(position,target,clearance,withdraw,lane)}
            return Leg(pivot?:escape,forward,right,false)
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
    private data class Craft(val pass:FighterPass,var position:TrafficPoint,var velocity:TrafficPoint)
    private val flights=mutableMapOf<Int,Craft>()
    private var sector=""
    fun reset(){flights.clear();sector=""}
    fun contacts(raw:List<TrafficContact>)=raw.map{c->
        val f=flights[c.id]?:return@map c
        val v=f.velocity
        c.copy(position=f.position,velocity=v,
            yaw=if(v.length()>1.0)Math.toDegrees(atan2(v.x,v.z)).toFloat() else c.yaw,
            pitch=if(v.length()>1.0)Math.toDegrees(atan2(v.y,hypot(v.x,v.z))).toFloat() else c.pitch)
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
                val leader=flights.getOrPut(lead.id){Craft(FighterPass(),lead.position,lead.velocity)}
                val leg=leader.pass.leg(leader.position,player,1200.0,4800.0,index+group)
                for((slot,c) in pair.withIndex()){
                    val f=flights.getOrPut(c.id){Craft(FighterPass(),c.position,c.velocity)}
                    val goal=leg.goal+leg.right*(slot*360.0)-leg.forward*(slot*450.0)
                    val delta=goal-f.position
                    val speed=c.loadout!!.cruiseSpeed.toDouble()
                    val move=delta.unit()*minOf(delta.length(),speed*dt)
                    f.position+=move
                    f.velocity=move*(1.0/dt)
                }
            }
        }
    }
}
