package com.astraquor.game.render

import com.astraquor.game.model.*

/** Civilian and military traffic uses the existing faction meshes and the real,
 * numbered station ports. No shared market or intersystem travel is implied. */
object FactionTraffic {
    val sectors=listOf(VegaStations.SECTOR,SiriusStations.SECTOR,OrionStations.SECTOR)
    fun faction(sector:String):Int?=when(sector){
        VegaStations.SECTOR->0;SiriusStations.SECTOR->1;OrionStations.SECTOR->3;else->null
    }
    fun ports(sector:String):List<TrafficPort> = (0..3).flatMap{i->when(sector){
        VegaStations.SECTOR->VektarStations.ports(i)
        SiriusStations.SECTOR->SiranStations.ports(i)
        OrionStations.SECTOR->EliorStations.ports(i)
        else->emptyList()
    }}
    private data class Assignment(val civilian:Boolean,val index:Int,val pairs:List<Pair<Int,Int>>,val operation:String)
    fun create(sector:String):SectorTraffic {
        val faction=requireNotNull(faction(sector))
        val ports=ports(sector)
        val used=mutableSetOf<Triple<Int,Boolean,Int>>()
        val allPairs=(0..3).flatMap{a->(a+1..3).map{b->a to b}}
        fun pairs(vararg preferred:Pair<Int,Int>)=(preferred.toList()+allPairs).distinctBy{(a,b)->minOf(a,b) to maxOf(a,b)}
        // Prioritize at least one passenger, freight and patrol route; give larger
        // models the remaining suitable exterior berths, not imaginary hangars.
        val assignments=listOf(
            Assignment(true,0,pairs(2 to 0,2 to 3),"Пассажирский рейс"),
            Assignment(true,1,pairs(1 to 2,1 to 0),"Транспортный рейс"),
            Assignment(false,0,pairs(3 to 2,3 to 0),"Патрулирование сектора"),
            Assignment(true,2,pairs(1 to 0,1 to 2),"Грузовой рейс"),
            Assignment(true,3,pairs(2 to 3,2 to 0),"Пассажирский рейс"),
            Assignment(false,1,pairs(3 to 1,3 to 2),"Патрулирование сектора"),
            Assignment(false,2,pairs(3 to 0,3 to 2),"Патрулирование сектора"),
            Assignment(false,3,pairs(0 to 3,2 to 3),"Военный рейс"),
            Assignment(false,4,pairs(0 to 3,1 to 3),"Военный рейс"),
            Assignment(false,5,pairs(0 to 3,2 to 3),"Военный рейс"),
            Assignment(true,1,pairs(1 to 0,1 to 2),"Транспортный рейс"),
            Assignment(false,0,pairs(0 to 3,2 to 3),"Патрулирование сектора"),
            Assignment(true,2,pairs(1 to 2,0 to 2),"Грузовой рейс")
        )
        val craft=assignments.mapIndexedNotNull{i,a->
            val ship=AltairTraffic.ship(a.civilian,a.index,faction)
            val h=AltairTraffic.hull(ship)
            fun free(station:Int)=ports.firstOrNull{it.station==station&&it.accepts(h)&&it.key !in used}
            val pair=a.pairs.firstNotNullOfOrNull{(a,b)->
                val source=free(a);val destination=free(b)
                if(source!=null&&destination!=null)source to destination else null
            }?:return@mapIndexedNotNull null
            used.add(pair.first.key);used.add(pair.second.key)
            val id=FIRST_ID+faction*100+i
            val fit=NpcShipyard.commission(id,FleetHullKey(faction,a.civilian,a.index))
            val name=(if(a.civilian)CivilianFleet.roles[a.index] else ship.name)+"-"+(i+1).toString().padStart(2,'0')
            TrafficCraft(id,name,a.civilian,a.index,h,fit.cruiseSpeed.toDouble(),a.operation,pair.first,pair.second,fit)
        }
        // The other capitals have high-altitude stations, unlike Altair. Keep
        // the shared cruise lanes above every station's physical envelope.
        val altitude=GalaxyCatalog.get(sector).stations.maxOf{it.y+it.radius}+4500.0
        return SectorTraffic(craft,cruiseAltitude=altitude)
    }
    const val FIRST_ID=10000
}
