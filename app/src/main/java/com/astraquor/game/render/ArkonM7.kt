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
    // Digitized by hand from the approved plan/side strip: longitudinal
    // stations, half-width, upper and lower elevations of the core.
    // The outer shoulder and bridge are separate structural volumes.
    data class Station(val z:Float,val width:Float,val top:Float,val bottom:Float)
    internal val profile=listOf(
        Station(-6.80f,.48f,.23f,-.31f),
        Station(-6.15f,.85f,.39f,-.48f),
        Station(-5.25f,1.15f,.60f,-.61f),
        Station(-4.20f,1.37f,.76f,-.74f),
        Station(-3.10f,1.62f,.91f,-.86f),
        Station(-1.92f,1.73f,1.01f,-.96f),
        Station(-.75f,1.47f,.92f,-.89f),
        Station(.55f,1.36f,.85f,-.78f),
        Station(1.75f,1.36f,.77f,-.69f),
        Station(3.10f,1.24f,.66f,-.59f),
        Station(4.45f,1.02f,.51f,-.48f),
        Station(5.65f,.77f,.36f,-.39f),
        Station(6.70f,.48f,.20f,-.29f),
        Station(7.50f,.25f,.07f,-.18f))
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
        // Closed inset armor tiles: independently beveled, on actual
        // sloping face coordinates rather than floating rectangular boxes.
        fun plate(a:Vector3,b:Vector3,c:Vector3,d:Vector3,n:Vector3,s:Surface){
            val normal=n.cpy().nor()
            fun at(u:Float,t:Float)=a.cpy().lerp(b,u).lerp(d.cpy().lerp(c,u),t)
            val base=listOf(at(.035f,.035f),at(.965f,.035f),at(.965f,.965f),at(.035f,.965f))
            val rim=base.map{it.cpy().mulAdd(normal,.014f)}
            val top=listOf(at(.11f,.10f),at(.89f,.10f),at(.89f,.90f),at(.11f,.90f)).map{it.mulAdd(normal,.075f)}
            quad(top[0],top[1],top[2],top[3],s,normal)
            for(i in 0..3){
                val j=(i+1)%4
                val outward=rim[j].cpy().sub(rim[i]).crs(normal)
                val center=top[i].cpy().add(top[j]).scl(.5f).sub(at(.5f,.5f))
                if(outward.dot(center)<0f)outward.scl(-1f)
                quad(rim[i],rim[j],top[j],top[i],Surface.ARKON_GRAPHITE,outward)
                quad(base[i],base[j],rim[j],rim[i],Surface.ARKON_DARK,outward)
            }
            quad(base[3],base[2],base[1],base[0],Surface.ARKON_DARK,normal.cpy().scl(-1f))
        }
        fun skin(rings:List<List<Vector3>>,accent:Int=0){
            loft(rings,Surface.ARKON_DARK)
            for(i in 0 until rings.lastIndex)for(j in 0..7){
                val a=rings[i][j];val b=rings[i][(j+1)%8]
                val c=rings[i+1][(j+1)%8];val d=rings[i+1][j]
                val n=b.cpy().sub(a).crs(d.cpy().sub(a)).scl(-1f).nor()
                val count=if(j==0||j==4)2 else 1
                for(k in 0 until count){
                    val u=k.toFloat()/count;val v=(k+1f)/count
                    val color=when{
                        (j==1||j==7)&&(i+accent)%5==2->Surface.ARKON_ORANGE
                        j==0||j==1||j==7->Surface.ARKON_WHITE
                        j==2||j==6->Surface.ARKON_GRAPHITE
                        else->Surface.ARKON_DARK
                    }
                    plate(a.cpy().lerp(b,u),a.cpy().lerp(b,v),d.cpy().lerp(c,v),d.cpy().lerp(c,u),n,color)
                }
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
            val x=side*1.68f
            // Bay mouth sits inside the broad midship shoulder.
            box(x,-.62f,.62f,1.04f,.17f,2.02f,Surface.ARKON_GRAPHITE)
            block(x,.65f,.62f,.55f,.14f,2.12f,Surface.ARKON_WHITE)
            box(side*1.20f,.03f,.62f,.13f,1.10f,2.04f,Surface.ARKON_DARK)
            for(z in listOf(-.39f,1.63f)){
                block(x,.02f,z,.56f,.66f,.25f,Surface.ARKON_GRAPHITE)
                box(side*2.20f,.04f,z,.06f,.91f,.08f,Surface.ARKON_AMBER)
            }
            // Tapered landing lip and recessed ribbed bay interior.
            val sign=side.toFloat()
            loft(listOf(ring(sign*1.96f,-.70f,-.31f,.28f,.10f),
                ring(sign*2.10f,-.74f,.05f,.40f,.12f),
                ring(sign*2.10f,-.74f,1.20f,.40f,.12f),
                ring(sign*1.96f,-.70f,1.55f,.28f,.10f)),Surface.ARKON_GRAPHITE)
            for(j in 0..6){
                val z=-.20f+j*.25f
                box(x,-.523f,z,.92f,.018f,.043f,Surface.ARKON_ORANGE)
                box(side*1.31f,.02f,z,.08f,1.01f,.085f,Surface.ARKON_GRAPHITE)
                box(side*1.77f,.50f,z,.60f,.025f,.075f,Surface.ARKON_AMBER)
            }
            box(side*2.18f,-.51f,.62f,.065f,.03f,1.70f,Surface.ARKON_AMBER)
            box(side*2.18f,.49f,.62f,.065f,.03f,1.70f,Surface.ARKON_AMBER)
        }
        // Lateral reactor assembly with three stepped concentric rings.
        fun reactor(side:Int){
            val radii=floatArrayOf(1.19f,1.10f,.94f,.81f,.70f,.58f,.43f,.29f)
            val xs=floatArrayOf(1.40f,2.04f,2.36f,2.39f,2.31f,2.34f,2.25f,2.22f)
            val mats=listOf(Surface.ARKON_DARK,Surface.ARKON_WHITE,Surface.ARKON_GRAPHITE,
                Surface.ARKON_BLUE,Surface.ARKON_DARK,Surface.ARKON_BLUE,Surface.ARKON_GRAPHITE)
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/64
                return v(side*xs[k],sin(a)*radii[k],-1.92f+cos(a)*radii[k])
            }
            val n=v(side.toFloat(),0f,0f)
            for(k in mats.indices)for(j in 0 until 64)
                quad(pt(k,j),pt(k,(j+1)%64),pt(k+1,(j+1)%64),pt(k+1,j),
                    if(k==1&&j%8<2)Surface.ARKON_ORANGE else if(k==3&&j%8==0)Surface.ARKON_DARK else mats[k],n)
            // Visible mechanical spokes and central hub in the deep ring.
            for(j in 0..11){
                val a=2f*PI.toFloat()*j/12
                val d=.048f
                fun q(r:Float,ang:Float)=v(side*2.27f,sin(ang)*r,-1.92f+cos(ang)*r)
                quad(q(.29f,a-d),q(.65f,a-d),q(.65f,a+d),q(.29f,a+d),Surface.ARKON_GRAPHITE,n)
            }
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
            block(x,y+.075f,z,r*1.30f,.12f,r*2.6f,Surface.ARKON_GRAPHITE)
            box(x,y+.18f,z,r*1.9f,.06f,r*1.9f,Surface.ARKON_ORANGE)
            block(x,y+.30f,z,r*.96f,.18f,r*1.85f,Surface.ARKON_WHITE)
            for(side in listOf(-1,1)){
                block(x+side*r*.41f,y+.31f,z+r*1.14f,r*.20f,.11f,r*2.35f,Surface.ARKON_DARK)
                box(x+side*r*.41f,y+.31f,z+r*1.67f,r*.30f,.24f,r*.23f,Surface.ARKON_WHITE)
                box(x+side*r*.41f,y+.31f,z+r*2.30f,r*.21f,.12f,.04f,Surface.ARKON_DARK)
            }
            mounts.add(Hardpoint("M7_"+id,x,y+.18f,z,r))
        }
        // Geometric trace of the triangular, segmented ASTRAQUOR logo.
        // White M7 registration is drawn with polygon strokes, not a font.
        fun marking(side:Int){
            val x=side*1.775f;val y=.22f;val z=3.00f
            block(side*1.63f,y,2.64f,.14f,.34f,1.48f,Surface.ARKON_GRAPHITE)
            // Flat emblem carrier is recessed into the bevel, with a dark border.
            box(side*1.72f,y,2.66f,.10f,.49f,1.26f,Surface.ARKON_GRAPHITE)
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
        // The central spine tapers at BOTH ends as in the top projection.
        // The deepest part is the reactor/bridge section, not the stern.
        m.skin(profile.map{m.ring(0f,(it.top+it.bottom)/2,it.z,it.width,(it.top-it.bottom)/2)})
        for(side in listOf(-1,1)){
            val x=side.toFloat()
            // Main shoulder plate: widest near the reactor, long aft taper.
            // Unlike the old parallel rectangular engine pods.
            m.skin(listOf(
                m.ring(x*.82f,-.08f,-6.57f,.28f,.22f),
                m.ring(x*1.10f,-.08f,-5.67f,.42f,.36f),
                m.ring(x*1.46f,-.04f,-4.55f,.47f,.49f),
                m.ring(x*1.74f,-.02f,-3.42f,.53f,.66f),
                m.ring(x*1.86f,.00f,-2.24f,.57f,.82f),
                m.ring(x*1.68f,.03f,-1.10f,.52f,.70f),
                m.ring(x*1.38f,.28f,-.58f,.22f,.36f)),1)
            // Forward side armor tapers into an angular two-pronged nose.
            m.skin(listOf(
                m.ring(x*1.30f,.03f,1.60f,.48f,.64f),
                m.ring(x*1.26f,-.03f,2.38f,.48f,.58f),
                m.ring(x*1.09f,-.07f,3.48f,.44f,.49f),
                m.ring(x*.87f,-.12f,4.50f,.39f,.39f),
                m.ring(x*.67f,-.16f,5.53f,.31f,.30f),
                m.ring(x*.47f,-.15f,6.63f,.22f,.20f),
                m.ring(x*.29f,-.12f,7.56f,.095f,.095f)),2)
            // Separate dark recessed gunmetal channel under the silver rim.
            m.loft(listOf(m.ring(x*.80f,-.36f,2.30f,.73f,.39f),
                m.ring(x*.77f,-.31f,3.70f,.59f,.33f),
                m.ring(x*.54f,-.29f,5.27f,.40f,.25f),
                m.ring(x*.30f,-.18f,7.35f,.12f,.09f)),Surface.ARKON_DARK)
            for(j in 0..4){
                val z=2.54f+j*.78f
                val rx=1.73f-j*.205f
                m.block(x*(rx-.10f),.11f-j*.035f,z,.17f,.13f,.58f,Surface.ARKON_GRAPHITE)
                m.box(x*rx,.095f-j*.035f,z,.065f,.085f,.47f,Surface.ARKON_BLUE)
                m.box(x*(rx-.17f),-.45f+j*.047f,z,.05f,.06f,.43f,Surface.ARKON_AMBER)
            }
            m.hangar(side);m.reactor(side)
            // Large sloped cooling banks below the forward flank and
            // service grilles on the aft shoulder.
            for((z,rx,y) in listOf(Triple(1.97f,1.65f,-.62f),Triple(-3.60f,2.04f,.17f),Triple(-4.70f,1.87f,.13f))){
                m.block(x*(rx-.14f),y,z,.26f,.24f,.82f,Surface.ARKON_GRAPHITE)
                m.box(x*rx,y,z,.09f,.35f,.72f,Surface.ARKON_DARK)
                for(k in 0..5){
                    val zz=z+(k-2.5f)*.115f
                    m.box(x*(rx+.052f),y,zz,.04f,.27f,.041f,Surface.ARKON_BLUE)
                    m.box(x*(rx+.070f),y,zz+.052f,.065f,.30f,.027f,Surface.ARKON_WHITE)
                }
            }
            // Smaller amber windows emphasize the actual capital ship scale.
            for(j in 0..9){
                val z=2.12f+j*.12f
                m.box(x*1.76f,-.30f,z,.04f,.041f,.065f,Surface.ARKON_AMBER)
            }
            // Broad elevated shoulders immediately in front of the reactor.
            m.block(x*1.22f,.76f,-.77f,.46f,.20f,1.04f,Surface.ARKON_GRAPHITE)
            m.block(x*1.28f,.91f,-.77f,.36f,.12f,.83f,Surface.ARKON_ORANGE)
            m.box(x*1.33f,.97f,-.33f,.30f,.07f,.045f,Surface.ARKON_GLASS)
            m.block(x*1.39f,.53f,-4.10f,.41f,.13f,1.18f,Surface.ARKON_WHITE)
            for(j in 0..5){
                val z=-5.72f+j*.31f
                m.box(x*(1.57f+j*.087f),-.045f,z,.05f,.05f,.21f,Surface.ARKON_BLUE)
            }
            m.marking(side)
        }
        // Stepped deck and tall, wide command bridge (side/front reference).
        m.block(0f,.72f,3.02f,.67f,.15f,2.18f,Surface.ARKON_WHITE)
        m.block(0f,.90f,1.02f,.86f,.15f,1.45f,Surface.ARKON_GRAPHITE)
        m.block(0f,1.05f,-1.30f,.91f,.20f,1.62f,Surface.ARKON_GRAPHITE)
        m.block(0f,1.36f,-1.58f,.61f,.23f,.96f,Surface.ARKON_DARK)
        m.block(0f,1.62f,-1.66f,.82f,.14f,1.18f,Surface.ARKON_WHITE)
        m.block(0f,1.79f,-1.72f,.53f,.09f,.76f,Surface.ARKON_GRAPHITE)
        m.box(0f,1.55f,-1.13f,1.17f,.11f,.075f,Surface.ARKON_GLASS)
        for(j in 0..8)m.box((j-4)*.12f,1.53f,-1.087f,.075f,.044f,.018f,Surface.ARKON_BLUE)
        for(side in listOf(-1,1)){
            m.box(side*.71f,1.56f,-1.66f,.055f,.08f,.61f,Surface.ARKON_AMBER)
            m.block(side*.62f,1.80f,-1.86f,.12f,.14f,.25f,Surface.ARKON_ORANGE)
            m.box(side*.62f,2.00f,-1.86f,.065f,.44f,.065f,Surface.ARKON_GRAPHITE)
            m.box(side*.62f,2.24f,-1.86f,.085f,.05f,.08f,Surface.ARKON_AMBER)
        }
        m.box(0f,2.03f,-1.72f,.075f,.49f,.075f,Surface.ARKON_WHITE)
        m.box(0f,2.29f,-1.72f,.08f,.05f,.08f,Surface.ARKON_BLUE)
        val positions=listOf(Triple(0f,.88f,3.28f),Triple(0f,1.04f,.99f),
            Triple(-1.13f,.64f,2.60f),Triple(1.13f,.64f,2.60f),
            Triple(-1.36f,.72f,-3.78f),Triple(1.36f,.72f,-3.78f),
            Triple(-1.08f,.37f,-5.42f),Triple(1.08f,.37f,-5.42f),
            Triple(0f,.78f,-4.62f))
        positions.forEachIndexed{i,q->m.turret(q.first,q.second,q.third,if(i<2).40f else .27f,i)}
        // Three large recessed round cores, center largest and farther aft.
        m.block(0f,-.06f,-6.32f,.88f,.66f,1.12f,Surface.ARKON_GRAPHITE)
        for(side in listOf(-1,1))m.block(side*1.18f,-.08f,-5.56f,.62f,.51f,.93f,Surface.ARKON_GRAPHITE)
        m.engine(0f,-.06f,-6.93f,.73f)
        m.engine(-1.18f,-.08f,-6.06f,.52f)
        m.engine(1.18f,-.08f,-6.06f,.52f)
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(NAME,LENGTH,m.faces.toList(),radius,m.nozzles.toList(),m.mounts.toList())
    }
}
