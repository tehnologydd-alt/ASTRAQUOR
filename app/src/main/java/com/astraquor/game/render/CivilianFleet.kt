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
    const val MINER_T2=4
    const val MINER_T3=5
    const val COUNT=6
    fun isMiner(index:Int)=index==MINER_T2||index==MINER_T3
    fun tier(index:Int)=when(index){MINER_T2->2;MINER_T3->3;else->index+1}
    val roles=listOf("Шаттл","Транспорт","Грузовоз","Лайнер","Добытчик","Тяжёлый добытчик")
    fun label(index:Int)="T"+tier(index)+" "+roles[index]
    val descriptions=listOf("Малый курьерский и пассажирский корабль.",
        "Средний транспорт со сменными грузовыми модулями.",
        "Тяжёлый грузовоз для больших партий ресурсов.",
        "Межзвёздный пассажирский лайнер с несколькими палубами.",
        "Средний добывающий корабль с двумя промышленными лазерами и рудным трюмом.",
        "Тяжёлый добывающий носитель: открытый подкорпусный ангар для четырёх промышленных дронов и усиленные рудные бункеры.")
    private val lengths=listOf(listOf(38,125,340,680),listOf(42,140,380,740),
        listOf(48,155,440,820),listOf(35,110,310,650))
    private val names=listOf("Вектар","Сиран","Таргон","Элиор")
    private val fleet by lazy{(0..3).map{r->(0 until COUNT).map{c->if(isMiner(c))buildMiner(r,c) else build(r,c)}}}
    fun ships(faction:Int):List<Ship> = fleet[faction.coerceIn(0,3)]
    private data class Palette(val body:Surface,val plate:Surface,val trim:Surface,val dark:Surface,
        val glass:Surface,val light:Surface,val engine:Surface)
    private val palettes=listOf(
        Palette(Surface.CV_HULL,Surface.CV_PLATE,Surface.CV_RED,Surface.CV_DARK,Surface.GLASS,Surface.LIGHT,Surface.ENGINE),
        Palette(Surface.CS_HULL,Surface.CS_PLATE,Surface.CS_TRIM,Surface.CS_DARK,Surface.GLASS,Surface.SIRAN_LIGHT,Surface.SIRAN_ENGINE),
        Palette(Surface.CT_HULL,Surface.CT_PLATE,Surface.CT_OCHRE,Surface.CT_DARK,Surface.GLASS,Surface.TARGON_LIGHT,Surface.TARGON_ENGINE),
        Palette(Surface.CE_HULL,Surface.CE_PLATE,Surface.CE_TRIM,Surface.CE_DARK,Surface.ELIOR_GLASS,Surface.ELIOR_LIGHT,Surface.ELIOR_ENGINE))
    private data class Section(val z:Float,val w:Float,val h:Float,val y:Float=0f)
    /** Glazing is a material region of the bow shell, not a separate raised pod. */
    private data class Canopy(val start:Float,val end:Float,val frame:Float,val halfAngle:Float)
    private class Mesh(val p:Palette){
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
        // Elliptical or clipped-octagon sections. Each section has its own width and height.
        fun loft(x:Float,ss:List<Section>,s:Surface,round:Boolean=false,panels:Boolean=true,canopy:Canopy?=null){
            // Split only the bow intervals at window boundaries, preserving all
            // original hull stations and the linear exterior profile.
            val slices=if(canopy==null)ss else buildList{
                val cuts=listOf(canopy.start-canopy.frame,canopy.start,canopy.end,canopy.end+canopy.frame)
                for(j in 0 until ss.lastIndex){
                    val a=ss[j];val b=ss[j+1];add(a)
                    for(z in cuts.filter{it>a.z+.00001f&&it<b.z-.00001f}){
                        val t=(z-a.z)/(b.z-a.z)
                        add(Section(z,a.w+(b.w-a.w)*t,a.h+(b.h-a.h)*t,a.y+(b.y-a.y)*t))
                    }
                }
                add(ss.last())
            }
            val count=if(round)32 else 8
            fun point(a:Section,i:Int):Vector3{
                val angle=2f*PI.toFloat()*(i%count)/count+if(round)0f else PI.toFloat()/8f
                return v(x+a.w*cos(angle),a.y+a.h*sin(angle),a.z)
            }
            for(j in 0 until slices.lastIndex)for(i in 0 until count){
                val a=point(slices[j],i);val b=point(slices[j],i+1);val c=point(slices[j+1],i+1);val d=point(slices[j+1],i)
                val midZ=(slices[j].z+slices[j+1].z)*.5f
                val n=a.cpy().add(b).add(c).add(d).scl(.25f).sub(x,(slices[j].y+slices[j+1].y)*.5f,midZ)
                // Retain original panel colours even when an interval is subdivided.
                val original=if(canopy==null)j else ss.indexOfLast{it.z<=midZ}.coerceIn(0,ss.lastIndex-1)
                val angle=2f*PI.toFloat()*(i+.5f)/count+if(round)0f else PI.toFloat()/8f
                val upper=abs(angle-PI.toFloat()/2f)
                val mat=when{
                    canopy!=null&&midZ in canopy.start..canopy.end&&upper<=canopy.halfAngle->p.glass
                    canopy!=null&&midZ in (canopy.start-canopy.frame)..(canopy.end+canopy.frame)&&upper<=canopy.halfAngle->p.plate
                    !panels->s
                    i in 0..(count/2-1)&&original%3==1->p.plate
                    i>count/2&&original%2==0->p.dark
                    else->s
                }
                quad(a,b,c,d,mat,n)
            }
            for(j in listOf(0,slices.lastIndex)){
                val a=slices[j]
                for(i in 0 until count)tri(v(x,a.y,a.z),point(a,i),point(a,i+1),s,v(0f,0f,if(j==0)-1f else 1f))
            }
        }
        fun block(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,listOf(Section(z-l/2,w*.85f,h*.85f,y),Section(z-l*.39f,w,h,y),
                Section(z+l*.39f,w,h,y),Section(z+l/2,w*.85f,h*.85f,y)),s,false,false)
        }
        fun pod(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,(0..16).map{i->
                val t=i*PI.toFloat()/16;val k=sin(t).coerceAtLeast(.035f)
                Section(z-l*cos(t)/2,w*k,h*k,y)
            },s,true,false)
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
        // Attach small fittings to the original mesh, rather than altering the hull.
        private fun surfaceAt(u:Float,z:Float,top:Boolean,side:Int,source:List<Face>):Float?{
            var hit:Float?=null
            for(f in source){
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
        fun windows(x:Float,y:Float,z:Float,halfLength:Float,count:Int,side:Int){
            val source=faces.filter{!it.surface.emissive}
            for(i in 0 until count){
                val zz=z-halfLength+2f*halfLength*(i+.5f)/count
                val dz=min(.055f,halfLength/count*.58f)
                val y0=y-.035f;val y1=y+.035f
                val a=surfaceAt(y0,zz-dz,false,side,source)?:continue
                val b=surfaceAt(y1,zz-dz,false,side,source)?:continue
                val c=surfaceAt(y1,zz+dz,false,side,source)?:continue
                val d=surfaceAt(y0,zz+dz,false,side,source)?:continue
                val off=side*.006f
                quad(v(a+off,y0,zz-dz),v(b+off,y1,zz-dz),v(c+off,y1,zz+dz),v(d+off,y0,zz+dz),
                    Surface.ARKON_AMBER,v(side.toFloat(),0f,0f))
            }
        }
        fun weaponMount(x:Float,z:Float,r:Float,id:Int):VektarFleet.Hardpoint?{
            val top=surfaceAt(x,z,true,1,faces.filter{!it.surface.emissive})?:return null
            return VektarFleet.Hardpoint("civilian_"+id,x,top,z,r)
        }
        fun docking(x:Float,z:Float){
            val source=faces.filter{!it.surface.emissive}
            val top=surfaceAt(x,z,true,1,source)?:return
            val y=top-.045f
            block(x,y,z,.29f,.10f,.36f,p.dark)
            block(x,y+.085f,z,.23f,.025f,.29f,p.trim)
            block(x,y+.113f,z,.14f,.015f,.20f,p.dark)
            for(side in listOf(-1,1))block(x+side*.20f,y+.114f,z,.024f,.015f,.09f,p.light)
        }
        fun ringSupports(z:Float,r:Float,tube:Float){
            val source=faces.filter{!it.surface.emissive}
            val edge=surfaceAt(0f,z,false,1,source)?:return
            val inner=r-tube
            if(edge>=inner)return
            val start=(edge-.08f).coerceAtLeast(.04f)
            val end=inner+.08f
            val mid=(start+end)/2f
            val half=(end-start)/2f
            for(side in listOf(-1,1))block(side*mid,0f,z,half*1.15f,.10f,.24f,p.body)
        }
        fun wing(side:Int,z:Float,w:Float,l:Float){
            // Same root and span; sweep the outer tip aft slightly and taper
            // the lower skin into the tip instead of a vertical blunt end.
            val a=v(side*.35f,.05f,z+l*.64f);val b=v(side*w,-.10f,z-l*.63f)
            val c=v(side*w*.78f,-.06f,z-l*.70f);val d=v(side*.45f,.09f,z-l*.36f)
            val top=listOf(a,b,c,d)
            val bottom=listOf(a.cpy().add(0f,-.14f,0f),
                b.cpy().lerp(a,.075f).add(0f,-.018f,0f),
                c.cpy().lerp(d,.045f).add(0f,-.05f,0f),d.cpy().add(0f,-.14f,0f))
            // Inlaid decorative stripe, partition of the top triangles, no floating overlay.
            val n=v(0f,1f,0f)
            val ab=a.cpy().lerp(b,.23f);val dc=d.cpy().lerp(c,.23f)
            val ac=a.cpy().lerp(c,.23f)
            tri(a,ab,ac,p.plate,n)
            quad(ab,b,c,ac,p.trim,n)
            quad(a,ac,dc,d,p.plate,n)
            tri(ac,c,dc,p.trim,n)
            quad(bottom[0],bottom[1],bottom[2],bottom[3],p.dark,v(0f,-1f,0f))
            val center=top.fold(Vector3()){sum,q->sum.add(q)}.scl(.25f).add(0f,-.05f,0f)
            for(i in 0..3){val k=(i+1)%4
                val normal=top[i].cpy().add(top[k]).add(bottom[k]).add(bottom[i]).scl(.25f).sub(center)
                quad(top[i],top[k],bottom[k],bottom[i],p.plate,normal)
            }
        }
    }
    // Defensive equipment shared by all four civilian factions.
    fun weapons(c:Int):List<com.astraquor.game.model.TurretType>{
        val s=com.astraquor.game.model.TurretType.KINETIC_S
        val m=com.astraquor.game.model.TurretType.LASER_M
        return when(c){1,MINER_T2->List(2){s};2,MINER_T3->List(4){s}+List(2){m};3->List(4){s};else->emptyList()}
    }
    fun hull(ship:Ship,index:Int):Ship{
        val count=weapons(index).sumOf{ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size}
        return if(count==0)ship else ship.copy(faces=ship.faces.dropLast(count))
    }
    /** Parked craft are shown only in the catalogue preview. In flight the
     * same geometry is instanced individually, never baked into the hull. */
    fun preview(ship:Ship):Ship{
        val hangar=ship.miningHangar?:return ship
        val drone=DroneGeometry.mining
        val factor=ship.longitudinalSpan/ship.lengthMeters*drone.lengthMeters/drone.longitudinalSpan
        val centre=CarrierHangar.bounds(drone).center
        val extra=hangar.berths.flatMap{berth->
            fun at(v:Vector3)=v.cpy().sub(centre).scl(factor).add(berth)
            drone.faces.map{Face(at(it.a),at(it.b),at(it.c),it.surface)}
        }
        return ship.copy(faces=ship.faces+extra)
    }
    /** Eight dedicated mining hulls. Same faction materials, no alteration
     * to the original sixteen transports. All mining optics face +Z and
     * are separate from the defensive weapon hardpoints. */
    private fun buildMiner(r:Int,c:Int):Ship{
        val heavy=c==MINER_T3
        val p=palettes[r];val m=Mesh(p)
        val l=if(heavy)8.7f else 6.3f
        val w=if(heavy)1.40f else 1.00f
        val h=if(heavy).76f else .58f
        val round=r==1||r==3
        fun sec(z:Float,x:Float,y:Float,offset:Float=0f)=Section(z*l,x*w,y*h,offset)
        val shell=when(r){
            0->listOf(sec(-.46f,.72f,.85f),sec(-.32f,1f,1f),sec(.05f,.96f,.81f),sec(.30f,.54f,.65f),sec(.45f,.19f,.30f))
            1->listOf(sec(-.47f,.48f,.64f),sec(-.31f,.83f,.91f),sec(.10f,.89f,1f),sec(.30f,.82f,.88f),sec(.445f,.24f,.35f))
            2->listOf(sec(-.47f,.82f,.86f),sec(-.34f,1f,1f),sec(.27f,1f,1f),sec(.40f,.83f,.80f),sec(.45f,.62f,.65f))
            else->listOf(sec(-.47f,.32f,.55f),sec(-.34f,.86f,.82f),sec(-.12f,1f,1f),sec(.16f,.90f,.83f),sec(.34f,.58f,.62f),sec(.45f,.17f,.22f))
        }
        val canopy=Canopy(l*.19f,l*.39f,l*.014f,if(round)1.0f else .9f)
        m.loft(0f,shell,p.body,round,canopy=canopy)
        // Faction-specific backbone: swept industrial vanes, circular
        // braces, square reinforced trusses or streamlined side fairings.
        when(r){
            0->for(side in listOf(-1,1))m.wing(side,-l*.12f,w*1.42f,l*.56f)
            1->{
                m.ringSupports(-l*.19f,w*1.18f,.13f);m.ring(-l*.19f,w*1.18f,.13f,p.body)
                if(heavy){m.ringSupports(-l*.37f,w*1.18f,.13f);m.ring(-l*.37f,w*1.18f,.13f,p.body)}
            }
            2->for(side in listOf(-1,1)){
                m.block(side*w*.94f,-h*.52f,-l*.02f,.19f,h*.18f,l*.82f,p.trim)
                m.block(side*w*.94f,h*.43f,-l*.10f,.15f,h*.13f,l*.59f,p.plate)
            }
            3->for(side in listOf(-1,1))m.loft(side*w*.84f,
                listOf(Section(-l*.43f,.13f,.13f),Section(-l*.29f,w*.33f,h*.39f),
                    Section(l*.17f,w*.30f,h*.32f),Section(l*.35f,.085f,.12f)),p.plate,true,false)
        }
        // Armored ore bins, visible sorting hatches and industrial warning bands.
        for(side in listOf(-1,1)){
            val x=side*w*.78f
            m.engine(side*w*.56f,-h*.13f,-l*.44f,if(heavy).37f else .27f)
            if(heavy)m.engine(side*w*.87f,-h*.24f,-l*.40f,.24f)
            for(i in 0 until (if(heavy)3 else 2)){
                val z=-l*.32f+i*l*.19f
                m.cargo(x,h*.23f,z,w*.37f,h*.49f,l*.165f,round)
                m.block(x,h*.69f,z,w*.24f,.055f,l*.105f,p.plate)
                m.block(x,h*.745f,z,w*.13f,.024f,l*.051f,p.dark)
                for(k in listOf(-1,1))m.block(x+k*w*.18f,h*.73f,z,.035f,.035f,l*.07f,Surface.STATION_YELLOW)
            }
            // Only the laser-equipped T2 needs forward optical arms.
            if(!heavy){
                m.block(side*w*.68f,-h*.30f,l*.20f,w*.24f,h*.28f,l*.52f,p.body)
                m.block(side*w*.96f,-h*.25f,l*.32f,w*.13f,h*.17f,l*.28f,p.plate)
            }
        }
        val heads=mutableListOf<Vector3>()
        fun head(x:Float,y:Float,z:Float,radius:Float){
            val a=z-l*.17f
            m.loft(x,listOf(Section(a,radius*.80f,radius*.80f,y),Section(a+.18f,radius*1.18f,radius*1.18f,y),
                Section(z-.14f,radius,radius,y),Section(z,radius*.83f,radius*.83f,y)),p.body,round,false)
            m.loft(x,listOf(Section(z-.10f,radius*1.04f,radius*1.04f,y),Section(z+.025f,radius*1.04f,radius*1.04f,y)),p.plate,true,false)
            m.loft(x,listOf(Section(z+.026f,radius*.69f,radius*.69f,y),Section(z+.038f,radius*.69f,radius*.69f,y)),p.dark,true,false)
            m.loft(x,listOf(Section(z+.039f,radius*.46f,radius*.46f,y),Section(z+.055f,radius*.46f,radius*.46f,y)),p.light,true,false)
            for(k in listOf(-1,1))m.block(x+k*radius*.73f,y,z-.21f,.045f,radius*.46f,.37f,Surface.STATION_YELLOW)
            heads.add(Vector3(x,y,z+.056f))
        }
        if(!heavy)for(side in listOf(-1,1))head(side*w*.79f,-h*.15f,l*.505f,.19f)
        val hangar=if(heavy){
            // Four parallel 12 m craft in a ventral bay under the centre
            // of the actual hull. Keep a straight +Z corridor below the bow.
            // The whole hangar, ramps, lamps and berths share these coordinates.
            val lengthNative=1.48f
            val centreZ=0f
            val mouth=centreZ+lengthNative*.5f
            val rear=centreZ-lengthNative*.5f
            val half=.78f
            val floor=-h*1.77f
            val roof=-h*1.12f
            val length=mouth-rear
            val z=(mouth+rear)*.5f
            val y=(floor+roof)*.5f
            fun slab(x:Float,yy:Float,zz:Float,wx:Float,hy:Float,lz:Float,s:Surface){
                m.block(x,yy,zz,wx,hy,lz,s)
            }
            slab(0f,floor-.045f,z,half+.095f,.065f,length,p.body)
            slab(0f,roof+.045f,z,half+.095f,.065f,length,p.plate)
            slab(0f,y,rear-.035f,half+.095f,(roof-floor)*.5f,.10f,p.dark)
            for(side in listOf(-1,1)){
                slab(side*(half+.045f),y,z,.065f,(roof-floor)*.5f+.04f,length,p.body)
                // Two short integrated supports per side bridge the roof
                // and the central belly without intruding into the flight lane.
                val supportBottom=roof+.025f
                val supportTop=-h*.48f
                for(dz in listOf(-.43f,.43f)){
                    slab(side*.42f,(supportBottom+supportTop)*.5f,z+dz,.17f,
                        (supportTop-supportBottom)*.5f,.40f,p.trim)
                }
                slab(side*(half+.045f),y,mouth-.055f,.10f,(roof-floor)*.5f+.045f,.12f,p.trim)
                slab(side*(half+.02f),y,mouth+.001f,.020f,(roof-floor)*.25f,.025f,p.light)
            }
            for(yy in listOf(floor-.025f,roof+.025f))slab(0f,yy,mouth-.055f,half+.095f,.055f,.12f,p.trim)
            val berths=(0 until com.astraquor.game.model.MiningFleet.COUNT).map{i->
                val x=(i-1.5f)*.38f
                // Low rails and runway lamps outside the swept centreline.
                for(side in listOf(-1,1)){
                    slab(x+side*.13f,floor+.027f,z,.012f,.018f,length*.86f,Surface.STATION_YELLOW)
                    slab(x+side*.13f,floor+.045f,mouth-.10f,.025f,.015f,.07f,p.light)
                }
                Vector3(x,y,mouth-.60f)
            }
            VektarFleet.MiningHangar(berths,rear,mouth,half,floor,roof,shell.last().z)
        }else null
        m.docking(0f,-l*.37f)
        // Identical mirrored banks on separate armored platforms, never on
        // the windshield or the mining optics. T2: 2 S, T3: 4 S + 2 M.
        val types=weapons(c)
        val rows=if(heavy)listOf(.03f,-.30f,-.135f) else listOf(-.12f)
        val mounts=types.indices.map{i->
            val x=(if(i%2==0)-1f else 1f)*w*.54f
            val z=l*rows[i/2]
            m.block(x,h*.79f,z,.23f,h*.19f,.40f,p.plate)
            m.weaponMount(x,z,if(i>=4).19f else .13f,i)?:error("Miner mount $r/$c/$i")
        }
        // Sample all mounts against the completed hull before adding turrets.
        val finalMounts=mounts.mapIndexed{i,a->m.weaponMount(a.x,a.z,a.radius,i)!!}
        for((i,mount) in finalMounts.withIndex())for(part in listOf(ArkonM7.head(types[i]),ArkonM7.guns(types[i]))){
            fun at(v:Vector3)=v.cpy().scl(mount.radius).add(mount.x,mount.y+.04f,mount.z)
            for(f in part.faces)m.faces.add(Face(at(f.a),at(f.b),at(f.c),f.surface))
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        val metres=listOf(130 to 350,145 to 380,160 to 440,120 to 330)[r].let{if(heavy)it.second else it.first}
        return Ship(names[r]+" · "+label(c),metres,m.faces.toList(),radius,m.nozzles.toList(),
            finalMounts,miningHeads=heads.toList(),miningHangar=hangar)
    }
    private fun build(r:Int,c:Int):Ship{
        val p=palettes[r];val m=Mesh(p)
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
        // Preserve the Targon cockpit exactly. For the other three races, the
        // bow itself carries the glazing with a flush narrow metallic surround.
        val canopy=when(r){
            0->Canopy(l*.22f,l*.43f,l*.012f,.80f)
            1->Canopy(l*.255f,l*.462f,l*.012f,1.10f)
            3->Canopy(l*.225f,l*.446f,l*.012f,.92f)
            else->null
        }
        m.loft(0f,body,p.body,round,canopy=canopy)
        if(r==2){
            m.loft(0f,listOf(sec(.15f,.50f,.22f,h*.73f),sec(.25f,.60f,.40f,h*.78f),
                sec(.41f,.41f,.22f,h*.49f)),p.plate,false,false)
            m.loft(0f,listOf(sec(.24f,.48f,.16f,h*1.02f),sec(.30f,.47f,.21f,h*.94f),sec(.42f,.29f,.10f,h*.61f)),p.glass,false,false)
        }
        when(r){
            0->{
                for(side in listOf(-1,1)){
                    m.wing(side,-l*.16f,w*1.65f,l*.57f)
                    m.engine(side*w*.72f,-h*.06f,-l*.46f,.24f+c*.045f)
                    m.block(side*w*.78f,h*.36f,-l*.32f,.17f,h*.19f,l*.23f,p.trim)
                    m.block(side*w*.56f,-h*.47f,l*.03f,.045f,.045f,.30f,p.light)
                }
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.72f,h*.64f,-l*.30f+j*l*.52f/(c+1),w*.39f,h*.42f,l*.44f/(c+1))
                }
                if(c==3)for(deck in 0..2){
                    val k=1f-deck*.21f;val yy=h*(.95f+deck*.40f)
                    m.loft(0f,listOf(Section(-l*.39f,w*.62f*k,h*.20f,yy),Section(-l*.27f,w*.79f*k,h*.25f,yy),Section(l*.12f,w*.64f*k,h*.25f,yy),Section(l*.26f,w*.22f*k,h*.15f,yy)),p.plate)
                    for(side in listOf(-1,1))m.windows(w*.63f*k,yy,-l*.07f,l*.18f,12,side)
                }
            }
            1->{
                if(c==0){m.ringSupports(-l*.12f,w*.85f,.14f);m.ring(-l*.12f,w*.85f,.14f,p.body)}
                else{
                    m.ringSupports(l*.12f,w*1.19f,.14f+c*.035f)
                    if(c>=2)m.ringSupports(-l*.32f,w*1.19f,.14f+c*.035f)
                    m.ring(l*.12f,w*1.19f,.14f+c*.035f,p.body)
                    if(c>=2)m.ring(-l*.32f,w*1.19f,.14f+c*.035f,p.body)
                    if(c<3)for(j in 0 until c)for(side in listOf(-1,1)){
                        m.cargo(side*w*.84f,0f,-l*.16f+j*l*.23f,w*.36f,h*.65f,l*.19f,true)
                    }
                    if(c==3){
                        for(deck in 0..1)for(side in listOf(-1,1)){
                            m.pod(side*w*.54f,h*(.10f+deck*.50f),0f,w*.42f,h*.38f,l*.68f,p.plate)
                            m.windows(w*.94f,h*(.12f+deck*.50f),0f,l*.26f,14,side)
                        }
                    }
                }
                for(side in listOf(-1,1)){
                    m.engine(side*w*.62f,-h*.16f,-l*.42f,.22f+c*.055f)
                    m.block(side*w*.57f,-h*.38f,-l*.10f,.08f,.055f,l*.40f,p.light)
                }
            }
            2->{
                for(side in listOf(-1,1)){
                    m.block(side*w*.78f,-h*.67f,-l*.04f,.23f,h*.20f,l*.86f,p.trim)
                    m.engine(side*w*.56f,-h*.08f,-l*.46f,.26f+c*.055f)
                    m.block(side*w*.75f,h*.55f,-l*.33f,.14f,h*.13f,.42f,p.trim)
                }
                if(c==0)m.block(0f,h*.79f,-l*.17f,w*.52f,h*.25f,l*.35f,p.trim)
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.87f,h*.15f,-l*.28f+j*l*.60f/(c+1),w*.46f,h*.72f,l*.53f/(c+1))
                }
                if(c==3)for(deck in 0..2){
                    val yy=h*(.95f+deck*.42f);val k=1f-deck*.17f
                    m.block(0f,yy,-l*.08f,w*.90f*k,h*.23f,l*.70f*k,p.body)
                    for(side in listOf(-1,1)){
                        m.windows(w*.88f*k,yy,-l*.08f,l*.28f*k,16-deck*3,side)
                        m.block(side*w*.77f*k,yy+h*.22f,-l*.08f,.09f,.05f,l*.65f*k,p.trim)
                    }
                }
            }
            else->{
                for(side in listOf(-1,1)){
                    val x=side*w*.88f
                    m.loft(x,listOf(Section(-l*.46f,w*.18f,h*.24f,-h*.10f),Section(-l*.31f,w*.38f,h*.38f,-h*.10f),
                        Section(-l*.05f,w*.36f,h*.33f,-h*.06f),Section(l*.22f,w*.14f,h*.15f,0f)),p.plate,true,false)
                    m.engine(side*w*.76f,-h*.10f,-l*.44f,.23f+c*.05f)
                    m.pod(side*w*1.07f,-h*.05f,-l*.13f,.052f,.07f,l*.42f,p.light)
                }
                if(c==1||c==2)for(j in 0 until c+1)for(side in listOf(-1,1)){
                    m.cargo(side*w*.68f,h*.32f,-l*.27f+j*l*.53f/(c+1),w*.32f,h*.44f,l*.43f/(c+1),true)
                }
                if(c==3)for(deck in 0..2){
                    val yy=h*(.75f+deck*.32f);val k=1f-deck*.24f
                    m.pod(0f,yy,-l*.04f,w*.88f*k,h*.35f,l*.76f*k,p.plate)
                    for(side in listOf(-1,1))m.windows(w*.82f*k,yy,-l*.04f,l*.22f*k,13-deck*2,side)
                }
            }
        }
        m.docking(0f,-l*.34f)
        if(c<3)for(side in listOf(-1,1))m.windows(w*.48f,h*.57f,l*.31f,l*.07f,3,side)
        // Mount locations follow the marked T2/T3 reference views in ship-local
        // coordinates. +Z is the bow; X is port/starboard. Keep the original
        // turret IDs, types, sizes and unmarked T4 positions.
        val types=weapons(c)
        val mounts=types.indices.map{i->
            val side=if(i%2==0)-1f else 1f
            val pair=i/2
            val (x,z)=when{
                c==1->{
                    // Two fore/aft stations on the exposed central deck.
                    val stations=when(r){
                        0->listOf(.00f,-.24f)
                        1->listOf(.02f,-.25f)
                        2->listOf(.065f,-.19f)
                        else->listOf(.025f,-.22f)
                    }
                    0f to l*stations[i]
                }
                c==2&&r==1->{
                    // Siran: retain the two forward shoulder positions, place
                    // the other four on the spine including the aft ring.
                    when(i){
                        0,1->side*w*.48f to l*.22f
                        2->0f to -l*.32f
                        3->0f to -l*.45f
                        4->0f to l*.04f
                        else->0f to -l*.135f
                    }
                }
                c==2->{
                    // Six marked cargo-module tops. Match the exact module
                    // centers above: forward S pair, aft S pair, middle M pair.
                    val j=when(pair){0->2;1->0;else->1}
                    when(r){
                        0->side*w*.72f to (-l*.30f+j*l*.52f/(c+1))
                        2->side*w*.87f to (-l*.28f+j*l*.60f/(c+1))
                        else->side*w*.68f to (-l*.27f+j*l*.53f/(c+1))
                    }
                }
                else->side*w*.48f to l*when(pair){0->.20f;1->-.19f;else->.02f}
            }
            val size=if(types[i].mount==com.astraquor.game.model.MountClass.M).19f else .13f
            // Resolve against the hull before any weapon triangles are appended.
            // Only the unchanged liner retains its previous fallback location.
            val location=if(c==3){
                // A liner pair uses the same mirrored attachment even if
                // one of the preferred shoulders is obstructed.
                if(m.weaponMount(abs(x),z,size,i)!=null&&m.weaponMount(-abs(x),z,size,i)!=null)x
                else side*w*.20f
            }else x
            m.weaponMount(location,z,size,i)
                ?:error("Missing civilian weapon surface: faction=$r type=$c mount=$i")
        }
        for(i in types.indices){
            val mount=mounts[i]
            val size=mount.radius
            // Use the approved turret meshes in catalogue, trial and live traffic.
            for(part in listOf(ArkonM7.head(types[i]),ArkonM7.guns(types[i]))){
                fun at(v:Vector3)=v.cpy().scl(size).add(mount.x,mount.y+.04f,mount.z)
                for(f in part.faces)m.faces.add(Face(at(f.a),at(f.b),at(f.c),f.surface))
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(names[r]+" · T"+(c+1)+" "+roles[c],lengths[r][c],m.faces.toList(),radius,m.nozzles.toList(),mounts.toList())
    }
}
