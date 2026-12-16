package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Surface
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Nozzle
import com.astraquor.game.render.VektarFleet.Ship

/** Industrial rectangular Targon fleet. +Z is bow; sizes are conceptual. */
object TargonFleet {
    private data class Spec(val name:String,val meters:Int,val length:Float,val width:Float,val height:Float,val bays:Int,val engines:Int,val decks:Int)
    private val specs=listOf(
        Spec("Штурмовик",24,3.4f,1.45f,.84f,2,2,0),
        Spec("Канонерка",42,4.4f,1.92f,1.02f,3,2,1),
        Spec("Эсминец",85,5.9f,2.18f,1.24f,4,3,1),
        Spec("Корвет",160,7.0f,2.75f,1.55f,4,2,2),
        Spec("Крейсер",340,8.8f,3.32f,1.83f,5,2,2),
        Spec("Линкор",720,10.8f,4.18f,2.25f,6,2,3)
    )
    val ships:List<Ship> by lazy{specs.mapIndexed{index,s->build(index,s)}}
    private class Mesh{
        val faces=mutableListOf<Face>()
        val nozzles=mutableListOf<Nozzle>()
        fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface,n:Vector3){
            val cross=b.cpy().sub(a).crs(c.cpy().sub(a))
            if(cross.len2()<1e-14f)return
            faces.add(if(cross.dot(n)>=0f)Face(a,b,c,s) else Face(a,c,b,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface,n:Vector3){
            tri(a,b,c,s,n);tri(a,c,d,s,n)
        }
        fun ring(x:Float,y:Float,z:Float,w:Float,h:Float):List<Vector3>{
            val a=w/2;val b=h/2;val c=min(a,b)*.32f
            return listOf(v(x-a+c,y+b,z),v(x+a-c,y+b,z),v(x+a,y+b-c,z),v(x+a,y-b+c,z),
                v(x+a-c,y-b,z),v(x-a+c,y-b,z),v(x-a,y-b+c,z),v(x-a,y+b-c,z))
        }
        /** Broad sloping shoulders and undercut belly. Upper and lower
         * facets take up most of the height, rather than a tiny edge bevel. */
        fun armorRing(x:Float,y:Float,z:Float,w:Float,h:Float):List<Vector3>{
            val a=w/2;val b=h/2
            return listOf(v(x-a*.34f,y+b,z),v(x+a*.34f,y+b,z),
                v(x+a,y+b*.14f,z),v(x+a,y-b*.08f,z),
                v(x+a*.40f,y-b,z),v(x-a*.40f,y-b,z),
                v(x-a,y-b*.08f,z),v(x-a,y+b*.14f,z))
        }
        /** Chamfered armored volume with tapered longitudinal end caps. */
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface,trim:Boolean=true,openRear:Boolean=false,sculpted:Boolean=true){
            val shoulder=if(sculpted).32f else .39f
            val zs=floatArrayOf(z-l/2,z-l*shoulder,z+l*shoulder,z+l/2)
            val rings=zs.mapIndexed{i,zz->
                val k=if(i==0||i==3) (if(sculpted).81f else .88f) else 1f
                if(sculpted)armorRing(x,y,zz,w*k,h*k) else ring(x,y,zz,w*k,h*k)
            }
            val center=v(x,y,z)
            for(i in 0..2)for(j in 0..7){
                val k=(j+1)%8
                val a=rings[i][j];val b=rings[i][k];val c=rings[i+1][k];val d=rings[i+1][j]
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(center)
                val mat=if(trim&&j%2==1) (if(sculpted)Surface.NOZZLE_RIM else Surface.EDGE) else if(trim&&j==4)Surface.SIDE_DARK else s
                quad(a,b,c,d,mat,n)
            }
            for(i in (if(openRear)listOf(3) else listOf(0,3)))for(j in 1..6)
                tri(rings[i][0],rings[i][j],rings[i][j+1],s,v(0f,0f,if(i==0)-1f else 1f))
        }
        /** Continuous closed central hull, with class-specific station
         * proportions and large bevels extending across the whole side.
         * z stations are normalized to the nominal length. */
        fun hull(w:Float,h:Float,l:Float,fore:Float,middle:Float,aft:Float,depth:Float,profile:FloatArray){
            val zs=floatArrayOf(-.36f,-.27f,-.16f,.02f,.19f,.32f,.42f)
            val widths=floatArrayOf(aft*.76f,aft*.88f,middle*.94f,middle,middle*.93f,fore*.91f,fore*.70f)
            val heights=floatArrayOf(depth*.82f,depth*.99f,depth,depth*.94f,depth*.87f,.78f,.66f)
            val rings=zs.mapIndexed{j,z->
                armorRing(0f,profile[j]*h,z*l,w*widths[j],h*heights[j])
            }
            for(j in 0 until rings.lastIndex)for(k in 0..7){
                val n=(k+1)%8
                val a=rings[j][k];val b=rings[j][n];val c=rings[j+1][n];val d=rings[j+1][k]
                val normal=a.cpy().add(b).add(c).add(d).scl(.25f)
                normal.z=0f
                val s=when(k){1,7->Surface.TARGON_ARMOR;3,5->Surface.NOZZLE_RIM;4->Surface.SIDE_DARK;else->Surface.TARGON_ARMOR}
                quad(a,b,c,d,s,normal)
            }
            for(j in listOf(0,rings.lastIndex)){
                val center=v(0f,profile[j]*h,zs[j]*l)
                for(k in 0..7)tri(center,rings[j][k],rings[j][(k+1)%8],Surface.TARGON_ARMOR,v(0f,0f,if(j==0)-1f else 1f))
            }
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            val a=v(x-w/2,y-h/2,z-l/2);val b=v(x+w/2,y-h/2,z-l/2)
            val c=v(x+w/2,y+h/2,z-l/2);val d=v(x-w/2,y+h/2,z-l/2)
            val e=v(a.x,a.y,z+l/2);val f=v(b.x,b.y,z+l/2);val g=v(c.x,c.y,z+l/2);val j=v(d.x,d.y,z+l/2)
            quad(a,b,c,d,s,v(0f,0f,-1f));quad(e,f,g,j,s,v(0f,0f,1f))
            quad(a,e,j,d,s,v(-1f,0f,0f));quad(b,f,g,c,s,v(1f,0f,0f))
            quad(d,c,g,j,s,v(0f,1f,0f));quad(a,b,f,e,s,v(0f,-1f,0f))
        }
        fun mark(x:Float,y:Float,z:Float,size:Float){
            fun at(q:VektarInsignia.Point)=v(x+q.x*size,y+.006f,z-q.y*size)
            for(t in TargonInsignia.triangles)tri(at(t.a),at(t.b),at(t.c),Surface.MARK,v(0f,1f,0f))
        }
        /** Independent octagonal armor plate on a flank. Its exposed
         * face is flat, with a thick sloped perimeter and a dark mounting
         * layer behind it. x denotes the exposed face, not the center. */
        fun flankPlate(side:Int,x:Float,y:Float,z:Float,h:Float,l:Float,depth:Float,s:Surface){
            fun outline(xx:Float,scale:Float):List<Vector3>{
                val a=h*scale/2;val b=l*scale/2
                return listOf(v(xx,y+a,z-b*.72f),v(xx,y+a,z+b*.72f),
                    v(xx,y+a*.60f,z+b),v(xx,y-a*.55f,z+b),
                    v(xx,y-a,z+b*.66f),v(xx,y-a,z-b*.66f),
                    v(xx,y-a*.55f,z-b),v(xx,y+a*.60f,z-b))
            }
            val outer=outline(x,.83f)
            val shoulder=outline(x-side*depth*.46f,1f)
            val rear=outline(x-side*depth,.90f)
            val n=v(side.toFloat(),0f,0f)
            for(j in 0..7){
                val k=(j+1)%8
                val edge=outer[j].cpy().add(outer[k]).scl(.5f).sub(x-side*depth,y,z)
                quad(outer[j],outer[k],shoulder[k],shoulder[j],if(j%2==0)Surface.NOZZLE_RIM else s,edge)
                quad(shoulder[j],shoulder[k],rear[k],rear[j],Surface.SIDE_DARK,edge)
                tri(v(x,y,z),outer[j],outer[k],s,n)
                tri(v(x-side*depth,y,z),rear[k],rear[j],Surface.SIDE_DARK,v(-side.toFloat(),0f,0f))
            }
        }
        /** Large inclined plates form the visible upper and lower hull,
         * not a vertical box covered in decorative trim. */
        fun inclinedPlate(side:Int,x:Float,y:Float,z:Float,h:Float,l:Float,depth:Float,upper:Boolean,s:Surface){
            val tilt=if(upper)-1f else 1f
            fun outline(offset:Float,scale:Float):List<Vector3>{
                val a=h*scale/2;val b=l*scale/2
                val yz=listOf(a to -b*.67f,a to b*.67f,a*.53f to b,-a*.56f to b,
                    -a to b*.76f,-a to -b*.76f,-a*.56f to -b,a*.53f to -b)
                return yz.map{(yy,zz)->v(side*(x+offset+tilt*yy*.91f),y+yy,z+zz)}
            }
            val face=outline(0f,.87f)
            val shoulder=outline(-depth*.40f,1f)
            val back=outline(-depth,.90f)
            val normal=v(side.toFloat(),-tilt*.91f,0f).nor()
            for(j in 0..7){
                val k=(j+1)%8
                val n=face[j].cpy().add(face[k]).scl(.5f).sub(side*(x-depth*.5f),y,z)
                quad(face[j],face[k],shoulder[k],shoulder[j],Surface.NOZZLE_RIM,n)
                quad(shoulder[j],shoulder[k],back[k],back[j],Surface.SIDE_DARK,n)
                tri(v(side*x,y,z),face[j],face[k],s,normal)
                tri(v(side*(x-depth),y,z),back[k],back[j],Surface.SIDE_DARK,normal.cpy().scl(-1f))
            }
            // Two mounting studs actually lie on the angled surface.
            for(k in listOf(-1,1)){
                val yy=h*.10f
                box(side*(x+tilt*yy*.91f+.009f),y+yy,z+k*l*.25f,.022f,h*.052f,l*.043f,Surface.FASTENER)
            }
        }
        /** Deep horizontal service channel separating the upper and lower armor. */
        fun sideBay(side:Int,x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,index:Int){
            val outer=abs(x)+w*.5f
            val panel=if(index%3==1||index==0&&l>.9f)Surface.TARGON_OCHRE else Surface.TARGON_ARMOR
            // Only the narrow equipment spine is vertical. Broad plates are
            // tilted inward toward the deck and toward the belly.
            block(x,y,z,w*.88f,h*.60f,l*.91f,Surface.SIDE_DARK)
            inclinedPlate(side,outer-w*.08f,y+h*.25f,z,h*.51f,l*.95f,w*.56f,true,panel)
            inclinedPlate(side,outer-w*.12f,y-h*.32f,z,h*.38f,l*.89f,w*.50f,false,Surface.TARGON_ARMOR)
            val recessX=outer-w*.19f
            box(side*recessX,y-h*.025f,z,w*.08f,h*.22f,l*.77f,Surface.DARK)
            for(k in 0..5){
                val zz=z+(k-2.5f)*l*.105f
                box(side*(recessX+w*.07f),y-h*.025f,zz,w*.065f,h*.16f,l*.029f,Surface.FASTENER)
                if(k%2==0)box(side*(recessX+w*.048f),y-h*.025f,zz+l*.038f,w*.025f,h*.10f,l*.016f,Surface.TARGON_LIGHT)
            }
            for(k in listOf(-1,1))box(side*(recessX+w*.07f),y-h*.025f+k*h*.115f,z,w*.10f,h*.035f,l*.85f,Surface.NOZZLE_RIM)
            // Low maintenance lid along the shoulder; no tall square cover.
            block(side*(outer-w*.59f),y+h*.49f,z,w*.64f,h*.10f,l*.55f,Surface.PLATE_ALT)
        }
        /** Sculpted command bridge: low armored pedestal, forward-sloping
         * panoramic glazing, faceted roof and independent side equipment. */
        fun bridge(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,heavy:Boolean,flagship:Boolean){
            fun deck(yy:Float,zz:Float,ww:Float,ll:Float):List<Vector3>{
                val a=ww/2;val b=ll/2
                return listOf(v(x-a*.69f,yy,zz+b),v(x+a*.69f,yy,zz+b),
                    v(x+a,yy,zz+b*.54f),v(x+a,yy,zz-b*.59f),
                    v(x+a*.69f,yy,zz-b),v(x-a*.69f,yy,zz-b),
                    v(x-a,yy,zz-b*.59f),v(x-a,yy,zz+b*.54f))
            }
            val foot=deck(y-h*.29f,z,w*.80f,l*.81f)
            val sill=deck(y,z,w,l)
            val brow=deck(y+h*.58f,z-l*.12f,w*.76f,l*.68f)
            val roof=deck(y+h*.76f,z-l*.13f,w*.66f,l*.58f)
            for(j in 0..7){
                val k=(j+1)%8
                val n=sill[j].cpy().add(sill[k]).scl(.5f).sub(x,y,z)
                quad(foot[j],foot[k],sill[k],sill[j],Surface.TARGON_ARMOR,n)
                quad(sill[j],sill[k],brow[k],brow[j],Surface.TARGON_ARMOR,n)
                quad(brow[j],brow[k],roof[k],roof[j],Surface.NOZZLE_RIM,n)
                tri(v(x,y+h*.76f,z-l*.13f),roof[j],roof[k],Surface.TARGON_ARMOR,v(0f,1f,0f))
                tri(v(x,y-h*.29f,z),foot[k],foot[j],Surface.DARK,v(0f,-1f,0f))
                if(j in listOf(0,1,2,6,7)){
                    // Windows follow the sloping surface instead of sitting on
                    // the front of a rectangular block.
                    val normal=sill[k].cpy().sub(sill[j]).crs(brow[j].cpy().sub(sill[j])).nor()
                    if(normal.dot(n)<0f)normal.scl(-1f)
                    fun at(u:Float,t:Float,offset:Float):Vector3{
                        val lo=sill[j].cpy().lerp(sill[k],u)
                        val hi=brow[j].cpy().lerp(brow[k],u)
                        return lo.lerp(hi,t).mulAdd(normal,offset)
                    }
                    val panes=if(j==0&&heavy)4 else if(j==0)3 else 1
                    for(i in 0 until panes){
                        val a=(i+.07f)/panes;val b=(i+.93f)/panes
                        quad(at(a,.19f,.008f),at(b,.19f,.008f),at(b,.77f,.008f),at(a,.77f,.008f),Surface.GLASS,normal)
                        quad(at(a+.025f/panes,.22f,.012f),at(b-.025f/panes,.22f,.012f),
                            at(b-.025f/panes,.29f,.012f),at(a+.025f/panes,.29f,.012f),Surface.TARGON_LIGHT,normal)
                    }
                }
            }
            for(side in listOf(-1,1)){
                block(x+side*w*.39f,y+h*.09f,z-l*.19f,w*.23f,h*.32f,l*.35f,Surface.TARGON_OCHRE)
                box(x+side*w*.39f,y+h*.27f,z-l*.19f,w*.10f,h*.035f,l*.20f,Surface.FASTENER)
            }
            if(heavy){
                block(x,y+h*.86f,z-l*.16f,w*.40f,h*.20f,l*.32f,Surface.TARGON_ARMOR)
                for(side in listOf(-1,1)){
                    block(x+side*w*.15f,y+h*(if(flagship)1.17f else 1.05f),z-l*.20f,
                        w*.048f,h*(if(flagship).42f else .23f),l*.044f,Surface.NOZZLE_RIM)
                    box(x+side*w*.15f,y+h*(if(flagship)1.39f else 1.18f),z-l*.20f,
                        w*.040f,h*.045f,l*.035f,Surface.TARGON_LIGHT)
                }
            }
        }
        /** Sculpted armored prow, with a real inset aperture and vertical
         * amber guide lamps. The broad central area stays dark and mechanical. */
        fun front(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,rows:Int,cols:Int){
            val end=z+l*.56f
            val stations=floatArrayOf(z-l*.65f,z-l*.13f,end-l*.18f,end)
            val widths=floatArrayOf(.88f,1f,.92f,.76f)
            val heights=floatArrayOf(.91f,1.05f,.96f,.81f)
            val rings=stations.mapIndexed{i,zz->armorRing(x,y,zz,w*widths[i],h*heights[i])}
            for(i in 0..2)for(j in 0..7){
                val k=(j+1)%8
                val a=rings[i][j];val b=rings[i][k];val c=rings[i+1][k];val d=rings[i+1][j]
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,y,z)
                val mat=when{j==0&&i<2->Surface.TARGON_OCHRE;j%2==1->Surface.NOZZLE_RIM;else->Surface.TARGON_ARMOR}
                quad(a,b,c,d,mat,n)
            }
            val outer=rings.last()
            val aperture=armorRing(x,y,end+l*.002f,w*.60f,h*.62f)
            val well=armorRing(x,y,end-l*.13f,w*.48f,h*.50f)
            for(j in 0..7){
                val k=(j+1)%8
                quad(outer[j],outer[k],aperture[k],aperture[j],Surface.NOZZLE_RIM,v(0f,0f,1f))
                quad(aperture[j],aperture[k],well[k],well[j],Surface.DARK,v(0f,0f,1f))
                tri(v(x,y,end-l*.13f),well[j],well[k],Surface.DARK,v(0f,0f,1f))
            }
            // Three-dimensional central grille with horizontal ribs and a
            // central sensor. Unlike the old nose it is not a grid of lamps.
            for(j in -2..2)box(x,y+j*h*.086f,end-l*.095f,w*.39f,h*.035f,l*.06f,Surface.NOZZLE_BAND)
            box(x,y,end-l*.050f,w*.07f,h*.43f,l*.07f,Surface.TARGON_ARMOR)
            for(side in listOf(-1,1)){
                val xx=x+side*w*.337f
                block(xx,y,end-l*.075f,w*.115f,h*.68f,l*.25f,Surface.TARGON_OCHRE)
                for(j in 0 until max(3,rows)){
                    val yy=y+(j-(max(3,rows)-1)/2f)*h*.47f/max(3,rows)
                    box(xx,yy,end+l*.055f,w*.052f,h*.30f/max(3,rows),l*.025f,Surface.TARGON_LIGHT)
                }
                // Lower armored jaw and upper brow form a stepped silhouette.
                block(x+side*w*.29f,y-h*.35f,z-l*.02f,w*.24f,h*.26f,l*.82f,Surface.TARGON_ARMOR)
                block(x+side*w*.25f,y+h*.45f,z-l*.08f,w*.27f,h*.13f,l*.73f,Surface.TARGON_OCHRE)
            }
            box(x,y-h*.31f,end-l*.01f,w*.29f,h*.045f,l*.025f,Surface.TARGON_LIGHT)
        }
        /** Recessed exhaust throat: only the rim and aperture are visible.
         * No nacelle geometry extends behind the main armored transom. */
        fun engine(x:Float,y:Float,rear:Float,r:Float){
            val o=ring(x,y,rear,r*2.12f,r*1.91f)
            val a=ring(x,y,rear+r*.025f,r*1.68f,r*1.50f)
            val b=ring(x,y,rear+r*.24f,r*1.13f,r*1.01f)
            val c=ring(x,y,rear+r*.28f,r*.94f,r*.84f)
            for(j in 0..7){
                val k=(j+1)%8
                quad(o[j],o[k],a[k],a[j],Surface.NOZZLE_RIM,v(0f,0f,-1f))
                quad(a[j],a[k],b[k],b[j],Surface.DARK,v(0f,0f,-1f))
                quad(b[j],b[k],c[k],c[j],Surface.TARGON_OCHRE,v(0f,0f,-1f))
                tri(v(x,y,rear+r*.28f),c[j],c[k],Surface.TARGON_ENGINE,v(0f,0f,-1f))
            }
            nozzles.add(Nozzle(x,y,rear-.008f,r*.58f))
        }
        /** Broad rectangular heavy drive, integrated in the aft transom.
         * Its deep octagonal aperture, stepped collar and internal bars are
         * actual mesh geometry rather than a painted engine decal. */
        fun heavyDrive(x:Float,y:Float,rear:Float,w:Float,h:Float){
            val rings=listOf(
                ring(x,y,rear,w,h),
                ring(x,y,rear+.025f*h,w*.84f,h*.84f),
                ring(x,y,rear+.15f*h,w*.74f,h*.74f),
                ring(x,y,rear+.24f*h,w*.66f,h*.66f))
            for(i in 0..2)for(j in 0..7){
                val k=(j+1)%8
                val mat=when(i){0->Surface.NOZZLE_RIM;1->Surface.TARGON_OCHRE;else->Surface.DARK}
                quad(rings[i][j],rings[i][k],rings[i+1][k],rings[i+1][j],mat,v(0f,0f,-1f))
            }
            val coreZ=rear+.24f*h
            for(j in 0..7)tri(v(x,y,coreZ),rings[3][j],rings[3][(j+1)%8],Surface.TARGON_ENGINE,v(0f,0f,-1f))
            // Dark separator ribs on the rear aperture, leaving broad amber bands.
            for(j in -1..1){
                box(x,y+j*h*.165f,rear+.14f*h,w*.58f,h*.028f,h*.046f,Surface.NOZZLE_BAND)
            }
            // Recessed amber guide strips along the two long aperture edges.
            for(side in listOf(-1,1)){
                for(j in -1..1)box(x+side*w*.395f,y+j*h*.20f,rear+.035f*h,
                    w*.037f,h*.12f,h*.034f,Surface.TARGON_LIGHT)
            }
            nozzles.add(Nozzle(x,y,rear-.008f,min(w*.66f,h*.66f)*.49f))
        }
        /** Closed, full-section bulkhead behind every exhaust throat.
         * The cap exactly meets the straight portion of the stern shell. */
        fun sternBulkhead(y:Float,z:Float,w:Float,h:Float){
            val perimeter=ring(0f,y,z,w,h)
            val center=v(0f,y,z)
            for(j in 0..7)tri(center,perimeter[j],perimeter[(j+1)%8],Surface.DARK,v(0f,0f,-1f))
        }
        /** Actual side-mounted radiator: closed dark backing, frame, cooling
         * fins and amber elements between fins. No protruding engine pod. */
        fun radiator(side:Int,x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,fins:Int){
            flankPlate(side,side*x,y,z,h,l,w*.52f,Surface.TARGON_ARMOR)
            val face=x+.010f
            box(side*face,y,z,w*.075f,h*.60f,l*.73f,Surface.DARK)
            for(k in 0 until fins){
                val zz=z+(k-(fins-1)/2f)*l*.63f/fins
                box(side*(face+w*.10f),y,zz,w*.13f,h*.48f,l*.27f/fins,Surface.NOZZLE_RIM)
                box(side*(face+w*.065f),y,zz+l*.29f/fins,w*.036f,h*.35f,l*.19f/fins,Surface.TARGON_LIGHT)
            }
            for(k in listOf(-1,1)){
                box(side*(face+w*.07f),y+k*h*.33f,z,w*.14f,h*.07f,l*.81f,Surface.TARGON_OCHRE)
                box(side*(face+w*.07f),y,z+k*l*.405f,w*.14f,h*.70f,l*.055f,Surface.FASTENER)
            }
        }
        /** Outer armored transom with exact cutouts for the existing collars.
         * Fill horizontal strips between polygon edges; the engine openings
         * stay empty, and all remaining space is solid opaque armor. */
        fun transom(outer:List<Vector3>,holes:List<List<Vector3>>,z:Float){
            fun span(poly:List<Vector3>,y:Float):Pair<Float,Float>{
                val xs=mutableListOf<Float>()
                for(j in poly.indices){
                    val a=poly[j];val b=poly[(j+1)%poly.size]
                    if(y<min(a.y,b.y)-1e-6f||y>max(a.y,b.y)+1e-6f)continue
                    if(abs(a.y-b.y)<1e-7f){xs.add(a.x);xs.add(b.x)}
                    else xs.add(a.x+(b.x-a.x)*((y-a.y)/(b.y-a.y)).coerceIn(0f,1f))
                }
                check(xs.isNotEmpty())
                return xs.minOrNull()!! to xs.maxOrNull()!!
            }
            val levels=(outer+holes.flatten()).map{it.y}.distinct().sorted()
            for(i in 0 until levels.lastIndex){
                val y0=levels[i];val y1=levels[i+1]
                if(y1-y0<1e-7f)continue
                val mid=(y0+y1)*.5f
                if(mid<outer.minOf{it.y}||mid>outer.maxOf{it.y})continue
                val active=holes.filter{mid>it.minOf{v->v.y}&&mid<it.maxOf{v->v.y}}.sortedBy{span(it,mid).first}
                val a=span(outer,y0);val b=span(outer,y1)
                var left0=a.first;var left1=b.first
                fun fill(right0:Float,right1:Float){
                    val r0=right0.coerceIn(left0,a.second)
                    val r1=right1.coerceIn(left1,b.second)
                    quad(v(left0,y0,z),v(r0,y0,z),v(r1,y1,z),v(left1,y1,z),
                        Surface.TARGON_ARMOR,v(0f,0f,-1f))
                }
                for(hole in active){
                    val c=span(hole,y0);val d=span(hole,y1)
                    fill(c.first,d.first)
                    left0=c.second.coerceIn(a.first,a.second)
                    left1=d.second.coerceIn(b.first,b.second)
                }
                fill(a.second,b.second)
            }
        }
        fun stern(w:Float,h:Float,l:Float,count:Int,heavy:Boolean){
            val rear=-l*.50f
            val length=l*.25f
            val cy=-h*.04f
            // The enclosing structural shell is open at the rear. A dark
            // bulkhead sits forward of the actual exhaust cores.
            block(0f,cy,rear+length/2,w,h,length,Surface.TARGON_ARMOR,openRear=true,sculpted=false)
            // The old rectangular box left open corner gaps. This full octagonal
            // cap sits behind the cores and reaches all eight walls.
            sternBulkhead(cy,rear+length*.53f,w,h)
            val r=min(w*.82f/(count*2.35f),h*.30f)
            // Close the visible rear wall AT the nozzle rims, not merely
            // deeper inside the engine bay. Match the tapered shell section.
            val panelZ=rear+.010f
            val panelScale=.88f+.12f*(.010f/(length*.11f)).coerceIn(0f,1f)
            val openings=if(heavy)listOf(-1,1).map{side->
                ring(side*w*.215f,cy,panelZ,w*.39f,h*.72f)
            }else (0 until count).map{j->
                ring((j-(count-1)/2f)*r*2.35f,cy,panelZ,r*2.12f,r*1.91f)
            }
            transom(ring(0f,cy,panelZ,w*panelScale,h*panelScale),openings,panelZ)
            // Frame around the entire engine bank. Individual rims are flush
            // with this frame, rather than mounted on the back as pods.
            for(side in listOf(-1,1)){
                box(side*w*(if(heavy).43f else .405f),cy,rear+.020f,w*(if(heavy).035f else .065f),h*.70f,.040f,Surface.TARGON_OCHRE)
                box(0f,cy+side*h*(if(heavy).415f else .385f),rear+.020f,w*.78f,h*.075f,.040f,Surface.NOZZLE_RIM)
                block(side*w*.39f,cy+h*.18f,rear+length*.47f,w*.21f,h*.65f,length*.85f,Surface.TARGON_ARMOR)
                // Aft shoulders taper into the hull with prominent facets.
                inclinedPlate(side,w*.47f,cy+h*.27f,rear+length*.52f,h*.47f,length*.87f,w*.19f,true,Surface.TARGON_ARMOR)
                inclinedPlate(side,w*.46f,cy-h*.28f,rear+length*.52f,h*.37f,length*.85f,w*.19f,false,Surface.TARGON_ARMOR)
                radiator(side,w*.51f,cy-h*.035f,rear+length*.49f,w*.12f,h*.38f,length*.68f,if(heavy)9 else 6)
            }
            if(heavy){
                for(side in listOf(-1,1))heavyDrive(side*w*.215f,cy,rear+.010f,w*.39f,h*.72f)
                box(0f,cy,rear+.025f,w*.033f,h*.75f,.05f,Surface.TARGON_ARMOR)
            }else for(j in 0 until count){
                val x=(j-(count-1)/2f)*r*2.35f
                engine(x,cy,rear+.010f,r)
            }
            // Aft deck service rails and amber cooling indicators.
            for(side in listOf(-1,1)){
                box(side*w*.27f,cy+h*.50f+.018f,rear+length*.57f,w*.12f,.037f,length*.62f,Surface.TARGON_OCHRE)
                for(j in 0..2)box(side*w*.27f,cy+h*.52f+.020f,rear+length*(.36f+j*.18f),w*.065f,.024f,length*.09f,Surface.TARGON_LIGHT)
            }
        }
        /** Visual deck hardware only; gameplay weapon modules remain separate. */
        fun mount(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,twin:Boolean){
            block(x,y,z,w,h*.26f,l,Surface.NOZZLE_BAND)
            block(x,y+h*.30f,z,w*.78f,h*.45f,l*.65f,Surface.TARGON_ARMOR)
            box(x,y+h*.42f,z,w*.60f,h*.09f,l*.41f,Surface.TARGON_OCHRE)
            val barrels=if(twin)listOf(-1,1) else listOf(0)
            for(side in barrels){
                val xx=x+side*w*.17f
                block(xx,y+h*.28f,z+l*.43f,w*.15f,h*.18f,l*.74f,Surface.NOZZLE_RIM)
                box(xx,y+h*.28f,z+l*.77f,w*.11f,h*.10f,l*.075f,Surface.DARK)
            }
            for(side in listOf(-1,1))box(x+side*w*.393f,y+h*.30f,z,.024f,h*.10f,l*.20f,Surface.TARGON_LIGHT)
        }
        fun sideMark(side:Int,x:Float,y:Float,z:Float,size:Float){
            fun at(q:VektarInsignia.Point)=v(x+side*.006f,y-q.y*size,z-side*q.x*size)
            for(t in TargonInsignia.triangles)tri(at(t.a),at(t.b),at(t.c),Surface.MARK,v(side.toFloat(),0f,0f))
        }
    }
    private fun build(i:Int,s:Spec):Ship{
        val m=Mesh();val w=s.width;val h=s.height;val l=s.length
        // Individually proportioned fore, middle and rear modules. All meet
        // a continuous spine, so silhouettes remain industrial, not modular trains.
        val fore=floatArrayOf(.70f,.76f,.78f,.89f,.85f,1.02f)[i]
        val middle=floatArrayOf(.87f,.96f,1.02f,1.10f,1.14f,1.19f)[i]
        val aft=floatArrayOf(.94f,1.00f,1.05f,1.07f,1.13f,1.14f)[i]
        val depth=floatArrayOf(.90f,1.00f,1.03f,1.12f,1.15f,1.22f)[i]
        val profile=when(i){
            0->floatArrayOf(0f,0f,.02f,.04f,.015f,-.02f,-.04f)
            1->floatArrayOf(0f,.035f,.045f,.02f,-.015f,-.04f,-.06f)
            2->floatArrayOf(.025f,.06f,.035f,0f,-.025f,-.055f,-.07f)
            3->floatArrayOf(.04f,.075f,.045f,.015f,-.025f,-.065f,-.08f)
            4->floatArrayOf(.04f,.08f,.06f,.025f,-.02f,-.06f,-.075f)
            else->floatArrayOf(.05f,.10f,.065f,.03f,-.015f,-.055f,-.07f)
        }
        m.hull(w,h,l,fore,middle,aft,depth,profile)
        m.block(0f,-h*.36f,-l*.035f,w*.49f,h*.45f*depth,l*.77f,Surface.SIDE_DARK)
        m.stern(w*aft,h*depth,l,s.engines,i>=3)
        if(i<3){
            m.front(0f,0f,l*.425f,w*fore,h*.94f,l*.14f,3,if(i==0)4 else 5)
        }else if(i<5){
            m.front(0f,0f,l*.422f,w*fore,h*1.03f,l*.145f,4,5)
            for(side in listOf(-1,1)){
                m.block(side*w*.39f,-h*.11f,l*.34f,w*.25f,h*.78f,l*.25f,Surface.TARGON_OCHRE)
                m.box(side*w*.39f,-h*.11f,l*.464f,w*.10f,h*.42f,.028f,Surface.TARGON_LIGHT)
            }
        }else{
            // Distinct twin-lobe flagship prow, deep central industrial recess.
            for(side in listOf(-1,1))m.front(side*w*.29f,0f,l*.425f,w*.43f,h*1.05f,l*.15f,5,2)
            m.block(0f,0f,l*.40f,w*.22f,h*.73f,l*.10f,Surface.DARK)
            for(j in -2..2)m.box(0f,j*h*.12f,l*.456f,w*.17f,h*.042f,.026f,Surface.NOZZLE_RIM)
        }
        val bayLength=l*.60f/s.bays
        for(side in listOf(-1,1))for(j in 0 until s.bays){
            val z=-l*.30f+(j+.5f)*bayLength
            val shoulder=if(i>=3&&(j==0||j==s.bays-2))1.14f else 1f
            val width=w*.23f*shoulder
            val height=h*depth*(if(j%3==0)1.06f else .96f)
            val taper=if(j==s.bays-1).86f else if(j==0).95f else 1f
            m.sideBay(side,side*w*middle*.36f*taper,if(j%3==0)-h*.02f else h*.03f,z,width,height,bayLength*.94f,j)
        }
        // Long armored deck strips, lower belly equipment and separate hatches.
        m.block(0f,h*.49f,-l*.045f,w*.40f,h*.23f,l*.61f,Surface.TARGON_ARMOR)
        m.block(0f,h*.60f,l*.065f,w*.31f,h*.12f,l*.31f,Surface.PLATE_ALT)
        for(side in listOf(-1,1)){
            for(j in 0 until (if(i<2)2 else 3)){
                val zz=l*.22f-j*l*.16f
                m.block(side*w*.255f,h*.58f,zz,w*.19f,h*.14f,l*.115f,if(j==0)Surface.TARGON_OCHRE else Surface.PLATE_ALT)
                m.box(side*w*.255f,h*.66f,zz,w*.12f,.024f,l*.078f,Surface.DARK)
                for(k in -1..1)m.box(side*w*.255f,h*.68f,zz+k*l*.020f,w*.09f,.020f,l*.008f,Surface.FASTENER)
            }
        }
        for(side in listOf(-1,1)){
            m.block(side*w*.20f,-h*.52f,-l*.09f,w*.18f,h*.22f,l*.44f,Surface.TARGON_ARMOR)
            for(j in 0..2)m.box(side*w*.20f,-h*.65f,-l*.23f+j*l*.13f,w*.10f,.028f,l*.060f,Surface.TARGON_LIGHT)
        }
        val bridgeZ=floatArrayOf(-.05f,-.18f,-.19f,-.16f,-.21f,-.23f)[i]*l
        val bridgeY=h*(if(i<3).65f else .76f)
        val bridgeW=w*floatArrayOf(.54f,.52f,.50f,.55f,.54f,.57f)[i]
        val bridgeH=h*floatArrayOf(.26f,.29f,.30f,.36f,.40f,.45f)[i]
        m.bridge(0f,bridgeY,bridgeZ,bridgeW,bridgeH,l*(if(i==0).19f else .17f),i>=3,i==5)
        val mounts=intArrayOf(1,1,2,2,3,3)[i]
        for(j in 0 until mounts){
            val z=l*.19f-j*l*.15f
            // Keep mounts clear of the bridge by staggering the lateral position.
            val x=if(j==0)0f else (if(j%2==0)-1f else 1f)*w*.25f
            m.mount(x,h*.70f,z,w*.28f,h*.39f,l*.105f,i>=2)
        }
        // Larger hulls display a broad white gear on ochre flank armor. Small
        // hulls retain a single top mark. Exactly one complete mark per ship.
        if(i>=3){
            val x=w*middle*.55f
            val z=l*.12f
            // Flush insignia on a thick sloped armor plate, not a rectangular
            // signboard. Match the opposite flank's geometry.
            val face=x+w*.09f
            for(side in listOf(-1,1))m.flankPlate(side,side*face,0f,z,h*.60f,l*.18f,w*.22f,Surface.TARGON_OCHRE)
            m.sideMark(1,face,0f,z,min(h*.60f,l*.18f)*.62f)
        }else{
            val plateW=w*.42f;val plateL=l*.14f
            m.box(0f,h*.575f,l*.35f,plateW,h*.07f,plateL,Surface.TARGON_OCHRE)
            m.mark(0f,h*.61f,l*.35f,min(plateW,plateL)*.83f)
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList())
    }
}
