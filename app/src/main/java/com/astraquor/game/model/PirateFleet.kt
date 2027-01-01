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
        const val TUTORIAL_ID=2_499_999
        fun tutorialCargo()=IntArray(CargoItem.values().size).apply{
            mapOf(CargoItem.IRON_ORE to 40,CargoItem.NICKEL_ORE to 20,CargoItem.STEEL to 16,CargoItem.NICKEL_ALLOY to 8,
                CargoItem.ARMOR_PANEL to 40,CargoItem.FRAME to 2,CargoItem.MOTOR to 3,CargoItem.DRILL to 1,
                CargoItem.CONTROL to 2,CargoItem.CELL to 2,CargoItem.CONTAINER to 2,CargoItem.CHIP to 20).forEach{(item,n)->this[item.ordinal]=n}
        }
        const val GUARD_FIRST_ID=2_500_000
        const val GUARD_COUNT=4
        private const val GUARD_REPLACEMENT_TIME=240.0
    }
    private enum class Phase{APPROACH,DEMAND,ATTACK,LOOT,LEAVE,PATROL}
    private class Ship(val id:Int,val faction:Int,val model:Int,var point:TrafficPoint){
        val health=NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(faction,false,model)))
        val hull=AltairTraffic.hull(AltairTraffic.ship(false,model,faction))
        var velocity=TrafficPoint(0.0,0.0,1.0)
        var yaw=0f;var pitch=0f;var roll=0f
        val goods=IntArray(CargoItem.values().size)
        val mass get()=CargoItem.values().sumOf{it.kg.toLong()*goods[it.ordinal]}
        fun contact(phase:Phase,hostile:Boolean,target:Int?)=TrafficContact(id,if(id==TUTORIAL_ID)"Пират · налётчик" else "Пират · "+(id-FIRST_ID+1),false,model,hull,point,
            NpcFlight.yaw(velocity,yaw),NpcFlight.pitch(velocity,pitch),
            TrafficPhase.TRANSIT,-1,"",when(phase){Phase.APPROACH->"Сближение";Phase.DEMAND->"Вымогательство";Phase.ATTACK->"Налёт";Phase.LOOT->"Сбор добычи";Phase.LEAVE->"Отход";Phase.PATROL->"Поиск добычи"},
            freightKg=mass,loadout=health.fit,hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield,
            velocity=velocity,faction=faction,tacticalTarget=target,missileMask=health.missileMask,pirate=true,pirateHostile=hostile,roll=roll)
    }
    private class Raid(val sector:Int,var target:Int?,val exit:TrafficPoint,val ships:List<Ship>){
        var phase=Phase.APPROACH
        var time=0.0
        var hostile=false
        var loot:Int?=null
        var offer:PirateDemandOffer?=null
    }
    // The hideout has its own permanent garrison; it never consumes a raid slot.
    private enum class GuardPhase{LAUNCH,PATROL,INTERCEPT,RETURN,BERTH,LOST}
    private class Guard(val slot:Int,var ship:Ship){
        var phase=GuardPhase.PATROL
        var elapsed=0.0
        var hostile=false
    }
    private val guards=mutableListOf<Guard>()
    private val baseCentre get()=PirateBase.body.let{TrafficPoint(it.x,it.y,it.z)}
    private val raids=linkedMapOf<Int,Raid>()
    private var serial=0
    private var cooldown=45.0
    private var seed=Random.nextInt()
    private var remoteDt=0.0
    private var playerCooldown=INITIAL_PLAYER_GRACE
    private var galaxyStarted=false
    private var encounterSerial=0
    private var lastPortrait=-1
    private var lastDemandKind=-1
    private val lastDemandAmounts=IntArray(PirateDemandOffer.amountSlots)
    fun reset(){raids.clear();guards.clear();serial=0;cooldown=45.0;seed=Random.nextInt();remoteDt=0.0;playerCooldown=INITIAL_PLAYER_GRACE;galaxyStarted=false;encounterSerial=0;lastPortrait=-1;lastDemandKind=-1;lastDemandAmounts.fill(0)}
    private fun raidFor(id:Int)=raids.values.firstOrNull{r->r.ships.any{it.id==id}}
    private fun guardFor(id:Int)=guards.firstOrNull{it.ship.id==id}
    internal fun isBaseGuard(id:Int)=id in GUARD_FIRST_ID until GUARD_FIRST_ID+GUARD_COUNT
    fun owns(id:Int)=guardFor(id)!=null||raidFor(id)!=null
    fun contacts(system:String):List<TrafficContact>{
        val raiders=raids[GalaxyCatalog.get(system).id]?.let{r->
            r.ships.filter{it.health.alive}.map{it.contact(r.phase,r.hostile&&r.target==null,r.target)}
        }.orEmpty()
        return if(system==PirateBase.SECTOR)raiders+guards.filter{it.ship.health.alive&&it.phase!=GuardPhase.BERTH&&it.phase!=GuardPhase.LOST}.map{g->
            g.ship.contact(Phase.PATROL,g.hostile,null).copy(name="Охрана Корсара · "+(g.slot+1),
                operation=when(g.phase){
                    GuardPhase.LAUNCH->"Вылет из убежища"
                    GuardPhase.PATROL->"Охрана базы"
                    GuardPhase.INTERCEPT->"Перехват"
                    GuardPhase.RETURN->"Возвращение к базе"
                    else->"Обслуживание"
                })
        } else raiders
    }
    fun manifest(id:Int)=(guardFor(id)?.ship?:raidFor(id)?.ships?.firstOrNull{it.id==id})?.goods?.copyOf()
    /** Transfer the actual held cargo once, rather than copying a prize. */
    fun jettisonCargo(id:Int):IntArray? {
        val ship=guardFor(id)?.ship?:raidFor(id)?.ships?.firstOrNull{it.id==id}?:return null
        if(!ship.health.alive)return null
        val cargo=ship.goods.copyOf()
        if(cargo.none{it>0}||cargo.any{it !in 0..StationEconomy.LIMIT})return null
        ship.goods.fill(0)
        return cargo
    }
    fun provoke(id:Int):Boolean{
        guardFor(id)?.let{g->
            if(!g.ship.health.alive||g.phase==GuardPhase.BERTH||g.phase==GuardPhase.LOST)return false
            g.hostile=true;g.phase=GuardPhase.INTERCEPT;g.elapsed=0.0;return true
        }
        val r=raidFor(id)?:return false
        r.target=null;r.hostile=true;r.phase=Phase.ATTACK;r.time=0.0;return true
    }
    // Radiation is not an attack: no change to pirate hostility or orders.
    internal fun drainSolarShield(id:Int,amount:Int):Int{
        guardFor(id)?.let{return it.ship.health.drainShield(amount)}
        return raidFor(id)?.ships?.firstOrNull{it.id==id}?.health?.drainShield(amount)?:0
    }
    fun damage(id:Int,n:Int):Boolean{
        guardFor(id)?.let{g->
            if(g.phase==GuardPhase.BERTH||g.phase==GuardPhase.LOST)return false
            val destroyed=g.ship.health.damage(n)
            if(destroyed){g.phase=GuardPhase.LOST;g.elapsed=0.0;g.hostile=false}
            return destroyed
        }
        val r=raidFor(id)?:return false
        val ship=r.ships.firstOrNull{it.id==id}?:return false
        if(r.target==null&&r.phase!=Phase.LEAVE){r.hostile=true;if(r.phase==Phase.APPROACH||r.phase==Phase.DEMAND||r.phase==Phase.PATROL){r.phase=Phase.ATTACK;r.time=0.0}}
        return ship.health.damage(n)
    }
    fun demand(system:String)=raids[GalaxyCatalog.get(system).id]?.let{it.target==null&&it.phase==Phase.DEMAND&&it.ships.any{ship->ship.health.alive}}==true
    fun demandSpeakerId(system:String):Int? = if(demand(system)) raids[GalaxyCatalog.get(system).id]?.ships?.firstOrNull{it.health.alive}?.id else null
    fun demandSpeakerFaction(system:String):Int? = if(demand(system)) raids[GalaxyCatalog.get(system).id]?.ships?.firstOrNull{it.health.alive}?.faction else null
    fun playerOffer(system:String,available:IntArray,science:Int):PirateDemandOffer?{
        if(!demand(system))return null
        val r=raids[GalaxyCatalog.get(system).id]?:return null
        r.offer?.let{return it}
        val speakers=r.ships.filter{it.health.alive}.map{it.id to it.faction}
        if(speakers.isEmpty())return null
        val offer=PirateDemandOffer.choose(++encounterSerial,speakers,lastPortrait,lastDemandKind,available,science,
            Random(seed xor (encounterSerial*65537+r.sector)),lastDemandAmounts)
        lastPortrait=offer.portraitKey;lastDemandKind=offer.kind.ordinal
        lastDemandAmounts[offer.amountKey]=offer.amount
        r.offer=offer
        return offer
    }
    fun answer(system:String,pay:Boolean,expected:PirateDemandOffer?=null):Boolean{
        if(!demand(system))return false
        val r=raids[GalaxyCatalog.get(system).id]?:return false
        if(expected!=null&&r.offer!=expected)return false
        if(pay&&expected!=null&&expected.item!=null){
            val item=requireNotNull(expected.item)
            val ship=r.ships.firstOrNull{it.id==expected.speakerId&&it.health.alive}?:r.ships.firstOrNull{it.health.alive}?:return false
            if(ship.goods[item.ordinal]>StationEconomy.LIMIT-expected.amount)return false
            ship.goods[item.ordinal]+=expected.amount
        }
        r.phase=if(pay)Phase.LEAVE else Phase.ATTACK;r.hostile=!pay;r.time=0.0;r.offer=null;return true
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
        val oldYaw=NpcFlight.yaw(ship.velocity,ship.yaw)
        val oldPitch=NpcFlight.pitch(ship.velocity,ship.pitch)
        val eased=ship.velocity.length()+(speed-ship.velocity.length())*(1.0-exp(-dt*1.7))
        ship.velocity=NpcFlight.steer(ship.velocity,oldYaw,oldPitch,delta,eased,NpcFlight.turnRate(ship.hull,ship.health.fit),dt)
        ship.yaw=NpcFlight.yaw(ship.velocity,oldYaw);ship.pitch=NpcFlight.pitch(ship.velocity,oldPitch)
        ship.roll=NpcFlight.bank(ship.roll,oldYaw,ship.yaw,ship.pitch,dt)
        ship.point=ship.point+ship.velocity*dt
    }
    private fun guardMouth(slot:Int):TrafficPoint{
        // Three model entrances, with separated waiting lanes for the last pair.
        val angle=when(slot){0->0.0;1->-2.08;2->2.08;else->.18}
        return baseCentre+TrafficPoint(sin(angle),.08,cos(angle)).unit()*(PirateBase.body.radius+1800.0)
    }
    private fun newGuardShip(slot:Int,point:TrafficPoint)=Ship(GUARD_FIRST_ID+slot,slot%4,if(slot==0)2 else 1,point)
    private fun guardOrbit(slot:Int,angle:Double):TrafficPoint{
        val radius=PirateBase.body.radius+5000.0+slot*1300.0
        return baseCentre+TrafficPoint(sin(angle)*radius,900.0*(slot-1.5),cos(angle)*radius)
    }
    private fun ensureGuards(){
        if(guards.isNotEmpty())return
        repeat(GUARD_COUNT){slot->guards.add(Guard(slot,newGuardShip(slot,guardOrbit(slot,slot*PI/2))))}
    }
    private fun guardMove(ship:Ship,destination:TrafficPoint,dt:Double){
        val centre=baseCentre
        val minimum=PirateBase.body.radius+1000.0+ship.hull.length*.5
        val radial=ship.point-centre
        val delta=destination-ship.point
        val fraction=(-radial.dot(delta)/delta.dot(delta).coerceAtLeast(1.0)).coerceIn(0.0,1.0)
        val closest=(radial+delta*fraction).length()
        // Detour around the solid asteroid rather than fly through its core.
        val goal=if(closest<minimum&&destination.distance(centre)>minimum){
            val direction=radial.unit()
            val tangent=TrafficPoint(direction.z,0.0,-direction.x).unit()
            val side=if(tangent.dot(destination-centre)>=0.0)1.0 else -1.0
            centre+(direction*.8+tangent*side*.6).unit()*maxOf(radial.length(),minimum+1800.0)
        }else destination
        move(ship,goal,dt,120.0)
        val next=ship.point-centre
        if(next.length()<minimum){
            ship.point=centre+next.unit()*minimum
            ship.velocity=TrafficPoint(0.0,0.0,0.0)
        }
    }
    private fun tickGuards(dt:Double,player:TrafficPoint?){
        ensureGuards()
        val strength=player?.let{PirateBase.guardStrength((it.distance(baseCentre)-PirateBase.body.radius).coerceAtLeast(0.0))}?:0
        for(g in guards){
            g.elapsed+=dt
            val ship=g.ship
            val responding=g.slot<strength
            fun set(phase:GuardPhase){g.phase=phase;g.elapsed=0.0}
            if(g.phase==GuardPhase.LOST){
                // Stagger replacements; no instant respawn or unlimited swarm.
                if(g.elapsed>=GUARD_REPLACEMENT_TIME+g.slot*60.0&&strength==0){
                    g.ship=newGuardShip(g.slot,guardMouth(g.slot));set(GuardPhase.LAUNCH)
                }
                continue
            }
            if(g.phase==GuardPhase.BERTH){
                if(g.elapsed>=18.0||responding)set(GuardPhase.LAUNCH) else continue
            }
            ship.health.recover(dt)
            g.hostile=responding
            if(responding&&g.phase!=GuardPhase.INTERCEPT)set(GuardPhase.INTERCEPT)
            else if(!responding&&g.phase==GuardPhase.INTERCEPT)set(GuardPhase.RETURN)
            when(g.phase){
                GuardPhase.LAUNCH->{
                    val target=guardOrbit(g.slot,g.slot*PI/2)
                    guardMove(ship,target,dt)
                    if(ship.point.distance(target)<600.0)set(GuardPhase.PATROL)
                }
                GuardPhase.PATROL->{
                    val angle=g.slot*PI/2+g.elapsed*.018
                    guardMove(ship,guardOrbit(g.slot,angle),dt)
                    if(g.elapsed>180.0+g.slot*60.0)set(GuardPhase.RETURN)
                }
                GuardPhase.INTERCEPT->{
                    if(player!=null){
                        val radial=(player-baseCentre).unit()
                        val side=TrafficPoint(radial.z,0.0,-radial.x).unit()
                        val target=player-radial*(2400.0+g.slot*350.0)+side*((g.slot-1.5)*750.0)
                        val safe=baseCentre+(target-baseCentre).unit()*maxOf(target.distance(baseCentre),PirateBase.body.radius+2500.0)
                        guardMove(ship,safe,dt)
                    }
                }
                GuardPhase.RETURN->{
                    val target=guardMouth(g.slot)
                    guardMove(ship,target,dt)
                    if(ship.point.distance(target)<450.0){set(GuardPhase.BERTH);ship.velocity=TrafficPoint(0.0,0.0,0.0)}
                }
                else->Unit
            }
        }
    }
    /** A single weakened raider; its normal combat and cargo persist in the raid save. */
    fun spawnTutorial(system:GalaxySystem,player:TrafficPoint):Boolean{
        if(raids[system.id]!=null)return false
        val approach=TrafficPoint(.85,.4,.3).unit()
        val ship=Ship(TUTORIAL_ID,0,0,player+approach*5700.0)
        val health=ship.health
        val fit=health.fit
        val armorDamage=(health.armor.toLong()*100/(100-fit.armorResistance).coerceIn(1,100)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        health.damage((health.shield.toLong()+armorDamage+health.hull/3).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        for(cell in 0 until 4)health.launchMissile(cell)
        tutorialCargo().copyInto(ship.goods)
        raids[system.id]=Raid(system.id,null,player+approach*45000.0,listOf(ship)).apply{phase=Phase.ATTACK;hostile=true}
        return true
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
        debris:CargoDebris,release:(String,Int)->IntArray?,notify:(String)->Unit)=
        advanceGalaxy(dt,current,player,playerAvailable,traffic,debris,release,false,notify)
    fun advanceGalaxy(dt:Double,current:GalaxySystem,player:TrafficPoint,playerAvailable:Boolean,traffic:(String)->List<TrafficContact>,
        debris:CargoDebris,release:(String,Int)->IntArray?,protectPrologue:Boolean,notify:(String)->Unit){
        if(dt<=0)return
        if(!galaxyStarted){galaxyStarted=true;cooldown=maxOf(cooldown,90.0)}
        cooldown-=dt
        playerCooldown=(playerCooldown-dt).coerceAtLeast(0.0)
        if(cooldown<=0&&raids.size<MAX_GALAXY_RAIDS){
            val random=Random(seed xor (serial*65537))
            val choices=GalaxyCatalog.systems.filter{it.id !in raids&&(!protectPrologue||it.id!=current.id)}
            val playerRaid=!protectPrologue&&playerAvailable&&playerCooldown<=0.0&&current.id !in raids&&random.nextInt(10)==0
            val chosen=if(playerRaid)current else choices.randomOrNull(random)
            if(chosen!=null){
                spawn(chosen,player.takeIf{playerRaid},traffic(chosen.name))
                if(playerRaid&&raids[chosen.id]?.let{it.target==null&&it.phase==Phase.APPROACH}==true)playerCooldown=PLAYER_RAID_INTERVAL
            }
            cooldown=random.nextDouble(100.0,160.0)
        }
        remoteDt+=dt
        val remote=remoteDt>=1.0
        // Use the player's position even during battle: playerAvailable gates
        // ransom raids, not defence of the home base.
        if(current.name==PirateBase.SECTOR)tickGuards(dt,player)
        else if(remote)tickGuards(remoteDt,null)
        for(r in raids.values.toList()){
            val here=r.sector==current.id
            if(!here&&!remote)continue
            val name=GalaxyCatalog.systems[r.sector].name
            val before=r.phase
            tick(r,if(here)dt else remoteDt,player.takeIf{here&&(playerAvailable||(r.target==null&&r.hostile)||r.ships.any{it.id==TUTORIAL_ID})},traffic(name),debris,{release(name,it)},if(here)notify else {_:String->},allowPlayerTarget=here&&playerAvailable&&!protectPrologue&&playerCooldown<=0.0)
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
            r.phase=if(r.target!=null)Phase.LOOT else Phase.PATROL;r.time=0.0;r.offer=null
            if(r.target==null)r.hostile=false
        }
        val lead=live.first()
        fun set(phase:Phase){r.phase=phase;r.time=0.0;if(phase!=Phase.DEMAND)r.offer=null}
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
                        if(r.target==null)notify("Пираты: входящий запрос · требования по каналу связи")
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
                    if(r.time>180.0&&live.none{it.id==TUTORIAL_ID})set(Phase.LEAVE)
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
        val head="2|"+serial+","+cooldown+","+seed+","+playerCooldown+","+(if(galaxyStarted)1 else 0)+","+encounterSerial+","+lastPortrait+","+lastDemandKind+","+lastDemandAmounts.joinToString(";")
        val records=raids.values.joinToString("~"){r->
            val data=listOf(r.sector,r.target?:-1,r.exit.x,r.exit.y,r.exit.z,r.phase.ordinal,r.time,if(r.hostile)1 else 0,r.loot?:-1,r.offer?.encode().orEmpty()).joinToString(",")
            data+"#"+r.ships.joinToString(";"){s->
                listOf(s.id,s.faction,s.model,s.point.x,s.point.y,s.point.z,s.velocity.x,s.velocity.y,s.velocity.z,s.health.encode(),s.goods.joinToString(",")).joinToString(":")
            }
        }
        val guardRecords=guards.joinToString("~"){g->
            val s=g.ship
            listOf(g.slot,g.phase.ordinal,g.elapsed,if(g.hostile)1 else 0,s.point.x,s.point.y,s.point.z,
                s.velocity.x,s.velocity.y,s.velocity.z,s.health.encode()).joinToString(":")
        }
        return head+"|"+records+"|"+guardRecords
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
                encounterSerial=h.getOrNull(5)?.toIntOrNull()?.coerceIn(0,1000000)?:0
                lastPortrait=h.getOrNull(6)?.toIntOrNull()?.takeIf{it in 0..7}?:-1
                lastDemandKind=h.getOrNull(7)?.toIntOrNull()?.takeIf{it in 0..3}?:-1
                h.getOrNull(8)?.split(';')?.forEachIndexed{i,v->if(i in lastDemandAmounts.indices)lastDemandAmounts[i]=v.toIntOrNull()?.coerceAtLeast(0)?:0}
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
                    phase=Phase.values()[f[5].toInt()];time=f[6].toDouble();hostile=f[7]=="1";loot=f[8].toInt().takeIf{it>=0};offer=PirateDemandOffer.restore(f.getOrNull(9))
                }
            }
            // The older v2 raid-only save has no fourth field. Keep its
            // raids and initialize the independent garrison on the next tick.
            if(newer)runCatching{
                val restored=rows.getOrElse(3){""}.split('~').filter{it.isNotEmpty()}.map{row->
                    val a=row.split(':')
                    val slot=a[0].toInt();require(slot in 0 until GUARD_COUNT)
                    val p=TrafficPoint(a[4].toDouble(),a[5].toDouble(),a[6].toDouble())
                    require(p.x.isFinite()&&p.y.isFinite()&&p.z.isFinite())
                    val s=newGuardShip(slot,p)
                    s.velocity=TrafficPoint(a[7].toDouble(),a[8].toDouble(),a[9].toDouble())
                    require(s.velocity.x.isFinite()&&s.velocity.y.isFinite()&&s.velocity.z.isFinite())
                    require(s.health.restore(a[10]))
                    Guard(slot,s).apply{
                        phase=GuardPhase.values()[a[1].toInt()]
                        elapsed=a[2].toDouble().also{require(it.isFinite()&&it>=0.0)}
                        hostile=a[3]=="1"
                    }
                }
                require(restored.isEmpty()||restored.map{it.slot}.sorted()==(0 until GUARD_COUNT).toList())
                guards.addAll(restored.sortedBy{it.slot})
            }.onFailure{guards.clear()}
        }.onFailure{reset()}
    }
}
