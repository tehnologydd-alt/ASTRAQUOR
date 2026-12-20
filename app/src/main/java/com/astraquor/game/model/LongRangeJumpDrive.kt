package com.astraquor.game.model

/** Unique campaign technology. It is separate from the ordinary propulsion
 * engine and is not an item on the market or an NPC equipment choice. */
object LongRangeJumpDrive{
    const val TITLE="Горизонт"
    const val RANGE=10
    val recipe:Map<CargoItem,Int> = linkedMapOf(
        CargoItem.NICKEL_ALLOY to 120,
        CargoItem.COBALT_ALLOY to 80,
        CargoItem.ASTRAQUOR_CRYSTAL to 40,
        CargoItem.ARMOR_PANEL to 24,
        CargoItem.CONTROL to 48,
        CargoItem.CELL to 64,
        CargoItem.CHIP to 240
    )
    fun available(item:CargoItem,cargo:IntArray,warehouse:IntArray):Long =
        cargo.getOrElse(item.ordinal){0}.coerceAtLeast(0).toLong()+
        warehouse.getOrElse(item.ordinal){0}.coerceAtLeast(0).toLong()

    fun hasMaterials(cargo:IntArray,warehouse:IntArray)=
        cargo!==warehouse&&cargo.size==CargoItem.values().size&&warehouse.size==cargo.size&&
        recipe.all{(item,count)->available(item,cargo,warehouse)>=count}

    /** One all-or-nothing transaction; draw finished materials from the
     * onboard warehouse first, then from the hold. No credits are charged. */
    internal fun consume(cargo:IntArray,warehouse:IntArray):Boolean{
        if(!hasMaterials(cargo,warehouse))return false
        for((item,count) in recipe){
            val i=item.ordinal
            val stored=minOf(count,warehouse[i].coerceAtLeast(0))
            warehouse[i]-=stored
            cargo[i]-=count-stored
        }
        return true
    }
}
