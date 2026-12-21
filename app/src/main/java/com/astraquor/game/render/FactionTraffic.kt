package com.astraquor.game.render

import com.astraquor.game.model.*

/** Civilian and military traffic uses the existing faction meshes and the real,
 * numbered station ports. No shared market or intersystem travel is implied. */
object FactionTraffic {
    val capitalSectors=listOf(VegaStations.SECTOR,SiriusStations.SECTOR,OrionStations.SECTOR)
    val sectors:List<String> by lazy{GalaxyCatalog.systems.filter{it.id!=0&&it.stationFaction!=null&&it.stations.isNotEmpty()}.map{it.name}}
    // Catalog meshes are immutable; reuse bounds rather than walking every
    // triangle each time the scheduler initializes another populated sector.
    private val hulls=mutableMapOf<Triple<Int,Boolean,Int>,TrafficHull>()
    @Synchronized private fun hull(faction:Int,civilian:Boolean,index:Int)=
        hulls.getOrPut(Triple(faction,civilian,index)){AltairTraffic.hull(AltairTraffic.ship(civilian,index,faction))}
    fun faction(sector:String):Int?=GalaxyCatalog.find(sector)?.takeIf{it.id!=0&&it.stations.isNotEmpty()}?.stationFaction
    fun ports(sector:String):List<TrafficPort> = GalaxyCatalog.find(sector)?.let{system->
        system.stations.indices.flatMap{ports(sector,it)}
    }.orEmpty()
    fun ports(sector:String,index:Int):List<TrafficPort>{
        val system=GalaxyCatalog.find(sector)?:return emptyList()
        val body=system.stations.getOrNull(index)?:return emptyList()
        val kind=system.stationKind(index).ordinal
        val hull=when(system.stationFaction){
            0->VektarStations.ships[kind]
            1->SiranStations.ships[kind]
            2->TargonStations.ships[kind]
            3->EliorStations.ships[kind]
            else->return emptyList()
        }
        return StationPortLayout.ports(kind,body,hull.radius,index)
    }
    private data class Assignment(val civilian:Boolean,val index:Int,val pairs:List<Pair<Int,Int>>,val operation:String)
    fun create(sector:String):SectorTraffic {
        val faction=requireNotNull(faction(sector))
        val system=GalaxyCatalog.get(sector)
        val ports=ports(sector)
        val capital=sector in capitalSectors
        val baseId=if(capital)FIRST_ID+faction*100 else FIRST_ID+1000+system.id*100
        val altitude=system.stations.maxOf{it.y+it.radius}+4500.0
        val used=mutableSetOf<Triple<Int,Boolean,Int>>()
        if(system.stations.size==1){
            // Lone outposts are visited by their own patrols; no invented
            // destination, civilian payload or intersystem jump.
            val craft=mutableListOf<TrafficCraft>()
            for(i in listOf(0,2,3,4)){
                val ship=AltairTraffic.ship(false,i,faction)
                val h=hull(faction,false,i)
                val port=ports.firstOrNull{it.accepts(h)&&it.key !in used}?:continue
                val id=baseId+50+i
                val fit=NpcShipyard.commission(id,FleetHullKey(faction,false,i))
                val b=system.stations.single()
                val point=TrafficPoint(b.x*.30,altitude,b.z*.30)
                craft.add(TrafficCraft(id,ship.name+"-"+(i+1).toString().padStart(2,'0'),false,i,h,
                    fit.cruiseSpeed.toDouble(),"Патруль аванпоста",port,port,fit,patrol=point))
                used.add(port.key)
                if(craft.size==2)break
            }
            return SectorTraffic(craft,cruiseAltitude=altitude)
        }
        val indices=system.stations.indices
        val byKind=indices.associateBy{system.stationKind(it).ordinal}
        val allPairs=indices.flatMap{a->(a+1..indices.last).map{b->a to b}}
        fun pairs(vararg preferred:Pair<Int,Int>)=(preferred.mapNotNull{(a,b)->
            val source=byKind[a];val destination=byKind[b]
            if(source!=null&&destination!=null)source to destination else null
        }+allPairs).distinctBy{(a,b)->minOf(a,b) to maxOf(a,b)}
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
        val visits=IntArray(system.stations.size)
        // A two-station system can have only one S berth at each end.
        // Reserve a patrol first, then the medium cargo transport. Preserve
        // the exact original capital assignment order/serials for old saves.
        val ordered=if(capital)assignments.withIndex().toList()
            else listOf(2,1,0,3,4,5,6,7,8,9,10,11,12).map{IndexedValue(it,assignments[it])}
        val craft=ordered.mapNotNull{(i,a)->
            val ship=AltairTraffic.ship(a.civilian,a.index,faction)
            val h=hull(faction,a.civilian,a.index)
            fun free(station:Int)=ports.firstOrNull{it.station==station&&it.accepts(h)&&it.key !in used}
            val candidates=if(capital)a.pairs else a.pairs.sortedBy{(a,b)->visits[a]+visits[b]}
            val pair=candidates.firstNotNullOfOrNull{(a,b)->
                val source=free(a);val destination=free(b)
                if(source!=null&&destination!=null)source to destination else null
            }?:return@mapNotNull null
            used.add(pair.first.key);used.add(pair.second.key)
            visits[pair.first.station]++;visits[pair.second.station]++
            val id=baseId+i
            val fit=NpcShipyard.commission(id,FleetHullKey(faction,a.civilian,a.index))
            val name=(if(a.civilian)CivilianFleet.roles[a.index] else ship.name)+"-"+(i+1).toString().padStart(2,'0')
            TrafficCraft(id,name,a.civilian,a.index,h,fit.cruiseSpeed.toDouble(),a.operation,pair.first,pair.second,fit)
        }
        // The other capitals have high-altitude stations, unlike Altair. Keep
        // the shared cruise lanes above every station's physical envelope.
        return SectorTraffic(craft,cruiseAltitude=altitude)
    }
    /** Mining fleets are added independently, keeping legacy traffic IDs,
     * route clocks and all their reserved ports intact. A refinery or trade
     * terminal can receive ore from its own locally based miner. */
    fun miners(sector:String,base:SectorTraffic,deposits:List<Deposit>):List<TrafficCraft>{
        val faction=requireNotNull(faction(sector))
        val system=GalaxyCatalog.get(sector)
        val used=base.craft.flatMap{listOf(it.source.key,it.destination.key)}.toMutableSet()
        val free=ports(sector)
        val result=mutableListOf<TrafficCraft>()
        val homes=system.stations.indices.filter{system.stationKind(it) in listOf(StationKind.REFINERY,StationKind.TRADE)}
            .sortedBy{system.stationKind(it).ordinal}
        // Prefer T2 at smaller outposts, T3 in major systems. Both share
        // actual numbered ports, including the strict S/M/L/XL envelopes.
        for(station in homes){
            val models=if(system.stations.size>=3)listOf(5,4) else listOf(4,5)
            for(model in models){
                val hull=hull(faction,true,model)
                val port=free.firstOrNull{it.station==station&&it.key !in used&&it.accepts(hull)}?:continue
                val d=deposits.firstOrNull{rock->result.none{it.mine?.id==rock.id}}?:break
                val id=FIRST_MINER_ID+system.id*10+station*2+(model-4)
                val fit=NpcShipyard.commission(id,FleetHullKey(faction,true,model))
                result.add(TrafficCraft(id,CivilianFleet.label(model)+" · "+(station+1),true,model,hull,
                    fit.cruiseSpeed.toDouble(),"Добыча / доставка руды",port,port,fit,MiningSite.from(d)))
                used.add(port.key)
                // One ship at a small industrial outpost. A large hub can
                // host both mining classes when the remaining ports fit.
                if(system.stations.size<3)break
            }
        }
        return result
    }
    const val FIRST_MINER_ID=50000
    const val FIRST_ID=10000
}
