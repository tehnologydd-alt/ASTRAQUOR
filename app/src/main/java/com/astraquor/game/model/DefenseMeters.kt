package com.astraquor.game.model

/** HUD values: armor and structure share one bar; shield has its own capacity. */
object DefenseMeters {
    fun hullArmor(hull:Float,maxHull:Int,armor:Int,maxArmor:Int):Float {
        val h=maxHull.coerceAtLeast(1)
        val a=maxArmor.coerceAtLeast(0)
        return ((hull.coerceIn(0f,h.toFloat())+armor.coerceIn(0,a))/(h.toFloat()+a)).coerceIn(0f,1f)
    }
    fun shield(value:Int,capacity:Int):Float? =
        if(capacity>0)(value.toFloat()/capacity).coerceIn(0f,1f) else null
}
