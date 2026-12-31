package com.astraquor.game.model

import com.astraquor.game.model.CargoItem.*
import com.astraquor.game.model.M7Recycling.Source
import com.astraquor.game.model.M7Recycling.Key

/** Model-specific fabrication from onboard components; outputs use the same
 * physical equipment inventories as trade, mounting and reclamation. */
object M7EquipmentBlueprints {
    data class Blueprint(val key:Key,val label:String,val icon:CargoItem,val inputs:Map<CargoItem,Int>,val energy:Int,val group:Int)
    data class Preview(val blueprint:Blueprint,val materials:List<M7Workshop.MaterialAvailability>,val blocked:String?) {
        val ready get()=blocked==null
    }
    val all:List<Blueprint> by lazy {
        val result=mutableListOf<Blueprint>()
        fun add(source:Source,i:Int,label:String,icon:CargoItem,group:Int,energy:Int,vararg parts:Pair<CargoItem,Int>){
            result.add(Blueprint(Key(source,i),label,icon,mapOf(*parts),energy,group))
        }
        TurretType.values().forEach{v->
            val n=v.mount.ordinal+1
            val core=when(v.family){WeaponFamily.KINETIC->STEEL;WeaponFamily.IMPULSE->COPPER;WeaponFamily.LASER->SILICON;WeaponFamily.PLASMA->COBALT_ALLOY}
            add(Source.TURRET,v.ordinal,v.label,CargoItem.turret(v.mount),0,45*n,FRAME to n,CONTROL to (n+1),CHIP to (4*n+v.family.ordinal),core to (n+1))
        }
        ArmorPlate.values().forEach{v->val n=v.ordinal
            add(Source.ARMOR,n,"Броня · "+v.label,ARMOR_PANEL,1,80+20*n,ARMOR_PANEL to (4+3*n),STEEL to (3+n),NICKEL_ALLOY to (2+n))}
        ShieldGenerator.values().forEach{v->val n=v.ordinal
            add(Source.SHIELD,n,"Щит · "+v.label,SHIELD_MODULE,1,100+25*n,FRAME to (2+n),CELL to (3+2*n),CONTROL to (2+n),COBALT_ALLOY to (2+n))}
        EngineType.values().forEach{v->val n=v.ordinal
            add(Source.ENGINE,n,"Двигатель · "+v.label,DRIVE_MODULE,2,100+25*n,FRAME to (2+n),MOTOR to (3+2*n),CONTROL to (2+n),NICKEL_ALLOY to (2+n),CHIP to (10+5*n))}
        ReactorType.values().forEach{v->val n=v.ordinal
            add(Source.REACTOR,n,"Реактор · "+v.label,REACTOR_MODULE,3,120+30*n,FRAME to (2+n),CELL to (4+2*n),CONTROL to (2+n),COBALT_ALLOY to (2+n))}
        ScannerType.values().forEach{v->val n=v.ordinal
            add(Source.SCANNER,n,"Сканер · "+v.label,SCANNER_MODULE,3,65+20*n,CONTROL to (2+n),CHIP to (15+10*n),CELL to (2+n),SILICON to (2+n))}
        for(i in listOf(0,1,9,10))add(Source.LEGACY,i,Catalog.modules[i],CONTROL,3,75,CONTROL to 3,CHIP to 12,CELL to 2,FRAME to 2)
        result
    }
    fun find(key:Key)=all.firstOrNull{it.key==key}
    fun moduleKey(index:Int,ordinal:Int)=Key(when(index){2->Source.ARMOR;3->Source.SHIELD;4->Source.REACTOR;5->Source.ENGINE;6->Source.SCANNER;else->Source.LEGACY},ordinal)
    fun count(s:GameState,key:Key)=M7Recycling.stock(s,key.source)?.getOrNull(key.index)?:0
    fun preview(s:GameState,key:Key):Preview?{
        val b=find(key)?:return null
        val reserved=s.workshop.reservationsFor(null,s.productionReservations(key))
        val needs=b.inputs.map{(item,n)->
            val held=reserved[item.ordinal].coerceAtLeast(0).toLong()
            M7Workshop.MaterialAvailability(item,n.toLong(),(M7Workshop.stock(item,s.cargo,s.warehouse)-held).coerceAtLeast(0),held)
        }
        val blocked=when{
            !s.equipmentTechAllowed(key)->s.techBlock(M7Tech.equipment(key))
            !s.workshopReady->"Сборка недоступна в текущем состоянии"
            count(s,key)>=999->"Запас модели заполнен"
            needs.any{it.missing>0}->"Не хватает компонентов"
            s.workshopAvailableEnergy<b.energy->"Недостаточно энергии"
            else->null
        }
        return Preview(b,needs,blocked)
    }
    fun assemble(s:GameState,key:Key):Boolean{
        val p=preview(s,key)?:return false
        if(!p.ready)return false
        val stock=M7Recycling.stock(s,key.source)?:return false
        for((item,n) in p.blueprint.inputs)check(M7Workshop.consumePacked(item,n,s.cargo,s.warehouse))
        stock[key.index]++
        s.energy-=p.blueprint.energy
        s.equipmentOrderCompleted(key)
        s.refreshProductionPlan();s.workshop.wake()
        s.log("М7 · Собрано: "+p.blueprint.label+" × 1")
        return true
    }
}
