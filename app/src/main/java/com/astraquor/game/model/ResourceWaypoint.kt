package com.astraquor.game.model

/** Immutable selected resource route, separate from combat target IDs. */
data class ResourceWaypoint(val sector:String,val id:Int,val name:String,val x:Double,val y:Double,val z:Double)
data class WaypointProjection(val waypoint:ResourceWaypoint,val mark:TargetMark)
