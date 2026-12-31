package com.astraquor.game.render
import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Surface
object TargonStations {
    private class Part(val surface:Surface,val faces:MutableList<VektarFleet.Face>,val guide:com.astraquor.game.model.StationGuide?=null){
        fun rect(a:Vector3,b:Vector3,c:Vector3,d:Vector3,n:Vector3){
            fun tri(a:Vector3,b:Vector3,c:Vector3){
                if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>1e-12f)faces.add(VektarFleet.Face(a,b,c,surface,guide))
            }
            tri(a,b,c);tri(a,c,d)
        }
        /** Tiny emissive core plus a soft radial halo. The glow is mostly
         * transparent rather than a solid enlarged lamp mesh. */
        fun orb(x:Float,y:Float,z:Float,r:Float){
            val n=10
            fun v(i:Int,j:Int):Vector3{
                val a=i*PI.toFloat()/4f;val b=j*2f*PI.toFloat()/n
                return Vector3(x+r*sin(a)*cos(b),y+r*cos(a),z+r*sin(a)*sin(b))
            }
            for(i in 0 until 4)for(j in 0 until n)
                rect(v(i,j),v(i,j+1),v(i+1,j+1),v(i+1,j),Vector3())
            val halo=StationPortLayout.GUIDE_HALO_RADIUS*(r/StationPortLayout.GUIDE_RADIUS)
            val radii=floatArrayOf(0f,.19f,.49f,1f)
            val opacity=floatArrayOf(.46f,.29f,.07f,0f)
            // Three crossed radial gradients: no opaque disc, no hard outline.
            for(axis in 0..2)for(j in 0 until 10){
                fun glow(k:Int,ring:Int):Vector3{
                    val a=k*2f*PI.toFloat()/10f
                    val u=cos(a)*halo*radii[ring];val w=sin(a)*halo*radii[ring]
                    return when(axis){0->Vector3(x,y+u,z+w);1->Vector3(x+u,y,z+w);else->Vector3(x+u,y+w,z)}
                }
                for(i in 0 until radii.lastIndex){
                    val a=glow(j,i);val b=glow(j+1,i);val c=glow(j+1,i+1);val d=glow(j,i+1)
                    if(i>0)faces.add(VektarFleet.Face(a,b,c,surface,guide,floatArrayOf(opacity[i],opacity[i],opacity[i+1])))
                    faces.add(VektarFleet.Face(a,c,d,surface,guide,floatArrayOf(opacity[i],opacity[i+1],opacity[i+1])))
                }
            }
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            fun v(i:Int)=Vector3(x+(if(i and 1==0)-w/2 else w/2),y+(if(i and 2==0)-h/2 else h/2),z+(if(i and 4==0)-d/2 else d/2))
            for(q in listOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3)))rect(v(q[0]),v(q[1]),v(q[2]),v(q[3]),Vector3())
        }
    }
    val ships by lazy{(0..3).map{build(it)}}
    data class ProjectorLayout(val x:Float,val z:Float,val roof:Float,val height:Float,val spacing:Float){
        val base get()=roof+height
        val signY get()=base+.85f
        val beamEnd get()=signY+.15f
    }
    fun projectorLayout(kind:Int)=when(kind){
        0->ProjectorLayout(0f,-1.25f,1.705f,.16f,.65f)
        1->ProjectorLayout(0f,-.42f,.905f,.18f,.78f)
        2->ProjectorLayout(0f,-.55f,1.06f,.16f,.20f)
        else->ProjectorLayout(0f,-.60f,1.05f,.18f,.58f)
    }
    val holograms by lazy{(0..3).map{build(it,true)}}
    // Both cultures use the same certified hangar/pier interfaces, but not the same station hull.
    internal fun buildVektar(kind:Int)=build(kind,false,true)
    internal fun buildVektarHologram(kind:Int)=build(kind,true,true)
    internal fun buildSiran(kind:Int)=build(kind,siran=true)
    internal fun buildSiranHologram(kind:Int)=build(kind,hologram=true,siran=true)
    internal fun buildElior(kind:Int)=build(kind,elior=true)
    internal fun buildEliorHologram(kind:Int)=build(kind,hologram=true,elior=true)
    private fun build(kind:Int,hologram:Boolean=false,vektar:Boolean=false,siran:Boolean=false,elior:Boolean=false):VektarFleet.Ship{
        val faces=mutableListOf<VektarFleet.Face>()
        val hull=Part(when{ elior->Surface.CE_HULL;siran->Surface.CS_HULL;vektar->Surface.CV_HULL;else->Surface.STATION_SILVER },faces)
        val panel=Part(when{ elior->Surface.CE_PLATE;siran->Surface.CS_PLATE;vektar->Surface.CV_PLATE;else->Surface.STATION_PANEL },faces)
        val edge=Part(Surface.EDGE,faces)
        val warm=Part(Surface.STATION_LAMP,faces)
        val dark=Part(Surface.DARK,faces)
        val trim=Part(when{ elior->Surface.CE_TRIM;siran->Surface.CS_TRIM;vektar->Surface.CV_RED;else->Surface.STATION_YELLOW },faces)
        val light=Part(when{ elior->Surface.ELIOR_LIGHT;siran->Surface.SIRAN_LIGHT;vektar->Surface.LIGHT;else->Surface.STATION_AMBER },faces)
        val glass=Part(Surface.SIRAN_LIGHT,faces)
        val field=Part(Surface.STATION_FIELD,faces)
        val ripple=Part(Surface.STATION_RIPPLE,faces)
        val beamGlow=Part(Surface.STATION_BEAM,faces)
        // Replace a flat quad with a continuous recessed-channel surface.
        fun grooved(a:Vector3,b:Vector3,c:Vector3,d:Vector3,inward:Vector3){
            val width=a.dst(b);val length=a.dst(d)
            if(min(width,length)<.045f){hull.rect(a,b,c,d,Vector3());return}
            val depth=minOf(.009f,min(width,length)*.045f)
            fun v(u:Float,v:Float,k:Float)=a.cpy().lerp(b,u).lerp(d.cpy().lerp(c,u),v).mulAdd(inward,depth*k)
            val rows=mutableListOf(0f to 0f)
            for(center in listOf(.25f,.50f,.75f)){
                rows.add(center-.055f to 0f);rows.add(center-.035f to 1f)
                rows.add(center+.035f to 1f);rows.add(center+.055f to 0f)
            }
            rows.add(1f to 0f)
            val cols=listOf(0f,.12f,.15f,.85f,.88f,1f)
            for(i in 0 until rows.lastIndex)for(j in 0 until cols.lastIndex){
                val (v0,k0)=rows[i];val(v1,k1)=rows[i+1]
                fun p(u:Float,row:Float,k:Float)=v(u,row,k*(if(u >= .15f && u <= .85f)1f else 0f))
                val mat=if(k0==1f&&k1==1f&&j==2)panel else hull
                mat.rect(p(cols[j],v0,k0),p(cols[j+1],v0,k0),p(cols[j+1],v1,k1),p(cols[j],v1,k1),Vector3())
            }
        }
        fun armored(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            val cut=min(w,h)*.24f
            val outline=listOf(
                -w/2+cut to -h/2, w/2-cut to -h/2,
                w/2 to -h/2+cut,w/2 to h/2-cut,
                w/2-cut to h/2,-w/2+cut to h/2,
                -w/2 to h/2-cut,-w/2 to -h/2+cut)
            fun v(i:Int,zz:Float,k:Float):Vector3{
                val q=outline[i%8];return Vector3(x+q.first*k,y+q.second*k,z+zz)
            }
            fun face(a:Vector3,b:Vector3,c:Vector3,d:Vector3){
                val n=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
                hull.rect(a,b,c,d,n)
            }
            for(i in 0..7){
                val j=(i+1)%8
                val a=v(i,-d*.38f,1f);val b=v(j,-d*.38f,1f);val c=v(j,d*.38f,1f);val e=v(i,d*.38f,1f)
                val inward=Vector3(x,y,a.z).sub(a.cpy().lerp(b,.5f)).nor()
                grooved(a,b,c,e,inward)
                face(v(i,-d*.5f,.76f),v(j,-d*.5f,.76f),v(j,-d*.38f,1f),v(i,-d*.38f,1f))
                face(v(i,d*.38f,1f),v(j,d*.38f,1f),v(j,d*.5f,.76f),v(i,d*.5f,.76f))

            }
            for(side in listOf(-1f,1f)){
                val zz=z+side*d*.5f
                val q=(0..7).map{v(it,side*d*.5f,.76f)}
                val l=x-w*.38f+cut*.76f;val rr=x+w*.38f-cut*.76f
                val lo=y-h*.38f;val hi=y+h*.38f
                fun p(xx:Float,yy:Float)=Vector3(xx,yy,zz)
                fun cap(a:Vector3,b:Vector3,c:Vector3,d:Vector3){
                    if(side>0)face(a,b,c,d) else face(d,c,b,a)
                }
                val a=p(l,lo);val b=p(rr,lo);val c=p(rr,hi);val e=p(l,hi)
                if(side>0)grooved(a,b,c,e,Vector3(0f,0f,-1f)) else grooved(b,a,e,c,Vector3(0f,0f,1f))
                cap(q[0],q[5],q[6],q[7]);cap(q[1],q[2],q[3],q[4])
            }
        }
        fun module(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            armored(x,y,z,w,h,d)
            // Raised perimeter surrounds a lower inset panel, clear of the end cap.
            if(w>.32f&&h>.25f&&d>.25f){
                for(side in listOf(-1f,1f)){
                    val zz=z+side*(d*.5f+.009f)
                    val pw=w*.48f;val ph=h*.48f
                    panel.box(x,y,zz,pw,ph,.012f)
                    for(k in listOf(-1f,1f)){
                        edge.box(x+k*pw*.47f,y,zz+side*.012f,pw*.06f,ph,.012f)
                        edge.box(x,y+k*ph*.47f,zz+side*.012f,pw*.88f,ph*.06f,.012f)
                    }
                    for(k in -2..2)dark.box(x+k*pw*.15f,y,zz+side*.010f,pw*.055f,ph*.55f,.006f)
                    warm.box(x,y-ph*.34f,zz+side*.017f,pw*.22f,ph*.045f,.006f)
                }
            }
            val cut=min(w,h)*.24f
            val span=w-2*cut
            for(side in listOf(-1f,1f)){
                val yy=y+side*(h*.5f+.012f)
                val xx=x+side*(w*.5f+.012f)
                for(i in 0..4){
                    val zz=z+d*((i+.5f)/5f-.5f)*.76f
                    panel.box(x,yy,zz,span*.94f,.006f,d*.139f)
                    edge.box(x,yy+side*.010f,zz,span*.87f,.003f,d*.116f)
                    if(i==0||i==4){
                        trim.box(x,yy+side*.016f,zz,span*.92f,.005f,d*.11f)
                        warm.box(x,yy+side*.023f,zz,span*.54f,.004f,d*.009f)
                    }
                    if(w>.38f&&d>.38f){
                        for(k in listOf(-1f,1f)){
                            panel.box(x+k*span*.42f,yy+side*.017f,zz,span*.018f,.005f,d*.09f)
                            for(j in listOf(-1f,1f))edge.box(x+k*span*.39f,yy+side*.024f,zz+j*d*.045f,.012f,.006f,.012f)
                        }
                        val hx=x+span*.23f
                        dark.box(hx,yy+side*.017f,zz,span*.28f,.005f,d*.095f)
                        panel.box(hx,yy+side*.024f,zz,span*.23f,.004f,d*.075f)
                        trim.box(hx,yy+side*.031f,zz,span*.11f,.003f,d*.012f)
                        for(k in listOf(-1f,1f)){
                            warm.box(hx+k*span*.105f,yy+side*.032f,zz,span*.012f,.004f,d*.065f)
                        }
                        if(i%2==0){
                            dark.box(x-span*.23f,yy+side*.018f,zz,span*.30f,.005f,d*.10f)
                            for(k in -2..2)edge.box(x-span*.23f,yy+side*.026f,zz+k*d*.017f,span*.26f,.004f,d*.006f)
                        }
                    }
                    if(h>.30f&&d>.40f&&w>.32f){
                        trim.box(xx,y+h*.29f,zz,.006f,h*.09f,d*.135f)
                        warm.box(xx+side*.010f,y+h*.29f,zz,.004f,h*.022f,d*.095f)
                        for(deck in listOf(-.16f,.16f)){
                            val wy=y+h*deck
                            dark.box(xx,wy,zz,.006f,h*.105f,d*.125f)
                            for(k in -2..2){
                                val wz=zz+k*d*.022f
                                val material=if((i+k+kind+7)%4==0)panel else warm
                                material.box(xx+side*.009f,wy,wz,.004f,h*.057f,d*.014f)
                            }
                        }
                    }else{
                        dark.box(xx,y,zz,.006f,h*.30f,d*.045f)
                        light.box(xx+side*.010f,y,zz,.004f,h*.10f,d*.025f)
                    }
                }
            }
        }
        fun dock(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            dark.box(x,y-h*.5f,z,w,.065f,d)
            dark.box(x,y+h*.5f,z,w,.065f,d)
            for(side in listOf(-1f,1f)){
                hull.box(x+side*w*.5f,y,z,.07f,h,d)
                for(i in 0..5)light.box(x+side*(w*.5f-.045f),y-h*.36f,z+d*(i/5f-.5f),.025f,.025f,.045f)
            }
            dark.box(x,y,z-d*.5f,w,h,.07f)
            trim.box(x,y+h*.5f,z+d*.5f,w,.085f,.06f)
            dark.box(x,y-h*.5f-.04f,z+d*.72f,w*1.18f,.09f,d*.48f)
            for(side in listOf(-1f,1f)){
                armored(x+side*w*.57f,y,z+d*.36f,.13f,h*1.25f,.30f)
                for(i in 0..5)light.box(x+side*w*.49f,y-h*.5f+.012f,z+d*(.51f+i*.065f),.035f,.012f,.025f)
            }
        }
        fun beam(a:Vector3,b:Vector3,w:Float){
            val axis=b.cpy().sub(a).nor()
            val u=axis.cpy().crs(if(abs(axis.y)>.9f)Vector3.X else Vector3.Y).nor().scl(w/2)
            val v=axis.cpy().crs(u).nor().scl(w/2)
            fun ring(p:Vector3)=listOf(p.cpy().add(u).add(v),p.cpy().sub(u).add(v),p.cpy().sub(u).sub(v),p.cpy().add(u).sub(v))
            val x=ring(a);val y=ring(b)
            for(i in 0..3){val j=(i+1)%4;grooved(x[i],x[j],y[j],y[i],a.cpy().sub(x[i].cpy().lerp(x[j],.5f)).nor())}
            hull.rect(x[3],x[2],x[1],x[0],Vector3());hull.rect(y[0],y[1],y[2],y[3],Vector3())
        }
        fun tank(x:Float,y:Float,z:Float,r:Float,h:Float){
            val profile=listOf(-.50f to .62f,-.48f to .76f,-.45f to .88f,-.40f to .97f,-.35f to 1f,
                -.31f to 1f,-.30f to 1.045f,-.27f to 1.045f,-.26f to 1f,
                -.04f to 1f,-.03f to 1.035f,.03f to 1.035f,.04f to 1f,
                .26f to 1f,.27f to 1.045f,.30f to 1.045f,.31f to 1f,
                .35f to 1f,.40f to .97f,.45f to .88f,.48f to .76f,.50f to .62f)
            fun v(i:Int,p:Pair<Float,Float>):Vector3{
                val angle=i*PI.toFloat()/32f
                return Vector3(x+cos(angle)*r*p.second,y+h*p.first,z+sin(angle)*r*p.second)
            }
            for(i in 0..63){
                for(k in 0 until profile.lastIndex){
                    val p=profile[k];val q=profile[k+1]
                    val material=if(k==6||k==14)trim else if(k==10)panel else hull
                    material.rect(v(i,p),v(i,q),v(i+1,q),v(i+1,p),Vector3())
                }
                hull.rect(Vector3(x,y+h*.5f,z),v(i+1,profile.last()),v(i,profile.last()),Vector3(x,y+h*.5f,z),Vector3())
                hull.rect(Vector3(x,y-h*.5f,z),v(i,profile.first()),v(i+1,profile.first()),Vector3(x,y-h*.5f,z),Vector3())
            }
            for(side in listOf(-1f,1f)){
                panel.box(x+side*r*.97f,y,z,r*.12f,h*.16f,r*.48f)
                trim.box(x+side*r*1.04f,y,z,r*.035f,h*.035f,r*.30f)
            }
        }
        // Continuous monoline lettering, not pixel blocks.
        fun label(value:String,x:Float,y:Float,z:Float,size:Float,back:Boolean=false,axis:Float=0f){
            val glyphs=mapOf(
                'A' to "06 30 66|14 54",'B' to "06 00 40 51 43 03|43 55 46 06",
                'C' to "60 20 02 04 26 66",'D' to "06 00 40 62 64 46 06",'E' to "60 00 06 66|03 43",
                'F' to "60 00 06|03 43",'G' to "60 20 02 04 26 66 63 43",
                'H' to "00 06|60 66|03 63",'I' to "10 50|30 36|16 56",
                'L' to "00 06 66",'M' to "06 00 33 60 66",'K' to "00 06|60 03 66",'N' to "06 00 66 60",
                'O' to "20 40 62 64 46 26 04 02 20",'P' to "06 00 40 61 62 43 03",
                'R' to "06 00 40 61 62 43 03|33 66",'S' to "60 20 01 02 23 43 64 65 46 06",
                'T' to "00 60|30 36",'U' to "00 04 26 46 64 60",'Y' to "00 33 60|33 36",'V' to "00 36 60",'X' to "00 66|60 06",
                '1' to "12 30 36|16 56",'2' to "01 20 40 61 62 06 66",
                '3' to "00 60 33 53 65 46 06",'4' to "40 04 64|40 46")
            val step=size/6f
            fun stroke(ax:Float,ay:Float,bx:Float,by:Float){
                val dx=bx-ax;val dy=by-ay;val len=sqrt(dx*dx+dy*dy)
                if(len<.00001f)return
                val w=size*.085f;val nx=-dy/len*w;val ny=dx/len*w
                fun v(px:Float,py:Float)=if(axis==0f)Vector3(px,py,z) else Vector3(x,py,z-axis*(px-x))
                val a=v(ax+nx,ay+ny);val b=v(bx+nx,by+ny);val c=v(bx-nx,by-ny);val d=v(ax-nx,ay-ny)
                val ink=if(hologram)glass else Part(Surface.MARK,faces)
                if(back)ink.rect(a,b,c,d,Vector3.Z) else ink.rect(d,c,b,a,Vector3.Z)
            }
            value.forEachIndexed{i,ch->glyphs[ch]?.split("|")?.forEach{path->
                val pts=path.split(" ").map{q->
                    val xx=(i*8+q[0].digitToInt()-(value.length*8-2)/2f)*step*.72f
                    (x+(if(back)-xx else xx)) to (y+(3-q[1].digitToInt())*step)
                }
                pts.zipWithNext().forEach{(a,b)->stroke(a.first,a.second,b.first,b.second)}
            }}
        }
        val entry=Part(Surface.STATION_ENTRY,faces)
        val exit=Part(Surface.STATION_EXIT,faces)
        fun trafficSign(x:Float,y:Float,z:Float,r:Float,allowed:Boolean,axis:Float=0f){
            val ink=if(allowed)entry else exit
            fun dot(u:Float,v:Float){
                if(axis==0f)ink.box(x+u,y+v,z,r*.22f,r*.22f,.012f)
                else ink.box(x,y+v,z+u,r*.012f+.008f,r*.22f,r*.22f)
            }
            for(i in 0..23){
                val a=i*PI.toFloat()/12f
                dot(cos(a)*r,sin(a)*r)
            }
            if(allowed){
                for(i in -3..3)dot(0f,i*r*.18f)
                for(i in 1..3){dot(i*r*.18f,(3-i)*r*.18f);dot(-i*r*.18f,(3-i)*r*.18f)}
            }else for(i in -4..4)dot(i*r*.18f,0f)
        }
        var hangarNumber=0
        var dockNumber=0
        // The new longer lights must not rescale the physical station or move saved docks.
        var legacyGuideRadius=0f
        fun legacyGuide(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            legacyGuideRadius=maxOf(legacyGuideRadius,Vector3(abs(x)+w*.5f,abs(y)+h*.5f,abs(z)+d*.5f).len())
        }
        fun guideOrb(guide:com.astraquor.game.model.StationGuide,step:Int,x:Float,y:Float,z:Float,r:Float,
            w:Float,h:Float,d:Float,oldX:Float=x,oldZ:Float=z){
            Part(Surface.MARK,faces,guide.copy(step=step)).orb(x,y,z,r)
            legacyGuide(oldX,y,oldZ,w,h,d)
        }
        // Open hangar volumes: roof, floor and walls only, no solid core.
        fun hangar(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            val oval=StationPortLayout.eliorOval(w,h)
            if(elior){
                // Open elliptical sleeve. The entire original rectangular
                // certification envelope fits INSIDE the oval, including corners.
                val n=48
                val sections=listOf(-.5f,-.42f,-.22f,0f,.22f,.42f,.5f)
                fun ring(i:Int,k:Int,inner:Boolean):Vector3{
                    val a=2f*PI.toFloat()*i/n
                    val rx=if(inner)oval.innerX else oval.outerX+(if(k==0||k==sections.lastIndex)0f else .018f)
                    val ry=if(inner)oval.innerY else oval.outerY+(if(k==0||k==sections.lastIndex)0f else .012f)
                    return Vector3(x+rx*cos(a),y+ry*sin(a),z+d*sections[k])
                }
                for(i in 0 until n){
                    for(k in 0 until sections.lastIndex){
                        val shell=if(k==0||k==sections.lastIndex-1)trim else if(i in 4..19)panel else hull
                        shell.rect(ring(i,k,false),ring(i+1,k,false),ring(i+1,k+1,false),ring(i,k+1,false),Vector3())
                        panel.rect(ring(i+1,k,true),ring(i,k,true),ring(i,k+1,true),ring(i+1,k+1,true),Vector3())
                    }
                    for(k in listOf(0,sections.lastIndex)){
                        val a=ring(i,k,false);val b=ring(i+1,k,false)
                        val c=ring(i+1,k,true);val e=ring(i,k,true)
                        if(k==0)trim.rect(e,c,b,a,Vector3()) else trim.rect(a,b,c,e,Vector3())
                    }
                }
                // Flat landing deck joins the curved wall below the safe opening.
                panel.box(x,y-h*.5f-.035f,z,w*1.08f,.045f,d)
            }else{
                module(x,y-h*.5f-.10f,z,w+.24f,.20f,d)
                module(x,y+h*.5f+.10f,z,w+.24f,.20f,d)
                for(side in listOf(-1f,1f))module(x+side*(w*.5f+.10f),y,z,.20f,h,d)
            }
            hangarNumber++
            val approachGuide=Part(Surface.MARK,faces,com.astraquor.game.model.StationGuide(true,hangarNumber))
            for(side in listOf(-1f,1f))for(i in 0..9){
                if(i%3==0)approachGuide.orb(x+side*w*.46f,y-h*.46f,z+d*(i/10f-.45f),.004f)
                glass.box(x+side*w*.48f,y+h*.43f,z+d*(i/10f-.45f),.018f,.035f,.06f)
            }
            for(end in listOf(-1f,1f)){
                val zz=z+end*(d*.5f+.018f)
                // Translucent portal, subdivided into gently undulating bands.
                if(elior){
                    // Field and lip follow the actual elliptical aperture.
                    val n=48
                    fun p(i:Int,k:Int):Vector3{
                        val angle=i*2f*PI.toFloat()/n
                        val r=k/8f*.98f
                        return Vector3(x+oval.innerX*cos(angle)*r,y+oval.innerY*sin(angle)*r,zz+sin(angle*5f+r*12f)*.005f)
                    }
                    for(i in 0 until n)for(k in 0..7){
                        val part=if((i+k*2)%9==0)ripple else field
                        part.rect(p(i,k),p(i+1,k),p(i+1,k+1),p(i,k+1),Vector3.Z)
                    }
                    fun lip(i:Int,r:Float):Vector3{
                        val angle=i*2f*PI.toFloat()/n
                        return Vector3(x+(oval.innerX+r)*cos(angle),y+(oval.innerY+r)*sin(angle),zz+end*.008f)
                    }
                    for(i in 0 until n)glass.rect(lip(i,0f),lip(i+1,0f),lip(i+1,.018f),lip(i,.018f),Vector3.Z)
                }else for(ix in 0..15)for(iy in 0..11){
                    fun v(i:Int,j:Int):Vector3{
                        val u=i/16f;val t=j/12f
                        return Vector3(x+(u-.5f)*w*.97f,y+(t-.5f)*h*.97f,zz+sin(u*19f+t*12f)*.007f)
                    }
                    val part=if((ix+iy*2)%9==0)ripple else field
                    part.rect(v(ix,iy),v(ix+1,iy),v(ix+1,iy+1),v(ix,iy+1),Vector3.Z)
                }
                val signY=if(elior)y+oval.outerY+.055f else y+h*.5f+.10f
                label("HANGAR "+hangarNumber,x,signY,zz+end*.045f,minOf(.09f,w*.13f),end<0)
                label(if(end>0)"ENTRY" else "EXIT",x,signY+.09f,zz+end*.065f,minOf(.065f,w*.10f),end<0)
                trafficSign(x+w*.48f,signY+.09f,zz+end*.075f,minOf(.045f,h*.12f),end>0)
                for(i in 1..8){
                    val approach=zz+end*i*.195f
                    for(side in listOf(-1f,1f)){
                        val xx=x+side*w*.43f
                        guideOrb(com.astraquor.game.model.StationGuide(true,hangarNumber,end<0),i,xx,y-h*.46f,approach,StationPortLayout.HANGAR_GUIDE_RADIUS,.018f,.012f,.035f,oldZ=zz+end*i*.065f)
                    }
                }
                if(!elior)for(side in listOf(-1f,1f)){
                    glass.box(x+side*w*.51f,y,zz,.018f,h,.018f)
                    glass.box(x+side*w*.26f,y+h*.51f,zz,w*.48f,.018f,.018f)
                }
            }
            for(side in listOf(-1f,1f))for(i in 0..3){
                val zz=z+d*(i*.23f-.345f)
                dark.box(x+side*w*.34f,y-h*.5f+.009f,zz,w*.25f,.018f,d*.19f)
                if(i==0||i==3)approachGuide.orb(x+side*w*.21f,y-h*.5f+.021f,zz,.0035f)
                glass.box(x+side*w*.46f,y+h*.25f,zz,.012f,.04f,.09f)
            }
            
        }
        fun pier(side:Float,z:Float,length:Float){
            val x=side*(1.1f+length*.5f)
            // Keep the Elior trade station's raised walkway clear of its upper oval hangar.
            // The external berth and its certified approach coordinates stay unchanged.
            val walkwayY=if(elior&&kind==2).04f else -.20f
            module(x,walkwayY,z,length,.22f,.30f)
            beam(Vector3(side*1.10f,.25f,z),Vector3(side*(1.10f+length),-.08f,z),.09f)
            dockNumber++
            val approachGuide=com.astraquor.game.model.StationGuide(false,dockNumber)
            val end=side*(1.10f+length)
            // Recessed rectangular airlock surround; the universal coupler
            // projects into free space to the original certified contact plane.
            val y=-.20f
            val target=end+side*StationPortLayout.DOCK_CONTACT_OFFSET
            dark.box(end-side*.08f,y,z,.10f,.34f,.68f)
            for(k in listOf(-1f,1f)){
                panel.box(end-side*.025f,y+k*.18f,z,.16f,.065f,.70f)
                panel.box(end-side*.025f,y,z+k*.335f,.16f,.30f,.065f)
                glass.box(end+side*.058f,y+k*.18f,z,.010f,.018f,.53f)
                glass.box(end+side*.058f,y,z+k*.335f,.010f,.28f,.018f)
            }
            fun ring(offset:Float,w:Float,h:Float):List<Vector3>{
                val cut=min(w,h)*.22f
                val points=listOf(-w/2+cut to -h/2,w/2-cut to -h/2,w/2 to -h/2+cut,
                    w/2 to h/2-cut,w/2-cut to h/2,-w/2+cut to h/2,-w/2 to h/2-cut,-w/2 to -h/2+cut)
                return points.map{(u,v)->Vector3(end+side*offset,y+v,z+u)}
            }
            val rings=listOf(ring(-.075f,.45f,.30f),ring(.085f,.45f,.30f),
                ring(StationPortLayout.DOCK_CONTACT_OFFSET,.36f,.235f))
            val n=Vector3(side,0f,0f)
            fun face(part:Part,a:Vector3,b:Vector3,c:Vector3,d:Vector3){
                if(side>0)part.rect(d,c,b,a,n) else part.rect(a,b,c,d,n)
            }
            for(j in 0..7){
                val k=(j+1)%8
                face(hull,rings[0][j],rings[0][k],rings[1][k],rings[1][j])
                face(edge,rings[1][j],rings[1][k],rings[2][k],rings[2][j])
            }
            val contact=StationPortLayout.DOCK_CONTACT_OFFSET
            // A real layered airlock face: metal rim, recessed dark gasket,
            // door panels and a compact projecting contact flange in the middle.
            // The centre of the flange remains exactly on the certified plane.
            val airlock=listOf(rings.last(),ring(contact,.32f,.201f),
                ring(contact-.013f,.284f,.174f),ring(contact-.013f,.248f,.145f),
                ring(contact-.013f,.170f,.105f),ring(contact,.145f,.087f),
                ring(contact,.116f,.066f))
            val materials=listOf(edge,dark,dark,panel,edge,trim)
            for(k in 0 until airlock.lastIndex)for(q in 0..7){
                val next=(q+1)%8
                face(materials[k],airlock[k][q],airlock[k][next],airlock[k+1][next],airlock[k+1][q])
            }
            val cap=airlock.last()
            for(q in 1..6)face(panel,cap[0],cap[q],cap[q+1],cap[q+1])
            // Cyan gasket markers on the visible inset ledge, and two door
            // seams separated by the central coupling; never beyond contact.
            for(k in listOf(-1f,1f)){
                glass.box(end+side*(contact-.006f),y+k*.094f,z,.004f,.009f,.190f)
                glass.box(end+side*(contact-.006f),y,z+k*.151f,.004f,.100f,.009f)
                dark.box(end+side*(contact-.011f),y,z+k*.104f,.003f,.093f,.007f)
                trim.box(end+side*(contact-.008f),y+k*.057f,z+k*.110f,.003f,.010f,.025f)
            }
            for(k in listOf(-1f,1f)){
                armored(end,.04f,z+k*.34f,.24f,.20f,.18f)
                light.box(end,.16f,z+k*.34f,.12f,.035f,.09f)
            }
            label("DOCK "+dockNumber,end,.57f,z+.46f,.075f)
            label("DOCK "+dockNumber,end,.57f,z-.46f,.075f,true)
            label("DOCK "+dockNumber,end+side*.19f,.57f,z,.075f,false,side)
            trafficSign(end+side*.21f,.30f,z,.065f,true,side)
            // Two synchronized side strips, no centre markers.
            for(k in listOf(-1f,1f))for(i in 1..8)
                guideOrb(approachGuide,i,target+side*i*StationPortLayout.GUIDE_STEP,y,z+k*StationPortLayout.DOCK_HALF_GUIDE_WIDTH,
                    StationPortLayout.GUIDE_RADIUS,.038f,.014f,.018f,oldX=target+side*i*.075f)
            // Preserve the old station-scale envelope even after removing the central markers.
            for(i in 1..3)legacyGuide(target+side*i*.16f,y,z,.018f,.055f,.018f)
            for(k in listOf(-1f,1f))glass.box(end,.28f,z+k*.34f,.025f,.24f,.025f)
        }
        // Vektar habitable and industrial superstructures use tapered angular
        // decks. All shapes stay above the reserved through-hangar interiors.
        fun wedge(outline:List<Pair<Float,Float>>,y:Float,h:Float,topScale:Float=0.86f,top:Part=panel,flank:Part=hull){
            val cx=outline.map{it.first}.average().toFloat()
            val cz=outline.map{it.second}.average().toFloat()
            val area=outline.indices.sumOf{i->
                val a=outline[i];val b=outline[(i+1)%outline.size]
                (a.first*b.second-a.second*b.first).toDouble()
            }
            val points=if(area>0)outline.reversed() else outline
            val lower=points.map{Vector3(it.first,y-h*.5f,it.second)}
            val upper=points.map{Vector3(cx+(it.first-cx)*topScale,y+h*.5f,cz+(it.second-cz)*topScale)}
            for(i in points.indices){
                val j=(i+1)%points.size
                flank.rect(lower[i],lower[j],upper[j],upper[i],Vector3())
            }
            for(i in 1 until points.lastIndex){
                faces.add(VektarFleet.Face(upper[0],upper[i],upper[i+1],top.surface))
                faces.add(VektarFleet.Face(lower[0],lower[i+1],lower[i],flank.surface))
            }
        }
        fun arrow(x:Float,z:Float,w:Float,d:Float,y:Float,h:Float,red:Boolean=false){
            val o=listOf(x-w*.50f to z-d*.50f,x+w*.50f to z-d*.50f,
                x+w*.50f to z-d*.12f,x+w*.28f to z+d*.22f,x to z+d*.50f,
                x-w*.28f to z+d*.22f,x-w*.50f to z-d*.12f)
            wedge(o,y,h,.84f,if(red)trim else panel,if(red)trim else hull)
        }
        fun vektarGantry(a:Vector3,b:Vector3,w:Float){
            beam(a,b,w)
            // Red angular structural cover on the outer beam surface.
            val mid=a.cpy().lerp(b,.5f)
            val axis=b.cpy().sub(a).nor()
            val u=axis.cpy().crs(if(abs(axis.y)>.9f)Vector3.X else Vector3.Y).nor().scl(w*.60f)
            val v=axis.cpy().crs(u).nor().scl(w*.22f)
            val a0=a.cpy().add(u);val b0=b.cpy().add(u)
            trim.rect(a0.cpy().add(v),b0.cpy().add(v),b0.cpy().sub(v),a0.cpy().sub(v),Vector3())
            warm.box(mid.x,mid.y+w*.58f,mid.z,w*.46f,.018f,w*.46f)
        }
        if(!hologram&&vektar){
            when(kind){
                0->{
                    // Open central construction corridor, paired angular
                    // service rails and overhead skeletal fabrication frames.
                    arrow(0f,-1.27f,2.15f,.94f,1.38f,.47f)
                    arrow(0f,-1.32f,1.30f,.70f,1.72f,.20f,true)
                    for(side in listOf(-1f,1f)){
                        arrow(side*.92f,-.12f,.64f,2.85f,.08f,.58f)
                        for(z in listOf(-1.06f,-.37f,.34f,1.01f)){
                            vektarGantry(Vector3(side*1.02f,.32f,z),Vector3(side*.84f,1.10f,z-.12f),.14f)
                            vektarGantry(Vector3(side*.84f,1.10f,z-.12f),Vector3(side*.42f,1.26f,z-.23f),.11f)
                            vektarGantry(Vector3(side*1.02f,.32f,z-.28f),Vector3(side*.84f,1.10f,z-.12f),.075f)
                            trim.box(side*1.00f,.39f,z,.33f,.055f,.19f)
                            glass.box(side*.84f,.25f,z+.18f,.16f,.025f,.10f)
                        }
                        vektarGantry(Vector3(side*.84f,1.10f,-1.18f),Vector3(side*.84f,1.10f,1.10f),.16f)
                        vektarGantry(Vector3(side*.42f,1.26f,-1.23f),Vector3(side*.42f,1.26f,.89f),.095f)
                    }
                    for(z in listOf(-1.17f,-.4f,.37f))vektarGantry(Vector3(-.42f,1.26f,z),Vector3(.42f,1.26f,z),.095f)
                    for(i in 0..4)glass.box((i-2)*.17f,1.63f,-.92f,.11f,.025f,.032f)
                }
                1->{
                    // Three pairs of faceted reduction chambers, cooling ribs
                    // and exposed process conduits linked to the central spine.
                    arrow(0f,-.1f,2.10f,2.65f,-.07f,.57f)
                    arrow(0f,-.25f,.56f,2.28f,.47f,.56f,true)
                    for(side in listOf(-1f,1f)){
                        for(i in 0..2){
                            val z=-.85f+i*.73f
                            val x=side*.74f
                            arrow(x,z,.60f,.68f,.56f,.92f)
                            arrow(x,z-.04f,.46f,.50f,1.11f,.22f,true)
                            for(k in 0..3){
                                val yy=.22f+k*.15f
                                dark.box(x+side*.29f,yy,z,.025f,.075f,.40f)
                                warm.box(x+side*.31f,yy,z+.13f,.012f,.022f,.06f)
                            }
                            vektarGantry(Vector3(x,1.13f,z),Vector3(side*.19f,.91f,z),.10f)
                            vektarGantry(Vector3(x,.22f,z),Vector3(side*.19f,.22f,z),.12f)
                        }
                        for(i in 0..5)trim.box(side*.37f,.76f,-.99f+i*.33f,.09f,.12f,.065f)
                    }
                    arrow(0f,-1.0f,.67f,.80f,1.17f,.38f)
                    warm.box(0f,1.38f,-.86f,.28f,.027f,.19f)
                }
                2->{
                    // Broad triangular passenger/market concourse, separate
                    // cargo blocks and tiered glass observation windows.
                    arrow(0f,-.19f,.93f,2.76f,.37f,.65f)
                    arrow(0f,-.55f,.70f,1.10f,.85f,.35f,true)
                    for(side in listOf(-1f,1f)){
                        val poly=listOf(side*.30f to -1.20f,side*1.40f to -.98f,side*1.50f to -.43f,
                            side*.91f to .46f,side*.36f to .85f)
                        wedge(poly,.26f,.40f,.94f,panel,hull)
                        wedge(poly,.49f,.12f,.73f,trim,trim)
                        for(i in 0..5){
                            val x=side*(.53f+i*.13f)
                            glass.box(x,.50f,-.87f+i*.065f,.10f,.026f,.07f)
                        }
                        for(i in 0..2){
                            val z=-.59f+i*.42f
                            arrow(side*.77f,z,.46f,.39f,.72f,.22f)
                            trim.box(side*.77f,.84f,z,.27f,.022f,.15f)
                            warm.box(side*.77f,.86f,z+.13f,.17f,.018f,.02f)
                        }
                    }
                    arrow(0f,.83f,.51f,.73f,.38f,.22f,true)
                }
                else->{
                    // Armored command citadel, layered triangular bastions
                    // and four isolated, unobstructed equipment foundations.
                    arrow(0f,-.31f,2.55f,2.68f,.30f,.73f)
                    arrow(0f,-.53f,1.74f,1.95f,.85f,.48f)
                    arrow(0f,-.76f,.81f,1.12f,1.27f,.34f,true)
                    for(side in listOf(-1f,1f)){
                        val poly=listOf(side*.48f to -1.23f,side*1.50f to -1.08f,side*1.48f to -.28f,
                            side*.70f to .44f)
                        wedge(poly,.75f,.26f,.90f,trim,hull)
                        for(z in listOf(-.87f,.32f)){
                            arrow(side*.98f,z,.53f,.62f,.90f,.26f)
                            tank(side*.98f,1.07f,z,.17f,.055f)
                            warm.box(side*.98f,1.12f,z+.23f,.16f,.025f,.035f)
                        }
                        for(i in 0..4){
                            val z=-.96f+i*.26f
                            dark.box(side*.61f,1.08f,z,.045f,.075f,.095f)
                            glass.box(side*.64f,1.08f,z,.018f,.035f,.055f)
                        }
                    }
                    for(side in listOf(-1f,1f))vektarGantry(Vector3(side*.21f,1.39f,-.81f),Vector3(side*.21f,1.93f,-.81f),.045f)
                    light.box(0f,1.49f,-.38f,.18f,.026f,.05f)
                }
            }
            // Cross-braces connect exterior berths to the main spine, and
            // hangar suspensions terminate on the roof, never in the tunnel.
            for(z in StationPortLayout.piers(kind,1f).map{it.z})
                vektarGantry(Vector3(-1.12f,.24f,z),Vector3(1.12f,.24f,z),.13f)
            for(side in listOf(-1f,1f)){
                val hs=StationPortLayout.hangars(kind,side)
                hs.forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                val top=hs.maxByOrNull{it.y}!!
                for(z in listOf(-top.depth*.27f,top.depth*.27f)){
                    val roof=top.y+top.height*.5f+.195f
                    if(roof<.12f)vektarGantry(Vector3(top.x,roof,z),Vector3(top.x,.14f,z),.10f)
                }
                StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
            }
        }
        // Siran pressure hulls are revolved elliptical sections rather than
        // the rectangular and wedge decks of the other two cultures.
        fun roundDeck(x:Float,y:Float,z:Float,rx:Float,rz:Float,h:Float,windows:Boolean=true){
            val profile=listOf(-.50f to .72f,-.38f to .91f,-.18f to 1f,
                .02f to 1.015f,.16f to 1f,.37f to .91f,.50f to .72f)
            val n=48
            fun p(i:Int,k:Int):Vector3 {
                val a=i*2f*PI.toFloat()/n;val q=profile[k]
                return Vector3(x+cos(a)*rx*q.second,y+h*q.first,z+sin(a)*rz*q.second)
            }
            for(i in 0 until n){
                for(k in 0 until profile.lastIndex){
                    val mat=when(k){0,5->panel;2->trim;else->hull}
                    mat.rect(p(i,k),p(i,k+1),p(i+1,k+1),p(i+1,k),Vector3())
                }
                faces.add(VektarFleet.Face(Vector3(x,y+h*.5f,z),p(i+1,profile.lastIndex),p(i,profile.lastIndex),panel.surface))
                faces.add(VektarFleet.Face(Vector3(x,y-h*.5f,z),p(i,0),p(i+1,0),hull.surface))
                if(windows&&i%3!=2){
                    val a=(i+.14f)*2f*PI.toFloat()/n
                    val b=(i+.82f)*2f*PI.toFloat()/n
                    fun w(t:Float,dy:Float,r:Float)=Vector3(x+cos(t)*rx*r,y+h*dy,z+sin(t)*rz*r)
                    dark.rect(w(a,-.21f,1.013f),w(a,-.045f,1.022f),w(b,-.045f,1.022f),w(b,-.21f,1.013f),Vector3())
                    glass.rect(w(a,-.175f,1.021f),w(a,-.085f,1.03f),w(b,-.085f,1.03f),w(b,-.175f,1.021f),Vector3())
                }
            }
        }
        // Rounded pressure pipe: circular cross-section, independent of the
        // squared docking supports. Used for yard hoops and reactor conduits.
        fun roundPipe(a:Vector3,b:Vector3,r:Float,mat:Part=panel){
            val axis=b.cpy().sub(a).nor()
            val u=axis.cpy().crs(if(abs(axis.y)>.9f)Vector3.X else Vector3.Y).nor()
            val v=axis.cpy().crs(u).nor()
            fun ring(p:Vector3,i:Int):Vector3{
                val t=i*2f*PI.toFloat()/12f
                return p.cpy().mulAdd(u,cos(t)*r).mulAdd(v,sin(t)*r)
            }
            for(i in 0..11)mat.rect(ring(a,i),ring(a,i+1),ring(b,i+1),ring(b,i),Vector3())
        }
        if(!hologram&&siran){
            when(kind){
                0->{
                    // Open assembly cradle: curved hoops with a clear passage
                    // between two capsule-shaped fabrication decks.
                    roundDeck(0f,1.46f,-1.22f,1.02f,.58f,.44f)
                    roundDeck(0f,1.15f,-1.22f,.78f,.45f,.23f)
                    for(side in listOf(-1f,1f)){
                        roundDeck(side*.97f,.12f,-.05f,.43f,1.37f,.43f)
                        roundDeck(side*.97f,.41f,-.35f,.33f,.87f,.18f)
                        for(z in listOf(-1.04f,-.32f,.40f,1.04f)){
                            roundDeck(side*1.04f,.40f,z,.21f,.21f,.22f,false)
                            glass.box(side*.91f,.51f,z,.12f,.022f,.08f)
                        }
                    }
                    for(z in listOf(-.94f,-.31f,.32f,.95f)){
                        fun p(i:Int):Vector3{
                            val a=i*PI.toFloat()/16f
                            return Vector3(cos(a)*1.04f,.34f+sin(a)*.97f,z)
                        }
                        for(i in 0..15)roundPipe(p(i),p(i+1),.075f,if(i in 7..8)trim else panel)
                        for(i in listOf(3,7,11))roundPipe(p(i),p(i+1),.082f,glass)
                    }
                    // Fore-aft crown braces join the separate assembly hoops.
                    for(x in listOf(-.43f,.43f))roundPipe(Vector3(x,1.22f,-1.04f),Vector3(x,1.22f,1.04f),.063f)
                }
                1->{
                    // Paired processing spheres, cooling capsules and a
                    // central energy exchange tower.
                    roundDeck(0f,.13f,-.12f,1.13f,1.33f,.34f)
                    roundDeck(0f,.49f,-.12f,.40f,1.15f,.43f)
                    for(side in listOf(-1f,1f))for(i in 0..2){
                        val x=side*.74f;val z=-.82f+i*.77f
                        roundDeck(x,.63f,z,.34f,.34f,.72f,false)
                        roundDeck(x,.65f,z,.36f,.36f,.090f,false)
                        roundDeck(x,1.04f,z,.20f,.20f,.13f,false)
                        for(k in 0..7){
                            val a=k*PI.toFloat()/4
                            glass.box(x+cos(a)*.358f,.65f,z+sin(a)*.358f,.045f,.065f,.045f)
                        }
                        roundPipe(Vector3(x,.98f,z),Vector3(0f,.96f,z),.064f)
                    }
                    roundDeck(0f,1.26f,-.65f,.46f,.46f,.54f)
                    roundDeck(0f,1.05f,-.65f,.52f,.52f,.08f,false)
                }
                2->{
                    // Wide circular concourse with layered observation decks
                    // and radial cargo capsules under the passenger ring.
                    roundDeck(0f,.22f,-.10f,1.52f,1.27f,.39f)
                    roundDeck(0f,.55f,-.12f,1.34f,1.12f,.27f)
                    roundDeck(0f,.81f,-.40f,.81f,.78f,.30f)
                    roundDeck(0f,1.055f,-.55f,.54f,.49f,.31f)
                    for(i in 0..7){
                        val a=i*PI.toFloat()/4
                        val x=cos(a)*1.10f;val z=-.10f+sin(a)*.88f
                        roundDeck(x,.47f,z,.22f,.22f,.18f,false)
                        glass.box(x,.575f,z,.09f,.025f,.09f)
                    }
                }
                else->{
                    // Armored layered citadel: broad defense disk, central
                    // command cupola and four physically supported sensor pedestals.
                    roundDeck(0f,.25f,-.18f,1.45f,1.28f,.48f)
                    roundDeck(0f,.68f,-.32f,1.16f,1.0f,.45f)
                    roundDeck(0f,1.04f,-.56f,.72f,.65f,.38f)
                    roundDeck(0f,1.365f,-.56f,.46f,.46f,.39f)
                    for(side in listOf(-1f,1f))for(z in listOf(-.84f,.42f)){
                        roundDeck(side*.96f,.79f,z,.29f,.29f,.36f,false)
                        roundDeck(side*.96f,1.03f,z,.18f,.18f,.17f,false)
                        roundPipe(Vector3(side*.96f,1.11f,z),Vector3(side*.96f,1.39f,z),.045f,trim)
                        roundDeck(side*.96f,1.39f,z,.11f,.11f,.07f,false)
                    }
                }
            }
            // Certified shared dock geometry stays independent of the
            // curved superstructure; supports stop at the upper hangar roof.
            for(z in StationPortLayout.piers(kind,1f).map{it.z})
                roundPipe(Vector3(-1.12f,.14f,z),Vector3(1.12f,.14f,z),.085f,hull)
            for(side in listOf(-1f,1f)){
                val hs=StationPortLayout.hangars(kind,side)
                hs.forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                val top=hs.maxByOrNull{it.y}!!
                val roof=top.y+top.height*.5f+.195f
                if(roof<.12f)for(z in listOf(-top.depth*.27f,top.depth*.27f))
                    roundPipe(Vector3(top.x,roof,z),Vector3(top.x,.14f,z),.10f,hull)
                StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
            }
        }
        // Elior hulls use longitudinal swept pressure shells, not radial discs.
        fun streamPod(x:Float,y:Float,z:Float,rx:Float,ry:Float,half:Float,sweep:Float=0f,windows:Boolean=true){
            val profile=listOf(-1f to .18f,-.92f to .48f,-.78f to .75f,-.58f to .94f,
                -.35f to 1f,-.12f to 1.02f,.10f to 1f,.35f to .91f,.58f to .75f,
                .76f to .54f,.91f to .29f,1f to .09f)
            val n=40
            fun p(i:Float,k:Int,offset:Float=0f):Vector3{
                val (t,r)=profile[k]
                val a=i*2f*PI.toFloat()/n
                val center=x+sweep*t*t
                return Vector3(center+cos(a)*rx*(r+offset),y+sin(a)*ry*(r+offset),z+t*half)
            }
            for(i in 0 until n){
                for(k in 0 until profile.lastIndex){
                    val material=when{ k==1||k==8->trim;k==4&&i in 4..15->panel;else->hull }
                    material.rect(p(i.toFloat(),k),p(i+1f,k),p(i+1f,k+1),p(i.toFloat(),k+1),Vector3())
                    if(windows&&k in 2..7&& (i in 2..4||i in 15..17)){
                        val a=p(i+.17f,k,.018f);val b=p(i+.79f,k,.018f)
                        val c=p(i+.79f,k+1,.018f);val d=p(i+.17f,k+1,.018f)
                        val t=a.cpy().lerp(d,.34f);val u=b.cpy().lerp(c,.34f)
                        dark.rect(t,u,u.cpy().lerp(c,.39f),t.cpy().lerp(d,.39f),Vector3())
                        light.rect(t.cpy().lerp(d,.05f),u.cpy().lerp(c,.05f),
                            u.cpy().lerp(c,.24f),t.cpy().lerp(d,.24f),Vector3())
                    }
                }
                for(k in listOf(0,profile.lastIndex)){
                    val center=Vector3(x+sweep,y,z+profile[k].first*half)
                    val a=p(i.toFloat(),k);val b=p(i+1f,k)
                    if(k==0)faces.add(VektarFleet.Face(center,b,a,panel.surface))
                    else faces.add(VektarFleet.Face(center,a,b,panel.surface))
                }
            }
        }
        if(!hologram&&elior){
            when(kind){
                0->{
                    // Twin fabrication rails and a rear control platform.
                    for(side in listOf(-1f,1f)){
                        streamPod(side*.98f,.25f,-.02f,.36f,.30f,1.47f,side*.12f)
                        streamPod(side*.78f,.88f,-.09f,.19f,.16f,1.23f,side*.12f)
                        for(z in listOf(-1.11f,-.46f,.31f,1.02f)){
                            val a=Vector3(side*1.02f,.28f,z)
                            val b=Vector3(side*.95f,.70f,z)
                            val c=Vector3(side*.77f,1.04f,z-.10f)
                            roundPipe(a,b,.075f,hull);roundPipe(b,c,.075f,hull)
                            roundDeck(side*.77f,1.04f,z-.10f,.14f,.16f,.10f,false)
                            light.box(side*.77f,1.10f,z-.10f,.075f,.022f,.06f)
                        }
                        roundPipe(Vector3(side*.77f,.88f,-1.15f),Vector3(side*.26f,1.24f,-1.20f),.10f,hull)
                    }
                    streamPod(0f,1.24f,-1.20f,.90f,.23f,.62f)
                    roundDeck(0f,1.44f,-1.20f,.72f,.49f,.40f)
                }
                1->{
                    // Parallel refineries with exposed violet coolant manifolds.
                    streamPod(0f,.39f,-.12f,.52f,.40f,1.31f)
                    for(side in listOf(-1f,1f)){
                        streamPod(side*.77f,.53f,-.13f,.30f,.45f,1.24f,side*.09f,false)
                        streamPod(side*1.10f,.21f,-.12f,.20f,.23f,1.20f,side*.10f,false)
                        for(z in listOf(-.79f,-.24f,.31f,.77f)){
                            val a=Vector3(side*.76f,.82f,z)
                            val b=Vector3(side*.51f,.97f,z)
                            val c=Vector3(0f,.91f,z)
                            roundPipe(a,b,.055f,trim);roundPipe(b,c,.055f,hull)
                            roundDeck(side*.76f,.95f,z,.15f,.19f,.12f,false)
                            light.box(side*.76f,1.02f,z,.09f,.025f,.07f)
                        }
                    }
                    streamPod(0f,.90f,-.65f,.39f,.24f,.70f)
                    roundDeck(0f,1.26f,-.65f,.49f,.42f,.38f)
                }
                2->{
                    // Passenger spine and swept concourse wings.
                    streamPod(0f,.37f,-.10f,.90f,.34f,1.47f)
                    for(side in listOf(-1f,1f)){
                        streamPod(side*.78f,.33f,-.19f,.59f,.26f,1.10f,side*.25f)
                        streamPod(side*1.11f,.58f,-.53f,.28f,.19f,.72f,side*.16f)
                        for(z in listOf(-.88f,-.44f,.02f)){
                            roundDeck(side*1.15f,.75f,z,.18f,.22f,.11f,false)
                            glass.box(side*1.15f,.82f,z,.08f,.022f,.08f)
                        }
                    }
                    streamPod(0f,.80f,-.38f,.57f,.21f,1.04f)
                    roundDeck(0f,1.06f,-.55f,.55f,.46f,.32f)
                }
                else->{
                    // Armored spearhead with independently supported sensor towers.
                    streamPod(0f,.42f,-.12f,1.05f,.36f,1.49f)
                    streamPod(0f,.87f,-.33f,.76f,.32f,1.24f)
                    for(side in listOf(-1f,1f)){
                        streamPod(side*1.01f,.53f,-.10f,.36f,.33f,1.22f,side*.18f)
                        for(z in listOf(-.83f,.41f)){
                            roundDeck(side*.93f,.83f,z,.23f,.26f,.24f,false)
                            roundDeck(side*.93f,1.00f,z,.16f,.16f,.10f,false)
                            roundPipe(Vector3(side*.93f,1.05f,z),Vector3(side*.93f,1.35f,z),.039f,trim)
                            light.box(side*.93f,1.36f,z,.075f,.05f,.075f)
                        }
                    }
                    streamPod(0f,1.17f,-.55f,.52f,.21f,.72f)
                    roundDeck(0f,1.38f,-.55f,.53f,.45f,.38f)
                }
            }
            for(z in StationPortLayout.piers(kind,1f).map{it.z})
                roundPipe(Vector3(-1.12f,.14f,z),Vector3(1.12f,.14f,z),.085f,hull)
            for(side in listOf(-1f,1f)){
                val hs=StationPortLayout.hangars(kind,side)
                hs.forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                val top=hs.maxByOrNull{it.y}!!
                val roof=top.y+StationPortLayout.eliorOval(top.width,top.height).outerY
                if(roof<.12f)for(z in listOf(-top.depth*.27f,top.depth*.27f))
                    roundPipe(Vector3(top.x,roof,z),Vector3(top.x,.14f,z),.10f,hull)
                StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
            }
        }
        if(!hologram&&!vektar&&!siran&&!elior) when(kind){
            0->{
                module(0f,1.43f,-1.25f,2.35f,.55f,.65f)
                for(side in listOf(-1f,1f)){
                    module(side*1.03f,-.15f,.0f,.52f,.65f,2.65f)
                    for(i in 0..4){
                        val z=-1.0f+i*.50f
                        beam(Vector3(side*1.03f,.15f,z),Vector3(side*1.03f,1.05f,z),.13f)
                        beam(Vector3(side*1.03f,1.05f,z),Vector3(side*.42f,1.05f,z),.10f)
                        beam(Vector3(side*1.03f,.15f,z),Vector3(side*1.03f,1.05f,z+.30f),.06f)
                    }
                    beam(Vector3(side*1.03f,1.05f,-1.15f),Vector3(side*1.03f,1.05f,1.15f),.13f)
                    StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
                    StationPortLayout.hangars(kind,side).forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                }
                for(z in listOf(-.9f,0f,.9f))beam(Vector3(-1.03f,1.05f,z),Vector3(1.03f,1.05f,z),.10f)
                module(0f,.76f,-1.25f,1.1f,.40f,.55f)
            }
            1->{
                module(0f,-.35f,-.35f,2.15f,.65f,2.25f)
                for(side in listOf(-1f,1f)){
                    for(i in 0..3){
                        val z=-.95f+i*.53f
                        tank(side*.78f,.38f,z,.23f,1.05f)
                        beam(Vector3(side*.78f,.82f,z),Vector3(0f,.82f,z),.10f)
                    }
                    StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
                    StationPortLayout.hangars(kind,side).forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                }
                module(0f,.35f,-.35f,.55f,.70f,2.1f)
                tank(0f,1.0f,-.55f,.28f,.65f)
            }
            2->{
                module(0f,.15f,-.15f,.72f,1.05f,2.60f)
                for(side in listOf(-1f,1f)){
                    module(side*.90f,.30f,-.65f,1.0f,.65f,1.25f)
                    StationPortLayout.hangars(kind,side).forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                    StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
                    for(i in 0..8)glass.box(side*.90f,.64f,-1.15f+i*.12f,.65f,.018f,.035f)
                }
                module(0f,.86f,-.55f,.65f,.40f,.95f)
            }
            else->{
                module(0f,.15f,-.60f,2.35f,.90f,1.50f)
                module(0f,.80f,-.60f,1.55f,.50f,1.20f)
                armored(0f,1.20f,-.60f,.65f,.40f,.75f)
                for(side in listOf(-1f,1f)){
                    StationPortLayout.hangars(kind,side).forEach{hangar(it.x,it.y,it.z,it.width,it.height,it.depth)}
                    StationPortLayout.piers(kind,side).forEach{pier(it.side,it.z,it.length)}
                    for(z in listOf(-1.0f,.65f)){
                        armored(side*1.02f,.62f,z,.55f,.40f,.55f)
                        tank(side*1.02f,.92f,z,.20f,.20f)
                        // Standard mounting flange reserved for the shared turret model.
                        tank(side*1.02f,1.035f,z,.16f,.045f)
                    }
                }
            }
        }
        if(hologram){
            val title=listOf("SHIPYARD","REFINERY","TRADE","DEFENSE")[kind]
            label(title,0f,0f,0f,if(vektar||siran||elior).22f else .16f)
            if(vektar||siran||elior)label(when{elior->"ELIOR";siran->"SIRAN";else->"VEKTAR"},0f,.66f,0f,.16f)
            // Use the canonical faction artwork, exactly as on fleet hulls and
            // the faction catalog. The original vector is Y-down; convert to
            // world Y-up and orient triangles toward the viewer (+Z).
            val insignia=when{ elior->EliorInsignia.triangles;siran->SiranInsignia.triangles;vektar->VektarInsignia.triangles;else->TargonInsignia.triangles }
            fun insigniaVertex(p:VektarInsignia.Point)=Vector3(p.x*.50f,.35f-p.y*.50f,.010f)
            for(t in insignia){
                val a=insigniaVertex(t.a);val b=insigniaVertex(t.b);val c=insigniaVertex(t.c)
                val cross=b.cpy().sub(a).crs(c.cpy().sub(a))
                if(cross.z>=0f)faces.add(VektarFleet.Face(a,b,c,Surface.SIRAN_LIGHT))
                else faces.add(VektarFleet.Face(a,c,b,Surface.SIRAN_LIGHT))
            }
            // Service pictograms share the camera-facing hologram, below the station title.
            if(kind!=1){
                fun icon(cx:Float,name:String,paths:List<List<Pair<Float,Float>>>){
                    for(points in paths)for((a,b) in points.zipWithNext()){
                        val dx=b.first-a.first;val dy=b.second-a.second
                        val len=sqrt(dx*dx+dy*dy)
                        if(len<.00001f)continue
                        val nx=-dy/len*.018f;val ny=dx/len*.018f
                        fun v(p:Pair<Float,Float>,sign:Float)=Vector3(cx+p.first+nx*sign,-.25f+p.second+ny*sign,.012f)
                        val p=v(a,1f);val q=v(b,1f);val r=v(b,-1f);val t=v(a,-1f)
                        glass.rect(p,q,r,t,Vector3.Z);glass.rect(t,r,q,p,Vector3.Z)
                    }
                    label(name,cx,-.48f,0f,.065f)
                }
                fun path(vararg xy:Float)=xy.toList().chunked(2).map{it[0] to it[1]}
                when(kind){
                    0->{
                        icon(-.62f,"BUILD",listOf(path(0f,.16f,.14f,-.10f,.045f,-.06f,0f,-.14f,-.045f,-.06f,-.14f,-.10f,0f,.16f),path(0f,.09f,0f,-.06f)))
                        icon(0f,"REPAIR",listOf(path(-.12f,-.13f,.04f,.03f,.02f,.12f,.07f,.16f,.08f,.08f,.15f,.07f,.12f,.01f,.04f,.03f),path(-.12f,-.13f,-.07f,-.16f,.08f,-.01f)))
                        icon(.62f,"UPGRADE",listOf(path(-.14f,.01f,0f,.15f,.14f,.01f,.06f,.01f,.06f,-.14f,-.06f,-.14f,-.06f,.01f,-.14f,.01f)))
                    }
                    2->{
                        icon(-.46f,"CARGO",listOf(path(-.14f,-.11f,.14f,-.11f,.14f,.10f,-.14f,.10f,-.14f,-.11f),path(-.07f,-.11f,-.07f,.10f),path(.07f,-.11f,.07f,.10f)))
                        icon(.46f,"CREDITS",listOf(path(-.13f,0f,-.09f,.10f,0f,.14f,.09f,.10f,.13f,0f,.09f,-.10f,0f,-.14f,-.09f,-.10f,-.13f,0f),path(.05f,.06f,-.04f,.06f,-.07f,0f,-.04f,-.06f,.05f,-.06f)))
                    }
                    else->{
                        icon(-.46f,"DEFENSE",listOf(path(-.13f,.10f,0f,.15f,.13f,.10f,.11f,-.04f,0f,-.15f,-.11f,-.04f,-.13f,.10f)))
                        icon(.46f,"AMMO",(-1..1).map{j->val x=j*.10f;path(x-.035f,-.13f,x+.035f,-.13f,x+.035f,.06f,x,.14f,x-.035f,.06f,x-.035f,-.13f)})
                    }
                }
            }
            if(kind==1){
                fun line(x:Float,y:Float,xx:Float,yy:Float){
                    val dx=xx-x;val dy=yy-y;val len=sqrt(dx*dx+dy*dy)
                    if(len<.00001f)return
                    val nx=-dy/len*.015f;val ny=dx/len*.015f
                    fun v(px:Float,py:Float)=Vector3(px*1.25f, -.24f+(py+.25f)*1.25f,.012f)
                    val a=v(x+nx,y+ny);val b=v(xx+nx,yy+ny);val c=v(xx-nx,yy-ny);val d=v(x-nx,y-ny)
                    glass.rect(a,b,c,d,Vector3.Z)
                    glass.rect(d,c,b,a,Vector3.Z)
                }
                fun ingot(x:Float,y:Float){
                    val pts=listOf(x-.09f to y-.035f,x-.065f to y+.035f,x+.065f to y+.035f,x+.09f to y-.035f,x-.09f to y-.035f)
                    pts.zipWithNext().forEach{(a,b)->line(a.first,a.second,b.first,b.second)}
                }
                ingot(-.47f,-.30f);ingot(-.27f,-.30f);ingot(-.37f,-.21f)
                label("REFINING",-.4625f,-.48f,0f,.075f)
                val cx=.37f;val cy=-.25f
                for(r in listOf(.10f,.045f)){
                    line(cx-r,cy-r,cx+r,cy-r);line(cx+r,cy-r,cx+r,cy+r)
                    line(cx+r,cy+r,cx-r,cy+r);line(cx-r,cy+r,cx-r,cy-r)
                }
                for(i in -1..1){
                    val d=i*.055f
                    line(cx+d,cy+.10f,cx+d,cy+.145f);line(cx+d,cy-.10f,cx+d,cy-.145f)
                    line(cx+.10f,cy+d,cx+.145f,cy+d);line(cx-.10f,cy+d,cx-.145f,cy+d)
                }
                label("MANUFACTURING",.4625f,-.48f,0f,.065f)
            }
        }else{
            // Fixed projector beams converge below the rotating sign.
            val layout=when{ elior->EliorStations.projectorLayout(kind);siran->SiranStations.projectorLayout(kind);vektar->VektarStations.projectorLayout(kind);else->projectorLayout(kind) }
            val base=layout.base
            for(side in listOf(-1f,1f)){
                val from=Vector3(layout.x+side*layout.spacing,base,layout.z)
                val to=Vector3(layout.x-side*.28f,layout.beamEnd,layout.z)
                armored(from.x,layout.roof+layout.height*.5f,from.z,.16f,layout.height+.02f,.16f)
                hull.box(from.x,layout.roof,from.z,.22f,.05f,.22f)
                val axis=to.cpy().sub(from).nor()
                val u=axis.cpy().crs(Vector3.Z).nor()
                val v=axis.cpy().crs(u).nor()
                for(layer in 1..5) for(j in 0..31){
                    fun ring(p:Vector3,k:Int,r:Float):Vector3{
                        val a=k*PI.toFloat()/16f
                        return p.cpy().mulAdd(u,cos(a)*r).mulAdd(v,sin(a)*r)
                    }
                    val spread=.80f*layer/5f
                    val start=.025f*layer/5f
                    beamGlow.rect(ring(from,j,start),ring(from,j+1,start),ring(to,j+1,spread),ring(to,j,spread),Vector3())
                }
                light.box(from.x,from.y,from.z,.09f,.035f,.09f)
            }
        }
        val radius=maxOf(legacyGuideRadius,faces.asSequence().filter{it.stationGuide==null}.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())})
        val body=when{ elior->EliorStations.body(kind);siran->SiranStations.body(kind);vektar->VektarStations.body(kind);else->com.astraquor.game.model.AltairSystem.stations[kind] }
        return VektarFleet.Ship(body.name,(body.radius*2).toInt(),faces,radius,emptyList())
    }
}
