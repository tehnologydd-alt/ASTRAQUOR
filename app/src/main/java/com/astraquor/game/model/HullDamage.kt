package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Persistent cosmetic damage in native M7 mesh coordinates, never camera coordinates.
 * The combat model supplies actual lost armor/hull points, not shield hits. */
class HullDamage {
    data class Spot(val id:Int,val x:Float,val y:Float,val z:Float,
        val nx:Float,val ny:Float,val nz:Float,val points:Int,val turret:Int=-1)
    private val marks=mutableListOf<Spot>()
    private var nextId=1
    val snapshot:List<Spot> get()=marks.toList()
    fun clear(){marks.clear();nextId=1}

    // Intersect the actual exterior triangles from the attack direction.
    // All scratch vectors are local because the renderer runs on a different thread.
    private fun surface(target:Vector3,outward:Vector3):Pair<Vector3,Vector3>?{
        val origin=target.cpy().mulAdd(outward,20f)
        val direction=outward.cpy().scl(-1f)
        val e1=Vector3();val e2=Vector3();val h=Vector3();val q=Vector3();val delta=Vector3()
        var nearest=Float.POSITIVE_INFINITY
        var normal:Vector3?=null
        for(f in ArkonM7.flightHull.faces){
            e1.set(f.b).sub(f.a);e2.set(f.c).sub(f.a)
            h.set(direction).crs(e2)
            val det=e1.dot(h)
            if(abs(det)<1e-7f)continue
            val inv=1f/det
            delta.set(origin).sub(f.a)
            val u=delta.dot(h)*inv
            if(u<0f||u>1f)continue
            q.set(delta).crs(e1)
            val v=direction.dot(q)*inv
            if(v<0f||u+v>1f)continue
            val t=e2.dot(q)*inv
            if(t<0f||t>=nearest)continue
            nearest=t
            normal=e1.cpy().crs(e2).nor().also{if(it.dot(outward)<0f)it.scl(-1f)}
        }
        return normal?.let{origin.mulAdd(direction,nearest) to it}
    }

    fun record(direction:Vector3,points:Int,loadout:List<TurretType?>):Spot?{
        if(points<=0||!direction.x.isFinite()||!direction.y.isFinite()||!direction.z.isFinite())return null
        val outward=direction.cpy()
        if(outward.len2()<.0001f)outward.set(0f,0f,1f) else outward.nor()
        val id=nextId++
        val angle=id*2.399963f
        val aim=Vector3(.65f*sin(angle),.28f*cos(angle*1.81f),4.2f*cos(angle))
        // Some attacks from above or the flank strike the exposed mounting pads.
        val mounts=ArkonM7.flightHull.hardpoints
        val installed=mounts.indices.filter{loadout.getOrNull(it)!=null}
        val chosen=if(id%4==0&&outward.y>-.18f&&installed.isNotEmpty())installed[(id/4-1)%installed.size] else -1
        if(chosen>=0){val m=mounts[chosen];aim.set(m.x,m.y+TurretRig.PIVOT,m.z)}
        val rayHit=surface(aim,outward)
        // Approximate the exposed turret housing using its actual mount radius.
        // A nearer armored obstruction wins, otherwise anchor soot to the pad.
        val exposed=chosen>=0&&(rayHit==null||rayHit.first.cpy().sub(aim).dot(outward)<mounts[chosen].radius*.8f)
        val hit=(if(exposed)surface(Vector3(aim.x,aim.y,aim.z),Vector3.Y) else rayHit)
            ?:surface(Vector3(),outward)?:return null
        val p=hit.first;val n=hit.second
        val turret=if(exposed)chosen else mounts.indices.firstOrNull{i->
            val m=mounts[i]
            loadout.getOrNull(i)!=null&&n.y>.10f&&abs(m.x-p.x)<m.radius+.12f&&abs(m.z-p.z)<m.radius+.20f&&abs(m.y-p.y)<.3f
        }?:-1
        val contact=Spot(id,p.x,p.y,p.z,n.x,n.y,n.z,points.coerceAtMost(200000),turret)
        val near=marks.indexOfFirst{it.turret==turret&&Vector3(it.x,it.y,it.z).dst2(p)<.15f&&Vector3(it.nx,it.ny,it.nz).dot(n)>.6f}
        if(near>=0){val old=marks[near];marks[near]=old.copy(points=(old.points+points).coerceAtMost(200000));return contact}
        if(marks.size>=LIMIT){
            // Preserve the damage budget when compacting nearby marks.
            val index=marks.indices.minByOrNull{i->Vector3(marks[i].x,marks[i].y,marks[i].z).dst2(p)}?:0
            val old=marks.removeAt(index)
            marks.add(contact.copy(points=(old.points+points).coerceAtMost(200000)))
        }else marks.add(contact)
        return contact
    }

    /** Remove the oldest visible damage as actual armor/hull is repaired.
     * Shield recharge alone cannot change this budget. */
    fun reconcile(missing:Int){
        var excess=(marks.sumOf{it.points}-missing.coerceAtLeast(0)).coerceAtLeast(0)
        while(excess>0&&marks.isNotEmpty()){
            val first=marks.first()
            if(excess>=first.points){excess-=first.points;marks.removeAt(0)}
            else{marks[0]=first.copy(points=first.points-excess);excess=0}
        }
    }
    fun encode()=marks.joinToString(";"){s->listOf(s.id,s.x,s.y,s.z,s.nx,s.ny,s.nz,s.points,s.turret).joinToString(",")}
    fun restore(value:String?){
        clear()
        value.orEmpty().split(';').take(LIMIT).forEach{entry->
            val a=entry.split(',')
            if(a.size!=9)return@forEach
            val id=a[0].toIntOrNull()?.takeIf{it in 1..100000000}?:return@forEach
            val f=(1..6).map{a[it].toFloatOrNull()?.takeIf{n->n.isFinite()}?:return@forEach}
            val points=a[7].toIntOrNull()?.takeIf{it in 1..200000}?:return@forEach
            val turret=a[8].toIntOrNull()?.takeIf{it in -1..8}?:return@forEach
            if(abs(f[0])>4f||abs(f[1])>4f||abs(f[2])>9f)return@forEach
            val n=Vector3(f[3],f[4],f[5])
            if(n.len2()<.1f)return@forEach
            n.nor()
            marks.add(Spot(id,f[0],f[1],f[2],n.x,n.y,n.z,points,turret))
            nextId=max(nextId,id+1)
        }
    }
    companion object{const val LIMIT=24}
}
