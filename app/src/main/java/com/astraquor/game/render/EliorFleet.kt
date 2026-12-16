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
        fun at(s:Section,a:Float)=v(s.x+cos(a)*s.w,s.y+sin(a)*s.h,s.z)
        /** Broad swept shell with a sharp rim and a convex upper surface.
         * Each station has distinct inner and outer edges, forming a blade
         * rather than a tube. The lower skin closes the entire volume. */
        fun shell(side:Int,stations:List<Section>,surface:Surface,curvature:Float,lit:Boolean=true){
            val slices=buildList{
                for(i in 0 until stations.lastIndex)for(j in 0..5)add(interpolate(stations[i],stations[i+1],j/6f))
                add(stations.last())
            }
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
                    val n=v(side*cos(theta)/max(.01f,a.w),sin(theta)/max(.01f,a.h),0f)
                    val mat=when{
                        lit&&i in 4 until slices.lastIndex-4&&(j==1||j==22)->Surface.ELIOR_LIGHT
                        j==0||j==23||j==24||j==47->Surface.ELIOR_TRIM
                        j in 5..8||j in 15..18->Surface.ELIOR_PLATE
                        j>=24->Surface.ELIOR_DARK
                        i%12==0&&i>0->Surface.ELIOR_DARK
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
            val rings=listOf(Triple(-.46f,.82f,Surface.ELIOR_DARK),
                Triple(0f,1.19f,Surface.ELIOR_DARK),
                Triple(.13f,1.06f,Surface.ELIOR_PLATE),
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
                tri(v(sign*(x-.46f*r),y,z),pt(0,(j+1)%64),pt(0,j),Surface.ELIOR_DARK,v(-sign,0f,0f))
            }
        }
        /** Closed elliptical loft with integrated narrow emissive rails. */
        fun loft(stations:List<Section>,surface:Surface,segments:Int=40,rails:Boolean=false){
            val slices=buildList{
                for(i in 0 until stations.lastIndex)for(j in 0..3)add(interpolate(stations[i],stations[i+1],j/4f))
                add(stations.last())
            }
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
        fun badge(body:List<Section>,z:Float,size:Float){
            fun point(q:VektarInsignia.Point):Vector3{
                val zz=z-q.y*size
                val i=(0 until body.lastIndex).firstOrNull{zz<=body[it+1].z}?:body.lastIndex-1
                val a=body[i];val b=body[i+1]
                val s=interpolate(a,b,((zz-a.z)/(b.z-a.z)).coerceIn(0f,1f))
                val xx=q.x*size
                return v(xx,s.y+s.h*sqrt((1f-((xx-s.x)/s.w).pow(2)).coerceAtLeast(0f))+.014f,zz)
            }
            for(t in EliorInsignia.triangles)tri(point(t.a),point(t.b),point(t.c),Surface.MARK,v(0f,1f,0f))
        }
    }
    private fun build(i:Int,s:Spec):Ship{
        val m=Mesh();val l=s.length;val w=s.width;val h=s.height
        // Individual planforms: the light scout is a compact teardrop,
        // fighter is a broad crescent, guardian a deep armored oval; larger
        // ships have progressively longer prows and wider rear shoulders.
        val bodyWidth=floatArrayOf(.30f,.25f,.32f,.33f,.35f,.36f)[i]
        val bodyHeight=floatArrayOf(.44f,.39f,.53f,.58f,.63f,.68f)[i]
        val body=listOf(
            Section(-l*.45f,0f,0f,w*.15f,h*.24f),
            Section(-l*.32f,0f,h*.01f,w*bodyWidth*.92f,h*bodyHeight*.82f),
            Section(-l*.12f,0f,h*.025f,w*bodyWidth,h*bodyHeight),
            Section(l*.08f,0f,h*.03f,w*bodyWidth*.94f,h*bodyHeight*.84f),
            Section(l*.26f,0f,-h*.015f,w*bodyWidth*.68f,h*bodyHeight*.49f),
            Section(l*.43f,0f,-h*.065f,w*.09f,h*.13f),
            Section(l*.53f,0f,-h*.08f,w*.004f,h*.007f))
        m.loft(body,Surface.ELIOR_HULL,64,true)
        for(side in listOf(-1,1)){
            val reach=floatArrayOf(.35f,.46f,.39f,.44f,.48f,.50f)[i]
            val wing=listOf(
                Section(-l*.48f,w*(reach+.05f),h*.12f,w*.006f,h*.01f),
                Section(-l*.36f,w*reach,h*.09f,w*.10f,h*.17f),
                Section(-l*.18f,w*(reach-.035f),h*.04f,w*.18f,h*.25f),
                Section(l*.035f,w*(reach-.09f),h*.05f,w*.18f,h*.23f),
                Section(l*.23f,w*(reach-.16f),h*.02f,w*.11f,h*.14f),
                Section(l*.42f,w*.09f,-h*.04f,w*.005f,h*.009f))
            m.shell(side,wing,Surface.ELIOR_HULL,.24f)
            // Bright swept shoulder armor follows the curve of the main
            // shell, with an open shadow channel below its free trailing tip.
            if(i>=1){
                val tip=if(i==1)-.44f else -.49f
                m.shell(side,listOf(
                    Section(l*tip,w*(reach+.035f),h*.34f,w*.004f,h*.009f),
                    Section(-l*.31f,w*(reach-.025f),h*.37f,w*.07f,h*.12f),
                    Section(-l*.10f,w*(reach-.10f),h*.32f,w*.115f,h*.17f),
                    Section(l*.10f,w*(reach-.17f),h*.25f,w*.10f,h*.12f),
                    Section(l*.32f,w*.12f,h*.06f,w*.004f,h*.009f)),Surface.ELIOR_PLATE,.38f)
            }
            // Long crescent armor beneath the side ring, with a distinct
            // downward curved rear tip on the three capital ships.
            if(i>=2){
                m.shell(side,listOf(
                    Section(-l*.46f,w*(reach+.02f),-h*.37f,w*.006f,h*.01f),
                    Section(-l*.26f,w*(reach-.035f),-h*.25f,w*.095f,h*.13f),
                    Section(-l*.04f,w*(reach-.095f),-h*.23f,w*.115f,h*.14f),
                    Section(l*.19f,w*(reach-.18f),-h*.13f,w*.075f,h*.08f),
                    Section(l*.36f,w*.10f,-h*.06f,w*.005f,h*.008f)),Surface.ELIOR_DARK,-.20f)
                val nodeR=min(w*.13f,h*(if(i>=3).46f else .38f))
                val nodeZ=if(i>=3)-l*.21f else -l*.16f
                m.fieldNode(side,w*(reach+.153f),h*.045f,nodeZ,nodeR)
            }
            // Rear thrust outlets tucked under the swept shoulder. Two
            // engines remain, with a broader integrated housing.
            val r=min(w*.12f,h*.36f)
            m.drive(side*w*(reach-.08f),-h*.04f,-l*.455f,r)
            if(i>=4){
                // Capital ship dorsal arch: high curved shell with no
                // rectangular command tower and open negative space below.
                m.shell(side,listOf(
                    Section(-l*.43f,w*.29f,h*.47f,w*.008f,h*.01f),
                    Section(-l*.25f,w*.25f,h*.85f,w*.062f,h*.13f),
                    Section(-l*.04f,w*.21f,h*.93f,w*.088f,h*.14f),
                    Section(l*.18f,w*.15f,h*.62f,w*.068f,h*.11f),
                    Section(l*.33f,w*.10f,h*.16f,w*.006f,h*.01f)),Surface.ELIOR_PLATE,.32f)
            }
        }
        val c=floatArrayOf(.055f,.10f,.015f,-.07f,-.12f,-.17f)[i]
        val roof=h*bodyHeight
        m.loft(listOf(
            Section(l*(c-.17f),0f,roof*.77f,w*.025f,h*.017f),
            Section(l*(c-.08f),0f,roof*.95f,w*.12f,h*.16f),
            Section(l*(c+.035f),0f,roof*.95f,w*.135f,h*.19f),
            Section(l*(c+.16f),0f,roof*.57f,w*.012f,h*.019f)),Surface.ELIOR_GLASS,48)
        if(i>=3){
            for(side in listOf(-1,1)){
                m.shell(side,listOf(
                    Section(-l*.30f,w*.13f,h*.48f,w*.006f,h*.013f),
                    Section(-l*.14f,w*.15f,h*.66f,w*.058f,h*.11f),
                    Section(l*.08f,w*.13f,h*.51f,w*.048f,h*.075f),
                    Section(l*.28f,w*.08f,h*.24f,w*.004f,h*.009f)),Surface.ELIOR_PLATE,.18f)
            }
        }
        m.badge(body,l*.335f,min(w*.23f,l*.12f))
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList())
    }
}
