package com.astraquor.game.model

import kotlin.random.Random
import kotlin.math.roundToInt

/** One completed NPC shipyard fit. Equipment is private to its hull and
 * never debits M7's inventory. Internal models use class-scaled ratings. */
data class NpcLoadout(
    val serial:Int,val key:FleetHullKey,val size:ShipSizeClass,
    val weapons:Map<String,TurretType>,val shields:List<ShieldGenerator>,
    val reactors:List<ReactorType>,val drives:List<EngineType>,val armor:List<ArmorPlate>,
    val scanners:List<ScannerType>,val missiles:List<MissileType>,
    val reservedServiceSlots:Int
){
    // Existing shop models are the XL reference; smaller hulls get smaller
    // versions of the same technology, not a battleship's full-size module.
    private val rating get()=when(size){ShipSizeClass.S->.12f;ShipSizeClass.M->.26f;ShipSizeClass.L->.48f;ShipSizeClass.XL->.75f}
    val combatRating:CombatRating by lazy(LazyThreadSafetyMode.PUBLICATION){CombatRatings.npc(this)}
    val defense get()=FactionDefense.forFaction(key.faction)
    // Retain pre-specialization maxima to migrate wounded ships proportionally.
    internal val baseMaxShield get()=(shields.sumOf{it.capacity}*rating).roundToInt()
    internal val baseMaxArmor get()=(armor.sumOf{it.capacity}*rating).roundToInt()
    val maxShield get()=(baseMaxShield*defense.shieldCapacity).roundToInt()
    val maxArmor get()=(baseMaxArmor*defense.armorCapacity).roundToInt()
    val maxEnergy get()=(reactors.sumOf{it.capacity}*rating).roundToInt()
    val generation get()=reactors.sumOf{it.generation}*rating
    val propulsion get()=FactionPropulsion.forFaction(key.faction)
    val engineDemand get()=drives.sumOf{it.energyDraw.toDouble()}.toFloat()*rating*propulsion.demand
    val accelerationFactor get()=drives.map{it.profile(0).acceleration/EngineType.BASIC.profile(0).acceleration}.average().toFloat().coerceIn(.8f,1.8f)*propulsion.acceleration
    val shieldRate get()=shields.sumOf{it.recovery}*rating*defense.shieldRecovery
    val shieldDelay get()=shields.maxOfOrNull{it.delay}?:0f
    val shieldCost get()=shields.map{1f/it.pointsPerEnergy}.average().toFloat()
    val armorResistance get()=armor.map{it.resistance}.average().roundToInt()
    val speedFactor get()=drives.map{it.profile(0).forward/EngineType.BASIC.profile(0).forward}.average().toFloat().coerceIn(.82f,1.25f)*propulsion.speed
    val turnFactor get()=drives.map{it.profile(0).yaw/EngineType.BASIC.profile(0).yaw}.average().toFloat().coerceIn(.80f,1.35f)*propulsion.turn
    val cruiseSpeed get()=(FleetBlueprints.cruiseSpeed(size)*speedFactor).roundToInt()
    val detectionRange get()=when(scanners.maxOfOrNull{it.resolution}?:1){1->4200f;2->5300f;else->6500f}
    val maxHull get()=when(size){ShipSizeClass.S->6000;ShipSizeClass.M->14000;ShipSizeClass.L->28000;ShipSizeClass.XL->49600}
    fun weapon(id:String)=weapons[id]
    fun weaponStats(type:TurretType)=FactionArmament.forFaction(key.faction,type)
    val maxWeaponRange get()=weapons.values.maxOfOrNull{weaponStats(it).range}?:0f
    fun shotEnergy(type:TurretType)=weaponStats(type).energy*rating
    fun summary():String=weapons.values.groupingBy{it.label}.eachCount().entries.joinToString(" · "){"${it.key} ×${it.value}"}.ifEmpty{"Без турелей"}
    fun systemsSummary()="Щит $maxShield · Броня $maxArmor · Энергия $maxEnergy · ${cruiseSpeed} м/с"
}

