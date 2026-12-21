package com.astraquor.game.model

/** Four independent treasuries. Credits held for transit are represented by
 * the priced manifest in the same atomic logistics save, not a second wallet. */
internal class FactionMarket{
    companion object{
        const val INITIAL=5_000_000L
        const val MONEY_SUPPLY=INITIAL*4
        const val WORKING_RESERVE=100_000L
    }
    private val available=LongArray(4){INITIAL}
    var paidCredits=0L
        private set
    var exchangedKg=0L
        private set
    fun balance(faction:Int)=available.getOrElse(faction){0L}
    fun spendable(faction:Int)=(balance(faction)-WORKING_RESERVE).coerceAtLeast(0L)
    fun holdTrade(buyer:Int,value:Long)=value<=spendable(buyer)&&hold(buyer,value)
    fun hold(buyer:Int,value:Long):Boolean{
        if(buyer !in available.indices||value<=0||value>available[buyer])return false
        available[buyer]-=value
        return true
    }
    fun refund(buyer:Int,value:Long){
        require(buyer in available.indices&&value>=0&&available[buyer]+value<=MONEY_SUPPLY)
        available[buyer]+=value
    }
    fun settle(seller:Int,value:Long,kg:Long){
        require(seller in available.indices&&value>=0&&kg>=0)
        refund(seller,value)
        paidCredits+=value
        exchangedKg+=kg
    }
    /** Quote once, in whole credits. Destination shortage and export surplus
     * affect price; a locked in-flight contract is never repriced. */
    fun quote(item:CargoItem,source:StationEconomy,a:Int,dest:StationEconomy,b:Int):Int{
        return quoteFromStock(item,source.quantity(a,item),source.targetStock(a)[item]?:1,
            dest.quantity(b,item),dest.targetStock(b)[item]?:1)
    }
    internal fun quoteFromStock(item:CargoItem,sourceQuantity:Int,sourceTarget:Int,destQuantity:Int,destTarget:Int):Int{
        if(!item.tradeable)return 0
        val target=destTarget.coerceAtLeast(1)
        val shortage=((target-destQuantity).toDouble()/target).coerceIn(0.0,1.0)
        val reserve=sourceTarget.coerceAtLeast(1)
        val surplus=((sourceQuantity-reserve).toDouble()/reserve).coerceIn(0.0,2.0)
        return (item.price*(1.0+.55*shortage-.18*surplus)).toInt().coerceAtLeast(1)
    }
    /** Buy mined ore already present in a physically berthed foreign cargo
     * hold. Only actual shortages and affordable units are accepted. */
    fun purchaseOre(seller:Int,buyer:Int,market:StationEconomy,station:Int,manifest:IntArray):Long{
        if(seller==buyer||seller !in 0..3||buyer !in 0..3)return 0
        var total=0L
        for(i in 0..5){
            val item=CargoItem.values()[i]
            val want=NpcMining.shortage(market,station,i)
            if(want<=0||manifest[i]<=0)continue
            val target=(market.quantity(station,item)+want).coerceAtLeast(1)
            val price=(item.price*(.90+.55*want.toDouble()/target)).toInt().coerceAtLeast(1)
            val n=minOf(manifest[i].toLong(),want.toLong(),market.room(station,item).toLong(),spendable(buyer)/price).toInt()
            if(n<=0)continue
            val bill=n.toLong()*price
            if(!holdTrade(buyer,bill))continue
            if(!market.put(station,item,n)){refund(buyer,bill);continue}
            manifest[i]-=n
            val kg=n.toLong()*item.kg
            settle(seller,bill,kg);total+=kg
        }
        return total
    }
    /** Peace payments are separate from market turnover and conserve the
     * same available + escrow money supply. */
    fun transferReparations(from:Int,to:Int,value:Long):Boolean{
        if(from==to||to !in available.indices||!hold(from,value))return false
        refund(to,value)
        return true
    }
    fun reset(){available.fill(INITIAL);paidCredits=0;exchangedKg=0}
    fun encode()=(available.toList()+listOf(paidCredits,exchangedKg)).joinToString(",")
    fun restore(value:String?,held:Long):Boolean{
        if(value==null){if(held!=0L)return false;reset();return true}
        val fields=value.split(',').map{it.toLongOrNull()?.takeIf{n->n>=0}?:return false}
        if(fields.size!=6||fields.take(4).any{it>MONEY_SUPPLY}||held !in 0..MONEY_SUPPLY||
            fields.take(4).sum()+held!=MONEY_SUPPLY)return false
        fields.take(4).forEachIndexed{i,v->available[i]=v}
        paidCredits=fields[4];exchangedKg=fields[5]
        return true
    }
}
