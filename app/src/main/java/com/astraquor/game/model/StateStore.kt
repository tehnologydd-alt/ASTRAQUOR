package com.astraquor.game.model

import android.content.Context
import android.content.SharedPreferences

class StateStore internal constructor(private val p:SharedPreferences,private val checkpoint:SharedPreferences,
    private val previous:SharedPreferences,private val beforeCombat:SharedPreferences,private val namespace:String){
    constructor(context:Context,namespace:String="astraquor.v1"):this(
        context.getSharedPreferences(namespace,Context.MODE_PRIVATE),
        context.getSharedPreferences(namespace+".checkpoint",Context.MODE_PRIVATE),
        context.getSharedPreferences(namespace+".previous",Context.MODE_PRIVATE),
        context.getSharedPreferences(namespace+".before_combat",Context.MODE_PRIVATE),namespace)
    private val deviceKeys=listOf("sound","effects","compact","external","volume","quality")
    private fun clearCampaign(slot:SharedPreferences,preserveSettings:Boolean):Boolean{
        val settings=if(preserveSettings)slot.all.filterKeys{it in deviceKeys} else emptyMap()
        val e=slot.edit().clear()
        settings.forEach{(key,value)->when(value){
            is Boolean->e.putBoolean(key,value)
            is Int->e.putInt(key,value)
            is String->e.putString(key,value)
        }}
        return e.commit()
    }
    /** Settings may be saved on the title screen, without creating an expedition. */
    fun saveDeviceSettings(s:GameState){
        p.edit().putBoolean("sound",s.sound).putBoolean("effects",s.effects)
            .putBoolean("compact",s.compact).putBoolean("external",s.external)
            .putInt("volume",s.volume).putString("quality",s.quality).apply()
    }
    private fun live(slot:android.content.SharedPreferences)=slot.contains("credits")&&slot.getInt("hp",24800)>0
    fun hasSave()=live(p)
    fun hasCheckpoint()=live(checkpoint)
    data class SaveSlot(val id:String,val title:String,val sector:String,val hp:Int,val time:Long,val playable:Boolean=true){
        fun label():String{
            val date=if(time>0)java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(time)) else "Ранее"
            return "$title · $sector · корпус $hp · $date"
        }
    }
    private fun slots()=listOf(Triple("auto","Последнее автосохранение",p),
        Triple("before","Перед боем",beforeCombat),Triple("previous","Предыдущее автосохранение",previous),Triple("manual","Ручное сохранение",checkpoint))
    fun storedSaves()=slots().filter{it.third.contains("credits")}.map{(id,title,slot)->
        SaveSlot(id,title,slot.getString("sector","")?:"",slot.getInt("hp",24800),slot.getLong("saved_at",0L),live(slot))
    }
    fun availableSaves()=storedSaves().filter{it.playable}
    /** Never clear other slots or device settings when deleting an individual save. */
    fun deleteSlot(id:String):Boolean{
        val slot=slots().firstOrNull{it.first==id}?.third?:return false
        return slot.contains("credits")&&clearCampaign(slot,slot===p)
    }
    fun restoreSlot(id:String):Boolean{
        val slot=slots().firstOrNull{it.first==id}?.third?:return false
        return live(slot)&&(slot===p||copy(slot,p))
    }
    fun saveBeforeCombat(s:GameState):Boolean{
        if(s.hp<=0)return false
        return save(s,true)&&copy(p,beforeCombat)
    }
    /** A new campaign replaces only automatic history; manual checkpoint and device settings remain. */
    fun startNewCampaign():Boolean{
        if(!clearCampaign(p,true))return false
        val previousCleared=clearCampaign(previous,false)
        val combatCleared=clearCampaign(beforeCombat,false)
        return previousCleared&&combatCleared
    }
    private fun copy(from:android.content.SharedPreferences,to:android.content.SharedPreferences):Boolean{
        val e=to.edit().clear()
        from.all.forEach{(key,value)->when(value){
            is Int->e.putInt(key,value);is Long->e.putLong(key,value);is Float->e.putFloat(key,value)
            is Boolean->e.putBoolean(key,value);is String->e.putString(key,value)
            else->Unit
        }}
        return e.commit()
    }
    fun saveCheckpoint(s:GameState)=save(s,true)&&copy(p,checkpoint)
    fun restoreCheckpoint()=restoreSlot("manual")
    fun load() = GameState().apply {
        credits=p.getInt("credits",credits); faction=p.getInt("faction",0).coerceIn(0,3)
        shipClass=p.getInt("shipClass",3).coerceIn(0,5); sector=p.getString("sector",sector)?.takeIf{GalaxyCatalog.find(it)!=null} ?: sector
        galaxyOwnership.restore(p.getString("galaxy_ownership_v1","")?:"")
        diplomacy.restore(p.getString("faction_diplomacy_v1",null))
        playerDiplomacy.restore(p.getString("player_diplomacy_v1",null))
        factionContracts.restore(p.getString("faction_contracts_v1",null))
        restoreDynamicContracts(p.getString("dynamic_contracts_v1",null))
        restoreDiplomaticDirector(p.getString("diplomacy_director_v1",null))
        research.restore(p.getString("research_ledger_v1","")?:"")
        relicDefense.restore(p.getString("relic_defense_v1","")?:"")
        earthTransmissionRead=p.getBoolean("earth_transmission_read_v1",false)
        earthCampaignCompleted=p.getBoolean("earth_campaign_completed_v1",false)
        earthSignalDecoded=p.getBoolean("earth_signal_decoded_v1",false)
        earthCampaignOffered=p.getBoolean("earth_campaign_offered_v1",earthSignalDecoded||earthTransmissionRead||earthCampaignCompleted)
        falseWarCampaign.restore(p.getString("false_war_v1","")?:"")
        deadCampaign.restore(p.getString("dead_campaign_v1","")?:"")
        huntCampaign.restore(p.getString("hunt_campaign_v1","")?:"")
        convoyCampaign.restoreFleet(p.getString("convoy_fleet_v1","")?:"")
        convoyCampaign.restoreLocation(p.getString("convoy_location_v1","")?:"")
        convoyCampaign.restore(p.getString("convoy_dialogue_v1","start")?:"start")
        storyCampaign.restoreFleet(p.getString("story_fleet_v1","")?:"")
        storyCampaign.restoreEncounter(p.getString("story_sector_v1","")?:"",p.getInt("story_contact_v1",-1))
        storyCampaign.restore(p.getString("story_dialogue_v1","start")?:"start")
        homeCampaign.restore(p.getBoolean("home_route_decoded_v1",false),p.getBoolean("home_jump_drive_installed_v1",false))
        sound=p.getBoolean("sound",true); effects=p.getBoolean("effects",true); compact=p.getBoolean("compact",false)
        external=p.getBoolean("external",external); volume=p.getInt("volume",50); quality=p.getString("quality",quality) ?: quality
        mined=p.getInt("mined",0); scanned=p.getBoolean("scanned",false); kills=p.getInt("kills",0)
        crew.restore(p.getString("m7_crew_v1",null))
        hp=p.getInt("hp",hp).coerceIn(0,maxHull)
        fun coordinate(key:String)=Double.fromBits(p.getLong(key,0L)).takeIf{it.isFinite()}?:0.0
        restoreFlight(FlightMotion.Pose(
            qx=p.getFloat("pose_qx",0f),qy=p.getFloat("pose_qy",0f),qz=p.getFloat("pose_qz",0f),qw=p.getFloat("pose_qw",1f),
            x=coordinate("pose_x"),y=coordinate("pose_y"),z=coordinate("pose_z"),heading=p.getInt("pose_heading",0)))
        for(kind in FighterWing.Kind.values())fighters.restoreMark(kind,p.getInt("fighter_mark_"+kind.name,1))
        val legacyFighters=!p.getBoolean("fighter_hull_schema_2",false)
        for(kind in FighterWing.Kind.values())for(i in 0 until FighterWing.COUNT_PER_KIND){
            val old=p.getInt("fighter_hull_"+kind.name+"_"+i,if(legacyFighters)kind.legacyHull else kind.maxHull)
            fighters.restoreHull(kind,i,kind.restoredHull(old,legacyFighters))
        }
        droneRosters().forEachIndexed{k,r->for(i in 0 until r.count)r.restore(i,p.getInt("drone_hull_"+k+"_"+i,r.maxHull))}
        if(p.contains("cargo_schema_2")){
            CargoItem.values().forEach{item->
                cargo[item.ordinal]=p.getInt("cargo_item_"+item.name,0).coerceAtLeast(0)
                warehouse[item.ordinal]=p.getInt("warehouse_item_"+item.name,0).coerceAtLeast(0)
            }
            val allocation=CargoGroup.values().map{p.getInt("cargo_share_"+it.name,CargoHold.DEFAULT_SHARES[it.ordinal])}.toIntArray()
            cargoHold.restoreAllocation(allocation)
        }else{
            // The previous abstract resources were counted in tonnes. Preserve quantities and mass.
            cargo.fill(0);warehouse.fill(0)
            val legacy=listOf(CargoItem.IRON_ORE,CargoItem.NICKEL_ORE,CargoItem.LEGACY_COMPONENTS)
            val defaults=intArrayOf(240,56,32)
            legacy.forEachIndexed{i,item->
                cargo[item.ordinal]=p.getInt("cargo"+i,defaults[i]).coerceAtLeast(0)
                warehouse[item.ordinal]=p.getInt("warehouse"+i,0).coerceAtLeast(0)
            }
        }
        stock.indices.forEach { stock[it]=p.getInt("stock"+it,0); installed[it]=p.getBoolean("installed"+it,false); upgrades[it]=p.getInt("upgrade"+it,0) }
        automaticCargo=p.getBoolean("cargo_automatic",true)
        automaticManufacturing=p.getBoolean("m7_automatic_manufacturing_v1",false)
        setJumpDrivePreparation(p.getBoolean("m7_prepare_jump_drive_v1",false))
        workshop.restore(p.getString("m7_workshop_line_v1",null))
        restoreEquipmentOrder(p.getString("m7_equipment_order_v1",null))
        ProductionPlanner.targets.forEach{item->
            productionGoals[item.ordinal]=p.getInt("production_goal_"+item.name,0).coerceIn(0,ProductionPlanner.MAX_TARGET)
            productionPriorities[item.ordinal]=p.getInt("production_priority_"+item.name,3).coerceIn(1,5)
        }
        refreshProductionPlan()
        scannerStock.indices.forEach{i->scannerStock[i]=p.getInt("scanner_stock_"+i,0).coerceIn(0,999)}
        val savedScanner=if(p.contains("scanner_type"))ScannerType.fromId(p.getInt("scanner_type",0))
            else if(installed[6])ScannerType.DETAILED else ScannerType.BASIC
        if(!p.contains("scanner_type"))scannerStock[ScannerType.DETAILED.ordinal]=stock[6].coerceIn(0,999)
        stock[6]=0;restoreScanner(savedScanner)
        Catalog.sectors.filter{it=="Альтаир-7"||it==sector||p.contains("survey_resolution_"+it)}.forEach{sectorName->
            survey.restore(sectorName,p.getInt("survey_resolution_"+sectorName,0),p.getInt("survey_selected_"+sectorName,-1),p.getString("survey_discovered_v1_"+sectorName,null))
            survey.all(sectorName).forEach{deposit->deposit.remaining.indices.forEach{i->
                deposit.remaining[i]=p.getInt("survey_stock_"+sectorName+"_"+deposit.id+"_"+i,deposit.remaining[i]).coerceIn(0,deposit.remaining[i])
            }}
        }
        survey.restoreClock(Double.fromBits(p.getLong("survey_active_time_v1",0L)),sector)
        survey.generatedSectors.forEach{name->
            val recovery=p.getString("survey_recovery_v1_"+name,null)
            if(recovery==null)survey.registerLegacyRecovery(name) else survey.restoreRecovery(name,recovery)
        }
        routeBookmarks.restore(p.getString("route_bookmarks_v1","")?:"")
        reactorStock.indices.forEach{i->reactorStock[i]=p.getInt("reactor_stock_"+i,0).coerceIn(0,999)}
        val savedReactor=if(p.contains("reactor_type"))ReactorType.fromId(p.getInt("reactor_type",0))
            else if(installed[4])ReactorType.BALANCED else ReactorType.BASIC
        if(!p.contains("reactor_type"))reactorStock[ReactorType.BALANCED.ordinal]=stock[4].coerceIn(0,999)
        stock[4]=0;restoreReactor(savedReactor)
        energy=p.getInt("energy",energy).coerceIn(0,maxEnergy)
        energyPriority=EnergyPriority.values().getOrNull(p.getInt("energy_priority",0))?:EnergyPriority.BALANCED
        engineStock.indices.forEach{i->engineStock[i]=p.getInt("engine_stock_"+i,0).coerceIn(0,999)}
        val savedEngine=if(p.contains("engine_type"))EngineType.fromId(p.getInt("engine_type",0))
            else if(installed[5])EngineType.BALANCED else EngineType.BASIC
        if(!p.contains("engine_type"))engineStock[EngineType.BALANCED.ordinal]=stock[5].coerceIn(0,999)
        stock[5]=0;restoreEngine(savedEngine)
        armorStock.indices.forEach{i->armorStock[i]=p.getInt("armor_stock_"+i,0).coerceIn(0,999)}
        val savedArmor=if(p.contains("armor_plate"))ArmorPlate.fromId(p.getInt("armor_plate",0))
            else if(installed[2])ArmorPlate.REINFORCED else ArmorPlate.BASIC
        if(!p.contains("armor_plate"))armorStock[ArmorPlate.REINFORCED.ordinal]=stock[2].coerceIn(0,999)
        stock[2]=0;restoreArmorPlate(savedArmor)
        armor=p.getInt("armor",armor).coerceIn(0,maxArmor)
        shieldStock.indices.forEach{i->shieldStock[i]=p.getInt("shield_stock_"+i,0).coerceIn(0,999)}
        val savedGenerator=if(p.contains("shield_generator"))ShieldGenerator.fromId(p.getInt("shield_generator",0))
            else if(installed[3])ShieldGenerator.BALANCED else ShieldGenerator.BASIC
        if(!p.contains("shield_generator"))shieldStock[ShieldGenerator.BALANCED.ordinal]=stock[3].coerceIn(0,999)
        stock[3]=0;restoreShieldGenerator(savedGenerator)
        if(!p.getBoolean("physical_basic_equipment_v1",false)){
            if(armorPlate!=ArmorPlate.BASIC&&armorStock[0]==0)armorStock[0]=1
            if(shieldGenerator!=ShieldGenerator.BASIC&&shieldStock[0]==0)shieldStock[0]=1
            if(reactor!=ReactorType.BASIC&&reactorStock[0]==0)reactorStock[0]=1
            if(engine!=EngineType.BASIC&&engineStock[0]==0)engineStock[0]=1
            if(scanner!=ScannerType.BASIC&&scannerStock[0]==0)scannerStock[0]=1
        }
        hullDamage.restore(p.getString("hull_damage_v1",null));reconcileHullDamage()
        shield=p.getInt("shield",shield).coerceIn(0,maxShield)
        recovery.restoreDelay(p.getFloat("shield_delay",0f))
        turretSlots.indices.forEach{i->
            val id=p.getInt("turret_slot_"+i,WeaponLayout.defaults[i].ordinal)
            turretSlots[i]=TurretType.fromId(id)?.takeIf{WeaponLayout.compatible(i,it)}
        }
        turretStock.indices.forEach{i->turretStock[i]=p.getInt("turret_stock_"+i,0).coerceAtLeast(0)}
        missileCells.indices.forEach{i->missileCells[i]=MissileType.fromId(p.getInt("missile_cell_"+i,MissileType.STANDARD.ordinal))}
        missileStock.indices.forEach{i->missileStock[i]=p.getInt("missile_stock_"+i,missileStock[i]).coerceIn(0,9999)}
        selectedMissile=MissileType.fromId(p.getInt("missile_selected",MissileType.STANDARD.ordinal))?:MissileType.STANDARD
        missileSalvo=p.getBoolean("missile_salvo",false);autoMissiles=p.getBoolean("missile_auto",false)
        combat.turrets.configure(turretSlots)
        MountClass.values().forEach{group->
            val role=TurretRig.Role.values().getOrNull(p.getInt("turret_role_"+group.name,TurretRig.Role.ALL.ordinal))?:TurretRig.Role.ALL
            combat.turrets.setRole(group,role)
        }
        claimed.indices.forEach { claimed[it]=p.getBoolean("claimed"+it,false) }
        p.getString("journal",null)?.let { journal.clear(); journal.addAll(it.split("\n").take(100)) }
        restoreWorld(p.getString("altair_economy_v1",null),p.getString("altair_traffic_v1",null))
        com.astraquor.game.render.FactionTraffic.sectors.forEach{name->
            p.getString("faction_traffic_v1_"+name,null)?.let{restoreFactionTraffic(name,it)}
        }
        restoreGalaxyEconomyClock(p.getString("galaxy_economy_clock_v1",null))
        restoreInterstellarLogistics(p.getString("interstellar_logistics_v1",null))
        restoreMilitaryPatrols(p.getString("military_patrols_v1",null))
        restoreAlliedMining(p.getString("allied_mining_v1",null))
        val cargoRestored=cargoDebris.restore(p.getString("cargo_debris_v1",null))
        if(wreckField.restore(p.getString("wreck_field_v1",null))&&cargoRestored)wreckField.reconcileSalvage(cargoDebris)
        restorePirates(p.getString("pirate_fleet_v1",null))
        restoreShipDisputes(p.getString("ship_disputes_v1",null))
        restoreFleetProduction(p.getString("fleet_production_v1",null))
        restoreDocking(p.getString("player_docking_v1","")?:"")
        missionTracking.restore(p.getString("mission_tracking_v1",null))
        trackedMissionKeys()
        prologue.restore(p.getString("prologue_v1",null))
        factionIntel.restore(p.getString("faction_intel_v1",null))
        prologue.visit(sector)
        restoreTechnology(p.getString("m7_technology_v1",null))
        restoreCommandNews(p.getString("command_news_v1",null))
        refreshProductionPlan()
        if(namespace=="astraquor.v1"&&!p.contains("credits"))initializePrologue()
    }
    fun save(s: GameState, immediate:Boolean=false):Boolean {
        // Never overwrite a playable slot with a destroyed M7, even on pause or exit.
        if(s.hp<=0)return false
        val now=System.currentTimeMillis()
        if(live(p)&&(!live(previous)||now-previous.getLong("saved_at",0L)>=60_000L))copy(p,previous)
        s.reconcileHullDamage()
        s.trackedMissionKeys()
        val e=p.edit().putLong("saved_at",now).putInt("credits",s.credits).putInt("faction",s.faction).putInt("shipClass",s.shipClass).putString("sector",s.sector)
            .putBoolean("sound",s.sound).putBoolean("effects",s.effects).putBoolean("compact",s.compact).putBoolean("external",s.external)
            .putInt("volume",s.volume).putString("quality",s.quality).putInt("mined",s.mined).putBoolean("scanned",s.scanned).putInt("kills",s.kills)
            .putInt("hp",s.hp).putString("hull_damage_v1",s.hullDamage.encode()).putInt("armor",s.armor).putInt("shield",s.shield).putInt("energy",s.energy).putString("journal",s.journal.joinToString("\n"))
            .putLong("pose_x",s.pose.x.toBits()).putLong("pose_y",s.pose.y.toBits()).putLong("pose_z",s.pose.z.toBits())
            .putInt("pose_heading",s.pose.heading)
            .putFloat("pose_qx",s.pose.qx).putFloat("pose_qy",s.pose.qy).putFloat("pose_qz",s.pose.qz).putFloat("pose_qw",s.pose.qw)
        e.putString("faction_intel_v1",s.factionIntel.encode()).putString("prologue_v1",s.prologue.encode()).putString("m7_technology_v1",s.technology.encode())
        e.putBoolean("fighter_hull_schema_2",true)
        for(kind in FighterWing.Kind.values())e.putInt("fighter_mark_"+kind.name,s.fighters.mark(kind))
        for(kind in FighterWing.Kind.values())for(i in 0 until FighterWing.COUNT_PER_KIND)e.putInt("fighter_hull_"+kind.name+"_"+i,s.fighters.hull(kind,i))
        s.droneRosters().forEachIndexed{k,r->for(i in 0 until r.count)e.putInt("drone_hull_"+k+"_"+i,r[i])}
        e.putBoolean("cargo_schema_2",true).putBoolean("cargo_automatic",s.automaticCargo)
            .putBoolean("m7_automatic_manufacturing_v1",s.automaticManufacturing).putBoolean("m7_prepare_jump_drive_v1",s.prepareJumpDrive)
            .putString("m7_crew_v1",s.crew.encode())
            .putString("m7_workshop_line_v1",s.workshop.encode())
            .putString("m7_equipment_order_v1",s.encodeEquipmentOrder())
        ProductionPlanner.targets.forEach{item->
            e.putInt("production_goal_"+item.name,s.productionGoals[item.ordinal])
            e.putInt("production_priority_"+item.name,s.productionPriorities[item.ordinal])
        }
        CargoItem.values().forEach{item->e.putInt("cargo_item_"+item.name,s.cargo[item.ordinal]).putInt("warehouse_item_"+item.name,s.warehouse[item.ordinal])}
        CargoGroup.values().forEach{group->e.putInt("cargo_share_"+group.name,s.cargoHold.share(group))}
        s.stock.indices.forEach { e.putInt("stock"+it,s.stock[it]).putBoolean("installed"+it,s.installed[it]).putInt("upgrade"+it,s.upgrades[it]) }
        e.putString("route_bookmarks_v1",s.routeBookmarks.encode()).putString("galaxy_ownership_v1",s.galaxyOwnership.encode())
            .putString("research_ledger_v1",s.research.encode())
            .putString("relic_defense_v1",s.relicDefense.encode(s.relicDecoder.target?.systemId))
            .putBoolean("earth_transmission_read_v1",s.earthTransmissionRead).putBoolean("earth_campaign_completed_v1",s.earthCampaignCompleted)
            .putBoolean("earth_signal_decoded_v1",s.earthSignalDecoded).putBoolean("earth_campaign_offered_v1",s.earthCampaignOffered)
            .putString("false_war_v1",s.falseWarCampaign.encode())
            .putString("dead_campaign_v1",s.deadCampaign.encode())
            .putString("hunt_campaign_v1",s.huntCampaign.encode())
            .putString("convoy_fleet_v1",s.convoyCampaign.encodeFleet())
            .putString("convoy_location_v1",s.convoyCampaign.encodeLocation())
            .putString("convoy_dialogue_v1",s.convoyCampaign.nodeId)
            .putString("story_fleet_v1",s.storyCampaign.encodeFleet())
            .putString("story_sector_v1",s.storyCampaign.encounterSector)
            .putInt("story_contact_v1",s.storyCampaign.encounterId)
            .putString("story_dialogue_v1",s.storyCampaign.nodeId)
            .putBoolean("home_route_decoded_v1",s.homeCampaign.completed)
            .putBoolean("home_jump_drive_installed_v1",s.homeCampaign.driveInstalled)
        e.putBoolean("physical_basic_equipment_v1",true)
        e.putInt("scanner_type",s.scanner.ordinal)
        s.scannerStock.indices.forEach{i->e.putInt("scanner_stock_"+i,s.scannerStock[i])}
        e.putLong("survey_active_time_v1",s.survey.activeSeconds.toBits())
        e.putString("galaxy_economy_clock_v1",s.encodeGalaxyEconomyClock())
        // A fresh campaign must not resurrect any previous sector's ore or timer.
        val knownSectors=s.survey.generatedSectors.toSet()
        Catalog.sectors.filter{it !in knownSectors&&p.contains("survey_resolution_"+it)}.forEach{name->
            e.remove("survey_resolution_"+name).remove("survey_selected_"+name).remove("survey_recovery_v1_"+name).remove("survey_discovered_v1_"+name)
            for(id in 0 until SectorSurvey.depositCount(name))for(i in 0..5)e.remove("survey_stock_"+name+"_"+id+"_"+i)
        }
        s.survey.generatedSectors.forEach{sectorName->
            e.putString("survey_recovery_v1_"+sectorName,s.survey.encodeRecovery(sectorName))
            e.putInt("survey_resolution_"+sectorName,s.survey.resolution(sectorName))
            e.putInt("survey_selected_"+sectorName,s.survey.selected(sectorName)?.id?:-1)
            val discovered=s.survey.encodeDiscovered(sectorName)
            if(discovered==null)e.remove("survey_discovered_v1_"+sectorName) else e.putString("survey_discovered_v1_"+sectorName,discovered)
            s.survey.all(sectorName).forEach{deposit->deposit.remaining.indices.forEach{i->e.putInt("survey_stock_"+sectorName+"_"+deposit.id+"_"+i,deposit.remaining[i])}}
        }
        e.putInt("reactor_type",s.reactor.ordinal).putInt("energy_priority",s.energyPriority.ordinal)
        s.reactorStock.indices.forEach{i->e.putInt("reactor_stock_"+i,s.reactorStock[i])}
        e.putInt("engine_type",s.engine.ordinal)
        s.engineStock.indices.forEach{i->e.putInt("engine_stock_"+i,s.engineStock[i])}
        e.putInt("armor_plate",s.armorPlate.ordinal)
        s.armorStock.indices.forEach{i->e.putInt("armor_stock_"+i,s.armorStock[i])}
        e.putInt("shield_generator",s.shieldGenerator.ordinal).putFloat("shield_delay",s.recovery.shieldDelayRemaining)
        s.shieldStock.indices.forEach{i->e.putInt("shield_stock_"+i,s.shieldStock[i])}
        s.turretSlots.forEachIndexed{i,type->e.putInt("turret_slot_"+i,type?.ordinal?:-1)}
        s.turretStock.indices.forEach{i->e.putInt("turret_stock_"+i,s.turretStock[i])}
        MountClass.values().forEach{group->e.putInt("turret_role_"+group.name,s.combat.turrets.role(group).ordinal)}
        s.missileCells.forEachIndexed{i,type->e.putInt("missile_cell_"+i,type?.ordinal?:-1)}
        s.missileStock.indices.forEach{i->e.putInt("missile_stock_"+i,s.missileStock[i])}
        e.putInt("missile_selected",s.selectedMissile.ordinal).putBoolean("missile_salvo",s.missileSalvo).putBoolean("missile_auto",s.autoMissiles)
        s.claimed.indices.forEach { e.putBoolean("claimed"+it,s.claimed[it]) }
        e.putString("altair_economy_v1",s.altairWorld.market.encode())
            .putString("altair_traffic_v1",s.altairWorld.encodeTraffic())
            .putString("player_docking_v1",s.encodeDocking())
            .putString("interstellar_logistics_v1",s.encodeInterstellarLogistics())
            .putString("fleet_production_v1",s.encodeFleetProduction())
            .putString("faction_diplomacy_v1",s.diplomacy.encode())
            .putString("player_diplomacy_v1",s.playerDiplomacy.encode())
            .putString("faction_contracts_v1",s.factionContracts.encode())
            .putString("dynamic_contracts_v1",s.dynamicContracts.encode())
            .putString("command_news_v1",s.encodeCommandNews())
            .putString("mission_tracking_v1",s.missionTracking.encode())
            .putString("diplomacy_director_v1",s.encodeDiplomaticDirector())
            .putString("military_patrols_v1",s.encodeMilitaryPatrols())
            .putString("allied_mining_v1",s.encodeAlliedMining())
            .putString("cargo_debris_v1",s.cargoDebris.encode())
            .putString("wreck_field_v1",s.wreckField.encode())
            .putString("pirate_fleet_v1",s.encodePirates())
            .putString("ship_disputes_v1",s.encodeShipDisputes())
        com.astraquor.game.render.FactionTraffic.sectors.forEach{name->
            val data=s.encodeFactionTraffic(name)
            if(data==null)e.remove("faction_traffic_v1_"+name) else e.putString("faction_traffic_v1_"+name,data)
        }
        return if(immediate)e.commit() else {e.apply();true}
    }
}


