package com.astraquor.game.model

import kotlin.math.sqrt

/** One destruction event, in absolute metres; never attached to a disappearing entity. */
data class ShipExplosion(val id:Int,val x:Double,val y:Double,val z:Double,
    val lengthMetres:Float,val yaw:Float,val pitch:Float,val age:Float=0f){
    val scale get()=sqrt((lengthMetres/20f).coerceAtLeast(1f))
    val duration get()=(1.3f+scale*.85f).coerceAtMost(9f)
    val bursts get()=(1+scale.toInt()).coerceIn(2,10)
    val fragments get()=(12+scale*10f).toInt().coerceIn(22,100)
    val sound get()=when{lengthMetres<45f->"small";lengthMetres<140f->"medium";lengthMetres<350f->"large";else->"xl"}
}
