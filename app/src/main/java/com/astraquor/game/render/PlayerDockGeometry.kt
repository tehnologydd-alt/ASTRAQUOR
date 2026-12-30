package com.astraquor.game.render

import com.astraquor.game.model.*
import kotlin.math.atan2
import kotlin.math.PI
import com.badlogic.gdx.math.Vector3

/** M7's position is its mesh origin, not the centre of its bounding box.
 * Account for the actual nose extent and vertical offset of this hull. */
object PlayerDockGeometry{
    val hull by lazy{AltairTraffic.hull(ArkonM7.flightHull)}
    private val bounds by lazy{CarrierHangar.bounds(ArkonM7.flightHull)}
    private val centre by lazy{bounds.center.scl(ShipScale.sceneMetresPerUnit)}
    fun accepts(port:TrafficPort)=port.size==ShipSizeClass.XL&&port.accepts(hull)
    private fun offset(port:TrafficPort,nose:Boolean=false):TrafficPoint{
        val angle=(atan2(port.inward.x,port.inward.z)*180.0/PI).toFloat()
        val v=centre.cpy().apply{if(nose)z=bounds.max.z*ShipScale.sceneMetresPerUnit}.rotate(Vector3.Y,angle)
        return TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble())
    }
    fun berth(port:TrafficPort)=port.centre-offset(port,true)
    fun approach(port:TrafficPort)=port.approach-offset(port)
}
