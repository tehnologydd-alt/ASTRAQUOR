package com.astraquor.game.model

enum class EnergyPriority(val label:String){
    BALANCED("Баланс"),SHIELDS("Щиты"),WEAPONS("Вооружение"),ENGINES("Двигатели")
}
/** Abstract fictional power system; provisional balance in game units. */
enum class ReactorType(val label:String,val role:String,val capacity:Int,val generation:Int,val price:Int){
    BASIC("Штатный","Базовое энергоснабжение",6250,110,0),
    BALANCED("Универсальный","Умеренный запас и выработка",9000,200,24000),
    CAPACITOR("Накопительный","Большой резерв энергии",18000,175,38000),
    PULSE("Импульсный","Быстрое восполнение",8000,425,42000),
    HEAVY("Тяжёлый","Высокая выработка и ёмкость",15000,575,65000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
