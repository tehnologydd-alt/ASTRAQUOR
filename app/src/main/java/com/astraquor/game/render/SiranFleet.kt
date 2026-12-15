package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Surface
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Nozzle
import com.astraquor.game.render.VektarFleet.Ship

/** Siran silhouettes follow the approved sphere/ring fleet sheet.
 * Dimensions are display concepts, not final balance. +Z is forward. */
object SiranFleet {
    val ships:List<Ship> by lazy{(0..5).map{build(it)}}
    private class Mesh{
        val faces=mutableListOf<Face>()
        val nozzles=mutableListOf<Nozzle>()
        fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface,normal:Vector3){
            val n=b.cpy().sub(a).crs(c.cpy().sub(a))
            if(n.len2()<.00000001f)return
            faces.add(if(n.dot(normal)>=0f)Face(a,b,c,s) else Face(a,c,b,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface,normal:Vector3){
            tri(a,b,c,s,normal);tri(a,c,d,s,normal)
        }
        fun radial(a:Float,r:Float,y:Float)=v(sin(a)*r,y,cos(a)*r)
        /** Closed angular ring segment with beveled inner and outer walls. */
        fun sector(start:Float,end:Float,inner:Float,outer:Float,y:Float,h:Float,s:Surface,steps:Int=3){
            val bevel=min((outer-inner)*.18f,h*.42f)
            val profile=listOf(inner+bevel to y+h/2,outer-bevel to y+h/2,
                outer to y+h/2-bevel,outer to y-h/2+bevel,outer-bevel to y-h/2,
                inner+bevel to y-h/2,inner to y-h/2+bevel,inner to y+h/2-bevel)
            fun ring(a:Float)=profile.map{radial(a,it.first,it.second)}
            for(i in 0 until steps){
                val a=start+(end-start)*i/steps;val b=start+(end-start)*(i+1)/steps
                val ra=ring(a);val rb=ring(b);val mid=(a+b)/2
                val out=radial(mid,1f,0f)
                for(j in 0..7){
                    val k=(j+1)%8
                    val n=when(j){0->v(0f,1f,0f);1->out.cpy().add(0f,1f,0f);2->out;3->out.cpy().add(0f,-1f,0f);4->v(0f,-1f,0f);5->out.cpy().scl(-1f).add(0f,-1f,0f);6->out.cpy().scl(-1f);else->out.cpy().scl(-1f).add(0f,1f,0f)}
                    val mat=if(s.emissive)s else when(j){1,7->Surface.EDGE;4,5->Surface.SIDE_DARK;else->s}
                    quad(ra[j],rb[j],rb[k],ra[k],mat,n)
                }
            }
            for(a in listOf(start,end)){
                val r=ring(a);val sign=if(a==start)-1f else 1f
                val n=v(cos(a)*sign,0f,-sin(a)*sign)
                for(i in 1 until r.lastIndex)tri(r[0],r[i],r[i+1],s,n)
            }
        }
        fun band(r:Float,width:Float,y:Float,h:Float,count:Int,gap:Float,s:Surface,open:Float=0f){
            val start=open/2;val step=(2f*PI.toFloat()-open)/count
            for(i in 0 until count)sector(start+i*step+gap,start+(i+1)*step-gap,r-width/2,r+width/2,y,h,s,3)
        }
        /** Faceted ellipsoid / domed bridge. Poles close without degenerate faces. */
        fun globe(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,s:Surface,rows:Int=12,cols:Int=32){
            fun point(i:Int,j:Int):Vector3{
                val a=PI.toFloat()*i/rows;val b=2f*PI.toFloat()*j/cols
                return v(x+rx*sin(a)*sin(b),y+ry*cos(a),z+rz*sin(a)*cos(b))
            }
            for(i in 0 until rows)for(j in 0 until cols){
                val a=point(i,j);val b=point(i+1,j);val c=point(i+1,j+1);val d=point(i,j+1)
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,y,z)
                n.set(n.x/(rx*rx),n.y/(ry*ry),n.z/(rz*rz))
                quad(a,b,c,d,s,n)
            }
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface,angle:Float=0f){
            fun at(a:Float,b:Float,c:Float)=v(x+a*cos(angle)+c*sin(angle),y+b,z-a*sin(angle)+c*cos(angle))
            val pts=listOf(at(-w/2,-h/2,-l/2),at(w/2,-h/2,-l/2),at(w/2,h/2,-l/2),at(-w/2,h/2,-l/2),
                at(-w/2,-h/2,l/2),at(w/2,-h/2,l/2),at(w/2,h/2,l/2),at(-w/2,h/2,l/2))
            for(ids in listOf(listOf(0,1,2,3),listOf(4,5,6,7),listOf(0,4,7,3),listOf(1,5,6,2),listOf(3,2,6,7),listOf(0,1,5,4))){
                val a=pts[ids[0]];val b=pts[ids[1]];val c=pts[ids[2]];val d=pts[ids[3]]
                quad(a,b,c,d,s,a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,y,z))
            }
        }
        fun spoke(a:Float,inner:Float,outer:Float,y:Float,w:Float,h:Float,s:Surface){
            val r=(inner+outer)/2
            box(sin(a)*r,y,cos(a)*r,w,h,outer-inner,s,a)
            box(sin(a)*r,y+h*.51f,cos(a)*r,w*.28f,.022f,(outer-inner)*.72f,Surface.SIRAN_LIGHT,a)
        }
        fun drive(x:Float,y:Float,z:Float,r:Float){
            // Axis aligned with flight direction; nozzle emerges from rear pod.
            globe(x,y,z+r*.35f,r*1.05f,r*.92f,r*1.45f,Surface.HULL,8,20)
            globe(x,y,z-r*.58f,r,r*.88f,r*.50f,Surface.NOZZLE_RIM,6,20)
            globe(x,y,z-r*.91f,r*.68f,r*.60f,r*.23f,Surface.SIRAN_ENGINE,6,20)
            nozzles.add(Nozzle(x,y,z-r*1.14f,r*.62f))
        }
        fun bridge(r:Float,y:Float,h:Float){
            globe(0f,y,0f,r,h,r,Surface.PLATE,8,32)
            globe(0f,y+h*.64f,0f,r*.64f,h*.65f,r*.64f,Surface.GLASS,8,28)
            band(r*.67f,r*.08f,y+h*.49f,.045f,12,.006f,Surface.SIRAN_LIGHT)
        }
    }
    private fun build(i:Int):Ship{
        val m=Mesh()
        val names=listOf("Дрон","Разведчик","Фрегат","Крейсер","Носитель","Линкор")
        val sizes=listOf(12,32,110,240,420,650)
        if(i==0){
            m.globe(0f,0f,0f,1f,1.06f,1f,Surface.PLATE,16,40)
            m.band(1.02f,.19f,0f,.23f,12,.015f,Surface.HULL)
            m.band(1.12f,.065f,.02f,.075f,12,.008f,Surface.SIRAN_LIGHT)
            m.globe(0f,.51f,.30f,.68f,.47f,.61f,Surface.GLASS,10,32)
            m.band(.58f,.06f,.88f,.055f,8,.008f,Surface.SIRAN_LIGHT)
            m.drive(0f,-.22f,-.92f,.26f)
        }else{
            val outer=listOf(0f,1.85f,2.35f,2.77f,3.35f,3.85f)[i]
            val inner=outer*listOf(0f,.66f,.59f,.46f,.62f,.53f)[i]
            val h=listOf(0f,.28f,.43f,.62f,.72f,.88f)[i]
            val open=if(i==1)1.10f else 0f
            val sections=if(i<=2)12 else 16
            val radius=(inner+outer)/2
            val width=outer-inner
            // Continuous dark structural ring under individual plated modules.
            m.band(radius,width*.92f,0f,h*.68f,sections,0f,Surface.HULL,open)
            m.band(radius,width,.045f,h,sections,.015f,Surface.PLATE,open)
            m.band(inner+width*.15f,width*.11f,h*.56f,.055f,sections,.009f,Surface.SIRAN_LIGHT,open)
            m.band(outer-width*.10f,width*.10f,-h*.26f,.07f,sections,.012f,Surface.SIRAN_LIGHT,open)
            m.band(radius,width*.40f,-h*.36f,h*.43f,sections,.018f,Surface.SIDE_DARK,open)
            val spokes=when(i){1->2;2->3;3->4;4->4;else->6}
            for(j in 0 until spokes){
                val a=(j+.5f)*2f*PI.toFloat()/spokes
                m.spoke(a,outer*.16f,inner+width*.30f,0f,outer*.13f,h*.55f,Surface.HULL)
            }
            m.bridge(outer*if(i==4).24f else .30f,h*.25f,h*(if(i>=4)1.05f else .70f))
            if(i>=3){
                m.band(radius,width*.52f,h*.47f,h*.22f,sections,.036f,Surface.PLATE_ALT)
                for(j in 0 until sections step 2){
                    val a=j*2f*PI.toFloat()/sections
                    m.box(sin(a)*radius,h*.60f,cos(a)*radius,width*.40f,h*.19f,width*.24f,Surface.HATCH,a)
                }
            }
            if(i==4){
                // Four docking bays along the outer ring, with illuminated mouths.
                for(j in 0..3){
                    val a=(j+.5f)*PI.toFloat()/2f
                    m.spoke(a,inner*.95f,outer*.98f,h*.38f,width*.53f,h*.54f,Surface.NOZZLE_BAND)
                    m.box(sin(a)*outer*.90f,h*.68f,cos(a)*outer*.90f,width*.36f,.045f,width*.16f,Surface.SIRAN_LIGHT,a)
                }
            }
            if(i==5){
                m.band(inner*.82f,width*.30f,h*.20f,h*.29f,16,.012f,Surface.EDGE)
                m.band(inner*.82f,width*.11f,h*.38f,.05f,16,.008f,Surface.SIRAN_LIGHT)
            }
            if(i>=4){
                for(j in -1..1){
                    m.box(j*outer*.09f,h*1.47f,0f,outer*.035f,h*(if(j==0)1.4f else .85f),outer*.045f,Surface.EDGE)
                    m.box(j*outer*.09f,h*(if(j==0)2.16f else 1.89f),0f,outer*.04f,.045f,outer*.05f,Surface.SIRAN_LIGHT)
                }
            }
            val count=if(i<3)2 else if(i<5)4 else 6
            for(j in 0 until count){
                val a=PI.toFloat()+(j-(count-1)/2f)*(.38f+if(i<3).18f else 0f)
                val x=sin(a)*radius
                val z=cos(a)*radius-outer*.13f
                m.drive(x,-h*.18f,z,outer*.085f)
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(names[i],sizes[i],m.faces.toList(),radius,m.nozzles.toList())
    }
}
object RaceFleet {
    fun supported(faction:Int)=faction in 0..1
    fun ships(faction:Int):List<Ship> = if(faction==1)SiranFleet.ships else VektarFleet.ships
}
