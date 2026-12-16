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
    data class Frame(val index:Int,val sample:FleetTrialPath.Sample,val paused:Boolean,val finished:Boolean,val faction:Int=0,val civilian:Boolean=false)
    private var race=0
    private var civilian=false
    private val count get()=if(civilian)4 else FleetTrialPath.SHIPS
    private var active=false
    private var index=0
    private var seconds=0f
    private var paused=false
    private var finished=false
    @Synchronized fun start(faction:Int=0,civilian:Boolean=false){race=faction.coerceIn(0,3);this.civilian=civilian;active=true;index=0;seconds=0f;paused=false;finished=false}
    @Synchronized fun restart(){start(race,civilian)}
    @Synchronized fun stop(){active=false}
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
    private fun frame()=Frame(index,FleetTrialPath.sample(seconds),paused,finished,race,civilian)
}
