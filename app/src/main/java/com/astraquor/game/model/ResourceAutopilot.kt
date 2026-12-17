package com.astraquor.game.model

import kotlin.math.*

/** Local route controller. Commands the same engine/steering inputs as the player. */
class ResourceAutopilot{
    enum class Phase(val label:String){
        OFF("ВЫКЛ"),TURN("РАЗВОРОТ"),CRUISE("СБЛИЖЕНИЕ"),BRAKE("ТОРМОЖЕНИЕ"),ARRIVED("ЗОНА ДОБЫЧИ"),BLOCKED("ПРЕПЯТСТВИЕ"),CANCELLED("ОТКЛЮЧЁН")
    }
    var phase=Phase.OFF
        private set
    private var sector=""
    private var id=-1
    private var obstruction=""
    val active get()=phase==Phase.TURN||phase==Phase.CRUISE||phase==Phase.BRAKE
    val status get()=if(phase==Phase.BLOCKED&&obstruction.isNotEmpty())"СТОП · "+obstruction else phase.label
    fun start(sector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion,battle:Boolean,alive:Boolean):Boolean{
        if(battle||!alive||deposit==null||deposit.depleted)return false
        this.sector=sector;id=deposit.id;obstruction=""
        motion.stop()
        phase=if(deposit.readyForDrones(pose)&&pose.speed==0)Phase.ARRIVED else Phase.TURN
        return true
    }
    fun cancel(motion:FlightMotion){if(active){motion.stop();phase=Phase.CANCELLED}else if(phase!=Phase.OFF)reset(motion)}
    fun validateArrival(currentSector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion){
        if(phase==Phase.ARRIVED&&(currentSector!=sector||deposit==null||deposit.id!=id||!deposit.readyForDrones(pose)))reset(motion)
    }
    fun reset(motion:FlightMotion){if(active)motion.stop();phase=Phase.OFF;id=-1;sector="";obstruction=""}
    fun block(motion:FlightMotion,name:String){if(active){motion.stop();phase=Phase.BLOCKED;obstruction=name}}
    fun command(currentSector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion,rocks:List<Deposit>,battle:Boolean,alive:Boolean){
        if(!active)return
        if(battle||!alive||currentSector!=sector||deposit==null||deposit.id!=id||deposit.depleted){cancel(motion);return}
        val d=deposit.bearing(pose)
        val goal=(deposit.safetyRadius+500f).toDouble()
        if(d.distance<deposit.safetyRadius-1){block(motion,deposit.name);return}
        if(d.distance<=goal+8){
            motion.stop()
            phase=if(deposit.readyForDrones(pose)&&pose.speed==0)Phase.ARRIVED else Phase.BRAKE
            return
        }
        // Reject a straight approach that would cross any other asteroid's
        // protective sphere. The physical swept collision guard is independent.
        val f=(1-goal/d.distance).coerceIn(0.0,1.0)
        val end=pose.copy(x=pose.x+(deposit.x-pose.x)*f,y=pose.y+(deposit.y-pose.y)*f,z=pose.z+(deposit.z-pose.z)*f)
        val hit=AsteroidApproach.firstIntersection(pose,end,rocks.filter{it.id!=deposit.id})
        if(hit!=null){block(motion,hit.deposit.name);return}
        val p=motion.profile
        val yaw=d.yaw;val pitch=d.pitch
        val alignment=acos((cos(yaw*PI/180)*cos(pitch*PI/180)).coerceIn(-1.0,1.0))*180/PI
        // Stop before turning sharply; steer using local axes, not world Euler angles.
        if(alignment>10||pose.speed< -1){
            motion.stop()
            phase=Phase.TURN
        }
        motion.rollInput=0f
        motion.yawInput=(-yaw*1.6f/p.yaw.coerceAtLeast(.1f)).coerceIn(-1f,1f)
        motion.pitchInput=if(abs(yaw)>100f&&abs(pitch)<65f)0f else (pitch*1.6f/p.pitch.coerceAtLeast(.1f)).coerceIn(-1f,1f)
        if(alignment>10||pose.speed< -1)return
        val remaining=d.distance-goal
        // Use ordinary deceleration (not emergency braking) for conservative
        // speed planning. Allow extra distance for tick latency and rounding.
        val desired=min(p.forward.toDouble(),sqrt(2*p.acceleration.coerceAtLeast(1f)*max(0.0,remaining-5))*0.72)
        val percent=(desired/p.forward.coerceAtLeast(1f)*100).toInt().coerceIn(1,100)
        motion.thrust=percent
        phase=if(percent<85||pose.speed>desired+2)Phase.BRAKE else Phase.CRUISE
    }
}
