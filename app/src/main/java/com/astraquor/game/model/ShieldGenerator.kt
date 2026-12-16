package com.astraquor.game.model

/** Provisional game balance; rates are simulation points per second. */
enum class ShieldGenerator(val label:String,val capacity:Int,val recovery:Int,val delay:Float,val pointsPerEnergy:Int,val price:Int){
    BASIC("Штатный",6200,35,5f,5,0),
    BALANCED("Универсальный",8500,65,5f,5,18000),
    RAPID("Регенерационный",7300,140,3f,4,26000),
    HEAVY("Тяжёлый",14500,55,7f,5,32000),
    EFFICIENT("Энергоэффективный",10000,85,5f,10,38000);
    companion object{fun fromId(id:Int)=values().getOrNull(id)?:BASIC}
}

class ShipRecovery{
    private var energyCarry=0f
    private var shieldCarry=0f
    var shieldDelayRemaining=0f
        private set
    fun reset(){energyCarry=0f;shieldCarry=0f;shieldDelayRemaining=0f}
    fun restoreDelay(seconds:Float){shieldDelayRemaining=seconds.takeIf{it.isFinite()}?.coerceIn(0f,7f)?:0f}
    fun onDamage(s:GameState){shieldDelayRemaining=s.shieldGenerator.delay;shieldCarry=0f}
    fun advance(s:GameState,seconds:Float){
        if(s.hp<=0)return
        val dt=seconds.coerceIn(0f,.1f)
        if(s.energy<1250){
            energyCarry+=dt*(if(s.installed[4])40f else 22f)
            val gain=energyCarry.toInt();energyCarry-=gain
            s.energy=(s.energy+gain).coerceAtMost(1250)
        }else energyCarry=0f
        val activeDt=(dt-shieldDelayRemaining).coerceAtLeast(0f)
        shieldDelayRemaining=(shieldDelayRemaining-dt).coerceAtLeast(0f)
        if(activeDt<=0f)return
        if(s.shield>=s.maxShield||s.energy<=0){shieldCarry=0f;return}
        val generator=s.shieldGenerator
        shieldCarry+=s.shieldRecoveryRate*activeDt
        val unit=generator.pointsPerEnergy
        val missing=s.maxShield-s.shield
        val groups=minOf(s.energy,(shieldCarry/unit).toInt(),(missing+unit-1)/unit)
        if(groups<=0)return
        s.energy-=groups;s.shield+=minOf(missing,groups*unit)
        shieldCarry=(shieldCarry-groups*unit).coerceAtLeast(0f)
        if(s.shield>=s.maxShield)shieldCarry=0f
    }
}
