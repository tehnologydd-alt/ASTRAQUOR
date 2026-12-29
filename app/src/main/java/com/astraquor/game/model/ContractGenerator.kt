package com.astraquor.game.model

import kotlin.random.Random
import com.astraquor.game.model.DynamicContracts.Contract
import com.astraquor.game.model.DynamicContracts.Kind
import com.astraquor.game.model.DynamicContracts.Status
import com.astraquor.game.model.DynamicContracts.Difficulty
import com.astraquor.game.model.DynamicContracts.Reward

/** Offers are deterministic within a persisted generation cycle.
 * The caller supplies current ownership and existing character identifiers. */
class ContractGenerator(private val seed:Long) {
    fun generate(system:GalaxySystem, owner:GalaxyOwner, cycle:Int, now:Long,
                 issuers:List<String>, lifetime:Long=3600_000L):List<Contract>{
        require(cycle>=0&&now>=0&&lifetime>0&&now<=Long.MAX_VALUE-lifetime)
        if(issuers.isEmpty()||owner==GalaxyOwner.PIRATE)return emptyList()
        val random=Random(seed xor (system.id.toLong() shl 32) xor cycle.toLong())
        val roles=system.stations.indices.map{system.stationKind(it)}
        val neighbours=GalaxyCatalog.neighbours(system.name).filter{it.stations.isNotEmpty()}
        val kinds=mutableListOf(Kind.RECON,Kind.RESCUE,Kind.HUNT)
        if(roles.isNotEmpty()){
            kinds.add(Kind.DEFENCE);kinds.add(Kind.SALVAGE)
            if(roles.size>1||neighbours.isNotEmpty()){
                kinds.add(Kind.ESCORT);kinds.add(Kind.DELIVERY)
            }
            if(StationKind.REFINERY in roles||StationKind.SHIPYARD in roles)kinds.add(Kind.SUPPLY)
        }
        val count=when{
            roles.isEmpty()->random.nextInt(0,3)
            roles.size>=3->random.nextInt(4,8)
            StationKind.TRADE in roles->random.nextInt(3,7)
            StationKind.REFINERY in roles->random.nextInt(3,6)
            else->random.nextInt(2,5)
        }
        return List(count){index->
            val kind=kinds.random(random)
            val difficulty=when(random.nextInt(100)){
                in 0..44->Difficulty.EASY
                in 45..79->Difficulty.NORMAL
                in 80..94->Difficulty.HARD
                else->Difficulty.VERY_HARD
            }
            val destination=if(kind in listOf(Kind.ESCORT,Kind.DELIVERY)&&neighbours.isNotEmpty()&&
                (roles.size<2||random.nextBoolean()))neighbours.random(random).id else system.id
            val id=(cycle.toLong()*100+system.id)*8+index+1
            val freight=if(kind==Kind.SUPPLY||kind==Kind.DELIVERY||kind==Kind.SALVAGE){
                val target=GalaxyCatalog.systems[destination]
                val ports=target.stations.indices.filter{index->
                    if(kind==Kind.SUPPLY)target.stationKind(index) in listOf(StationKind.REFINERY,StationKind.SHIPYARD) else true
                }
                DynamicContracts.Freight(DynamicContracts.allowedMaterials.sortedBy{it.ordinal}.random(random),
                    random.nextInt(5,16)*(difficulty.ordinal+1),ports.random(random))
            }else null
            Contract(id,kind,owner,issuers.random(random),system.id,destination,difficulty,
                reward(random,difficulty),now+lifetime,freight=freight)
        }
    }
    private fun reward(random:Random,difficulty:Difficulty):Reward{
        val scale=difficulty.ordinal+1
        val materials=linkedMapOf<CargoItem,Int>()
        val missiles=linkedMapOf<MissileType,Int>()
        val credits=if(random.nextInt(4)!=0)random.nextLong(500,1501)*scale else 0L
        if(credits==0L||random.nextBoolean()){
            val item=DynamicContracts.allowedMaterials.sortedBy{it.ordinal}.random(random)
            materials[item]=random.nextInt(2,11)*scale
        }
        if(random.nextInt(4)==0)missiles[MissileType.values().random(random)]=random.nextInt(1,5)*scale
        return Reward(credits,materials,missiles)
    }
}
