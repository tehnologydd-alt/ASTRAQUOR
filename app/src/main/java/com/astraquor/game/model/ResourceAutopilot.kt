package com.astraquor.game.model

import kotlin.math.*

/** Local route controller. Commands the same engine/steering inputs as the player. */
class ResourceAutopilot{
    enum class Phase(val label:String){
        OFF("ВЫКЛ"),TURN("РАЗВОРОТ"),CRUISE("СБЛИЖЕНИЕ"),FAST("КРУИЗ"),EXIT_CRUISE("ВЫХОД ИЗ КРУИЗА"),BRAKE("ТОРМОЖЕНИЕ"),ARRIVED("ЗОНА ДОБЫЧИ"),BLOCKED("ПРЕПЯТСТВИЕ"),CANCELLED("ОТКЛЮЧЁН")
    }
    var phase=Phase.OFF
        private set
    private var sector=""
    private var id=-1
    private var obstruction=""
    var cruising=false
        private set
    val active get()=phase==Phase.TURN||phase==Phase.CRUISE||phase==Phase.FAST||phase==Phase.EXIT_CRUISE||phase==Phase.BRAKE
    val status get()=if(phase==Phase.BLOCKED&&obstruction.isNotEmpty())"СТОП · "+obstruction else phase.label
    fun start(sector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion,battle:Boolean,alive:Boolean):Boolean{
        if(battle||!alive||deposit==null||deposit.depleted)return false
        this.sector=sector;id=deposit.id;obstruction="";cruising=false
        motion.stop()
        phase=if(deposit.readyForDrones(pose)&&pose.speed==0)Phase.ARRIVED else Phase.TURN
        return true
    }
    fun cancel(motion:FlightMotion){cruising=false;if(active){motion.stop();phase=Phase.CANCELLED}else if(phase!=Phase.OFF)reset(motion)}
    fun validateArrival(currentSector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion){
        if(phase==Phase.ARRIVED&&(currentSector!=sector||deposit==null||deposit.id!=id||!deposit.readyForDrones(pose)))reset(motion)
    }
    fun reset(motion:FlightMotion){if(active)motion.stop();phase=Phase.OFF;id=-1;sector="";obstruction="";cruising=false}
    fun block(motion:FlightMotion,name:String){cruising=false;if(active){motion.stop();phase=Phase.BLOCKED;obstruction=name}}
    fun command(currentSector:String,deposit:Deposit?,pose:FlightMotion.Pose,motion:FlightMotion,rocks:List<Deposit>,battle:Boolean,alive:Boolean,baseProfile:FlightProfile=motion.profile,cruiseAllowed:Boolean=false){
        if(!active)return
        motion.profile=CruiseDrive.exitProfile(baseProfile,pose.speed)
        if(battle||!alive||currentSector!=sector||deposit==null||deposit.id!=id||deposit.depleted){cancel(motion);return}
        val d=deposit.bearing(pose)
        val goal=(deposit.safetyRadius+500f).toDouble()
        if(d.distance<deposit.safetyRadius-1){block(motion,deposit.name);return}
        if(d.distance<=goal+8){
            cruising=false;motion.stop()
            phase=if(deposit.readyForDrones(pose)&&pose.speed==0)Phase.ARRIVED else Phase.BRAKE
            return
        }
        // Reject a straight approach that would cross any other asteroid's
        // protective sphere. The physical swept collision guard is independent.
        val f=(1-goal/d.distance).coerceIn(0.0,1.0)
        val end=pose.copy(x=pose.x+(deposit.x-pose.x)*f,y=pose.y+(deposit.y-pose.y)*f,z=pose.z+(deposit.z-pose.z)*f)
        val hit=AsteroidApproach.firstIntersection(pose,end,rocks.filter{it.id!=deposit.id})
        if(hit!=null){block(motion,hit.deposit.name);return}
        val p=baseProfile
        val yaw=d.yaw;val pitch=d.pitch
        val alignment=acos((cos(yaw*PI/180)*cos(pitch*PI/180)).coerceIn(-1.0,1.0))*180/PI
        val remaining=d.distance-goal
        val fast=pose.speed>p.forward*1.02f
        // Cruise is engaged only on a long clear route with the nose aligned.
        if(cruising&&(!cruiseAllowed||remaining<=CruiseDrive.EXIT_DISTANCE||alignment>8.0))cruising=false
        if(!cruising&&cruiseAllowed&&remaining>=CruiseDrive.MIN_DISTANCE&&alignment<=2.0&&pose.speed>=0&&!fast)cruising=true
        if(alignment>10||pose.speed< -1||(fast&&alignment>8)){
            cruising=false
            motion.stop()
            phase=Phase.TURN
            // Do not swing the carrier while still carrying cruise velocity.
            if(fast)return
        }
        // The carrier turns and banks as one physical hull. Sector-relative
        // steering compensates for its existing pitch and roll, then returns
        // the bank smoothly to zero as the course error disappears.
        val steering=FlightAttitude.routeControls(pose,deposit.x,deposit.y,deposit.z,p)
        motion.yawInput=steering.yaw
        motion.pitchInput=steering.pitch
        motion.rollInput=steering.roll
        if(alignment>10||pose.speed< -1)return
        if(cruising){
            val boost=CruiseDrive.boostProfile(p)
            motion.profile=boost
            val desired=CruiseDrive.cruiseSpeed(p,remaining)
            motion.thrust=(desired/boost.forward.coerceAtLeast(1f)*100).toInt().coerceIn(1,100)
            phase=if(pose.speed>desired+5||remaining<CruiseDrive.EXIT_DISTANCE+3000)Phase.EXIT_CRUISE else Phase.FAST
            return
        }
        // Ordinary approach stays identical; high-speed exit preserves
        // the boosted deceleration until velocity returns to normal.
        val desired=min(p.forward.toDouble(),sqrt(2*p.acceleration.coerceAtLeast(1f)*max(0.0,remaining-5))*0.72)
        val percent=(desired/p.forward.coerceAtLeast(1f)*100).toInt().coerceIn(1,100)
        motion.thrust=percent
        phase=if(fast)Phase.EXIT_CRUISE else if(percent<85||pose.speed>desired+2)Phase.BRAKE else Phase.CRUISE
    }
}

