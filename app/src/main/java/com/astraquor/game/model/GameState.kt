package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.PlayerDockGeometry
import com.astraquor.game.render.StationPortLayout
import kotlin.math.abs
import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.ShipScale

class GameState {
    val survey=SectorSurvey()
    val crew=CrewProgress()
    val prologue=PrologueProgress()
    val factionIntel=FactionIntel()
    val pirateFactionKnown get()=factionIntel.pirateKnown||prologue.pirateSalvaged||prologue.pirateLootId!=null
    val technology=TechnologyLab()
    var credits = 1248000
    var speed = 0
    val maxHull get()=24800*(100+crew.bonus(CrewSkill.HULL))/100
    val hullDamage=HullDamage()
    var hp = 24800
    var armor = ArmorPlate.BASIC.capacity
    var armorPlate=ArmorPlate.BASIC
        private set
    val armorStock=IntArray(ArmorPlate.values().size)
    val maxArmor get()=armorCapacityFor(armorPlate)
    fun armorCapacityFor(type:ArmorPlate)=type.capacity*(100+upgrades[2].coerceIn(0,10)*5)/100
    fun armorResistanceFor(type:ArmorPlate)=(type.resistance+crew.bonus(CrewSkill.ARMOR_RESISTANCE)).coerceAtMost(99)
    fun restoreArmorPlate(type:ArmorPlate){armorPlate=type;installed[2]=type!=ArmorPlate.BASIC}
    fun buyArmor(type:ArmorPlate):Boolean{
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.ARMOR,type.ordinal))||type==ArmorPlate.BASIC||credits<type.price||armorStock[type.ordinal]>=999)return false
        credits-=type.price;armorStock[type.ordinal]++;log("Куплена броня: "+type.label);return true
    }
    fun sellArmor(type:ArmorPlate):Boolean{
        if(type==ArmorPlate.BASIC||armorStock[type.ordinal]<=0)return false
        armorStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipArmor(type:ArmorPlate):Boolean{
        if(battle||type==armorPlate||armorStock[type.ordinal]<=0)return false
        if(armorStock[armorPlate.ordinal]>=999)return false
        armorStock[armorPlate.ordinal]++
        armorStock[type.ordinal]--
        restoreArmorPlate(type);armor=armor.coerceAtMost(maxArmor)
        log("Броня: "+type.label);return true
    }
    fun upgradeArmor():Boolean=upgradeModule(2,false)
    /** Resistance protects the armor layer only. Excess damage reaches the hull. */
    fun absorbArmor(damage:Int):Int{
        val incoming=damage.coerceAtLeast(0)
        if(armor<=0||incoming==0)return incoming
        val wear=100-armorResistanceFor(armorPlate)
        val absorbed=minOf(incoming.toLong(),armor.toLong()*100/wear).toInt()
        armor-=(absorbed.toLong()*wear/100+if(absorbed.toLong()*wear%100==0L)0 else 1).toInt()
        return incoming-absorbed
    }
    /** A projectile has already passed the shield. Only real structural loss
     * produces persistent burn marks; never alter existing damage balance. */
    fun applyHullImpact(damage:Int,direction:Vector3):HullDamage.Spot?{
        if(damage<=0||hp<=0)return null
        reconcileHullDamage()
        val before=hp+armor
        hp=(hp-absorbArmor(damage)).coerceAtLeast(0)
        return hullDamage.record(direction,before-hp-armor,turretSlots)
    }
    fun reconcileHullDamage(){hullDamage.reconcile((maxHull-hp).coerceAtLeast(0)+(maxArmor-armor).coerceAtLeast(0))}
    var shield = ShieldGenerator.BASIC.capacity
    var shieldGenerator=ShieldGenerator.BASIC
        private set
    val shieldStock=IntArray(ShieldGenerator.values().size)
    val recovery=ShipRecovery()
    val maxShield get()=shieldCapacityFor(shieldGenerator)
    val shieldRecoveryRate get()=shieldRecoveryFor(shieldGenerator)
    fun shieldCapacityFor(type:ShieldGenerator)=type.capacity*(100+crew.bonus(CrewSkill.SHIELD))/100
    fun shieldRecoveryFor(type:ShieldGenerator)=type.recovery*(100+upgrades[3].coerceIn(0,10)*10)/100*(100+crew.bonus(CrewSkill.SHIELD_RECOVERY))/100
    fun restoreShieldGenerator(type:ShieldGenerator){shieldGenerator=type;installed[3]=type!=ShieldGenerator.BASIC}
    fun buyShield(type:ShieldGenerator):Boolean{
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.SHIELD,type.ordinal))||type==ShieldGenerator.BASIC||credits<type.price||shieldStock[type.ordinal]>=999)return false
        credits-=type.price;shieldStock[type.ordinal]++;log("Куплен генератор: "+type.label);return true
    }
    fun sellShield(type:ShieldGenerator):Boolean{
        if(type==ShieldGenerator.BASIC||shieldStock[type.ordinal]<=0)return false
        shieldStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipShield(type:ShieldGenerator):Boolean{
        if(battle||type==shieldGenerator||shieldStock[type.ordinal]<=0)return false
        if(shieldStock[shieldGenerator.ordinal]>=999)return false
        shieldStock[shieldGenerator.ordinal]++
        shieldStock[type.ordinal]--
        restoreShieldGenerator(type)
        shield=shield.coerceAtMost(maxShield);recovery.reset();log("Генератор щита: "+type.label);return true
    }
    fun upgradeShield():Boolean=upgradeModule(3,false)
    fun advanceRecovery(dt:Float){recovery.advance(this,dt)}
    var energy = ReactorType.BASIC.capacity
    var reactor=ReactorType.BASIC
        private set
    val reactorStock=IntArray(ReactorType.values().size)
    var energyPriority=EnergyPriority.BALANCED
    val maxEnergy get()=reactor.capacity
    val energyRecoveryRate get()=reactor.generation*(100+upgrades[4].coerceIn(0,10)*10)/100*(100+crew.bonus(CrewSkill.REACTOR_EFFICIENCY))/100
    fun restoreReactor(type:ReactorType){reactor=type;installed[4]=type!=ReactorType.BASIC}
    fun buyReactor(type:ReactorType):Boolean{
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.REACTOR,type.ordinal))||type==ReactorType.BASIC||credits<type.price||reactorStock[type.ordinal]>=999)return false
        credits-=type.price;reactorStock[type.ordinal]++;log("Куплен реактор: "+type.label);return true
    }
    fun sellReactor(type:ReactorType):Boolean{
        if(type==ReactorType.BASIC||reactorStock[type.ordinal]<=0)return false
        reactorStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipReactor(type:ReactorType):Boolean{
        if(battle||type==reactor||reactorStock[type.ordinal]<=0)return false
        if(reactorStock[reactor.ordinal]>=999)return false
        reactorStock[reactor.ordinal]++
        reactorStock[type.ordinal]--
        restoreReactor(type);energy=energy.coerceAtMost(maxEnergy)
        log("Реактор: "+type.label);return true
    }
    fun upgradeReactor():Boolean=upgradeModule(4,false)
    val engineDemand get()=if(hp<=0)0f else (engine.energyDraw*kotlin.math.abs(motion.thrust)/100f*(if((manualCruise||autopilot.cruising||planetRoute.cruising||retreatCruising))CruiseDrive.ENERGY_MULTIPLIER else 1f)+
        3f*maxOf(kotlin.math.abs(motion.yawInput),kotlin.math.abs(motion.pitchInput),kotlin.math.abs(motion.rollInput)).coerceIn(0f,1f))*(1f-crew.bonus(CrewSkill.ENGINE_EFFICIENCY)/100f)
    fun priorityReserve(priority:EnergyPriority):Int{
        val needed=when(priority){
            EnergyPriority.SHIELDS->shield<maxShield
            EnergyPriority.WEAPONS->battle||radarEnemyNearby()
            EnergyPriority.ENGINES->engineDemand>0f
            else->false
        }
        return if(needed)maxEnergy/4 else 0
    }
    val currentEnergyReserve get()=priorityReserve(energyPriority)
    private fun protectedEnergy(forSystem:EnergyPriority):Int{
        if(energyPriority==EnergyPriority.BALANCED||energyPriority==forSystem)return 0
        return currentEnergyReserve
    }
    fun availableEnergy(system:EnergyPriority)=(energy-protectedEnergy(system)).coerceAtLeast(0)
    val weaponEnergy get()=availableEnergy(EnergyPriority.WEAPONS)
    val enginePower get()=if(engineDemand<=0f)1f else
        (availableEnergy(EnergyPriority.ENGINES)/(maxEnergy*.08f)).coerceIn(.20f,1f)
    fun poweredFlightProfile():FlightProfile{
        val p=flightProfile;val f=enginePower
        return p.copy(forward=p.forward*f,reverse=p.reverse*f,acceleration=p.acceleration*f,
            yaw=p.yaw*f,pitch=p.pitch*f,roll=p.roll*f,angularAcceleration=p.angularAcceleration*f)
    }
    var sector = Catalog.sectors.first()
        set(value){
            if(field==value)return
            // Apply hidden replenishment before the new system is rendered.
            survey.enterSector(field)
            galaxyEconomy.observed(field,survey.activeSeconds)
            galaxyEconomy.catchUp(value,survey.activeSeconds,::advanceUnobservedEconomy)
            survey.enterSector(value)
            docking.reset();declinedDockOffers.clear();declaredThreats.clear();cargoDemands.clear()
            field=value
        }
    val galaxyOwnership=GalaxyOwnership()
    val diplomacy=FactionDiplomacy()
    val playerDiplomacy=PlayerDiplomacy()
    val factionContracts=PlayerContracts()
    val missionTracking=MissionTracking()
    var dynamicContracts=ContractLedger()
        private set
    fun restoreDynamicContracts(encoded:String?){
        dynamicContracts=ContractLedger()
        if(encoded!=null)dynamicContracts.restore(encoded)
    }
    fun generalMissionProgress(index:Int)=when(index){0->kills;1->if(scanned)1 else 0;2->mined;else->0}
    /** Shared eligibility for the command centre, HUD and saved selection. */
    fun activeMissionTrackingKeys():Set<String> = buildSet {
        if(!homeCampaign.completed)add(MissionTracking.campaign(0))
        if((storyCampaign.discovered||storyCampaign.nodeId!="start")&&storyCampaign.missionResult.isEmpty())add(MissionTracking.campaign(1))
        if(convoyCampaign.result.isEmpty()&&campaignVisible(2))add(MissionTracking.campaign(2))
        if(!earthCampaignCompleted&&campaignVisible(3))add(MissionTracking.campaign(3))
        if(campaignVisible(4)&&!campaignCompleted(4))add(MissionTracking.campaign(4))
        if(campaignVisible(5)&&!campaignCompleted(5))add(MissionTracking.campaign(5))
        if(campaignVisible(6)&&!campaignCompleted(6))add(MissionTracking.campaign(6))
        for(c in FactionContract.values())if(factionContracts.phase(c)==ContractPhase.ACTIVE)add(MissionTracking.faction(c))
        for(c in dynamicContracts.all())if(c.status==DynamicContracts.Status.ACCEPTED)add(MissionTracking.dynamic(c.id))
        for(i in MissionTracking.generalTargets.indices)if(!claimed[i]&&generalMissionProgress(i)<MissionTracking.generalTargets[i])add(MissionTracking.general(i))
    }
    fun trackedMissionKeys()=missionTracking.retain(activeMissionTrackingKeys())
    fun toggleMissionTracking(key:String):Boolean{
        val active=activeMissionTrackingKeys()
        missionTracking.retain(active)
        return missionTracking.toggle(key,active)
    }
    val cargoDebris=CargoDebris()
    val wreckField=WreckField()
    private val pirates=PirateFleet()
    fun encodePirates()=pirates.encode()
    fun restorePirates(value:String?)=pirates.restore(value)
    val pirateDemand get()=pirates.demand(sector)
    val pirateOffer get()=pirates.playerOffer(sector,cargo,technology.data)
    val pirateSpeakerFaction get()=pirateOffer?.faction
    val pirateSpeakerId get()=pirateOffer?.speakerId
    val pirateRansom get()=pirateOffer?.takeIf{it.kind==PirateDemandOffer.Kind.CREDITS}?.amount?:0
    fun canPayPirates(offer:PirateDemandOffer):Boolean=pirateOffer==offer&&when(offer.kind){
        PirateDemandOffer.Kind.CREDITS->credits>=offer.amount
        PirateDemandOffer.Kind.INTEL->technology.data>=offer.amount
        else->offer.item?.let{cargo[it.ordinal]>=offer.amount}==true
    }
    fun answerPirates(pay:Boolean,expected:PirateDemandOffer?=pirateOffer):Boolean{
        val offer=expected?:return false
        if(pirateOffer!=offer||pay&&!canPayPirates(offer))return false
        if(!pirates.answer(sector,pay,offer))return false
        if(pay)when(offer.kind){
            PirateDemandOffer.Kind.CREDITS->credits-=offer.amount
            PirateDemandOffer.Kind.INTEL->check(technology.spendData(offer.amount))
            else->check(cargoHold.remove(requireNotNull(offer.item),offer.amount))
        }
        log(if(pay)"Пираты: требование выполнено · "+offer.requested+" · отход" else "Пираты: требование отклонено · угроза")
        return true
    }
    private val declaredThreats=mutableSetOf<Int>()
    private val cargoDemands=mutableSetOf<Int>()
    fun encodeShipDisputes()=declaredThreats.sorted().joinToString(",")+"|"+cargoDemands.sorted().joinToString(",")
    fun restoreShipDisputes(value:String?){
        declaredThreats.clear();cargoDemands.clear()
        val f=value?.split('|')?:return
        if(f.size!=2)return
        f[0].split(',').mapNotNull{it.toIntOrNull()}.filter{it>=0}.forEach{declaredThreats.add(it)}
        f[1].split(',').mapNotNull{it.toIntOrNull()}.filter{it>=0}.forEach{cargoDemands.add(it)}
    }
    private fun actualManifest(name:String,id:Int,release:Boolean=false):IntArray?=when{
        pirates.owns(id)->if(release)null else pirates.manifest(id)
        interstellar.owns(id)->if(release)interstellar.jettisonCargo(id) else interstellar.cargoManifest(id)
        alliedMining.owns(id)->if(release)alliedMining.jettisonCargo(id) else alliedMining.cargoManifest(id)
        name=="Альтаир-7"->if(release)altairWorld.jettisonCargo(id) else altairWorld.cargoManifest(id)
        else->factionWorlds[name]?.let{if(release)it.jettisonCargo(id) else it.cargoManifest(id)}
    }
    private fun playerPoint()=TrafficPoint(pose.x,pose.y,pose.z)
    fun visibleWrecks()=wreckField.nearby(currentSystem.id,playerPoint(),crewScanRange)
    fun canResearchWreck(id:Int):Boolean{
        val w=wreckField.find(currentSystem.id,id)?:return false
        return cargoTeleportReady&&!w.researched&&w.position.distance(playerPoint())<=WreckField.RESEARCH_RANGE&&energy>=scanCost
    }
    fun researchWreck(id:Int):Boolean{
        if(!canResearchWreck(id))return false
        var salvageId:Int?=null
        val ok=wreckField.research(currentSystem.id,id,playerPoint()){w->
            // Place the recovered components in a real container. Collection is a separate action.
            salvageId=cargoDebris.add(w.sector,w.position,wreckField.salvage(w))
            salvageId!=null
        }
        if(ok){
            salvageId?.let{wreckField.linkSalvage(currentSystem.id,id,it)}
            energy-=scanCost
            crew.award(CrewMember.SOREN,30L)
            log("Исследованы обломки · компоненты готовы к телепортации")
            soundEvent?.invoke("interface/scanner_complete.ogg")
        }
        return ok
    }
    fun visibleDebris()=cargoDebris.nearby(currentSystem.id,playerPoint(),crewRadarRange)
    fun debrisInTeleportRange()=cargoDebris.nearby(currentSystem.id,playerPoint(),CargoDebris.PLAYER_PICKUP_RANGE)
    val cargoTeleportReady get()=hp>0&&!battle&&!docking.locked&&!wormhole.active&&kotlin.math.abs(pose.speed)<=100
    fun canCollectDebris(id:Int)=cargoTeleportReady&&debrisInTeleportRange().any{it.id==id&&it.lots.any{(item,n)->n>0&&cargoHold.freeUnits(item)>0}}
    private val cargoTeleportFx=mutableListOf<CargoDebris.Teleport>()
    val cargoTeleports get()=if(cargoTeleportFx.isEmpty())emptyList() else cargoTeleportFx.filter{it.sector==currentSystem.id}
    private fun advanceCargoTeleports(dt:Float){
        if(cargoTeleportFx.isEmpty())return
        val sectorId=currentSystem.id
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f) else 0f
        for(i in cargoTeleportFx.lastIndex downTo 0){
            val fx=cargoTeleportFx[i];val age=fx.age+step
            if(fx.sector!=sectorId||age>=CargoDebris.Teleport.DURATION)cargoTeleportFx.removeAt(i)
            else cargoTeleportFx[i]=fx.copy(age=age)
        }
    }
    /** Null selection means every crate in range, nearest first. Capacity is
     * checked for each actual item; any unaccepted goods stay in space. */
    fun collectDebrisBatch(selection:Set<Int>?=null):CargoDebris.CollectionResult{
        if(!cargoTeleportReady)return CargoDebris.CollectionResult(0,0)
        val origin=playerPoint();val sectorId=currentSystem.id
        var crates=0;var total=0
        for(c in debrisInTeleportRange()){
            if(selection!=null&&c.id !in selection)continue
            val count=cargoDebris.collect(c.id,sectorId,origin,CargoDebris.PLAYER_PICKUP_RANGE){item,n->
                val accepted=minOf(n,cargoHold.freeUnits(item))
                val contract=dynamicContracts.all().firstOrNull{it.status==DynamicContracts.Status.ACCEPTED&&it.kind==DynamicContracts.Kind.SALVAGE&&it.salvageContainer==c.id}
                if(contract!=null){
                    val amount=minOf(accepted,(contract.freight?.quantity?:0)-contract.reserved)
                    if(item==contract.freight?.item&&amount>0&&dynamicContracts.reserve(contract.id,amount))amount else 0
                }else if(accepted>0&&cargoHold.add(item,accepted))accepted else 0
            }
            if(count<=0)continue
            if(prologue.pirateLootCollected(c.id))awardTechnologyData("P0",3)
            if(count==c.lots.values.sum())wreckField.removeCollected(sectorId,c.id)
            crates++;total+=count
            if(cargoTeleportFx.size>=128)cargoTeleportFx.removeAt(0)
            cargoTeleportFx.add(CargoDebris.Teleport(c.id,sectorId,c.position))
        }
        if(total>0){refreshProductionPlan();log("Телепортация груза · "+crates+" конт. · "+total+" ед.");soundEvent?.invoke("interface/menu_open.ogg")}
        return CargoDebris.CollectionResult(crates,total)
    }
    fun collectDebris(id:Int)=collectDebrisBatch(setOf(id)).units
    private val territoryNavigation=TerritoryNavigation(diplomacy){galaxyOwnership.owner(it.name)}
    val currentSystem get()=BinaryOrbit.at(GalaxyCatalog.get(sector),survey.activeSeconds)
    val jumpRange get()=homeCampaign.jumpRange
    fun jumpDistanceTo(destination:String)=GalaxyCatalog.jumpDistance(sector,destination)
    fun inJumpRange(destination:String)=jumpDistanceTo(destination) in 1..jumpRange
    fun canJumpTo(destination:String)=!wormhole.active&&!battle&&hp>0&&!docking.locked&&prologue.navigationUnlocked&&
        (!prologue.active||destination in prologue.visibleSystems(sector))&&inJumpRange(destination)
    var altairWorld=AltairWorld()
        private set
    private val factionWorlds=mutableMapOf<String,FactionSectorWorld>()
    // Do not instantiate scores of off-screen fleets when opening a save.
    private val pendingFactionTraffic=mutableMapOf<String,String>()
    private fun factionWorld(name:String=sector):FactionSectorWorld?=
        if(FactionTraffic.faction(name)!=null)factionWorlds.getOrPut(name){
            FactionSectorWorld(name,deposits=survey.all(name)).also{world->pendingFactionTraffic.remove(name)?.let{world.restore(it)}}
        } else null
    fun encodeFactionTraffic(name:String)=factionWorlds[name]?.encode()?:pendingFactionTraffic[name]
    fun restoreFactionTraffic(name:String,value:String){
        if(FactionTraffic.faction(name)!=null){
            factionWorlds.remove(name)
            pendingFactionTraffic[name]=value
        }
    }
    private fun marketFor(name:String):StationEconomy?=
        (if(name=="Альтаир-7")altairWorld.market else factionWorld(name)?.market)?.also{m->
            GalaxyCatalog.find(name)?.let{production.applyTargets(it.id,m)}
        }
    private fun knownMarket(name:String):StationEconomy?=
        (if(name=="Альтаир-7")altairWorld.market else factionWorlds[name]?.market)?.also{m->
            GalaxyCatalog.find(name)?.let{production.applyTargets(it.id,m)}
        }
    val localStationMarket:StationEconomy? get()=marketFor(sector)
    private fun localTraffic(name:String=sector):List<TrafficContact> =
        if(name=="Альтаир-7")altairWorld.contacts else factionWorld(name)?.contacts.orEmpty()
    private val scriptedFighters=NpcFighterSorties()
    private fun rawScriptedContacts(name:String)=storyCampaign.contacts(name)+convoyCampaign.contacts(name)+huntCampaign.contacts(name)
    val trafficContacts:List<TrafficContact> get()=contractBattleContacts()+rescueContacts()+localTraffic()+interstellar.contacts(sector)+militaryPatrols.contacts(sector)+alliedMining.contacts(sector)+scriptedFighters.contacts(rawScriptedContacts(sector))+deadCampaign.contacts(sector)+falseWarCampaign.contacts(sector)+pirates.contacts(sector)
    private fun battleContactId(c:DynamicContracts.Contract,enemy:Boolean,index:Int)=
        1_000_000_000+((c.id%20_000_000L)*20).toInt()+(if(enemy)10 else 0)+index
    private fun localBattleContracts()=dynamicContracts.all().filter{
        it.status==DynamicContracts.Status.ACCEPTED&&it.battleState!=null&&
            (if(it.kind==DynamicContracts.Kind.ESCORT&&!it.battleState.departed)it.originSystem else it.destinationSystem)==currentSystem.id
    }
    private fun contractBattleDestination(c:DynamicContracts.Contract):TrafficPoint? =
        currentSystem.stations.indices.flatMap{stationPorts(it)}.firstOrNull()?.approach
    private fun contractBattleOrigin(c:DynamicContracts.Contract)=TrafficPoint(16000.0+(c.id%13)*1200.0,2500.0,12000.0)
    private fun contractBattleAnchor(c:DynamicContracts.Contract):TrafficPoint{
        val origin=contractBattleOrigin(c)
        val destination=contractBattleDestination(c)?:return origin
        if(c.kind==DynamicContracts.Kind.DEFENCE)return destination+TrafficPoint(0.0,0.0,8000.0)
        val distance=origin.distance(destination)
        return if(distance<1.0)destination else origin+(destination-origin).unit()*minOf(distance,c.battleState!!.travelMetres.toDouble())
    }
    private fun contractAmbushActive(c:DynamicContracts.Contract):Boolean{
        val state=c.battleState?:return false
        if(state.ambushAt==0||state.departed)return true
        val destination=contractBattleDestination(c)?:return false
        return state.travelMetres>=contractBattleOrigin(c).distance(destination)*state.ambushAt/100.0
    }
    private var contractBattleClock=0.0
    private fun advanceContractBattles(dt:Double){
        contractBattleClock+=dt
        if(contractBattleClock<1.0)return
        val elapsed=contractBattleClock;contractBattleClock=0.0
        for(c in localBattleContracts()){
            val state=c.battleState!!
            if(c.kind!=DynamicContracts.Kind.ESCORT||(contractAmbushActive(c)&&state.enemyHull.any{it>0}))continue
            val destination=contractBattleDestination(c)?:continue
            val anchor=contractBattleAnchor(c)
            if(anchor.distance(playerPoint())>12000.0)continue
            val distance=contractBattleOrigin(c).distance(destination)
            val travel=(state.travelMetres+(elapsed*300.0).toInt()).coerceAtMost(kotlin.math.ceil(distance).toInt())
            dynamicContracts.updateBattle(c.id,state.copy(travelMetres=travel))
            if(travel>=distance||anchor.distance(destination)<=300.0){
                if(c.originSystem!=c.destinationSystem&&!state.departed){
                    dynamicContracts.updateBattle(c.id,state.copy(travelMetres=0,departed=true))
                    log("Контракт · конвой перешёл в систему "+GalaxyCatalog.systems[c.destinationSystem].name)
                }else{dynamicContracts.finish(c.id,true);storyCampaign.unread=true;log("Контракт · конвой прибыл к станции")}
            }
        }
    }
    private val contractFits=mutableMapOf<Int,NpcLoadout>()
    private fun contractEnemy(id:Int)=id in 1_000_000_000 until 1_400_000_000&&id%20>=10
    private fun contractBattleContacts():List<TrafficContact> = localBattleContracts().flatMap{c->
        val state=c.battleState!!
        val faction=when(c.faction){GalaxyOwner.VEKTAR->0;GalaxyOwner.SIRAN->1;GalaxyOwner.TARGON->2;GalaxyOwner.ELIOR->3;else->0}
        val anchor=contractBattleAnchor(c)
        listOf(false,true).flatMap{enemy->
            val hulls=if(enemy)state.enemyHull else state.civilianHull
            hulls.mapIndexedNotNull{i,hull->
                if(hull<=0||(enemy&&!contractAmbushActive(c)))null else TrafficContact(battleContactId(c,enemy,i),
                    if(enemy)"Пиратский рейдер" else "Транспорт конвоя "+(i+1),!enemy,0,
                    TrafficHull(60,30.0,18.0),anchor+TrafficPoint(i*650.0,0.0,if(enemy)3500.0 else 0.0),
                    0f,0f,TrafficPhase.TRANSIT,-1,"",if(enemy)"Нападение" else "Сопровождение",
                    loadout=contractFits.getOrPut(battleContactId(c,enemy,i)){NpcShipyard.commission(battleContactId(c,enemy,i),FleetHullKey(faction,!enemy,0))},faction=faction,hullFraction=hull/1000f,velocity=if(!enemy&&c.kind==DynamicContracts.Kind.ESCORT&&(!contractAmbushActive(c)||state.enemyHull.none{it>0}))contractBattleDestination(c)?.let{(it-anchor).unit()*300.0}?:NpcFlight.ZERO else NpcFlight.ZERO).withTravelHeading()
            }
        }
    }
    fun battleContractLocal(id:Long)=localBattleContracts().any{it.id==id}
    fun routeToBattleContract(id:Long):Boolean{
        val c=localBattleContracts().firstOrNull{it.id==id}?:return false
        val state=c.battleState!!
        val enemy=state.civilianHull.none{it>0}
        val hulls=if(enemy)state.enemyHull else state.civilianHull
        val index=hulls.indexOfFirst{it>0}
        return index>=0&&startShipRoute(battleContactId(c,enemy,index))
    }
    private fun damageContractBattle(id:Int,amount:Int):Boolean?{
        for(c in localBattleContracts()){
            val state=c.battleState!!
            for(enemy in listOf(false,true)){
                val hulls=if(enemy)state.enemyHull else state.civilianHull
                val index=hulls.indices.firstOrNull{battleContactId(c,enemy,it)==id}?:continue
                if(hulls[index]<=0)return false
                val next=ContractBattle.hit(state,enemy,index,amount)
                dynamicContracts.updateBattle(c.id,next)
                val destroyed=(if(enemy)next.enemyHull else next.civilianHull)[index]==0
                if(next.civilianHull.isNotEmpty()&&next.civilianHull.all{it==0})dynamicContracts.finish(c.id,false)
                else if(next.enemyHull.all{it==0}){
                    val wave=ContractBattle.nextWave(c,next)
                    if(wave!=null)dynamicContracts.updateBattle(c.id,wave)
                    else if(c.kind==DynamicContracts.Kind.DEFENCE||c.kind==DynamicContracts.Kind.HUNT){dynamicContracts.finish(c.id,true);storyCampaign.unread=true;log("Контракт · противники уничтожены")}
                }
                return destroyed
            }
        }
        return null
    }
    private fun rescueId(c:DynamicContracts.Contract)=1_500_000_000+(c.id%400_000_000L).toInt()
    private fun rescueOrigin(c:DynamicContracts.Contract)=TrafficPoint(12000.0+(c.id%17)*900.0,2000.0,8000.0+(c.id%11)*700.0)
    private fun rescueDirection(c:DynamicContracts.Contract)=rescueOrigin(c).let{TrafficPoint(it.x,4000.0,it.z).unit()}
    private fun rescuePosition(c:DynamicContracts.Contract)=rescueOrigin(c)+rescueDirection(c)*c.rescueTravelMetres
    private fun rescueContacts():List<TrafficContact> = dynamicContracts.all().filter{
        it.kind==DynamicContracts.Kind.RESCUE&&it.destinationSystem==currentSystem.id&&
        (it.status==DynamicContracts.Status.ACCEPTED||it.status==DynamicContracts.Status.COMPLETED&&it.rescueRepair==1000&&
            (it.rescueTravelMetres<160_000.0||rescuePosition(it).distance(playerPoint())<40_000.0))
    }.map{c->
        val faction=when(c.faction){GalaxyOwner.VEKTAR->0;GalaxyOwner.SIRAN->1;GalaxyOwner.TARGON->2;GalaxyOwner.ELIOR->3;else->0}
        val repaired=c.status==DynamicContracts.Status.COMPLETED
        val velocity=if(repaired&&c.rescueTravelMetres in 0.1..159999.9)rescueDirection(c)*rescueSpeed(c) else NpcFlight.ZERO
        TrafficContact(rescueId(c),if(repaired)"Транспорт" else "Повреждённый транспорт",true,0,TrafficHull(60,30.0,18.0),
            rescuePosition(c),NpcFlight.yaw(rescueDirection(c),0f),NpcFlight.pitch(rescueDirection(c),0f),TrafficPhase.TRANSIT,-1,"",if(repaired)"Возвращение в строй" else "Сигнал бедствия",
            faction=faction,hullFraction=.3f+.7f*c.rescueRepair/1000f,velocity=velocity).withTravelHeading()
    }
    private fun rescueSpeed(c:DynamicContracts.Contract)=minOf(260.0,kotlin.math.sqrt(2.0*18.0*c.rescueTravelMetres.coerceAtLeast(1.0)))
    private fun advanceRescueShips(dt:Double){
        if(dt<=0.0)return
        for(c in dynamicContracts.all())if(c.kind==DynamicContracts.Kind.RESCUE&&c.status==DynamicContracts.Status.COMPLETED&&
            c.rescueRepair==1000&&c.destinationSystem==currentSystem.id&&c.rescueTravelMetres<160_000.0&&
            (!repairDrone.active||c.rescueTravelMetres>0.0)){
            dynamicContracts.advanceRescue(c.id,rescueSpeed(c)*dt)
        }
    }
    fun routeToRescue(id:Long):Boolean{
        val c=dynamicContracts.all().firstOrNull{it.id==id&&it.kind==DynamicContracts.Kind.RESCUE&&it.status==DynamicContracts.Status.ACCEPTED&&it.destinationSystem==currentSystem.id}?:return false
        return startShipRoute(rescueId(c))
    }
    fun launchRescueRepair(id:Long):Boolean{
        val c=dynamicContracts.all().firstOrNull{it.id==id&&it.kind==DynamicContracts.Kind.RESCUE&&it.status==DynamicContracts.Status.ACCEPTED}?:return false
        if(battle||hp<=0||docking.locked||wormhole.active||pose.speed!=0||repairDrone.active)return false
        val contact=rescueContacts().firstOrNull{it.id==rescueId(c)}?:return false
        if(contact.distance(pose)>3000.0)return false
        return repairDrone.startExternal(this,object:RepairDrone.ExternalTarget{
            override fun position():com.badlogic.gdx.math.Vector3?{
                val target=rescueContacts().firstOrNull{it.id==rescueId(c)}?:return null
                return pose.rotation().conjugate().transform(com.badlogic.gdx.math.Vector3((target.position.x-pose.x).toFloat(),(target.position.y-pose.y).toFloat(),(target.position.z-pose.z).toFloat()))
            }
            override fun needsRepair()=dynamicContracts.all().any{it.id==id&&it.status==DynamicContracts.Status.ACCEPTED}
            override fun repair(points:Int):Int{
                val amount=dynamicContracts.repairRescue(id,points)
                if(!needsRepair()){storyCampaign.unread=true;log("Спасательная операция · ремонт завершён")}
                return amount
            }
        })
    }
    fun damageTraffic(id:Int,amount:Int):Boolean=damageTrafficAt(sector,id,amount)
    fun damagePlayerTraffic(id:Int,amount:Int):Boolean{
        val victim=trafficContacts.firstOrNull{it.id==id}
        if(victim!=null&&shipIdentified(victim))factionIntel.observeShip(victim.faction,victim.civilian,victim.modelIndex,victim.pirate)
        val destroyed=damageTraffic(id,amount)
        // Hunt contracts complete only when their own encounter fleet is defeated.
        if(destroyed&&victim?.pirate==true)territoryFaction?.let{faction->
            reputationNotice(faction,playerDiplomacy.antiPiracy(faction),"Уничтожение пирата в секторе")
            if(faction==0)recordFactionContract(FactionContract.VEKTAR,1)
        }
        if(destroyed&&victim!=null&&!victim.pirate&&!scriptedContact(id)&&victim.faction in 0..3)
            reputationNotice(victim.faction,playerDiplomacy.change(victim.faction,-10),"Уничтожение корабля")
        return destroyed
    }
    private fun damageTrafficAt(name:String,id:Int,amount:Int):Boolean{
        val victim=if(name==sector)trafficContacts.firstOrNull{it.id==id} else (knownWarContacts(name)+interstellar.contacts(name)+alliedMining.contacts(name)+pirates.contacts(name)).firstOrNull{it.id==id}
        val manifest=if(victim!=null&&victim.freightKg>0L&&!scriptedContact(id))actualManifest(name,id) else null
        val destroyed=damageTrafficInternal(name,id,amount)
        if(destroyed&&victim!=null){
            val firstRaid=name==sector&&sector==PrologueProgress.START_SECTOR&&prologue.acceptsFirstPirate&&victim.pirate&&victim.pirateHostile
            val salvage=manifest?.let{goods->if(id==PirateFleet.TUTORIAL_ID)goods.copyOf() else IntArray(goods.size){i->goods[i]/2+goods[i]%2}}?:IntArray(CargoItem.values().size)
            if(firstRaid){val starter=PirateFleet.tutorialCargo();salvage.indices.forEach{i->salvage[i]=maxOf(salvage[i],starter[i])}}
            val steel=CargoItem.STEEL.ordinal
            salvage[steel]=(salvage[steel]+maxOf(1,(victim.hull.length/60).toInt())).coerceAtMost(StationEconomy.LIMIT)
            val salvageId=cargoDebris.add(GalaxyCatalog.get(name).id,victim.position,salvage)
            if(firstRaid)prologue.pirateDefeated(salvageId)
            wreckField.ship(GalaxyCatalog.get(name).id,victim.name,victim.position,victim.hull.length.toFloat(),victim.faction,victim.yaw.toFloat(),victim.pitch.toFloat())
            if(name==sector){declaredThreats.remove(id);cargoDemands.remove(id)}
        }
        if(name==sector&&destroyed&&victim!=null)emitShipExplosion(victim.position.x,victim.position.y,victim.position.z,victim.hull.length.toFloat(),victim.yaw.toFloat(),victim.pitch.toFloat(),energyBurst=victim.hull.size==ShipSizeClass.L||victim.hull.size==ShipSizeClass.XL,traffic=victim)
        return destroyed
    }
    private fun damageTrafficInternal(name:String,id:Int,amount:Int):Boolean{
        if(name==sector)damageContractBattle(id,amount)?.let{return it}
        if(pirates.owns(id))return pirates.damage(id,amount)
        if(id==950000||deadCampaign.owns(id))return false
        if(huntCampaign.owns(id))return if(name==sector)huntCampaign.damage(id,amount) else false
        if(convoyCampaign.owns(id))return if(name==convoyCampaign.sector)convoyCampaign.damage(id,amount) else false
        if(storyCampaign.owns(id))return if(name==storyCampaign.encounterSector)storyCampaign.damage(id,amount) else false
        val charter=interstellar.owns(id)
        val patrol=militaryPatrols.owns(id)
        val visitingMiner=alliedMining.owns(id)
        val destroyed=if(visitingMiner)alliedMining.damage(id,amount)
            else if(patrol)militaryPatrols.damage(id,amount)
            else if(charter)interstellar.damage(id,amount)
            else if(name=="Альтаир-7")altairWorld.damage(id,amount)
            else factionWorld(name)?.damage(id,amount)==true
        if(destroyed){
            val home=if(visitingMiner)(id-AlliedMining.FIRST_ID)/2 else if(patrol)id-MilitaryPatrols.FIRST_ID else if(charter)id-InterstellarLogistics.FIRST_ID else GalaxyCatalog.get(name).id
            knownLosses(home).firstOrNull{it.slot==id}?.let{production.report(it)}
        }
        return destroyed
    }
    private fun localPortFree(name:String,port:TrafficPort):Boolean{
        if(name==sector&&docking.port?.key==port.key)return false
        return if(name=="Альтаир-7")altairWorld.canReserve(port) else factionWorld(name)?.canReserve(port)==true
    }
    fun canReserveTrafficPort(port:TrafficPort)=port.key !in reservedTrafficPorts(sector)&&
        (if(sector=="Альтаир-7")altairWorld.canReserve(port) else factionWorld()?.canReserve(port)==true)
    private val galaxyEconomy=GalaxyEconomyClock()
    private val interstellar:InterstellarLogistics=InterstellarLogistics(::knownMarket,::synchronizedMarket,::charterPortFree,territoryNavigation)
    private val militaryPatrols:MilitaryPatrols=MilitaryPatrols(::synchronizedMarket,::militaryPortFree,territoryNavigation,::knownWarContacts)
    private val alliedMining:AlliedMining=AlliedMining(territoryNavigation,::knownMarket,::synchronizedMarket,
        {survey.all(it)},::localMineIds,::miningPortFree,::factionTreasury,interstellar::purchaseMinedOre)
    private fun localMineIds(name:String)=localTraffic(name).mapNotNull{it.mineId}.toSet()
    private val diplomaticDirector=DiplomacyDirector(diplomacy,{outcome->
        val treaty=interstellar.negotiatePeace(outcome)
        val pair=Catalog.factions[treaty.a].name+" / "+Catalog.factions[treaty.b].name
        val result=if(treaty.winner<0)"Ничья, без выплат" else
            "Победитель: "+Catalog.factions[treaty.winner].name+" · Компенсация: "+treaty.promisedCash+" cr + ресурсы на "+treaty.goodsValue+" cr"
        log("Мирный договор: "+pair+" — "+result)
    },interstellar::peaceActive)
    private val shipExplosionFx=mutableListOf<ShipExplosion>()
    private var shipExplosionSector=""
    private var shipExplosionId=0
    var shipExplosionAudio:((ShipExplosion)->Unit)?=null
    val shipExplosions get()=if(shipExplosionSector==sector)shipExplosionFx.toList() else emptyList()
    private fun emitShipExplosion(x:Double,y:Double,z:Double,length:Float,yaw:Float,pitch:Float,energyBurst:Boolean=false,traffic:TrafficContact?=null,combatTarget:CombatTarget?=null,player:Boolean=false){
        if(shipExplosionSector!=sector){shipExplosionFx.clear();shipExplosionSector=sector}
        if(shipExplosionFx.size>=32)shipExplosionFx.removeAt(0)
        val fx=ShipExplosion(++shipExplosionId,x,y,z,length.coerceAtLeast(5f),yaw,pitch,energyBurst=energyBurst,traffic=traffic,combat=combatTarget,player=player)
        shipExplosionFx.add(fx);if(!fx.energyBurst)shipExplosionAudio?.invoke(fx)
    }
    fun emitPlayerExplosion(){emitShipExplosion(pose.x,pose.y,pose.z,com.astraquor.game.render.ArkonM7.LENGTH.toFloat(),pose.heading.toFloat(),pose.pitch.toFloat(),energyBurst=true,player=true)}
    internal fun emitFighterExplosion(local:Vector3,length:Float){
        val v=pose.rotation().transform(local.cpy())
        emitShipExplosion(pose.x+v.x,pose.y+v.y,pose.z+v.z,length,0f,0f)
    }
    private fun advanceShipExplosions(dt:Float){
        if(shipExplosionSector!=sector){shipExplosionFx.clear();shipExplosionSector=sector;return}
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f) else 0f
        for(i in shipExplosionFx.lastIndex downTo 0){
            val fx=shipExplosionFx[i];val age=fx.age+step
            if(fx.crossesBurst(age))shipExplosionAudio?.invoke(fx)
            if(age>=fx.duration)shipExplosionFx.removeAt(i) else shipExplosionFx[i]=fx.copy(age=age)
        }
    }
    private val missileExplosionFx=mutableListOf<MissileExplosion>()
    private var missileExplosionSector=""
    var missileExplosionAudio: ((MissileExplosion)->Unit)?=null
    val missileExplosions get()=if(missileExplosionSector==sector)missileExplosionFx.toList() else emptyList()
    private fun missileSelfDestruct(name:String,fx:MissileExplosion){
        if(name!=sector)return // Background battles never play audio or draw in another system.
        if(missileExplosionSector!=sector){missileExplosionFx.clear();missileExplosionSector=sector}
        if(missileExplosionFx.size>=64)missileExplosionFx.removeAt(0)
        missileExplosionFx.add(fx)
        missileExplosionAudio?.invoke(fx)
    }
    internal fun fighterMissileSelfDestruct(id:Int,local:com.badlogic.gdx.math.Vector3){
        val offset=pose.rotation().transform(local.cpy())
        val world=com.badlogic.gdx.math.Vector3(
            com.astraquor.game.render.ShipScale.fromMetres(pose.x+offset.x),
            com.astraquor.game.render.ShipScale.fromMetres(pose.y+offset.y),
            com.astraquor.game.render.ShipScale.fromMetres(pose.z+offset.z))
        missileSelfDestruct(sector,MissileExplosion.at(-3000000-id,MissileType.LIGHT,world))
    }
    internal fun advanceMissileExplosions(dt:Float){
        if(missileExplosionSector!=sector){missileExplosionFx.clear();missileExplosionSector=sector;return}
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f) else 0f
        for(i in missileExplosionFx.lastIndex downTo 0){
            val fx=missileExplosionFx[i]
            val age=fx.age+step
            if(age>=MissileExplosion.DURATION)missileExplosionFx.removeAt(i) else missileExplosionFx[i]=fx.copy(age=age)
        }
    }
    private val factionWar=FactionWarCombat(diplomacy).apply{onSelfDestruct={name,fx->missileSelfDestruct(name,fx)}}
    private val pirateCombat=FactionWarCombat(diplomacy){a,b->pirates.hostile(a,b)}.apply{includeCivilians=true;onSelfDestruct={name,fx->missileSelfDestruct(name,fx)}}
    private val contractCombat=FactionWarCombat(diplomacy){a,b->
        (a.id-1_000_000_000)/20==(b.id-1_000_000_000)/20&&contractEnemy(a.id)!=contractEnemy(b.id)
    }.apply{includeCivilians=true;onSelfDestruct={name,fx->missileSelfDestruct(name,fx)}}
    private val storyCombat=FactionWarCombat(diplomacy){a,b->storyCampaign.hostile(a,b)}.apply{onSelfDestruct={name,fx->missileSelfDestruct(name,fx)}}
    val factionWarPulses get()=factionWar.pulses(sector)+storyCombat.pulses(sector)+pirateCombat.pulses(sector)+contractCombat.pulses(sector)
    val factionWarAims get()=factionWar.aims(sector)+storyCombat.aims(sector)+pirateCombat.aims(sector)+contractCombat.aims(sector)
    val factionWarMissiles get()=factionWar.projectiles(sector)+storyCombat.projectiles(sector)+pirateCombat.projectiles(sector)+contractCombat.projectiles(sector)
    private fun launchWarMissile(name:String,id:Int,cell:Int):MissileType?=
        if(militaryPatrols.owns(id))militaryPatrols.launchMissile(name,id,cell)
        else if(name=="Альтаир-7")altairWorld.launchMissile(id,cell)
        else factionWorlds[name]?.launchMissile(id,cell)
    private fun knownWarContacts(name:String):List<TrafficContact>{
        val local=if(name=="Альтаир-7")altairWorld.contacts else factionWorlds[name]?.contacts.orEmpty()
        return local+militaryPatrols.contacts(name)+alliedMining.contacts(name)
    }
    private fun warSectors():Set<String>{
        if((0..3).none{a->(a+1..3).any{b->diplomaticDirector.enemy(a,b)}})return emptySet()
        return militaryPatrols.patrolSectors().filter{name->
            val factions=militaryPatrols.contacts(name).map{it.faction}.toSet()+listOfNotNull(GalaxyCatalog.find(name)?.stationFaction)
            factions.any{a->factions.any{b->diplomaticDirector.enemy(a,b)}}
        }.toSet()
    }
    private var fleetCounts=Array(4){FleetCensus()}
    private val expectedFleetSystems by lazy{
        IntArray(4){f->GalaxyCatalog.systems.count{it.stationFaction==f&&it.stations.isNotEmpty()}}
    }
    internal fun fleetCensus(faction:Int)=fleetCounts.getOrNull(faction)
    private fun fleetReadiness():List<FleetReadiness>{
        // The same ten-second diplomacy tick refreshes the economic census.
        // Count actual maintenance ledgers, including idle charters and
        // dead slots. Do not instantiate all systems on one render frame.
        val counts=Array(4){FleetCensus()}
        altairWorld.collectFleet(counts)
        factionWorlds.values.forEach{it.collectFleet(counts)}
        interstellar.collectFleet(counts)
        militaryPatrols.collectFleet(counts)
        alliedMining.collectFleet(counts)
        val covered=IntArray(4)
        GalaxyCatalog.systems[0].stationFaction?.let{covered[it]++}
        for(name in factionWorlds.keys)GalaxyCatalog.find(name)?.stationFaction?.let{covered[it]++}
        for(f in 0..3)counts[f].complete=covered[f]>=expectedFleetSystems[f]
        fleetCounts=counts
        return counts.map{it.readiness()}
    }
    private fun replacementPriority(loss:FleetLoss):Int{
        val f=loss.key.faction
        val war=(0..3).any{it!=f&&diplomaticDirector.enemy(f,it)}
        return fleetCounts[f].replacementPriority(loss.key,war)
    }
    fun encodeDiplomaticDirector()=diplomaticDirector.encode()
    fun restoreDiplomaticDirector(value:String?)=diplomaticDirector.restore(value)
    private fun charterPortFree(name:String,port:TrafficPort)=port.key !in militaryPatrols.blockedPorts(name)&&port.key !in alliedMining.blockedPorts(name)&&localPortFree(name,port)
    private fun militaryPortFree(name:String,port:TrafficPort)=port.key !in interstellar.blockedPorts(name)&&port.key !in alliedMining.blockedPorts(name)&&localPortFree(name,port)
    private fun miningPortFree(name:String,port:TrafficPort)=port.key !in interstellar.blockedPorts(name)&&port.key !in militaryPatrols.blockedPorts(name)&&localPortFree(name,port)
    private fun reservedTrafficPorts(name:String)=interstellar.blockedPorts(name)+militaryPatrols.blockedPorts(name)+alliedMining.blockedPorts(name)
    private val production=FleetProduction(
        {id->GalaxyCatalog.systems.getOrNull(id)?.let{synchronizedMarket(it.name)}},
        ::knownLosses,::deployReplacement,
        {id,station->id==0&&station==ShipyardProduction.STATION&&altairWorld.shipyard.building>0},
        ::replacementPriority)
    private fun knownLosses(id:Int):List<FleetLoss>{
        val system=GalaxyCatalog.systems.getOrNull(id)?:return emptyList()
        val local=if(id==0)altairWorld.lostSlots() else factionWorlds[system.name]?.lostSlots().orEmpty()
        return local+interstellar.lostSlots(id)+militaryPatrols.lostSlots(id)+alliedMining.lostSlots(id)
    }
    private fun deployReplacement(loss:FleetLoss):Boolean{
        val system=GalaxyCatalog.systems.getOrNull(loss.home)?:return false
        synchronizedMarket(system.name)?:return false
        if(loss.slot>=AlliedMining.FIRST_ID)return alliedMining.deployReplacement(loss)
        if(loss.slot>=MilitaryPatrols.FIRST_ID)return militaryPatrols.deployReplacement(loss)
        if(loss.slot>=InterstellarLogistics.FIRST_ID)return interstellar.deployReplacement(loss)
        val blocked=reservedTrafficPorts(system.name).toMutableSet()
        if(sector==system.name)docking.port?.key?.let{blocked.add(it)}
        return if(system.id==0)altairWorld.deployReplacement(loss,blocked)
            else factionWorld(system.name)?.deployReplacement(loss,blocked)==true
    }
    fun replacementOrders(name:String,station:Int?=null):List<ReplacementOrder>{
        val id=GalaxyCatalog.find(name)?.id?:return emptyList()
        return production.orders.filter{it.yard==id&&(station==null||it.station==station)}
    }
    fun replacementStock(name:String)=knownMarket(name)
    fun encodeFleetProduction()=production.encode()
    fun restoreFleetProduction(value:String?):Boolean{
        fleetCounts=Array(4){FleetCensus()}
        return production.restore(value)
    }
    private fun synchronizedMarket(name:String):StationEconomy?{
        if(name!=sector)galaxyEconomy.catchUp(name,survey.activeSeconds,::advanceUnobservedEconomy)
        return marketFor(name)
    }
    internal fun peaceTreaty(a:Int,b:Int)=interstellar.peaceTreaty(a,b)
    fun factionTreasury(faction:Int)=interstellar.treasury(faction)
    fun factionTradeReserve(faction:Int)=interstellar.escrow(faction)
    val factionTradeKg get()=interstellar.foreignKg
    val factionTradeCredits get()=interstellar.foreignCredits
    fun encodeInterstellarLogistics()=interstellar.encode()
    fun restoreInterstellarLogistics(value:String?)=interstellar.restore(value)
    fun encodeMilitaryPatrols()=militaryPatrols.encode()
    fun restoreMilitaryPatrols(value:String?)=militaryPatrols.restore(value)
    fun encodeAlliedMining()=alliedMining.encode()
    fun restoreAlliedMining(value:String?)=alliedMining.restore(value)
    fun encodeGalaxyEconomyClock()=galaxyEconomy.encode()
    fun restoreGalaxyEconomyClock(value:String?){
        galaxyEconomy.restore(value,survey.activeSeconds)
        galaxyEconomy.observed(sector,survey.activeSeconds)
    }
    private fun advanceUnobservedEconomy(name:String,start:Double,end:Double){
        survey.registerUnobserved(name,start)
        // Age only the already existing depletion before extracting new ore.
        survey.recoverUnobserved(name,end)
        val reserved=reservedTrafficPorts(name)
        if(name=="Альтаир-7"){
            production.applyTargets(0,altairWorld.market)
            altairWorld.advanceUnobserved(end-start,survey.all(name),reserved,production.busyAt(0,ShipyardProduction.STATION),alliedMining.reservedMines(name))
        }else factionWorld(name)?.let{world->
            production.applyTargets(GalaxyCatalog.get(name).id,world.market)
            world.advanceUnobserved(end-start,reserved,alliedMining.reservedMines(name))
        }
    }
    private val stationLandingSignals=StationLandingSignals()
    private var signalSector=""
    val stationSignals get()=if(signalSector==sector)stationLandingSignals.snapshot else emptyMap()
    private var preferredNeighbour:String?=null
    fun prioritizeNeighbour(name:String){
        if(GalaxyCatalog.neighbours(sector).any{it.name==name})preferredNeighbour=name
    }
    private var neighbourSyncSector=""
    private var neighbourSyncCursor=0
    private var nextNeighbourSync=0.0
    private fun synchronizeNeighbourWorld(){
        val now=survey.activeSeconds
        if(neighbourSyncSector!=sector||now<nextNeighbourSync-2.0){
            neighbourSyncSector=sector;neighbourSyncCursor=0;nextNeighbourSync=now
            if(GalaxyCatalog.neighbours(sector).none{it.name==preferredNeighbour})preferredNeighbour=null
        }
        if(now<nextNeighbourSync)return
        val neighbours=GalaxyCatalog.neighbours(sector)
        if(neighbours.isEmpty())return
        val priority=preferredNeighbour
        val name=priority?:neighbours[neighbourSyncCursor%neighbours.size].name
        if(priority!=null)preferredNeighbour=null else neighbourSyncCursor=(neighbourSyncCursor+1)%neighbours.size
        nextNeighbourSync=now+0.5
        val started=if(com.astraquor.game.MemoryDiagnostics.active)System.nanoTime() else 0L
        synchronizedMarket(name)
        if(started!=0L&&com.astraquor.game.MemoryDiagnostics.active)com.astraquor.game.MemoryDiagnostics.neighbourSnapshot =
            com.astraquor.game.MemoryDiagnostics.NeighbourSnapshot(sector,neighbours.size,name,
                neighbours.count{now-galaxyEconomy.time(it.name)<=maxOf(2.0,neighbours.size*.5+1.0)},
                (System.nanoTime()-started)/1_000_000.0)
    }
    fun advanceTraffic(dt:Float){
        updateFactionRadio()
        survey.enterSector(sector)
        survey.advanceTime(if(dt.isFinite())dt.coerceIn(0f,.1f).toDouble() else 0.0)
        if(signalSector!=sector){stationLandingSignals.reset();signalSector=sector}
        val reserved=reservedTrafficPorts(sector)
        val obstacles=shipCollisionObstacles(includePlayer=true,includeTraffic=false).toMutableList()
        for(contact in interstellar.contacts(sector))obstacles.add(ShipCollision.traffic(contact))
        for(contact in militaryPatrols.contacts(sector))obstacles.add(ShipCollision.traffic(contact))
        for(contact in alliedMining.contacts(sector))obstacles.add(ShipCollision.traffic(contact))
        if(sector=="Альтаир-7"){
            production.applyTargets(0,altairWorld.market)
            altairWorld.advance(dt,docking.port,survey.all(sector),obstacles,::onShipCollision,reserved,production.busyAt(0,ShipyardProduction.STATION),alliedMining.reservedMines(sector))
        }else factionWorld()?.let{world->
            production.applyTargets(currentSystem.id,world.market)
            world.advance(dt,obstacles,::onShipCollision,docking.port,reserved,alliedMining.reservedMines(sector))
        }
        galaxyEconomy.observed(sector,survey.activeSeconds)
        galaxyEconomy.tick(survey.activeSeconds,sector,::advanceUnobservedEconomy)
        synchronizeNeighbourWorld()
        val time=if(dt.isFinite())dt.coerceIn(0f,.1f).toDouble() else 0.0
        advanceContractBattles(time)
        advanceRescueShips(time)
        diplomaticDirector.advance(time,::fleetReadiness){a,b,relation,reason->
            log("Дипломатия: "+Catalog.factions[a].name+" / "+Catalog.factions[b].name+" — "+relation.label+". "+reason)
        }
        interstellar.advance(time,sector,
            {shipCollisionObstacles(includePlayer=true)},::onShipCollision)
        militaryPatrols.advance(time,sector,
            {shipCollisionObstacles(includePlayer=true)},::onShipCollision)
        alliedMining.advance(time,sector,{shipCollisionObstacles(includePlayer=true)},::onShipCollision)
        factionWar.advance(time,sector,::warSectors,{name->
            // Keep background combat responsive without running every local
            // route at half-second resolution. Entry/transactions still catch up.
            if(name!=sector&&(survey.activeSeconds-galaxyEconomy.time(name)>=2.0||
                    (name!="Альтаир-7"&&name !in factionWorlds)))synchronizedMarket(name)
            knownWarContacts(name)
        },::damageTrafficAt,{victim,attacker->diplomaticDirector.loss(victim,attacker)},
            {victim,attacker,value->diplomaticDirector.loss(victim,attacker,value)},::launchWarMissile)
        pirates.advanceGalaxy(time,currentSystem,playerPoint(),hp>0&&!docking.locked&&!battle&&!wormhole.active,
            {name->
                if(name!=sector&&(survey.activeSeconds-galaxyEconomy.time(name)>=2.0||
                    (name!="Альтаир-7"&&name !in factionWorlds)))synchronizedMarket(name)
                localTraffic(name)+interstellar.contacts(name)+alliedMining.contacts(name)
            },cargoDebris,{name,id->actualManifest(name,id,true)},protectPrologue=prologue.active&&!prologue.navigationUnlocked&&(!prologue.acceptsFirstPirate||mined<PrologueProgress.MINED_TARGET||scoutMissionEngaged)){message->
            log(message);soundEvent?.invoke("interface/menu_open.ogg")
        }
        pirateCombat.advance(time,sector,pirates::combatSector,{name->localTraffic(name)+interstellar.contacts(name)+alliedMining.contacts(name)+pirates.contacts(name)},::damageTrafficAt,{_,_->})
        contractCombat.advance(time,sector,{if(localBattleContracts().isNotEmpty())setOf(sector) else emptySet()},{name->if(name==sector)contractBattleContacts() else emptyList()},::damageTrafficAt,{_,_->})
        storyCombat.advance(time,sector,{if(storyCampaign.contacts(sector).isNotEmpty())setOf(sector) else emptySet()},{name->scriptedFighters.contacts(storyCampaign.contacts(name))},::damageTrafficAt,{_,_->},launch={name,id,cell->if(name==storyCampaign.encounterSector)storyCampaign.launchMissile(id,cell) else null})
        val storyBefore=storyCampaign.missionResult
        if(storyCampaign.discovered&&storyCampaign.encounterSector==sector&&storyBefore.isEmpty()){
            val player=TrafficPoint(pose.x,pose.y,pose.z)
            val destination=currentSystem.stations.indices.flatMap{stationPorts(it)}.minByOrNull{it.approach.distance(player)}?.approach
            val beneficiary=storyCampaign.contacts(sector).firstOrNull{it.id==910000}?.faction
            val reward=storyCampaign.advance(sector,time,player,destination)
            credits+=reward
            if(reward>0&&beneficiary!=null)reputationNotice(beneficiary,playerDiplomacy.milestone(beneficiary,"rescue",2),"Спасение разведчика")
            if(storyCampaign.missionResult.isNotEmpty()){
                val result=storyCampaign.missionResult
                if(result.startsWith("Разведчик передан перехватчикам")){
                    campaignStanding(storyCampaign.interceptorFaction,"signal-return",2,"Возвращены спорные данные")
                    campaignStanding(storyCampaign.scoutFaction,"signal-return-scout",-1,"Передача разведчика")
                    log("Эрик Вальд: Перехватчики приняли разведчика. Его сторона может воспринять наш выбор как предательство.")
                }else if(reward>0){
                    campaignStanding(storyCampaign.interceptorFaction,"signal-rescue-military",-1,"Вмешательство в перехват")
                    log("Лея Сорен: Разведчик спасён. Сохраним сигнатуру эксперимента в архиве; она может объяснить наш переход.")
                }else if(result.startsWith("Сигнал оставлен")){
                    log("АСТРА: Мы сохранили нейтралитет. Сигнатура перехваченного сигнала остаётся в архиве.")
                }else log("АСТРА: Контакт потерян. Сигнатура сигнала сохранена.")
                storyCampaign.unread=true
                log("Сюжет: "+result)
            }
        }
        if(convoyCampaign.sector==sector&&convoyCampaign.deliveryActive&&convoyCampaign.result.isEmpty()){
            val player=TrafficPoint(pose.x,pose.y,pose.z)
            val station=currentSystem.stations.indices.flatMap{stationPorts(it)}.minByOrNull{it.approach.distance(player)}?.approach
            credits+=convoyCampaign.advance(sector,time,player,station,cruiseEnabled&&!battle&&ionField==null&&shipApproach.active&&convoyCampaign.owns(shipApproach.targetId?:-1)&&trafficContacts.none{hostileToPlayer(it)&&it.distance(pose)<12000.0})
            if(convoyCampaign.result.isNotEmpty()){
                if(convoyCampaign.result.startsWith("Конвой доставлен")){
                    reputationNotice(0,playerDiplomacy.milestone(0,"convoy",2),"Сопровождение конвоя")
                    when(convoyCampaign.nodeId){
                        "agreement","evidence"->{
                            campaignStanding(ConvoyCampaign.GUARD_FACTION,"convoy-peace",1,"Согласованная проверка груза")
                            log("Нора Хейл: Конвой доставлен. Переговоры позволили избежать столкновения с охраной.")
                        }
                        "rescue"->{
                            campaignStanding(ConvoyCampaign.GUARD_FACTION,"convoy-force",-1,"Силовое освобождение конвоя")
                            log("Эрик Вальд: Конвой доставлен, но охрана запомнит наше вмешательство.")
                        }
                        "cargoDeal"->log("Нора Хейл: Договор выполнен. Экспериментальный контейнер передан в соответствии с условиями сопровождения.")
                    }
                }else log("АСТРА: Поиск можно возобновить через карточку миссии. Следующая сюжетная глава пока не начнётся.")
                storyCampaign.unread=true;log("Сюжет: "+convoyCampaign.result)
            }
        }
        val checkCampaigns=survey.activeSeconds>=nextCampaignCheck
        if(checkCampaigns)nextCampaignCheck=survey.activeSeconds+1.0
        if(checkCampaigns)revealReadyCampaigns()
        if(checkCampaigns)prepareHuntProtection()
        val huntBefore=huntCampaign.result
        credits+=huntCampaign.advance(sector,pose,time)
        if(huntBefore.isEmpty()&&huntCampaign.result.isNotEmpty()){
            if(huntCampaign.paidReward>0){
                campaignStanding(HuntCampaign.PURSUER_FACTION,"hunt-defence",-1,"Отражён перехват М7")
                log("Кира Восс: Преследование прекращено. Не исключаю новых попыток получить наши данные.")
            }
            storyCampaign.unread=true;log("Сюжет: "+huntCampaign.result)
        }
        if(falseWarCampaign.completed&&!falseWarCampaign.settled){
            val reward=falseWarCampaign.settle(diplomacy);credits+=reward
            when(falseWarCampaign.nodeId){
                "peace"->{
                    campaignStanding(falseWarCampaign.a,"war-peace-a",1,"Раскрытие провокации")
                    campaignStanding(falseWarCampaign.b,"war-peace-b",1,"Раскрытие провокации")
                    log("АСТРА: Обе стороны получили одинаковые доказательства.")
                }
                "side","sideB"->{
                    val ally=if(falseWarCampaign.nodeId=="side")falseWarCampaign.a else falseWarCampaign.b
                    val other=if(ally==falseWarCampaign.a)falseWarCampaign.b else falseWarCampaign.a
                    campaignStanding(ally,"war-side",2,"Переданы доказательства")
                    campaignStanding(other,"war-other",-1,"Односторонняя передача данных")
                    log("Эрик Вальд: Передача данных одной стороне усилила её позицию. Общего соглашения нет.")
                }
                else->log("АСТРА: Мы сохранили нейтралитет. Отношения между сторонами не изменены нашим решением.")
            }
            storyCampaign.unread=true;log("Сюжет: "+falseWarCampaign.result+" · Награда: "+reward+" кр.")
        }
        if(checkCampaigns)collectCampaignScience()
        scriptedFighters.advance(sector,rawScriptedContacts(sector),TrafficPoint(pose.x,pose.y,pose.z),time,::storyHostile)
        advanceSolarShields(time)
        production.advance(time)
        val observedContacts=trafficContacts
        if(checkCampaigns&&hp>0)observeFactionIntel(observedContacts)
        val operations=StationLandingSignals.operations(observedContacts,docking.port,docking.phase,docking.paused||docking.obstruction.isNotEmpty())
        stationLandingSignals.update(dt,reservedTrafficPorts(sector).associateWith{PortOperation.BLOCKED}+operations)
    }
    val routeBookmarks=RouteBookmarks()
    val research=ResearchLedger()
    val wormhole=WormholeTransit()
    val relicDecoder=RelicDecoder()
    val relicDefense=RelicDefense()
    val relicVisual get()=currentSystem.researchSites.firstOrNull{it.kind==ResearchKind.RELIC}?.let{site->
        val active=relicDecoder.target==site
        RelicDecoder.Visual(site.systemId,if(active)relicDecoder.progress else 0f,active,research.complete(site),relicDefense.visual(site.systemId))
    }
    private val ionStorm=IonStormField()
    val ionField get()=IonStormField.local(currentSystem.researchSites,pose)
    internal val solarStormAlert get()=SolarStorms.alert(currentSystem,survey.activeSeconds,TrafficPoint(pose.x,pose.y,pose.z))
    var solarShieldStress=0f
        private set
    private var solarPlayerPulseWait=0.0
    private var solarNpcPulseWait=0.0
    private fun advanceSolarShields(seconds:Double){
        if(seconds<=0.0)return
        solarShieldStress=0f
        solarPlayerPulseWait=(solarPlayerPulseWait-seconds).coerceAtLeast(0.0)
        solarNpcPulseWait=(solarNpcPulseWait-seconds).coerceAtLeast(0.0)
        val waves=SolarStorms.sample(currentSystem,survey.activeSeconds).filter{it.launched&&it.opacity>.001f}
        if(waves.isEmpty()){solarPlayerPulseWait=0.0;solarNpcPulseWait=0.0;return}
        fun amount(point:TrafficPoint)=waves.sumOf{SolarStorms.shieldDrain(it.exposure(point),seconds)}
        val player=playerPoint()
        if(hp>0&&!wormhole.active&&shield>0){
            val strongest=waves.maxByOrNull{it.exposure(player)}
            val intensity=strongest?.exposure(player)?:0f
            val lost=minOf(shield,amount(player))
            if(lost>0){
                solarShieldStress=intensity
                shield-=lost;recovery.onDamage(this)
                if(strongest!=null&&intensity>.035f&&solarPlayerPulseWait<=0.0){
                    combat.solarShieldEffect(pose,strongest.star.body)
                    solarPlayerPulseWait=.58
                }
            }
        }
        val npcPulse=solarNpcPulseWait<=0.0
        var shown=0
        // Only real shield reservoirs, never general damageTrafficAt(): no
        // reputation, pirate hostility, cargo loss, armor wear or hull injury.
        for(c in trafficContacts){
            if(c.shieldPoints<=0)continue
            val n=amount(c.position)
            if(n<=0)continue
            val drained=when{
                pirates.owns(c.id)->pirates.drainSolarShield(c.id,n)
                huntCampaign.owns(c.id)->huntCampaign.drainSolarShield(c.id,n)
                convoyCampaign.owns(c.id)->convoyCampaign.drainSolarShield(c.id,n)
                storyCampaign.owns(c.id)->storyCampaign.drainSolarShield(c.id,n)
                interstellar.owns(c.id)->interstellar.drainSolarShield(c.id,n)
                militaryPatrols.owns(c.id)->militaryPatrols.drainSolarShield(c.id,n)
                alliedMining.owns(c.id)->alliedMining.drainSolarShield(c.id,n)
                c.id in 1_000_000_000 until 1_900_000_000->0 // ledger-only contract hulls
                sector=="Альтаир-7"->altairWorld.drainSolarShield(c.id,n)
                else->factionWorld()?.drainSolarShield(c.id,n)?:0
            }
            if(drained>0&&npcPulse&&shown<6&&c.position.distance(player)<20_000.0){
                combat.solarNpcShieldEffect(c.position);shown++
            }
        }
        if(battle)for(target in targeting.targets){
            if(target.hp<=0||target.shield<=0)continue
            val scale=ShipScale.WORLD_METRES.toDouble()
            val point=TrafficPoint(target.x*scale,target.y*scale,target.z*scale)
            val n=amount(point)
            if(n>0&&targeting.drainSolarShield(target.id,n)>0&&npcPulse&&shown<6&&point.distance(player)<20_000.0){
                combat.solarNpcShieldEffect(point);shown++
            }
        }
        if(shown>0)solarNpcPulseWait=.75
    }
    val ionDischargeActive get()=ionStorm.flashing
    val wormholeIntensity get()=wormhole.intensity
    val deckGroupActive get()=fighters.active||mining.active||scout.active||repairDrone.active
    val deckReturnMessage get()="Верните все палубные аппараты на борт М7"
    fun canEnterWormhole(site:ResearchSite)=site in currentSystem.researchSites&&routeFlightReady&&!deckGroupActive&&
        research.complete(site)&&WormholeNetwork.partner(site)!=null&&!manualCruise&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&
        abs(pose.speed)<=10&&motion.thrust==0&&site.body.surfaceDistance(pose) in (ResearchSite.SAFE_CLEARANCE-25.0)..ResearchSite.STUDY_RANGE
    fun startWormhole(site:ResearchSite):Boolean{
        if(!canEnterWormhole(site))return false
        if(!wormhole.start(site,pose,poweredFlightProfile()))return false
        cancelAutopilot();motion.stop();approachWarning=null
        survey.clearSelection(sector)
        soundEvent?.invoke("anomalies/wormhole_activation.ogg")
        log("Кротовая нора: переход в "+WormholeNetwork.destinationName(site));return true
    }
    private var nextCampaignCheck=0.0
    val homeCampaign=HomeCampaign(research)
    val storyCampaign=StoryCampaign()
    val convoyCampaign=ConvoyCampaign()
    val huntCampaign=HuntCampaign()
    val deadCampaign=DeadSystemCampaign()
    val falseWarCampaign=FalseWarCampaign()
    /** Already started or finished branches are never revoked because equipment changed. */
    fun campaignStarted(id:Int)=when(id){
        1->storyCampaign.discovered||storyCampaign.nodeId!="start"||storyCampaign.missionResult.isNotEmpty()
        2->convoyCampaign.nodeId !in listOf("start","offered","briefing","deferred")||convoyCampaign.result.isNotEmpty()
        3->earthCampaignOffered||earthSignalDecoded||earthTransmissionRead||earthCampaignCompleted
        4->falseWarCampaign.nodeId!="start"||falseWarCampaign.settled
        5->deadCampaign.nodeId!="start"||deadCampaign.completed
        6->huntCampaign.nodeId!="start"||huntCampaign.result.isNotEmpty()
        else->true
    }
    fun campaignReadinessChecks(id:Int):List<CampaignReadiness.Check>{
        val hullPct=(hp.coerceAtLeast(0).toLong()*100/maxHull.coerceAtLeast(1)).toInt().coerceAtMost(100)
        val armorPct=(armor.coerceAtLeast(0).toLong()*100/maxArmor.coerceAtLeast(1)).toInt().coerceAtMost(100)
        val mounted=turretSlots.count{it!=null}
        val wing=fighters.total(FighterWing.Kind.LIGHT)+fighters.total(FighterWing.Kind.HEAVY)
        return CampaignReadiness.checks(id,combatRating.level,hullPct,armorPct,mounted,wing)
    }
    fun campaignReadinessBlock(id:Int):String?{
        val req=CampaignReadiness.requirement(id)?:return null
        val missing=campaignReadinessChecks(id).filterNot{it.met}.map{it.label}
        return missing.takeIf{it.isNotEmpty()}?.joinToString("\n",prefix="Подготовьте М7 (требуется рейтинг "+req.rating+"):\n")
    }
    fun campaignCompleted(id:Int)=when(id){
        1->storyCampaign.missionResult.isNotEmpty()
        2->convoyCampaign.result.startsWith("Конвой доставлен")
        6->huntCampaign.result.isNotEmpty()
        5->deadCampaign.completed
        4->falseWarCampaign.settled
        3->earthCampaignCompleted
        else->false
    }
    fun nextStoryCampaign()=CampaignReadiness.next(::campaignCompleted)
    /** Discovered missions remain visible even if M7 is damaged after contact. */
    fun campaignVisible(id:Int)=when(id){
        0->true
        1->campaignStarted(1)
        2->convoyCampaign.offered
        3->earthCampaignOffered||campaignStarted(3)
        4->falseWarCampaign.available||campaignStarted(4)
        5->deadCampaign.available||campaignStarted(5)
        6->huntCampaign.available||campaignStarted(6)
        else->false
    }
    internal fun revealReadyCampaigns(){
        // One narrative chapter at a time. Never interrupt a fight, docking or
        // a hyperspace transit. Previously unlocked/accepted saves stay valid.
        if(battle||hp<=0||docking.locked||wormhole.active)return
        val id=nextStoryCampaign()?:return
        if(campaignVisible(id)||campaignBlock(id)!=null)return
        if(id==2&&prologue.active&&(0..3).none{prologue.factionKnown(it)})return
        val message=when(id){
            2->if(convoyCampaign.offer())"Входящий запрос: пропавший конвой. В манифесте упоминается пространственное оборудование." else null
            6->{huntCampaign.unlock();"Перехвачен запрос на технические данные двигателя М7."}
            5->{deadCampaign.unlock(sector);if(deadCampaign.available)"Получен повторяющийся сигнал из системы "+deadCampaign.sector else null}
            4->{falseWarCampaign.unlock(sector,diplomacy);"Получено сообщение о дипломатическом инциденте. Требуется сверка с архивом."}
            3->{earthCampaignOffered=true;"Обнаружена возможная земная сигнатура."}
            // The first rescue is independently discovered in flight.
            else->null
        }
        if(message!=null){storyCampaign.unread=true;log("АСТРА: "+message)}
    }
    /** Unique technical reports are independent from credits and crystal fragments.
     * An unsuccessful or ignored rescue yields no data. Replaying never duplicates a report. */
    internal fun collectCampaignScience(){
        if(!prologue.active)return
        for(id in CampaignReadiness.order){
            if(!campaignCompleted(id))continue
            if(id==1&&!listOf("Разведчик спасён","Сопровождение завершено","Разведчик передан перехватчикам").any{storyCampaign.missionResult.startsWith(it)})continue
            if(id==4&&falseWarCampaign.nodeId=="neutralEarly")continue
            val amount=CampaignReadiness.SCIENCE_REWARD
            if(technology.observe("C"+id,amount))log("Лаборатория М7 · отчёт сюжетной миссии · научные очки +"+amount)
        }
    }
    fun campaignPrerequisite(id:Int):String?=when(id){
        1->if(prologue.active&&prologue.stage in listOf(PrologueProgress.Stage.INTRO,PrologueProgress.Stage.REPAIR,PrologueProgress.Stage.SCAN))"Завершите аварийный ремонт и первичную разведку." else null
        2->when{
            storyCampaign.missionResult.isEmpty()->"Завершите «Сигнал из пустоты»."
            !prologue.navigationUnlocked->"Восстановите М7 и откройте межсистемные прыжки."
            else->null
        }
        6->if(!convoyCampaign.result.startsWith("Конвой доставлен"))"Успешно завершите «Исчезнувший конвой»." else null
        5->if(huntCampaign.result.isEmpty())"Завершите «Охота за M7»." else null
        4->if(!deadCampaign.completed)"Завершите «Тайна мёртвой системы»." else null
        3->if(!falseWarCampaign.settled)"Завершите «Война по ошибке»." else null
        else->null
    }
    fun campaignBlock(id:Int):String?=if(campaignStarted(id))null else campaignPrerequisite(id)?:campaignReadinessBlock(id)
    fun campaignChoiceBlock(id:Int,index:Int):String?{
        val block=campaignBlock(id)
        if(block!=null)return block
        val next=when(id){
            1->storyCampaign.current.choices.getOrNull(index)?.next
            2->convoyCampaign.current.choices.getOrNull(index)?.next
            else->null
        }
        if((id==1&&next in listOf("protect","contract","deal"))||(id==2&&next in listOf("search","rescue")))
            return campaignReadinessBlock(id)
        return null
    }
    fun chooseCampaign(id:Int,index:Int):Boolean{
        val block=campaignChoiceBlock(id,index)
        if(block!=null)return false
        return when(id){
            1->storyCampaign.choose(index)
            2->convoyCampaign.choose(index).also{if(it)convoyCampaign.beginSearch(sector,pose)}
            4->falseWarCampaign.choose(index)
            5->deadCampaign.choose(index)
            6->huntCampaign.choose(index)
            else->false
        }.also{if(it)collectCampaignScience()}
    }
    fun retryConvoyCampaign():Boolean{
        if(convoyCampaign.result!="Конвой уничтожен"||battle||hp<=0||campaignPrerequisite(2)!=null||campaignReadinessBlock(2)!=null)return false
        convoyCampaign.reset();convoyCampaign.offer();storyCampaign.unread=true;log("Сюжет: поиск конвоя возобновлён");return true
    }
    private fun huntProtectionStanding(system:GalaxySystem):Int?{
        val faction=system.stationFaction?:return null
        if(faction==HuntCampaign.PURSUER_FACTION||!prologue.factionKnown(faction)||
            galaxyOwnership.owner(system.name).fleetFaction!=faction||!playerDiplomacy.canDock(faction))return null
        return playerDiplomacy.reputation(faction).takeIf{it>=PlayerStanding.NEUTRAL.min}
    }
    fun prepareHuntProtection(){huntCampaign.prepareProtection(sector,::huntProtectionStanding)}
    fun huntProtectionStatus():String{
        val target=GalaxyCatalog.find(huntCampaign.protectionSector)
        val faction=target?.stationFaction
        if(target==null||faction==null||huntProtectionStanding(target)==null)
            return "Нет подходящей знакомой фракции. Установите контакт с другой цивилизацией или выберите самостоятельную оборону."
        val standing=playerDiplomacy.standing(faction)
        return "Система защиты: "+target.name+" · "+Catalog.factions[faction].name+" · "+standing.label+
            "\n"+if(standing==PlayerStanding.NEUTRAL)"Предлагается временная гарантия безопасности, без вступления в союз." else "Фракция готова рассмотреть запрос на защиту."
    }
    fun canAcceptHuntProtection()=huntCampaign.nodeId=="ally"&&huntCampaign.result.isEmpty()&&
        sector==huntCampaign.protectionSector&&dockedStation!=null&&hp>0&&!battle&&huntProtectionStanding(currentSystem)!=null
    fun acceptHuntProtection():Boolean{
        if(!canAcceptHuntProtection()||!huntCampaign.acceptProtection(sector,true))return false
        val faction=currentSystem.stationFaction!!
        campaignStanding(faction,"hunt-protection",2,"Соглашение о временной защите")
        storyCampaign.unread=true
        log("Эрик Вальд: Гарантии безопасности получены. Мы не вступаем в войну и сохраняем независимость М7.")
        log("Сюжет: "+huntCampaign.result)
        return true
    }
    fun abandonHuntProtection():Boolean{
        if(hp<=0||!huntCampaign.abandonProtection())return false
        storyCampaign.unread=true;log("АСТРА: Капитан отказался от поиска защиты. Переходим к самостоятельной обороне.")
        return true
    }
    fun acknowledgeHuntWhenReady():Boolean{
        if(!huntCampaign.needsBriefing||battle||hp<=0||campaignReadinessBlock(6)!=null)return false
        huntCampaign.acknowledgeBriefing();return true
    }
    var earthCampaignOffered=false
    var earthSignalDecoded=false
    var earthTransmissionRead=false
    val earthCampaignReady get()=falseWarCampaign.settled&&earthTransmissionRead&&homeCampaign.driveInstalled
    var earthCampaignCompleted=false
    var earthRewardEvent: ((String)->Unit)? = null
    fun completeEarthCampaign():Boolean{
        if(!earthCampaignReady||earthCampaignCompleted)return false
        earthCampaignCompleted=true
        collectCampaignScience()
        crew.award(CrewMember.CAPTAIN,250L)
        log("Голос Земли: кампания завершена · Горизонт установлен")
        earthRewardEvent?.invoke("Голос Земли завершён.\nКоординаты Земли восстановлены.\nДвигатель «Горизонт» установлен: до 10 переходов за прыжок.")
        return true
    }
    fun decodeEarthTransmission():Boolean{
        if(!falseWarCampaign.settled||!earthSignalDecoded||earthTransmissionRead)return false
        earthTransmissionRead=true
        crew.award(CrewMember.CAPTAIN,100L)
        storyCampaign.unread=true
        log("АСТРА: передача расшифрована · земной навигационный протокол восстановлен")
        return true
    }
    val earthSignalSector get()=falseWarCampaign.sector
    fun storyHostile(id:Int)=storyCampaign.hostileToPlayer(id)||convoyCampaign.hostileToPlayer(id)||huntCampaign.hostileToPlayer(id)

    // Scripted opponents retain their mission-specific behavior; ordinary
    // traffic reacts to M7's independent standing, not NPC-NPC treaties.
    fun hostileToPlayer(c:TrafficContact)=if(c.id in declaredThreats)true else if(c.id in 1_000_000_000 until 1_400_000_000) c.id%20>=10 else if(c.pirate)c.pirateHostile||c.id in declaredThreats else storyHostile(c.id)||(!scriptedContact(c.id)&&(c.id in declaredThreats||playerDiplomacy.standing(c.faction).hostile))
    fun hostileToPlayer(id:Int)=storyHostile(id)||trafficContacts.any{it.id==id&&hostileToPlayer(it)}
    fun alliedToPlayer(c:TrafficContact)=!c.pirate&&!hostileToPlayer(c)&&(c.id==910000||(!scriptedContact(c.id)&&playerDiplomacy.standing(c.faction)==PlayerStanding.ALLY))
    private fun scriptedContact(id:Int)=id in 1_000_000_000 until 1_900_000_000||storyCampaign.owns(id)||convoyCampaign.owns(id)||huntCampaign.owns(id)||deadCampaign.owns(id)||id==950000
    fun canProvokeFaction(c:TrafficContact)=c.faction in 0..3&&!scriptedContact(c.id)&&!hostileToPlayer(c)&&c.hullFraction>0f&&shipIdentified(c)&&!battle&&!docking.locked&&hp>0
    fun canHail(c:TrafficContact)=hp>0&&!wormhole.active&&c.hullFraction>0f&&ShipRadar.detects(c.distance(pose),crewRadarRange)
    fun canDeclareShipThreat(c:TrafficContact)=canHail(c)&&!hostileToPlayer(c)
    fun demandCargo(id:Int):CargoDemand{
        val c=trafficContacts.firstOrNull{it.id==id}?:return CargoDemand.UNAVAILABLE
        if(!canHail(c))return CargoDemand.UNAVAILABLE
        if(c.freightKg<=0L)return CargoDemand.EMPTY
        if(id in cargoDemands)return CargoDemand.REFUSED
        cargoDemands.add(id)
        val accepts=c.defenseFraction<.65f||combatRating.level>=(c.combatRating?.level?:0)+15
        if(!accepts)return CargoDemand.REFUSED
        val manifest=actualManifest(sector,id)?:return CargoDemand.REFUSED
        if(manifest.none{it>0})return CargoDemand.EMPTY
        if(manifest.any{it !in 0..StationEconomy.LIMIT})return CargoDemand.REFUSED
        val goods=(if(c.pirate)pirates.jettisonCargo(id) else actualManifest(sector,id,true))?:return CargoDemand.REFUSED
        if(cargoDebris.add(currentSystem.id,c.position,goods)==null)return CargoDemand.EMPTY
        if(!c.pirate)raidDiplomacy(c.faction,-8,"Принудительный сброс груза")
        return CargoDemand.RELEASED
    }
    fun declareShipThreat(id:Int):Boolean{
        val c=trafficContacts.firstOrNull{it.id==id}?:return false
        if(!canDeclareShipThreat(c))return false
        if(!declaredThreats.add(id))return false
        if(c.pirate){pirates.provoke(id);combat.storyFocus=id;return true}
        raidDiplomacy(c.faction,-15,"Объявление угрозы · "+c.name)
        combat.storyFocus=id;return true
    }
    private fun raidDiplomacy(faction:Int,delta:Int,reason:String){
        if(faction !in 0..3)return
        if(playerDiplomacy.breakNonAggression(faction))log("Дипломатия · Нарушен договор о ненападении · "+Catalog.factions[faction].name)
        reputationNotice(faction,playerDiplomacy.change(faction,delta),reason)
    }
    fun provokeFaction(id:Int):Boolean{
        val c=trafficContacts.firstOrNull{it.id==id}?:return false
        if(!canProvokeFaction(c))return false
        if(c.pirate)return declareShipThreat(id)
        val delta=playerDiplomacy.change(c.faction,-40-playerDiplomacy.reputation(c.faction))
        reputationNotice(c.faction,delta,"Открытая враждебность")
        return true
    }
    // Persisted milestone keys prevent doubling standings on reload/retry.
    // Don't reveal uncontacted factions through a reputation notification.
    private fun campaignStanding(faction:Int,key:String,amount:Int,reason:String){
        val delta=playerDiplomacy.milestone(faction,key,amount)
        if(prologue.factionKnown(faction))reputationNotice(faction,delta,reason)
    }
    private fun reputationNotice(faction:Int,delta:Int,reason:String){
        if(delta==0||faction !in 0..3)return
        log("Дипломатия · "+Catalog.factions[faction].name+" · "+reason+" · "+(if(delta>0)"+" else "")+delta+" · "+playerDiplomacy.standing(faction).label)
        if(prologue.active&&prologue.factionKnown(faction)){
            val score=playerDiplomacy.reputation(faction)
            val threshold=PlayerStanding.FRIENDLY.min
            if(score>=threshold&&score-delta<threshold){
                log("АСТРА · "+Catalog.factions[faction].name+" · дружественный статус получен. Открыты обычные контракты в системах фракции.")
                if(territoryFaction==faction)storyCampaign.unread=true
            }else if(score<threshold&&score-delta>=threshold){
                log("Дипломатия · "+Catalog.factions[faction].name+" · новые обычные контракты временно недоступны. Принятые контракты сохранены.")
            }
        }
    }
    /** New campaigns earn access to ordinary work; starter assignments
     * remain available at neutrality. Existing accepted work is never revoked. */
    fun canOfferDynamicContracts(faction:Int)=canContactFaction(faction)&&
        playerDiplomacy.standing(faction).dockingAllowed&&
        (!prologue.active||playerDiplomacy.reputation(faction)>=PlayerStanding.FRIENDLY.min)
    fun dynamicContractAccessMessage():String?{
        if(!prologue.active)return null
        val faction=territoryFaction?:return "Обычные контракты выдаются в системах знакомых фракций."
        if(!prologue.factionKnown(faction))return "Сначала установите первый контакт с владельцем системы."
        val score=playerDiplomacy.reputation(faction)
        if(score>=PlayerStanding.FRIENDLY.min)return null
        return "Обычные контракты: репутация "+score+" / +10 · осталось "+FactionRelationshipProgress.reputationRemaining(score)+".\n"+
            FactionRelationshipProgress.nextStep(faction,playerDiplomacy,factionContracts,canContactFaction(faction))
    }
    /** Called by the contract board with existing portrait/character IDs. */
    fun refreshDynamicContracts(now:Long,issuers:List<String>):List<DynamicContracts.Contract>{
        dynamicContracts.expire(now)
        val system=currentSystem
        val faction=territoryFaction
        if(faction!=null&&canOfferDynamicContracts(faction)&&issuers.isNotEmpty()){
            val cycle=(now/3600_000L).coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
            if(cycle>dynamicContracts.cycle(system.id)){
                val offers=ContractGenerator(0x41535452L).generate(system,galaxyOwnership.owner(sector),cycle,now,issuers)
                dynamicContracts.publish(system.id,cycle,offers)
            }
        }
        return dynamicContracts.all().filter{it.status!=DynamicContracts.Status.EXPIRED&&
            (it.status!=DynamicContracts.Status.AVAILABLE||(it.originSystem==system.id&&it.faction==galaxyOwnership.owner(sector)&&
                faction!=null&&canOfferDynamicContracts(faction)))}
    }
    /** A real player action satisfies at most one matching accepted contract. */
    fun contractSearchPoint(c:DynamicContracts.Contract)=TrafficPoint(
        18000.0+(c.id%19)*1700.0,1000.0+(c.id%7)*600.0,22000.0+(c.id%23)*1300.0)
    fun routeToContractSearch(id:Long):Boolean{
        if(!routeFlightReady)return false
        val c=dynamicContracts.all().firstOrNull{it.id==id&&it.status==DynamicContracts.Status.ACCEPTED&&
            it.destinationSystem==currentSystem.id&&(it.kind==DynamicContracts.Kind.RECON||it.kind==DynamicContracts.Kind.SALVAGE)}?:return false
        if(inContractSearchRange(c))return false
        cancelAutopilot()
        return planetRoute.startPoint("Район поиска",contractSearchPoint(c),pose,motion,sector)
    }
    private fun inContractSearchRange(c:DynamicContracts.Contract)=
        contractSearchPoint(c).distance(playerPoint())<=minOf(crewScanRange,5000.0)
    private fun completeLocalDynamicContract(kind:DynamicContracts.Kind){
        val contract=dynamicContracts.all().firstOrNull{it.kind==kind&&
            it.status==DynamicContracts.Status.ACCEPTED&&it.destinationSystem==currentSystem.id&&inContractSearchRange(it)}?:return
        if(dynamicContracts.finish(contract.id,true)){
            storyCampaign.unread=true
            log("Контракт · "+contract.kind.label+" · награда доступна")
            soundEvent?.invoke("interface/menu_open.ogg")
        }
    }
    fun contractPickupStation(c:DynamicContracts.Contract):Int{
        val stations=GalaxyCatalog.systems[c.originSystem].stations
        val candidates=stations.indices.filter{c.originSystem!=c.destinationSystem||it!=c.freight?.station}
        return if(candidates.isEmpty())-1 else candidates[(c.id%candidates.size).toInt()]
    }
    fun contractFreightRoute(c:DynamicContracts.Contract):String{
        val destination=GalaxyCatalog.systems[c.destinationSystem]
        val freight=c.freight?:return ""
        val origin=GalaxyCatalog.systems[c.originSystem]
        val pickup=if(c.kind==DynamicContracts.Kind.DELIVERY)"\nЗагрузка: "+origin.name+" · "+(origin.stations.getOrNull(contractPickupStation(c))?.name?:"Нет станции") else ""
        return pickup+"\nДоставка: "+destination.name+" · "+(destination.stations.getOrNull(freight.station)?.name?:"Станция недоступна")
    }
    fun acceptDynamicContract(id:Long,now:Long):Boolean{
        val c=dynamicContracts.all().firstOrNull{it.id==id}?:return false
        val faction=territoryFaction?:return false
        if(c.originSystem!=currentSystem.id||c.faction!=galaxyOwnership.owner(sector)||
            !canOfferDynamicContracts(faction))return false
        if(c.kind==DynamicContracts.Kind.DELIVERY){
            val freight=c.freight?:return false
            if(dockedStation!=contractPickupStation(c)||!cargoHold.canAdd(freight.item,freight.quantity))return false
            if(!dynamicContracts.accept(id,now))return false
            check(dynamicContracts.reserve(id,freight.quantity))
        }else if(!dynamicContracts.accept(id,now))return false
        log("Контракт · "+c.kind.label+" принят")
        return true
    }
    fun reserveDynamicFreight(id:Long):Boolean{
        val c=dynamicContracts.all().firstOrNull{it.id==id}?:return false
        val f=c.freight?:return false
        if(c.kind!=DynamicContracts.Kind.SUPPLY||c.status!=DynamicContracts.Status.ACCEPTED)return false
        val count=minOf(f.quantity-c.reserved,cargoHold.quantities[f.item.ordinal])
        if(count<=0||!cargoHold.remove(f.item,count))return false
        if(!dynamicContracts.reserve(id,count)){cargoHold.add(f.item,count);return false}
        refreshProductionPlan()
        return true
    }
    fun deliverDynamicFreight(id:Long):Boolean{
        val c=dynamicContracts.all().firstOrNull{it.id==id}?:return false
        val freight=c.freight?:return false
        if(c.status!=DynamicContracts.Status.ACCEPTED||
            c.kind !in listOf(DynamicContracts.Kind.DELIVERY,DynamicContracts.Kind.SUPPLY,DynamicContracts.Kind.SALVAGE)||
            currentSystem.id!=c.destinationSystem||dockedStation!=freight.station)return false
        if(c.reserved!=freight.quantity)return false
        if(!dynamicContracts.finish(id,true))return false
        refreshProductionPlan()
        storyCampaign.unread=true
        log("Контракт · груз передан · "+c.kind.label)
        return true
    }
    var dynamicRewardEvent:((DynamicContracts.Contract,Int)->Unit)?=null
    fun claimDynamicContract(id:Long):Boolean=dynamicContracts.claim(id){c->
        val r=c.reward
        if(credits.toLong()+r.credits>Int.MAX_VALUE||
            r.missiles.any{(type,n)->n>9999-missileStock[type.ordinal]})return@claim false
        val added=mutableListOf<Pair<CargoItem,Int>>()
        for((item,n) in r.materials){
            if(!cargoHold.add(item,n)){
                added.forEach{(i,count)->cargoHold.remove(i,count)}
                return@claim false
            }
            added.add(item to n)
        }
        credits+=r.credits.toInt()
        r.missiles.forEach{(type,n)->missileStock[type.ordinal]+=n}
        val faction=when(c.faction){
            GalaxyOwner.VEKTAR->0;GalaxyOwner.SIRAN->1;GalaxyOwner.TARGON->2;GalaxyOwner.ELIOR->3;else->null
        }
        val delta=if(faction!=null)playerDiplomacy.change(faction,c.difficulty.reputationPercent) else 0
        if(faction!=null)reputationNotice(faction,delta,"Контракт")
        refreshProductionPlan()
        log("Контракт · "+c.kind.label+" · награда получена")
        dynamicRewardEvent?.invoke(c,delta)
        true
    }
    fun acceptFactionContract(c:FactionContract):Boolean{
        if(!canContactFaction(c.faction)||!playerDiplomacy.standing(c.faction).dockingAllowed||!factionContracts.accept(c))return false
        log("Контракт · "+Catalog.factions[c.faction].name+" · "+c.title+" принят")
        soundEvent?.invoke("interface/menu_open.ogg")
        return true
    }
    private fun recordFactionContract(c:FactionContract,amount:Int){
        if(factionContracts.record(c,amount)){
            log("Бортовой журнал · "+c.title+" · награда доступна · "+Catalog.factions[c.faction].name)
            if(canContactFaction(c.faction)){storyCampaign.unread=true;soundEvent?.invoke("interface/menu_open.ogg")}
        }
    }
    fun claimFactionContract(c:FactionContract):Boolean{
        if(!canContactFaction(c.faction)||!playerDiplomacy.standing(c.faction).dockingAllowed||credits.toLong()+c.credits>Int.MAX_VALUE||!factionContracts.claim(c))return false
        credits+=c.credits
        reputationNotice(c.faction,playerDiplomacy.change(c.faction,c.reputation),"Контракт")
        log("Контракт · "+c.title+" · получено "+c.credits+" кр.")
        soundEvent?.invoke("interface/menu_open.ogg")
        return true
    }
    private fun stationTradeReputation(value:Long){
        val faction=currentSystem.stationFaction?:return
        reputationNotice(faction,playerDiplomacy.trade(faction,value),"Торговля")
    }
    val playerStationAllowed get()=currentSystem.stationFaction?.let{playerDiplomacy.canDock(it)}?:true
    val playerStationTradeAccess get()=currentSystem.stationFaction?.let{playerDiplomacy.tradeAccess(it)}?:TradeAccess.OPEN
    val playerStationTradeAllowed get()=playerStationTradeAccess==TradeAccess.OPEN
    fun requestFactionTradePermit(faction:Int):Boolean{
        if(!canContactFaction(faction)||!playerDiplomacy.requestTradePermit(faction))return false
        log("Дипломатия: "+Catalog.factions[faction].name+" · торговое разрешение получено")
        soundEvent?.invoke("interface/menu_open.ogg")
        return true
    }

    val territoryFaction:Int? get()=when(galaxyOwnership.owner(sector)){
        GalaxyOwner.VEKTAR->0;GalaxyOwner.SIRAN->1;GalaxyOwner.TARGON->2;GalaxyOwner.ELIOR->3;else->null
    }
    /** Contact is local to the actual territorial owner, not the station's flag. */
    fun canContactFaction(faction:Int)=hp>0&&!wormhole.active&&faction in 0..3&&territoryFaction==faction&&prologue.factionKnown(faction)
    fun pendingFirstContact():Int?=territoryFaction?.takeIf{prologue.active&&prologue.navigationUnlocked&&!prologue.briefingPending&&!prologue.factionKnown(it)&&hp>0&&!battle&&!wormhole.active}
    fun firstContactMessage(faction:Int):String=when(faction){
        0->"Неопознанное судно, вы пересекли границу Вектаров. Назовите принадлежность и цель прибытия. До подтверждения ваших полномочий держитесь вдали от военных объектов."
        1->"Ваш энергетический след не совпадает с известными нам сигнатурами. Вы на территории Сиранов. Объясните причину прибытия. Мы не можем считать вас безопасными."
        2->"Чужой корабль, вы вошли в пространство Таргонов без разрешения. Назовите себя. Не приближайтесь к нашим добывающим комплексам и грузовым маршрутам."
        else->"Мы давно заметили ваш след. Это пространство Элиоров. Кто вы и почему здесь? Не пытайтесь приблизиться к нашим закрытым объектам."
    }
    fun respondFirstContact(faction:Int,peaceful:Boolean):Boolean{
        if(pendingFirstContact()!=faction||!prologue.contact(faction))return false
        awardTechnologyData("F"+faction,2)
        val delta=playerDiplomacy.change(faction,if(peaceful)1 else -1)
        val name=Catalog.factions[faction].name
        log("Первый контакт · "+name+" · "+(if(peaceful)"Намерения приняты к сведению. Оставайтесь под наблюдением." else "Ваш отказ отмечен. Не приближайтесь к охраняемым объектам.")+" · репутация "+(if(delta>0)"+" else "")+delta)
        radioSector=null;radioFaction=null
        storyCampaign.unread=true
        return true
    }
    fun firstContactFollowUp(faction:Int,peaceful:Boolean):String{
        val name=Catalog.factions[faction].name
        val score=playerDiplomacy.reputation(faction)
        val reply=when(faction){
            0->if(peaceful)"Ваши объяснения зарегистрированы. Соблюдайте наши правила. Доверие придётся заслужить." else "Отказ зарегистрирован. Ваш корабль останется под наблюдением."
            1->if(peaceful)"Мы готовы изучить вашу историю. Но пока не можем подтвердить ваши намерения." else "Без объяснений мы не можем оценить риск. Сохраняйте дистанцию."
            2->if(peaceful)"Слова приняты. Надёжность доказывают делами. Не мешайте нашей работе." else "Вы не внушаете доверия. Держитесь подальше от наших путей снабжения."
            else->if(peaceful)"Мы услышали вас. Уважайте наши границы, и мы уважим ваши." else "Вы скрываете намерения. Мы сохраним дистанцию и продолжим наблюдение."
        }
        val access=if(playerDiplomacy.standing(faction).dockingAllowed)
            "Временная стыковка разрешена. Для торговли и добычи оформите отдельные разрешения."
        else "Стыковка и разрешения недоступны до восстановления отношений."
        return name+": «"+reply+" "+access+"»\n\nАСТРА: Репутация "+(if(score>0)"+" else "")+score+" · "+playerDiplomacy.standing(faction).label+". Откройте «Фракции» → "+name+" → «Дипломатия». Там доступны разрешения и рекомендации по дальнейшим отношениям. Начальное поручение находится в «Заданиях» → «Контракты». Обычные контракты появятся при репутации +10. Главная цель остаётся прежней — найти дорогу домой."
    }
    fun factionOfferVisible(c:FactionContract)=factionContracts.phase(c)!=ContractPhase.AVAILABLE||
        (canContactFaction(c.faction)&&playerDiplomacy.standing(c.faction).dockingAllowed)
    fun factionReparationCost(faction:Int)=if(canContactFaction(faction))playerDiplomacy.reparationCost(faction) else 0
    fun payFactionReparation(faction:Int):Boolean{
        val cost=factionReparationCost(faction)
        if(cost<=0||credits<cost)return false
        val delta=playerDiplomacy.reparation(faction)
        if(delta<=0)return false
        credits-=cost
        reputationNotice(faction,delta,"Компенсация ущерба · "+cost+" кр.")
        soundEvent?.invoke("interface/menu_open.ogg")
        return true
    }
    fun factionRadioMessage(faction:Int):String?{
        if(!canContactFaction(faction))return null
        val standing=playerDiplomacy.standing(faction)
        if(!standing.dockingAllowed)return "Канал открыт. Уничтожайте пиратов в нашем секторе или выплатите компенсацию за ущерб. После восстановления отношений откроются контракты и торговля."
        return when(FactionContract.forFaction(faction)?.let{factionContracts.phase(it)}){
            ContractPhase.AVAILABLE->when(faction){
                0->"М7, ваша регистрация принята. Исполните проверочное поручение согласно протоколу. Условия в разделе «Задания»."
                1->"М7, нам нужны достоверные результаты. Предлагаем поручение для проверки ваших намерений. Условия в разделе «Задания»."
                2->"Капитан, покажите, что на вас можно положиться. Выполните поручение. Условия в разделе «Задания»."
                else->"Мы не требуем присяги. Но доверие должно быть взаимным. Предлагаем поручение; условия в разделе «Задания»."
            }
            ContractPhase.ACTIVE->"Капитан, ваш контракт остаётся в работе. Мы ожидаем результаты."
            ContractPhase.READY->"Капитан M7, результаты готовы к передаче. Вы можете получить награду."
            else->if(canOfferDynamicContracts(faction))"Ваш корабль заслужил доверие. Обычные контракты доступны в разделе «Задания»." else "Ваш корабль остаётся под наблюдением. Торгуйте, выполняйте поручения и помогайте бороться с пиратами. Постоянные контракты откроются при дружелюбии (+10)."
        }
    }
    private var radioSector:String?=null
    private var radioFaction:Int?=null
    private fun updateFactionRadio(){
        if(hp<=0||wormhole.active)return
        val faction=territoryFaction
        if(radioSector==sector&&radioFaction==faction)return
        radioSector=sector;radioFaction=faction
        if(faction==null)return
        val message=factionRadioMessage(faction)?:return
        log("Входящее · "+Catalog.factions[faction].name+" · "+message)
        val phase=FactionContract.forFaction(faction)?.let{factionContracts.phase(it)}
        if(playerDiplomacy.standing(faction).dockingAllowed&&(phase==ContractPhase.AVAILABLE||phase==ContractPhase.READY)){
            storyCampaign.unread=true
            soundEvent?.invoke("interface/menu_open.ogg")
        }
    }
    val playerMiningAllowed get()=territoryFaction?.let{playerDiplomacy.hasAgreement(it,DiplomaticAgreement.MINING)}?:true
    fun requestFactionAgreement(faction:Int,type:DiplomaticAgreement):Boolean{
        if(!canContactFaction(faction)||!playerDiplomacy.requestAgreement(faction,type))return false
        log("Дипломатия: "+Catalog.factions[faction].name+" · "+type.label)
        soundEvent?.invoke("interface/menu_open.ogg");return true
    }
    fun canExchangeIntel(faction:Int)=hp>0&&!battle&&territoryFaction==faction&&
        playerDiplomacy.hasAgreement(faction,DiplomaticAgreement.INTELLIGENCE)&&
        (survey.known(sector).size<survey.all(sector).size||currentSystem.researchSites.any{!research.known(it)})
    fun exchangeFactionIntel(faction:Int):Boolean{
        if(!canExchangeIntel(faction))return false
        survey.discover(sector,1)
        val newSites=currentSystem.researchSites.filter{!research.known(it)}
        research.discover(currentSystem)
        log("Дипломатия: разведданные · "+sector);soundEvent?.invoke("interface/menu_open.ogg")
        newSites.forEach{anomalyDialogue(homeCampaign.discoveryDialogue(it))}
        return true
    }
    private fun observeFactionIntel(contacts:List<TrafficContact>){
        val range=crewRadarRange
        for(c in contacts){
            if(c.hullFraction<=0f||c.phase==TrafficPhase.SERVICE||c.id in 940000..940001||c.id==950000)continue
            if(ShipRadar.detects(c.distance(pose),range)||scoutReported(c.id))factionIntel.observeShip(c.faction,c.civilian,c.modelIndex,c.pirate)
        }
        if(pirateDemand)factionIntel.discoverPirates()
        val player=playerPoint()
        val scouts=scoutTracks().map{it.position}
        fun visible(b:AltairSystem.Body):Boolean{
            val p=TrafficPoint(b.x,b.y,b.z)
            return p.distance(player)<=range+b.radius||scouts.any{p.distance(it)<=ScoutRecon.RANGE_METRES+b.radius}
        }
        currentSystem.stationFaction?.let{f->
            currentSystem.stations.forEachIndexed{i,b->if(visible(b))factionIntel.observeStation(f,currentSystem.stationKind(i).ordinal)}
        }
        PirateBase.inSector(sector)?.let{if(visible(it))factionIntel.discoverPirateBase()}
    }
    fun scoutReported(id:Int)=scoutRecon.knows(sector,id)
    val crewRadarRange get()=ShipRadar.RANGE_METRES*(100+crew.bonus(CrewSkill.RADAR))/100.0*CosmicRegions.sensorFactor(currentSystem.id,playerPoint())
    fun shipIdentified(contact:TrafficContact)=ShipRadar.detects(contact.distance(pose),crewRadarRange)||scoutReported(contact.id)
    fun shipRecognitionRange(id:Int)=if(scoutReported(id))Double.POSITIVE_INFINITY else crewRadarRange
    /** Only contacts detected directly by M7's radar can activate the warning.
     * Scout data and wars between independent factions are informational. */
    fun radarEnemyNearby():Boolean{
        if(battle)return targeting.targets.any{it.hp>0&&ShipRadar.detects(targeting.distance(it).toDouble(),crewRadarRange)}
        return trafficContacts.any{hostileToPlayer(it)&&ShipRadar.combatContact(it,pose,crewRadarRange)}
    }

    /** Live radar estimate, separate from the fixed difficulty of a mission.
     * Mission opponents remain one explicit group even without patrol metadata. */
    fun observedThreatGroups(playerRating:CombatRating=combatRating):List<GroupThreat>{
        if(battle)return ThreatAnalyzer.training(playerRating,targeting.targets.filter{
            ShipRadar.detects(targeting.distance(it).toDouble(),crewRadarRange)
        })
        val contacts=trafficContacts
        val hostileIds=contacts.filter{hostileToPlayer(it)}.map{it.id}.toSet()
        return ThreatAnalyzer.traffic(playerRating,contacts,pose,{it in hostileIds}){id->
            when{
                storyCampaign.owns(id)->1
                convoyCampaign.owns(id)->2
                huntCampaign.owns(id)->3
                contractEnemy(id)->100+(id-1_000_000_000)/20
                else->null
            }
        }
    }
    fun reconstructHomeRoute():Boolean{
        if(!homeCampaign.reconstruct())return false
        log("Миссия: Путь домой · координаты Солнечной системы и чертёж «"+LongRangeJumpDrive.TITLE+"» восстановлены")
        anomalyDialogue(HomeCampaign.FINALE)
        return true
    }
    val jumpDriveAssemblySafe get()=!wormhole.active&&hp>0&&!battle&&pose.speed==0&&motion.thrust==0&&
        !manualCruise&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&
        !mining.active&&!fighters.active&&!repairDrone.active&&(!docking.locked||docking.docked)
    fun canAssembleJumpDrive()=jumpDriveAssemblySafe&&homeCampaign.canAssemble(cargo,warehouse)
    fun assembleJumpDrive():Boolean{
        if(!canAssembleJumpDrive()||!homeCampaign.assemble(cargo,warehouse))return false
        prepareJumpDrive=false;workshop.wake()
        crew.award(CrewMember.SOREN,250L*(100+crew.bonus(CrewSkill.TECHNOLOGY))/100)
        log("Производство: двигатель «"+LongRangeJumpDrive.TITLE+"» изготовлен и установлен · дальность "+jumpRange+" переходов")
        refreshProductionPlan()
        return true
    }
    fun researchSite(body:AltairSystem.Body)=currentSystem.researchSites.firstOrNull{it.body==body}
    fun knownBody(body:AltairSystem.Body)=researchSite(body)?.let{research.known(it)}!=false
    fun researchTitle(site:ResearchSite)=if(research.identified(site,pose,scanner.resolution))site.kind.title else "Неизученная сигнатура"
    fun researchStatus(site:ResearchSite):String=when{
        research.complete(site)->"Изучено · "+site.kind.artifact+" · кристалл №"+homeCampaign.fragmentNumber(site)+"\n"+homeCampaign.progressLabel+
            (WormholeNetwork.destinationName(site)?.let{"\nВыход: "+it+(if(canEnterWormhole(site))" · переход готов" else " · остановитесь в 5–12 км от норы")}?:"")
        relicDecoder.target==site->relicDecoder.phase+" · "+relicDecoder.percent+"%"
        site.kind==ResearchKind.RELIC&&relicDefense.locked(site.systemId)->"Режим защиты · повтор через "+kotlin.math.ceil(relicDefense.visual(site.systemId)!!.remaining).toInt()+" с"
        !research.known(site)->"Не обнаружено"
        !research.identified(site,pose,scanner.resolution)->"Подлетите для распознавания"
        !research.canStudy(site,pose)->"Сближение до 12 км · скорость ≤10 м/с"
        site.kind==ResearchKind.RELIC&&(pose.speed!=0||motion.thrust!=0)->"Остановите корабль и установите тягу 0%"
        energy<studyEnergy->"Недостаточно энергии"
        else->"Готово к исследованию · "+studyEnergy+" Э"+when(site.kind){
            ResearchKind.ION_STORM->" · спокойная зона 10,5–12 км"
            ResearchKind.RELIC->" · расшифровка 12 с"
            else->""
        }
    }
    private fun studyConditions(site:ResearchSite)=site in currentSystem.researchSites&&routeFlightReady&&!manualCruise&&
        !autopilot.active&&!planetRoute.active&&!shipApproach.active&&energy>=studyEnergy&&research.canStudy(site,pose)&&
        (site.kind!=ResearchKind.RELIC||pose.speed==0&&motion.thrust==0&&!relicDefense.locked(site.systemId))
    fun canStudy(site:ResearchSite)=!relicDecoder.active&&studyConditions(site)
    fun study(site:ResearchSite):Boolean{
        if(!canStudy(site))return false
        if(site.kind==ResearchKind.RELIC){
            if(!relicDecoder.start(site))return false
            soundEvent?.invoke("anomalies/relic_scan.ogg")
            log("Реликвия: начата расшифровка древнего сигнала");return true
        }
        return finishResearch(site)
    }
    private fun advanceRelic(dt:Float){
        val site=relicDecoder.target?:return
        if(!studyConditions(site)){cancelRelic();return}
        if(!relicDecoder.advance(dt*(1f+crew.bonus(CrewSkill.ANOMALY_RESEARCH)/100f)))return
        relicDecoder.reset()
        finishResearch(site)
    }
    fun cancelRelic(){
        val site=relicDecoder.target?:return
        relicDecoder.reset()
        relicDefense.trigger(site)
        soundEvent?.invoke("anomalies/relic_defense_charge.ogg")
        log("Реликвия: расшифровка прервана · активирована лазерная защита")
    }
    private fun advanceRelicDefense(dt:Float){
        val site=currentSystem.researchSites.firstOrNull{it.kind==ResearchKind.RELIC}
        if(!relicDefense.advance(dt,site?.systemId)||site==null)return
        val points=mutableListOf<TrafficPoint>()
        fun hit(point:TrafficPoint,apply:()->Unit){
            if(relicDefense.inRange(site,point)){points.add(point);apply()}
        }
        val player=TrafficPoint(pose.x,pose.y,pose.z)
        val encounter=if(battle)targeting.targets.filter{it.hp>0} else emptyList()
        if(hp>0)hit(player){
            combat.relicLaserEffect(pose,site.body,shield>0)
            recovery.onDamage(this)
            val absorbed=minOf(shield,RelicDefense.DAMAGE);shield-=absorbed
            val direction=Vector3((site.body.x-pose.x).toFloat(),(site.body.y-pose.y).toFloat(),(site.body.z-pose.z).toFloat())
            pose.rotation().conjugate().transform(direction)
            applyHullImpact(RelicDefense.DAMAGE-absorbed,direction)
            if(hp==0){combat.missiles.cancelPending(this);combat.npcMissiles.reset();battle=false;stopFlight();log("Реликвия: корабль потерял боеспособность")}
        }
        trafficContacts.filter{it.hullFraction>0f}.forEach{c->hit(c.position){damageTraffic(c.id,RelicDefense.DAMAGE)}}
        val unit=com.astraquor.game.render.ShipScale.WORLD_METRES.toDouble()
        encounter.forEach{c->
            hit(TrafficPoint(c.x*unit,c.y*unit,c.z*unit)){targeting.damage(c.id,RelicDefense.DAMAGE)}
        }
        fun local(c:MiningDroneSnapshot):TrafficPoint{
            val v=pose.rotation().transform(com.badlogic.gdx.math.Vector3(c.x,c.y,c.z))
            return player+TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble())
        }
        fighters.snapshots().forEach{c->hit(local(c.flight)){fighters.damageFighter(this,c.flight.id,RelicDefense.DRONE_DAMAGE)}}
        mining.snapshots().forEach{c->hit(local(c)){mining.damage(c.id,RelicDefense.DRONE_DAMAGE)}}
        scout.snapshots().forEach{c->hit(local(c)){scout.damage(c.id,RelicDefense.DRONE_DAMAGE)}}
        repairDrone.snapshots().forEach{c->hit(local(c.flight)){repairDrone.damage(c.flight.id,RelicDefense.DRONE_DAMAGE)}}
        if(points.isNotEmpty())soundEvent?.invoke("anomalies/relic_defense_pulse.ogg")
        relicDefense.recordBeams(site.systemId,points)
    }
    private fun finishResearch(site:ResearchSite):Boolean{
        if(!studyConditions(site)||!research.finish(site))return false
        awardTechnologyData("A"+site.systemId,4)
        recordFactionContract(FactionContract.SIRAN,1)
        crew.award(CrewMember.SOREN,100L*(100+crew.bonus(CrewSkill.ANALYSIS))/100)
        soundEvent?.invoke("anomalies/crystal_recovered.ogg")
        energy-=studyEnergy
        log("Исследование: "+site.kind.title+" · получен "+site.kind.artifact+" · "+sector)
        log("Миссия: "+homeCampaign.fragmentLabel(site)+" · собрано "+homeCampaign.progress+"/"+HomeCampaign.REQUIRED)
        anomalyDialogue(homeCampaign.studyDialogue(site))
        homeCampaign.milestone()?.let{log("Миссия: "+it);anomalyDialogue(it)}
        return true
    }
    var scanner=ScannerType.BASIC
        private set
    val scannerStock=IntArray(ScannerType.values().size)
    val crewScanRange get()=minOf(crewRadarRange,TacticalSectorMap.identificationRange(scanner.resolution).toDouble()*(100+crew.bonus(CrewSkill.SCAN_RANGE))/100.0*CosmicRegions.sensorFactor(currentSystem.id,playerPoint()))
    val studyEnergy get()=ResearchSite.STUDY_ENERGY*(100-crew.bonus(CrewSkill.RESEARCH))/100
    val scanCost get()=(scanner.cost*(100-upgrades[6].coerceIn(0,10)*3)*(if(deadCampaign.echoUnlocked)85 else 100)/10000*(100-crew.bonus(CrewSkill.SCANNER_EFFICIENCY))/100).coerceAtLeast(1)
    fun restoreScanner(type:ScannerType){scanner=type;installed[6]=type!=ScannerType.BASIC}
    fun buyScanner(type:ScannerType):Boolean{
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.SCANNER,type.ordinal))||type==ScannerType.BASIC||credits<type.price||scannerStock[type.ordinal]>=999)return false
        credits-=type.price;scannerStock[type.ordinal]++;return true
    }
    fun sellScanner(type:ScannerType):Boolean{
        if(type==ScannerType.BASIC||scannerStock[type.ordinal]<=0||credits.toLong()+type.price/2>Int.MAX_VALUE)return false
        scannerStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipScanner(type:ScannerType):Boolean{
        if(battle||type==scanner||scannerStock[type.ordinal]<=0)return false
        if(scannerStock[scanner.ordinal]>=999)return false
        scannerStock[scanner.ordinal]++
        scannerStock[type.ordinal]--
        restoreScanner(type);return true
    }
    fun upgradeScanner():Boolean=upgradeModule(6,false)
    private var pendingInterstellarJump=false
    fun consumeInterstellarJump():Boolean{
        val pending=pendingInterstellarJump;pendingInterstellarJump=false;return pending
    }
    private var queuedInterstellarDestination:String?=null
    val interstellarDestination get()=queuedInterstellarDestination
    fun requestInterstellarJump(destination:String):Boolean{
        if(queuedInterstellarDestination!=null||!prepareInterstellarJump(destination))return false
        queuedInterstellarDestination=destination
        return true
    }
    fun commitInterstellarJump():Boolean{
        val destination=queuedInterstellarDestination?:return false
        queuedInterstellarDestination=null
        if(deckGroupActive){log("АСТРА: "+deckReturnMessage);return false}
        completeInterstellarJump(destination)
        return true
    }
    fun changeSector(destination:String):Boolean{
        if(!prepareInterstellarJump(destination))return false
        return completeInterstellarJump(destination)
    }
    private fun prepareInterstellarJump(destination:String):Boolean{
        if(!canJumpTo(destination))return false
        prioritizeNeighbour(destination)
        if(deckGroupActive){
            if(repairDrone.active)repairDrone.recall()
            if(fighters.active)fighters.recall()
            if(scout.active)scout.recall()
            if(mining.active)mining.recall()
            log("АСТРА: "+deckReturnMessage);return false
        }
        return true
    }
    private fun completeInterstellarJump(destination:String):Boolean{
        val hops=jumpDistanceTo(destination)
        val origin=sector
        val jumpStarted=if(com.astraquor.game.MemoryDiagnostics.active)System.nanoTime() else 0L
        sector=destination;prologue.visit(sector);approachWarning=null;restoreFlight(JumpArrival.pose(GalaxyCatalog.get(origin),GalaxyCatalog.get(destination)))
        pendingInterstellarJump=true
        if(jumpStarted!=0L&&com.astraquor.game.MemoryDiagnostics.active)com.astraquor.game.MemoryDiagnostics.jumpSnapshot=com.astraquor.game.MemoryDiagnostics.JumpSnapshot(
            origin,destination,jumpStarted,(System.nanoTime()-jumpStarted)/1_000_000.0)
        crew.award(CrewMember.CROSS,20L)
        log(if(hops>1)"Дальний прыжок «"+LongRangeJumpDrive.TITLE+"» · "+hops+" переходов · "+destination
            else "Сверхсветовой прыжок: "+destination);return true
    }
    fun resourceContacts()=survey.contacts(sector,pose,productionPlan().raw,cargoHold)
    val navigationContact get()=survey.selected(sector)
    fun navigationBearing():SurveyBearing?=navigationContact?.bearing(pose)
    /** Clearing an ore marker must not interrupt a separate ship/celestial
     * route, a docking manoeuvre or already launched mining drones. */
    fun clearResourceSelection():Boolean{
        if(navigationContact==null)return false
        autopilot.reset(motion)
        survey.clearSelection(sector)
        return true
    }
    fun markResourceTarget(id:Int):Boolean{
        if(wormhole.active||battle||docking.locked||mining.active)return false
        if(navigationContact?.id==id)return true
        if(!survey.select(sector,id))return false
        cancelAutopilot()
        return true
    }
    var faction = 0
    var shipClass = 3
    var external = true
    var battle = false
    var retreatActive=false
        private set
    var retreatCruising=false
        private set
    var retreatStatus=""
        private set
    private var retreatSafeTime=0f
    private var retreatCourseTime=0f
    private var retreatCourse:Vector3?=null
    var sound = true
    var effects = true
    var volume = 50
    var quality = "Высокая"
    var compact = false
    var heading = 0
    var engine=EngineType.BASIC
        private set
    val engineStock=IntArray(EngineType.values().size)
    val flightProfile get()=flightProfileFor(engine)
    fun flightProfileFor(type:EngineType)=type.profile(upgrades[5]).let{p->
        val speedFactor=1f+crew.bonus(CrewSkill.SPEED)/100f
        val turn=1f+crew.bonus(CrewSkill.MANEUVER)/100f
        p.copy(forward=p.forward*speedFactor,reverse=p.reverse*speedFactor,
            acceleration=p.acceleration*(1f+crew.bonus(CrewSkill.ACCELERATION)/100f),
            yaw=p.yaw*turn,pitch=p.pitch*turn,roll=p.roll*turn,angularAcceleration=p.angularAcceleration*turn)
    }
    val motion=FlightMotion()
    val autopilot=ResourceAutopilot()
    val planetRoute=PlanetRoute()
    val shipApproach=ShipApproachPilot()
    val shipRouteContact get()=shipApproach.targetId?.let{id->trafficContacts.firstOrNull{it.id==id}}
    val docking=DockingPilot{index->currentSystem.stations.getOrNull(index)?.name.orEmpty()}
    val dockedStation get()=docking.port?.station?.takeIf{docking.docked&&it in currentSystem.stations.indices}
    private var portSector=""
    private var localPorts:List<TrafficPort> = emptyList()
    fun stationPorts(station:Int):List<TrafficPort>{
        if(portSector!=sector){
            localPorts=if(sector=="Альтаир-7")StationPortLayout.allPorts else FactionTraffic.ports(sector)
            portSector=sector
        }
        return localPorts.filter{it.station==station}
    }
    data class DockOffer(val station:Int,val port:TrafficPort,val distance:Double)
    // A refusal lasts for the entire visit, including subsequent closer
    // approaches. Only an exit beyond the range re-arms the invitation.
    private val declinedDockOffers=mutableSetOf<Int>()
    private fun updateDockInvitations(){
        declinedDockOffers.removeAll{i->currentSystem.stations.getOrNull(i)?.let{DockingPilot.surfaceDistance(it,pose)>DockingPilot.OFFER_RANGE}?:true}
    }
    fun declineDockOffer(station:Int):Boolean{
        val body=currentSystem.stations.getOrNull(station)?:return false
        if(!canOfferDock||!DockingPilot.inOfferRange(body,pose))return false
        declinedDockOffers.add(station);return true
    }
    private val canOfferDock get()=!wormhole.active&&currentSystem.stations.isNotEmpty()&&!battle&&hp>0&&!docking.locked&&
        !mining.active&&!repairDrone.active
    private fun availableDock(station:Int):TrafficPort?{
        val player=TrafficPoint(pose.x,pose.y,pose.z)
        return stationPorts(station).asSequence().filter{PlayerDockGeometry.accepts(it)&&canReserveTrafficPort(it)}
            .minByOrNull{it.approach.distance(player)}
    }
    /** Proximity invitation only: a berth is not booked and no flight
     * command is issued until the player confirms the central HUD action. */
    fun dockingOffer():DockOffer?{
        updateDockInvitations()
        if(!canOfferDock||!playerStationAllowed)return null
        return currentSystem.stations.mapIndexedNotNull{i,body->
            if(i in declinedDockOffers||!DockingPilot.inOfferRange(body,pose))null
            else availableDock(i)?.let{DockOffer(i,it,body.distance(pose))}
        }.minByOrNull{it.distance}
    }
    /** null means accepted; otherwise show the reason. Recheck ownership,
     * proximity and the live berth reservation at the moment of the tap. */
    fun requestDock(station:Int):String?{
        val body=currentSystem.stations.getOrNull(station)?:return "Выберите станцию"
        if(!playerStationAllowed)return "Диспетчер: отказано · отношения с фракцией"
        if(!canOfferDock)return if(mining.active||repairDrone.active)
            "Верните добывающие и ремонтные дроны" else "Стыковка недоступна"
        if(DockingPilot.surfaceDistance(body,pose)>DockingPilot.OFFER_RANGE)return "Подлетите к станции (до 3 км от корпуса)"
        if(!DockingPilot.inOfferRange(body,pose))return "Отойдите от корпуса станции"
        val port=availableDock(station)?:return "Нет свободного дока XL, повторите запрос позже"
        cancelAutopilot()
        if(!docking.reserveForBraking(port))return "Не удалось зарезервировать док"
        motion.stop();approachWarning=null
        log("Диспетчер: разрешение на автостыковку · "+body.name+" · "+port.label)
        return null
    }
    val canRedock:Boolean get(){
        val port=docking.port?:return false
        return hp>0&&!battle&&playerStationAllowed&&docking.canRedock(pose,PlayerDockGeometry.berth(port),PlayerDockGeometry.approach(port))
    }
    fun requestRedock():Boolean{
        val port=docking.port?:return false
        if(!canRedock||!docking.redock(pose,PlayerDockGeometry.berth(port),PlayerDockGeometry.approach(port),poweredFlightProfile()))return false
        motion.stop();declinedDockOffers.remove(port.station)
        log("Диспетчер: повторная стыковка · "+port.label);return true
    }
    fun departDock():Boolean{
        val port=docking.port?:return false
        if(!docking.depart(pose,PlayerDockGeometry.approach(port),poweredFlightProfile()))return false
        declinedDockOffers.add(port.station)
        soundEvent?.invoke("operations/dock_release.ogg")
        log("Диспетчер: отстыковка · "+port.label);return true
    }
    fun abortDock():Boolean{
        val station=docking.port?.station
        val result=docking.abort(pose)
        if(result){station?.let{declinedDockOffers.add(it)};motion.stop();log("Диспетчер: отмена стыковки")}
        return result
    }
    /** Bind saved dock indices to their sector. Legacy untagged saves were
     * exclusively from Altair; accept them there without changing format. */
    fun encodeDocking()=if(docking.locked)currentSystem.id.toString()+"#"+docking.encode() else ""
    fun restoreDocking(value:String){
        if(value.isBlank())return
        val prefix=value.substringBefore('#',"")
        val data=if(prefix.isNotEmpty()){
            if(prefix.toIntOrNull()!=currentSystem.id)return
            value.substringAfter('#')
        }else{
            if(sector!="Альтаир-7")return
            value
        }
        val restored=docking.restore(data,pose,{station,number->
            stationPorts(station).firstOrNull{it.number==number&&PlayerDockGeometry.accepts(it)&&
                (sector=="Альтаир-7"||canReserveTrafficPort(it))}
        },{PlayerDockGeometry.berth(it)})
        if(restored&&docking.docked){
            val contact=PlayerDockGeometry.berth(requireNotNull(docking.port))
            pose=motion.stationPose(pose.copy(x=contact.x,y=contact.y,z=contact.z,speed=0,thrust=0))
            heading=pose.heading;speed=0
        }
    }
    fun restoreWorld(economy:String?,traffic:String?){
        if(economy==null||traffic==null)return
        val candidate=AltairWorld()
        if(candidate.market.restore(economy)&&candidate.restoreTraffic(traffic))altairWorld=candidate
    }
    private val routeFlightReady get()=!wormhole.active&&!docking.locked&&!battle&&!retreatActive&&hp>0&&!mining.active&&!repairDrone.active
    fun canStartShipRoute(id:Int)=routeFlightReady&&trafficContacts.any{it.id==id&&it.hullFraction>0f}
    fun startShipRoute(id:Int):Boolean{
        if(!canStartShipRoute(id))return false
        val contact=trafficContacts.firstOrNull{it.id==id}?:return false
        cancelAutopilot()
        shipApproach.start(contact,motion,shipRecognitionRange(contact.id))
        return true
    }
    val blackHoleField get()=BlackHoleField.local(currentSystem.researchSites,pose)
    private val cometTimeline=CelestialEvents.Timeline()
    private var cometFrame=CelestialEvents.Frame(null,emptyList())
    private val cometGuard=CometApproach.Guard()
    private var cometDustCharge=0.0
    private var cometDustTime=0.0
    internal val cometOverride get()=cometGuard.overridden
    internal val cometStopped get()=cometGuard.phase==CometApproach.Guard.Phase.STOPPED
    internal val cometDanger get()=CometApproach.danger(pose,cometFrame.comets)
    val planetaryDanger get()=CelestialApproach.danger(pose,currentSystem.celestialBodies)
    fun canStartPlanetRoute(body:AltairSystem.Body)=routeFlightReady&&body in currentSystem.bodies&&knownBody(body)&&currentSystem.objects.none{it.body==body&&it.kind.stellar}&&planetRoute.canStart(body,pose,sector)
    fun startPlanetRoute(body:AltairSystem.Body):Boolean{
        if(!canStartPlanetRoute(body))return false
        cancelAutopilot();return planetRoute.start(body,pose,motion,sector)
    }
    fun canStartRoute(ref:RouteBookmark):Boolean{
        if(!ref.valid||ref.sector!=sector||!routeFlightReady)return false
        return when(ref.kind){
            RouteKind.BODY->ref.body?.let{canStartPlanetRoute(it)}==true
            RouteKind.DEPOSIT->ref.deposit(survey)?.depleted==false
        }
    }
    fun startRoute(ref:RouteBookmark):Boolean{
        if(!canStartRoute(ref))return false
        ref.body?.let{return startPlanetRoute(it)}
        val deposit=ref.deposit(survey)?:return false
        cancelAutopilot()
        return survey.select(sector,deposit.id)&&startAutopilot()
    }
    fun toggleBookmark(ref:RouteBookmark):Boolean{
        if(ref.sector!=sector||!ref.valid||ref.body==null&&ref.deposit(survey)==null||ref.body?.let{!knownBody(it)}==true)return false
        return if(ref in routeBookmarks)routeBookmarks.remove(ref) else routeBookmarks.add(ref)
    }
    val mining=MiningFleet()
    val scout=ScoutDrone()
    private val scoutRecon=ScoutRecon()
    private var scoutSweepClock=0f
    fun scoutTracks()=scout.tracks(pose)
    val repairDrone=RepairDrone()
    fun droneRosters()=listOf(mining.integrity,scout.integrity,repairDrone.integrity)
    val canLaunchRepair get()=!wormhole.active&&!manualCruise&&!docking.locked&&warehouse[CargoItem.ARMOR_PANEL.ordinal]>0&&repairDrone.integrity.available>0&&!battle&&hp>0&&(hp<maxHull||armor<maxArmor)&&pose.speed==0&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&!repairDrone.active
    fun toggleRepairDrone():Boolean{
        if(repairDrone.active){repairDrone.recall();return true}
        if(!canLaunchRepair||!repairDrone.start(this))return false
        pose=motion.restoreStopped(pose);log("Ремонтная бригада: выпуск "+RepairDrone.COUNT+" аппаратов");return true
    }
    val fighters=FighterWing()
    val combatRating get()=CombatRatings.player(this)
    fun canLaunchFighters(kind:FighterWing.Kind)=!wormhole.active&&!manualCruise&&!docking.locked&&hp>0&&abs(pose.speed)<=flightProfile.forward&&cruiseIntensity<=.1f&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&interstellarDestination==null&&fighters.available(kind)>0
    /** Explicit orders apply to one airborne class, without recalling other groups. */
    fun canCommandFighterAttack(kind:FighterWing.Kind,id:Int):Boolean{
        if(hp<=0||wormhole.active||cruiseIntensity>.1f||!fighters.hasAttackGroup(kind))return false
        if(battle)return targeting.targets.any{it.id==id&&it.hp>0&&targeting.distance(it)<=FighterWing.OPERATING_RADIUS}
        val c=trafficContacts.firstOrNull{it.id==id}?:return false
        return c.hullFraction>0f&&c.distance(pose)<=FighterWing.OPERATING_RADIUS&&(hostileToPlayer(c)||canDeclareShipThreat(c))
    }
    fun commandFighterAttack(kind:FighterWing.Kind,id:Int):Boolean{
        if(!canCommandFighterAttack(kind,id))return false
        if(!battle&&!hostileToPlayer(id)&&!declareShipThreat(id))return false
        if(!fighters.orderAttack(this,kind,id))return false
        log(kind.label+": приказ атаковать · "+(if(battle)targeting.targets.firstOrNull{it.id==id}?.name else trafficContacts.firstOrNull{it.id==id}?.name).orEmpty())
        return true
    }
    fun toggleFighters(kind:FighterWing.Kind,count:Int=2):Boolean{
        if(!canLaunchFighters(kind)||!FighterWing.validLaunchCount(count,fighters.available(kind))||!fighters.start(this,kind,count))return false
        val group=fighters.groups(kind).last()
        log(kind.label+": звено "+group.id+" · выпуск "+count+" аппаратов");return true
    }
    val canLaunchScout get()=!wormhole.active&&!manualCruise&&!docking.locked&&scout.integrity.available>0&&hp>0&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&!scout.active&&pose.speed==0&&energy>=ScoutDrone.COST
    fun toggleScout():Boolean{
        if(scout.active){scout.recall();return true}
        if(!canLaunchScout)return false
        if(!scout.start(sector,pose,com.astraquor.game.render.ShipScale.sceneMetresPerUnit,survey.all(sector),currentSystem,energy/ScoutDrone.COST))return false
        energy-=ScoutDrone.COST*scout.airborne;log("Разведчики: запуск "+scout.airborne);return true
    }
    fun advanceScout(dt:Float):Boolean{
        scoutRecon.advance(dt,sector)
        if(hp<=0){scout.reset();scoutRecon.clear();return false}
        // Reconnaissance is independent of combat, local navigation and other deck groups.
        val wasActive=scout.active
        scout.updateCarrier(pose)
        val waypoint=scout.advance(dt*(1f+crew.bonus(CrewSkill.SCAN_SPEED)/100f),sector)
        scoutSweepClock+=dt.coerceIn(0f,.1f)
        if(!wasActive)return false
        if(!waypoint&&scout.active&&scoutSweepClock<.25f)return false
        scoutSweepClock=0f
        val unknown=currentSystem.researchSites.filter{!research.known(it)}
        var discovered=0;var reported=0
        for(track in scoutTracks()){
            val origin=track.position
            discovered+=survey.discoverFromScout(sector,origin)
            research.classifyFromScout(currentSystem,FlightMotion.Pose(x=origin.x,y=origin.y,z=origin.z))
            reported=maxOf(reported,scoutRecon.record(sector,origin,trafficContacts))
        }
        val newSites=unknown.filter{research.known(it)}
        recordFactionContract(FactionContract.ELIOR,discovered+newSites.size)
        if(discovered>0||newSites.isNotEmpty()){
            scanned=true
            awardTechnologyData("S"+currentSystem.id,2)
            if(prologueRepairActive){refreshProductionPlan();suggestRepairDeposit()}
        }
        if(newSites.isNotEmpty())crew.award(CrewMember.ASTRA,newSites.size*25L*(100+crew.bonus(CrewSkill.IDENTIFICATION))/100)
        newSites.forEach{anomalyDialogue(homeCampaign.discoveryDialogue(it))}
        if(discovered>0||newSites.isNotEmpty())log("Разведчик: новые данные · "+reported+" кораблей · "+discovered+" месторождений · "+newSites.size+" сигнатур")
        if(!scout.active)log("Разведчики вернулись в ангар")
        return discovered>0||newSites.isNotEmpty()||waypoint||!scout.active
    }
    fun droneLaunchBlock(item:CargoItem):String?{
        if(hp<=0)return "Корабль повреждён"
        if(battle&&item!=CargoItem.PROBE)return "Вылет недоступен в бою"
        if(wormhole.active||docking.locked)return "Дождитесь окончания перехода или стыковки"
        if(pose.speed!=0||manualCruise)return "Остановите М7"
        if(autopilot.active||planetRoute.active||shipApproach.active)return "Отключите автопилот"
        if(item!=CargoItem.PROBE&&(mining.active||fighters.active||repairDrone.active))return "Другая палубная группа в работе"
        return when(item){
            CargoItem.MINING_DRONE->when{
                !playerMiningAllowed->"Требуется разрешение на добычу · Фракции / Дипломатия"
                mining.integrity.available==0->"Нет исправных дронов"
                navigationContact==null->"Выберите разведанный астероид"
                navigationContact?.depleted==true->"Месторождение исчерпано"
                navigationContact?.canDispatchDrones(pose)!=true->"Отойдите от поверхности астероида"
                !mining.hasCapacity(navigationContact,cargoHold)->"Нет выбранной руды или места в трюме"
                else->null
            }
            CargoItem.PROBE->when{
                scout.integrity.available==0->"Нет исправных разведчиков"
                energy<ScoutDrone.COST->"Недостаточно энергии для запуска"
                else->null
            }
            CargoItem.REPAIR_DRONE->when{
                repairDrone.integrity.available==0->"Нет исправных ремонтников"
                warehouse[CargoItem.ARMOR_PANEL.ordinal]<=0->"Нет бронепластин на складе"
                hp>=maxHull&&armor>=maxArmor->"Ремонт не требуется"
                else->null
            }
            else->null
        }
    }
    val canLaunchDrones get()=playerMiningAllowed&&!wormhole.active&&!manualCruise&&!docking.locked&&mining.integrity.available>0&&!battle&&hp>0&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&!mining.active&&pose.speed==0&&navigationContact?.canDispatchDrones(pose)==true&&mining.hasCapacity(navigationContact,cargoHold)
    fun toggleMining():Boolean{
        if(mining.active){mining.recall();return true}
        if(!canLaunchDrones)return false
        val target=navigationContact?:return false
        val result=mining.start(sector,target,pose,com.astraquor.game.render.ShipScale.sceneMetresPerUnit,cargoHold)
        if(result){pose=motion.restoreStopped(pose);log("Добыча: выпуск дронов · "+target.name)}
        return result
    }
    fun manualThrottleInput(){
        manualFlightInput()
        if(!wormhole.active&&!docking.locked&&hp>0&&cometGuard.request(cometDanger?.distance)){
            manualCruise=false
            approachWarning="КОМЕТА · ОПАСНАЯ ЗОНА"
            log("АСТРА: защитное торможение снято вручную. Опасность повреждения щитов, брони и корпуса.")
        }
    }
    fun manualFlightInput(){if(wormhole.active||docking.locked)return;cancelRetreat();cancelFlightRoutes();if(mining.active)mining.recall();if(repairDrone.active)repairDrone.recall()}
    fun advanceMining(dt:Float):Boolean{
        val before=mining.revision
        if(mining.active){
            val target=survey.known(sector).firstOrNull{it.id==mining.targetId}
            if(battle||!playerMiningAllowed)mining.recall()
            if(hp<=0)mining.reset() else mining.advance(dt*(1f+crew.bonus(CrewSkill.MINING)/100f),sector,target,cargoHold,productionPlan().raw){item,count->receiveMinedCargo(item,count)}
            if(mining.revision!=before)log("Добыча: доставлено "+mining.deliverySummary+" · всего "+mining.delivered+" т за операцию")
        }
        return before!=mining.revision
    }

    // The route setting remains separate from the player's manual cruise switch.
    var cruiseEnabled=true
    var manualCruise=false
        private set
    val canStartManualCruise get()=routeFlightReady&&blackHoleField==null&&ionField==null&&pose.speed>=0&&
        availableEnergy(EnergyPriority.ENGINES)>=maxEnergy*.25f
    val cruiseIntensity get()=if(battle&&!retreatCruising)0f else CruiseDrive.effectIntensity(pose.speed,flightProfile.forward,(manualCruise||autopilot.cruising||planetRoute.cruising||retreatCruising))
    private fun cruiseHazard(profile:FlightProfile):String?=CometApproach.limit(pose,CruiseDrive.boostProfile(profile,crew.bonus(CrewSkill.CRUISE)),cometFrame.comets,false)?.name
        ?:ManualCruiseGuard.firstObstacle(pose,profile,survey.all(sector),currentSystem.bodies,trafficContacts)
    /** null is success. Cruise is a real sustained command, not an AP permission. */
    fun toggleManualCruise():String?{
        if(manualCruise){
            manualCruise=false
            log("Круиз: ручное отключение")
            // Preserve the commanded throttle; exitProfile smoothly decelerates to normal speed.
            return null
        }
        if(!routeFlightReady)return "Круиз недоступен во время боя, стыковки, добычи или ремонта"
        if(blackHoleField!=null)return "Круиз недоступен в гравитационном поле"
        if(ionField!=null)return "Круиз недоступен в ионном поле"
        if(pose.speed<0)return "Сначала прекратите движение назад"
        if(!canStartManualCruise)return "Недостаточно энергии для круиза"
        cruiseHazard(poweredFlightProfile())?.let{return "Курс занят: "+it}
        cancelFlightRoutes()
        manualCruise=true
        approachWarning=null
        motion.thrust=100
        log("Круиз: ручное включение")
        return null
    }
    private fun abortManualCruise(reason:String){
        if(!manualCruise)return
        manualCruise=false;motion.stop()
        log("Круиз: "+reason)
    }
    fun startAutopilot():Boolean{
        if(!canStartAutopilot)return false
        manualCruise=false
        if(planetRoute.target!=null)planetRoute.cancel(motion)
        if(shipApproach.targetId!=null)shipApproach.cancel(motion)
        return autopilot.start(sector,navigationContact,pose,motion,battle,hp>0)
    }
    private fun cancelFlightRoutes(){autopilot.cancel(motion);planetRoute.cancel(motion);shipApproach.cancel(motion);if(docking.locked)docking.pause()}
    fun cancelAutopilot(){cancelRetreat();manualCruise=false;cancelFlightRoutes()}
    fun toggleAutopilot():Boolean{if(wormhole.active)return false;if(docking.locked){if(docking.docked)return false;if(docking.paused)return docking.resume();docking.pause();return true};if(autopilot.active||planetRoute.active||shipApproach.active){cancelAutopilot();return true};return startAutopilot()}
    val canStartAutopilot get()=!retreatActive&&!wormhole.active&&!docking.locked&&!mining.active&&!repairDrone.active&&!battle&&hp>0&&navigationContact?.depleted==false
    fun restoreEngine(type:EngineType){engine=type;installed[5]=type!=EngineType.BASIC;motion.profile=flightProfile}
    fun buyEngine(type:EngineType):Boolean{
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.ENGINE,type.ordinal))||type==EngineType.BASIC||credits<type.price||engineStock[type.ordinal]>=999)return false
        credits-=type.price;engineStock[type.ordinal]++;log("Куплен двигатель: "+type.label);return true
    }
    fun sellEngine(type:EngineType):Boolean{
        if(type==EngineType.BASIC||engineStock[type.ordinal]<=0)return false
        engineStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipEngine(type:EngineType):Boolean{
        if(battle||type==engine||engineStock[type.ordinal]<=0)return false
        if(engineStock[engine.ordinal]>=999)return false
        engineStock[engine.ordinal]++
        engineStock[type.ordinal]--
        restoreEngine(type);log("Двигатель: "+type.label);return true
    }
    fun upgradeEngine():Boolean=upgradeModule(5,false)
    var pose=motion.pose()
        private set
    var approachWarning:String?=null
        private set
    private val collisionLatch=ShipCollision.ContactLatch()
    private val ringCollisionField=PlanetRingField.Local()
    private val ringAxes=listOf(TrafficPoint(1.0,0.0,0.0),TrafficPoint(0.0,1.0,0.0),TrafficPoint(0.0,0.0,1.0))
    internal fun shipCollisionObstacles(includePlayer:Boolean=false,includeCombat:Boolean=true,includeTraffic:Boolean=true):List<ShipCollision.Body>{
        val result=mutableListOf<ShipCollision.Body>()
        if(includePlayer&&hp>0)result.add(ShipCollision.player(pose))
        val player=TrafficPoint(pose.x,pose.y,pose.z)
        for(rock in ringCollisionField.sample(currentSystem,player)){
            if(rock.radius<32.0||rock.centre.distance(player)>5000.0)continue
            // Conservative core, not the empty corners of the visual envelope.
            val r=rock.radius*.62
            result.add(ShipCollision.Body(rock.id,"Обломок планетарного кольца",rock.centre,
                ringAxes,TrafficPoint(r,r,r),2*r,NpcFlight.ZERO))
        }
        if(includeTraffic)trafficContacts.forEach{result.add(ShipCollision.traffic(it))}
        if(includeCombat&&battle)targeting.targets.filter{it.hp>0}.forEach{result.add(ShipCollision.combat(it))}
        return result
    }
    internal fun onShipCollision(hit:ShipCollision.Hit){
        val playerHit=hit.moving.id==ShipCollision.PLAYER||hit.other.id==ShipCollision.PLAYER
        val fresh=collisionLatch.fresh(hit)
        if(playerHit&&hp>0){
            if(retreatActive){retreatCourse=null;retreatCruising=false}
            manualCruise=false
            val other=if(hit.moving.id==ShipCollision.PLAYER)hit.other else hit.moving
            pose=motion.restoreStopped(pose);speed=0;heading=pose.heading
            approachWarning="СТОЛКНОВЕНИЕ · "+other.name
            autopilot.block(motion,other.name);planetRoute.block(motion,other.name);shipApproach.block(motion,other.name)
            docking.waitForClearance(approachWarning!!)
            if(fresh)log(approachWarning!!)
        }
        if(!fresh)return
        fun apply(victim:ShipCollision.Body,other:ShipCollision.Body){
            val damage=ShipCollision.damage(hit.speed,victim,other)
            if(damage<=0)return
            when{
                victim.id==ShipCollision.PLAYER&&hp>0->{
                    combat.collisionEffect(this,hit,shield>0)
                    recovery.onDamage(this)
                    val absorbed=minOf(shield,damage);shield-=absorbed
                    hp=(hp-absorbArmor(damage-absorbed)).coerceAtLeast(0)
                    if(hp==0){combat.missiles.cancelPending(this);combat.npcMissiles.reset();battle=false;stopFlight();log("Столкновение: корабль потерял боеспособность")}
                }
                victim.id>=SectorTraffic.FIRST_ID->damageTraffic(victim.id,damage)
                victim.id>0->targeting.damage(victim.id,damage)
            }
        }
        apply(hit.moving,hit.other);apply(hit.other,hit.moving)
    }
    fun advanceFlight(dt:Float){
        cometFrame=cometTimeline.sample(currentSystem,survey.activeSeconds)
        cometGuard.update(sector,cometDanger?.distance)
        if(!cometGuard.overridden){cometDustCharge=0.0;cometDustTime=0.0}
        advanceShipExplosions(dt)
        advanceMissileExplosions(dt)
        advanceCargoTeleports(dt)
        collisionLatch.advance(dt)
        advanceRelic(dt)
        advanceRelicDefense(dt)
        if(wormhole.active){ionStorm.reset();advanceWormhole(dt);return}
        val ion=ionField
        if(manualCruise){
            if(blackHoleField!=null){manualCruise=false;log("Круиз: выход из режима в гравитационном поле")}
            else if(ion!=null){manualCruise=false;log("Круиз: выход из режима в ионном поле")}
            else if(!routeFlightReady||autopilot.active||planetRoute.active||shipApproach.active)abortManualCruise("режим полёта изменён")
            else if(motion.thrust<=0)manualCruise=false
            else if(availableEnergy(EnergyPriority.ENGINES)<maxEnergy*.12f)abortManualCruise("недостаточно энергии")
        }
        if(hp<=0){cancelRetreat();ionStorm.reset();pose=motion.restoreStopped(pose);speed=0;return}
        applyIonDischarge(ion,dt)
        updateDockInvitations()
        val brakingDock=docking.phase==DockingPilot.Phase.BRAKING
        if(docking.locked&&!brakingDock){
            val phase=docking.phase
            val before=pose
            val next=docking.advance(dt,before){candidate->
                val asteroid=AsteroidApproach.firstIntersection(before,candidate,survey.all(sector))
                val port=docking.port
                val station=port?.let{currentSystem.stations.getOrNull(it.station)}
                val corridor=port!=null&&DockingPilot.inReservedCorridor(before,candidate,
                    PlayerDockGeometry.berth(port),PlayerDockGeometry.approach(port))
                val bodies=if(corridor&&station!=null)currentSystem.bodies.filterNot{it==station} else currentSystem.bodies
                val celestial=CelestialApproach.firstIntersection(before,candidate,bodies)
                val h=ShipCollision.firstHit(ShipCollision.player(before),ShipCollision.player(candidate),shipCollisionObstacles(),dt)
                if(h!=null&&(asteroid==null||h.fraction<=asteroid.fraction)&&(celestial==null||h.fraction<=celestial.fraction)){
                    h.other.name
                }else celestial?.body?.name?:asteroid?.deposit?.name
            }
            pose=motion.stationPose(next);heading=pose.heading;speed=pose.speed
            if(phase!=docking.phase){
                if(docking.docked)log("Стыковка завершена · "+docking.stationName)
                else if(!docking.locked)log("Диспетчер: выход из зоны дока")
            }
            return
        }
        if(mining.active||repairDrone.active||(retreatActive&&fighters.active)){
            if(retreatActive){retreatStatus="ВОЗВРАТ АППАРАТОВ";retreatCruising=false}
            pose=motion.restoreStopped(pose);heading=pose.heading;speed=0;return
        }
        val normal=poweredFlightProfile()
        motion.profile=CruiseDrive.exitProfile(normal,pose.speed)
        val before=pose
        val gravity=BlackHoleField.local(currentSystem.researchSites,before)
        val cruisePower=gravity==null&&ion==null&&availableEnergy(EnergyPriority.ENGINES)>=maxEnergy*(if((autopilot.cruising||planetRoute.cruising||retreatCruising)).12f else .25f)
        if(brakingDock)motion.stop()
        else if(retreatActive)commandRetreat(dt,normal,cruisePower)
        else{
            if(manualCruise){
                val hazard=cruiseHazard(normal)
                if(hazard!=null){
                    // For a planet, exit cruise and keep approaching at
                    // ordinary speed; the envelope governor handles braking.
                    if(currentSystem.celestialBodies.any{it.name==hazard&&CelestialApproach.isPlanetEnvelope(it)}){
                        manualCruise=false;log("Круиз: безопасное сближение · "+hazard)
                    }else abortManualCruise("препятствие · "+hazard)
                    approachWarning="Торможение круиза · "+hazard
                }else motion.profile=CruiseDrive.boostProfile(normal,crew.bonus(CrewSkill.CRUISE))
            }
            if(autopilot.active)autopilot.command(sector,navigationContact,before,motion,survey.all(sector),battle,hp>0,normal,cruiseEnabled&&cruisePower)
            if(planetRoute.active)planetRoute.command(sector,before,motion,survey.all(sector),battle,hp>0,normal,cruiseEnabled&&cruisePower)
            if(shipApproach.active){
                if(!routeFlightReady)shipApproach.cancel(motion)
                else {
                    val following=(convoyCampaign.escorting&&convoyCampaign.owns(shipRouteContact?.id?:-1))||localBattleContracts().any{c->c.kind==DynamicContracts.Kind.ESCORT&&c.battleState!!.civilianHull.indices.any{battleContactId(c,false,it)==shipRouteContact?.id}}
                    val boost=following&&cruiseEnabled&&cruisePower&&(shipRouteContact?.velocity?.length()?:0.0)>normal.forward
                    val profile=if(boost)CruiseDrive.boostProfile(normal,crew.bonus(CrewSkill.CRUISE)) else CruiseDrive.exitProfile(normal,before.speed)
                    motion.profile=profile
                    shipApproach.command(shipRouteContact,before,motion,profile,shipRecognitionRange(shipRouteContact?.id?:-1),survey.all(sector),currentSystem.stations,following)
                }
            }
        }
        val reverse=before.speed<0||(before.speed==0&&motion.thrust<0)
        val limit=CelestialApproach.approachLimit(before,motion.profile,currentSystem.celestialBodies,reverse,
            currentSystem.researchSites.filter{it.kind==ResearchKind.BLACK_HOLE||it.kind==ResearchKind.ION_STORM}.map{it.body})
        val deliberateCometApproach=cometGuard.overridden&&!retreatActive&&!brakingDock&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&!manualCruise
        val cometLimit=if(deliberateCometApproach)null else CometApproach.limit(before,motion.profile,cometFrame.comets,reverse)
        val cometLimiting=cometLimit!=null&&(abs(before.speed)>cometLimit.speed||abs(motion.thrust)/100f*(if(reverse)motion.profile.reverse else motion.profile.forward)>cometLimit.speed)
        if(cometLimiting&&cometLimit!=null){
            manualCruise=false
            if(approachWarning?.contains("Комета")!=true)log("АСТРА: опасное сближение с кометой · защитное торможение")
            approachWarning="ТОРМОЖЕНИЕ · "+cometLimit.name
            if(cometLimit.speed<=1f&&abs(before.speed)<=1){
                motion.stop()
                if((cometDanger?.distance?:Double.MAX_VALUE)<=CometApproach.REARM_DISTANCE){
                    if(!cometStopped)log("АСТРА: защитная остановка. Повторный ввод тяги отключит защиту.")
                    cometGuard.stop()
                    autopilot.block(motion,cometLimit.name);planetRoute.block(motion,cometLimit.name);shipApproach.block(motion,cometLimit.name)
                }
            }
        }
        val commanded=abs(motion.thrust)/100f*(if(reverse)motion.profile.reverse else motion.profile.forward)
        val limiting=limit!=null&&(commanded>limit.speed||abs(before.speed)>limit.speed)
        if(limiting&&limit!=null){
            approachWarning="ТОРМОЖЕНИЕ · "+limit.body.name
            if(limit.speed==0f&&abs(before.speed)<=1)motion.stop()
        }
        var next=motion.advance(dt,autoLevel=!retreatActive&&!brakingDock&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&hp>0,
            speedLimit=minOf(limit?.speed?:Float.POSITIVE_INFINITY,gravity?.speedLimit(normal,reverse)?:Float.POSITIVE_INFINITY,cometLimit?.speed?:Float.POSITIVE_INFINITY))
        // Station keeping and route controllers compensate the field. Manual
        // motion has a bounded inward drift, swept against all solid objects.
        if(gravity!=null&&!brakingDock&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&motion.thrust!=0){
            val drift=gravity.drift(next,dt)
            next=motion.displace(drift.x,drift.y,drift.z)
        }
        val hit=AsteroidApproach.firstIntersection(before,next,survey.all(sector))
        val celestial=CelestialApproach.firstIntersection(before,next,currentSystem.bodies)
        val shipImpact=ShipCollision.firstHit(ShipCollision.player(before),ShipCollision.player(next),shipCollisionObstacles(),dt)
        val cometHit=CometApproach.firstIntersection(before,next,cometFrame.comets,dt,if(deliberateCometApproach)CometApproach.CORE_CLEARANCE else CometApproach.CLEARANCE)
        val cometFirst=cometHit!=null&&(hit==null||cometHit.fraction<=hit.fraction)&&(celestial==null||cometHit.fraction<=celestial.fraction)&&(shipImpact==null||cometHit.fraction<=shipImpact.fraction)
        val shipFirst=shipImpact!=null&&(hit==null||shipImpact.fraction<=hit.fraction)&&(celestial==null||shipImpact.fraction<=celestial.fraction)
        if(cometFirst&&cometHit!=null){
            val f=(cometHit.fraction-.0001).coerceAtLeast(0.0)
            pose=motion.restoreStopped(next.copy(x=before.x+(next.x-before.x)*f,y=before.y+(next.y-before.y)*f,z=before.z+(next.z-before.z)*f))
            manualCruise=false
            if(deliberateCometApproach){
                val damage=(7000+abs(before.speed)*2).coerceAtMost(30_000)
                applyCometDamage(cometHit.comet,damage)
                approachWarning="СТОЛКНОВЕНИЕ · "+cometHit.name
                log("АСТРА: столкновение с ядром кометы")
            }else{
                cometGuard.stop()
                approachWarning="ТОРМОЖЕНИЕ · "+cometHit.name
                log("АСТРА: защитная остановка. Повторный ввод тяги отключит защиту.")
            }
            autopilot.block(motion,cometHit.name);planetRoute.block(motion,cometHit.name);shipApproach.block(motion,cometHit.name)
        }else if(shipFirst&&shipImpact!=null){
            val f=(shipImpact.fraction-.0001).coerceAtLeast(0.0)
            pose=motion.restoreStopped(next.copy(x=before.x+(next.x-before.x)*f,y=before.y+(next.y-before.y)*f,z=before.z+(next.z-before.z)*f))
            onShipCollision(shipImpact)
        }else if(celestial!=null&&(hit==null||celestial.fraction<=hit.fraction)){
            val f=(celestial.fraction-.0001).coerceAtLeast(0.0)
            pose=motion.restoreStopped(next.copy(x=before.x+(next.x-before.x)*f,y=before.y+(next.y-before.y)*f,z=before.z+(next.z-before.z)*f))
            manualCruise=false
            approachWarning="Граница сближения · "+celestial.body.name
            autopilot.block(motion,celestial.body.name);planetRoute.block(motion,celestial.body.name);shipApproach.block(motion,celestial.body.name)
        }else if(hit!=null){
            val f=(hit.fraction-0.0001).coerceAtLeast(0.0)
            pose=motion.restoreStopped(next.copy(x=before.x+(next.x-before.x)*f,y=before.y+(next.y-before.y)*f,z=before.z+(next.z-before.z)*f))
            manualCruise=false
            approachWarning="Защитное торможение · "+hit.deposit.name
            autopilot.block(motion,hit.deposit.name);planetRoute.block(motion,hit.deposit.name);shipApproach.block(motion,hit.deposit.name)
        }else{
            pose=next
            if(!limiting&&!cometLimiting&&absSpeedAboveWarning())approachWarning=null
        }
        if(cometGuard.overridden&&hp>0){
            val exposure=CometApproach.exposure(pose,cometFrame.comets)
            if(exposure!=null){
                val step=dt.coerceIn(0f,.1f).toDouble()
                cometDustTime+=step;cometDustCharge+=exposure.rate*step
                approachWarning="КОМЕТА · ОПАСНАЯ ЗОНА"
                if(cometDustTime>=.45){
                    val damage=cometDustCharge.toInt()
                    cometDustCharge-=damage;cometDustTime=0.0
                    applyCometDamage(exposure.comet,damage)
                }
            }else{cometDustCharge=0.0;cometDustTime=0.0}
        }
        if(brakingDock){
            if(celestial!=null||hit!=null||shipFirst||cometFirst)docking.waitForClearance(approachWarning?:"Препятствие")
            if(pose.speed==0&&!docking.paused){
                pose=motion.restoreStopped(pose)
                val port=docking.port
                if(port==null||!docking.start(port,pose,currentSystem.stations[port.station],
                        PlayerDockGeometry.berth(port),PlayerDockGeometry.approach(port),normal)){
                    docking.block("Небезопасная точка подхода · отмените стыковку")
                }
            }
        }else autopilot.validateArrival(sector,navigationContact,pose,motion)
        heading=pose.heading;speed=pose.speed
    }
    private fun applyCometDamage(comet:CelestialEvents.Comet,damage:Int){
        if(damage<=0||hp<=0)return
        recovery.onDamage(this)
        val v=Vector3((comet.position.x-pose.x).toFloat(),(comet.position.y-pose.y).toFloat(),(comet.position.z-pose.z).toFloat()).nor()
        pose.rotation().conjugate().transform(v)
        if(v.len2()<.001f)v.set(0f,0f,1f)
        val absorbed=minOf(shield,damage)
        if(absorbed>0){shield-=absorbed;combat.cometDustEffect(v,true)}
        if(damage>absorbed){
            val spot=applyHullImpact(damage-absorbed,v)
            combat.cometDustEffect(v,false,spot,absorbed==0)
        }
        if(hp==0){combat.missiles.cancelPending(this);combat.npcMissiles.reset();battle=false;stopFlight();log("Комета: корабль потерял боеспособность")}
    }
    private fun applyIonDischarge(field:IonStormField.Local?,dt:Float){
        val pulse=ionStorm.advance(field,dt)?:return
        val body=field?.site?.body?:return
        val energyLost=minOf(energy,pulse.energy).coerceAtLeast(0)
        val shieldLost=minOf(shield,pulse.shield).coerceAtLeast(0)
        soundEvent?.invoke("anomalies/ion_discharge.ogg")
        if(shieldLost>0)soundEvent?.invoke("anomalies/ion_shield_interference.ogg")
        energy-=energyLost;shield-=shieldLost
        if(shieldLost>0)recovery.onDamage(this)
        if(energyLost>0||shieldLost>0)combat.ionEffect(pose,body,shieldLost>0)
    }
    private fun advanceWormhole(dt:Float){
        if(hp<=0){wormhole.reset();pose=motion.restoreStopped(pose);speed=0;return}
        val frame=wormhole.advance(dt)?:return
        val arrival=frame.arrival
        if(arrival!=null){
            soundEvent?.invoke("anomalies/wormhole_exit.ogg")
            sector=GalaxyCatalog.systems[arrival.systemId].name
            research.discover(currentSystem)
            survey.clearSelection(sector);declinedDockOffers.clear();collisionLatch.reset()
            approachWarning=null
            log("Пространственный переход завершён · "+sector+" · выход в 9 км от норы")
        }else{
            val asteroid=AsteroidApproach.firstIntersection(pose,frame.pose,survey.all(sector))
            val celestial=CelestialApproach.firstIntersection(pose,frame.pose,currentSystem.bodies)
            val impact=ShipCollision.firstHit(ShipCollision.player(pose),ShipCollision.player(frame.pose),shipCollisionObstacles(),dt)
            if(asteroid!=null||celestial!=null||impact!=null){
                wormhole.reset();pose=motion.restoreStopped(pose);speed=0
                impact?.let{onShipCollision(it)}
                approachWarning="ТОРМОЖЕНИЕ · переход прерван"
                log("Кротовая нора: путь перекрыт")
                return
            }
        }
        pose=motion.stationPose(frame.pose);heading=pose.heading;speed=pose.speed
    }
    private fun absSpeedAboveWarning()=kotlin.math.abs(pose.speed)>10
    fun stopFlight(){cancelRelic();if(wormhole.active){if(wormhole.cancel()){pose=motion.restoreStopped(pose);speed=0;log("Кротовая нора: переход отменён")};return};cancelAutopilot();if(mining.active)mining.recall();if(repairDrone.active)repairDrone.recall();motion.stop()}
    var scanned = false
    var mined = 0
    val targeting=Targeting().apply{onDestroyed={victim->
        emitShipExplosion(victim.x.toDouble()*ShipScale.WORLD_METRES,victim.y.toDouble()*ShipScale.WORLD_METRES,victim.z.toDouble()*ShipScale.WORLD_METRES,
            ShipScale.ship(victim.faction,victim.shipClass).lengthMeters.toFloat(),victim.yaw,victim.pitch,energyBurst=victim.shipClass>=3,combatTarget=victim)
    }}
    val enemyHp get()=targeting.selected?.hp?:0
    val combat=BattleDirector().apply{
        missiles.onSelfDestruct={fx->missileSelfDestruct(sector,fx)}
        npcMissiles.onSelfDestruct={fx->missileSelfDestruct(sector,fx)}
    }
    val turretSlots=WeaponLayout.defaults.map<TurretType,TurretType?>{it}.toMutableList()
    val turretStock=IntArray(TurretType.values().size)
    val missileCells=MutableList<MissileType?>(8){MissileType.STANDARD}
    val missileStock=IntArray(MissileType.values().size){if(it==MissileType.STANDARD.ordinal)16 else 0}
    var selectedMissile=MissileType.STANDARD
    var missileSalvo=false
    var autoMissiles=false
    fun missileTotal(type:MissileType)=missileStock[type.ordinal]+missileCells.count{it==type}
    fun selectMissile(type:MissileType):Boolean{
        if(missileTotal(type)==0)return false
        selectedMissile=type
        combat.missiles.prepare(this,battle)
        return true
    }
    internal fun prepareMissiles(){combat.missiles.prepare(this,false)}
    fun buyMissile(type:MissileType,count:Int=1):Boolean{
        if(!techAllowed(M7Tech.missile(type))||count !in 1..8||credits<type.price*count||missileStock[type.ordinal]>9999-count)return false
        credits-=type.price*count;missileStock[type.ordinal]+=count;return true
    }
    fun sellMissile(type:MissileType):Boolean{
        if(missileStock[type.ordinal]<=0)return false
        missileStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun loadMissile(cell:Int,type:MissileType):Boolean{
        if(battle||cell !in missileCells.indices||missileCells[cell]==type||missileStock[type.ordinal]<=0)return false
        missileCells[cell]?.let{missileStock[it.ordinal]++}
        missileStock[type.ordinal]--;missileCells[cell]=type;return true
    }
    fun unloadMissile(cell:Int):Boolean{
        if(battle)return false
        val old=missileCells.getOrNull(cell)?:return false
        missileStock[old.ordinal]++;missileCells[cell]=null;return true
    }
    fun refillMissiles():Int{
        if(battle)return 0
        return missileCells.indices.count{missileCells[it]==null&&loadMissile(it,selectedMissile)}
    }

    fun buyTurret(type:TurretType):Boolean{
        if(!techAllowed(M7Tech.turret(type))||credits<type.price)return false
        credits-=type.price;turretStock[type.ordinal]++;log("Куплена турель: "+type.label);return true
    }
    fun equipTurret(slot:Int,type:TurretType):Boolean{
        if(!WeaponLayout.compatible(slot,type)||turretStock[type.ordinal]<=0||turretSlots[slot]==type)return false
        turretSlots[slot]?.let{turretStock[it.ordinal]++}
        turretStock[type.ordinal]--;turretSlots[slot]=type;combat.turrets.configure(turretSlots)
        log("Турель "+(slot+1)+": "+type.label);return true
    }
    fun removeTurret(slot:Int):Boolean{
        val old=turretSlots.getOrNull(slot)?:return false
        turretStock[old.ordinal]++;turretSlots[slot]=null;combat.turrets.configure(turretSlots);return true
    }
    val needsRepair get()=hp<maxHull||armor<maxArmor||shield<maxShield||energy<maxEnergy
    fun restoreFlight(p:FlightMotion.Pose){
        wormhole.reset();ionStorm.reset();cancelRelic();cancelRetreat();manualCruise=false
        declinedDockOffers.clear();collisionLatch.reset()
        docking.reset();autopilot.reset(motion);planetRoute.cancel(motion);shipApproach.cancel(motion)
        mining.reset();scout.reset();scoutRecon.clear();fighters.reset();repairDrone.reset()
        pose=motion.restoreStopped(p);heading=pose.heading;speed=0
    }
    /** Direct arrival at a real campaign anomaly, exclusively from the
     * separate test save. It uses the normal simulation and research ledger. */
    fun prepareAnomalyTest(site:ResearchSite,testMode:Boolean,repeatStudy:Boolean=false):Boolean{
        if(!testMode)return false
        val system=GalaxyCatalog.systems.getOrNull(site.systemId)?:return false
        if(site !in system.researchSites||!repairForTest())return false
        sector=system.name
        survey.clearSelection(sector)
        research.discover(system)
        if(repeatStudy&&research.clearTestStudy(site))homeCampaign.reset()
        val distance=if(site.kind==ResearchKind.ION_STORM)IonStormField.OBSERVE_DISTANCE else 9_000.0
        val body=site.body
        // Identity attitude faces +Z; spawn on the near side of the object.
        restoreFlight(FlightMotion.Pose(x=body.x,y=body.y,z=body.z-body.radius-distance))
        relicDefense.clear(site.systemId)
        approachWarning=null;external=true
        log("Полигон: "+site.kind.title+" · "+system.name)
        return true
    }
    /** Explicit preview flight only in the isolated test save, never in campaign. */
    fun prepareObjectTest(entry:SpaceObjectCatalog.Entry,testMode:Boolean):Boolean{
        if(!testMode||!repairForTest())return false
        val target=when(entry.kind){
            SpaceObjectCatalog.Kind.SHIP_WRECK->{
                val point=TrafficPoint(pose.x,pose.y,pose.z+2600.0)
                val existing=wreckField.all(currentSystem.id).firstOrNull{it.kind==WreckField.Kind.SHIP&&it.faction==entry.variant&&it.name=="Образец полигона"}
                if(existing!=null)existing.position else{
                    if(wreckField.ship(currentSystem.id,"Образец полигона",point,320f,entry.variant,0f,10f)==null)return false
                    point
                }
            }
            SpaceObjectCatalog.Kind.STATION_RUIN->{
                val w=GalaxyCatalog.systems.asSequence().flatMap{wreckField.all(it.id).asSequence()}
                    .firstOrNull{it.kind==WreckField.Kind.STATION}?:return false
                sector=GalaxyCatalog.systems[w.sector].name;w.position
            }
            SpaceObjectCatalog.Kind.ASTEROID->{
                val rock=survey.all(sector).firstOrNull{it.id==entry.variant}?:return false
                TrafficPoint(rock.x,rock.y,rock.z)
            }
            SpaceObjectCatalog.Kind.PIRATE_BASE->{
                sector=PirateBase.SECTOR
                val b=PirateBase.body;TrafficPoint(b.x,b.y,b.z)
            }
        }
        val distance=if(entry.kind==SpaceObjectCatalog.Kind.PIRATE_BASE)20000.0 else 2600.0
        survey.clearSelection(sector)
        restoreFlight(FlightMotion.Pose(x=target.x,y=target.y,z=target.z-distance))
        approachWarning=null;external=true
        log("Полигон: "+entry.title+" · "+sector)
        return true
    }
    /** The same real Vega station is inspected in the isolated flight sandbox. */
    fun prepareStationTest(index:Int,testMode:Boolean,stationSector:String=VegaStations.SECTOR):Boolean{
        if(!testMode)return false
        val position=when(stationSector){
            VegaStations.SECTOR->VegaStations.inspectionPose(index)
            SiriusStations.SECTOR->SiriusStations.inspectionPose(index)
            OrionStations.SECTOR->OrionStations.inspectionPose(index)
            else->null
        }?:return false
        if(!repairForTest())return false
        sector=stationSector
        survey.clearSelection(sector)
        restoreFlight(position)
        approachWarning=null;external=true
        log("Полигон: "+currentSystem.stations[index].name+" · "+sector)
        return true
    }
    /** Training recovery deliberately preserves credits, equipment and progress. */
    fun repairForTest():Boolean{
        if(wormhole.active||docking.locked)return false
        if(repairDrone.active){repairDrone.recall();return false}
        if(fighters.active){fighters.recall();return false}
        if(scout.active){scout.recall();return false}
        if(mining.active){mining.recall();return false}
        if(battle&&hp>0)return false
        battle=false
        hp=maxHull;armor=maxArmor;shield=maxShield;energy=maxEnergy;recovery.reset();hullDamage.clear()
        shipExplosionFx.clear();shipExplosionSector="";missileExplosionFx.clear();missileExplosionSector=""
        restoreFlight(pose)
        queue.clear();combat.begin();combat.turrets.configure(turretSlots)
        log("Полигон: корабль полностью восстановлен")
        return true
    }
    fun beginBattle(missileTrial:Boolean=false,individual:Boolean=false){
        if(wormhole.active||docking.locked)return
        if(battle)return
        if(hp<=0&&!repairForTest())return
        if(repairDrone.active)repairDrone.recall()
        if(mining.active)mining.recall()
        cancelAutopilot()
        val auto=combat.automatic
        targeting.begin(pose,missileTrial,individual);combat.begin();combat.automatic=auto;combat.turrets.configure(turretSlots);queue.clear();battle=true
    }
    /** Only StateStore invokes this for a new normal campaign; test fixtures and old saves keep their loadout. */
    fun initializePrologue(){
        prologue.start();technology.reset();fighters.resetMarks()
        sector=PrologueProgress.START_SECTOR
        restoreFlight(motion.restoreStopped(pose));speed=0
        credits=0
        hp=PrologueProgress.initialHull(maxHull);armor=maxArmor*55/100;shield=0;energy=maxEnergy/2
        recovery.reset();reconcileHullDamage()
        cargo.fill(0);warehouse.fill(0)
        warehouse[CargoItem.ARMOR_PANEL.ordinal]=PrologueProgress.START_PLATES
        for(roster in droneRosters())for(i in 0 until roster.count)roster.restore(i,if(i==0)roster.maxHull else 0)
        for(kind in FighterWing.Kind.values())for(i in 0 until FighterWing.COUNT_PER_KIND)
            fighters.restoreHull(kind,i,if(kind==FighterWing.Kind.LIGHT&&i<2)kind.maxHull else 0)
        turretSlots.indices.forEach{i->turretSlots[i]=if(i in listOf(0,1,6,7))WeaponLayout.defaults[i] else null}
        combat.turrets.configure(turretSlots)
        missileCells.indices.forEach{i->missileCells[i]=if(i<4)MissileType.STANDARD else null}
        missileStock.fill(0);missileStock[MissileType.STANDARD.ordinal]=4
        journal.clear();log("Главная миссия: Путь домой");log("АСТРА: аварийное прибытие · "+sector)
        refreshProductionPlan()
    }
    fun techAllowed(requirement:TechRequirement?)=!prologue.active||technology.permits(requirement)
    fun techBlock(requirement:TechRequirement?)=if(requirement!=null&&!techAllowed(requirement))"Требуется исследование: "+requirement.label else null
    fun equipmentTechAllowed(key:M7Recycling.Key)=techAllowed(M7Tech.equipment(key))
    fun productTechAllowed(item:CargoItem)=techAllowed(M7Tech.product(item))
    fun awardTechnologyData(key:String,amount:Int){
        if(prologue.active&&technology.observe(key,amount))log("Лаборатория М7 · научные очки +"+amount)
    }
    // Each page acknowledges only its own discoveries; persist with the campaign.
    private val commandNewsSeen=mutableSetOf<String>()
    private fun commandNewsTokens(page:String):Set<String> = buildSet{
        if(page=="Задания")for(id in 0..6)if(campaignVisible(id)&&(if(id==0)!homeCampaign.completed else !campaignCompleted(id)))add("mission:$id")
        if(page=="Фракции"&&prologue.active)for(id in 0..3)if(prologue.factionKnown(id))add("faction:$id")
        if(page=="Двигатели"&&homeCampaign.blueprintUnlocked)add("horizon")
        if(prologue.active){
            if(page=="Лаборатория"&&prologue.laboratoryUnlocked)add("laboratory")
            for(track in TechTrack.values()){
                val pages=when(track){
                    TechTrack.WEAPONS->listOf("Вооружение","Ракеты")
                    TechTrack.DEFENSE->listOf("Генераторы щитов","Бронепластины")
                    TechTrack.PROPULSION->listOf("Двигатели")
                    TechTrack.ENERGY->listOf("Реакторы")
                    TechTrack.SENSORS->listOf("Модули","Сканеры")
                    TechTrack.AVIATION->listOf("Модернизация авиации","Ангарные отсеки")
                }
                if(page in pages||page=="Бортовой ИИ"||page=="Лаборатория")
                    for(level in 2..technology.level(track))add("$page:${track.name}:$level")
            }
        }
    }
    fun commandNews(page:String):Boolean=commandNewsTokens(page).any{it !in commandNewsSeen}||
        page=="Задания"&&(storyCampaign.unread||dynamicContracts.hasUnread())
    fun markCommandNewsViewed(page:String){
        if(page!="Задания")commandNewsSeen.addAll(commandNewsTokens(page))
        else storyCampaign.unread=false
    }
    fun missionNews(id:Int)=campaignVisible(id)&&(if(id==0)!homeCampaign.completed else !campaignCompleted(id))&&"mission:$id" !in commandNewsSeen
    fun markMissionViewed(id:Int){if(id in 0..6&&campaignVisible(id))commandNewsSeen.add("mission:$id")}
    fun encodeCommandNews()=commandNewsSeen.sorted().joinToString("|")
    fun restoreCommandNews(raw:String?){
        commandNewsSeen.clear()
        raw?.split('|')?.filter{it.isNotBlank()&&it.length<100}?.take(300)?.let{commandNewsSeen.addAll(it)}
    }
    fun canStartTechnology(track:TechTrack)=prologue.active&&prologue.laboratoryUnlocked&&workshopReady&&technology.active==null&&
        technology.level(track)<track.maxLevel&&technology.data>=technology.cost(track)
    fun startTechnology(track:TechTrack):Boolean{
        if(!canStartTechnology(track)||!technology.start(track))return false
        log("Лаборатория М7 · начато исследование: "+track.label+" · уровень "+(technology.level(track)+1))
        return true
    }
    /** Old prologue saves keep already acquired equipment, upgrades and orders. */
    fun restoreTechnology(raw:String?){
        if(technology.restore(raw)||!prologue.active)return
        survey.generatedSectors.filter{survey.resolution(it)>0}.forEach{name->GalaxyCatalog.find(name)?.let{technology.observe("S"+it.id,2)}}
        research.entries.forEach{technology.observe("A"+it.systemId,4)}
        (0..3).filter{prologue.factionKnown(it)}.forEach{technology.observe("F"+it,2)}
        M7EquipmentBlueprints.all.filter{M7EquipmentBlueprints.count(this,it.key)>0||equipmentOrder==it.key}.forEach{technology.grant(M7Tech.equipment(it.key))}
        turretSlots.filterNotNull().forEach{technology.grant(M7Tech.turret(it))}
        listOf(2 to armorPlate.ordinal,3 to shieldGenerator.ordinal,4 to reactor.ordinal,5 to engine.ordinal,6 to scanner.ordinal)
            .forEach{(index,ordinal)->technology.grant(M7Tech.equipment(M7EquipmentBlueprints.moduleKey(index,ordinal)))}
        upgrades.indices.forEach{index->if(upgrades[index]>0)technology.grant(M7Tech.upgrade(index,upgrades[index]))}
        listOf(9,10).filter{installed[it]}.forEach{technology.grant(M7Tech.equipment(M7Recycling.Key(M7Recycling.Source.LEGACY,it)))}
        MissileType.values().filter{missileTotal(it)>0}.forEach{technology.grant(M7Tech.missile(it))}
        CargoItem.values().filter{cargo[it.ordinal]>0||warehouse[it.ordinal]>0||productionGoals[it.ordinal]>0}.forEach{technology.grant(M7Tech.product(it))}
        workshop.jobs.filterNotNull().forEach{technology.grant(M7Tech.product(it.item))}
        if(fighters.total(FighterWing.Kind.HEAVY)>0)technology.grant(M7Tech.product(CargoItem.HEAVY_FIGHTER))
        FighterWing.Kind.values().forEach{technology.grant(TechRequirement(TechTrack.AVIATION,fighters.mark(it)))}
    }
    val prologueRepairActive get()=when(prologue.stage){
        PrologueProgress.Stage.SCAN,PrologueProgress.Stage.MINE,PrologueProgress.Stage.PIRATES,PrologueProgress.Stage.SALVAGE,PrologueProgress.Stage.RESTORE->true
        else->false
    }
    val prologueRepairPlates get()=if(prologueRepairActive)PrologueProgress.repairPlates(maxHull-hp,maxArmor-armor,crew.bonus(CrewSkill.REPAIR)) else 0
    private fun effectiveProductionGoals()=productionGoals.copyOf().apply{
        val i=CargoItem.ARMOR_PANEL.ordinal
        this[i]=maxOf(this[i],prologueRepairPlates)
    }
    fun prologueRepairPlan():ProductionPlan{
        val goals=IntArray(CargoItem.values().size)
        goals[CargoItem.ARMOR_PANEL.ordinal]=prologueRepairPlates
        val available=cargo.copyOf()
        CargoItem.values().take(6).forEach{item->available[item.ordinal]=(available[item.ordinal].toLong()-dynamicContracts.reserved(item)).coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()}
        return ProductionPlanner.calculate(goals,available,warehouse)
    }
    /** Tutorial priority only: don't summon repair drones after every small
     * delivery while the current armor production run can still continue. */
    val repairProductionPending:Boolean get(){
        if(prologue.stage!=PrologueProgress.Stage.RESTORE||prologueRepairPlates<=0||!workshopReady)return false
        // Include unfinished refining required by the armor recipe, rather
        // than blocking repair for an unrelated fighter or missile order.
        val relevant=prologueRepairPlan().craft.keys+CargoItem.ARMOR_PANEL
        return workshop.hasRunnableProduction(this,relevant)
    }
    fun recommendedRepairDeposit():ResourceContact?=if(prologueRepairActive)
        survey.contacts(sector,pose,prologueRepairPlan().raw,cargoHold).firstOrNull{it.useful>0} else null
    /** Mark only discovered ore; do not move the ship or replace a player's route. */
    fun suggestRepairDeposit(){
        if(!prologueRepairActive||battle||wormhole.active||docking.locked||mining.active||autopilot.active||planetRoute.active||shipApproach.active)return
        if(navigationContact?.depleted==false)return
        recommendedRepairDeposit()?.let{survey.select(sector,it.deposit.id)}
    }
    fun prologueResourceSummary():String{
        if(!prologueRepairActive)return ""
        val plan=prologueRepairPlan()
        val raw=plan.raw.entries.joinToString(" · "){it.key.label+": "+it.value+" "+it.key.unit}
        val target=recommendedRepairDeposit()
        return "АСТРА · нужно пластин: "+prologueRepairPlates+"; на складе: "+warehouse[CargoItem.ARMOR_PANEL.ordinal]+
            "\n"+(if(raw.isEmpty())"Сырьё обеспечено. Проверьте «План ИИ» и ремонтные дроны." else "Добыть: "+raw)+
            (target?.let{"\nРекомендуемое месторождение: "+it.deposit.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",it.distance/1000)+" · "+it.need.keys.joinToString(", "){item->item.label}}?:"")+
            (if(raw.isNotEmpty()&&target==null)"\nОткройте «Карта» → «Ресурсы» и нажмите «Скан»." else "")
    }
    val scoutMissionEngaged get()=storyCampaign.discovered&&storyCampaign.missionResult.isEmpty()&&storyCampaign.nodeId in listOf("protect","contract","deal")
    private val earlyRaidReady get()=prologue.raidReady(storyCampaign.missionResult.isNotEmpty(),scoutMissionEngaged,survey.activeSeconds)
    fun prologueBriefing():String{
        val rescue=storyCampaign.missionResult.startsWith("Разведчик спасён")||storyCampaign.missionResult.startsWith("Сопровождение завершено")
        val base=if(prologue.stage==PrologueProgress.Stage.SALVAGE){
            val prefix=if(rescue)"Разведчик спасён. " else ""
            prefix+if(prologue.pirateLootId==null)
                "Капитан, налёт отражён. Мы не можем долго находиться на одном месте. Нужно ускорить восстановление М7. Используйте уже собранные материалы и продолжайте производство."
            else prologue.stage.briefing
        }else prologue.stage.briefing
        return base+prologueResourceSummary().let{if(it.isEmpty())"" else "\n\n"+it}
    }
    val miningDroneLessonPending get()=prologue.active&&!prologue.miningDroneLessonDone&&prologue.pirateSalvaged&&
        prologue.stage in listOf(PrologueProgress.Stage.RESTORE,PrologueProgress.Stage.READY)&&sector==PrologueProgress.START_SECTOR&&mining.integrity.available<2
    val miningDroneJobActive get()=workshop.jobs.any{it?.item==CargoItem.MINING_DRONE}
    fun advancePrologue():Boolean{
        val lessonDone=prologue.active&&!prologue.miningDroneLessonDone&&mining.integrity.available>=2&&prologue.completeMiningDroneLesson()
        val discovered=prologue.visit(sector)||lessonDone
        // A previous build may already have recorded a real player kill. Do not replay it.
        if(sector==PrologueProgress.START_SECTOR&&prologue.acceptsFirstPirate&&hp>0&&!battle&&
            journal.any{it.startsWith("Сюжет: уничтожен Пират ·")||it.startsWith("Бой: уничтожен Пират ·")}){
            val wrecks=wreckField.all(currentSystem.id).filter{it.name.startsWith("Пират ·")}
            val loot=cargoDebris.contacts(currentSystem.id).firstOrNull{c->(c.lots[CargoItem.ARMOR_PANEL]?:0)>0&&wrecks.any{it.position==c.position}}
            if(prologue.pirateDefeated(loot?.id))return true
        }
        if(prologue.stage==PrologueProgress.Stage.PIRATES&&!prologue.briefingPending&&hp>0&&!battle&&!docking.locked&&!wormhole.active&&sector==PrologueProgress.START_SECTOR&&earlyRaidReady){
            if(prologue.beginPirateWait(survey.activeSeconds))return true
            if(prologue.pirateFallbackDue(survey.activeSeconds)&&!pirates.owns(PirateFleet.TUTORIAL_ID)&&pirates.spawnTutorial(currentSystem,playerPoint())){
                log("ПРОЛОГ · пиратский налёт");return true
            }
        }
        if(!prologue.advance(hp,maxHull,armor,maxArmor,scanned,mined,pirateReady=earlyRaidReady&&!battle))return discovered
        refreshProductionPlan();workshop.wake();suggestRepairDeposit()
        return true
    }
    /** Start a fresh campaign while retaining device/audio preferences. */
    fun newGame(){
        nextCampaignCheck=0.0
        prologue.restore(null);technology.reset();factionIntel.reset()
        crew.reset();cargoDebris.reset();wreckField.reset();cargoTeleportFx.clear();pirates.reset();pirateCombat.reset();contractCombat.reset();contractFits.clear();declaredThreats.clear();cargoDemands.clear()
        missileExplosionFx.clear();missileExplosionSector=""
        shipExplosionFx.clear();shipExplosionSector=""
        relicDecoder.reset();relicDefense.clear()
        val fresh=GameState()
        survey.reset();galaxyEconomy.reset();interstellar.reset();militaryPatrols.reset();alliedMining.reset();diplomacy.reset();playerDiplomacy.reset();factionContracts.reset();dynamicContracts=ContractLedger();missionTracking.reset();radioSector=null;radioFaction=null;diplomaticDirector.reset();factionWar.reset();storyCombat.reset();scriptedFighters.reset();production.reset();fleetCounts=Array(4){FleetCensus()}
        altairWorld=AltairWorld();factionWorlds.clear();pendingFactionTraffic.clear();docking.reset();stationLandingSignals.reset();signalSector=""
        battle=false;credits=fresh.credits;hp=fresh.hp;armor=fresh.armor;shield=fresh.shield;energy=fresh.energy;hullDamage.clear()
        sector=fresh.sector;faction=fresh.faction;shipClass=fresh.shipClass;external=fresh.external
        mined=0;scanned=false;kills=0;fighters.freshRoster();droneRosters().forEach{it.fresh()}
        fresh.cargo.copyInto(cargo);warehouse.fill(0);cargoHold.resetAllocation();productionGoals.fill(0);productionPriorities.fill(3);prepareJumpDrive=false;equipmentOrder=null;equipmentOrderQuantity=0;automaticManufacturing=false;workshop.reset();automaticCargo=true;stock.fill(0);installed.fill(false);upgrades.fill(0);claimed.fill(false)
        turretSlots.indices.forEach{i->turretSlots[i]=WeaponLayout.defaults[i]}
        combat.turrets.resetRoles()
        approachWarning=null;survey.reset();research.reset();homeCampaign.reset();storyCampaign.reset();convoyCampaign.reset();huntCampaign.reset();deadCampaign.reset();falseWarCampaign.reset();earthCampaignOffered=false;earthSignalDecoded=false;earthTransmissionRead=false;earthCampaignCompleted=false;routeBookmarks.clear();galaxyOwnership.reset();restoreScanner(fresh.scanner);scannerStock.fill(0)
        restoreReactor(fresh.reactor);reactorStock.fill(0);energyPriority=EnergyPriority.BALANCED
        restoreEngine(fresh.engine);engineStock.fill(0)
        restoreArmorPlate(fresh.armorPlate);armorStock.fill(0)
        restoreShieldGenerator(fresh.shieldGenerator);shieldStock.fill(0);recovery.reset()
        turretStock.fill(0);fresh.missileStock.copyInto(missileStock);missileCells.indices.forEach{missileCells[it]=fresh.missileCells[it]};selectedMissile=fresh.selectedMissile;missileSalvo=false;autoMissiles=false;queue.clear();journal.clear();journal.addAll(fresh.journal)
        restoreFlight(FlightMotion.Pose());targeting.begin(pose);combat.begin();combat.turrets.configure(turretSlots)
    }
    val canRetreat get()=retreatActive||(hp>0&&!wormhole.active&&!docking.locked&&(battle||radarEnemyNearby()))
    fun cancelRetreat(){
        if(!retreatActive)return
        retreatActive=false;retreatCruising=false;retreatCourse=null;retreatSafeTime=0f
        retreatStatus="";motion.stop();log("Отход отменён")
    }
    fun retreat(){
        if(retreatActive){cancelRetreat();return}
        if(!canRetreat)return
        manualCruise=false;cancelFlightRoutes();motion.stop()
        if(fighters.active)fighters.recall()
        if(mining.active)mining.recall()
        if(repairDrone.active)repairDrone.recall()
        retreatActive=true;retreatCruising=false;retreatCourse=null
        retreatSafeTime=0f;retreatCourseTime=0f;retreatStatus="РАЗВОРОТ"
        log("АСТРА: аварийный отход")
    }
    private fun commandRetreat(dt:Float,normal:FlightProfile,cruisePower:Boolean){
        val own=TrafficPoint(pose.x,pose.y,pose.z)
        val hostiles=if(battle)targeting.targets.filter{it.hp>0}.map{
            TrafficPoint(it.x.toDouble()*ShipScale.WORLD_METRES,it.y.toDouble()*ShipScale.WORLD_METRES,it.z.toDouble()*ShipScale.WORLD_METRES)
        }else trafficContacts.filter{hostileToPlayer(it)&&it.hullFraction>0f}.map{it.position}
        val nearest=hostiles.minByOrNull{it.distance(own)}
        val distance=nearest?.distance(own)?:Double.POSITIVE_INFINITY
        val safeRange=maxOf(12000.0,crewRadarRange+1000.0)
        val incoming=battle&&combat.npcMissiles.projectiles.isNotEmpty()
        val outgoing=battle&&(combat.missiles.busy||combat.missiles.projectiles.isNotEmpty())
        if(distance>safeRange&&!incoming&&!outgoing){
            retreatSafeTime+=dt
            if(retreatSafeTime>=2f){
                retreatActive=false;retreatCruising=false;retreatStatus="";retreatCourse=null
                motion.stop();queue.clear()
                if(battle){battle=false;log("Полигон: выход за дальность контакта")}
                log("АСТРА: безопасная дистанция достигнута")
                return
            }
        }else retreatSafeTime=0f
        if(availableEnergy(EnergyPriority.ENGINES)<=0){
            motion.stop();retreatCruising=false;retreatStatus="ОЖИДАНИЕ ЭНЕРГИИ";return
        }
        val forward=pose.rotation().transform(Vector3(0f,0f,1f)).nor()
        retreatCourseTime-=dt
        fun clear(dir:Vector3):Boolean{
            val end=pose.copy(x=pose.x+dir.x*3000.0,y=pose.y+dir.y*3000.0,z=pose.z+dir.z*3000.0)
            return AsteroidApproach.firstIntersection(pose,end,survey.all(sector))==null&&
                CelestialApproach.firstIntersection(pose,end,currentSystem.bodies)==null
        }
        val existing=retreatCourse
        if(existing==null||retreatCourseTime<=0f||!clear(existing)){
            retreatCourseTime=1.5f
            val away=nearest?.let{Vector3((own.x-it.x).toFloat(),(own.y-it.y).toFloat(),(own.z-it.z).toFloat()).nor()}?:forward.cpy()
            val base=if(away.len2()<.001f)forward.cpy() else away
            val candidates=mutableListOf(base.cpy(),forward.cpy())
            for(i in 0 until 12){
                val a=i*Math.PI/6
                candidates.add(Vector3(kotlin.math.cos(a).toFloat(),0f,kotlin.math.sin(a).toFloat()))
                candidates.add(Vector3(kotlin.math.cos(a).toFloat(),.6f,kotlin.math.sin(a).toFloat()).nor())
                candidates.add(Vector3(kotlin.math.cos(a).toFloat(),-.6f,kotlin.math.sin(a).toFloat()).nor())
            }
            retreatCourse=candidates.filter{clear(it)}.maxByOrNull{dir->
                val end=TrafficPoint(own.x+dir.x*5000.0,own.y+dir.y*5000.0,own.z+dir.z*5000.0)
                (hostiles.minOfOrNull{it.distance(end)}?:5000.0)+forward.dot(dir)*350.0
            }
        }
        val dir=retreatCourse
        if(dir==null){motion.stop();retreatCruising=false;retreatStatus="НЕТ БЕЗОПАСНОГО КУРСА";return}
        val aligned=forward.dot(dir)>.978f
        if(!aligned||pose.speed<0){
            retreatCruising=false;motion.stop();retreatStatus="РАЗВОРОТ"
        }else{
            retreatCruising=cruisePower&&distance>3500.0&&cruiseHazard(normal)==null
            if(retreatCruising)motion.profile=CruiseDrive.boostProfile(normal,crew.bonus(CrewSkill.CRUISE))
            motion.thrust=100
            retreatStatus=if(retreatCruising)"ОТХОД · КРУИЗ" else "ОТХОД · ТЯГА 100%"
        }
        val steer=FlightAttitude.routeControls(pose,pose.x+dir.x*5000.0,pose.y+dir.y*5000.0,pose.z+dir.z*5000.0,normal)
        motion.yawInput=steer.yaw;motion.pitchInput=steer.pitch;motion.rollInput=steer.roll
    }
    var kills = 0
    val cargoHold=CargoHold().apply{reservedUnits={item->dynamicContracts.reserved(item)}}
    val cargo=cargoHold.quantities
    val warehouse=IntArray(CargoItem.values().size)
    fun serviceHangar():Int{
        if(hp<=0)return 0
        val points=fighters.serviceDocked(warehouse)+mining.serviceDocked(warehouse)+scout.serviceDocked(warehouse)+repairDrone.serviceDocked(warehouse)
        if(points>0)crew.award(CrewMember.KRAMER,(points.toLong()/100).coerceAtLeast(1))
        if(points>0)log("Ангар: восстановлено "+points+" ед. корпуса")
        return points
    }
    fun manufactureRepairMaterial(item:CargoItem):Boolean{
        if(item !in listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL))return false
        return manufacture(item,1)>0
    }
    val productionGoals=IntArray(CargoItem.values().size)
    val productionPriorities=IntArray(CargoItem.values().size){3}
    fun effectiveProductionPriorities():IntArray{
        val result=IntArray(CargoItem.values().size){5}
        fun inherit(item:CargoItem,priority:Int){
            if(priority>=result[item.ordinal])return
            result[item.ordinal]=priority
            ProductionPlanner.recipeFor(item)?.inputs?.keys?.forEach{inherit(it,priority)}
        }
        val goals=effectiveProductionGoals()
        for(item in CargoItem.values()){
            if(goals[item.ordinal]>0&&productionQuantity(item)<goals[item.ordinal])
                inherit(item,productionPriorities[item.ordinal].coerceIn(1,5))
            if((technologyRequirements[item]?:0)>0&&productionQuantity(item)<productionTarget(item))
                inherit(item,3)
        }
        return result
    }
    fun cycleProductionPriority(item:CargoItem){
        productionPriorities[item.ordinal]=productionPriorities[item.ordinal]%5+1
        workshop.wake()
    }
    var automaticCargo=true
    var prepareJumpDrive=false
        private set
    var automaticManufacturing=false
    val workshop=WorkshopComplex()
    var equipmentOrder:M7Recycling.Key?=null
        private set
    var equipmentOrderQuantity=0
        private set
    private fun requirementsFor(except:M7Recycling.Key?=null):Map<CargoItem,Int>{
        val result=linkedMapOf<CargoItem,Int>()
        if(prepareJumpDrive&&homeCampaign.blueprintUnlocked&&!homeCampaign.driveInstalled)result.putAll(LongRangeJumpDrive.recipe)
        equipmentOrder?.takeIf{it!=except}?.let{key->
            M7EquipmentBlueprints.find(key)?.inputs?.forEach{(item,n)->result[item]=(result[item]?:0)+n*equipmentOrderQuantity}
        }
        return result
    }
    private val technologyRequirements get()=requirementsFor()
    fun orderEquipment(key:M7Recycling.Key):Boolean{
        if(!equipmentTechAllowed(key)||equipmentOrder!=null||M7EquipmentBlueprints.find(key)==null||M7EquipmentBlueprints.count(this,key)>=999)return false
        equipmentOrder=key;equipmentOrderQuantity=1;workshop.wake();refreshProductionPlan()
        log("М7 · Заказ оснащения: "+M7EquipmentBlueprints.find(key)!!.label)
        return true
    }
    fun canIncreaseEquipmentOrder(key:M7Recycling.Key)=equipmentOrder==key&&equipmentOrderQuantity<999-M7EquipmentBlueprints.count(this,key)
    fun increaseEquipmentOrder(key:M7Recycling.Key):Boolean{
        if(!canIncreaseEquipmentOrder(key))return false
        equipmentOrderQuantity++;workshop.wake();refreshProductionPlan();return true
    }
    internal fun equipmentOrderCompleted(key:M7Recycling.Key){
        if(equipmentOrder!=key)return
        equipmentOrderQuantity--
        if(equipmentOrderQuantity<=0||M7EquipmentBlueprints.count(this,key)>=999)cancelEquipmentOrder()
    }
    fun cancelEquipmentOrder(){equipmentOrder=null;equipmentOrderQuantity=0;workshop.wake();refreshProductionPlan()}
    fun encodeEquipmentOrder()=equipmentOrder?.let{it.source.name+":"+it.index+":"+equipmentOrderQuantity}.orEmpty()
    fun restoreEquipmentOrder(encoded:String?){
        equipmentOrder=null;equipmentOrderQuantity=0
        val p=encoded.orEmpty().split(':')
        if(p.size !in 2..3)return
        val source=M7Recycling.Source.values().firstOrNull{it.name==p[0]}?:return
        val index=p[1].toIntOrNull()?:return
        val key=M7Recycling.Key(source,index)
        val quantity=if(p.size==2)1 else p[2].toIntOrNull()?.takeIf{it in 1..999}?:return
        if(M7EquipmentBlueprints.find(key)!=null){equipmentOrder=key;equipmentOrderQuantity=quantity}
    }
    fun setJumpDrivePreparation(enabled:Boolean):Boolean{
        if(enabled&&(!homeCampaign.blueprintUnlocked||homeCampaign.driveInstalled))return false
        prepareJumpDrive=enabled
        workshop.wake();refreshProductionPlan();return true
    }
    private fun missileProduct(type:MissileType)=when(type){
        MissileType.LIGHT->CargoItem.MISSILE_LIGHT
        MissileType.STANDARD->CargoItem.MISSILE_STANDARD
        MissileType.HEAVY->CargoItem.MISSILE_HEAVY
        MissileType.ENERGY->CargoItem.MISSILE_ENERGY
        MissileType.EMP->CargoItem.MISSILE_EMP
    }
    fun missilePacked(type:MissileType)=M7Workshop.stock(missileProduct(type),cargo,warehouse)
    fun transferMissiles(type:MissileType,requested:Int):Int{
        if(hp<=0||requested<=0)return 0
        val count=minOf(requested.toLong(),missilePacked(type),(9999-missileStock[type.ordinal]).coerceAtLeast(0).toLong()).toInt()
        if(count<=0||!M7Workshop.consumePacked(missileProduct(type),count,cargo,warehouse))return 0
        missileStock[type.ordinal]+=count
        return count
    }
    fun productionPlan():ProductionPlan{
        val available=warehouse.copyOf()
        MissileType.values().forEach{type->available[missileProduct(type).ordinal]+=missileTotal(type)}
        return ProductionPlanner.calculate(effectiveProductionGoals(),cargo,available,technologyRequirements)
    }
    fun productionQuantity(item:CargoItem)=M7Workshop.stock(item,cargo,warehouse)+(MissileType.values().firstOrNull{missileProduct(it)==item}?.let{missileTotal(it)}?:0)
    fun productionTarget(item:CargoItem)=ProductionPlanner.requirements(effectiveProductionGoals(),technologyRequirements)[item.ordinal]
    val workshopReady get()=hp>0&&!battle&&!wormhole.active&&(!docking.locked||docking.docked)
    internal fun productionReservations(except:M7Recycling.Key?=null)=ProductionPlanner.requirements(effectiveProductionGoals(),requirementsFor(except))
    /** Reserve the carrier's emergency ten percent and honour the selected
     * propulsion/shield priority. The workshop never drains that reserve. */
    val workshopAvailableEnergy get()=(availableEnergy(EnergyPriority.BALANCED)-maxEnergy/10).coerceAtLeast(0)
    fun canManufacture(item:CargoItem)=if(productTechAllowed(item)&&workshopReady&&workshop.freeLine(item))M7Workshop.maxBatches(item,cargo,warehouse,workshop.reservationsFor(null,productionReservations())) else 0
    /** Queue requested batches. The return value is scheduled output, not
     * inventory: actual products arrive only after timed processing. */
    fun manufacture(item:CargoItem,batches:Int):Int{
        if(!workshopReady||batches<=0||batches>canManufacture(item))return 0
        val recipe=ProductionPlanner.recipeFor(item)?:return 0
        if(!workshop.queue(item,batches))return 0
        log("М7 · Заказ: "+item.label+" × "+recipe.output*batches)
        return recipe.output*batches
    }
    fun productionMaterials(item:CargoItem,batches:Int=1)=M7Workshop.materialsFor(item,batches,cargo,warehouse,workshop.reservationsFor(null,productionReservations()))
    fun canStartProductionPlan()=workshopReady&&(workshop.hasReadyPlan(this)||workshop.jobs.any{it?.planned==true})
    fun startProductionPlan():Boolean{
        if(!canStartProductionPlan())return false
        workshop.requestPlan()
        return true
    }
    fun stopProduction(){
        automaticManufacturing=false
        workshop.reset()
        cancelEquipmentOrder()
        log("М7 · Производство остановлено")
    }
    internal fun workshopCompleted(item:CargoItem,made:Int){
        if(made>0)crew.award(CrewMember.HALE,5L)
        log("М7 · Производство: "+item.label+" × "+made)
        refreshProductionPlan()
    }
    /** The active game session keeps the reactor and industrial lines running
     * behind the command interface, without advancing flight or combat. */
    fun advanceWorkshopInMenu(dt:Float):Boolean{
        if(!workshopReady||!dt.isFinite()||dt<=0f)return false
        advanceRecovery(dt)
        return advanceWorkshop(dt)
    }
    fun advanceWorkshop(dt:Float):Boolean{
        var moved=false
        if(prologue.active&&prologue.laboratoryUnlocked&&workshopReady)technology.advance(dt)?.let{track->
            log("Лаборатория М7 · изучено: "+track.label+" · уровень "+technology.level(track));soundEvent?.invoke("interface/menu_open.ogg");moved=true
        }
        if(automaticManufacturing)MissileType.values().forEach{type->
            if(transferMissiles(type,9999)>0)moved=true
        }
        val order=equipmentOrder
        if(order!=null&&workshopReady){
            if(M7EquipmentBlueprints.assemble(this,order))moved=true
            else if(!workshop.manualPlan&&!automaticManufacturing&&workshop.hasReadyPlan(this))workshop.requestPlan()
        }
        return workshop.advance(this,dt)||moved
    }
    /** Class-specific workshop refit. Uses unreserved parts only, and
     * applies to all present and future fighters of this class. */
    fun fighterUpgradeRecipe(kind:FighterWing.Kind):Map<CargoItem,Int>{
        val tier=fighters.mark(kind)
        if(tier>=FighterWing.MAX_MARK)return emptyMap()
        val heavy=if(kind==FighterWing.Kind.HEAVY)2 else 1
        return linkedMapOf(CargoItem.MOTOR to heavy*tier,CargoItem.CONTROL to heavy*tier,
            CargoItem.ARMOR_PANEL to 2*heavy*tier,CargoItem.CHIP to 4*heavy*tier)
    }
    fun fighterUpgradeBlock(kind:FighterWing.Kind):String?{
        val next=fighters.mark(kind)+1
        if(next>FighterWing.MAX_MARK)return "Максимальная модификация"
        techBlock(TechRequirement(TechTrack.AVIATION,next))?.let{return it}
        if(fighters.total(kind)==0)return "Сначала изготовьте и пополните хотя бы один истребитель"
        if(!jumpDriveAssemblySafe)return "Остановите М7, завершите бой и верните палубные аппараты"
        return null
    }
    fun fighterUpgradeMaterials(kind:FighterWing.Kind):List<M7Workshop.MaterialAvailability>{
        val reserved=workshop.reservationsFor(null,productionReservations())
        return fighterUpgradeRecipe(kind).map{(item,n)->
            val held=reserved[item.ordinal].coerceAtLeast(0).toLong()
            M7Workshop.MaterialAvailability(item,n.toLong(),(M7Workshop.stock(item,cargo,warehouse)-held).coerceAtLeast(0),held)
        }
    }
    fun canUpgradeFighter(kind:FighterWing.Kind)=fighterUpgradeBlock(kind)==null&&fighterUpgradeMaterials(kind).all{it.missing==0L}
    fun upgradeFighter(kind:FighterWing.Kind):Boolean{
        if(!canUpgradeFighter(kind))return false
        val recipe=fighterUpgradeRecipe(kind)
        if(!fighters.installNextMark(kind))return false
        for((item,n) in recipe)check(M7Workshop.consumePacked(item,n,cargo,warehouse))
        refreshProductionPlan()
        log("М7 · Авиация: "+kind.label+" · модификация "+fighters.mark(kind))
        return true
    }
    fun lostAirframes(item:CargoItem)=when(item){
        CargoItem.MINING_DRONE->mining.integrity.count-mining.integrity.available
        CargoItem.PROBE->scout.integrity.count-scout.integrity.available
        CargoItem.REPAIR_DRONE->repairDrone.integrity.count-repairDrone.integrity.available
        CargoItem.LIGHT_FIGHTER->FighterWing.COUNT_PER_KIND-fighters.total(FighterWing.Kind.LIGHT)
        CargoItem.HEAVY_FIGHTER->FighterWing.COUNT_PER_KIND-fighters.total(FighterWing.Kind.HEAVY)
        else->0
    }
    /** A mining airframe may enter its own berth while independent repair/scout crews work.
     * Its own flight roster must be idle; keep the same ship safety checks. */
    private val miningBerthSafe get()=!wormhole.active&&hp>0&&!battle&&pose.speed==0&&motion.thrust==0&&
        !manualCruise&&!autopilot.active&&!planetRoute.active&&!shipApproach.active&&!mining.active&&(!docking.locked||docking.docked)
    fun replaceableAirframes(item:CargoItem)=if((if(item==CargoItem.MINING_DRONE)miningBerthSafe else jumpDriveAssemblySafe)&&productTechAllowed(item))
        minOf(lostAirframes(item).toLong(),unreservedPacked(item)).toInt() else 0
    fun replenishHangar(item:CargoItem,requested:Int=1):Int{
        val count=minOf(requested,replaceableAirframes(item))
        if(count<=0||!M7Workshop.consumePacked(item,count,cargo,warehouse))return 0
        val restored=when(item){
            CargoItem.MINING_DRONE->mining.integrity.replaceLost(count)
            CargoItem.PROBE->scout.integrity.replaceLost(count)
            CargoItem.REPAIR_DRONE->repairDrone.integrity.replaceLost(count)
            CargoItem.LIGHT_FIGHTER->fighters.replaceLost(FighterWing.Kind.LIGHT,count)
            CargoItem.HEAVY_FIGHTER->fighters.replaceLost(FighterWing.Kind.HEAVY,count)
            else->0
        }
        check(restored==count)
        if(item==CargoItem.MINING_DRONE&&mining.integrity.available>=2&&prologue.completeMiningDroneLesson())
            log("АСТРА · Второй добывающий дрон готов. Теперь добыча пойдёт быстрее.")
        log("М7 · Ангар: пополнение "+item.label+" × "+restored)
        refreshProductionPlan();return restored
    }
    fun refreshProductionPlan():ProductionPlan{
        val plan=productionPlan()
        if(automaticCargo)ProductionPlanner.allocate(cargoHold,plan)
        return plan
    }
    fun setProductionGoal(item:CargoItem,count:Int):Boolean{
        if(item !in ProductionPlanner.targets||count !in 0..ProductionPlanner.MAX_TARGET||count>0&&!productTechAllowed(item))return false
        productionGoals[item.ordinal]=count
        workshop.wake();refreshProductionPlan()
        return true
    }
    val playerStationDiscount get()=currentSystem.stationFaction?.let{playerDiplomacy.tradeDiscount(it)}?:0
    fun stationSells(item:CargoItem):Boolean{
        val station=dockedStation?:return false
        return StationTradePolicy.sells(currentSystem.id,localStationMarket?.role(station),item)
    }
    fun stationRegularBuyer(item:CargoItem):Boolean{
        val station=dockedStation?:return false
        return StationTradePolicy.buys(currentSystem.id,localStationMarket?.role(station),item)
    }
    fun stationBuys(item:CargoItem):Boolean{
        val station=dockedStation?:return false
        return StationTradePolicy.acceptsPlayerSale(currentSystem.id,localStationMarket?.role(station),item)
    }
    fun cargoBuyUnit(item:CargoItem):Int{
        if(!stationSells(item))return 0
        val market=localStationMarket?:return 0
        val ask=market.buyPrice(item)
        val faction=currentSystem.stationFaction?:return ask
        return playerDiplomacy.purchasePrice(faction,ask,market.sellPrice(item))
    }
    fun cargoSellUnit(item:CargoItem):Int{
        val station=dockedStation?:return 0
        val market=localStationMarket?:return 0
        return StationTradePolicy.playerSellPrice(currentSystem.id,market.role(station),item,market.sellPrice(item))
    }
    /** Live upper bounds used by the amount dialog and the transaction
     * itself. All counts are whole native units (tonnes or pieces). */
    fun maxCargoBuy(item:CargoItem):Int{
        if(!productTechAllowed(item)||hp<=0||battle||!item.tradeable||docking.locked&&dockedStation==null||dockedStation!=null&&!playerStationTradeAllowed)return 0
        val price=cargoBuyUnit(item).toLong()
        if(price<=0L)return 0
        var limit=minOf(credits.toLong()/price,cargoHold.freeUnits(item).toLong())
        dockedStation?.let{station->
            val market=localStationMarket?:return 0
            limit=minOf(limit,market.availableForSale(station,item).toLong(),
                (Int.MAX_VALUE.toLong()-market.balance(station))/price)
        }
        return limit.coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
    }
    fun unreservedPacked(item:CargoItem):Long{
        val reserved=workshop.reservationsFor(null,productionReservations())[item.ordinal]
        return (cargo[item.ordinal].toLong()+warehouse[item.ordinal]-reserved).coerceAtLeast(0L)
    }
    fun maxCargoSell(item:CargoItem):Int{
        if(hp<=0||battle||!item.tradeable||docking.locked&&dockedStation==null||dockedStation!=null&&!playerStationTradeAllowed)return 0
        val price=cargoSellUnit(item).toLong()
        if(price<=0L)return 0
        var limit=minOf(cargo[item.ordinal].toLong(),unreservedPacked(item),(Int.MAX_VALUE.toLong()-credits)/price)
        dockedStation?.let{station->
            val market=localStationMarket?:return 0
            limit=minOf(limit,market.room(station,item).toLong(),market.balance(station).toLong()/price)
        }
        return limit.coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()
    }
    fun canBuyCargo(item:CargoItem,count:Int=item.tradeBatch)=count in 1..maxCargoBuy(item)
    fun buyCargo(item:CargoItem,count:Int=item.tradeBatch):Boolean{
        if(!canBuyCargo(item,count))return false
        val cost=cargoBuyUnit(item).toLong()*count
        val station=dockedStation
        if(station!=null){
            val market=localStationMarket?:return false
            if(!market.takeForSale(station,item,count))return false
            if(!market.receiveCredits(station,cost)){market.put(station,item,count);return false}
        }
        check(cargoHold.add(item,count))
        credits-=cost.toInt();if(station!=null)stationTradeReputation(cost);refreshProductionPlan();log("Торговля: куплено "+item.label+" × "+count);return true
    }
    fun canSellCargo(item:CargoItem,count:Int=item.tradeBatch)=count in 1..maxCargoSell(item)
    fun sellCargo(item:CargoItem,count:Int=item.tradeBatch):Boolean{
        if(!canSellCargo(item,count))return false
        val value=cargoSellUnit(item).toLong()*count
        val station=dockedStation
        if(station!=null){
            val market=localStationMarket?:return false
            if(!market.payCredits(station,value))return false
            if(!market.put(station,item,count)){market.receiveCredits(station,value);return false}
        }
        check(cargoHold.remove(item,count))
        credits+=value.toInt();if(station!=null){stationTradeReputation(value);if(currentSystem.stationFaction==2&&item==CargoItem.STEEL)recordFactionContract(FactionContract.TARGON,count)};refreshProductionPlan();log("Торговля: продано "+item.label+" × "+count);return true
    }
    val stationRepairPrice  :Int get(){
        val base=(localStationMarket?.buyPrice(CargoItem.ARMOR_PANEL)?:altairWorld.market.buyPrice(CargoItem.ARMOR_PANEL))+50
        val discount=currentSystem.stationFaction?.let{playerDiplomacy.serviceDiscount(it)}?:0
        return (base*(100-discount)/100).coerceAtLeast(1)
    }
    fun stationRepair():Int{
        val station=dockedStation?:return 0
        if(battle||hp<=0||!playerStationAllowed)return 0
        val missing=(maxHull-hp).coerceAtLeast(0)+(maxArmor-armor).coerceAtLeast(0)
        val market=localStationMarket?:return 0
        val n=minOf((missing+HangarService.HULL_PER_PLATE-1)/HangarService.HULL_PER_PLATE,
            market.availableForSale(station,CargoItem.ARMOR_PANEL),credits/stationRepairPrice,
            (Int.MAX_VALUE-market.balance(station))/stationRepairPrice)
        if(n<=0)return 0
        val cost=n.toLong()*stationRepairPrice
        if(!market.takeForSale(station,CargoItem.ARMOR_PANEL,n))return 0
        if(!market.receiveCredits(station,cost)){market.put(station,CargoItem.ARMOR_PANEL,n);return 0}
        credits-=cost.toInt()
        val points=minOf(missing,n*HangarService.HULL_PER_PLATE)
        val hull=minOf(maxHull-hp,points);hp+=hull;armor+=points-hull
        log("Станция: ремонт "+points+" ед. · "+cost+" КР")
        return points
    }
    fun receiveMinedCargo(item:CargoItem,count:Int):Boolean{
        if(item.group.ordinal>=6||!cargoHold.add(item,count))return false
        mined=(mined.toLong()+count).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if(count>0)crew.award(CrewMember.HALE,count.toLong())
        refreshProductionPlan();return true
    }
    val stock = IntArray(Catalog.modules.size)
    val installed = BooleanArray(Catalog.modules.size)
    val upgrades = IntArray(Catalog.modules.size)
    /** Upgrade the installed ship system, using either credits or freely available workshop stock. */
    fun upgradeRecipe(index:Int):Map<CargoItem,Int>{
        val tier=1+(upgrades.getOrElse(index){0}.coerceIn(0,9))/3
        val base=when(index){
            0->mapOf(CargoItem.STEEL to 2,CargoItem.CONTROL to 2)
            1->mapOf(CargoItem.NICKEL_ALLOY to 2,CargoItem.CONTROL to 2)
            2->mapOf(CargoItem.ARMOR_PANEL to 2,CargoItem.NICKEL_ALLOY to 1)
            3->mapOf(CargoItem.CELL to 2,CargoItem.COBALT_ALLOY to 1)
            4->mapOf(CargoItem.CELL to 2,CargoItem.CHIP to 10)
            5->mapOf(CargoItem.MOTOR to 2,CargoItem.NICKEL_ALLOY to 1)
            6->mapOf(CargoItem.CONTROL to 1,CargoItem.CHIP to 10)
            9->mapOf(CargoItem.ARMOR_PANEL to 1,CargoItem.CONTROL to 1)
            10->mapOf(CargoItem.CONTROL to 2,CargoItem.CHIP to 10)
            else->emptyMap()
        }
        return base.mapValues{it.value*tier}
    }
    fun upgradeBlock(index:Int):String?{
        if(index !in upgrades.indices||upgradeRecipe(index).isEmpty())return "Модернизация не предусмотрена"
        if(battle||hp<=0)return "Модернизация доступна вне боя"
        if(upgrades[index]>=10)return "Максимальный уровень"
        techBlock(M7Tech.upgrade(index,upgrades[index]+1))?.let{return it}
        val equipped=when(index){
            0->turretSlots.any{it!=null}
            in 2..6->true // essential systems always have an installed model
            else->installed[index]
        }
        return if(!equipped)"Сначала установите модуль" else null
    }
    fun upgradeMaterials(index:Int):List<M7Workshop.MaterialAvailability>{
        val reserved=workshop.reservationsFor(null,productionReservations())
        return upgradeRecipe(index).map{(item,count)->
            val held=reserved[item.ordinal].coerceAtLeast(0).toLong()
            M7Workshop.MaterialAvailability(item,count.toLong(),(M7Workshop.stock(item,cargo,warehouse)-held).coerceAtLeast(0),held)
        }
    }
    fun canUpgradeModule(index:Int,materials:Boolean):Boolean=upgradeBlock(index)==null&&
        if(materials)upgradeMaterials(index).all{it.missing==0L} else credits>=500
    fun upgradeModule(index:Int,materials:Boolean):Boolean{
        if(!canUpgradeModule(index,materials))return false
        if(materials){
            // All ingredients were checked together before any inventory debit.
            for((item,count) in upgradeRecipe(index))check(M7Workshop.consumePacked(item,count,cargo,warehouse))
        }else credits-=500
        upgrades[index]++
        if(index==5)motion.profile=flightProfile
        if(materials)refreshProductionPlan()
        log("М7 · Модернизация: "+Catalog.modules[index]+" · ур. "+upgrades[index]+(if(materials)" · материалы" else " · 500 кр."))
        return true
    }
    /** Permanent ship-level weapon calibration; NPC weapons are unaffected. */
    fun upgradedWeaponDamage(base:Int,index:Int):Int=base*(100+upgrades.getOrElse(index){0}.coerceIn(0,10)*3)/100
    val queue = mutableListOf<Int>()
    val journal = mutableListOf("Полёт: командный центр готов")
    val claimed = BooleanArray(3)
    fun log(value: String) { journal.add(0,value); if(journal.size>100) journal.removeAt(journal.lastIndex) }
    fun buy(i: Int): Boolean {
        if(i==8||i==7)return false
        if(i==6)return buyScanner(ScannerType.DETAILED)
        if(i==4)return buyReactor(ReactorType.BALANCED)
        if(i==5)return buyEngine(EngineType.BALANCED)
        if(i==2)return buyArmor(ArmorPlate.REINFORCED)
        if(i==3)return buyShield(ShieldGenerator.BALANCED)
        if(!equipmentTechAllowed(M7Recycling.Key(M7Recycling.Source.LEGACY,i)))return false
        val cost = Catalog.price(i)
        if(credits < cost) return false
        credits -= cost; stock[i]++; log("Торговля: куплен " + Catalog.modules[i]); return true
    }
    fun install(i: Int): Boolean {
        if(i==8||i==7)return false
        if(i==6)return equipScanner(ScannerType.DETAILED)
        if(i==4)return equipReactor(ReactorType.BALANCED)
        if(i==5)return equipEngine(EngineType.BALANCED)
        if(i==2)return equipArmor(ArmorPlate.REINFORCED)
        if(i==3)return equipShield(ShieldGenerator.BALANCED)
        if(stock[i] == 0 || installed[i]) return false
        stock[i]--; installed[i] = true; log("Торговля: установлен " + Catalog.modules[i]); return true
    }
    fun remove(i: Int): Boolean {
        if(i==6)return equipScanner(ScannerType.BASIC)
        if(i==4)return equipReactor(ReactorType.BASIC)
        if(i==5)return equipEngine(EngineType.BASIC)
        if(i==2)return equipArmor(ArmorPlate.BASIC)
        if(i==3)return equipShield(ShieldGenerator.BASIC)
        if(!installed[i]) return false
        installed[i] = false
        if(i==1)combat.missiles.lockLaunches(this)
        stock[i]++; return true
    }
    /** Maximum transferable loose stock, constrained by the destination capacity. */
    fun maxTransfer(i:Int,toWarehouse:Boolean):Int{
        val item=CargoItem.values().getOrNull(i)?:return 0
        if(battle)return 0
        if(!toWarehouse)return minOf(warehouse[i].coerceAtLeast(0),cargoHold.freeUnits(item))
        val byMass=(M7Workshop.WAREHOUSE_MASS_LIMIT-M7Workshop.warehouseMass(warehouse)).coerceAtLeast(0L)/item.kg
        val byVolume=(M7Workshop.WAREHOUSE_VOLUME_LIMIT-M7Workshop.warehouseVolume(warehouse)).coerceAtLeast(0L)/item.litres
        return minOf(cargo[i].toLong(),byMass,byVolume,Int.MAX_VALUE.toLong()-warehouse[i]).coerceAtLeast(0L).toInt()
    }
    fun transfer(i:Int,toWarehouse:Boolean):Boolean{
        val item=CargoItem.values().getOrNull(i)?:return false
        return transfer(i,toWarehouse,item.tradeBatch)
    }
    fun transfer(i:Int,toWarehouse:Boolean,count:Int):Boolean{
        val item=CargoItem.values().getOrNull(i)?:return false
        if(count<=0||count>maxTransfer(i,toWarehouse))return false
        if(toWarehouse){
            if(!M7Workshop.canStore(item,count,warehouse)||!cargoHold.remove(item,count))return false
            warehouse[i]+=count
        }else{
            if(warehouse[i]<count||!cargoHold.add(item,count))return false
            warehouse[i]-=count
        }
        refreshProductionPlan()
        log("Перемещение: "+item.label+" · "+count+" "+item.unit+" → "+(if(toWarehouse)"склад" else "трюм"))
        return true
    }
    fun throttle(delta: Int) { speed = (speed + delta).coerceIn(0,flightProfile.forward.toInt()) }
    fun mine() { if(!toggleMining())log("Добыча: выберите месторождение и остановитесь в зоне запуска") }
    var stationTerminalOpen=false
    var soundEvent: ((String)->Unit)? = null
    var anomalyDialogueEvent: ((String)->Unit)? = null
    private fun anomalyDialogue(message:String){if(message.isNotBlank())anomalyDialogueEvent?.invoke(message)}
    fun scan():Boolean{
        if(wormhole.active||battle||hp<=0||energy<scanCost)return false
        soundEvent?.invoke("interface/scanner_active.ogg")
        energy-=scanCost
        val discoveredResources=survey.discoverNear(sector,playerPoint(),crewScanRange,scanner.resolution)
        if(discoveredResources>0)crew.award(CrewMember.SOREN,discoveredResources*20L*(100+crew.bonus(CrewSkill.RESOURCE_ANALYSIS))/100)
        val newSites=research.discoverNear(currentSystem,pose,crewScanRange)
        scanned=true
        awardTechnologyData("S"+currentSystem.id,2)
        if(newSites.isNotEmpty())crew.award(CrewMember.ASTRA,newSites.size*25L*(100+crew.bonus(CrewSkill.IDENTIFICATION))/100)
        newSites.forEach{anomalyDialogue(homeCampaign.discoveryDialogue(it))}
        if(convoyCampaign.scan(sector,pose,crewScanRange)){storyCampaign.unread=true;log("АСТРА: обнаружен пропавший конвой · Задания")}
        if(deadCampaign.scan(sector,pose,crewScanRange)){storyCampaign.unread=true;log("АСТРА: обнаружены данные архива · Задания")}
        if(falseWarCampaign.scan(sector,pose,crewScanRange)){storyCampaign.unread=true;log("АСТРА: регистратор найден · Задания")}
        if(earthCampaignOffered&&falseWarCampaign.settled&&campaignBlock(3)==null&&!earthSignalDecoded&&sector==earthSignalSector&&TrafficPoint(8000.0,0.0,0.0).distance(TrafficPoint(pose.x,pose.y,pose.z))<=minOf(5000.0,crewScanRange)){
            earthSignalDecoded=true;storyCampaign.unread=true
            log("АСТРА: земная сигнатура подтверждена · Голос Земли")
        }
        val salvage=dynamicContracts.all().firstOrNull{it.kind==DynamicContracts.Kind.SALVAGE&&
            it.status==DynamicContracts.Status.ACCEPTED&&it.destinationSystem==currentSystem.id&&it.salvageContainer==0&&it.freight!=null&&inContractSearchRange(it)}
        if(salvage!=null){
            val f=salvage.freight!!
            val goods=IntArray(CargoItem.values().size)
            goods[f.item.ordinal]=f.quantity
            val p=contractSearchPoint(salvage)
            cargoDebris.add(currentSystem.id,p,goods)?.let{
                dynamicContracts.linkSalvage(salvage.id,it)
                log("Сканер · обнаружен потерянный контрактный груз")
            }
        }
        completeLocalDynamicContract(DynamicContracts.Kind.RECON)
        if(prologueRepairActive){refreshProductionPlan();suggestRepairDeposit()}
        log("Сканер: "+sector+" · радиус "+(crewScanRange/1000).toInt()+" км · новых месторождений "+discoveredResources+" · сигнатур "+newSites.size)
        return true
    }
    fun executeCombo() {
        if(!battle) return
        val target=targeting.selected?:return
        var damage=0
        for(i in queue) when(i) {
            0 -> damage+=1200
            1 -> combat.action(this,1)
            2 -> Unit // Shield recovery is automatic.
            3 -> hp=(hp+700).coerceAtMost(maxHull)
            4 -> log("Бой: ЭМИ (интерфейс)")
            5 -> log("Бой: уклонение (интерфейс)")
        }
        queue.clear()
        if(targeting.damage(target.id,damage)){
            kills++;log("Бой: уничтожен "+target.name)
            if(targeting.selected==null){battle=false;log("Бой: учебный бой завершён")}
        }else log("Бой: выполнено тестовое комбо по "+target.name)
    }
}



