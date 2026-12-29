package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import kotlin.math.*

/** Independent mixed-origin raiders. Hull origin is not a diplomatic faction. */
internal class PirateFleet{
    companion object{const val FIRST_ID=2_000_000;const val RANSOM=6000}
    private enum class Phase{APPROACH,DEMAND,ATTACK,LOOT,LEAVE}
    private class Ship(val id:Int,val faction:Int,val model:Int,var point:TrafficPoint){
        val health=NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(faction,false,model)))
        val hull=AltairTraffic.hull(AltairTraffic.ship(false,model,faction))
        var velocity=TrafficPoint(0.0,0.0,1.0)
        val goods=IntArray(CargoItem.values().size)
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*goods[it.ordinal]}
        fun contact(phase:Phase,hostile:Boolean,target:Int?)=TrafficContact(id,"Пират · "+(id-FIRST_ID+1),false,model,hull,point,
            (atan2(velocity.x,velocity.z)*180/PI).toFloat(),(atan2(velocity.y,hypot(velocity.x,velocity.z))*180/PI).toFloat(),
            TrafficPhase.TRANSIT,-1,"",when(phase){Phase.APPROACH->"Сближение";Phase.DEMAND->"Вымогательство";Phase.ATTACK->"Налёт";Phase.LOOT->"Сбор добычи";Phase.LEAVE->"Отход"},
            freightKg=mass,loadout=health.fit,hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield,
            velocity=velocity,faction=faction,tacticalTarget=target,missileMask=health.missileMask,pirate=true,pirateHostile=hostile)
    }
    private class Raid(val sector:Int,var target:Int?,val exit:TrafficPoint,val ships:List<Ship>){
        var phase=Phase.APPROACH
        var time=0.0
        var hostile=false
        var loot:Int?=null
    }
    private var raid:Raid?=null
    private var serial=0
    private var cooldown=45.0
    fun reset(){raid=null;serial=0;cooldown=45.0}
    fun owns(id:Int)=raid?.ships?.any{it.id==id}==true
    fun contacts(system:String)=raid?.takeIf{GalaxyCatalog.get(system).id==it.sector}?.let{r->
        r.ships.filter{it.health.alive}.map{it.contact(r.phase,r.hostile&&r.target==null,r.target)}
    }.orEmpty()
    fun manifest(id:Int)=raid?.ships?.firstOrNull{it.id==id}?.goods?.copyOf()
    fun provoke(id:Int):Boolean{
        val r=raid?:return false
        if(!owns(id))return false
        r.target=null;r.hostile=true;r.phase=Phase.ATTACK;r.time=0.0;return true
    }
    fun damage(id:Int,n:Int):Boolean{
        val r=raid?:return false
        val ship=r.ships.firstOrNull{it.id==id}?:return false
        if(r.target==null){r.hostile=true;if(r.phase==Phase.APPROACH||r.phase==Phase.DEMAND){r.phase=Phase.ATTACK;r.time=0.0}}
        return ship.health.damage(n)
    }
    fun demand(system:String)=raid?.let{it.sector==GalaxyCatalog.get(system).id&&it.target==null&&it.phase==Phase.DEMAND&&it.ships.any{ship->ship.health.alive}}==true
    fun answer(system:String,pay:Boolean):Boolean{
        if(!demand(system))return false
        val r=raid?:return false
        r.phase=if(pay)Phase.LEAVE else Phase.ATTACK;r.hostile=!pay;r.time=0.0;return true
    }
    fun hostile(a:TrafficContact,b:TrafficContact):Boolean{
        val r=raid?:return false
        return r.phase==Phase.ATTACK&&r.target!=null&&
            (a.pirate&&b.id==r.target||b.pirate&&a.id==r.target)
    }
    fun combatSector()=raid?.takeIf{it.phase==Phase.ATTACK&&it.target!=null}?.let{setOf(GalaxyCatalog.systems[it.sector].name)}?:emptySet()
    private fun move(ship:Ship,to:TrafficPoint,dt:Double,stop:Double=0.0){
        val delta=to-ship.point
        val speed=minOf(ship.health.fit.cruiseSpeed.toDouble().coerceIn(180.0,1100.0),(delta.length()-stop).coerceAtLeast(0.0)*1.7)
        val desired=delta.unit()*speed
        ship.velocity=ship.velocity.lerp(desired,(dt*1.7).coerceIn(0.0,1.0))
        ship.point=ship.point+ship.velocity*dt
    }
    fun advance(dt:Double,system:GalaxySystem,player:TrafficPoint,playerAvailable:Boolean,traffic:List<TrafficContact>,
        debris:CargoDebris,release:(Int)->IntArray?,notify:(String)->Unit){
        if(dt<=0)return
        if(raid==null){
            cooldown-=dt
            if(cooldown>0||!playerAvailable)return
            val pirateSector=system.initialOwner==GalaxyOwner.PIRATE
            val victims=traffic.filter{it.civilian&&it.freightKg>0&&it.phase==TrafficPhase.TRANSIT&&it.position.distance(player)<30_000}
            val victim=if(serial%2==0)victims.minByOrNull{it.position.distance(player)} else null
            val centre=victim?.position?:player
            val angle=(serial*2.399963+system.id*.4)
            val approach=TrafficPoint(cos(angle),.13,sin(angle)).unit()
            val origin=centre+approach*18_000.0
            val exit=centre+approach*45_000.0
            val ships=List(if(pirateSector)3 else 2){i->
                val id=FIRST_ID+serial*4+i
                Ship(id,(serial+i)%4,if(i==0)2 else 1,origin+TrafficPoint(-approach.z,0.0,approach.x)*((i-1)*850.0))
            }
            serial++;raid=Raid(system.id,victim?.id,exit,ships)
        }
        val r=raid?:return
        val live=r.ships.filter{it.health.alive}
        if(live.isEmpty()){raid=null;cooldown=120.0;return}
        val here=r.sector==system.id
        // Leaving the sector does not teleport or freeze the band: they fly out.
        if(!here&&r.phase!=Phase.LEAVE){r.phase=Phase.LEAVE;r.time=0.0;r.hostile=false}
        r.time+=dt;live.forEach{it.health.recover(dt)}
        val victim=if(here)traffic.firstOrNull{it.id==r.target&&it.hullFraction>0f} else null
        val target=if(r.target==null&&here&&playerAvailable)player else victim?.position
        if(target==null&&r.phase in listOf(Phase.APPROACH,Phase.DEMAND,Phase.ATTACK)){
            r.phase=if(r.target!=null&&here)Phase.LOOT else Phase.LEAVE;r.time=0.0
        }
        val lead=live.first()
        fun set(phase:Phase){r.phase=phase;r.time=0.0}
        when(r.phase){
            Phase.APPROACH,Phase.DEMAND,Phase.ATTACK->{
                if(target!=null){
                    for((i,ship) in live.withIndex()){
                        val radial=(ship.point-target).unit()
                        val side=TrafficPoint(-radial.z,0.0,radial.x)
                        move(ship,target+radial*2500.0+side*((i-1)*650.0),dt)
                    }
                    val near=lead.point.distance(target)<5700.0
                    if(r.phase==Phase.APPROACH&&near){
                        set(Phase.DEMAND)
                        if(r.target==null)notify("Пираты: требование выкупа · "+RANSOM+" кр.")
                    }else if(r.phase==Phase.DEMAND&&r.target!=null&&r.time>=5.0){
                        val accepts=victim!=null&&(victim.defenseFraction<.8f||(victim.combatRating?.level?:0)<(lead.health.fit.combatRating.level+10))
                        val goods=if(accepts&&victim!=null)release(victim.id) else null
                        val id=goods?.let{debris.add(r.sector,target,it)}
                        if(id!=null){r.loot=id;set(Phase.LOOT);notify("Пираты: транспорт сбросил груз")}
                        else set(Phase.ATTACK)
                    }else if(r.phase==Phase.DEMAND&&r.target==null&&r.time>=45.0){r.hostile=true;set(Phase.ATTACK)}
                    else if(r.phase==Phase.ATTACK&&r.target!=null&&victim!=null&&victim.defenseFraction<.4f){
                        val goods=release(victim.id);val id=goods?.let{debris.add(r.sector,target,it)}
                        if(id!=null){r.loot=id;set(Phase.LOOT)}
                    }
                    if(r.time>180.0)set(Phase.LEAVE)
                }
            }
            Phase.LOOT->{
                val contacts=debris.contacts(r.sector)
                val cargo=contacts.firstOrNull{it.id==r.loot}?:contacts.filter{it.position.distance(lead.point)<9000}.minByOrNull{it.position.distance(lead.point)}
                if(cargo==null||r.time>55.0)set(Phase.LEAVE)
                else{
                    for(ship in live){
                        move(ship,cargo.position,dt,80.0)
                        debris.collect(cargo.id,r.sector,ship.point){item,n->
                            val accepted=minOf(n,((50_000L-ship.mass).coerceAtLeast(0L)/item.kg).toInt())
                            ship.goods[item.ordinal]+=accepted;accepted
                        }
                    }
                    if(live.all{it.mass>=49_000L})set(Phase.LEAVE)
                }
            }
            Phase.LEAVE->{
                live.forEach{move(it,r.exit,dt)}
                if(r.time>130.0||live.all{it.point.distance(r.exit)<1000.0}){raid=null;cooldown=if(system.initialOwner==GalaxyOwner.PIRATE)75.0 else 180.0}
            }
        }
    }
    fun encode():String{
        val r=raid
        val head=serial.toString()+","+cooldown
        if(r==null)return head
        val data=listOf(r.sector,r.target?:-1,r.exit.x,r.exit.y,r.exit.z,r.phase.ordinal,r.time,if(r.hostile)1 else 0,r.loot?:-1).joinToString(",")
        return head+"|"+data+"|"+r.ships.joinToString(";"){s->
            listOf(s.id,s.faction,s.model,s.point.x,s.point.y,s.point.z,s.velocity.x,s.velocity.y,s.velocity.z,s.health.encode(),s.goods.joinToString(",")).joinToString(":")
        }
    }
    fun restore(value:String?){
        reset();if(value.isNullOrEmpty())return
        runCatching{
            val rows=value.split('|');val h=rows[0].split(',')
            serial=h[0].toInt().coerceIn(0,100000);cooldown=h[1].toDouble().coerceIn(0.0,300.0)
            if(rows.size==3){
                val f=rows[1].split(',')
                val ships=rows[2].split(';').map{row->
                    val a=row.split(':')
                    Ship(a[0].toInt(),a[1].toInt(),a[2].toInt(),TrafficPoint(a[3].toDouble(),a[4].toDouble(),a[5].toDouble())).apply{
                        velocity=TrafficPoint(a[6].toDouble(),a[7].toDouble(),a[8].toDouble())
                        require(health.restore(a[9]));requireNotNull(CargoItem.restoreLots(a[10])).copyInto(goods)
                    }
                }
                raid=Raid(f[0].toInt(),f[1].toInt().takeIf{it>=0},TrafficPoint(f[2].toDouble(),f[3].toDouble(),f[4].toDouble()),ships).apply{
                    phase=Phase.values()[f[5].toInt()];time=f[6].toDouble();hostile=f[7]=="1";loot=f[8].toInt().takeIf{it>=0}
                }
            }
        }.onFailure{reset()}
    }
}
