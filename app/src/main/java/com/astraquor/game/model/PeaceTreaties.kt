package com.astraquor.game.model

/** Loss values are replacement material costs at the game's base prices,
 * rather than player credits or an arbitrary count of destroyed hulls. */
internal data class WarOutcome(val a:Int,val b:Int,val lostA:Int,val lostB:Int,val costA:Long,val costB:Long){
    val difference get()=kotlin.math.abs(costA-costB)
    val winner:Int get(){
        val total=costA+costB
        if(total<=0||difference*100<total*20)return -1
        return if(costA<costB)a else b
    }
    val loser get()=if(winner==a)b else if(winner==b)a else -1
    val rate get()=when{
        winner<0->0
        lostA+lostB<=2->2
        difference*100>=(costA+costB)*75->10
        difference*100>=(costA+costB)*50->8
        else->5
    }
    companion object{
        const val MAX_COST=1_000_000_000_000L
        fun value(fit:NpcLoadout)=ShipyardProduction.recipe(fit).total.entries.sumOf{(item,n)->item.price.toLong()*n}.coerceAtLeast(1L)
    }
}

/** Last signed agreement for each bilateral relationship. Agreed lots are
 * immutable; actual received quantities and treasury payments settle debt.
 * No amount is charged merely for loading or planning a shipment. */
internal data class PeaceTreaty(val id:Long,val a:Int,val b:Int,val winner:Int,val costA:Long,val costB:Long,
    val cashLimit:Long,val promisedCash:Long,val goods:List<Int>,val received:List<Int>,
    val paid:Long=0L,val age:Int=0,val waived:Long=0L,val kg:Long=0L){
    val loser get()=if(winner==a)b else if(winner==b)a else -1
    private fun value(lots:List<Int>)=CargoItem.values().sumOf{it.price.toLong()*lots[it.ordinal]}
    val goodsValue get()=value(goods)
    val receivedValue get()=value(received)
    val total get()=promisedCash+goodsValue
    val remaining get()=(total-paid-receivedValue-waived).coerceAtLeast(0L)
    val active get()=remaining>0
    val status get()=when{
        winner<0->"Ничья"
        total==0L->"Мир без выплат"
        active->"Выполнение договора"
        waived>0L->"Остаток урегулирован"
        else->"Выполнен"
    }
}

/** Bounded negotiations and instalments; physical cargo is handled by the
 * regular permitted T2 routes. Kept in the same saved ledger as those
 * manifests and both treasuries. */
internal class PeaceTreaties(private val market:FactionMarket){
    companion object{
        const val CASH_RESERVE=500_000L
        const val DEADLINE=2400
        const val INTERVAL=60
        private val EMPTY=List(CargoItem.values().size){0}
    }
    private val records=linkedMapOf<Pair<Int,Int>,PeaceTreaty>()
    private var nextId=1L
    private var carry=0.0
    fun treaty(a:Int,b:Int)=records[minOf(a,b) to maxOf(a,b)]
    fun active(a:Int,b:Int)=treaty(a,b)?.active==true
    fun find(id:Long)=records.values.firstOrNull{it.id==id}
    fun isHistorical(id:Long)=id in 1L until nextId
    fun permits(id:Long,from:Int,to:Int)=find(id)?.let{it.active&&it.loser==from&&it.winner==to}==true
    fun remainingGoods(id:Long,pending:IntArray=IntArray(CargoItem.values().size)):IntArray {
        val t=find(id)?.takeIf{it.active}?:return IntArray(CargoItem.values().size)
        return IntArray(CargoItem.values().size){i->(t.goods[i]-t.received[i]-pending[i]).coerceAtLeast(0)}
    }

    fun sign(outcome:WarOutcome,matchedSurplus:LongArray):PeaceTreaty{
        val key=outcome.a to outcome.b
        records[key]?.takeIf{it.active}?.let{return it}
        val rate=outcome.rate
        val cashLimit=if(rate==0)0L else (market.balance(outcome.loser)-CASH_RESERVE).coerceAtLeast(0L)*rate/100
        val allowed=IntArray(CargoItem.values().size){i->
            val item=CargoItem.values()[i]
            if(rate==0||!item.tradeable||item.price<=0)0 else
                (matchedSurplus.getOrElse(i){0L}.coerceIn(0L,StationEconomy.LIMIT.toLong()*100L)*rate/100).coerceAtMost(StationEconomy.LIMIT.toLong()).toInt()
        }
        val goodsCap=CargoItem.values().sumOf{it.price.toLong()*allowed[it.ordinal]}
        val ceiling=minOf(outcome.difference*2,cashLimit+goodsCap)
        var budget=minOf(goodsCap,maxOf(ceiling/3,ceiling-cashLimit))
        val goods=IntArray(allowed.size)
        // Prefer meaningful industrial batches, and freeze specific items
        // and quantities at signature. Rounding always favours the debtor.
        for(item in CargoItem.values().filter{allowed[it.ordinal]>0}.sortedByDescending{it.price.toLong()*allowed[it.ordinal]}){
            if(goods.count{it>0}>=4)break
            val n=minOf(allowed[item.ordinal].toLong(),budget/item.price).toInt()
            goods[item.ordinal]=n;budget-=n.toLong()*item.price
        }
        val promisedGoods=CargoItem.values().sumOf{it.price.toLong()*goods[it.ordinal]}
        val cash=minOf(cashLimit,(ceiling-promisedGoods).coerceAtLeast(0L))
        val agreement=PeaceTreaty(nextId++,outcome.a,outcome.b,outcome.winner,outcome.costA,outcome.costB,
            cashLimit,cash,goods.toList(),EMPTY)
        val paid=installment(agreement)
        records[key]=paid
        return paid
    }

