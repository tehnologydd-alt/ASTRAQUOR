package com.astraquor.game.model

/** Relative warning only; neither combat statistics nor mission rewards use
 * this value as a multiplier. A group can exceed 100 equipment points. */
enum class ThreatTier(val label:String,val color:Int){
    I("Низкая",0xff54cba3.toInt()),
    II("Умеренная",0xff59cfe9.toInt()),
    III("Сопоставимая",0xffffcb57.toInt()),
    IV("Высокая",0xffff9e56.toInt()),
    V("Критическая",0xfff97b85.toInt());
    companion object{
        fun forRatio(ratio:Double)=when{
            ratio<.50->I
            ratio<.85->II
            ratio<1.25->III
            ratio<2.0->IV
            else->V
        }
    }
}

enum class ThreatGroupKind { TRAINING, MISSION, SQUAD, SINGLE, OBSERVED }
data class ThreatGroupKey(val kind:ThreatGroupKind,val id:Int,val faction:Int,val hostile:Boolean)
data class ThreatMember(val id:Int,val key:ThreatGroupKey,val rating:CombatRating?,val reportedSize:Int=1)

data class GroupThreat(val key:ThreatGroupKey,val memberIds:Set<Int>,val ratedCount:Int,
    val reportedSize:Int,val power:Double,val ratio:Double?,val tier:ThreatTier?){
    val observedCount get()=memberIds.size
    val incomplete get()=ratedCount<observedCount||reportedSize>observedCount
    // A partially identified group is a lower bound, not a promise of safety.
    val rankText get()=tier?.let{(if(incomplete)"≥" else "")+it.name} ?: "?"
    val countText get()=if(reportedSize>observedCount)"$observedCount/$reportedSize" else observedCount.toString()
    val compactText get()=(if(key.hostile)"Угроза " else "Эскадра ")+rankText+" · "+countText
}

object ThreatAnalyzer{
    /** Sum unrounded equipment ratings; never average across ships and never
     * cap the group at 100. Distinct IDs prevent double-counting reports. */
    fun assess(player:CombatRating,members:List<ThreatMember>):List<GroupThreat>{
        val denominator=player.points.coerceAtLeast(1.0)
        return members.distinctBy{it.id}.groupBy{it.key}.map{(key,group)->
            val rated=group.mapNotNull{it.rating}
            val power=rated.sumOf{it.points.coerceAtLeast(1.0)}
            val ratio=if(rated.isEmpty())null else power/denominator
            GroupThreat(key,group.map{it.id}.toSet(),rated.size,
                maxOf(group.size,group.maxOf{it.reportedSize}),power,ratio,ratio?.let{ThreatTier.forRatio(it)})
        }.sortedWith(compareByDescending<GroupThreat>{it.ratio?:-1.0}
            .thenByDescending{it.observedCount}.thenBy{it.key.kind.ordinal}.thenBy{it.key.id})
    }

    /** Header represents the combined detected hostile presence, not only
     * the strongest squad. Individual contact cards still show their own group. */
    fun combinedHostiles(player:CombatRating,groups:List<GroupThreat>):GroupThreat?{
        val threats=groups.filter{it.key.hostile}
        if(threats.isEmpty())return null
        if(threats.size==1)return threats.first()
        val known=threats.sumOf{it.ratedCount}
        val power=threats.sumOf{it.power}
        val ratio=if(known==0)null else power/player.points.coerceAtLeast(1.0)
        return GroupThreat(ThreatGroupKey(ThreatGroupKind.OBSERVED,0,-1,true),
            threats.flatMap{it.memberIds}.toSet(),known,threats.sumOf{it.reportedSize},power,ratio,
            ratio?.let{ThreatTier.forRatio(it)})
    }

    /** Only alive and scanned contacts. Scripted hostility is decided by the
     * campaign; a faction's wars with other NPCs do not mean war with M7.
     * Physical patrol groups are also inspectable, but are not warnings.
     * Do not infer a hidden ship's loadout from a report of group size. */
    fun traffic(player:CombatRating,contacts:List<TrafficContact>,pose:FlightMotion.Pose,resolution:Int,
        hostileToPlayer:(Int)->Boolean,missionGroup:(Int)->Int?):List<GroupThreat>{
        val members=contacts.asSequence().filter{c->
            c.hullFraction>0f&&(c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING)&&
                TacticalSectorMap.identified(c.distance(pose),resolution)
        }.mapNotNull{c->
            val hostile=hostileToPlayer(c.id)
            val mission=if(hostile)missionGroup(c.id) else null
            val squad=c.squadId
            val key=when{
                mission!=null->ThreatGroupKey(ThreatGroupKind.MISSION,mission,-1,true)
                squad!=null&&(hostile||(!c.civilian&&c.squadSize>1))->
                    ThreatGroupKey(ThreatGroupKind.SQUAD,squad,c.faction,hostile)
                hostile->ThreatGroupKey(ThreatGroupKind.SINGLE,c.id,c.faction,true)
                else->null
            }?:return@mapNotNull null
            ThreatMember(c.id,key,c.combatRating,if(key.kind==ThreatGroupKind.SQUAD)c.squadSize else 1)
        }.toList()
        return assess(player,members)
    }

    fun training(player:CombatRating,targets:List<CombatTarget>):List<GroupThreat>{
        val key=ThreatGroupKey(ThreatGroupKind.TRAINING,0,-1,true)
        // Standard visual dummies have no fitted modules: report unknown,
        // rather than inventing a combat rating for them.
        return assess(player,targets.filter{it.hp>0}.map{ThreatMember(it.id,key,it.combatRating)})
    }
}
