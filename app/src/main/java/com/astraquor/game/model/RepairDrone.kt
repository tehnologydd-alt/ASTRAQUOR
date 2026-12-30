package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.Quaternion
import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

/** Four independent service craft, one crew command. All distances are carrier-local metres.
 * Repair has no dependency on carrier energy. */
class RepairDrone{
    companion object{
        const val COUNT=4
        const val SPEED=90f
        const val WORK_SECONDS=2f
        const val SWEEP_SPEED=24f
        private const val SWEEP_SAMPLES=128
        const val HULL_POINTS=120
        const val ARMOR_POINTS=180
        // The approved mesh is normalized to a 5.6 m span.
        fun toolOffset()=Vector3(1.17f,-.44f,2.94f).scl(5.6f/5.63f)
        fun repairStep(s:GameState):Int{
            if(s.hp<=0||s.battle)return 0
            val hull=minOf(HULL_POINTS*(100+s.crew.bonus(CrewSkill.REPAIR))/100,(s.maxHull-s.hp).coerceAtLeast(0))
            val armor=if(hull==0)minOf(ARMOR_POINTS*(100+s.crew.bonus(CrewSkill.REPAIR))/100,(s.maxArmor-s.armor).coerceAtLeast(0)) else 0
            if(hull+armor==0)return 0
            if(!HangarService.spendPlate(s.warehouse))return 0
            s.hp+=hull;s.armor+=armor;s.reconcileHullDamage()
            if(hull+armor>0)s.crew.award(CrewMember.KRAMER,((hull+armor).toLong()/100).coerceAtLeast(1))
            return hull+armor
        }
    }
    val integrity=DroneHull(COUNT,1000)
    fun damage(id:Int,amount:Int):Boolean{if(!integrity.damage(id,amount))return false;if(integrity[id]==0)crew.firstOrNull{it.id==id}?.phase=Phase.DOCKED;return true}
    enum class Phase{OUTBOUND,WORK,RETURN,DOCKED}
    data class Snapshot(val flight:MiningDroneSnapshot,val impactX:Float,val impactY:Float,val impactZ:Float)
    private data class WorkPoint(val position:Vector3,val impact:Vector3)
    private class Sweep(val points:List<WorkPoint>,val lengths:FloatArray){
        val length get()=lengths.last()
        fun at(distance:Float):WorkPoint{
            val d=distance.coerceIn(0f,length)
            val i=(1 until lengths.size).firstOrNull{d<=lengths[it]}?:lengths.lastIndex
            val t=((d-lengths[i-1])/(lengths[i]-lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
            return WorkPoint(points[i-1].position.cpy().lerp(points[i].position,t),points[i-1].impact.cpy().lerp(points[i].impact,t))
        }
    }
    private class Craft(val id:Int,val side:Int,val path:List<Vector3>,val lengths:FloatArray,val sweep:Sweep){
        var phase=Phase.OUTBOUND
        var distance=0f
        var workDistance=0f
        var returningForward=false
        var timer=WORK_SECONDS
    }
    private val crew=mutableListOf<Craft>()
    private val sweepCache=mutableMapOf<Triple<Int,Int,Boolean>,Sweep>()
    val active get()=crew.any{it.phase!=Phase.DOCKED}
    val airborne get()=crew.count{it.phase!=Phase.DOCKED}
    val working get()=crew.count{it.phase==Phase.WORK}
    var restored=0
        private set
    private var sector=""
    private var externalTarget:ExternalTarget?=null
    interface ExternalTarget {
        fun position():Vector3?
        fun needsRepair():Boolean
        fun repair(points:Int):Int
    }
    val status get()=if(!active)"В ангаре: "+integrity.available+(if(restored>0)" · восстановлено "+restored else "")
        else "Вылет "+crew.count{it.phase==Phase.OUTBOUND}+" · ремонт "+working+" · возврат "+crew.count{it.phase==Phase.RETURN}+" · восстановлено "+restored
    private fun outsideX(side:Int,y:Float,z:Float):Float?{
        var outer=Float.NEGATIVE_INFINITY
        for(face in ArkonM7.flightHull.faces){
            val a=face.a;val b=face.b;val c=face.c
            val by=b.y-a.y;val bz=b.z-a.z;val cy=c.y-a.y;val cz=c.z-a.z
            val det=by*cz-bz*cy
            if(abs(det)<1e-8f)continue
            val dy=y-a.y;val dz=z-a.z
            val u=(dy*cz-dz*cy)/det;val v=(by*dz-bz*dy)/det
            if(u>=-1e-5f&&v>=-1e-5f&&u+v<=1.00001f){
                val x=(a.x+u*(b.x-a.x)+v*(c.x-a.x))*side
                if(x>outer)outer=x
            }
        }
        return if(outer.isFinite()&&outer>0f)outer else null
    }
    /** Two elongated loops per flank, with different longitudinal regions.
     * Every laser sample is projected onto the exterior of the actual mesh.
     * A small maximum envelope over nearby samples makes the tool carriage
     * clear protruding plates without following every sharp seam. */
    private fun sweep(side:Int,row:Int,compact:Boolean):Sweep?{
        val key=Triple(side,row,compact)
        sweepCache[key]?.let{return it}
        val unit=ShipScale.sceneMetresPerUnit
        val fore=row!=0
        val center=if(fore)3.75f else -3.65f
        val radius=1.75f*(if(compact).68f else 1f)
        val height=if(fore).28f else .41f
        val dir=Vector3(-side.toFloat(),0f,0f)
        val tool=Quaternion().setFromCross(Vector3.Z,dir).transform(toolOffset())
        val points=ArrayList<WorkPoint>(SWEEP_SAMPLES+1)
        for(i in 0 until SWEEP_SAMPLES){
            val angle=(i.toFloat()/SWEEP_SAMPLES*2f*PI.toFloat())+(if(fore)PI.toFloat() else 0f)
            val z=center+radius*cos(angle)
            val y=.035f+height*sin(angle)*(if(side<0)1f else -1f)
            val contactY=y*unit+tool.y
            val contactZ=z*unit+tool.z
            val x=outsideX(side,contactY/unit,contactZ/unit)?:return null
            val hit=Vector3(side*(x*unit+.22f),contactY,contactZ)
            points.add(WorkPoint(Vector3(side*(x*unit+12f),y*unit,z*unit),hit))
        }
        val safe=points.mapIndexed{i,p->
            val envelope=(-3..3).maxOf{j->abs(points[(i+j+SWEEP_SAMPLES)%SWEEP_SAMPLES].position.x)}
            WorkPoint(p.position.cpy().apply{x=side*envelope},p.impact)
        }
        val loop=safe+safe.first()
        val lengths=FloatArray(loop.size)
        for(i in 1 until loop.size)lengths[i]=lengths[i-1]+loop[i].position.dst(loop[i-1].position)
        return Sweep(loop,lengths).also{sweepCache[key]=it}
    }
    fun start(s:GameState):Boolean=startInternal(s,null)
    fun startExternal(s:GameState,target:ExternalTarget):Boolean=startInternal(s,target)
    private fun startInternal(s:GameState,target:ExternalTarget?):Boolean{
        if(active||integrity.available==0||s.pose.speed!=0)return false
        if(target==null&&(s.battle||s.hp<=0||s.hp>=s.maxHull&&s.armor>=s.maxArmor||s.warehouse[CargoItem.ARMOR_PANEL.ordinal]<=0)||target!=null&&(!target.needsRepair()||target.position()==null||s.warehouse[CargoItem.ARMOR_PANEL.ordinal]<=0))return false
        val unit=ShipScale.sceneMetresPerUnit
        val inv=s.pose.rotation().conjugate()
        val rocks=s.survey.all(s.sector).map{r->inv.transform(Vector3((r.x-s.pose.x).toFloat(),(r.y-s.pose.y).toFloat(),(r.z-s.pose.z).toFloat())) to (r.radiusMetres+10f)}
        fun clear(a:Vector3,b:Vector3):Boolean{
            val delta=b.cpy().sub(a)
            return rocks.none{(center,r)->val t=(center.cpy().sub(a).dot(delta)/delta.len2().coerceAtLeast(.001f)).coerceIn(0f,1f);a.cpy().mulAdd(delta,t).dst2(center)<r*r}
        }
        val extent=ArkonM7.flightHull.faces.maxOf{maxOf(abs(it.a.x),abs(it.b.x),abs(it.c.x))}*unit
        val outside=maxOf((CarrierHangar.OUTER+.45f)*unit,extent+22f)
        val planned=mutableListOf<Craft>()
        // Two independent doors per side; each craft services a separate
        // stretch of plating, tracing both its upper and lower flank.
        for(side in listOf(-1,1))for(row in listOf(0,2)){
            val id=(if(side<0)0 else 2)+(if(row==0)0 else 1)
            if(integrity[id]==0)continue
            val berth=CarrierHangar.berths.first{it.side==side&&it.deck==0&&it.column==CarrierHangar.COLS-1&&it.row==row}
            val a=Vector3(berth.x*unit,(berth.y+.10f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.15f)*unit,a.y,a.z)
            val lane=outside+if(row==0)0f else 18f
            val exit=Vector3(side*lane,a.y,a.z)
            var chosen:Craft?=null
            for(compact in listOf(false,true)){
                val sweep=if(target==null)sweep(side,row,compact)?:continue else {
                    val center=target.position()?:return false
                    val offset=Vector3(side*36f,(row-1)*8f,0f)
                    val p=center.cpy().add(offset)
                    val q=p.cpy().add(0f,0f,12f)
                    fun hit(from:Vector3)=from.cpy().sub(center).nor().scl(14f).add(center)
                    Sweep(listOf(WorkPoint(p,hit(p)),WorkPoint(q,hit(q)),WorkPoint(p.cpy(),hit(p))),floatArrayOf(0f,12f,24f))
                }
                val work=sweep.points.first().position
                val approach=Vector3(side*lane,work.y,work.z)
                val path=listOf(a,mouth,exit,approach,work)
                if(!path.zipWithNext().all{(p,q)->clear(p,q)})continue
                if(!sweep.points.zipWithNext().all{(p,q)->clear(p.position,q.position)})continue
                val lengths=FloatArray(path.size)
                for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
                chosen=Craft(id,side,path,lengths,sweep);break
            }
            planned.add(chosen?:return false)
        }
        if(planned.isEmpty())return false
        crew.clear();crew.addAll(planned);sector=s.sector;restored=0;externalTarget=target
        return true
    }
    private fun returnCraft(c:Craft){
        if(c.phase==Phase.DOCKED||c.phase==Phase.RETURN)return
        // Return along the shorter safe arc, rather than teleporting from
        // a moving work position to the initial ingress point.
        c.returningForward=c.phase==Phase.WORK&&c.workDistance>c.sweep.length*.5f
        c.phase=Phase.RETURN
    }
    fun recall(){crew.forEach(::returnCraft)}
    fun reset(){crew.clear();sector="";restored=0;externalTarget=null}
    private fun needsWork(s:GameState)=!s.battle&&s.hp>0&&
        (externalTarget?.let{it.position()!=null&&it.needsRepair()}?: (s.hp<s.maxHull||s.armor<s.maxArmor))&&s.warehouse[CargoItem.ARMOR_PANEL.ordinal]>0
    fun advance(s:GameState,seconds:Float):Boolean{
        if(!active)return false
        if(s.hp<=0||s.sector!=sector){reset();return false}
        if(!needsWork(s))recall()
        val dt=seconds.coerceIn(0f,.1f)
        var changed=false
        for(c in crew)when(c.phase){
            Phase.OUTBOUND->{
                c.distance=(c.distance+SPEED*dt).coerceAtMost(c.lengths.last())
                if(c.distance>=c.lengths.last()){c.phase=Phase.WORK;c.timer=WORK_SECONDS}
            }
            Phase.WORK->{
                c.workDistance=(c.workDistance+SWEEP_SPEED*dt)%c.sweep.length
                c.timer-=dt
                if(c.timer<=0f){
                    val target=externalTarget
                    val points=if(target==null)repairStep(s) else if(needsWork(s)&&HangarService.spendPlate(s.warehouse))
                        target.repair(HULL_POINTS*(100+s.crew.bonus(CrewSkill.REPAIR))/100) else 0
                    restored+=points;c.timer=WORK_SECONDS
                    if(points>0)changed=true
                    // The timer is only the interval between repairs, never a sortie limit.
                    if(!needsWork(s))returnCraft(c)
                }
            }
            Phase.RETURN->{
                if(c.workDistance>0f){
                    if(c.returningForward){
                        c.workDistance+=SPEED*dt
                        if(c.workDistance>=c.sweep.length)c.workDistance=0f
                    }else c.workDistance=(c.workDistance-SPEED*dt).coerceAtLeast(0f)
                }else{
                    c.distance=(c.distance-SPEED*dt).coerceAtLeast(0f)
                    if(c.distance<=0f)c.phase=Phase.DOCKED
                }
            }
            Phase.DOCKED->Unit
        }
        if(!needsWork(s))recall()
        if(!active)s.log("Ремонтная бригада в ангаре · восстановлено "+restored)
        return changed
    }
    fun serviceDocked(warehouse:IntArray):Int = (0 until COUNT).filter{id->crew.none{it.id==id&&it.phase!=Phase.DOCKED}}.sumOf{integrity.repairDocked(it,warehouse)}
    fun snapshots():List<Snapshot> = crew.filter{it.phase!=Phase.DOCKED}.map{c->
        val i=(1 until c.lengths.size).firstOrNull{c.distance<=c.lengths[it]}?:c.lengths.lastIndex
        val t=((c.distance-c.lengths[i-1])/(c.lengths[i]-c.lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        val p=c.path[i-1].cpy().lerp(c.path[i],t)
        val d=c.path[i].cpy().sub(c.path[i-1]).nor()
        if(c.phase==Phase.RETURN)d.scl(-1f)
        val onSweep=c.phase==Phase.WORK||c.phase==Phase.RETURN&&c.workDistance>0f
        val work=c.sweep.at(c.workDistance)
        if(onSweep){
            p.set(work.position)
            if(c.phase==Phase.WORK){if(externalTarget!=null)d.set(work.impact).sub(p).nor() else d.set(-c.side.toFloat(),0f,0f)}
            else{
                val next=if(c.returningForward)(c.workDistance+1f).coerceAtMost(c.sweep.length) else (c.workDistance-1f).coerceAtLeast(0f)
                d.set(c.sweep.at(next).position).sub(p).nor()
                if(d.len2()<.01f)d.set(-c.side.toFloat(),0f,0f)
            }
        }
        Snapshot(MiningDroneSnapshot(c.id,p.x,p.y,p.z,d.x,d.y,d.z,c.phase==Phase.WORK,c.phase==Phase.OUTBOUND&&c.distance<c.lengths[2],integrity[c.id],integrity.maxHull),work.impact.x,work.impact.y,work.impact.z)
    }
}
