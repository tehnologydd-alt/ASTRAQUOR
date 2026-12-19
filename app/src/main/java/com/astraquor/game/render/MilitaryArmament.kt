package com.astraquor.game.render

import com.astraquor.game.model.MountClass
import com.astraquor.game.model.TurretType
import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.VektarFleet.Face
import com.astraquor.game.render.VektarFleet.Hardpoint
import com.astraquor.game.render.VektarFleet.Ship
import com.astraquor.game.render.VektarFleet.Surface
import kotlin.math.*

/** Hull-specific equipment plans. A station is a preference, not permission
 * to put a gun on glass, over a hole, or inside an adjacent armor bulge.
 * All coordinates and clearances are in the original mesh's local units. */
object MilitaryArmament {
    private data class Station(val x:Float,val z:Float,val kind:MountClass,val size:Float,
        val paired:Boolean=true,val lower:Boolean=false,val ceiling:Float=Float.POSITIVE_INFINITY)
    /** Equal armament budgets for comparable roles, independent of race.
     * The compact Siran sphere has one S-class crown turret. */
    fun budget(faction:Int,index:Int):List<MountClass>{
        val count=when(faction){
            0->intArrayOf(2,2,4,4,6,8)
            1->intArrayOf(1,2,6,6,8,8)
            2->intArrayOf(2,4,4,4,6,8)
            else->intArrayOf(2,2,4,6,8,8)
        }[index]
        val s=MountClass.S;val m=MountClass.M;val l=MountClass.L
        return when(count){
            0->emptyList()
            1->listOf(s)
            2->List(2){s}
            4->if((faction==0&&index==2)||(faction==2&&index==1))List(4){s} else listOf(m,m,s,s)
            6->listOf(m,m,m,m,s,s)
            // Capital ships of all factions: identical tier distribution.
            else->listOf(l,l,m,m,m,m,s,s)
        }
    }
    private fun plan(faction:Int,i:Int):List<Station>{
        val small=MountClass.S;val medium=MountClass.M;val heavy=MountClass.L
        val list=mutableListOf<Station>()
        fun add(x:Float,z:Float,k:MountClass,r:Float,pair:Boolean=true,lower:Boolean=false,ceiling:Float=Float.POSITIVE_INFINITY){
            list.add(Station(x,z,k,r,pair,lower,ceiling))
        }
        when(faction){
            0->{
                // Arrow-shaped hulls: separate wing shoulders from the
                // cockpit and longitudinal gun terraces, rather than the old props.
                when(i){
                    0->{add(0f,-.62f,small,.07f,false,true);add(0f,.88f,small,.07f,false);add(.40f,-.83f,small,.075f)}
                    1->{add(.69f,-.55f,small,.105f);add(0f,-.15f,small,.085f,false,true)}
                    2->{add(.62f,-.73f,small,.12f);add(0f,-.15f,small,.10f,false,true)}
                    3->{add(.91f,-.50f,small,.145f);add(0f,.75f,medium,.145f,false);add(.63f,-.42f,small,.115f,true,true)}
                    4->{add(1.05f,-.25f,medium,.16f);add(1.25f,-1.55f,small,.145f);add(.80f,-.27f,medium,.13f,true,true);add(0f,.85f,medium,.17f,false)}
                    else->{add(1.00f,.48f,medium,.20f);add(1.38f,-.84f,medium,.19f);add(1.65f,-2.05f,small,.16f);add(0f,1.65f,heavy,.22f,false);add(1.05f,-.28f,medium,.17f,true,true)}
                }
            }
            1->{
                // The spherical drone has a dedicated flat armored crown.
                // Larger Siran ships retain annulus-mounted armament.
                if(i==0){add(0f,0f,small,.085f,false);return list}
                val r=floatArrayOf(0f,1.55f,1.82f,2.10f,2.76f,3.12f)[i]
                val size=floatArrayOf(0f,.065f,.11f,.14f,.16f,.19f)[i]
                val angles=when(i){
                    1->listOf(.98f);2->listOf(.82f,2.10f);3->listOf(.65f,1.53f,2.48f)
                    4->listOf(.58f,1.17f,2.02f,2.68f);else->listOf(.53f,1.24f,2.02f,2.66f)
                }
                for((j,a) in angles.withIndex()){
                    val kind=if(i==5&&j==0)heavy else if(i>=3&&j<2)medium else small
                    add(r*sin(a),r*cos(a),kind,size)
                }
                if(i>=2)add(r*sin(1.19f),r*cos(1.19f),small,size*.85f,true,true)
                if(i>=4)add(r*sin(2.52f),r*cos(2.52f),medium,size*.85f,true,true)
            }
            2->{
                // Targon deck armor and broad side modules; symmetric rows
                // are placed clear of the bridge and engine transom.
                val w=floatArrayOf(1.45f,1.92f,2.18f,2.75f,3.32f,4.18f)[i]
                val l=floatArrayOf(3.4f,4.4f,5.9f,7f,8.8f,10.8f)[i]
                val r=floatArrayOf(.075f,.09f,.115f,.14f,.165f,.21f)[i]
                if(i==0)add(0f,l*.18f,small,r,false)
                else add(w*.28f,l*.20f,if(i>=4)heavy else if(i>=2)medium else small,r)
                if(i>=2)add(w*.36f,-l*.025f,if(i>=4)medium else small,r*.90f)
                if(i>=4)add(w*.39f,-l*.31f,small,r*.86f)
                add(if(i>=2)w*.24f else 0f,l*.025f,small,r*.85f,i>=2,true)
            }
            else->{
                // Elior's light hulls had valid empty sockets. On the
                // flagship avoid the high open dorsal arches; the search
                // is restricted to the lower curved shoulder armor.
                val w=floatArrayOf(1.50f,2.36f,3.12f,4.35f,5.62f,7.05f)[i]
                val l=floatArrayOf(3.3f,4.4f,5.9f,7.9f*1.10f,9.9f*1.12f,12f*1.14f)[i]
                val h=floatArrayOf(.62f,.78f,1.05f,1.40f,1.76f,2.18f)[i]
                val rows=when(i){
                    0->listOf(.16f to .14f);1->listOf(.23f to .12f)
                    2->listOf(.19f to .19f,.26f to -.13f)
                    3->listOf(.20f to .20f,.34f to -.10f)
                    4->listOf(.19f to .25f,.37f to .035f,.44f to -.23f)
                    else->listOf(.19f to .25f,.36f to .085f,.40f to -.09f,.48f to -.26f)
                }
                val r=floatArrayOf(.052f,.075f,.095f,.125f,.15f,.18f)[i]
                rows.forEachIndexed{j,(x,z)->
                    val k=if(i==5&&j==0)heavy else if(i>=2&&j==0||i>=4&&j==1)medium else small
                    add(x*w,z*l,k,r,ceiling=if(i>=4)h*.90f else Float.POSITIVE_INFINITY)
                }
                if(i>=2)add(w*.22f,-l*.08f,small,r*.83f,true,true)
            }
        }
        return list
    }
    private fun weapon(f:Int,k:MountClass):TurretType=when(k){
        MountClass.S->when(f){0->TurretType.LASER_S;1->TurretType.IMPULSE_S;2->TurretType.KINETIC_S;else->TurretType.PLASMA_S}
        MountClass.M->when(f){0->TurretType.IMPULSE_M;1->TurretType.IMPULSE_M;2->TurretType.KINETIC_M;else->TurretType.LASER_M}
        MountClass.L->when(f){0->TurretType.LASER_L;1->TurretType.IMPULSE_L;2->TurretType.KINETIC_L;else->TurretType.PLASMA_L}
    }

