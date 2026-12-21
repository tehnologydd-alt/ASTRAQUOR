package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic

/**
 * One active-game clock, one simulation watermark per inhabited system.
 * An off-screen slot is staggered, not a full-galaxy update on one frame.
 * Transition into a sector drains its own backlog before it becomes visible.
 */
internal class GalaxyEconomyClock(
    private val systems:List<String> = listOf("Альтаир-7")+FactionTraffic.sectors
){
    companion object{
        const val QUANTUM=30.0
        const val SLOT=.30
    }
    private val systemSet=systems.toSet()
    private var epoch=0.0
    private var nextSlot=QUANTUM
    private var cursor=0
    private val simulated=mutableMapOf<String,Double>()
    fun time(name:String)=simulated[name]?:epoch
    fun reset(now:Double=0.0){
        epoch=now;nextSlot=now+QUANTUM;cursor=0;simulated.clear()
    }
    fun observed(name:String,now:Double){
        if(name in systemSet)simulated[name]=now
    }
    private fun run(name:String,end:Double,advance:(String,Double,Double)->Unit){
        val start=time(name)
        if(end<=start)return
        advance(name,start,end)
        simulated[name]=end
    }
    fun catchUp(name:String,now:Double,advance:(String,Double,Double)->Unit){
        if(name !in systemSet)return
        while(time(name)<now)run(name,minOf(now,time(name)+QUANTUM),advance)
    }
    fun tick(now:Double,active:String,advance:(String,Double,Double)->Unit){
        if(systems.isEmpty()||now+1e-8<nextSlot)return
        nextSlot=maxOf(now,nextSlot+SLOT)
        // Skip sectors already synchronized by arrivals or the live simulation;
        // at most one coarse update per slot, even after a long frame.
        repeat(systems.size){
            val name=systems[cursor]
            cursor=(cursor+1)%systems.size
            if(name!=active&&now-time(name)>=QUANTUM-1e-8){
                run(name,minOf(now,time(name)+QUANTUM),advance)
                return
            }
        }
    }
    fun encode():String=(listOf(epoch.toString(),nextSlot.toString(),cursor.toString())+
        systems.map{time(it).toString()}).joinToString(",")
    fun restore(value:String?,now:Double){
        // Legacy saves start their background simulation here, not at the
        // beginning of their already-played campaign.
        reset(now)
        val fields=value?.split(',')?:return
        if(fields.size!=3+systems.size)return
        val e=fields[0].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..now}?:return
        val next=fields[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=e&&it<=now+QUANTUM}?:return
        val c=fields[2].toIntOrNull()?.takeIf{it in systems.indices}?:return
        val times=fields.drop(3).map{it.toDoubleOrNull()?.takeIf{n->n.isFinite()&&n in e..now}?:return}
        epoch=e;nextSlot=next;cursor=c
        systems.forEachIndexed{i,name->simulated[name]=times[i]}
    }
}
