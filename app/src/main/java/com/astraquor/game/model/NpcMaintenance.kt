package com.astraquor.game.model

import kotlin.math.*

/** A replacement uses the same hull slot and consumes the actual component
 * bill, never the player's inventory or a personal NPC wallet. */
data class NpcRefit(val fit:NpcLoadout,val label:String,val materials:Map<CargoItem,Int>)

object NpcRefits{
    fun next(f:NpcLoadout):NpcRefit?{
        val heavy=f.size>=ShipSizeClass.L
        val scale=intArrayOf(1,3,7,13)[f.size.ordinal]
        fun <T> replace(list:List<T>,i:Int,value:T)=list.mapIndexed{j,v->if(i==j)value else v}
        // Prefer protection for freight and power for military. Each step
        // is strictly better in its chosen rating, so the plan terminates.
        fun shield():NpcRefit?{
            val best=ShieldGenerator.values().filter{heavy||it!=ShieldGenerator.HEAVY}.maxByOrNull{it.capacity}?:return null
            val i=f.shields.indexOfFirst{it.capacity<best.capacity}
            if(i<0)return null
            return NpcRefit(f.copy(shields=replace(f.shields,i,best)),"Генератор щита",
                mapOf(CargoItem.CELL to (scale/3+1),CargoItem.CHIP to if(best==ShieldGenerator.RAPID)2 else 1))
        }
        fun reactor():NpcRefit?{
            val best=ReactorType.values().filter{heavy||it!=ReactorType.HEAVY}.maxByOrNull{it.generation}?:return null
            val i=f.reactors.indexOfFirst{it.generation<best.generation&&it.capacity<=best.capacity}
            if(i<0)return null
            val bill=mutableMapOf(CargoItem.CELL to (scale/2+1),CargoItem.COPPER to (scale/2+1))
            if(heavy)bill[CargoItem.COBALT_ALLOY]=if(best==ReactorType.HEAVY)3 else 1
            return NpcRefit(f.copy(reactors=replace(f.reactors,i,best)),"Реактор",bill)
        }
        fun armor():NpcRefit?{
            val i=f.armor.indexOfFirst{current->ArmorPlate.values().any{(heavy||it!=ArmorPlate.HEAVY)&&it.capacity>current.capacity&&it.resistance>=current.resistance}}
            if(i<0)return null
            val current=f.armor[i]
            val best=ArmorPlate.values().filter{(heavy||it!=ArmorPlate.HEAVY)&&it.capacity>current.capacity&&it.resistance>=current.resistance}.maxByOrNull{it.capacity}?:return null
            return NpcRefit(f.copy(armor=replace(f.armor,i,best)),"Броня",
                mapOf(CargoItem.ARMOR_PANEL to (scale/3+if(best==ArmorPlate.HEAVY)2 else 1)))
        }
        fun scanner():NpcRefit?{
            val i=f.scanners.indexOfFirst{it.resolution<ScannerType.PRECISE.resolution}
            if(i<0)return null
            return NpcRefit(f.copy(scanners=replace(f.scanners,i,ScannerType.PRECISE)),"Сканер",
                mapOf(CargoItem.CONTROL to 1,CargoItem.CHIP to ScannerType.PRECISE.resolution))
        }
        fun drive():NpcRefit?{
            val i=f.drives.indexOfFirst{it.profile(0).forward<EngineType.CRUISE.profile(0).forward}
            if(i<0)return null
            val fit=f.copy(drives=replace(f.drives,i,EngineType.CRUISE))
            if(fit.cruiseSpeed<=f.cruiseSpeed||fit.generation-fit.engineDemand<8f)return null
            return NpcRefit(fit,"Маршевый двигатель",mapOf(CargoItem.MOTOR to scale,CargoItem.NICKEL_ALLOY to scale))
        }
        fun weapons():NpcRefit?{
            val bp=FleetBlueprints.get(f.key.faction,f.key.civilian,f.key.index)
            for(bank in bp.turretSlots.groupBy{it.bank}.values){
                val old=f.weapon(bank.first().id)?:continue
                val best=TurretType.values().filter{t->bank.all{it.accepts(t)&&(!f.key.civilian||t.family.length<=it.standard.family.length)}&&
                    t.range>=old.range&&t.damage/t.interval>old.damage/old.interval&&
                    t.energy/t.interval<=old.energy/old.interval}.maxByOrNull{it.damage/it.interval}?:continue
                val fit=f.copy(weapons=f.weapons+bank.associate{it.id to best})
                val n=bank.size;val tier=best.mount.ordinal+1
                return NpcRefit(fit,"Турели · "+best.label,mapOf(CargoItem.NICKEL_ALLOY to n*tier,CargoItem.CHIP to n,
                    (if(best.family==WeaponFamily.KINETIC)CargoItem.STEEL else CargoItem.COPPER) to n*tier))
            }
            return null
        }
        return if(f.key.civilian)shield()?:armor()?:reactor()?:scanner()?:drive()?:weapons()
            else reactor()?:shield()?:armor()?:scanner()?:weapons()?:drive()
    }
}

