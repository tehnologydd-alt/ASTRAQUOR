package com.astraquor.game.model

/** Commercial catalog is distinct from the station's internal NPC inventory.
 * The same type of trade hub in a different system can have a different speciality. */
object StationTradePolicy{
    private fun category(item:CargoItem)=when(item.group){
        CargoGroup.REFINED->1
        CargoGroup.COMPONENTS->2
        CargoGroup.PRODUCTS->3
        else->0
    }
    private fun variant(system:Int)=Math.floorMod(system,4)
    fun sells(system:Int,role:StationKind?,item:CargoItem):Boolean{
        if(!item.tradeable)return false
        val group=category(item)
        return when(role){
            StationKind.REFINERY->group==1
            StationKind.SHIPYARD->group==2||group==3
            StationKind.BASE->item==CargoItem.ARMOR_PANEL||item==CargoItem.CELL||item==CargoItem.CHIP||
                (group==3&&item!=CargoItem.DRIVE_MODULE&&item!=CargoItem.SCANNER_MODULE)
            StationKind.TRADE->group==variant(system)||group==(variant(system)+1)%4
            null->false
        }
    }
    fun buys(system:Int,role:StationKind?,item:CargoItem):Boolean{
        if(!item.tradeable)return false
        val group=category(item)
        return when(role){
            StationKind.REFINERY->group==0
            StationKind.SHIPYARD->group==1||group==2
            StationKind.BASE->group==2||group==3
            StationKind.TRADE->group==variant(system)||group==(variant(system)+2)%4
            null->false
        }
    }
}
