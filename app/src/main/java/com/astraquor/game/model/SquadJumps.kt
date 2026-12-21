package com.astraquor.game.model

import kotlin.math.cos
import kotlin.math.sin

/** One real shared adjacent hop, not a shortcut or a separate fleet ledger.
 * Persisted rally points and offsets keep the same group after a reload. */
internal data class JointJump(val leaderId:Int,val slot:Int,val rally:TrafficPoint,val offset:TrafficPoint)

internal object SquadJumps{
    const val CHARGE_SECONDS=6.0
    const val GATHER_LIMIT=90.0
    const val ARRIVED_METRES=30.0
    data class Candidate(val contact:TrafficContact,val source:String,val destination:String,
        val squadId:Int,val leaderId:Int,val due:Boolean)
    data class Key(val faction:Int,val source:String,val destination:String,val leaderId:Int)
    data class Waiting(val id:Int,val position:TrafficPoint,val order:JointJump,val elapsed:Double)
    data class Release(val together:Set<Int>,val alone:Set<Int>)

    /** The first due member of a compatible, live group triggers regrouping.
     * The same squad on different next links is never forced to reroute. */
    fun prepare(candidates:List<Candidate>):Map<Int,JointJump>{
        val eligible=candidates.filter{c->!c.contact.civilian&&c.contact.hullFraction>0f&&
            !c.contact.withdrawing&&c.contact.loadout!=null&&c.contact.phase==TrafficPhase.TRANSIT&&
            !CombatManeuvers.mustWithdraw(c.contact)&&GalaxyCatalog.canJump(c.source,c.destination)}
        val result=linkedMapOf<Int,JointJump>()
        for(group in eligible.distinctBy{it.contact.id}.groupBy{
            Key(it.contact.faction,it.source,it.destination,it.squadId)
        }.values){
            val initiating=group.filter{it.due}.minByOrNull{it.contact.id}?:continue
            val nearby=group.filter{it.contact.position.distance(initiating.contact.position)<=SquadTactics.GATHER_METRES}
                .sortedWith(compareBy<Candidate>{it.contact.position.distance(initiating.contact.position)}.thenBy{it.contact.id})
                .take(SquadTactics.MAX_MEMBERS)
            if(nearby.size<2)continue
            val leader=nearby.firstOrNull{it.contact.id==initiating.leaderId}?:initiating
            val spacing=maxOf(1250.0,nearby.maxOf{maxOf(it.contact.hull.length.toDouble(),it.contact.hull.width,it.contact.hull.height)}*1.5+350.0)
            val centre=leader.contact.position+TrafficPoint(0.0,2200.0,0.0)
            val sorted=listOf(leader)+nearby.filter{it.contact.id!=leader.contact.id}.sortedBy{it.contact.id}
            for((slot,c) in sorted.withIndex()){
                val offset=when(slot){
                    0->TrafficPoint(0.0,0.0,0.0)
                    1->TrafficPoint(spacing,0.0,-spacing)
                    2->TrafficPoint(-spacing,0.0,-spacing)
                    else->TrafficPoint(0.0,spacing,-spacing*2.0)
                }
                result[c.contact.id]=JointJump(leader.contact.id,slot,centre+offset,offset)
            }
        }
        return result
    }

    /** Only actual assembled ships receive a common arrival formation.
     * A timeout releases laggards separately instead of teleporting them
     * to the rendezvous or blocking everybody indefinitely. */
    fun release(group:List<Waiting>):Release?{
        if(group.isEmpty())return null
        val ready=group.filter{it.position.distance(it.order.rally)<=ARRIVED_METRES}
        val elapsed=group.minOf{it.elapsed}
        if(elapsed<CHARGE_SECONDS)return null
        if(ready.size!=group.size&&elapsed<GATHER_LIMIT)return null
        val together=if(ready.size>=2)ready.map{it.id}.toSet() else emptySet()
        return Release(together,group.map{it.id}.toSet()-together)
    }

    /** Same incoming lane and separated slots on the destination side.
     * The absolute jump location is unrelated to the order of updating
     * the enemy contacts or the ships in the cohort. */
    fun arrival(order:JointJump,source:GalaxySystem,destination:GalaxySystem):TrafficPoint{
        val angle=(order.leaderId-MilitaryPatrols.FIRST_ID)*2.399963+source.id*.77
        val height=maxOf(9000.0,destination.stations.maxOfOrNull{it.y+it.radius+4500.0}?:0.0)+
            24_000.0+((order.leaderId-MilitaryPatrols.FIRST_ID)%11)*1300.0
        val centre=TrafficPoint(cos(angle)*12_000.0,height,sin(angle)*12_000.0)
        return centre+order.offset
    }
}