/** Deterministic order key: the same vessel keeps its fit through flight,
 * docking, and current save restoration. New serials get new orders.
 * No station production time or module-stock economy is implied yet. */
object NpcShipyard{
    private val cache=linkedMapOf<Pair<Int,FleetHullKey>,NpcLoadout>()
    @Synchronized fun commission(serial:Int,key:FleetHullKey):NpcLoadout{
        val id=serial to key
        cache[id]?.let{return it}
        val fit=assemble(serial,FleetBlueprints.get(key.faction,key.civilian,key.index))
        if(cache.size>=512)cache.remove(cache.keys.first())
        cache[id]=fit
        return fit
    }
    fun assemble(serial:Int,bp:FleetBlueprint):NpcLoadout{
        // Fixed versioned seed independent of frame rate, route and global RNG.
        val rng=Random(serial*1000003+bp.key.faction*10007+bp.key.index*173+(if(bp.key.civilian)7919 else 0))
        val size=bp.size
        val heavy=size>=ShipSizeClass.L
        val civil=bp.key.civilian
        fun <T> choose(options:List<T>)=options[rng.nextInt(options.size)]
        fun <T> fill(system:FleetSystem,options:List<T>)=List(bp.slots(system)){choose(options)}
        val banks=mutableMapOf<String,TurretType>()
        val weapons=bp.turretSlots.associate{slot->
            // The whole mirrored bank gets one family; S/M/L never changes.
            val type=banks.getOrPut(slot.bank){
                val allowed=TurretType.values().filter{slot.accepts(it)&&
                    (!civil||it.family.length<=slot.standard.family.length)}
                choose(allowed)
            }
            slot.id to type
        }
        val shields=fill(FleetSystem.SHIELD,ShieldGenerator.values().filter{heavy||it!=ShieldGenerator.HEAVY})
        val reactors=fill(FleetSystem.REACTOR,ReactorType.values().filter{(heavy||it!=ReactorType.HEAVY)&&it!=ReactorType.BASIC})
            .toMutableList()
        val drives=fill(FleetSystem.DRIVE,EngineType.values().filter{(heavy||it!=EngineType.HEAVY)&&
            (!civil||it!=EngineType.MANEUVER||size==ShipSizeClass.S)})
        val armor=fill(FleetSystem.ARMOR,ArmorPlate.values().filter{heavy||it!=ArmorPlate.HEAVY})
        val scanners=fill(FleetSystem.SCANNER,ScannerType.values().toList())
        // Enough continuous power for engines and a minimum weapons reserve.
        // A full salvo can still drain the finite battery and pause firing.
        val idle=drives.sumOf{it.energyDraw.toDouble()}.toFloat()
        val minimum=idle+weapons.values.sumOf{(it.energy/it.interval).toDouble()}.toFloat()*.20f+8f
        for(i in reactors.indices){
            if(reactors.sumOf{it.generation}>=minimum)break
            reactors[i]=if(heavy)ReactorType.HEAVY else ReactorType.PULSE
        }
        val ammo=List(bp.missileCells.coerceAtMost(4)){
            choose(when(size){
                ShipSizeClass.S->listOf(MissileType.LIGHT)
                ShipSizeClass.M->listOf(MissileType.LIGHT,MissileType.STANDARD)
                else->listOf(MissileType.LIGHT,MissileType.STANDARD,MissileType.HEAVY)
            })
        }
        return NpcLoadout(serial,bp.key,size,weapons,shields,reactors.toList(),drives,armor,scanners,ammo,bp.slots(FleetSystem.SERVICE))
    }
}

/** Mutable ship-local energy, shared by every turret on a vessel. */
class NpcPower(private val loadout:NpcLoadout){
    var energy=loadout.maxEnergy.toFloat()
        private set
    fun advance(dt:Float){energy=(energy+(loadout.generation-loadout.engineDemand)*dt).coerceIn(0f,loadout.maxEnergy.toFloat())}
    fun spend(cost:Float):Boolean{
        if(cost<0f||energy<cost)return false
        energy-=cost;return true
    }
}
