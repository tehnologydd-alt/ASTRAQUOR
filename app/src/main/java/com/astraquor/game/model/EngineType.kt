package com.astraquor.game.model

data class FlightProfile(val forward:Float,val reverse:Float,val acceleration:Float,val braking:Float,
    val yaw:Float,val pitch:Float,val roll:Float,val angularAcceleration:Float){
    companion object{val LEGACY=FlightProfile(900f,300f,220f,1800f,32f,26f,35f,10000f)}
}
enum class EngineType(val label:String,val role:String,val price:Int,private val base:FlightProfile){
    BASIC("Штатный","Стандартная тяга М7",0,FlightProfile(600f,180f,90f,420f,14f,12f,18f,42f)),
    BALANCED("Универсальный","Сбалансированный разгон и поворот",22000,FlightProfile(720f,220f,115f,480f,17f,14f,21f,50f)),
    MANEUVER("Маневровый","Точный разворот и торможение",34000,FlightProfile(560f,260f,120f,600f,23f,20f,27f,72f)),
    CRUISE("Маршевый","Высокая скорость перелёта",38000,FlightProfile(880f,180f,100f,400f,12f,10f,15f,36f)),
    HEAVY("Тяговый","Плавный мощный разгон",46000,FlightProfile(680f,280f,155f,680f,16f,13f,20f,48f));
    /** Exhaust palette, matched to the installed engine's catalog art (RGB24). */
    val exhaustRgb get()=when(this){
        BASIC->0x23bfff;BALANCED->0x3855ff;MANEUVER->0x22d9ca;CRUISE->0xa05aff;HEAVY->0xff5808
    }
    val energyDraw get()=when(this){
        BASIC->8f;BALANCED->10f;MANEUVER->12f;CRUISE->16f;HEAVY->18f
    }
    fun profile(level:Int):FlightProfile{
        val f=1f+level.coerceIn(0,10)*.04f
        return base.copy(acceleration=base.acceleration*f,braking=base.braking*f,yaw=base.yaw*f,
            pitch=base.pitch*f,roll=base.roll*f,angularAcceleration=base.angularAcceleration*f)
    }
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}
/** Preliminary cinematic movement envelope for NPCs, independent of rendering scale. */
data class FleetMobility(val speed:Float,val turn:Float,val orbit:Float){
    companion object{
        fun forLength(length:Int)=when{
            length<=100->FleetMobility(480f,65f,.82f)
            length<=300->FleetMobility(360f,38f,.62f)
            length<=600->FleetMobility(240f,22f,.40f)
            else->FleetMobility(140f,10f,.24f)
        }
    }
}

/** NPC-only faction propulsion modifiers, indexed by fleet faction. */
data class FactionPropulsion(val speed:Float,val acceleration:Float,val turn:Float,val demand:Float){
    companion object{
        fun forFaction(faction:Int)=when(faction){
            0->FactionPropulsion(1.10f,.90f,1.10f,.70f) // Вектары
            1->FactionPropulsion(1.05f,1.15f,1.30f,1.05f) // Сираны
            2->FactionPropulsion(.90f,1.25f,.85f,1.10f) // Таргоны
            3->FactionPropulsion(1.25f,1.10f,1.05f,1.15f) // Элиоры
            else->FactionPropulsion(1f,1f,1f,1f)
        }
    }
}
