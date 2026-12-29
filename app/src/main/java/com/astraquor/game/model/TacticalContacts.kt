package com.astraquor.game.model

import com.astraquor.game.render.ShipScale

/** A single classification and visibility policy for navigation, radar and scanner. */
enum class TacticalRole {
    PLAYER, SCOUT, FIGHTER, INTERCEPTOR, ESCORT, CRUISER, CAPITAL, CARRIER, TRANSPORT, MINER, DRONE, REPAIR, UNKNOWN
}
data class TacticalSymbol(val role:TacticalRole,val size:ShipSizeClass?=null){
    companion object{
        val UNKNOWN=TacticalSymbol(TacticalRole.UNKNOWN)
        val PLAYER=TacticalSymbol(TacticalRole.PLAYER,ShipSizeClass.XL)
        val SCOUT=TacticalSymbol(TacticalRole.SCOUT,ShipSizeClass.S)
        val MINER=TacticalSymbol(TacticalRole.MINER,ShipSizeClass.S)
        val REPAIR=TacticalSymbol(TacticalRole.REPAIR,ShipSizeClass.S)
        val FIGHTER=TacticalSymbol(TacticalRole.FIGHTER,ShipSizeClass.S)
        fun ship(faction:Int,index:Int,size:ShipSizeClass,civilian:Boolean=false,mining:Boolean=false,identified:Boolean=true):TacticalSymbol{
            if(!identified)return UNKNOWN
            if(mining)return TacticalSymbol(TacticalRole.MINER,size)
            if(civilian)return TacticalSymbol(TacticalRole.TRANSPORT,size)
            val name=Catalog.factions.getOrNull(faction)?.classes?.getOrNull(index)
            val role=when(name){
                "Дрон"->TacticalRole.DRONE
                "Разведчик"->TacticalRole.SCOUT
                "Истребитель","Штурмовик"->TacticalRole.FIGHTER
                "Перехватчик","Страж"->TacticalRole.INTERCEPTOR
                "Канонерка","Корвет","Фрегат","Эсминец"->TacticalRole.ESCORT
                "Крейсер"->TacticalRole.CRUISER
                "Носитель"->TacticalRole.CARRIER
                "Линкор","Флагман"->TacticalRole.CAPITAL
                else->when(size){ShipSizeClass.S->TacticalRole.FIGHTER;ShipSizeClass.M->TacticalRole.ESCORT;ShipSizeClass.L->TacticalRole.CRUISER;ShipSizeClass.XL->TacticalRole.CAPITAL}
            }
            return TacticalSymbol(role,size)
        }
    }
}
data class TacticalTrack(val id:Int,val position:TrafficPoint,val relation:MapRelation,val symbol:TacticalSymbol,
    val velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0),val yaw:Float=0f,val pitch:Float=0f,val selected:Boolean=false){
    val heading get()=NpcFlight.yaw(velocity,yaw)
    val elevation get()=NpcFlight.pitch(velocity,pitch)
}
object TacticalContacts{
    fun traffic(s:GameState,c:TrafficContact):TacticalTrack{
        val known=s.shipIdentified(c)||s.storyCampaign.owns(c.id)||s.deadCampaign.owns(c.id)
        if(!known)return TacticalTrack(c.id,c.position,MapRelation.UNKNOWN,TacticalSymbol.UNKNOWN)
        val relation=when{ s.hostileToPlayer(c)->MapRelation.HOSTILE;s.alliedToPlayer(c)->MapRelation.ALLIED;else->MapRelation.NEUTRAL }
        return TacticalTrack(c.id,c.position,relation,TacticalSymbol.ship(c.faction,c.modelIndex,c.hull.size,c.civilian,c.mineId!=null),
            c.velocity,c.yaw,c.pitch,s.shipApproach.targetId==c.id)
    }
    fun combat(s:GameState,c:CombatTarget):TacticalTrack{
        val scale=ShipScale.WORLD_METRES.toDouble()
        val p=TrafficPoint(c.x*scale,c.y*scale,c.z*scale)
        if(!ShipRadar.detects(s.targeting.distance(c).toDouble(),s.crewRadarRange))return TacticalTrack(c.id,p,MapRelation.UNKNOWN,TacticalSymbol.UNKNOWN)
        val size=ShipSizeClass.forLength(ShipScale.ship(c.faction,c.shipClass).lengthMeters)
        return TacticalTrack(c.id,p,MapRelation.HOSTILE,TacticalSymbol.ship(c.faction,c.shipClass,size),c.velocity,c.yaw,c.pitch,s.targeting.selected?.id==c.id)
    }
    fun ships(s:GameState):List<TacticalTrack>{
        val result=ArrayList<TacticalTrack>()
        for(c in s.trafficContacts)if(c.hullFraction>0f&&c.phase!=TrafficPhase.SERVICE)result.add(traffic(s,c))
        if(s.battle)for(c in s.targeting.targets)if(c.hp>0)result.add(combat(s,c))
        return result
    }
    fun deck(s:GameState):List<TacticalTrack>{
        val result=ArrayList<TacticalTrack>()
        val p=s.pose;val origin=TrafficPoint(p.x,p.y,p.z)
        val rotation=p.rotation()
        fun add(d:MiningDroneSnapshot,id:Int,symbol:TacticalSymbol,hull:Int=d.hull){
            if(hull<=0)return
            val v=rotation.transform(com.badlogic.gdx.math.Vector3(d.x,d.y,d.z))
            val f=rotation.transform(com.badlogic.gdx.math.Vector3(d.dx,d.dy,d.dz))
            val dir=TrafficPoint(f.x.toDouble(),f.y.toDouble(),f.z.toDouble())
            result.add(TacticalTrack(id,origin+TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble()),MapRelation.ALLIED,symbol,dir))
        }
        for(d in s.mining.snapshots())add(d,2000+d.id,TacticalSymbol.MINER)
        for(d in s.repairDrone.snapshots())add(d.flight,2200+d.flight.id,TacticalSymbol.REPAIR)
        for(d in s.fighters.snapshots())add(d.flight,1000+d.flight.id,TacticalSymbol.FIGHTER,d.hull)
        return result
    }
    fun scanner(s:GameState):List<TacticalTrack>{
        val p=TrafficPoint(s.pose.x,s.pose.y,s.pose.z);val range=s.crewScanRange
        return (ships(s)+deck(s)).filter{it.position.distance(p)<=range}
    }
}
