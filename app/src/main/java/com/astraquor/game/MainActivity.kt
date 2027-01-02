package com.astraquor.game

import android.os.Bundle
import com.astraquor.game.audio.AudioManager as GameAudioManager
import android.view.View
import android.widget.FrameLayout
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.astraquor.game.model.*
import com.astraquor.game.render.SpaceScene
import com.astraquor.game.render.ArkonBridge
import com.astraquor.game.render.ShipScale
import com.astraquor.game.ui.*

class MainActivity:AndroidApplication(){
    private lateinit var audio:GameAudioManager
    private lateinit var root:FrameLayout
    private lateinit var overlay:FrameLayout
    private lateinit var state:GameState
    private lateinit var store:StateStore
    private lateinit var hud:Hud
    private lateinit var screens:Screens
    private val scene=SpaceScene()
    private lateinit var memoryDiagnostics:MemoryDiagnostics
    private var lastMemorySnapshot=0L
    private var lastNeighbourRockSnapshot=0L
    private var neighbourRockSector=""
    private val flightHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private var lastFlightTick=0L
    private var lastStoryGateCheck=0L
    private var audioMiningIds=emptySet<Int>()
    private var audioFighterIds=emptySet<Int>()
    private var audioScoutActive=false
    private var audioDrilling=false
    private var audioTarget:Int?=null
    private var audioLowHull=false
    private var audioLowShield=false
    private var audioPreviousShield:Int?=null
    private var audioThrust=0
    private var audioCruise=false
    private var audioWormhole=false
    private var audioPlanetDanger=false
    private var audioEnemyRadar=false
    private var audioRadarSector=""
    private var lastCombatRefresh=0L
    private var lastWorldSave=0L
    private var encounterSaveActive=false
    private val anomalyNotices=java.util.ArrayDeque<String>()
    private fun notifyAnomalyDialogue(message:String){
        anomalyNotices.addLast(message)
        showNextReward()
    }
    private data class RewardNotice(val message:String,val reward:DynamicContracts.Reward?=null,val reputation:Int=0)
    private val rewardNotices=java.util.ArrayDeque<RewardNotice>()
    private var stationTradePending=false
    private var rewardDialog:android.app.Dialog?=null
    private var pirateDialogueShown=false
    private fun notifyReward(message:String){
        rewardNotices.addLast(RewardNotice(message))
        showNextReward()
    }
    private fun showNextReward(){
        if(com.astraquor.game.ui.MissionUi.dialogueOpen||rewardDialog!=null||(rewardNotices.isEmpty()&&anomalyNotices.isEmpty())||isFinishing||isDestroyed)return
        val isReward=rewardNotices.isNotEmpty()
        val notice=if(isReward)rewardNotices.removeFirst() else RewardNotice(anomalyNotices.removeFirst())
        audio.playNotice()
        rewardDialog=com.astraquor.game.ui.MissionUi.show(
            com.astraquor.game.ui.Theme(this),
            if(isReward)"Награда получена" else "М7 · Связь с экипажем",
            if(isReward)"Получено" else "",
            notice.message,
            close="ОК",mandatory=true,onDismiss={rewardDialog=null;showNextReward()},reward=notice.reward,reputation=notice.reputation
        )
    }
    private fun showPrologueBriefing(){
        val progress=state.prologue
        if(testMode||!progress.briefingPending||state.hp<=0||rewardDialog!=null||
            state.battle||com.astraquor.game.ui.MissionUi.dialogueOpen||isFinishing||isDestroyed)return
        val stage=progress.stage
        if(stage==PrologueProgress.Stage.SALVAGE&&(state.scoutMissionEngaged||state.pirateDemand||state.trafficContacts.any{it.pirate&&state.hostileToPlayer(it)}))return
        audio.playNotice()
        rewardDialog=MissionUi.show(Theme(this),"М7 · "+stage.title,stage.speaker,state.prologueBriefing(),
            close="ОК",mandatory=true,onClose={
                progress.acknowledge()
                if(!suppressSave)store.save(state,true)
                hud.refresh()
            },onDismiss={rewardDialog=null;showNextReward()})
    }
    private fun showFirstContact(){
        if(testMode||rewardDialog!=null||MissionUi.dialogueOpen||isFinishing||isDestroyed)return
        val faction=state.pendingFirstContact()?:return
        fun reply(peaceful:Boolean){
            if(!state.respondFirstContact(faction,peaceful))return
            if(!suppressSave)store.save(state,true)
            hud.refresh()
            notifyAnomalyDialogue(state.firstContactFollowUp(faction,peaceful))
        }
        audio.playNotice()
        rewardDialog=MissionUi.show(Theme(this),"Первый контакт · "+Catalog.factions[faction].name,"Представитель фракции",
            state.firstContactMessage(faction)+"\n\nАСТРА: Капитан, мы на чужой территории. Рекомендую сообщить о мирных намерениях.",
            actions=listOf("Мы прибыли случайно. Наши намерения мирные." to {reply(true)}),
            close="Не раскрывать намерения",mandatory=true,onClose={reply(false)},portraitAsset=DialoguePortraits.faction(faction),
            onDismiss={rewardDialog=null;showNextReward()})
    }
    private val flightTick=object:Runnable{
        override fun run(){
            FlightCrashReport.uiStage="flight tick"
            val now=android.os.SystemClock.elapsedRealtime()
            val dt=if(lastFlightTick==0L)0f else (now-lastFlightTick)/1000f
            lastFlightTick=now
            if(loadingFlight&&state.interstellarDestination!=null&&scene.jumpEnteredRequest==flightRequest){
                if(state.commitInterstellarJump()){
                    state.consumeInterstellarJump()
                    syncScene()
                    scene.jumpDestinationReadyRequest=flightRequest
                    if(!suppressSave)store.save(state)
                }
            }
            if(loadingFlight&&jumpStatus!=null&&lastJumpAudioPhase!=scene.jumpPhase){
                lastJumpAudioPhase=scene.jumpPhase
                if(lastJumpAudioPhase=="ENTRY")audio.play("audio/engines/acceleration.ogg","engines")
            }
            // The renderer latches the exit event independently of the HUD.
            // Even if the loading view disappears, its sound is not lost.
            if(flightRequest>0&&scene.jumpExitedRequest==flightRequest&&lastJumpExitRequest!=flightRequest){
                lastJumpExitRequest=flightRequest
                audio.playHyperspaceExit()
            }
            if(loadingFlight)jumpStatus?.text=when(scene.jumpPhase){
                "CHARGE"->"ЗАРЯДКА ГИПЕРДВИГАТЕЛЯ · "+jumpDestinationLabel
                "ENTRY"->"ВХОД В ГИПЕРПРОСТРАНСТВО"
                "EXIT"->"ВЫХОД ИЗ ГИПЕРПРОСТРАНСТВА"
                else->"ГИПЕРПРОСТРАНСТВО · "+jumpDestinationLabel
            }
            if(loadingFlight&&scene.flightFrameReady==flightRequest){
                loadingView?.let{root.removeView(it)};loadingView=null; jumpStatus=null
                loadingFlight=false
                flightStarted=true
                overlay.getChildAt(0).visibility=View.VISIBLE
                hud.refreshFlight();hud.refresh()
                // Never advance by elapsed loading time, even on a slow device.
                flightHandler.postDelayed(this,33L);return
            }
            // A new session waits for the first prepared interactive frame. After
            // that command pages remain live; only the actual loading barrier pauses.
            if(gameSessionActive&&!loadingFlight&&(flightStarted||testMode)){
                showNextReward()
                if(!testMode){
                    if(state.advancePrologue()&&!suppressSave)store.save(state,true)
                    showPrologueBriefing()
                    showFirstContact()
                }
                val wasAlive=state.hp>0
                val wasBattle=state.battle
                val wasDocking=state.docking.phase
                val wasSector=state.sector
                val decoding=state.relicDecoder.target
                FlightCrashReport.uiStage="world simulation"
                state.advanceFlight(dt)
                FlightCrashReport.uiStage="flight systems"
                val danger=state.planetaryDanger!=null||state.cometDanger!=null||state.blackHoleField!=null||state.ionField!=null||state.solarStormAlert!=null||state.wormhole.active||state.relicVisual?.defense!=null||state.approachWarning?.let{it.startsWith("СТОЛКНОВЕНИЕ")||it.startsWith("ТОРМОЖЕНИЕ")}==true
                if(danger&&!audioPlanetDanger)audio.play("audio/interface/notification.ogg","alerts")
                audioPlanetDanger=danger
                val thrust=state.pose.thrust
                val stationMotion=state.docking.phase==DockingPilot.Phase.APPROACH||state.docking.phase==DockingPilot.Phase.DEPARTURE
                if(stationMotion||state.pose.speed==0&&thrust==0)audio.stopEngine() else audio.updateEngine(thrust,state.pose.speed,!state.external)
                audio.updateStationMotion(stationMotion,!state.external)
                audio.updateIonAmbience(state.ionField!=null)
                audio.updateStationAmbience(state.stationTerminalOpen&&state.docking.docked)
                audio.updateAnomalyAmbience(state.blackHoleField!=null,(state.wormhole.active||state.currentSystem.researchSites.any{it.kind.name=="WORMHOLE"&&it.body.surfaceDistance(state.pose)<=ResearchSite.STUDY_RANGE}),state.currentSystem.researchSites.any{it.kind==ResearchKind.RELIC&&it.body.surfaceDistance(state.pose)<=ResearchSite.STUDY_RANGE})
                audio.updateEnergy((state.engineDemand/state.energyRecoveryRate.coerceAtLeast(1)+(1f-state.energy.toFloat()/state.maxEnergy.coerceAtLeast(1))).coerceIn(0f,1f),state.shield.toFloat()/state.maxShield.coerceAtLeast(1),!state.external,state.hp>0,state.pose.speed==0&&thrust==0&&!stationMotion)
                if(kotlin.math.abs(thrust)-kotlin.math.abs(audioThrust)>=20)audio.play("audio/engines/acceleration.ogg","engines")
                if(kotlin.math.abs(audioThrust)-kotlin.math.abs(thrust)>=20)audio.play("audio/engines/braking.ogg","engines")
                audioThrust=thrust
                val cruise=state.cruiseIntensity>0.1f
                val wormhole=state.wormholeIntensity>0.1f
                if(cruise&&!audioCruise)audio.play("audio/engines/cruise_enter.ogg","engines")
                if(wormhole&&!audioWormhole)audio.play("audio/engines/wormhole_transit.ogg","engines")
                if(wasSector!=state.sector&&!wormhole)audio.play("audio/engines/sector_jump.ogg","engines")
                audioCruise=cruise;audioWormhole=wormhole
                if(decoding!=null&&state.research.complete(decoding)){
                    if(!suppressSave)store.save(state)
                    notifyReward("Получен "+decoding.kind.artifact+" · кристаллы "+state.homeCampaign.progress+"/"+HomeCampaign.REQUIRED)
                }
                val enemyNearby=state.radarEnemyNearby()
                if(audioRadarSector!=state.sector){audioRadarSector=state.sector;audioEnemyRadar=false}
                if(enemyNearby&&!audioEnemyRadar)audio.play("audio/interface/enemy_radar.ogg","interface")
                audioEnemyRadar=enemyNearby
                val encounter=wasBattle||enemyNearby
                if(encounter&&!encounterSaveActive&&!suppressSave&&state.hp>0){
                    encounterSaveActive=store.saveBeforeCombat(state)
                }else if(!encounter)encounterSaveActive=false
                if(wasBattle)state.combat.advance(state,dt) else {state.advanceRecovery(dt);state.combat.advanceEffects(dt);state.combat.advanceStory(state,dt)}
                val delivered=state.advanceMining(dt)
                val surveyed=state.advanceScout(dt)
                val repaired=state.repairDrone.advance(state,dt)
                // Sorties remain on patrol after combat until explicitly recalled.
                state.fighters.advance(state,dt)
                val manufactured=state.advanceWorkshop(dt)
                val serviced=state.serviceHangar()
                fun operation(name:String)=audio.play("audio/operations/"+name+".ogg","environment")
                if(wasDocking!=state.docking.phase){
                    when(state.docking.phase){
                        DockingPilot.Phase.APPROACH->Unit
                        DockingPilot.Phase.DOCKED->{operation("dock_clamp");stationTradePending=true}
                        DockingPilot.Phase.DEPARTURE->Unit
                        else->Unit
                    }
                }
                if(!state.docking.docked)stationTradePending=false
                if(stationTradePending&&state.docking.docked&&rewardDialog==null&&!MissionUi.dialogueOpen&&root.isAttachedToWindow&&!isFinishing&&!isDestroyed){
                    stationTradePending=false
                    if(!state.stationTerminalOpen)StationServices.show(Theme(this@MainActivity),root,state,::changed)
                }
                val mining=state.mining.snapshots()
                val miningIds=mining.map{it.id}.toSet()
                val fighterSnapshots=state.fighters.snapshots()
                val fighterIds=fighterSnapshots.map{it.flight.id}.toSet()
                audio.updateFighterAudio(fighterSnapshots.filterNot{it.flight.launching}.map{val f=it.flight;kotlin.math.sqrt(f.x*f.x+f.y*f.y+f.z*f.z)})
                if((miningIds-audioMiningIds).isNotEmpty())operation("mining_drone_loop")
                if((audioMiningIds-miningIds).isNotEmpty()&&delivered)operation("drone_return")
                if((fighterIds-audioFighterIds).isNotEmpty())operation(if(kotlin.random.Random.nextBoolean()) "fighter_launch" else "fighter_launch_alt")
                if((audioFighterIds-fighterIds).isNotEmpty()&&serviced>0)operation("fighter_landing")
                val scoutActive=state.scout.snapshot()!=null
                audio.updateDroneAudio(miningIds.isNotEmpty(),state.repairDrone.airborne>state.repairDrone.working,scoutActive,mining.any{it.drilling},state.repairDrone.working>0)
                if(scoutActive&&!audioScoutActive)operation("drone_launch")
                if(!scoutActive&&audioScoutActive)operation("drone_return")
                val drilling=mining.any{it.drilling}
                
                if(delivered)operation("cargo_transfer")
                audioMiningIds=miningIds;audioFighterIds=fighterIds
                audioScoutActive=scoutActive;audioDrilling=drilling
                val fighterChanged=state.fighters.consumeRosterChange()
                val droneChanged=state.droneRosters().map{it.consumeChange()}.any{it}
                if((delivered||surveyed||repaired||manufactured||serviced>0||fighterChanged||droneChanged)&&!suppressSave)store.save(state)
                if(state.convoyCampaign.nodeId !in listOf("offered","contact"))convoyDialogueShown=false
                if(!state.pirateDemand)pirateDialogueShown=false
                if(state.pirateDemand&&!pirateDialogueShown&&!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null){
                    pirateDialogueShown=true;audio.playNotice();hud.showPirateDemand()
                }
                if(!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&state.convoyCampaign.nodeId in listOf("offered","contact")&&!state.battle&&!state.docking.locked&&state.campaignBlock(2)==null&&!convoyDialogueShown&&!com.astraquor.game.ui.MissionUi.wasDeferred(state.convoyCampaign.current)){convoyDialogueShown=true;audio.playNotice();showConvoyDialogue();if(!suppressSave)store.save(state)}
                val storyResultBefore=state.storyCampaign.missionResult
                val convoyWasEscorting=state.convoyCampaign.escorting
                val convoyResultBefore=state.convoyCampaign.result
                if(huntReplaySeen!=state.huntCampaign.replayCount){huntReplaySeen=state.huntCampaign.replayCount;huntDialogueShown=false;huntBriefingShown=false;com.astraquor.game.ui.MissionUi.clearDeferred(HuntCampaign.nodes.values)}
                val huntResultBefore=state.huntCampaign.result
                val warWasSettled=state.falseWarCampaign.settled
                val earthWasOffered=state.earthCampaignOffered
                state.advanceTraffic(dt)
                state.reconcileHullDamage()
                if(!earthWasOffered&&state.earthCampaignOffered){
                    if(!suppressSave)store.save(state)
                    earthNoticePending=true
                }
                if(wasAlive&&state.hp<=0)state.emitPlayerExplosion()
                if(!warWasSettled&&state.falseWarCampaign.settled){
                    if(!suppressSave)store.save(state)
                    val amount=when(state.falseWarCampaign.nodeId){"peace"->60000;"side"->40000;else->0}
                    if(amount>0)notifyReward(state.falseWarCampaign.result+"\nНачислено: "+amount+" кр.")
                }
                if(!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked&&state.huntCampaign.available&&state.campaignBlock(6)==null&&state.huntCampaign.result.isEmpty()&&!huntDialogueShown&&!com.astraquor.game.ui.MissionUi.wasDeferred(state.huntCampaign.current)){
                    huntDialogueShown=true;state.storyCampaign.unread=true;audio.playNotice();showHuntDialogue()
                }
                if(!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked&&state.huntCampaign.needsBriefing&&state.campaignReadinessBlock(6)==null&&!huntBriefingShown){showHuntBriefing()}
                if(huntResultBefore.isEmpty()&&state.huntCampaign.result.isNotEmpty()){
                    if(!suppressSave)store.save(state)
                    if(state.huntCampaign.paidReward<=0)audio.playNotice()
                    if(state.huntCampaign.paidReward>0)notifyReward(state.huntCampaign.result+"\nНачислено: "+state.huntCampaign.paidReward+" кр.\nТекущий баланс: "+state.credits+" кр.") else notifyAnomalyDialogue(state.huntCampaign.result)
                }
                if(!convoyWasEscorting&&state.convoyCampaign.escorting)convoyFollowPending=true
                if(convoyFollowPending&&!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null){
                    convoyFollowPending=false
                    state.storyCampaign.unread=true
                    if(!suppressSave)store.save(state)
                    audio.playNotice()
                    com.astraquor.game.ui.MissionUi.show(Theme(this@MainActivity),"Конвой освобождён","АСТРА",
                        "Следовать за ведущим грузовым кораблём до станции?",
                        listOf("Следовать" to {
                            val leader=state.convoyCampaign.leaderId
                            if(leader!=null&&state.startShipRoute(leader)){changed()}
                            else android.widget.Toast.makeText(this@MainActivity,"Автопилот сейчас недоступен",android.widget.Toast.LENGTH_SHORT).show()
                        }),close="Позже")
                }
                if(convoyResultBefore.isEmpty()&&state.convoyCampaign.result.isNotEmpty()){
                    if(!suppressSave)store.save(state)
                    if(state.convoyCampaign.result.startsWith("Конвой доставлен"))notifyReward(state.convoyCampaign.result) else {audio.playNotice();android.widget.Toast.makeText(this@MainActivity,state.convoyCampaign.result,android.widget.Toast.LENGTH_LONG).show()}
                }
                if(storyResultBefore.isEmpty()&&state.storyCampaign.missionResult.isNotEmpty()){
                    state.storyCampaign.unread=true
                    if(!suppressSave)store.save(state)
                    if(state.storyCampaign.missionResult.endsWith(" cr"))notifyReward(state.storyCampaign.missionResult) else {audio.playNotice();android.widget.Toast.makeText(this@MainActivity,state.storyCampaign.missionResult,android.widget.Toast.LENGTH_LONG).show()}
                }
                val checkStory=now-lastStoryGateCheck>=500L
                if(checkStory)lastStoryGateCheck=now
                if(checkStory&&!state.storyCampaign.discovered&&!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked&&state.campaignBlock(1)==null&&state.storyCampaign.detect(state.sector,state.pose,state.trafficContacts)){
                    state.log("АСТРА: перехвачен сигнал · откройте Задания")
                    audio.playNotice()
                    showStoryDialogue()
                    if(!suppressSave)store.save(state)
                }
                if(earthNoticePending&&!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked){
                    earthNoticePending=false;audio.playNotice()
                    com.astraquor.game.ui.MissionUi.show(Theme(this@MainActivity),"Входящая связь","АСТРА","Обнаружена возможная земная сигнатура. Подробности в разделе «Задания».",close="ОК")
                }
                val war=state.falseWarCampaign
                if(!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked&&war.available&&state.campaignBlock(4)==null&&!war.completed&&war.current.choices.isNotEmpty()&&warDialogueSeen!=war.nodeId&&!com.astraquor.game.ui.MissionUi.wasDeferred(war.current)){
                    warDialogueSeen=war.nodeId
                    audio.playNotice()
                    com.astraquor.game.ui.MissionUi.dialogue(com.astraquor.game.ui.Theme(this@MainActivity),com.astraquor.game.model.FalseWarCampaign.TITLE,{war.current}){i->chooseCampaignWithNotice(4,i).also{if(it){warDialogueSeen=war.nodeId;if(!suppressSave)store.save(state);hud.refresh()}}}
                }
                val dead=state.deadCampaign
                if(!com.astraquor.game.ui.MissionUi.dialogueOpen&&rewardDialog==null&&!state.battle&&!state.docking.locked&&dead.available&&state.campaignBlock(5)==null&&!dead.completed&&dead.current.choices.isNotEmpty()&&deadDialogueSeen!=dead.nodeId&&!com.astraquor.game.ui.MissionUi.wasDeferred(dead.current)){
                    deadDialogueSeen=dead.nodeId
                    audio.playNotice()
                    com.astraquor.game.ui.MissionUi.dialogue(com.astraquor.game.ui.Theme(this@MainActivity),com.astraquor.game.model.DeadSystemCampaign.TITLE,{dead.current}){i->chooseCampaignWithNotice(5,i).also{if(it){deadDialogueSeen=dead.nodeId;if(!suppressSave)store.save(state);hud.refresh();if(dead.completed)notifyReward(dead.result)}}}
                }
                audio.updateBattleMusic(state.battle)

                if((now-lastWorldSave>=15_000L||wasDocking!=state.docking.phase||wasSector!=state.sector)&&!suppressSave){lastWorldSave=now;store.save(state)}
                val selected=state.targeting.selected?.id
                if(selected!=audioTarget&&selected!=null)audio.play("audio/interface/target_acquired.ogg","interface")
                audioTarget=selected
                val lowHull=state.hp<6200
                if((audioPreviousShield ?: 0)>0 && state.shield<=0)audio.play("audio/combat/shield_break.ogg","weapons")
                audioPreviousShield=state.shield
                val lowShield=state.shield<state.maxShield/5
                if(lowHull&&!audioLowHull)audio.play("audio/interface/hull_critical.ogg","alerts")
                if(lowShield&&!audioLowShield)audio.play("audio/interface/shield_low.ogg","alerts")
                audioLowHull=lowHull;audioLowShield=lowShield
                if(surveyed)audio.play("audio/interface/scanner_complete.ogg","interface")
                if(wasBattle&&!state.battle&&!suppressSave)store.save(state)
                // Keep rendering snapshots current in flight (including its loading
                // frame), but do not spend time refreshing the hidden flight HUD.
                if(activePage==null){
                    FlightCrashReport.uiStage="scene snapshot"
                    syncScene()
                    if(!loadingFlight){
                        FlightCrashReport.uiStage="flight HUD"
                        hud.refreshFlight()
                        if(now-lastCombatRefresh>=200L||(wasBattle&&!state.battle)){
                            lastCombatRefresh=now;hud.refresh()
                        }
                        hud.updateTargetMarks(scene.targetMarks)
                        hud.updateCargoMarks(scene.cargoMarks)
                        hud.updateWreckMarks(scene.wreckMarks)
                        hud.updateResourceMark(scene.resourceMark)
                        hud.updateAsteroidMarks(scene.asteroidMarks)
                        hud.updateCelestialMarks(scene.celestialMarks)
                    }
                }
            }
            flightHandler.postDelayed(this,33L)
        }
    }
    private var flightStarted=false
    private var loadingFlight=false
    private var flightRequest=0
    private var loadingView:FrameLayout?=null
    private var activePage:String?=null
    private var suppressSave=false
    private var requestedLaunchPage:String?=null
    private var fromFlight=false
    private var gameSessionActive=false
    private val testMode get()=intent.getBooleanExtra("astraquor_test",false)
    private val pageHistory=mutableListOf<String>()
    override fun onCreate(savedInstanceState:Bundle?){
        com.astraquor.game.ui.MissionUi.resetDeferred()
        super.onCreate(savedInstanceState)
        FlightCrashReport.install(this)
        memoryDiagnostics=MemoryDiagnostics(this)
        com.astraquor.game.render.CameraDiagnostics.enabled=false
        FlightCrashReport.uiStage="loading saved game"
        audio=GameAudioManager(this)
        // Keep the display awake only while this game's window is visible.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store=StateStore(this,if(testMode)"astraquor.test" else "astraquor.v1");state=store.load()
        state.sound=audio.savedEnabled(state.sound)
        audio.setEnabled(state.sound)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        state.soundEvent={path->audio.play("audio/"+path,"interface")}
        state.anomalyDialogueEvent={message->runOnUiThread{notifyAnomalyDialogue(message)}}
        state.dynamicRewardEvent={contract,delta->runOnUiThread{
            rewardNotices.addLast(RewardNotice(contract.kind.label+" · "+contract.faction.name,contract.reward,delta))
            showNextReward()
        }}
        state.earthRewardEvent={message->runOnUiThread{notifyReward(message)}}
        state.combat.audioEvent={path,remote->
            audio.play("audio/"+path,"weapons",distance=if(remote)1200f else 0f,cockpit=!state.external&&remote,durationMs=if(path.startsWith("weapons/laser_"))(if(remote)260L else 320L) else 0L)
        }
        state.combat.missiles.launchAudio={type->audio.play("audio/combat/missile_"+(if(type==MissileType.HEAVY)"heavy" else "light")+".ogg","weapons")}
        state.combat.npcMissiles.launchAudio={type->audio.play("audio/combat/missile_"+(if(type==MissileType.HEAVY)"heavy" else "light")+".ogg","weapons",distance=1200f,cockpit=!state.external)}
        state.shipExplosionAudio={fx->
            val dx=fx.x-state.pose.x;val dy=fx.y-state.pose.y;val dz=fx.z-state.pose.z
            audio.play("audio/combat/explosion_"+fx.sound+".ogg","combat",distance=kotlin.math.sqrt(dx*dx+dy*dy+dz*dz).toFloat(),cockpit=!state.external)
        }
        state.missileExplosionAudio={fx->
            val dx=fx.x*ShipScale.WORLD_METRES-state.pose.x
            val dy=fx.y*ShipScale.WORLD_METRES-state.pose.y
            val dz=fx.z*ShipScale.WORLD_METRES-state.pose.z
            val distance=kotlin.math.sqrt(dx*dx+dy*dy+dz*dz).toFloat()
            audio.play("audio/combat/explosion_small.ogg","combat",distance=distance,cockpit=!state.external)
        }
        val config=AndroidApplicationConfiguration().apply{useGL30=true;useImmersiveMode=true;disableAudio=true;numSamples=4;depth=24}
        val gl=initializeForView(scene,config)
        val theme=Theme(this)
        root=FrameLayout(this)
        root.addView(gl,FrameLayout.LayoutParams(-1,-1))
        overlay=FrameLayout(this)
        root.addView(overlay,FrameLayout.LayoutParams(-1,-1))
        hud=Hud(theme,state,::openPage,::changed){yaw,elevation,close,zoom->scene.lookYaw=yaw;scene.lookElevation=elevation;scene.closeCombatView=close;scene.lookZoom=zoom}
        overlay.addView(hud.build(),FrameLayout.LayoutParams(-1,-1))
        screens=Screens(theme.forMenu(),state,::openPage,::backPage,::changed,::closePage,
            {gameSessionActive&&store.saveCheckpoint(state)},{store.hasSave()},{store.storedSaves().isNotEmpty()},::loadCheckpoint,::toggleTest,testMode,hud::inspectMapContact,hud::inspectTestAnomaly,hud::inspectTestStation,audio,::startNewCampaign)
        setContentView(root)
        syncScene();hud.refresh()
        val initial=intent.getStringExtra("astraquor_initial_page")
            ?:savedInstanceState?.getString("astraquor_requested_launch")?:"Титульный экран"
        intent.removeExtra("astraquor_initial_page")
        if(initial=="Полёт"){
            // Enter the actual flight loading barrier, not the command-centre screen.
            gameSessionActive=true
            if(!store.hasSave()&&state.hp>0)store.save(state,true)
            closePage()
        }else {
            showPage(initial)
            if(initial=="Главное меню"&&!store.hasSave()&&state.hp>0)store.save(state,true)
        }
        root.post{if(!isFinishing&&!isDestroyed)showFlightCrashReport()}
    }
    private fun showFlightCrashReport(){
        val report=FlightCrashReport.pending(this)?:return
        MissionUi.show(Theme(this),"Диагностика вылета","ASTRAQUOR",
            "Обнаружен отчёт о предыдущем сбое. Отправьте его для проверки причины.",
            listOf("Сохранить диагностику памяти" to {
                val diagnostics=memoryDiagnostics
                val app=applicationContext
                Thread {
                    val result=runCatching { diagnostics.saveArchive() }
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        android.widget.Toast.makeText(app,result.fold(
                            onSuccess={"Сохранено файлов памяти: "+it},
                            onFailure={"Ошибка сохранения: "+it.message}
                        ),android.widget.Toast.LENGTH_LONG).show()
                    }
                }.start()
            },"Сохранить файл" to {
                val name="crash_"+System.currentTimeMillis()+".txt"
                val app=applicationContext
                Thread {
                    val result=runCatching {
                        DiagnosticFiles.save(app,name,"text/plain"){it.write(report.toByteArray(Charsets.UTF_8))}
                    }
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        android.widget.Toast.makeText(app,result.fold(
                            onSuccess={"Сохранено: "+it+"/"+name},
                            onFailure={"Не удалось сохранить отчёт: "+it.message}
                        ),android.widget.Toast.LENGTH_LONG).show()
                    }
                }.start()
            },"Отправить отчёт" to {
                val send=android.content.Intent(android.content.Intent.ACTION_SEND).apply{
                    type="text/plain";putExtra(android.content.Intent.EXTRA_SUBJECT,"ASTRAQUOR · отчёт о вылете")
                    putExtra(android.content.Intent.EXTRA_TEXT,report)
                }
                startActivity(android.content.Intent.createChooser(send,"Отправить отчёт"))
            },"Копировать" to {
                val clipboard=getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ASTRAQUOR crash",report))
                android.widget.Toast.makeText(this,"Отчёт скопирован",android.widget.Toast.LENGTH_SHORT).show()
            }),onClose={FlightCrashReport.dismiss(this)})
    }
    private fun reloadGame(page:String="Полёт"){
        suppressSave=true;gameSessionActive=false;flightHandler.removeCallbacks(flightTick)
        requestedLaunchPage=page
        intent.putExtra("astraquor_initial_page",page)
        recreate()
    }
    private fun canReplaceCampaign()=!suppressSave&&!isFinishing&&!isDestroyed
    private fun startNewCampaign(){
        if(!canReplaceCampaign())return
        // Disarm the previous session before touching its automatic save.
        suppressSave=true
        if(store.startNewCampaign())reloadGame()
        else {
            suppressSave=false
            android.widget.Toast.makeText(this,"Не удалось начать новую игру",android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    private fun restoreSlot(id:String){
        if(!canReplaceCampaign())return
        suppressSave=true
        if(store.restoreSlot(id))reloadGame()
        else {
            suppressSave=false
            android.widget.Toast.makeText(this,"Не удалось загрузить сохранение",android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    private fun loadCheckpoint(){
        if(activePage!="Титульный экран")return
        SaveManagerDialog.show(Theme(this),store.storedSaves(),::restoreSlot){id->
            if(!store.deleteSlot(id))false
            else {
                // Rebuild Continue's enabled state. No simulation is active on the title.
                showPage("Титульный экран")
                true
            }
        } 
    }
    private fun toggleTest(){
        if(gameSessionActive&&store.hasSave())store.save(state,true)
        val enteringTest=!testMode
        suppressSave=true;intent.putExtra("astraquor_test",enteringTest)
        intent.putExtra("astraquor_initial_page",if(enteringTest)"Полигон" else "Титульный экран");recreate()
    }
    private var warDialogueSeen=""
    private var deadDialogueSeen=""
    private var huntReplaySeen=-1
    private var huntDialogueShown=false
    private var huntBriefingShown=false
    private fun chooseCampaignWithNotice(id:Int,index:Int):Boolean{
        val block=state.campaignChoiceBlock(id,index)
        if(block!=null){android.widget.Toast.makeText(this,"Операция пока недоступна.",android.widget.Toast.LENGTH_LONG).show();return false}
        return state.chooseCampaign(id,index)
    }
    private fun showHuntDialogue(){
        if(isFinishing||isDestroyed)return
        val hunt=state.huntCampaign
        if(hunt.current.choices.isEmpty())return
        com.astraquor.game.ui.MissionUi.dialogue(com.astraquor.game.ui.Theme(this),com.astraquor.game.model.HuntCampaign.TITLE,{hunt.current},portrait={node->DialoguePortraits.campaign(HuntCampaign.TITLE,node.speaker)},terminal={if(hunt.needsBriefing){huntBriefingShown=false;showHuntBriefing()}}){i->
            chooseCampaignWithNotice(6,i).also{if(it){if(hunt.needsBriefing)huntBriefingShown=true;if(!suppressSave)store.save(state);hud.refresh()}}
        }
    }
    private fun showHuntBriefing(){
        if(isFinishing||isDestroyed||huntBriefingShown||state.campaignReadinessBlock(6)!=null)return
        huntBriefingShown=true
        val hunt=state.huntCampaign
        audio.playNotice()
        state.prepareHuntProtection()
        val protection=if(hunt.nodeId=="ally")"\n"+state.huntProtectionStatus() else ""
        com.astraquor.game.ui.MissionUi.show(com.astraquor.game.ui.Theme(this),"Охота за M7",hunt.current.speaker,hunt.current.text+protection+"\nПротивник направляет командный корабль и три перехватчика. После подтверждения ожидайте их прибытия через 25 секунд.",listOf("Подтвердить" to {if(state.acknowledgeHuntWhenReady()){if(!suppressSave)store.save(state);hud.refresh()}else huntBriefingShown=false}),"Позже")
    }
    private var earthNoticePending=false
    private var convoyDialogueShown=false
    private var convoyFollowPending=false
    private fun showConvoyDialogue(){
        val node=state.convoyCampaign.current
        if(node.choices.isEmpty()||isFinishing||isDestroyed)return
        com.astraquor.game.ui.MissionUi.dialogue(com.astraquor.game.ui.Theme(this),"Входящая связь",{state.convoyCampaign.current},portrait={node->DialoguePortraits.campaign(ConvoyCampaign.TITLE,node.speaker)}){index->
            chooseCampaignWithNotice(2,index).also{if(it){if(!suppressSave)store.save(state);hud.refresh()}}
        }
    }
    private fun showStoryDialogue(){
        if(isFinishing||isDestroyed||state.storyCampaign.current.choices.isEmpty())return
        com.astraquor.game.ui.MissionUi.dialogue(com.astraquor.game.ui.Theme(this),"Входящая связь",{state.storyCampaign.current},
            portrait={node->DialoguePortraits.campaign("Сигнал из пустоты",node.speaker,state.storyCampaign.scoutFaction,state.storyCampaign.interceptorFaction)},terminal={if(state.storyCampaign.nodeId in listOf("protect","contract"))showStoryFollowPrompt()}){index->
            chooseCampaignWithNotice(1,index).also{if(it){if(!suppressSave)store.save(state);hud.refresh()}}
        }
    }
    private fun showStoryFollowPrompt(){
        com.astraquor.game.ui.MissionUi.show(com.astraquor.game.ui.Theme(this),"Сопровождение","АСТРА",state.storyCampaign.current.text+"\n\nСледовать за кораблём?",listOf("Следовать" to {if(state.startShipRoute(910000)){hud.refresh();if(!suppressSave)store.save(state)}else android.widget.Toast.makeText(this,"Автопилот сейчас недоступен",android.widget.Toast.LENGTH_SHORT).show()}),"Позже")
    }
    private fun showDiagnostics(){
        val actions=arrayOf(
            if(memoryDiagnostics.recording)"Остановить запись памяти" else "Начать запись памяти",
            "Сохранить все журналы (ZIP)","Диагностика камеры","Открыть папку загрузок","Очистить внутренние журналы памяти")
        android.app.AlertDialog.Builder(this).setTitle("Центр диагностики")
            .setItems(actions){_,which->
                when(which){
                    0->{
                        if(memoryDiagnostics.recording)memoryDiagnostics.stop()
                        else{
                            memoryDiagnostics.world(state.sector,scene.trafficContacts.size,scene.asteroids.size,scene.missileFlights.size,state.battle)
                            memoryDiagnostics.start()
                        }
                        showDiagnostics()
                    }
                    1->Thread{
                        val result=runCatching{memoryDiagnostics.saveArchive()}
                        runOnUiThread{android.widget.Toast.makeText(this,result.fold(
                            {"Сохранено: "+it},
                            {"Ошибка: "+it.message}),android.widget.Toast.LENGTH_LONG).show()}
                    }.start()
                    2->com.astraquor.game.render.CameraDiagnosticDialog.show(this)
                    3->runCatching{startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))}
                        .onFailure{android.widget.Toast.makeText(this,"Download/ASTRAQUOR/Diagnostics",android.widget.Toast.LENGTH_LONG).show()}
                    4->android.app.AlertDialog.Builder(this).setMessage("Удалить внутренние журналы памяти? Экспортированные файлы сохранятся.")
                        .setPositiveButton("Удалить"){_,_->Thread{memoryDiagnostics.clearReports()}.start()}
                        .setNegativeButton("Отмена",null).show()
                }
            }.setNegativeButton("Закрыть",null).show()
    }
    private fun openPage(page:String){
        if(page=="Диагностика"){showDiagnostics();return}
        if(page=="Магазин"){openPage("Главное меню");return}
        audio.play("audio/interface/menu_open.ogg","interface")
        if(state.wormhole.active)return
        if(!gameSessionActive&&page=="Главное меню"){
            if(!store.hasSave()&&!testMode){showPage("Титульный экран");return}
            if(state.hp<=0&&store.hasSave()){restoreSlot("auto");return}
        }
        if(activePage==null)fromFlight=true
        if(activePage!=null&&activePage!=page){
            pageHistory.add(activePage!!)
            if(pageHistory.size>30)pageHistory.removeAt(0)
        }
        showPage(page)
    }
    private fun showPage(page:String){
        if(page=="Магазин"){showPage("Главное меню");return}
        // The physics remains active in command screens; avoid rendering hidden 3D frames.
        scene.menuOnly=true
        loadingView?.let{root.removeView(it)};loadingView=null;loadingFlight=false
        // Moving between command pages must not restart running audio loops.
        if(page=="Титульный экран"){
            if(gameSessionActive&&!suppressSave)store.save(state,true)
            gameSessionActive=false;flightStarted=false;fromFlight=false;pageHistory.clear()
            audio.stopEnergy()
            audioPreviousShield=null
            audio.stopEngine()
            audio.updateBattleMusic(false)
        }
        hud.releaseCameraControls();state.motion.releaseSteering()
        screens.rememberScrolls()
        if(overlay.childCount>1)overlay.removeViewAt(1)
        activePage=page
        if(page=="Титульный экран")gameSessionActive=false
        else if(page=="Главное меню"||testMode&&page=="Полигон")gameSessionActive=true
        scene.trafficActive=false
        val theme=Theme(this)
        scene.deckGallery.stop();scene.celestialTrial.stop()
        if(page=="Наблюдение космоса"){
            scene.fleetTrial.stop();scene.celestialTrial.start()
            overlay.addView(CelestialTrialView(theme,scene.celestialTrial,::backPage),FrameLayout.LayoutParams(-1,-1))
        }else if(page=="Палубная группа"){
            scene.fleetTrial.stop();scene.deckGallery.start()
            overlay.addView(DeckGalleryView(theme.forMenu(),scene.deckGallery,::backPage,{openPage("Ангарные отсеки")},{openPage("Дроны")}),FrameLayout.LayoutParams(-1,-1))
        }else if(page.startsWith("Тест гражданского флота ")){
            val race=page.substringAfterLast(' ').toIntOrNull()?.coerceIn(0,3)?:0
            scene.fleetTrial.start(race,true)
            overlay.addView(FleetTrialView(theme,scene.fleetTrial,::backPage),FrameLayout.LayoutParams(-1,-1))
        }else if(page=="Тест флота"||page=="Тест флота Сиранов"||page=="Тест флота Таргонов"||page=="Тест флота Элиоров"){
            scene.fleetTrial.start(when(page){"Тест флота Сиранов"->1;"Тест флота Таргонов"->2;"Тест флота Элиоров"->3;else->0})
            overlay.addView(FleetTrialView(theme,scene.fleetTrial,::backPage),FrameLayout.LayoutParams(-1,-1))
        }else{
            scene.fleetTrial.stop()
            overlay.addView(screens.build(page),FrameLayout.LayoutParams(-1,-1))
        }
        overlay.getChildAt(0).visibility=View.INVISIBLE
    }
    private fun backPage(){
        if(pageHistory.isNotEmpty())showPage(pageHistory.removeAt(pageHistory.lastIndex))
        else if(fromFlight)closePage()
        else if(activePage!="Титульный экран")showPage("Титульный экран")
        else super.onBackPressed()
    }
    private var jumpStatus:android.widget.TextView?=null
    private var jumpDestinationLabel=""
    private var lastJumpAudioPhase=""
    private var lastJumpExitRequest=-1
    private fun closePage(){
        if(!gameSessionActive&&!testMode&&!store.hasSave()){showPage("Титульный экран");return}
        FlightCrashReport.uiStage="enter free flight"
        scene.deckGallery.stop();scene.fleetTrial.stop();scene.celestialTrial.stop()
        pageHistory.clear();fromFlight=false
        screens.rememberScrolls()
        if(overlay.childCount>1)overlay.removeViewAt(1)
        overlay.getChildAt(0).visibility=View.INVISIBLE
        activePage=null
        gameSessionActive=true
        scene.trafficActive=true
        syncScene()
        loadingFlight=true
        val queued=state.interstellarDestination
        val alreadyMoved=state.consumeInterstellarJump()
        val hyper=queued!=null||alreadyMoved
        jumpDestinationLabel=queued?:state.sector
        lastJumpAudioPhase=""
        flightRequest++
        scene.jumpDestinationReadyRequest=if(alreadyMoved)flightRequest else -1
        scene.jumpRequest=if(hyper)flightRequest else -1
        scene.flightFrameRequest=flightRequest
        if(hyper){audio.stopEngine();audio.play("audio/engines/sector_jump.ogg","engines")}
        loadingView?.let{root.removeView(it)}
        val cover=FrameLayout(this).apply{
            setBackgroundColor(if(hyper)android.graphics.Color.TRANSPARENT else android.graphics.Color.rgb(5,9,16))
            isClickable=true;isFocusable=true
        }
        val column=android.widget.LinearLayout(this).apply{
            orientation=android.widget.LinearLayout.VERTICAL
            gravity=android.view.Gravity.CENTER
        }
        fun line(value:String,size:Float,color:Int)=android.widget.TextView(this).apply{
            text=value;textSize=size;setTextColor(color);gravity=android.view.Gravity.CENTER
        }
        if(hyper){
            column.gravity=android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
            column.setPadding(0,0,0,(24*resources.displayMetrics.density).toInt())
            val status=line("ЗАРЯДКА ГИПЕРДВИГАТЕЛЯ · ${jumpDestinationLabel}",18f,0xffc8ecff.toInt())
            jumpStatus=status;column.addView(status)
        }else{
        column.addView(line("A S T R A Q U O R",30f,0xffffa32b.toInt()))
        column.addView(android.widget.ProgressBar(this).apply{indeterminateTintList=android.content.res.ColorStateList.valueOf(0xffffa32b.toInt())})
        column.addView(line("Загрузка звёздной системы: ${state.sector}",18f,0xffd4e4ef.toInt()))
        column.addView(line("Подготовка графических ресурсов…",14f,0xff8b9bab.toInt()))
        }
        cover.addView(column,FrameLayout.LayoutParams(-1,-1))
        loadingView=cover;root.addView(cover,FrameLayout.LayoutParams(-1,-1))
        // Publish the request only after the cover and simulation gate exist.
        scene.menuOnly=false
    }
    private fun syncScene(){
        scene.faction=state.faction;scene.shipClass=state.shipClass
        scene.heading=state.heading;scene.speed=state.speed;scene.effects=state.effects;scene.playerEngine=state.engine;scene.horizonInstalled=state.homeCampaign.driveInstalled
        scene.sector=state.sector
        scene.settledWorlds=state.galaxyOwnership.owner(state.sector).hasSettledWorlds
        scene.pose=state.pose
        scene.celestialEventTime=state.survey.activeSeconds
        scene.solarShieldStress=state.solarShieldStress
        scene.hullTurning=kotlin.math.abs(state.motion.yawInput)>.01f
        scene.hullPitching=kotlin.math.abs(state.motion.pitchInput)>.01f
        scene.trafficContacts=state.trafficContacts
        scene.cargoContacts=if(state.battle)emptyList() else state.visibleDebris()
        scene.wreckContacts=state.visibleWrecks()
        scene.cargoTeleports=state.cargoTeleports
        scene.storyHostiles=scene.trafficContacts.filter{state.hostileToPlayer(it)}.map{it.id}.toSet()
        scene.playerAllies=scene.trafficContacts.filter{state.alliedToPlayer(it)}.map{it.id}.toSet()
        scene.stationSignals=state.stationSignals
        scene.miningDrones=state.mining.snapshots()
        scene.scoutDrones=state.scout.snapshots()
        scene.repairFlights=state.repairDrone.snapshots()
        scene.fighterFlights=state.fighters.snapshots()
        scene.fighterShots=state.fighters.shots()
        scene.miningTargetId=state.mining.targetId
        scene.cruiseIntensity=state.cruiseIntensity
        scene.wormholeIntensity=state.wormholeIntensity
        scene.relicVisual=state.relicVisual
        scene.resourceWaypoint=state.navigationContact?.let{ResourceWaypoint(state.sector,it.id,it.name,it.x,it.y,it.z)}
        scene.asteroids=state.survey.all(state.sector).map{it.snapshot()}
        val rockNow=android.os.SystemClock.elapsedRealtime()
        if(neighbourRockSector!=state.sector||rockNow-lastNeighbourRockSnapshot>=5000L){
            neighbourRockSector=state.sector;lastNeighbourRockSnapshot=rockNow
            scene.neighbourAsteroids=com.astraquor.game.model.GalaxyCatalog.neighbours(state.sector).associate{system->system.name to state.survey.all(system.name).map{it.snapshot()}}
        }
        scene.combatTargets=if(state.battle)state.targeting.targets else emptyList()
        scene.telemetry=ArkonBridge.Telemetry(state.speed,state.heading,state.hp,state.armor,state.shield,state.energy,state.enemyHp,state.battle,state.pose.pitch,state.pose.roll,state.maxShield,state.maxArmor,state.maxEnergy,state.shieldGenerator.fieldRgb)
        scene.combatPulses=state.combat.pulses+state.factionWarPulses
        scene.combatImpacts=state.combat.impacts
        scene.hullDamage=state.hullDamage.snapshot
        scene.militaryAims=if(state.battle)state.combat.militaryAims else emptyMap()
        scene.trafficAims=state.factionWarAims+state.combat.trafficAims
        scene.turretAim=state.combat.turrets.snapshot
        scene.turretLoadout=state.turretSlots.toList()
        scene.missileLauncherInstalled=state.installed[1]
        scene.launchLids=state.combat.missiles.lids
        scene.missileLaunchFx=state.combat.missiles.launchFx
        scene.missileExplosions=state.missileExplosions
        scene.shipExplosions=state.shipExplosions
        scene.playerDestroyed=state.hp<=0
        scene.missileFlights=(state.combat.missiles.projectiles+if(state.battle)state.combat.npcMissiles.projectiles else emptyList())+state.factionWarMissiles
        scene.mode=if(state.external)1 else 0
        val memoryNow=android.os.SystemClock.elapsedRealtime()
        if(memoryDiagnostics.recording&&memoryNow-lastMemorySnapshot>=1000L){
            lastMemorySnapshot=memoryNow
            memoryDiagnostics.world(state.sector,scene.trafficContacts.size,scene.asteroids.size,scene.missileFlights.size,state.battle)
        }
    }
    private fun changed(){
        audio.setEnabled(state.sound)
        syncScene();hud.refresh()
        if(!suppressSave){if(gameSessionActive)store.save(state) else store.saveDeviceSettings(state)}
    }
    override fun onSaveInstanceState(outState:Bundle){
        super.onSaveInstanceState(outState)
        requestedLaunchPage?.let{outState.putString("astraquor_requested_launch",it)}
    }
    override fun onResume(){
        super.onResume()
        if(::audio.isInitialized){audio.setEnabled(state.sound);audio.resume()}
        lastFlightTick=0L;flightHandler.removeCallbacks(flightTick);flightHandler.post(flightTick)
    }
    @Deprecated("Legacy Android back navigation")
    override fun onBackPressed(){if(loadingFlight)return;if(activePage!=null)backPage() else openPage("Главное меню")}
    override fun onDestroy(){if(::memoryDiagnostics.isInitialized)memoryDiagnostics.close();gameSessionActive=false;flightHandler.removeCallbacks(flightTick);rewardDialog?.setOnDismissListener(null);rewardDialog?.dismiss();rewardDialog=null;if(::audio.isInitialized)audio.release();super.onDestroy()}
    override fun onPause(){if(::audio.isInitialized)audio.pause();flightHandler.removeCallbacks(flightTick);if(::store.isInitialized){if(::hud.isInitialized)hud.releaseCameraControls();state.motion.releaseSteering();if(!suppressSave){if(gameSessionActive)store.save(state) else store.saveDeviceSettings(state)}};super.onPause()}
}

