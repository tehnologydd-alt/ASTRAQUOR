package com.astraquor.game.model

/** Symmetric independent agreements. Neutral faction relations are not
 * the same thing as unowned space. The campaign decides when deals change. */
enum class FactionRelation(val label:String){
    ALLIANCE("Союз"), FRIENDLY("Дружба"), NEUTRAL("Нейтралитет"),
    TENSION("Напряжённость"), WAR("Война"), TRUCE("Перемирие")
}

class FactionDiplomacy{
    private val pairs=(0..3).flatMap{a->(a+1..3).map{b->a to b}}
    private val values=MutableList(pairs.size){FactionRelation.NEUTRAL}
    fun relation(a:Int,b:Int):FactionRelation{
        if(a !in 0..3||b !in 0..3)return FactionRelation.NEUTRAL
        return if(a==b)FactionRelation.ALLIANCE else values[pairs.indexOf(minOf(a,b) to maxOf(a,b))]
    }
    fun set(a:Int,b:Int,relation:FactionRelation):Boolean{
        if(a !in 0..3||b !in 0..3||a==b)return false
        values[pairs.indexOf(minOf(a,b) to maxOf(a,b))]=relation
        return true
    }
    fun reset(){values.indices.forEach{values[it]=FactionRelation.NEUTRAL}}
    fun encode()="1|"+values.joinToString(","){it.name}
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val fields=value.split('|')
        if(fields.size!=2||fields[0]!="1")return false
        val candidate=fields[1].split(',').map{n->FactionRelation.values().firstOrNull{it.name==n}?:return false}
        if(candidate.size!=pairs.size)return false
        candidate.forEachIndexed{i,r->values[i]=r}
        return true
    }
}

/** Passage only. A transit permit never grants docking, trade or mining.
 * Re-evaluate every real link, including links in an already planned route. */
internal class TerritoryNavigation(
    val diplomacy:FactionDiplomacy=FactionDiplomacy(),
    private val owner:(GalaxySystem)->GalaxyOwner={it.initialOwner}
){
    fun canEnter(faction:Int,civilian:Boolean,system:GalaxySystem):Boolean{
        if(faction !in 0..3)return false
        if(!civilian)return true
        val territory=owner(system)
        if(territory==GalaxyOwner.NEUTRAL)return true
        val other=territory.fleetFaction?:return false // pirates are not independent space
        return other==faction||diplomacy.relation(faction,other)==FactionRelation.ALLIANCE
    }
    fun ownStation(faction:Int,system:GalaxySystem)=owner(system).fleetFaction==faction&&system.stationFaction==faction
    /** Friendship alone is not a civilian entry permit. A signed alliance
     * grants both passage and the market treaty; independent space has no market. */
    fun marketAllowed(faction:Int,system:GalaxySystem):Boolean{
        val other=system.stationFaction?:return false
        if(owner(system).fleetFaction!=other||system.stations.isEmpty())return false
        return other==faction||diplomacy.relation(faction,other)==FactionRelation.ALLIANCE
    }

    /** A ship already caught in closed space may leave it, but may not enter
     * another closed system. Paths contain real adjacent jumps, never shortcuts. */
    fun paths(from:GalaxySystem,faction:Int,civilian:Boolean,maxHops:Int=GalaxyCatalog.systems.size-1):List<List<GalaxySystem>>{
        if(maxHops<=0)return emptyList()
        val queue=java.util.ArrayDeque<List<GalaxySystem>>()
        val seen=mutableSetOf(from.id)
        val result=mutableListOf<List<GalaxySystem>>()
        queue.add(listOf(from))
        while(queue.isNotEmpty()){
            val path=queue.removeFirst()
            if(path.size>maxHops)continue
            for(next in GalaxyCatalog.neighbours(path.last().name)){
                if(!canEnter(faction,civilian,next)||!seen.add(next.id))continue
                val route=path+next
                result.add(route);queue.add(route)
            }
        }
        return result
    }
    fun path(from:GalaxySystem,to:GalaxySystem,faction:Int,civilian:Boolean):List<GalaxySystem>{
        if(from==to)return listOf(from)
        if(!canEnter(faction,civilian,to))return emptyList()
        return paths(from,faction,civilian).firstOrNull{it.last()==to}.orEmpty()
    }
}
