package com.astraquor.game.model

/** Fictional ammunition classes; all values are game balance points. */
enum class MissileType(val label:String,val price:Int,val damage:Int,val shieldBonus:Int,
    val jam:Boolean,val color:Int,val visualScale:Float,val effect:WeaponFamily){
    LIGHT("Лёгкая",120,950,0,false,0x55dcff,.78f,WeaponFamily.IMPULSE),
    STANDARD("Стандартная",260,2100,0,false,0xffb44b,1f,WeaponFamily.KINETIC),
    HEAVY("Тяжёлая",480,3300,0,false,0xff623d,1.22f,WeaponFamily.KINETIC),
    ENERGY("Энергетическая",390,1200,2400,false,0xc77aff,1f,WeaponFamily.PLASMA),
    EMP("ЭМИ",340,500,0,true,0x7affdf,.90f,WeaponFamily.IMPULSE);
    companion object{fun fromId(id:Int)=values().getOrNull(id)}
}
