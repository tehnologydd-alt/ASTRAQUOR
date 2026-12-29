package com.astraquor.game.model

import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipFireClearance
import com.astraquor.game.render.ShipScale
import com.astraquor.game.render.VektarFleet
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Independent NPC bearings/cycles. Uses the actual fitted pivot and only
 * permits firing into the checked outward hemisphere, not through the hull. */
class MilitaryTurrets {
    data class Shot(val type:TurretType,val muzzles:List<TurretRig.Muzzle>,val targetId:Int=0,val damage:Int=type.damage)
    private data class Rig(val ship:VektarFleet.Ship,var aims:List<TurretRig.Aim>,
        val cooldown:FloatArray,var next:Int=0,var targets:Map<Int,Vector3> = emptyMap())
    private val rigs=mutableMapOf<Int,Rig>()
    val snapshot:Map<Int,List<TurretRig.Aim>> get()=rigs.mapValues{it.value.aims}
    fun reset(){rigs.clear()}
    fun advance(targets:List<CombatTarget>,pose:FlightMotion.Pose,seconds:Float,traffic:List<TrafficContact> = emptyList()){
        val dt=seconds.coerceIn(0f,.1f)
        val player=Vector3(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        val alive=targets.filter{it.hp>0}
        rigs.keys.retainAll(alive.map{it.id}.toSet())
        for(enemy in alive){
            val ship=ShipScale.ship(enemy.faction,enemy.shipClass)
            val rig=rigs[enemy.id]?.takeIf{it.ship===ship}?:Rig(ship,List(ship.hardpoints.size){TurretRig.Aim()},
                FloatArray(ship.hardpoints.size)).also{rigs[enemy.id]=it}
            val worldScale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
            val origin=Vector3(enemy.x,enemy.y,enemy.z)
            // Keep the nearest eligible ship as the preferred contact, but
            // retain other hostile contacts for individually obstructed mounts.
            val candidates=(listOf(0 to player)+traffic.asSequence()
                .filter{it.faction!=enemy.faction&&(it.phase==TrafficPhase.TRANSIT||it.phase==TrafficPhase.MINING)&&it.hullFraction>0f}
                .map{it.id to Vector3(ShipScale.fromMetres(it.position.x),ShipScale.fromMetres(it.position.y),ShipScale.fromMetres(it.position.z))}
                .filter{origin.dst(it.second)*ShipScale.WORLD_METRES<=6500f}.toList())
                .map{(id,point)->
                    val delta=point.cpy().sub(origin)
                    val distance=delta.len()*ShipScale.WORLD_METRES
                    TurretRig.Candidate(id,delta.rotate(Vector3.Y,-enemy.yaw).rotate(Vector3.X,enemy.pitch).rotate(Vector3.Z,-enemy.roll).scl(1f/worldScale),distance)
                }.sortedBy{it.distance}
            rig.targets=candidates.associate{it.id to it.local}
            val installed=ship.hardpoints.map{p->p.copy(type=if(enemy.loadout!=null)enemy.loadout.weapon(p.id) else p.type)}
            rig.aims=ship.hardpoints.mapIndexed{i,m->
                val type=(if(enemy.loadout!=null)enemy.loadout.weapon(m.id) else m.type)?:return@mapIndexed TurretRig.Aim()
                val stats=enemy.loadout?.weaponStats(type)?:FactionArmament.base(type)
                rig.cooldown[i]=(rig.cooldown[i]-dt).coerceAtLeast(0f)
                val old=rig.aims[i]
                var selected:TurretRig.Candidate?=null
                var yawGoal=0f;var pitchGoal=0f
                for(c in candidates){
                    if(c.distance>minOf(stats.range,enemy.loadout?.detectionRange?:stats.range))continue
                    val direction=c.local.cpy().sub(m.x,m.y,m.z)
                    if(m.inverted){direction.x=-direction.x;direction.y=-direction.y}
                    val pitch=atan2(direction.y,hypot(direction.x,direction.z))*180f/PI.toFloat()
                    if(pitch !in -.5f..75f)continue
                    val yaw=atan2(direction.x,direction.z)*180f/PI.toFloat()
                    if(!ShipFireClearance.clearAtBearing(ship,i,installed,rig.aims,c.local,yaw,pitch))continue
                    selected=c;yawGoal=yaw;pitchGoal=pitch;break
                }
                val yaw=TurretRig.wrap(old.yaw+TurretRig.wrap(yawGoal-old.yaw).coerceIn(-stats.slew*dt,stats.slew*dt))
                val pitch=old.pitch+(pitchGoal-old.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=selected!=null&&abs(TurretRig.wrap(yawGoal-yaw))<=3f&&abs(pitchGoal-pitch)<=3f
                TurretRig.Aim(yaw,pitch,aligned,selected?.id,(old.recoil-dt*1.8f).coerceAtLeast(0f))
            }
        }
    }
    fun fire(enemy:CombatTarget,spend:(Float)->Boolean={true}):Shot?=fireExcept(enemy,emptySet(),spend)
    fun fireExcept(enemy:CombatTarget,excludedTargets:Set<Int>,spend:(Float)->Boolean):Shot?{
        val rig=rigs[enemy.id]?:return null
        val count=rig.aims.size
        if(count==0)return null
        for(k in 0 until count){
            val i=(rig.next+k)%count
            val m=rig.ship.hardpoints[i]
            val type=(if(enemy.loadout!=null)enemy.loadout.weapon(m.id) else m.type)?:continue
            val stats=enemy.loadout?.weaponStats(type)?:FactionArmament.base(type)
            val a=rig.aims[i]
            if(!a.aligned||rig.cooldown[i]>0f)continue
            val targetId=a.targetId?:continue
            if(targetId in excludedTargets)continue
            val target=rig.targets[targetId]?:continue
            val installed=rig.ship.hardpoints.map{p->p.copy(type=if(enemy.loadout!=null)enemy.loadout.weapon(p.id) else p.type)}
            val tips=MilitaryArmament.muzzleLocal(installed[i],a.yaw,a.pitch)
            if(!ShipFireClearance.clear(rig.ship,i,installed,rig.aims,target,tips))continue
            if(!spend(enemy.loadout?.shotEnergy(type)?:0f))continue
            val scale=ShipScale.visualScale(rig.ship)*ShipScale.sceneToWorld
            val muzzles=tips.map{p->
                val v=p.scl(scale).rotate(Vector3.Z,enemy.roll).rotate(Vector3.X,-enemy.pitch).rotate(Vector3.Y,enemy.yaw).add(enemy.x,enemy.y,enemy.z)
                TurretRig.Muzzle(v.x,v.y,v.z)
            }
            rig.cooldown[i]=stats.interval
            rig.next=(i+1)%count
            rig.aims=rig.aims.mapIndexed{j,old->if(j==i)old.copy(recoil=if(type.family==WeaponFamily.KINETIC).20f else .06f)else old}
            return Shot(type,muzzles,targetId,stats.damage)
        }
        return null
    }
}
