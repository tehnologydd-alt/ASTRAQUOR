package com.astraquor.game.model

import kotlin.math.*

/** Provisional local cruise balance. No world-time acceleration or teleport. */
object CruiseDrive{
    const val SPEED_MULTIPLIER=8f
    const val ACCEL_MULTIPLIER=12f
    const val BRAKE_MULTIPLIER=6f
    const val ENERGY_MULTIPLIER=3f
    const val MIN_DISTANCE=8000.0
    const val EXIT_DISTANCE=2500.0
    fun boostProfile(base:FlightProfile,bonus:Int=0)=base.copy(forward=base.forward*SPEED_MULTIPLIER*(1f+bonus/100f),
        acceleration=base.acceleration*ACCEL_MULTIPLIER,braking=base.braking*BRAKE_MULTIPLIER)
    fun exitProfile(base:FlightProfile,speed:Int)=if(speed>base.forward*1.02f)
        base.copy(acceleration=base.acceleration*ACCEL_MULTIPLIER,braking=base.braking*BRAKE_MULTIPLIER)
        else base
    fun cruiseSpeed(base:FlightProfile,remaining:Double):Double{
        val v=base.forward.toDouble()
        val a=base.acceleration*ACCEL_MULTIPLIER
        val room=(remaining-EXIT_DISTANCE).coerceAtLeast(0.0)
        return min(v*SPEED_MULTIPLIER,sqrt(v*v+2*a*room*.52))
    }
    fun effectIntensity(speed:Int,normal:Float,engaged:Boolean):Float{
        val excess=(speed/normal.coerceAtLeast(1f)-1f).coerceAtLeast(0f)
        return max(if(engaged).18f else 0f,(excess/(SPEED_MULTIPLIER-1)).coerceIn(0f,1f))
    }
}
