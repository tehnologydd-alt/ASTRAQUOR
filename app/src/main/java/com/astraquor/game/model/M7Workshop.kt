package com.astraquor.game.model

/** Actual carrier manufacturing. The planner and the workshop use the same
 * blueprints. Every batch is a single checked transaction from the two
 * onboard stores into the separate existing warehouse inventory. */
object M7Workshop{
    fun stock(item:CargoItem,cargo:IntArray,warehouse:IntArray):Long=
        cargo[item.ordinal].coerceAtLeast(0).toLong()+warehouse[item.ordinal].coerceAtLeast(0).toLong()

    fun maxBatches(item:CargoItem,cargo:IntArray,warehouse:IntArray,
        reserved:IntArray=IntArray(CargoItem.values().size)):Int{
        val recipe=ProductionPlanner.recipeFor(item)?:return 0
        if(cargo===warehouse||cargo.size!=CargoItem.values().size||warehouse.size!=cargo.size||reserved.size!=cargo.size||
            cargo.any{it<0}||warehouse.any{it<0})return 0
        var limit=(Int.MAX_VALUE-warehouse[item.ordinal])/recipe.output.toLong()
        for((input,count) in recipe.inputs){
            val free=(stock(input,cargo,warehouse)-reserved[input.ordinal].coerceAtLeast(0)).coerceAtLeast(0)
            limit=minOf(limit,free/count)
        }
        return limit.coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
    }

    /** No partial debit when even one ingredient or output slot is unavailable. */
    fun produce(item:CargoItem,batches:Int,cargo:IntArray,warehouse:IntArray,
        reserved:IntArray=IntArray(CargoItem.values().size)):Int{
        if(batches<=0||batches>maxBatches(item,cargo,warehouse,reserved))return 0
        val recipe=ProductionPlanner.recipeFor(item)?:return 0
        for((input,count) in recipe.inputs){
            val i=input.ordinal
            val total=count.toLong()*batches
            val fromWarehouse=minOf(total,warehouse[i].toLong()).toInt()
            warehouse[i]-=fromWarehouse
            cargo[i]-=(total-fromWarehouse).toInt()
        }
        val made=recipe.output*batches
        warehouse[item.ordinal]+=made
        return made
    }

    /** Consume an already built packed airframe, never the raw materials for
     * repairing a survivor. Caller first checks a real empty hangar berth. */
    fun consumePacked(item:CargoItem,quantity:Int,cargo:IntArray,warehouse:IntArray):Boolean{
        if(quantity<=0||cargo===warehouse||cargo.size!=CargoItem.values().size||warehouse.size!=cargo.size||
            cargo[item.ordinal]<0||warehouse[item.ordinal]<0||stock(item,cargo,warehouse)<quantity)return false
        val fromWarehouse=minOf(quantity,warehouse[item.ordinal])
        warehouse[item.ordinal]-=fromWarehouse
        cargo[item.ordinal]-=quantity-fromWarehouse
        return true
    }
}
