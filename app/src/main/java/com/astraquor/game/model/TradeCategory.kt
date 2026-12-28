package com.astraquor.game.model

/** The station catalogue uses the same cargo groups as M7 storage. */
enum class TradeCategory(val label:String){
    ALL("Все"),RAW("Сырьё"),REFINED("Материалы"),COMPONENTS("Комплектующие"),PRODUCTS("Изделия");
    fun contains(item:CargoItem)=when(this){
        ALL->true
        RAW->item.group.ordinal<CargoGroup.REFINED.ordinal
        REFINED->item.group==CargoGroup.REFINED
        COMPONENTS->item.group==CargoGroup.COMPONENTS
        PRODUCTS->item.group==CargoGroup.PRODUCTS
    }
    companion object{
        fun of(item:CargoItem)=values().first{it!=ALL&&it.contains(item)}
        fun matches(item:CargoItem,query:String)=query.trim().split(Regex("\\s+")).filter{it.isNotEmpty()}.all{
            item.label.contains(it,ignoreCase=true)||item.description.contains(it,ignoreCase=true)
        }
    }
}
