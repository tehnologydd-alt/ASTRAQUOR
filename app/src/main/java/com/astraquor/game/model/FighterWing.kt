package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.*

/** Carrier-local patrol and combat support. The carrier holds position during sorties. */
class FighterWing {
    enum class Kind(val label:String,val speed:Float,val damage:Int,val interval:Float){
        LIGHT("L-F7",340f,90,1.5f), HEAVY("HF-7",240f,210,2.4f)
    }
    enum class Phase { LAUNCH, PATROL, RETURN }
    data class Snapshot(val kind:Kind,val flight:MiningDroneSnapshot)
    private class Craft(val id:Int,val kind:Kind,val path:List<Vector3>,val lengths:FloatArray,val delay:Float){
        var phase=Phase.LAUNCH;var d=0f;var wait=delay;var fire=0f
        val pos=path.first().cpy();val dir=Vector3.Z.cpy()
    }
    companion object { const val COUNT_PER_KIND=2 }
    private val craft=mutableListOf<Craft>()
    private var sector=""
    private var recalling=false
    val active get()=craft.isNotEmpty()
    fun airborne(kind:Kind)=craft.count{it.kind==kind}
    fun status(kind:Kind)=when{
        airborne(kind)==0->"В ангаре"
        craft.any{it.kind==kind&&it.phase==Phase.RETURN}->"Возврат"
        craft.any{it.kind==kind&&it.phase==Phase.LAUNCH}->"Вылет"
        else->"Патруль / бой"
    }
    fun reset(){craft.clear();sector="";recalling=false}
    fun recall(kind:Kind?=null){craft.filter{kind==null||it.kind==kind}.forEach{it.phase=Phase.RETURN;it.wait=0f}}
    private fun clear(a:Vector3,b:Vector3,rocks:List<Pair<Vector3,Float>>):Boolean{
        val d=b.cpy().sub(a)
        return rocks.none{(p,r)->val t=(p.cpy().sub(a).dot(d)/d.len2().coerceAtLeast(.001f)).coerceIn(0f,1f);a.cpy().mulAdd(d,t).dst2(p)<r*r}
    }
    private fun obstacles(s:GameState):List<Pair<Vector3,Float>>{
        val p=s.pose;val inv=p.rotation().conjugate()
        return s.survey.all(s.sector).map{r->inv.transform(Vector3((r.x-p.x).toFloat(),(r.y-p.y).toFloat(),(r.z-p.z).toFloat())) to (r.radiusMetres+35f)}
    }
    fun start(s:GameState,kind:Kind):Boolean{
        if(s.pose.speed!=0||airborne(kind)>0||s.hp<=0)return false
        val rocks=obstacles(s);val unit=ShipScale.sceneMetresPerUnit
        val added=mutableListOf<Craft>()
        for(i in 0 until COUNT_PER_KIND){
            val side=if(i==0)-1 else 1
            val berth=CarrierHangar.berths.first{it.side==side&&it.column==CarrierHangar.COLS-1&&it.row==kind.ordinal&&it.deck==1}
            val a=Vector3(berth.x*unit,(berth.y+.12f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.16f)*unit,a.y,a.z)
            val exit=Vector3(side*550f,a.y,a.z)
            val end=Vector3(side*(1050f+kind.ordinal*250f),240f+kind.ordinal*170f,450f+kind.ordinal*300f)
            val path=listOf(a,mouth,exit,end)
            if(!path.zipWithNext().all{(p,q)->clear(p,q,rocks)})return false
            val lengths=FloatArray(path.size)
            for(k in 1 until path.size)lengths[k]=lengths[k-1]+path[k].dst(path[k-1])
            added.add(Craft(kind.ordinal*10+i,kind,path,lengths,i*.7f))
        }
        sector=s.sector;craft.addAll(added);return true
    }
    private fun follow(c:Craft,forward:Boolean){
        val i=(1 until c.lengths.size).firstOrNull{c.d<=c.lengths[it]}?:c.lengths.lastIndex
        val t=((c.d-c.lengths[i-1])/(c.lengths[i]-c.lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        c.pos.set(c.path[i-1]).lerp(c.path[i],t)
        c.dir.set(c.path[i]).sub(c.path[i-1]).nor().scl(if(forward)1f else -1f)
    }
    fun advance(s:GameState,dt0:Float){
        if(!active)return
        if(s.hp<=0||sector!=s.sector){reset();return}
        val dt=dt0.coerceIn(0f,.1f)
        val iterator=craft.iterator()
        while(iterator.hasNext()){
            val c=iterator.next()
            if(c.wait>0f){c.wait-=dt;continue}
            val total=c.lengths.last()
            when(c.phase){
                Phase.LAUNCH->{c.d=(c.d+c.kind.speed*dt).coerceAtMost(total);follow(c,true);if(c.d>=total)c.phase=Phase.PATROL}
                Phase.RETURN->{c.d=(c.d-c.kind.speed*dt).coerceAtLeast(0f);follow(c,false);if(c.d<=0f)iterator.remove()}
                Phase.PATROL->{
                    // Hold the cleared patrol station; turn to the selected hostile and fire within range.
                    val target=if(s.battle)s.targeting.selected else null
                    if(target!=null){
                        val local=s.pose.rotation().conjugate().transform(s.targeting.relative(target).scl(ShipScale.WORLD_METRES))
                        val delta=local.sub(c.pos)
                        val distance=delta.len()
                        if(distance>.01f)c.dir.set(delta).nor()
                        c.fire=(c.fire-dt).coerceAtLeast(0f)
                        if(distance<=4300f&&c.fire<=0f&&clear(c.pos,c.pos.cpy().mulAdd(c.dir,distance),obstacles(s))){
                            c.fire=c.kind.interval
                            if(s.targeting.damage(target.id,c.kind.damage)){s.kills++;s.log(c.kind.label+": уничтожен "+target.name)}
                        }
                    }
                }
            }
        }
    }
    fun snapshots()=craft.filter{it.wait<=0f}.map{c->Snapshot(c.kind,MiningDroneSnapshot(c.id,c.pos.x,c.pos.y,c.pos.z,c.dir.x,c.dir.y,c.dir.z,false,c.phase==Phase.LAUNCH))}
}
