package com.astraquor.game.model

enum class MountClass(val barrels:Int) { S(1),M(2),L(3) }
enum class WeaponFamily(val label:String,val color:Int,val length:Float){
    IMPULSE("Импульсная",0x23bfff,2.28f),
    PLASMA("Плазменная",0xc248ff,2.05f),
    LASER("Лазерная",0xff334a,2.48f),
    KINETIC("Кинетическая",0xffbd32,2.65f)
}
/** The first four ordinals retain the legacy inventory and equipped-slot mapping.
 * Balanced family and mount statistics; preserve ordinal compatibility. */
enum class TurretType(val family:WeaponFamily,val mount:MountClass,val price:Int,val damage:Int,
    val interval:Float,val energy:Int,val range:Float,val slew:Float){
    KINETIC_S(WeaponFamily.KINETIC,MountClass.S,1500,280,0.4f,12,2600f,145f),
    LASER_S(WeaponFamily.LASER,MountClass.S,2200,600,0.75f,40,4600f,115f),
    IMPULSE_M(WeaponFamily.IMPULSE,MountClass.M,4200,1200,0.95f,60,5000f,90f),
    KINETIC_L(WeaponFamily.KINETIC,MountClass.L,6800,1800,1f,65,5800f,75f),
    IMPULSE_S(WeaponFamily.IMPULSE,MountClass.S,2100,450,0.6f,24,4200f,125f),
    IMPULSE_L(WeaponFamily.IMPULSE,MountClass.L,6700,2600,1.4f,130,6200f,65f),
    PLASMA_S(WeaponFamily.PLASMA,MountClass.S,2500,950,1.1f,65,3600f,100f),
    PLASMA_M(WeaponFamily.PLASMA,MountClass.M,4600,2400,1.65f,150,4600f,70f),
    PLASMA_L(WeaponFamily.PLASMA,MountClass.L,7100,5000,2.3f,320,5600f,50f),
    LASER_M(WeaponFamily.LASER,MountClass.M,4300,1500,1.1f,95,5600f,80f),
    LASER_L(WeaponFamily.LASER,MountClass.L,6900,3200,1.6f,200,6800f,55f),
    KINETIC_M(WeaponFamily.KINETIC,MountClass.M,3900,780,0.65f,30,4200f,105f);
    val damagePerSecond get()=damage/interval
    val energyPerSecond get()=energy/interval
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
