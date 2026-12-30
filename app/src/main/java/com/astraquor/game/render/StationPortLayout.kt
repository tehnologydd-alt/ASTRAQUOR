package com.astraquor.game.render

import com.astraquor.game.model.*
import kotlin.math.*

/** Station mesh units. These definitions drive both the station geometry
 * and the NPC port coordinates, including station yaw and physical scale. */
object StationPortLayout{
    data class Hangar(val x:Float,val y:Float,val z:Float,val width:Float,val height:Float,val depth:Float)
    data class Oval(val innerX:Float,val innerY:Float,val outerX:Float,val outerY:Float)
    // sqrt(2)/2 times width and height fits the entire rectangular class envelope.
    fun eliorOval(width:Float,height:Float)=Oval(width*.73f,height*.73f,width*.73f+.095f,height*.73f+.075f)
    const val DOCK_CONTACT_OFFSET=.145f
    const val GUIDE_STEP=.225f
    const val GUIDE_RADIUS=.005f
    const val HANGAR_GUIDE_RADIUS=.0045f
    const val GUIDE_HALO_RADIUS=.032f
    const val DOCK_HALF_GUIDE_WIDTH=.24f
    data class Pier(val side:Float,val z:Float,val length:Float)
    fun hangars(kind:Int,side:Float)=when(kind){
        0->listOf(Hangar(side*.72f,-.90f,0f,.58f,.32f,2.1f))
        1->listOf(Hangar(side*.65f,-1.0f,0f,.72f,.38f,2.35f))
        2->listOf(Hangar(side*.90f,-.40f,0f,.82f,.38f,2.55f),Hangar(side*.90f,-1.10f,0f,.82f,.40f,2.55f))
        else->listOf(Hangar(side*.68f,-.55f,0f,.80f,.40f,2.55f),Hangar(side*.68f,-1.25f,0f,.80f,.38f,2.55f))
    }
    fun piers(kind:Int,side:Float)=when(kind){
        0->listOf(Pier(side,-.75f,.85f),Pier(side,.65f,.85f))
        1->listOf(Pier(side,-.65f,.70f),Pier(side,.55f,.70f))
        2->listOf(Pier(side,-.85f,1f),Pier(side,.25f,1f))
        else->listOf(Pier(side,-.70f,.95f),Pier(side,.55f,.95f))
    }
    /** The same scale/rotation employed by AltairSky.drawStations. */
    fun ports(kind:Int):List<TrafficPort> = ports(kind,AltairSystem.stations[kind],TargonStations.ships[kind].radius)
    internal fun ports(kind:Int,body:AltairSystem.Body,meshRadius:Float,stationIndex:Int=kind):List<TrafficPort>{
        val stationScale=body.radius/meshRadius
        val yaw=kind*37.0*PI/180
        fun rotate(x:Double,y:Double,z:Double)=TrafficPoint(x*cos(yaw)+z*sin(yaw),y,-x*sin(yaw)+z*cos(yaw))
        fun world(x:Float,y:Float,z:Float)=TrafficPoint(body.x,body.y,body.z)+rotate(x.toDouble(),y.toDouble(),z.toDouble())*stationScale
        val clearance=body.radius+1500.0
        val ports=mutableListOf<TrafficPort>()
        var hangarNumber=0
        var dockNumber=0
        for(side in listOf(-1f,1f)){
            for(h in hangars(kind,side)){
                hangarNumber++
                val centre=world(h.x,h.y,h.z)
                val inward=rotate(0.0,0.0,-1.0)
                // Class S on the negative side, class M on the positive side.
                ports.add(TrafficPort(stationIndex,hangarNumber,if(side<0)ShipSizeClass.S else ShipSizeClass.M,
                    centre,inward,centre-inward*clearance,centre+inward*clearance,
                    h.width*stationScale*.94,h.height*stationScale*.90,h.depth*stationScale))
            }
            for((i,p) in piers(kind,side).withIndex()){
                dockNumber++
                val contact=world(side*(1.1f+p.length+DOCK_CONTACT_OFFSET),-.20f,p.z)
                val inward=rotate(-side.toDouble(),0.0,0.0)
                val outer=contact-inward*clearance
                val size=if(i==0)ShipSizeClass.L else ShipSizeClass.XL
                // Open exterior docking envelope. Length along the approach
                // is free space; neighbouring pier separation limits width.
                val separation=abs(piers(kind,side)[1].z-piers(kind,side)[0].z)*stationScale
                ports.add(TrafficPort(stationIndex,dockNumber,size,contact,inward,outer,outer,
                    separation*.72,stationScale*.85,if(size==ShipSizeClass.L)450.0 else 1250.0))
            }
        }
        return ports
    }
    val allPorts:List<TrafficPort> by lazy{AltairSystem.stations.indices.flatMap{ports(it)}}
}
