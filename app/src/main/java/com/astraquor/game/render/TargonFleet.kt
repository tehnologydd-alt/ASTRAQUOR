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
        /** Chamfered rectangular section with tapered longitudinal end caps. */
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface,trim:Boolean=true,openRear:Boolean=false){
            val zs=floatArrayOf(z-l/2,z-l*.39f,z+l*.39f,z+l/2)
            val rings=zs.mapIndexed{i,zz->val k=if(i==0||i==3).88f else 1f;ring(x,y,zz,w*k,h*k)}
            val center=v(x,y,z)
            for(i in 0..2)for(j in 0..7){
                val k=(j+1)%8
                val a=rings[i][j];val b=rings[i][k];val c=rings[i+1][k];val d=rings[i+1][j]
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(center)
                val mat=if(trim&&j%2==1)Surface.EDGE else if(trim&&j==4)Surface.SIDE_DARK else s
                quad(a,b,c,d,mat,n)
            }
            for(i in (if(openRear)listOf(3) else listOf(0,3)))for(j in 1..6)
                tri(rings[i][0],rings[i][j],rings[i][j+1],s,v(0f,0f,if(i==0)-1f else 1f))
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
        /** Low, wide armor cassette with separate inset equipment faces. */
        fun sideBay(side:Int,x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,index:Int){
            block(x,y,z,w,h,l,Surface.TARGON_ARMOR)
            val outer=x+side*w*.5f
            val panel=if(index%3==1||index==0&&l>.9f)Surface.TARGON_OCHRE else Surface.TARGON_ARMOR
            // Large armor shoulders; the technical recess occupies only the lower half.
            block(x+side*w*.13f,y+h*.25f,z,w*.90f,h*.49f,l*.91f,panel)
            val recessX=outer+side*.012f
            box(recessX,y-h*.19f,z,.035f,h*.34f,l*.69f,Surface.DARK)
            for(k in 0..4)box(recessX+side*.023f,y-h*.19f,z+(k-2)*l*.106f,.027f,h*.24f,l*.023f,Surface.FASTENER)
            for(k in listOf(-1,1)){
                box(recessX+side*.032f,y-h*.19f+k*h*.17f,z,.042f,h*.055f,l*.79f,Surface.NOZZLE_RIM)
                box(recessX+side*.033f,y+h*.29f,z+k*l*.29f,.034f,h*.061f,l*.042f,Surface.FASTENER)
            }
            for(k in 0..2)box(recessX+side*.023f,y-h*.40f,z+(k-1)*l*.20f,.024f,h*.055f,l*.14f,Surface.TARGON_LIGHT)
            // Stepped protective shoulder with separate cap, fasteners and a
            // lower armored skirt instead of an uninterrupted flat side.
            block(x+side*w*.15f,y-h*.43f,z,w*.83f,h*.22f,l*.88f,Surface.TARGON_ARMOR)
            block(x,y+h*.51f,z,w*.72f,.16f*h,l*.66f,panel)
            for(k in listOf(-1,1)){
                box(outer+side*.05f,y+h*.11f,z+k*l*.34f,.036f,h*.28f,l*.045f,Surface.NOZZLE_RIM)
                box(outer+side*.053f,y+h*.18f,z+k*l*.23f,.022f,h*.028f,l*.062f,Surface.TARGON_LIGHT)
            }
            box(x,y+h*.58f,z,w*.45f,.035f*h,l*.36f,Surface.NOZZLE_BAND)
            for(k in listOf(-1,1))box(x+k*w*.16f,y+h*.605f,z,w*.055f,.028f*h,l*.28f,Surface.FASTENER)
        }
        /** Sculpted armored prow, with a real inset aperture and vertical
         * amber guide lamps. The broad central area stays dark and mechanical. */
        fun front(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,rows:Int,cols:Int){
            val end=z+l*.56f
            val stations=floatArrayOf(z-l*.65f,z-l*.13f,end-l*.18f,end)
            val widths=floatArrayOf(.88f,1f,.92f,.76f)
            val heights=floatArrayOf(.91f,1.05f,.96f,.81f)
            val rings=stations.mapIndexed{i,zz->ring(x,y,zz,w*widths[i],h*heights[i])}
            for(i in 0..2)for(j in 0..7){
                val k=(j+1)%8
                val a=rings[i][j];val b=rings[i][k];val c=rings[i+1][k];val d=rings[i+1][j]
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,y,z)
                val mat=when{j==0&&i<2->Surface.TARGON_OCHRE;j%2==1->Surface.NOZZLE_RIM;else->Surface.TARGON_ARMOR}
                quad(a,b,c,d,mat,n)
            }
            val outer=rings.last()
            val aperture=ring(x,y,end+l*.002f,w*.60f,h*.62f)
            val well=ring(x,y,end-l*.13f,w*.48f,h*.50f)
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
        fun stern(w:Float,h:Float,l:Float,count:Int,heavy:Boolean){
            val rear=-l*.50f
            val length=l*.25f
            val cy=-h*.04f
            // The enclosing structural shell is open at the rear. A dark
            // bulkhead sits forward of the actual exhaust cores.
            block(0f,cy,rear+length/2,w,h,length,Surface.TARGON_ARMOR,openRear=true)
            box(0f,cy,rear+l*.085f,w*.85f,h*.83f,.025f,Surface.DARK)
            val r=min(w*.82f/(count*2.35f),h*.30f)
            // Frame around the entire engine bank. Individual rims are flush
            // with this frame, rather than mounted on the back as pods.
            for(side in listOf(-1,1)){
                box(side*w*(if(heavy).43f else .405f),cy,rear+.020f,w*(if(heavy).035f else .065f),h*.70f,.040f,Surface.TARGON_OCHRE)
                box(0f,cy+side*h*(if(heavy).415f else .385f),rear+.020f,w*.78f,h*.075f,.040f,Surface.NOZZLE_RIM)
                block(side*w*.39f,cy+h*.18f,rear+length*.47f,w*.21f,h*.65f,length*.85f,Surface.TARGON_ARMOR)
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
        m.block(0f,0f,l*.055f,w*.72f,h*.87f,l*.81f,Surface.TARGON_ARMOR)
        m.block(0f,-h*.40f,-l*.035f,w*.73f,h*.46f*depth,l*.79f,Surface.SIDE_DARK)
        m.block(0f,0f,l*.275f,w*fore,h*.89f,l*.30f,Surface.TARGON_ARMOR)
        m.block(0f,0f,-l*.07f,w*middle*.85f,h*depth,l*.41f,Surface.TARGON_ARMOR)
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
            val width=w*.24f*shoulder
            val height=h*depth*(if(j%3==0).94f else .85f)
            m.sideBay(side,side*w*middle*.40f,if(j%3==0)-h*.02f else h*.03f,z,width,height,bayLength*.92f,j)
        }
        // Long armored deck strips, lower belly equipment and separate hatches.
        m.block(0f,h*.50f,-l*.045f,w*.60f,h*.20f,l*.62f,Surface.TARGON_ARMOR)
        for(side in listOf(-1,1)){
            for(j in 0 until (if(i<2)2 else 3)){
                val zz=l*.22f-j*l*.16f
                m.block(side*w*.255f,h*.58f,zz,w*.19f,h*.14f,l*.115f,if(j==0)Surface.TARGON_OCHRE else Surface.PLATE_ALT)
                m.box(side*w*.255f,h*.66f,zz,w*.12f,.024f,l*.078f,Surface.DARK)
                for(k in -1..1)m.box(side*w*.255f,h*.68f,zz+k*l*.020f,w*.09f,.020f,l*.008f,Surface.FASTENER)
            }
        }
        for(side in listOf(-1,1)){
            m.block(side*w*.29f,-h*.54f,-l*.09f,w*.21f,h*.26f,l*.46f,Surface.TARGON_ARMOR)
            for(j in 0..2)m.box(side*w*.29f,-h*.69f,-l*.23f+j*l*.13f,w*.13f,.028f,l*.060f,Surface.TARGON_LIGHT)
        }
        val bridgeZ=if(i==0)-l*.05f else -l*.22f
        val bridgeY=h*(if(i<3).67f else .78f)
        m.block(0f,bridgeY,bridgeZ,w*(if(i==0).47f else .43f),h*.29f,l*.16f,Surface.TARGON_ARMOR)
        m.box(0f,bridgeY+h*.026f,bridgeZ+l*.083f,w*.27f,h*.085f,.025f,Surface.GLASS)
        m.box(0f,bridgeY+h*.015f,bridgeZ+l*.099f,w*.23f,h*.028f,.020f,Surface.TARGON_LIGHT)
        if(i>=3){
            m.block(0f,h*.96f,bridgeZ,w*.34f,h*.25f,l*.11f,Surface.TARGON_ARMOR)
            m.box(0f,h*.98f,bridgeZ+l*.058f,w*.23f,h*.066f,.025f,Surface.GLASS)
        }
        if(i==5){
            m.block(0f,h*1.12f,bridgeZ,w*.25f,h*.18f,l*.085f,Surface.PLATE_ALT)
            for(side in listOf(-1,1))m.box(side*w*.076f,h*1.24f,bridgeZ,w*.026f,h*.17f,w*.026f,Surface.EDGE)
        }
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
            m.box(x,0f,z,w*.13f,h*.60f,l*.18f,Surface.TARGON_OCHRE)
            m.sideMark(1,x+w*.065f,0f,z,min(h*.60f,l*.18f)*.72f)
            m.block(-x,0f,z,w*.13f,h*.60f,l*.18f,Surface.TARGON_OCHRE)
        }else{
            val plateW=w*.42f;val plateL=l*.14f
            m.box(0f,h*.575f,l*.35f,plateW,h*.07f,plateL,Surface.TARGON_OCHRE)
            m.mark(0f,h*.61f,l*.35f,min(plateW,plateL)*.83f)
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList())
    }
}
