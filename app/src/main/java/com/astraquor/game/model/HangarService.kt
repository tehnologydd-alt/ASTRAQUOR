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
        val (output,inputs)=when(item){
            CargoItem.STEEL->1 to mapOf(CargoItem.IRON_ORE to 2)
            CargoItem.NICKEL_ALLOY->1 to mapOf(CargoItem.NICKEL_ORE to 2)
            CargoItem.ARMOR_PANEL->2 to mapOf(CargoItem.STEEL to 2,CargoItem.NICKEL_ALLOY to 1)
            else->return false
        }
        if(inputs.any{warehouse[it.key.ordinal]<it.value}||warehouse[item.ordinal]>Int.MAX_VALUE-output)return false
        inputs.forEach{(k,n)->warehouse[k.ordinal]-=n}
        warehouse[item.ordinal]+=output;return true
    }
}
