package com.astraquor.game.model

import com.astraquor.game.render.ShipScale

/** Same-sector skirmishes using the commissioned equipment, range and power
 * of each live military contact. Damage goes through the real shield/armor/
 * hull ledger, and simultaneous volleys cannot resurrect a dead assignment.
 * This is a deliberately coarse one-second turret balance, not missile AI. */
internal class FactionWarCombat(private val diplomacy:FactionDiplomacy){
    private data class Shot(val attacker:TrafficContact,val target:TrafficContact,val type:TurretType,val damage:Int)
    private var carry=0.0
    private var visibleSector=""
    private var visible:List<BattleDirector.Pulse> = emptyList()
    fun pulses(sector:String)=if(visibleSector==sector)visible.map{it.copy(progress=(carry/.75).toFloat().coerceIn(0f,1f))}.takeIf{carry<.75}.orEmpty() else emptyList()
    private fun eligible(c:TrafficContact)=!c.civilian&&c.hullFraction>0f&&c.phase==TrafficPhase.TRANSIT&&c.loadout!=null
    private fun hostile(a:Int,b:Int)=a!=b&&diplomacy.relation(a,b)==FactionRelation.WAR
    private fun shots(contacts:List<TrafficContact>):List<Shot>{
        val ships=contacts.filter(::eligible)
        return ships.mapNotNull{a->
            val fit=a.loadout!!
            val reach=fit.weapons.values.maxOfOrNull{it.range}?:return@mapNotNull null
            val candidates=ships.asSequence().filter{hostile(a.faction,it.faction)}
                .map{it to a.position.distance(it.position)}
                .filter{(_,d)->d<=fit.detectionRange&&d<=reach}.toList()
            // A shared squad target is a preference, not magically extended
            // weapon/sensor range. Fire on a feasible alternative if needed.
            val target=candidates.firstOrNull{it.first.id==a.tacticalTarget}
                ?:candidates.minByOrNull{it.second}?:return@mapNotNull null
            val weapons=fit.weapons.values.filter{it.range>=target.second}
            if(weapons.isEmpty())return@mapNotNull null
            val dps=weapons.sumOf{it.damage.toDouble()/it.interval}
            val needed=weapons.sumOf{fit.shotEnergy(it).toDouble()/it.interval}
            // Sustained power, not infinite reactor capacity. Finite shield
            // and armor remain in the NpcMaintenance instance.
            val power=if(needed>0)((fit.generation-fit.engineDemand)/needed).coerceIn(0.0,1.0) else 0.0
            val damage=(dps*power*.32).toInt()
            if(damage<=0)return@mapNotNull null
            Shot(a,target.first,weapons.maxByOrNull{it.damage.toDouble()/it.interval}!!,damage)
        }
    }
    fun advance(dt:Double,active:String,sectors:()->Set<String>,
        contacts:(String)->List<TrafficContact>,damage:(String,Int,Int)->Boolean,
        lost:(Int,Int)->Unit,valuedLoss:((Int,Int,Long)->Unit)?=null){
        if(!dt.isFinite()||dt<=0)return
        carry+=dt
        if(visibleSector!=active){visibleSector=active;visible=emptyList()}
        if(carry<1.0)return
        carry%=1.0
        visible=emptyList()
        for(sector in sectors()){
            val shots=shots(contacts(sector))
            if(sector==active)visible=shots.map{shot->
                val p=shot.attacker.position
                BattleDirector.Pulse(shot.target.id,false,false,
                    listOf(TurretRig.Muzzle(ShipScale.fromMetres(p.x),ShipScale.fromMetres(p.y),ShipScale.fromMetres(p.z))),shot.type)
            }
            for((id,hits) in shots.groupBy{it.target.id}){
                val amount=hits.sumOf{it.damage}
                if(damage(sector,id,amount)){
                    val winner=hits.maxByOrNull{it.damage}!!
                    if(valuedLoss!=null)valuedLoss(winner.target.faction,winner.attacker.faction,WarOutcome.value(winner.target.loadout!!))
                    else lost(winner.target.faction,winner.attacker.faction)
                }
            }
        }
    }
    fun reset(){carry=0.0;visible=emptyList();visibleSector=""}
}
