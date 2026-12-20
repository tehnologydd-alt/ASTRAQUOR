package com.astraquor.game.model

/** A miner uses the same finite asteroid inventory as the player's drones. */
data class MiningSite(val id:Int,val centre:TrafficPoint,val radius:Double){
    companion object{
        fun from(d:Deposit)=MiningSite(d.id,TrafficPoint(d.x,d.y,d.z),d.radiusMetres.toDouble())
    }
}
object NpcMining{
    fun rate(model:Int)=if(model==4)2.0 else 4.0
    private fun freeMass(m:IntArray,c:FleetCargo)=c.massKg-CargoItem.values().sumOf{it.kg.toLong()*m[it.ordinal]}
    private fun freeVolume(m:IntArray,c:FleetCargo)=c.volumeLitres-CargoItem.values().sumOf{it.litres.toLong()*m[it.ordinal]}
    fun canExtract(d:Deposit,m:IntArray,c:FleetCargo):Boolean{
        val mass=freeMass(m,c);val volume=freeVolume(m,c)
        return (0..5).any{val item=CargoItem.values()[it];d.remaining[it]>0&&mass>=item.kg&&volume>=item.litres}
    }
    fun take(d:Deposit,m:IntArray,c:FleetCargo,units:Int):Int{
        var mass=freeMass(m,c);var volume=freeVolume(m,c)
        var left=units.coerceAtLeast(0)
        for(i in (listOf(d.mineralType)+(0..5)).distinct()){
            val item=CargoItem.values()[i]
            val n=minOf(left.toLong(),d.remaining[i].coerceAtLeast(0).toLong(),
                (mass/item.kg).coerceAtLeast(0),(volume/item.litres).coerceAtLeast(0)).toInt()
            if(n==0)continue
            d.remaining[i]-=n;m[i]+=n;left-=n
            mass-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            if(left==0)break
        }
        return units.coerceAtLeast(0)-left
    }
    fun choose(deposits:List<Deposit>,market:StationEconomy,reserved:Set<Int>):MiningSite? =
        deposits.filter{!it.depleted&&it.id !in reserved}
            .sortedWith(compareBy<Deposit>{market.quantity(1,CargoItem.values()[it.mineralType])}
                .thenByDescending{it.remaining.sum()}.thenBy{it.id})
            .firstOrNull()?.let{MiningSite.from(it)}
}
