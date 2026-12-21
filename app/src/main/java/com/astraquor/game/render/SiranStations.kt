package com.astraquor.game.render

import com.astraquor.game.model.SiriusStations

/** Rounded Siran stations with the shared passage and berth standard. */
object SiranStations {
    internal fun body(kind:Int)=SiriusStations.bodies[kind]
    fun projectorLayout(kind:Int)=when(kind){
        0->TargonStations.ProjectorLayout(0f,-1.22f,1.68f,.16f,.38f)
        1->TargonStations.ProjectorLayout(0f,-.65f,1.53f,.16f,.22f)
        2->TargonStations.ProjectorLayout(0f,-.55f,1.21f,.16f,.24f)
        else->TargonStations.ProjectorLayout(0f,-.56f,1.56f,.17f,.25f)
    }
    val ships:List<VektarFleet.Ship> by lazy{SiriusStations.bodies.indices.map{TargonStations.buildSiran(it)}}
    val holograms:List<VektarFleet.Ship> by lazy{SiriusStations.bodies.indices.map{TargonStations.buildSiranHologram(it)}}
    private val transparent=setOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)
    private val previews by lazy{ships.map{it.copy(faces=it.faces.filterNot{f->f.surface in transparent})}}
    fun preview(kind:Int)=previews[kind]
    fun ports(kind:Int)=StationPortLayout.ports(kind,body(kind),ships[kind].radius)
}
