package com.astraquor.game.model

/** Initial, independent faction assignments. Progress begins only on acceptance. */
enum class FactionContract(val faction:Int,val title:String,val objective:String,val target:Int,val credits:Int,val reputation:Int){
    VEKTAR(0,"Боевой патруль","Уничтожить 2 враждебных M7 военных корабля других фракций.",2,8000,12),
    SIRAN(1,"Данные об аномалиях","Завершить исследование новой аномалии.",1,7000,12),
    TARGON(2,"Промышленная поставка","Продать 20 т стали на станции Таргонов.",20,5000,12),
    ELIOR(3,"Глубокая разведка","Открыть разведчиками 3 новых месторождения или сигнатуры.",3,6000,12);
    companion object { fun forFaction(faction:Int)=values().firstOrNull{it.faction==faction} }
}
enum class ContractPhase(val label:String){AVAILABLE("Доступен"),ACTIVE("В работе"),READY("Награда доступна"),CLAIMED("Завершён")}
class PlayerContracts {
    private val accepted=BooleanArray(FactionContract.values().size)
    private val claimed=BooleanArray(accepted.size)
    private val progress=IntArray(accepted.size)
    fun progress(c:FactionContract)=progress[c.ordinal]
    fun phase(c:FactionContract)=when {
        claimed[c.ordinal]->ContractPhase.CLAIMED
        !accepted[c.ordinal]->ContractPhase.AVAILABLE
        progress(c)>=c.target->ContractPhase.READY
        else->ContractPhase.ACTIVE
    }
    fun accept(c:FactionContract):Boolean {
        if(phase(c)!=ContractPhase.AVAILABLE)return false
        accepted[c.ordinal]=true
        return true
    }
    /** Returns true exactly when a live assignment becomes ready. */
    fun record(c:FactionContract,amount:Int):Boolean {
        if(phase(c)!=ContractPhase.ACTIVE||amount<=0)return false
        progress[c.ordinal]=(progress(c).toLong()+amount).coerceAtMost(c.target.toLong()).toInt()
        return phase(c)==ContractPhase.READY
    }
    fun claim(c:FactionContract):Boolean {
        if(phase(c)!=ContractPhase.READY)return false
        claimed[c.ordinal]=true
        return true
    }
    fun reset(){accepted.fill(false);claimed.fill(false);progress.fill(0)}
    fun encode()="1|"+FactionContract.values().joinToString(","){c->
        "${phase(c).ordinal}:${progress(c)}"
    }
    fun restore(value:String?):Boolean {
        if(value.isNullOrEmpty()){reset();return true}
        val parts=value.split('|')
        if(parts.size!=2||parts[0]!="1")return false
        val records=parts[1].split(',')
        if(records.size!=accepted.size)return false
        val parsed=records.mapIndexed{i,s->
            val p=s.split(':')
            if(p.size!=2)return false
            val phase=p[0].toIntOrNull()?.let{ContractPhase.values().getOrNull(it)}?:return false
            val n=p[1].toIntOrNull()?:return false
            val target=FactionContract.values()[i].target
            if(!when(phase){
                ContractPhase.AVAILABLE->n==0
                ContractPhase.ACTIVE->n in 0 until target
                ContractPhase.READY,ContractPhase.CLAIMED->n==target
            })return false
            phase to n
        }
        reset()
        parsed.forEachIndexed{i,(phase,n)->
            accepted[i]=phase!=ContractPhase.AVAILABLE
            claimed[i]=phase==ContractPhase.CLAIMED
            progress[i]=n
        }
        return true
    }
}
