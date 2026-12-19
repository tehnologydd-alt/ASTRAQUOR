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
            val minAreaSquared=if(s==Surface.MARK)1e-14f else 1e-8f
            if(n.len2()<minAreaSquared)return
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
        /** Recessed service cassette, raised rim and individual louvers.
         * Local +Z follows the radial direction, +Y faces the upper deck. */
        fun cassette(a:Float,r:Float,y:Float,w:Float,l:Float,depth:Float,slats:Int){
            val x=sin(a)*r;val z=cos(a)*r
            fun part(u:Float,vv:Float,yy:Float,ww:Float,ll:Float,hh:Float,s:Surface){
                box(x+u*cos(a)+vv*sin(a),yy,z-u*sin(a)+vv*cos(a),ww,hh,ll,s,a)
            }
            val rim=w*.12f
            part(0f,0f,y-depth*.43f,w,l,depth*.14f,Surface.DARK)
            for(side in listOf(-1,1)){
                part(side*(w-rim)/2,0f,y,w*.12f,l,depth,Surface.EDGE)
                part(0f,side*(l-l*.12f)/2,y,w-2*rim,l*.12f,depth,Surface.NOZZLE_RIM)
            }
            for(k in 0 until slats){
                val pos=(k-(slats-1)/2f)*l*.66f/slats
                part(0f,pos,y-depth*.12f,w*.70f,l*.30f/slats,depth*.35f,Surface.FASTENER)
            }
        }
        fun serviceHatch(a:Float,r:Float,y:Float,w:Float,l:Float,h:Float){
            val x=sin(a)*r;val z=cos(a)*r
            fun part(u:Float,vv:Float,yy:Float,ww:Float,ll:Float,hh:Float,s:Surface){
                box(x+u*cos(a)+vv*sin(a),yy,z-u*sin(a)+vv*cos(a),ww,hh,ll,s,a)
            }
            part(0f,0f,y,w,l,h,Surface.NOZZLE_BAND)
            part(0f,0f,y+h*.52f,w*.82f,l*.79f,h*.14f,Surface.SIRAN_PANEL)
            for(side in listOf(-1,1)){
                part(side*w*.30f,0f,y+h*.63f,w*.09f,l*.46f,h*.13f,Surface.FASTENER)
                part(side*w*.27f,l*.26f,y+h*.64f,w*.08f,l*.06f,h*.08f,Surface.SIRAN_AMBER)
            }
        }
        fun spoke(a:Float,inner:Float,outer:Float,y:Float,w:Float,h:Float,s:Surface){
            val r=(inner+outer)/2
            box(sin(a)*r,y,cos(a)*r,w,h,outer-inner,s,a)
            // A pair of armored side rails frames the inset energy channel.
            val len=outer-inner
            for(side in listOf(-1,1)){
                val offset=side*w*.37f
                box(sin(a)*r+cos(a)*offset,y+h*.50f,cos(a)*r-sin(a)*offset,
                    w*.20f,h*.30f,len*.90f,Surface.SIRAN_PANEL,a)
            }
            box(sin(a)*r,y+h*.51f,cos(a)*r,w*.18f,.022f,len*.72f,Surface.SIRAN_LIGHT,a)
        }
        /** White solid emblem sits on a dedicated flat armor face, not a
         * transparent overlay. The top arrow points along +Z. */
        fun emblem(x:Float,y:Float,z:Float,size:Float){
            fun at(q:VektarInsignia.Point)=v(x+q.x*size,y+.006f,z-q.y*size)
            SiranInsignia.triangles.forEach{t->tri(at(t.a),at(t.b),at(t.c),Surface.MARK,v(0f,1f,0f))}
        }
        /** Low integrated sloped bow armor instead of a tall rectangular logo block. */
        fun nose(x:Float,y:Float,z:Float,w:Float,l:Float,h:Float,mark:Boolean=true){
            val top=listOf(v(x-w*.39f,y+h*.34f,z-l*.42f),v(x+w*.39f,y+h*.34f,z-l*.42f),
                v(x+w*.28f,y+h*.34f,z+l*.40f),v(x-w*.28f,y+h*.34f,z+l*.40f))
            val mid=listOf(v(x-w*.56f,y-h*.05f,z-l*.53f),v(x+w*.56f,y-h*.05f,z-l*.53f),
                v(x+w*.37f,y-h*.05f,z+l*.54f),v(x-w*.37f,y-h*.05f,z+l*.54f))
            val lower=mid.map{v(x+(it.x-x)*.87f,y-h*.74f,z+(it.z-z)*.94f)}
            quad(top[0],top[1],top[2],top[3],Surface.SIRAN_PANEL,v(0f,1f,0f))
            quad(lower[0],lower[1],lower[2],lower[3],Surface.HULL,v(0f,-1f,0f))
            for(i in 0..3){
                val j=(i+1)%4
                val n=mid[i].cpy().add(mid[j]).scl(.5f).sub(x,y-h*.05f,z)
                quad(top[i],mid[i],mid[j],top[j],Surface.EDGE,n)
                quad(mid[i],lower[i],lower[j],mid[j],Surface.SIDE_DARK,n)
            }
            box(x,y-h*.24f,z+l*.52f,w*.49f,h*.27f,.035f,Surface.GLASS)
            box(x,y-h*.24f,z+l*.52f+.021f,w*.37f,h*.10f,.015f,Surface.SIRAN_LIGHT)
            if(mark)emblem(x,y+h*.34f,z,min(w,l)*.61f)
        }
        /** Logo follows the spherical shell. No separate floating plate. */
        fun droneMark(){
            fun at(q:VektarInsignia.Point):Vector3{
                val x=q.x*.46f
                val y=.48f-q.y*.46f
                val z=sqrt((1f-x*x-y*y/(.98f*.98f)).coerceAtLeast(0f))
                return v(x,y,z+.009f)
            }
            fun mid(a:VektarInsignia.Point,b:VektarInsignia.Point)=VektarInsignia.Point((a.x+b.x)/2,(a.y+b.y)/2)
            fun draw(a:VektarInsignia.Point,b:VektarInsignia.Point,c:VektarInsignia.Point,d:Int){
                if(d>0){
                    val ab=mid(a,b);val bc=mid(b,c);val ca=mid(c,a)
                    draw(a,ab,ca,d-1);draw(ab,b,bc,d-1);draw(ca,bc,c,d-1);draw(ab,bc,ca,d-1)
                }else{
                    val aa=at(a);val bb=at(b);val cc=at(c)
                    tri(aa,bb,cc,Surface.MARK,aa.cpy().nor())
                }
            }
            SiranInsignia.triangles.forEach{draw(it.a,it.b,it.c,1)}
        }
        /** Layered armored radial ribs on the drone, following the sphere. */
        fun droneShell(){
            globe(0f,0f,0f,1f,.98f,1f,Surface.HULL,24,48)
            val tau=2f*PI.toFloat()
            // Leave the upper forward sector clean for the conformal emblem.
            for(j in 0..11){
                if(j==0||j==11)continue
                val a=j*tau/12;val b=(j+1)*tau/12
                for(side in listOf(-1,1)){
                    val low=if(side>0).34f else -.73f
                    val high=if(side>0).73f else -.34f
                    fun pt(t:Float,yy:Float,offset:Float):Vector3{
                        val rr=sqrt((1f-yy*yy/(.98f*.98f)).coerceAtLeast(0f))+offset
                        return radial(t,rr,yy)
                    }
                    for(k in 0..3){
                        val t=a+.035f+(b-a-.070f)*k/4
                        val u=a+.035f+(b-a-.070f)*(k+1)/4
                        val p0=pt(t,low,.026f);val p1=pt(u,low,.026f)
                        val p2=pt(u,high,.026f);val p3=pt(t,high,.026f)
                        quad(p0,p1,p2,p3,Surface.SIRAN_PANEL,p0.cpy().nor())
                        quad(pt(t,low,0f),pt(u,low,0f),p1,p0,Surface.EDGE,v(0f,-1f,0f))
                        quad(p3,p2,pt(u,high,0f),pt(t,high,0f),Surface.EDGE,v(0f,1f,0f))
                    }
                    for(t in listOf(a+.035f,b-.035f))quad(pt(t,low,0f),pt(t,low,.026f),pt(t,high,.026f),pt(t,high,0f),Surface.EDGE,radial(t,1f,0f))
                }
            }
        }
        /** Reinforced circular crown for the drone's single turret.
         * The old upper glazed cap is replaced by a solid bevel; the forward
         * camera lens, equatorial energy strip and spherical shell are unchanged. */
        fun droneCrown(){
            val count=32
            fun at(j:Int,r:Float,y:Float):Vector3{
                val a=2f*PI.toFloat()*j/count
                return v(r*cos(a),y,r*sin(a))
            }
            val center=v(0f,1.023f,0f)
            for(j in 0 until count){
                val k=(j+1)%count
                val a=at(j,.32f,.895f);val b=at(k,.32f,.895f)
                val c=at(k,.29f,.976f);val d=at(j,.29f,.976f)
                val e=at(j,.235f,1.023f);val f=at(k,.235f,1.023f)
                val n=v(cos(2f*PI.toFloat()*(j+.5f)/count),.45f,sin(2f*PI.toFloat()*(j+.5f)/count))
                quad(a,b,c,d,Surface.HULL,n)
                quad(d,c,f,e,Surface.EDGE,n)
                tri(center,f,e,Surface.PLATE_ALT,v(0f,1f,0f))
            }
        }
        fun drive(x:Float,y:Float,z:Float,r:Float){
            // Separate nacelle, collar and rear aperture with a blue emissive core.
            // The exhaust origin is behind every face of the nozzle assembly.
            globe(x,y,z+r*.37f,r*1.08f,r*.94f,r*1.06f,Surface.HULL,10,24)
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
                val z=-cos(angle)*outer-r*.43f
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
                sector(a+.026f,b-.026f,inner+width*.23f,outer+width*.012f,y+h*.27f,h*.53f,Surface.SIRAN_PANEL,5)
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
                // Physical equipment deck, alternating louver cassettes and hatches.
                val angle=(a+b)/2
                val deckR=inner+width*.59f
                val deckW=min(deckR*step*.42f,width*.42f)
                val deckY=y+h*.64f
                if(i%2==0)cassette(angle,deckR,deckY,deckW,width*.31f,max(.035f,h*.15f),4)
                else serviceHatch(angle,deckR,deckY,deckW,width*.31f,max(.025f,h*.10f))
                // Thin lower skirt, not a continuous solid grey wall.
                sector(a+.038f,b-.038f,inner+width*.32f,outer-width*.035f,y-h*.52f,h*.25f,Surface.PLATE_ALT,4)
                // External exhaust/cooling grilles in separate dark inset strips.
                if(h>.28f){
                    val mid=(a+b)/2
                    sector(mid-step*.24f,mid+step*.24f,outer-width*.015f,outer+width*.042f,y-h*.41f,h*.19f,Surface.DARK,3)
                    for(k in 0..3){
                        val t=mid+step*(k-1.5f)*.105f
                        sector(t-step*.023f,t+step*.023f,outer+width*.041f,outer+width*.057f,y-h*.41f,h*.16f,Surface.FASTENER,1)
                    }
                }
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
            band(inner-w*.008f,w*.036f,h*.13f,h*.15f,count,.003f,Surface.SIRAN_LIGHT,open)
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
                m.droneShell()
                m.band(.98f,.18f,0f,.28f,12,.012f,Surface.SIDE_DARK)
                m.band(1.055f,.052f,.035f,.075f,12,.008f,Surface.SIRAN_LIGHT)
                m.band(.79f,.12f,.54f,.11f,10,.018f,Surface.HULL,1.0f)
                m.droneCrown()
                m.band(.35f,.055f,.89f,.04f,8,.008f,Surface.EDGE)
                m.droneMark()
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
                    m.nose(side*1.05f,.21f,1.26f,.31f,.43f,.19f,side==1)
                }
                // The emblem is on the forward tip, not above the cockpit.
                m.rearDrives(1.87f,.23f,2,.18f,.72f)
            }
            2->{
                // Low, broad closed ring. Three narrow supports leave a clear
                // open inner circumference around the compact command pod.
                m.ringBase(1.26f,2.35f,.43f,12)
                m.band(1.90f,.56f,-.30f,.23f,12,.020f,Surface.HULL)
                for(j in 0..2)m.spoke(j*tau/3,.48f,1.48f,0f,.26f,.22f,Surface.HULL)
                m.tower(.68f,.15f,.37f,1)
                for(j in 0..2)m.rib(j*tau/3,1.26f,2.35f,.02f,.34f,.055f)
                m.band(.76f,.10f,.06f,.14f,12,.01f,Surface.SIRAN_LIGHT)
                m.nose(0f,.35f,2.06f,.73f,1.05f,.31f)
                m.rearDrives(2.35f,.34f,2,.23f,.73f)
            }
            3->{
                // Heavier disk, thick armor annulus and raised central bridge.
                m.ringBase(1.35f,2.82f,.72f,14)
                m.band(2.12f,1.03f,-.37f,.45f,14,.021f,Surface.HULL)
                for(j in 0..3)m.spoke(j*tau/4,.70f,1.73f,.06f,.44f,.32f,Surface.PLATE_ALT)
                m.tower(.93f,.27f,.44f,2)
                for(j in 0..3)m.rib(j*tau/4,1.35f,2.82f,.02f,.57f,.065f)
                m.band(1.02f,.10f,.40f,.075f,12,.008f,Surface.SIRAN_LIGHT)
                m.nose(0f,.54f,2.43f,.95f,1.34f,.44f)
                m.rearDrives(2.82f,.57f,4,.27f,.30f)
            }
            4->{
                // Broad open inner ring, four reinforced bridge connections,
                // larger external armor modules and high command mast.
                m.ringBase(2.02f,3.42f,.98f,16)
                m.band(2.82f,1.02f,-.53f,.52f,16,.021f,Surface.HULL)
                // Paired service dock mouths at opposite sides; layered frame
                // around the dark aperture and blue threshold lighting.
                for(side in listOf(-1,1)){
                    val a=side*PI.toFloat()/2
                    val r=3.42f
                    m.box(sin(a)*r,-.17f,cos(a)*r,.92f,.54f,.25f,Surface.DARK,a)
                    for(k in listOf(-1,1)){
                        m.box(sin(a)*r+cos(a)*k*.48f,-.17f,cos(a)*r-sin(a)*k*.48f,.15f,.65f,.38f,Surface.EDGE,a)
                        m.box(sin(a)*r,-.17f+k*.30f,cos(a)*r,.98f,.10f,.38f,Surface.SIRAN_PANEL,a)
                    }
                    m.box(sin(a)*(r+.21f),-.42f,cos(a)*(r+.21f),.78f,.045f,.045f,Surface.SIRAN_LIGHT,a)
                }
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
                m.nose(0f,.70f,3.06f,1.20f,1.52f,.57f)
                m.rearDrives(3.42f,.78f,4,.34f,.32f)
            }
            else->{
                // Flagship: deep ring with layered armor, six massive spokes
                // and central vertical tower, matching the final reference.
                m.ringBase(2.18f,3.94f,1.24f,18)
                m.segmentedArmor(2.52f,3.80f,-.60f,.56f,18)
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
                m.nose(0f,.91f,3.48f,1.44f,1.73f,.70f)
                m.rearDrives(3.94f,1.02f,6,.35f,.25f)
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return MilitaryArmament.install(1,i,Ship(names[i],sizes[i],m.faces.toList(),radius,m.nozzles.toList()))
    }
}
object RaceFleet {
    fun supported(faction:Int)=faction in 0..3
    fun ships(faction:Int):List<Ship> = when(faction){1->SiranFleet.ships;2->TargonFleet.ships;3->EliorFleet.ships;else->VektarFleet.ships}
}
