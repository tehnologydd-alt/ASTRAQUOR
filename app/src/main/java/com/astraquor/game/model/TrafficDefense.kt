package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipFireClearance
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
            val worldScale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
            val centre=AltairTraffic.centre(c.civilian,c.modelIndex,c.faction)
            val candidates=if(c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING)targets
                .filter{it.hp>0&&it.faction!=c.faction}
                .map{e->TurretRig.Candidate(e.id,Vector3(e.x,e.y,e.z).sub(origin).rotate(Vector3.Y,-c.yaw).rotate(Vector3.X,c.pitch).rotate(Vector3.Z,-c.roll).scl(1f/worldScale).add(centre),origin.dst(e.x,e.y,e.z)*ShipScale.WORLD_METRES)}
                .filter{it.distance<=fit.detectionRange}.sortedBy{it.distance} else emptyList()
            val civilianIndex=if(c.civilian)c.modelIndex else null
            val installed=ship.hardpoints.map{m->m.copy(type=fit.weapon(m.id),y=m.y+if(c.civilian).04f else 0f)}
            rig.aims=installed.mapIndexed{i,m->
                val type=fit.weapon(m.id)?:return@mapIndexed TurretRig.Aim()
                val stats=fit.weaponStats(type)
                val a=rig.aims[i]
                rig.waits[i]=(rig.waits[i]-dt).coerceAtLeast(0f)
                var selected:TurretRig.Candidate?=null
                var yawGoal=0f;var pitchGoal=0f
                for(enemy in candidates){
                    if(enemy.distance>stats.range)continue
                    val dir=enemy.local.cpy().sub(m.x,m.y,m.z)
                    if(m.inverted){dir.x=-dir.x;dir.y=-dir.y}
                    val pitch=atan2(dir.y,hypot(dir.x,dir.z))*180f/PI.toFloat()
                    if(pitch !in 0f..75f)continue
                    val yaw=atan2(dir.x,dir.z)*180f/PI.toFloat()
                    if(!ShipFireClearance.clearAtBearing(ship,i,installed,rig.aims,enemy.local,yaw,pitch,civilianIndex))continue
                    selected=enemy;yawGoal=yaw;pitchGoal=pitch;break
                }
                val yaw=TurretRig.wrap(a.yaw+TurretRig.wrap(yawGoal-a.yaw).coerceIn(-stats.slew*dt,stats.slew*dt))
                val pitch=a.pitch+(pitchGoal-a.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=selected!=null&&abs(TurretRig.wrap(yawGoal-yaw))<=3f&&abs(pitchGoal-pitch)<=3f
                TurretRig.Aim(yaw,pitch,aligned,selected?.id,(a.recoil-dt*1.8f).coerceAtLeast(0f))
            }
            if(candidates.isNotEmpty()){
                for((i,m) in installed.withIndex()){
                    val type=m.type?:continue
                    val a=rig.aims[i]
                    if(!a.aligned||rig.waits[i]>0f)continue
                    val enemy=candidates.firstOrNull{it.id==a.targetId}?:continue
                    val local=enemy.local
                    val tips=MilitaryArmament.muzzleLocal(m,a.yaw,a.pitch)
                    if(!ShipFireClearance.clear(ship,i,installed,rig.aims,local,tips,if(c.civilian)c.modelIndex else null))continue
                    if(!rig.power.spend(fit.shotEnergy(type)))continue
                    val muzzles=tips.map{v->
                        v.sub(centre).scl(worldScale).rotate(Vector3.Z,c.roll).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                        TurretRig.Muzzle(v.x,v.y,v.z)
                    }
                    val stats=fit.weaponStats(type)
                    shots.add(Shot(enemy.id,type,muzzles,enemy.distance,stats.damage,c.id));rig.waits[i]=stats.interval
                    rig.aims=rig.aims.mapIndexed{j,old->if(j==i)old.copy(recoil=.12f)else old}
                }
            }
        }
        return shots
    }
}
