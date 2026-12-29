package com.astraquor.game.model

/** Persistent encounter state, separate from campaign fleets. */
object ContractBattle {
    fun waves(c:DynamicContracts.Contract)=if(c.kind==DynamicContracts.Kind.DEFENCE) minOf(3,c.difficulty.ordinal+1) else 1
    fun enemies(c:DynamicContracts.Contract)=c.difficulty.ordinal+1
    fun civilians(c:DynamicContracts.Contract)=if(c.kind==DynamicContracts.Kind.ESCORT) 2+c.difficulty.ordinal else 0
    data class State(val wave:Int=0,val enemyHull:List<Int> = emptyList(),val civilianHull:List<Int> = emptyList(),val travelMetres:Int=0,val departed:Boolean=false,val ambushAt:Int=0){
        fun encode()=listOf(wave,enemyHull.joinToString(","),civilianHull.joinToString(","),travelMetres,departed,ambushAt).joinToString(":")
        companion object{
            fun decode(s:String):State{
                val p=s.split(':');require(p.size in 4..6)
                fun hulls(v:String)=if(v.isEmpty())emptyList() else v.split(',').map{it.toInt().also{n->require(n in 0..1000)}}
                return State(p[0].toInt(),hulls(p[1]),hulls(p[2]),p[3].toInt(),p.getOrNull(4)=="true",p.getOrNull(5)?.toInt()?:0).also{require(it.wave in 0..3&&it.travelMetres>=0)}
            }
        }
    }
    fun initial(c:DynamicContracts.Contract):State{
        val chance=when(c.difficulty){
            DynamicContracts.Difficulty.EASY->25
            DynamicContracts.Difficulty.NORMAL->45
            DynamicContracts.Difficulty.HARD->70
            DynamicContracts.Difficulty.VERY_HARD->90
        }
        val ambush=c.kind!=DynamicContracts.Kind.ESCORT||
            kotlin.random.Random(c.id xor 0x41535452L).nextInt(100)<chance
        return State(0,List(if(ambush)enemies(c) else 0){1000},List(civilians(c)){1000},ambushAt=if(ambush&&c.kind==DynamicContracts.Kind.ESCORT) kotlin.random.Random(c.id).nextInt(20,71) else 0)
    }
    fun hit(s:State,enemy:Boolean,index:Int,damage:Int):State{
        val hull=if(enemy)s.enemyHull else s.civilianHull
        if(index !in hull.indices||damage<=0)return s
        val next=hull.toMutableList();next[index]=(next[index]-damage).coerceAtLeast(0)
        return if(enemy)s.copy(enemyHull=next) else s.copy(civilianHull=next)
    }
    fun nextWave(c:DynamicContracts.Contract,s:State):State?{
        if(s.enemyHull.any{it>0}||s.wave+1>=waves(c))return null
        return s.copy(wave=s.wave+1,enemyHull=List(enemies(c)){1000})
    }
}
