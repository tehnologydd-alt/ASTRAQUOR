package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.VektarFleet.Surface
import kotlin.math.*

/** Actual three-dimensional M7 drone meshes, in metres, reconstructed from the approved sheets.
 * Opaque, independent material groups. No image billboards or box-only silhouettes. */
object DroneGeometry {
    private val steel=Surface.PLATE
    private val gray=Surface.ARKON_GRAPHITE
    private val dark=Surface.ARKON_DARK
    private val orange=Surface.ARKON_ORANGE
    private val edge=Surface.EDGE
    private val recess=Surface.VENT
    private val blue=Surface.ARKON_BLUE
    private val engine=Surface.ARKON_ENGINE
    private val rim=Surface.ARKON_NOZZLE_METAL
    private val liner=Surface.ARKON_NOZZLE_LINER
    private val amber=Surface.ARKON_AMBER
    private val mark=Surface.MARK
    private fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
    private data class Section(val z:Float,val w:Float,val h:Float,val y:Float=0f)
    private class Mesh {
        val faces=mutableListOf<VektarFleet.Face>()
        val nozzles=mutableListOf<VektarFleet.Nozzle>()
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface) {
            if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>1e-10f)faces.add(VektarFleet.Face(a,b,c,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface){tri(a,b,c,s);tri(a,c,d,s)}
        fun cap(points:List<Vector3>,s:Surface){for(i in 1 until points.lastIndex)tri(points[0],points[i],points[i+1],s)}
        fun loft(x:Float,sections:List<Section>,top:Surface,side:Surface=gray,bottom:Surface=dark){
            fun ring(q:Section):List<Vector3>{
                val w=q.w;val h=q.h
                return listOf(v(x-w*.72f,q.y+h,q.z),v(x+w*.72f,q.y+h,q.z),
                    v(x+w,q.y+h*.48f,q.z),v(x+w,q.y-h*.48f,q.z),v(x+w*.72f,q.y-h,q.z),
                    v(x-w*.72f,q.y-h,q.z),v(x-w,q.y-h*.48f,q.z),v(x-w,q.y+h*.48f,q.z))
            }
            val rings=sections.map(::ring)
            cap(rings.first(),side);cap(rings.last().reversed(),side)
            for(i in 0 until rings.lastIndex)for(j in 0..7){
                val k=(j+1)%8
                val mat=when(j){0->top;1,7->side;4->bottom;else->side}
                quad(rings[i][j],rings[i+1][j],rings[i+1][k],rings[i][k],mat)
            }
        }
        /** Raised polygonal armour plates with real sloped bevels, not coplanar decals. */
        fun panel(points:List<Vector3>,thick:Float,s:Surface,bevel:Float=.10f){
            val center=Vector3();points.forEach{center.add(it)};center.scl(1f/points.size)
            val signed=points.indices.sumOf{i->val a=points[i];val b=points[(i+1)%points.size];(a.z*b.x-a.x*b.z).toDouble()}
            val outer=(if(signed>=0.0)points else points.reversed()).map{it.cpy()}
            val upper=outer.map{it.cpy().lerp(center,bevel).add(0f,thick,0f)}
            cap(outer.reversed(),dark);cap(upper,s)
            for(i in outer.indices){val j=(i+1)%outer.size;quad(outer[i],upper[i],upper[j],outer[j],if(s==orange)orange else gray)}
        }
        fun plate(x:Float,y:Float,z:Float,w:Float,l:Float,s:Surface,t:Float=.09f){
            val a=w*.5f;val b=l*.5f;val c=min(a,b)*.23f
            panel(listOf(v(x-a+c,y,z-b),v(x+a-c,y,z-b),v(x+a,y,z-b+c),v(x+a,y,z+b-c),
                v(x+a-c,y,z+b),v(x-a+c,y,z+b),v(x-a,y,z+b-c),v(x-a,y,z-b+c)),t,s,.055f)
        }
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,listOf(Section(z-l/2,w*.43f,h*.43f,y),Section(z-l*.36f,w*.5f,h*.5f,y),
                Section(z+l*.36f,w*.5f,h*.5f,y),Section(z+l/2,w*.43f,h*.43f,y)),s,s,s)
        }
        fun radial(a:Vector3,b:Vector3,ra:Float,rb:Float,s:Surface,n:Int=20,closed:Boolean=true){
            val axis=b.cpy().sub(a).nor()
            val u=axis.cpy().crs(if(abs(axis.y)>.9f)Vector3.X else Vector3.Y).nor()
            val w=axis.cpy().crs(u).nor()
            fun ring(c:Vector3,r:Float)=List(n){i->val k=i*2f*PI.toFloat()/n;c.cpy().mulAdd(u,cos(k)*r).mulAdd(w,sin(k)*r)}
            val p=ring(a,ra);val q=ring(b,rb)
            for(i in 0 until n){val j=(i+1)%n;quad(p[i],p[j],q[j],q[i],s)}
            if(closed){cap(p.reversed(),s);cap(q,s)}
        }
        fun segment(a:Vector3,b:Vector3,w:Float,h:Float,s:Surface){
            val d=b.cpy().sub(a).nor();val u=v(1f,0f,0f).scl(w/2)
            val n=d.cpy().crs(Vector3.X).nor().scl(h/2)
            fun ring(p:Vector3)=listOf(p.cpy().sub(u).sub(n),p.cpy().add(u).sub(n),p.cpy().add(u).add(n),p.cpy().sub(u).add(n))
            val p=ring(a);val q=ring(b)
            cap(p.reversed(),s);cap(q,s);for(i in 0..3){val j=(i+1)%4;quad(p[i],p[j],q[j],q[i],s)}
        }
        fun nozzle(x:Float,y:Float,z:Float,r:Float,round:Boolean){
            val n=if(round)28 else 8
            // The throat must be aft of the closed nacelle cap, otherwise its core is occluded.
            val exit=z-.38f
            val a=v(x,y,z+.025f);val b=v(x,y,exit+.10f);val c=v(x,y,exit)
            radial(a,b,r*.98f,r,rim,n,false)
            radial(b,c,r,r*.86f,edge,n,false)
            radial(c,v(x,y,exit+.19f),r*.70f,r*.55f,liner,n,false)
            radial(v(x,y,exit+.19f),v(x,y,exit+.16f),r*.53f,r*.53f,engine,n)
            nozzles.add(VektarFleet.Nozzle(x,y,exit-.015f,r*.68f))
            if(!round)for(k in -1..1)block(x,y+k*r*.25f,exit+.10f,r*.78f,.06f,.035f,blue)
        }
        fun lens(x:Float,y:Float,z:Float,r:Float){
            radial(v(x,y,z-.22f),v(x,y,z),r*1.20f,r*1.12f,rim,24,false)
            radial(v(x,y,z),v(x,y,z+.06f),r*1.12f,r*.89f,dark,24,false)
            radial(v(x,y,z-.025f),v(x,y,z+.025f),r*.78f,r*.75f,blue,24)
            radial(v(x-r*.18f,y+r*.18f,z+.03f),v(x-r*.18f,y+r*.18f,z+.045f),r*.25f,r*.25f,engine,16)
        }
        fun bolts(x:Float,y:Float,z:Float){radial(v(x,y,z),v(x,y+.035f,z),.065f,.065f,edge,8)}
        fun vent(x:Float,y:Float,z:Float,w:Float,l:Float){
            plate(x,y,z,w,l,recess,.045f)
            for(k in 0..4)plate(x,y+.046f,z-l*.32f+k*l*.16f,w*.76f,l*.045f,rim,.035f)
        }
        fun badge(x:Float,y:Float,z:Float,k:Float){
            fun p(a:Float,b:Float)=v(x+a*k,y,z+b*k)
            tri(p(0f,.72f),p(-.17f,-.08f),p(.17f,-.08f),mark)
            tri(p(-.22f,.07f),p(-.70f,-.24f),p(-.32f,-.15f),mark)
            tri(p(.22f,.07f),p(.70f,-.24f),p(.32f,-.15f),mark)
            tri(p(0f,-.18f),p(-.13f,-.38f),p(0f,-.60f),mark)
            tri(p(0f,-.18f),p(.13f,-.38f),p(0f,-.60f),mark)
            tri(p(-.27f,-.22f),p(-.61f,-.47f),p(-.22f,-.34f),mark)
            tri(p(.27f,-.22f),p(.61f,-.47f),p(.22f,-.34f),mark)
        }
        fun ship(name:String,length:Int):VektarFleet.Ship {
            val r=faces.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())}
            return VektarFleet.Ship(name,length,faces.toList(),r,nozzles.toList())
        }
    }
    val mining:VektarFleet.Ship by lazy{
        val m=Mesh()
        // Broad industrial chassis, sloping front, two separate cargo side pods.
        m.loft(0f,listOf(Section(-4.6f,2.15f,1.23f),Section(-3.9f,2.85f,1.65f),Section(-1.9f,2.95f,1.83f),
            Section(1.05f,2.85f,1.72f),Section(2.55f,2.35f,1.25f),Section(3.15f,1.82f,.93f)),steel,gray,dark)
        // Separate plates follow the actual roof sections instead of crossing the hull.
        m.panel(listOf(v(-1.6f,1.88f,-1.85f),v(1.6f,1.88f,-1.85f),v(1.55f,1.77f,1.01f),v(-1.55f,1.77f,1.01f)),.10f,gray,.025f)
        m.panel(listOf(v(-1.55f,1.77f,1.09f),v(1.55f,1.77f,1.09f),v(1.25f,1.31f,2.52f),v(-1.25f,1.31f,2.52f)),.10f,gray,.025f)
        m.badge(0f,1.985f,-.32f,.98f)
        m.vent(0f,1.83f,-2.8f,1.35f,.95f)
        m.block(0f,.02f,3.13f,1.6f,.90f,.35f,recess)
        m.block(0f,.02f,3.34f,1.13f,.46f,.09f,blue)
        m.block(0f,-1.38f,1.7f,2.6f,.55f,1.55f,dark)
        for(s in listOf(-1f,1f)){
            val x=s*2.80f
            m.loft(x,listOf(Section(-4.15f,.85f,.89f),Section(-3.55f,1.12f,1.20f),Section(-1.8f,1.30f,1.35f),
                Section(.9f,1.31f,1.29f),Section(2.1f,1.0f,1.03f),Section(2.55f,.75f,.78f)),gray,gray,dark)
            // Colour blocks are armour geometry, not luminous material.
            m.panel(listOf(v(s*1.65f,1.64f,.1f),v(s*2.7f,1.44f,.12f),v(s*3.5f,1.30f,.8f),
                v(s*3.12f,1.03f,2.17f),v(s*1.6f,1.17f,2.55f)),.18f,orange,.045f)
            m.loft(s*2.25f,listOf(Section(-4.87f,.77f,.72f,1.0f),Section(-4.22f,1.02f,.89f,1.03f),
                Section(-2.65f,1.07f,.86f,1.12f),Section(-1.4f,.84f,.53f,1.16f)),gray,steel,dark)
            m.plate(s*2.25f,1.96f,-3.37f,1.30f,.68f,orange,.13f)
            m.vent(s*2.25f,1.66f,-1.95f,.83f,.52f)
            m.nozzle(s*2.25f,1.0f,-4.87f,.73f,false)
            m.block(s*3.80f,-.04f,-.25f,.28f,.78f,2.95f,steel)
            m.block(s*3.87f,-.15f,-.48f,.15f,.40f,2.45f,gray)
            m.block(s*3.80f,-.81f,1.55f,.20f,.22f,.41f,amber)
            m.block(s*1.4f,.52f,3.02f,.46f,.22f,.25f,blue)
            m.block(s*1.42f,-.62f,3.07f,.43f,.19f,.17f,amber)
            m.vent(s*2.98f,-.97f,-.5f,.67f,1.40f)
            m.plate(s*2.75f,1.34f,-.82f,1.23f,.95f,gray,.09f)
            for(k in 0..2)m.bolts(s*3.05f,1.48f,-1.25f+k*.35f)
            // Two articulated industrial arms with visible circular bearings.
            val shoulder=v(s*2.78f,-.23f,2.42f);val elbow=v(s*3.25f,-.25f,3.80f);val wrist=v(s*3.25f,-.83f,5.28f)
            for((a,b) in listOf(shoulder to elbow,elbow to wrist)){
                m.segment(a,b,.77f,.68f,dark)
                m.segment(a.cpy().add(0f,.20f,0f),b.cpy().add(0f,.20f,0f),.50f,.34f,steel)
                m.radial(a.cpy().add(s*.32f,0f,0f),b.cpy().add(s*.32f,0f,0f),.11f,.11f,rim,12)
            }
            for(j in listOf(shoulder,elbow,wrist)){
                m.radial(j.cpy().add(-.49f,0f,0f),j.cpy().add(.49f,0f,0f),.46f,.46f,gray,24)
                m.radial(j.cpy().add(s*.49f,0f,0f),j.cpy().add(s*.57f,0f,0f),.33f,.33f,edge,24)
                m.radial(j.cpy().add(s*.57f,0f,0f),j.cpy().add(s*.61f,0f,0f),.16f,.16f,dark,16)
            }
            val ax=s*3.25f;val y=-.83f
            m.loft(ax,listOf(Section(5.02f,.50f,.48f,y),Section(5.30f,.69f,.66f,y),Section(5.91f,.68f,.66f,y),
                Section(6.12f,.52f,.52f,y)),orange,orange,gray)
            for(k in 0..3)m.plate(ax-.43f+k*.28f,y+.66f,5.65f,.13f,.40f,dark,.065f)
            m.radial(v(ax,y,5.98f),v(ax,y,6.22f),.52f,.48f,rim,24)
            m.radial(v(ax,y,6.19f),v(ax,y,7.45f),.44f,.035f,steel,32)
            // Helical cutting ridge on a real taper, two continuous turns.
            fun helix(t:Float,outer:Boolean):Vector3{
                val angle=t*PI.toFloat()*4f;val r=(.44f*(1f-t)+.035f)+(if(outer).12f*(1f-t)+.015f else 0f)
                return v(ax+cos(angle)*r,y+sin(angle)*r,6.20f+t*1.20f+(if(outer).025f else -.025f))
            }
            for(k in 0 until 80){val a=k/80f;val b=(k+1)/80f;m.quad(helix(a,false),helix(b,false),helix(b,true),helix(a,true),edge)}
        }
        m.ship("Добывающий дрон М7",12)
    }
    val scout:VektarFleet.Ship by lazy{
        val m=Mesh()
        // Long narrow wedge, widening at the shoulders, with a low central spine.
        m.loft(0f,listOf(Section(-4.9f,.52f,.48f),Section(-4.0f,.86f,.65f),Section(-2.6f,1.24f,.75f),
            Section(-.9f,1.48f,.78f),Section(.95f,1.29f,.64f),Section(2.5f,.94f,.52f),
            Section(4.0f,.61f,.40f),Section(5.25f,.63f,.40f)),gray,gray,dark)
        m.panel(listOf(v(-.89f,.83f,-1.85f),v(.89f,.83f,-1.85f),v(1.02f,.83f,-.90f),v(-1.02f,.83f,-.90f)),.08f,steel,.025f)
        m.panel(listOf(v(-1.02f,.83f,-.86f),v(1.02f,.83f,-.86f),v(.79f,.69f,.91f),v(-.79f,.69f,.91f)),.08f,steel,.025f)
        m.panel(listOf(v(-.79f,.69f,.97f),v(.79f,.69f,.97f),v(.61f,.57f,2.46f),v(-.61f,.57f,2.46f)),.08f,steel,.025f)
        m.panel(listOf(v(-.61f,.57f,2.53f),v(.61f,.57f,2.53f),v(.44f,.51f,3.15f),v(-.44f,.51f,3.15f)),.08f,steel,.025f)
        m.badge(0f,.926f,-.55f,.70f)
        m.plate(0f,.46f,3.83f,.48f,1.35f,recess,.05f)
        m.plate(0f,.49f,3.55f,.35f,.35f,gray,.08f)
        m.lens(0f,-.01f,5.30f,.33f)
        m.lens(-.43f,-.02f,5.25f,.135f);m.lens(.43f,-.02f,5.25f,.135f)
        m.panel(listOf(v(-.46f,-.39f,4.82f),v(.46f,-.39f,4.82f),v(.35f,-.39f,5.60f),v(-.35f,-.39f,5.60f)),.06f,gray)
        m.loft(0f,listOf(Section(-3.30f,.55f,.30f,.80f),Section(-2.80f,.69f,.41f,.82f),
            Section(-2.0f,.62f,.35f,.84f),Section(-1.64f,.45f,.23f,.78f)),gray,gray,dark)
        m.block(0f,.90f,-1.59f,.75f,.22f,.12f,recess)
        m.block(0f,.92f,-1.51f,.23f,.08f,.045f,blue)
        for(s in listOf(-1f,1f)){
            val x=s*1.56f
            // Integrated narrow mid-body channel and twin rear nacelles.
            m.loft(x,listOf(Section(-5.05f,.58f,.58f),Section(-4.65f,.73f,.68f),Section(-3.10f,.77f,.76f),
                Section(-2.48f,.66f,.61f),Section(-1.45f,.49f,.39f)),gray,gray,dark)
            m.nozzle(x,0f,-5.05f,.58f,true)
            m.plate(x,.76f,-3.72f,.92f,1.18f,steel,.085f)
            m.plate(x,.68f,-4.65f,.77f,.32f,orange,.08f)
            m.vent(x,.44f,-2.05f,.65f,.80f)
            // Swept short wings: angular outer edge, thinner tip, raised orange root.
            val wing=listOf(v(s*1.08f,.28f,1.55f),v(s*1.82f,.33f,.45f),v(s*2.65f,.04f,-.88f),
                v(s*2.59f,-.04f,-2.15f),v(s*1.63f,.24f,-2.50f),v(s*1.09f,.42f,-1.42f))
            m.panel(wing,.20f,gray,.045f)
            val lower=wing.map{it.cpy().add(0f,-.35f,0f)}
            m.cap(lower.reversed(),dark)
            for(i in wing.indices){val j=(i+1)%wing.size;m.quad(wing[i],lower[i],lower[j],wing[j],dark)}
            m.panel(listOf(v(s*1.09f,.50f,1.46f),v(s*1.57f,.53f,.57f),v(s*1.84f,.50f,-.54f),
                v(s*1.47f,.53f,-1.69f),v(s*1.10f,.59f,-1.28f)),.10f,orange,.04f)
            m.panel(listOf(v(s*1.78f,.31f,-.52f),v(s*2.32f,.19f,-.90f),v(s*2.25f,.13f,-1.55f),
                v(s*1.94f,.27f,-1.75f)),.065f,steel)
            m.plate(s*2.04f,.24f,-1.10f,.13f,.48f,recess,.09f)
            m.block(s*1.12f,.05f,1.05f,.12f,.29f,1.35f,recess)
            for(k in 0..2)m.block(s*1.15f,.055f,.60f+k*.39f,.13f,.115f,.27f,blue)
            m.block(s*.82f,-.12f,2.65f,.10f,.13f,.35f,amber)
            m.panel(listOf(v(s*.47f,.43f,3.01f),v(s*.68f,.38f,3.36f),v(s*.55f,.40f,4.68f),v(s*.35f,.40f,4.92f)),.045f,orange)
            for(k in 0..2)m.bolts(s*.62f,.70f,-1.15f+k*.39f)
        }
        m.ship("Дрон-разведчик М7",11)
    }
}
