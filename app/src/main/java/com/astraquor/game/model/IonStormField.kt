package com.astraquor.game.model

import kotlin.math.*

/** Local plasma interference, independent of the scientific reward ledger.
 * The outer observation band (10.5–12 km) only drains energy in small pulses.
 * Strong inner discharges strip shields, never produce free crystals or damage hull. */
class IonStormField {
    data class Local(val site:ResearchSite,val distance:Double,val strength:Float){
        val shieldStress get()=((SHIELD_RANGE-distance)/(SHIELD_RANGE-ResearchSite.SAFE_CLEARANCE)).coerceIn(0.0,1.0).toFloat()
    }
    data class Discharge(val energy:Int,val shield:Int)
    private var currentId:Int?=null
    private var elapsed=0f
    private var count=0
    private var flashTime=0f
    val flashing get()=flashTime>0f
    fun reset(){currentId=null;elapsed=0f;count=0;flashTime=0f}

    fun advance(field:Local?,seconds:Float):Discharge?{
        if(field==null){reset();return null}
        if(currentId!=field.site.systemId){reset();currentId=field.site.systemId}
        val dt=seconds.takeIf{it.isFinite()}?.coerceIn(0f,.1f)?:0f
        flashTime=(flashTime-dt).coerceAtLeast(0f)
        elapsed+=dt
        // Deterministic but non-uniform intervals. Energy recovery remains possible
        // in the outer observation band even with the basic reactor.
        val interval=if(count==0)2.0f else 2.9f+((field.site.systemId+count*7)%5)*.18f
        if(elapsed<interval)return null
        elapsed-=interval;count++;flashTime=.85f
        val energy=(92f*field.strength).roundToInt().coerceAtLeast(1)
        val shield=(160f*field.shieldStress).roundToInt()
        return Discharge(energy,shield)
    }

    companion object{
        const val RANGE=18_000.0
        const val SHIELD_RANGE=10_500.0
        const val OBSERVE_DISTANCE=11_250.0
        fun local(sites:List<ResearchSite>,pose:FlightMotion.Pose):Local?=
            sites.asSequence().filter{it.kind==ResearchKind.ION_STORM}.mapNotNull{site->
                val distance=site.body.surfaceDistance(pose)
                if(distance>=RANGE)null else{
                    val fraction=((RANGE-distance)/(RANGE-ResearchSite.SAFE_CLEARANCE)).coerceIn(0.0,1.0)
                    Local(site,distance,(fraction*fraction).toFloat())
                }
            }.maxByOrNull{it.strength}
    }
}