    private val armor=setOf(Surface.HULL,Surface.PLATE,Surface.PLATE_ALT,Surface.RED,Surface.RED_ALT,
        Surface.EDGE,Surface.SIDE_DARK,Surface.SEAM,Surface.TARGON_ARMOR,Surface.TARGON_OCHRE,
        Surface.SIRAN_PANEL,Surface.ELIOR_HULL,Surface.ELIOR_PLATE,Surface.ELIOR_DARK,Surface.ELIOR_TRIM)

    private data class Hit(val y:Float,val surface:Surface,val normalY:Float)
    /** Bucket triangles once per immutable hull; clearance samples are
     * local queries rather than walking tens of thousands of faces per point. */
    private class Deck(faces:List<Face>){
        private val n=40
        private val vertices=faces.flatMap{listOf(it.a,it.b,it.c)}
        val minX=vertices.minOf{it.x};val maxX=vertices.maxOf{it.x}
        val minZ=vertices.minOf{it.z};val maxZ=vertices.maxOf{it.z}
        private val buckets=Array(n*n){mutableListOf<Face>()}
        private fun ix(x:Float)=((x-minX)/(maxX-minX)*n).toInt().coerceIn(0,n-1)
        private fun iz(z:Float)=((z-minZ)/(maxZ-minZ)*n).toInt().coerceIn(0,n-1)
        init{
            for(f in faces){
                val a=f.a;val b=f.b;val c=f.c
                val d=(b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x)
                if(abs(d)<1e-10f)continue
                for(x in ix(minOf(a.x,b.x,c.x))..ix(maxOf(a.x,b.x,c.x)))
                    for(z in iz(minOf(a.z,b.z,c.z))..iz(maxOf(a.z,b.z,c.z)))
                        buckets[z*n+x].add(f)
            }
        }
        fun hit(x:Float,z:Float,side:Float):Hit?{
            if(x<minX||x>maxX||z<minZ||z>maxZ)return null
            var best:Hit?=null
            for(f in buckets[iz(z)*n+ix(x)]){
                val a=f.a;val b=f.b;val c=f.c
                val bx=b.x-a.x;val bz=b.z-a.z;val cx=c.x-a.x;val cz=c.z-a.z
                val d=bx*cz-bz*cx
                if(abs(d)<1e-10f)continue
                val u=((x-a.x)*cz-(z-a.z)*cx)/d
                val v=(bx*(z-a.z)-bz*(x-a.x))/d
                if(u<-.0001f||v<-.0001f||u+v>1.0001f)continue
                val y=side*(a.y+u*(b.y-a.y)+v*(c.y-a.y))
                val old=best
                // A coplanar glazed or marked triangle still vetoes a mount.
                if(old==null||y>old.y+.00001f||abs(y-old.y)<=.00001f&&f.surface !in armor)
                    best=Hit(y,f.surface,abs(f.normal().y))
            }
            return best
        }
    }
    private data class Fit(val x:Float,val z:Float,val size:Float,val side:Float,val deck:Float,
        val rim:List<Vector3>)
    private const val FOOT=1.12f
    private const val SWEEP=3.12f
    private const val STEPS=16

