package com.astraquor.game.model

import kotlin.math.sqrt

/** Compressed game-system scale, in metres. Shared by navigation and rendering. */
object AltairSystem {
    const val SKY_DISTANCE=190f
    const val METRES_PER_SKY_UNIT=500.0
    data class Body(val name:String,val x:Double,val y:Double,val z:Double,val radius:Double){
        fun distance(p:FlightMotion.Pose):Double{
            val dx=x-p.x;val dy=y-p.y;val dz=z-p.z
            return sqrt(dx*dx+dy*dy+dz*dz)
        }
    }
    fun body(name:String,x:Float,y:Float,z:Float,r:Float):Body{
        val len=sqrt((x*x+y*y+z*z).toDouble())
        val d=SKY_DISTANCE*METRES_PER_SKY_UNIT/len
        return Body(name,x*d,y*d,z*d,r*METRES_PER_SKY_UNIT)
    }
    val planets=listOf(
        body("Альтаир",-.65f,.22f,1f,7f),
        body("Альтаир I",-.92f,-.19f,.62f,3f),
        body("Альтаир II",.40f,.12f,1f,9f),
        body("Спутник II",.58f,.19f,1f,1.7f),
        body("Альтаир III",1f,-.24f,-.45f,15f),
        body("Альтаир IV",-.65f,.35f,-1f,6f),
        body("Спутник IV",-.8f,.46f,-1f,1.4f)
    )
    val stations=listOf(
        Body("Верфь Таргонов",32000.0,4000.0,54000.0,3000.0),
        Body("Переработка", -42000.0,-3000.0,29000.0,2000.0),
        Body("Торговый терминал", 14000.0,6000.0,-42000.0,2500.0),
        Body("Военная база",-34000.0,8000.0,-45000.0,3500.0)
    )
    val bodies=planets+stations
}
