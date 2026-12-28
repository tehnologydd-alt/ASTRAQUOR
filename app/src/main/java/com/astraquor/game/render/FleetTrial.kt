package com.astraquor.game.render

import kotlin.math.*

/** Isolated, repeatable visual flight trial. Uses normalized display units;
 * these are not the eventual flight physics or class balance. */
object FleetTrialPath {
    const val DURATION=25f
    const val SHIPS=6
    private const val STEP=.05f
    data class Sample(val time:Float,val phase:String,val speed:Int,val yaw:Float,
        val pitch:Float,val roll:Float,val x:Float,val y:Float,val z:Float)
    private fun smooth(t:Float):Float{val k=t.coerceIn(0f,1f);return k*k*(3f-2f*k)}
    private fun speed(t:Float)=when{
        t<5f->900f*smooth(t/5f)
        t<10f->900f
        t<15f->900f-300f*smooth((t-10f)/5f)
        t<20f->600f
        else->600f*(1f-smooth((t-20f)/5f))
    }
    private fun yaw(t:Float)=when{
        t<10f->0f
        t<15f->90f*smooth((t-10f)/5f)
        t<20f->90f-135f*smooth((t-15f)/5f)
        else->-45f
    }
    private fun pitch(t:Float)=if(t in 15f..20f)-18f*sin((t-15f)/5f*PI.toFloat()) else 0f
    private fun roll(t:Float)=when{
        t in 10f..15f->-32f*sin((t-10f)/5f*PI.toFloat())
        t in 15f..20f->38f*sin((t-15f)/5f*PI.toFloat())
        else->0f
    }
    private val positions=Array(501){FloatArray(3)}.also{path->
        for(i in 1..500){
            val t=(i-.5f)*STEP
            val a=yaw(t)*PI.toFloat()/180f
            val elevation=-pitch(t)*PI.toFloat()/180f
            val step=speed(t)/900f*.48f*STEP
            path[i][0]=path[i-1][0]+sin(a)*cos(elevation)*step
            path[i][1]=path[i-1][1]+sin(elevation)*step
            path[i][2]=path[i-1][2]+cos(a)*cos(elevation)*step
        }
    }
    fun sample(seconds:Float):Sample{
        val t=seconds.coerceIn(0f,DURATION)
        val index=(t/STEP).toInt().coerceIn(0,499)
        val f=(t/STEP-index).coerceIn(0f,1f)
        fun pos(i:Int)=positions[index][i]+(positions[index+1][i]-positions[index][i])*f
        val phase=when{
            t<5f->"Разгон"
            t<10f->"Максимальная тяга"
            t<15f->"Поворот с креном"
            t<20f->"Обратный манёвр и набор высоты"
            else->"Торможение"
        }
        return Sample(t,phase,speed(t).roundToInt(),yaw(t),pitch(t),roll(t),pos(0),pos(1),pos(2))
    }
}

