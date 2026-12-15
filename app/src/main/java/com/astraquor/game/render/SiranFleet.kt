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
        /** White solid emblem sits on a dedicated flat armor face, not a
         * transparent overlay. The top arrow points along +Z. */
        fun emblem(x:Float,y:Float,z:Float,size:Float){
            fun at(q:VektarInsignia.Point)=v(x+q.x*size,y+.006f,z-q.y*size)
            SiranInsignia.triangles.forEach{t->tri(at(t.a),at(t.b),at(t.c),Surface.MARK,v(0f,1f,0f))}
        }
        fun nose(x:Float,y:Float,z:Float,w:Float,l:Float,h:Float){
            // Tapered armor block with planar insignia mount and a cyan forward sensor.
            val top=listOf(v(x-w*.5f,y+h/2,z-l*.5f),v(x+w*.5f,y+h/2,z-l*.5f),
                v(x+w*.31f,y+h/2,z+l*.5f),v(x-w*.31f,y+h/2,z+l*.5f))
            val lower=top.map{v(x+(it.x-x)*.88f,y-h/2,z+(it.z-z)*.94f)}
            quad(top[0],top[1],top[2],top[3],Surface.SIDE_DARK,v(0f,1f,0f))
            quad(lower[0],lower[1],lower[2],lower[3],Surface.HULL,v(0f,-1f,0f))
            for(i in 0..3){
                val j=(i+1)%4
                val n=top[i].cpy().add(top[j]).scl(.5f).sub(x,y+h/2,z)
                quad(top[i],lower[i],lower[j],top[j],Surface.EDGE,n)
            }
            box(x,y,z+l*.49f,w*.52f,h*.32f,.035f,Surface.GLASS)
            box(x,y,z+l*.49f+.025f,w*.38f,h*.12f,.015f,Surface.SIRAN_LIGHT)
            emblem(x,y+h/2,z,min(w,l)*.68f)
        }
        fun drive(x:Float,y:Float,z:Float,r:Float){
            // Separate nacelle, collar and rear aperture with a blue emissive core.
            // The exhaust origin is behind every face of the nozzle assembly.
            globe(x,y,z+r*.37f,r*1.08f,r*.94f,r*1.52f,Surface.HULL,10,24)
            fun ring(rad:Float,zz:Float,angle:Float)=v(x+sin(angle)*rad,y+cos(angle)*rad,zz)
            val tau=2f*PI.toFloat()
            val stations=floatArrayOf(z-r*.30f,z-r*.55f,z-r*.85f,z-r*1.05f)
            val radii=floatArrayOf(r*.87f,r*1.07f,r*1.07f,r*.89f)
            for(k in 0..2)for(j in 0..23){
                val a=j*tau/24;val b=(j+1)*tau/24
                val normal=v(sin((a+b)/2),cos((a+b)/2),0f)
                quad(ring(radii[k],stations[k],a),ring(radii[k],stations[k],b),
                    ring(radii[k+1],stations[k+1],b),ring(radii[k+1],stations[k+1],a),
                    if(k==1&&j%3==0)Surface.SIRAN_LIGHT else if(k==1)Surface.NOZZLE_BAND else Surface.NOZZLE_RIM,normal)
            }
            val rear=stations.last()
            for(j in 0..23){
                val a=j*tau/24;val b=(j+1)*tau/24
                quad(ring(r*.89f,rear,a),ring(r*.89f,rear,b),ring(r*.63f,rear,b),ring(r*.63f,rear,a),Surface.EDGE,v(0f,0f,-1f))
                quad(ring(r*.63f,rear,a),ring(r*.63f,rear,b),ring(r*.48f,rear+r*.10f,b),ring(r*.48f,rear+r*.10f,a),Surface.DARK,v(0f,0f,-1f))
                tri(v(x,y,rear+r*.10f),ring(r*.48f,rear+r*.10f,a),ring(r*.48f,rear+r*.10f,b),Surface.SIRAN_ENGINE,v(0f,0f,-1f))
            }
            nozzles.add(Nozzle(x,y,rear-.008f,r*.62f))
        }
        /** Position engine axes on the aft perimeter. Nozzles sit beyond the
         * nominal ring silhouette, while the forward pod overlaps its structure. */
        fun rearDrives(outer:Float,h:Float,count:Int,r:Float,spacing:Float){
            for(j in 0 until count){
                val angle=(j-(count-1)/2f)*spacing
                val x=sin(angle)*outer
                val z=-cos(angle)*outer-r*.20f
                drive(x,-h*.21f,z,r)
            }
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
                // Recessed dark structural face and separate thick silver shoulder.
                sector(a+.022f,b-.022f,inner,outer-width*.035f,y,h,Surface.HULL,5)
                sector(a+.026f,b-.026f,inner+width*.23f,outer+width*.012f,y+h*.27f,h*.53f,mat,5)
                // Distinct upper plates and narrow gaps, instead of a single flat lid.
                for(k in 0..1){
                    val lo=a+step*(.09f+k*.44f);val hi=a+step*(.47f+k*.44f)
                    sector(lo,hi,inner+width*.27f,outer-width*.13f,y+h*.55f,h*.12f,mat,3)
                    sector(lo+.015f,hi-.015f,outer-width*.29f,outer-width*.18f,y+h*.62f,h*.055f,Surface.EDGE,2)
                    sector(lo+.018f,hi-.018f,inner+width*.43f,inner+width*.58f,y+h*.62f,h*.028f,Surface.VENT,2)
                }
                // Lower face: dark equipment recesses with multiple cyan windows.
                sector(a+.047f,b-.047f,outer-width*.045f,outer+width*.018f,y-h*.19f,h*.31f,Surface.SIDE_DARK,4)
                for(k in 0..3){
                    val lo=a+step*(.12f+k*.19f);val hi=lo+step*.125f
                    sector(lo,hi,outer-width*.004f,outer+width*.034f,y-h*.20f,h*.10f,Surface.SIRAN_LIGHT,2)
                }
                // Thin lower skirt, not a continuous solid grey wall.
                sector(a+.038f,b-.038f,inner+width*.40f,outer-width*.06f,y-h*.46f,h*.15f,Surface.PLATE_ALT,4)
                if(i%2==0)sector(a+.05f,a+step*.27f,inner+width*.10f,inner+width*.24f,y+h*.51f,.035f,Surface.VENT,2)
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
        /** Over-the-rim rib: wraps from upper deck around the outer wall,
         * with a continuous-looking vertical cyan stripe on its exposed face. */
        fun rib(a:Float,inner:Float,outer:Float,y:Float,h:Float,angular:Float){
            val w=outer-inner
            sector(a-angular,a+angular,inner+w*.12f,outer+w*.065f,y+h*.24f,h*.94f,Surface.PLATE_ALT,5)
            sector(a-angular*.72f,a+angular*.72f,outer-w*.10f,outer+w*.13f,y-h*.12f,h*1.04f,Surface.HULL,5)
            sector(a-angular*.24f,a+angular*.24f,outer+w*.125f,outer+w*.16f,y-h*.12f,h*.79f,Surface.SIRAN_LIGHT,3)
            sector(a-angular*.24f,a+angular*.24f,outer-w*.22f,outer+w*.12f,y+h*.41f,h*.065f,Surface.SIRAN_LIGHT,3)
        }
        /** Slender tapered command spire, with a glowing blue central spine
         * and smaller offset support fins. */
        fun spire(x:Float,z:Float,base:Float,height:Float,width:Float){
            val levels=floatArrayOf(0f,.17f,.66f,.91f,1f)
            val sizes=floatArrayOf(1f,.78f,.47f,.23f,.045f)
            fun point(k:Int,j:Int):Vector3{
                val a=j*2f*PI.toFloat()/8f
                return v(x+sin(a)*width*sizes[k],base+height*levels[k],z+cos(a)*width*sizes[k])
            }
            for(k in 0 until levels.lastIndex)for(j in 0..7){
                val a=point(k,j);val b=point(k,(j+1)%8)
                val c=point(k+1,(j+1)%8);val d=point(k+1,j)
                val n=a.cpy().add(b).scl(.5f).sub(x,a.y,z)
                quad(a,b,c,d,if(j%3==0)Surface.EDGE else Surface.HULL,n)
                if(j==0||j==4){
                    val aa=a.cpy().lerp(b,.31f).mulAdd(n.cpy().nor(),.007f)
                    val bb=a.cpy().lerp(b,.69f).mulAdd(n.cpy().nor(),.007f)
                    val cc=d.cpy().lerp(c,.69f).mulAdd(n.cpy().nor(),.007f)
                    val dd=d.cpy().lerp(c,.31f).mulAdd(n.cpy().nor(),.007f)
                    quad(aa,bb,cc,dd,Surface.SIRAN_LIGHT,n)
                }
            }
            val bottom=v(x,base,z);val top=v(x,base+height,z)
            for(j in 0..7){
                tri(bottom,point(0,j),point(0,(j+1)%8),Surface.HULL,v(0f,-1f,0f))
                tri(top,point(4,j),point(4,(j+1)%8),Surface.EDGE,v(0f,1f,0f))
            }
        }
        fun ringBase(inner:Float,outer:Float,h:Float,count:Int,open:Float=0f){
            val r=(inner+outer)/2;val w=outer-inner
            band(r,w*.92f,-h*.06f,h*.72f,count,0f,Surface.HULL,open)
            segmentedArmor(inner,outer,.02f,h,count,open)
            // Distinct recessed blue inner energy track.
            // Blue inner ring rises above the shoulder and reads continuously.
            band(inner+w*.075f,w*.19f,h*.29f,h*.40f,count,.004f,Surface.SIDE_DARK,open)
            band(inner+w*.075f,w*.095f,h*.49f,.065f,count,.0015f,Surface.SIRAN_LIGHT,open)
            band(inner-w*.008f,w*.036f,h*.13f,h*.34f,count,.003f,Surface.SIRAN_LIGHT,open)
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
                m.nose(0f,.65f,.68f,.52f,.56f,.24f)
                m.globe(0f,.12f,.99f,.24f,.17f,.10f,Surface.GLASS,8,24)
                m.globe(0f,.12f,1.08f,.13f,.095f,.035f,Surface.SIRAN_LIGHT,6,20)
                m.drive(0f,-.24f,-1.03f,.25f)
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
                    m.nose(side*1.05f,.19f,1.26f,.25f,.40f,.13f)
                }
                m.nose(0f,.35f,-.10f,.43f,.49f,.16f)
                m.rearDrives(1.87f,.23f,2,.18f,.72f)
            }
            2->{
                // Low, broad closed ring. Three narrow supports leave a clear
                // open inner circumference around the compact command pod.
                m.ringBase(1.26f,2.35f,.34f,12)
                for(j in 0..2)m.spoke(j*tau/3,.48f,1.48f,0f,.26f,.22f,Surface.HULL)
                m.tower(.68f,.15f,.37f,1)
                for(j in 0..2)m.rib(j*tau/3,1.26f,2.35f,.02f,.34f,.055f)
                m.band(.76f,.10f,.06f,.14f,12,.01f,Surface.SIRAN_LIGHT)
                m.nose(0f,.34f,2.06f,.55f,.80f,.19f)
                m.rearDrives(2.35f,.34f,2,.23f,.73f)
            }
            3->{
                // Heavier disk, thick armor annulus and raised central bridge.
                m.ringBase(1.35f,2.82f,.57f,14)
                m.band(2.12f,.79f,-.17f,.38f,14,.014f,Surface.HULL)
                for(j in 0..3)m.spoke(j*tau/4,.70f,1.73f,.06f,.44f,.32f,Surface.PLATE_ALT)
                m.tower(.93f,.27f,.44f,2)
                for(j in 0..3)m.rib(j*tau/4,1.35f,2.82f,.02f,.57f,.065f)
                m.band(1.02f,.10f,.40f,.075f,12,.008f,Surface.SIRAN_LIGHT)
                m.nose(0f,.55f,2.43f,.72f,1.03f,.25f)
                m.rearDrives(2.82f,.57f,4,.27f,.30f)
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
                m.tower(.83f,.26f,.42f,1)
                m.band(.96f,.16f,.24f,.18f,12,.016f,Surface.HULL)
                for(j in 0..3)m.rib((j+.5f)*tau/4,2.02f,3.42f,.02f,.78f,.078f)
                m.spire(0f,0f,.58f,1.61f,.25f)
                m.spire(-.29f,-.09f,.55f,1.17f,.13f)
                m.spire(.29f,-.09f,.55f,1.28f,.13f)
                m.spire(0f,-.30f,.53f,.99f,.12f)
                m.nose(0f,.70f,3.06f,.91f,1.14f,.32f)
                m.rearDrives(3.42f,.78f,4,.34f,.32f)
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
                m.tower(1.12f,.33f,.48f,2)
                m.band(1.30f,.14f,.36f,.14f,12,.008f,Surface.SIRAN_LIGHT)
                for(j in 0..5)m.rib(j*tau/6,2.18f,3.94f,.02f,1.02f,.085f)
                m.spire(0f,0f,1.0f,2.18f,.34f)
                m.spire(-.38f,-.13f,.89f,1.62f,.18f)
                m.spire(.38f,-.13f,.89f,1.78f,.18f)
                m.spire(0f,-.43f,.84f,1.46f,.15f)
                m.nose(0f,.88f,3.48f,1.10f,1.38f,.39f)
                m.rearDrives(3.94f,1.02f,6,.35f,.25f)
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
