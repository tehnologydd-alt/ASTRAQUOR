package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.CarrierHangar

/** One independent reconnaissance sortie, in carrier-local metres. */
class ScoutDrone {
    companion object { const val SPEED=180f; const val CRUISE_SPEED=300000f; const val SCAN_SECONDS=5f; const val COST=60 }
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
    private var scannedWaypoint=0
    private val total get()=lengths.lastOrNull()?:0f
    fun start(current:String,pose:FlightMotion.Pose,unit:Float,rocks:List<Deposit>,system:GalaxySystem):Boolean {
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
        val departure=chosen?:return false
        val points=system.bodies.map{b->
            val v=inverse.transform(Vector3((b.x-pose.x).toFloat(),(b.y-pose.y).toFloat(),(b.z-pose.z).toFloat()))
            v.add(0f,(b.radius+35000.0).toFloat(),0f)
        }.toMutableList()
        val route=departure.toMutableList()
        while(points.isNotEmpty()){
            val next=points.minByOrNull{it.dst2(route.last())}?:break
            route.add(next);points.remove(next)
        }
        path=route
        lengths=FloatArray(path.size)
        for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
        sector=current;distance=0f;timer=0f;scannedWaypoint=3;phase=Phase.OUTBOUND;status="Разведчик: вылет"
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
            Phase.OUTBOUND->{
                val next=(scannedWaypoint+1).coerceAtMost(lengths.lastIndex)
                val speed=if(distance<lengths[3])SPEED else CRUISE_SPEED
                distance=(distance+speed*seconds).coerceAtMost(lengths[next])
                if(distance>=lengths[next]){scannedWaypoint=next;phase=Phase.SCAN;timer=SCAN_SECONDS;status="Разведчик: обследование ${(next-3).coerceAtLeast(0)}/${lengths.lastIndex-3}"}
            }
            Phase.SCAN->{timer-=seconds;if(timer<=0f){if(distance>=total)recall() else {phase=Phase.OUTBOUND;status="Разведчик: дальняя разведка"};return true}}
            Phase.RETURN->{distance=(distance-(if(distance>lengths[3])CRUISE_SPEED else SPEED)*seconds).coerceAtLeast(0f);if(distance<=0f){reset();status="Разведчик в ангаре"}}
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
