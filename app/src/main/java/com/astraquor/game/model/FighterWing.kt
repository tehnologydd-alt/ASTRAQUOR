package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.Quaternion
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.*

/** Fictional carrier fighter sorties and independently timed weapon events.
 * Positions and flight distances are carrier-local metres. */
class FighterWing {
    enum class Kind(val label:String,val speed:Float,val maxHull:Int,val deckSpeed:Float,
        val legacyHull:Int,val gun:Weapon,val gunInterval:Float,val orbitRadius:Float,
        val orbitRate:Float,val tracking:Float){
        LIGHT("L-F7",850f,3000,340f,1200,Weapon.KINETIC,.85f,220f,.95f,6f),
        HEAVY("HF-7",650f,4800,240f,2100,Weapon.LASER,1.7f,390f,.49f,3.5f);
        fun restoredHull(value:Int,legacy:Boolean):Int=if(legacy)
            (value.coerceIn(0,legacyHull).toDouble()*maxHull/legacyHull).roundToInt() else value.coerceIn(0,maxHull)
    }
    enum class Weapon(val damage:Int,val range:Float,val speed:Float){
        KINETIC(210,2800f,4800f), LASER(360,4300f,0f), MISSILE(850,5200f,1800f)
    }
    enum class Phase { LAUNCH, PATROL, REJOIN, RETURN }
    data class Snapshot(val kind:Kind,val flight:MiningDroneSnapshot,val hull:Int=kind.maxHull,val maxHull:Int=kind.maxHull,val roll:Float=0f,val yaw:Float=NpcFlight.yaw(TrafficPoint(flight.dx.toDouble(),flight.dy.toDouble(),flight.dz.toDouble()))){
        fun rotation()=FlightAttitude.rotation(-yaw,NpcFlight.pitch(TrafficPoint(flight.dx.toDouble(),flight.dy.toDouble(),flight.dz.toDouble())),roll)
    }
    data class Shot(val weapon:Weapon,val start:Vector3,val end:Vector3,val progress:Float,val impact:Boolean,val id:Int)
    private data class Enemy(val id:Int,val name:String,val position:Vector3,val training:Boolean)
    private class Round(val id:Int,val weapon:Weapon,val damage:Int,val target:Int,val training:Boolean,
        val start:Vector3,var end:Vector3,val duration:Float){
        var age=0f;var hit=false;var impactAge=0f
        val missile=if(weapon==Weapon.MISSILE)FighterMissileFlight(start,end) else null
    }
    private class Craft(val id:Int,val kind:Kind,val groupId:Int,val groupLane:Int,val groupSlot:Int,val path:List<Vector3>,val lengths:FloatArray,val delay:Float){
        var phase=Phase.LAUNCH;var d=0f;var wait=delay;var fire=0f;var missile=1.2f;var missiles=if(kind==Kind.HEAVY)HEAVY_MISSILES else 0
        val pos=path.first().cpy();val dir=Vector3.Z.cpy();var yaw=0f;var roll=0f
        var targetId:Int?=null
    }
    companion object {
        const val COUNT_PER_KIND=8
        const val MAX_MARK=3
        const val HEAVY_MISSILES=4
        const val MISSILE_INTERVAL=6f
        const val OPERATING_RADIUS=12000f
        private const val DEFENDER_ID=-1000
        val launchSizes=listOf(1,2,4,8)
        fun validLaunchCount(requested:Int,available:Int)=requested>0&&requested<=available
    }
    data class FlightGroup(val id:Int,val kind:Kind,val count:Int,val returning:Boolean,val launching:Boolean){
        val status get()=if(returning)"возврат" else if(launching)"вылет" else "патруль / бой"
    }
    private var nextGroup=1
    private val craft=mutableListOf<Craft>()
    private val attackOrders=mutableMapOf<Kind,Int>()
    fun hasAttackGroup(kind:Kind)=craft.any{it.kind==kind&&(it.phase==Phase.LAUNCH||it.phase==Phase.PATROL)}
    fun orderedTarget(kind:Kind)=attackOrders[kind]
    fun cancelAttack(kind:Kind)=attackOrders.remove(kind)!=null
    internal fun orderAttack(s:GameState,kind:Kind,id:Int):Boolean{
        if(!hasAttackGroup(kind)||enemies(s).none{it.id==id})return false
        attackOrders[kind]=id
        return true
    }
    private fun cleanOrders(){attackOrders.keys.retainAll(Kind.values().filter(::hasAttackGroup).toSet())}
    fun groups(kind:Kind?=null):List<FlightGroup> = craft.filter{kind==null||it.kind==kind}.groupBy{it.groupId}.map{(id,members)->
        FlightGroup(id,members.first().kind,members.size,members.all{it.phase==Phase.REJOIN||it.phase==Phase.RETURN},members.any{it.phase==Phase.LAUNCH})
    }.sortedBy{it.id}
    private val groupAngles=intArrayOf(0,4,2,6,1,5,3,7)
    private fun groupAngle(lane:Int)=groupAngles[lane]*Math.PI/4.0
    private fun recallCraft(c:Craft){
        if(c.phase==Phase.PATROL)c.phase=Phase.REJOIN else if(c.phase==Phase.LAUNCH)c.phase=Phase.RETURN
        c.wait=0f
    }
    fun recallGroup(id:Int):Boolean{
        val members=craft.filter{it.groupId==id}
        members.forEach(::recallCraft);cleanOrders();return members.isNotEmpty()
    }
    private val rounds=mutableListOf<Round>()
    private data class PairRun(val targetId:Int,val pass:FighterPass=FighterPass())
    private val pairRuns=mutableMapOf<Int,PairRun>()
    private val patrolAngles=DoubleArray(Kind.values().size){it*Math.PI}
    private fun point(v:Vector3)=TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble())
    private fun vector(p:TrafficPoint)=Vector3(p.x.toFloat(),p.y.toFloat(),p.z.toFloat())
    private data class HostileFire(val id:Int,val start:Vector3,val end:Vector3,var age:Float=0f)
    private val hostile=mutableListOf<HostileFire>()
    // Each mark is a workshop standard for one class, applied to present
    // and newly assembled airframes; it never changes the NPC fighter fit.
    private val marks=IntArray(Kind.values().size){1}
    fun mark(kind:Kind)=marks[kind.ordinal]
    fun restoreMark(kind:Kind,value:Int){marks[kind.ordinal]=value.coerceIn(1,MAX_MARK)}
    fun resetMarks(){marks.fill(1)}
    internal fun installNextMark(kind:Kind):Boolean{
        if(active||total(kind)==0||mark(kind)>=MAX_MARK)return false
        marks[kind.ordinal]++;rosterDirty=true;return true
    }
    fun speedBonus(kind:Kind,mark:Int=mark(kind))=(mark.coerceIn(1,MAX_MARK)-1)*(if(kind==Kind.LIGHT)10 else 6)
    fun damageBonus(kind:Kind,mark:Int=mark(kind))=(mark.coerceIn(1,MAX_MARK)-1)*(if(kind==Kind.LIGHT)10 else 12)
    fun protectionBonus(kind:Kind,mark:Int=mark(kind))=(mark.coerceIn(1,MAX_MARK)-1)*(if(kind==Kind.LIGHT)8 else 12)
    fun flightSpeed(kind:Kind)=kind.speed*(100+speedBonus(kind))/100f
    fun weaponDamage(kind:Kind,weapon:Weapon)=weapon.damage*(100+damageBonus(kind))/100
    fun protectedDamage(kind:Kind,damage:Int)=((damage.coerceAtLeast(0).toLong()*(100-protectionBonus(kind)))/100).toInt()
    private val hulls=Array(Kind.values().size){k->IntArray(COUNT_PER_KIND){Kind.values()[k].maxHull}}
    private var rosterDirty=false
    fun hull(kind:Kind,index:Int)=hulls[kind.ordinal][index]
    fun total(kind:Kind)=hulls[kind.ordinal].count{it>0}
    fun restoreHull(kind:Kind,index:Int,value:Int){hulls[kind.ordinal][index]=value.coerceIn(0,kind.maxHull)}
    internal fun replaceLost(kind:Kind,quantity:Int):Int{
        if(airborne(kind)>0)return 0
        val slots=hulls[kind.ordinal].indices.filter{hull(kind,it)==0}.take(quantity.coerceAtLeast(0))
        slots.forEach{restoreHull(kind,it,kind.maxHull)}
        if(slots.isNotEmpty())rosterDirty=true
        return slots.size
    }
    fun serviceDocked(warehouse:IntArray):Int{
        var restored=0
        for(k in Kind.values())for(i in 0 until COUNT_PER_KIND){
            if(craft.any{it.id==k.ordinal*100+i})continue
            val points=HangarService.repair(warehouse,hull(k,i),k.maxHull)
            if(points>0){restoreHull(k,i,hull(k,i)+points);rosterDirty=true;restored+=points}
        }
        return restored
    }
    fun freshRoster(){reset();resetMarks();for(kind in Kind.values())hulls[kind.ordinal].fill(kind.maxHull);rosterDirty=true}
    fun consumeRosterChange():Boolean{val dirty=rosterDirty;rosterDirty=false;return dirty}
    private var nextShot=0
    private var sector=""
    val active get()=craft.isNotEmpty()
    fun airborne(kind:Kind)=craft.count{it.kind==kind}
    fun available(kind:Kind)=total(kind)-airborne(kind)
    fun status(kind:Kind)=when{
        airborne(kind)==0->"В ангаре"
        craft.any{it.kind==kind&&(it.phase==Phase.RETURN||it.phase==Phase.REJOIN)}->"Возврат"
        craft.any{it.kind==kind&&it.phase==Phase.LAUNCH}->"Вылет"
        else->"Патруль / бой"
    }
    fun reset(){attackOrders.clear();nextGroup=1;craft.clear();rounds.clear();hostile.clear();pairRuns.clear();patrolAngles.fill(0.0);patrolAngles[Kind.HEAVY.ordinal]=Math.PI;sector=""}
    fun recall(kind:Kind?=null){craft.filter{kind==null||it.kind==kind}.forEach(::recallCraft);cleanOrders()}
    private fun clear(a:Vector3,b:Vector3,rocks:List<Pair<Vector3,Float>>,allowEscape:Boolean=false):Boolean{
        val d=b.cpy().sub(a)
        return rocks.none{(p,r)->if(allowEscape&&a.dst2(p)<r*r&&b.dst2(p)>a.dst2(p))return@none false;val t=(p.cpy().sub(a).dot(d)/d.len2().coerceAtLeast(.001f)).coerceIn(0f,1f);a.cpy().mulAdd(d,t).dst2(p)<r*r}
    }
    private fun obstacles(s:GameState):List<Pair<Vector3,Float>>{
        val p=s.pose;val inv=p.rotation().conjugate()
        return s.survey.all(s.sector).map{r->inv.transform(Vector3((r.x-p.x).toFloat(),(r.y-p.y).toFloat(),(r.z-p.z).toFloat())) to (r.radiusMetres+35f)}
    }
    private fun dockEnvelope(s:GameState):Pair<Vector3,Float>?{
        val station=s.docking.port?.station?.let{s.currentSystem.stations.getOrNull(it)}?:return null
        val p=s.pose
        return p.rotation().conjugate().transform(Vector3((station.x-p.x).toFloat(),(station.y-p.y).toFloat(),(station.z-p.z).toFloat())) to (station.radius.toFloat()+100f)
    }
    private fun openPatrolGoal(goal:Vector3,dock:Pair<Vector3,Float>?):Vector3{
        if(dock==null)return goal
        val (center,radius)=dock
        val outward=center.cpy().scl(-1f)
        if(outward.len2()<1f)outward.set(0f,1f,0f)
        outward.nor()
        val inward=goal.dot(outward)
        if(inward<0f)goal.mulAdd(outward,-2f*inward)
        val missing=radius+100f-center.len()-goal.dot(outward)
        if(missing>0f)goal.mulAdd(outward,missing)
        return goal
    }
    fun start(s:GameState,kind:Kind,count:Int=2):Boolean{
        if(!s.canLaunchFighters(kind)||!validLaunchCount(count,available(kind)))return false
        val lane=(0 until COUNT_PER_KIND).firstOrNull{candidate->craft.none{it.kind==kind&&it.groupLane==candidate}}?:return false
        val groupId=nextGroup
        val rocks=obstacles(s);val unit=ShipScale.sceneMetresPerUnit
        val added=mutableListOf<Craft>()
        val deck=if(kind==Kind.LIGHT)1 else 0
        val slots=hulls[kind.ordinal].indices.filter{slot->hull(kind,slot)>0&&craft.none{it.id==kind.ordinal*100+slot}}.take(count)
        if(slots.size!=count)return false
        for((i,slotId) in slots.withIndex()){
            val side=if(slotId%2==0)-1 else 1
            val slot=slotId/2
            val col=if(slot<3)CarrierHangar.COLS-1 else 0
            val row=slot%3
            val berth=CarrierHangar.berths.first{it.side==side&&it.column==col&&it.row==row&&it.deck==deck}
            val a=Vector3(berth.x*unit,(berth.y+.12f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.16f)*unit,a.y,a.z)
            val exit=Vector3(side*(550f+slot*35f),a.y,a.z)
            val end=Vector3(side*(1050f+kind.ordinal*250f+slot*105f),240f+kind.ordinal*220f+slot*65f,-450f+slot*360f)
            val path=listOf(a,mouth,exit,end)
            if(!path.zipWithNext().all{(p,q)->clear(p,q,rocks)})return false
            val lengths=FloatArray(path.size)
            for(k in 1 until path.size)lengths[k]=lengths[k-1]+path[k].dst(path[k-1])
            added.add(Craft(kind.ordinal*100+slotId,kind,groupId,lane,i,path,lengths,(if(slot==3)2.2f else slot*.32f)/(1f+s.crew.bonus(CrewSkill.FIGHTER_LAUNCH)/100f)))
        }
        sector=s.sector;craft.addAll(added);nextGroup++;return true
    }
    private fun follow(c:Craft,forward:Boolean){
        val i=(1 until c.lengths.size).firstOrNull{c.d<=c.lengths[it]}?:c.lengths.lastIndex
        val t=((c.d-c.lengths[i-1])/(c.lengths[i]-c.lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        c.pos.set(c.path[i-1]).lerp(c.path[i],t)
        c.dir.set(c.path[i]).sub(c.path[i-1]).nor().scl(if(forward)1f else -1f)
        c.yaw=NpcFlight.yaw(point(c.dir),c.yaw);c.roll=0f
    }
    private fun localTarget(s:GameState,t:CombatTarget)=s.pose.rotation().conjugate().transform(s.targeting.relative(t).scl(ShipScale.WORLD_METRES))
    private fun enemies(s:GameState):List<Enemy> {
        val pose=s.pose
        val live=if(s.battle)s.targeting.targets.filter{it.hp>0}.map{Enemy(it.id,it.name,localTarget(s,it),true)}
        else s.trafficContacts.filter{s.hostileToPlayer(it)&&it.hullFraction>0f}.map{
            Enemy(it.id,it.name,pose.rotation().conjugate().transform(Vector3(
                (it.position.x-pose.x).toFloat(),(it.position.y-pose.y).toFloat(),(it.position.z-pose.z).toFloat())),false)
        }
        return live.filter{it.position.len2()<=OPERATING_RADIUS*OPERATING_RADIUS}.sortedBy{it.id}
    }
    /** Expose only fighters in open space, not airframes still inside the bays. */
    fun attackableTargets(s:GameState):List<CombatTarget> {
        val p=s.pose;val rotation=p.rotation()
        return craft.filter{it.wait<=0f&&(it.phase==Phase.PATROL||it.phase==Phase.REJOIN)}.map{c->
            val v=rotation.transform(c.pos.cpy())
            CombatTarget(DEFENDER_ID-c.id,c.kind.label,ShipScale.fromMetres(p.x+v.x),
                ShipScale.fromMetres(p.y+v.y),ShipScale.fromMetres(p.z+v.z),hp=hull(c.kind,c.id%100),
                maxHp=c.kind.maxHull,faction=-1)
        }
    }
    fun damageDefender(s:GameState,targetId:Int,damage:Int)=damageFighter(s,DEFENDER_ID-targetId,damage)
    private fun shoot(c:Craft,w:Weapon,t:Enemy,end:Vector3){
        val side=if(nextShot%2==0)-1f else 1f
        val origin=when(w){
            Weapon.KINETIC->Vector3(side*.97f,-.48f,2.98f)
            Weapon.LASER->Vector3(side*1.65f,-.29f,12.0f)
            Weapon.MISSILE->Vector3(side*2.5f,-.50f,6.9f)
        }
        val start=FlightAttitude.rotation(-c.yaw,NpcFlight.pitch(point(c.dir)),c.roll).transform(origin).add(c.pos)
        val duration=if(w==Weapon.LASER).18f else (start.dst(end)/w.speed).coerceAtLeast(.15f)
        rounds.add(Round(nextShot++,w,weaponDamage(c.kind,w),t.id,t.training,start,end.cpy(),duration))
    }
    fun interceptAttack(s:GameState,attacker:CombatTarget,damage:Int,muzzles:List<TurretRig.Muzzle> = emptyList()):Boolean{
        val from=localTarget(s,attacker)
        val c=craft.filter{it.wait<=0f&&it.phase in listOf(Phase.PATROL,Phase.REJOIN)&&it.pos.dst(from)<1400f&&it.pos.dst(from)<from.len()}
            .minByOrNull{it.pos.dst2(from)}?:return false
        if(!clear(from,c.pos,obstacles(s)))return false
        val muzzle=muzzles.firstOrNull()?.let{m->
            val pose=s.pose
            pose.rotation().conjugate().transform(Vector3(
                m.x*ShipScale.WORLD_METRES-pose.x.toFloat(),m.y*ShipScale.WORLD_METRES-pose.y.toFloat(),m.z*ShipScale.WORLD_METRES-pose.z.toFloat()))
        }?:from
        hostile.add(HostileFire(nextShot++,muzzle,c.pos.cpy()))
        return damageFighter(s,c.id,damage)
    }
    fun damageFighter(s:GameState,id:Int,damage:Int):Boolean{
        val c=craft.firstOrNull{it.id==id}?:return false
        val index=id%100
        val protection=100+s.crew.bonus(CrewSkill.FIGHTER_HULL)
        val incoming=(protectedDamage(c.kind,damage).toLong()*(100-s.crew.bonus(CrewSkill.FIGHTER_SHIELD))/protection).toInt()
        val left=(hull(c.kind,index)-incoming).coerceAtLeast(0)
        if(left==hull(c.kind,index))return false
        restoreHull(c.kind,index,left);rosterDirty=true
        if(left==0){s.emitFighterExplosion(c.pos,(if(c.kind==Kind.LIGHT)com.astraquor.game.render.FighterGeometry.light else com.astraquor.game.render.FighterGeometry.heavy).lengthMeters.toFloat());craft.remove(c);s.log(c.kind.label+"-"+(index+1)+": уничтожен")}
        return true
    }
    private fun move(c:Craft,goal:Vector3,dt:Float,rocks:List<Pair<Vector3,Float>>):Boolean{
        val delta=goal.cpy().sub(c.pos)
        val distance=delta.len()
        if(distance<1f){c.pos.set(goal);return true}
        val step=min(distance,flightSpeed(c.kind)*dt)
        val direct=delta.nor()
        val safe=rocks+listOf(Vector3() to 535f)
        val radial=c.pos.cpy().nor()
        val tangent=radial.cpy().crs(Vector3.Y).nor()
        val directions=listOf(direct,direct.cpy().mulAdd(radial,1.2f).nor(),tangent,tangent.cpy().scl(-1f),
            direct.cpy().add(0f,1.4f,0f).nor(),direct.cpy().add(0f,-1.4f,0f).nor(),radial)
        for(dir in directions){
            if(dir.len2()<.01f)continue
            val nextDir=NpcFlight.velocity(point(c.dir),point(dir),1.0,if(c.kind==Kind.LIGHT)65.0 else 45.0,dt.toDouble())
            val course=vector(nextDir)
            val alignment=course.dot(dir).coerceIn(0f,1f)
            val next=c.pos.cpy().mulAdd(course,step*alignment)
            if(clear(c.pos,next,safe,allowEscape=true)){
                val y=NpcFlight.yaw(nextDir,c.yaw)
                c.roll=NpcFlight.bank(c.roll,c.yaw,y,NpcFlight.pitch(nextDir),dt.toDouble())
                c.yaw=y;c.dir.set(course);c.pos.set(next);return c.pos.dst(goal)<1f
            }
        }
        return false
    }
    fun advance(s:GameState,dt0:Float){
        if(s.hp<=0||sector!=s.sector){reset();return}
        val dt=dt0.coerceIn(0f,.1f)
        val rocks=if(active||rounds.isNotEmpty())obstacles(s) else emptyList()
        hostile.forEach{it.age+=dt};hostile.removeAll{it.age>.54f}
        val live=if(active||rounds.isNotEmpty())enemies(s) else emptyList()
        val dock=if(active||rounds.isNotEmpty())dockEnvelope(s) else null
        val patrolRocks=rocks+listOfNotNull(dock)
        cleanOrders()
        attackOrders.entries.removeAll{(kind,id)->if(live.none{it.id==id}){s.log(kind.label+": цель недоступна · патруль");true}else false}
        val shots=rounds.iterator()
        while(shots.hasNext()){
            val r=shots.next()
            if(r.hit){
                r.impactAge+=dt
                if(r.impactAge>.36f)shots.remove()
                continue
            }
            r.age+=dt
            val target=live.firstOrNull{it.id==r.target&&it.training==r.training}
            val missile=r.missile
            if(missile!=null){
                when(missile.advance(target?.position,dt){a,b->clear(a,b,patrolRocks+listOf(Vector3() to 520f))}){
                    FighterMissileFlight.Result.FLYING->continue
                    FighterMissileFlight.Result.EXPIRED->{
                        s.fighterMissileSelfDestruct(r.id,missile.position);shots.remove();continue
                    }
                    FighterMissileFlight.Result.HIT->r.end=missile.position.cpy()
                }
            }else{
                if(target==null){shots.remove();continue}
                r.end=target.position.cpy()
                if(r.age<r.duration)continue
                if(!clear(r.start,r.end,patrolRocks+listOf(Vector3() to 520f))){shots.remove();continue}
            }
            if(target==null){shots.remove();continue}
            r.hit=true
            val damage=r.damage*(100+s.crew.bonus(CrewSkill.FIGHTER_DAMAGE))/100
            val destroyed=if(target.training)s.targeting.damage(target.id,damage) else s.damagePlayerTraffic(target.id,damage)
            s.crew.award(CrewMember.WALD,if(destroyed)25L else 2L)
            if(destroyed){s.kills++;s.log("Палубная группа: уничтожен "+target.name)}
        }
        if(!active)return
        val formation=craft.filter{it.phase==Phase.PATROL&&it.wait<=0f}.groupBy{it.groupId}
        for(kind in formation.values.map{it.first().kind}.distinct())
            patrolAngles[kind.ordinal]=(patrolAngles[kind.ordinal]+dt*flightSpeed(kind)*.82/10000.0)%(2*Math.PI)
        val assignments=mutableMapOf<Int,Triple<Enemy,FighterPass.Leg,Int>>()
        val activeLeaders=mutableSetOf<Int>()
        val patrolGoals=mutableMapOf<Int,Vector3>()
        for(members in formation.values){
            val group=members.sortedBy{it.groupSlot}
            val kind=group.first().kind
            val lane=group.first().groupLane
            group.forEach{c->
                val i=c.groupSlot
                patrolGoals[c.id]=openPatrolGoal(if(abs(s.pose.speed)>10&&dock==null){
                    val side=if(i%2==0)-1f else 1f
                    val angle=groupAngle(lane)
                    val x=if(lane==0)0f else (sin(angle)*3500.0).toFloat()
                    val z=if(lane==0)0f else ((cos(angle)-1.0)*3500.0).toFloat()
                    val y=if(lane==0)0f else 550f
                    Vector3(x+side*(1250f+i/2*420f+kind.ordinal*650f),350f+kind.ordinal*280f+y,2200f-i/2*420f+z)
                }else vector(fighterPatrolPoint(patrolAngles[kind.ordinal]+groupAngle(lane),i)).add(0f,kind.ordinal*450f,0f),dock)
            }
            if(s.cruiseIntensity>.1f)continue
            for((index,pair) in group.chunked(2).withIndex()){
                val lead=pair.first()
                val target=(attackOrders[kind]?.let{id->live.firstOrNull{it.id==id}}?:live.getOrNull((fighterPairTarget(index*2+lane*2,live.size)+kind.ordinal)%live.size.coerceAtLeast(1)))?:continue
                activeLeaders.add(lead.id)
                val run=pairRuns[lead.id]?.takeIf{it.targetId==target.id}?:PairRun(target.id).also{pairRuns[lead.id]=it}
                val leg=run.pass.leg(point(lead.pos),point(target.position),800.0,4000.0,index+lane)
                pair.forEachIndexed{slot,c->assignments[c.id]=Triple(target,leg,slot)}
            }
        }
        pairRuns.keys.retainAll(activeLeaders)
        val iterator=craft.iterator()
        while(iterator.hasNext()){
            val c=iterator.next()
            if(c.wait>0f){c.wait-=dt;continue}
            val total=c.lengths.last()
            when(c.phase){
                Phase.LAUNCH->{c.d=(c.d+c.kind.deckSpeed*dt*(1f+s.crew.bonus(CrewSkill.FIGHTER_LAUNCH)/100f)).coerceAtMost(total);follow(c,true);if(c.d>=total)c.phase=Phase.PATROL}
                Phase.REJOIN->{
                    val goal=c.path.last()
                    if(move(c,goal,dt*(1f+s.crew.bonus(CrewSkill.FIGHTER_SPEED)/100f),rocks)){c.pos.set(goal);c.d=total;c.phase=Phase.RETURN}
                }
                Phase.RETURN->{c.d=(c.d-c.kind.deckSpeed*dt).coerceAtLeast(0f);follow(c,false);if(c.d<=0f)iterator.remove()}
                Phase.PATROL->{
                    val assignment=assignments[c.id]
                    val target=assignment?.first
                    c.targetId=target?.id
                    c.fire=(c.fire-dt).coerceAtLeast(0f);c.missile=(c.missile-dt).coerceAtLeast(0f)
                    val leg=assignment?.second
                    val goal=if(leg!=null){
                        val slot=assignment!!.third
                        vector(leg.goal+leg.right*(slot*260.0)-leg.forward*(slot*320.0))
                    }else patrolGoals[c.id]?:c.path.last()
                    move(c,goal,dt*(1f+s.crew.bonus(CrewSkill.FIGHTER_SPEED)/100f),patrolRocks)
                    if(target!=null&&leg?.attacking==true){
                        val end=target.position
                        val delta=end.cpy().sub(c.pos)
                        val distance=delta.len()
                        if(distance>1f&&c.dir.dot(delta.nor())>.83f&&clear(c.pos,end,patrolRocks+listOf(Vector3() to 520f))){
                            val w=c.kind.gun
                            if(distance<=w.range&&c.fire<=0f){
                                c.fire=c.kind.gunInterval;shoot(c,w,target,end)
                            }
                            if(c.kind==Kind.HEAVY&&c.missiles>0&&distance<=Weapon.MISSILE.range&&c.missile<=0f){
                                c.missiles--;c.missile=MISSILE_INTERVAL;shoot(c,Weapon.MISSILE,target,end)
                            }
                        }
                    }
                }
            }
        }
    }
    fun snapshots()=craft.filter{it.wait<=0f}.map{c->Snapshot(c.kind,MiningDroneSnapshot(c.id,c.pos.x,c.pos.y,c.pos.z,c.dir.x,c.dir.y,c.dir.z,false,c.phase==Phase.LAUNCH),hull(c.kind,c.id%100),c.kind.maxHull,c.roll,c.yaw)}
    fun shots()=rounds.map{r->
        val m=r.missile
        if(m!=null&&!r.hit)Shot(r.weapon,m.previous.cpy(),m.position.cpy(),1f,false,r.id)
        else Shot(r.weapon,r.start.cpy(),r.end.cpy(),if(r.hit)(r.impactAge/.36f).coerceIn(0f,1f) else (r.age/r.duration).coerceIn(0f,1f),r.hit,r.id)
    }+
        hostile.map{r->Shot(Weapon.LASER,r.start.cpy(),r.end.cpy(),if(r.age<.18f)r.age/.18f else ((r.age-.18f)/.36f).coerceIn(0f,1f),r.age>=.18f,r.id)}
}

/** Finite-distance fighter ordnance; the target may move or disappear.
 * The complete travelled path, not the initial target distance, consumes range. */
internal class FighterMissileFlight(start:Vector3,end:Vector3){
    enum class Result { FLYING,HIT,EXPIRED }
    val position=start.cpy()
    val previous=start.cpy()
    private val direction=end.cpy().sub(start).nor()
    var travelled=0f
        private set
    fun advance(target:Vector3?,seconds:Float,clear:(Vector3,Vector3)->Boolean):Result{
        val weapon=FighterWing.Weapon.MISSILE
        val step=min(weapon.speed*seconds.coerceIn(0f,.1f),(weapon.range-travelled).coerceAtLeast(0f))
        val delta=target?.cpy()?.sub(position)
        val distance=delta?.len()?:Float.POSITIVE_INFINITY
        if(delta!=null&&distance>.001f)direction.set(delta).nor()
        previous.set(position)
        val reach=min(step,distance)
        val next=position.cpy().mulAdd(direction,reach)
        if(!clear(position,next))return Result.EXPIRED
        position.set(next);travelled+=reach
        return when{
            target!=null&&distance<=step->Result.HIT
            travelled>=weapon.range-.001f->Result.EXPIRED
            else->Result.FLYING
        }
    }
}

