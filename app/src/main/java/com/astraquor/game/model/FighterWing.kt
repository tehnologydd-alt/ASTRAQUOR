package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.Quaternion
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.*

/** Fictional carrier fighter sorties and independently timed weapon events.
 * Carrier remains stationary. Positions and flight distances are carrier-local metres. */
class FighterWing {
    enum class Kind(val label:String,val speed:Float){
        LIGHT("L-F7",340f), HEAVY("HF-7",240f)
    }
    enum class Weapon(val damage:Int,val range:Float,val speed:Float){
        KINETIC(90,4300f,2800f), LASER(145,4300f,0f), MISSILE(360,5200f,1050f)
    }
    enum class Phase { LAUNCH, PATROL, RETURN }
    data class Snapshot(val kind:Kind,val flight:MiningDroneSnapshot)
    data class Shot(val weapon:Weapon,val start:Vector3,val end:Vector3,val progress:Float,val impact:Boolean,val id:Int)
    private class Round(val id:Int,val weapon:Weapon,val target:Int,val start:Vector3,var end:Vector3,val duration:Float){
        var age=0f;var hit=false
    }
    private class Craft(val id:Int,val kind:Kind,val path:List<Vector3>,val lengths:FloatArray,val delay:Float){
        var phase=Phase.LAUNCH;var d=0f;var wait=delay;var fire=0f;var missile=1.2f;var missiles=4
        val pos=path.first().cpy();val dir=Vector3.Z.cpy()
    }
    companion object {
        const val COUNT_PER_KIND=8
        val launchSizes=listOf(2,4,8)
        fun validLaunchCount(requested:Int,available:Int)=requested>0&&requested<=available&&(requested in launchSizes||requested==available)
    }
    private val craft=mutableListOf<Craft>()
    private val rounds=mutableListOf<Round>()
    private var nextShot=0
    private var sector=""
    val active get()=craft.isNotEmpty()
    fun airborne(kind:Kind)=craft.count{it.kind==kind}
    fun available(kind:Kind)=COUNT_PER_KIND-airborne(kind)
    fun status(kind:Kind)=when{
        airborne(kind)==0->"В ангаре"
        craft.any{it.kind==kind&&it.phase==Phase.RETURN}->"Возврат"
        craft.any{it.kind==kind&&it.phase==Phase.LAUNCH}->"Вылет"
        else->"Патруль / бой"
    }
    fun reset(){craft.clear();rounds.clear();sector=""}
    fun recall(kind:Kind?=null){craft.filter{kind==null||it.kind==kind}.forEach{it.phase=Phase.RETURN;it.wait=0f}}
    private fun clear(a:Vector3,b:Vector3,rocks:List<Pair<Vector3,Float>>):Boolean{
        val d=b.cpy().sub(a)
        return rocks.none{(p,r)->val t=(p.cpy().sub(a).dot(d)/d.len2().coerceAtLeast(.001f)).coerceIn(0f,1f);a.cpy().mulAdd(d,t).dst2(p)<r*r}
    }
    private fun obstacles(s:GameState):List<Pair<Vector3,Float>>{
        val p=s.pose;val inv=p.rotation().conjugate()
        return s.survey.all(s.sector).map{r->inv.transform(Vector3((r.x-p.x).toFloat(),(r.y-p.y).toFloat(),(r.z-p.z).toFloat())) to (r.radiusMetres+35f)}
    }
    fun start(s:GameState,kind:Kind,count:Int=2):Boolean{
        if(s.pose.speed!=0||airborne(kind)>0||s.hp<=0||!validLaunchCount(count,available(kind)))return false
        val rocks=obstacles(s);val unit=ShipScale.sceneMetresPerUnit
        val added=mutableListOf<Craft>()
        val deck=if(kind==Kind.LIGHT)1 else 0
        for(i in 0 until count){
            val side=if(i%2==0)-1 else 1
            val slot=i/2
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
            added.add(Craft(kind.ordinal*100+i,kind,path,lengths,if(slot==3)2.2f else slot*.32f))
        }
        sector=s.sector;craft.addAll(added);return true
    }
    private fun follow(c:Craft,forward:Boolean){
        val i=(1 until c.lengths.size).firstOrNull{c.d<=c.lengths[it]}?:c.lengths.lastIndex
        val t=((c.d-c.lengths[i-1])/(c.lengths[i]-c.lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        c.pos.set(c.path[i-1]).lerp(c.path[i],t)
        c.dir.set(c.path[i]).sub(c.path[i-1]).nor().scl(if(forward)1f else -1f)
    }
    private fun localTarget(s:GameState,t:CombatTarget)=s.pose.rotation().conjugate().transform(s.targeting.relative(t).scl(ShipScale.WORLD_METRES))
    private fun shoot(c:Craft,w:Weapon,t:CombatTarget,end:Vector3){
        val side=if(nextShot%2==0)-1f else 1f
        val origin=when(w){
            Weapon.KINETIC->Vector3(side*.97f,-.48f,2.98f)
            Weapon.LASER->Vector3(side*1.65f,-.29f,12.0f)
            Weapon.MISSILE->Vector3(side*2.5f,-.50f,6.9f)
        }
        val start=Quaternion().setFromCross(Vector3.Z,c.dir).transform(origin).add(c.pos)
        val duration=if(w==Weapon.LASER).18f else (start.dst(end)/w.speed).coerceAtLeast(.15f)
        rounds.add(Round(nextShot++,w,t.id,start,end.cpy(),duration))
    }
    fun advance(s:GameState,dt0:Float){
        if(s.hp<=0||sector!=s.sector){reset();return}
        val dt=dt0.coerceIn(0f,.1f)
        val rocks=if(active||rounds.isNotEmpty())obstacles(s) else emptyList()
        val shots=rounds.iterator()
        while(shots.hasNext()){
            val r=shots.next()
            r.age+=dt
            val target=if(s.battle)s.targeting.targets.firstOrNull{it.id==r.target&&it.hp>0} else null
            if(!r.hit){
                if(target==null){shots.remove();continue}
                r.end=localTarget(s,target)
                if(r.age>=r.duration){
                    if(!clear(r.start,r.end,rocks)){shots.remove();continue}
                    r.hit=true
                    if(s.targeting.damage(target.id,r.weapon.damage)){s.kills++;s.log("Палубная группа: уничтожен "+target.name)}
                }
            }
            if(r.age>r.duration+.36f)shots.remove()
        }
        if(!active)return
        val iterator=craft.iterator()
        while(iterator.hasNext()){
            val c=iterator.next()
            if(c.wait>0f){c.wait-=dt;continue}
            val total=c.lengths.last()
            when(c.phase){
                Phase.LAUNCH->{c.d=(c.d+c.kind.speed*dt).coerceAtMost(total);follow(c,true);if(c.d>=total)c.phase=Phase.PATROL}
                Phase.RETURN->{c.d=(c.d-c.kind.speed*dt).coerceAtLeast(0f);follow(c,false);if(c.d<=0f)iterator.remove()}
                Phase.PATROL->{
                    val target=if(s.battle)s.targeting.selected else null
                    c.fire=(c.fire-dt).coerceAtLeast(0f);c.missile=(c.missile-dt).coerceAtLeast(0f)
                    if(target!=null){
                        val end=localTarget(s,target)
                        val delta=end.cpy().sub(c.pos)
                        val distance=delta.len()
                        if(distance>.01f)c.dir.set(delta).nor()
                        if(clear(c.pos,end,rocks)){
                            val w=if(c.kind==Kind.LIGHT)Weapon.KINETIC else Weapon.LASER
                            if(distance<=w.range&&c.fire<=0f){
                                c.fire=if(c.kind==Kind.LIGHT)1.5f else 2.4f
                                shoot(c,w,target,end)
                            }
                            if(c.kind==Kind.HEAVY&&c.missiles>0&&distance<=Weapon.MISSILE.range&&c.missile<=0f){
                                c.missiles--;c.missile=6f;shoot(c,Weapon.MISSILE,target,end)
                            }
                        }
                    }
                }
            }
        }
    }
    fun snapshots()=craft.filter{it.wait<=0f}.map{c->Snapshot(c.kind,MiningDroneSnapshot(c.id,c.pos.x,c.pos.y,c.pos.z,c.dir.x,c.dir.y,c.dir.z,false,c.phase==Phase.LAUNCH))}
    fun shots()=rounds.map{r->Shot(r.weapon,r.start.cpy(),r.end.cpy(),if(r.hit)((r.age-r.duration)/.36f).coerceIn(0f,1f) else (r.age/r.duration).coerceIn(0f,1f),r.hit,r.id)}
}
