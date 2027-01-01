package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.abs

/** Replace national hull markings with a skull projected onto the upper hull. */
object PirateLivery {
    private data class P(val x:Float,val z:Float)
    private fun cross(a:P,b:P,c:P)=(b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x)
    private fun clip(poly:List<P>,a:P,b:P,sign:Float):List<P>{
        if(poly.isEmpty())return poly
        val out=mutableListOf<P>()
        var prev=poly.last();var dp=cross(a,b,prev)*sign
        for(cur in poly){
            val dc=cross(a,b,cur)*sign
            if((dp>=0f)!=(dc>=0f)){
                val t=dp/(dp-dc)
                out.add(P(prev.x+(cur.x-prev.x)*t,prev.z+(cur.z-prev.z)*t))
            }
            if(dc>=0f)out.add(cur)
            prev=cur;dp=dc
        }
        return out
    }
    fun apply(ship:VektarFleet.Ship):VektarFleet.Ship{
        val hull=ship.faces.filter{it.surface!=VektarFleet.Surface.MARK}
        val mark=ship.faces.filter{it.surface==VektarFleet.Surface.MARK&&it.normal().y>.15f}.flatMap{listOf(it.a,it.b,it.c)}
        val all=if(mark.isEmpty())hull.flatMap{listOf(it.a,it.b,it.c)} else mark
        if(all.isEmpty())return ship
        val xl=all.minOf{it.x};val xr=all.maxOf{it.x};val zl=all.minOf{it.z};val zr=all.maxOf{it.z}
        val cx=(xl+xr)*.5f;val cz=(zl+zr)*.5f
        val size=if(mark.isEmpty())minOf((xr-xl)*.3f,ship.longitudinalSpan*.22f) else maxOf(xr-xl,zr-zl).coerceIn(ship.longitudinalSpan*.09f,ship.longitudinalSpan*.3f)
        if(size<=0f)return ship
        val decals=mutableListOf<VektarFleet.Face>()
        fun projected(p:VektarInsignia.Point)=P(cx+p.x*size,cz-p.y*size)
        for(f in hull){
            val a=P(f.a.x,f.a.z);val b=P(f.b.x,f.b.z);val c=P(f.c.x,f.c.z)
            if(maxOf(a.x,b.x,c.x)<cx-size*.5f||minOf(a.x,b.x,c.x)>cx+size*.5f||
                maxOf(a.z,b.z,c.z)<cz-size*.5f||minOf(a.z,b.z,c.z)>cz+size*.5f)continue
            val n=f.normal()
            if(n.y<=.2f||f.surface.emissive)continue
            val w=cross(a,b,c)
            if(abs(w)<1e-7f)continue
            val sign=if(w>0f)1f else -1f
            fun lift(p:P)=Vector3(p.x,f.a.y-(n.x*(p.x-f.a.x)+n.z*(p.z-f.a.z))/n.y+.004f,p.z)
            for(t in PirateInsignia.triangles){
                var poly=listOf(projected(t.a),projected(t.b),projected(t.c))
                poly=clip(poly,a,b,sign);poly=clip(poly,b,c,sign);poly=clip(poly,c,a,sign)
                for(i in 1 until poly.size-1){
                    val p=poly[0];val q=poly[i];val r=poly[i+1];val area=cross(p,q,r)
                    if(abs(area)<1e-9f)continue
                    val aa=lift(p);val bb=lift(q);val cc=lift(r)
                    decals.add(if(area<0f)VektarFleet.Face(aa,bb,cc,VektarFleet.Surface.MARK) else VektarFleet.Face(aa,cc,bb,VektarFleet.Surface.MARK))
                }
            }
        }
        return ship.copy(faces=hull+decals)
    }
}