    private fun fit(deck:Deck,ship:Ship,x:Float,z:Float,r:Float,station:Station,old:List<Fit>,
        faction:Int,index:Int):Fit?{
        val side=if(station.lower)-1f else 1f
        if(faction==1&&index>0){
            val inner=floatArrayOf(0f,1.24f,1.26f,1.35f,2.02f,2.18f)[index]
            val outer=floatArrayOf(0f,1.87f,2.35f,2.82f,3.42f,3.94f)[index]
            val rad=hypot(x,z)
            if(rad<inner+FOOT*r*.65f||rad>outer-FOOT*r*.65f)return null
            // Keep the carrier's paired side hangar mouths and their
            // approach corridor free of the entire turret sweep.
            if(index==4&&abs(x)>2.35f-SWEEP*r&&abs(z)<.66f+SWEEP*r)return null
        }
        // Do not enlarge the approved planform or cover another turntable.
        if(x-SWEEP*r<deck.minX||x+SWEEP*r>deck.maxX||z-SWEEP*r<deck.minZ||z+SWEEP*r>deck.maxZ)return null
        if(old.any{it.side==side&&hypot(it.x-x,it.z-z)<SWEEP*(it.size+r)})return null
        if(ship.nozzles.any{hypot(it.x-x,it.z-z)<it.radius+SWEEP*r})return null
        fun allowed(s:Surface)=s in armor||(side<0f&&s==Surface.DARK)
        val center=deck.hit(x,z,side)?:return null
        if(!allowed(center.surface)||center.normalY<.57f||center.y>station.ceiling)return null
        val rim=mutableListOf<Vector3>()
        var low=center.y;var high=center.y
        for(j in 0 until STEPS){
            val a=2f*PI.toFloat()*j/STEPS
            val xx=x+cos(a)*r*FOOT;val zz=z+sin(a)*r*FOOT
            val q=deck.hit(xx,zz,side)?:return null
            if(!allowed(q.surface)||q.normalY<.55f||q.y>station.ceiling)return null
            // No tiny islands of armor separated by an opening/glazing.
            val mid=deck.hit((x+xx)*.5f,(z+zz)*.5f,side)?:return null
            if(!allowed(mid.surface)||mid.normalY<.55f)return null
            low=minOf(low,q.y,mid.y);high=maxOf(high,q.y,mid.y)
            rim.add(Vector3(xx,side*q.y,zz))
        }
        if(high-low>r*.68f)return null
        val top=high+r*.055f
        val pivot=top+r*.46f
        // Clear the complete horizontal sweep of the longest approved
        // barrel (including its thickness), not just the default yaw.
        for(j in 0 until 24){
            val a=2f*PI.toFloat()*j/24f
            for(k in listOf(1.30f,1.70f,2.20f,2.65f,SWEEP)){
                val q=deck.hit(x+cos(a)*r*k,z+sin(a)*r*k,side)?:continue
                if(q.y>pivot-r*.33f)return null
            }
        }
        return Fit(x,z,r,side,top,rim)
    }

