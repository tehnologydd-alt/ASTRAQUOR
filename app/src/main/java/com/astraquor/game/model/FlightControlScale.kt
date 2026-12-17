package com.astraquor.game.model
import kotlin.math.abs
import kotlin.math.roundToInt
object FlightControlScale{
    fun command(y:Float,top:Float,bottom:Float,deadZone:Int=3):Int{
        if(!y.isFinite()||bottom<=top)return 0
        val v=(100f-200f*((y-top)/(bottom-top)).coerceIn(0f,1f)).roundToInt()
        return if(abs(v)<=deadZone)0 else v
    }
    fun position(command:Int,top:Float,bottom:Float)=top+(100-command.coerceIn(-100,100))/200f*(bottom-top)
}
