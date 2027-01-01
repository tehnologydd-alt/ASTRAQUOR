package com.astraquor.game.render

import com.astraquor.game.model.HullDamage
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Project the irregular scorch onto actual hull triangles. No floating plane
 * or camera-facing decal; the tiny bias is only for depth fighting. */
internal object HullScorch {
    data class Triangle(val a:Vector3,val b:Vector3,val c:Vector3,val rgb:Int,
        val aa:Float,val ab:Float,val ac:Float)
    private data class P(val x:Float,val y:Float,val z:Float){
        fun mix(b:P,t:Float)=P(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t)
    }
    private data class Ink(val a:P,val b:P,val c:P,val rgb:Int,val aa:Float,val ab:Float,val ac:Float)
    fun radius(s:HullDamage.Spot)=(.18f+.010f*sqrt(s.points.toFloat())).coerceIn(.19f,.63f)

    private fun clip(input:List<P>,distance:(P)->Float):List<P>{
        if(input.isEmpty())return input
        val result=ArrayList<P>(input.size+1)
        var a=input.last();var da=distance(a)
        for(b in input){
            val db=distance(b)
            if((da>=0f)!=(db>=0f))result.add(a.mix(b,(da/(da-db)).coerceIn(0f,1f)))
            if(db>=0f)result.add(b)
            a=b;da=db
        }
        return result
    }
    private fun cross(a:P,b:P,p:P)=(b.x-a.x)*(p.y-a.y)-(b.y-a.y)*(p.x-a.x)

    fun build(s:HullDamage.Spot):List<Triangle>{
        val n=Vector3(s.nx,s.ny,s.nz).nor()
        val u=n.cpy().crs(if(abs(n.y)<.9f)Vector3.Y else Vector3.X).nor()
        val v=n.cpy().crs(u).nor()
        val origin=Vector3(s.x,s.y,s.z)
        val r=radius(s)
        val stretch=1.08f+(s.id%5)*.055f
        val strength=(.58f+s.points/1000f).coerceAtMost(.98f)
        fun rim(i:Int,scale:Float):P{
            val k=i%16
            val t=k*2f*PI.toFloat()/16f
            val rr=r*scale*(.79f+.17f*sin(k*4.37f+s.id*.93f)+.09f*cos(k*2.21f-s.id))
            return P(rr*cos(t)*stretch,rr*sin(t)/stretch,0f)
        }
        val ink=ArrayList<Ink>(80)
        for(i in 0 until 16){
            val a=rim(i,.46f);val b=rim(i+1,.46f)
            val m=rim(i,.72f);val q=rim(i+1,.72f)
            val d=rim(i,1f);val e=rim(i+1,1f)
            ink.add(Ink(P(0f,0f,0f),a,b,0x08090a,strength,strength*.92f,strength*.92f))
            ink.add(Ink(a,m,q,0x241914,strength*.84f,strength*.35f,strength*.35f))
            ink.add(Ink(a,q,b,0x241914,strength*.84f,strength*.35f,strength*.84f))
            ink.add(Ink(m,d,e,0x40332b,strength*.37f,0f,0f))
            ink.add(Ink(m,e,q,0x40332b,strength*.37f,0f,strength*.37f))
        }
        val result=ArrayList<Triangle>()
        val extent=r*1.5f
        // Limit projection to adjacent exterior surfaces, not the opposite side
        // of a thin hull or a distant engine housing.
        val depth=r*.42f
        val delta=Vector3()
        fun project(p:Vector3):P{
            delta.set(p).sub(origin)
            return P(delta.dot(u),delta.dot(v),delta.dot(n))
        }
        for(face in ArkonM7.flightHull.faces){
            val a=project(face.a);val b=project(face.b);val c=project(face.c)
            if(minOf(a.x,b.x,c.x)>extent||maxOf(a.x,b.x,c.x)<-extent||
                minOf(a.y,b.y,c.y)>extent||maxOf(a.y,b.y,c.y)<-extent||
                minOf(a.z,b.z,c.z)>depth||maxOf(a.z,b.z,c.z)<-depth)continue
            val fn=face.b.cpy().sub(face.a).crs(face.c.cpy().sub(face.a)).nor()
            if(abs(fn.dot(n))<.35f)continue
            if(fn.dot(n)<0f)fn.scl(-1f)
            var base=clip(listOf(a,b,c)){it.z+depth}
            base=clip(base){depth-it.z}
            if(base.size<3)continue
            fun world(p:P)=origin.cpy().mulAdd(u,p.x).mulAdd(v,p.y).mulAdd(n,p.z).mulAdd(fn,.002f)
            for(t in ink){
                val area=cross(t.a,t.b,t.c)
                if(area<1e-8f)continue
                var poly=clip(base){cross(t.a,t.b,it)}
                poly=clip(poly){cross(t.b,t.c,it)}
                poly=clip(poly){cross(t.c,t.a,it)}
                if(poly.size<3)continue
                fun alpha(p:P):Float{
                    val wa=cross(t.b,t.c,p)/area
                    val wb=cross(t.c,t.a,p)/area
                    return (wa*t.aa+wb*t.ab+(1f-wa-wb)*t.ac).coerceIn(0f,1f)
                }
                val first=poly[0]
                for(i in 1 until poly.lastIndex){
                    val p=poly[i];val q=poly[i+1]
                    if(abs(cross(first,p,q))<1e-9f)continue
                    result.add(Triangle(world(first),world(p),world(q),t.rgb,alpha(first),alpha(p),alpha(q)))
                }
            }
        }
        return result
    }
}
