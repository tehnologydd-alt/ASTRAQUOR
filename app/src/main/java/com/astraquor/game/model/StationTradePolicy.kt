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
    private fun variant(system:Int)=system and 3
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

    /** The specialist purchase profile is unchanged. A dealer also takes back
     * merchandise it sells; trade hubs accept all legally tradeable cargo. */
    fun acceptsPlayerSale(system:Int,role:StationKind?,item:CargoItem):Boolean=
        item.tradeable&&role!=null&&(buys(system,role,item)||sells(system,role,item)||role==StationKind.TRADE)

    /** Non-profile purchases are deliberately less profitable than regular demand.
     * No provenance is required, so old cargo and manufactured items work too. */
    fun playerSellPrice(system:Int,role:StationKind?,item:CargoItem,normalBid:Int):Int{
        if(!acceptsPlayerSale(system,role,item))return 0
        if(buys(system,role,item))return normalBid
        return minOf(normalBid,(item.price.toLong()*65/100).toInt().coerceAtLeast(1))
    }
}
