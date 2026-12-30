package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Shared mesh data for both OpenGL flight view and the interactive hangar preview.
 * +Z is the bow; -Z is the engine end. Distances are normalized for display,
 * not physical combat dimensions. ShipScale converts these into a common flight scale. */
object VektarFleet {
    enum class Surface(val rgb:Int,val emissive:Boolean=false){
        HULL(0x39414e), DARK(0x151a24), PLATE(0x707989), RED(0x8f1725),
        LIGHT(0xff233b,true), ENGINE(0xff6a4d,true), GLASS(0x222e40), MARK(0xffffff,true),
        SEAM(0x202630), PLATE_ALT(0x5d6878), RED_ALT(0x741321),
        NOZZLE_RIM(0x59606c), HATCH(0x495361), VENT(0x151c26), FASTENER(0x919aa7),
        EDGE(0x9ca7ba), SIDE_DARK(0x262c39), SIDE_LIGHT(0xff293e,true), NOZZLE_BAND(0x303846), SIRAN_LIGHT(0x25cfff,true), SIRAN_ENGINE(0x80ebff,true), SIRAN_PANEL(0x536b83), SIRAN_AMBER(0xffb65a,true), STATION_FIELD(0x48bde9,true), STATION_RIPPLE(0x92e9ff,true), STATION_BEAM(0x38dfff,true), STATION_ENTRY(0x18ed08,true), STATION_EXIT(0xff394b,true), STATION_SILVER(0xc4c9cf), STATION_PANEL(0xa4adb7), STATION_YELLOW(0xe9c32f), STATION_LAMP(0xffedb3,true), STATION_AMBER(0xffd34e,true), TARGON_ARMOR(0x454b55), TARGON_OCHRE(0xe3a02f), TARGON_LIGHT(0xff8721,true), TARGON_ENGINE(0xffca62,true), ELIOR_HULL(0x343042), ELIOR_PLATE(0x827b9e), ELIOR_DARK(0x161120), ELIOR_TRIM(0xc4b5e1), ELIOR_GLASS(0x231236), ELIOR_LIGHT(0xc248ff,true), ELIOR_ENGINE(0xd28bff,true), ELIOR_MOUNT(0x9689b0), ELIOR_VENT(0x20182c), ARKON_WHITE(0xc3c9d5), ARKON_GRAPHITE(0x424b5b), ARKON_ORANGE(0xe87824), ARKON_DARK(0x1c222b), ARKON_BLUE(0x23bfff,true), ARKON_AMBER(0xff9a32,true), ARKON_ENGINE(0x8be8ff,true), ARKON_GLASS(0x132a41), ARKON_NOZZLE_METAL(0x77828e), ARKON_NOZZLE_RIM(0x9eb2c6), ARKON_NOZZLE_LINER(0x26384a), ARKON_BADGE_BACK(0x344252), ARKON_SEAM(0x929ba8), ARKON_HATCH(0x778391), ARKON_WEAPON_VIOLET(0xc248ff,true), ARKON_WEAPON_RED(0xff334a,true), ARKON_WEAPON_GOLD(0xffbd32,true), CV_HULL(0x596675), CV_PLATE(0x8995a3), CV_RED(0x9f2537), CV_DARK(0x293440), CS_HULL(0x8195aa), CS_PLATE(0xa8b8c9), CS_TRIM(0x6b8298), CS_DARK(0x34495d), CT_HULL(0x636c77), CT_PLATE(0x89929f), CT_OCHRE(0xc89a39), CT_DARK(0x303844), CE_HULL(0x78728d), CE_PLATE(0xa8a1bf), CE_TRIM(0xc4b5e1), CE_DARK(0x413a50), ARKON_EXHAUST_RING(0x23bfff,true), ARKON_SHIELD(0x54c9ff,true), ARKON_EXP_IVORY(0xf1e6d4), ARKON_EXP_GRAPHITE(0x35434f), ARKON_EXP_COPPER(0xf08d39), ARKON_EXP_DARK(0x242b30), ARKON_EXP_SIDE(0xffffff), ARKON_EXP_HAB(0xffffff), ARKON_EXP_ENG(0xffffff), ARKON_EXP_SERVICE(0xffffff), ARKON_EXP_ROOF(0xffffff), ARKON_EXP_STRIPE(0xffffff), ARKON_EXP_HANGAR_LAMP(0xff590b,true)
    }
    data class Face(val a:Vector3,val b:Vector3,val c:Vector3,val surface:Surface,val stationGuide:com.astraquor.game.model.StationGuide?=null,val guideAlpha:FloatArray?=null){
        fun normal()=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
    }
    data class Nozzle(val x:Float,val y:Float,val z:Float,val radius:Float)
    data class Hardpoint(val id:String,val x:Float,val y:Float,val z:Float,val radius:Float,
        val type:com.astraquor.game.model.TurretType?=null,val inverted:Boolean=false)
    data class MissileCell(val x:Float,val y:Float,val z:Float,val radius:Float)
    /** Open forward-facing ventral industrial hangar in native hull coordinates.
     * bowZ records the main hull's nose, so craft leave the entire ship before turning. */
    data class MiningHangar(val berths:List<Vector3>,val rearZ:Float,val mouthZ:Float,
        val halfWidth:Float,val floor:Float,val ceiling:Float,val bowZ:Float=mouthZ){
        fun departurePoint(index:Int,nativePerMetre:Float):Vector3 =
            berths[index].cpy().apply{z=maxOf(mouthZ,bowZ)+nativePerMetre*16f}
    }
    data class Ship(val name:String,val lengthMeters:Int,val faces:List<Face>,val radius:Float,val nozzles:List<Nozzle>,val hardpoints:List<Hardpoint> = emptyList(),
        val missileCells:List<MissileCell> = emptyList(),val miningHeads:List<Vector3> = emptyList(),val miningHangar:MiningHangar?=null){
        // Cache bounds without allocating temporary vertex lists; the models are immutable.
        val longitudinalSpan:Float by lazy{
            var lo=Float.POSITIVE_INFINITY;var hi=Float.NEGATIVE_INFINITY
            for(f in faces){
                lo=minOf(lo,f.a.z,f.b.z,f.c.z);hi=maxOf(hi,f.a.z,f.b.z,f.c.z)
            }
            (hi-lo).also{require(it.isFinite()&&it>0f)}
        }
    }
    private data class Spec(val name:String,val length:Int,val width:Float,val depth:Float,val wing:Float,val engines:Int,val decks:Int)
    private val specs=listOf(
        Spec("Разведчик",18,1.42f,.36f,.78f,2,0),
        Spec("Истребитель",28,2.02f,.42f,1.16f,2,0),
        Spec("Перехватчик",46,1.66f,.48f,.92f,3,0),
        Spec("Корвет",120,2.28f,.68f,1.18f,3,1),
        Spec("Фрегат",280,2.60f,.86f,1.36f,4,2),
        Spec("Линкор",620,2.94f,1.04f,1.55f,6,3)
    )
    val ships:List<Ship> by lazy { specs.mapIndexed { i,s -> build(i,s) } }

