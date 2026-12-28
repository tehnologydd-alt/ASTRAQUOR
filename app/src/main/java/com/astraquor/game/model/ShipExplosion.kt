package com.astraquor.game.model

import kotlin.math.sqrt

/** One destruction event, in absolute metres; never attached to a disappearing entity. */
data class ShipExplosion(val id:Int,val x:Double,val y:Double,val z:Double,
    val lengthMetres:Float,val yaw:Float,val pitch:Float,val age:Float=0f,val energyBurst:Boolean=lengthMetres>=140f,
    val traffic:TrafficContact?=null,val combat:CombatTarget?=null,val player:Boolean=false){
    val collapseTime get()=if(energyBurst)(1.5f+scale*.12f).coerceAtMost(2.8f) else 0f
    val chargeTime get()=collapseTime*.82f
    val retainHull get()=energyBurst&&age<collapseTime
    val waveRadius get()=lengthMetres*4.5f
    fun crossesBurst(nextAge:Float)=energyBurst&&age<collapseTime&&nextAge>=collapseTime
    val scale get()=sqrt((lengthMetres/20f).coerceAtLeast(1f))
    val duration get()=if(energyBurst)collapseTime+(2.0f+scale*.45f).coerceAtMost(6f) else (1.3f+scale*.85f).coerceAtMost(9f)
    val bursts get()=(1+scale.toInt()).coerceIn(2,10)
    val fragments get()=(12+scale*10f).toInt().coerceIn(22,100)
    val sound get()=when{player||traffic?.hull?.size==ShipSizeClass.XL||combat?.shipClass?.let{it>=4}==true->"xl";energyBurst->"large";lengthMetres<45f->"small";lengthMetres<140f->"medium";lengthMetres<350f->"large";else->"xl"}
}
