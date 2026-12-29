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

enum class DiplomaticAgreement(val label:String,val min:Int,val description:String){
    MINING("Разрешение на добычу",-9,"Добыча в системах под контролем фракции."),
    NON_AGGRESSION("Договор о ненападении",10,"Безопасная стыковка даже при недоверии; прекращается при открытой враждебности."),
    SERVICE("Сервисное соглашение",20,"Скидка 10% на ремонт M7 на станциях фракции."),
    INTELLIGENCE("Обмен разведданными",40,"Карты месторождений и сигнатур в текущей системе фракции.")
}
enum class AgreementAccess(val label:String){AVAILABLE("Доступно"),ACTIVE("Действует"),LOCKED("Недоступно"),SUSPENDED("Приостановлено")}
class PlayerDiplomacy {
    private val reputation=IntArray(4)
    private val tradeRemainder=LongArray(4)
    private val permits=BooleanArray(4)
    private val agreements=IntArray(4)
    fun agreementAccess(faction:Int,type:DiplomaticAgreement):AgreementAccess{
        if(faction !in reputation.indices)return AgreementAccess.LOCKED
        val signed=agreements[faction] and (1 shl type.ordinal)!=0
        val min=if(signed&&type==DiplomaticAgreement.NON_AGGRESSION)-39 else type.min
        if(reputation[faction]<min)return if(signed)AgreementAccess.SUSPENDED else AgreementAccess.LOCKED
        return if(signed)AgreementAccess.ACTIVE else AgreementAccess.AVAILABLE
    }
    fun hasAgreement(faction:Int,type:DiplomaticAgreement)=agreementAccess(faction,type)==AgreementAccess.ACTIVE
    fun requestAgreement(faction:Int,type:DiplomaticAgreement):Boolean{
        if(agreementAccess(faction,type)!=AgreementAccess.AVAILABLE)return false
        agreements[faction]=agreements[faction] or (1 shl type.ordinal)
        return true
    }
    fun canDock(faction:Int)=faction in reputation.indices&&(standing(faction).dockingAllowed||hasAgreement(faction,DiplomaticAgreement.NON_AGGRESSION))
    fun serviceDiscount(faction:Int)=if(hasAgreement(faction,DiplomaticAgreement.SERVICE))10 else 0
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
    fun breakNonAggression(faction:Int):Boolean{
        if(faction !in reputation.indices)return false
        val bit=1 shl DiplomaticAgreement.NON_AGGRESSION.ordinal
        if(agreements[faction] and bit==0)return false
        agreements[faction]=agreements[faction] and bit.inv();return true
    }
    fun change(faction:Int,delta:Int):Int{
        if(faction !in reputation.indices)return 0
        val old=reputation[faction]
        reputation[faction]=(old.toLong()+delta).coerceIn(-100L,100L).toInt()
        if(standing(faction).hostile)agreements[faction]=agreements[faction] and (1 shl DiplomaticAgreement.NON_AGGRESSION.ordinal).inv()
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
    /** Anti-piracy work is accepted even while docking and contracts are suspended. */
    fun antiPiracy(faction:Int):Int{
        val old=reputation(faction)
        return if(old>=39)0 else change(faction,minOf(if(old<0)6 else 2,39-old))
    }
    fun reparationCost(faction:Int):Int{
        if(faction !in reputation.indices||reputation[faction]>=0)return 0
        return 5000+(-reputation[faction])*150
    }
    fun reparation(faction:Int):Int{
        if(reparationCost(faction)==0)return 0
        return change(faction,minOf(8,-reputation[faction]))
    }
    fun milestone(faction:Int,key:String,delta:Int):Int{
        if(faction !in reputation.indices||!milestones.add(key))return 0
        return change(faction,delta)
    }
    fun reset(){reputation.fill(0);tradeRemainder.fill(0);milestones.clear();permits.fill(false);agreements.fill(0)}
    fun encode()="3|"+reputation.joinToString(",")+"|"+tradeRemainder.joinToString(",")+"|"+milestones.sorted().joinToString(",")+"|"+permits.joinToString(","){if(it)"1" else "0"}+"|"+agreements.joinToString(",")
    fun restore(value:String?):Boolean{
        if(value.isNullOrEmpty()){reset();return true}
        val parts=value.split('|')
        if(!((parts.size==4&&parts[0]=="1")||(parts.size==5&&parts[0]=="2")||(parts.size==6&&parts[0]=="3")))return false
        val access=if(parts.size>=5)parts[4].split(',').map{when(it){"0"->false;"1"->true;else->return false}} else List(4){false}
        if(access.size!=4)return false
        val signed=if(parts.size==6)parts[5].split(',').map{it.toIntOrNull()?.takeIf{n->n in 0..((1 shl DiplomaticAgreement.values().size)-1)}?:return false} else List(4){0}
        if(signed.size!=4)return false
        val scores=parts[1].split(',').map{it.toIntOrNull()?.takeIf{n->n in -100..100}?:return false}
        val amounts=parts[2].split(',').map{it.toLongOrNull()?.takeIf{n->n in 0L..19999L}?:return false}
        if(scores.size!=4||amounts.size!=4)return false
        reset()
        scores.forEachIndexed{i,n->reputation[i]=n};amounts.forEachIndexed{i,n->tradeRemainder[i]=n}
        milestones.addAll(parts[3].split(',').filter{it.isNotBlank()})
        access.forEachIndexed{i,v->permits[i]=v};signed.forEachIndexed{i,v->agreements[i]=v}
        return true
    }
}
