package com.astraquor.game.model

import kotlin.math.sqrt

/** Compressed game-system scale, in metres. Shared by navigation and rendering. */
object AltairSystem {
    const val SKY_DISTANCE=190f
    const val METRES_PER_SKY_UNIT=10000.0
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
    val bodies=listOf(
        body("Альтаир",-.65f,.22f,1f,7f),
        body("Альтаир I",-.92f,-.19f,.62f,3f),
        body("Альтаир II",.40f,.12f,1f,9f),
        body("Спутник II",.58f,.19f,1f,1.7f),
        body("Альтаир III",1f,-.24f,-.45f,15f),
        body("Альтаир IV",-.65f,.35f,-1f,6f),
        body("Спутник IV",-.8f,.46f,-1f,1.4f)
    )
}
