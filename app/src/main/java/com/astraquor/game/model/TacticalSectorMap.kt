package com.astraquor.game.model

import kotlin.math.*

/** All coordinates use the same world metres as flight, not decorative map positions. */
enum class MapLayer(val label:String){
    NAVIGATION("Навигация"),FLEET("Флот"),RESOURCES("Ресурсы"),ECONOMY("Экономика"),TACTICS("Тактика")
}
enum class MapKind {
    PLAYER,STAR,PLANET,MOON,SHIPYARD,REFINERY,TRADE,BASE,DEPOSIT,CARGO,MILITARY,TRANSPORT,MINER,DRONE,UNKNOWN,ANOMALY;
    val station get()=this in listOf(SHIPYARD,REFINERY,TRADE,BASE)
}
enum class MapRelation(val label:String){
    ALLIED("Свой"),NEUTRAL("Нейтральный"),HOSTILE("Враждебный"),UNKNOWN("Неопознанный")
}
object TacticalSectorMap {
    data class ScreenPoint(val x:Double,val y:Double)
    /** A rotatable orthographic world plane; at tilt=0 altitude disappears. */
    fun project(point:TrafficPoint,centre:TrafficPoint,azimuth:Double,tilt:Double):ScreenPoint{
        val d=point-centre
        val yaw=azimuth*PI/180
        val pitch=tilt*PI/180
        val x=d.x*cos(yaw)-d.z*sin(yaw)
        val z=d.x*sin(yaw)+d.z*cos(yaw)
        return ScreenPoint(x,-(z*cos(pitch)+d.y*sin(pitch)))
    }
    /** Canvas angle of a true world-space bow, projected with the same axes
     * as routes. No compass sign, camera orbit or screen-scale conversion. */
    fun courseAngle(direction:TrafficPoint,azimuth:Double=0.0,tilt:Double=0.0,
        fallback:TrafficPoint=TrafficPoint(0.0,0.0,1.0)):Float{
        val origin=TrafficPoint(0.0,0.0,0.0)
        var v=project(direction,origin,azimuth,tilt)
        if(hypot(v.x,v.y)<.0001)v=project(fallback,origin,azimuth,tilt)
        return if(hypot(v.x,v.y)<.0001)0f else Math.toDegrees(atan2(v.x,-v.y)).toFloat()
    }
    /** Physical M7 bow is local +Z, transformed by the flight quaternion.
     * Compass heading uses the opposite yaw sign to map azimuth. */
    fun playerBow(pose:FlightMotion.Pose):TrafficPoint{
        val v=FlightAttitude.transformVector(pose.rotation(),com.badlogic.gdx.math.Vector3(0f,0f,1f))
        return TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble())
    }
    fun compassBow(heading:Double):TrafficPoint{
        val angle=Math.toRadians(heading)
        return TrafficPoint(-sin(angle),0.0,cos(angle))
    }
    fun visible(kind:MapKind,relation:MapRelation?,layers:Set<MapLayer>):Boolean=when(kind){
        MapKind.PLAYER->true
        MapKind.STAR,MapKind.PLANET,MapKind.MOON,MapKind.ANOMALY->MapLayer.NAVIGATION in layers
        MapKind.SHIPYARD,MapKind.REFINERY,MapKind.TRADE,MapKind.BASE->MapLayer.NAVIGATION in layers||MapLayer.ECONOMY in layers
        MapKind.DEPOSIT,MapKind.CARGO->MapLayer.RESOURCES in layers
        MapKind.UNKNOWN->MapLayer.TACTICS in layers
        MapKind.DRONE->MapLayer.FLEET in layers||MapLayer.TACTICS in layers
        MapKind.MILITARY->if(relation==MapRelation.HOSTILE)MapLayer.TACTICS in layers else MapLayer.FLEET in layers||MapLayer.TACTICS in layers
        MapKind.TRANSPORT,MapKind.MINER->MapLayer.FLEET in layers
    }
    /** Scientific scanner range for information and decoding. Ship contact
     * identification uses the independent ShipRadar and scout reports. */
    fun identificationRange(resolution:Int)=when(resolution){1->20_000.0;2->35_000.0;else->50_000.0}
    fun identified(distance:Double,resolution:Int)=distance<=identificationRange(resolution)
    /** Three great circles of the same spherical range used for identification. */
    fun scannerCircle(centre:TrafficPoint,radius:Double,plane:Int,segments:Int=64):List<TrafficPoint>{
        require(plane in 0..2&&segments>=4&&radius>=0)
        return (0..segments).map{i->
            val a=2*PI*i/segments;val u=radius*cos(a);val v=radius*sin(a)
            centre+when(plane){0->TrafficPoint(u,0.0,v);1->TrafficPoint(u,v,0.0);else->TrafficPoint(0.0,u,v)}
        }
    }
}
