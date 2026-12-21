package com.astraquor.game.model

/** Actual fabrication orders for the Targon yard, independent of M7's
 * cargo and credits. A serial fixes the complete equipment manifest at
 * the moment the order is accepted, including mirrored turret banks. */
enum class YardPhase(val label:String){
    WAITING("Ожидает материалы"),HULL("Сборка корпуса"),SYSTEMS("Монтаж оборудования"),
    READY("Готов · ожидает выпуск"),DEPLOYED("Передан флоту")
}
data class YardRecipe(val hull:Map<CargoItem,Int>,val systems:Map<CargoItem,Int>,val hullSeconds:Double,val systemSeconds:Double){
    val total get()=(hull.keys+systems.keys).associateWith{(hull[it]?:0)+(systems[it]?:0)}
}
data class YardOrder(val serial:Int,val key:FleetHullKey,val phase:YardPhase=YardPhase.WAITING,val elapsed:Double=0.0){
    val loadout get()=NpcShipyard.commission(serial,key)
    val name get()=FleetBlueprints.get(key.faction,key.civilian,key.index).name
    val recipe get()=ShipyardProduction.recipe(loadout)
    val progress get()=when(phase){
        YardPhase.WAITING->0f
        YardPhase.HULL->(.65*elapsed/recipe.hullSeconds).toFloat()
        YardPhase.SYSTEMS->(.65+.35*elapsed/recipe.systemSeconds).toFloat()
        else->1f
    }.coerceIn(0f,1f)
}

/** Finite first reinforcement wave. Both phases consume a single atomic
 * material reservation when construction starts; no free completed modules.
 * Missing components can be fabricated from local refined stocks while waiting.
 * These are provisional game-unit recipes, not masses of the 3D ships. */
class ShipyardProduction{
    private var clock=0.0
    private var supplyClock=0.0
    private val jobs=mutableListOf<YardOrder>()
    val orders get()=jobs.toList()
    val ready get()=jobs.filter{it.phase==YardPhase.READY}
    val deployed get()=jobs.count{it.phase==YardPhase.DEPLOYED}
    val waiting get()=jobs.count{it.phase==YardPhase.WAITING}
    val building get()=jobs.count{it.phase==YardPhase.HULL||it.phase==YardPhase.SYSTEMS}
    fun missing(order:YardOrder,market:StationEconomy):Map<CargoItem,Int> =
        if(order.phase!=YardPhase.WAITING)emptyMap() else order.recipe.total.mapValues{(item,n)->
            (n-market.quantity(STATION,item)).coerceAtLeast(0)
        }.filterValues{it>0}