/** Persistent damage and work progress, keyed by original ship serial.
 * Repair only while berthed; one paid refit per visit; no resurrection. */
class NpcMaintenance(private val original:NpcLoadout){
    companion object{const val SAVE_VERSION=2}
    var fit=original
        private set
    private fun fullMagazine(f:NpcLoadout)=(1 shl f.missiles.size.coerceAtMost(4))-1
    var missileMask=fullMagazine(original)
        private set
    val missilesRemaining get()=Integer.bitCount(missileMask)
    fun launchMissile(cell:Int):MissileType?{
        if(!alive||cell !in 0 until minOf(4,fit.missiles.size)||(missileMask and (1 shl cell))==0)return null
        missileMask=missileMask and (1 shl cell).inv()
        return fit.missiles[cell]
    }
    private fun missileBill(type:MissileType):Map<CargoItem,Int> = when(type){
        MissileType.LIGHT->mapOf(CargoItem.STEEL to 1,CargoItem.CHIP to 1)
        MissileType.STANDARD->mapOf(CargoItem.STEEL to 2,CargoItem.CHIP to 1)
        MissileType.HEAVY->mapOf(CargoItem.STEEL to 3,CargoItem.CHIP to 2)
        else->mapOf(CargoItem.STEEL to 1,CargoItem.CHIP to 1,CargoItem.CELL to 1)
    }
    /** Workshop reload only at a real occupied berth. No spare free rounds. */
    fun rearm(station:Int,market:StationEconomy){
        if(!alive||missileMask==fullMagazine(fit))return
        for(i in 0 until minOf(4,fit.missiles.size)){
            val bit=1 shl i
            if((missileMask and bit)==0&&market.takeBatch(station,missileBill(fit.missiles[i])))missileMask=missileMask or bit
        }
    }
    var hull=fit.maxHull
        private set
    var armor=fit.maxArmor
        private set
    var shield=fit.maxShield
        private set
    var upgrades=0
        private set
    var repairedPoints=0L
        private set
    var state=""
        private set
    private var shieldDelay=0.0
    private var shieldCarry=0.0
    private var repairClock=0.0
    private var shortage=0.0
    private var refitClock=0.0
    private var refitted=false
    private var next=NpcRefits.next(fit)
    val alive get()=hull>0
    val damaged get()=alive&&(hull<fit.maxHull||armor<fit.maxArmor)
    val platesNeeded get()=if(!damaged)0 else (fit.maxHull-hull+fit.maxArmor-armor+HangarService.HULL_PER_PLATE-1)/HangarService.HULL_PER_PLATE
    val nextRefit get()=next
    val hullFraction get()=hull.toFloat()/fit.maxHull.coerceAtLeast(1)
    /** Environmental drain: never passes an excess point to armor or hull. */
    fun drainShield(amount:Int):Int{
        if(!alive||amount<=0||shield<=0)return 0
        val lost=minOf(shield,amount)
        shield-=lost;shieldDelay=fit.shieldDelay.toDouble();shieldCarry=0.0
        return lost
    }
    fun damage(amount:Int):Boolean{
        if(!alive||amount<=0)return false
        shieldDelay=fit.shieldDelay.toDouble();shieldCarry=0.0
        val absorbed=minOf(shield,amount);shield-=absorbed
        var rest=amount-absorbed
        val wear=(100-fit.armorResistance).coerceIn(1,100)
        val stopped=minOf(rest,armor*100/wear)
        armor-=(stopped*wear+99)/100;rest-=stopped
        hull=(hull-rest).coerceAtLeast(0)
        return !alive
    }
    fun recover(dt:Double){
        if(!alive||dt<=0)return
        val active=(dt-shieldDelay).coerceAtLeast(0.0)
        shieldDelay=(shieldDelay-dt).coerceAtLeast(0.0)
        if(shield>=fit.maxShield){shieldCarry=0.0;return}
        val rate=minOf(fit.shieldRate.toDouble(),(fit.generation-fit.engineDemand).coerceAtLeast(0f).toDouble()/fit.shieldCost.coerceAtLeast(.001f))
        shieldCarry+=rate*active
        val n=minOf(fit.maxShield-shield,shieldCarry.toInt())
        shield+=n;shieldCarry=(shieldCarry-n).coerceIn(0.0,1.0)
    }
    /** Returns true while work must hold the ship at its existing berth.
     * Shortages release the berth after a bounded wait so cargo traffic
     * can deliver materials. The remaining damage is not erased. */
    fun service(station:Int,dt:Double,market:StationEconomy):Boolean{
        if(!alive)return false
        rearm(station,market)
        if(damaged){
            if(market.quantity(station,CargoItem.ARMOR_PANEL)<=0){
                state="Нет бронепластин";shortage=(shortage+dt).coerceAtMost(15.0)
                return shortage<15.0
            }
            shortage=0.0;state="Ремонт"
            repairClock+=dt
            if(repairClock>=1.5){
                repairClock=0.0
                if(market.take(station,CargoItem.ARMOR_PANEL,1)){
                    val h=minOf(fit.maxHull-hull,HangarService.HULL_PER_PLATE);hull+=h
                    val a=minOf(fit.maxArmor-armor,HangarService.HULL_PER_PLATE-h);armor+=a
                    repairedPoints+=h+a
                }
            }
            return damaged
        }
        val job=next
        if(refitted||job==null||station !in listOf(0,3)){state="";return false}
        if(job.materials.any{(item,n)->market.quantity(station,item)<n}){
            state="Ожидает комплектующие";refitClock=0.0;return false
        }
        state="Модернизация: "+job.label
        refitClock+=dt
        if(refitClock<8.0+fit.size.ordinal*3.0)return true
        if(market.takeBatch(station,job.materials)){
            val previous=fit;fit=job.fit
            armor=(armor+fit.maxArmor-previous.maxArmor).coerceIn(0,fit.maxArmor)
            shield=shield.coerceAtMost(fit.maxShield)
            upgrades++;refitted=true;next=NpcRefits.next(fit)
            state="Модернизация завершена"
        }
        refitClock=0.0
        return false
    }
    fun leave(){
        repairClock=0.0;shortage=0.0;refitClock=0.0;refitted=false
        state=if(damaged)"Требуется ремонт" else ""
    }
    fun requirements(station:Int):Map<CargoItem,Int>{
        if(!alive)return emptyMap()
        val result=mutableMapOf<CargoItem,Int>()
        if(platesNeeded>0)result[CargoItem.ARMOR_PANEL]=platesNeeded
        for(i in 0 until minOf(4,fit.missiles.size))if((missileMask and (1 shl i))==0)
            missileBill(fit.missiles[i]).forEach{(item,n)->result[item]=(result[item]?:0)+n}
        if(station==0||station==3)if(!refitted)next?.materials?.forEach{(item,n)->result[item]=(result[item]?:0)+n}
        return result
    }
    fun encode()=listOf(upgrades,hull,armor,shield,shieldDelay,shieldCarry,repairClock,shortage,refitClock,if(refitted)1 else 0,repairedPoints,missileMask,SAVE_VERSION).joinToString(",")
    fun restore(value:String):Boolean{
        val p=value.split(',');if(p.size !in 11..13)return false
        val legacy=p.size<13
        if(!legacy&&p[12]!=SAVE_VERSION.toString())return false
        val count=p[0].toIntOrNull()?.takeIf{it in 0..64}?:return false
        var candidate=original
        repeat(count){candidate=NpcRefits.next(candidate)?.fit?:return false}
        val h=p[1].toIntOrNull()?.takeIf{it in 0..candidate.maxHull}?:return false
        // Old saves store unmodified capacities. Preserve the damage fraction
        // when the new racial stats increase or decrease the maximum.
        val armorMax=if(legacy)candidate.baseMaxArmor else candidate.maxArmor
        val shieldMax=if(legacy)candidate.baseMaxShield else candidate.maxShield
        val oldArmor=p[2].toIntOrNull()?.takeIf{it in 0..armorMax}?:return false
        val oldShield=p[3].toIntOrNull()?.takeIf{it in 0..shieldMax}?:return false
        fun rescale(current:Int,oldMax:Int,newMax:Int)=
            if(oldMax<=0)0 else (current.toDouble()*newMax/oldMax).roundToInt().coerceIn(0,newMax)
        val a=if(legacy)rescale(oldArmor,armorMax,candidate.maxArmor) else oldArmor
        val s=if(legacy)rescale(oldShield,shieldMax,candidate.maxShield) else oldShield
        fun number(i:Int,max:Double)=p[i].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..max}
        val delay=number(4,120.0)?:return false
        val carry=number(5,1.0)?:return false
        val repair=number(6,1.5)?:return false
        val wait=number(7,15.0)?:return false
        val upgrade=number(8,17.0)?:return false
        if(p[9] !in listOf("0","1"))return false
        val points=p[10].toLongOrNull()?.takeIf{it>=0}?:return false
        val mask=if(p.size>=12)p[11].toIntOrNull()?.takeIf{it in 0..fullMagazine(candidate)}?:return false else fullMagazine(candidate)
        fit=candidate;hull=h;armor=a;shield=s;upgrades=count;repairedPoints=points;missileMask=mask
        shieldDelay=delay;shieldCarry=carry;repairClock=repair;shortage=wait;refitClock=upgrade;refitted=p[9]=="1"
        next=NpcRefits.next(fit);state=if(damaged)"Требуется ремонт" else ""
        return true
    }
}
