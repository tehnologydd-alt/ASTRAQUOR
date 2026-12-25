package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Actual military batteries and finite ship-local magazines, simulated in
 * observed and off-screen battle sectors on a bounded half-second clock.
 * Damage is applied once through the existing hull/production/war ledgers. */
internal class FactionWarCombat(private val diplomacy:FactionDiplomacy,private val encounterHostile:((TrafficContact,TrafficContact)->Boolean)?=null){
    companion object{
        private const val STEP=.5
        private const val PITCH_MIN=-8f
        private const val PITCH_MAX=75f
        private const val TURRET_DAMAGE=.32
        private const val MISSILE_DAMAGE=.55
    }
    private data class Key(val sector:String,val id:Int)
    private class Rig(val fit:NpcLoadout,val power:NpcPower,val waits:FloatArray,var aims:List<TurretRig.Aim>){
        var missileWait=3.0
    }
    private data class Volley(val sector:String,val faction:Int,val target:Int,val damage:Int,
        val pulse:BattleDirector.Pulse,val duration:Double,var age:Double=0.0)
    private data class Flight(val id:Int,val sector:String,val faction:Int,val target:Int,val type:MissileType,
        val position:Vector3,val direction:Vector3,val clearTime:Double,var age:Double=0.0,
        val trail:MutableList<MissileBay.TrailPoint> = mutableListOf())
    private data class Hit(val victim:TrafficContact,val attackerFaction:Int,val damage:Int)
    private val rigs=mutableMapOf<Key,Rig>()
    private val volleys=mutableListOf<Volley>()
    private val missiles=mutableListOf<Flight>()
    private var nextMissile=-100001
    private var carry=0.0
    private var visibleSector=""
    private var visibleAims:Map<Int,List<TurretRig.Aim>> = emptyMap()
    fun aims(sector:String)=if(sector==visibleSector)visibleAims else emptyMap()
    fun pulses(sector:String)=volleys.filter{it.sector==sector}.map{
        it.pulse.copy(progress=((it.age+carry)/it.duration).toFloat().coerceIn(0f,1f))
    }
    fun projectiles(sector:String)=missiles.filter{it.sector==sector}.map{f->
        val elapsed=carry.toFloat()
        val p=f.position.cpy().mulAdd(f.direction,(if(f.age>=f.clearTime)18f else 5f)*elapsed)
        MissileBay.Projectile(f.id,f.target,p.x,p.y,p.z,f.direction.x,f.direction.y,f.direction.z,
            f.type,f.age.toFloat()+elapsed,f.trail.toList())
    }
    private fun eligible(c:TrafficContact)=!c.civilian&&c.hullFraction>0f&&c.phase==TrafficPhase.TRANSIT&&c.loadout!=null
    private fun hostile(a:Int,b:Int)=a!=b&&diplomacy.relation(a,b)==FactionRelation.WAR
    private fun point(p:TrafficPoint)=Vector3(ShipScale.fromMetres(p.x),ShipScale.fromMetres(p.y),ShipScale.fromMetres(p.z))
    private fun metres(v:Vector3)=TrafficPoint(v.x.toDouble()*ShipScale.WORLD_METRES,v.y.toDouble()*ShipScale.WORLD_METRES,v.z.toDouble()*ShipScale.WORLD_METRES)
    private fun duration(type:TurretType,distance:Double)=when(type.family){
        WeaponFamily.LASER->.32
        WeaponFamily.IMPULSE->(.20+distance/18000.0).coerceAtMost(.65)
        WeaponFamily.PLASMA->(.35+distance/8500.0).coerceAtMost(1.1)
        WeaponFamily.KINETIC->(.12+distance/23000.0).coerceAtMost(.45)
    }
    private fun stepBatteries(sector:String,ships:List<TrafficContact>,liveKeys:MutableSet<Key>,
        launch:(String,Int,Int)->MissileType?,blockers:List<WarOcclusion.Sphere>){
        val dt=STEP.toFloat()
        for(c in ships){
            val fit=c.loadout!!
            val enemies=ships.filter{it.id!=c.id&&(encounterHostile?.invoke(c,it)?:hostile(c.faction,it.faction))}
                .map{it to c.position.distance(it.position)}.filter{it.second<=fit.detectionRange&&WarOcclusion.clear(c.position,it.first.position,blockers)}
                .sortedWith(compareBy<Pair<TrafficContact,Double>>{it.first.id!=c.tacticalTarget}.thenBy{it.second}.thenBy{it.first.id})
            val key=Key(sector,c.id)
            if(enemies.isEmpty()&&key !in rigs)continue
            val model=AltairTraffic.ship(c.civilian,c.modelIndex,c.faction)
            val mounts=model.hardpoints
            val rig=rigs[key]?.takeIf{it.fit==fit}?:Rig(fit,NpcPower(fit),FloatArray(mounts.size),
                List(mounts.size){TurretRig.Aim()}).also{rigs[key]=it}
            liveKeys.add(key)
            rig.power.advance(dt)
            rig.missileWait=(rig.missileWait-STEP).coerceAtLeast(0.0)
            val origin=point(c.position)
            val centre=AltairTraffic.centre(c.civilian,c.modelIndex,c.faction)
            val scale=ShipScale.visualScale(model)*ShipScale.sceneToWorld
            // Transform contact bearings into the exact mesh coordinates used
            // by the upper and lower articulated mounts in the renderer.
            val locals=enemies.map{(enemy,distance)->
                Triple(enemy,distance,point(enemy.position).sub(origin).rotate(Vector3.Y,-c.yaw)
                    .rotate(Vector3.X,c.pitch).scl(1f/scale).add(centre))
            }
            rig.aims=mounts.mapIndexed{i,m->
                val type=fit.weapon(m.id)?:return@mapIndexed TurretRig.Aim()
                val old=rig.aims[i]
                rig.waits[i]=(rig.waits[i]-dt).coerceAtLeast(0f)
                val mount=m.copy(type=type)
                var selected:TrafficContact?=null
                var distance=0.0
                var desiredYaw=0f;var desiredPitch=0f
                for((enemy,reach,local) in locals){
                    if(reach>type.range)continue
                    val dir=local.cpy().sub(mount.x,mount.y,mount.z)
                    if(m.inverted){dir.x=-dir.x;dir.y=-dir.y}
                    val pitch=atan2(dir.y,hypot(dir.x,dir.z))*180f/PI.toFloat()
                    if(pitch !in PITCH_MIN..PITCH_MAX)continue
                    selected=enemy;distance=reach;desiredPitch=pitch
                    desiredYaw=atan2(dir.x,dir.z)*180f/PI.toFloat()
                    break
                }
                val yaw=TurretRig.wrap(old.yaw+TurretRig.wrap(desiredYaw-old.yaw).coerceIn(-type.slew*dt,type.slew*dt))
                val pitch=old.pitch+(desiredPitch-old.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=selected!=null&&abs(TurretRig.wrap(desiredYaw-yaw))<=3f&&abs(desiredPitch-pitch)<=3f
                val fire=aligned&&rig.waits[i]<=0f&&rig.power.spend(fit.shotEnergy(type))
                if(fire&&selected!=null){
                    val muzzles=MilitaryArmament.muzzleLocal(mount,yaw,pitch).map{v->
                        v.sub(centre).scl(scale).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                        TurretRig.Muzzle(v.x,v.y,v.z)
                    }
                    if(muzzles.isNotEmpty()){
                        val pulse=BattleDirector.Pulse(selected.id,false,false,muzzles,type)
                        volleys.add(Volley(sector,c.faction,selected.id,(type.damage*TURRET_DAMAGE).toInt().coerceAtLeast(1),
                            pulse,duration(type,distance)))
                        rig.waits[i]=type.interval
                    }
                }
                TurretRig.Aim(yaw,pitch,aligned,selected?.id,if(fire).12f else (old.recoil-dt*1.8f).coerceAtLeast(0f))
            }
            val target=enemies.firstOrNull{it.second in 700.0..6500.0}?.first
            val cell=(0 until minOf(4,model.missileCells.size,fit.missiles.size)).firstOrNull{(c.missileMask and (1 shl it))!=0}
            // One missile per launch cycle; consume the exact installed
            // cell through the owning maintenance ledger before spawning it.
            if(target!=null&&cell!=null&&rig.missileWait<=0.0&&missiles.size<256){
                val type=launch(sector,c.id,cell)
                if(type!=null){
                    val m=model.missileCells[cell]
                    val start=Vector3(m.x,m.y+m.radius*.22f,m.z).sub(centre).scl(scale)
                        .rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                    val up=Vector3(0f,1f,0f).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw)
                    val clear=(ShipScale.radiusWorld(model)/5.0+.35).coerceIn(.35,2.5)
                    missiles.add(Flight(nextMissile--,sector,c.faction,target.id,type,start,up,clear))
                    rig.missileWait=9.0
                }
            }
        }
    }
    private fun stepFlights(sector:String,byId:Map<Int,TrafficContact>,blockers:List<WarOcclusion.Sphere>):List<Hit>{
        val hits=mutableListOf<Hit>()
        val shots=volleys.iterator()
        while(shots.hasNext()){
            val v=shots.next()
            if(v.sector!=sector)continue
            val target=byId[v.target]
            if(target==null||(encounterHostile==null&&!hostile(v.faction,target.faction))){shots.remove();continue}
            v.age+=STEP
            if(v.age>=v.duration){
                if(v.pulse.muzzles.any{m->WarOcclusion.clear(metres(Vector3(m.x,m.y,m.z)),target.position,blockers)})
                    hits.add(Hit(target,v.faction,v.damage))
                shots.remove()
            }
        }
        val flights=missiles.iterator()
        while(flights.hasNext()){
            val f=flights.next()
            if(f.sector!=sector)continue
            val target=byId[f.target]
            f.age+=STEP
            if(target==null||(encounterHostile==null&&!hostile(f.faction,target.faction))||f.age>12.0){flights.remove();continue}
            val delta=point(target.position).sub(f.position)
            val guided=f.age>=f.clearTime
            val step=(if(guided)18f else 5f)*STEP.toFloat()
            val radius=maxOf(1.0,target.hull.length/2.0)/ShipScale.WORLD_METRES
            if(guided&&delta.len()<=step+radius){
                if(WarOcclusion.clear(metres(f.position),target.position,blockers))
                    hits.add(Hit(target,f.faction,(f.type.damage*MISSILE_DAMAGE).toInt().coerceAtLeast(1)))
                flights.remove();continue
            }
            if(guided)f.direction.lerp(delta.nor(),.88f).nor()
            f.trail.add(MissileBay.TrailPoint(f.position.x,f.position.y,f.position.z,f.age.toFloat()))
            while(f.trail.size>8)f.trail.removeAt(0)
            val next=f.position.cpy().mulAdd(f.direction,step)
            if(!WarOcclusion.clear(metres(f.position),metres(next),blockers)){flights.remove();continue}
            f.position.set(next)
        }
        return hits
    }
    fun advance(dt:Double,active:String,sectors:()->Set<String>,contacts:(String)->List<TrafficContact>,
        damage:(String,Int,Int)->Boolean,lost:(Int,Int)->Unit,
        valuedLoss:((Int,Int,Long)->Unit)?=null,launch:(String,Int,Int)->MissileType?={_,_,_->null}){
        if(!dt.isFinite()||dt<=0)return
        if(visibleSector!=active){visibleSector=active;visibleAims=emptyMap()}
        carry+=dt
        while(carry+1e-8>=STEP){
            carry=(carry-STEP).coerceAtLeast(0.0)
            val fighting=sectors()
            val relevant=fighting+volleys.map{it.sector}+missiles.map{it.sector}
            val liveKeys=mutableSetOf<Key>()
            for(sector in relevant){
                val ships=contacts(sector).filter(::eligible)
                val blockers=WarOcclusion.blockers(sector)
                val hits=stepFlights(sector,ships.associateBy{it.id},blockers)
                if(sector in fighting)stepBatteries(sector,ships,liveKeys,launch,blockers)
                // Resolve all simultaneous hits once. A destroyed target
                // generates exactly one real fleet loss and replacement order.
                for((id,group) in hits.groupBy{it.victim.id}){
                    if(damage(sector,id,group.sumOf{it.damage})){
                        val winner=group.maxByOrNull{it.damage}!!
                        if(valuedLoss!=null)valuedLoss(winner.victim.faction,winner.attackerFaction,WarOutcome.value(winner.victim.loadout!!))
                        else lost(winner.victim.faction,winner.attackerFaction)
                    }
                }
            }
            rigs.keys.retainAll(liveKeys)
            visibleAims=rigs.filterKeys{it.sector==active}.mapKeys{it.key.id}.mapValues{it.value.aims}
        }
    }
    fun reset(){carry=0.0;visibleSector="";visibleAims=emptyMap();rigs.clear();volleys.clear();missiles.clear();nextMissile=-100001}
}
