package com.astraquor.game.model

/** Fictional equipment stats; provisional gameplay balance. */
enum class ArmorPlate(val label:String,val role:String,val capacity:Int,val resistance:Int,val price:Int){
    BASIC("Штатная","Базовая защита",42000,0,0),
    REINFORCED("Усиленная","Универсальная защита",57500,10,18000),
    COMPOSITE("Композитная","Устойчивость к повреждениям",49000,25,27000),
    HEAVY("Тяжёлая","Максимальная прочность",85000,12,35000),
    CERAMIC("Адаптивная","Высокое сопротивление урону",52500,35,42000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
