package com.astraquor.game.model

/** Real warehouse debit. No energy cost, no automatic resurrection. */
object HangarService{
    const val HULL_PER_PLATE=400
    fun repair(warehouse:IntArray,hull:Int,maxHull:Int):Int{
        if(hull<=0||hull>=maxHull)return 0
        val i=CargoItem.ARMOR_PANEL.ordinal
        val plates=minOf(warehouse[i].coerceAtLeast(0),(maxHull-hull+HULL_PER_PLATE-1)/HULL_PER_PLATE)
        if(plates<=0)return 0
        val restored=minOf(maxHull-hull,plates*HULL_PER_PLATE)
        warehouse[i]-=plates
        return restored
    }
    fun spendPlate(warehouse:IntArray):Boolean{
        val i=CargoItem.ARMOR_PANEL.ordinal
        if(warehouse[i]<=0)return false
        warehouse[i]--;return true
    }
    /** The existing planner's real recipe, executed atomically in warehouse stock. */
    fun produce(warehouse:IntArray,item:CargoItem):Boolean{
        if(item !in listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL))return false
        return M7Workshop.produce(item,1,IntArray(CargoItem.values().size),warehouse)>0
    }
}
