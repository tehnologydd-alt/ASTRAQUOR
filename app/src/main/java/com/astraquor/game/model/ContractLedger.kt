package com.astraquor.game.model

import com.astraquor.game.model.DynamicContracts.Contract
import com.astraquor.game.model.DynamicContracts.Kind
import com.astraquor.game.model.DynamicContracts.Status
import com.astraquor.game.model.DynamicContracts.Difficulty
import com.astraquor.game.model.DynamicContracts.Reward

/** One ledger per saved game. Accepted offers never expire on the board. */
class ContractLedger {
    private val records=linkedMapOf<Long,Contract>()
    private val viewed=mutableSetOf<Long>()
    fun unread(id:Long)=id !in viewed
    fun markViewed(id:Long){if(id in records)viewed.add(id)}
    fun hasUnread()=records.values.any{it.status==Status.AVAILABLE&&unread(it.id)}
    private val claimed=mutableSetOf<Long>()
    private val cycles=mutableMapOf<Int,Int>()
    fun all():List<Contract> = records.values.toList()
    fun cycle(system:Int)=cycles[system]?:-1
    fun publish(system:Int,cycle:Int,offers:List<Contract>):Boolean{
        if(cycle<0||cycle<=cycle(system)||offers.any{it.originSystem!=system||
            it.status!=Status.AVAILABLE||it.id in records}||
            offers.map{it.id}.distinct().size!=offers.size)return false
        if(records.values.any{it.originSystem==system&&it.status==Status.AVAILABLE})return false
        offers.forEach{records[it.id]=it}
        cycles[system]=cycle
        return true
    }
    fun expire(now:Long){for(entry in records.entries){val c=entry.value;entry.setValue(c.expire(now))}}
    fun accept(id:Long,now:Long):Boolean{
        val c=records[id]?.accept(now)?:return false
        records[id]=if(c.kind==Kind.ESCORT||c.kind==Kind.DEFENCE||c.kind==Kind.HUNT)c.copy(battleState=ContractBattle.initial(c)) else c;return true
    }
    fun updateBattle(id:Long,state:ContractBattle.State):Boolean{
        val c=records[id]?:return false
        if(c.status!=Status.ACCEPTED||c.battleState==null)return false
        records[id]=c.copy(battleState=state);return true
    }
    fun repairRescue(id:Long,points:Int):Int{
        val c=records[id]?:return 0
        if(c.kind!=Kind.RESCUE||c.status!=Status.ACCEPTED||points<=0)return 0
        val amount=minOf(points,1000-c.rescueRepair)
        records[id]=c.copy(rescueRepair=c.rescueRepair+amount)
        if(c.rescueRepair+amount==1000)finish(id,true)
        return amount
    }
    fun advanceRescue(id:Long,metres:Double){
        val c=records[id]?:return
        if(c.kind!=Kind.RESCUE||c.status!=Status.COMPLETED||!metres.isFinite()||metres<=0.0)return
        records[id]=c.copy(rescueTravelMetres=(c.rescueTravelMetres+metres).coerceAtMost(160_000.0))
    }
    fun linkSalvage(id:Long,container:Int):Boolean{
        val c=records[id]?:return false
        if(c.kind!=Kind.SALVAGE||c.status!=Status.ACCEPTED||c.salvageContainer!=0||container<=0)return false
        records[id]=c.copy(salvageContainer=container);return true
    }
    fun reserve(id:Long,count:Int):Boolean{
        val c=records[id]?:return false
        val freight=c.freight?:return false
        if(c.status!=Status.ACCEPTED||count<=0||count>freight.quantity-c.reserved)return false
        records[id]=c.copy(reserved=c.reserved+count);return true
    }
    fun reserved(item:CargoItem):Long=records.values.sumOf{c->
        if(c.status==Status.ACCEPTED&&c.freight?.item==item)c.reserved.toLong() else 0L
    }
    fun finish(id:Long,success:Boolean):Boolean{
        val c=records[id]?.finish(success)?:return false
        records[id]=c;return true
    }
    fun pendingRewards()=records.values.filter{it.status==Status.COMPLETED&&it.id !in claimed}
    fun claimedRewards()=records.values.filter{it.status==Status.COMPLETED&&it.id in claimed}
    /** Delivery callback must apply all reward items and reputation atomically,
     * returning false without mutation if the cargo hold cannot receive them. */
    fun claim(id:Long,deliver:(Contract)->Boolean):Boolean{
        val c=records[id]?:return false
        if(c.status!=Status.COMPLETED||id in claimed)return false
        if(!deliver(c))return false
        claimed.add(id);return true
    }
    fun encode():String{
        val header=cycles.entries.sortedBy{it.key}.joinToString(","){"${it.key}:${it.value}"}
        val rows=records.values.joinToString("\n"){c->
            val issuer=c.issuerId.encodeToByteArray().joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
            val materials=c.reward.materials.entries.joinToString(","){"${it.key.name}:${it.value}"}
            val missiles=c.reward.missiles.entries.joinToString(","){"${it.key.name}:${it.value}"}
            listOf(c.id,c.kind.name,c.faction.name,issuer,c.originSystem,c.destinationSystem,
                c.difficulty.name,c.reward.credits,materials,missiles,c.expiresAt,c.status.name,
                if(c.id in claimed)1 else 0,c.freight?.item?.name?:"",c.freight?.quantity?:0,c.freight?.station?:-1,c.reserved,c.salvageContainer,c.rescueRepair,c.battleState?.encode()?:"",if(c.id in viewed)1 else 0,c.rescueTravelMetres).joinToString("|")
        }
        return "1|"+header+"\n"+rows
    }
    fun restore(encoded:String):Boolean{
        val next=ContractLedger()
        try{
            val lines=encoded.split('\n')
            require(lines.first().startsWith("1|"))
            fun pairs(s:String):Map<String,Int>{
                if(s.isEmpty())return emptyMap()
                val result=linkedMapOf<String,Int>()
                s.split(',').forEach{val p=it.split(':');require(p.size==2&&p[0] !in result);result[p[0]]=p[1].toInt()}
                return result
            }
            pairs(lines.first().substring(2)).forEach{(k,v)->
                val system=k.toInt();require(system in GalaxyCatalog.systems.indices&&v>=0)
                next.cycles[system]=v
            }
            for(line in lines.drop(1).filter{it.isNotEmpty()}){
                val p=line.split('|');require(p.size==13||p.size==16||p.size==17||p.size==18||p.size==19||p.size==20||p.size==21||p.size==22)
                val issuer=p[3].chunked(2).map{require(it.length==2);it.toInt(16).toByte()}.toByteArray().decodeToString()
                val reward=Reward(p[7].toLong(),pairs(p[8]).mapKeys{CargoItem.valueOf(it.key)},
                    pairs(p[9]).mapKeys{MissileType.valueOf(it.key)})
                val c=Contract(p[0].toLong(),Kind.valueOf(p[1]),GalaxyOwner.valueOf(p[2]),issuer,
                    p[4].toInt(),p[5].toInt(),Difficulty.valueOf(p[6]),reward,p[10].toLong(),Status.valueOf(p[11]),if(p.size>=16&&p[13].isNotEmpty())DynamicContracts.Freight(CargoItem.valueOf(p[13]),p[14].toInt(),p[15].toInt()) else null,if(p.size>=17)p[16].toInt() else 0,if(p.size>=18)p[17].toInt() else 0,if(p.size>=19)p[18].toInt() else 0,if(p.size>=20&&p[19].isNotEmpty())ContractBattle.State.decode(p[19]) else null,p.getOrNull(21)?.toDouble()?:if(p[11]==Status.COMPLETED.name&&p[1]==Kind.RESCUE.name)160_000.0 else 0.0)
                require(c.id !in next.records&&c.originSystem in next.cycles)
                next.records[c.id]=c
                if(p.getOrNull(20)=="1")next.viewed.add(c.id)
                require(p[12]=="0"||p[12]=="1")
                if(p[12]=="1"){require(c.status==Status.COMPLETED);next.claimed.add(c.id)}
            }
        }catch(e:IllegalArgumentException){return false}
        records.clear();records.putAll(next.records)
        claimed.clear();claimed.addAll(next.claimed)
        viewed.clear();viewed.addAll(next.viewed)
        cycles.clear();cycles.putAll(next.cycles)
        return true
    }
}
