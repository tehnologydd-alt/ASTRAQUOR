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
    /** Visual accessibility only. At close range use true dimensions; at
     * distance, preserve readable silhouettes with bounded, continuous
     * magnification. Never use this multiplier for docking or hit tests. */
    fun combatMagnification(distanceMetres:Float,depthMetres:Float,lengthMetres:Float,verticalFov:Float):Float{
        if(distanceMetres<=300f||depthMetres<=0f||lengthMetres<=0f)return 1f
        val fov=verticalFov.coerceIn(10f,120f)*kotlin.math.PI.toFloat()/360f
        // Aim for a nominal projected long dimension of 8% of screen height.
        val required=(.08f*2f*depthMetres*kotlin.math.tan(fov)/lengthMetres).coerceIn(1f,14f)
        val t=((distanceMetres-300f)/600f).coerceIn(0f,1f)
        return 1f+(required-1f)*t*t*(3f-2f*t)
    }
    /** Same distant visibility rule for drones; tools and bay clearance retain physical scale. */
    fun droneMagnification(distance:Float,depth:Float,length:Float,fov:Float,working:Boolean,launching:Boolean)=
        if(working||launching)1f else combatMagnification(distance,depth,length,fov)
    fun radiusWorld(ship:VektarFleet.Ship)=ship.radius*visualScale(ship)*sceneToWorld
    fun fromMetres(m:Double)=(m/WORLD_METRES).toFloat()
    fun ship(faction:Int,index:Int)=if(faction==4)ArkonM7.flightHull else RaceFleet.ships(faction)[index.coerceIn(0,5)]
}
