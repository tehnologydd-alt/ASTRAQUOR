package com.astraquor.game.render

/** The simulation retains its existing 110 m world grid. Rendering uses the
 * M7 mesh's native units, calibrated by its actual bow-to-stern extent.
 * Every other ship is uniformly rescaled from its own catalogue length.
 * Hangar and isolated visual trials intentionally retain preview scaling. */
object ShipScale{
    const val WORLD_METRES=110f
    val sceneMetresPerUnit:Float by lazy{ArkonM7.LENGTH/ArkonM7.flightHull.longitudinalSpan}
    val worldToScene:Float get()=WORLD_METRES/sceneMetresPerUnit
    val sceneToWorld:Float get()=sceneMetresPerUnit/WORLD_METRES
    fun visualScale(ship:VektarFleet.Ship):Float{
        require(ship.lengthMeters>0)
        return ship.lengthMeters/(ship.longitudinalSpan*sceneMetresPerUnit)
    }
    fun radiusWorld(ship:VektarFleet.Ship)=ship.radius*visualScale(ship)*sceneToWorld
    fun fromMetres(m:Double)=(m/WORLD_METRES).toFloat()
    fun ship(faction:Int,index:Int)=if(faction==4)ArkonM7.flightHull else RaceFleet.ships(faction)[index.coerceIn(0,5)]
}
