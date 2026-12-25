package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** A live rendezvous, never a fixed bookmark or a teleport. The target is
 * resolved each tick by its persistent traffic ID. This is an approach to
 * the vessel; it ends after arrival and does not automatically dock. */
class ShipApproachPilot{
    enum class Phase(val label:String){OFF(""),TURN("РАЗВОРОТ"),APPROACH("СБЛИЖЕНИЕ"),BRAKE("ТОРМОЖЕНИЕ"),ARRIVED("ПРИБЫТИЕ"),AT_STATION("КОНТАКТ У СТАНЦИИ"),BLOCKED("ПРЕПЯТСТВИЕ"),LOST("КОНТАКТ ПОТЕРЯН")}
    var phase=Phase.OFF
        private set
    var targetId:Int?=null
        private set
    var targetName=""
        private set
    var targetPoint:TrafficPoint?=null
        private set
    private var obstruction=""
    private var atStation=false
    val active get()=phase==Phase.TURN||phase==Phase.APPROACH||phase==Phase.BRAKE
    val status get()=if(phase==Phase.BLOCKED&&obstruction.isNotEmpty())"СТОП · "+obstruction else phase.label
    companion object{
        const val UNKNOWN_NAME="Неопознанный контакт"
        // The map detects signatures throughout the sector; scanner range
        // determines identification only, never whether a signature is a route.
        fun displayName(contact:TrafficContact,pose:FlightMotion.Pose,scannerRange:Double)=
            if(contact.distance(pose)<=scannerRange)contact.name else UNKNOWN_NAME
        /** Conservative centre-to-centre separation, including the M7 hull. */
        fun standOff(hull:TrafficHull):Double{
            val targetRadius=sqrt(hull.length.toDouble()*hull.length+hull.width*hull.width+hull.height*hull.height)*.5
            return maxOf(1500.0,ArkonM7.LENGTH*.5+targetRadius+600.0)
        }
    }
    fun start(contact:TrafficContact,motion:FlightMotion,scannerRange:Double){
        targetId=contact.id;targetName=displayName(contact,motion.pose(),scannerRange);targetPoint=contact.position
        phase=Phase.TURN;obstruction="";atStation=false;motion.stop()
    }
    fun cancel(motion:FlightMotion){
        if(active)motion.stop()
        targetId=null;targetName="";targetPoint=null;phase=Phase.OFF;obstruction="";atStation=false
    }
    fun block(motion:FlightMotion,name:String){if(active){motion.stop();phase=Phase.BLOCKED;obstruction=name}}
    fun command(contact:TrafficContact?,pose:FlightMotion.Pose,motion:FlightMotion,profile:FlightProfile,scannerRange:Double,rocks:List<Deposit>,stations:List<AltairSystem.Body> = AltairSystem.stations,follow:Boolean=false){
        if(!active)return
        val own=TrafficPoint(pose.x,pose.y,pose.z)
        if(contact==null||contact.id!=targetId||contact.hullFraction<=0f){
            motion.stop();phase=Phase.LOST;targetPoint=null;return
        }
        targetPoint=contact.position;targetName=displayName(contact,pose,scannerRange)
        // If NPC enters a port, stop on the exterior instead of following
        // through the station's corridor or stealing its reserved berth.
        val station=stations.firstOrNull{b->
            contact.position.distance(TrafficPoint(b.x,b.y,b.z))<=b.radius+900.0
        }
        val byStation=station!=null
        val goal=if(station!=null){
            val centre=TrafficPoint(station.x,station.y,station.z)
            centre+(own-centre).unit()*(station.radius+1400.0)
        }else contact.position
        val safe=if(byStation)100.0 else standOff(contact.hull)
        val delta=goal-own
        val actualDistance=delta.length()
        val remaining=(actualDistance-safe).coerceAtLeast(0.0)
        val nearStation=station!=null&&station.distance(pose)<=station.radius+1500.0
        val moving=follow&&!byStation&&contact.velocity.length()>1.0
        if(!moving&&((phase==Phase.BRAKE&&atStation==byStation)||nearStation||remaining<=35.0)){
            atStation=byStation;motion.stop();phase=Phase.BRAKE
            if(pose.speed==0)phase=if(atStation)Phase.AT_STATION else Phase.ARRIVED
            return
        }
        val forward=Vector3(0f,0f,1f);pose.rotation().transform(forward)
        val unit=delta.unit()
        val alignment=acos((forward.x*unit.x+forward.y*unit.y+forward.z*unit.z).coerceIn(-1.0,1.0))*180.0/PI
        val end=own+unit*remaining
        val candidate=pose.copy(x=end.x,y=end.y,z=end.z)
        val asteroid=AsteroidApproach.firstIntersection(pose,candidate,rocks)
        if(asteroid!=null){block(motion,asteroid.deposit.name);return}
        if(alignment>12.0||pose.speed<0||pose.speed>profile.forward*1.02f){
            motion.stop();phase=Phase.TURN
            if(pose.speed>profile.forward*1.02f)return
        }
        val steer=FlightAttitude.routeControls(pose,goal.x,goal.y,goal.z,profile)
        motion.yawInput=steer.yaw;motion.pitchInput=steer.pitch;motion.rollInput=steer.roll
        if(alignment>12.0||pose.speed<0)return
        val targetSpeed=if(moving)max(0.0,contact.velocity.x*unit.x+contact.velocity.y*unit.y+contact.velocity.z*unit.z) else 0.0
        val desired=min(profile.forward.toDouble(),targetSpeed+sqrt(2.0*profile.acceleration.coerceAtLeast(1f)*max(0.0,remaining-30.0))*.70)
        motion.thrust=(100.0*desired/profile.forward.coerceAtLeast(1f)).toInt().coerceIn(1,100)
        phase=Phase.APPROACH
    }
}
