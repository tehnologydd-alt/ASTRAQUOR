package com.astraquor.game.model

/** A completed sortie relays identification data, never a combat alert.
 * Moving contacts are temporary; scientific discoveries are kept separately. */
class ScoutRecon{
    companion object{
        const val RANGE_METRES=35_000.0
        const val REPORT_SECONDS=120f
    }
    private var sector=""
    private val ships=mutableMapOf<Int,Float>()

    fun record(current:String,origin:TrafficPoint,contacts:List<TrafficContact>):Int{
        if(sector!=current)clear()
        sector=current
        contacts.filter{it.hullFraction>0f&&it.position.distance(origin)<=RANGE_METRES}
            .forEach{ships[it.id]=REPORT_SECONDS}
        return ships.size
    }
    fun knows(current:String,id:Int)=sector==current&&(ships[id]?:0f)>0f
    fun advance(dt:Float,current:String){
        if(current!=sector){clear();return}
        val step=dt.coerceIn(0f,.1f)
        ships.keys.toList().forEach{id->val left=(ships[id]?:0f)-step;if(left<=0f)ships.remove(id) else ships[id]=left}
    }
    fun clear(){sector="";ships.clear()}
}
