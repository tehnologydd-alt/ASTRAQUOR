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

    /** Run only the quantities currently needed by the plan, in dependency
     * order. Existing final-stock and active blueprint reserves cannot be
     * spent to make another item. Missing raw materials remain mining tasks. */
    fun fulfill(goals:IntArray,cargo:IntArray,warehouse:IntArray,
        blueprint:Map<CargoItem,Int> = emptyMap()):Map<CargoItem,Int>{
        if(cargo===warehouse||cargo.size!=CargoItem.values().size||warehouse.size!=cargo.size||cargo.any{it<0}||warehouse.any{it<0})return emptyMap()
        if(goals.none{it>0}&&blueprint.isEmpty())return emptyMap()
        if(ProductionPlanner.calculate(goals,cargo,warehouse,blueprint).craft.isEmpty())return emptyMap()
        val reserved=ProductionPlanner.requirements(goals,blueprint)
        val made=linkedMapOf<CargoItem,Int>()
        for(item in ProductionPlanner.fabricationOrder){
            val need=ProductionPlanner.calculate(goals,cargo,warehouse,blueprint).craft[item]?:continue
            val recipe=ProductionPlanner.recipeFor(item)?:continue
            val batches=minOf(need/recipe.output,maxBatches(item,cargo,warehouse,reserved))
            if(batches<=0)continue
            val output=produce(item,batches,cargo,warehouse,reserved)
            if(output>0)made[item]=output
        }
        return made.toMap()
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