    private class Mesh {
        val faces=mutableListOf<Face>()
        val nozzles=mutableListOf<Nozzle>()
        private fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun triangle(a:Vector3,b:Vector3,c:Vector3,s:Surface){
            if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>0.00000001f)faces.add(Face(a,b,c,s))
        }
        private fun polygon(points:List<Vector3>,center:Vector3,s:Surface){
            if(points.size<3)return
            val n=points[1].cpy().sub(points[0]).crs(points[2].cpy().sub(points[0]))
            val faceCenter=Vector3()
            points.forEach{faceCenter.add(it)};faceCenter.scl(1f/points.size)
            val p=if(n.dot(faceCenter.sub(center))>=0f)points else points.reversed()
            for(i in 1 until p.lastIndex)triangle(p[0],p[i],p[i+1],s)
        }
        /** Split broad planar armor faces into flush panels and narrow joints.
         * All points stay on the original surface; the outline is unchanged. */
        private fun panelFace(a:Vector3,b:Vector3,c:Vector3,d:Vector3,center:Vector3,s:Surface){
            val span=min(a.dst(b),d.dst(c))
            val length=abs(d.z-a.z)
            if(span<.16f||length<.44f||s !in listOf(Surface.PLATE,Surface.RED,Surface.HULL)){
                polygon(listOf(a,b,c,d),center,s);return
            }
            val ux=(.012f/span).coerceIn(.012f,.045f)
            val vz=(.014f/length).coerceIn(.012f,.035f)
            val us=if(span>.45f)floatArrayOf(0f,.5f-ux,.5f+ux,1f) else floatArrayOf(0f,1f)
            val vs=floatArrayOf(0f,.5f-vz,.5f+vz,1f)
            fun sample(u:Float,v:Float)=a.cpy().lerp(b,u).lerp(d.cpy().lerp(c,u),v)
            val alternate=when(s){
                Surface.PLATE->Surface.PLATE_ALT
                Surface.RED->Surface.RED_ALT
                else->Surface.PLATE_ALT
            }
            for(i in 0 until us.lastIndex)for(j in 0 until vs.lastIndex){
                val mat=when{
                    (us.size==4&&i==1)||j==1->Surface.SEAM
                    j==2->alternate
                    else->s
                }
                val u0=us[i];val u1=us[i+1];val v0=vs[j];val v1=vs[j+1]
                if(i==0&&j==0&&span*(u1-u0)>.19f&&length*(v1-v0)>.25f&&s!=Surface.RED){
                    // A flush service hatch with contrasting fasteners and dark
                    // cooling slots. Subdivide rather than overlay coplanar faces.
                    val xs=floatArrayOf(0f,.12f,.28f,.72f,.88f,1f)
                    val ys=floatArrayOf(0f,.14f,.27f,.39f,.51f,.63f,.75f,.86f,1f)
                    for(k in 0 until xs.lastIndex)for(l in 0 until ys.lastIndex){
                        val detail=when{
                            k==0||k==4||l==0||l==7->mat
                            (k==1||k==3)&&(l==1||l==6)->Surface.FASTENER
                            k==2&&(l==2||l==4)->Surface.VENT
                            else->Surface.HATCH
                        }
                        fun point(u:Float,v:Float)=sample(u0+(u1-u0)*u,v0+(v1-v0)*v)
                        polygon(listOf(point(xs[k],ys[l]),point(xs[k+1],ys[l]),
                            point(xs[k+1],ys[l+1]),point(xs[k],ys[l+1])),center,detail)
                    }
                }else polygon(listOf(sample(u0,v0),sample(u1,v0),sample(u1,v1),sample(u0,v1)),center,mat)
            }
        }
        /** Angular side armor: a metallic chamfer, a tapered luminous channel
         * and dark lower armor. Split the existing face, never stack decals. */
        private fun flank(a:Vector3,b:Vector3,c:Vector3,d:Vector3,center:Vector3,light:Boolean){
            fun sample(u:Float,v:Float)=a.cpy().lerp(b,u).lerp(d.cpy().lerp(c,u),v)
            val long=abs(d.z-a.z)
            if(!light||long<.28f||min(a.dst(b),d.dst(c))<.045f){
                polygon(listOf(a,b,c,d),center,Surface.SIDE_DARK);return
            }
            // A pointed light inset in each longitudinal armor segment.
            val start=floatArrayOf(0f,.22f,.31f,.40f,1f)
            val mid=floatArrayOf(0f,.22f,.27f,.45f,1f)
            val end=floatArrayOf(0f,.38f,.385f,.40f,1f)
            val stations=floatArrayOf(0f,.13f,.82f,1f)
            val profiles=listOf(start,mid,mid,end)
            for(j in 0..2)for(k in 0..3){
                val surface=when(k){0->Surface.EDGE;1->Surface.SIDE_LIGHT;2->Surface.SEAM;else->Surface.SIDE_DARK}
                polygon(listOf(sample(profiles[j][k],stations[j]),sample(profiles[j][k+1],stations[j]),
                    sample(profiles[j+1][k+1],stations[j+1]),sample(profiles[j+1][k],stations[j+1])),center,surface)
            }
        }
        fun hull(x:Float,y:Float,zs:FloatArray,widths:FloatArray,heights:FloatArray,top:Surface,side:Surface,bottom:Surface){
            loft(x,y,zs,widths,heights,top,side,bottom,true)
        }
        /** Beveled octagonal cross sections along the longitudinal axis. */
        fun loft(x:Float,y:Float,zs:FloatArray,widths:FloatArray,heights:FloatArray,top:Surface,side:Surface,bottom:Surface,mainHull:Boolean=false){
            val rings=zs.indices.map{i->
                val w=widths[i]/2;val h=heights[i]/2
                val topW=if(mainHull).65f else .72f
                val lowerW=if(mainHull).81f else 1f
                val bottomW=if(mainHull).58f else .72f
                val upperY=if(mainHull).26f else .45f
                listOf(v(x-w*topW,y+h,zs[i]),v(x+w*topW,y+h,zs[i]),v(x+w,y+h*upperY,zs[i]),v(x+w*lowerW,y-h*.45f,zs[i]),
                    v(x+w*bottomW,y-h,zs[i]),v(x-w*bottomW,y-h,zs[i]),v(x-w*lowerW,y-h*.45f,zs[i]),v(x-w,y+h*upperY,zs[i]))
            }
            val center=v(x,y,(zs.first()+zs.last())/2)
            polygon(rings.first(),center,side);polygon(rings.last(),center,side)
            for(i in 0 until rings.lastIndex){
                for(j in 0..7){
                    val k=(j+1)%8
                    val surface=when(j){0->top;4->bottom;else->side}
                    val a=rings[i][j];val b=rings[i][k];val c=rings[i+1][k];val d=rings[i+1][j]
                    when{
                        j==0->panelFace(a,b,c,d,center,surface)
                        mainHull&&j==2->flank(a,b,c,d,center,true)
                        mainHull&&j==6->flank(b,a,d,c,center,true)
                        mainHull&&(j==1||j==7)->polygon(listOf(a,b,c,d),center,Surface.EDGE)
                        mainHull&&(j==3||j==5)->polygon(listOf(a,b,c,d),center,Surface.SIDE_DARK)
                        else->polygon(listOf(a,b,c,d),center,surface)
                    }
                }
            }
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,y,floatArrayOf(z-l/2,z+l/2),floatArrayOf(w,w),floatArrayOf(h,h),s,s,s)
        }
        fun wing(sign:Int,y:Float,span:Float,rootZ:Float,tipZ:Float,thick:Float){
            val a=v(sign*.28f,y,rootZ+.92f);val b=v(sign*span,y,tipZ);val c=v(sign*.48f,y,rootZ-.54f)
            val d=a.cpy().add(0f,-thick,0f);val e=b.cpy().add(0f,-thick,0f);val f=c.cpy().add(0f,-thick,0f)
            val center=a.cpy().add(b).add(c).add(d).add(e).add(f).scl(1f/6)
            polygon(listOf(a,b,c),center,Surface.PLATE);polygon(listOf(d,e,f),center,Surface.DARK)
            polygon(listOf(a,d,e,b),center,Surface.HULL);polygon(listOf(b,e,f,c),center,Surface.RED);polygon(listOf(c,f,d,a),center,Surface.HULL)
            val inset=a.cpy().lerp(b,.18f).lerp(c,.16f).add(0f,.012f,0f)
            val edge=b.cpy().lerp(a,.14f).lerp(c,.07f).add(0f,.012f,0f)
            val inner=c.cpy().lerp(a,.25f).lerp(b,.10f).add(0f,.012f,0f)
            polygon(listOf(inset,edge,inner),center,Surface.RED)
        }
        /** A convex angular armor plate with separate top and bottom vertices.
         * The points define the actual planform, not a scaled copy of one wing. */
        fun armor(points:List<Vector3>,thickness:Float,top:Surface,edge:Surface=Surface.HULL){
            val center=Vector3()
            points.forEach{center.add(it)};center.scl(1f/points.size)
            val bevel=edge==Surface.HULL&&thickness>.12f
            val upper=if(bevel)points.map{it.cpy().lerp(center,.08f)} else points
            val mid=if(bevel)points.map{it.cpy().add(0f,-thickness*.32f,0f)} else points
            val low=points.map{it.cpy().lerp(center,if(bevel).20f else 0f).add(0f,-thickness,0f)}
            center.y-=thickness/2
            polygon(upper,center,top);polygon(low,center,Surface.DARK)
            for(i in points.indices){
                val j=(i+1)%points.size
                val a=mid[i];val d=mid[j]
                if(bevel)polygon(listOf(upper[i],a,d,upper[j]),center,Surface.EDGE)
                if(bevel&&abs(a.z-d.z)>.55f&&min(abs(a.x),abs(d.x))>.28f)
                    flank(a,low[i],low[j],d,center,true)
                else polygon(listOf(a,low[i],low[j],d),center,edge)
            }
        }
        fun plate(side:Int,y:Float,thickness:Float,top:Surface,vararg xz:Float){
            require(xz.size>=6&&xz.size%2==0)
            armor(xz.indices.filter{it%2==0}.map{v(side*xz[it],y,xz[it+1])},thickness,top)
        }
        /** A luminous strip attached to a real plate, not a floating line. */
        fun strip(x1:Float,z1:Float,x2:Float,z2:Float,y:Float,width:Float){
            val dx=x2-x1;val dz=z2-z1;val l=sqrt(dx*dx+dz*dz)
            val nx=-dz/l*width/2;val nz=dx/l*width/2
            armor(listOf(v(x1+nx,y,z1+nz),v(x2+nx,y,z2+nz),v(x2-nx,y,z2-nz),v(x1-nx,y,z1-nz)),.013f,Surface.LIGHT,Surface.RED)
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            nozzles.add(Nozzle(x,y,z-.412f,r*.56f))
            loft(x,y,floatArrayOf(z-.34f,z+.30f),floatArrayOf(r*2,r*2.3f),floatArrayOf(r*2,r*2.3f),Surface.HULL,Surface.DARK,Surface.HULL)
            // Layered nozzle rim remains within the original outer sleeve.
            loft(x,y,floatArrayOf(z-.37f,z-.30f),floatArrayOf(r*1.93f,r*1.98f),floatArrayOf(r*1.93f,r*1.98f),Surface.NOZZLE_RIM,Surface.NOZZLE_RIM,Surface.NOZZLE_RIM)
            // Recessed-looking nozzle and bright core, with distinct dark outer sleeve.
            loft(x,y,floatArrayOf(z-.39f,z-.33f),floatArrayOf(r*1.55f,r*1.55f),floatArrayOf(r*1.55f,r*1.55f),Surface.DARK,Surface.DARK,Surface.DARK)
            loft(x,y,floatArrayOf(z-.41f,z-.39f),floatArrayOf(r*1.12f,r*1.12f),floatArrayOf(r*1.12f,r*1.12f),Surface.ENGINE,Surface.LIGHT,Surface.ENGINE)
            // Raised segmented collars and recessed-looking red rim markers.
            // Collars stay behind the nozzle face and never cover the core.
            loft(x,y,floatArrayOf(z-.285f,z-.245f,z-.215f),floatArrayOf(r*2.08f,r*2.23f,r*2.08f),
                floatArrayOf(r*2.08f,r*2.23f,r*2.08f),Surface.NOZZLE_RIM,Surface.NOZZLE_BAND,Surface.NOZZLE_RIM)
            loft(x,y,floatArrayOf(z-.085f,z-.035f,z+.005f),floatArrayOf(r*2.13f,r*2.28f,r*2.13f),
                floatArrayOf(r*2.13f,r*2.28f,r*2.13f),Surface.NOZZLE_RIM,Surface.NOZZLE_BAND,Surface.NOZZLE_RIM)
            val ring=listOf(-.72f to 1f,.72f to 1f,1f to .45f,1f to -.45f,.72f to -1f,-.72f to -1f,-1f to -.45f,-1f to .45f)
            fun rim(i:Int,t:Float,rad:Float,zz:Float):Vector3{
                val a=ring[i];val b=ring[(i+1)%8]
                return v(x+(a.first+(b.first-a.first)*t)*r*rad,y+(a.second+(b.second-a.second)*t)*r*rad,zz)
            }
            for(i in 0..7){
                polygon(listOf(rim(i,.19f,.83f,z-.385f),rim(i,.81f,.83f,z-.385f),
                    rim(i,.81f,.94f,z-.385f),rim(i,.19f,.94f,z-.385f)),v(x,y,z),Surface.SIDE_LIGHT)
                polygon(listOf(rim(i,.28f,1.13f,z-.238f),rim(i,.72f,1.13f,z-.238f),
                    rim(i,.72f,1.16f,z-.062f),rim(i,.28f,1.16f,z-.062f)),v(x,y,z),Surface.EDGE)
            }
        }
        fun emblem(z:Float,scale:Float){
            // Clip each vector triangle against each upward-facing armor
            // triangle in XZ. Every fragment follows its supporting plane;
            // never bridge gaps or interpolate across armor steps.
            data class P(val x:Float,val z:Float)
            fun cross(a:P,b:P,c:P)=(b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x)
            val mark=VektarInsignia.triangles.map{t->listOf(t.a,t.b,t.c).map{P(it.x*scale*2f,z+it.y*scale*2f)}}
            val hull=faces.toList()
            for(f in hull){
                if(f.surface.emissive||f.surface==Surface.GLASS)continue
                val n=f.normal()
                if(n.y<=.20f)continue
                val edges=listOf(P(f.a.x,f.a.z),P(f.b.x,f.b.z),P(f.c.x,f.c.z))
                val orient=if(cross(edges[0],edges[1],edges[2])>0f)1f else -1f
                val loX=edges.minOf{it.x};val hiX=edges.maxOf{it.x}
                val loZ=edges.minOf{it.z};val hiZ=edges.maxOf{it.z}
                for(tri in mark){
                    if(tri.maxOf{it.x}<loX||tri.minOf{it.x}>hiX||tri.maxOf{it.z}<loZ||tri.minOf{it.z}>hiZ)continue
                    var poly=tri
                    for(i in 0..2){
                        if(poly.isEmpty())break
                        val e=edges[i];val next=edges[(i+1)%3]
                        val out=mutableListOf<P>()
                        var prev=poly.last();var dp=cross(e,next,prev)*orient
                        for(cur in poly){
                            val dc=cross(e,next,cur)*orient
                            if((dp>=0f)!=(dc>=0f)){
                                val k=dp/(dp-dc)
                                out.add(P(prev.x+(cur.x-prev.x)*k,prev.z+(cur.z-prev.z)*k))
                            }
                            if(dc>=0f)out.add(cur)
                            prev=cur;dp=dc
                        }
                        poly=out
                    }
                    if(poly.size<3)continue
                    fun lift(q:P):Vector3{
                        val y=f.a.y-(n.x*(q.x-f.a.x)+n.z*(q.z-f.a.z))/n.y
                        return Vector3(q.x,y+.006f,q.z)
                    }
                    for(i in 1 until poly.lastIndex){
                        val va=lift(poly[0]);val vb=lift(poly[i]);val vc=lift(poly[i+1])
                        if(vb.cpy().sub(va).crs(vc.cpy().sub(va)).y>0f)triangle(va,vb,vc,Surface.MARK)
                        else triangle(va,vc,vb,Surface.MARK)
                    }
                }
            }
        }
    }
    /** Three individually constructed silhouettes, traced qualitatively from
     * the approved red fleet sheet (front three ships). The sheet gives a
     * three-quarter view, so unseen surfaces are interpreted, not measured. */
    private fun buildLight(index:Int,s:Spec):Ship{
        val m=Mesh()
        when(index){
            0->{
                // Compact narrow arrow, small rear fins, exposed paired drives.
                m.hull(0f,0f,floatArrayOf(-1.85f,-1.45f,-.65f,.28f,1.58f,2.30f),
                    floatArrayOf(.67f,1.18f,1.26f,.91f,.28f,.028f),
                    floatArrayOf(.36f,.48f,.45f,.31f,.13f,.025f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                m.loft(0f,.15f,floatArrayOf(-1.48f,-.62f,.15f,1.60f,2.20f),
                    floatArrayOf(.48f,.62f,.46f,.14f,.025f),floatArrayOf(.17f,.27f,.17f,.045f,.02f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.30f,floatArrayOf(-.92f,-.65f,-.18f,.30f),
                    floatArrayOf(.19f,.37f,.30f,.07f),floatArrayOf(.09f,.19f,.13f,.035f),
                    Surface.GLASS,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.105f,.13f,Surface.PLATE,.22f,.20f,.61f,-.30f,.86f,-1.32f,.48f,-1.68f,.20f,-.90f)
                    m.plate(side,.119f,.035f,Surface.RED,.30f,-.12f,.58f,-.45f,.74f,-1.22f,.44f,-1.14f)
                    m.loft(side*.40f,-.055f,floatArrayOf(-1.96f,-1.42f,-.64f,.16f),
                        floatArrayOf(.27f,.38f,.31f,.06f),floatArrayOf(.28f,.35f,.25f,.08f),Surface.HULL,Surface.DARK,Surface.DARK)
                    m.engine(side*.40f,-.055f,-1.96f,.14f)
                    m.strip(side*.38f,-.46f,side*.13f,.94f,.244f,.027f)
                    m.box(side*.27f,.30f,-1.02f,.12f,.08f,.34f,Surface.DARK)
                    m.box(side*.27f,.346f,-.94f,.07f,.02f,.12f,Surface.LIGHT)
                }
                m.box(0f,.45f,-.75f,.065f,.07f,.26f,Surface.PLATE)
                m.emblem(.40f,.19f)
            }
            1->{
                // Distinct swept fighter: narrow spear nose, a broad segmented
                // shoulder, sharply trailing wing tips and chunky gun pods.
                m.hull(0f,0f,floatArrayOf(-1.75f,-1.20f,-.44f,.45f,1.60f,2.48f),
                    floatArrayOf(.90f,1.49f,1.32f,.68f,.25f,.025f),
                    floatArrayOf(.42f,.58f,.61f,.36f,.14f,.028f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    // Outer wing tips reach farther aft than the fuselage, with
                    // a recessed inner trailing edge visible in top view.
                    m.plate(side,.17f,.20f,Surface.PLATE,.25f,.70f,.88f,.05f,1.62f,-1.86f,1.06f,-1.52f,.57f,-.83f)
                    m.plate(side,.188f,.047f,Surface.RED,.40f,.31f,.86f,-.20f,1.42f,-1.57f,1.02f,-1.27f)
                    m.plate(side,.08f,.15f,Surface.DARK,.60f,-.22f,.91f,-.42f,1.22f,-1.45f,.77f,-.96f)
                    m.loft(side*.69f,.08f,floatArrayOf(-1.55f,-1.18f,-.40f,.49f),
                        floatArrayOf(.36f,.46f,.40f,.10f),floatArrayOf(.39f,.48f,.35f,.14f),
                        Surface.HULL,Surface.DARK,Surface.DARK)
                    m.engine(side*.64f,.025f,-1.76f,.21f)
                    m.strip(side*.92f,-1.18f,side*.60f,-.39f,.22f,.043f)
                    m.box(side*.46f,.33f,-1.08f,.16f,.055f,.28f,Surface.LIGHT)
                    // A second beveled armor slab on each root.
                    m.loft(side*.42f,.26f,floatArrayOf(-1.20f,-.58f,.33f,.80f),
                        floatArrayOf(.27f,.32f,.19f,.045f),floatArrayOf(.16f,.20f,.13f,.025f),
                        Surface.RED,Surface.HULL,Surface.DARK)
                }
                m.loft(0f,.26f,floatArrayOf(-1.05f,-.55f,.06f,.78f,2.32f),
                    floatArrayOf(.47f,.72f,.55f,.28f,.03f),floatArrayOf(.20f,.27f,.20f,.08f,.02f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.40f,floatArrayOf(-.76f,-.35f,.10f,.64f),
                    floatArrayOf(.25f,.52f,.39f,.06f),floatArrayOf(.11f,.25f,.19f,.045f),Surface.GLASS,Surface.HULL,Surface.DARK)
                m.emblem(.90f,.17f)
            }
            else->{
                // Interceptor: continuous long armored delta, broad shoulders
                // near the rear and separate elongated engine nacelles.
                m.hull(0f,0f,floatArrayOf(-2.34f,-1.88f,-1.20f,-.35f,.70f,1.85f,3.00f),
                    floatArrayOf(1.08f,1.66f,2.04f,1.69f,1.09f,.49f,.028f),
                    floatArrayOf(.43f,.61f,.64f,.53f,.38f,.17f,.028f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.14f,.23f,Surface.PLATE,.06f,2.66f,.66f,.88f,1.31f,-.86f,1.16f,-1.95f,.51f,-2.13f)
                    m.plate(side,.154f,.04f,Surface.RED,.18f,2.03f,.75f,.26f,1.15f,-.91f,.93f,-1.59f,.46f,-1.23f)
                    m.plate(side,-.06f,.19f,Surface.DARK,.48f,.25f,1.12f,-.88f,.94f,-2.19f,.52f,-1.90f)
                    m.loft(side*.72f,.075f,floatArrayOf(-2.58f,-2.10f,-1.28f,-.55f,.36f),
                        floatArrayOf(.43f,.56f,.62f,.44f,.08f),floatArrayOf(.44f,.54f,.58f,.42f,.10f),
                        Surface.RED,Surface.DARK,Surface.HULL)
                    m.engine(side*.72f,.075f,-2.55f,.235f)
                    m.loft(side*.47f,.31f,floatArrayOf(-1.65f,-1.10f,-.30f,.48f,1.42f),
                        floatArrayOf(.24f,.32f,.25f,.16f,.035f),floatArrayOf(.18f,.24f,.17f,.10f,.025f),
                        Surface.HULL,Surface.DARK,Surface.DARK)
                    m.strip(side*.86f,-1.16f,side*.49f,.22f,.158f,.04f)
                    for(j in 0..2)m.box(side*.65f,.42f,-1.28f+j*.22f,.085f,.028f,.09f,Surface.LIGHT)
                }
                m.engine(0f,-.04f,-2.36f,.19f)
                m.loft(0f,.23f,floatArrayOf(-1.92f,-1.18f,-.27f,.84f,2.85f),
                    floatArrayOf(.35f,.74f,.61f,.32f,.03f),floatArrayOf(.25f,.40f,.29f,.12f,.025f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.48f,floatArrayOf(-1.22f,-.81f,-.12f,.48f),
                    floatArrayOf(.21f,.46f,.36f,.055f),floatArrayOf(.12f,.25f,.18f,.035f),
                    Surface.GLASS,Surface.HULL,Surface.DARK)
                m.emblem(1.08f,.24f)
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return MilitaryArmament.install(0,index,Ship(s.name,s.length,m.faces.toList(),radius,m.nozzles.toList()))
    }

    /** Separate capital ship structures. The approved perspective sheet is
     * the visual reference; underside details and dimensions are interpreted. */
    private fun build(index:Int,s:Spec):Ship{
        if(index<3)return buildLight(index,s)
        val m=Mesh()
        when(index){
            3->{
                // Corvette: compact thick arrow, split shoulder armor, low aft bridge.
                m.hull(0f,0f,floatArrayOf(-2.60f,-2.15f,-1.35f,-.40f,.75f,2.12f,3.04f),
                    floatArrayOf(1.55f,2.36f,2.54f,2.04f,1.25f,.48f,.035f),
                    floatArrayOf(.70f,.91f,.88f,.75f,.51f,.22f,.035f),Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.29f,.32f,Surface.PLATE,.13f,2.60f,.94f,.68f,1.56f,-1.13f,1.30f,-2.12f,.64f,-1.78f)
                    m.plate(side,.31f,.055f,Surface.RED,.29f,1.95f,.78f,.54f,1.33f,-.94f,1.13f,-1.52f,.61f,-1.05f)
                    m.loft(side*.95f,.06f,floatArrayOf(-2.72f,-2.28f,-1.30f,-.44f,.52f),
                        floatArrayOf(.46f,.69f,.76f,.53f,.08f),floatArrayOf(.55f,.75f,.72f,.52f,.12f),Surface.HULL,Surface.DARK,Surface.DARK)
                    m.engine(side*.95f,.06f,-2.70f,.25f)
                    m.strip(side*1.35f,-1.12f,side*.82f,.39f,.32f,.045f)
                    for(j in 0..2)m.box(side*1.10f,.45f,-1.62f+j*.23f,.12f,.055f,.12f,Surface.LIGHT)
                }
                m.loft(0f,.32f,floatArrayOf(-2.12f,-1.05f,.05f,1.22f,2.84f),
                    floatArrayOf(.68f,1.03f,.91f,.46f,.04f),floatArrayOf(.29f,.45f,.35f,.17f,.03f),Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.69f,floatArrayOf(-1.86f,-1.51f,-.79f,-.46f),
                    floatArrayOf(.62f,.96f,.78f,.26f),floatArrayOf(.36f,.48f,.43f,.16f),Surface.HULL,Surface.PLATE,Surface.DARK)
                m.box(0f,.89f,-.98f,.62f,.13f,.31f,Surface.GLASS)
                m.engine(0f,-.14f,-2.53f,.24f)
                m.emblem(1.37f,.29f)
            }
            4->{
                // Frigate: broad stepped armor belt and two long weapon sponsons.
                m.hull(0f,0f,floatArrayOf(-3.02f,-2.65f,-1.62f,-.62f,.82f,2.48f,3.62f),
                    floatArrayOf(1.94f,2.94f,3.22f,2.80f,1.93f,.67f,.035f),
                    floatArrayOf(.85f,1.12f,1.16f,1.03f,.71f,.29f,.04f),Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.36f,.44f,Surface.HULL,.12f,3.21f,1.08f,1.05f,1.88f,-.91f,1.66f,-2.36f,.86f,-2.60f)
                    m.plate(side,.385f,.09f,Surface.RED,.27f,2.53f,.91f,.77f,1.61f,-.92f,1.42f,-1.86f,.77f,-1.52f)
                    m.plate(side,.50f,.14f,Surface.PLATE,.57f,.69f,1.17f,-.44f,1.52f,-1.75f,.82f,-1.99f,.51f,-.83f)
                    m.loft(side*1.16f,.08f,floatArrayOf(-3.15f,-2.72f,-1.67f,-.71f,.52f),
                        floatArrayOf(.55f,.82f,.86f,.61f,.10f),floatArrayOf(.68f,.90f,.86f,.66f,.15f),Surface.RED,Surface.DARK,Surface.HULL)
                    m.engine(side*1.16f,.08f,-3.14f,.28f)
                    m.engine(side*.48f,-.14f,-2.98f,.25f)
                    m.strip(side*1.57f,-1.30f,side*.95f,.34f,.405f,.05f)
                    for(j in 0..3){
                        m.box(side*1.40f,.45f,-2.04f+j*.29f,.22f,.15f,.20f,Surface.DARK)
                        m.box(side*1.40f,.535f,-2.04f+j*.29f,.13f,.025f,.11f,Surface.LIGHT)
                    }
                }
                m.loft(0f,.44f,floatArrayOf(-2.65f,-1.38f,-.22f,1.24f,3.32f),
                    floatArrayOf(.75f,1.30f,1.16f,.60f,.035f),floatArrayOf(.34f,.51f,.42f,.23f,.035f),Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.86f,floatArrayOf(-2.46f,-1.97f,-.86f,-.53f),
                    floatArrayOf(.85f,1.32f,1.08f,.36f),floatArrayOf(.47f,.62f,.54f,.17f),Surface.HULL,Surface.PLATE,Surface.DARK)
                m.loft(0f,1.20f,floatArrayOf(-2.16f,-1.82f,-1.12f,-.88f),
                    floatArrayOf(.55f,.88f,.72f,.19f),floatArrayOf(.22f,.37f,.28f,.08f),Surface.GLASS,Surface.HULL,Surface.DARK)
                m.box(0f,1.45f,-1.72f,.14f,.28f,.18f,Surface.PLATE)
                m.emblem(1.25f,.36f)
            }
            else->{
                // Battleship: long multi-deck wedge, heavy shoulder terraces,
                // forward gun deck, tall aft command tower and six drives.
                m.hull(0f,0f,floatArrayOf(-3.78f,-3.36f,-2.37f,-1.18f,.45f,2.18f,3.55f,4.52f),
                    floatArrayOf(2.56f,3.56f,3.98f,3.72f,2.89f,1.68f,.66f,.045f),
                    floatArrayOf(1.14f,1.42f,1.48f,1.35f,1.04f,.67f,.29f,.045f),Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.40f,.48f,Surface.HULL,.12f,4.14f,1.39f,1.35f,2.34f,-1.45f,2.11f,-3.10f,1.06f,-3.36f)
                    m.plate(side,.43f,.08f,Surface.RED,.29f,3.58f,1.22f,1.06f,2.09f,-1.44f,1.86f,-2.69f,1.09f,-2.30f)
                    m.plate(side,.65f,.24f,Surface.PLATE,.49f,2.04f,1.22f,.28f,1.87f,-1.57f,1.62f,-2.52f,.85f,-2.22f)
                    m.plate(side,.82f,.22f,Surface.HULL,.51f,.67f,1.18f,-.48f,1.51f,-2.04f,.85f,-2.50f,.48f,-1.44f)
                    m.loft(side*1.58f,.02f,floatArrayOf(-3.88f,-3.43f,-2.38f,-1.21f,.28f),
                        floatArrayOf(.66f,.95f,1.04f,.79f,.12f),floatArrayOf(.78f,1.02f,1.14f,.82f,.18f),Surface.RED,Surface.DARK,Surface.HULL)
                    m.engine(side*1.58f,.02f,-3.84f,.33f)
                    m.engine(side*.91f,-.10f,-3.76f,.30f)
                    m.engine(side*.32f,-.14f,-3.68f,.26f)
                    m.strip(side*1.95f,-1.74f,side*1.20f,.52f,.455f,.062f)
                    m.strip(side*1.08f,-.67f,side*.69f,.50f,.845f,.035f)
                    for(j in 0..5){
                        m.box(side*1.77f,.52f,-2.89f+j*.30f,.28f,.21f,.23f,Surface.DARK)
                        m.box(side*1.77f,.637f,-2.89f+j*.30f,.16f,.025f,.15f,Surface.LIGHT)
                    }
                }
                m.loft(0f,.52f,floatArrayOf(-3.32f,-2.32f,-.85f,.85f,2.53f,4.23f),
                    floatArrayOf(.95f,1.66f,1.52f,1.17f,.54f,.035f),floatArrayOf(.51f,.72f,.65f,.43f,.21f,.035f),Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,1.02f,floatArrayOf(-3.22f,-2.68f,-1.32f,-.95f),
                    floatArrayOf(1.15f,1.80f,1.45f,.42f),floatArrayOf(.62f,.76f,.65f,.24f),Surface.HULL,Surface.PLATE,Surface.DARK)
                m.loft(0f,1.48f,floatArrayOf(-2.93f,-2.51f,-1.62f,-1.27f),
                    floatArrayOf(.77f,1.26f,.98f,.24f),floatArrayOf(.37f,.55f,.45f,.12f),Surface.HULL,Surface.DARK,Surface.HULL)
                m.loft(0f,1.83f,floatArrayOf(-2.67f,-2.38f,-1.84f,-1.55f),
                    floatArrayOf(.43f,.79f,.67f,.17f),floatArrayOf(.21f,.31f,.24f,.07f),Surface.GLASS,Surface.PLATE,Surface.DARK)
                m.box(0f,2.15f,-2.33f,.13f,.41f,.14f,Surface.PLATE)
                m.box(0f,2.30f,-2.33f,.40f,.065f,.09f,Surface.RED)
                m.emblem(2.01f,.43f)
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return MilitaryArmament.install(0,index,Ship(s.name,s.length,m.faces.toList(),radius,m.nozzles.toList()))
    }
}
