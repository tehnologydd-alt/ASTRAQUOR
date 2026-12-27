package com.astraquor.game.model

import com.astraquor.game.model.CargoItem.*

/** Manual onboard reclamation. Source IDs distinguish packed goods, unloaded
 * ammunition, and each real equipment inventory. Installed equipment is never
 * part of this ledger. No new inventory or save fields are required. */
object M7Recycling {
    const val MAX_BATCH=1000
    const val ENERGY_PER_UNIT=12
    const val RECOVERY_PERCENT=60
    enum class Source { PACKED, AMMO, TURRET, ARMOR, SHIELD, REACTOR, ENGINE, SCANNER, LEGACY }
    data class Key(val source:Source,val index:Int)
    data class Entry(val key:Key,val label:String,val icon:CargoItem,val total:Int,val available:Int)
    data class Preview(val entry:Entry,val quantity:Int,val outputs:Map<CargoItem,Int>,val energy:Int,val blocked:String?){
        val ready get()=blocked==null
    }
    private fun missileItem(type:MissileType)=when(type){
        MissileType.LIGHT->MISSILE_LIGHT;MissileType.STANDARD->MISSILE_STANDARD
        MissileType.HEAVY->MISSILE_HEAVY;MissileType.ENERGY->MISSILE_ENERGY;MissileType.EMP->MISSILE_EMP
    }
    private fun eligible(item:CargoItem)=item.equipment||
        (item.group==CargoGroup.COMPONENTS||item.group==CargoGroup.PRODUCTS)&&ProductionPlanner.recipeFor(item)!=null
    internal fun stock(s:GameState,source:Source):IntArray?=when(source){
        Source.PACKED->null;Source.AMMO->s.missileStock;Source.TURRET->s.turretStock
        Source.ARMOR->s.armorStock;Source.SHIELD->s.shieldStock;Source.REACTOR->s.reactorStock
        Source.ENGINE->s.engineStock;Source.SCANNER->s.scannerStock;Source.LEGACY->s.stock
    }
    fun entries(s:GameState):List<Entry>{
        val result=mutableListOf<Entry>()
        val reserved=s.workshop.reservationsFor(null,s.productionReservations())
        fun add(source:Source,index:Int,label:String,icon:CargoItem,total:Int,free:Int=total){
            if(total>0)result.add(Entry(Key(source,index),label,icon,total,free.coerceIn(0,total)))
        }
        fun missileFree(type:MissileType,total:Int):Int{
            val item=missileItem(type)
            return (s.productionQuantity(item)-reserved[item.ordinal]).coerceIn(0L,total.toLong()).toInt()
        }
        for(item in CargoItem.values().filter(::eligible)){
            val total=M7Workshop.stock(item,s.cargo,s.warehouse).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val missile=MissileType.values().firstOrNull{missileItem(it)==item}
            val free=if(missile!=null)missileFree(missile,total) else (total.toLong()-reserved[item.ordinal]).coerceIn(0L,total.toLong()).toInt()
            add(Source.PACKED,item.ordinal,item.label,item,total,free)
        }
        MissileType.values().forEach{type->val n=s.missileStock[type.ordinal];add(Source.AMMO,type.ordinal,type.label,missileItem(type),n,missileFree(type,n))}
        TurretType.values().forEach{type->add(Source.TURRET,type.ordinal,type.label,CargoItem.turret(type.mount),s.turretStock[type.ordinal])}
        ArmorPlate.values().forEach{type->add(Source.ARMOR,type.ordinal,"Броня · "+type.label,ARMOR_PANEL,s.armorStock[type.ordinal])}
        ShieldGenerator.values().forEach{type->add(Source.SHIELD,type.ordinal,"Щит · "+type.label,SHIELD_MODULE,s.shieldStock[type.ordinal])}
        ReactorType.values().forEach{type->add(Source.REACTOR,type.ordinal,"Реактор · "+type.label,REACTOR_MODULE,s.reactorStock[type.ordinal])}
        EngineType.values().forEach{type->add(Source.ENGINE,type.ordinal,"Двигатель · "+type.label,DRIVE_MODULE,s.engineStock[type.ordinal])}
        ScannerType.values().forEach{type->add(Source.SCANNER,type.ordinal,"Сканер · "+type.label,SCANNER_MODULE,s.scannerStock[type.ordinal])}
        for(i in listOf(0,1,9,10))add(Source.LEGACY,i,Catalog.modules[i],if(i==0)TURRET_S_MODULE else CONTROL,s.stock[i])
        return result
    }
    /** Existing manufacturing bills are reversed at 60%, rounded down over
     * the selected batch. Purchased equipment has conservative salvage kits
     * because no M7 construction blueprint exists for those particular models. */
    private fun hardware(entry:Entry):Map<CargoItem,Int>{
        return when(entry.icon){
            TURRET_S_MODULE->mapOf(CHIP to 3,CONTROL to 1)
            TURRET_M_MODULE->mapOf(CHIP to 6,CONTROL to 2)
            TURRET_L_MODULE->mapOf(CHIP to 10,CONTROL to 3,MOTOR to 1)
            SHIELD_MODULE->mapOf(CHIP to 4,CELL to 1)
            REACTOR_MODULE->mapOf(CHIP to 6,CELL to 2)
            DRIVE_MODULE->mapOf(CHIP to 4,MOTOR to 1,CONTROL to 1)
            SCANNER_MODULE->mapOf(CHIP to 3,CONTROL to 1)
            ARMOR_PANEL->mapOf(ARMOR_PANEL to (1+entry.key.index/2),CHIP to 2)
            else->mapOf(CHIP to 5,CONTROL to 1)
        }
    }
    fun outputs(entry:Entry,count:Int):Map<CargoItem,Int>{
        if(count !in 1..MAX_BATCH)return emptyMap()
        val recipe=if(entry.key.source==Source.PACKED||entry.key.source==Source.AMMO)ProductionPlanner.recipeFor(entry.icon) else null
        val equipment=M7EquipmentBlueprints.find(entry.key)
        if(equipment!=null)return equipment.inputs.mapValues{(_,n)->(n.toLong()*count*RECOVERY_PERCENT/100L).toInt()}.filterValues{it>0}
        return if(recipe!=null)recipe.inputs.mapValues{(_,n)->(n.toLong()*count*RECOVERY_PERCENT/(100L*recipe.output)).toInt()}.filterValues{it>0}
        else hardware(entry).mapValues{it.value*count}
    }
    private fun nextWarehouse(s:GameState,entry:Entry,count:Int,outputs:Map<CargoItem,Int>):IntArray?{
        val next=s.warehouse.copyOf()
        if(entry.key.source==Source.PACKED)next[entry.key.index]-=minOf(count,next[entry.key.index])
        for((item,n) in outputs){
            if(next[item.ordinal]>Int.MAX_VALUE-n)return null
            next[item.ordinal]+=n
        }
        if(next.any{it<0}||M7Workshop.warehouseMass(next)>M7Workshop.WAREHOUSE_MASS_LIMIT||
            M7Workshop.warehouseVolume(next)>M7Workshop.WAREHOUSE_VOLUME_LIMIT)return null
        return next
    }
    fun preview(s:GameState,key:Key,count:Int):Preview?{
        val entry=entries(s).firstOrNull{it.key==key}?:return null
        val output=outputs(entry,count)
        val energy=count.coerceIn(0,MAX_BATCH)*ENERGY_PER_UNIT
        val reason=when{
            !s.workshopReady->"Переработка недоступна в текущем состоянии"
            count !in 1..MAX_BATCH->"Выберите от 1 до "+MAX_BATCH
            count>entry.available->"Недостаточно свободных изделий"
            output.isEmpty()->"Увеличьте партию: выход меньше целой единицы"
            s.workshopAvailableEnergy<energy->"Недостаточно энергии"
            nextWarehouse(s,entry,count,output)==null->"Недостаточно места на складе"
            else->null
        }
        return Preview(entry,count,output,energy,reason)
    }
    fun recycle(s:GameState,key:Key,count:Int):Boolean{
        val p=preview(s,key,count)?:return false
        if(!p.ready)return false
        val next=nextWarehouse(s,p.entry,count,p.outputs)?:return false
        if(key.source==Source.PACKED){
            val fromWarehouse=minOf(count,s.warehouse[key.index])
            val fromCargo=count-fromWarehouse
            if(s.cargo[key.index]<fromCargo)return false
            s.cargo[key.index]-=fromCargo
        }else{
            val src=stock(s,key.source)?:return false
            if(src[key.index]<count)return false
            src[key.index]-=count
        }
        next.copyInto(s.warehouse)
        s.energy-=p.energy
        s.refreshProductionPlan()
        s.workshop.wake()
        s.log("М7 · Переработка: "+p.entry.label+" × "+count+" → "+p.outputs.entries.joinToString(", "){it.key.label+" "+it.value+" "+it.key.unit})
        return true
    }
}
