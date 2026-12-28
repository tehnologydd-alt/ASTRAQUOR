package com.astraquor.game.render

import com.astraquor.game.model.FlightMotion
import kotlin.math.*

/** Small timestamped history between Android's variable-rate simulation and
 * the GL render thread. Interpolate at a fixed presentation delay, not by
 * an FPS-dependent chase of the most recently delivered position. */
class FlightPoseTimeline(private val delayNanos:Long=100_000_000L){
    private data class Sample(val time:Long,val pose:FlightMotion.Pose)
    private val history=ArrayList<Sample>(32)
    private var sector:String?=null
    @Synchronized fun push(name:String,pose:FlightMotion.Pose,time:Long){
        val last=history.lastOrNull()
        if(sector!=name||last==null||time<last.time||time-last.time>350_000_000L||
            discontinuity(last.pose,pose)){
            history.clear();sector=name
        }
        if(history.lastOrNull()?.time==time)history.removeAt(history.lastIndex)
        history.add(Sample(time,pose))
        while(history.size>32||history.size>1&&time-history[0].time>500_000_000L)history.removeAt(0)
    }
    @Synchronized fun sample(name:String,now:Long):FlightMotion.Pose?{
        if(sector!=name||history.isEmpty())return null
        val time=now-delayNanos
        if(time<=history.first().time)return history.first().pose
        if(time>=history.last().time)return history.last().pose
        for(i in 1 until history.size){
            val b=history[i]
            if(time>b.time)continue
            val a=history[i-1]
            val alpha=((time-a.time).toDouble()/(b.time-a.time)).coerceIn(0.0,1.0)
            return FlightPoseSmoothing.interpolate(a.pose,b.pose,alpha)
        }
        return history.last().pose
    }
    private fun discontinuity(a:FlightMotion.Pose,b:FlightMotion.Pose):Boolean{
        val distance=hypot(hypot(b.x-a.x,b.y-a.y),b.z-a.z)
        return distance>maxOf(2000.0,maxOf(abs(a.speed.toDouble()),abs(b.speed.toDouble()))*.5)
    }
}
