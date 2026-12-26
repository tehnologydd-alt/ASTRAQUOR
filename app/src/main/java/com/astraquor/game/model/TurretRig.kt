package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.VektarFleet
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Game-local mount articulation, independent target locks and recharge timers. */
class TurretRig(private val mounts:List<VektarFleet.Hardpoint> = ArkonM7.flightHull.hardpoints){
    data class Aim(val yaw:Float=0f,val pitch:Float=0f,val aligned:Boolean=false,
        val targetId:Int?=null,val recoil:Float=0f)
    data class Muzzle(val x:Float,val y:Float,val z:Float)
    data class Candidate(val id:Int,val local:Vector3,val distance:Float)
    data class Shot(val slot:Int,val targetId:Int,val type:TurretType,val muzzles:List<Muzzle>)
    var loadout:List<TurretType?> = WeaponLayout.defaults
        private set
    var lastFired:TurretType?=null
        private set
    private var angles=List(mounts.size){Aim()}
    private val recharge=FloatArray(mounts.size)
    val snapshot get()=angles
    val cooldowns get()=recharge.toList()
    var trackingBonus=0
    var reloadBonus=0
    var rangeBonus=0
    var efficiencyBonus=0
    var targetId:Int?=null
        private set
    private var next=0
    fun configure(types:List<TurretType?>){
        val updated=mounts.indices.map{i->types.getOrNull(i)?.takeIf{WeaponLayout.compatible(i,it)}}
        angles=angles.mapIndexed{i,a->if(loadout.getOrNull(i)==updated[i])a else {recharge[i]=0f;Aim()}}
        loadout=updated
    }
    fun reset(){angles=List(mounts.size){Aim()};recharge.fill(0f);targetId=null;next=0;lastFired=null}
    private fun delta(m:VektarFleet.Hardpoint,c:Candidate)=c.local.cpy().sub(m.x,m.y+PIVOT,m.z)
    private fun elevation(d:Vector3)=atan2(d.y,sqrt(d.x*d.x+d.z*d.z))*RAD
    fun advance(target:Int?,local:Vector3?,seconds:Float){
        advanceAssigned(if(target!=null&&local!=null)listOf(Candidate(target,local,0f)) else emptyList(),target,seconds)
    }
    fun advanceAssigned(candidates:List<Candidate>,focus:Int?,seconds:Float){
        targetId=focus
        val dt=seconds.coerceIn(0f,.1f)
        for(i in recharge.indices)recharge[i]=(recharge[i]-dt).coerceAtLeast(0f)
        angles=mounts.mapIndexed{i,m->
            val old=angles[i]
            val type=loadout.getOrNull(i)?:return@mapIndexed Aim()
            val allowed=candidates.filter{(focus==null||it.id==focus)&&it.distance<=type.range*(1f+rangeBonus/100f)&&elevation(delta(m,it)) in MIN_PITCH..MAX_PITCH}
            val chosen=if(allowed.isEmpty())null else allowed[i%allowed.size]
            val d=chosen?.let{delta(m,it)}
            val desiredYaw=if(d==null)0f else atan2(d.x,d.z)*RAD
            val rawPitch=if(d==null)0f else elevation(d)
            val desiredPitch=rawPitch.coerceIn(MIN_PITCH,MAX_PITCH)
            val yaw=wrap(old.yaw+wrap(desiredYaw-old.yaw).coerceIn(-type.slew*dt*(1f+trackingBonus/100f),type.slew*dt*(1f+trackingBonus/100f)))
            val pitch=old.pitch+(desiredPitch-old.pitch).coerceIn(-65f*dt*(1f+trackingBonus/100f),65f*dt*(1f+trackingBonus/100f))
            Aim(yaw,pitch,d!=null&&abs(wrap(desiredYaw-yaw))<=3f&&abs(rawPitch-pitch)<=3f,
                chosen?.id,(old.recoil-dt*1.8f).coerceAtLeast(0f))
        }
    }
    fun alignedFor(id:Int)=angles.any{it.targetId==id&&it.aligned}
    fun canFire(slot:Int,id:Int,distance:Float,energy:Int):Boolean{
        val type=loadout.getOrNull(slot)?:return false
        val a=angles[slot]
        return a.targetId==id&&a.aligned&&recharge[slot]<=0f&&distance<=type.range*(1f+rangeBonus/100f)&&energy>=(type.energy*(100-efficiencyBonus)/100).coerceAtLeast(1)
    }
    fun canFireAt(id:Int,distance:Float,energy:Int)=mounts.indices.any{canFire(it,id,distance,energy)}
    fun fireSlot(slot:Int,id:Int,distance:Float,energy:Int):Shot?{
        if(!canFire(slot,id,distance,energy))return null
        val type=loadout[slot]?:return null
        val m=mounts[slot];val a=angles[slot]
        val tips=type.tips.map{(x,z)->
            val pos=Vector3(x*m.radius,0f,z*m.radius)
                .rotate(Vector3.X,-a.pitch).rotate(Vector3.Y,a.yaw)
                .add(m.x,m.y+PIVOT,m.z)
            Muzzle(pos.x,pos.y,pos.z)
        }
        recharge[slot]=type.interval/(1f+reloadBonus/100f)
        val kick=when(type.family){WeaponFamily.KINETIC->.20f;WeaponFamily.IMPULSE->.075f;else->0f}
        angles=angles.mapIndexed{i,old->if(i==slot)old.copy(recoil=kick) else old}
        lastFired=type
        return Shot(slot,id,type,tips)
    }
    fun fireAt(id:Int,distance:Float,energy:Int):Shot?{
        for(k in mounts.indices){
            val i=(next+k)%mounts.size
            val shot=fireSlot(i,id,distance,energy)?:continue
            next=(i+1)%mounts.size
            return shot
        }
        return null
    }
    fun shot(id:Int,distance:Float=0f,energy:Int=Int.MAX_VALUE)=fireAt(id,distance,energy)?.muzzles?:emptyList()
    companion object{
        const val PIVOT=.12f
        const val MIN_PITCH=-12f
        const val MAX_PITCH=80f
        private const val RAD=57.29578f
        fun wrap(a:Float)=((a+180f)%360f+360f)%360f-180f
    }
}
