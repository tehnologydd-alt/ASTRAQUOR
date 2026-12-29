package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import kotlin.math.*
import kotlin.random.Random

/** Independent mixed-origin raiders. Hull origin is not a diplomatic faction. */
internal class PirateFleet{
    companion object{
        const val FIRST_ID=2_000_000;const val RANSOM=6000
        const val MAX_GALAXY_RAIDS=3
        const val PLAYER_RAID_INTERVAL=480.0
        private const val INITIAL_PLAYER_GRACE=120.0
    }
    private enum class Phase{APPROACH,DEMAND,ATTACK,LOOT,LEAVE,PATROL}
    private class Ship(val id:Int,val faction:Int,val model:Int,var point:TrafficPoint){
        val health=NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(faction,false,model)))
        val hull=AltairTraffic.hull(AltairTraffic.ship(false,model,faction))
        var velocity=TrafficPoint(0.0,0.0,1.0)
        val goods=IntArray(CargoItem.values().size)
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*goods[it.ordinal]}
        fun contact(phase:Phase,hostile:Boolean,target:Int?)=TrafficContact(id,"Пират · "+(id-FIRST_ID+1),false,model,hull,point,
            (atan2(velocity.x,velocity.z)*180/PI).toFloat(),(atan2(velocity.y,hypot(velocity.x,velocity.z))*180/PI).toFloat(),
            TrafficPhase.TRANSIT,-1,"",when(phase){Phase.APPROACH->"Сближение";Phase.DEMAND->"Вымогательство";Phase.ATTACK->"Налёт";Phase.LOOT->"Сбор добычи";Phase.LEAVE->"Отход";Phase.PATROL->"Поиск добычи"},
            freightKg=mass,loadout=health.fit,hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield,
            velocity=velocity,faction=faction,tacticalTarget=target,missileMask=health.missileMask,pirate=true,pirateHostile=hostile)
    }
    private class Raid(val sector:Int,var target:Int?,val exit:TrafficPoint,val ships:List<Ship>){
        var phase=Phase.APPROACH
        var time=0.0
        var hostile=false
        var loot:Int?=null
    }
    private val raids=linkedMapOf<Int,Raid>()
    private var serial=0
    private var cooldown=45.0
    private var seed=Random.nextInt()
    private var remoteDt=0.0
    private var playerCooldown=INITIAL_PLAYER_GRACE
    private var galaxyStarted=false
    fun reset(){raids.clear();serial=0;cooldown=45.0;seed=Random.nextInt();remoteDt=0.0;playerCooldown=INITIAL_PLAYER_GRACE;galaxyStarted=false}
    private fun raidFor(id:Int)=raids.values.firstOrNull{r->r.ships.any{it.id==id}}
    fun owns(id:Int)=raidFor(id)!=null
    fun contacts(system:String)=raids[GalaxyCatalog.get(system).id]?.let{r->
        r.ships.filter{it.health.alive}.map{it.contact(r.phase,r.hostile&&r.target==null,r.target)}
    }.orEmpty()
    fun manifest(id:Int)=raidFor(id)?.ships?.firstOrNull{it.id==id}?.goods?.copyOf()
    fun provoke(id:Int):Boolean{
        val r=raidFor(id)?:return false
        r.target=null;r.hostile=true;r.phase=Phase.ATTACK;r.time=0.0;return true
    }
    fun damage(id:Int,n:Int):Boolean{
        val r=raidFor(id)?:return false
        val ship=r.ships.firstOrNull{it.id==id}?:return false
        if(r.target==null&&r.phase!=Phase.LEAVE){r.hostile=true;if(r.phase==Phase.APPROACH||r.phase==Phase.DEMAND||r.phase==Phase.PATROL){r.phase=Phase.ATTACK;r.time=0.0}}
        return ship.health.damage(n)
    }
    fun demand(system:String)=raids[GalaxyCatalog.get(system).id]?.let{it.target==null&&it.phase==Phase.DEMAND&&it.ships.any{ship->ship.health.alive}}==true
    fun answer(system:String,pay:Boolean):Boolean{
        if(!demand(system))return false
        val r=raids[GalaxyCatalog.get(system).id]?:return false
        r.phase=if(pay)Phase.LEAVE else Phase.ATTACK;r.hostile=!pay;r.time=0.0;return true
    }
    fun hostile(a:TrafficContact,b:TrafficContact):Boolean{
        val r=raidFor(if(a.pirate)a.id else if(b.pirate)b.id else return false)?:return false
        return r.phase==Phase.ATTACK&&r.target!=null&&
            (a.pirate&&b.id==r.target||b.pirate&&a.id==r.target)
    }
    fun combatSector()=raids.values.filter{it.phase==Phase.ATTACK&&it.target!=null}.map{GalaxyCatalog.systems[it.sector].name}.toSet()
    private fun move(ship:Ship,to:TrafficPoint,dt:Double,stop:Double=0.0){
        val delta=to-ship.point
        val speed=minOf(ship.health.fit.cruiseSpeed.toDouble().coerceIn(180.0,1100.0),(delta.length()-stop).coerceAtLeast(0.0)*1.7)
        val desired=delta.unit()*speed
        ship.velocity=ship.velocity.lerp(desired,(dt*1.7).coerceIn(0.0,1.0))
        ship.point=ship.point+ship.velocity*dt
    }
    private fun spawn(system:GalaxySystem,player:TrafficPoint?,traffic:List<TrafficContact>,legacy:Boolean=false){
        val pirateSector=system.initialOwner==GalaxyOwner.PIRATE
        val victims=traffic.filter{it.civilian&&it.freightKg>0&&it.phase==TrafficPhase.TRANSIT&&
            (player==null||it.position.distance(player)<30_000)}
        val random=Random(seed xor (serial*65537+system.id))
        val victim=if(player==null||serial%2==0) {
            if(legacy&&player!=null)victims.minByOrNull{it.position.distance(player)} else victims.randomOrNull(random)
        } else null
        val centre=victim?.position?:player?:TrafficPoint(0.0,0.0,0.0)
        val angle=random.nextDouble(0.0,2*PI)
        val approach=TrafficPoint(cos(angle),.13,sin(angle)).unit()
        val origin=centre+approach*18_000.0
        val exit=centre+approach*45_000.0
        val ships=List(if(pirateSector)3 else 2){i->
            val id=FIRST_ID+serial*4+i
            Ship(id,(serial+i)%4,if(i==0)2 else 1,origin+TrafficPoint(-approach.z,0.0,approach.x)*((i-1)*850.0))
        }
        serial++
        raids[system.id]=Raid(system.id,victim?.id,exit,ships).apply{
            if(victim==null&&player==null)phase=Phase.PATROL
        }
    }
    // Single-sector entry point retained for deterministic gameplay tests.
    fun advance(dt:Double,system:GalaxySystem,player:TrafficPoint,playerAvailable:Boolean,traffic:List<TrafficContact>,
        debris:CargoDebris,release:(Int)->IntArray?,notify:(String)->Unit){
        if(dt<=0)return
        if(raids.isEmpty()){
            cooldown-=dt
            if(cooldown>0||!playerAvailable)return
            spawn(system,player,traffic,true)
        }
        raids[system.id]?.let{tick(it,dt,if(playerAvailable)player else null,traffic,debris,release,notify)}
    }
    fun advanceGalaxy(dt:Double,current:GalaxySystem,player:TrafficPoint,playerAvailable:Boolean,traffic:(String)->List<TrafficContact>,
        debris:CargoDebris,release:(String,Int)->IntArray?,notify:(String)->Unit){
        if(dt<=0)return
        if(!galaxyStarted){galaxyStarted=true;cooldown=maxOf(cooldown,90.0)}
        cooldown-=dt
        playerCooldown=(playerCooldown-dt).coerceAtLeast(0.0)
        if(cooldown<=0&&raids.size<MAX_GALAXY_RAIDS){
            val random=Random(seed xor (serial*65537))
            val choices=GalaxyCatalog.systems.filter{it.id !in raids}
            val playerRaid=playerAvailable&&playerCooldown<=0.0&&current.id !in raids&&random.nextInt(10)==0
            val chosen=if(playerRaid)current else choices.randomOrNull(random)
            if(chosen!=null){
                spawn(chosen,player.takeIf{playerRaid},traffic(chosen.name))
                if(playerRaid&&raids[chosen.id]?.let{it.target==null&&it.phase==Phase.APPROACH}==true)playerCooldown=PLAYER_RAID_INTERVAL
            }
            cooldown=random.nextDouble(100.0,160.0)
        }
        remoteDt+=dt
        val remote=remoteDt>=1.0
        for(r in raids.values.toList()){
            val here=r.sector==current.id
            if(!here&&!remote)continue
            val name=GalaxyCatalog.systems[r.sector].name
            val before=r.phase
            tick(r,if(here)dt else remoteDt,player.takeIf{here&&playerAvailable},traffic(name),debris,{release(name,it)},if(here)notify else {_:String->},allowPlayerTarget=here&&playerAvailable&&playerCooldown<=0.0)
            if(here&&before==Phase.PATROL&&r.phase==Phase.APPROACH&&r.target==null)playerCooldown=PLAYER_RAID_INTERVAL
        }
        if(remote)remoteDt=0.0
    }
    private fun tick(r:Raid,dt:Double,player:TrafficPoint?,traffic:List<TrafficContact>,debris:CargoDebris,release:(Int)->IntArray?,notify:(String)->Unit,allowPlayerTarget:Boolean=true){
        val live=r.ships.filter{it.health.alive}
        if(live.isEmpty()){raids.remove(r.sector);if(raids.isEmpty())cooldown=if(galaxyStarted)maxOf(cooldown,100.0) else 45.0;return}
        r.time+=dt;live.forEach{it.health.recover(dt)}
        val victim=traffic.firstOrNull{it.id==r.target&&it.hullFraction>0f}
        val target=if(r.target==null)player else victim?.position
        if(target==null&&r.phase in listOf(Phase.APPROACH,Phase.DEMAND,Phase.ATTACK)){
            r.phase=if(r.target!=null)Phase.LOOT else Phase.PATROL;r.time=0.0
            if(r.target==null)r.hostile=false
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
            Phase.PATROL->{
                val next=traffic.filter{it.civilian&&it.freightKg>0&&it.phase==TrafficPhase.TRANSIT&&it.position.distance(lead.point)<40_000}.minByOrNull{it.position.distance(lead.point)}
                if(next!=null){r.target=next.id;set(Phase.APPROACH)}
                else if(allowPlayerTarget&&player!=null&&player.distance(lead.point)<25_000){r.target=null;set(Phase.APPROACH)}
                else if(r.time>120.0)set(Phase.LEAVE)
                else{
                    val angle=r.time*.018+r.sector
                    val route=r.exit*0.35+TrafficPoint(cos(angle)*12_000.0,0.0,sin(angle)*12_000.0)
                    live.forEachIndexed{i,ship->move(ship,route+TrafficPoint(i*600.0,0.0,0.0),dt)}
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
                if(r.time>130.0||live.all{it.point.distance(r.exit)<1000.0}){raids.remove(r.sector);if(raids.isEmpty())cooldown=if(galaxyStarted)maxOf(cooldown,100.0) else 45.0}
            }
        }
    }
    fun encode():String{
        val head="2|"+serial+","+cooldown+","+seed+","+playerCooldown+","+(if(galaxyStarted)1 else 0)
        return head+"|"+raids.values.joinToString("~"){r->
            val data=listOf(r.sector,r.target?:-1,r.exit.x,r.exit.y,r.exit.z,r.phase.ordinal,r.time,if(r.hostile)1 else 0,r.loot?:-1).joinToString(",")
            data+"#"+r.ships.joinToString(";"){s->
                listOf(s.id,s.faction,s.model,s.point.x,s.point.y,s.point.z,s.velocity.x,s.velocity.y,s.velocity.z,s.health.encode(),s.goods.joinToString(",")).joinToString(":")
            }
        }
    }
    fun restore(value:String?){
        reset();if(value.isNullOrEmpty())return
        runCatching{
            val rows=value.split('|')
            val newer=rows[0]=="2"
            val h=rows[if(newer)1 else 0].split(',')
            serial=h[0].toInt().coerceIn(0,100000);cooldown=h[1].toDouble().coerceIn(0.0,300.0)
            if(newer){
                seed=h[2].toInt()
                playerCooldown=h.getOrNull(3)?.toDoubleOrNull()?.takeIf{it.isFinite()}?.coerceIn(0.0,PLAYER_RAID_INTERVAL)?:INITIAL_PLAYER_GRACE
                galaxyStarted=h.getOrNull(4)=="1"
            }
            val records=if(newer)rows.getOrElse(2){""}.split('~').filter{it.isNotEmpty()}.map{it.split('#')}
                else if(rows.size==3)listOf(listOf(rows[1],rows[2])) else emptyList()
            for(record in records.take(6)){
                val f=record[0].split(',')
                val ships=record[1].split(';').map{row->
                    val a=row.split(':')
                    Ship(a[0].toInt(),a[1].toInt(),a[2].toInt(),TrafficPoint(a[3].toDouble(),a[4].toDouble(),a[5].toDouble())).apply{
                        velocity=TrafficPoint(a[6].toDouble(),a[7].toDouble(),a[8].toDouble())
                        require(health.restore(a[9]));requireNotNull(CargoItem.restoreLots(a[10])).copyInto(goods)
                    }
                }
                val sector=f[0].toInt();require(sector in GalaxyCatalog.systems.indices)
                raids[sector]=Raid(sector,f[1].toInt().takeIf{it>=0},TrafficPoint(f[2].toDouble(),f[3].toDouble(),f[4].toDouble()),ships).apply{
                    phase=Phase.values()[f[5].toInt()];time=f[6].toDouble();hostile=f[7]=="1";loot=f[8].toInt().takeIf{it>=0}
                }
            }
        }.onFailure{reset()}
    }
}
