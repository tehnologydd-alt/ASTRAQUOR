package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.ShipScale

/** First dynamic training encounter. Timers are simulation seconds, not frames.
 * Basic training laser is available without purchased equipment. */
class BattleDirector {
    var audioEvent: ((String, Boolean) -> Unit)? = null
    private fun shotAudio(type:TurretType, external:Boolean){ audioEvent?.invoke("weapons/"+type.name.lowercase().replace("impulse", "pulse")+".ogg",external) }
    data class Pulse(val targetId:Int,val incoming:Boolean,val missile:Boolean=false,
        val muzzles:List<TurretRig.Muzzle> = emptyList(),val type:TurretType?=null,val progress:Float=0f,val fixedTarget:TurretRig.Muzzle?=null,val source:ShotSource?=null,val hullContact:HullDamage.Spot?=null,val shieldContact:TurretRig.Muzzle?=null){
        fun from(c:TrafficContact)=copy(source=ShotSource(c.id,TurretRig.Muzzle(ShipScale.fromMetres(c.position.x),ShipScale.fromMetres(c.position.y),ShipScale.fromMetres(c.position.z)),c.yaw,c.pitch,c.roll))
        fun from(c:CombatTarget)=copy(source=ShotSource(c.id,TurretRig.Muzzle(c.x,c.y,c.z),c.yaw,c.pitch,c.roll))
    }
    data class ShotSource(val id:Int,val origin:TurretRig.Muzzle,val yaw:Float,val pitch:Float,val roll:Float=0f)
    // Abstract game volleys: fixed world launch origins, normalized travel time and locked NPC ID.
    private data class Volley(val pulse:Pulse,val duration:Float,val damage:Int,var age:Float=0f)
    private val volleys=mutableListOf<Volley>()
    enum class HitLayer { SHIELD,HULL }
    // NPC impacts store world coordinates; player impacts store local unit direction.
    data class Impact(val id:Int,val family:WeaponFamily,val tier:Int,val layer:HitLayer,
        val player:Boolean,val x:Float,val y:Float,val z:Float,val duration:Float,val progress:Float=0f,val hullContact:HullDamage.Spot?=null,val missileType:MissileType?=null)
    private val hitEffects=mutableListOf<Impact>()
    private var nextHit=1
    val impacts get()=hitEffects.toList()
    fun advanceEffects(seconds:Float){
        val dt=seconds.coerceIn(0f,.1f)
        for(i in flashes.lastIndex downTo 0){
            val f=flashes[i];if(f.second<=dt)flashes.removeAt(i)else flashes[i]=f.first to f.second-dt
        }
        for(i in hitEffects.lastIndex downTo 0){
            val h=hitEffects[i];val t=h.progress+dt/h.duration
            if(t>=1f)hitEffects.removeAt(i) else hitEffects[i]=h.copy(progress=t)
        }
    }
    private fun impact(family:WeaponFamily,tier:Int,layer:HitLayer,player:Boolean,v:Vector3,hullContact:HullDamage.Spot?=null,missileType:MissileType?=null,sound:Boolean=true){
        if(hitEffects.size>=32)hitEffects.removeAt(0)
        val duration=if(missileType!=null)1.1f else if(layer==HitLayer.SHIELD).72f else when(family){
            WeaponFamily.KINETIC->.48f;WeaponFamily.IMPULSE->.44f
            WeaponFamily.PLASMA->.80f;WeaponFamily.LASER->.52f
        }
        if(sound)audioEvent?.invoke(if(layer==HitLayer.SHIELD) (if(tier>=2) "combat/shield_hit_heavy.ogg" else "combat/shield_hit_light.ogg") else "combat/hull_hit_light.ogg", !player)
        hitEffects.add(Impact(nextHit++,family,tier,layer,player,v.x,v.y,v.z,duration,hullContact=hullContact,missileType=missileType))
    }
    fun collisionEffect(s:GameState,h:ShipCollision.Hit,playerShield:Boolean){
        val playerMoving=h.moving.id==ShipCollision.PLAYER
        val n=h.normal*(if(playerMoving)-1.0 else 1.0)
        val direction=Vector3(n.x.toFloat(),n.y.toFloat(),n.z.toFloat())
        s.pose.rotation().conjugate().transform(direction)
        impact(WeaponFamily.KINETIC,1,if(playerShield)HitLayer.SHIELD else HitLayer.HULL,true,direction)
    }
    /** A plasma discharge reuses the local shield ripple / electric impact,
     * but never schedules a hostile volley or marks the ship as in combat. */
    fun ionEffect(pose:FlightMotion.Pose,body:AltairSystem.Body,shieldHit:Boolean){
        val direction=Vector3((body.x-pose.x).toFloat(),(body.y-pose.y).toFloat(),(body.z-pose.z).toFloat()).nor()
        pose.rotation().conjugate().transform(direction)
        impact(WeaponFamily.IMPULSE,1,if(shieldHit)HitLayer.SHIELD else HitLayer.HULL,true,direction)
    }
    /** A solar front excites the same shield surface as a weapon hit, but
     * never creates a hull hit, projectile, hostility or combat encounter. */
    fun solarShieldEffect(pose:FlightMotion.Pose,body:AltairSystem.Body){
        val direction=Vector3((body.x-pose.x).toFloat(),(body.y-pose.y).toFloat(),(body.z-pose.z).toFloat()).nor()
        FlightAttitude.transformVector(pose.rotation().conjugate(),direction)
        impact(WeaponFamily.IMPULSE,2,HitLayer.SHIELD,true,direction)
        val phase=(nextHit*.6180339f)%1f*360f
        val side=direction.cpy().crs(if(kotlin.math.abs(direction.y)>.85f)Vector3.X else Vector3.Y).nor()
        val up=direction.cpy().crs(side).nor()
        val a=phase*.017453293f
        val flank=side.cpy().scl(kotlin.math.cos(a)).mulAdd(up,kotlin.math.sin(a)).nor()
        val other=direction.cpy().crs(flank).nor()
        impact(WeaponFamily.IMPULSE,1,HitLayer.SHIELD,true,flank.cpy().mulAdd(direction,.30f).nor(),sound=false)
        impact(WeaponFamily.IMPULSE,1,HitLayer.SHIELD,true,flank.cpy().scl(-1f).mulAdd(direction,-.22f).nor(),sound=false)
        impact(WeaponFamily.IMPULSE,1,HitLayer.SHIELD,true,other.mulAdd(direction,-.44f).nor(),sound=false)
    }
    fun cometDustEffect(direction:Vector3,shieldHit:Boolean,spot:HullDamage.Spot?=null,sound:Boolean=true){
        impact(WeaponFamily.KINETIC,2,if(shieldHit)HitLayer.SHIELD else HitLayer.HULL,true,direction,hullContact=spot,sound=sound)
    }
    fun solarNpcShieldEffect(position:TrafficPoint){
        val p=Vector3(ShipScale.fromMetres(position.x),ShipScale.fromMetres(position.y),ShipScale.fromMetres(position.z))
        impact(WeaponFamily.IMPULSE,1,HitLayer.SHIELD,false,p,sound=false)
    }
    fun relicLaserEffect(pose:FlightMotion.Pose,body:AltairSystem.Body,shieldHit:Boolean){
        val direction=Vector3((body.x-pose.x).toFloat(),(body.y-pose.y).toFloat(),(body.z-pose.z).toFloat()).nor()
        pose.rotation().conjugate().transform(direction)
        impact(WeaponFamily.LASER,1,if(shieldHit)HitLayer.SHIELD else HitLayer.HULL,true,direction)
    }
    val activeVolleys get()=volleys.size
    val turrets=TurretRig()
    private val military=MilitaryTurrets()
    val militaryAims get()=military.snapshot
    private val pendingMilitary=mutableMapOf<Int,Float>()
    val missiles=MissileBay()
    val npcMissiles=NpcMissileBay()
    var automatic=true
    var lastAction="Ожидание"
        private set
    private val cooldown=FloatArray(6)
    private val trafficDefense=TrafficDefense()
    private val storyDefense=TrafficDefense()
    val trafficAims get()=trafficDefense.snapshot+storyDefense.snapshot
    private var age=0f
    private var autoMissileWait=0f
    private var evade=0f
    private val flashes=mutableListOf<Pair<Pulse,Float>>()
    val pulses get()=flashes.map{it.first.copy(progress=(1f-it.second/.26f).coerceIn(0f,1f))}+volleys.map{it.pulse.copy(progress=(it.age/it.duration).coerceIn(0f,1f))}
    fun begin(){
        cooldown.fill(0f);trafficDefense.reset();storyDefense.reset();age=0f;autoMissileWait=0f;evade=0f;flashes.clear();volleys.clear();hitEffects.clear();nextHit=1
        automatic=true;storyFocus=null;lastAction="Построение";turrets.reset();military.reset();pendingMilitary.clear();missiles.reset();npcMissiles.reset()
    }
    fun ready(i:Int)=i in cooldown.indices&&cooldown[i]<=0f
    fun systemCooldown(i:Int)=cooldown.getOrElse(i){0f}
    fun repairAmount(s:GameState)=700*(100+s.upgrades[9].coerceIn(0,10)*5)/100
    fun empDuration(s:GameState)=4f*(1f+s.upgrades[10].coerceIn(0,10)*.05f)
    fun systemBlock(s:GameState,i:Int):String?{
        if(i !in 3..5)return "Неизвестная функция"
        if(!s.battle||s.hp<=0)return "Доступно в бою"
        if(!ready(i))return "Перезарядка"
        val target=s.targeting.selected?:return "Нет цели"
        val cost=when(i){3->120;4->85;else->55}
        if(s.availableEnergy(if(i==5)EnergyPriority.ENGINES else EnergyPriority.WEAPONS)<cost)return "Недостаточно энергии"
        return when(i){
            3->if(!s.installed[9])"Нет ремонтного модуля" else if(s.hp>=s.maxHull)"Корпус восстановлен" else null
            4->if(!s.installed[10])"Нет модуля ЭМИ" else if(s.targeting.distance(target)>4200f)"Цель вне дальности" else null
            else->null
        }
    }
    var storyFocus:Int?=null
    private fun hostileContacts(s:GameState)=s.trafficContacts.filter{it.hullFraction>0f&&s.hostileToPlayer(it)}
    private fun storyTarget(s:GameState,contacts:List<TrafficContact> = hostileContacts(s)):TrafficContact?=
        contacts.firstOrNull{it.id==storyFocus}?:contacts.minByOrNull{it.distance(s.pose)}
    private fun manualStoryTarget(s:GameState):TrafficContact?{
        val contacts=hostileContacts(s)
        val focused=contacts.firstOrNull{it.id==storyFocus}
        // An explicit live target remains a manual priority. Without one,
        // a manual shot can use any tracked, recharged hostile in range.
        if(focused!=null)return focused.takeIf{turrets.canFireAt(it.id,it.distance(s.pose).toFloat(),s.weaponEnergy)}
        return contacts.filter{turrets.canFireAt(it.id,it.distance(s.pose).toFloat(),s.weaponEnergy)}.minByOrNull{it.distance(s.pose)}
    }
    private fun syncCrew(s:GameState){
        turrets.trackingBonus=s.crew.bonus(CrewSkill.TURRET_TRACKING)
        turrets.reloadBonus=s.crew.bonus(CrewSkill.RELOAD)
        turrets.rangeBonus=s.crew.bonus(CrewSkill.WEAPON_RANGE)
        turrets.efficiencyBonus=s.crew.bonus(CrewSkill.WEAPON_EFFICIENCY)
    }
    fun canFire(s:GameState):Boolean{
        syncCrew(s)
        if(s.hp<=0||s.wormhole.active||s.docking.locked)return false
        if(!s.battle)return ready(0)&&manualStoryTarget(s)!=null
        val target=s.targeting.selected?:return false
        return s.battle&&ready(0)&&turrets.canFireAt(target.id,s.targeting.distance(target),s.weaponEnergy)
    }
    private fun worldMuzzles(s:GameState,shot:TurretRig.Shot):List<TurretRig.Muzzle>{
        val pose=s.pose
        val q=pose.rotation()
        val scale=com.astraquor.game.render.ShipScale
        val origin=com.badlogic.gdx.math.Vector3(scale.fromMetres(pose.x),scale.fromMetres(pose.y),scale.fromMetres(pose.z))
        return shot.muzzles.map{
            val v=com.badlogic.gdx.math.Vector3(it.x,it.y,it.z).scl(scale.sceneToWorld)
            q.transform(v);v.add(origin);TurretRig.Muzzle(v.x,v.y,v.z)
        }
    }
    private fun launch(s:GameState,shot:TurretRig.Shot,distance:Float){
        val type=shot.type
        val tips=worldMuzzles(s,shot)
        val duration=when(type.family){
            WeaponFamily.LASER->.32f
            WeaponFamily.IMPULSE->(.20f+distance/18000f).coerceAtMost(.65f)
            WeaponFamily.PLASMA->(.35f+distance/8500f).coerceAtMost(1.1f)
            WeaponFamily.KINETIC->(.12f+distance/23000f).coerceAtMost(.45f)
        }
        shotAudio(type,false)
        s.energy-=(type.energy*(100-s.crew.bonus(CrewSkill.WEAPON_EFFICIENCY))/100).coerceAtLeast(1)
        volleys.add(Volley(Pulse(shot.targetId,false,false,tips,type),duration,s.upgradedWeaponDamage(type.damage,0)*(if(s.installed[0])2 else 1)*(100+s.crew.bonus(CrewSkill.WEAPON_DAMAGE))/100))
        lastAction=type.label+" • слот "+(shot.slot+1)
    }
    private fun shipKind(shipClass:Int,civilian:Boolean=false)=
        if(!civilian&&shipClass<=1)TurretRig.TargetKind.FIGHTER else TurretRig.TargetKind.SHIP
    private fun missileCandidates(s:GameState):List<TurretRig.Candidate>{
        if(!automatic&&!s.retreatActive)return emptyList()
        val pose=s.pose
        val origin=Vector3(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        val q=pose.rotation().conjugate()
        return npcMissiles.projectiles.map{m->
            val delta=Vector3(m.x,m.y,m.z).sub(origin)
            val distance=delta.len()*ShipScale.WORLD_METRES
            q.transform(delta)
            TurretRig.Candidate(m.id,delta.scl(ShipScale.worldToScene),distance,TurretRig.TargetKind.MISSILE)
        }
    }
    private fun intercept(s:GameState,slot:Int,id:Int,distance:Float):Boolean{
        val missile=npcMissiles.projectiles.firstOrNull{it.id==id}?:return false
        val shot=turrets.fireSlot(slot,id,distance,s.weaponEnergy)?:return false
        if(!npcMissiles.intercept(id))return false
        val type=shot.type
        s.energy-=(type.energy*(100-s.crew.bonus(CrewSkill.WEAPON_EFFICIENCY))/100).coerceAtLeast(1)
        shotAudio(type,false)
        flashes.add(Pulse(id,false,false,worldMuzzles(s,shot),type,
            fixedTarget=TurretRig.Muzzle(missile.x,missile.y,missile.z)) to .26f)
        lastAction="ПВО · ракета перехвачена"
        s.log("ПВО: перехват ракеты · "+type.label)
        return true
    }
    fun missileBlockReason(s:GameState):String?=when{
        s.hp<=0||(!s.battle&&storyTarget(s)==null)->"Нет активного боя"
        s.wormhole.active||s.docking.locked->"Вооружение заблокировано"
        !s.installed[1]->"Установите ракетную систему"
        s.missileTotal(s.selectedMissile)<=0->"Нет ракет выбранного типа"
        missiles.readyCount(s)==0&&missiles.busy->"Перезарядка шахт"
        s.battle&&s.targeting.selected==null->"Нет цели"
        (if(s.battle)s.targeting.selected?.let{s.targeting.distance(it)>s.selectedMissile.rangeMetres} else storyTarget(s)?.let{it.distance(s.pose)>s.selectedMissile.rangeMetres.toDouble()})==true->"Цель вне дальности"
        else->null
    }
    fun action(s:GameState,i:Int):Boolean{
        if(!s.battle&&i==0){
            if(s.hp<=0||s.wormhole.active||s.docking.locked||!ready(0))return false
            syncCrew(s)
            val target=manualStoryTarget(s)?:return false
            val distance=target.distance(s.pose).toFloat()
            val shot=turrets.fireAt(target.id,distance,s.weaponEnergy)?:return false
            launch(s,shot,distance);cooldown[0]=.15f;return true
        }
        if(i==1){
            if(missileBlockReason(s)!=null)return false
            val id=(if(s.battle)s.targeting.selected?.id else storyTarget(s)?.id)?:return false
            if(missiles.request(s,id)==0)return false
            autoMissileWait=5f
            return true
        }
        if(!s.battle||s.hp<=0||!ready(i))return false
        val target=s.targeting.selected?:return false
        val distance=s.targeting.distance(target)
        if(i==0){
            val shot=turrets.fireAt(target.id,distance,s.weaponEnergy)?:return false
            launch(s,shot,distance)
            // Only the manual button is debounced. Automatic slots have independent cycles.
            cooldown[0]=.15f
            return true
        }
        val cost=when(i){3->120;4->85;5->55;else->return false}
        if(s.availableEnergy(if(i==5)EnergyPriority.ENGINES else EnergyPriority.WEAPONS)<cost)return false
        when(i){
            3->{if(!s.installed[9]||s.hp>=24800)return false;s.hp=(s.hp+repairAmount(s)).coerceAtMost(s.maxHull)}
            4->{if(!s.installed[10]||distance>4200f)return false;s.targeting.jam(target.id,empDuration(s))}
            5->{evade=2f}
        }
        s.energy-=cost
        cooldown[i]=floatArrayOf(0f,5f,6f,9f,8f,5f)[i]
        lastAction=Catalog.abilities[i]
        return true
    }
    private fun advanceVolleys(s:GameState,dt:Float){
        val traffic by lazy{ s.trafficContacts.associateBy{it.id} }
        val destroyedTraffic=mutableSetOf<Int>()
        val iterator=volleys.iterator()
        while(iterator.hasNext()){
            val v=iterator.next()
            if(v.pulse.targetId>=SectorTraffic.FIRST_ID){
                val contact=traffic[v.pulse.targetId]?.takeUnless{it.id in destroyedTraffic||it.hullFraction<=0f}
                if(contact==null||(contact.phase!=TrafficPhase.TRANSIT&&contact.phase!=TrafficPhase.MINING)){iterator.remove();continue}
                v.age+=dt
                if(v.age>=v.duration){
                    val type=v.pulse.type
                    if(type!=null)impact(type.family,type.mount.ordinal,if(contact.shieldPoints>0)HitLayer.SHIELD else HitLayer.HULL,false,
                        Vector3(ShipScale.fromMetres(contact.position.x),ShipScale.fromMetres(contact.position.y),ShipScale.fromMetres(contact.position.z)))
                    val destroyed=if(v.pulse.source==null)s.damagePlayerTraffic(contact.id,v.damage) else s.damageTraffic(contact.id,v.damage)
                    if(type!=null)s.crew.award(CrewMember.VOSS,if(destroyed)25L else 2L)
                    if(destroyed){destroyedTraffic.add(contact.id);s.log("Флот NPC: потерян "+contact.name)}
                    iterator.remove()
                }
                continue
            }
            val target=s.targeting.targets.firstOrNull{it.id==v.pulse.targetId&&it.hp>0}
            if(target==null){iterator.remove();continue}
            v.age+=dt
            if(v.age>=v.duration){
                val type=v.pulse.type
                if(type!=null)impact(type.family,type.mount.ordinal,if(target.shield>0)HitLayer.SHIELD else HitLayer.HULL,false,Vector3(target.x,target.y,target.z))
                if(s.targeting.damage(target.id,v.damage)){s.kills++;s.log("Бой: уничтожен "+target.name)}
                iterator.remove()
            }
        }
    }
    private fun advanceTrafficDefense(s:GameState,dt:Float){
        for(shot in trafficDefense.advance(s.trafficContacts,s.targeting.targets,dt)){
            shotAudio(shot.type,true)
            val duration=when(shot.type.family){
                WeaponFamily.LASER->.32f
                WeaponFamily.PLASMA->(.35f+shot.distance/8500f).coerceAtMost(1.1f)
                WeaponFamily.IMPULSE->(.20f+shot.distance/18000f).coerceAtMost(.65f)
                WeaponFamily.KINETIC->(.12f+shot.distance/23000f).coerceAtMost(.45f)
            }
            val shooter=s.trafficContacts.firstOrNull{it.id==shot.sourceId}?:continue
            volleys.add(Volley(Pulse(shot.targetId,false,false,shot.muzzles,shot.type).from(shooter),duration,shot.damage))
        }
    }
    fun advanceStory(s:GameState,dt:Float){
        autoMissileWait=(autoMissileWait-dt).coerceAtLeast(0f)
        for(hit in missiles.advance(s,dt)){
            val c=s.trafficContacts.firstOrNull{it.id==hit.targetId}?:continue
            impact(hit.type.effect,1,if(c.shieldPoints>0)HitLayer.SHIELD else HitLayer.HULL,false,Vector3(ShipScale.fromMetres(c.position.x),ShipScale.fromMetres(c.position.y),ShipScale.fromMetres(c.position.z)),missileType=hit.type)
            if(s.damagePlayerTraffic(c.id,s.upgradedWeaponDamage(hit.type.damage,1)))s.log("Сюжет: уничтожен "+c.name)
        }
        if(automatic&&!s.retreatActive&&s.autoMissiles&&autoMissileWait<=0f&&missileBlockReason(s)==null)action(s,1)
        cooldown[0]=(cooldown[0]-dt).coerceAtLeast(0f)
        advanceVolleys(s,dt)
        val q=s.pose.rotation().conjugate()
        val contacts=hostileContacts(s)
        val candidates=contacts.map{
            val local=Vector3((it.position.x-s.pose.x).toFloat(),(it.position.y-s.pose.y).toFloat(),(it.position.z-s.pose.z).toFloat()).scl(1f/ShipScale.sceneMetresPerUnit)
            q.transform(local)
            TurretRig.Candidate(it.id,local,it.distance(s.pose).toFloat(),shipKind(it.modelIndex,it.civilian))
        }
        syncCrew(s)
        val focus=storyFocus?.takeIf{id->contacts.any{it.id==id}}
        if(focus==null)storyFocus=null
        turrets.advanceAssigned(candidates,focus,dt,allowFallback=automatic||s.retreatActive)
        val player=CombatTarget(-1,"M7",ShipScale.fromMetres(s.pose.x),ShipScale.fromMetres(s.pose.y),ShipScale.fromMetres(s.pose.z),hp=s.hp,faction=-1)
        val defenders=s.fighters.attackableTargets(s)
        for(shot in storyDefense.advance(contacts,listOf(player)+defenders,dt)){
            if(s.hp<=0)break
            shotAudio(shot.type,true)
            val damage=shot.damage
            val shooter=contacts.firstOrNull{it.id==shot.sourceId}?:continue
            if(shot.targetId!=player.id){
                val fighter=defenders.firstOrNull{it.id==shot.targetId}?:continue
                flashes.add(Pulse(fighter.id,false,muzzles=shot.muzzles,type=shot.type,fixedTarget=TurretRig.Muzzle(fighter.x,fighter.y,fighter.z)).from(shooter) to .26f)
                if(s.fighters.damageDefender(s,fighter.id,damage))
                    impact(shot.type.family,shot.type.mount.ordinal,HitLayer.HULL,false,Vector3(fighter.x,fighter.y,fighter.z))
                continue
            }
            s.recovery.onDamage(s)
            val absorbed=minOf(s.shield,damage)
            s.shield-=absorbed
            val dir=shot.muzzles.firstOrNull()?.let{Vector3(it.x-player.x,it.y-player.y,it.z-player.z)}?:Vector3(0f,0f,1f)
            q.transform(dir);dir.nor()
            if(absorbed>0)impact(shot.type.family,shot.type.mount.ordinal,HitLayer.SHIELD,true,dir)
            val contact=s.applyHullImpact(damage-absorbed,dir)
            if(damage>absorbed)impact(shot.type.family,shot.type.mount.ordinal,HitLayer.HULL,true,dir,contact)
            val shieldPoint=if(contact==null&&absorbed>0)TurretRig.Muzzle(dir.x*com.astraquor.game.render.ShieldField.X,dir.y*com.astraquor.game.render.ShieldField.Y,dir.z*com.astraquor.game.render.ShieldField.Z) else null
            flashes.add(Pulse(shooter.id,true,muzzles=shot.muzzles,type=shot.type,hullContact=contact,shieldContact=shieldPoint).from(shooter) to .26f)
            if(s.hp==0){s.stopFlight();s.log("Сюжет: M7 потерял боеспособность")}
        }
        if((!automatic&&!s.retreatActive)||s.hp<=0||s.wormhole.active||s.docking.locked)return
        for(i in turrets.snapshot.indices){
            val id=turrets.snapshot[i].targetId?:continue
            val candidate=candidates.firstOrNull{it.id==id}?:continue
            val shot=turrets.fireSlot(i,id,candidate.distance,s.weaponEnergy)?:continue
            launch(s,shot,candidate.distance)
        }
    }
    fun advance(s:GameState,seconds:Float){
        if(!s.battle)return
        val dt=seconds.coerceIn(0f,.1f);age+=dt;advanceEffects(dt)
        autoMissileWait=(autoMissileWait-dt).coerceAtLeast(0f)
        cooldown.indices.forEach{cooldown[it]=(cooldown[it]-dt).coerceAtLeast(0f)}
        evade=(evade-dt).coerceAtLeast(0f)

        val incoming=s.targeting.advance(s.pose,dt,s.shipCollisionObstacles(includePlayer=true,includeCombat=false),s::onShipCollision)
        if(!s.battle)return
        military.advance(s.targeting.targets,s.pose,dt,s.trafficContacts)
        for(id in incoming)pendingMilitary[id]=age+1.5f
        s.advanceRecovery(dt)
        advanceVolleys(s,dt)
        for(hit in missiles.advance(s,dt)){
            val id=hit.targetId;val type=hit.type
            val victim=s.targeting.targets.firstOrNull{it.id==id&&it.hp>0}?:continue
            val layer=if(victim.shield>0)HitLayer.SHIELD else HitLayer.HULL
            impact(type.effect,if(type==MissileType.HEAVY)2 else 1,layer,false,Vector3(victim.x,victim.y,victim.z),missileType=type)
            if(type.jam)s.targeting.jam(id)
            if(s.targeting.damage(id,s.upgradedWeaponDamage(type.damage,1),type.shieldBonus)){s.kills++;s.log("Бой: уничтожен "+victim.name)}
        }
        if(s.targeting.selected==null){missiles.cancelPending(s);npcMissiles.reset();s.battle=false;s.log("Бой: учебный бой завершён");return}
        val target=s.targeting.selected
        val focus=if(!automatic)target?.id else s.targeting.manualId
        val q=s.pose.rotation().conjugate()
        val candidates=s.targeting.targets.filter{it.hp>0}.sortedBy{it.id}.map{
            val local=s.targeting.relative(it).scl(com.astraquor.game.render.ShipScale.worldToScene)
            q.transform(local);TurretRig.Candidate(it.id,local,s.targeting.distance(it),shipKind(it.shipClass))
        }
        syncCrew(s)
        val approaching=missileCandidates(s)
        turrets.advanceAssigned(candidates+approaching,focus,dt,allowFallback=automatic||s.retreatActive)
        if(automatic||s.retreatActive){
            for(i in turrets.snapshot.indices){
                val id=turrets.snapshot[i].targetId?:continue
                val candidate=approaching.firstOrNull{it.id==id}?:continue
                intercept(s,i,id,candidate.distance)
            }
        }
        for(hit in npcMissiles.advance(s.targeting.targets,s.pose,dt)){
            var damage=hit.type.damage
            val dir=hit.from
            s.pose.rotation().conjugate().transform(dir)
            if(dir.len2()<.0001f)dir.set(0f,0f,1f) else dir.nor()
            s.recovery.onDamage(s)
            val absorbed=minOf(s.shield,damage);s.shield-=absorbed;damage-=absorbed
            if(absorbed>0)impact(hit.type.effect,1,HitLayer.SHIELD,true,dir,missileType=hit.type)
            val contact=s.applyHullImpact(damage,dir)
            if(damage>0)impact(hit.type.effect,1,HitLayer.HULL,true,dir,contact,hit.type)
            if(s.hp==0){missiles.cancelPending(s);npcMissiles.reset();s.battle=false;s.stopFlight();s.log("Бой: корабль потерял боеспособность");return}
        }
        if(age<2f)return
        advanceTrafficDefense(s,dt)
        // An attack opportunity is fulfilled only by a real, aligned,
        // recharged turret in range; preserve the training encounter's damage balance.
        for(id in pendingMilitary.keys.toList()){
            val attacker=s.targeting.targets.firstOrNull{it.id==id&&it.hp>0}
            if(attacker==null||age>pendingMilitary.getValue(id)){pendingMilitary.remove(id);continue}
            // An encounter opportunity can service distinct independent locks
            // without multiplying the scripted damage against the same victim.
            val firedTargets=mutableSetOf<Int>()
            while(true){
                val shot=military.fireExcept(attacker,firedTargets){cost->s.targeting.spendEnergy(id,cost)}?:break
                firedTargets.add(shot.targetId)
                pendingMilitary.remove(id)
                shotAudio(shot.type,true)
                if(shot.targetId>=SectorTraffic.FIRST_ID){
                    volleys.add(Volley(Pulse(shot.targetId,false,false,shot.muzzles,shot.type).from(attacker),.4f,shot.damage))
                    continue
                }
                if(automatic&&ready(5)&&kotlin.math.abs(s.speed)>80)action(s,5)
                var dmg=if(attacker.loadout!=null)(shot.damage*(if(evade>0f).25f else if(kotlin.math.abs(s.speed)>300).60f else 1f)).toInt() else if(evade>0f)80 else if(kotlin.math.abs(s.speed)>300)190 else 320
                if(s.fighters.interceptAttack(s,attacker,dmg,shot.muzzles))continue
                val dir=attacker?.let{s.targeting.relative(it)}?:Vector3(0f,0f,1f)
                s.pose.rotation().conjugate().transform(dir)
                if(dir.len2()<.0001f)dir.set(0f,0f,1f) else dir.nor()
                s.recovery.onDamage(s)
                val a=minOf(s.shield,dmg);s.shield-=a;dmg-=a
                if(a>0)impact(shot.type.family,shot.type.mount.ordinal,HitLayer.SHIELD,true,dir)
                val contact=s.applyHullImpact(dmg,dir)
                if(dmg>0)impact(shot.type.family,shot.type.mount.ordinal,HitLayer.HULL,true,dir,contact)
                val shieldPoint=if(contact==null&&a>0)TurretRig.Muzzle(dir.x*com.astraquor.game.render.ShieldField.X,dir.y*com.astraquor.game.render.ShieldField.Y,dir.z*com.astraquor.game.render.ShieldField.Z) else null
                flashes.add(Pulse(id,true,muzzles=shot.muzzles,type=shot.type,hullContact=contact,shieldContact=shieldPoint).from(attacker) to .26f)
                if(s.hp==0){missiles.cancelPending(s);npcMissiles.reset();s.battle=false;s.stopFlight();s.log("Бой: корабль потерял боеспособность");return}
            }
        }
        if(automatic||s.retreatActive){
            if(automatic&&!s.retreatActive){
                if(s.hp<18000)action(s,3)
                action(s,4);if(s.autoMissiles&&autoMissileWait<=0f&&missileBlockReason(s)==null)action(s,1)
            }
            // Rotate the first considered slot to avoid starving later mounts at low energy.
            val first=(age*10f).toInt()%turrets.snapshot.size
            for(k in turrets.snapshot.indices){
                val i=(first+k)%turrets.snapshot.size
                val id=turrets.snapshot[i].targetId?:continue
                val victim=s.targeting.targets.firstOrNull{it.id==id&&it.hp>0}?:continue
                val distance=s.targeting.distance(victim)
                val shot=turrets.fireSlot(i,id,distance,s.weaponEnergy)?:continue
                launch(s,shot,distance)
            }
        }
    }
}