    private fun transfer(t:PeaceTreaty,requested:Long):PeaceTreaty{
        if(!t.active||t.winner<0)return t
        val available=(market.balance(t.loser)-CASH_RESERVE).coerceAtLeast(0L)
        val amount=minOf(requested,available,t.cashLimit-t.paid,t.remaining).coerceAtLeast(0L)
        return if(amount>0&&market.transferReparations(t.loser,t.winner,amount))t.copy(paid=t.paid+amount) else t
    }
    private fun installment(t:PeaceTreaty):PeaceTreaty{
        val batch=if(t.promisedCash<=25_000L)t.promisedCash else (t.promisedCash+5)/6
        return transfer(t,minOf(batch,(t.promisedCash-t.paid).coerceAtLeast(0L)))
    }
    /** Called only after actual destination acceptance. No duplicate payment
     * for returned, destroyed or undelivered cargo. */
    fun deliver(id:Long,from:Int,to:Int,accepted:IntArray):Boolean{
        val t=find(id)?:return false
        if(!permits(id,from,to)||accepted.size!=t.goods.size)return false
        if(accepted.indices.any{accepted[it]<0||accepted[it]>t.goods[it]-t.received[it]})return false
        val received=t.received.mapIndexed{i,n->n+accepted[i]}
        val kg=CargoItem.values().sumOf{it.kg.toLong()*accepted[it.ordinal]}
        records[t.a to t.b]=t.copy(received=received,kg=t.kg+kg)
        return true
    }
    fun advance(dt:Double){
        if(!dt.isFinite()||dt<=0)return
        carry+=dt
        while(carry>=1.0){
            carry-=1.0
            for((key,t) in records.toMap()){
                if(!t.active)continue
                var next=t.copy(age=(t.age+1).coerceAtMost(DEADLINE))
                if(next.age>=DEADLINE){
                    // If promised materials cannot be transported, settle
                    // only within the original cash ceiling; waive the rest.
                    next=transfer(next,next.remaining)
                    next=next.copy(waived=next.waived+next.remaining)
                }else if(next.age%INTERVAL==0)next=installment(next)
                records[key]=next
            }
        }
    }
    fun reset(){records.clear();nextId=1;carry=0.0}
    fun encode()="$nextId~$carry~"+records.values.sortedBy{it.a*4+it.b}.joinToString(";"){t->
        listOf(t.id,t.a,t.b,t.winner,t.costA,t.costB,t.cashLimit,t.promisedCash,t.paid,t.age,t.waived,t.kg,
            t.goods.joinToString(","),t.received.joinToString(",")).joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val f=value.split('~',limit=3)
        if(f.size!=3)return false
        val serial=f[0].toLongOrNull()?.takeIf{it in 1L..1_000_000_000L}?:return false
        val fraction=f[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0&&it<1}?:return false
        val result=linkedMapOf<Pair<Int,Int>,PeaceTreaty>()
        val ids=mutableSetOf<Long>()
        for(line in f[2].split(';').filter{it.isNotEmpty()}){
            val r=line.split(':');if(r.size!=14)return false
            val id=r[0].toLongOrNull()?.takeIf{it in 1L until serial&&ids.add(it)}?:return false
            val a=r[1].toIntOrNull()?.takeIf{it in 0..2}?:return false
            val b=r[2].toIntOrNull()?.takeIf{it in a+1..3}?:return false
            if((a to b) in result)return false
            val winner=r[3].toIntOrNull()?.takeIf{it==-1||it==a||it==b}?:return false
            val ca=r[4].toLongOrNull()?.takeIf{it in 0..WarOutcome.MAX_COST}?:return false
            val cb=r[5].toLongOrNull()?.takeIf{it in 0..WarOutcome.MAX_COST}?:return false
            val limit=r[6].toLongOrNull()?.takeIf{it in 0..FactionMarket.MONEY_SUPPLY/10}?:return false
            val cash=r[7].toLongOrNull()?.takeIf{it in 0..limit}?:return false
            val paid=r[8].toLongOrNull()?.takeIf{it in 0..limit}?:return false
            val age=r[9].toIntOrNull()?.takeIf{it in 0..DEADLINE}?:return false
            val waived=r[10].toLongOrNull()?.takeIf{it>=0}?:return false
            val kg=r[11].toLongOrNull()?.takeIf{it>=0}?:return false
            val goods=CargoItem.restoreLots(r[12])?.toList()?:return false
            val received=CargoItem.restoreLots(r[13])?.toList()?:return false
            if(goods.indices.any{i->received[i]>goods[i]||(!CargoItem.values()[i].tradeable&&goods[i]>0)})return false
            if(kg!=CargoItem.values().sumOf{it.kg.toLong()*received[it.ordinal]})return false
            if(winner!=WarOutcome(a,b,0,0,ca,cb).winner)return false
            val t=PeaceTreaty(id,a,b,winner,ca,cb,limit,cash,goods,received,paid,age,waived,kg)
            if(paid+t.receivedValue>t.total||waived>t.total-paid-t.receivedValue||
                (age<DEADLINE&&(waived>0||paid>cash))||(age==DEADLINE&&t.active)||
                (winner<0&&(limit!=0L||t.total!=0L))||t.total>kotlin.math.abs(ca-cb)*2)return false
            result[a to b]=t
        }
        records.clear();records.putAll(result);nextId=serial;carry=fraction
        return true
    }
}
