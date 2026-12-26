package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.Quaternion
import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.abs

/** Four independent service craft, one crew command. All distances are carrier-local metres.
 * Repair has no dependency on carrier energy. */
class RepairDrone{
    companion object{
        const val COUNT=4
        const val SPEED=90f
        const val WORK_SECONDS=2f
        const val HULL_POINTS=120
        const val ARMOR_POINTS=180
        const val MAX_CYCLES=30
        // The approved mesh is normalized to a 5.6 m span.
        fun toolOffset()=Vector3(1.17f,-.44f,2.94f).scl(5.6f/5.63f)
        fun repairStep(s:GameState):Int{
            if(s.hp<=0||s.battle)return 0
            val hull=minOf(HULL_POINTS*(100+s.crew.bonus(CrewSkill.REPAIR))/100,(s.maxHull-s.hp).coerceAtLeast(0))
            val armor=if(hull==0)minOf(ARMOR_POINTS*(100+s.crew.bonus(CrewSkill.REPAIR))/100,(s.maxArmor-s.armor).coerceAtLeast(0)) else 0
            if(hull+armor==0)return 0
            if(!HangarService.spendPlate(s.warehouse))return 0
            s.hp+=hull;s.armor+=armor
            if(hull+armor>0)s.crew.award(CrewMember.KRAMER,((hull+armor).toLong()/100).coerceAtLeast(1))
            return hull+armor
        }
    }
    val integrity=DroneHull(COUNT,1000)
    fun damage(id:Int,amount:Int):Boolean{if(!integrity.damage(id,amount))return false;if(integrity[id]==0)crew.firstOrNull{it.id==id}?.phase=Phase.DOCKED;return true}
    enum class Phase{OUTBOUND,WORK,RETURN,DOCKED}
    data class Snapshot(val flight:MiningDroneSnapshot,val impactX:Float,val impactY:Float,val impactZ:Float)
    private class Craft(val id:Int,val side:Int,val path:List<Vector3>,val lengths:FloatArray,val impact:Vector3){
        var phase=Phase.OUTBOUND
        var distance=0f
        var timer=WORK_SECONDS
        var cycles=0
    }
    private val crew=mutableListOf<Craft>()
    val active get()=crew.any{it.phase!=Phase.DOCKED}
    val airborne get()=crew.count{it.phase!=Phase.DOCKED}
    val working get()=crew.count{it.phase==Phase.WORK}
    var restored=0
        private set
    private var sector=""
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
    fun start(s:GameState):Boolean{
        if(active||integrity.available==0||s.pose.speed!=0||s.hp<=0||s.battle||s.hp>=s.maxHull&&s.armor>=s.maxArmor)return false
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
        // Two separate doors per side, one fore and one aft work station. No shared berth.
        for(side in listOf(-1,1))for(row in listOf(0,2)){
            val id=(if(side<0)0 else 2)+(if(row==0)0 else 1)
            if(integrity[id]==0)continue
            val berth=CarrierHangar.berths.first{it.side==side&&it.deck==0&&it.column==CarrierHangar.COLS-1&&it.row==row}
            val a=Vector3(berth.x*unit,(berth.y+.10f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.15f)*unit,a.y,a.z)
            val lane=outside+if(row==0)0f else 18f
            val exit=Vector3(side*lane,a.y,a.z)
            val dir=Vector3(-side.toFloat(),0f,0f)
            val tool=Quaternion().setFromCross(Vector3.Z,dir).transform(toolOffset())
            var chosen:Craft?=null
            // Work on opposite ends, on the upper flank so repair is visible from the chase camera.
            val stations=if(row==0)listOf(-2.8f,-3.5f,-4.2f) else listOf(3.1f,4.45f,5.65f)
            for(z in stations){
                val y=.42f
                val contactY=y*unit+tool.y
                val contactZ=z*unit+tool.z
                val x=outsideX(side,contactY/unit,contactZ/unit)?:continue
                val hit=Vector3(side*(x*unit+.22f),contactY,contactZ)
                // Stand off 12 m from the plating, allowing a visible tool-to-hull laser.
                val work=Vector3(side*(x*unit+12f),y*unit,z*unit)
                val approach=Vector3(side*lane,work.y,work.z)
                val path=listOf(a,mouth,exit,approach,work)
                if(!path.zipWithNext().all{(p,q)->clear(p,q)})continue
                val lengths=FloatArray(path.size)
                for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
                chosen=Craft(id,side,path,lengths,hit);break
            }
            // All four launch together or none if a route is obstructed.
            planned.add(chosen?:return false)
        }
        if(planned.isEmpty())return false
        crew.clear();crew.addAll(planned);sector=s.sector;restored=0
        return true
    }
    fun recall(){crew.filter{it.phase!=Phase.DOCKED}.forEach{it.phase=Phase.RETURN}}
    fun reset(){crew.clear();sector="";restored=0}
    fun advance(s:GameState,seconds:Float):Boolean{
        if(!active)return false
        if(s.hp<=0||s.sector!=sector){reset();return false}
        if(s.battle||s.warehouse[CargoItem.ARMOR_PANEL.ordinal]<=0||s.hp>=s.maxHull&&s.armor>=s.maxArmor)recall()
        val dt=seconds.coerceIn(0f,.1f)
        var changed=false
        for(c in crew)when(c.phase){
            Phase.OUTBOUND->{
                c.distance=(c.distance+SPEED*dt).coerceAtMost(c.lengths.last())
                if(c.distance>=c.lengths.last()){c.phase=Phase.WORK;c.timer=WORK_SECONDS}
            }
            Phase.WORK->{
                c.timer-=dt
                if(c.timer<=0f){
                    val points=repairStep(s)
                    restored+=points;c.cycles++;c.timer=WORK_SECONDS
                    if(points>0)changed=true
                    if(points==0||c.cycles>=MAX_CYCLES)c.phase=Phase.RETURN
                }
            }
            Phase.RETURN->{
                c.distance=(c.distance-SPEED*dt).coerceAtLeast(0f)
                if(c.distance<=0f)c.phase=Phase.DOCKED
            }
            Phase.DOCKED->Unit
        }
        if(s.hp>=s.maxHull&&s.armor>=s.maxArmor)recall()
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
        if(c.phase==Phase.WORK)d.set(-c.side.toFloat(),0f,0f)
        Snapshot(MiningDroneSnapshot(c.id,p.x,p.y,p.z,d.x,d.y,d.z,c.phase==Phase.WORK,c.phase==Phase.OUTBOUND&&c.distance<c.lengths[2],integrity[c.id],integrity.maxHull),c.impact.x,c.impact.y,c.impact.z)
    }
}
