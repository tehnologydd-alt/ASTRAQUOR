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
        /** Broad armored radial modules with sloped shoulders and dark seams. */
        fun segmentedArmor(inner:Float,outer:Float,y:Float,h:Float,count:Int,open:Float=0f){
            val step=(2f*PI.toFloat()-open)/count
            val start=open/2
            val width=outer-inner
            for(i in 0 until count){
                val a=start+i*step
                val b=a+step
                val mat=if(i%3==0)Surface.PLATE_ALT else Surface.PLATE
                sector(a+.024f,b-.024f,inner,outer,y,h,mat,4)
                sector(a+.065f,b-.065f,outer-width*.48f,outer-width*.12f,y+h*.46f,h*.20f,Surface.HULL,3)
                sector(a+.08f,b-.08f,outer-width*.36f,outer-width*.23f,y+h*.57f,.026f,Surface.EDGE,3)
                sector(a+.08f,b-.08f,outer-width*.035f,outer+width*.014f,y-h*.18f,h*.14f,Surface.SIRAN_LIGHT,3)
                if(i%2==0)sector(a+.05f,a+step*.27f,inner+width*.15f,inner+width*.40f,y+h*.51f,.035f,Surface.VENT,2)
            }
        }
        /** Compact, faceted command structure rather than a second sphere. */
        fun tower(r:Float,y:Float,h:Float,levels:Int){
            for(k in 0 until levels){
                val radius=r*(1f-k*.17f)
                val cy=y+k*h*.68f
                globe(0f,cy,0f,radius,h*.50f,radius*.88f,Surface.HULL,6,24)
                band(radius*.88f,radius*.11f,cy+h*.12f,h*.22f,12,.018f,Surface.PLATE)
                band(radius*.87f,radius*.045f,cy+h*.24f,.038f,12,.012f,Surface.SIRAN_LIGHT)
            }
            val top=y+(levels-1)*h*.68f
            globe(0f,top+h*.31f,0f,r*.47f,h*.34f,r*.39f,Surface.GLASS,8,24)
        }
        fun ringBase(inner:Float,outer:Float,h:Float,count:Int,open:Float=0f){
            val r=(inner+outer)/2;val w=outer-inner
            band(r,w*.92f,-h*.06f,h*.72f,count,0f,Surface.HULL,open)
            segmentedArmor(inner,outer,.02f,h,count,open)
            // Distinct recessed blue inner energy track.
            band(inner+w*.09f,w*.17f,h*.24f,h*.27f,count,.009f,Surface.SIDE_DARK,open)
            band(inner+w*.09f,w*.085f,h*.39f,.045f,count,.009f,Surface.SIRAN_LIGHT,open)
            band(r,w*.50f,-h*.36f,h*.35f,count,.02f,Surface.SIDE_DARK,open)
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
        val tau=2f*PI.toFloat()
        when(i){
            0->{
                // Reference: compact spherical drone, segmented silver shell,
                // dark equatorial belt and luminous horizontal slit.
                m.globe(0f,0f,0f,1f,.98f,1f,Surface.HULL,16,40)
                m.globe(0f,.32f,0f,.91f,.68f,.91f,Surface.PLATE,12,36)
                m.globe(0f,-.33f,0f,.89f,.64f,.89f,Surface.PLATE_ALT,12,36)
                m.band(.98f,.18f,0f,.28f,12,.012f,Surface.SIDE_DARK)
                m.band(1.055f,.052f,.035f,.075f,12,.008f,Surface.SIRAN_LIGHT)
                m.band(.79f,.12f,.54f,.11f,10,.018f,Surface.HULL)
                m.globe(0f,.59f,0f,.55f,.39f,.55f,Surface.GLASS,10,32)
                m.band(.47f,.065f,.78f,.05f,8,.008f,Surface.EDGE)
                m.drive(0f,-.24f,-.91f,.25f)
            }
            1->{
                // Thin open crescent with compact rear bridge and separate tips.
                val open=1.38f
                m.ringBase(1.24f,1.87f,.23f,10,open)
                m.sector(open/2,open/2+.26f,1.18f,1.88f,.08f,.32f,Surface.EDGE,4)
                m.sector(tau-open/2-.26f,tau-open/2,1.18f,1.88f,.08f,.32f,Surface.EDGE,4)
                m.spoke(PI.toFloat(),.25f,1.46f,.01f,.44f,.20f,Surface.HULL)
                m.globe(0f,.16f,-.40f,.49f,.25f,.71f,Surface.PLATE,8,28)
                m.globe(0f,.32f,-.24f,.32f,.19f,.43f,Surface.GLASS,8,24)
                for(side in listOf(-1,1)){
                    m.spoke(PI.toFloat()+side*.91f,.48f,1.43f,-.02f,.19f,.13f,Surface.HULL)
                    m.drive(side*.77f,-.045f,-1.48f,.15f)
                }
            }
            2->{
                // Low, broad closed ring. Three narrow supports leave a clear
                // open inner circumference around the compact command pod.
                m.ringBase(1.26f,2.35f,.34f,12)
                for(j in 0..2)m.spoke(j*tau/3,.48f,1.48f,0f,.26f,.22f,Surface.HULL)
                m.tower(.68f,.15f,.37f,1)
                m.band(.76f,.10f,.06f,.14f,12,.01f,Surface.SIRAN_LIGHT)
                for(side in listOf(-1,1))m.drive(side*.87f,-.08f,-1.87f,.20f)
            }
            3->{
                // Heavier disk, thick armor annulus and raised central bridge.
                m.ringBase(1.35f,2.82f,.57f,14)
                m.band(2.12f,.79f,-.17f,.38f,14,.014f,Surface.HULL)
                for(j in 0..3)m.spoke(j*tau/4,.70f,1.73f,.06f,.44f,.32f,Surface.PLATE_ALT)
                m.tower(.93f,.27f,.44f,2)
                m.band(1.02f,.10f,.40f,.075f,12,.008f,Surface.SIRAN_LIGHT)
                for(j in 0..3){val angle=PI.toFloat()+(j-1.5f)*.34f
                    m.drive(sin(angle)*2.22f,-.18f,cos(angle)*2.22f-.28f,.23f)}
            }
            4->{
                // Broad open inner ring, four reinforced bridge connections,
                // larger external armor modules and high command mast.
                m.ringBase(2.02f,3.42f,.78f,16)
                m.band(2.82f,.88f,-.32f,.40f,16,.021f,Surface.HULL)
                for(j in 0..3){
                    val angle=(j+.5f)*tau/4
                    m.spoke(angle,.64f,2.57f,.03f,.64f,.45f,Surface.HULL)
                    m.spoke(angle,2.34f,3.21f,.38f,.68f,.30f,Surface.PLATE_ALT)
                }
                m.tower(.91f,.32f,.62f,2)
                m.box(0f,1.56f,0f,.16f,.91f,.16f,Surface.EDGE)
                m.box(0f,2.04f,0f,.15f,.075f,.15f,Surface.SIRAN_LIGHT)
                for(j in 0..3){val angle=PI.toFloat()+(j-1.5f)*.35f
                    m.drive(sin(angle)*2.80f,-.19f,cos(angle)*2.80f-.30f,.28f)}
            }
            else->{
                // Flagship: deep ring with layered armor, six massive spokes
                // and central vertical tower, matching the final reference.
                m.ringBase(2.18f,3.94f,1.02f,18)
                m.segmentedArmor(2.52f,3.80f,-.38f,.48f,18)
                m.band(3.72f,.20f,-.38f,.12f,18,.013f,Surface.SIRAN_LIGHT)
                for(j in 0..5){
                    val angle=j*tau/6
                    m.spoke(angle,.80f,2.87f,.12f,.65f,.56f,Surface.HULL)
                    m.spoke(angle,2.40f,3.68f,.51f,.56f,.26f,Surface.PLATE_ALT)
                }
                m.tower(1.18f,.40f,.72f,3)
                m.band(1.30f,.14f,.36f,.14f,12,.008f,Surface.SIRAN_LIGHT)
                for(j in -1..1){
                    val h=if(j==0)1.38f else .92f
                    m.box(j*.36f,1.90f+h/2,0f,.14f,h,.15f,Surface.EDGE)
                    m.box(j*.36f,1.90f+h,0f,.16f,.08f,.17f,Surface.SIRAN_LIGHT)
                }
                for(j in 0..5){val angle=PI.toFloat()+(j-2.5f)*.28f
                    m.drive(sin(angle)*3.28f,-.27f,cos(angle)*3.28f-.34f,.29f)}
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
