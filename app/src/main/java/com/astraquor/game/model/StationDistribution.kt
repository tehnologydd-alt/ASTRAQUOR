package com.astraquor.game.model

import kotlin.math.*

/** Infrastructure type is independent of the local station array index.
 * The ordinal matches the four approved faction models and port layouts. */
enum class StationKind(val title:String,val purpose:String){
    SHIPYARD("Верфь","Строительство, ремонт и модернизация кораблей"),
    REFINERY("Переработка","Переработка руды и производство комплектующих"),
    TRADE("Торговый терминал","Торговля ресурсами, оборудованием и грузами"),
    BASE("Военная база","Оборона, патрули и обслуживание военного флота")
}
data class StationIdentity(val owner:GalaxyOwner,val kind:StationKind)
val GalaxyOwner.fleetFaction:Int? get()=when(this){
    GalaxyOwner.VEKTAR->0;GalaxyOwner.SIRAN->1;GalaxyOwner.TARGON->2;GalaxyOwner.ELIOR->3;else->null
}

/** Stable per-sector infrastructure. The four capitals keep their original
 * authored positions; no generated station changes an existing planet or
 * anomaly index. Neutral and pirate territories are reserved for later. */
object StationDistribution {
    fun counts(systems:List<GalaxySystem>):Map<Int,Int>{
        val result=mutableMapOf<Int,Int>()
        for(group in systems.filter{it.initialOwner.fleetFaction!=null}.groupBy{it.initialOwner}.values){
            val capital=group.minByOrNull{it.id}!!
            val ordered=group.sortedWith(compareBy<GalaxySystem>{hypot(it.x-capital.x,it.y-capital.y)}.thenBy{it.id})
            for((rank,s) in ordered.withIndex()){
                val fraction=rank.toDouble()/ordered.size
                result[s.id]=when{
                    rank==0||fraction<.10->4
                    fraction<.30->3
                    fraction<.70->2
                    else->1
                }
            }
        }
        return result
    }

    fun kinds(system:GalaxySystem,count:Int):List<StationKind>{
        require(count in 1..4)
        val (yard,refinery,trade,base)=StationKind.values()
        val priority=when(system.type){
            SystemType.BELT->listOf(refinery,trade,base,yard)
            SystemType.BINARY->listOf(yard,trade,refinery,base)
            SystemType.RED_DWARF->if(system.id%3==0)listOf(base,refinery,trade,yard) else listOf(refinery,base,trade,yard)
            SystemType.BLUE_GIANT->listOf(yard,base,trade,refinery)
            SystemType.ANOMALOUS->listOf(base,trade,refinery,yard)
            SystemType.PLANETARY->if(system.id%4==0)listOf(base,trade,refinery,yard) else listOf(trade,refinery,yard,base)
        }
        return priority.take(count).sortedBy{it.ordinal}
    }
    fun place(system:GalaxySystem,count:Int):List<AltairSystem.Body>{
        val faction=requireNotNull(system.initialOwner.fleetFaction)
        val kinds=kinds(system,count)
        // Match the authored physical scale of each faction's station model.
        val radii=when(faction){
            0->VegaStations.bodies;1->SiriusStations.bodies;2->AltairSystem.stations;else->OrionStations.bodies
        }
        val angle=(system.id*137.508%360.0)*PI/180.0
        return kinds.map{kind->
            val a=angle+kind.ordinal*PI/2.0
            val range=47_000.0+((system.id*97+kind.ordinal*311)%8000)
            // Asteroid fields are near the ecliptic. Stations sit well above
            // them and inside all planetary/anomaly orbits.
            val height=14_000.0+((system.id*271+kind.ordinal*1301)%5000)
            AltairSystem.Body("${kind.title} · ${system.name}",cos(a)*range,height,sin(a)*range,
                radii[kind.ordinal].radius,500.0,StationIdentity(system.initialOwner,kind))
        }
    }
}
