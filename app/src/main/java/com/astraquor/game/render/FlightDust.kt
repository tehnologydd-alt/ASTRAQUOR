package com.astraquor.game.render

import com.astraquor.game.model.FlightMotion
import com.badlogic.gdx.math.Vector3
import kotlin.math.exp
import kotlin.random.Random

/** A bounded, world-aligned local dust field. It is a visual reference only:
 * actual ship translation drives parallax, no thrust/camera inputs are changed. */
internal class FlightDust(count:Int=260,private val extent:Float=18f){
    val points=Array(count){Vector3()}
    val drift=Vector3()
    private val desired=Vector3()
    private val shift=Vector3()
    private var previous:FlightMotion.Pose?=null
    init{reset()}
    fun reset(){
        val random=Random(1218)
        for(p in points)p.set((random.nextFloat()*2f-1f)*extent,(random.nextFloat()*2f-1f)*extent,(random.nextFloat()*2f-1f)*extent)
        previous=null;drift.setZero()
    }
    private fun wrap(n:Float):Float{
        val span=extent*2f
        return ((n+extent)%span+span)%span-extent
    }
    /** Coordinates are in hull-radius units. Amplify small real motion so
     * slow thrust is readable without pretending the ship itself accelerates. */
    fun advance(pose:FlightMotion.Pose,seconds:Float,metresPerRadius:Float){
        val last=previous
        previous=pose
        if(last==null||seconds<=0f||metresPerRadius<=0f)return
        desired.set((pose.x-last.x).toFloat(),(pose.y-last.y).toFloat(),(pose.z-last.z).toFloat())
        val metres=desired.len()
        if(!metres.isFinite()||metres>metresPerRadius*4f){
            reset();previous=pose;return
        }
        val speed=metres/seconds
        val gain=1f+95f/(1f+speed/70f)
        desired.scl(-gain/(metresPerRadius*seconds)).limit(14f)
        // Suppress interpolation jitter without adding apparent motion at rest.
        if(metres<.0001f&&pose.speed==0)drift.setZero()
        else drift.lerp(desired,1f-exp(-12f*seconds))
        if(drift.isZero)return
        shift.set(drift).scl(seconds)
        for(p in points)p.set(wrap(p.x+shift.x),wrap(p.y+shift.y),wrap(p.z+shift.z))
    }
}
