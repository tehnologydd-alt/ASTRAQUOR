package com.astraquor.game.model

enum class EnergyPriority(val label:String){
    BALANCED("Баланс"),SHIELDS("Щиты"),WEAPONS("Вооружение"),ENGINES("Двигатели")
}
/** Abstract fictional power system; provisional balance in game units. */
enum class ReactorType(val label:String,val role:String,val capacity:Int,val generation:Int,val price:Int){
    BASIC("Штатный","Базовое энергоснабжение",1250,22,0),
    BALANCED("Универсальный","Умеренный запас и выработка",1800,40,24000),
    CAPACITOR("Накопительный","Большой резерв энергии",3600,35,38000),
    PULSE("Импульсный","Быстрое восполнение",1600,85,42000),
    HEAVY("Тяжёлый","Высокая выработка и ёмкость",3000,115,65000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
