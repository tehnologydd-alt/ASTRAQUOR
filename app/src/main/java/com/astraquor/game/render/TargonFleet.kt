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
        Spec("Корвет",160,7.0f,2.75f,1.55f,4,4,2),
        Spec("Крейсер",340,8.8f,3.32f,1.83f,5,4,2),
        Spec("Линкор",720,10.8f,4.18f,2.25f,6,6,3)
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
        fun sideBay(side:Int,x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,index:Int){
            block(x,y,z,w,h,l,Surface.TARGON_ARMOR)
            val outer=x+side*w*.5f
            box(outer+side*.018f,y+h*.03f,z,.065f,h*.46f,l*.73f,Surface.DARK)
            // Separate metal louvers in recessed dark equipment bay.
            for(k in 0..4)box(outer+side*.058f,y+h*.03f,z+(k-2)*l*.125f,.045f,h*.34f,l*.036f,Surface.FASTENER)
            box(outer+side*.020f,y-h*.31f,z,.055f,h*.09f,l*.63f,Surface.TARGON_LIGHT)
            box(x,y+h*.5f+.013f,z,w*.72f,.055f,l*.66f,if(index%2==0)Surface.TARGON_OCHRE else Surface.PLATE_ALT)
            // Service hatch with rails and paired bolts.
            box(x,y+h*.5f+.05f,z,w*.45f,.045f,l*.35f,Surface.NOZZLE_BAND)
            for(k in listOf(-1,1))box(x+k*w*.16f,y+h*.5f+.079f,z,w*.055f,.025f,l*.28f,Surface.FASTENER)
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            block(x,y,z+r*.38f,r*2.2f,r*2.0f,r*2.05f,Surface.TARGON_ARMOR)
            block(x,y,z-r*.48f,r*2.32f,r*2.12f,r*.66f,Surface.NOZZLE_RIM,openRear=true)
            val rear=z-r*.84f
            val o=ring(x,y,rear,r*2.1f,r*1.9f);val a=ring(x,y,rear,r*1.45f,r*1.32f)
            val b=ring(x,y,rear+r*.13f,r*1.08f,r*.97f)
            for(j in 0..7){
                val k=(j+1)%8
                quad(o[j],o[k],a[k],a[j],Surface.TARGON_OCHRE,v(0f,0f,-1f))
                quad(a[j],a[k],b[k],b[j],Surface.DARK,v(0f,0f,-1f))
                tri(v(x,y,rear+r*.13f),b[j],b[k],Surface.TARGON_ENGINE,v(0f,0f,-1f))
            }
            nozzles.add(Nozzle(x,y,rear-.012f,r*.67f))
        }
    }
    private fun build(i:Int,s:Spec):Ship{
        val m=Mesh();val w=s.width;val h=s.height;val l=s.length
        // Heavy spine, armored belly, separate forward armored bulkhead.
        m.block(0f,0f,0f,w*.79f,h,l*.94f,Surface.TARGON_ARMOR)
        m.block(0f,-h*.40f,-l*.04f,w*.65f,h*.43f,l*.82f,Surface.SIDE_DARK)
        m.block(0f,.015f,l*.38f,w*.89f,h*1.08f,l*.24f,Surface.TARGON_OCHRE)
        m.block(0f,.01f,l*.485f,w*.76f,h*.82f,l*.065f,Surface.TARGON_ARMOR)
        // Amber front lights recessed in a dark rectangular grille; distinct bow.
        m.box(0f,.03f,l*.521f,w*.62f,h*.52f,.035f,Surface.DARK)
        for(k in -2..2)for(row in -1..1)
            m.box(k*w*.105f,row*h*.145f+.03f,l*.546f,w*.060f,h*.078f,.018f,Surface.TARGON_LIGHT)
        val bayLength=l*.70f/s.bays
        for(side in listOf(-1,1))for(j in 0 until s.bays){
            val z=-l*.35f+(j+.5f)*bayLength
            val extension=if(i>=3&&j==s.bays-2)1.14f else 1f
            m.sideBay(side,side*w*.385f,0f,z,w*.25f*extension,h*.89f,bayLength*.91f,j)
        }
        // Main deck and separately mounted industrial equipment.
        m.block(0f,h*.53f,-l*.05f,w*.58f,h*.22f,l*.59f,Surface.PLATE_ALT)
        for(j in 0 until max(1,s.decks)){
            val z=-l*.19f+j*l*.16f
            m.block(0f,h*(.68f+j*.07f),z,w*(.48f-j*.055f),h*.26f,l*.14f,Surface.TARGON_ARMOR)
            m.box(0f,h*(.72f+j*.07f),z+l*.072f,w*.31f,h*.073f,.025f,Surface.GLASS)
            m.box(0f,h*(.72f+j*.07f),z+l*.087f,w*.24f,h*.025f,.020f,Surface.TARGON_LIGHT)
        }
        // Bow armor plate with the complete white gear, no floating logo block.
        val plateW=w*.44f;val plateL=l*.14f
        m.box(0f,h*.565f,l*.35f,plateW,h*.07f,plateL,Surface.TARGON_OCHRE)
        m.mark(0f,h*.60f,l*.35f,min(plateW,plateL)*.83f)
        if(i>=2){
            for(side in listOf(-1,1)){
                m.block(side*w*.30f,h*.55f,l*.10f,w*.17f,h*.18f,l*.30f,Surface.TARGON_ARMOR)
                m.box(side*w*.30f,h*.65f,l*.10f,w*.07f,.025f,l*.22f,Surface.TARGON_LIGHT)
            }
        }
        // Larger classes get shoulder armor, equipment rails and raised bridge.
        if(i>=3){
            for(side in listOf(-1,1)){
                m.block(side*w*.48f,-h*.12f,-l*.12f,w*.22f,h*.62f,l*.28f,Surface.TARGON_OCHRE)
                m.box(side*w*.60f,-h*.12f,-l*.12f,.028f,h*.22f,l*.18f,Surface.TARGON_LIGHT)
            }
            m.block(0f,h*.94f,-l*.25f,w*.37f,h*.28f,l*.16f,Surface.TARGON_ARMOR)
            m.box(0f,h*.97f,-l*.163f,w*.27f,h*.085f,.024f,Surface.GLASS)
        }
        if(i==5){
            m.block(0f,h*1.15f,-l*.25f,w*.25f,h*.22f,l*.12f,Surface.PLATE)
            for(side in listOf(-1,1))m.box(side*w*.075f,h*1.34f,-l*.25f,w*.025f,h*.23f,w*.025f,Surface.EDGE)
        }
        val r=min(w/(s.engines*2.48f),h*.35f)
        for(j in 0 until s.engines){
            val x=(j-(s.engines-1)/2f)*r*2.45f
            m.engine(x,-h*.05f,-l*.54f,r)
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.meters,m.faces.toList(),radius,m.nozzles.toList())
    }
}
