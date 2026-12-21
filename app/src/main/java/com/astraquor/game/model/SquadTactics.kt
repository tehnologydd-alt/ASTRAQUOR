package com.astraquor.game.model

import kotlin.math.cos
import kotlin.math.sin

/** Tactical roles follow the actual equipped model, not a replacement hull
 * or a fictional extra ship. A scout without weapons still flies its role. */
internal enum class SquadRole(val label:String){
    SCOUT("Разведка"),INTERCEPTOR("Перехват"),ESCORT("Прикрытие"),LINE("Ударная линия");
    companion object{
        fun of(model:Int)=when(model){0->SCOUT;1,2->INTERCEPTOR;3->ESCORT;else->LINE}
    }
}

internal data class SquadOrder(val sector:String,val squadId:Int,val leaderId:Int,val size:Int,
    val role:SquadRole,val target:Int?,val targetFaction:Int?,val waypoint:TrafficPoint,val speed:Double)

/** Pure bounded tactical planner for co-located, existing mobile patrols.
 * Orders are derived from actual contact snapshots and never change the
 * ships' inventories, route clocks, or positions. */
internal object SquadTactics{
    const val MAX_MEMBERS=4
    const val GATHER_METRES=20_000.0
    private fun eligible(c:TrafficContact)=!c.civilian&&c.hullFraction>0f&&
        c.phase==TrafficPhase.TRANSIT&&c.loadout!=null
    private fun speed(c:TrafficContact)=c.loadout!!.cruiseSpeed.toDouble()
    private fun range(c:TrafficContact)=c.loadout!!.weapons.values.maxOfOrNull{it.range.toDouble()}?:0.0
    private fun heading(c:TrafficContact):TrafficPoint{
        if(c.velocity.length()>1.0)return c.velocity.unit()
        val angle=Math.toRadians(c.yaw.toDouble())
        return TrafficPoint(sin(angle),0.0,cos(angle))
    }
    private fun leader(ships:List<TrafficContact>)=ships.sortedWith(
        compareByDescending<TrafficContact>{it.hullFraction>=.5f}
            .thenByDescending{it.loadout!!.weapons.isNotEmpty()}
            .thenByDescending{it.hull.size.ordinal}
            .thenByDescending{it.loadout!!.maxHull}
            .thenBy{it.id}).first()
    private fun clearance(a:TrafficContact,b:TrafficContact)=
        (maxOf(a.hull.length.toDouble(),a.hull.width,a.hull.height)+
            maxOf(b.hull.length.toDouble(),b.hull.width,b.hull.height))*.5+280.0

    /** Each group selects one actual hostile contact; low remaining hull
     * and distance make it a useful shared target. No civilian or docked
     * target is selected, and the combat system separately checks each
     * individual weapon's range and reactor capacity. */
    private fun target(lead:TrafficContact,ships:List<TrafficContact>,enemies:List<TrafficContact>):TrafficContact?=
        enemies.asSequence().filter{eligible(it)&&it.faction!=lead.faction}
            .minWithOrNull(compareBy<TrafficContact>{enemy->
                ships.minOf{it.position.distance(enemy.position)}*(.65+.35*enemy.hullFraction)
            }.thenBy{it.id})

    fun plan(sector:String,patrols:List<TrafficContact>,enemies:List<TrafficContact>):Map<Int,SquadOrder>{
        val remaining=patrols.filter(::eligible).distinctBy{it.id}.sortedBy{it.id}.toMutableList()
        val result=linkedMapOf<Int,SquadOrder>()
        while(remaining.isNotEmpty()){
            val seed=remaining.removeAt(0)
            val nearby=remaining.filter{it.faction==seed.faction&&it.position.distance(seed.position)<=GATHER_METRES}
                .sortedWith(compareBy<TrafficContact>{it.position.distance(seed.position)}.thenBy{it.id})
                .take(MAX_MEMBERS-1)
            remaining.removeAll(nearby.toSet())
            val group=listOf(seed)+nearby
            val lead=leader(group)
            // A contact report can orient a search, but designation requires
            // at least one member's real scanner to see that target.
            val detected=enemies.filter{enemy->group.any{it.position.distance(enemy.position)<=it.loadout!!.detectionRange}}
            val foe=target(lead,group,detected)
            val report=foe?:target(lead,group,enemies)
            val forward=if(report!=null&&report.position.distance(lead.position)>1.0)(report.position-lead.position).unit() else heading(lead)
            val right=TrafficPoint(forward.z,0.0,-forward.x).let{if(it.length()<.01)TrafficPoint(1.0,0.0,0.0) else it.unit()}
            val spacing=maxOf(550.0,group.maxOf{maxOf(it.hull.length.toDouble(),it.hull.width,it.hull.height)}*1.5+160.0)
            // Commander does not outrun its slowest escort. The others
            // retain their own cruise limit to catch up.
            val spread=group.maxOf{it.position.distance(lead.position)}
            val cohesion=when{
                group.size<=1->1.0
                spread>spacing*5->.12
                spread>spacing*3->.44
                else->.88
            }
            val teamSpeed=group.minOf(::speed)*cohesion
            val standoff=if(report==null)0.0 else maxOf(clearance(lead,report),if(range(lead)>0.0)range(lead)*.59 else 3600.0)
            val goal=if(report==null)lead.position+forward*6000.0 else report.position-forward*standoff
            result[lead.id]=SquadOrder(sector,lead.id,lead.id,group.size,SquadRole.of(lead.modelIndex),foe?.id,report?.faction,goal,teamSpeed)
            for((i,ship) in group.filter{it.id!=lead.id}.sortedBy{it.id}.withIndex()){
                val role=SquadRole.of(ship.modelIndex)
                val side=if(i%2==0)1.0 else -1.0
                val row=i/2+1
                val longitudinal=when(role){
                    SquadRole.SCOUT->1.1
                    SquadRole.INTERCEPTOR->.65
                    SquadRole.ESCORT->-.35
                    SquadRole.LINE->-.8
                }
                val closer=if(report!=null&&role==SquadRole.INTERCEPTOR&&range(ship)>0.0)
                    (standoff-range(ship)*.76).coerceIn(0.0,1800.0) else 0.0
                var slot=lead.position+right*(spacing*row*side)+forward*(spacing*longitudinal+closer)
                if(report!=null){
                    val safe=maxOf(clearance(ship,report),if(range(ship)==0.0)3300.0 else 0.0)
                    val away=slot-report.position
                    if(away.length()<safe)slot=report.position+(if(away.length()>.01)away.unit() else forward*(-1.0))*safe
                }
                result[ship.id]=SquadOrder(sector,lead.id,lead.id,group.size,role,foe?.id,report?.faction,slot,speed(ship))
            }
        }
        return result
    }

    /** Continuous bounded movement; no formation teleport or extra speed. */
    fun step(position:TrafficPoint,order:SquadOrder,dt:Double):TrafficPoint{
        if(!dt.isFinite()||dt<=0.0)return position
        val delta=order.waypoint-position
        val distance=delta.length()
        return if(distance<=15.0)position else position+delta.unit()*minOf(distance,order.speed*dt)
    }
}
