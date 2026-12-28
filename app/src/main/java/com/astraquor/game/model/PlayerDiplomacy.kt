package com.astraquor.game.model

/** M7 is independent: reputation never modifies the treaties between NPC factions. */
enum class PlayerStanding(val label:String,val min:Int){
    ENEMY("Враг",-100), HOSTILE("Враждебность",-79), DISTRUST("Недоверие",-39),
    NEUTRAL("Нейтралитет",-9), FRIENDLY("Дружелюбие",10), TRUST("Доверие",40), ALLY("Союзник",80);
    val hostile get()=this==ENEMY||this==HOSTILE
    val dockingAllowed get()=this!=DISTRUST&&!hostile
    val tradingAllowed get()=dockingAllowed
    val purchaseDiscount get()=when(this){FRIENDLY->3;TRUST->6;ALLY->10;else->0}
    companion object{
        fun of(reputation:Int)=values().last{reputation.coerceIn(-100,100)>=it.min}
    }
}

enum class TradeAccess(val label:String){REQUIRED("Требуется разрешение"),OPEN("Разрешена"),BLOCKED("Запрещена"),SUSPENDED("Приостановлена")}

class PlayerDiplomacy {
    private val reputation=IntArray(4)
    private val tradeRemainder=LongArray(4)
    private val permits=BooleanArray(4)
    private val milestones=mutableSetOf<String>()
    fun reputation(faction:Int)=reputation.getOrElse(faction){0}
    fun standing(faction:Int)=PlayerStanding.of(reputation(faction))
    fun tradeAccess(faction:Int):TradeAccess{
        if(faction !in reputation.indices)return TradeAccess.BLOCKED
        if(!standing(faction).tradingAllowed)return if(permits[faction])TradeAccess.SUSPENDED else TradeAccess.BLOCKED
        return if(permits[faction])TradeAccess.OPEN else TradeAccess.REQUIRED
    }
    fun canTrade(faction:Int)=tradeAccess(faction)==TradeAccess.OPEN
    fun tradeDiscount(faction:Int)=if(canTrade(faction))standing(faction).purchaseDiscount else 0
    /** Discounts never turn a normal bid/ask spread into free round-trip profits. */
    fun purchasePrice(faction:Int,ask:Int,bid:Int):Int{
        val percent=tradeDiscount(faction)
        if(ask<=0||percent==0||ask<=bid)return ask
        val discount=(ask.toLong()*percent/100).toInt()
        return maxOf(ask-discount,bid+1)
    }
    fun requestTradePermit(faction:Int):Boolean{
        if(tradeAccess(faction)!=TradeAccess.REQUIRED)return false
        permits[faction]=true
        return true
    }
    fun change(faction:Int,delta:Int):Int{
        if(faction !in reputation.indices)return 0
        val old=reputation[faction]
        reputation[faction]=(old.toLong()+delta).coerceIn(-100L,100L).toInt()
        return reputation[faction]-old
    }
    /** Trade builds friendly relations, not an alliance. Count actual turnover
     * instead of number of transactions, so splitting orders grants no bonus. */
    fun trade(faction:Int,value:Long):Int{
        if(faction !in reputation.indices||value<=0||!standing(faction).tradingAllowed||reputation[faction]>=39)return 0
        val sum=tradeRemainder[faction]+value.coerceAtMost(50_000_000L)
        tradeRemainder[faction]=sum%20_000L
        return change(faction,minOf((sum/20_000L).toInt(),39-reputation[faction]))
    }
    fun milestone(faction:Int,key:String,delta:Int):Int{
        if(faction !in reputation.indices||!milestones.add(key))return 0
        return change(faction,delta)
    }
    fun reset(){reputation.fill(0);tradeRemainder.fill(0);milestones.clear();permits.fill(false)}
    fun encode()="2|"+reputation.joinToString(",")+"|"+tradeRemainder.joinToString(",")+"|"+milestones.sorted().joinToString(",")+"|"+permits.joinToString(","){if(it)"1" else "0"}
    fun restore(value:String?):Boolean{
        if(value.isNullOrEmpty()){reset();return true}
        val parts=value.split('|')
        if(!((parts.size==4&&parts[0]=="1")||(parts.size==5&&parts[0]=="2")))return false
        val access=if(parts.size==5)parts[4].split(',').map{when(it){"0"->false;"1"->true;else->return false}} else List(4){false}
        if(access.size!=4)return false
        val scores=parts[1].split(',').map{it.toIntOrNull()?.takeIf{n->n in -100..100}?:return false}
        val amounts=parts[2].split(',').map{it.toLongOrNull()?.takeIf{n->n in 0L..19999L}?:return false}
        if(scores.size!=4||amounts.size!=4)return false
        reset()
        scores.forEachIndexed{i,n->reputation[i]=n};amounts.forEachIndexed{i,n->tradeRemainder[i]=n}
        milestones.addAll(parts[3].split(',').filter{it.isNotBlank()})
        access.forEachIndexed{i,v->permits[i]=v}
        return true
    }
}
