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

    /** Service drone M7: 5.6 m overall, single rear thruster, asymmetric tools.
     * Modelled from the approved service drone orthographic sheet. */
    val repair:VektarFleet.Ship by lazy{
        val m=Mesh()
        // Short chamfered industrial chassis with a raised roof and angled sensor nose.
        m.loft(0f,listOf(Section(-2.05f,.67f,.51f),Section(-1.70f,1.01f,.67f),
            Section(-1.20f,1.10f,.78f),Section(.25f,1.10f,.78f),Section(.87f,.98f,.68f),
            Section(1.23f,.77f,.46f),Section(1.33f,.62f,.39f)),steel,gray,dark)
        m.plate(0f,.795f,-.35f,1.25f,1.04f,gray,.047f)
        m.badge(0f,.847f,-.37f,.57f)
        m.panel(listOf(v(-.59f,.78f,.22f),v(.59f,.78f,.22f),v(.52f,.70f,.82f),
            v(-.52f,.70f,.82f)),.055f,steel,.035f)
        m.vent(0f,.735f,.61f,.48f,.25f)
        m.plate(0f,.65f,-1.52f,.58f,.32f,recess,.038f)
        for(s in listOf(-1f,1f)){
            // Distinct orange shoulder plates follow the sloping front armour.
            m.panel(listOf(v(s*.57f,.81f,-.36f),v(s*.85f,.79f,-.28f),v(s*1.02f,.71f,.44f),
                v(s*.85f,.71f,.79f),v(s*.59f,.78f,.57f)),.085f,orange,.045f)
            m.panel(listOf(v(s*.58f,.73f,-1.38f),v(s*.84f,.69f,-1.32f),v(s*.98f,.77f,-.91f),
                v(s*.60f,.81f,-.83f)),.055f,gray,.035f)
            m.bolts(s*.47f,.845f,.22f)
            m.bolts(s*.47f,.845f,-.67f)
            // Side-mounted removable service packs; bevelled containers and retaining bands.
            val x=s*1.16f
            m.loft(x,listOf(Section(-1.51f,.23f,.31f,-.06f),Section(-1.32f,.38f,.40f,-.06f),
                Section(-.32f,.38f,.40f,-.06f),Section(-.12f,.26f,.31f,-.06f)),gray,gray,dark)
            for(z in listOf(-1.27f,-.34f)){
                m.block(x,-.06f,z,.77f,.84f,.16f,orange)
            }
            m.plate(x,.355f,-.78f,.47f,.62f,steel,.045f)
            m.block(x,-.09f,-.08f,.36f,.15f,.045f,blue)
            m.block(s*1.035f,.24f,-1.60f,.21f,.22f,.49f,rim)
            m.lens(s*1.07f,.29f,-1.30f,.067f)
            // Raised side maintenance hatch and crossed tool markings.
            val px=s*1.558f
            m.block(s*1.49f,-.055f,-.80f,.12f,.42f,.62f,dark)
            fun sign(y:Float,z:Float)=v(px,y,z)
            fun stripe(y0:Float,z0:Float,y1:Float,z1:Float,w:Float){
                val dy=y1-y0;val dz=z1-z0;val len=sqrt(dy*dy+dz*dz)
                val a=-dz/len*w;val d=dy/len*w
                m.quad(sign(y0+a,z0+d),sign(y1+a,z1+d),sign(y1-a,z1-d),sign(y0-a,z0-d),mark)
            }
            stripe(-.19f,-1.00f,.12f,-.61f,.025f)
            stripe(-.19f,-.61f,.12f,-1.00f,.025f)
            for(z in listOf(-.61f,-1.00f)){
                val direction=if(z<-.8f)-1f else 1f
                stripe(.10f,z,.18f,z+direction*.035f,.027f)
                stripe(.10f,z,.18f,z-direction*.045f,.027f)
            }
            m.block(s*.78f,-.48f,.92f,.21f,.12f,.17f,amber)
            // Joint bearings on the shoulders, elbow, wrist and hydraulic pistons.
            val shoulder=v(s*.95f,-.10f,1.04f)
            val elbow=v(s*1.23f,-.25f,1.63f)
            val wrist=v(s*1.17f,-.44f,2.18f)
            for((a,d) in listOf(shoulder to elbow,elbow to wrist)){
                m.segment(a,d,.24f,.23f,gray)
                m.segment(a.cpy().add(0f,.09f,0f),d.cpy().add(0f,.09f,0f),.16f,.13f,steel)
                m.radial(a.cpy().add(s*.13f,-.04f,0f),d.cpy().add(s*.13f,-.04f,0f),.047f,.047f,rim,16)
            }
            for(j in listOf(shoulder,elbow,wrist)){
                m.radial(j.cpy().add(-.15f,0f,0f),j.cpy().add(.15f,0f,0f),.19f,.19f,gray,24)
                m.radial(j.cpy().add(s*.15f,0f,0f),j.cpy().add(s*.18f,0f,0f),.145f,.145f,edge,24)
                m.radial(j.cpy().add(s*.18f,0f,0f),j.cpy().add(s*.19f,0f,0f),.087f,.087f,dark,20)
            }
            m.block(s*1.20f,-.10f,1.51f,.23f,.095f,.18f,orange)
        }
        // Left arm: two curved, open gripping jaws, no mining drill.
        val cx=-1.17f;val cy=-.44f
        m.block(cx,cy,2.24f,.31f,.28f,.29f,gray)
        for(s in listOf(-1f,1f)){
            val a=v(cx+s*.105f,cy,2.28f)
            val b=v(cx+s*.25f,cy-.035f,2.43f)
            val c=v(cx+s*.29f,cy-.11f,2.69f)
            val d=v(cx+s*.16f,cy-.13f,2.86f)
            m.segment(a,b,.13f,.12f,rim)
            m.segment(b,c,.12f,.12f,gray)
            m.segment(c,d,.14f,.14f,orange)
            m.radial(b.cpy().add(0f,-.075f,0f),b.cpy().add(0f,.075f,0f),.08f,.08f,edge,16)
        }
        // Right arm: enclosed plasma welding head with ceramic tip and blue working aperture.
        val tx=1.17f;val ty=-.44f
        m.loft(tx,listOf(Section(2.12f,.15f,.15f,ty),Section(2.24f,.245f,.225f,ty),
            Section(2.52f,.245f,.225f,ty),Section(2.64f,.16f,.16f,ty)),gray,gray,dark)
        m.plate(tx,ty+.235f,2.38f,.36f,.20f,orange,.055f)
        m.vent(tx,ty+.235f,2.56f,.22f,.10f)
        m.radial(v(tx,ty,2.59f),v(tx,ty,2.73f),.158f,.125f,rim,24)
        m.radial(v(tx,ty,2.73f),v(tx,ty,2.91f),.125f,.055f,edge,24)
        m.radial(v(tx,ty,2.91f),v(tx,ty,2.94f),.041f,.041f,blue,20)
        // Flexible utility hose, with collars, following the lower side of the arm.
        val hose=listOf(v(1.13f,-.40f,.91f),v(1.35f,-.55f,1.12f),v(1.44f,-.66f,1.49f),
            v(1.38f,-.72f,1.86f),v(1.26f,-.64f,2.24f),v(1.22f,-.54f,2.30f))
        hose.zipWithNext().forEach{(a,d)->m.radial(a,d,.057f,.057f,dark,16)}
        for(i in 1 until hose.lastIndex){val a=hose[i];val d=hose[i+1].cpy().sub(a).nor()
            m.radial(a.cpy().mulAdd(d,-.032f),a.cpy().mulAdd(d,.032f),.069f,.069f,if(i%2==0)orange else rim,16)}
        // Front rectangular optical sensor, recessed into a dark bezel.
        m.block(0f,-.015f,1.335f,.74f,.44f,.15f,dark)
        m.block(0f,-.015f,1.418f,.53f,.27f,.045f,blue)
        m.block(0f,-.31f,1.34f,.19f,.073f,.045f,amber)
        // Raised docking handle with a hollow centre, and its four mechanical fasteners.
        m.plate(0f,.76f,-1.08f,.61f,.43f,orange,.075f)
        for(s in listOf(-1f,1f)){
            m.block(s*.21f,.93f,-1.08f,.10f,.22f,.15f,rim)
            m.radial(v(s*.20f,.84f,-1.22f),v(s*.20f,.865f,-1.22f),.035f,.035f,edge,12)
            m.radial(v(s*.20f,.84f,-.94f),v(s*.20f,.865f,-.94f),.035f,.035f,edge,12)
        }
        m.block(0f,1.06f,-1.08f,.50f,.085f,.14f,edge)
        // One recessed main engine in the centre of the stern.
        m.loft(0f,listOf(Section(-2.31f,.48f,.46f),Section(-2.13f,.61f,.54f),
            Section(-1.84f,.64f,.56f),Section(-1.52f,.61f,.52f)),gray,gray,dark)
        m.nozzle(0f,0f,-2.31f,.43f,true)
        for(i in 0..7){val a=i*PI.toFloat()/4f
            val x=cos(a)*.47f;val y=sin(a)*.47f
            m.radial(v(x,y,-2.31f),v(x,y,-2.42f),.035f,.035f,edge,10)
        }
        // Preserve the exact model length of 5.6 m including tools and nozzle.
        val raw=m.ship("Ремонтный дрон М7",6)
        val scale=5.6f/raw.longitudinalSpan
        fun p(q:Vector3)=q.cpy().scl(scale)
        VektarFleet.Ship(raw.name,6,raw.faces.map{VektarFleet.Face(p(it.a),p(it.b),p(it.c),it.surface)},raw.radius*scale,
            raw.nozzles.map{VektarFleet.Nozzle(it.x*scale,it.y*scale,it.z*scale,it.radius*scale)})
    }
}
