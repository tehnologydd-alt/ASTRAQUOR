package com.astraquor.game.model

/** Reference specimens: no items or rewards are created by opening the catalogue. */
object SpaceObjectCatalog {
    enum class Kind { SHIP_WRECK, STATION_RUIN, ASTEROID, PIRATE_BASE }
    data class Entry(val kind:Kind,val variant:Int,val title:String,val description:String){
        val group:Int get()=when(kind){Kind.SHIP_WRECK,Kind.STATION_RUIN->0;Kind.ASTEROID->1;Kind.PIRATE_BASE->2}
    }
    val entries:List<Entry> = (0..3).map { i ->
        Entry(Kind.SHIP_WRECK,i,"Обломки · "+Catalog.factions[i].name,
            "Повреждённый корабельный корпус. После боя можно исследовать на расстоянии до 5 км, обнаруженные компоненты забрать телепортацией.")
    } + Entry(Kind.STATION_RUIN,4,"Заброшенная станция",
        "Разрушенные блоки, открытый каркас и остатки оборудования. Исследование однократное.") +
        (0..5).map { i -> Entry(Kind.ASTEROID,i,"Астероид · тип "+(i+1),
            "Образец естественного месторождения. Состав и запасы определяются сканером; добычу выполняют дроны.") } +
        Entry(Kind.PIRATE_BASE,0,"Пиратское убежище",
            "Укреплённый астероид с вырубленными ангарами, защитными конструкциями и посадочными огнями. Система Корсар.")
}
