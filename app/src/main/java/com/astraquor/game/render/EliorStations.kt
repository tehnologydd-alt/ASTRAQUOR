package com.astraquor.game.render

import com.astraquor.game.model.OrionStations

/** Streamlined Elior stations with the shared passage and berth standard. */
object EliorStations {
    internal fun body(kind:Int)=OrionStations.bodies[kind]
    fun projectorLayout(kind:Int)=when(kind){
        0->TargonStations.ProjectorLayout(0f,-1.20f,1.64f,.16f,.38f)
        1->TargonStations.ProjectorLayout(0f,-.65f,1.45f,.16f,.22f)
        2->TargonStations.ProjectorLayout(0f,-.55f,1.22f,.16f,.24f)
        else->TargonStations.ProjectorLayout(0f,-.55f,1.57f,.17f,.25f)
    }
    val ships:List<VektarFleet.Ship> by lazy{OrionStations.bodies.indices.map{TargonStations.buildElior(it)}}
    val holograms:List<VektarFleet.Ship> by lazy{OrionStations.bodies.indices.map{TargonStations.buildEliorHologram(it)}}
    private val transparent=setOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)
    private val previews by lazy{ships.map{it.copy(faces=it.faces.filterNot{f->f.surface in transparent})}}
    fun preview(kind:Int)=previews[kind]
    fun ports(kind:Int)=StationPortLayout.ports(kind,body(kind),ships[kind].radius)
}
