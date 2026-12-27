package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.CarrierHangar

/** One independent reconnaissance sortie, in carrier-local metres. */
private class ScoutSortie(private val id:Int,private val integrity:DroneHull) {
    companion object { const val SPEED=180f; const val CRUISE_SPEED=300000f; const val SCAN_SECONDS=5f; const val COST=60 }
    fun damage(amount:Int):Boolean{if(!integrity.damage(id,amount))return false;if(integrity[id]==0){reset();status="Разведчик уничтожен"};return true}
    enum class Phase(val label:String){ DOCKED("Ангар"), OUTBOUND("Вылет"), SCAN("Сканирование"), RETURN("Возврат") }
    var phase=Phase.DOCKED
        private set
    val active get()=phase!=Phase.DOCKED
    var status="Разведчик готов"
        private set
    private var anchor=FlightMotion.Pose()
    private var carrier=FlightMotion.Pose()
    private var homing:Vector3?=null
    private var homeDirection=Vector3.Z.cpy()
    fun updateCarrier(pose:FlightMotion.Pose){carrier=pose}
    private fun toAnchor(p:Vector3):Vector3=anchor.rotation().conjugate().transform(carrier.rotation().transform(p.cpy()).add((carrier.x-anchor.x).toFloat(),(carrier.y-anchor.y).toFloat(),(carrier.z-anchor.z).toFloat()))
    private fun toCarrier(p:Vector3):Vector3=carrier.rotation().conjugate().transform(anchor.rotation().transform(p.cpy()).add((anchor.x-carrier.x).toFloat(),(anchor.y-carrier.y).toFloat(),(anchor.z-carrier.z).toFloat()))
    private var sector=""
    private var path=emptyList<Vector3>()
    private var lengths=floatArrayOf()
    private var distance=0f
    private var timer=0f
    private var scannedWaypoint=0
    fun remainingPoints()=if(phase==Phase.OUTBOUND||phase==Phase.SCAN)path.drop(if(phase==Phase.SCAN)scannedWaypoint else scannedWaypoint+1) else emptyList()
    fun appendPoints(points:List<Vector3>){
        if(!active||points.isEmpty())return
        val route=path.toMutableList();route.addAll(points)
        path=route;lengths=FloatArray(path.size)
        for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
    }
    val accepting get()=phase==Phase.OUTBOUND||phase==Phase.SCAN
    private val total get()=lengths.lastOrNull()?:0f
    fun start(current:String,pose:FlightMotion.Pose,unit:Float,rocks:List<Deposit>,system:GalaxySystem,assigned:List<AltairSystem.Body>):Boolean {
        if(active||integrity[id]==0||pose.speed!=0)return false
        anchor=pose;carrier=pose;homing=null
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
        for(side in listOf(if(id%2==0)1 else -1,if(id%2==0)-1 else 1)){
            val berth=CarrierHangar.berths.filter{it.side==side&&it.column==CarrierHangar.COLS-1}.let{it[(id/2).coerceAtMost(it.lastIndex)]}
            val a=Vector3(berth.x*unit,(berth.y+.10f)*unit,berth.z*unit)
            val mouth=Vector3(side*(CarrierHangar.OUTER+.15f)*unit,a.y,a.z)
            val exit=Vector3(side*520f,a.y,a.z)
            for(z in listOf(if(id<2)900f else -900f,0f,if(id<2)-900f else 900f)){
                val candidate=listOf(a,mouth,exit,Vector3(side*1800f,300f,z))
                if(candidate.zipWithNext().all{(p,q)->clear(p,q)}){chosen=candidate;break}
            }
            if(chosen!=null)break
        }
        val departure=chosen?:return false
        val points=assigned.map{b->
            val v=inverse.transform(Vector3((b.x-pose.x).toFloat(),(b.y-pose.y).toFloat(),(b.z-pose.z).toFloat()))
            v.add(0f,(b.radius+35000.0).toFloat(),0f)
        }.toMutableList()
        val route=departure.toMutableList()
        route.add(Vector3(if(id%2==0)18000f else -18000f,300f,if(id<2)18000f else -18000f))
        while(points.isNotEmpty()){
            val next=points.minByOrNull{it.dst2(route.last())}?:break
            route.add(next);points.remove(next)
        }
        if(points.isEmpty()&&route.size==4)route.add(Vector3(if(id%2==0)35000f else -35000f,300f,if(id<2)35000f else -35000f))
        path=route
        lengths=FloatArray(path.size)
        for(i in 1 until path.size)lengths[i]=lengths[i-1]+path[i].dst(path[i-1])
        sector=current;distance=0f;timer=0f;scannedWaypoint=2;phase=Phase.OUTBOUND;status="Разведчик: вылет"
        return true
    }
    fun recall(){if(active&&phase!=Phase.RETURN){phase=Phase.RETURN;status="Разведчик: возврат"}}
    fun reset(){homing=null;phase=Phase.DOCKED;path=emptyList();lengths=floatArrayOf();distance=0f;timer=0f;status="Разведчик готов"}
    /** Returns true exactly once, when the scan is complete. */
    fun advance(dt:Float,current:String):Boolean {
        if(!active)return false
        if(current!=sector){reset();return false}
        val seconds=dt.coerceIn(0f,.1f)
        when(phase){
            Phase.OUTBOUND->{
                val next=(scannedWaypoint+1).coerceAtMost(lengths.lastIndex)
                val speed=if(distance<lengths[3])SPEED else CRUISE_SPEED
                distance=(distance+speed*seconds).coerceAtMost(if(distance<lengths[3])lengths[3] else lengths[next])
                if(distance>=lengths[next]){scannedWaypoint=next;phase=Phase.SCAN;timer=SCAN_SECONDS;status="Разведчик: обследование ${(next-3).coerceAtLeast(0)}/${lengths.lastIndex-3}"}
            }
            Phase.SCAN->{timer-=seconds;if(timer<=0f){if(distance>=total)recall() else {phase=Phase.OUTBOUND;status="Разведчик: дальняя разведка"};return true}}
            Phase.RETURN->{
                val p=homing?:routePosition().also{homing=it}
                val goal=toAnchor(path.first())
                val delta=goal.cpy().sub(p)
                val gap=delta.len()
                val step=(if(gap>2000f)CRUISE_SPEED else SPEED)*seconds
                if(gap<=step&&carrier.speed==0){reset();status="Разведчик в ангаре"}
                else if(gap>0.01f){homeDirection=delta.nor();p.mulAdd(homeDirection,minOf(step,gap))}
            }
            Phase.DOCKED->Unit
        }
        return false
    }
    fun serviceDocked(warehouse:IntArray)=if(!active)integrity.repairDocked(id,warehouse) else 0
    private fun routePosition():Vector3{
        val i=(1 until lengths.size).firstOrNull{distance<=lengths[it]}?:lengths.lastIndex
        val f=((distance-lengths[i-1])/(lengths[i]-lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        return path[i-1].cpy().lerp(path[i],f)
    }
    fun snapshot():MiningDroneSnapshot? {
        if(!active)return null
        val i=(1 until lengths.size).firstOrNull{distance<=lengths[it]}?:lengths.lastIndex
        val f=((distance-lengths[i-1])/(lengths[i]-lengths[i-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        val p=toCarrier(homing?:routePosition())
        val d=carrier.rotation().conjugate().transform(anchor.rotation().transform(if(phase==Phase.RETURN)homeDirection.cpy() else path[i].cpy().sub(path[i-1]).nor()))
        return MiningDroneSnapshot(id,p.x,p.y,p.z,d.x,d.y,d.z,false,phase==Phase.OUTBOUND&&distance<lengths[2],integrity[id],integrity.maxHull)
    }
}

/** Four independent scout sorties with disjoint assignments. */
class ScoutDrone {
    companion object { const val COST=60; const val COUNT=4; const val SPEED=180f; const val CRUISE_SPEED=300000f; const val SCAN_SECONDS=5f }
    val integrity=DroneHull(COUNT,650)
    enum class Phase(val label:String){ DOCKED("Ангар"), OUTBOUND("Разведка"), SCAN("Сканирование"), RETURN("Возврат") }
    private val units=List(COUNT){ScoutSortie(it,integrity)}
    val airborne get()=units.count{it.active}
    val active get()=airborne>0
    val phase get()=when{units.any{it.phase==ScoutSortie.Phase.SCAN}->Phase.SCAN;units.any{it.phase==ScoutSortie.Phase.OUTBOUND}->Phase.OUTBOUND;active->Phase.RETURN;else->Phase.DOCKED}
    val status get()="Разведчики: "+units.count{it.active}+" / "+COUNT+" в полёте · "+phase.label
    var reports:List<MiningDroneSnapshot> = emptyList()
        private set
    fun start(current:String,pose:FlightMotion.Pose,unit:Float,rocks:List<Deposit>,system:GalaxySystem,maxCount:Int=COUNT):Boolean{
        if(active||pose.speed!=0)return false
        val available=units.indices.filter{integrity[it]>0}.take(maxCount.coerceAtLeast(0))
        if(available.isEmpty())return false
        val groups=available.associateWith{mutableListOf<AltairSystem.Body>()}
        val inverse=pose.rotation().conjugate()
        for(b in system.bodies){
            val v=inverse.transform(Vector3((b.x-pose.x).toFloat(),(b.y-pose.y).toFloat(),(b.z-pose.z).toFloat()))
            val quadrant=(if(v.x>=0)0 else 1)+(if(v.z>=0)0 else 2)
            groups.getValue(if(quadrant in available)quadrant else available.minByOrNull{groups.getValue(it).size}!!).add(b)
        }
        for(i in available)if(!units[i].start(current,pose,unit,rocks,system,groups.getValue(i))){reset();return false}
        return active
    }
    fun updateCarrier(pose:FlightMotion.Pose){units.forEach{it.updateCarrier(pose)}}
    fun advance(dt:Float,current:String):Boolean{
        reports=units.mapNotNull{if(it.advance(dt,current))it.snapshot() else null}
        return reports.isNotEmpty()
    }
    fun recall(){units.forEach{it.recall()}}
    fun reset(){units.forEach{it.reset()};reports=emptyList()}
    fun damage(amount:Int)=damage(units.indices.firstOrNull{units[it].active}?:units.indices.firstOrNull{integrity[it]>0}?:0,amount)
    fun damage(id:Int,amount:Int):Boolean{
        val u=units.getOrNull(id)?:return false
        val remaining=u.remainingPoints()
        if(!u.damage(amount))return false
        if(integrity[id]==0){
            val survivors=units.filter{it.accepting}
            if(survivors.isNotEmpty())remaining.forEachIndexed{i,p->survivors[i%survivors.size].appendPoints(listOf(p))}
        }
        return true
    }
    fun serviceDocked(warehouse:IntArray)=units.sumOf{it.serviceDocked(warehouse)}
    fun snapshots()=units.mapNotNull{it.snapshot()}
    fun snapshot()=snapshots().firstOrNull()
}
