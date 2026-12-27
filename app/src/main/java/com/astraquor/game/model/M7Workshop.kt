package com.astraquor.game.model

/** Actual carrier manufacturing. The planner and the workshop use the same
 * blueprints. Every batch is a single checked transaction from the two
 * onboard stores into the separate existing warehouse inventory. */
object M7Workshop{
    const val WAREHOUSE_MASS_LIMIT=5_000_000L
    const val WAREHOUSE_VOLUME_LIMIT=10_000_000L
    fun warehouseMass(warehouse:IntArray)=CargoItem.values().sumOf{it.kg.toLong()*warehouse[it.ordinal]}
    fun warehouseVolume(warehouse:IntArray)=CargoItem.values().sumOf{it.litres.toLong()*warehouse[it.ordinal]}
    fun canStore(item:CargoItem,count:Int,warehouse:IntArray):Boolean=
        count>0&&warehouse[item.ordinal]<=Int.MAX_VALUE-count&&
        warehouseMass(warehouse)+item.kg.toLong()*count<=WAREHOUSE_MASS_LIMIT&&
        warehouseVolume(warehouse)+item.litres.toLong()*count<=WAREHOUSE_VOLUME_LIMIT
    /** Simulate the actual warehouse-first debit before checking output space. */
    private fun fits(item:CargoItem,batches:Int,warehouse:IntArray,recipe:ProductionRecipe):Boolean{
        val mass=warehouseMass(warehouse)
        val volume=warehouseVolume(warehouse)
        var nextMass=mass+item.kg.toLong()*recipe.output*batches
        var nextVolume=volume+item.litres.toLong()*recipe.output*batches
        for((input,count) in recipe.inputs){
            val debit=minOf(warehouse[input.ordinal].toLong(),count.toLong()*batches)
            nextMass-=input.kg.toLong()*debit
            nextVolume-=input.litres.toLong()*debit
        }
        return nextMass<=maxOf(mass,WAREHOUSE_MASS_LIMIT)&&nextVolume<=maxOf(volume,WAREHOUSE_VOLUME_LIMIT)
    }
    fun stock(item:CargoItem,cargo:IntArray,warehouse:IntArray):Long=
        cargo[item.ordinal].coerceAtLeast(0).toLong()+warehouse[item.ordinal].coerceAtLeast(0).toLong()

    /** Same reservation-aware input stock as maxBatches; never mutates inventory. */
    data class MaterialAvailability(val item:CargoItem,val required:Long,val available:Long,val reserved:Long){
        val missing get()=(required-available).coerceAtLeast(0L)
    }
    fun materialsFor(item:CargoItem,batches:Int,cargo:IntArray,warehouse:IntArray,reserved:IntArray):List<MaterialAvailability>{
        if(batches<=0)return emptyList()
        val recipe=ProductionPlanner.recipeFor(item)?:return emptyList()
        return recipe.inputs.map{(input,count)->
            val held=reserved.getOrElse(input.ordinal){0}.coerceAtLeast(0).toLong()
            val available=(stock(input,cargo,warehouse)-held).coerceAtLeast(0L)
            MaterialAvailability(input,count.toLong()*batches,available,held)
        }
    }
    fun outputSpaceAvailable(item:CargoItem,warehouse:IntArray):Boolean{
        val recipe=ProductionPlanner.recipeFor(item)?:return false
        return fits(item,1,warehouse,recipe)
    }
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
        // A queued order is executed one batch at a time. Require space for
        // the next batch; later batches are checked again against real stock.
        if(limit>0&&!fits(item,1,warehouse,recipe))return 0
        return limit.coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
    }

    /** No partial debit when even one ingredient or output slot is unavailable. */
    fun produce(item:CargoItem,batches:Int,cargo:IntArray,warehouse:IntArray,
        reserved:IntArray=IntArray(CargoItem.values().size)):Int{
        if(batches<=0||batches>maxBatches(item,cargo,warehouse,reserved))return 0
        val recipe=ProductionPlanner.recipeFor(item)?:return 0
        if(!fits(item,batches,warehouse,recipe))return 0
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
