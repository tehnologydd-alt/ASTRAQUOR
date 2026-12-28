package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3

/** The carrier's passive combat radar. Independent of the scientific scanner
 * and of remotely received scout data. */
object ShipRadar{
    const val RANGE_METRES=20_000.0
    const val RATING_TIER=1
    data class Blip(val x:Float,val y:Float)
    /** Heading-up, hull-relative radar. +Z is the M7 bow and, looking
     * along +Z with +Y up, -X is screen/starboard right. Use the actual
     * inverse attitude rather than the rounded compass or orbit camera. */
    class Frame(pose:FlightMotion.Pose,private val range:Double){
        private val inverse=pose.rotation().conjugate()
        fun course(v:TrafficPoint,yaw:Float,pitch:Float):Float{
            val h=Math.toRadians(yaw.toDouble());val p=Math.toRadians(pitch.toDouble())
            val moving=v.x*v.x+v.y*v.y+v.z*v.z>0.01
            val local=inverse.transform(if(moving)Vector3(v.x.toFloat(),v.y.toFloat(),v.z.toFloat()).nor()
                else Vector3((kotlin.math.sin(h)*kotlin.math.cos(p)).toFloat(),kotlin.math.sin(p).toFloat(),(kotlin.math.cos(h)*kotlin.math.cos(p)).toFloat()))
            return Math.toDegrees(kotlin.math.atan2(-local.x.toDouble(),local.z.toDouble())).toFloat()
        }
        fun edge(dx:Double,dy:Double,dz:Double):Blip{
            val local=inverse.transform(Vector3(dx.toFloat(),dy.toFloat(),dz.toFloat()))
            val n=kotlin.math.sqrt(local.x*local.x+local.z*local.z).coerceAtLeast(.001f)
            return Blip(-local.x/n*.94f,-local.z/n*.94f)
        }
        fun project(dx:Double,dy:Double,dz:Double):Blip?{
            if(!range.isFinite()||range<=0.0)return null
            val distance=kotlin.math.sqrt(dx*dx+dy*dy+dz*dz)
            if(!detects(distance,range))return null
            val local=inverse.transform(Vector3((dx/range).toFloat(),(dy/range).toFloat(),(dz/range).toFloat()))
            return Blip(-local.x,-local.z)
        }
    }
    fun detects(distance:Double,range:Double=RANGE_METRES)=distance.isFinite()&&distance>=0.0&&distance<=range
    fun combatContact(contact:TrafficContact,pose:FlightMotion.Pose,range:Double=RANGE_METRES)=
        contact.hullFraction>0f&&(contact.phase==TrafficPhase.TRANSIT||contact.phase==TrafficPhase.MINING)&&detects(contact.distance(pose),range)
}
