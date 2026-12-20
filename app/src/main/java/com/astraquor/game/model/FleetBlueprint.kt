package com.astraquor.game.model

import com.astraquor.game.render.CarrierHangar
import com.astraquor.game.render.CivilianFleet
import com.astraquor.game.render.RaceFleet
import kotlin.math.roundToInt

/** Immutable specifications of a NPC hull, not the inventory of an instance.
 * External weapon slots are read from real model fixtures. Internal slots,
 * passenger capacity and non-freight storage are the outfitting plan.
 * Actual equipment comes from NpcShipyard; service slots remain reserved. */
data class FleetHullKey(val faction:Int,val civilian:Boolean,val index:Int){
    val mining get()=civilian&&CivilianFleet.isMiner(index)
    init{require(faction in 0..3&&index in 0..(if(civilian)CivilianFleet.COUNT-1 else 5))}
}
enum class FleetSystem(val label:String){
    SHIELD("Генераторы щитов"),REACTOR("Реакторы"),DRIVE("Двигательные блоки"),
    ARMOR("Комплекты брони"),SCANNER("Сканеры"),SERVICE("Сервисные модули")
}
data class FleetSystemSlot(val id:String,val system:FleetSystem,val hullClass:ShipSizeClass)
data class FleetWeaponSlot(val id:String,val mount:MountClass,val lower:Boolean,val standard:TurretType,val bank:String=id){
    fun accepts(type:TurretType)=type.mount==mount
}
data class FleetCargo(val massKg:Long,val volumeLitres:Long,val freight:Boolean){
    init{require(massKg>=0&&volumeLitres>=0&&(!freight||massKg>0))}
}
data class FleetBlueprint(val key:FleetHullKey,val name:String,val role:String,val size:ShipSizeClass,
    val length:Int,val beam:Int,val height:Int,val cargo:FleetCargo,val passengers:Int,
    val turretSlots:List<FleetWeaponSlot>,val missileCells:Int,val nozzles:Int,
    val systemSlots:List<FleetSystemSlot>,val cruiseSpeed:Int,val flightDeck:Boolean,val miningHeads:Int=0,val miningDrones:Int=0){
    fun slots(kind:FleetSystem)=systemSlots.count{it.system==kind}
    fun turrets(kind:MountClass)=turretSlots.count{it.mount==kind}
    val upperTurrets get()=turretSlots.count{!it.lower}
    val lowerTurrets get()=turretSlots.count{it.lower}
}

/** Shared catalogue for shipyard orders, UI and NPC freight.
 * A slot ID is independent of which family or model is fitted later. */
object FleetBlueprints{
    private val cache=mutableMapOf<FleetHullKey,FleetBlueprint>()
    private val militaryRoles=listOf(
        listOf("Дальняя разведка и наблюдение.","Перехват и сопровождение.","Быстрый перехват целей и защита соединений.",
            "Патрулирование и прикрытие малых кораблей.","Эскорт и оборона соединений.","Тяжёлая боевая платформа флота."),
        listOf("Малый автономный разведывательный и охранный аппарат.","Разведка и сопровождение.","Оборона эскадры и дальнее патрулирование.",
            "Многоцелевой боевой корабль.","Платформа для размещения палубных аппаратов.","Тяжёлое командное и боевое судно."),
        listOf("Ближняя поддержка и патрулирование.","Охрана маршрутов и конвоев.","Эскорт и борьба с малыми боевыми кораблями.",
            "Усиленная патрульная платформа.","Оборона крупных соединений.","Тяжёлая бронированная боевая платформа."),
        listOf("Разведка и наблюдение.","Быстрый эскорт и перехват.","Прикрытие маршрутов и эскадр.",
            "Маневренная многоцелевая боевая платформа.","Командование соединением и его прикрытие.","Тяжёлая боевая платформа флота.")
    )

    /** Preserve the currently simulated T2/T3 freight limits. Shuttle and
     * liner capacities refer to baggage, not station freight contracts.
     * Military capacities are reserved for future onboard stores. */
    fun cargo(key:FleetHullKey,size:ShipSizeClass):FleetCargo{
        val kg=if(key.civilian)longArrayOf(6_000L,120_000L,600_000L,90_000L,180_000L,720_000L)[key.index]
            else if(key.faction==1&&key.index==0)0L else when(size){
                ShipSizeClass.S->2_000L
                ShipSizeClass.M->20_000L
                ShipSizeClass.L->80_000L
                ShipSizeClass.XL->240_000L
            }
        return FleetCargo(kg,kg*2L,key.civilian&&(key.index in 1..2||key.mining))
    }
    fun cruiseSpeed(size:ShipSizeClass)=when(size){
        ShipSizeClass.S->370
        ShipSizeClass.M->310
        ShipSizeClass.L->260
        ShipSizeClass.XL->210
    }

    private fun systems(size:ShipSizeClass):List<FleetSystemSlot>{
        val n=size.ordinal+1
        val slots=mapOf(FleetSystem.SHIELD to n,
            FleetSystem.REACTOR to if(n>=3)2 else 1,
            FleetSystem.DRIVE to if(n>=3)2 else 1,
            FleetSystem.ARMOR to n,FleetSystem.SCANNER to 1,
            FleetSystem.SERVICE to n-1)
        return slots.flatMap{(system,count)->List(count){i->
            FleetSystemSlot(system.name.lowercase()+"_"+i,system,size)
        }}
    }
    @Synchronized fun get(faction:Int,civilian:Boolean,index:Int):FleetBlueprint{
        val key=FleetHullKey(faction,civilian,index)
        return cache.getOrPut(key){build(key)}
    }
    private fun build(key:FleetHullKey):FleetBlueprint{
        val ship=if(key.civilian)CivilianFleet.ships(key.faction)[key.index]
            else RaceFleet.ships(key.faction)[key.index]
        val size=ShipSizeClass.forLength(ship.lengthMeters)
        val dimensions=CarrierHangar.physicalSize(ship)
        val civilianWeapons=if(key.civilian)CivilianFleet.weapons(key.index) else emptyList()
        val weapons=ship.hardpoints.mapIndexedNotNull{i,m->
            val weapon=m.type?:civilianWeapons.getOrNull(i)?:return@mapIndexedNotNull null
            // Mirror partners keep the same equipment family. Axis guns
            // remain individual banks. Match actual hull coordinates.
            val mirror=if(kotlin.math.abs(m.x)<.001f)null else ship.hardpoints.firstOrNull{other->
                other.id!=m.id&&other.inverted==m.inverted&&
                    kotlin.math.abs(other.x+m.x)<.001f&&kotlin.math.abs(other.z-m.z)<.001f&&
                    (other.type?:civilianWeapons.getOrNull(ship.hardpoints.indexOf(other)))?.mount==weapon.mount
            }
            FleetWeaponSlot(m.id,weapon.mount,m.inverted,weapon,if(mirror==null)m.id else minOf(m.id,mirror.id))
        }
        val role=if(key.civilian)CivilianFleet.descriptions[key.index] else militaryRoles[key.faction][key.index]
        val passengers=if(key.civilian)when(key.index){0->24;3->1200;else->0} else 0
        return FleetBlueprint(key,ship.name,role,size,ship.lengthMeters,dimensions.x.roundToInt().coerceAtLeast(1),
            dimensions.y.roundToInt().coerceAtLeast(1),cargo(key,size),passengers, weapons,
            ship.missileCells.size,ship.nozzles.size,systems(size),cruiseSpeed(size),
            !key.civilian&&key.faction==1&&key.index==4,ship.miningHeads.size,ship.miningHangar?.berths?.size?:0)
    }
}
