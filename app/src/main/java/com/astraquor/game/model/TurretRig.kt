package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.VektarFleet
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Local mount coordinates shared by simulation and rendering. Angles in degrees. */
class TurretRig(private val mounts:List<VektarFleet.Hardpoint> = ArkonM7.flightHull.hardpoints){
    data class Aim(val yaw:Float=0f,val pitch:Float=0f,val aligned:Boolean=false)
    data class Muzzle(val x:Float,val y:Float,val z:Float)
    private var angles=List(mounts.size){Aim()}
    val snapshot get()=angles
    var targetId:Int?=null
        private set
    private var next=0
    fun reset(){angles=List(mounts.size){Aim()};targetId=null;next=0}
    fun advance(target:Int?,local:Vector3?,seconds:Float){
        targetId=target
        val dt=seconds.coerceIn(0f,.1f)
        angles=mounts.mapIndexed{i,m->
            val old=angles[i]
            val delta=local?.cpy()?.sub(m.x,m.y+PIVOT,m.z)
            val desiredYaw=if(delta==null)0f else atan2(delta.x,delta.z)*RAD
            val rawPitch=if(delta==null)0f else atan2(delta.y,sqrt(delta.x*delta.x+delta.z*delta.z))*RAD
            val desiredPitch=rawPitch.coerceIn(MIN_PITCH,MAX_PITCH)
            val yaw=wrap(old.yaw+wrap(desiredYaw-old.yaw).coerceIn(-90f*dt,90f*dt))
            val pitch=old.pitch+(desiredPitch-old.pitch).coerceIn(-65f*dt,65f*dt)
            Aim(yaw,pitch,delta!=null&&rawPitch in MIN_PITCH..MAX_PITCH&&
                abs(wrap(desiredYaw-yaw))<=3f&&abs(rawPitch-pitch)<=3f)
        }
    }
    fun alignedFor(id:Int)=targetId==id&&angles.any{it.aligned}
    /** Round-robin among aligned mounts. Shot origins are the two muzzle tips. */
    fun shot(id:Int):List<Muzzle>{
        if(targetId!=id||mounts.isEmpty())return emptyList()
        for(k in mounts.indices){
            val i=(next+k)%mounts.size
            if(!angles[i].aligned)continue
            next=(i+1)%mounts.size
            val m=mounts[i];val a=angles[i]
            return listOf(-1f,1f).map{side->
                val pos=Vector3(side*.41f*m.radius,0f,2.33f*m.radius)
                    .rotate(Vector3.X,-a.pitch).rotate(Vector3.Y,a.yaw)
                    .add(m.x,m.y+PIVOT,m.z)
                Muzzle(pos.x,pos.y,pos.z)
            }
        }
        return emptyList()
    }
    companion object{
        const val PIVOT=.12f
        const val MIN_PITCH=-12f
        const val MAX_PITCH=80f
        private const val RAD=57.29578f
        fun wrap(a:Float)=((a+180f)%360f+360f)%360f-180f
    }
}
