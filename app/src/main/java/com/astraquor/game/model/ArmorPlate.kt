package com.astraquor.game.model

/** Fictional equipment stats; provisional gameplay balance. */
enum class ArmorPlate(val label:String,val role:String,val capacity:Int,val resistance:Int,val price:Int){
    BASIC("Штатная","Базовая защита",25200,0,0),
    REINFORCED("Усиленная","Универсальная защита",34500,10,18000),
    COMPOSITE("Композитная","Устойчивость к повреждениям",29400,25,27000),
    HEAVY("Тяжёлая","Максимальная прочность",51000,12,35000),
    CERAMIC("Адаптивная","Высокое сопротивление урону",31500,35,42000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
