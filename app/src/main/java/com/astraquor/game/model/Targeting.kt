package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.ShipScale
import kotlin.math.*

/** Encounter positions in world units (110 metres per unit). */
data class CombatTarget(val id:Int,val name:String,val x:Float,val y:Float,val z:Float,
    val hp:Int=33000,val maxHp:Int=33000,val yaw:Float=0f,val faction:Int=0,val shipClass:Int=0,val shield:Int=0,
    val loadout:NpcLoadout?=null,val armor:Int=0,val energy:Float=0f,
    val shieldDelay:Float=0f,val shieldCarry:Float=0f,val velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0),val pitch:Float=0f,val roll:Float=0f){
    fun rotation()=FlightAttitude.rotation(-yaw,pitch,roll)
    val distanceSquared get()=x*x+y*y+z*z
    val combatRating get()=loadout?.combatRating
    val defenseFraction get()=DefenseMeters.hullArmor(hp.toFloat(),maxHp,armor,loadout?.maxArmor?:0)
    val shieldFraction get()=DefenseMeters.shield(shield,loadout?.maxShield?:0)
}
/** Identity is separate from hull origin: pirates can fly any race's hull. */
object ContactInsignia {
    const val PIRATE=4
    const val PLAYER=5
    fun forHull(faction:Int)=if(faction==4)PLAYER else faction
    fun forTraffic(faction:Int,pirate:Boolean)=if(pirate)PIRATE else faction.takeIf{it in 0..3}?:-1
}
data class TargetMark(val id:Int,val x:Float,val y:Float,val radiusX:Float,val radiusY:Float,
    val distance:Float,val edge:Boolean=false,val dx:Float=0f,val dy:Float=0f,
    val rear:Boolean=false,val name:String="",val metres:Int=0,val allied:Boolean=false,val hullFraction:Float=1f,val faction:Int=0,val unitName:String="",val neutral:Boolean=false,val combatLevel:Int?=null,val groupThreat:GroupThreat?=null,val shieldFraction:Float?=null,val insignia:Int=if(allied&&id in 1000..2299)ContactInsignia.PLAYER else ContactInsignia.forHull(faction)){
    val nonHostile get()=allied||neutral
}
class Targeting {
    var onDestroyed:((CombatTarget)->Unit)?=null
    private var items=initial()
    private val player=Vector3()
    private var elapsed=0f
    private var spawnRotation=com.badlogic.gdx.math.Quaternion()
    private var encounterSerial=0
    private val fighterPasses=mutableMapOf<Int,FighterPass>()
    private val flightSpeeds=mutableMapOf<Int,Float>()
    private val attackTimers=mutableMapOf<Int,Float>()
    private val jammed=mutableMapOf<Int,Float>()
    fun jam(id:Int,duration:Float=4f){jammed[id]=duration}
    fun relative(t:CombatTarget)=Vector3(t.x-player.x,t.y-player.y,t.z-player.z)
    fun distance(t:CombatTarget)=relative(t).len()*ShipScale.WORLD_METRES
    var manualId:Int?=null
        private set
    val targets:List<CombatTarget> get()=items
    val selected:CombatTarget? get()=items.firstOrNull{it.id==manualId&&it.hp>0}
        ?:items.filter{it.hp>0}.minWithOrNull(compareBy<CombatTarget>{relative(it).len2()}.thenBy{it.id})
    fun begin(pose:FlightMotion.Pose=FlightMotion.Pose(),missileTrial:Boolean=false,individual:Boolean=false){
        player.set(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        spawnRotation=pose.rotation()
        val formation=initial()
        val missileCarrier=if(missileTrial)(0..3).flatMap{f->
            com.astraquor.game.render.RaceFleet.ships(f).mapIndexed{i,ship->Triple(f,i,ship)}
        }.filter{it.third.missileCells.isNotEmpty()}.minByOrNull{it.third.lengthMeters} else null
        if(individual)encounterSerial++
        items=formation.map{original->
            val base=if(original.id==3&&missileCarrier!=null)original.copy(
                name=missileCarrier.third.name+" · ракеты",faction=missileCarrier.first,shipClass=missileCarrier.second) else original
            val t=if(individual){
                val key=FleetHullKey((base.id-1)%4,false,if(base.id==3)3 else 2)
                val fit=NpcShipyard.commission(10000+encounterSerial*10+base.id,key)
                base.copy(name=FleetBlueprints.get(key.faction,false,key.index).name+" · "+base.id,
                    faction=key.faction,shipClass=key.index,loadout=fit,hp=fit.maxHull,maxHp=fit.maxHull,
                    shield=fit.maxShield,armor=fit.maxArmor,energy=fit.maxEnergy.toFloat())
            }else base
            val v=Vector3(t.x,t.y,t.z);spawnRotation.transform(v);v.add(player)
            val course=TrafficPoint((player.x-v.x).toDouble(),(player.y-v.y).toDouble(),(player.z-v.z).toDouble())
            t.copy(x=v.x,y=v.y,z=v.z,yaw=NpcFlight.yaw(course),pitch=NpcFlight.pitch(course))
        }
        elapsed=0f;manualId=null;attackTimers.clear();jammed.clear();flightSpeeds.clear();fighterPasses.clear()
    }
    /** Begin in formation, then use distinct orbital slots around M7.
     * Speed-limited pursuit, vertical offsets and a minimum standoff. */
    fun advance(pose:FlightMotion.Pose,seconds:Float,obstacles:List<ShipCollision.Body> = emptyList(),onImpact:((ShipCollision.Hit)->Unit)?=null):List<Int>{
        val dt=seconds.coerceIn(0f,.1f);elapsed+=dt
        player.set(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        if(elapsed<2f)return emptyList()
        val attacks=mutableListOf<Int>()
        val hits=mutableListOf<ShipCollision.Hit>()
        val bodies=if(onImpact!=null)items.filter{it.hp>0}.associate{it.id to ShipCollision.combat(it)}.toMutableMap() else mutableMapOf<Int,ShipCollision.Body>()
        items=items.map{t->
            if(t.hp<=0)return@map t
            val baseMobility=FleetMobility.forLength(ShipScale.ship(t.faction,t.shipClass).lengthMeters)
            val fit=t.loadout
            val factionDrive=FactionPropulsion.forFaction(t.faction)
            val mobility=if(fit==null)baseMobility.copy(speed=baseMobility.speed*factionDrive.speed,turn=baseMobility.turn*factionDrive.turn) else baseMobility.copy(speed=baseMobility.speed*fit.speedFactor,turn=baseMobility.turn*fit.turnFactor)
            val angle=(t.id-1)*2f*PI.toFloat()/3f+(elapsed-2f)*(.13f+t.id*.018f)*mobility.orbit
            val desired=Vector3(sin(angle)*28f,3f+sin(angle*1.7f+t.id)*8f,cos(angle)*28f)
            spawnRotation.transform(desired);desired.add(player)
            val pos=Vector3(t.x,t.y,t.z)
            val isFighter=t.shipClass<=1
            fun metres(v:Vector3)=TrafficPoint(v.x.toDouble()*ShipScale.WORLD_METRES,v.y.toDouble()*ShipScale.WORLD_METRES,v.z.toDouble()*ShipScale.WORLD_METRES)
            val leg=if(isFighter)fighterPasses.getOrPut(t.id){FighterPass()}.leg(metres(pos),metres(player),1200.0,4600.0,t.id) else null
            if(leg!=null)desired.set(ShipScale.fromMetres(leg.goal.x),ShipScale.fromMetres(leg.goal.y),ShipScale.fromMetres(leg.goal.z))
            val delta=metres(desired)-metres(pos)
            val acceleration=90f*(fit?.accelerationFactor?:factionDrive.acceleration)
            val speed=((flightSpeeds[t.id]?:0f)+acceleration*dt).coerceAtMost(mobility.speed)
            flightSpeeds[t.id]=speed
            val course=NpcFlight.steer(t.velocity,t.yaw,t.pitch,delta,if(isFighter)speed.toDouble() else minOf(speed.toDouble(),delta.length()/dt.coerceAtLeast(.001f)),mobility.turn.toDouble().coerceAtLeast(if(isFighter)24.0 else 8.0),dt.toDouble())
            val moved=course*dt.toDouble()
            pos.add(ShipScale.fromMetres(moved.x),ShipScale.fromMetres(moved.y),ShipScale.fromMetres(moved.z))
            val toPlayer=player.cpy().sub(pos)
            val yaw=NpcFlight.yaw(course,t.yaw)
            val pitch=NpcFlight.pitch(course,t.pitch)
            val jam=(jammed[t.id]?:0f)-dt;jammed[t.id]=jam.coerceAtLeast(0f)
            val timer=(attackTimers[t.id]?: (1f+t.id*.65f))-dt
            if(timer<=0f&&jam<=0f&&(leg==null||leg.attacking)&&toPlayer.len()< (fit?.detectionRange?.div(ShipScale.WORLD_METRES)?:43f)){
                attacks.add(t.id);attackTimers[t.id]=3.2f+t.id*.25f
            }else attackTimers[t.id]=timer.coerceAtLeast(0f)
            var updated=t.copy(x=pos.x,y=pos.y,z=pos.z,yaw=yaw,pitch=pitch,velocity=course,roll=NpcFlight.bank(t.roll,t.yaw,yaw,pitch,dt.toDouble()))
            if(onImpact!=null){
                val from=bodies.getValue(t.id)
                val hit=ShipCollision.firstHit(from,ShipCollision.combat(updated),obstacles+bodies.values,dt)
                if(hit!=null){hits.add(hit);updated=t.copy(velocity=NpcFlight.ZERO,roll=NpcFlight.bank(t.roll,t.yaw,t.yaw,t.pitch,dt.toDouble()));flightSpeeds[t.id]=0f}
                val velocity=if(dt>0f)TrafficPoint((updated.x-t.x).toDouble(),(updated.y-t.y).toDouble(),(updated.z-t.z).toDouble())*(ShipScale.WORLD_METRES.toDouble()/dt) else TrafficPoint(0.0,0.0,0.0)
                updated=updated.copy(velocity=velocity);bodies[t.id]=ShipCollision.combat(updated)
            }
            if(fit!=null){
                var energy=(t.energy+(fit.generation-fit.engineDemand)*dt).coerceIn(0f,fit.maxEnergy.toFloat())
                val delay=(t.shieldDelay-dt).coerceAtLeast(0f)
                val active=(dt-t.shieldDelay).coerceAtLeast(0f)
                var carry=if(t.shield<fit.maxShield)t.shieldCarry+fit.shieldRate*active else 0f
                val gain=minOf(carry.toInt(),fit.maxShield-t.shield,(energy/fit.shieldCost).toInt()).coerceAtLeast(0)
                energy-=gain*fit.shieldCost;carry=(carry-gain).coerceIn(0f,1f)
                updated=updated.copy(energy=energy.coerceAtLeast(0f),shield=t.shield+gain,shieldDelay=delay,shieldCarry=carry)
            }
            updated
        }
        if(onImpact!=null)hits.forEach{onImpact(it)}
        return attacks
    }
    fun spendEnergy(id:Int,cost:Float):Boolean{
        val t=items.firstOrNull{it.id==id&&it.hp>0}?:return false
        if(t.loadout==null)return true
        if(cost<0f||t.energy<cost)return false
        items=items.map{if(it.id==id)t.copy(energy=t.energy-cost) else it}
        return true
    }
    fun auto(){manualId=null}
    fun select(id:Int):Boolean{
        if(items.none{it.id==id&&it.hp>0})return false
        manualId=id;return true
    }
    /** A complete combo stays on its original target; never leaks damage
     * onto the next automatically selected enemy. */
    internal fun drainSolarShield(id:Int,amount:Int):Int{
        val old=items.firstOrNull{it.id==id&&it.hp>0}?:return 0
        val lost=minOf(old.shield,amount.coerceAtLeast(0))
        if(lost<=0)return 0
        val next=old.copy(shield=old.shield-lost,shieldDelay=old.loadout?.shieldDelay?:0f,shieldCarry=0f)
        items=items.map{if(it.id==id)next else it}
        return lost
    }
    fun damage(id:Int,amount:Int,shieldBonus:Int=0):Boolean{
        val old=items.firstOrNull{it.id==id&&it.hp>0}?:return false
        val extra=shieldBonus.coerceAtLeast(0)
        val remainingShield=(old.shield-extra).coerceAtLeast(0)
        val absorbed=min(remainingShield,amount.coerceAtLeast(0))
        var damage=(amount-absorbed).coerceAtLeast(0)
        var armor=old.armor
        val fit=old.loadout
        if(fit!=null&&armor>0){
            val wear=100-fit.armorResistance
            val stopped=minOf(damage,armor*100/wear)
            armor-=(stopped*wear+99)/100;damage-=stopped
        }
        val next=old.copy(shield=remainingShield-absorbed,armor=armor,hp=(old.hp-damage).coerceAtLeast(0),
            shieldDelay=fit?.shieldDelay?:0f,shieldCarry=0f)
        items=items.map{if(it.id==id)next else it}
        if(next.hp==0){if(manualId==id)manualId=null;onDestroyed?.invoke(old)}
        return next.hp==0
    }
    companion object {
        private fun initial()=listOf(
            CombatTarget(1,"Вектар 01",0f,3.2f,27f),
            CombatTarget(2,"Вектар 02",9.8f,4.8f,35f),
            CombatTarget(3,"Вектар 03",-10.5f,4.1f,37f))
        /** Inspect either side without changing hostile target acquisition. */
        fun inspect(marks:List<TargetMark>,x:Float,y:Float,padding:Float=0f):TargetMark? =
            marks.asSequence().filter{!it.edge}.map{m->
                val dx=(x-m.x)/(m.radiusX.coerceAtLeast(1f)+padding.coerceAtLeast(0f))
                val dy=(y-m.y)/(m.radiusY.coerceAtLeast(1f)+padding.coerceAtLeast(0f))
                m to (dx*dx+dy*dy)
            }.filter{it.second<=1f}.minWithOrNull(compareBy<Pair<TargetMark,Float>>{it.second}.thenBy{it.first.distance}.thenBy{it.first.id})?.first
        fun hit(marks:List<TargetMark>,x:Float,y:Float):Int?=marks.filter{
            if(it.nonHostile)return@filter false
            val dx=(x-it.x)/it.radiusX.coerceAtLeast(.001f)
            val dy=(y-it.y)/it.radiusY.coerceAtLeast(.001f)
            dx*dx+dy*dy<=1f
        }.minWithOrNull(compareBy<TargetMark>{it.distance}.thenBy{it.id})?.id
    }
}

