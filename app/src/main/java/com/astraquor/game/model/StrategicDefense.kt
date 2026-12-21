package com.astraquor.game.model

/** Only actual observed/known invading fleet and defending hulls count.
 * Scores change dispatch priority, never ownership or fleet capacity. */
internal object StrategicDefense{
    fun power(c:TrafficContact):Double{
        if(c.civilian||c.hullFraction<=0f||c.withdrawing||c.loadout==null)return 0.0
        val fit=c.loadout?:return 0.0
        val armed=if(fit.weapons.isEmpty()) .25 else 1.0
        val readiness=if(c.phase==TrafficPhase.TRANSIT)1.0 else .45
        return (1+fit.size.ordinal*1.25)*c.hullFraction*armed*readiness
    }
    fun need(owner:Int,contacts:List<TrafficContact>,diplomacy:FactionDiplomacy,committed:Double):Double{
        val hostile=contacts.filter{it.faction!=owner&&it.phase==TrafficPhase.TRANSIT&&
            diplomacy.relation(owner,it.faction)==FactionRelation.WAR}.sumOf(::power)
        if(hostile<=0.0)return 0.0
        val defenders=contacts.filter{it.faction==owner}.sumOf(::power)
        // Even a weak raid may warrant a response when no local cover exists;
        // never dispatch extra forces once defenders and committed ships suffice.
        return (hostile-defenders*.75-committed*.85).coerceAtLeast(0.0)
    }
    fun priority(need:Double,hops:Int)=if(hops<=0||need<=0.0)0.0 else need/(1.0+hops*.65)
}
