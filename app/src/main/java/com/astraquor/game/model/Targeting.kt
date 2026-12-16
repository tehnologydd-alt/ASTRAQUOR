package com.astraquor.game.model

/** Training encounter coordinates use the bridge renderer's local units.
 * IDs, damage and selection are independent of camera projection. */
data class CombatTarget(val id:Int,val name:String,val x:Float,val y:Float,val z:Float,
    val hp:Int=16500,val maxHp:Int=16500){
    val distanceSquared get()=x*x+y*y+z*z
}
data class TargetMark(val id:Int,val x:Float,val y:Float,val radiusX:Float,val radiusY:Float,
    val distance:Float)
class Targeting {
    private var items=initial()
    var manualId:Int?=null
        private set
    val targets:List<CombatTarget> get()=items
    val selected:CombatTarget? get()=items.firstOrNull{it.id==manualId&&it.hp>0}
        ?:items.filter{it.hp>0}.minWithOrNull(compareBy<CombatTarget>{it.distanceSquared}.thenBy{it.id})
    fun begin(){if(items.none{it.hp>0})items=initial();manualId=null}
    fun auto(){manualId=null}
    fun select(id:Int):Boolean{
        if(items.none{it.id==id&&it.hp>0})return false
        manualId=id;return true
    }
    /** A complete combo stays on its original target; never leaks damage
     * onto the next automatically selected enemy. */
    fun damage(id:Int,amount:Int):Boolean{
        val old=items.firstOrNull{it.id==id&&it.hp>0}?:return false
        val next=old.copy(hp=(old.hp-amount.coerceIn(0,old.hp)).coerceAtLeast(0))
        items=items.map{if(it.id==id)next else it}
        if(next.hp==0&&manualId==id)manualId=null
        return next.hp==0
    }
    companion object {
        private fun initial()=listOf(
            CombatTarget(1,"Вектар 01",0f,3.2f,27f),
            CombatTarget(2,"Вектар 02",9.8f,4.8f,35f),
            CombatTarget(3,"Вектар 03",-10.5f,4.1f,37f))
        fun hit(marks:List<TargetMark>,x:Float,y:Float):Int?=marks.filter{
            val dx=(x-it.x)/it.radiusX.coerceAtLeast(.001f)
            val dy=(y-it.y)/it.radiusY.coerceAtLeast(.001f)
            dx*dx+dy*dy<=1f
        }.minWithOrNull(compareBy<TargetMark>{it.distance}.thenBy{it.id})?.id
    }
}
