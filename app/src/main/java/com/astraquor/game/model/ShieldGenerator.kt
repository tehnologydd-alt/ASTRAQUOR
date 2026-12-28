package com.astraquor.game.model

/** Provisional game balance; rates are simulation points per second. */
enum class ShieldGenerator(val label:String,val capacity:Int,val recovery:Int,val delay:Float,val pointsPerEnergy:Int,val price:Int,val fieldRgb:Int){
    BASIC("Штатный",31000,175,5f,5,0,0x54c9ff),
    BALANCED("Универсальный",42500,325,5f,5,18000,0x73a4ff),
    RAPID("Регенерационный",36500,700,3f,4,26000,0x51f0d1),
    HEAVY("Тяжёлый",72500,275,7f,5,32000,0xffbb57),
    EFFICIENT("Энергоэффективный",50000,425,5f,10,38000,0xb99bff);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}

class ShipRecovery{
    private var energyCarry=0f
    private var shieldCarry=0f
    private var engineCarry=0f
    var shieldDelayRemaining=0f
        private set
    fun reset(){energyCarry=0f;shieldCarry=0f;engineCarry=0f;shieldDelayRemaining=0f}
    fun restoreDelay(seconds:Float){shieldDelayRemaining=seconds.takeIf{it.isFinite()}?.coerceIn(0f,7f)?:0f}
    fun onDamage(s:GameState){shieldDelayRemaining=s.shieldGenerator.delay;shieldCarry=0f}
    fun advance(s:GameState,seconds:Float){
        if(s.hp<=0)return
        val dt=seconds.coerceIn(0f,.1f)
        if(s.energy<s.maxEnergy){
            energyCarry+=dt*s.energyRecoveryRate
            val gain=energyCarry.toInt();energyCarry-=gain
            s.energy=(s.energy+gain).coerceAtMost(s.maxEnergy)
        }else energyCarry=0f
        if(s.engineDemand>0f){
            engineCarry+=dt*s.engineDemand*s.enginePower
            val requested=engineCarry.toInt()
            engineCarry-=requested
            s.energy-=minOf(requested,s.availableEnergy(EnergyPriority.ENGINES))
        }else engineCarry=0f
        val activeDt=(dt-shieldDelayRemaining).coerceAtLeast(0f)
        shieldDelayRemaining=(shieldDelayRemaining-dt).coerceAtLeast(0f)
        if(activeDt<=0f)return
        if(s.shield>=s.maxShield||s.availableEnergy(EnergyPriority.SHIELDS)<=0){shieldCarry=0f;return}
        val generator=s.shieldGenerator
        shieldCarry+=s.shieldRecoveryRate*activeDt
        val unit=generator.pointsPerEnergy
        val missing=s.maxShield-s.shield
        val groups=minOf(s.availableEnergy(EnergyPriority.SHIELDS),(shieldCarry/unit).toInt(),(missing+unit-1)/unit)
        if(groups<=0)return
        s.energy-=groups;s.shield+=minOf(missing,groups*unit)
        shieldCarry=(shieldCarry-groups*unit).coerceAtLeast(0f)
        if(s.shield>=s.maxShield)shieldCarry=0f
    }
}
