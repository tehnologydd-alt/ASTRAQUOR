package com.astraquor.game.model

enum class MountClass(val barrels:Int) { S(1),M(2),L(3) }
enum class WeaponFamily(val label:String,val color:Int,val length:Float){
    IMPULSE("Импульсная",0x23bfff,2.28f),
    PLASMA("Плазменная",0xc248ff,2.05f),
    LASER("Лазерная",0xff334a,2.48f),
    KINETIC("Кинетическая",0xffbd32,2.65f)
}
/** The first four ordinals retain the legacy inventory and equipped-slot mapping.
 * Stats for new variants are placeholders; existing simulation is unchanged. */
enum class TurretType(val family:WeaponFamily,val mount:MountClass,val price:Int,val damage:Int,
    val interval:Float,val energy:Int,val range:Float,val slew:Float){
    KINETIC_S(WeaponFamily.KINETIC,MountClass.S,1500,280,.42f,18,2600f,145f),
    LASER_S(WeaponFamily.LASER,MountClass.S,2200,500,.85f,28,4600f,115f),
    IMPULSE_M(WeaponFamily.IMPULSE,MountClass.M,4200,850,1.45f,48,5000f,90f),
    KINETIC_L(WeaponFamily.KINETIC,MountClass.L,6800,1350,2.6f,75,5800f,65f),
    IMPULSE_S(WeaponFamily.IMPULSE,MountClass.S,2100,450,1.0f,28,4200f,115f),
    IMPULSE_L(WeaponFamily.IMPULSE,MountClass.L,6700,1250,2.0f,70,5600f,65f),
    PLASMA_S(WeaponFamily.PLASMA,MountClass.S,2500,560,1.2f,35,3600f,115f),
    PLASMA_M(WeaponFamily.PLASMA,MountClass.M,4600,950,1.75f,55,4400f,90f),
    PLASMA_L(WeaponFamily.PLASMA,MountClass.L,7100,1450,2.4f,80,5200f,65f),
    LASER_M(WeaponFamily.LASER,MountClass.M,4300,850,1.3f,48,5000f,90f),
    LASER_L(WeaponFamily.LASER,MountClass.L,6900,1300,1.9f,72,5800f,65f),
    KINETIC_M(WeaponFamily.KINETIC,MountClass.M,3900,780,1.15f,42,4200f,90f);
    val label get()=family.label+" "+mount.name
    val tips:List<Pair<Float,Float>> get()=(0 until mount.barrels).map{i->
        (i-(mount.barrels-1)*.5f)*.72f to (family.length+mount.ordinal*.12f)
    }
    companion object{
        fun fromId(id:Int)=values().getOrNull(id)
        // Source compatibility for code using the original equipment identifiers.
        val PVO get()=KINETIC_S
        val LASER get()=LASER_S
        val PULSE get()=IMPULSE_M
        val ARTILLERY get()=KINETIC_L
    }
}
object WeaponLayout{
    val classes=listOf(MountClass.L,MountClass.L,MountClass.M,MountClass.M,MountClass.M,MountClass.M,MountClass.S,MountClass.S,MountClass.S)
    val defaults=listOf(TurretType.KINETIC_L,TurretType.KINETIC_L,TurretType.IMPULSE_M,TurretType.IMPULSE_M,
        TurretType.IMPULSE_M,TurretType.IMPULSE_M,TurretType.KINETIC_S,TurretType.KINETIC_S,TurretType.LASER_S)
    fun compatible(slot:Int,type:TurretType)=classes.getOrNull(slot)==type.mount
}
