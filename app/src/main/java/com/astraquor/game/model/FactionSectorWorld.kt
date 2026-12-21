package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic

/** An independent local fleet. Route clocks and damage persist when leaving
 * the sector. Existing AltairWorld retains its own economy and shipyard. */
class FactionSectorWorld(val sector:String,private val route:SectorTraffic=FactionTraffic.create(sector)){
    private val clocks=route.craft.associate{it.id to 0.0}.toMutableMap()
    private val conditions=route.craft.associate{it.id to NpcMaintenance(requireNotNull(it.loadout))}
    val craft get()=route.craft
    var contacts=sampleAll()
        private set

    private fun decorate(c:TrafficContact,waiting:Boolean=false,velocity:TrafficPoint=TrafficPoint(0.0,0.0,0.0)):TrafficContact{
        val h=conditions.getValue(c.id)
        return c.copy(hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            waiting=waiting,platesNeeded=h.platesNeeded,velocity=velocity)
    }
    private fun sampleAll()=route.craft.filter{conditions.getValue(it.id).alive}.map{
        decorate(route.sample(it.id,clocks.getValue(it.id)))
    }
    private fun berth(c:TrafficContact):Triple<Int,Boolean,Int>?{
        if(c.phase==TrafficPhase.TRANSIT||c.phase==TrafficPhase.MINING)return null
        return c.portLabel.substringAfterLast(' ').toIntOrNull()?.let{Triple(c.station,c.hull.size.internal,it)}
    }
    fun canReserve(port:TrafficPort)=contacts.none{berth(it)==port.key}
    fun damage(id:Int,amount:Int):Boolean{
        val h=conditions[id]?:return false
        if(!h.alive)return false
        val destroyed=h.damage(amount)
        contacts=contacts.mapNotNull{c->if(c.id!=id)c else if(destroyed)null else decorate(c,c.waiting,c.velocity)}
        return destroyed
    }
    fun advance(seconds:Float,externalHulls:List<ShipCollision.Body> = emptyList(),onImpact:((ShipCollision.Hit)->Unit)?=null){
        val dt=if(seconds.isFinite())seconds.coerceIn(0f,.1f) else 0f
        val bodies=contacts.associate{it.id to ShipCollision.traffic(it)}.toMutableMap()
        val result=mutableListOf<TrafficContact>()
        for(c in craft){
            val h=conditions.getValue(c.id)
            if(!h.alive)continue
            h.recover(dt.toDouble())
            val clock=clocks.getValue(c.id)
            val previous=route.sample(c.id,clock)
            val proposed=route.sample(c.id,clock+dt)
            val impact=if(onImpact!=null&&dt>0f&&previous.position!=proposed.position)
                ShipCollision.firstHit(ShipCollision.traffic(previous),ShipCollision.traffic(proposed),
                    externalHulls+bodies.values,dt) else null
            if(impact!=null)onImpact?.invoke(impact)
            if(!h.alive){bodies.remove(c.id);continue}
            val p=if(impact==null){
                clocks[c.id]=(clock+dt)%route.cycleSeconds(c.id)
                proposed
            }else previous
            val velocity=if(dt>0f)(p.position-previous.position)*(1.0/dt) else TrafficPoint(0.0,0.0,0.0)
            val contact=decorate(p,impact!=null,velocity)
            bodies[c.id]=ShipCollision.traffic(contact)
            result.add(contact)
        }
        // A later vessel may have hit an earlier one during this same tick.
        contacts=result.filter{conditions.getValue(it.id).alive}.map{decorate(it,it.waiting,it.velocity)}
    }
    fun encode()=craft.joinToString(";"){c->
        "${c.id}:${clocks.getValue(c.id)}:${conditions.getValue(c.id).encode()}"
    }
    fun restore(value:String):Boolean{
        val records=value.split(';')
        if(records.size!=craft.size)return false
        val updated=mutableMapOf<Int,Double>()
        val health=mutableMapOf<Int,NpcMaintenance>()
        for(record in records){
            val p=record.split(':',limit=3)
            if(p.size!=3)return false
            val id=p[0].toIntOrNull()?:return false
            val c=craft.firstOrNull{it.id==id}?:return false
            val time=p[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0&&it<route.cycleSeconds(id)}?:return false
            if(id in updated)return false
            val h=NpcMaintenance(requireNotNull(c.loadout))
            if(!h.restore(p[2]))return false
            updated[id]=time;health[id]=h
        }
        clocks.putAll(updated)
        // Copy validated snapshots into the persistent condition objects.
        for((id,h) in health)conditions.getValue(id).restore(h.encode())
        contacts=sampleAll()
        return true
    }
}
