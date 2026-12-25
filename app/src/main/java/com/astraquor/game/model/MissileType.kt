package com.astraquor.game.model

/** Fictional ammunition classes; all values are game balance points. */
enum class MissileType(val label:String,val price:Int,val damage:Int,val shieldBonus:Int,
    val jam:Boolean,val color:Int,val visualScale:Float,val effect:WeaponFamily,val rangeMetres:Float,val speedMetres:Float,val guidance:Float){
    LIGHT("Лёгкая",120,1800,0,false,0x55dcff,.78f,WeaponFamily.IMPULSE,8000f,1400f,8f),
    STANDARD("Стандартная",260,4200,0,false,0xffb44b,1f,WeaponFamily.KINETIC,12000f,1100f,5f),
    HEAVY("Тяжёлая",480,8000,0,false,0xff623d,1.22f,WeaponFamily.KINETIC,18000f,750f,2f),
    ENERGY("Энергетическая",390,2400,5000,false,0xc77aff,1f,WeaponFamily.PLASMA,14000f,1000f,4f),
    EMP("ЭМИ",340,1000,0,true,0x7affdf,.90f,WeaponFamily.IMPULSE,10000f,1200f,7f);
    companion object{fun fromId(id:Int)=values().getOrNull(id)}
}
