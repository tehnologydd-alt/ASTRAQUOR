package com.astraquor.game.model

/** Per-airframe integrity, independent of sortie state and carrier energy. */
class DroneHull(val count:Int,val maxHull:Int){
    private val values=IntArray(count){maxHull}
    var dirty=false
        private set
    operator fun get(id:Int)=values[id]
    val available get()=values.count{it>0}
    fun restore(id:Int,hp:Int){values[id]=hp.coerceIn(0,maxHull)}
    fun fresh(){values.fill(maxHull);dirty=true}
    internal fun replaceLost(quantity:Int):Int{
        val slots=values.indices.filter{values[it]==0}.take(quantity.coerceAtLeast(0))
        slots.forEach{values[it]=maxHull}
        if(slots.isNotEmpty())dirty=true
        return slots.size
    }
    fun damage(id:Int,amount:Int):Boolean{
        if(id !in values.indices||amount<=0||values[id]==0)return false
        values[id]=(values[id]-amount).coerceAtLeast(0);dirty=true;return true
    }
    fun repairDocked(id:Int,warehouse:IntArray):Int{
        if(id !in values.indices)return 0
        val points=HangarService.repair(warehouse,values[id],maxHull)
        if(points>0){values[id]+=points;dirty=true}
        return points
    }
    fun consumeChange():Boolean{val changed=dirty;dirty=false;return changed}
}
