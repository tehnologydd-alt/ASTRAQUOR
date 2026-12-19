package com.astraquor.game.model

import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipScale
import com.astraquor.game.render.VektarFleet
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Independent NPC bearings/cycles. Uses the actual fitted pivot and only
 * permits firing into the checked outward hemisphere, not through the hull. */
class MilitaryTurrets {
    data class Shot(val type:TurretType,val muzzles:List<TurretRig.Muzzle>)
    private data class Rig(val ship:VektarFleet.Ship,var aims:List<TurretRig.Aim>,
        val cooldown:FloatArray,var next:Int=0)
    private val rigs=mutableMapOf<Int,Rig>()
    val snapshot:Map<Int,List<TurretRig.Aim>> get()=rigs.mapValues{it.value.aims}
    fun reset(){rigs.clear()}
    fun advance(targets:List<CombatTarget>,pose:FlightMotion.Pose,seconds:Float){
        val dt=seconds.coerceIn(0f,.1f)
        val player=Vector3(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        val alive=targets.filter{it.hp>0}
        rigs.keys.retainAll(alive.map{it.id}.toSet())
        for(enemy in alive){
            val ship=ShipScale.ship(enemy.faction,enemy.shipClass)
            val rig=rigs[enemy.id]?.takeIf{it.ship===ship}?:Rig(ship,List(ship.hardpoints.size){TurretRig.Aim()},
                FloatArray(ship.hardpoints.size)).also{rigs[enemy.id]=it}
            val worldScale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
            val delta=player.cpy().sub(enemy.x,enemy.y,enemy.z)
            val distance=delta.len()*ShipScale.WORLD_METRES
            val local=delta.rotate(Vector3.Y,-enemy.yaw).scl(1f/worldScale)
            rig.aims=ship.hardpoints.mapIndexed{i,m->
                val type=enemy.loadout?.weapon(m.id)?:m.type?:return@mapIndexed TurretRig.Aim()
                rig.cooldown[i]=(rig.cooldown[i]-dt).coerceAtLeast(0f)
                val old=rig.aims[i]
                val direction=local.cpy().sub(m.x,m.y,m.z)
                if(m.inverted){direction.x=-direction.x;direction.y=-direction.y}
                val yawGoal=atan2(direction.x,direction.z)*180f/PI.toFloat()
                val rawPitch=atan2(direction.y,sqrt(direction.x*direction.x+direction.z*direction.z))*180f/PI.toFloat()
                // Horizontal sweep was tested with clearance. A tiny depression
                // allowance handles distant level targets without crossing armor.
                val pitchGoal=rawPitch.coerceIn(-.5f,75f)
                val yaw=TurretRig.wrap(old.yaw+TurretRig.wrap(yawGoal-old.yaw).coerceIn(-type.slew*dt,type.slew*dt))
                val pitch=old.pitch+(pitchGoal-old.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=rawPitch in -.5f..75f&&distance<=minOf(type.range,enemy.loadout?.detectionRange?:type.range)&&
                    abs(TurretRig.wrap(yawGoal-yaw))<=3f&&abs(rawPitch-pitch)<=3f
                TurretRig.Aim(yaw,pitch,aligned,if(aligned)0 else null,(old.recoil-dt*1.8f).coerceAtLeast(0f))
            }
        }
    }
    fun fire(enemy:CombatTarget,spend:(Float)->Boolean={true}):Shot?{
        val rig=rigs[enemy.id]?:return null
        val count=rig.aims.size
        if(count==0)return null
        for(k in 0 until count){
            val i=(rig.next+k)%count
            val m=rig.ship.hardpoints[i]
            val type=enemy.loadout?.weapon(m.id)?:m.type?:continue
            val a=rig.aims[i]
            if(!a.aligned||rig.cooldown[i]>0f)continue
            if(!spend(enemy.loadout?.shotEnergy(type)?:0f))continue
            val scale=ShipScale.visualScale(rig.ship)*ShipScale.sceneToWorld
            val muzzles=MilitaryArmament.muzzleLocal(m.copy(type=type),a.yaw,a.pitch).map{p->
                val v=p.scl(scale).rotate(Vector3.Y,enemy.yaw).add(enemy.x,enemy.y,enemy.z)
                TurretRig.Muzzle(v.x,v.y,v.z)
            }
            rig.cooldown[i]=type.interval
            rig.next=(i+1)%count
            rig.aims=rig.aims.mapIndexed{j,old->if(j==i)old.copy(recoil=if(type.family==WeaponFamily.KINETIC).20f else .06f)else old}
            return Shot(type,muzzles)
        }
        return null
    }
}
