package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.MilitaryArmament
import com.astraquor.game.render.ShipFireClearance
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Actual military batteries and finite ship-local magazines, simulated in
 * observed and off-screen battle sectors on a bounded half-second clock.
 * Damage is applied once through the existing hull/production/war ledgers. */
internal class FactionWarCombat(private val diplomacy:FactionDiplomacy,private val encounterHostile:((TrafficContact,TrafficContact)->Boolean)?=null){
    companion object{
        private const val STEP=.5
        // Missile guidance needs finer steps than the strategic combat clock.
        private const val MISSILE_SUBSTEPS=5
        private const val MISSILE_STEP=.1f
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
        val trail:MutableList<MissileBay.TrailPoint> = mutableListOf(),var travelled:Float=0f)
    private data class Hit(val victim:TrafficContact,val attackerFaction:Int,val damage:Int)
    private val rigs=mutableMapOf<Key,Rig>()
    private val volleys=mutableListOf<Volley>()
    private val missiles=mutableListOf<Flight>()
    var onSelfDestruct: ((String,MissileExplosion) -> Unit)? = null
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
        val p=f.position.cpy().mulAdd(f.direction,flightStep(f,elapsed,f.age>=f.clearTime))
        MissileBay.Projectile(f.id,f.target,p.x,p.y,p.z,f.direction.x,f.direction.y,f.direction.z,
            f.type,f.age.toFloat()+elapsed,f.trail.toList())
    }
    /** Distance left in world units; the visual extrapolation uses the same budget. */
    private fun flightStep(f:Flight,dt:Float,guided:Boolean)=minOf(
        (if(guided)f.type.speedMetres/ShipScale.WORLD_METRES else 5f)*dt,
        (f.type.rangeMetres-f.travelled).coerceAtLeast(0f)/ShipScale.WORLD_METRES)
    var includeCivilians=false
    private fun eligible(c:TrafficContact)=(includeCivilians||!c.civilian)&&c.hullFraction>0f&&c.phase==TrafficPhase.TRANSIT&&c.loadout!=null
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
            val model=AltairTraffic.ship(c.civilian,c.modelIndex,c.faction)
            val cells=(0 until minOf(4,model.missileCells.size,fit.missiles.size)).filter{(c.missileMask and (1 shl it))!=0}
            val missileReach=cells.maxOfOrNull{fit.missiles[it].rangeMetres}?:0f
            // A squad's reported target is known even outside this ship's own scanner.
            // Missiles may use that report, but do not extend the scanner or turret acquisition.
            val enemies=ships.filter{it.id!=c.id&&(encounterHostile?.invoke(c,it)?:hostile(c.faction,it.faction))}
                .map{it to c.position.distance(it.position)}.filter{(enemy,distance)->
                    (distance<=fit.detectionRange||(enemy.id==c.tacticalTarget&&distance<=missileReach))&&
                        WarOcclusion.clear(c.position,enemy.position,blockers)}
                .sortedWith(compareBy<Pair<TrafficContact,Double>>{it.first.id!=c.tacticalTarget}.thenBy{it.second}.thenBy{it.first.id})
            val key=Key(sector,c.id)
            if(enemies.isEmpty()&&key !in rigs)continue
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
            val locals=enemies.filter{it.second<=fit.detectionRange}.map{(enemy,distance)->
                Triple(enemy,distance,point(enemy.position).sub(origin).rotate(Vector3.Y,-c.yaw).rotate(Vector3.X,c.pitch).rotate(Vector3.Z,-c.roll).scl(1f/scale).add(centre))
            }
            val installed=mounts.map{m->m.copy(type=fit.weapon(m.id),y=m.y+if(c.civilian).04f else 0f)}
            rig.aims=installed.mapIndexed{i,m->
                val type=fit.weapon(m.id)?:return@mapIndexed TurretRig.Aim()
                val stats=fit.weaponStats(type)
                val old=rig.aims[i]
                rig.waits[i]=(rig.waits[i]-dt).coerceAtLeast(0f)
                val mount=m
                var selected:TrafficContact?=null
                var desiredYaw=0f;var desiredPitch=0f
                for((enemy,reach,local) in locals){
                    if(reach>stats.range)continue
                    val dir=local.cpy().sub(mount.x,mount.y,mount.z)
                    if(m.inverted){dir.x=-dir.x;dir.y=-dir.y}
                    val pitch=atan2(dir.y,hypot(dir.x,dir.z))*180f/PI.toFloat()
                    if(pitch !in PITCH_MIN..PITCH_MAX)continue
                    val yaw=atan2(dir.x,dir.z)*180f/PI.toFloat()
                    if(!ShipFireClearance.clearAtBearing(model,i,installed,rig.aims,local,yaw,pitch,if(c.civilian)c.modelIndex else null))continue
                    selected=enemy;desiredPitch=pitch;desiredYaw=yaw
                    break
                }
                val yaw=TurretRig.wrap(old.yaw+TurretRig.wrap(desiredYaw-old.yaw).coerceIn(-stats.slew*dt,stats.slew*dt))
                val pitch=old.pitch+(desiredPitch-old.pitch).coerceIn(-65f*dt,65f*dt)
                val aligned=selected!=null&&abs(TurretRig.wrap(desiredYaw-yaw))<=3f&&abs(desiredPitch-pitch)<=3f
                TurretRig.Aim(yaw,pitch,aligned,selected?.id,(old.recoil-dt*1.8f).coerceAtLeast(0f))
            }
            for((i,m) in installed.withIndex()){
                val type=m.type?:continue
                val a=rig.aims[i]
                if(!a.aligned||rig.waits[i]>0f)continue
                val (selected,distance,local)=locals.firstOrNull{it.first.id==a.targetId}?:continue
                val tips=MilitaryArmament.muzzleLocal(m,a.yaw,a.pitch)
                if(!ShipFireClearance.clear(model,i,installed,rig.aims,local,tips,if(c.civilian)c.modelIndex else null))continue
                if(!rig.power.spend(fit.shotEnergy(type)))continue
                val stats=fit.weaponStats(type)
                val muzzles=tips.map{v->
                    v.sub(centre).scl(scale).rotate(Vector3.Z,c.roll).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                    TurretRig.Muzzle(v.x,v.y,v.z)
                }
                val pulse=BattleDirector.Pulse(selected.id,false,false,muzzles,type).from(c)
                volleys.add(Volley(sector,c.faction,selected.id,(stats.damage*TURRET_DAMAGE).toInt().coerceAtLeast(1),pulse,duration(type,distance)))
                rig.waits[i]=stats.interval
                rig.aims=rig.aims.mapIndexed{j,old->if(j==i)old.copy(recoil=.12f)else old}
            }
            // Prefer the reported enemy; skip loaded cells that cannot reach it.
            val firing=enemies.firstNotNullOfOrNull{(enemy,distance)->
                cells.firstOrNull{distance>=700.0&&distance<=fit.missiles[it].rangeMetres}?.let{enemy to it}
            }
            // One missile per launch cycle; consume the exact installed
            // cell through the owning maintenance ledger before spawning it.
            if(firing!=null&&rig.missileWait<=0.0&&missiles.size<256){
                val (target,cell)=firing
                val type=launch(sector,c.id,cell)
                if(type!=null){
                    val m=model.missileCells[cell]
                    val start=Vector3(m.x,m.y+m.radius*.22f,m.z).sub(centre).scl(scale)
                        .rotate(Vector3.Z,c.roll).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw).add(origin)
                    val up=Vector3(0f,1f,0f).rotate(Vector3.Z,c.roll).rotate(Vector3.X,-c.pitch).rotate(Vector3.Y,c.yaw)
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
            if(target==null||(encounterHostile==null&&!hostile(f.faction,target.faction))){flights.remove();continue}
            if(advanceMissile(f,target,blockers,hits))flights.remove()
        }
        return hits
    }
    /** Advance until impact, obstruction or the ammunition's own range expires.
     * Five bounded substeps retain different guidance strengths on the .5s war clock. */
    private fun advanceMissile(f:Flight,target:TrafficContact,blockers:List<WarOcclusion.Sphere>,hits:MutableList<Hit>):Boolean{
        val destination=point(target.position)
        val radius=maxOf(1.0,target.hull.length/2.0)/ShipScale.WORLD_METRES
        repeat(MISSILE_SUBSTEPS){
            f.age+=MISSILE_STEP.toDouble()
            val guided=f.age>=f.clearTime
            val step=flightStep(f,MISSILE_STEP,guided)
            if(step<=0f){
                onSelfDestruct?.invoke(f.sector,MissileExplosion.at(f.id,f.type,f.position))
                return true
            }
            val delta=destination.cpy().sub(f.position)
            if(guided&&delta.len()<=step+radius){
                if(WarOcclusion.clear(metres(f.position),target.position,blockers))
                    hits.add(Hit(target,f.faction,(f.type.damage*MISSILE_DAMAGE).toInt().coerceAtLeast(1)))
                return true
            }
            if(guided)f.direction.lerp(delta.nor(),(MISSILE_STEP*f.type.guidance).coerceIn(0f,1f)).nor()
            f.trail.add(MissileBay.TrailPoint(f.position.x,f.position.y,f.position.z,f.age.toFloat()))
            while(f.trail.size>8)f.trail.removeAt(0)
            val next=f.position.cpy().mulAdd(f.direction,step)
            if(!WarOcclusion.clear(metres(f.position),metres(next),blockers))return true
            f.position.set(next)
            f.travelled+=step*ShipScale.WORLD_METRES
            if(f.travelled>=f.type.rangeMetres-.01f){
                onSelfDestruct?.invoke(f.sector,MissileExplosion.at(f.id,f.type,f.position))
                return true
            }
        }
        return false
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
