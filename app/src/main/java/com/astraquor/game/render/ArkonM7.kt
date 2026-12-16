package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Surface
import com.astraquor.game.render.VektarFleet.Nozzle
import com.astraquor.game.render.VektarFleet.Hardpoint
import com.astraquor.game.render.VektarFleet.Ship

/** Independent player flagship. +Z bow, -Z stern. All components are actual
 * closed mesh volumes, except the deliberately open hangar entrances. */
object ArkonM7 {
    const val NAME="АРКОН-М7"
    const val LENGTH=950
    const val WIDTH=320
    const val HEIGHT=180
    val ship:Ship by lazy{build()}
    private class Mesh{
        val faces=mutableListOf<Face>()
        val nozzles=mutableListOf<Nozzle>()
        val mounts=mutableListOf<Hardpoint>()
        fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface,n:Vector3){
            val cross=b.cpy().sub(a).crs(c.cpy().sub(a))
            if(cross.len2()<1e-12f)return
            faces.add(if(cross.dot(n)>=0f)Face(a,b,c,s) else Face(a,c,b,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface,n:Vector3){tri(a,b,c,s,n);tri(a,c,d,s,n)}
        // Eight-sided structural armor, with broad upper shoulder and lower bevel.
        fun ring(x:Float,y:Float,z:Float,w:Float,h:Float)=listOf(
            v(x-w*.64f,y+h,z),v(x+w*.64f,y+h,z),
            v(x+w,y+h*.34f,z),v(x+w,y-h*.37f,z),
            v(x+w*.62f,y-h,z),v(x-w*.62f,y-h,z),
            v(x-w,y-h*.37f,z),v(x-w,y+h*.34f,z))
        fun loft(rings:List<List<Vector3>>,s:Surface,pattern:Boolean=false){
            for(i in 0 until rings.lastIndex)for(j in 0..7){
                val a=rings[i][j];val b=rings[i][(j+1)%8];val c=rings[i+1][(j+1)%8];val d=rings[i+1][j]
                val n=b.cpy().sub(a).crs(d.cpy().sub(a)).scl(-1f)
                val mat=if(!pattern)s else when(j){
                    0->Surface.ARKON_WHITE
                    1,7->if(i%3==0)Surface.ARKON_ORANGE else Surface.ARKON_WHITE
                    2,6->Surface.ARKON_GRAPHITE
                    3,5->Surface.ARKON_DARK
                    else->Surface.ARKON_GRAPHITE
                }
                quad(a,b,c,d,mat,n)
            }
            for(i in listOf(0,rings.lastIndex)){
                val center=Vector3();rings[i].forEach{center.add(it)};center.scl(.125f)
                for(j in 0..7)tri(center,rings[i][j],rings[i][(j+1)%8],s,v(0f,0f,if(i==0)-1f else 1f))
            }
        }
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(listOf(ring(x,y,z-l*.5f,w*.76f,h*.76f),ring(x,y,z-l*.35f,w,h),
                ring(x,y,z+l*.35f,w,h),ring(x,y,z+l*.5f,w*.76f,h*.76f)),s)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            val a=w/2;val b=h/2;val c=l/2
            fun q(xx:Int,yy:Int,zz:Int)=v(x+xx*a,y+yy*b,z+zz*c)
            quad(q(-1,1,-1),q(1,1,-1),q(1,1,1),q(-1,1,1),s,v(0f,1f,0f))
            quad(q(-1,-1,-1),q(-1,-1,1),q(1,-1,1),q(1,-1,-1),s,v(0f,-1f,0f))
            for(side in listOf(-1,1)){
                quad(q(side,-1,-1),q(side,1,-1),q(side,1,1),q(side,-1,1),s,v(side.toFloat(),0f,0f))
                quad(q(-1,-1,side),q(1,-1,side),q(1,1,side),q(-1,1,side),s,v(0f,0f,side.toFloat()))
            }
        }
        // Side loading bay: separate roof, deck, end walls and dark back.
        // No large solid block or flat painted door in front of the opening.
        fun hangar(side:Int){
            val x=side*1.76f
            box(x,-.59f,.55f,1.16f,.16f,2.15f,Surface.ARKON_GRAPHITE)
            box(x,.60f,.55f,1.16f,.20f,2.15f,Surface.ARKON_WHITE)
            box(side*1.25f,0f,.55f,.15f,1.13f,2.15f,Surface.ARKON_DARK)
            for(z in listOf(-.48f,1.58f)){
                block(x,0f,z,.59f,.63f,.26f,Surface.ARKON_GRAPHITE)
                box(side*2.35f,0f,z,.08f,.92f,.07f,Surface.ARKON_AMBER)
            }
            for(j in 0..6){
                val z=-.30f+j*.28f
                box(x,-.497f,z,.91f,.018f,.035f,Surface.ARKON_ORANGE)
                box(side*2.18f,.475f,z,.20f,.025f,.08f,Surface.ARKON_AMBER)
            }
            box(side*2.30f,-.47f,.55f,.065f,.025f,1.78f,Surface.ARKON_AMBER)
            box(side*2.30f,.48f,.55f,.065f,.025f,1.78f,Surface.ARKON_AMBER)
        }
        // Lateral reactor assembly with three stepped concentric rings.
        fun reactor(side:Int){
            val radii=floatArrayOf(1.02f,.94f,.85f,.76f,.66f,.57f,.45f,.32f)
            val xs=floatArrayOf(1.38f,1.93f,2.18f,2.20f,2.15f,2.19f,2.08f,2.04f)
            val mats=listOf(Surface.ARKON_DARK,Surface.ARKON_WHITE,Surface.ARKON_GRAPHITE,
                Surface.ARKON_BLUE,Surface.ARKON_DARK,Surface.ARKON_BLUE,Surface.ARKON_GRAPHITE)
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/64
                return v(side*xs[k],sin(a)*radii[k],-1.92f+cos(a)*radii[k])
            }
            val n=v(side.toFloat(),0f,0f)
            for(k in mats.indices)for(j in 0 until 64)
                quad(pt(k,j),pt(k,(j+1)%64),pt(k+1,(j+1)%64),pt(k+1,j),
                    if(k==1&&j%8<2)Surface.ARKON_ORANGE else mats[k],n)
            for(j in 0 until 64){
                tri(v(side*xs.last(),0f,-1.92f),pt(7,j),pt(7,(j+1)%64),Surface.ARKON_DARK,n)
                tri(v(side*xs.first(),0f,-1.92f),pt(0,(j+1)%64),pt(0,j),Surface.ARKON_DARK,n.cpy().scl(-1f))
            }
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            val rad=floatArrayOf(1.20f,1.18f,.97f,.82f,.74f,.52f)
            val zz=floatArrayOf(z+.60f*r,z+.15f*r,z,z,z+.14f*r,z+.25f*r)
            val mats=listOf(Surface.ARKON_GRAPHITE,Surface.ARKON_WHITE,Surface.ARKON_BLUE,Surface.ARKON_DARK,Surface.ARKON_DARK)
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/48
                return v(x+cos(a)*rad[k]*r,y+sin(a)*rad[k]*r,zz[k])
            }
            for(k in mats.indices)for(j in 0 until 48){
                val a=pt(k,j);val b=pt(k,(j+1)%48)
                val n=if(k==0)v(a.x-x,a.y-y,0f)else v(0f,0f,-1f)
                quad(a,b,pt(k+1,(j+1)%48),pt(k+1,j),mats[k],n)
            }
            for(j in 0 until 48){
                tri(v(x,y,zz.last()),pt(5,j),pt(5,(j+1)%48),Surface.ARKON_ENGINE,v(0f,0f,-1f))
                tri(v(x,y,zz.first()),pt(0,(j+1)%48),pt(0,j),Surface.ARKON_DARK,v(0f,0f,1f))
            }
            nozzles.add(Nozzle(x,y,z-.016f,r*.77f))
        }
        fun turret(x:Float,y:Float,z:Float,r:Float,id:Int){
            block(x,y+.075f,z,r*1.15f,.10f,r*2.3f,Surface.ARKON_GRAPHITE)
            box(x,y+.18f,z,r*1.5f,.06f,r*1.5f,Surface.ARKON_ORANGE)
            block(x,y+.30f,z,r*.86f,.15f,r*1.55f,Surface.ARKON_WHITE)
            for(side in listOf(-1,1)){
                box(x+side*r*.39f,y+.30f,z+r*.83f,r*.29f,.16f,r*1.5f,Surface.ARKON_DARK)
                box(x+side*r*.39f,y+.30f,z+r*1.57f,r*.21f,.12f,.04f,Surface.ARKON_AMBER)
            }
            mounts.add(Hardpoint("M7_"+id,x,y+.18f,z,r))
        }
        // Geometric trace of the triangular, segmented ASTRAQUOR logo.
        // White M7 registration is drawn with polygon strokes, not a font.
        fun marking(side:Int){
            val x=side*1.505f;val y=.18f;val z=2.95f
            box(side*1.415f,y,2.58f,.17f,.53f,1.45f,Surface.ARKON_GRAPHITE)
            var center=z
            fun pt(u:Float,vv:Float)=v(x,y+vv*.56f,center-side*u*.56f)
            val n=v(side.toFloat(),0f,0f)
            fun poly(vararg a:Float){val ps=a.toList().chunked(2).map{pt(it[0],it[1])};for(i in 1 until ps.lastIndex)tri(ps[0],ps[i],ps[i+1],Surface.MARK,n)}
            poly(0f,.56f,-.16f,.23f,-.055f,.28f,.05f,.40f)
            poly(-.20f,.16f,-.48f,-.38f,-.11f,-.18f,-.22f,-.13f,-.10f,.13f)
            poly(.16f,.22f,.48f,-.38f,.09f,-.19f,.19f,-.10f,.09f,.13f)
            poly(-.08f,.16f,.08f,.16f,.14f,-.10f,0f,-.04f,-.14f,-.10f)
            poly(-.08f,-.18f,.08f,-.18f,0f,-.34f)
            fun stroke(a:Float,b:Float,c:Float,d:Float){
                val dx=c-a;val dy=d-b;val k=.047f/sqrt(dx*dx+dy*dy)
                poly(a-dy*k,b+dx*k,c-dy*k,d+dx*k,c+dy*k,d-dx*k,a+dy*k,b-dx*k)
            }
            // The lettering is read bow-to-stern on each side.
            center=2.30f
            val off=-.28f
            stroke(off-.38f,-.30f,off-.38f,.34f);stroke(off-.38f,.34f,off,-.05f)
            stroke(off,-.05f,off+.38f,.34f);stroke(off+.38f,.34f,off+.38f,-.30f)
            stroke(off+.59f,.34f,off+1.06f,.34f);stroke(off+1.06f,.34f,off+.68f,-.30f)
        }
    }
    private fun build():Ship{
        val m=Mesh()
        // Long angular nose, distinct wide midship shoulder, narrow waist,
        // and broad swept aft wing. Independent from all NPC mesh generators.
        val stations=listOf(
            floatArrayOf(-6.65f,1.24f,.56f,-.05f),
            floatArrayOf(-5.65f,1.60f,.72f,0f),
            floatArrayOf(-3.60f,1.40f,.83f,0f),
            floatArrayOf(-1.80f,1.48f,.92f,0f),
            floatArrayOf(.15f,1.18f,.71f,0f),
            floatArrayOf(2.00f,1.46f,.84f,0f),
            floatArrayOf(4.00f,1.35f,.59f,-.10f),
            floatArrayOf(5.80f,.87f,.40f,-.18f),
            floatArrayOf(7.40f,.26f,.16f,-.25f))
        m.loft(stations.map{m.ring(0f,it[3],it[0],it[1],it[2])},Surface.ARKON_GRAPHITE,true)
        for(side in listOf(-1,1)){
            val x=side.toFloat()
            // Distinct swept rear armor lobes, not detached engine pods.
            m.loft(listOf(m.ring(x*1.73f,-.09f,-6.35f,.48f,.33f),
                m.ring(x*2.03f,0f,-5.35f,.49f,.45f),
                m.ring(x*1.76f,.05f,-3.40f,.55f,.47f),
                m.ring(x*1.24f,.10f,-2.72f,.24f,.29f)),Surface.ARKON_WHITE,true)
            // Split armored prow with amber running lights and blue side strips.
            m.loft(listOf(m.ring(x*.75f,-.12f,2.2f,.58f,.46f),
                m.ring(x*.82f,-.13f,4.25f,.53f,.42f),
                m.ring(x*.47f,-.20f,5.9f,.38f,.25f),
                m.ring(x*.20f,-.27f,7.55f,.12f,.08f)),Surface.ARKON_WHITE,true)
            for(j in 0..3){
                val z=2.55f+j*.57f
                m.block(x*(1.31f-j*.055f),.43f-j*.037f,z,.15f,.17f,.49f,
                    if(j==2)Surface.ARKON_ORANGE else Surface.ARKON_WHITE)
                m.box(x*(1.44f-j*.07f),-.05f,z,.045f,.09f,.40f,Surface.ARKON_BLUE)
                m.box(x*(1.32f-j*.06f),-.49f,z,.05f,.055f,.32f,Surface.ARKON_AMBER)
            }
            m.hangar(side);m.reactor(side)
            // Side cooling louvers on the aft and lower forward modules.
            for((z,y) in listOf(-4.05f to .30f,1.93f to -.47f)){
                val rx=if(z<0f)2.09f else 1.52f
                m.box(x*rx,y,z,.12f,.40f,.96f,Surface.ARKON_DARK)
                for(k in 0..6){
                    val zz=z+(k-3)*.119f
                    m.box(x*(rx+.07f),y,zz,.09f,.32f,.035f,Surface.ARKON_WHITE)
                    m.box(x*(rx+.075f),y,zz+.052f,.04f,.23f,.025f,Surface.ARKON_BLUE)
                }
            }
            for(j in 0..3){
                val z=-5.9f+j*.53f
                m.block(x*1.74f,.46f,z,.34f,.09f,.46f,if(j%2==0)Surface.ARKON_WHITE else Surface.ARKON_ORANGE)
                m.box(x*2.32f,.04f,z,.04f,.055f,.40f,Surface.ARKON_BLUE)
            }
            m.marking(side)
        }
        // Tiered forward deck and central command bridge.
        m.block(0f,.65f,2.55f,.78f,.17f,2.25f,Surface.ARKON_WHITE)
        m.block(0f,.88f,-.92f,.87f,.23f,1.58f,Surface.ARKON_GRAPHITE)
        m.block(0f,1.13f,-1.10f,.68f,.17f,1.10f,Surface.ARKON_WHITE)
        m.block(0f,1.37f,-1.22f,.48f,.12f,.78f,Surface.ARKON_GRAPHITE)
        m.box(0f,1.34f,-.80f,.71f,.12f,.06f,Surface.ARKON_GLASS)
        m.box(0f,1.27f,-.77f,.66f,.042f,.035f,Surface.ARKON_BLUE)
        for(side in listOf(-1,1)){
            m.box(side*.36f,1.27f,-1.22f,.045f,.08f,.57f,Surface.ARKON_BLUE)
            m.box(side*.24f,1.58f,-1.31f,.065f,.35f,.065f,Surface.ARKON_GRAPHITE)
            m.box(side*.24f,1.765f,-1.31f,.085f,.05f,.08f,Surface.ARKON_AMBER)
        }
        m.box(0f,1.64f,-1.48f,.075f,.43f,.075f,Surface.ARKON_WHITE)
        m.box(0f,1.87f,-1.48f,.08f,.05f,.08f,Surface.ARKON_BLUE)
        val positions=listOf(Triple(0f,.83f,3.0f),Triple(0f,.91f,1.45f),
            Triple(-1.20f,.73f,2.10f),Triple(1.20f,.73f,2.10f),
            Triple(-1.62f,.56f,-3.75f),Triple(1.62f,.56f,-3.75f),
            Triple(-1.45f,.55f,-5.45f),Triple(1.45f,.55f,-5.45f),
            Triple(0f,.77f,-4.12f))
        positions.forEachIndexed{i,q->m.turret(q.first,q.second,q.third,if(i<2).33f else .24f,i)}
        // Triple main drives, visibly different from the four NPC fleets.
        m.engine(0f,-.02f,-6.80f,.69f)
        m.engine(-1.35f,-.02f,-6.70f,.47f)
        m.engine(1.35f,-.02f,-6.70f,.47f)
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(NAME,LENGTH,m.faces.toList(),radius,m.nozzles.toList(),m.mounts.toList())
    }
}
