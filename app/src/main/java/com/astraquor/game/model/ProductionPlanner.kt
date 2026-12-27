package com.astraquor.game.model

import com.astraquor.game.model.CargoItem.*

data class ProductionRecipe(val output:Int,val inputs:Map<CargoItem,Int>)
data class ProductionPlan(val raw:Map<CargoItem,Int>,val craft:Map<CargoItem,Int>,val withdraw:Map<CargoItem,Int>){
    /** Serial workshop processing only; excludes mining, travel and energy pauses. */
    val processingMilliseconds:Long get()=craft.entries.sumOf{(item,quantity)->
        val recipe=ProductionPlanner.recipeFor(item)
        val rate=WorkshopSchedule.rate(item)
        if(recipe==null||rate==null)0L else ((quantity.toLong()+recipe.output-1)/recipe.output)*rate.milliseconds
    }
    val processingEnergy:Long get()=craft.entries.sumOf{(item,quantity)->
        val recipe=ProductionPlanner.recipeFor(item)
        val rate=WorkshopSchedule.rate(item)
        if(recipe==null||rate==null)0L else ((quantity.toLong()+recipe.output-1)/recipe.output)*rate.batchEnergy
    }
    val miningPriorities get()=raw.entries.sortedWith(compareByDescending<Map.Entry<CargoItem,Int>>{it.value}.thenBy{it.key.ordinal})
    // Conservative space budget: allows all planned receipts and intermediate output simultaneously.
    fun additionalVolume(group:CargoGroup):Long=listOf(raw,craft,withdraw).sumOf{map->map.entries.filter{it.key.group==group}.sumOf{it.key.litres.toLong()*it.value}}
    val additionalMass get()=listOf(raw,craft,withdraw).sumOf{map->map.entries.sumOf{it.key.kg.toLong()*it.value}}
    fun fitsAllStages(hold:CargoHold):Boolean{
        val unit=CargoHold.VOLUME_LIMIT/100
        val roundedShares=CargoGroup.values().sumOf{(hold.groupVolume(it)+additionalVolume(it)+unit-1)/unit}
        return roundedShares<=100&&hold.massKg+additionalMass<=CargoHold.MASS_LIMIT
    }
}
/** Single onboard blueprint catalogue and bill-of-materials expansion. Planning never mutates actual inventory. */
object ProductionPlanner{
    const val MAX_TARGET=1000
    private fun recipe(output:Int,vararg inputs:Pair<CargoItem,Int>)=ProductionRecipe(output,mapOf(*inputs))
    private val recipes=run{
        linkedMapOf(
            STEEL to recipe(1,IRON_ORE to 2),
            NICKEL_ALLOY to recipe(1,NICKEL_ORE to 2),
            COBALT_ALLOY to recipe(1,COBALT_ORE to 2),
            COPPER to recipe(1,COPPER_ORE to 2),
            SILICON to recipe(1,SILICON_ORE to 2),
            ASTRAQUOR_CRYSTAL to recipe(1,ASTRAQUOR_ORE to 2),
            CHIP to recipe(100,COPPER to 1,SILICON to 1),
            ARMOR_PANEL to recipe(2,STEEL to 2,NICKEL_ALLOY to 1),
            FRAME to recipe(1,STEEL to 2,NICKEL_ALLOY to 1),
            MOTOR to recipe(2,NICKEL_ALLOY to 1,COPPER to 1),
            DRILL to recipe(1,STEEL to 2,NICKEL_ALLOY to 1),
            CONTROL to recipe(10,CHIP to 40,COPPER to 1),
            CELL to recipe(4,COBALT_ALLOY to 1,ASTRAQUOR_CRYSTAL to 1),
            CONTAINER to recipe(2,STEEL to 1),
            MINING_DRONE to recipe(1,FRAME to 1,MOTOR to 2,DRILL to 1,CONTROL to 1,CELL to 1,CONTAINER to 1),
            REPAIR_DRONE to recipe(1,FRAME to 1,MOTOR to 1,CONTROL to 1,CELL to 1,ARMOR_PANEL to 1,CONTAINER to 1),
            PROBE to recipe(1,FRAME to 1,MOTOR to 2,CONTROL to 1,CELL to 1),
            LIGHT_FIGHTER to recipe(1,FRAME to 5,MOTOR to 2,CONTROL to 2,CELL to 2,ARMOR_PANEL to 5),
            HEAVY_FIGHTER to recipe(1,FRAME to 7,MOTOR to 4,CONTROL to 3,CELL to 4,ARMOR_PANEL to 11),
            MISSILE_LIGHT to recipe(10,STEEL to 1,CHIP to 10,CELL to 1),
            MISSILE_STANDARD to recipe(10,STEEL to 2,CONTROL to 2,CELL to 2),
            MISSILE_HEAVY to recipe(5,STEEL to 2,NICKEL_ALLOY to 1,CONTROL to 2,CELL to 2),
            MISSILE_ENERGY to recipe(5,COBALT_ALLOY to 1,CELL to 3,CONTROL to 2),
            MISSILE_EMP to recipe(5,COPPER to 1,CELL to 2,CONTROL to 2)
        )
    }
    val targets=listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.MINING_DRONE,CargoItem.REPAIR_DRONE,CargoItem.PROBE,CargoItem.LIGHT_FIGHTER,CargoItem.HEAVY_FIGHTER,
        CargoItem.FRAME,CargoItem.MOTOR,CargoItem.DRILL,CargoItem.CONTROL,CargoItem.CELL,CargoItem.CONTAINER,
        CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COBALT_ALLOY,CargoItem.COPPER,CargoItem.SILICON,CargoItem.ASTRAQUOR_CRYSTAL,CargoItem.MISSILE_LIGHT,CargoItem.MISSILE_STANDARD,CargoItem.MISSILE_HEAVY,CargoItem.MISSILE_ENERGY,CargoItem.MISSILE_EMP)
    fun recipeFor(item:CargoItem):ProductionRecipe?=recipes[item]
    val fabricationOrder get()=recipes.keys.toList()
    /** A blueprint's bill of materials is additive to the player's desired
     * stock, so assembling the technology cannot consume the planned reserve. */
    fun requirements(goals:IntArray,blueprint:Map<CargoItem,Int> = emptyMap()):IntArray{
        val items=CargoItem.values()
        return IntArray(items.size){i->
            goals.getOrElse(i){0}.coerceIn(0,MAX_TARGET)+(blueprint[items[i]]?:0).coerceIn(0,MAX_TARGET)
        }
    }
    fun calculate(goals:IntArray,onboard:IntArray,warehouse:IntArray,blueprint:Map<CargoItem,Int> = emptyMap()):ProductionPlan{
        val requirements=requirements(goals,blueprint)
        val stock=onboard.copyOf();val depot=warehouse.copyOf()
        val raw=linkedMapOf<CargoItem,Int>();val craft=linkedMapOf<CargoItem,Int>();val withdraw=linkedMapOf<CargoItem,Int>()
        fun take(item:CargoItem,quantity:Int):Int{
            val i=item.ordinal
            val local=minOf(quantity,stock[i].coerceAtLeast(0));stock[i]-=local
            val fromDepot=minOf(quantity-local,depot[i].coerceAtLeast(0));depot[i]-=fromDepot
            if(fromDepot>0)withdraw[item]=(withdraw[item]?:0)+fromDepot
            return quantity-local-fromDepot
        }
        fun need(item:CargoItem,quantity:Int){
            val missing=take(item,quantity)
            if(missing<=0)return
            val recipe=recipes[item]
            if(recipe==null){raw[item]=(raw[item]?:0)+missing;return}
            val batches=(missing+recipe.output-1)/recipe.output
            recipe.inputs.forEach{(ingredient,count)->need(ingredient,count*batches)}
            val made=batches*recipe.output
            craft[item]=(craft[item]?:0)+made
            stock[item.ordinal]+=made-missing
        }
        // Reserve all requested finished stock first, even when an item is also another recipe's input.
        val requested=CargoItem.values().filter{requirements[it.ordinal]>0}
        val deficits=requested.map{item->item to take(item,requirements[item.ordinal])}
        deficits.forEach{(item,missing)->if(missing>0)need(item,missing)}
        // Recipe order is topological, including shared ingredients used by several targets.
        val orderedCraft=recipes.keys.filter{craft.containsKey(it)}.associateWith{craft.getValue(it)}
        return ProductionPlan(raw.toMap(),orderedCraft,withdraw.toMap())
    }
    fun allocate(hold:CargoHold,plan:ProductionPlan):Boolean{
        val unit=CargoHold.VOLUME_LIMIT/100
        val groups=CargoGroup.values()
        val used=IntArray(groups.size){((hold.groupVolume(groups[it])+unit-1)/unit).coerceAtMost(101).toInt()}
        if(used.sum()>100)return false
        val required=IntArray(groups.size){((hold.groupVolume(groups[it])+plan.additionalVolume(groups[it])+unit-1)/unit).coerceAtMost(101).toInt()}
        val result=used.copyOf()
        var left=100-result.sum()
        // First reserve space for existing cargo and actual production needs.
        fun distribute(target:IntArray){
            while(left>0){
                val i=result.indices.maxByOrNull{target[it]-result[it]}?:break
                if(result[i]>=target[i])break
                result[i]++;left--
            }
        }
        distribute(required)
        distribute(CargoHold.DEFAULT_SHARES)
        return hold.configure(result)
    }
}
