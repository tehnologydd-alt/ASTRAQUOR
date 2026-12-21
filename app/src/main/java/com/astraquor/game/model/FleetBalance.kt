package com.astraquor.game.model

/** Counts commissioned hull assignments only, including idle reserves.
 * A destroyed hull stays in the denominator until its replacement returns.
 * Uncommissioned plans are never counted as available ships. */
internal enum class FleetRole {
    MILITARY, FREIGHT, MINING, PASSENGER;
    companion object {
        fun of(key:FleetHullKey)=when{
            !key.civilian->MILITARY
            key.mining->MINING
            key.index in 1..2->FREIGHT
            else->PASSENGER
        }
    }
}
internal data class FleetPool(val alive:Int=0,val missing:Int=0){
    val total get()=alive+missing
    val percent get()=if(total==0)100 else alive*100/total
    val label get()="$alive/$total"
}
internal class FleetCensus {
    private val alive=IntArray(FleetRole.values().size)
    private val lost=IntArray(FleetRole.values().size)
    var ready=0
        private set
    var mediumReady=0
        private set
    var patrolReady=0
        private set
    var activePatrols=0
        private set
    var complete=false
    private var refineryFill=0
    private var refineryItems=0
    private var yardFill=0
    private var yardItems=0
    // Measure small operating buffers, not full warehouse capacity or a
    // fictitious credit cost. Rare minerals are not required for every hull.
    val industrialPercent get()=minOf(
        if(refineryItems==0)100 else refineryFill/refineryItems,
        if(yardItems==0)100 else yardFill/yardItems)
    fun recordMarket(market:StationEconomy){
        for(station in 0 until market.stationCount)when(market.role(station)){
            StationKind.REFINERY->for(item in commonOre){
                refineryFill+=minOf(100,market.quantity(station,item)*100/200);refineryItems++
            }
            StationKind.SHIPYARD->{
                for(item in commonMaterials){yardFill+=minOf(100,market.quantity(station,item)*100/80);yardItems++}
                for(item in basicParts){yardFill+=minOf(100,market.quantity(station,item)*100/40);yardItems++}
            }
            else->Unit
        }
    }
    fun pool(role:FleetRole)=FleetPool(alive[role.ordinal],lost[role.ordinal])
    val logisticsPercent get()=minOf(pool(FleetRole.FREIGHT).percent,pool(FleetRole.MINING).percent)

    fun record(h:NpcMaintenance,patrol:Boolean=false,active:Boolean=false,available:Boolean=true){
        val role=FleetRole.of(h.fit.key)
        if(h.alive)alive[role.ordinal]++ else lost[role.ordinal]++
        if(!h.alive||role!=FleetRole.MILITARY)return
        if(patrol&&active)activePatrols++
        if(!available)return
        // Defences refer to the actual commissioned equipment, not its
        // nominal blueprint or just a rendered contact.
        val defence=h.fit.maxShield.toLong()+h.fit.maxArmor
        val intact=h.shield.toLong()+h.armor
        if(h.hullFraction<.65f||h.fit.weapons.isEmpty()||intact*100<defence*35)return
        ready++
        if(h.fit.size>=ShipSizeClass.M)mediumReady++
        if(patrol)patrolReady++
    }
    fun readiness()=FleetReadiness(ready,mediumReady,pool(FleetRole.MILITARY).total,logisticsPercent,patrolReady,complete,industrialPercent)

    /** Factories never skip a feasible essential logistics replacement in
     * favour of an optional military order during a supply crisis.
     * Equal priorities retain arrival order; unavailable materials never
     * stall a lower-priority order that can actually start. */
    fun replacementPriority(key:FleetHullKey,atWar:Boolean):Int {
        if(!complete)return 0 // avoid biased ordering while sectors restore
        val role=FleetRole.of(key)
        if(role==FleetRole.MINING||role==FleetRole.FREIGHT){
            if(pool(role).percent<70)return 0
            return 2
        }
        if(role==FleetRole.MILITARY)return if(atWar&&logisticsPercent>=70&&industrialPercent>=50)1 else 3
        return 4
    }
    companion object{
        private val commonOre=listOf(CargoItem.IRON_ORE,CargoItem.NICKEL_ORE,CargoItem.COBALT_ORE,CargoItem.COPPER_ORE,CargoItem.SILICON_ORE)
        private val commonMaterials=listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COPPER,CargoItem.SILICON)
        private val basicParts=listOf(CargoItem.FRAME,CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.MOTOR)
    }
}

internal object FleetBalance {
    /** A finite expedition force: peacetime keeps a reserve at home,
     * tension raises mobilisation, war uses all commissioned base slots.
     * Existing sorties are never erased if the limit falls. */
    fun patrolLimit(bases:Int,relation:FactionRelation):Int {
        if(bases<=0)return 0
        val percent=when(relation){
            FactionRelation.WAR->100
            FactionRelation.TENSION->65
            else->40
        }
        return ((bases*percent+99)/100).coerceAtLeast(2).coerceAtMost(bases)
    }
}
