package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.ShipScale
import kotlin.math.abs

/** Single service craft. Real repairs are applied only at the hull, not on launch.
 * Distances are carrier-local metres; path is reversed on recall. */
class RepairDrone{
    companion object{
        const val COUNT=1
        const val SPEED=90f
        const val LAUNCH_ENERGY=40
        const val WORK_ENERGY=30
        const val WORK_SECONDS=2f
        const val HULL_POINTS=120
        const val ARMOR_POINTS=180
        const val MAX_CYCLES=30
        fun repairStep(s:GameState):Int{
            if(s.hp<=0||s.battle||s.energy<WORK_ENERGY)return 0
            val hull=minOf(HULL_POINTS,(24800-s.hp).coerceAtLeast(0))
            val armor=if(hull==0)minOf(ARMOR_POINTS,(s.maxArmor-s.armor).coerceAtLeast(0)) else 0
            if(hull+armor==0)return 0
            s.energy-=WORK_ENERGY;s.hp+=hull;s.armor+=armor
            return hull+armor
        }
    }
    enum class Phase(val label:String){DOCKED("В ангаре"),OUTBOUND("Вылет"),WORK("Ремонт корпуса / брони"),RETURN("Возврат")}
    var phase=Phase.DOCKED
        private set
    val active get()=phase!=Phase.DOCKED
    var restored=0
        private set
    private var sector=""
    private var path=emptyList<Vector3>()
    private var lengths=floatArrayOf()
    private var distance=0f
    private var timer=0f
    private var cycles=0
    private var side=1
    val status get()=phase.label+(if(restored>0)" · восстановлено "+restored else "")
    private fun outsideX(side:Int,y:Float,z:Float):Float?{
        // Intersect a transverse ray with the actual carrier triangle mesh.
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
        if(active||s.pose.speed!=0||s.hp<=0||s.battle)return false
        val unit=ShipScale.sceneMetresPerUnit
        val inv=s.pose.rotation().conjugate()
        val rocks=s.survey.all(s.sector).map{r->inv.transform(Vector3((r.x-s.pose.x).toFloat(),(r.y-s.pose.y).toFloat(),(r.z-s.pose.z).toFloat())) to (r.radiusMetres+10f)}
        fun clear(a:Vector3,b:Vector3):Boolean{
            val delta=b.cpy().sub(a)
            return rocks.none{(center,r)->val t=(center.cpy().sub(a).dot(delta)/delta.len2().coerceAtLeast(.001f)).coerceIn(0f,1f);a.cpy().mulAdd(delta,t).dst2(center)<r*r}
        }
        val outside= maxOf(520f,ArkonM7.flightHull.faces.maxOf{maxOf(abs(it.a.x),abs(it.b.x),abs(it.c.x))}*unit+20f)
        var chosen:List<Vector3>?=null
        for(sign in listOf(1,-1)){
            val berth=CarrierHangar.berths.first{it.side==sign&&it.deck==0&&it.column==CarrierHangar.COLS-1&&it.row==1}
            val a=Vector3(berth.x*unit,(berth.y+.10f)*unit,berth.z*unit)
            val mouth=Vector3(sign*(CarrierHangar.OUTER+.15f)*unit,a.y,a.z)
            val exit=Vector3(sign*outside,a.y,a.z)
            // A clear external route to a point on the aft side armour.
            for(z in listOf(-2.8f,-3.5f,-4.2f)){
                val y=.15f
                val x=outsideX(sign,y,z)?:continue
                val work=Vector3(sign*(x*unit+4.4f),y*unit,z*unit)
                val approach=Vector3(sign*outside,work.y,work.z)
                val candidate=listOf(a,mouth,exit,approach,work)
                if(candidate.zipWithNext().all{(p,q)->clear(p,q)}){chosen=candidate;side=sign;break}
            }
            if(chosen!=null)break
        }
        path=chosen?:return false
        lengths=FloatArray(path.size)
        for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
        sector=s.sector;distance=0f;timer=0f;cycles=0;restored=0;phase=Phase.OUTBOUND
        return true
    }
    fun recall(){if(active)phase=Phase.RETURN}
    fun reset(){phase=Phase.DOCKED;path=emptyList();lengths=floatArrayOf();distance=0f;timer=0f;cycles=0;restored=0}
    fun advance(s:GameState,seconds:Float):Boolean{
        if(!active)return false
        if(s.hp<=0||s.sector!=sector){reset();return false}
        if(s.battle)recall()
        val dt=seconds.coerceIn(0f,.1f)
        when(phase){
            Phase.OUTBOUND->{distance=(distance+SPEED*dt).coerceAtMost(lengths.last());if(distance>=lengths.last()){phase=Phase.WORK;timer=WORK_SECONDS}}
            Phase.WORK->{
                if(s.hp>=24800&&s.armor>=s.maxArmor||s.energy<WORK_ENERGY){recall();return false}
                timer-=dt
                if(timer<=0f){
                    val points=repairStep(s)
                    if(points==0){recall();return false}
                    restored+=points;cycles++;timer=WORK_SECONDS
                    if(cycles>=MAX_CYCLES||s.hp>=24800&&s.armor>=s.maxArmor)recall()
                    return true
                }
            }
            Phase.RETURN->{distance=(distance-SPEED*dt).coerceAtLeast(0f);if(distance<=0f){phase=Phase.DOCKED;s.log("Ремонтный дрон в ангаре · восстановлено "+restored)}}
            Phase.DOCKED->Unit
        }
        return false
    }
    fun snapshot():MiningDroneSnapshot?{
        if(!active)return null
        val i=(1 until lengths.size).firstOrNull{distance<=lengths[it]}?:lengths.lastIndex
        val t=((distance-lengths[i-1])/(lengths[i]-lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        val p=path[i-1].cpy().lerp(path[i],t)
        val d=path[i].cpy().sub(path[i-1]).nor()
        if(phase==Phase.RETURN)d.scl(-1f)
        if(phase==Phase.WORK)d.set(-side.toFloat(),0f,0f)
        return MiningDroneSnapshot(0,p.x,p.y,p.z,d.x,d.y,d.z,phase==Phase.WORK,phase==Phase.OUTBOUND&&distance<lengths[2])
    }
}
