package com.astraquor.game.model

/** Stable identifiers for fictional ship equipment. Existing module indices are unchanged. */
enum class MountClass { S,M,L }
enum class TurretType(val label:String,val mount:MountClass,val price:Int,val damage:Int,
    val interval:Float,val energy:Int,val range:Float,val slew:Float,val tips:List<Pair<Float,Float>>){
    PVO("ПВО",MountClass.S,1500,280,.42f,18,2600f,145f,listOf(-.27f to 1.78f,.27f to 1.78f)),
    LASER("Лёгкая лазерная",MountClass.S,2200,500,.85f,28,4600f,115f,listOf(0f to 2.45f)),
    PULSE("Средняя импульсная",MountClass.M,4200,850,1.45f,48,5000f,90f,listOf(-.48f to 2.38f,.48f to 2.38f)),
    ARTILLERY("Тяжёлая артиллерийская",MountClass.L,6800,1350,2.6f,75,5800f,65f,listOf(-.53f to 2.70f,.53f to 2.70f));
    companion object{
        fun fromId(id:Int)=values().getOrNull(id)
    }
}
object WeaponLayout{
    val classes=listOf(MountClass.L,MountClass.L,MountClass.M,MountClass.M,MountClass.M,MountClass.M,MountClass.S,MountClass.S,MountClass.S)
    val defaults=listOf(TurretType.ARTILLERY,TurretType.ARTILLERY,TurretType.PULSE,TurretType.PULSE,
        TurretType.PULSE,TurretType.PULSE,TurretType.PVO,TurretType.PVO,TurretType.LASER)
    fun compatible(slot:Int,type:TurretType)=classes.getOrNull(slot)==type.mount
}
