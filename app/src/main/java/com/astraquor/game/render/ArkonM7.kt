package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.model.TurretType
import com.astraquor.game.model.WeaponLayout
import com.astraquor.game.model.WeaponFamily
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
    val ship:Ship by lazy{preview(WeaponLayout.defaults)}
    val flightHull:Ship by lazy{build(false)}
    data class LaunchCell(val x:Float,val y:Float,val z:Float)
    val launchCells=listOf(-2.72f,-3.30f).flatMap{z->
        listOf(-.81f,-.27f,.27f,.81f).map{x->LaunchCell(x,if(z> -3f)1.035f else .975f,z)}
    }
    // The local origin is the rear hinge; positive Z extends across the opening.
    val launchLid:Ship by lazy{
        val m=Mesh();m.lid(0f,0f,0f)
        Ship("M7 launch lid",0,m.faces.toList(),1f,emptyList())
    }
    val missile:Ship by lazy{
        val m=Mesh()
        // Stylized sci-fi projectile silhouette: solid pale body, dark band,
        // tapered painted nose and small visible fins, independent of the flight rules.
        m.loft(listOf(m.ring(0f,0f,-.33f,.065f,.065f),m.ring(0f,0f,-.25f,.10f,.10f),
            m.ring(0f,0f,.20f,.10f,.10f)),Surface.ARKON_WHITE)
        m.loft(listOf(m.ring(0f,0f,.20f,.10f,.10f),m.ring(0f,0f,.32f,.073f,.073f),
            m.ring(0f,0f,.46f,.008f,.008f)),Surface.ARKON_ORANGE)
        m.block(0f,0f,-.22f,.103f,.103f,.065f,Surface.ARKON_GRAPHITE)
        for(i in 0..3){
            val angle=i*PI.toFloat()/2f
            fun point(r:Float,z:Float)=m.v(r*cos(angle),r*sin(angle),z)
            val a=point(.085f,-.11f);val b=point(.20f,-.30f);val c=point(.085f,-.32f)
            val n=m.v(-sin(angle),cos(angle),0f)
            m.tri(a,b,c,Surface.ARKON_NOZZLE_METAL,n);m.tri(a,c,b,Surface.ARKON_NOZZLE_METAL,n.cpy().scl(-1f))
        }
        Ship("M7 game missile",0,m.faces.toList(),.48f,emptyList())
    }
    // Shared local-coordinate assemblies, used by all compatible hulls.
    private val heads by lazy{TurretType.values().associateWith{turretPart(it,false)}}
    private val barrels by lazy{TurretType.values().associateWith{turretPart(it,true)}}
    fun head(type:TurretType)=heads.getValue(type)
    fun guns(type:TurretType)=barrels.getValue(type)
    val turretHead:Ship get()=head(TurretType.PULSE)
    val turretBarrels:Ship get()=guns(TurretType.PULSE)
    /** Renderable 12-variant weapon family, not a painted illustration.
     * Local +Z is forward; X is the elevation hinge; geometry is shared with UI. */
    private fun turretPart(type:TurretType,gun:Boolean):Ship{
        val m=Mesh()
        val armor=Surface.ARKON_NOZZLE_METAL
        val edge=Surface.ARKON_SEAM
        val dark=Surface.ARKON_GRAPHITE
        val core=Surface.ARKON_DARK
        val accent=when(type.family){
            WeaponFamily.IMPULSE->Surface.ARKON_BLUE
            WeaponFamily.PLASMA->Surface.ARKON_WEAPON_VIOLET
            WeaponFamily.LASER->Surface.ARKON_WEAPON_RED
            WeaponFamily.KINETIC->Surface.ARKON_WEAPON_GOLD
        }
        val tier=type.mount.ordinal
        val w=.69f+.34f*tier
        val h=.43f+.065f*tier
        val depth=1.65f+.16f*tier
        if(!gun){
            // Layered octagonal turntable and dark bearing; compatible with existing mount pads.
            m.yRing(-.46f,-.30f,1.10f,1.02f,core)
            m.yRing(-.30f,-.19f,1.02f,.76f,dark)
            m.yRing(-.19f,-.09f,.76f,.72f,edge)
            m.yRing(-.10f,.025f,.69f,.69f,core)
            for(k in 0 until 8){
                val angle=2f*PI.toFloat()*k/8
                val x=sin(angle)*.91f;val z=cos(angle)*.91f
                m.box(x,-.265f,z,.105f,.045f,.105f,if(k%2==0)accent else armor)
            }
            // Low rear shoulder, raised roof and chamfered front face.
            m.loft(listOf(m.ring(0f,.075f,-depth*.72f,w*.68f,h*.76f),
                m.ring(0f,.10f,-depth*.48f,w,h),
                m.ring(0f,.06f,-.12f,w*.98f,h),
                m.ring(0f,.015f,.36f,w*.73f,h*.70f)),dark)
            m.block(0f,h*.78f,-.47f,w*.66f,.13f,depth*.65f,armor)
            m.block(0f,h*.97f,-.47f,w*.42f,.065f,depth*.40f,core)
            m.box(0f,h*1.15f,-.39f,w*.51f,.035f,.36f,accent)
            for(side in listOf(-1,1)){
                val x=side*w*.88f
                m.block(x,.05f,-.43f,.15f,h*.60f,depth*.69f,armor)
                m.box(side*(w*.88f+.15f),.15f,-.43f,.04f,.10f,.60f,accent)
                m.hingeCover(side*w,.24f+tier*.025f,.16f,core)
                m.hingeCover(side*(w+.085f),.17f,.06f,edge)
                m.hingeCover(side*(w+.12f),.095f,.025f,dark)
                for(j in 0..(2+tier)){
                    val z=-.83f+j*.15f
                    m.box(side*(w*.88f+.14f),-.075f,z,.045f,.09f,.075f,core)
                }
                for(j in 0..tier){
                    m.box(side*w*.45f,h*1.03f,-.88f+j*.17f,.15f,.035f,.08f,edge)
                }
            }
            // Family-specific rear housings and vents remain recognisable across sizes.
            when(type.family){
                WeaponFamily.IMPULSE->for(j in 0..tier)m.box(0f,.20f,-depth*.72f-.012f+j*.015f,w*.86f,.075f,.028f,accent)
                WeaponFamily.PLASMA->{
                    m.block(0f,.19f,-depth*.58f,w*.48f,.20f,.58f,core)
                    for(side in listOf(-1,1))m.box(side*w*.39f,.34f,-depth*.58f,.095f,.14f,.43f,accent)
                }
                WeaponFamily.LASER->for(side in listOf(-1,1))m.box(side*w*.54f,.25f,-depth*.64f,.15f,.08f,.54f,accent)
                WeaponFamily.KINETIC->for(side in listOf(-1,1))for(j in 0..(2+tier))
                    m.box(side*w*.53f,.17f,-depth*.69f+j*.12f,.19f,.095f,.06f,armor)
            }
        }else{
            // Separate elevation assembly, every visible barrel ends at its matching game muzzle.
            for((x,z) in type.tips){
                m.block(x,0f,.30f,.31f,.31f,.92f,core)
                when(type.family){
                    WeaponFamily.IMPULSE->{
                        m.block(x,0f,z*.48f,.265f,.245f,z*.87f,dark)
                        m.block(x,0f,z*.52f,.29f,.27f,z*.49f,armor)
                        for(j in 0..(2+tier))m.box(x,.277f,.85f+j*.17f,.27f,.045f,.085f,accent)
                        m.block(x,0f,z-.24f,.30f,.28f,.40f,edge)
                        m.box(x,0f,z-.025f,.38f,.35f,.05f,core)
                        for(k in -1..1)m.box(x+k*.11f,0f,z-.012f,.045f,.21f,.024f,accent)
                    }
                    WeaponFamily.PLASMA->{
                        m.zRing(x,0f,.31f,z-.11f,.21f,.21f,core)
                        m.zRing(x,0f,.55f,1.26f,.29f,.29f,armor)
                        m.zRing(x,0f,1.26f,z-.22f,.205f,.205f,accent)
                        for(side in listOf(-1,1))m.box(x+side*.22f,0f,1.57f,.065f,.19f,.56f,dark)
                        m.zRing(x,0f,z-.25f,z-.035f,.28f,.28f,edge)
                        m.zRing(x,0f,z-.035f,z,.18f,.18f,accent)
                    }
                    WeaponFamily.LASER->{
                        m.block(x,0f,z*.47f,.22f,.18f,z*.90f,dark)
                        m.block(x,0f,1.09f,.255f,.235f,1.13f,armor)
                        for(side in listOf(-1,1))m.box(x+side*.225f,.035f,z*.65f,.052f,.13f,z*.48f,accent)
                        m.block(x,0f,z-.24f,.24f,.22f,.40f,edge)
                        m.box(x,0f,z-.025f,.29f,.26f,.05f,core)
                        m.zRing(x,0f,z-.05f,z,.108f,.108f,accent)
                    }
                    WeaponFamily.KINETIC->{
                        m.zRing(x,0f,.24f,z-.10f,.20f,.20f,dark)
                        m.zRing(x,0f,.35f,1.20f,.29f,.29f,armor)
                        for(k in listOf(.64f,1.45f,z-.30f))
                            m.zRing(x,0f,k-.09f,k+.09f,.255f,.255f,edge)
                        for(side in listOf(-1,1))m.box(x+side*.22f,.04f,1.27f,.035f,.085f,.55f,accent)
                        m.zRing(x,0f,z-.21f,z,.25f,.25f,core)
                        // Recess-like dark front disk is a cosmetic mesh, not a physical bore.
                        m.zRing(x,0f,z-.025f,z,.13f,.13f,Surface.ARKON_NOZZLE_LINER)
                    }
                }
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(type.label,0,m.faces.toList(),radius,emptyList())
    }
    fun preview(loadout:List<TurretType?>):Ship{
        val hull=flightHull
        val faces=hull.faces.toMutableList()
        fun append(part:Ship,x:Float,y:Float,z:Float,r:Float){
            fun v(q:Vector3)=q.cpy().scl(r).add(x,y,z)
            part.faces.forEach{f->faces.add(Face(v(f.a),v(f.b),v(f.c),f.surface))}
        }
        hull.hardpoints.forEachIndexed{i,m->loadout.getOrNull(i)?.let{
            append(head(it),m.x,m.y+.12f,m.z,m.radius)
            append(guns(it),m.x,m.y+.12f,m.z,m.radius)
        }}
        launchCells.forEach{c->append(launchLid,c.x,c.y+.105f,c.z-.215f,1f)}
        return hull.copy(faces=faces.toList())
    }
    fun weaponPreview(type:TurretType):Ship{
        val faces=head(type).faces+guns(type).faces
        return Ship(type.label,0,faces,faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))},emptyList())
    }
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
        fun loft(rings:List<List<Vector3>>,s:Surface,pattern:Boolean=false,topSurface:Surface?=null){
            for(i in 0 until rings.lastIndex)for(j in 0..7){
                val a=rings[i][j];val b=rings[i][(j+1)%8];val c=rings[i+1][(j+1)%8];val d=rings[i+1][j]
                val n=b.cpy().sub(a).crs(d.cpy().sub(a)).scl(-1f)
                val mat=if(j==0&&topSurface!=null)topSurface else if(!pattern)s else when(j){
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
            val base=listOf(at(.012f,.012f),at(.988f,.012f),at(.988f,.988f),at(.012f,.988f))
            val rim=base.map{it.cpy().mulAdd(normal,.014f)}
            val top=listOf(at(.041f,.04f),at(.959f,.04f),at(.959f,.96f),at(.041f,.96f)).map{it.mulAdd(normal,.055f)}
            quad(top[0],top[1],top[2],top[3],s,normal)
            for(i in 0..3){
                val j=(i+1)%4
                val outward=rim[j].cpy().sub(rim[i]).crs(normal)
                val center=top[i].cpy().add(top[j]).scl(.5f).sub(at(.5f,.5f))
                if(outward.dot(center)<0f)outward.scl(-1f)
                val trim=when(s){Surface.ARKON_EXP_COPPER->Surface.ARKON_EXP_COPPER;Surface.ARKON_WHITE,Surface.ARKON_EXP_IVORY,Surface.ARKON_EXP_STRIPE->Surface.ARKON_SEAM;else->Surface.ARKON_GRAPHITE}
                quad(rim[i],rim[j],top[j],top[i],trim,outward)
                quad(base[i],base[j],rim[j],rim[i],trim,outward)
            }
            quad(base[3],base[2],base[1],base[0],Surface.ARKON_DARK,normal.cpy().scl(-1f))
        }
        fun skin(rings:List<List<Vector3>>,accent:Int=0){
            loft(rings,Surface.ARKON_EXP_GRAPHITE)
            for(i in 0 until rings.lastIndex)for(j in 0..7){
                val a=rings[i][j];val b=rings[i][(j+1)%8]
                val c=rings[i+1][(j+1)%8];val d=rings[i+1][j]
                val n=b.cpy().sub(a).crs(d.cpy().sub(a)).scl(-1f).nor()
                val count=if(j==0||j==4)2 else 1
                for(k in 0 until count){
                    val u=k.toFloat()/count;val v=(k+1f)/count
                    val nose=(a.z+d.z)*.5f>=6.15f
                    val color=when{
                        nose->Surface.ARKON_EXP_COPPER
                        accent==2&&i==3&&j==0->Surface.ARKON_EXP_STRIPE
                        (j==1||j==7)&&(i+accent)%5==2->Surface.ARKON_EXP_COPPER
                        j==0||j==1||j==7->Surface.ARKON_EXP_IVORY
                        j==2||j==6->Surface.ARKON_EXP_SIDE
                        else->Surface.ARKON_EXP_DARK
                    }
                    plate(a.cpy().lerp(b,u),a.cpy().lerp(b,v),d.cpy().lerp(c,v),d.cpy().lerp(c,u),n,color)
                }
            }
        }
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface,topSurface:Surface?=null){
            loft(listOf(ring(x,y,z-l*.5f,w*.76f,h*.76f),ring(x,y,z-l*.35f,w,h),
                ring(x,y,z+l*.35f,w,h),ring(x,y,z+l*.5f,w*.76f,h*.76f)),s,topSurface=topSurface)
        }
        // Closed low-poly circular decorative cover on the X axis.
        fun hingeCover(x:Float,r:Float,width:Float,s:Surface){
            val left=x-width*.5f;val right=x+width*.5f
            fun point(xx:Float,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/12
                return v(xx,r*cos(a),r*sin(a))
            }
            for(j in 0 until 12){
                val a=point(left,j);val b=point(left,j+1)
                val c=point(right,j+1);val d=point(right,j)
                val n=v(0f,a.y+b.y,a.z+b.z)
                quad(a,b,c,d,s,n)
                tri(v(left,0f,0f),b,a,s,v(-1f,0f,0f))
                tri(v(right,0f,0f),d,c,s,v(1f,0f,0f))
            }
        }
        // Small closed faceted rings; same mesh in flight and in the software preview.
        fun yRing(y0:Float,y1:Float,r0:Float,r1:Float,s:Surface){
            fun pt(y:Float,r:Float,i:Int):Vector3{
                val a=2f*PI.toFloat()*i/12
                return v(r*cos(a),y,r*sin(a))
            }
            for(i in 0 until 12){
                val a=pt(y0,r0,i);val b=pt(y0,r0,i+1)
                val c=pt(y1,r1,i+1);val d=pt(y1,r1,i)
                quad(a,b,c,d,s,v(a.x+b.x,0f,a.z+b.z))
                tri(v(0f,y0,0f),b,a,s,v(0f,-1f,0f))
                tri(v(0f,y1,0f),d,c,s,v(0f,1f,0f))
            }
        }
        fun zRing(x:Float,y:Float,z0:Float,z1:Float,r0:Float,r1:Float,s:Surface){
            fun pt(z:Float,r:Float,i:Int):Vector3{
                val a=2f*PI.toFloat()*i/12
                return v(x+r*cos(a),y+r*sin(a),z)
            }
            for(i in 0 until 12){
                val a=pt(z0,r0,i);val b=pt(z0,r0,i+1)
                val c=pt(z1,r1,i+1);val d=pt(z1,r1,i)
                quad(a,b,c,d,s,v(a.x+b.x-2*x,a.y+b.y-2*y,0f))
                tri(v(x,y,z0),b,a,s,v(0f,0f,-1f))
                tri(v(x,y,z1),d,c,s,v(0f,0f,1f))
            }
        }
        fun lid(x:Float,y:Float,z:Float){
            block(x,y+.025f,z+.215f,.218f,.035f,.43f,Surface.ARKON_HATCH)
            box(x,y+.068f,z+.365f,.27f,.016f,.034f,Surface.ARKON_ORANGE)
            for(side in listOf(-1,1))
                box(x+side*.176f,y+.066f,z+.085f,.045f,.017f,.08f,Surface.ARKON_NOZZLE_RIM)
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
            block(x,.65f,.62f,.55f,.14f,2.12f,Surface.ARKON_EXP_IVORY,Surface.ARKON_EXP_ROOF)
            box(side*1.20f,.03f,.62f,.13f,1.10f,2.04f,Surface.ARKON_DARK)
            for(z in listOf(-.39f,1.63f)){
                block(x,.02f,z,.56f,.66f,.25f,Surface.ARKON_GRAPHITE)
                box(side*2.20f,.04f,z,.06f,.91f,.08f,Surface.ARKON_EXP_HANGAR_LAMP)
            }
            // Tapered landing lip and recessed ribbed bay interior.
            val sign=side.toFloat()
            loft(listOf(ring(sign*1.96f,-.70f,-.31f,.28f,.10f),
                ring(sign*2.10f,-.74f,.05f,.40f,.12f),
                ring(sign*2.10f,-.74f,1.20f,.40f,.12f),
                ring(sign*1.96f,-.70f,1.55f,.28f,.10f)),Surface.ARKON_GRAPHITE)
            for(j in 0..6){
                val z=-.20f+j*.25f
                box(x,-.523f,z,.92f,.018f,.043f,Surface.ARKON_EXP_COPPER)
                box(side*1.31f,.02f,z,.08f,1.01f,.085f,Surface.ARKON_GRAPHITE)
                box(side*1.77f,.50f,z,.60f,.025f,.075f,Surface.ARKON_EXP_HANGAR_LAMP)
            }
            box(side*2.18f,-.51f,.62f,.065f,.03f,1.70f,Surface.ARKON_EXP_HANGAR_LAMP)
            box(side*2.18f,.49f,.62f,.065f,.03f,1.70f,Surface.ARKON_EXP_HANGAR_LAMP)
            // Two parking levels, matching the measured berth plan.
            val bay=CarrierHangar
            val mid=side*(bay.INNER+bay.OUTER)/2
            val centreZ=(bay.Z_MIN+bay.Z_MAX)/2
            box(mid,bay.UPPER_FLOOR-bay.DECK_THICKNESS/2,centreZ,
                bay.OUTER-bay.INNER,bay.DECK_THICKNESS,bay.Z_MAX-bay.Z_MIN,Surface.ARKON_GRAPHITE)
            for(deck in 0 until bay.DECKS)parkingMarks(side,deck)
        }
        fun parkingMarks(side:Int,deck:Int){
            val bay=CarrierHangar
            for(b in bay.berths.filter{it.side==side&&it.deck==deck}){
                val y=b.y+.009f
                for(sign in listOf(-1,1)){
                    box(b.x+sign*(bay.width/2-.018f),y,b.z,.012f,.008f,bay.length-.06f,Surface.ARKON_EXP_HANGAR_LAMP)
                    box(b.x,y,b.z+sign*(bay.length/2-.025f),bay.width-.036f,.008f,.012f,Surface.ARKON_EXP_HANGAR_LAMP)
                }
            }
        }
        // Project dark paint onto the original hull inside the reactor aperture.
        // Split only intersected triangles; their positions remain on the mesh.
        fun paintReactorCore(side:Int){
            val old=faces.toList()
            faces.clear()
            val radius=.91f
            val planes=mutableListOf<(Vector3)->Float>({q->1.42f-side*q.x})
            for(j in 0 until 24){
                val a=2f*PI.toFloat()*(j+.5f)/24
                val dy=sin(a);val dz=cos(a)
                planes.add{q->q.y*dy+(q.z+1.92f)*dz-radius*cos(PI.toFloat()/24)}
            }
            for(f in old){
                val pts=listOf(f.a,f.b,f.c)
                if(pts.maxOf{side*it.x}<1.42f||pts.minOf{it.z}>-1.92f+radius||pts.maxOf{it.z}< -1.92f-radius||
                    pts.minOf{it.y}>radius||pts.maxOf{it.y}< -radius){faces.add(f);continue}
                if(f.surface.emissive){faces.add(f);continue}
                var inside=pts
                for(plane in planes){inside=clip(inside,plane,true);if(inside.size<3)break}
                if(inside.size<3){faces.add(f);continue}
                val n=f.normal()
                var remain=pts
                for(plane in planes){
                    if(remain.size<3)break
                    val outside=clip(remain,plane,false)
                    for(k in 1 until outside.lastIndex)tri(outside[0],outside[k],outside[k+1],f.surface,n)
                    remain=clip(remain,plane,true)
                }
                for(k in 1 until remain.lastIndex)tri(remain[0],remain[k],remain[k+1],Surface.ARKON_EXP_DARK,n)
            }
        }
        // Lateral reactor assembly with three stepped concentric rings.
        fun reactor(side:Int){
            val radii=floatArrayOf(1.19f,1.10f,.94f,.81f,.70f,.58f,.43f,.29f)
            val xs=floatArrayOf(1.40f,2.04f,2.36f,2.39f,2.31f,2.34f,2.25f,2.22f)
            val mats=listOf(Surface.ARKON_EXP_IVORY,Surface.ARKON_EXP_IVORY,Surface.ARKON_EXP_GRAPHITE,
                Surface.ARKON_SHIELD,Surface.ARKON_EXP_DARK,Surface.ARKON_SHIELD,Surface.ARKON_EXP_DARK)
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/64
                return v(side*xs[k],sin(a)*radii[k],-1.92f+cos(a)*radii[k])
            }
            val n=v(side.toFloat(),0f,0f)
            for(k in mats.indices)for(j in 0 until 64)
                quad(pt(k,j),pt(k,(j+1)%64),pt(k+1,(j+1)%64),pt(k+1,j),
                    if(k<=1&&(j+2)%16<4)Surface.ARKON_EXP_COPPER else if(k==3&&j%8==0)Surface.ARKON_DARK else mats[k],n)
            // Paint the original shoulder wherever it emerges through the
            // opening, even when it is physically in front of the ring hub.
            // The shoulder is retained, never hidden behind a new disc.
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
        // Clip existing hull triangles out of the exhaust aperture before
        // adding the closed nozzle. Removes even partially overlapping plates.
        fun clip(poly:List<Vector3>,distance:(Vector3)->Float,inside:Boolean):List<Vector3>{
            if(poly.isEmpty())return emptyList()
            val result=mutableListOf<Vector3>()
            var a=poly.last();var da=distance(a)
            for(b in poly){
                val db=distance(b)
                val ia=if(inside)da<=0f else da>=0f
                val ib=if(inside)db<=0f else db>=0f
                if(ia!=ib)result.add(a.cpy().lerp(b,(da/(da-db)).coerceIn(0f,1f)))
                if(ib)result.add(b)
                a=b;da=db
            }
            return result
        }
        fun clearExhaust(x:Float,y:Float,z:Float,r:Float){
            val original=faces.toList();faces.clear()
            val radius=r*.99f
            val end=z+.26f*r
            val planes=mutableListOf<(Vector3)->Float>({q->q.z-end})
            for(j in 0 until 48){
                val a=2f*PI.toFloat()*(j+.5f)/48
                val dx=cos(a);val dy=sin(a)
                planes.add{q->(q.x-x)*dx+(q.y-y)*dy-radius*cos(PI.toFloat()/48)}
            }
            for(face in original){
                val pts=listOf(face.a,face.b,face.c)
                if(pts.minOf{it.z}>end||pts.maxOf{it.x}<x-radius||pts.minOf{it.x}>x+radius||
                    pts.maxOf{it.y}<y-radius||pts.minOf{it.y}>y+radius){faces.add(face);continue}
                var remaining=pts
                val n=face.normal()
                for(plane in planes){
                    if(remaining.size<3)break
                    val outside=clip(remaining,plane,false)
                    for(k in 1 until outside.lastIndex)tri(outside[0],outside[k],outside[k+1],face.surface,n)
                    remaining=clip(remaining,plane,true)
                }
            }
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            val rad=floatArrayOf(1.20f,1.18f,1.04f,.97f,.86f,.80f,.67f,.54f,.44f,.24f)
            val zz=floatArrayOf(z+.60f*r,z+.15f*r,z,z,z+.035f*r,z+.08f*r,z+.18f*r,z+.22f*r,z+.25f*r,z+.25f*r)
            val mats=listOf(Surface.ARKON_NOZZLE_METAL,Surface.ARKON_NOZZLE_METAL,
                Surface.ARKON_NOZZLE_RIM,Surface.ARKON_EXHAUST_RING,Surface.ARKON_NOZZLE_LINER,
                Surface.ARKON_NOZZLE_LINER,Surface.ARKON_NOZZLE_RIM,Surface.ARKON_EXHAUST_RING,Surface.ARKON_ENGINE)
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/64
                return v(x+cos(a)*rad[k]*r,y+sin(a)*rad[k]*r,zz[k])
            }
            for(k in mats.indices)for(j in 0 until 64){
                val a=pt(k,j);val b=pt(k,(j+1)%64)
                val n=if(k==0)v(a.x-x,a.y-y,0f)else v(0f,0f,-1f)
                val mat=if(k==5&&j%8 in 0..1)Surface.ARKON_NOZZLE_RIM else mats[k]
                quad(a,b,pt(k+1,(j+1)%64),pt(k+1,j),mat,n)
            }
            for(j in 0 until 64){
                tri(v(x,y,zz.last()),pt(9,j),pt(9,(j+1)%64),Surface.ARKON_ENGINE,v(0f,0f,-1f))
                tri(v(x,y,zz.first()),pt(0,(j+1)%64),pt(0,j),Surface.ARKON_NOZZLE_LINER,v(0f,0f,1f))
            }
            nozzles.add(Nozzle(x,y,z-.016f,r*.77f))
        }
        fun turret(x:Float,y:Float,z:Float,r:Float,id:Int,staticHead:Boolean){
            block(x,y+.075f,z,r*1.30f,.12f,r*2.6f,Surface.ARKON_GRAPHITE)
            box(x,y+.18f,z,r*1.9f,.06f,r*1.9f,Surface.ARKON_ORANGE)
            if(staticHead){
            block(x,y+.30f,z,r*.96f,.18f,r*1.85f,Surface.ARKON_WHITE)
            for(side in listOf(-1,1)){
                block(x+side*r*.41f,y+.31f,z+r*1.14f,r*.20f,.11f,r*2.35f,Surface.ARKON_DARK)
                box(x+side*r*.41f,y+.31f,z+r*1.67f,r*.30f,.24f,r*.23f,Surface.ARKON_WHITE)
                box(x+side*r*.41f,y+.31f,z+r*2.30f,r*.21f,.12f,.04f,Surface.ARKON_DARK)
            }
            }
            mounts.add(Hardpoint("M7_"+id,x,y+.18f,z,r))
        }
        // Geometric trace of the triangular, segmented ASTRAQUOR logo.
        // White M7 registration is drawn with polygon strokes, not a font.
        // Fit flush painted nameplates over the real hull envelope. No
        // collision volume or aperture is introduced; both sides read normally.
        fun servicePlaque(side:Int,hab:Boolean){
            val center=if(hab)4.37f else -4.85f
            val cy=if(hab)-.065f else .075f
            val halfZ=if(hab).66f else .69f
            val halfY=if(hab).154f else .175f
            val slope=if(hab).27f else -.36f
            val n=v(side.toFloat(),0f,slope).nor()
            val bounds=listOf<(Vector3)->Float>(
                {q->q.z-center-halfZ},{q->center-halfZ-q.z},
                {q->q.y-cy-halfY},{q->cy-halfY-q.y})
            var front=0f
            for(face in faces){
                var polygon=listOf(face.a,face.b,face.c)
                for(bound in bounds){polygon=clip(polygon,bound,true);if(polygon.isEmpty())break}
                for(q in polygon)front=max(front,side*q.x+slope*(q.z-center))
            }
            front+=.012f
            fun pt(z:Float,y:Float)=v(side*(front-slope*(z-center)),y,z)
            quad(pt(center-halfZ,cy-halfY),pt(center+halfZ,cy-halfY),
                pt(center+halfZ,cy+halfY),pt(center-halfZ,cy+halfY),
                if(hab)Surface.ARKON_EXP_HAB else Surface.ARKON_EXP_ENG,n)
        }
        fun marking(side:Int){
            // Fit a single clean nameplate to the real forebody envelope.
            // Evaluate clipped triangles, not just their vertices, so no
            // overlapping panel can hide a letter at an oblique angle.
            val center=2.87f;val cy=.25f
            val halfZ=.77f;val halfY=.29f;val slope=.20f
            val n=v(side.toFloat(),0f,slope).nor()
            val bounds=listOf<(Vector3)->Float>(
                {q->q.z-center-halfZ},{q->center-halfZ-q.z},
                {q->q.y-cy-halfY},{q->cy-halfY-q.y})
            var front=1.30f
            for(face in faces){
                var polygon=listOf(face.a,face.b,face.c)
                for(bound in bounds){polygon=clip(polygon,bound,true);if(polygon.isEmpty())break}
                for(q in polygon)front=max(front,side*q.x+slope*(q.z-center))
            }
            front+=.024f
            fun pt(z:Float,y:Float,offset:Float=0f)=v(side*(front-slope*(z-center)+offset),y,z)
            val corners=listOf(pt(center-halfZ,cy-halfY),pt(center+halfZ,cy-halfY),
                pt(center+halfZ,cy+halfY),pt(center-halfZ,cy+halfY))
            quad(corners[0],corners[1],corners[2],corners[3],Surface.ARKON_BADGE_BACK,n)
            val inner=corners.map{q->q.cpy().add(-side*.30f,0f,0f)}
            for(i in 0..3){
                val j=(i+1)%4
                val outward=corners[j].cpy().sub(corners[i]).crs(inner[i].cpy().sub(corners[i]))
                quad(corners[i],corners[j],inner[j],inner[i],Surface.ARKON_NOZZLE_METAL,outward)
            }
            quad(inner[3],inner[2],inner[1],inner[0],Surface.ARKON_BADGE_BACK,n.cpy().scl(-1f))
            // White original triangular emblem on the left and bold M7 on
            // the right, untextured and unaffected by lighting.
            fun point(u:Float,vv:Float)=pt(center-side*u,cy+vv,.006f)
            fun poly(vararg a:Float){
                val ps=a.toList().chunked(2).map{point(it[0],it[1])}
                for(i in 1 until ps.lastIndex)tri(ps[0],ps[i],ps[i+1],Surface.MARK,n)
            }
            fun emblem(vararg a:Float){
                val mapped=a.mapIndexed{i,q->if(i%2==0)-.43f+q*.53f else q*.43f}.toFloatArray()
                poly(*mapped)
            }
            emblem(0f,.56f,-.16f,.23f,-.055f,.28f,.05f,.40f)
            emblem(-.20f,.16f,-.48f,-.38f,-.11f,-.18f,-.22f,-.13f,-.10f,.13f)
            emblem(.16f,.22f,.48f,-.38f,.09f,-.19f,.19f,-.10f,.09f,.13f)
            emblem(-.08f,.16f,.08f,.16f,.14f,-.10f,0f,-.04f,-.14f,-.10f)
            emblem(-.08f,-.18f,.08f,-.18f,0f,-.34f)
            fun stroke(a:Float,b:Float,c:Float,d:Float){
                val dx=c-a;val dy=d-b;val k=.031f/sqrt(dx*dx+dy*dy)
                poly(a-dy*k,b+dx*k,c-dy*k,d+dx*k,c+dy*k,d-dx*k,a+dy*k,b-dx*k)
            }
            stroke(-.06f,-.18f,-.06f,.18f);stroke(-.06f,.18f,.09f,-.015f)
            stroke(.09f,-.015f,.24f,.18f);stroke(.24f,.18f,.24f,-.18f)
            stroke(.36f,.18f,.65f,.18f);stroke(.65f,.18f,.44f,-.18f)
        }
    }
    /** Isolated cutaway of one deck, using real-scale catalogue fighter meshes.
     * No parked craft is added to the flight hull or combat simulation yet. */
    fun hangarDeckPreview(deck:Int,craft:Ship):Ship{
        val bay=CarrierHangar
        val d=deck.coerceIn(0,bay.DECKS-1)
        val m=Mesh()
        val cx=(bay.INNER+bay.OUTER)/2
        val cz=(bay.Z_MIN+bay.Z_MAX)/2
        m.box(cx,bay.floor(d)-.035f,cz,bay.OUTER-bay.INNER,.07f,bay.Z_MAX-bay.Z_MIN,Surface.ARKON_GRAPHITE)
        m.parkingMarks(1,d)
        val faces=m.faces.toMutableList()
        if(bay.fits(craft,d))for(berth in bay.berths.filter{it.side==1&&it.deck==d}){
            val (factor,offset)=bay.parkingTransform(craft,berth)
            fun v(q:Vector3)=q.cpy().scl(factor).add(offset)
            craft.faces.forEach{f->faces.add(Face(v(f.a),v(f.b),v(f.c),f.surface))}
        }
        // Recenter isolated view for the rotating preview camera.
        fun recenter(q:Vector3)=q.cpy().sub(cx,bay.floor(d),cz)
        val centred=faces.map{f->Face(recenter(f.a),recenter(f.b),recenter(f.c),f.surface)}
        val radius=centred.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship("Палуба "+(d+1),0,centred,radius,emptyList())
    }
    private fun build(staticHead:Boolean):Ship{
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
                if(j==2||j==3)continue // leave the HAB service plaque unobstructed
                val z=2.54f+j*.78f
                val rx=1.73f-j*.205f
                m.block(x*(rx-.10f),.11f-j*.035f,z,.17f,.13f,.58f,Surface.ARKON_GRAPHITE)
                m.box(x*rx,.095f-j*.035f,z,.065f,.085f,.47f,Surface.ARKON_BLUE)
                m.box(x*(rx-.17f),-.45f+j*.047f,z,.05f,.06f,.43f,Surface.ARKON_AMBER)
            }
            m.hangar(side);m.paintReactorCore(side);m.reactor(side)
            // Large sloped cooling banks below the forward flank and
            // service grilles on the aft shoulder.
            for((z,rx,y) in listOf(Triple(1.97f,1.65f,-.62f),Triple(-3.60f,2.04f,.17f))){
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
            m.block(x*1.22f,.76f,-.77f,.46f,.20f,1.04f,Surface.ARKON_EXP_GRAPHITE)
            m.block(x*1.28f,.91f,-.77f,.36f,.12f,.83f,Surface.ARKON_EXP_COPPER)
            m.box(x*1.33f,.97f,-.33f,.30f,.07f,.045f,Surface.ARKON_GLASS)
            m.block(x*1.39f,.53f,-4.10f,.41f,.13f,1.18f,Surface.ARKON_EXP_IVORY)
            for(j in 0..5){
                val z=-5.72f+j*.31f
                m.box(x*(1.57f+j*.087f),-.045f,z,.05f,.05f,.21f,Surface.ARKON_BLUE)
            }
        }
        // Stepped deck and tall, wide command bridge (side/front reference).
        m.block(0f,.72f,3.02f,.67f,.15f,2.18f,Surface.ARKON_EXP_IVORY)
        m.block(0f,.90f,1.02f,.86f,.15f,1.45f,Surface.ARKON_EXP_GRAPHITE)
        m.block(0f,1.05f,-1.30f,.91f,.20f,1.62f,Surface.ARKON_EXP_GRAPHITE)
        m.block(0f,1.36f,-1.58f,.61f,.23f,.96f,Surface.ARKON_EXP_DARK)
        m.block(0f,1.62f,-1.66f,.82f,.14f,1.18f,Surface.ARKON_EXP_IVORY)
        m.block(0f,1.79f,-1.72f,.53f,.09f,.76f,Surface.ARKON_EXP_GRAPHITE)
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
        // Raised recessed launch wells; static preview has the same covers closed.
        for(c in launchCells){
            val x=c.x;val y=c.y;val z=c.z
            m.box(x,y,z,.50f,.08f,.49f,Surface.ARKON_SEAM)
            m.box(x,y+.045f,z,.37f,.012f,.35f,Surface.ARKON_NOZZLE_LINER)
            for(side in listOf(-1,1)){
                m.box(x+side*.225f,y+.065f,z,.05f,.075f,.49f,Surface.ARKON_GRAPHITE)
                m.box(x,y+.065f,z+side*.22f,.40f,.075f,.05f,Surface.ARKON_GRAPHITE)
            }
            if(staticHead)m.lid(x,y+.105f,z-.215f)
        }
        val positions=listOf(Triple(0f,.88f,3.28f),Triple(0f,1.04f,.99f),
            Triple(-1.13f,.64f,2.60f),Triple(1.13f,.64f,2.60f),
            Triple(-1.36f,.72f,-3.78f),Triple(1.36f,.72f,-3.78f),
            Triple(-1.08f,.37f,-5.42f),Triple(1.08f,.37f,-5.42f),
            Triple(0f,.78f,-4.62f))
        positions.forEachIndexed{i,q->m.turret(q.first,q.second,q.third,if(i<2).40f else .27f,i,staticHead)}
        // Three large recessed round cores, center largest and farther aft.
        m.block(0f,-.06f,-6.32f,.88f,.66f,1.12f,Surface.ARKON_GRAPHITE)
        for(side in listOf(-1,1))m.block(side*1.18f,-.08f,-5.56f,.62f,.51f,.93f,Surface.ARKON_GRAPHITE)
        m.clearExhaust(0f,-.06f,-6.93f,.73f)
        m.clearExhaust(-1.18f,-.08f,-6.06f,.52f)
        m.clearExhaust(1.18f,-.08f,-6.06f,.52f)
        m.engine(0f,-.06f,-6.93f,.73f)
        m.engine(-1.18f,-.08f,-6.06f,.52f)
        m.engine(1.18f,-.08f,-6.06f,.52f)
        for(side in listOf(-1,1)){
            m.servicePlaque(side,true)
            m.servicePlaque(side,false)
            m.marking(side)
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(NAME,LENGTH,m.faces.toList(),radius,m.nozzles.toList(),m.mounts.toList())
    }
}