/** UI issues commands, GL thread advances time. No reference to GameState. */
class FleetTrial {
    enum class Inspection { AUTO,TOP,BOTTOM }
    data class Frame(val index:Int,val sample:FleetTrialPath.Sample,val paused:Boolean,val finished:Boolean,val faction:Int=0,val civilian:Boolean=false,val inspection:Inspection=Inspection.AUTO,val configuration:Int=0,val loadout:com.astraquor.game.model.NpcLoadout?=null)
    private var race=0
    private var civilian=false
    private val count get()=if(civilian)CivilianFleet.COUNT else FleetTrialPath.SHIPS
    private var inspection=Inspection.AUTO
    private var configuration=0
    private var active=false
    private var index=0
    private var seconds=0f
    private var paused=false
    private var finished=false
    @Synchronized fun start(faction:Int=0,civilian:Boolean=false){race=faction.coerceIn(0,3);this.civilian=civilian;active=true;index=0;seconds=0f;paused=false;finished=false;inspection=Inspection.AUTO;configuration=0}
    @Synchronized fun restart(){start(race,civilian)}
    @Synchronized fun stop(){active=false}
    @Synchronized fun cycleInspection(){if(active)inspection=Inspection.values()[(inspection.ordinal+1)%Inspection.values().size]}
    @Synchronized fun nextConfiguration(){if(active)configuration=(configuration+1)%9}
    @Synchronized fun togglePause(){if(active&&!finished)paused=!paused}
    @Synchronized fun next(){
        if(!active||finished)return
        advanceShip()
    }
    private fun advanceShip(){
        if(index==count-1){seconds=FleetTrialPath.DURATION;finished=true}
        else{index++;seconds=0f}
    }
    @Synchronized fun advance(dt:Float):Frame?{
        if(!active)return null
        if(!paused&&!finished){
            seconds+=dt.coerceIn(0f,.10f)
            if(seconds>=FleetTrialPath.DURATION)advanceShip()
        }
        return frame()
    }
    @Synchronized fun snapshot():Frame?=if(active)frame() else null
    private fun frame():Frame{
        val loadout=if(configuration==0)null else com.astraquor.game.model.NpcShipyard.commission(
            20000+configuration,com.astraquor.game.model.FleetHullKey(race,civilian,index))
        val sample=FleetTrialPath.sample(seconds)
        // T3 tests a complete launch, work and recovery cycle in place.
        val displayed=if(civilian&&index==CivilianFleet.MINER_T3)
            sample.copy(phase="Проверка добывающего ангара",speed=0,yaw=0f,pitch=0f,roll=0f,x=0f,y=0f,z=0f) else sample
        return Frame(index,displayed,paused,finished,race,civilian,inspection,configuration,loadout)
    }
}

/** Repeatable fire demonstration on both decks. No combat damage or player
 * inventory is changed. Every physical barrel participates in the test. */
object FleetWeaponTrial {
    data class Trace(val slot:Int,val type:com.astraquor.game.model.TurretType,val from:com.badlogic.gdx.math.Vector3,
        val to:com.badlogic.gdx.math.Vector3,val phase:Float)
    data class Sample(val lower:Boolean,val aims:List<com.astraquor.game.model.TurretRig.Aim>,
        val traces:List<Trace>)
    fun sample(ship:VektarFleet.Ship,seconds:Float,body:VektarFleet.Ship=ship,civilianIndex:Int?=null):Sample{
        val time=seconds.coerceIn(0f,FleetTrialPath.DURATION)
        val lower=time>=12.5f&&ship.hardpoints.any{it.inverted}
        val t=if(lower)time-12.5f else if(time>=12.5f)time-12.5f else time
        val traces=mutableListOf<Trace>()
        val aims=ship.hardpoints.mapIndexed{i,m->
            if(m.type==null)return@mapIndexed com.astraquor.game.model.TurretRig.Aim()
            val active=m.inverted==lower&&time<FleetTrialPath.DURATION
            val yaw=if(active)-170f+340f*(t/12.5f).coerceIn(0f,1f) else 0f
            val pitch=if(active)15f+25f*sin(t*.46f).let{it*it} else 0f
            com.astraquor.game.model.TurretRig.Aim(yaw,pitch,active)
        }.toMutableList()
        for((i,m) in ship.hardpoints.withIndex()){
            val type=m.type?:continue
            val aim=aims[i]
            val cycle=(t-i*.13f).coerceAtLeast(0f)%1.45f
            if(!aim.aligned||t<.4f+i*.13f||cycle>=.30f)continue
            val direction=com.badlogic.gdx.math.Vector3(0f,0f,1f)
                .rotate(com.badlogic.gdx.math.Vector3.X,-aim.pitch).rotate(com.badlogic.gdx.math.Vector3.Y,aim.yaw)
            if(m.inverted){direction.x=-direction.x;direction.y=-direction.y}
            val tips=MilitaryArmament.muzzleLocal(m,aim.yaw,aim.pitch)
            val target=com.badlogic.gdx.math.Vector3(m.x,m.y,m.z).mulAdd(direction,ship.radius*1.35f+3f*m.radius)
            if(!ShipFireClearance.clear(body,i,ship.hardpoints,aims,target,tips,civilianIndex))continue
            val recoil=(1f-cycle/.30f)*.12f
            aims[i]=aim.copy(recoil=recoil)
            for(tip in tips){
                val origin=tip.cpy().mulAdd(direction,-recoil*m.radius)
                traces.add(Trace(i,type,origin,target.cpy(),cycle/.30f))
            }
        }
        return Sample(lower,aims,traces)
    }
}
