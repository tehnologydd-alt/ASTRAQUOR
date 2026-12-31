package com.astraquor.game.model

/** Opening thresholds only; the enemy fit and accepted campaign never scale with M7. */
object CampaignReadiness {
    data class Requirement(val rating:Int,val hull:Int,val armor:Int,val turrets:Int=0,val fighters:Int=0)
    // Existing mission IDs are stable for save compatibility; this is their narrative order.
    val order=listOf(1,2,6,5,4,3)
    fun requirement(id:Int):Requirement?=when(id){
        1->Requirement(25,70,40,4)
        2->Requirement(40,90,75,6,2)
        6->Requirement(50,90,80,8,4)
        5->Requirement(40,80,65)
        4->Requirement(45,85,70)
        3->Requirement(45,85,70)
        else->null
    }
    fun missing(id:Int,rating:Int,hull:Int,armor:Int,turrets:Int,fighters:Int):List<String>{
        val req=requirement(id)?:return emptyList()
        return buildList{
            if(rating<req.rating)add("Боевой рейтинг: "+rating+" / "+req.rating)
            if(hull<req.hull)add("Корпус: "+hull+"% / "+req.hull+"%")
            if(armor<req.armor)add("Броня: "+armor+"% / "+req.armor+"%")
            if(turrets<req.turrets)add("Установленные турели: "+turrets+" / "+req.turrets)
            if(fighters<req.fighters)add("Боеспособные истребители: "+fighters+" / "+req.fighters)
        }
    }
}
