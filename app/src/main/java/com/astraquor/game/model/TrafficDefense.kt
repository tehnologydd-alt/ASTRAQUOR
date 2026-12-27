package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Defensive batteries on actual traffic vessels. Neutral targets are
 * never selected. A vessel servicing a station does not fire. */
class TrafficDefense{
    data class Shot(val targetId:Int,val type:TurretType,val muzzles:List<TurretRig.Muzzle>,val distance:Float,val damage:Int=type.damage,val sourceId:Int=0)
    private data class Rig(val fit:NpcLoadout,val power:NpcPower,val waits:FloatArray,var aims:List<TurretRig.Aim>)
    private val rigs=mutableMapOf<Int,Rig>()
    val snapshot get()=rigs.mapValues{it.value.aims}
    fun reset(){rigs.clear()}
    fun advance(contacts:List<TrafficContact>,targets:List<CombatTarget>,seconds:Float):List<Shot>{
        val dt=seconds.coerceIn(0f,.1f)
        val shots=mutableListOf<Shot>()
        rigs.keys.retainAll(contacts.map{it.id}.toSet())
        for(c in contacts){
            val fit=c.loadout?:continue
            val ship=AltairTraffic.ship(c.civilian,c.modelIndex,c.faction)
            if(ship.hardpoints.isEmpty())continue
            val rig=rigs[c.id]?.takeIf{it.fit==fit}?:Rig(fit,NpcPower(fit),FloatArray(ship.hardpoints.size),
                List(ship.hardpoints.size){TurretRig.Aim()}).also{rigs[c.id]=it}
            rig.power.advance(dt)
            val origin=Vector3(ShipScale.fromMetres(c.position.x),ShipScale.fromMetres(c.position.y),ShipScale.fromMetres(c.position.z))
            val enemy=if((c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING))targets.filter{it.hp>0&&it.faction!=c.faction}
                .minByOrNull{origin.dst2(it.x,it.y,it.z)} else null
            val worldScale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
            val centre=AltairTraffic.centre(c.civilian,c.modelIndex,c.faction)
            val distance=enemy?.let{origin.dst(it.x,it.y,it.z)*ShipScale.WORLD_METRES}?:Float.POSITIVE_INFINITY
            val local=enemy?.let{Vector3(it.x,it.y,it.z).sub(origin).rotate(Vector3.Y,-c.yaw)
                .rotate(Vector3.X,c.pitch).scl(1f/worldScale).add(centre)}
            rig.aims=ship.hardpoints.mapIndexed{i,m->
                val type=fit.weapon(m.id)?:return@mapIndexed TurretRig.Aim()
                val stats=fit.weaponStats(type)
                val a=rig.aims[i]
                rig.waits[i]=(rig.waits[i]-dt).coerceAtLeast(0f)
                val mount=m.copy(type=type,y=m.y+if(c.civilian).04f else 0f)
                val dir=local?.cpy()?.sub(mount.x,mount.y,mount.z)
                if(m.inverted&&dir!=null){dir.x=-dir.x;dir.y=-dir.y}
                val yawGoal=if(dir==null)0f else atan2(dir.x,dir.z)*180f/PI.toFloat()
                val rawPitch=if(dir==null)0f else atan2(dir.y,hypot(dir.x,dir.z))*180f/PI.toFloat()
                val pitchGoal=rawPitch.coerceIn(0f,75f)
                val yaw=TurretRig.wrap(a.yaw+TurretRig.wrap(yawGoal-a.yaw).coerceIn(-stats.slew*dt,stats.slew*dt))
                val pitch=a.pitch+(pitchGoal-a.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=enemy!=null&&rawPitch in 0f..75f&&distance<=minOf(stats.range,fit.detectionRange)&&
                    abs(TurretRig.wrap(yawGoal-yaw))<=3f&&abs(rawPitch-pitch)<=3f
                val fire=aligned&&enemy!=null&&rig.waits[i]<=0f&&rig.power.spend(fit.shotEnergy(type))
                if(fire&&enemy!=null){
                    val muzzles=MilitaryArmament.muzzleLocal(mount,yaw,pitch).map{v->
                        v.sub(centre).scl(worldScale).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                        TurretRig.Muzzle(v.x,v.y,v.z)
                    }
                    shots.add(Shot(enemy.id,type,muzzles,distance,stats.damage,c.id));rig.waits[i]=stats.interval
                }
                TurretRig.Aim(yaw,pitch,aligned,if(aligned)enemy?.id else null,
                    if(fire).12f else (a.recoil-dt*1.8f).coerceAtLeast(0f))
            }
        }
        return shots
    }
}
