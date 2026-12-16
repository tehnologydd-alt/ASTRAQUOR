package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Nozzle
import com.astraquor.game.render.VektarFleet.Ship
import com.astraquor.game.render.VektarFleet.Surface
import kotlin.math.*

/** Civilian fleet uses the same immutable meshes for the catalog and GL flight trial.
 * +Z bow. Dimensions in catalogue meters are independent of display geometry. */
object CivilianFleet{
    val roles=listOf("Шаттл","Транспорт","Грузовоз","Лайнер")
    val descriptions=listOf("Малый курьерский и пассажирский корабль.",
        "Средний транспорт со сменными грузовыми модулями.",
        "Тяжёлый грузовоз для больших партий ресурсов.",
        "Межзвёздный пассажирский лайнер с несколькими палубами.")
    private val lengths=listOf(listOf(38,125,340,680),listOf(42,140,380,740),
        listOf(48,155,440,820),listOf(35,110,310,650))
    private val names=listOf("Вектар","Сиран","Таргон","Элиор")
    private val fleet by lazy{(0..3).map{r->(0..3).map{c->build(r,c)}}}
    fun ships(faction:Int):List<Ship> = fleet[faction.coerceIn(0,3)]
    private data class Palette(val body:Surface,val plate:Surface,val trim:Surface,val dark:Surface,
        val glass:Surface,val light:Surface,val engine:Surface)
    private val palettes=listOf(
        Palette(Surface.CIV_VEKTAR,Surface.CIV_SILVER,Surface.CIV_RED,Surface.CIV_DARK,Surface.CIV_GLASS,Surface.LIGHT,Surface.ENGINE),
        Palette(Surface.CIV_SIRAN,Surface.CIV_SILVER,Surface.CIV_BLUE,Surface.CIV_DARK,Surface.CIV_GLASS,Surface.SIRAN_LIGHT,Surface.SIRAN_ENGINE),
        Palette(Surface.CIV_TARGON,Surface.CIV_SILVER,Surface.CIV_OCHRE,Surface.CIV_DARK,Surface.CIV_GLASS,Surface.TARGON_LIGHT,Surface.TARGON_ENGINE),
        Palette(Surface.CIV_ELIOR,Surface.CIV_LILAC,Surface.CIV_VIOLET,Surface.CIV_DARK,Surface.CIV_VIOLET_GLASS,Surface.ELIOR_LIGHT,Surface.ELIOR_ENGINE))
    private data class Section(val z:Float,val w:Float,val h:Float,val y:Float=0f)
    private class Mesh(val p:Palette,val race:Int){
        val faces=mutableListOf<Face>()
        val nozzles=mutableListOf<Nozzle>()
        fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface,n:Vector3){
            val cross=b.cpy().sub(a).crs(c.cpy().sub(a))
            if(cross.len2()<1e-12f)return
            faces.add(if(cross.dot(n)>=0f)Face(a,b,c,s) else Face(a,c,b,s))
        }
        fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,s:Surface,n:Vector3){
            tri(a,b,c,s,n);tri(a,c,d,s,n)
        }
        // Rounded sections and monotone cubic lofts: preserve the faction silhouette,
        // avoid stair-step transitions, and avoid overshoot between hull stations.
        private fun interpolate(ss:List<Section>,steps:Int):List<Section>{
            fun value(k:Int,s:Section)=when(k){0->s.w;1->s.h;else->s.y}
            fun slope(i:Int,k:Int):Float{
                fun segment(j:Int)=(value(k,ss[j+1])-value(k,ss[j]))/(ss[j+1].z-ss[j].z)
                if(i==0)return segment(0)
                if(i==ss.lastIndex)return segment(i-1)
                val a=segment(i-1);val b=segment(i)
                return if(a*b<=0f)0f else 2f*a*b/(a+b)
            }
            return buildList{
                for(i in 0 until ss.lastIndex){
                    val a=ss[i];val b=ss[i+1];val dz=b.z-a.z
                    for(j in 0 until steps){
                        val t=j.toFloat()/steps;val t2=t*t;val t3=t2*t
                        fun q(k:Int)=(2*t3-3*t2+1)*value(k,a)+(t3-2*t2+t)*dz*slope(i,k)+
                            (-2*t3+3*t2)*value(k,b)+(t3-t2)*dz*slope(i+1,k)
                        add(Section(a.z+dz*t,q(0).coerceAtLeast(.002f),q(1).coerceAtLeast(.002f),q(2)))
                    }
                }
                add(ss.last())
            }
        }
        fun loft(x:Float,ss:List<Section>,s:Surface,round:Boolean=false,panels:Boolean=true){
            val count=if(round)32 else 16
            val slices=if(round&&ss.size in 3..8)interpolate(ss,4) else ss
            val power=if(round)1f else if(race==2).48f else .72f
            fun axis(a:Float)=sign(a)*abs(a).pow(power)
            fun point(a:Section,i:Int):Vector3{
                val angle=2f*PI.toFloat()*(i%count)/count+if(round)0f else PI.toFloat()/count
                return v(x+a.w*axis(cos(angle)),a.y+a.h*axis(sin(angle)),a.z)
            }
            for(j in 0 until slices.lastIndex)for(i in 0 until count){
                val a=point(slices[j],i);val b=point(slices[j],i+1);val c=point(slices[j+1],i+1);val d=point(slices[j+1],i)
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,(slices[j].y+slices[j+1].y)*.5f,(slices[j].z+slices[j+1].z)*.5f)
                // Continuous main material, one long underside band instead of alternating faces.
                val mat=if(panels&&i in (count*5/8)..(count*7/8))p.dark else s
                quad(a,b,c,d,mat,n)
            }
            for(j in listOf(0,slices.lastIndex)){
                val a=slices[j]
                for(i in 0 until count)tri(v(x,a.y,a.z),point(a,i),point(a,i+1),s,v(0f,0f,if(j==0)-1f else 1f))
            }
        }
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,listOf(Section(z-l/2,w*.70f,h*.70f,y),Section(z-l*.44f,w*.92f,h*.92f,y),
                Section(z-l*.33f,w,h,y),Section(z+l*.33f,w,h,y),
                Section(z+l*.44f,w*.92f,h*.92f,y),Section(z+l/2,w*.70f,h*.70f,y)),s,false,false)
        }
        fun pod(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,(0..16).map{i->
                val t=i*PI.toFloat()/16;val k=sin(t).coerceAtLeast(.035f)
                Section(z-l*cos(t)/2,w*k,h*k,y)
            },s,true,false)
        }
        // Intersect a ray along the requested axis with the actual mesh.
        // Decorations are generated on the outer skin, never at fixed arbitrary heights.
        private fun surfaceAt(u:Float,z:Float,top:Boolean,side:Int=1,from:List<Face> = faces):Float?{
            var hit:Float?=null
            for(f in from){
                fun a(v:Vector3)=if(top)v.x else v.y
                fun b(v:Vector3)=if(top)v.y else v.x
                val ax=a(f.a);val az=f.a.z
                val bx=a(f.b)-ax;val bz=f.b.z-az
                val cx=a(f.c)-ax;val cz=f.c.z-az
                val det=bx*cz-bz*cx
                if(abs(det)<1e-9f)continue
                val q=((u-ax)*cz-(z-az)*cx)/det
                val r=(bx*(z-az)-bz*(u-ax))/det
                if(q<-.0001f||r<-.0001f||q+r>1.0001f)continue
                val h=b(f.a)+q*(b(f.b)-b(f.a))+r*(b(f.c)-b(f.a))
                val prev=hit
                if(prev==null||h*side>prev*side)hit=h
            }
            return hit
        }
        fun skinStrip(y:Float,z:Float,l:Float,side:Int,color:Surface,width:Float=.035f){
            val original=faces.toList()
            for(i in 0..11){
                val z0=z-l/2+l*i/12;val z1=z-l/2+l*(i+1)/12
                val y0=y-width;val y1=y+width
                val a=surfaceAt(y0,z0,false,side,original)?:continue
                val b=surfaceAt(y1,z0,false,side,original)?:continue
                val c=surfaceAt(y1,z1,false,side,original)?:continue
                val d=surfaceAt(y0,z1,false,side,original)?:continue
                val off=side*.006f
                quad(v(a+off,y0,z0),v(b+off,y1,z0),v(c+off,y1,z1),v(d+off,y0,z1),color,v(side.toFloat(),0f,0f))
            }
        }
        fun ring(z:Float,r:Float,tube:Float,s:Surface){
            fun at(i:Int,j:Int):Vector3{
                val a=2f*PI.toFloat()*i/40;val b=2f*PI.toFloat()*j/8
                val rr=r+tube*cos(b)
                return v(rr*cos(a),rr*sin(a),z+tube*sin(b))
            }
            for(i in 0 until 40)for(j in 0 until 8){
                val a=at(i,j);val b=at(i+1,j);val c=at(i+1,j+1);val d=at(i,j+1)
                val mid=(i+.5f)*2f*PI.toFloat()/40
                val k=(j+.5f)*2f*PI.toFloat()/8
                val n=v(cos(mid)*cos(k),sin(mid)*cos(k),sin(k))
                val mat=if(i%10 in 0..1&&j in 1..3)p.light else if(j==2||j==6)p.plate else s
                quad(a,b,c,d,mat,n)
            }
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            loft(x,listOf(Section(z-.48f,r*.92f,r*.92f,y),Section(z-.30f,r*1.14f,r*1.14f,y),
                Section(z+.53f,r,r,y)),p.body,true,false)
            loft(x,listOf(Section(z-.53f,r*.98f,r*.98f,y),Section(z-.45f,r*1.06f,r*1.06f,y)),p.plate,true,false)
            loft(x,listOf(Section(z-.55f,r*.70f,r*.70f,y),Section(z-.54f,r*.70f,r*.70f,y)),p.engine,true,false)
            nozzles.add(Nozzle(x,y,z-.56f,r*.70f))
        }
        fun cargo(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,round:Boolean=false){
            if(round)pod(x,y,z,w,h,l,p.plate) else block(x,y,z,w,h,l,p.body)
            if(!round){
                for(k in listOf(-.39f,.39f))block(x,y,z+l*k,w*1.05f,h*1.04f,.12f,p.trim)
                for(side in listOf(-1,1)){
                    block(x+side*w*.98f,y,z,.045f,h*.54f,l*.60f,p.dark)
                    for(j in 0..2)block(x+side*w*1.02f,y,z+l*(-.23f+j*.23f),.035f,h*.48f,.055f,p.plate)
                }
            }else for(k in listOf(-.30f,.30f))loft(x,listOf(Section(z+l*k-.04f,w*.84f,h*.84f,y),Section(z+l*k+.04f,w*.84f,h*.84f,y)),p.trim,true,false)
            block(x,y+h*.94f,z,w*.26f,.035f,l*.22f,p.light)
        }
        fun windows(x:Float,y:Float,z:Float,halfLength:Float,count:Int,side:Int){
            // The legacy nominal x is intentionally not used for attachment.
            val original=faces.toList()
            for(i in 0 until count){
                val zz=z-halfLength+2f*halfLength*(i+.5f)/count
                val dz=min(.09f,halfLength/count*.58f)
                val y0=y-.040f;val y1=y+.040f
                val a=surfaceAt(y0,zz-dz,false,side,original)?:continue
                val b=surfaceAt(y1,zz-dz,false,side,original)?:continue
                val c=surfaceAt(y1,zz+dz,false,side,original)?:continue
                val d=surfaceAt(y0,zz+dz,false,side,original)?:continue
                val off=side*.008f
                quad(v(a+off,y0,zz-dz),v(b+off,y1,zz-dz),v(c+off,y1,zz+dz),v(d+off,y0,zz+dz),
                    Surface.ARKON_AMBER,v(side.toFloat(),0f,0f))
            }
        }
        fun docking(x:Float,z:Float){
            val top=surfaceAt(x,z,true)?:return
            val y=top-.025f
            // The mounting foot overlaps the actual hull. The cover overlaps the foot.
            block(x,y,z,.23f,.10f,.32f,p.dark)
            block(x,y+.080f,z,.20f,.035f,.26f,p.trim)
            block(x,y+.110f,z,.13f,.018f,.18f,p.dark)
            for(side in listOf(-1,1))block(x+side*.16f,y+.115f,z,.023f,.014f,.075f,p.light)
        }
        fun ringSupports(z:Float,r:Float,hullW:Float){
            val mid=(r+hullW*.60f)*.5f
            val span=(r-hullW*.60f)*.5f+.15f
            for(side in listOf(-1,1)){
                block(side*mid,0f,z,span,.10f,.30f,p.dark)
                block(side*mid,.075f,z,span*.75f,.055f,.22f,p.plate)
            }
        }
        fun wing(side:Int,z:Float,w:Float,l:Float){
            val outline=listOf(v(side*.30f,.02f,z+l*.64f),v(side*w*.67f,-.015f,z-l*.08f),
                v(side*w,-.08f,z-l*.48f),v(side*w*.91f,-.08f,z-l*.62f),
                v(side*w*.73f,-.02f,z-l*.68f),v(side*.35f,.03f,z-l*.34f))
            val center=v(side*w*.48f,.10f,z-l*.22f)
            val bottom=center.cpy().add(0f,-.21f,0f)
            for(i in outline.indices){
                val a=outline[i];val b=outline[(i+1)%outline.size]
                tri(center,a,b,if(i in 1..3)p.trim else p.plate,v(0f,1f,0f))
                tri(bottom,b,a,p.dark,v(0f,-1f,0f))
            }
        }
    }
    private fun build(r:Int,c:Int):Ship{
        val p=palettes[r];val m=Mesh(p,r)
        val l=floatArrayOf(3.8f,5.8f,8.0f,10.5f)[c]
        val w=floatArrayOf(.82f,1.12f,1.53f,1.85f)[c]
        val h=floatArrayOf(.48f,.63f,.77f,.92f)[c]
        fun sec(z:Float,x:Float,y:Float,offset:Float=0f)=Section(z*l,x*w,y*h,offset)
        val round=r==1||r==3
        val body=when(r){
            0->listOf(sec(-.47f,.73f,.80f),sec(-.32f,1f,1f),sec(.05f,.89f,.83f),sec(.31f,.44f,.60f),sec(.50f,.12f,.26f))
            1->listOf(sec(-.48f,.52f,.74f),sec(-.34f,.78f,.9f),sec(.02f,.80f,.85f),sec(.29f,.90f,.96f),sec(.43f,.63f,.70f),sec(.50f,.15f,.22f))
            2->listOf(sec(-.48f,.84f,.80f),sec(-.38f,1f,1f),sec(.29f,1f,1f),sec(.44f,.85f,.80f),sec(.50f,.65f,.62f))
            else->listOf(sec(-.48f,.25f,.48f),sec(-.40f,.71f,.76f),sec(-.24f,1f,1f),sec(0f,.95f,.88f),sec(.24f,.78f,.72f),sec(.42f,.39f,.50f),sec(.50f,.10f,.18f))
        }
        m.loft(0f,body,p.body,round)
        // Lower structural spine provides a continuous attachment for equipment.
        m.loft(0f,listOf(sec(-.46f,.42f,.22f,-h*.55f),sec(-.32f,.64f,.35f,-h*.60f),
            sec(.12f,.50f,.28f,-h*.55f),sec(.34f,.20f,.12f,-h*.31f)),p.dark,round,false)
        // Pilot cabin and visible front glazing; not a gun mount.
        if(round){
            m.pod(0f,h*.49f,l*.295f,w*.62f,h*.46f,l*.33f,p.plate)
            m.pod(0f,h*.62f,l*.33f,w*.46f,h*.33f,l*.24f,p.glass)
        }else{
            m.loft(0f,listOf(sec(.15f,.50f,.22f,h*.73f),sec(.25f,.60f,.40f,h*.78f),
                sec(.41f,.41f,.22f,h*.49f)),p.plate,false,false)
            m.loft(0f,listOf(sec(.24f,.48f,.16f,h*1.02f),sec(.30f,.47f,.21f,h*.94f),sec(.42f,.29f,.10f,h*.61f)),p.glass,false,false)
        }
        when(r){
            0->{
                for(side in listOf(-1,1)){
                    m.wing(side,-l*.16f,w*1.65f,l*.57f)
                    m.engine(side*w*.56f,-h*.06f,-l*.42f,.24f+c*.045f)
                    m.block(side*w*.78f,h*.36f,-l*.32f,.17f,h*.19f,l*.23f,p.trim)
                    m.block(side*w*.56f,-h*.47f,l*.03f,.045f,.045f,.30f,p.light)
                }
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.67f,h*.45f,-l*.30f+j*l*.52f/(c+1),w*.39f,h*.42f,l*.44f/(c+1))
                }
                if(c==3)for(deck in 0..2){
                    val k=1f-deck*.21f;val yy=h*(.79f+deck*.32f)
                    m.loft(0f,listOf(Section(-l*.39f,w*.62f*k,h*.20f,yy),Section(-l*.27f,w*.79f*k,h*.25f,yy),Section(l*.12f,w*.64f*k,h*.25f,yy),Section(l*.26f,w*.22f*k,h*.15f,yy)),p.plate)
                    for(side in listOf(-1,1))m.windows(w*.63f*k,yy,-l*.07f,l*.18f,12,side)
                }
            }
            1->{
                if(c==0){m.ringSupports(-l*.12f,w*.95f,w);m.ring(-l*.12f,w*.95f,.14f,p.body)}
                else{
                    m.ringSupports(l*.12f,w*1.19f,w)
                    m.ring(l*.12f,w*1.19f,.14f+c*.035f,p.body)
                    if(c>=2){m.ringSupports(-l*.32f,w*1.19f,w);m.ring(-l*.32f,w*1.19f,.14f+c*.035f,p.body)}
                    if(c<3)for(j in 0 until c)for(side in listOf(-1,1)){
                        m.cargo(side*w*.73f,0f,-l*.16f+j*l*.23f,w*.36f,h*.65f,l*.19f,true)
                    }
                    if(c==3){
                        for(deck in 0..1)for(side in listOf(-1,1)){
                            m.pod(side*w*.54f,h*(.10f+deck*.50f),0f,w*.42f,h*.38f,l*.68f,p.plate)
                            m.windows(w*.94f,h*(.12f+deck*.50f),0f,l*.26f,14,side)
                        }
                    }
                }
                for(side in listOf(-1,1)){
                    m.engine(side*w*.48f,-h*.16f,-l*.39f,.22f+c*.055f)
                    m.block(side*w*.57f,-h*.38f,-l*.10f,.08f,.055f,l*.40f,p.light)
                }
            }
            2->{
                for(side in listOf(-1,1)){
                    m.block(side*w*.78f,-h*.67f,-l*.04f,.23f,h*.20f,l*.86f,p.trim)
                    m.engine(side*w*.52f,-h*.08f,-l*.43f,.26f+c*.055f)
                    m.block(side*w*.75f,h*.55f,-l*.33f,.14f,h*.13f,.42f,p.trim)
                }
                if(c==0)m.block(0f,h*.79f,-l*.17f,w*.52f,h*.25f,l*.35f,p.trim)
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.80f,h*.11f,-l*.28f+j*l*.60f/(c+1),w*.46f,h*.72f,l*.53f/(c+1))
                }
                if(c==3)for(deck in 0..2){
                    val yy=h*(.79f+deck*.33f);val k=1f-deck*.17f
                    m.block(0f,yy,-l*.08f,w*.90f*k,h*.23f,l*.70f*k,p.body)
                    for(side in listOf(-1,1)){
                        m.windows(w*.88f*k,yy,-l*.08f,l*.28f*k,16-deck*3,side)
                        m.block(side*w*.77f*k,yy+h*.22f,-l*.08f,.09f,.05f,l*.65f*k,p.trim)
                    }
                }
            }
            else->{
                for(side in listOf(-1,1)){
                    val x=side*w*.72f
                    m.loft(x,listOf(Section(-l*.46f,w*.20f,h*.24f,-h*.10f),Section(-l*.31f,w*.43f,h*.38f,-h*.10f),
                        Section(-l*.05f,w*.39f,h*.33f,-h*.06f),Section(l*.25f,w*.16f,h*.15f,0f)),p.plate,true,false)
                    m.engine(side*w*.68f,-h*.10f,-l*.41f,.23f+c*.05f)
                    m.skinStrip(-h*.08f,-l*.12f,l*.34f,side,p.light,.028f)
                }
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.68f,h*.32f,-l*.27f+j*l*.53f/(c+1),w*.32f,h*.44f,l*.43f/(c+1),true)
                }
                if(c==3)for(deck in 0..2){
                    val yy=h*(.62f+deck*.28f);val k=1f-deck*.24f
                    m.pod(0f,yy,-l*.04f,w*.88f*k,h*.35f,l*.76f*k,p.plate)
                    for(side in listOf(-1,1))m.windows(w*.82f*k,yy,-l*.04f,l*.22f*k,13-deck*2,side)
                }
            }
        }
        // Faction stripes follow the skin rather than floating beside it.
        for(side in listOf(-1,1)){
            m.skinStrip(h*.05f,l*.06f,l*.47f,side,p.trim,.045f)
            if(r!=3)m.skinStrip(-h*.30f,l*.09f,l*.25f,side,p.light,.022f)
        }
        m.docking(0f,-l*.20f)
        if(c<3)for(side in listOf(-1,1))m.windows(w*.48f,h*.36f,l*.28f,l*.07f,3,side)
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(names[r]+" · T"+(c+1)+" "+roles[c],lengths[r][c],m.faces.toList(),radius,m.nozzles.toList())
    }
}
