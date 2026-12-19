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
        val paired:Boolean=true,val lower:Boolean=false,val ceiling:Float=Float.POSITIVE_INFINITY,
        val axisAdapter:Boolean=false)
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
            // Off-axis guns stay on the armored annulus. A central gun
            // may also use a solid axial spoke/nose/keel; the complete
            // contact and sweep tests below still reject open space, glass
            // and engine interference. This matters on the open scout ring.
            if(abs(x)>.0001f&&(rad<inner+FOOT*r*.65f||rad>outer-FOOT*r*.65f))return null
            // Keep the carrier's paired side hangar mouths and their
            // approach corridor free of the entire turret sweep.
            if(index==4&&abs(x)>2.35f-SWEEP*r&&abs(z)<.66f+SWEEP*r)return null
        }
        // Do not enlarge the approved planform or cover another turntable.
        if(x-SWEEP*r<deck.minX||x+SWEEP*r>deck.maxX||z-SWEEP*r<deck.minZ||z+SWEEP*r>deck.maxZ)return null
        if(old.any{it.side==side&&hypot(it.x-x,it.z-z)<SWEEP*(it.size+r)})return null
        if(ship.nozzles.any{hypot(it.x-x,it.z-z)<it.radius+SWEEP*r})return null
        fun allowed(s:Surface)=s in armor||(side<0f&&s==Surface.DARK)
        val axial=station.axisAdapter&&abs(x)<.0001f
        val minCenter=if(axial).50f else .57f
        val minRim=if(axial).50f else .55f
        val center=deck.hit(x,z,side)?:return null
        if(!allowed(center.surface)||center.normalY<minCenter||center.y>station.ceiling)return null
        val rim=mutableListOf<Vector3>()
        var low=center.y;var high=center.y
        for(j in 0 until STEPS){
            val a=2f*PI.toFloat()*j/STEPS
            val xx=x+cos(a)*r*FOOT;val zz=z+sin(a)*r*FOOT
            val q=deck.hit(xx,zz,side)?:return null
            if(!allowed(q.surface)||q.normalY<minRim||q.y>station.ceiling)return null
            // No tiny islands of armor separated by an opening/glazing.
            val mid=deck.hit((x+xx)*.5f,(z+zz)*.5f,side)?:return null
            if(!allowed(mid.surface)||mid.normalY<minRim)return null
            low=minOf(low,q.y,mid.y);high=maxOf(high,q.y,mid.y)
            rim.add(Vector3(xx,side*q.y,zz))
        }
        if(high-low>r*(if(axial).85f else .68f))return null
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

    private fun pedestal(f:Fit,faction:Int,faces:MutableList<Face>,hatch:Boolean=false){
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
            tri(center,upper[k],upper[j],if(hatch) Surface.HATCH else material)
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

    /** The same weapon tier mix on both faces of the ship, except for
     * the explicitly single-turret Siran drone. Existing authored stations
     * remain preferences; both decks must independently pass the hull audit. */
    fun deckBudget(faction:Int,index:Int,lower:Boolean):List<MountClass>{
        val total=budget(faction,index)
        if(total.size==1)return if(lower)emptyList() else total
        return MountClass.values().flatMap{k->List(total.count{it==k}/2){k}}
    }

    /** Compact scouts/drones are not missile carriers. Larger hulls get
     * an upper armored launch bank only where a full footprint and internal
     * depth can be reserved. Four is a hard NPC limit, independent of M7. */
    fun missileLimit(length:Int):Int=when{
        length<40->0
        length<100->1
        length<300->2
        else->4
    }

    private fun missileDepth(deck:Deck,f:Fit):Boolean{
        // Check the opposite face across the whole footprint, not just its
        // center. Narrow fins, open rings and thin decorative panels fail.
        val points=f.rim+Vector3(f.x,f.side*f.deck,f.z)
        return points.all{v->
            val outer=deck.hit(v.x,v.z,1f)
            val inner=deck.hit(v.x,v.z,-1f)
            outer!=null&&inner!=null&&outer.y+inner.y>=f.size*2.5f
        }
    }

    fun install(faction:Int,index:Int,ship:Ship):Ship{
        val plan=plan(faction,index)
        if(plan.isEmpty())return ship
        val deck=Deck(ship.faces)
        val placed=mutableListOf<Fit>()
        val mounts=mutableListOf<Hardpoint>()
        val cells=mutableListOf<VektarFleet.MissileCell>()
        val faces=ship.faces.toMutableList()
        val span=deck.maxZ-deck.minZ
        val width=(deck.maxX-deck.minX)*.5f
        val middle=(deck.maxZ+deck.minZ)*.5f
        val base=plan.map{it.size}.sorted()[plan.size/2]
        val upperCeiling=plan.filter{!it.lower}.minOf{it.ceiling}

        // Build candidates from the original station layout first, followed
        // by sampled armor terraces. Ring hulls use polar coordinates too.
        fun candidates(lower:Boolean,kind:MountClass):List<Pair<Float,Float>>{
            val authored=plan.sortedBy{(if(it.lower==lower)0 else 2)+(if(it.kind==kind)0 else 1)}
            val points=mutableListOf<Pair<Float,Float>>()
            val offsets=(-5..5).flatMap{dx->(-5..5).map{dz->dx to dz}}
                .sortedBy{(dx,dz)->dx*dx+dz*dz}
            for((dx,dz) in offsets)for(p in authored){
                val x=abs(p.x)+dx*p.size*.75f
                if(x>=0f)points.add(x to (p.z+dz*p.size*.75f))
            }
            if(faction==1&&index>0){
                val inner=floatArrayOf(0f,1.24f,1.26f,1.35f,2.02f,2.18f)[index]
                val outer=floatArrayOf(0f,1.87f,2.35f,2.82f,3.42f,3.94f)[index]
                for(k in 0..32)for(f in listOf(.45f,.60f,.30f,.75f,.18f,.85f)){
                    val a=k*PI.toFloat()/32f
                    val r=inner+(outer-inner)*f
                    points.add(abs(r*sin(a)) to r*cos(a))
                }
            }
            for(z in 0..32)for(x in 0..20)
                points.add(width*x/20f to (middle+span*(z/32f-.5f)))
            return points.distinct()
        }
        fun place(p:Fit,kind:MountClass){
            placed.add(p);pedestal(p,faction,faces)
            mounts.add(Hardpoint("military_${faction}_${index}_${mounts.size}",p.x,
                p.side*(p.deck+.46f*p.size),p.z,p.size,weapon(faction,kind),p.side<0f))
        }
        data class Row(val kind:MountClass,val pair:Boolean)
        data class RowFit(val row:Row,val fits:List<Fit>){
            val z get()=fits.first().z
        }
        data class Query(val lower:Boolean,val x:Float,val z:Float,val radius:Float,val adapter:Boolean)
        val fitted=mutableMapOf<Query,Fit?>()
        fun checked(lower:Boolean,x:Float,z:Float,r:Float,adapter:Boolean):Fit?{
            val key=Query(lower,x,z,r,adapter)
            if(key !in fitted){
                val station=Station(x,z,MountClass.S,r,false,lower,
                    if(lower)Float.POSITIVE_INFINITY else upperCeiling,adapter)
                fitted[key]=fit(deck,ship,x,z,r,station,emptyList(),faction,index)
            }
            return fitted[key]
        }
        fun rowsFor(classes:List<MountClass>,splitPairs:Boolean):List<Row>{
            val result=mutableListOf<Row>()
            for(kind in MountClass.values().reversed()){
                var n=classes.count{it==kind}
                while(!splitPairs&&n>=2){result.add(Row(kind,true));n-=2}
                repeat(n){result.add(Row(kind,false))}
            }
            return result
        }
        fun orders(rows:List<Row>):List<List<Row>>{
            if(rows.size<=1)return listOf(rows)
            return rows.indices.flatMap{i->
                orders(rows.filterIndexed{j,_->j!=i}).map{listOf(rows[i])+it}
            }.distinct()
        }
        fun overlaps(a:Fit,b:Fit)=a.side==b.side&&hypot(a.x-b.x,a.z-b.z)<SWEEP*(a.size+b.size)
        val axialPoints=(0..180).map{0f to (deck.minZ+span*it/180f)}
        // Cache the original authored candidates by side and tier. Singles
        // use the exact ship centerline even on hulls with very narrow spines.
        val candidateCache=mutableMapOf<Pair<Boolean,MountClass>,List<Pair<Float,Float>>>()
        fun rowPoints(lower:Boolean,row:Row,r:Float,target:Float):List<Pair<Float,Float>>{
            val source=candidateCache.getOrPut(lower to row.kind){candidates(lower,row.kind)}
            val points=if(row.pair)source.filter{it.first>=max(SWEEP*r,width*.12f)}
                else (axialPoints+source.filter{abs(it.first)<.0001f}.map{0f to it.second}).distinct()
            return points.sortedBy{(x,z)->
                abs(z-target)/span+(if(row.pair)abs(x-width*.50f)/width*.24f else 0f)
            }
        }
        fun layout(lower:Boolean,rows:List<Row>,r:Float,gap:Float,adapter:Boolean):List<RowFit>?{
            val selected=mutableListOf<RowFit>()
            val targets=rows.indices.map{i->
                if(rows.size==1)middle+span*(if(rows[0].pair)0f else if(lower)-.18f else .18f)
                else middle+span*(.30f-.60f*i/(rows.size-1))
            }
            val options=rows.mapIndexed{i,row->rowPoints(lower,row,r,targets[i])}
            fun seek(depth:Int):Boolean{
                if(depth==rows.size)return true
                val row=rows[depth]
                var attempts=0
                val existing=selected.flatMap{it.fits}
                for((x,z) in options[depth]){
                    // The bow-to-stern row order cannot collapse into one
                    // small patch. Both guns in a mirror pair are one row.
                    if(selected.isNotEmpty()&&selected.last().z-z<gap)continue
                    val a=checked(lower,x,z,r,adapter&&!row.pair)?:continue
                    if(existing.any{overlaps(it,a)})continue
                    val fits=if(row.pair){
                        val b=checked(lower,-x,z,r,false)?:continue
                        if(existing.any{overlaps(it,b)}||overlaps(a,b)||abs(a.deck-b.deck)>r*.35f)continue
                        // Same pivot height on both sides. The pad bridges
                        // only a small surface-height difference; both feet
                        // have already passed the original armor test.
                        val y=max(a.deck,b.deck)
                        listOf(b.copy(deck=y),a.copy(deck=y))
                    }else listOf(a)
                    selected.add(RowFit(row,fits))
                    if(seek(depth+1))return true
                    selected.removeAt(selected.lastIndex)
                    if(++attempts>=16)break
                }
                return false
            }
            return if(seek(0))selected.toList() else null
        }
        // The single Siran drone turret is deliberately kept on its crown.
        if(budget(faction,index).size==1){
            val p=plan.single()
            val f=fit(deck,ship,p.x,p.z,p.size,p,placed,faction,index)
            if(f!=null)place(f,p.kind)
        }else{
            for(lower in listOf(false,true)){
                val classes=deckBudget(faction,index,lower)
                val normal=rowsFor(classes,false)
                val centerOnly=rowsFor(classes,true)
                val variants=(orders(normal)+orders(centerOnly)).distinct()
                var result:List<RowFit>?=null
                // Try the spacious bow/midship/stern plan at realistic
                // size first. Reduce spacing only to a tested minimum if
                // the specific hull has less exposed armor.
                solve@for(scales in listOf(listOf(1f,.85f,.70f,.55f),listOf(.45f,.35f,.28f)))
                    for(adapter in listOf(false,true))
                        for(gapFraction in listOf(.22f,.16f,.10f))
                            for(scale in scales){
                                for(rows in variants){
                                    if(rows.size>1&&(rows.size-1)*gapFraction>.75f)continue
                                    val candidate=layout(lower,rows,base*scale,span*gapFraction,adapter)
                                    if(candidate!=null){result=candidate;break@solve}
                                }
                            }
                // Never put an unpaired gun on a side merely to fill the
                // budget. A missing safe layout must fail the catalogue audit.
                result?.forEach{row->row.fits.forEach{place(it,row.row.kind)}}
            }
        }
        // Missiles are installed after gun fitting; never displace a turret.
        // A compact round armored hatch occupies its own checked clearance.
        val wanted=missileLimit(ship.lengthMeters)
        if(wanted>0){
            val r=base*.70f
            val station=Station(0f,0f,MountClass.S,r,false,false,upperCeiling)
            val points=candidates(false,MountClass.S)
            fun addCell(f:Fit){
                placed.add(f);pedestal(f,faction,faces,hatch=true)
                cells.add(VektarFleet.MissileCell(f.x,f.deck,f.z,f.size))
            }
            // Keep paired cells symmetric, with a centerline single only
            // if a pair is impossible or the hull is rated for one.
            for(scale in listOf(1f,.82f,.66f)){
                if(cells.size>=wanted)break
                for((x,z) in points){
                    if(cells.size>=wanted)break
                    val radius=r*scale
                    if(wanted-cells.size<2||x<SWEEP*radius)continue
                    val a=fit(deck,ship,x,z,radius,station,placed,faction,index)?:continue
                    val b=fit(deck,ship,-x,z,radius,station,placed+a,faction,index)?:continue
                    if(missileDepth(deck,a)&&missileDepth(deck,b)){addCell(b);addCell(a)}
                }
            }
            if(cells.size<wanted){
                for((x,z) in points){
                    if(cells.size>=wanted)break
                    val f=fit(deck,ship,x,z,r*.66f,station,placed,faction,index)?:continue
                    if(missileDepth(deck,f))addCell(f)
                }
            }
        }
        mounts.forEach{appendWeapon(it,faces)}
        val radius=faces.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())}
        return ship.copy(faces=faces.toList(),radius=radius,hardpoints=mounts.toList(),missileCells=cells.toList())
    }

    /** Remove only the appended moving meshes. The fitted pedestals and
     * original hull remain, for flight models shared across all cameras. */
    fun hull(ship:Ship):Ship{
        val count=ship.hardpoints.sumOf{m->m.type?.let{ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size}?:0}
        return if(count==0)ship else ship.copy(faces=ship.faces.dropLast(count))
    }
    /** Independent audit of actual installed pivots, not the requested
     * budget or preferred locations. All lateral mounts have one mirror
     * of the same type and size on the same face; all rows are separated. */
    internal fun symmetricLayout(ship:Ship):Boolean{
        val span=ship.longitudinalSpan
        val eps=.0001f
        for(lower in listOf(false,true)){
            val mounts=ship.hardpoints.filter{it.inverted==lower}
            for(m in mounts){
                if(abs(m.x)<=eps)continue
                val mirror=mounts.count{n->n!==m&&abs(n.x+m.x)<=eps&&abs(n.z-m.z)<=eps&&
                    abs(n.y-m.y)<=eps&&abs(n.radius-m.radius)<=eps&&n.type==m.type}
                if(mirror!=1)return false
            }
            val rows=mounts.map{it.z}.distinct().sorted()
            if(rows.zipWithNext().any{(a,b)->b-a<span*.099f})return false
        }
        return true
    }

    /** Re-audit the final mount list against the unmodified hull triangles.
     * Fitted pads have exactly 3 triangles per perimeter segment. */
    internal fun validPlacement(faction:Int,index:Int,ship:Ship):Boolean{
        val mounts=ship.hardpoints
        if(mounts.isEmpty())return budget(faction,index).isEmpty()
        if(!symmetricLayout(ship))return false
        val original=hull(ship).faces.dropLast((mounts.size+ship.missileCells.size)*STEPS*3)
        val body=ship.copy(faces=original)
        val deck=Deck(original)
        val previous=mutableListOf<Fit>()
        for(m in mounts){
            val type=m.type?:return false
            val station=Station(m.x,m.z,type.mount,m.radius,false,m.inverted,axisAdapter=abs(m.x)<.0001f)
            val f=fit(deck,body,m.x,m.z,m.radius,station,previous,faction,index)?:return false
            val actualDeck=f.side*m.y-.46f*f.size
            if(actualDeck<f.deck-.0001f||actualDeck-f.deck>f.size*.35f+.0001f)return false
            if(abs(m.x)<.0001f&&abs(actualDeck-f.deck)>.0001f)return false
            previous.add(f.copy(deck=actualDeck))
        }
        if(ship.missileCells.size>missileLimit(ship.lengthMeters))return false
        for(cell in ship.missileCells){
            val station=Station(cell.x,cell.z,MountClass.S,cell.radius,false)
            val f=fit(deck,body,cell.x,cell.z,cell.radius,station,previous,faction,index)?:return false
            if(abs(cell.y-f.deck)>.0001f||!missileDepth(deck,f))return false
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
