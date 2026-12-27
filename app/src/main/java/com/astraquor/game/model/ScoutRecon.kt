package com.astraquor.game.model

/** A completed sortie relays identification data, never a combat alert.
 * Moving contacts are temporary; scientific discoveries are kept separately. */
class ScoutRecon{
    companion object{
        const val RANGE_METRES=35_000.0
        const val REPORT_SECONDS=120f
    }
    private var sector=""
    private var remaining=0f
    private val ships=mutableSetOf<Int>()

    fun record(current:String,origin:TrafficPoint,contacts:List<TrafficContact>):Int{
        if(sector!=current)clear()
        sector=current;remaining=REPORT_SECONDS
        contacts.filter{it.hullFraction>0f&&it.position.distance(origin)<=RANGE_METRES}
            .forEach{ships.add(it.id)}
        return ships.size
    }
    fun knows(current:String,id:Int)=sector==current&&remaining>0f&&id in ships
    fun advance(dt:Float,current:String){
        if(current!=sector){clear();return}
        remaining=(remaining-dt.coerceIn(0f,.1f)).coerceAtLeast(0f)
        if(remaining<=0f)clear()
    }
    fun clear(){sector="";remaining=0f;ships.clear()}
}
