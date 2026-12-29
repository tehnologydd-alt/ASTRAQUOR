package com.astraquor.game.render

import com.astraquor.game.model.TurretRig
import com.astraquor.game.model.TurretType
import com.badlogic.gdx.math.Vector3
import java.util.IdentityHashMap
import kotlin.math.abs

/** Self-occlusion in native mesh coordinates, independent of the camera and
 * render magnification. Static hull BVHs and weapon BVHs are reused by all
 * ships of the same model, including off-screen faction battles. */
internal object ShipFireClearance {
    private class Bounds(val lo:Vector3,val hi:Vector3) {
        fun hits(a:Vector3,d:Vector3,length:Float):Boolean {
            var first=0f;var last=length
            for(axis in 0..2){
                val p=component(a,axis);val v=component(d,axis)
                val low=component(lo,axis)-.00001f;val high=component(hi,axis)+.00001f
                if(abs(v)<1e-9f){if(p<low||p>high)return false}
                else {
                    val t0=(low-p)/v;val t1=(high-p)/v
                    first=maxOf(first,minOf(t0,t1));last=minOf(last,maxOf(t0,t1))
                    if(first>last)return false
                }
            }
            return true
        }
    }
    private fun component(v:Vector3,i:Int)=when(i){0->v.x;1->v.y;else->v.z}
    private class Tri(val f:VektarFleet.Face){
        val lo=Vector3(minOf(f.a.x,f.b.x,f.c.x),minOf(f.a.y,f.b.y,f.c.y),minOf(f.a.z,f.b.z,f.c.z))
        val hi=Vector3(maxOf(f.a.x,f.b.x,f.c.x),maxOf(f.a.y,f.b.y,f.c.y),maxOf(f.a.z,f.b.z,f.c.z))
        val e=f.b.cpy().sub(f.a);val g=f.c.cpy().sub(f.a)
        fun hit(a:Vector3,d:Vector3,length:Float):Boolean{
            val px=d.y*g.z-d.z*g.y;val py=d.z*g.x-d.x*g.z;val pz=d.x*g.y-d.y*g.x
            val det=e.x*px+e.y*py+e.z*pz
            if(abs(det)<1e-10f)return false
            val x=a.x-f.a.x;val y=a.y-f.a.y;val z=a.z-f.a.z
            val u=(x*px+y*py+z*pz)/det
            if(u<-.00001f||u>1.00001f)return false
            val qx=y*e.z-z*e.y;val qy=z*e.x-x*e.z;val qz=x*e.y-y*e.x
            val v=(d.x*qx+d.y*qy+d.z*qz)/det
            if(v<-.00001f||u+v>1.00001f)return false
            val t=(g.x*qx+g.y*qy+g.z*qz)/det
            return t>.00002f&&t<length-.00002f
        }
    }
    private class Node(tris:MutableList<Tri>){
        val box:Bounds
        val children:Pair<Node,Node>?
        val leaf:List<Tri>
        init{
            val lo=Vector3(tris.minOf{it.lo.x},tris.minOf{it.lo.y},tris.minOf{it.lo.z})
            val hi=Vector3(tris.maxOf{it.hi.x},tris.maxOf{it.hi.y},tris.maxOf{it.hi.z})
            box=Bounds(lo,hi)
            if(tris.size<=12){leaf=tris;children=null}
            else{
                val extent=hi.cpy().sub(lo)
                val axis=if(extent.x>=extent.y&&extent.x>=extent.z)0 else if(extent.y>=extent.z)1 else 2
                tris.sortWith(Comparator{a,b->
                    java.lang.Float.compare(component(a.lo,axis)+component(a.hi,axis),
                        component(b.lo,axis)+component(b.hi,axis))
                })
                val mid=tris.size/2
                children=Node(tris.subList(0,mid)) to Node(tris.subList(mid,tris.size))
                leaf=emptyList()
            }
        }
        fun hit(a:Vector3,d:Vector3,length:Float):Boolean{
            if(!box.hits(a,d,length))return false
            val c=children
            return if(c!=null)c.first.hit(a,d,length)||c.second.hit(a,d,length) else leaf.any{it.hit(a,d,length)}
        }
    }
    private class Mesh(faces:List<VektarFleet.Face>){
        private val root=if(faces.isEmpty())null else Node(faces.mapTo(ArrayList<Tri>(faces.size),::Tri))
        fun blocks(a:Vector3,b:Vector3,d:Vector3):Boolean{
            d.set(b).sub(a);val len=d.len()
            return len>.00005f&&root?.hit(a,d.scl(1f/len),len)==true
        }
    }
    private class Scratch{
        val direction=Vector3()
        val from=Vector3()
        val to=Vector3()
        val root=Vector3()
    }
    private val scratch=object:ThreadLocal<Scratch>(){
        override fun initialValue()=Scratch()
    }
    private val hulls=IdentityHashMap<VektarFleet.Ship,Mesh>()
    private val weapons=mutableMapOf<TurretType,Pair<Mesh,Mesh>>()
    @Synchronized private fun hull(ship:VektarFleet.Ship,civilianIndex:Int?):Mesh=
        hulls.getOrPut(ship){
            val body=if(civilianIndex!=null)CivilianFleet.hull(ship,civilianIndex) else MilitaryArmament.hull(ship)
            Mesh(body.faces)
        }
    @Synchronized private fun weapon(type:TurretType)=weapons.getOrPut(type){
        Mesh(ArkonM7.head(type).faces) to Mesh(ArkonM7.guns(type).faces)
    }

