package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.VektarFleet.Surface
import kotlin.math.*

/** Independently authored M7 carrier-fighter geometry, +Z bow, dimensions in metres. */
object FighterGeometry {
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

    // Segmented canopy with convex elliptical cross sections and raised frame strips.
    private fun canopy(m:Mesh,sections:List<Section>){
        fun ring(q:Section)=List(13){i->val a=i*PI.toFloat()/12f;v(q.w*cos(a),q.y+q.h*sin(a),q.z)}
        val rings=sections.map(::ring)
        for(i in 0 until rings.lastIndex)for(j in 0 until 12){
            val s=if(j==0||j==11)rim else Surface.ARKON_GLASS
            m.quad(rings[i][j],rings[i][j+1],rings[i+1][j+1],rings[i+1][j],s)
        }
        m.cap(rings.first(),dark);m.cap(rings.last().reversed(),dark)
        for(i in 1 until sections.lastIndex){
            if(i%2==0)continue
            val q=sections[i]
            val a=ring(q.copy(z=q.z-.045f,w=q.w+.025f,h=q.h+.025f))
            val b=ring(q.copy(z=q.z+.045f,w=q.w+.025f,h=q.h+.025f))
            for(j in 0 until 12)m.quad(a[j],a[j+1],b[j+1],b[j],rim)
        }
    }
    private fun wing(m:Mesh,s:Float,heavy:Boolean){
        // The planform is a six-sided swept delta. Top skin, separate bevel and underside.
        val outline=if(heavy)listOf(v(s*1.65f,.55f,4.0f),v(s*3.05f,.48f,2.8f),v(s*6.85f,-.08f,-1.15f),
            v(s*7.02f,-.12f,-2.9f),v(s*4.55f,.08f,-5.1f),v(s*2.10f,.46f,-5.75f))
        else listOf(v(s*.92f,.26f,2.65f),v(s*1.65f,.24f,1.35f),v(s*4.15f,-.12f,-1.62f),
            v(s*4.15f,-.13f,-2.55f),v(s*2.65f,.04f,-3.95f),v(s*1.25f,.23f,-4.35f))
        val center=Vector3();outline.forEach{center.add(it)};center.scl(1f/outline.size)
        val top=outline.map{it.cpy().lerp(center,.08f).add(0f,if(heavy).17f else .10f,0f)}
        val bottom=outline.map{it.cpy().add(0f,if(heavy)-.65f else -.29f,0f)}
        // Keep winding identical for the mirrored wing.
        fun capTop(p:List<Vector3>,mat:Surface){
            val area=p.indices.sumOf{i->val a=p[i];val b=p[(i+1)%p.size];(a.z*b.x-a.x*b.z).toDouble()}
            m.cap(if(area>=0)p else p.reversed(),mat)
        }
        capTop(top,gray);capTop(bottom.reversed(),dark)
        for(i in outline.indices){
            val j=(i+1)%outline.size
            val a=outline[i];val b=outline[j]
            if(s>0){m.quad(a,b,top[j],top[i],if(i==2||i==3)orange else steel);m.quad(a,bottom[i],bottom[j],b,dark)}
            else{m.quad(b,a,top[i],top[j],if(i==2||i==3)orange else steel);m.quad(b,bottom[j],bottom[i],a,dark)}
        }
        // Actual raised armor cells, narrow painted tip and root stripes.
        fun q(u:Float,w:Float):Vector3{
            val a=top[0].cpy().lerp(top[5],w)
            val b=top[2].cpy().lerp(top[3],w)
            return a.lerp(b,u).add(0f,.045f,0f)
        }
        for(i in 0..2)for(j in 0..2){
            val u0=.13f+i*.225f;val u1=u0+.208f
            val w0=.09f+j*.28f;val w1=w0+.26f
            m.panel(listOf(q(u0,w0),q(u1,w0),q(u1,w1),q(u0,w1)),if(heavy).13f else .055f,if(i==0&&j==0)orange else if((i+j)%3==0)steel else gray,.025f)
        }
        m.panel(listOf(q(.80f,.04f),q(.97f,.04f),q(.97f,.96f),q(.80f,.96f)),.075f,orange,.03f)
        val p=q(.62f,.47f)
        m.badge(p.x,p.y+(if(heavy).18f else .105f),p.z,if(heavy).95f else .66f)
        for(i in 0..3){val p0=q(.74f,.18f+i*.19f);m.bolts(p0.x,p0.y+.12f,p0.z)}
        val x=s*(if(heavy)4.75f else 2.65f)
        val z=if(heavy)-2.85f else -2.02f
        m.block(x,if(heavy)-.70f else -.30f,z,if(heavy)1.05f else .54f,if(heavy).47f else .23f,if(heavy)1.52f else .86f,recess)
        m.block(x,if(heavy)-.68f else -.28f,z+(if(heavy).78f else .45f),if(heavy).72f else .36f,.105f,.055f,blue)
    }
    private fun barrel(m:Mesh,x:Float,y:Float,z0:Float,z1:Float,r:Float){
        m.radial(v(x,y,z0),v(x,y,z1),r,r*.81f,rim,16)
        m.radial(v(x,y,z1-.20f),v(x,y,z1+.06f),r*1.20f,r*1.20f,edge,16,false)
        m.radial(v(x,y,z1+.06f),v(x,y,z1+.03f),r*.76f,r*.55f,recess,16)
        for(i in 0..2){val z=z0+(z1-z0)*(.22f+i*.22f);m.radial(v(x,y,z),v(x,y,z+.055f),r*1.16f,r*1.16f,dark,12)}
    }
    private fun enginePod(m:Mesh,x:Float,y:Float,rear:Float,front:Float,r:Float){
        val l=front-rear
        m.loft(x,listOf(Section(rear,r*.90f,r*.90f,y),Section(rear+l*.13f,r*1.17f,r*1.06f,y),
            Section(rear+l*.50f,r*1.17f,r*1.06f,y),Section(rear+l*.80f,r*.94f,r*.80f,y),Section(front,r*.55f,r*.48f,y)),gray,gray,dark)
        m.nozzle(x,y,rear,r*.84f,true)
        m.plate(x,y+r*1.075f,rear+l*.30f,r*1.38f,l*.25f,orange,.08f)
        m.plate(x,y+r*1.075f,rear+l*.55f,r*1.38f,l*.19f,steel,.065f)
        m.vent(x,y+r*.82f,rear+l*.78f,r*.92f,l*.17f)
        for(k in 0..2)m.bolts(x+r*.64f,y+r*1.085f,rear+l*(.23f+k*.12f))
        // Layered aft nozzle bands and a visible bright engine throat.
        for(k in 0..2)m.radial(v(x,y,rear-.08f-k*.08f),v(x,y,rear-.12f-k*.08f),r*.90f,r*.90f,if(k==1)rim else dark,24,false)
    }
    private fun finish(m:Mesh,name:String,length:Int):VektarFleet.Ship{
        val raw=m.ship(name,length)
        val scale=length/raw.longitudinalSpan
        fun p(v:Vector3)=v.cpy().scl(scale)
        return VektarFleet.Ship(name,length,raw.faces.map{VektarFleet.Face(p(it.a),p(it.b),p(it.c),it.surface)},
            raw.radius*scale,raw.nozzles.map{VektarFleet.Nozzle(it.x*scale,it.y*scale,it.z*scale,it.radius*scale)})
    }
    val light:VektarFleet.Ship by lazy{
        val m=Mesh()
        m.loft(0f,listOf(Section(-5.5f,.58f,.46f),Section(-4.3f,.95f,.72f),Section(-2.6f,1.12f,.77f),
            Section(-.8f,1.02f,.70f),Section(1.6f,.77f,.47f),Section(3.6f,.43f,.25f),
            Section(5.65f,.16f,.10f)),steel,gray,dark)
        canopy(m,listOf(Section(-2.0f,.39f,.22f,.74f),Section(-1.35f,.56f,.59f,.72f),
            Section(-.35f,.58f,.64f,.65f),Section(.72f,.44f,.49f,.54f),Section(1.75f,.23f,.15f,.45f)))
        m.plate(0f,.26f,3.42f,.48f,1.05f,steel,.06f)
        m.plate(0f,.13f,4.92f,.25f,.49f,gray,.035f)
        m.plate(0f,.80f,-2.8f,.61f,.85f,gray,.065f)
        m.vent(0f,.74f,-3.85f,.48f,.65f)
        for(s in listOf(-1f,1f)){
            wing(m,s,false)
            enginePod(m,s*1.23f,.02f,-5.64f,-1.70f,.65f)
            m.panel(listOf(v(s*.68f,.53f,1.75f),v(s*.92f,.48f,1.55f),v(s*.47f,.32f,3.85f),v(s*.33f,.31f,3.9f)),.06f,orange,.035f)
            m.block(s*1.15f,-.19f,1.2f,.64f,.45f,1.12f,gray)
            m.block(s*1.15f,-.19f,1.79f,.47f,.25f,.09f,recess)
            m.block(s*1.15f,-.19f,1.85f,.32f,.08f,.04f,blue)
            m.block(s*.86f,-.43f,.52f,.38f,.33f,1.55f,dark)
            barrel(m,s*.86f,-.43f,1.1f,2.63f,.10f)
            m.vent(s*.81f,.57f,-.15f,.20f,.50f)
            for(k in 0..2)m.bolts(s*.46f,.40f,2.10f+k*.28f)
            m.block(s*.95f,-.61f,-2.83f,.38f,.18f,.73f,rim)
        }
        m.block(0f,-.36f,2.0f,.30f,.18f,.54f,dark)
        finish(m,"L-F7 · Лёгкий истребитель",13)
    }
    val heavy:VektarFleet.Ship by lazy{
        val m=Mesh()
        // Taller armored central fuselage with a split projecting bow and layered nacelles.
        m.loft(0f,listOf(Section(-10.7f,.92f,.86f),Section(-8.7f,1.72f,1.27f),Section(-5.0f,2.1f,1.45f),
            Section(-.9f,2.0f,1.38f),Section(2.6f,1.55f,1.08f),Section(5.3f,1.18f,.73f),
            Section(8.8f,.51f,.38f)),gray,gray,dark)
        canopy(m,listOf(Section(-3.2f,.55f,.30f,1.38f),Section(-2.2f,.87f,.85f,1.36f),
            Section(-.7f,.94f,1.01f,1.25f),Section(1.2f,.70f,.77f,1.08f),Section(3.1f,.33f,.19f,.91f)))
        m.plate(0f,.76f,5.05f,1.38f,1.6f,steel,.12f)
        m.plate(0f,1.48f,-4.0f,1.15f,1.10f,steel,.12f)
        m.vent(0f,1.49f,-6.0f,.92f,1.4f)
        for(s in listOf(-1f,1f)){
            wing(m,s,true)
            val x=s*2.22f
            enginePod(m,x,-.60f,-11.5f,-4.35f,1.19f)
            enginePod(m,x,1.80f,-10.7f,-4.7f,.84f)
            m.loft(s*1.52f,listOf(Section(2.3f,1.03f,.76f,-.13f),Section(4.2f,1.08f,.67f,-.13f),
                Section(7.8f,.74f,.44f,-.15f),Section(10.4f,.37f,.27f,-.16f)),steel,gray,dark)
            m.panel(listOf(v(s*.93f,.86f,4.4f),v(s*1.96f,.78f,4.4f),v(s*2.02f,.58f,7.25f),v(s*1.27f,.56f,7.25f)),.12f,orange,.04f)
            m.block(s*2.27f,-.46f,4.5f,1.34f,1.05f,3.35f,gray)
            m.plate(s*2.27f,.10f,4.5f,1.15f,1.95f,steel,.10f)
            for(k in 0..1)barrel(m,s*(1.29f+k*.55f),-.27f,8.6f,11.20f,.19f)
            for(k in 0..1)barrel(m,s*(2.08f+k*.46f),-.47f,5.65f,7.12f,.15f)
            m.block(s*2.80f,.52f,-.1f,1.18f,.72f,2.3f,recess)
            m.block(s*2.80f,.53f,1.07f,.80f,.17f,.06f,blue)
            m.panel(listOf(v(s*1.55f,1.35f,2.7f),v(s*2.48f,.86f,1.85f),v(s*2.55f,.92f,-1.12f),v(s*1.82f,1.45f,-.95f)),.14f,orange,.035f)
            m.vent(s*1.56f,1.49f,-3.45f,.44f,1.22f)
            m.block(s*3.42f,-1.00f,-2.80f,1.12f,.75f,2.23f,gray)
            m.plate(s*3.42f,-.60f,-2.80f,.86f,1.30f,steel,.08f)
            for(k in 0..3)m.bolts(s*1.25f,.75f,4.9f+k*.65f)
        }
        finish(m,"HF-7 «Гарун» · Тяжёлый истребитель",25)
    }
}
