package com.astraquor.game.model

enum class EnergyPriority(val label:String){
    BALANCED("Баланс"),SHIELDS("Щиты"),WEAPONS("Вооружение"),ENGINES("Двигатели")
}
/** Abstract fictional power system; provisional balance in game units. */
enum class ReactorType(val label:String,val role:String,val capacity:Int,val generation:Int,val price:Int){
    BASIC("Штатный","Базовое энергоснабжение",12500,220,0),
    BALANCED("Универсальный","Умеренный запас и выработка",18000,400,24000),
    CAPACITOR("Накопительный","Большой резерв энергии",36000,350,38000),
    PULSE("Импульсный","Быстрое восполнение",16000,850,42000),
    HEAVY("Тяжёлый","Высокая выработка и ёмкость",30000,1150,65000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
