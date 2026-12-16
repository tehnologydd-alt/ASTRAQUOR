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
                        rails&&i in 3 until slices.lastIndex-3&&(j==2||j==segments/2-3)->Surface.ELIOR_LIGHT
                        rails&&i in 2 until slices.lastIndex-2&&(j==3||j==segments/2-4)->Surface.ELIOR_TRIM
                        sin(mid)<-.32f&&surface==Surface.ELIOR_HULL->Surface.ELIOR_DARK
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
        val body=listOf(
            Section(-l*.47f,0f,0f,w*.095f,h*.20f),
            Section(-l*.35f,0f,0f,w*.20f,h*.39f),
            Section(-l*.17f,0f,h*.035f,w*.26f,h*.47f),
            Section(l*.03f,0f,h*.05f,w*.24f,h*.43f),
            Section(l*.23f,0f,h*.015f,w*.17f,h*.28f),
            Section(l*.39f,0f,-h*.04f,w*.075f,h*.13f),
            Section(l*.52f,0f,-h*.06f,w*.006f,h*.013f))
        m.loft(body,Surface.ELIOR_HULL,48,true)
        // Swept organic wing shells: heavy classes have an additional outer
        // blade and elevated crest. Each is a closed tapered curved volume.
        for(side in listOf(-1,1)){
            val sign=side.toFloat()
            for(j in 0 until s.blades){
                val k=j.toFloat()
                val reach=(.32f+k*.055f)*w
                val zshift=-k*l*.035f
                val thin=1f-k*.19f
                val wing=listOf(
                    Section(-l*.46f+zshift,sign*(reach+w*.07f+k*w*.025f),h*.04f+k*h*.10f,w*.012f,h*.025f),
                    Section(-l*.35f+zshift,sign*(reach+w*.085f),h*.015f+k*h*.10f,w*.085f*thin,h*.18f*thin),
                    Section(-l*.16f+zshift,sign*(reach+w*.09f),h*.01f+k*h*.10f,w*.12f*thin,h*.23f*thin),
                    Section(l*.04f+zshift,sign*(reach-w*.02f),h*.07f+k*h*.10f,w*.115f*thin,h*.22f*thin),
                    Section(l*.24f+zshift,sign*(reach-w*s.sweep*.35f),h*.055f+k*h*.10f,w*.065f*thin,h*.11f*thin),
                    Section(l*.39f+zshift,sign*w*(.11f+k*.065f),0f+k*h*.09f,w*.005f,h*.012f))
                m.loft(wing,if(j==0)Surface.ELIOR_HULL else Surface.ELIOR_PLATE,40,true)
            }
            val r=min(w*.113f,h*.36f)
            m.drive(sign*w*.32f,-h*.025f,-l*.47f,r)
        }
        // Dark canopy follows a low teardrop contour instead of a tower.
        val c=if(i<2).09f else -.12f
        m.loft(listOf(
            Section(l*(c-.13f),0f,h*.31f,w*.055f,h*.03f),
            Section(l*(c-.075f),0f,h*.40f,w*.116f,h*.14f),
            Section(l*(c+.025f),0f,h*.42f,w*.125f,h*.17f),
            Section(l*(c+.12f),0f,h*.31f,w*.014f,h*.035f)),Surface.ELIOR_GLASS,32)
        if(i>=3){
            for(side in listOf(-1,1)){
                val x=side*w*.15f
                m.loft(listOf(Section(-l*.33f,x,h*.38f,w*.012f,h*.025f),
                    Section(-l*.20f,x,h*.49f,w*.065f,h*.12f),
                    Section(-l*.04f,x,h*.40f,w*.058f,h*.09f),
                    Section(l*.16f,x*.7f,h*.22f,w*.008f,h*.015f)),Surface.ELIOR_PLATE,32,true)
            }
        }
        m.badge(body,l*.315f,min(w*.23f,l*.13f))
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList())
    }
}
