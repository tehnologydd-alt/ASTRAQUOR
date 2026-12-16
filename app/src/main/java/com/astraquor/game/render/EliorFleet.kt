package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Surface
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Nozzle
import com.astraquor.game.render.VektarFleet.Ship

/** Organic, swept elliptical fleet. +Z is forward. Closed loft meshes
 * use curved section profiles, not stacked box primitives. */
object EliorFleet {
    private data class Spec(val name:String,val meters:Int,val length:Float,val width:Float,val height:Float,val sweep:Float,val blades:Int)
    private val specs=listOf(
        Spec("Разведчик",20,3.3f,1.50f,.62f,.29f,1),
        Spec("Истребитель",32,4.4f,2.36f,.78f,.42f,1),
        Spec("Страж",75,5.9f,3.12f,1.05f,.37f,2),
        Spec("Крейсер",210,7.9f,4.35f,1.40f,.48f,2),
        Spec("Флагман",430,9.9f,5.62f,1.76f,.53f,3),
        Spec("Линкор",760,12.0f,7.05f,2.18f,.55f,3)
    )
    val ships:List<Ship> by lazy{specs.mapIndexed{index,s->build(index,s)}}
    private data class Section(val z:Float,val x:Float,val y:Float,val w:Float,val h:Float)
    private class Mesh{
        val faces=mutableListOf<Face>();val nozzles=mutableListOf<Nozzle>()
        fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface,n:Vector3){
            val cross=b.cpy().sub(a).crs(c.cpy().sub(a))
            if(cross.len2()<1e-14f)return
            faces.add(if(cross.dot(n)>=0f)Face(a,b,c,s)else Face(a,c,b,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface,n:Vector3){
            tri(a,b,c,s,n);tri(a,c,d,s,n)
        }
        fun interpolate(a:Section,b:Section,t:Float):Section{
            val smooth=t*t*(3f-2f*t)
            fun mix(x:Float,y:Float)=x+(y-x)*smooth
            return Section(a.z+(b.z-a.z)*t,mix(a.x,b.x),mix(a.y,b.y),mix(a.w,b.w),mix(a.h,b.h))
        }
        /** C1-continuous interpolation across stations. Monotone cubic
         * tangents avoid the repeated bulges produced by ease-in/ease-out. */
        fun profile(stations:List<Section>,steps:Int):List<Section>{
            fun value(s:Section,k:Int)=when(k){0->s.x;1->s.y;2->s.w;else->s.h}
            fun slope(i:Int,k:Int):Float{
                if(i==0)return (value(stations[1],k)-value(stations[0],k))/(stations[1].z-stations[0].z)
                if(i==stations.lastIndex)return (value(stations[i],k)-value(stations[i-1],k))/(stations[i].z-stations[i-1].z)
                val a=(value(stations[i],k)-value(stations[i-1],k))/(stations[i].z-stations[i-1].z)
                val b=(value(stations[i+1],k)-value(stations[i],k))/(stations[i+1].z-stations[i].z)
                return if(a*b<=0f)0f else 2f*a*b/(a+b)
            }
            return buildList{
                for(i in 0 until stations.lastIndex){
                    val a=stations[i];val b=stations[i+1];val dz=b.z-a.z
                    for(j in 0 until steps){
                        val t=j.toFloat()/steps;val t2=t*t;val t3=t2*t
                        fun sample(k:Int)=(2*t3-3*t2+1)*value(a,k)+(t3-2*t2+t)*dz*slope(i,k)+
                            (-2*t3+3*t2)*value(b,k)+(t3-t2)*dz*slope(i+1,k)
                        add(Section(a.z+dz*t,sample(0),sample(1),sample(2).coerceAtLeast(.001f),sample(3).coerceAtLeast(.001f)))
                    }
                }
                add(stations.last())
            }
        }
        fun at(s:Section,a:Float)=v(s.x+cos(a)*s.w,s.y+sin(a)*s.h,s.z)
        /** Broad swept shell with a sharp rim and a convex upper surface.
         * Each station has distinct inner and outer edges, forming a blade
         * rather than a tube. The lower skin closes the entire volume. */
        fun shell(side:Int,stations:List<Section>,surface:Surface,curvature:Float,lit:Boolean=true){
            val slices=profile(stations,6)
            val segments=48
            fun point(s:Section,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/segments
                val x=cos(a)
                val y=sin(a)
                // Curved leading edges climb into an arch; trailing edges
                // meet along a narrow, closed aerodynamic seam.
                return v(side*(s.x+s.w*x),s.y+s.h*(if(y>=0f)y*.95f else y*.46f)+s.w*curvature*x,s.z)
            }
            for(i in 0 until slices.lastIndex){
                val a=slices[i];val b=slices[i+1]
                for(j in 0 until segments){
                    val k=(j+1)%segments
                    val theta=2f*PI.toFloat()*(j+.5f)/segments
                    val sy=sin(theta)/max(.01f,a.h*(if(j<24).95f else .46f))
                    val n=v(side*(cos(theta)/max(.01f,a.w)-curvature*sy),sy,0f)
                    val mat=when{
                        lit&&i in 3 until slices.lastIndex-3&&(j==2||j==21)->Surface.ELIOR_LIGHT
                        j==0||j==23||j==24||j==47->Surface.ELIOR_TRIM
                        j in 4..9||j in 14..19->Surface.ELIOR_PLATE
                        j>=24->Surface.ELIOR_DARK
                        else->surface
                    }
                    quad(point(a,j),point(a,k),point(b,k),point(b,j),mat,n)
                }
            }
            for(s in listOf(slices.first(),slices.last()))for(j in 0 until segments)
                tri(v(side*s.x,s.y,s.z),point(s,j),point(s,(j+1)%segments),surface,v(0f,0f,if(s==slices.first())-1f else 1f))
        }
        /** Side-facing circular field generator, integrated into the
         * shoulder. Solid backing and recessed concentric luminous rings. */
        fun fieldNode(side:Int,x:Float,y:Float,z:Float,r:Float){
            val sign=side.toFloat()
            val rings=listOf(Triple(-.92f,.78f,Surface.ELIOR_DARK),
                Triple(-.40f,1.13f,Surface.ELIOR_DARK),
                Triple(0f,1.19f,Surface.ELIOR_PLATE),
                Triple(.13f,1.06f,Surface.ELIOR_TRIM),
                Triple(.20f,.91f,Surface.ELIOR_LIGHT),
                Triple(.20f,.80f,Surface.ELIOR_DARK),
                Triple(.12f,.67f,Surface.ELIOR_TRIM),
                Triple(.12f,.56f,Surface.ELIOR_LIGHT),
                Triple(.055f,.43f,Surface.ELIOR_DARK))
            fun pt(k:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*j/64
                val q=rings[k]
                return v(sign*(x+q.first*r),y+sin(a)*r*q.second,z+cos(a)*r*q.second)
            }
            val n=v(sign,0f,0f)
            for(k in 0 until rings.lastIndex)for(j in 0 until 64)
                quad(pt(k,j),pt(k,(j+1)%64),pt(k+1,(j+1)%64),pt(k+1,j),rings[k].third,n)
            for(j in 0 until 64){
                tri(v(sign*(x+.055f*r),y,z),pt(rings.lastIndex,j),pt(rings.lastIndex,(j+1)%64),Surface.ELIOR_GLASS,n)
                tri(v(sign*(x-.92f*r),y,z),pt(0,(j+1)%64),pt(0,j),Surface.ELIOR_DARK,v(-sign,0f,0f))
            }
        }
        /** Closed elliptical loft with integrated narrow emissive rails. */
        fun loft(stations:List<Section>,surface:Surface,segments:Int=40,rails:Boolean=false){
            val slices=profile(stations,5)
            val tau=2f*PI.toFloat()
            for(i in 0 until slices.lastIndex){
                val a=slices[i];val b=slices[i+1]
                for(j in 0 until segments){
                    val t=j*tau/segments;val u=(j+1)*tau/segments;val mid=(t+u)*.5f
                    val n=v(cos(mid)/max(.02f,a.w),sin(mid)/max(.02f,a.h),0f)
                    val s=when{
                        rails&&i in 3 until slices.lastIndex-3&&(j==4||j==segments/2-5)->Surface.ELIOR_LIGHT
                        rails&&i in 2 until slices.lastIndex-2&&(j==5||j==segments/2-6)->Surface.ELIOR_TRIM
                        sin(mid)<-.32f&&surface==Surface.ELIOR_HULL->Surface.ELIOR_DARK
                        rails&&(j in 7..9||j in segments/2-10..segments/2-8)->Surface.ELIOR_PLATE
                        else->surface
                    }
                    quad(at(a,t),at(a,u),at(b,u),at(b,t),s,n)
                }
            }
            for(s in listOf(slices.first(),slices.last()))for(j in 0 until segments)
                tri(v(s.x,s.y,s.z),at(s,j*tau/segments),at(s,(j+1)*tau/segments),surface,v(0f,0f,if(s==slices.first())-1f else 1f))
        }
        fun drive(x:Float,y:Float,z:Float,r:Float){
            // Curved housing overlaps the wing root. No projecting cylinders.
            loft(listOf(Section(z,x,y,r*1.18f,r*1.10f),Section(z+r*.38f,x,y,r*1.28f,r*1.19f),
                Section(z+r*1.55f,x,y,r*1.16f,r*.93f),Section(z+r*2.55f,x,y,r*.17f,r*.14f)),Surface.ELIOR_HULL,40)
            // Rim and throat sit just aft of the closed housing. The emitting
            // core is forward of the rim but aft of the housing's end cap.
            val rear=z-r*.20f
            fun point(rad:Float,zz:Float,a:Float)=v(x+cos(a)*rad,y+sin(a)*rad*.91f,zz)
            val tau=2f*PI.toFloat()
            for(j in 0 until 48){
                val a=j*tau/48;val b=(j+1)*tau/48
                val n=v(0f,0f,-1f)
                quad(point(r*1.18f,z,a),point(r*1.18f,z,b),point(r*1.02f,rear,b),point(r*1.02f,rear,a),Surface.ELIOR_TRIM,n)
                quad(point(r*1.02f,rear,a),point(r*1.02f,rear,b),point(r*.88f,rear,b),point(r*.88f,rear,a),Surface.ELIOR_LIGHT,n)
                quad(point(r*.88f,rear,a),point(r*.88f,rear,b),point(r*.58f,rear+r*.10f,b),point(r*.58f,rear+r*.10f,a),Surface.ELIOR_DARK,n)
                tri(v(x,y,rear+r*.10f),point(r*.58f,rear+r*.10f,a),point(r*.58f,rear+r*.10f,b),Surface.ELIOR_ENGINE,n)
            }
            nozzles.add(Nozzle(x,y,rear-.008f,r*.66f))
        }
        /** Surface-conforming equipment: sample the real armor triangles
         * under the footprint. The socket is not a floating prop. */
        fun deckHeight(skin:List<Face>,x:Float,z:Float):Float?{
            var best=Float.NEGATIVE_INFINITY
            for(f in skin){
                val a=f.a;val b=f.b;val c=f.c
                if(x<min(a.x,min(b.x,c.x))-.00001f||x>max(a.x,max(b.x,c.x))+.00001f||
                    z<min(a.z,min(b.z,c.z))-.00001f||z>max(a.z,max(b.z,c.z))+.00001f)continue
                val dx=b.x-a.x;val dz=b.z-a.z
                val ex=c.x-a.x;val ez=c.z-a.z
                val d=dx*ez-dz*ex
                if(abs(d)<1e-10f)continue
                val u=((x-a.x)*ez-(z-a.z)*ex)/d
                val v=(dx*(z-a.z)-dz*(x-a.x))/d
                if(u>=-.0001f&&v>=-.0001f&&u+v<=1.0001f)
                    best=max(best,a.y+u*(b.y-a.y)+v*(c.y-a.y))
            }
            return if(best.isFinite())best else null
        }
        fun localSkin(skin:List<Face>,x:Float,z:Float,rx:Float,rz:Float)=skin.filter{f->
            max(f.a.x,max(f.b.x,f.c.x))>=x-rx&&min(f.a.x,min(f.b.x,f.c.x))<=x+rx&&
            max(f.a.z,max(f.b.z,f.c.z))>=z-rz&&min(f.a.z,min(f.b.z,f.c.z))<=z+rz
        }
        fun socket(skin:List<Face>,x:Float,z:Float,r:Float,id:Int):VektarFleet.Hardpoint?{
            val local=localSkin(skin,x,z,r*1.1f,r*1.1f)
            val center=deckHeight(local,x,z)?:return null
            val n=v(0f,1f,0f)
            val count=24
            val outline=(0 until count).map{j->
                val a=2f*PI.toFloat()*j/count
                val xx=x+cos(a)*r;val zz=z+sin(a)*r
                val yy=deckHeight(local,xx,zz)?:return null
                v(xx,yy,zz)
            }
            val top=max(center,outline.maxOf{it.y})+r*.12f
            fun point(j:Int,k:Float,y:Float):Vector3{
                val a=2f*PI.toFloat()*j/count
                return v(x+cos(a)*r*k,y,z+sin(a)*r*k)
            }
            for(j in 0 until count){
                val k=(j+1)%count
                val a=outline[j];val b=outline[k]
                val radial=v(a.x+b.x-2*x,0f,a.z+b.z-2*z)
                quad(v(a.x,a.y-r*.035f,a.z),v(b.x,b.y-r*.035f,b.z),point(k,.88f,top),point(j,.88f,top),Surface.ELIOR_DARK,radial)
                quad(point(j,.88f,top),point(k,.88f,top),point(k,.70f,top),point(j,.70f,top),Surface.ELIOR_MOUNT,n)
                quad(point(j,.70f,top),point(k,.70f,top),point(k,.57f,top-r*.035f),point(j,.57f,top-r*.035f),
                    if(j%6<3)Surface.ELIOR_LIGHT else Surface.ELIOR_DARK,n)
                tri(v(x,top-r*.035f,z),point(j,.57f,top-r*.035f),point(k,.57f,top-r*.035f),Surface.ELIOR_DARK,n)
            }
            return VektarFleet.Hardpoint("elior_"+id,x,top,z,r*.55f)
        }
        fun radiator(skin:List<Face>,x:Float,z:Float,w:Float,l:Float):Boolean{
            val local=localSkin(skin,x,z,w,l)
            val n=v(0f,1f,0f)
            // Eight conformal bands follow the shoulder and remain attached
            // even on the strongly curved heavy hull.
            val grid=Array(9){j->Array(3){k->
                val xx=x+(k-1)*w*.5f;val zz=z+(j/8f-.5f)*l
                val yy=deckHeight(local,xx,zz)?:return false
                v(xx,yy+w*.025f,zz)
            }}
            for(j in 0..7)for(k in 0..1)
                quad(grid[j][k],grid[j][k+1],grid[j+1][k+1],grid[j+1][k],Surface.ELIOR_VENT,n)
            for(j in 0..7)for(k in 0..1){
                fun at(col:Int,t:Float,raise:Float)=grid[j][col].cpy().lerp(grid[j+1][col],t).add(0f,raise,0f)
                quad(at(k,.20f,w*.043f),at(k+1,.20f,w*.043f),at(k+1,.51f,w*.043f),at(k,.51f,w*.043f),Surface.ELIOR_TRIM,n)
                quad(at(k,.20f,0f),at(k+1,.20f,0f),at(k+1,.20f,w*.043f),at(k,.20f,w*.043f),Surface.ELIOR_DARK,v(0f,0f,-1f))
                if(j%3==1)quad(at(k,.70f,w*.012f),at(k+1,.70f,w*.012f),at(k+1,.80f,w*.012f),at(k,.80f,w*.012f),Surface.ELIOR_LIGHT,n)
            }
            return true
        }
        fun badge(body:List<Section>,z:Float,size:Float){
            val skin=profile(body,5)
            fun point(q:VektarInsignia.Point):Vector3{
                val zz=z-q.y*size
                val i=(0 until skin.lastIndex).firstOrNull{zz<=skin[it+1].z}?:skin.lastIndex-1
                val a=skin[i];val b=skin[i+1]
                val t=((zz-a.z)/(b.z-a.z)).coerceIn(0f,1f)
                val s=Section(zz,a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.w+(b.w-a.w)*t,a.h+(b.h-a.h)*t)
                val xx=q.x*size
                return v(xx,s.y+s.h*sqrt((1f-((xx-s.x)/s.w).pow(2)).coerceAtLeast(0f))+.014f,zz)
            }
            for(t in EliorInsignia.triangles)tri(point(t.a),point(t.b),point(t.c),Surface.MARK,v(0f,1f,0f))
        }
    }
    /** Station coordinates normalized to the approved six distinct silhouettes.
     * Each row is z, lateral center, vertical center, half-width, half-height.
     * Longitudinal sections run aft to bow. */
    private fun build(i:Int,s:Spec):Ship{
        val m=Mesh();val l=s.length*floatArrayOf(1f,1f,1f,1.10f,1.12f,1.14f)[i];val w=s.width;val h=s.height
        fun sections(vararg rows:FloatArray)=rows.map{r->Section(r[0]*l,r[1]*w,r[2]*h,r[3]*w,r[4]*h)}
        fun r(z:Float,x:Float,y:Float,ww:Float,hh:Float)=floatArrayOf(z,x,y,ww,hh)
        val body=when(i){
            0->sections(r(-.46f,0f,0f,.10f,.17f),r(-.32f,0f,.02f,.26f,.39f),r(-.08f,0f,.03f,.30f,.48f),r(.17f,0f,.015f,.24f,.32f),r(.36f,0f,-.04f,.11f,.14f),r(.53f,0f,-.075f,.003f,.006f))
            1->sections(r(-.42f,0f,0f,.09f,.16f),r(-.28f,0f,.01f,.21f,.31f),r(-.03f,0f,.02f,.25f,.42f),r(.20f,0f,0f,.20f,.28f),r(.39f,0f,-.04f,.08f,.12f),r(.54f,0f,-.07f,.003f,.006f))
            2->sections(r(-.47f,0f,0f,.15f,.20f),r(-.30f,0f,.02f,.29f,.49f),r(-.08f,0f,.015f,.33f,.56f),r(.15f,0f,-.015f,.28f,.40f),r(.37f,0f,-.07f,.13f,.17f),r(.54f,0f,-.10f,.004f,.007f))
            3->sections(r(-.46f,0f,0f,.14f,.22f),r(-.30f,0f,.02f,.33f,.54f),r(-.06f,0f,.01f,.35f,.61f),r(.18f,0f,-.025f,.26f,.40f),r(.38f,0f,-.08f,.11f,.16f),r(.56f,0f,-.11f,.003f,.007f))
            4->sections(r(-.47f,0f,0f,.16f,.24f),r(-.30f,0f,.01f,.36f,.63f),r(-.05f,0f,0f,.39f,.68f),r(.17f,0f,-.03f,.30f,.44f),r(.38f,0f,-.095f,.13f,.17f),r(.56f,0f,-.13f,.004f,.008f))
            else->sections(r(-.47f,0f,0f,.17f,.28f),r(-.30f,0f,.02f,.37f,.72f),r(-.07f,0f,.02f,.40f,.76f),r(.17f,0f,-.04f,.32f,.48f),r(.39f,0f,-.10f,.14f,.19f),r(.57f,0f,-.14f,.004f,.008f))
        }
        m.loft(body,Surface.ELIOR_HULL,64,true)
        for(side in listOf(-1,1)){
            // The large silver upper shell follows a different outline for each
            // class. The inner rim overlaps the central hull, not a floating pod.
            val upper=when(i){
                0->sections(r(-.44f,.30f,.12f,.008f,.009f),r(-.28f,.28f,.17f,.11f,.12f),r(-.04f,.23f,.26f,.15f,.13f),r(.22f,.15f,.15f,.11f,.09f),r(.46f,.018f,-.035f,.006f,.009f))
                1->sections(r(-.43f,.56f,-.12f,.005f,.009f),r(-.29f,.44f,.04f,.14f,.15f),r(-.06f,.30f,.19f,.20f,.18f),r(.19f,.18f,.15f,.15f,.11f),r(.47f,.022f,-.025f,.005f,.008f))
                2->sections(r(-.48f,.45f,.17f,.006f,.009f),r(-.32f,.34f,.30f,.13f,.18f),r(-.11f,.27f,.39f,.19f,.19f),r(.12f,.20f,.30f,.15f,.13f),r(.35f,.10f,.08f,.09f,.07f),r(.51f,.014f,-.065f,.005f,.008f))
                3->sections(r(-.48f,.53f,.26f,.005f,.01f),r(-.33f,.42f,.36f,.14f,.17f),r(-.10f,.32f,.44f,.20f,.20f),r(.14f,.22f,.30f,.18f,.15f),r(.38f,.095f,.035f,.10f,.075f),r(.54f,.014f,-.09f,.005f,.008f))
                4->sections(r(-.50f,.60f,.30f,.005f,.01f),r(-.32f,.45f,.43f,.18f,.21f),r(-.09f,.34f,.52f,.22f,.22f),r(.16f,.24f,.35f,.20f,.17f),r(.39f,.10f,.025f,.10f,.08f),r(.55f,.014f,-.11f,.005f,.008f))
                else->sections(r(-.50f,.62f,.35f,.005f,.01f),r(-.34f,.48f,.48f,.19f,.23f),r(-.09f,.35f,.59f,.23f,.25f),r(.17f,.25f,.38f,.20f,.17f),r(.39f,.11f,.04f,.11f,.09f),r(.56f,.014f,-.12f,.005f,.008f))
            }
            m.shell(side,upper,Surface.ELIOR_PLATE,.23f)
            // A separate dark lower hull with the swept-down crescent tip.
            // On light classes it is a short tail fin; on capital ships it
            // wraps underneath the lateral ring and extends beyond the stern.
            val lower=when(i){
                0->sections(r(-.43f,.30f,-.10f,.005f,.009f),r(-.25f,.26f,-.13f,.09f,.10f),r(.04f,.22f,-.12f,.10f,.09f),r(.36f,.07f,-.07f,.005f,.008f))
                1->sections(r(-.49f,.49f,-.32f,.004f,.008f),r(-.27f,.39f,-.19f,.11f,.10f),r(.01f,.28f,-.13f,.13f,.11f),r(.32f,.08f,-.06f,.005f,.008f))
                2->sections(r(-.48f,.46f,-.60f,.005f,.008f),r(-.29f,.38f,-.37f,.13f,.14f),r(-.07f,.30f,-.24f,.14f,.15f),r(.20f,.17f,-.16f,.10f,.08f),r(.43f,.05f,-.09f,.004f,.008f))
                3->sections(r(-.51f,.57f,-.58f,.005f,.008f),r(-.34f,.48f,-.48f,.12f,.13f),r(-.13f,.35f,-.32f,.17f,.18f),r(.11f,.24f,-.20f,.14f,.13f),r(.38f,.07f,-.12f,.005f,.008f))
                4->sections(r(-.54f,.63f,-.66f,.005f,.008f),r(-.34f,.52f,-.48f,.15f,.16f),r(-.09f,.38f,-.34f,.18f,.19f),r(.15f,.24f,-.21f,.14f,.12f),r(.44f,.05f,-.13f,.005f,.008f))
                else->sections(r(-.55f,.67f,-.78f,.005f,.008f),r(-.36f,.53f,-.55f,.16f,.17f),r(-.12f,.39f,-.38f,.19f,.21f),r(.15f,.25f,-.24f,.15f,.14f),r(.46f,.05f,-.14f,.005f,.008f))
            }
            m.shell(side,lower,Surface.ELIOR_DARK,-.34f)
            // Substantial supporting shoulder: blends the two shell layers
            // into the core and encloses the ring housing on larger classes.
            val x=floatArrayOf(.23f,.27f,.30f,.35f,.39f,.42f)[i]
            m.shell(side,sections(r(-.46f,x,.0f,.035f,.075f),r(-.31f,x,.01f,.15f,.32f),
                r(-.13f,x-.035f,0f,.18f,.34f),r(.13f,x-.11f,-.025f,.15f,.23f),
                r(.41f,.045f,-.075f,.012f,.02f)),Surface.ELIOR_HULL,.03f,false)
            if(i!=1){
                val nr=min(w*(if(i==0).105f else .155f),h*floatArrayOf(.31f,.32f,.43f,.52f,.55f,.59f)[i])
                m.fieldNode(side,w*(x+if(i==0).10f else .155f),-h*.035f,-l*.235f,nr)
            }
            // All propulsion is buried in the aft shoulder. Only the rear
            // rim and outlet emerge, never an external cylindrical pod.
            val er=min(w*.115f,h*.35f)
            m.drive(side*w*x,-h*.055f,-l*.455f,er)
            if(i>=4){
                // The large open dorsal arch is a curved structural member,
                // not a third wing laid flat on the deck. Both ends merge
                // into the armor; the midspan deliberately leaves an opening.
                val rise=if(i==5)1.10f else .86f
                m.shell(side,sections(
                    r(-.42f,.37f,.34f,.035f,.075f),
                    r(-.30f,.30f,rise*.77f,.060f,.11f),
                    r(-.11f,.23f,rise,.085f,.13f),
                    r(.075f,.17f,rise*.87f,.075f,.10f),
                    r(.27f,.10f,.27f,.038f,.055f),
                    r(.34f,.065f,.13f,.009f,.014f)),Surface.ELIOR_PLATE,.28f)
            }
        }
        // Forward sloping dark command glazing, surrounded by the converging
        // silver nose armor. Not a separate upright command bridge.
        val c=floatArrayOf(.14f,.16f,.10f,.055f,.025f,-.045f)[i]
        val roof=h*floatArrayOf(.43f,.37f,.48f,.53f,.60f,.68f)[i]
        m.loft(listOf(Section(l*(c-.16f),0f,roof*.74f,w*.020f,h*.014f),
            Section(l*(c-.07f),0f,roof*.99f,w*.106f,h*.14f),
            Section(l*(c+.045f),0f,roof*.87f,w*.115f,h*.13f),
            Section(l*(c+.17f),0f,roof*.44f,w*.008f,h*.01f)),Surface.ELIOR_GLASS,48)
        // Equipment locations are authored per class and projected onto
        // the finished upper armor. Keep empty universal weapon sockets.
        val skin=m.faces.filter{it.surface==Surface.ELIOR_HULL||it.surface==Surface.ELIOR_PLATE||it.surface==Surface.ELIOR_DARK||it.surface==Surface.ELIOR_TRIM}
        val hardpoints=mutableListOf<VektarFleet.Hardpoint>()
        val rows=when(i){
            0->listOf(.16f to .14f)
            1->listOf(.23f to .12f)
            2->listOf(.19f to .19f,.26f to -.13f)
            3->listOf(.20f to .20f,.34f to -.10f)
            4->listOf(.20f to .22f,.31f to .03f,.41f to -.22f)
            else->listOf(.20f to .23f,.30f to .08f,.39f to -.09f,.46f to -.26f)
        }
        for((xx,zz) in rows)for(side in listOf(-1,1)){
            val r=min(w*.044f,l*.022f)
            val socket=m.socket(skin,side*w*xx,l*zz,r,hardpoints.size)
                ?:m.socket(skin,side*w*.13f,l*zz,r*.75f,hardpoints.size)
            if(socket!=null)hardpoints.add(socket)
        }
        for(side in listOf(-1,1)){
            val x=w*floatArrayOf(.24f,.32f,.30f,.38f,.42f,.45f)[i]*side
            if(!m.radiator(skin,x,-l*.31f,w*.085f,l*.12f))
                m.radiator(skin,side*w*.11f,-l*.29f,w*.065f,l*.085f)
            if(i>=3)m.radiator(skin,side*w*.30f,-l*.16f,w*.072f,l*.095f)
        }
        // White faction badge on the exposed centerline nose.
        m.badge(body,l*.39f,min(w*.19f,l*.10f))
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList(),hardpoints.toList())
    }
}