    private fun pedestal(f:Fit,faction:Int,faces:MutableList<Face>){
        val material=when(faction){0->Surface.PLATE;1->Surface.SIRAN_PANEL;2->Surface.TARGON_ARMOR;else->Surface.ELIOR_MOUNT}
        val trim=when(faction){0->Surface.DARK;1->Surface.SIDE_DARK;2->Surface.NOZZLE_BAND;else->Surface.ELIOR_DARK}
        fun tri(a:Vector3,b:Vector3,c:Vector3,s:Surface){
            if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>1e-14f)faces.add(if(f.side>0)Face(a,b,c,s)else Face(a,c,b,s))
        }
        val upper=f.rim.map{Vector3(it.x,f.side*f.deck,it.z)}
        val base=f.rim.map{it.cpy().add(0f,-f.side*f.size*.035f,0f)}
        val center=Vector3(f.x,f.side*f.deck,f.z)
        for(j in upper.indices){
            val k=(j+1)%upper.size
            tri(base[j],upper[k],base[k],trim);tri(base[j],upper[j],upper[k],trim)
            tri(center,upper[k],upper[j],material)
        }
    }
    private fun appendWeapon(m:Hardpoint,faces:MutableList<Face>){
        val type=m.type?:return
        for(part in listOf(ArkonM7.head(type),ArkonM7.guns(type))){
            fun at(v:Vector3):Vector3{
                val p=v.cpy().scl(m.radius)
                if(m.inverted){p.x=-p.x;p.y=-p.y}
                return p.add(m.x,m.y,m.z)
            }
            for(f in part.faces)faces.add(Face(at(f.a),at(f.b),at(f.c),f.surface))
        }
    }

    /** No decorative fallback. If an entire authored pair cannot be
     * supported safely, search its nearby dome/terrace, then omit that pair. */
    fun install(faction:Int,index:Int,ship:Ship):Ship{
        val plan=plan(faction,index)
        if(plan.isEmpty())return ship
        val deck=Deck(ship.faces)
        val placed=mutableListOf<Fit>()
        val mounts=mutableListOf<Hardpoint>()
        val faces=ship.faces.toMutableList()
        val remaining=budget(faction,index).toMutableList()
        fun add(station:Station,search:Boolean=true):Boolean{
            val count=if(station.paired)2 else 1
            val kind=(listOf(station.kind)+MountClass.values().toList()).distinct()
                .firstOrNull{k->remaining.count{it==k}>=count}?:return false
            val side=if(station.lower)-1f else 1f
            for(scale in listOf(1f,.85f,.70f,.55f)){
                val r=station.size*scale
                val offsets=if(!search)listOf(0 to 0) else (-5..5).flatMap{dx->(-5..5).map{dz->dx to dz}}
                    .filter{(dx,dz)->station.paired||dx==0}.sortedBy{(dx,dz)->dx*dx+dz*dz}
                for((dx,dz) in offsets){
                    val x=station.x+dx*station.size*.75f
                    val z=station.z+dz*station.size*.75f
                    if(station.paired&&x<SWEEP*r)continue
                    val one=fit(deck,ship,x,z,r,station,placed,faction,index)?:continue
                    val pair=if(station.paired){
                        val two=fit(deck,ship,-x,z,r,station,placed+one,faction,index)?:continue
                        listOf(two,one)
                    }else listOf(one)
                    for(p in pair){
                        placed.add(p);pedestal(p,faction,faces)
                        // Military hardpoint stores the actual hinge (pivot),
                        // not the unscaled player mounting datum.
                        mounts.add(Hardpoint("military_${faction}_${index}_${mounts.size}",p.x,
                            side*(p.deck+.46f*p.size),p.z,p.size,weapon(faction,kind),station.lower))
                    }
                    repeat(count){remaining.remove(kind)}
                    return true
                }
            }
            return false
        }
        plan.forEach{if(remaining.isNotEmpty())add(it)}
        // Fill missing budget on nearby solid armor with a deterministic
        // second pass. Preserve pairs when possible and keep the exact same
        // gun tier distribution as the other factions. No unsafe fallback.
        val span=deck.maxZ-deck.minZ
        val width=(deck.maxX-deck.minX)*.5f
        val middle=(deck.maxZ+deck.minZ)*.5f
        val r=plan.map{it.size}.sorted()[plan.size/2]*.82f
        while(remaining.isNotEmpty()){
            val kind=remaining.first()
            val pair=remaining.count{it==kind}>=2
            var found=false
            val ceiling=plan.filter{!it.lower}.minOf{it.ceiling}
            // Start with the exterior shoulder/ring instead of the cockpit.
            loop@for(lower in listOf(false,true))for(z in listOf(.20f,-.10f,.05f,-.25f,.32f,-.35f,.12f,-.18f)){
                for(x in listOf(.44f,.65f,.30f,.78f,.17f,.52f,.88f)){
                    if(!pair)continue
                    if(add(Station(width*x,middle+span*z,kind,r,true,lower,if(lower)Float.POSITIVE_INFINITY else ceiling),false)){
                        found=true;break@loop
                    }
                }
            }
            if(!found&&pair&&faction==1&&index>0){
                val inner=floatArrayOf(0f,1.24f,1.26f,1.35f,2.02f,2.18f)[index]
                val outer=floatArrayOf(0f,1.87f,2.35f,2.82f,3.42f,3.94f)[index]
                polar@for(lower in listOf(false,true))for(k in 2..14){
                    val angle=k*PI.toFloat()/16f
                    for(f in listOf(.45f,.60f,.30f,.75f)){
                        val rad=inner+(outer-inner)*f
                        if(add(Station(rad*sin(angle),rad*cos(angle),kind,r,true,lower),false)){
                            found=true;break@polar
                        }
                    }
                }
            }
            // Centerline individual guns are usable when a pair is not
            // possible, e.g. an unobstructed dorsal and ventral deck.
            if(!found){
                center@for(lower in listOf(true,false))for(z in listOf(.18f,-.03f,-.20f,.29f,-.30f,.06f)){
                    if(add(Station(0f,middle+span*z,kind,r,false,lower,if(lower)Float.POSITIVE_INFINITY else ceiling),true)){
                        found=true;break@center
                    }
                }
            }
            if(!found)break
        }
        mounts.forEach{appendWeapon(it,faces)}
        val radius=faces.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())}
        return ship.copy(faces=faces.toList(),radius=radius,hardpoints=mounts.toList())
    }

    /** Remove only the appended moving meshes. The fitted pedestals and
     * original hull remain, for flight models shared across all cameras. */
    fun hull(ship:Ship):Ship{
        val count=ship.hardpoints.sumOf{m->m.type?.let{ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size}?:0}
        return if(count==0)ship else ship.copy(faces=ship.faces.dropLast(count))
    }
    /** Re-audit the final mount list against the unmodified hull triangles.
     * Fitted pads have exactly 3 triangles per perimeter segment. */
    internal fun validPlacement(faction:Int,index:Int,ship:Ship):Boolean{
        val mounts=ship.hardpoints
        if(mounts.isEmpty())return budget(faction,index).isEmpty()
        val original=hull(ship).faces.dropLast(mounts.size*STEPS*3)
        val body=ship.copy(faces=original)
        val deck=Deck(original)
        val previous=mutableListOf<Fit>()
        for(m in mounts){
            val type=m.type?:return false
            val station=Station(m.x,m.z,type.mount,m.radius,false,m.inverted)
            val f=fit(deck,body,m.x,m.z,m.radius,station,previous,faction,index)?:return false
            if(abs(m.y-f.side*(f.deck+.46f*f.size))>.0001f)return false
            previous.add(f)
        }
        return true
    }

    /** Exact game-local muzzle transform shared with the articulated renderer. */
    fun muzzleLocal(m:Hardpoint,yaw:Float,pitch:Float):List<Vector3>{
        val type=m.type?:return emptyList()
        return type.tips.map{(x,z)->
            val p=Vector3(x*m.radius,0f,z*m.radius).rotate(Vector3.X,-pitch).rotate(Vector3.Y,yaw)
            if(m.inverted){p.x=-p.x;p.y=-p.y}
            p.add(m.x,m.y,m.z)
        }
    }
}