    /** Refined goods are prioritized by incoming freighters. Existing
     * component recipes complement them; no missing stock is conjured. */
    fun requirements(market:StationEconomy):Map<CargoItem,Int>{
        val demand=mutableMapOf<CargoItem,Int>()
        for(job in jobs.filter{it.phase==YardPhase.WAITING}){
            job.recipe.total.forEach{(item,n)->demand[item]=(demand[item]?:0)+n}
        }
        for((item,inputs) in componentInputs.entries.toList().asReversed()){
            val need=((demand[item]?:0)-market.quantity(STATION,item)).coerceAtLeast(0)
            if(need>0)for((input,n) in inputs)demand[input]=(demand[input]?:0)+n*need
        }
        return demand
    }
    fun demand(market:StationEconomy)=requirements(market).mapValues{(item,n)->
        (n-market.quantity(STATION,item)).coerceAtLeast(0)
    }.filterValues{it>0}
    fun advance(dt:Double,market:StationEconomy,allowStart:Boolean=true){
        if(!dt.isFinite()||dt<=0.0)return
        val step=dt.coerceAtMost(1.0)
        clock+=step
        // Requests arrive gradually so existing traffic/saves are unaffected at startup.
        val wanted=(clock/ORDER_INTERVAL).toInt().coerceAtMost(wave.size)
        while(jobs.size<wanted){
            val i=jobs.size
            jobs.add(YardOrder(FIRST_SERIAL+i,wave[i]))
        }
        supplyClock+=step
        if(supplyClock>=SUPPLY_INTERVAL){
            supplyClock-=SUPPLY_INTERVAL
            val pending=jobs.filter{it.phase==YardPhase.WAITING}
            for(next in listOfNotNull(pending.firstOrNull(),pending.firstOrNull{it.key.mining}).distinct()){
                for((item,need) in missing(next,market)){
                    val inputs=componentInputs[item]?:continue
                    // No output if the complete recipe cannot be reserved.
                    repeat(minOf(need,4)){market.fabricate(STATION,item,inputs)}
                }
            }
        }
        val active=jobs.indexOfFirst{it.phase==YardPhase.HULL||it.phase==YardPhase.SYSTEMS}
        if(active>=0){
            val j=jobs[active]
            val elapsed=j.elapsed+step
            val limit=if(j.phase==YardPhase.HULL)j.recipe.hullSeconds else j.recipe.systemSeconds
            jobs[active]=if(elapsed>=limit){
                if(j.phase==YardPhase.HULL)j.copy(phase=YardPhase.SYSTEMS,elapsed=0.0)
                else j.copy(phase=YardPhase.READY,elapsed=0.0)
            }else j.copy(elapsed=elapsed)
        }else if(allowStart){
            // Oldest materially ready order; a shortage cannot deadlock the yard.
            val i=jobs.indexOfFirst{it.phase==YardPhase.WAITING&&missing(it,market).isEmpty()}
            if(i>=0&&market.takeBatch(STATION,jobs[i].recipe.total))
                jobs[i]=jobs[i].copy(phase=YardPhase.HULL,elapsed=0.0)
        }
    }
    fun markDeployed(serial:Int):Boolean{
        val i=jobs.indexOfFirst{it.serial==serial&&it.phase==YardPhase.READY}
        if(i<0)return false
        jobs[i]=jobs[i].copy(phase=YardPhase.DEPLOYED,elapsed=0.0)
        return true
    }
    fun encode():String=(listOf(clock.toString(),supplyClock.toString())+
        jobs.map{"${it.serial}:${it.phase.name}:${it.elapsed}"}).joinToString(";")
    fun restore(value:String):Boolean{
        val p=value.split(';')
        if(p.size !in 2..(2+wave.size))return false
        val c=p[0].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}?:return false
        val supply=p[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..SUPPLY_INTERVAL}?:return false
        val restored=mutableListOf<YardOrder>()
        for((i,token) in p.drop(2).withIndex()){
            val v=token.split(':');if(v.size!=3||v[0].toIntOrNull()!=FIRST_SERIAL+i)return false
            val phase=YardPhase.values().firstOrNull{it.name==v[1]}?:return false
            val elapsed=v[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}?:return false
            val j=YardOrder(FIRST_SERIAL+i,wave[i],phase,elapsed)
            val limit=when(phase){YardPhase.HULL->j.recipe.hullSeconds;YardPhase.SYSTEMS->j.recipe.systemSeconds;else->0.0}
            if(elapsed>limit)return false
            restored.add(j)
        }
        if(restored.count{it.phase==YardPhase.HULL||it.phase==YardPhase.SYSTEMS}>1)return false
        if(restored.size>(c/ORDER_INTERVAL).toInt().coerceAtMost(wave.size))return false
        clock=c;supplyClock=supply;jobs.clear();jobs.addAll(restored)
        return true
    }
    companion object{
        const val STATION=0
        const val FIRST_SERIAL=4000
        const val ORDER_INTERVAL=8.0
        const val SUPPLY_INTERVAL=15.0
        // Ordered demands belong to this faction, not the player's wallet.
        val wave=listOf(FleetHullKey(2,false,0),FleetHullKey(2,true,1),
            FleetHullKey(2,false,4),FleetHullKey(2,true,2),FleetHullKey(2,true,4),FleetHullKey(2,true,5))
        val componentInputs=mapOf(
            CargoItem.FRAME to mapOf(CargoItem.STEEL to 2),
            CargoItem.MOTOR to mapOf(CargoItem.NICKEL_ALLOY to 1,CargoItem.COPPER to 1),
            CargoItem.ARMOR_PANEL to mapOf(CargoItem.STEEL to 1,CargoItem.NICKEL_ALLOY to 1),
            CargoItem.CHIP to mapOf(CargoItem.COPPER to 1,CargoItem.SILICON to 1),
            CargoItem.CONTROL to mapOf(CargoItem.CHIP to 2,CargoItem.SILICON to 1),
            CargoItem.CELL to mapOf(CargoItem.NICKEL_ALLOY to 1,CargoItem.COPPER to 1),
            CargoItem.CONTAINER to mapOf(CargoItem.STEEL to 1),
            CargoItem.DRILL to mapOf(CargoItem.STEEL to 2,CargoItem.NICKEL_ALLOY to 1,CargoItem.COPPER to 1),
            CargoItem.TURRET_S_MODULE to mapOf(CargoItem.STEEL to 1,CargoItem.NICKEL_ALLOY to 1,CargoItem.CHIP to 1),
            CargoItem.TURRET_M_MODULE to mapOf(CargoItem.STEEL to 2,CargoItem.NICKEL_ALLOY to 2,CargoItem.CHIP to 2),
            CargoItem.TURRET_L_MODULE to mapOf(CargoItem.STEEL to 3,CargoItem.NICKEL_ALLOY to 3,CargoItem.CHIP to 3),
            CargoItem.SHIELD_MODULE to mapOf(CargoItem.CELL to 1,CargoItem.CHIP to 2),
            CargoItem.REACTOR_MODULE to mapOf(CargoItem.CELL to 2,CargoItem.COPPER to 2),
            CargoItem.DRIVE_MODULE to mapOf(CargoItem.MOTOR to 2,CargoItem.NICKEL_ALLOY to 1),
            CargoItem.SCANNER_MODULE to mapOf(CargoItem.CONTROL to 1,CargoItem.CHIP to 1)
        )
        fun recipe(fit:NpcLoadout):YardRecipe{
            val scale=intArrayOf(1,3,7,13)[fit.size.ordinal]
            val hull=linkedMapOf(CargoItem.STEEL to 3*scale,CargoItem.FRAME to scale,
                CargoItem.ARMOR_PANEL to scale)
            if(fit.key.civilian)hull[CargoItem.CONTAINER]=scale
            val systems=linkedMapOf<CargoItem,Int>()
            fun add(item:CargoItem,n:Int){if(n>0)systems[item]=(systems[item]?:0)+n}
            for(d in fit.drives){
                add(CargoItem.DRIVE_MODULE,1)
                add(CargoItem.NICKEL_ALLOY,scale)
            }
            for(g in fit.shields){
                add(CargoItem.SHIELD_MODULE,1);add(CargoItem.CELL,scale/3)
            }
            for(r in fit.reactors){
                add(CargoItem.REACTOR_MODULE,1);add(CargoItem.COPPER,scale/2)
                if(fit.size>=ShipSizeClass.L)add(CargoItem.COBALT_ALLOY,if(r==ReactorType.HEAVY)3 else 1)
            }
            for(a in fit.armor)add(CargoItem.ARMOR_PANEL,scale/3+if(a==ArmorPlate.HEAVY)2 else 1)
            for(s in fit.scanners){add(CargoItem.SCANNER_MODULE,1);add(CargoItem.CHIP,s.resolution)}
            for(t in fit.weapons.values){
                add(CargoItem.turret(t.mount),1)
            }
            if(fit.key.mining){
                val count=if(fit.key.index==4)2 else MiningFleet.COUNT
                add(CargoItem.DRILL,count);add(CargoItem.CONTROL,count)
                if(fit.key.index==5){
                    // An actual four-drone industrial wing is installed on
                    // the hull; finished units consume their subassemblies.
                    add(CargoItem.FRAME,count);add(CargoItem.MOTOR,count)
                    add(CargoItem.CELL,count);add(CargoItem.CONTAINER,count)
                }
            }
            add(CargoItem.STEEL,fit.missiles.size*2)
            if(fit.size>=ShipSizeClass.L)add(CargoItem.ASTRAQUOR_CRYSTAL,fit.size.ordinal-1)
            return YardRecipe(hull,systems,12.0+scale*5.0,8.0+scale*3.0)
        }
    }
}
