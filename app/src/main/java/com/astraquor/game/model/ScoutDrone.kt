package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.CarrierHangar

/** One independent reconnaissance sortie, in carrier-local metres. */
class ScoutDrone {
    companion object { const val SPEED=180f; const val SCAN_SECONDS=5f; const val COST=60 }
    val integrity=DroneHull(1,650)
    fun damage(amount:Int):Boolean{if(!integrity.damage(0,amount))return false;if(integrity[0]==0){reset();status="Разведчик уничтожен"};return true}
    enum class Phase(val label:String){ DOCKED("Ангар"), OUTBOUND("Вылет"), SCAN("Сканирование"), RETURN("Возврат") }
    var phase=Phase.DOCKED
        private set
    val active get()=phase!=Phase.DOCKED
    var status="Разведчик готов"
        private set
    private var sector=""
    private var path=emptyList<Vector3>()
    private var lengths=floatArrayOf()
    private var distance=0f
    private var timer=0f
    private val total get()=lengths.lastOrNull()?:0f
    fun start(current:String,pose:FlightMotion.Pose,unit:Float,rocks:List<Deposit>):Boolean {
        if(active||integrity.available==0||pose.speed!=0)return false
        val inverse=pose.rotation().conjugate()
        val obstacles=rocks.map{r->inverse.transform(Vector3((r.x-pose.x).toFloat(),(r.y-pose.y).toFloat(),(r.z-pose.z).toFloat())) to (r.radiusMetres+20f)}
        fun clear(a:Vector3,b:Vector3):Boolean {
            val delta=b.cpy().sub(a)
            return obstacles.none{(center,r)->
                val t=(center.cpy().sub(a).dot(delta)/delta.len2().coerceAtLeast(.001f)).coerceIn(0f,1f)
                a.cpy().mulAdd(delta,t).dst2(center)<r*r
            }
        }
        var chosen:List<Vector3>?=null
        for(side in listOf(1,-1)){
            val berth=CarrierHangar.berths.first{it.side==side&&it.column==CarrierHangar.COLS-1}
            val a=Vector3(berth.x*unit,(berth.y+.10f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.15f)*unit,a.y,a.z)
            val exit=Vector3(side*520f,a.y,a.z)
            for(z in listOf(0f,900f,-900f)){
                val candidate=listOf(a,mouth,exit,Vector3(side*1800f,300f,z))
                if(candidate.zipWithNext().all{(p,q)->clear(p,q)}){chosen=candidate;break}
            }
            if(chosen!=null)break
        }
        path=chosen?:return false
        lengths=FloatArray(path.size)
        for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
        sector=current;distance=0f;timer=0f;phase=Phase.OUTBOUND;status="Разведчик: вылет"
        return true
    }
    fun recall(){if(active&&phase!=Phase.RETURN){phase=Phase.RETURN;status="Разведчик: возврат"}}
    fun reset(){phase=Phase.DOCKED;path=emptyList();lengths=floatArrayOf();distance=0f;timer=0f;status="Разведчик готов"}
    /** Returns true exactly once, when the scan is complete. */
    fun advance(dt:Float,current:String):Boolean {
        if(!active)return false
        if(current!=sector){reset();return false}
        val seconds=dt.coerceIn(0f,.1f)
        when(phase){
            Phase.OUTBOUND->{distance=(distance+SPEED*seconds).coerceAtMost(total);if(distance>=total){phase=Phase.SCAN;timer=SCAN_SECONDS;status="Разведчик: сканирование"}}
            Phase.SCAN->{timer-=seconds;if(timer<=0f){recall();return true}}
            Phase.RETURN->{distance=(distance-SPEED*seconds).coerceAtLeast(0f);if(distance<=0f){reset();status="Разведчик в ангаре"}}
            Phase.DOCKED->Unit
        }
        return false
    }
    fun serviceDocked(warehouse:IntArray)=if(!active)integrity.repairDocked(0,warehouse) else 0
    fun snapshot():MiningDroneSnapshot? {
        if(!active)return null
        val i=(1 until lengths.size).firstOrNull{distance<=lengths[it]}?:lengths.lastIndex
        val f=((distance-lengths[i-1])/(lengths[i]-lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        val p=path[i-1].cpy().lerp(path[i],f)
        val d=path[i].cpy().sub(path[i-1]).nor()
        if(phase==Phase.RETURN)d.scl(-1f)
        return MiningDroneSnapshot(0,p.x,p.y,p.z,d.x,d.y,d.z,false,phase==Phase.OUTBOUND&&distance<lengths[2],integrity[0],integrity.maxHull)
    }
}
