package com.astraquor.game.render

import com.astraquor.game.model.*

/** One initial population for the Targon-owned sector. Use the existing
 * catalogue hulls, never placeholder meshes or combat practice targets. */
object AltairTraffic{
    fun ship(civilian:Boolean,index:Int,faction:Int=SectorTraffic.OWNER_FACTION)=if(civilian)CivilianFleet.ships(faction)[index]
        else RaceFleet.ships(faction)[index]
    fun hull(ship:VektarFleet.Ship):TrafficHull{
        val size=CarrierHangar.physicalSize(ship)
        return TrafficHull(ship.lengthMeters,size.x.toDouble(),size.y.toDouble())
    }
    val centreByModel:Map<Pair<Boolean,Int>,com.badlogic.gdx.math.Vector3> by lazy{
        ((0 until CivilianFleet.COUNT).map{true to it}+(0..5).map{false to it}).associateWith{(civilian,index)->CarrierHangar.bounds(ship(civilian,index)).center}
    }
    private val otherCentres=mutableMapOf<Triple<Int,Boolean,Int>,com.badlogic.gdx.math.Vector3>()
    @Synchronized fun centre(civilian:Boolean,index:Int,faction:Int)=if(faction==SectorTraffic.OWNER_FACTION)centreByModel.getValue(civilian to index)
        else otherCentres.getOrPut(Triple(faction,civilian,index)){CarrierHangar.bounds(ship(civilian,index,faction)).center}
    private data class Assignment(val civilian:Boolean,val index:Int,val a:Int,val b:Int,val operation:String)
    private val assignments=listOf(
        Assignment(true,0,2,0,"Посадка пассажиров"),
        Assignment(false,0,3,2,"Пополнение запасов"),
        Assignment(false,1,3,1,"Обслуживание патруля"),
        Assignment(true,1,1,2,"Погрузка / разгрузка"),
        Assignment(false,2,3,0,"Обслуживание / ремонт"),
        Assignment(false,3,2,3,"Пополнение запасов"),
        Assignment(false,4,0,3,"Обслуживание патруля"),
        Assignment(false,4,0,2,"Обслуживание патруля"),
        Assignment(false,4,1,2,"Обслуживание патруля"),
        Assignment(false,4,1,3,"Обслуживание патруля"),
        Assignment(true,2,1,2,"Погрузка / разгрузка"),
        Assignment(true,2,1,0,"Погрузка / разгрузка"),
        Assignment(true,3,2,3,"Посадка пассажиров"),
        Assignment(false,5,0,3,"Пополнение запасов")
    )
    fun create():SectorTraffic{
        val used=mutableSetOf<Triple<Int,Boolean,Int>>()
        val craft=assignments.mapIndexedNotNull{i,a->
            val model=ship(a.civilian,a.index)
            val h=hull(model)
            // Reserve both ends atomically. An oversized ship is not spawned
            // into an incompatible bay, even if its length class matches.
            fun free(station:Int)=StationPortLayout.allPorts.firstOrNull{it.station==station&&it.key !in used&&it.accepts(h)}
            val source=free(a.a)?:return@mapIndexedNotNull null
            val dest=free(a.b)?:return@mapIndexedNotNull null
            used.add(source.key);used.add(dest.key)
            val label=if(a.civilian)CivilianFleet.roles[a.index] else model.name
            val serial=SectorTraffic.FIRST_ID+i
            val loadout=NpcShipyard.commission(serial,FleetHullKey(SectorTraffic.OWNER_FACTION,a.civilian,a.index))
            val speed=loadout.cruiseSpeed.toDouble()
            TrafficCraft(SectorTraffic.FIRST_ID+i,label+"-"+(i+1).toString().padStart(2,'0'),a.civilian,a.index,h,speed,a.operation,source,dest,loadout)
        }
        return SectorTraffic(craft)
    }
}
