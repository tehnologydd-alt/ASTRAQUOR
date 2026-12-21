package com.astraquor.game.render

import com.astraquor.game.model.VegaStations

/** Vektar hulls, signage and berths in real Vega sector coordinates. */
object VektarStations {
    private val bodies=VegaStations.bodies
    internal fun body(kind:Int)=bodies[kind]
    fun projectorLayout(kind:Int)=when(kind){
        0->TargonStations.ProjectorLayout(0f,-1.32f,1.82f,.16f,.40f)
        1->TargonStations.ProjectorLayout(0f,-1.0f,1.36f,.18f,.20f)
        2->TargonStations.ProjectorLayout(0f,-.55f,1.025f,.16f,.24f)
        else->TargonStations.ProjectorLayout(0f,-.76f,1.44f,.18f,.22f)
    }
    val ships:List<VektarFleet.Ship> by lazy{bodies.indices.map{TargonStations.buildVektar(it)}}
    val holograms:List<VektarFleet.Ship> by lazy{bodies.indices.map{TargonStations.buildVektarHologram(it)}}
    private val transparent=setOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)
    // Software preview does not blend translucent portal and projector effects.
    // Omit them here so the actual hangar openings remain visible.
    private val previews by lazy{ships.map{it.copy(faces=it.faces.filterNot{f->f.surface in transparent})}}
    fun preview(kind:Int)=previews[kind]
    fun ports(kind:Int)=StationPortLayout.ports(kind,body(kind),ships[kind].radius)
}
