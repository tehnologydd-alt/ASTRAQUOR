package com.astraquor.game.model

import kotlin.math.sqrt

/** Celestial positions and physical radii in metres, shared by navigation, map and rendering.
 * The inhabited station/asteroid region stays compact; only the celestial layer expands. */
object AltairSystem {
    const val METRES_PER_SKY_UNIT=500.0
    const val PLANET_DISTANCE=950_000.0
    const val STAR_DISTANCE=1_900_000.0
    data class Body(val name:String,val x:Double,val y:Double,val z:Double,val radius:Double,val approachClearance:Double=20_000.0,val station:StationIdentity?=null){
        fun distance(p:FlightMotion.Pose):Double{
            val dx=x-p.x;val dy=y-p.y;val dz=z-p.z
            return sqrt(dx*dx+dy*dy+dz*dz)
        }
        fun surfaceDistance(p:FlightMotion.Pose)=(distance(p)-radius).coerceAtLeast(0.0)
        val centreDistance get()=sqrt(x*x+y*y+z*z)
    }
    private fun body(name:String,x:Double,y:Double,z:Double,radius:Double,distance:Double=PLANET_DISTANCE):Body{
        val d=distance/sqrt(x*x+y*y+z*z)
        return Body(name,x*d,y*d,z*d,radius)
    }
    val planets=listOf(
        body("Альтаир",-.65,.22,1.0,150_000.0,STAR_DISTANCE),
        body("Альтаир I",-.92,-.19,.62,15_000.0),
        body("Альтаир II",.40,.12,1.0,45_000.0),
        body("Спутник II",.58,.19,1.0,8_500.0),
        body("Альтаир III",1.0,-.24,-.45,75_000.0),
        body("Альтаир IV",-.65,.35,-1.0,30_000.0),
        body("Спутник IV",-.8,.46,-1.0,7_000.0)
    )
    val stations=listOf(
        Body("Верфь Таргонов",32000.0,4000.0,54000.0,3000.0),
        Body("Переработка", -42000.0,-3000.0,29000.0,2000.0),
        Body("Торговый терминал", 14000.0,6000.0,-42000.0,2500.0),
        Body("Военная база",-34000.0,8000.0,-45000.0,3500.0)
    )
    val bodies=planets+stations
    val overviewRadius=1.08*bodies.maxOf{it.centreDistance+it.radius}
    fun isStation(body:Body)=body.station!=null||body in stations||body in VegaStations.bodies||body in SiriusStations.bodies||body in OrionStations.bodies
    fun navigationDistance(body:Body,pose:FlightMotion.Pose)=
        if(isStation(body))body.distance(pose) else body.surfaceDistance(pose)
}