    /** Test the intended bearing before committing a mount to a target.
     * Neighbors retain their current articulation; the final shot is checked again. */
    fun clearAtBearing(ship:VektarFleet.Ship,slot:Int,mounts:List<VektarFleet.Hardpoint>,
        aims:List<TurretRig.Aim>,target:Vector3,yaw:Float,pitch:Float,civilianIndex:Int?=null):Boolean {
        val bearing=TurretRig.Aim(yaw,pitch)
        return clear(ship,slot,mounts,aims,target,MilitaryArmament.muzzleLocal(mounts[slot],yaw,pitch),civilianIndex,bearing)
    }

    /** Check every barrel, including the part from its pivot to its muzzle.
     * Only the firing assembly itself is excluded; its fixed mount and every
     * other installed, currently articulated weapon remain obstructions. */
    fun clear(ship:VektarFleet.Ship,slot:Int,mounts:List<VektarFleet.Hardpoint>,
        aims:List<TurretRig.Aim>,target:Vector3,tips:List<Vector3>,civilianIndex:Int?=null,bearing:TurretRig.Aim=aims[slot]):Boolean{
        if(tips.isEmpty())return false
        val m=mounts[slot];val a=bearing;val type=m.type?:return false
        val body=hull(ship,civilianIndex)
        val work=scratch.get()!!
        fun blocked(from:Vector3,to:Vector3):Boolean{
            if(body.blocks(from,to,work.direction))return true
            for(j in mounts.indices){
                if(j==slot)continue
                val n=mounts[j];val neighborType=n.type?:continue
                val angle=aims[j];val meshes=weapon(neighborType)
                fun headLocal(p:Vector3,v:Vector3):Vector3{
                    v.set(p).sub(n.x,n.y,n.z)
                    if(n.inverted){v.x=-v.x;v.y=-v.y}
                    return v.rotate(Vector3.Y,-angle.yaw).scl(1f/n.radius)
                }
                val p=headLocal(from,work.from);val q=headLocal(to,work.to)
                if(meshes.first.blocks(p,q,work.direction))return true
                p.rotate(Vector3.X,angle.pitch).add(0f,0f,angle.recoil)
                q.rotate(Vector3.X,angle.pitch).add(0f,0f,angle.recoil)
                if(meshes.second.blocks(p,q,work.direction))return true
            }
            return false
        }
        for((i,tip) in tips.withIndex()){
            val root=work.root.set(type.tips[i].first*m.radius,0f,0f)
                .rotate(Vector3.X,-a.pitch).rotate(Vector3.Y,a.yaw)
            if(m.inverted){root.x=-root.x;root.y=-root.y}
            root.add(m.x,m.y,m.z)
            if(blocked(root,tip)||blocked(tip,target))return false
        }
        return true
    }

    // Exposed for deterministic geometry regression tests without an OpenGL context.
    internal fun segmentBlocked(faces:List<VektarFleet.Face>,a:Vector3,b:Vector3)=Mesh(faces).blocks(a,b,Vector3())
}
