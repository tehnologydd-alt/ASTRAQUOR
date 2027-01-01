package com.astraquor.game.ui

import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.ViewLook

class Hud(private val t:Theme, private val s:GameState, private val open:(String)->Unit, private val changed:()->Unit, private val lookChanged:(Float,Float,Boolean,Float)->Unit={_,_,_,_->}) {
    private data class Meter(val value:TextView,val bar:HudMeter)
    private val meters=mutableListOf<Meter>()
    private lateinit var wallet:TextView
    private lateinit var flight:TextView
    private lateinit var combo:TextView
    private lateinit var modeLabel:TextView
    private lateinit var dangerLabel:TextView
    private lateinit var dockingPrompt:LinearLayout
    private lateinit var dockingPromptTitle:TextView
    private lateinit var dockingAccept:Button
    private lateinit var dockingDecline:Button
    private var offeredStation:Int?=null
    private lateinit var battleControls:LinearLayout
    private lateinit var actions:LinearLayout
    private lateinit var slots:LinearLayout
    private val slotLabels=mutableListOf<TextView>()
    private lateinit var camera:Button
    private lateinit var compass:FlightCompass
    private lateinit var viewFrame:FrameLayout
    private lateinit var hudRoot:FrameLayout
    private lateinit var bigStick:FlightStick
    private lateinit var autoTarget:Button
    private lateinit var hailButton:Button
    private lateinit var fighterAttackButton:Button
    private lateinit var salvageButton:Button
    private lateinit var wreckButton:Button
    private lateinit var pirateButton:Button
    private lateinit var clearOreTarget:Button
    private lateinit var miningModeButton:Button
    private lateinit var miningButton:Button
    private lateinit var miningStatus:TextView
    private lateinit var miningStrip:LinearLayout
    private val droneLabels=mutableListOf<TextView>()
    private val droneBars=mutableListOf<HudMeter>()
    private var battleToggle:Button?=null
    private var fire:Button?=null
    private var missileSelect:Button?=null
    private var missileLaunch:Button?=null
    private val missileDots=mutableListOf<View>()
    private var previousMissileStates:List<MissileBay.CellState> = emptyList()
    private var actionStatus:TextView?=null
    private var pendingDots:LinearLayout?=null
    private var marks:List<TargetMark> = emptyList()
    private var previousEdges:Set<Int> = emptySet()
    private var threatGroups:List<GroupThreat> = emptyList()
    private fun groupThreat(id:Int)=threatGroups.firstOrNull{id in it.memberIds}
    fun updateTargetMarks(value:List<TargetMark>){
        if(!::glass.isInitialized)return
        val liveIds=if(s.battle)s.targeting.targets.filter{it.hp>0}.map{it.id}.toSet() else emptySet()
        marks=value.filter{it.nonHostile||it.id in liveIds||s.hostileToPlayer(it.id)}
        if(!s.battle)previousEdges=emptySet()
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        val projected=marks.map{m->
            m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],
                y=m.y*hudRoot.height-origin[1]+rootOrigin[1],
                radiusX=m.radiusX*hudRoot.width,radiusY=m.radiusY*hudRoot.height)
        }
        glass.selectedId=if(s.battle)s.targeting.selected?.id else null
        val visible=projected.filter{!it.edge&&it.x in t.dp(35).toFloat()..(glass.width-t.dp(35)).toFloat()&&it.y in t.dp(55).toFloat()..(glass.height-t.dp(65)).toFloat()}
        // Only the currently selected enemy retains a small direction cue.
        val selected=projected.firstOrNull{!it.nonHostile&&it.id==glass.selectedId&&visible.none{v->v.id==it.id}}
        val direction=if(selected!=null)TargetNavigation.layout(listOf(selected),glass.width.toFloat(),glass.height.toFloat(),t.c.resources.displayMetrics.density,if(s.external)t.dp(30).toFloat() else 0f,glass.selectedId,previousEdges).map{it.copy(edge=true,radiusX=t.dp(12).toFloat(),radiusY=t.dp(12).toFloat())} else emptyList()
        val next=visible+direction
        previousEdges=next.filter{it.edge}.map{it.id}.toSet()
        if(glass.targetMarks!=next)glass.targetMarks=next
        val id=glass.inspectedId
        if(id!=null){
            val live=inspectionContact(id)
            if(live==null){glass.inspectedId=null;s.combat.storyFocus=null}
            else glass.inspectedMark=(visible.firstOrNull{it.id==id}?:live.copy(x=glass.width-t.dp(40).toFloat(),y=t.dp(88).toFloat(),edge=true)).copy(
                metres=live.metres,insignia=live.insignia,hullFraction=live.hullFraction,shieldFraction=live.shieldFraction,combatLevel=live.combatLevel,groupThreat=live.groupThreat,unitName=if(live.neutral)live.unitName else visible.firstOrNull{it.id==id}?.unitName?:live.unitName)
        }else glass.inspectedMark=null
        glass.manualTarget=s.targeting.manualId!=null
    }
    private fun inspectionContact(id:Int):TargetMark?{
        if(id<1000){
            val e=if(s.battle)s.targeting.targets.firstOrNull{it.id==id&&it.hp>0} else null
            return e?.let{TargetMark(id,0f,0f,0f,0f,0f,name=it.name,metres=s.targeting.distance(it).toInt(),
                hullFraction=it.defenseFraction,shieldFraction=it.shieldFraction,faction=it.faction,combatLevel=it.combatRating?.level,groupThreat=groupThreat(id))}
        }
        if(id>=SectorTraffic.FIRST_ID){
            return s.trafficContacts.firstOrNull{it.id==id}?.let{contact->
                TargetMark(id,0f,0f,0f,0f,0f,name=contact.name,metres=contact.distance(s.pose).toInt(),
                    faction=contact.faction,insignia=ContactInsignia.forTraffic(contact.faction,contact.pirate),unitName=contact.hull.size.name+" · "+contact.status+(contact.loadout?.let{" · Турели "+it.weapons.size}?:""),neutral=!s.hostileToPlayer(contact)&&!s.alliedToPlayer(contact),allied=s.alliedToPlayer(contact),hullFraction=contact.defenseFraction,shieldFraction=contact.shieldFraction,
                    combatLevel=if(s.shipIdentified(contact))contact.combatRating?.level else null,
                    groupThreat=if(ShipRadar.detects(contact.distance(s.pose)))groupThreat(id) else null)
            }
        }
        fun drone(d:MiningDroneSnapshot,name:String,hull:Int=d.hull,maxHull:Int=d.maxHull):TargetMark?{
            if(hull<=0)return null
            val metres=kotlin.math.sqrt(d.x*d.x+d.y*d.y+d.z*d.z).toInt()
            return TargetMark(id,0f,0f,0f,0f,0f,name=name,metres=metres,allied=true,faction=4,insignia=ContactInsignia.PLAYER,hullFraction=hull.toFloat()/maxHull.coerceAtLeast(1))
        }
        return when(id){
            in 1000..1999->s.fighters.snapshots().firstOrNull{1000+it.flight.id==id}?.let{drone(it.flight,it.kind.label+"-"+(it.flight.id%100+1),it.hull,it.maxHull)}
            in 2000..2099->s.mining.snapshots().firstOrNull{2000+it.id==id}?.let{drone(it,"Добыча-"+(it.id+1))}
            in 2100..2199->s.scout.snapshots().firstOrNull{2100+it.id==id}?.let{drone(it,"Разведчик-"+(it.id+1))}
            in 2200..2299->s.repairDrone.snapshots().firstOrNull{2200+it.flight.id==id}?.let{drone(it.flight,"Ремонт-"+(it.flight.id+1))}
            else->null
        }
    }
    /** Test entry points immediately open the normal research card. */
    fun inspectTestAnomaly(site:ResearchSite){
        if(!::glass.isInitialized||site !in s.currentSystem.researchSites)return
        releaseCameraControls();closeEdgePanels();clearInspection();clearCelestialSelection()
        celestialSector=s.sector;celestialHits=emptyList()
        selectedBodyId=s.currentSystem.bodies.indexOf(site.body).takeIf{it>=0}
        selectCamera(1)
        refreshCelestialCard()
    }
    fun inspectTestStation(index:Int){
        if(!::glass.isInitialized||s.sector !in listOf(VegaStations.SECTOR,SiriusStations.SECTOR,OrionStations.SECTOR))return
        if(index !in s.currentSystem.stations.indices)return
        releaseCameraControls();closeEdgePanels();clearInspection();clearCelestialSelection()
        celestialSector=s.sector;celestialHits=emptyList()
        // Do not obscure the model with a card until the pilot taps it.
        selectCamera(1)
    }
    /** Map selection uses the same live inspection card as a tap in flight. */
    fun inspectMapContact(id:Int){
        if(!::glass.isInitialized)return
        val live=inspectionContact(id)?:return
        clearCelestialSelection()
        val previous=glass.inspectedId
        glass.inspectedId=id
        s.combat.storyFocus=id.takeIf{s.hostileToPlayer(it)}
        glass.inspectedMark=live.copy(x=glass.width-t.dp(40).toFloat(),y=t.dp(88).toFloat(),edge=true)
        if(!live.nonHostile&&s.battle)s.targeting.select(id)
        else if(previous!=null&&previous<1000&&s.targeting.manualId==previous)s.targeting.auto()
    }
    private fun clearInspection(){
        val id=glass.inspectedId
        glass.inspectedId=null
        s.combat.storyFocus=null
        if(id!=null&&id<1000&&s.targeting.manualId==id){s.targeting.auto();changed()}
    }
    private lateinit var cargoOverlay:View
    private var cargoHits:List<TargetMark> = emptyList()
    private var wreckHits:List<TargetMark> = emptyList()
    fun updateWreckMarks(value:List<TargetMark>){
        if(!::cargoOverlay.isInitialized||!::glass.isInitialized)return
        val ids=s.visibleWrecks().map{it.id}.toSet()
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        wreckHits=if(s.battle)emptyList() else value.filter{it.id in ids}.map{m->m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],y=m.y*hudRoot.height-origin[1]+rootOrigin[1],radiusX=t.dp(12).toFloat(),radiusY=t.dp(12).toFloat())}
        cargoOverlay.invalidate()
    }
    fun updateCargoMarks(value:List<TargetMark>){
        if(!::cargoOverlay.isInitialized||!::glass.isInitialized)return
        val ids=s.visibleDebris().map{it.id}.toSet()
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        cargoHits=if(s.battle)emptyList() else value.filter{it.id in ids}.map{m->m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],y=m.y*hudRoot.height-origin[1]+rootOrigin[1],radiusX=t.dp(16).toFloat(),radiusY=t.dp(16).toFloat())}
        cargoOverlay.invalidate()
    }
    private var asteroidSector=""
    private var asteroidHits:List<TargetMark> = emptyList()
    fun updateAsteroidMarks(value:List<TargetMark>){
        if(!::glass.isInitialized)return
        if(asteroidSector!=s.sector){asteroidSector=s.sector;asteroidHits=emptyList();return}
        if(s.battle||s.survey.resolution(s.sector)==0){asteroidHits=emptyList();return}
        val known=s.survey.known(s.sector).map{it.id}.toSet()
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        asteroidHits=value.filter{it.id in known}.map{m->m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],y=m.y*hudRoot.height-origin[1]+rootOrigin[1],radiusX=m.radiusX*hudRoot.width,radiusY=m.radiusY*hudRoot.height)}
    }
    private var resourceEdge=false
    fun updateResourceMark(value:WaypointProjection?){
        if(!::glass.isInitialized)return
        val target=s.navigationContact
        if(s.planetRoute.target!=null||s.shipApproach.active||value==null||target==null||value.waypoint.sector!=s.sector||value.waypoint.id!=target.id){
            resourceEdge=false;glass.resourceMark=null;return
        }
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        val m=value.mark
        val projected=m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],y=m.y*hudRoot.height-origin[1]+rootOrigin[1],
            radiusX=m.radiusX*hudRoot.width,radiusY=m.radiusY*hudRoot.height)
        val next=TargetNavigation.layout(listOf(projected),glass.width.toFloat(),glass.height.toFloat(),t.c.resources.displayMetrics.density,if(s.external)t.dp(30).toFloat() else 0f,m.id,if(resourceEdge)setOf(m.id) else emptySet()).firstOrNull()
        resourceEdge=next?.edge==true
        if(glass.resourceMark!=next)glass.resourceMark=next
    }
    private var celestialHits:List<TargetMark> = emptyList()
    private var selectedBodyId:Int?=null
    private var celestialSector=s.sector
    private var celestialEdge=false
    private lateinit var celestialCard:LinearLayout
    private lateinit var celestialTitle:TextView
    private lateinit var celestialInfo:TextView
    private lateinit var celestialFly:Button
    private lateinit var celestialResearch:Button
    private lateinit var celestialSave:Button
    private fun currentBody()=selectedBodyId?.let{s.currentSystem.bodies.getOrNull(it)}?.takeIf{celestialSector==s.sector&&!s.battle}
    private fun clearCelestialSelection(){
        selectedBodyId=null;celestialEdge=false
        if(::celestialCard.isInitialized)celestialCard.visibility=View.GONE
        if(::glass.isInitialized)glass.celestialMark=null
    }
    fun updateCelestialMarks(value:List<TargetMark>){
        if(!::glass.isInitialized)return
        if(celestialSector!=s.sector){celestialSector=s.sector;celestialHits=emptyList();clearCelestialSelection();return}
        if(s.battle){celestialHits=emptyList();clearCelestialSelection();return}
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        val projected=value.filter{m->s.currentSystem.bodies.getOrNull(m.id)?.let{s.knownBody(it)}==true}.map{m->m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],
            y=m.y*hudRoot.height-origin[1]+rootOrigin[1],radiusX=m.radiusX*hudRoot.width,radiusY=m.radiusY*hudRoot.height)}
        celestialHits=projected.filter{!it.edge}
        val id=selectedBodyId?:s.planetRoute.target?.let{s.currentSystem.bodies.indexOf(it)}?.takeIf{it>=0}
        val mark=projected.firstOrNull{it.id==id}
        val next=mark?.let{TargetNavigation.layout(listOf(it),glass.width.toFloat(),glass.height.toFloat(),t.c.resources.displayMetrics.density,if(s.external)t.dp(30).toFloat() else 0f,it.id,if(celestialEdge)setOf(it.id) else emptySet()).firstOrNull()}
        celestialEdge=next?.edge==true
        if(glass.celestialMark!=next)glass.celestialMark=next
    }
    private fun refreshCelestialCard(){
        if(!::celestialCard.isInitialized)return
        val body=currentBody()
        if(body==null){if(selectedBodyId!=null)clearCelestialSelection();return}
        celestialCard.visibility=if(scannerOpen)View.GONE else View.VISIBLE
        val id=selectedBodyId?:return
        val site=s.researchSite(body)
        val type=when{site!=null->s.researchTitle(site);body==s.currentSystem.pirateBase->"Пиратская база";body in s.currentSystem.stations->"Станция";s.currentSystem.objects.getOrNull(id)?.kind?.stellar==true->"Звезда";body.name.startsWith("Спутник")->"Спутник";else->"Планета"}
        val active=s.planetRoute.active&&s.planetRoute.target==body
        val ref=RouteBookmark.body(id,s.sector)
        celestialTitle.text=if(site!=null)s.researchTitle(site) else body.name
        celestialInfo.text=type+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",AltairSystem.navigationDistance(body,s.pose)/1000.0)+(if(s.planetRoute.target==body)"\n"+s.planetRoute.status else "")
        if(body in VegaStations.bodies)celestialInfo.append("\n"+VegaStations.purposes[VegaStations.bodies.indexOf(body)])
        if(body in SiriusStations.bodies)celestialInfo.append("\n"+SiriusStations.purposes[SiriusStations.bodies.indexOf(body)])
        if(body in OrionStations.bodies)celestialInfo.append("\n"+OrionStations.purposes[OrionStations.bodies.indexOf(body)])
        if(site!=null)celestialInfo.text=java.lang.String.format(java.util.Locale.ROOT,"%.1f км",body.surfaceDistance(s.pose)/1000.0)+" · "+s.researchStatus(site)
        celestialResearch.visibility=if(site!=null)View.VISIBLE else View.GONE
        val transit=site!=null&&site.kind==ResearchKind.WORMHOLE&&s.research.complete(site)
        celestialResearch.text=if(transit)"ПРОСТРАНСТВЕННЫЙ ПЕРЕХОД" else if(site!=null&&s.research.complete(site))"ИЗУЧЕНО" else if(site!=null&&s.relicDecoder.target==site)"РАСШИФРОВКА · "+s.relicDecoder.percent+"%" else "ИССЛЕДОВАТЬ"
        if(transit&&s.deckGroupActive)celestialInfo.append("\n"+s.deckReturnMessage)
        celestialResearch.isEnabled=site?.let{if(transit)s.canEnterWormhole(it) else s.canStudy(it)}==true
        celestialFly.text=if(active)"СТОП АП" else "ЛЕТЕТЬ"
        celestialFly.isEnabled=active||s.canStartPlanetRoute(body)
        celestialSave.text=if(ref in s.routeBookmarks)"★" else "☆"
        celestialSave.contentDescription=if(ref in s.routeBookmarks)"Убрать закладку" else "Сохранить маршрут"
        celestialSave.isEnabled=ref.valid
    }
    private var lookZoom=1f
    private var lookYaw=0f
    private var lookElevation=ViewLook.CHASE_ELEVATION
    private var cameraPreset=1 // 0 rear, 1 free orbit, 2 close combat
    private var viewMode=-1
    private lateinit var thrustSlider:VerticalFlightControl
    private lateinit var navigationPanel:LinearLayout
    private lateinit var navigationBody:LinearLayout
    private lateinit var targetContent:LinearLayout
    private lateinit var targetOreGrid:LinearLayout
    private val targetOreCells=mutableListOf<Pair<View,TextView>>()
    private lateinit var targetLocation:Button
    private var targetCoordinatesOpen=false
    private lateinit var miniRadar:FlightMiniRadar
    private lateinit var tabText:TextView
    private lateinit var tabSubtext:TextView
    private lateinit var tabCard:LinearLayout
    private lateinit var taskCards:LinearLayout
    private lateinit var taskScroll:ScrollView
    private var taskSignature=""
    private var taskPage=0
    private lateinit var taskPager:LinearLayout
    private lateinit var taskPageLabel:TextView
    private lateinit var taskPrev:Button
    private lateinit var taskNext:Button
    private lateinit var cruiseHint:TextView
    private lateinit var scannerSummary:TextView
    private lateinit var scannerOreGrid:LinearLayout
    private val scannerOreCells=mutableListOf<Pair<LinearLayout,TextView>>()
    private lateinit var tabAction:Button
    private lateinit var routeAuto:Button
    private lateinit var bookmarkRoutes:Button
    private lateinit var cruiseToggle:Button
    private lateinit var manualCruiseButton:Button
    private fun toggleFlightAuto(){releaseCameraControls();if(s.docking.docked){StationServices.show(t.forMenu(),hudRoot,s,changed);return};s.toggleAutopilot();changed()}
    private fun autoButton(b:Button,inactiveLabel:String="АВТОПИЛОТ"){
        if(s.docking.locked){
            val label=if(s.docking.docked)"СТАНЦИЯ" else if(s.docking.paused)"ПРОДОЛЖИТЬ" else "ПАУЗА СТЫКОВКИ"
            if(b.text.toString()!=label){b.text=label;b.background=controlPanel(green,true);b.setTextColor(green)}
            b.isEnabled=true;b.contentDescription=s.docking.status;return
        }
        val active=s.autopilot.active||s.planetRoute.active||s.shipApproach.active
        val label=if(active)"АВТОПИЛОТ ✓" else inactiveLabel
        if(b.text.toString()!=label){b.text=label;b.background=controlPanel(if(active)green else 0xff56707d.toInt(),active);b.setTextColor(if(active)green else t.white)}
        b.isEnabled=active||s.canStartAutopilot
        b.contentDescription=if(s.shipApproach.active)s.shipApproach.status else if(s.planetRoute.active)s.planetRoute.status else s.autopilot.status
    }
    private val navigationTabs=mutableListOf<FlightEdgeTab>()
    private var navigationTab=-1
    private lateinit var navHeading:TextView
    private lateinit var scannerPanel:LinearLayout
    private lateinit var scannerTab:FlightEdgeTab
    private lateinit var scannerMap:ResourceSurveyMap
    private lateinit var scannerStatus:TextView
    private lateinit var scannerAction:Button
    private lateinit var scoutAction:Button
    private lateinit var scannerChoice:Button
    private lateinit var scannerRoute:Button
    private lateinit var scannerDetail:TextView
    private lateinit var scannerFocus:Button
    private var scannerCandidate:Int?=null
    private var scannerSector=""
    private var scannerRouteId:Int?=null
    private fun clearOreSelection(){
        scannerCandidate=null;scannerRouteId=null
        val cleared=s.clearResourceSelection()
        updateResourceMark(null)
        if(cleared)changed()
        refreshScanner()
    }
    private fun pickScanner(id:Int?){
        if(id==null)clearOreSelection()
        else{scannerCandidate=id;refreshScanner()}
    }
    private lateinit var readout:FlightReadout
    private var scannerOpen=false
    private var previousAutoState:Boolean?=null
    private fun publishLook(){
        lookChanged(lookYaw,lookElevation,cameraPreset==2&&s.external,lookZoom)
        if(::glass.isInitialized)glass.lookYaw=lookYaw
    }
    private fun resetLook(){lookZoom=1f;lookYaw=0f;lookElevation=if(s.external)ViewLook.CHASE_ELEVATION else 0f;publishLook()}
    private fun selectCamera(preset:Int){
        if(preset==3){s.external=false}
        else{s.external=true;cameraPreset=preset}
        viewMode=if(s.external)1 else 0
        previousEdges=emptySet();resetLook();changed()
    }
    fun releaseCameraControls(){
        if(::bigStick.isInitialized)bigStick.cancelInput()
        if(::thrustSlider.isInitialized)thrustSlider.cancelInput()
    }
    private fun reveal(panel:View,show:Boolean,left:Boolean,wasOpen:Boolean){
        panel.animate().cancel()
        if(show){
            panel.visibility=View.VISIBLE
            if(!wasOpen){
                panel.translationX=t.dp(28).toFloat()*(if(left)-1 else 1)
                panel.alpha=0f
            }
            panel.animate().translationX(0f).alpha(1f).setDuration(160).start()
        }else if(wasOpen){
            panel.animate().translationX(t.dp(28).toFloat()*(if(left)-1 else 1)).alpha(0f).setDuration(110).withEndAction{
                val stillClosed=if(left)navigationTab<0 else !scannerOpen
                if(stillClosed){panel.visibility=View.GONE;panel.translationX=0f;panel.alpha=1f}
            }.start()
        }else{
            panel.visibility=View.GONE;panel.translationX=0f;panel.alpha=1f
        }
    }
    private fun selectNavigationTab(index:Int){
        val wasOpen=navigationTab>=0
        navigationTab=if(index==navigationTab)-1 else index
        val selected=navigationTab
        if(selected==1){s.storyCampaign.unread=false;changed()}
        navigationTabs.forEachIndexed{i,b->b.active=i==selected}
        if(selected>=0){
            navHeading.text=listOf("ЦЕЛЬ","ЗАДАНИЯ","МАРШРУТ","ПЕРЕХОД")[selected]
            val sw=t.c.resources.configuration.screenWidthDp
            val desired=t.dp(if(selected==0)(sw*.25f).toInt().coerceIn(162,235) else (sw*.255f).toInt().coerceIn(162,235))
            if(navigationPanel.layoutParams.width!=desired){navigationPanel.layoutParams.width=desired;navigationPanel.requestLayout()}
            targetContent.visibility=if(selected==0)View.VISIBLE else View.GONE
            navigationBody.visibility=if(selected==0)View.GONE else View.VISIBLE
            tabAction.text=when(selected){1->"Главная миссия";2->"Карта месторождений";3->"Карта системы";else->""}
            bookmarkRoutes.visibility=if(selected==2)View.VISIBLE else View.GONE
            routeAuto.visibility=if(selected==2)View.VISIBLE else View.GONE
            cruiseToggle.visibility=if(selected==2)View.VISIBLE else View.GONE
            cruiseHint.visibility=cruiseToggle.visibility
            refreshNavigationTab()
            refreshMiningControls()
        }
        reveal(navigationPanel,selected>=0,true,wasOpen)
    }
    private fun toggleScanner(){
        val wasOpen=scannerOpen
        scannerOpen=!scannerOpen
        scannerTab.active=scannerOpen
        if(scannerOpen){
            // Keep compass graphics behind the expanded scanner, not over its buttons.
            scannerPanel.bringToFront()
            scannerTab.bringToFront()
            refreshScanner()
        }
        reveal(scannerPanel,scannerOpen,false,wasOpen)
        refreshCelestialCard()
        refreshMiniRadar()
    }
    private fun closeEdgePanels():Boolean{
        val hadOpen=navigationTab>=0||scannerOpen
        if(navigationTab>=0)selectNavigationTab(navigationTab)
        if(scannerOpen)toggleScanner()
        return hadOpen
    }
    private fun refreshScanner(){
        if(!scannerOpen||!::scannerMap.isInitialized)return
        val contacts=s.resourceContacts()
        val activeRoute=s.navigationContact?.id
        if(scannerSector!=s.sector){scannerSector=s.sector;scannerCandidate=activeRoute;scannerRouteId=activeRoute;scannerMap.resetZoom()}
        if(scannerRouteId!=activeRoute){
            if(scannerCandidate==scannerRouteId||activeRoute!=null)scannerCandidate=activeRoute
            scannerRouteId=activeRoute
        }
        if(scannerCandidate!=null&&contacts.none{it.deposit.id==scannerCandidate})scannerCandidate=null
        val item=contacts.firstOrNull{it.deposit.id==scannerCandidate}
        scannerMap.update(s.pose,contacts,s.navigationContact?.id,s.scoutTracks())
        scannerMap.preview(item?.deposit?.id)
        val text="СКАНЕР · "+(s.crewScanRange/1000).toInt()+" км · "+contacts.size+" рудн. · "+s.research.known(s.currentSystem).size+" аном."
        if(scannerStatus.text.toString()!=text)scannerStatus.text=text
        val detail=if(item==null)"Выберите месторождение" else item.deposit.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",item.distance/1000.0)
        val summary=if(item==null)"Коснитесь метки на карте" else if(item.deposit.depleted)"Месторождение истощено" else if(item.useful>0)"Приоритет ИИ · запасы" else "Запасы по сканеру"
        if(scannerSummary.text.toString()!=summary)scannerSummary.text=summary
        scannerSummary.setTextColor(if(item?.deposit?.depleted==true)t.muted else t.cyan)
        val abbreviations=listOf("Fe","Ni","Co","Cu","Si","Aq")
        scannerOreCells.forEachIndexed{i,(cell,label)->
            val n=item?.deposit?.remaining?.getOrNull(i)?:0
            cell.visibility=if(n>0)View.VISIBLE else View.GONE
            if(n>0){
                val amount=abbreviations[i]+" "+s.survey.quantityText(s.sector,item!!.deposit.id,n)+" т"
                if(label.text.toString()!=amount)label.text=amount
                cell.contentDescription=CargoItem.values()[i].label+" · "+amount
            }
        }
        for(i in 0 until scannerOreGrid.childCount){
            val row=scannerOreGrid.getChildAt(i) as LinearLayout
            row.visibility=if((0 until row.childCount).any{row.getChildAt(it).visibility==View.VISIBLE})View.VISIBLE else View.GONE
        }
        if(scannerDetail.text.toString()!=detail)scannerDetail.text=detail
        scannerChoice.text="Список ▾"
        scannerChoice.isEnabled=contacts.isNotEmpty()
        val active=item!=null&&item.deposit.id==s.navigationContact?.id
        scannerRoute.text=if(active)"Снять" else "Назначить"
        scannerRoute.isEnabled=active||item!=null&&!s.battle&&!s.docking.locked&&!s.mining.active
        scannerAction.text="Скан · "+s.scanCost+" Э"
        scannerAction.isEnabled=!s.battle&&s.hp>0&&s.energy>=s.scanCost
        if(::scoutAction.isInitialized){
            scoutAction.text=if(s.scout.active)"Отозвать · "+s.scout.phase.label else "Разведка "+minOf(s.scout.integrity.available,s.energy/ScoutDrone.COST)+" · "+(minOf(s.scout.integrity.available,s.energy/ScoutDrone.COST)*ScoutDrone.COST)+" Э"
            scoutAction.isEnabled=s.scout.active||s.canLaunchScout
        }
    }
    private fun shipRouteText():String{
        val contact=s.shipRouteContact
        val distance=contact?.let{java.lang.String.format(java.util.Locale.ROOT,"%.1f км",it.distance(s.pose)/1000.0)}?:"—"
        val name=contact?.let{ShipApproachPilot.displayName(it,s.pose,s.shipRecognitionRange(it.id))}?:s.shipApproach.targetName
        return name+" · "+distance+"\n"+s.shipApproach.status
    }
    private fun convoyFollowId():Int?=s.convoyCampaign.leaderId?.takeIf{s.convoyCampaign.escorting&&s.convoyCampaign.result.isEmpty()&&s.trafficContacts.any{c->c.id==it}}
    private lateinit var storyRouteButton:Button
    private fun chooseCampaignWithNotice(id:Int,index:Int):Boolean{
        val block=s.campaignChoiceBlock(id,index)
        if(block!=null){android.widget.Toast.makeText(t.c,"Операция пока недоступна.",android.widget.Toast.LENGTH_LONG).show();return false}
        return s.chooseCampaign(id,index)
    }
    private fun taskDialog(title:String,node:()->StoryCampaign.Node,choose:(Int)->Boolean){
        releaseCameraControls()
        MissionUi.dialogue(t,title,node,portrait={n->DialoguePortraits.campaign(title,n.speaker,s.storyCampaign.scoutFaction,s.storyCampaign.interceptorFaction)}){i->choose(i).also{if(it){changed();taskSignature="";refreshNavigationTab()}}}
    }
    private fun missionDialog(title:String,description:String){
        releaseCameraControls()
        MissionUi.show(t,title,"Условия миссии",description)
    }
    private fun refreshTaskCards(signature:String){
        val faction=s.territoryFaction
        val issuers=if(faction==null)emptyList() else listOf("scout_"+faction,"interceptor_"+faction)
        val offers=s.refreshDynamicContracts(System.currentTimeMillis(),issuers)
        val tracked=s.trackedMissionKeys()
        val dynamic=offers.filter{it.status==DynamicContracts.Status.ACCEPTED&&MissionTracking.dynamic(it.id) in tracked}
        val dynamicKey=dynamic.joinToString(","){it.id.toString()+":"+it.status.name+":"+it.reserved+":"+it.rescueRepair+":"+(it.battleState?.wave?:0)+":"+(it.battleState?.enemyHull?.count{h->h>0}?:0)+":"+(it.battleState?.civilianHull?.count{h->h>0}?:0)}
        val contractKey=FactionContract.values().joinToString(","){c->s.factionContracts.phase(c).name+":"+s.factionContracts.progress(c)+":"+s.factionOfferVisible(c)+":"+s.canContactFaction(c.faction)+":"+s.playerDiplomacy.standing(c.faction).dockingAllowed}
        val key=signature+"|"+s.falseWarCampaign.nodeId+"|"+s.falseWarCampaign.available+"|"+s.sector+"|"+s.deadCampaign.nodeId+"|"+s.deadCampaign.available+"|"+s.huntCampaign.nodeId+"|"+s.convoyCampaign.nodeId+"|"+s.storyCampaign.nodeId+"|"+convoyFollowId()+"|"+s.dockedStation+"|"+contractKey+"|"+dynamicKey+"|"+tracked+"|"+s.homeCampaign.progress+"|"+s.earthTransmissionRead+"|"+s.earthSignalDecoded+"|"+s.homeCampaign.driveInstalled+"|"+MissionTracking.generalTargets.indices.map{s.generalMissionProgress(it)}
        if(key==taskSignature&&taskCards.childCount>0)return
        taskSignature=key;taskCards.removeAllViews()
        fun card(title:String,status:String,actions:List<Pair<String,()->Unit>>,progress:Int?=null,progressTarget:Int=100){
            val block=t.row().apply{
                background=controlPanel(0xff45606d.toInt())
                gravity=android.view.Gravity.CENTER_VERTICAL
                setPadding(t.dp(4),t.dp(2),t.dp(4),t.dp(2))
                minimumHeight=t.dp(40)
            }
            val labels=t.column()
            labels.addView(t.text(title,10.5f,t.gold,true).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
            labels.addView(t.text(status,9f,t.white).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
            if(progress!=null)labels.addView(HudMeter(t,green,progressTarget).apply{value=progress.coerceIn(0,progressTarget)},LinearLayout.LayoutParams(-1,t.dp(3)))
            val details=actions.firstOrNull{it.first=="МИССИЯ"}
            if(details!=null)labels.setOnClickListener{details.second()}
            block.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            val direct=actions.filter{it.first!="МИССИЯ"}.ifEmpty{actions}
            val side=t.column()
            direct.forEach{(label,action)->
                side.addView(hudButton(label,""){action()}.apply{textSize=8.5f;maxLines=1},LinearLayout.LayoutParams(-1,t.dp(22)))
            }
            block.addView(side,LinearLayout.LayoutParams(t.dp(79),-2).apply{leftMargin=t.dp(3)})
            taskCards.addView(block,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(2)})
        }
        FactionContract.values().filter{c->MissionTracking.faction(c) in tracked&&s.factionContracts.phase(c)==ContractPhase.ACTIVE}.forEach{c->
            val phase=s.factionContracts.phase(c)
            val issuer=Catalog.factions[c.faction].name
            val progress=s.factionContracts.progress(c)
            val detail=c.objective+"\n"+phase.label+" · "+progress+"/"+c.target+"\nНаграда: "+c.credits+" кр."
            val actions=mutableListOf<Pair<String,()->Unit>>("МИССИЯ" to {missionDialog(c.title,detail)})
            card(c.title,issuer+" · "+phase.label+" · "+progress+"/"+c.target,actions)
        }
        dynamic.forEach{c->
            val issuer=(if(c.issuerId.startsWith("scout_"))"Командир разведки" else if(c.issuerId.startsWith("interceptor_"))"Командир охраны" else "Представитель фракции")+" · "+c.faction.label
            val portrait=DialoguePortraits.contract(c.faction,c.issuerId)
            val reward=buildString{
                if(c.reward.credits>0)append("\nКредиты: "+c.reward.credits)
                c.reward.materials.forEach{(item,n)->append("\n"+item.label+": "+n+" "+item.unit)}
                c.reward.missiles.forEach{(type,n)->append("\n"+type.name+": "+n+" шт.")}
                append("\nРепутация: +"+c.difficulty.reputationPercent)
            }
            val detail="Система: "+GalaxyCatalog.systems[c.originSystem].name+
                "\nНазначение: "+GalaxyCatalog.systems[c.destinationSystem].name+(c.freight?.let{s.contractFreightRoute(c)+"\nГруз: "+it.item.label+" · "+it.quantity+" "+it.item.unit}?: "")+(if(c.kind==DynamicContracts.Kind.RECON||c.kind==DynamicContracts.Kind.SALVAGE)s.contractSearchPoint(c).let{"\nРайон поиска: X "+it.x.toInt()+" / Y "+it.y.toInt()+" / Z "+it.z.toInt()+" м\nСканируйте в пределах 5 км от района."} else "")+"\nНаграда:"+reward
            val status=when(c.status){
                DynamicContracts.Status.AVAILABLE->"Доступен"
                DynamicContracts.Status.ACCEPTED->"Принят"
                DynamicContracts.Status.COMPLETED->"Награда готова"
                DynamicContracts.Status.FAILED->"Провален"
                DynamicContracts.Status.EXPIRED->"Истёк"
            }
            val actions=mutableListOf<Pair<String,()->Unit>>("МИССИЯ" to {
                s.dynamicContracts.markViewed(c.id);changed();MissionUi.show(t,c.kind.label,issuer,detail,actions=if(c.status==DynamicContracts.Status.ACCEPTED&&s.battleContractLocal(c.id))listOf("ЛЕТЕТЬ К / СЛЕДОВАТЬ" to {s.routeToBattleContract(c.id);changed()}) else emptyList(),portraitAsset=portrait)
            })
            if(c.status==DynamicContracts.Status.ACCEPTED&&c.kind==DynamicContracts.Kind.SUPPLY&&c.freight!=null&&c.reserved<c.freight.quantity)
                actions.add("РЕЗЕРВ" to {
                    if(s.reserveDynamicFreight(c.id)){changed();taskSignature="";refreshNavigationTab()}
                    else MissionUi.show(t,c.kind.label,issuer,"Нет свободных ресурсов для резервирования.",portraitAsset=portrait)
                })
            if(c.status==DynamicContracts.Status.ACCEPTED&&c.freight!=null&&c.reserved==c.freight.quantity&&
                s.currentSystem.id==c.destinationSystem&&s.dockedStation==c.freight.station)actions.add("СДАТЬ ГРУЗ" to {
                if(s.deliverDynamicFreight(c.id)){changed();taskSignature="";refreshNavigationTab()}
                else MissionUi.show(t,c.kind.label,issuer,"Недостаточно требуемого груза.",portraitAsset=portrait)
            })
            if(c.status==DynamicContracts.Status.ACCEPTED&&c.kind==DynamicContracts.Kind.RESCUE&&c.destinationSystem==s.currentSystem.id){
                actions.add("ЛЕТЕТЬ К" to {if(s.routeToRescue(c.id))changed()})
                actions.add("РЕМОНТ" to {
                    if(s.launchRescueRepair(c.id)){changed();taskSignature="";refreshNavigationTab()}
                    else MissionUi.show(t,c.kind.label,issuer,"Остановите М7 в пределах 3 км от цели. Проверьте наличие исправных ремонтных дронов и бронепластин.",portraitAsset=portrait)
                })
            }
            if(c.status==DynamicContracts.Status.ACCEPTED&&c.destinationSystem==s.currentSystem.id&&
                (c.kind==DynamicContracts.Kind.RECON||c.kind==DynamicContracts.Kind.SALVAGE))
                actions.add("ЛЕТЕТЬ К" to {if(s.routeToContractSearch(c.id))changed()})
            if(c.status==DynamicContracts.Status.ACCEPTED&&c.battleState!=null&&s.battleContractLocal(c.id))
                actions.add("ЛЕТЕТЬ К" to {if(s.routeToBattleContract(c.id))changed()})
            card(c.kind.label,c.faction.label+" · "+status+(c.battleState?.let{" · Волна "+(it.wave+1)+"/"+ContractBattle.waves(c)+" · Враги "+it.enemyHull.count{h->h>0}+(if(it.civilianHull.isNotEmpty())" · Конвой "+it.civilianHull.count{h->h>0}+"/"+it.civilianHull.size else "")}?: "")+(c.freight?.let{" · Резерв "+c.reserved+"/"+it.quantity+" "+it.item.unit}?:""),actions,if(c.kind==DynamicContracts.Kind.RESCUE) c.rescueRepair/10 else c.freight?.let{c.reserved*100/it.quantity})
        }
        val war=s.falseWarCampaign
        if(MissionTracking.campaign(4) in tracked){
            val title=com.astraquor.game.model.FalseWarCampaign.TITLE
            card(title,war.current.outcome.ifEmpty{"Входящая связь"}+" · "+war.sector,listOf("СВЯЗЬ" to {taskDialog(title,{war.current}){chooseCampaignWithNotice(4,it)}},"МИССИЯ" to {missionDialog(title,war.current.text+"\nСистема: "+war.sector)})+if(s.sector==war.sector&&war.nodeId=="search")listOf("ЛЕТЕТЬ К" to {if(s.startShipRoute(950000))changed()}) else emptyList())
        }
        val dead=s.deadCampaign
        if(MissionTracking.campaign(5) in tracked){
            card(com.astraquor.game.model.DeadSystemCampaign.TITLE,dead.current.outcome.ifEmpty{"Входящая связь"}+" · "+dead.sector,listOf("СВЯЗЬ" to {taskDialog(com.astraquor.game.model.DeadSystemCampaign.TITLE,{dead.current}){chooseCampaignWithNotice(5,it)}},"МИССИЯ" to {missionDialog(com.astraquor.game.model.DeadSystemCampaign.TITLE,dead.current.text+"\nСистема: "+dead.sector+"\nКоординаты: "+dead.target.x.toInt()+", "+dead.target.y.toInt()+", "+dead.target.z.toInt()+" м\nДальность обследования: 5 км")})+if(s.sector==dead.sector&&dead.nodeId in listOf("search","archive"))listOf("ЛЕТЕТЬ К" to {if(s.startShipRoute(dead.targetId))changed()}) else emptyList())
        }
        val hunt=s.huntCampaign
        if(MissionTracking.campaign(6) in tracked){
            val status=hunt.current.outcome.ifEmpty{"Входящая связь"}
            card(HuntCampaign.TITLE,status,listOf("СВЯЗЬ" to {if(hunt.needsBriefing){MissionUi.show(t,HuntCampaign.TITLE,hunt.current.speaker,hunt.current.text+"\nКомандный корабль и три перехватчика прибудут через 25 секунд после подтверждения.",listOf("Подтвердить" to {if(s.acknowledgeHuntWhenReady())changed() else missionDialog(HuntCampaign.TITLE,"Операция временно отложена.")}),"Позже")}else taskDialog(HuntCampaign.TITLE,{hunt.current}){chooseCampaignWithNotice(6,it)}},"МИССИЯ" to {missionDialog(HuntCampaign.TITLE,status+"\n"+hunt.current.text+if(hunt.nodeId=="ally")"\nСистема защиты: "+hunt.protectionSector else "")}))
        }
        val convoy=s.convoyCampaign
        if(MissionTracking.campaign(2) in tracked){
            val actions=mutableListOf<Pair<String,()->Unit>>("СВЯЗЬ" to {taskDialog(ConvoyCampaign.TITLE,{convoy.current}){i->chooseCampaignWithNotice(2,i)}},"МИССИЯ" to {missionDialog(ConvoyCampaign.TITLE,convoy.current.text+"\nСистема: "+convoy.sector)})
            convoyFollowId()?.let{id->actions.add("СЛЕДОВАТЬ" to {if(s.startShipRoute(id)){inspectMapContact(id);changed()}})}
            card(ConvoyCampaign.TITLE,if(convoy.escorting)"Сопровождение до станции" else convoy.current.outcome.ifEmpty{"Входящая связь"},actions)
        }
        val story=s.storyCampaign
        if(MissionTracking.campaign(1) in tracked){
            val actions=mutableListOf<Pair<String,()->Unit>>("СВЯЗЬ" to {taskDialog("Сигнал из пустоты",{story.current}){chooseCampaignWithNotice(1,it)}},"МИССИЯ" to {missionDialog("Сигнал из пустоты",story.current.text+"\nСистема: "+story.encounterSector)})
            if(s.trafficContacts.any{it.id==910000})actions.add("СЛЕДОВАТЬ" to {if(s.startShipRoute(910000)){inspectMapContact(910000);changed()}})
            card("Сигнал из пустоты",story.current.outcome.ifEmpty{"Входящая связь"},actions)
        }
        val home=s.homeCampaign
        if(MissionTracking.campaign(0) in tracked && s.prologue.active && s.prologue.stage!=PrologueProgress.Stage.COMPLETE)card("Пролог · "+s.prologue.stage.title,s.prologue.stage.objective,listOf("ДОКЛАД" to {missionDialog(s.prologue.stage.title,s.prologueBriefing())}))
        else if(MissionTracking.campaign(0) in tracked)card(HomeCampaign.TITLE+" · "+home.progress+"/"+HomeCampaign.REQUIRED,home.status,listOf("МИССИЯ" to {missionDialog(HomeCampaign.TITLE,"Исследуйте аномалии и соберите "+HomeCampaign.REQUIRED+" кристаллов для определения координат Земли.\nСобрано: "+home.progress+"/"+HomeCampaign.REQUIRED+"\n"+home.status)}),home.progress,HomeCampaign.REQUIRED)
        if(MissionTracking.campaign(3) in tracked){
            val status=when{
                !s.earthSignalDecoded->"Поиск сигнала · "+s.earthSignalSector
                !s.earthTransmissionRead->"Расшифруйте сигнал"
                home.driveInstalled->"Горизонт установлен · финальная связь"
                home.completed->"Соберите двигатель «Горизонт»"
                else->home.progressLabel
            }
            card("Голос Земли",status,listOf("ОТКРЫТЬ" to {open("Задания")}))
        }
        for(i in MissionTracking.generalTargets.indices)if(MissionTracking.general(i) in tracked){
            val target=MissionTracking.generalTargets[i]
            val progress=s.generalMissionProgress(i)
            card(MissionTracking.generalTitles[i],"В работе · "+progress+"/"+target,listOf("ОТКРЫТЬ" to {open("Задания")}),progress,target)
        }
        if(taskCards.childCount==0)taskCards.addView(t.text("Нет отслеживаемых заданий. Выберите их в Командном центре.",10f,t.white))
        showTaskPage()
    }
    private fun showTaskPage(){
        val count=taskCards.childCount
        val pages=((count+2)/3).coerceAtLeast(1)
        taskPage=taskPage.coerceIn(0,pages-1)
        for(i in 0 until count)taskCards.getChildAt(i).visibility=if(i/3==taskPage)View.VISIBLE else View.GONE
        taskPager.visibility=if(pages>1&&navigationTab==1)View.VISIBLE else View.GONE
        taskPageLabel.text="${taskPage+1} / $pages"
        taskPrev.isEnabled=taskPage>0
        taskNext.isEnabled=taskPage<pages-1
        taskScroll.scrollTo(0,0)
    }
    private fun refreshNavigationTab(){
        if(navigationTab<=0||!::tabText.isInitialized)return
        val value=when(navigationTab){
            1->"" // Cards are filtered by the saved tracking selection.
            2->{
                val body=s.planetRoute.target
                val d=s.navigationContact
                if(s.shipApproach.targetId!=null)shipRouteText()
                else if(body!=null)body.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",AltairSystem.navigationDistance(body,s.pose)/1000.0)+"\n"+s.planetRoute.status
                else if(d==null)"Маршрут не выбран\nВыберите объект или закладку"
                else d.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",d.bearing(s.pose).distance/1000.0)+"\n"+(if(s.autopilot.active||s.autopilot.status!="ВЫКЛ")s.autopilot.status else if(s.canLaunchDrones)"Дроны готовы к отправке" else (s.droneLaunchBlock(CargoItem.MINING_DRONE)?:"Ручной полёт"))
            }
            3->s.sector+" · "+s.galaxyOwnership.owner(s.sector).label+"\n"+(s.planetRoute.target?.let{"Цель: "+it.name+" · "+s.planetRoute.status+"\n"}?:"")+"Соседних систем: "+GalaxyCatalog.neighbours(s.sector).size+" · объектов: "+s.currentSystem.bodies.count{s.knownBody(it)}+"\nВыберите систему на карте для прыжка."
            else->""
        }
        tabCard.visibility=if(navigationTab==1)View.GONE else View.VISIBLE
        taskCards.visibility=if(navigationTab==1)View.VISIBLE else View.GONE
        taskPager.visibility=if(navigationTab==1&&taskCards.childCount>3)View.VISIBLE else View.GONE
        if(navigationTab==1)refreshTaskCards(value) else{
            val title=value.substringBefore('\n')
            val details=value.substringAfter('\n',"")
            if(tabText.text.toString()!=title)tabText.text=title
            if(tabSubtext.text.toString()!=details)tabSubtext.text=details
            tabSubtext.setTextColor(if(navigationTab==2&&(s.autopilot.active||s.shipApproach.active||s.planetRoute.active))green else t.white)
        }
        if(::storyRouteButton.isInitialized){val convoy=convoyFollowId();storyRouteButton.text=if(convoy!=null)"Следовать за конвоем" else "Лететь к цели";storyRouteButton.visibility=View.GONE}
        if(navigationTab==1)tabAction.text="ВСЕ ЗАДАНИЯ"
        if(navigationTab==2&&::routeAuto.isInitialized){
            autoButton(routeAuto)
            bookmarkRoutes.text="★ Закладки (${s.routeBookmarks.all.size})"
            val label=if(s.cruiseEnabled)"Автокруиз ✓" else "Автокруиз выкл."
            if(cruiseToggle.text.toString()!=label){cruiseToggle.text=label;cruiseToggle.background=controlPanel(if(s.cruiseEnabled)orange else 0xff56707d.toInt(),s.cruiseEnabled)}
            cruiseToggle.isEnabled=!s.battle
            val hint=if(s.cruiseEnabled)"Автокруиз: до ×8 на дальних участках." else "Автокруиз выключен · обычная скорость."
            if(cruiseHint.text.toString()!=hint)cruiseHint.text=hint
        }
    }
    private lateinit var targetBar:ProgressBar
    private lateinit var targetLabel:TextView
    private val shortScreen get()=t.c.resources.configuration.screenHeightDp<420
    private val compactHeight get()=if(shortScreen)30 else 36
    private lateinit var controlLayout:FlightHudLayout
    private val controlHeight get()=controlLayout.combatButtonHeight
    private val blue=0xff399cff.toInt()
    private val green=0xff48e4a0.toInt()
    private val orange=0xffff9c36.toInt()
    private val violet=0xffb58cff.toInt()
    private fun glassPanel()=FlightChrome(0xf0060c12.toInt(),0xffff991f.toInt(),t.dp(8).toFloat(),true)
    private fun edgePanel()=FlightChrome(0xf0060c12.toInt(),0xffff991f.toInt(),t.dp(10).toFloat(),false)
    private fun controlPanel(color:Int,active:Boolean=false)=FlightChrome(if(active)0xff102b23.toInt() else 0xff0b141c.toInt(),color,t.dp(6).toFloat(),active)
    private fun hudButton(label:String,glyph:String,color:Int=t.cyan,action:()->Unit)=t.button(label,action).apply{
        textSize=if(shortScreen)10f else 11f
        setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD)
        setPadding(t.dp(2),0,t.dp(2),0)
        background=android.graphics.drawable.StateListDrawable().apply{
            addState(intArrayOf(-android.R.attr.state_enabled),controlPanel(0xff45606d.toInt()))
            addState(intArrayOf(android.R.attr.state_pressed),controlPanel(color,true))
            addState(intArrayOf(),controlPanel(0xff56707d.toInt()))
        }
        if(glyph.isNotEmpty()){
            val icon=HudGlyph(glyph,color,t.dp(16));icon.setBounds(0,0,t.dp(16),t.dp(16))
            setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=t.dp(3)
        }
    }
    private fun fighterTargetId()=glass.inspectedId?:if(s.battle)s.targeting.selected?.id else null
    private fun showFighterAttack(id:Int){
        val target=inspectionContact(id)?:return
        val actions=mutableListOf<Pair<String,()->Unit>>()
        for(kind in FighterWing.Kind.values()){
            val label=if(kind==FighterWing.Kind.LIGHT)"Лёгкие" else "Тяжёлые"
            if(s.canCommandFighterAttack(kind,id))actions.add("$label · атаковать" to {confirmFighterAttack(kind,id)})
            if(s.fighters.orderedTarget(kind)!=null)actions.add("$label · снять приказ" to {s.fighters.cancelAttack(kind);changed()})
        }
        MissionUi.show(t,"Палубная авиация",target.name,
            "Выберите класс выпущенных истребителей. Приказы независимы; остальные звенья продолжают действовать по обычным правилам охраны. Радиус операции — 12 км.",
            actions,"Закрыть")
    }
    private fun confirmFighterAttack(kind:FighterWing.Kind,id:Int){
        if(!s.canCommandFighterAttack(kind,id))return
        val c=s.trafficContacts.firstOrNull{it.id==id}
        fun send(){
            if(s.commandFighterAttack(kind,id))changed()
            else Toast.makeText(t.c,"Цель или звено недоступны",Toast.LENGTH_SHORT).show()
        }
        if(!s.battle&&c!=null&&!s.hostileToPlayer(c)){
            val warning=if(!c.pirate&&c.faction in 0..3)" Репутация фракции снизится на 15; договор о ненападении будет нарушен, если он заключён." else ""
            MissionUi.show(t,"Приказ атаковать",c.name,"Корабль будет объявлен враждебным."+warning+" При активном автоогне турели М7 также смогут открыть огонь.",
                listOf("Подтвердить" to {send()}),"Отмена")
        }else send()
    }
    private fun showShipHail(id:Int){
        val c=s.trafficContacts.firstOrNull{it.id==id&&s.canHail(it)}?:return
        val faction=if(c.pirate)"Пиратское объединение" else Catalog.factions.getOrNull(c.faction)?.name?:"Неизвестная принадлежность"
        val subtitle="Канал связи · "+faction
        val portrait=DialoguePortraits.contact(c)
        fun threatActions():List<Pair<String,()->Unit>> =
            if(s.trafficContacts.any{it.id==id&&s.canDeclareShipThreat(it)})
                listOf("Объявить враждебным" to {confirmShipThreat(id)}) else emptyList()
        val actions=listOf<Pair<String,()->Unit>>("Потребовать отдать груз" to {
            val response=s.demandCargo(id)
            changed()
            when(response){
                CargoDemand.RELEASED->MissionUi.show(t,c.name,subtitle,"Мы сбросили груз. Забирайте контейнер.",portraitAsset=portrait)
                CargoDemand.REFUSED->MissionUi.show(t,c.name,subtitle,"Мы не намерены отдавать вам груз.",threatActions(),"Прекратить связь",portraitAsset=portrait)
                CargoDemand.EMPTY->MissionUi.show(t,c.name,subtitle,"На борту нет груза.",portraitAsset=portrait)
                CargoDemand.UNAVAILABLE->MissionUi.show(t,"Связь","АСТРА","Контакт больше недоступен.")
            }
        })+threatActions()
        val greeting=if(s.hostileToPlayer(c))"Что вам нужно, капитан?" else "Капитан M7, слушаем вас."
        MissionUi.show(t,c.name,subtitle,greeting+"\nГруз на борту: "+CargoHold.massText(c.freightKg),actions,"Закрыть канал",portraitAsset=portrait)
    }
    private fun confirmShipThreat(id:Int){
        val c=s.trafficContacts.firstOrNull{it.id==id&&s.canDeclareShipThreat(it)}?:return
        val consequence=if(!c.pirate&&c.faction in 0..3)
            " Репутация фракции снизится на 15; договор о ненападении, если заключён, будет нарушен." else ""
        MissionUi.show(t,"Объявление враждебности","АСТРА",
            "Этот корабль станет боевой целью."+consequence+" При активном автоогне турели смогут открыть огонь.",
            listOf("Подтвердить" to {if(s.declareShipThreat(c.id))changed()}),"Отмена")
    }
    fun showPirateDemand(){
        val offer=s.pirateOffer?:return
        val actions=mutableListOf<Pair<String,()->Unit>>()
        if(s.canPayPirates(offer))actions.add(offer.button to {
            if(!s.answerPirates(true,offer))android.widget.Toast.makeText(t.c,"Запасы изменились или запрос истёк",android.widget.Toast.LENGTH_SHORT).show()
            changed()
        })
        actions.add("Отказаться" to {s.answerPirates(false,offer);changed()})
        val message=offer.message+(if(!s.canPayPirates(offer))"\nНедостаточно запасов для передачи." else "")
        MissionUi.show(t,"Входящая связь","Пиратская группа",message,actions,"Позже",portraitAsset=offer.portrait)
    }
    private fun showWrecks(){
        val wrecks=s.visibleWrecks()
        if(wrecks.isEmpty()){MissionUi.show(t,"Обломки","АСТРА","В зоне сканера нет объектов для исследования.");return}
        val theme=t.forMenu();val dialog=android.app.Dialog(theme.c);val root=MaterialRequirementsUi.root(theme)
        root.addView(theme.text("ОБЛОМКИ И РУИНЫ",14f,theme.gold,true))
        val origin=TrafficPoint(s.pose.x,s.pose.y,s.pose.z)
        val list=theme.column()
        for(w in wrecks){
            val label=if(w.kind==WreckField.Kind.STATION)"Руины станции" else "Обломки · "+w.name
            val d=java.lang.String.format(java.util.Locale.ROOT,"%.1f км",w.position.distance(origin)/1000)
            list.addView(theme.button(label+" · "+d+"\n"+(if(w.researched)"Исследовано" else "Ожидает исследования")){dialog.dismiss();showWreckDetail(w.id)}.apply{maxLines=2;textSize=10.5f},
                LinearLayout.LayoutParams(-1,theme.compactHeight(43,37)).apply{bottomMargin=theme.dp(2)})
        }
        val scroll=ScrollView(theme.c).apply{addView(list)}
        root.addView(scroll,LinearLayout.LayoutParams(-1,if(wrecks.size>4)theme.dp(153) else -2))
        root.addView(theme.button("Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(-1,theme.compactHeight(34,29)))
        MaterialRequirementsUi.open(theme,root,dialog)
    }
    private fun showWreckDetail(id:Int){
        val w=s.wreckField.find(s.currentSystem.id,id)?:return
        val distance=w.position.distance(TrafficPoint(s.pose.x,s.pose.y,s.pose.z))
        val label=if(w.kind==WreckField.Kind.STATION)"Руины станции" else "Обломки корабля"
        val info=w.name+"\n"+java.lang.String.format(java.util.Locale.ROOT,"Расстояние %.2f км",distance/1000)+"\n"+
            (if(w.researched)"Исследовано · извлекаемые компоненты уже обнаружены." else if(distance>WreckField.RESEARCH_RANGE)"Приблизьтесь на 5 км для исследования." else "Сканирование извлекает уцелевшие компоненты. Стоимость: "+s.scanCost+" Э.")
        val choices:List<Pair<String,()->Unit>> = if(s.canResearchWreck(id))listOf("Исследовать" to {
            val ok=s.researchWreck(id);changed()
            if(ok)MissionUi.show(t,"Исследование завершено","АСТРА","Обнаружены уцелевшие компоненты. Груз подготовлен к телепортации.",listOf("Открыть сбор груза" to {showSalvage()}),"Закрыть")
            else Toast.makeText(t.c,"Исследование недоступно",Toast.LENGTH_SHORT).show()
            Unit
        }) else emptyList()
        MissionUi.show(t,label,"АСТРА",info,choices,"Закрыть")
    }
    private fun showSalvage(preselect:Int?=null){
        val cargo=s.debrisInTeleportRange()
        val origin=TrafficPoint(s.pose.x,s.pose.y,s.pose.z)
        if(cargo.isEmpty()){
            MissionUi.show(t,"Груз в космосе","АСТРА","В радиусе 5 км нет свободных грузов.");return
        }
        val theme=t.forMenu();val dialog=android.app.Dialog(theme.c)
        val root=MaterialRequirementsUi.root(theme)
        root.addView(theme.text("ТЕЛЕПОРТАЦИЯ ГРУЗА",14f,theme.gold,true))
        root.addView(theme.text("В радиусе 5 км: "+cargo.size+" · скорость до 100 м/с",10.5f,theme.muted))
        val selected=linkedSetOf<Int>()
        val recommended=preselect?:s.prologue.pirateLootId.takeIf{s.prologue.stage==PrologueProgress.Stage.SALVAGE}
        if(recommended!=null&&cargo.any{it.id==recommended})selected.add(recommended)
        val list=theme.column()
        val scroll=ScrollView(theme.c).apply{addView(list)}
        fun collect(selection:Set<Int>?){
            val result=s.collectDebrisBatch(selection)
            dialog.dismiss();changed()
            val message=if(result.units>0)"Телепортация: "+result.containers+" конт. · "+result.units+" ед. в трюме"
                else "Сбор невозможен: проверьте скорость, расстояние и место в трюме."
            Toast.makeText(theme.c,message,Toast.LENGTH_SHORT).show()
        }
        val picked=theme.button("Собрать выбранные"){collect(selected.toSet())}
        fun updateSelection(){
            picked.text="Собрать выбранные · "+selected.size
            picked.isEnabled=selected.isNotEmpty()&&s.cargoTeleportReady
            if(s.prologue.stage==PrologueProgress.Stage.SALVAGE)picked.foreground=if(picked.isEnabled)TutorialCoach.outline(theme) else null
        }
        for(c in cargo){
            val row=theme.row().apply{background=theme.activePanel(0xff142432.toInt(),0xff314653.toInt());setPadding(theme.dp(3),theme.dp(2),theme.dp(3),theme.dp(2))}
            val primary=c.lots.keys.firstOrNull()
            if(primary!=null)row.addView(MaterialGlyph(theme,primary),LinearLayout.LayoutParams(theme.dp(34),theme.dp(34)))
            val check=CheckBox(theme.c).apply{
                text=c.lots.entries.joinToString(" · "){(item,n)->item.label+" "+n+" "+item.unit}+
                    "\n"+java.lang.String.format(java.util.Locale.ROOT,"%.2f км",c.position.distance(origin)/1000)
                textSize=11f;setTextColor(theme.white)
                buttonTintList=android.content.res.ColorStateList.valueOf(theme.gold)
                isChecked=c.id in selected
                setOnCheckedChangeListener{_,checked->
                    if(checked)selected.add(c.id) else selected.remove(c.id)
                    updateSelection()
                }
            }
            row.addView(check,LinearLayout.LayoutParams(0,-2,1f))
            list.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=theme.dp(2)})
        }
        root.addView(scroll,LinearLayout.LayoutParams(-1,if(cargo.size>3)theme.dp(if(theme.shortScreen)112 else 150) else -2).apply{topMargin=theme.dp(4)})
        val actions=theme.row()
        actions.addView(picked,LinearLayout.LayoutParams(0,theme.compactHeight(34,29),1f))
        actions.addView(theme.goldButton("Собрать все · "+cargo.size){collect(null)}.apply{isEnabled=s.cargoTeleportReady},LinearLayout.LayoutParams(0,theme.compactHeight(34,29),1f))
        root.addView(actions,LinearLayout.LayoutParams(-1,-2).apply{topMargin=theme.dp(4)})
        root.addView(theme.button("Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(-1,theme.compactHeight(34,29)).apply{topMargin=theme.dp(3)})
        updateSelection()
        MaterialRequirementsUi.open(theme,root,dialog)
    }
    private fun showSalvageDetail(id:Int){
        val c=s.visibleDebris().firstOrNull{it.id==id}?:return
        val distance=c.position.distance(TrafficPoint(s.pose.x,s.pose.y,s.pose.z))
        if(distance<=CargoDebris.PLAYER_PICKUP_RANGE){showSalvage(id);return}
        val info=java.lang.String.format(java.util.Locale.ROOT,"Расстояние %.2f км · телепортация до 5 км",distance/1000)+"\n"+c.lots.entries.joinToString("\n"){(item,n)->item.label+" · "+n+" "+item.unit}
        MissionUi.show(t,"Свободный груз","АСТРА",info)
    }
    private fun showTurretPopup(anchor:View){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{
            background=t.activePanel(0xff0a131e.toInt(),t.orange)
            setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(5))
        }
        val heading=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
        heading.addView(t.text("ОГОНЬ · НАЗНАЧЕНИЕ ТУРЕЛЕЙ",12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        heading.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(28),t.dp(25)))
        frame.addView(heading)
        val rig=s.combat.turrets
        val roles=TurretRig.Role.values()
        val body=t.column()
        val buttons=mutableListOf<Triple<MountClass,TurretRig.Role,Button>>()
        fun update(){
            buttons.forEach{(group,role,b)->
                val active=rig.role(group)==role
                b.text=(if(active)"✓ " else "")+role.label
                b.background=controlPanel(if(active)green else 0xff45606d.toInt(),active)
                b.setTextColor(if(active)green else t.white)
            }
        }
        for(group in MountClass.values()){
            val count=s.turretSlots.count{it?.mount==group}
            val total=WeaponLayout.classes.count{it==group}
            val row=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
            val caption=t.text(group.name+"  "+count+"/"+total,11f,t.orange,true).apply{gravity=Gravity.CENTER;maxLines=1}
            row.addView(caption,LinearLayout.LayoutParams(t.dp(43),-2))
            roles.forEach{role->
                val button=t.button(role.label){rig.setRole(group,role);update();changed()}.apply{
                    textSize=9f;maxLines=2;setPadding(t.dp(2),0,t.dp(2),0)
                }
                buttons.add(Triple(group,role,button))
                row.addView(button,LinearLayout.LayoutParams(0,t.dp(35),1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(2))})
            }
            body.addView(row)
        }
        body.addView(t.text("ПВО: сначала ракеты, затем истребители/разведчики. Корабли: корветы и крупнее.",9f,t.muted).apply{maxLines=2})
        body.addView(t.text("Автоогонь выполняет назначения; ручной огонь — по выбранной цели.",9f,t.muted).apply{maxLines=2})
        val footer=t.row()
        val recommend=t.button("Рекомендуемые S · M · L"){rig.recommendRoles();update();changed()}.apply{textSize=10f;maxLines=2}
        footer.addView(recommend,LinearLayout.LayoutParams(0,t.dp(34),1f).apply{rightMargin=t.dp(3)})
        val manual=t.button("Огонь по цели"){
            val selected=s.trafficContacts.firstOrNull{it.id==glass.inspectedId}
            if(selected!=null&&s.canDeclareShipThreat(selected)){
                popup.dismiss();showShipHail(selected.id)
            }else if(s.combat.action(s,0)){changed();popup.dismiss()}
        }.apply{textSize=10f}
        footer.addView(manual,LinearLayout.LayoutParams(0,t.dp(34),1f))
        body.addView(footer)
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        val contentHeight=minOf(t.dp(215),(viewport.height()-t.dp(40)).coerceAtLeast(t.dp(70)))
        frame.addView(ScrollView(t.c).apply{addView(body);isVerticalScrollBarEnabled=false},LinearLayout.LayoutParams(-1,contentHeight))
        popup.contentView=frame
        popup.width=minOf(t.dp(520),viewport.width().coerceAtLeast(t.dp(180)))
        popup.height=-2;popup.isFocusable=true;popup.isOutsideTouchable=true
        popup.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        popup.elevation=t.dp(10).toFloat()
        val tick=object:Runnable{
            override fun run(){
                if(!popup.isShowing)return
                if(!anchor.isAttachedToWindow){popup.dismiss();return}
                val provoke=s.trafficContacts.firstOrNull{it.id==glass.inspectedId}?.let{s.canDeclareShipThreat(it)}==true
                val ready=s.combat.canFire(s)
                manual.isEnabled=ready||provoke
                manual.text=if(provoke)"Связь с кораблём" else if(ready)"Огонь по цели" else "Нет готового выстрела"
                frame.postDelayed(this,200L)
            }
        }
        popup.setOnDismissListener{frame.removeCallbacks(tick)}
        update()
        val loc=IntArray(2);anchor.getLocationOnScreen(loc)
        val left=(loc[0]+anchor.width/2-popup.width/2).coerceIn(viewport.left,(viewport.right-popup.width).coerceAtLeast(viewport.left))
        val top=(loc[1]-contentHeight-t.dp(39)).coerceIn(viewport.top,(viewport.bottom-contentHeight-t.dp(39)).coerceAtLeast(viewport.top))
        popup.showAtLocation(anchor,Gravity.TOP or Gravity.LEFT,left,top)
        frame.post(tick)
    }
    private fun showSystemsPopup(anchor:View){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{
            background=t.activePanel(0xff0a131e.toInt(),t.orange)
            setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(5))
        }
        val heading=t.row()
        heading.addView(t.text("СИСТЕМЫ М7 · ЭНЕРГИЯ",12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        heading.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(28),t.dp(25)))
        frame.addView(heading)
        val body=t.column()
        val reserve=t.text("",10f,t.white,true).apply{maxLines=2}
        body.addView(reserve)
        val energyMeter=HudMeter(t,t.cyan,s.maxEnergy)
        body.addView(energyMeter,LinearLayout.LayoutParams(-1,t.dp(5)).apply{bottomMargin=t.dp(3)})
        body.addView(t.text("ПРИОРИТЕТ · РЕЗЕРВ, НЕ ПРИБАВКА К МОЩНОСТИ",8f,t.muted,true))
        val priorities=mutableListOf<Pair<EnergyPriority,Button>>()
        EnergyPriority.values().toList().chunked(2).forEach{group->
            val row=t.row()
            group.forEach{p->
                val b=t.button(p.label){
                    s.energyPriority=p
                    changed()
                }.apply{textSize=9f;maxLines=3;setPadding(t.dp(3),0,t.dp(3),0)}
                priorities.add(p to b)
                row.addView(b,LinearLayout.LayoutParams(0,t.dp(42),1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
            }
            body.addView(row)
        }
        body.addView(t.text("БОЕВЫЕ СПОСОБНОСТИ",9f,t.orange,true))
        val actions=mutableListOf<Triple<Int,TextView,Button>>()
        listOf(3,4,5).forEach{i->
            val row=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
            val info=t.text("",9f,t.white).apply{maxLines=3;setPadding(t.dp(4),0,t.dp(2),0)}
            val action=t.button("Пуск"){if(s.combat.action(s,i))changed()}.apply{textSize=9f;maxLines=1}
            row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
            row.addView(action,LinearLayout.LayoutParams(t.dp(83),t.dp(31)))
            body.addView(row)
            actions.add(Triple(i,info,action))
        }
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        val scrolling=ScrollView(t.c).apply{addView(body);isVerticalScrollBarEnabled=false}
        val height=minOf(t.dp(246), (viewport.height()-t.dp(42)).coerceAtLeast(t.dp(90)))
        frame.addView(scrolling,LinearLayout.LayoutParams(-1,height))
        popup.contentView=frame
        popup.width=minOf(t.dp(370),viewport.width().coerceAtLeast(t.dp(180)))
        popup.height=-2;popup.isFocusable=true;popup.isOutsideTouchable=true
        popup.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        popup.elevation=t.dp(10).toFloat()
        fun refresh(){
            val protected=minOf(s.energy,s.currentEnergyReserve)
            val remaining=(s.energy-protected).coerceAtLeast(0)
            val text="Энергия: "+s.energy+" / "+s.maxEnergy+" Э  ·  +"+s.energyRecoveryRate+" Э/с\nРезерв: "+protected+" Э  ·  Остальным: "+remaining+" Э"
            if(reserve.text.toString()!=text)reserve.text=text
            energyMeter.maximum=s.maxEnergy;energyMeter.value=s.energy
            priorities.forEach{(p,b)->
                val active=s.energyPriority==p
                val desc=when(p){
                    EnergyPriority.BALANCED->"Без резерва"
                    EnergyPriority.SHIELDS->"Восстановление щитов"
                    EnergyPriority.WEAPONS->"Огонь турелей"
                    EnergyPriority.ENGINES->"Тяга и манёвр"
                }
                val amount=if(p==EnergyPriority.BALANCED)"0 Э" else if(s.priorityReserve(p)>0)"Резерв "+s.priorityReserve(p)+" Э" else "До "+(s.maxEnergy/4)+" Э · ожидание"
                val label=(if(active)"✓ " else "")+p.label+" · "+amount+"\n"+desc
                if(b.text.toString()!=label){
                    b.text=label;b.background=controlPanel(if(active)green else 0xff45606d.toInt(),active)
                    b.setTextColor(if(active)green else t.white)
                }
            }
            actions.forEach{(i,info,b)->
                val effect=when(i){
                    3->"+"+s.combat.repairAmount(s)+" корпуса · 120 Э"
                    4->"Подавление "+s.combat.empDuration(s)+" с · 85 Э"
                    else->"−75% урона 2 с · 55 Э"
                }
                val block=s.combat.systemBlock(s,i)
                val cooldown=s.combat.systemCooldown(i)
                val label=Catalog.abilities[i]+" · "+effect+"\n"+(if(cooldown>0f)"Осталось "+kotlin.math.ceil(cooldown).toInt()+" с" else block?:"Готово")
                if(info.text.toString()!=label)info.text=label
                val enabled=block==null
                b.isEnabled=enabled
                b.text=if(enabled)"Готово · Пуск" else if(cooldown>0f)"Ждать" else "Недоступно"
                info.setTextColor(if(enabled)green else t.muted)
            }
        }
        val tick=object:Runnable{
            override fun run(){
                if(!popup.isShowing)return
                if(!anchor.isAttachedToWindow){popup.dismiss();return}
                refresh()
                frame.postDelayed(this,250L)
            }
        }
        popup.setOnDismissListener{frame.removeCallbacks(tick)}
        refresh()
        val loc=IntArray(2);anchor.getLocationOnScreen(loc)
        val left=(loc[0]+anchor.width/2-popup.width/2).coerceIn(viewport.left,(viewport.right-popup.width).coerceAtLeast(viewport.left))
        val top=(loc[1]-height-t.dp(39)).coerceIn(viewport.top,(viewport.bottom-height-t.dp(39)).coerceAtLeast(viewport.top))
        popup.showAtLocation(anchor,Gravity.TOP or Gravity.LEFT,left,top)
        frame.post(tick)
    }
    private fun combatIcon(button:Button,glyph:String,color:Int=t.white):Button{
        val size=t.dp(if(shortScreen)11 else 13)
        val icon=HudGlyph(glyph,color,size).apply{setBounds(0,0,size,size)}
        button.setCompoundDrawables(null,icon,null,null)
        button.compoundDrawablePadding=0
        button.gravity=Gravity.CENTER
        button.setPadding(t.dp(1),t.dp(2),t.dp(1),t.dp(1))
        button.maxLines=1
        button.textSize=when{
            controlLayout.combatWidth<340->8f
            shortScreen->9f
            else->9.5f
        }
        return button
    }
    private fun sideButton(parent:LinearLayout,label:String,glyph:String,color:Int=t.cyan,action:()->Unit):Button{
        val button=hudButton(label,glyph,color,action)
        parent.addView(button,LinearLayout.LayoutParams(-1,t.dp(compactHeight)).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
        return button
    }
    private var controlsBuilt=false
    private var retreatButton:Button?=null
    private val abilityButtons=mutableListOf<View>()
    private val cardLabels=mutableListOf<TextView>()
    private fun abilityColor(i:Int)=when(i){
        0,1->0xffff7885.toInt()
        2->t.cyan
        3->green
        4->violet
        5->blue
        else->orange
    }
    private lateinit var glass:TacticalGlass
    private lateinit var launch:Button
    private lateinit var clear:Button
    private fun meter(parent:LinearLayout,name:String,color:Int,max:Int,glyph:String){
        val cell=t.column().apply{setPadding(t.dp(5),0,t.dp(5),0)}
        val line=t.row()
        val icon=ImageView(t.c).apply{setImageDrawable(HudGlyph(glyph,color,t.dp(14)));contentDescription=null}
        line.addView(icon,LinearLayout.LayoutParams(t.dp(14),t.dp(14)))
        val label=t.text(name,10f,t.white,true).apply{setPadding(t.dp(3),0,t.dp(2),0);maxLines=1}
        line.addView(label,LinearLayout.LayoutParams(0,-2,1f))
        val value=t.text("",11f,color,true).apply{setPadding(0,0,0,0);maxLines=1}
        line.addView(value)
        cell.addView(line,LinearLayout.LayoutParams(-1,-2))
        val bar=HudMeter(t,color,max)
        cell.addView(bar,LinearLayout.LayoutParams(-1,t.dp(5)).apply{topMargin=t.dp(3)})
        parent.addView(cell,LinearLayout.LayoutParams(0,-2,1f));meters.add(Meter(value,bar))
    }
    fun build():View {
        val config=t.c.resources.configuration
        controlLayout=FlightHudLayout.fit(config.screenWidthDp,config.screenHeightDp)
        hudRoot=FrameLayout(t.c).apply{isMotionEventSplittingEnabled=true}
        val root=t.column().apply { setPadding(t.dp(5),0,t.dp(5),t.dp(5)) }
        val brand=FlightBrand(t)
        root.addView(brand,LinearLayout.LayoutParams(-1,t.dp(18)))
        val top=t.row().apply { background=edgePanel();setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2)) }
        val menu=hudButton("☰",""){}.apply{contentDescription="Выпадающее меню";tutorial("menu")}
        menu.setOnClickListener{
            val names=listOf("Главное меню","Ангар","Модули","Вооружение","Фракции","Задания","Инвентарь","Грузовой трюм","Бортовой ИИ","Карта сектора","Дроны","Настройки")
            val items=names.map{n->NeonPopup.Entry(if(n=="Главное меню")"Командный центр" else if(n=="Дроны")"Палубная группа" else if(n=="Карта сектора")"Карта" else n,t.navGlyph(n)){open(n)}}.toMutableList()
            if(!s.battle)items.add(NeonPopup.Entry("Учебная атака","battle"){s.beginBattle();changed()})
            NeonPopup.show(t,menu,"КОМАНДНОЕ МЕНЮ",items,2,TutorialCoach.popupLabel(s))
        }
        menu.background=glassPanel();menu.textSize=17f
        top.addView(menu,LinearLayout.LayoutParams(t.dp(40),t.dp(compactHeight)))
        meter(top,"Корпус",green,24800,"pulse")
        meter(top,"Броня",t.gold,s.maxArmor,"armor")
        meter(top,"Щит",t.shield,s.maxShield,"shield")
        meter(top,"Энергия",violet,s.maxEnergy,"bolt")
        camera=hudButton("КАМЕРА ▾","eye"){}
        camera.setOnClickListener{
            NeonPopup.show(t,camera,"РЕЖИМ КАМЕРЫ",listOf(
                NeonPopup.Entry("Вид сзади","eye"){selectCamera(0)},
                NeonPopup.Entry("Свободная 360°","radar"){selectCamera(1)},
                NeonPopup.Entry("Боевой вид","battle"){selectCamera(2)},
                NeonPopup.Entry("Мостик","hangar"){selectCamera(3)},
                NeonPopup.Entry("Сброс обзора","return"){resetLook()}
            ),2)
        }
        camera.background=glassPanel()
        top.addView(camera,LinearLayout.LayoutParams(t.dp(if(shortScreen)76 else 90),t.dp(compactHeight)))
        root.addView(top)
        val mid=t.row().apply { gravity=Gravity.TOP }
        val center=t.column().apply{gravity=Gravity.CENTER_HORIZONTAL}
        wallet=t.text("",10.5f,t.white,true).apply{gravity=Gravity.CENTER}
        val centerHeader=t.row().apply{gravity=Gravity.CENTER; background=glassPanel();setPadding(t.dp(12),0,t.dp(12),0)}
        modeLabel=t.text("",10.5f,t.orange,true).apply{gravity=Gravity.CENTER}
        centerHeader.addView(modeLabel,LinearLayout.LayoutParams(-2,-2))
        centerHeader.addView(t.text("  │  ",11f,t.muted))
        centerHeader.addView(wallet,LinearLayout.LayoutParams(-2,-2))
        val headerFrame=FrameLayout(t.c)
        headerFrame.addView(centerHeader,FrameLayout.LayoutParams(-2,t.dp(21),Gravity.CENTER))
        root.addView(headerFrame,LinearLayout.LayoutParams(-1,t.dp(25)))
        compass=FlightCompass(t)
        glass=TacticalGlass(t)
        viewFrame=FrameLayout(t.c)
        viewFrame.addView(glass,FrameLayout.LayoutParams(-1,-1))
        cargoOverlay=object:View(t.c){
            private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:android.graphics.Canvas){
                p.color=0xffffb64f.toInt()
                for(m in cargoHits){
                    val r=t.dp(6).toFloat()
                    p.style=android.graphics.Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat()
                    canvas.drawRect(m.x-r,m.y-r,m.x+r,m.y+r,p)
                    canvas.drawLine(m.x-r,m.y,m.x+r,m.y,p)
                    p.style=android.graphics.Paint.Style.FILL;p.textSize=t.dp(10).toFloat();p.textAlign=android.graphics.Paint.Align.CENTER
                    canvas.drawText("Груз · "+String.format(java.util.Locale.ROOT,"%.1f км",m.metres/1000f),m.x,m.y+r+t.dp(12),p)
                }
                for(m in wreckHits){
                    val r=t.dp(6).toFloat()
                    p.color=if(m.unitName=="Исследовано")0xff758b92.toInt() else 0xffb5d9e4.toInt()
                    p.style=android.graphics.Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat()
                    canvas.drawCircle(m.x,m.y,r,p)
                    canvas.drawLine(m.x-r,m.y-r,m.x+r,m.y+r,p)
                    canvas.drawLine(m.x-r,m.y+r,m.x+r,m.y-r,p)
                    p.style=android.graphics.Paint.Style.FILL;p.textSize=t.dp(9).toFloat();p.textAlign=android.graphics.Paint.Align.CENTER
                    canvas.drawText(m.name+" · "+String.format(java.util.Locale.ROOT,"%.1f км",m.metres/1000f),m.x,m.y-r-t.dp(4),p)
                }
            }
        }.apply{isClickable=false;isFocusable=false}
        viewFrame.addView(cargoOverlay,FrameLayout.LayoutParams(-1,-1))
        // Compass is attached to the full-width HUD, not the asymmetric viewport.
        viewFrame.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->placeCompass()}
        center.addView(viewFrame,LinearLayout.LayoutParams(-1,0,1f))
        var downX=0f;var downY=0f;var lastX=0f;var lastY=0f;var moved=false
        var pinch=0f
        glass.setOnTouchListener{v,event->
            when(event.actionMasked){
                android.view.MotionEvent.ACTION_DOWN->{
                    downX=event.x;downY=event.y;lastX=event.x;lastY=event.y;moved=false;pinch=0f
                    v.parent.requestDisallowInterceptTouchEvent(true);true
                }
                android.view.MotionEvent.ACTION_POINTER_DOWN->{moved=true;pinch=0f;true}
                android.view.MotionEvent.ACTION_POINTER_UP->{moved=true;pinch=0f;val i=if(event.actionIndex==0)1 else 0;lastX=event.getX(i);lastY=event.getY(i);true}
                android.view.MotionEvent.ACTION_MOVE->{
                    if(s.external&&event.pointerCount>=2){
                        val span=kotlin.math.hypot(event.getX(0)-event.getX(1),event.getY(0)-event.getY(1))
                        if(pinch>1f&&span>1f){lookZoom=(lookZoom*span/pinch).coerceIn(.45f,1.65f);publishLook()}
                        pinch=span;moved=true;return@setOnTouchListener true
                    }
                    if(kotlin.math.abs(event.x-downX)>t.dp(5)||kotlin.math.abs(event.y-downY)>t.dp(5))moved=true
                    if(moved){
                        if(s.external){
                            if(cameraPreset==0)cameraPreset=1
                            lookYaw=ViewLook.orbitDrag(lookYaw,event.x-lastX,v.width.toFloat())
                            lookElevation=ViewLook.tiltDrag(lookElevation,event.y-lastY,v.height.toFloat())
                        }else{
                            lookYaw=ViewLook.drag(lookYaw,event.x-lastX,v.width.toFloat())
                            lookElevation=ViewLook.headTiltDrag(lookElevation,event.y-lastY,v.height.toFloat())
                        }
                        publishLook()
                    }
                    lastX=event.x;lastY=event.y;true
                }
                android.view.MotionEvent.ACTION_UP->{
                    if(!moved){
                        val hit=Targeting.inspect(glass.targetMarks,event.x,event.y,t.dp(6).toFloat())
                        val bodyHit=if(!s.battle)CelestialNavigation.hit(celestialHits,event.x,event.y,t.dp(6).toFloat()) else null
                        val oreHit=glass.resourceMark?.let{m->
                            kotlin.math.abs(event.x-m.x)<=t.dp(58)&&event.y>=m.y-t.dp(18)&&event.y<=m.y+t.dp(36)
                        }==true
                        val asteroidHit=if(!s.battle&&asteroidSector==s.sector)Targeting.inspect(asteroidHits,event.x,event.y,t.dp(5).toFloat()) else null
                        val cargoHit=Targeting.inspect(cargoHits,event.x,event.y,t.dp(5).toFloat())
                        val wreckHit=Targeting.inspect(wreckHits,event.x,event.y,t.dp(3).toFloat())
                        if(wreckHit!=null&&(cargoHit==null||kotlin.math.abs(event.y-wreckHit.y)<kotlin.math.abs(event.y-cargoHit.y))&&(hit==null||wreckHit.distance<hit.distance)&&(bodyHit==null||wreckHit.distance<bodyHit.distance)){
                            showWreckDetail(wreckHit.id)
                        }else if(cargoHit!=null&&(hit==null||cargoHit.distance<hit.distance)&&(bodyHit==null||cargoHit.distance<bodyHit.distance)){
                            showSalvageDetail(cargoHit.id)
                        }else if(asteroidHit!=null&&hit==null&&(bodyHit==null||asteroidHit.distance<bodyHit.distance)){
                            if(s.markResourceTarget(asteroidHit.id)){
                                clearInspection();clearCelestialSelection()
                                scannerCandidate=asteroidHit.id;scannerRouteId=asteroidHit.id
                                if(scannerOpen)toggleScanner()
                                if(navigationTab!=2)selectNavigationTab(2) else{refreshNavigationTab();refreshMiningControls()}
                                changed()
                            }
                        }else if(oreHit&&!s.battle&&s.navigationContact!=null){clearOreSelection()}
                        else if(hit!=null&&inspectionContact(hit.id)!=null){
                            clearCelestialSelection()
                            val previous=glass.inspectedId
                            glass.inspectedId=hit.id
                            s.combat.storyFocus=hit.id.takeIf{s.hostileToPlayer(it)}
                            glass.inspectedMark=hit
                            if(!hit.nonHostile&&s.battle&&s.targeting.manualId!=hit.id&&s.targeting.select(hit.id))changed()
                            else if(hit.nonHostile&&previous!=null&&previous<1000&&s.targeting.manualId==previous){s.targeting.auto();changed()}
                        }else if(bodyHit!=null){
                            clearInspection();selectedBodyId=bodyHit.id;celestialEdge=false;glass.celestialMark=bodyHit;refreshCelestialCard()
                        }else if(selectedBodyId!=null){clearCelestialSelection()}
                        else if(glass.inspectedId!=null){clearInspection()}
                        else if(!closeEdgePanels()){
                            if(!s.battle&&s.navigationContact!=null&&s.planetRoute.target==null&&!s.shipApproach.active)clearOreSelection()
                            else if(!s.external)resetLook()
                        } // Free-space taps close drawers first.
                        v.performClick()
                    }
                    v.parent.requestDisallowInterceptTouchEvent(false);true
                }
                android.view.MotionEvent.ACTION_CANCEL->{
                    v.parent.requestDisallowInterceptTouchEvent(false);true
                }
                else->true
            }
        }
        glass.contentDescription="Обзор: проведите пальцем; коснитесь рамки аппарата для информации; тап в пустоту закрывает карточку"
        mid.addView(center,LinearLayout.LayoutParams(0,-1,1f))
        navigationPanel=t.column().apply{background=glassPanel();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4));isClickable=true}
        navHeading=t.text("ЦЕЛЬ",11f,t.orange,true)
        navigationPanel.addView(navHeading)
        navigationPanel.addView(View(t.c).apply{setBackgroundColor(0xff35414a.toInt())},LinearLayout.LayoutParams(-1,t.dp(1)).apply{topMargin=t.dp(2);bottomMargin=t.dp(3)})
        val tabs=t.column()
        val screenHeight=t.c.resources.configuration.screenHeightDp
        // Drawer/tab sizing is unchanged: they overlay the corner controls only when opened.
        val tabHeight=((screenHeight-(18+compactHeight+8)-controlLayout.drawerReserve-22)/4).coerceIn(30,62)
        listOf("ЦЕЛЬ","ЗАДАНИЯ","МАРШРУТ","ПЕРЕХОД").forEachIndexed{i,label->
            val b=FlightEdgeTab(t,label,true){selectNavigationTab(i)}.tutorial("target-tab:$i")
            navigationTabs.add(b);tabs.addView(b,LinearLayout.LayoutParams(-1,t.dp(tabHeight)).apply{bottomMargin=t.dp(1)})
        }
        // Only the contents of the existing left target drawer change.
        targetContent=t.column()
        targetLabel=t.text("Цель: —",11f,t.orange,true).apply{includeFontPadding=false}
        targetContent.addView(targetLabel)
        targetBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{max=16500;progressTintList=android.content.res.ColorStateList.valueOf(0xffff777b.toInt())}
        targetContent.addView(targetBar,LinearLayout.LayoutParams(-1,t.dp(3)))
        targetOreGrid=t.column().apply{visibility=View.GONE}
        repeat(2){rowIndex->
            val row=t.row()
            repeat(3){col->
                val cell=t.column().apply{gravity=Gravity.CENTER;setPadding(t.dp(1),t.dp(2),t.dp(1),t.dp(2))}
                val ore=CargoItem.values()[rowIndex*3+col]
                cell.addView(MaterialGlyph(t,ore),LinearLayout.LayoutParams(t.dp(24),t.dp(24)))
                val label=t.text("",8.5f,t.white,true).apply{gravity=Gravity.CENTER;maxLines=2;includeFontPadding=false}
                cell.addView(label,LinearLayout.LayoutParams(-1,-2))
                cell.contentDescription=ore.label
                targetOreCells.add(cell to label)
                row.addView(cell,LinearLayout.LayoutParams(0,-2,1f))
            }
            targetOreGrid.addView(row)
        }
        targetContent.addView(targetOreGrid)
        val targetActions=t.row()
        autoTarget=hudButton("ЛЕТЕТЬ К ЦЕЛИ",""){if(s.battle){glass.inspectedId=null;s.targeting.auto();changed()}else toggleFlightAuto()}.apply{textSize=9f;maxLines=1}
        targetActions.addView(autoTarget,LinearLayout.LayoutParams(0,t.dp(27),1f))
        clearOreTarget=hudButton("СНЯТЬ ЦЕЛЬ",""){clearOreSelection()}.apply{textSize=8.5f;maxLines=1;visibility=View.GONE}
        targetActions.addView(clearOreTarget,LinearLayout.LayoutParams(0,t.dp(27),.8f).apply{leftMargin=t.dp(2)})
        targetContent.addView(targetActions)
        hailButton=hudButton("СВЯЗЬ С КОРАБЛЁМ",""){glass.inspectedId?.let{showShipHail(it)}}.apply{textSize=9f;visibility=View.GONE}
        targetContent.addView(hailButton,LinearLayout.LayoutParams(-1,t.dp(27)))
        fighterAttackButton=hudButton("АТАКА АВИАЦИЕЙ",""){fighterTargetId()?.let{showFighterAttack(it)}}.apply{textSize=9f;visibility=View.GONE}
        targetContent.addView(fighterAttackButton,LinearLayout.LayoutParams(-1,t.dp(32)))
        salvageButton=hudButton("ГРУЗ В КОСМОСЕ",""){showSalvage()}.apply{textSize=9f;visibility=View.GONE;tutorial("salvage")}
        targetContent.addView(salvageButton,LinearLayout.LayoutParams(-1,t.dp(27)))
        wreckButton=hudButton("ОБЛОМКИ И РУИНЫ",""){showWrecks()}.apply{textSize=9f;visibility=View.GONE}
        targetContent.addView(wreckButton,LinearLayout.LayoutParams(-1,t.dp(27)))
        pirateButton=hudButton("ПИРАТЫ · ВХОДЯЩАЯ СВЯЗЬ",""){showPirateDemand()}.apply{textSize=9f;visibility=View.GONE;tutorial("pirate-demand")}
        targetContent.addView(pirateButton,LinearLayout.LayoutParams(-1,t.dp(27)))
        targetLocation=hudButton("Координаты ▾",""){
            targetCoordinatesOpen=!targetCoordinatesOpen
            flight.visibility=if(targetCoordinatesOpen)View.VISIBLE else View.GONE
            refreshFlight()
        }.apply{textSize=8.5f;maxLines=2;gravity=Gravity.CENTER_VERTICAL}
        targetContent.addView(targetLocation,LinearLayout.LayoutParams(-1,t.dp(27)).apply{topMargin=t.dp(2)})
        flight=t.text("",9f,t.white,false).apply{includeFontPadding=false;visibility=View.GONE}
        targetContent.addView(flight)
        navigationPanel.addView(targetContent)
        miningStatus=t.text("",9f,t.gold,true).apply{maxLines=Int.MAX_VALUE;visibility=View.GONE}
        navigationPanel.addView(miningStatus)
        val mineActions=t.row()
        miningModeButton=hudButton("РЕЖИМ ДОБЫЧИ",""){chooseMiningMode()}.apply{textSize=8.5f;maxLines=2;visibility=View.GONE}
        mineActions.addView(miningModeButton,LinearLayout.LayoutParams(0,t.dp(28),.9f))
        miningButton=hudButton("ВЫПУСТИТЬ ДРОНЫ",""){if(s.toggleMining())changed()}.apply{textSize=9f;maxLines=2;visibility=View.GONE}
        mineActions.addView(miningButton,LinearLayout.LayoutParams(0,t.dp(28),1f).apply{leftMargin=t.dp(2)})
        navigationPanel.addView(mineActions)
        navigationBody=t.column()
        tabCard=t.column().apply{
            background=controlPanel(0xff45606d.toInt())
            setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))
        }
        tabText=t.text("",11f,t.gold,true).apply{includeFontPadding=false;maxLines=2}
        tabSubtext=t.text("",9f,t.white).apply{maxLines=4}
        tabCard.addView(tabText);tabCard.addView(tabSubtext)
        taskCards=t.column()
        val scrollContent=t.column();scrollContent.addView(tabCard);scrollContent.addView(taskCards)
        taskScroll=object:ScrollView(t.c){
            private var downX=0f
            private var downY=0f
            private var horizontal=false
            private var vertical=false
            private var paging=false
            private val touchSlop=android.view.ViewConfiguration.get(t.c).scaledTouchSlop
            override fun onMeasure(w:Int,h:Int){
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(t.dp(if(navigationTab==1)minOf(154,(t.c.resources.configuration.screenHeightDp-100).coerceAtLeast(100)) else if(shortScreen)91 else 116),View.MeasureSpec.AT_MOST))
            }
            // Horizontal swipes page the mission cards; vertical swipes still
            // scroll the current card and taps still reach its action buttons.
            override fun dispatchTouchEvent(e:android.view.MotionEvent):Boolean{
                when(e.actionMasked){
                    android.view.MotionEvent.ACTION_DOWN->{
                        downX=e.x;downY=e.y;horizontal=false;vertical=false
                        paging=navigationTab==1&&taskCards.childCount>3
                    }
                    android.view.MotionEvent.ACTION_POINTER_DOWN->{
                        if(horizontal)return true
                        vertical=true
                    }
                    android.view.MotionEvent.ACTION_MOVE->{
                        if(paging&&!vertical&&!horizontal){
                            val dx=e.x-downX;val dy=e.y-downY
                            if(kotlin.math.abs(dx)>touchSlop&&kotlin.math.abs(dx)>kotlin.math.abs(dy)*1.25f){
                                horizontal=true
                                val cancel=android.view.MotionEvent.obtain(e)
                                cancel.action=android.view.MotionEvent.ACTION_CANCEL
                                super.dispatchTouchEvent(cancel);cancel.recycle()
                                parent.requestDisallowInterceptTouchEvent(true)
                            }else if(kotlin.math.abs(dy)>touchSlop&&kotlin.math.abs(dy)>=kotlin.math.abs(dx))vertical=true
                        }
                        if(horizontal)return true
                    }
                    android.view.MotionEvent.ACTION_UP->{
                        if(horizontal){
                            val dx=e.x-downX
                            val threshold=maxOf(t.dp(22).toFloat(),touchSlop*2f)
                            if(kotlin.math.abs(dx)>=threshold&&navigationTab==1){
                                val next=(taskPage+if(dx<0f)1 else -1).coerceIn(0,(taskCards.childCount-1).coerceAtLeast(0)/3)
                                if(next!=taskPage){taskPage=next;showTaskPage()}
                            }
                            horizontal=false;paging=false
                            parent.requestDisallowInterceptTouchEvent(false)
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL->{
                        if(horizontal){
                            horizontal=false;paging=false
                            parent.requestDisallowInterceptTouchEvent(false)
                            return true
                        }
                    }
                }
                return super.dispatchTouchEvent(e)
            }
        }.apply{addView(scrollContent);isVerticalScrollBarEnabled=false}
        navigationBody.addView(taskScroll,LinearLayout.LayoutParams(-1,-2))
        taskPager=t.row().apply{gravity=Gravity.CENTER_VERTICAL;visibility=View.GONE}
        taskPrev=hudButton("‹",""){taskPage--;showTaskPage()}.apply{textSize=12f}
        taskNext=hudButton("›",""){taskPage++;showTaskPage()}.apply{textSize=12f}
        taskPageLabel=t.text("",9f,t.muted,true).apply{gravity=Gravity.CENTER}
        taskPager.addView(taskPrev,LinearLayout.LayoutParams(t.dp(32),t.dp(23)))
        taskPager.addView(taskPageLabel,LinearLayout.LayoutParams(0,-2,1f))
        taskPager.addView(taskNext,LinearLayout.LayoutParams(t.dp(32),t.dp(23)))
        navigationBody.addView(taskPager)
        tabAction=hudButton("Открыть",""){
            if(!s.wormhole.active&&navigationTab==3){
                releaseCameraControls();AltairMap.show(t.forMenu(),tabAction,s,changed,{open("Карта")},inspect=::inspectMapContact)
            }else open(when(navigationTab){1->"Задания";2->"Сканер";else->"Карта"})
        }.apply{textSize=9f}
        navigationBody.addView(tabAction,LinearLayout.LayoutParams(-1,t.dp(24)))
        storyRouteButton=hudButton("Лететь к цели",""){val id=convoyFollowId()?:910000;if(s.startShipRoute(id)){inspectMapContact(id);changed()}}.apply{textSize=9f;visibility=View.GONE}
        navigationBody.addView(storyRouteButton,LinearLayout.LayoutParams(-1,t.dp(24)))
        routeAuto=hudButton("АВТОПИЛОТ",""){toggleFlightAuto()}.apply{textSize=9f;visibility=View.GONE}
        val autoRow=t.row()
        autoRow.addView(routeAuto,LinearLayout.LayoutParams(0,t.dp(24),1f))
        cruiseToggle=hudButton("Автокруиз",""){s.cruiseEnabled=!s.cruiseEnabled;changed()}.apply{textSize=8.5f;maxLines=1;visibility=View.GONE}
        autoRow.addView(cruiseToggle,LinearLayout.LayoutParams(0,t.dp(24),1f))
        navigationBody.addView(autoRow)
        cruiseHint=t.text("",8.5f,t.muted).apply{maxLines=2;visibility=View.GONE}
        navigationBody.addView(cruiseHint)
        bookmarkRoutes=hudButton("★ Закладки",""){
            releaseCameraControls();RouteBookmarksView.show(t,bookmarkRoutes,s,changed)
        }.apply{textSize=9f;visibility=View.GONE}
        navigationBody.addView(bookmarkRoutes,LinearLayout.LayoutParams(-1,t.dp(25)))
        navigationPanel.addView(navigationBody)
        navigationPanel.visibility=View.GONE
        scannerPanel=t.column().apply{background=glassPanel();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(4));isClickable=true;visibility=View.GONE}
        scannerStatus=t.text("СКАНЕР · РЕСУРСЫ",10f,t.orange,true).apply{maxLines=1}
        scannerPanel.addView(scannerStatus)
        scannerMap=ResourceSurveyMap(t,s.pose,emptyList(),null){id->pickScanner(id)}
        scannerMap.tacticalProvider={TacticalContacts.scanner(s)};scannerMap.scanRangeProvider={s.crewScanRange}
        val scale=t.row()
        fun scaleButton(label:String,weight:Float=1f,run:()->Unit):Button{
            val b=hudButton(label,""){run()}.apply{textSize=10f;maxLines=1}
            scale.addView(b,LinearLayout.LayoutParams(0,t.dp(23),weight))
            return b
        }
        scaleButton("−"){scannerMap.zoom(false)}
        scaleButton("+"){scannerMap.zoom(true)}
        scannerFocus=scaleButton("Сектор",2f){scannerMap.toggleFocus();scannerFocus.text=if(scannerMap.sectorFocus)"Сектор" else "М7"}
        scaleButton("Авто",1.5f){scannerMap.resetZoom()}
        val sh=t.c.resources.configuration.screenHeightDp
        val available=(sh-(18+compactHeight+8)-controlLayout.throttleHeight-controlLayout.edge-5).coerceAtLeast(96)
        val previousBodyHeight=(available-47).coerceAtLeast(52)
        // Double the actual circular map's viewport, not its world-space range.
        // Stop above the bottom instrument switches and keep the throttle exposed.
        val driveReserve=5+controlLayout.instrumentHeight+4+(if(shortScreen)31 else 35)+5
        val maxScannerBody=(sh-(18+compactHeight+8)-driveReserve-47).coerceAtLeast(52)
        val bodyHeight=(23+2*(previousBodyHeight-23)).coerceAtMost(maxScannerBody)
        val scannerBody=t.row()
        val scannerMapColumn=t.column()
        scannerMapColumn.addView(scale)
        scannerMapColumn.addView(scannerMap,LinearLayout.LayoutParams(-1,0,1f))
        scannerBody.addView(scannerMapColumn,LinearLayout.LayoutParams(0,-1,1.35f))
        val scannerRight=t.column().apply{setPadding(t.dp(4),0,0,0)}
        val scannerReadings=t.column()
        val readingScroll=ScrollView(t.c).apply{isVerticalScrollBarEnabled=false;addView(scannerReadings)}
        scannerRight.addView(readingScroll,LinearLayout.LayoutParams(-1,0,1f))
        scannerDetail=t.text("Выберите контакт",9f,t.gold,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
        scannerReadings.addView(scannerDetail)
        scannerSummary=t.text("",8.5f,t.muted).apply{maxLines=2;includeFontPadding=false}
        scannerReadings.addView(scannerSummary)
        scannerOreGrid=t.column()
        repeat(2){r->
            val row=t.row()
            repeat(3){c->
                val ore=CargoItem.values()[r*3+c]
                val cell=t.column().apply{gravity=Gravity.CENTER}
                cell.addView(MaterialGlyph(t,ore),LinearLayout.LayoutParams(t.dp(18),t.dp(18)))
                val label=t.text("",8f,t.white,true).apply{gravity=Gravity.CENTER;maxLines=2;includeFontPadding=false}
                cell.addView(label,LinearLayout.LayoutParams(-1,-2))
                scannerOreCells.add(cell to label)
                row.addView(cell,LinearLayout.LayoutParams(0,-2,1f))
            }
            scannerOreGrid.addView(row)
        }
        scannerReadings.addView(scannerOreGrid)
        val routeRow=t.row()
        scannerChoice=hudButton("Цель ▾",""){}.apply{textSize=9f;maxLines=1}
        scannerChoice.setOnClickListener{
            val items=s.resourceContacts().map{contact->NeonPopup.Entry((if(contact.deposit.id==scannerCandidate)"● " else "")+contact.deposit.name+" · "+(contact.distance/1000).toInt()+" км"+(if(contact.useful>0)" · ИИ" else ""),""){pickScanner(contact.deposit.id)}}.toMutableList()
            if(scannerCandidate!=null||s.navigationContact!=null)items.add(0,NeonPopup.Entry("Снять цель",""){clearOreSelection()})
            if(items.isNotEmpty())NeonPopup.show(t,scannerChoice,"ВЫБОР МЕСТОРОЖДЕНИЯ",items,2)
        }
        routeRow.addView(scannerChoice,LinearLayout.LayoutParams(0,t.dp(24),1f))
        scannerRoute=hudButton("Маршрут",""){
            val id=scannerCandidate
            if(id!=null){
                if(s.navigationContact?.id==id)clearOreSelection()
                else if(s.markResourceTarget(id))changed()
            }
        }.apply{textSize=9f;maxLines=1}
        routeRow.addView(scannerRoute,LinearLayout.LayoutParams(0,t.dp(24),1.4f))
        scannerRight.addView(routeRow)
        scannerBody.addView(scannerRight,LinearLayout.LayoutParams(0,-1,1f))
        scannerPanel.addView(scannerBody,LinearLayout.LayoutParams(-1,t.dp(bodyHeight)))
        val scannerButtons=t.row()
        scannerAction=hudButton("Скан",""){if(s.scan())changed()}.apply{textSize=9f;maxLines=1}
        scannerButtons.addView(scannerAction,LinearLayout.LayoutParams(0,t.dp(24),1.5f))
        scannerButtons.addView(hudButton("Карта",""){open("Сканер")}.apply{textSize=9f},LinearLayout.LayoutParams(0,t.dp(24),1f))
        scoutAction=hudButton("Разведчик",""){if(s.toggleScout())changed()}.apply{textSize=9f;maxLines=1}
        scannerButtons.addView(scoutAction,LinearLayout.LayoutParams(0,t.dp(24),2f))
        scannerPanel.addView(scannerButtons)
        scannerTab=FlightEdgeTab(t,"СКАНЕР",false){toggleScanner()}
        root.addView(mid,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=t.column().apply { setPadding(t.dp(2),0,t.dp(2),t.dp(2)) }
        combo=t.text("",11f,t.gold,true).apply{setPadding(t.dp(5),0,t.dp(5),0)}; bottom.addView(combo)
        slots=t.row()
        repeat(3){i->
            val label=t.text((i+1).toString()+"  —",11f,t.muted,true).apply{
                gravity=Gravity.CENTER;background=t.panel()
                setOnClickListener{if(i<s.queue.size){s.queue.removeAt(i);changed()}}
            }
            slotLabels.add(label)
            slots.addView(label,LinearLayout.LayoutParams(0,t.dp(36),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        }
        battleControls=t.row()
        battleControls.addView(slots,LinearLayout.LayoutParams(0,-2,3f))
        bottom.addView(battleControls)
        actions=t.column(); bottom.addView(actions)
        root.addView(bottom)
        hudRoot.addView(root,FrameLayout.LayoutParams(-1,-1))
        readout=FlightReadout(t)
        bigStick=FlightStick(t,{s.manualFlightInput()}){input->
            if(!s.wormhole.active&&!s.docking.locked){s.motion.yawInput=input.yaw; s.motion.pitchInput=input.pitch; s.motion.rollInput=input.roll}
        }
        thrustSlider=VerticalFlightControl(t,"ТЯГА","up",green,false,{s.manualThrottleInput()}){v->if(!s.wormhole.active&&!s.docking.locked)s.motion.thrust=if(kotlin.math.abs(v)<=3)0 else v}
        // Both flight controls are real, independent touch surfaces anchored to the screen.
        // Keeping their height out of the bottom row preserves the central tactical viewport.
        hudRoot.addView(bigStick,FrameLayout.LayoutParams(t.dp(controlLayout.stickSize),t.dp(controlLayout.stickSize),Gravity.LEFT or Gravity.BOTTOM).apply{
            leftMargin=t.dp(controlLayout.stickLeft);bottomMargin=t.dp(controlLayout.edge)
        })
        hudRoot.addView(thrustSlider,FrameLayout.LayoutParams(t.dp(controlLayout.throttleWidth),t.dp(controlLayout.throttleHeight),Gravity.RIGHT or Gravity.BOTTOM).apply{
            rightMargin=t.dp(controlLayout.edge);bottomMargin=t.dp(controlLayout.edge)
        })
        // Two independent drive switches above the existing speed/attitude
        // instrument, not inside the compact weapons tray or throttle.
        val drives=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
        val driveText=if(controlLayout.instrumentWidth<92)8f else 9f
        manualCruiseButton=hudButton("КРУИЗ","",green){
            val error=s.toggleManualCruise()
            if(error!=null)Toast.makeText(t.c,error,Toast.LENGTH_SHORT).show()
            else {thrustSlider.cancelInput();thrustSlider.setCommand(s.motion.thrust);changed()}
        }.apply{
            textSize=driveText;maxLines=1;setTextColor(t.white)
            contentDescription="Ручной круиз ×8"
        }
        val jump=hudButton("ПРЫЖОК","",violet){releaseCameraControls();open("Карта")}.apply{
            textSize=driveText;maxLines=1;setTextColor(t.white)
            contentDescription="Сверхсветовой двигатель · выбрать соседнюю систему"
        }
        val driveHeight=t.dp(if(shortScreen)31 else 35)
        drives.addView(manualCruiseButton,LinearLayout.LayoutParams(0,driveHeight,1f).apply{rightMargin=t.dp(2)})
        drives.addView(jump,LinearLayout.LayoutParams(0,driveHeight,1f))
        hudRoot.addView(drives,FrameLayout.LayoutParams(t.dp(controlLayout.instrumentWidth),-2,Gravity.RIGHT or Gravity.BOTTOM).apply{
            rightMargin=t.dp(5+controlLayout.throttleWidth+controlLayout.instrumentRightGap)
            bottomMargin=t.dp(5+controlLayout.instrumentHeight+4)
        })
        val compassWidth=(t.c.resources.configuration.screenWidthDp*.45f).toInt()
        val screenWidth=t.c.resources.configuration.screenWidthDp
        val navWidth=(screenWidth*.25f).toInt().coerceIn(162,235)
        val railWidth=t.dp(27)
        val panelTop=t.dp(18+compactHeight+8)
        hudRoot.addView(navigationPanel,FrameLayout.LayoutParams(t.dp(navWidth),-2,Gravity.TOP or Gravity.LEFT).apply{leftMargin=railWidth+t.dp(2);topMargin=panelTop})
        celestialCard=t.column().apply{background=glassPanel();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(4));isClickable=true;visibility=View.GONE}
        val celestialHeader=t.row()
        celestialTitle=t.text("",12f,t.orange,true).apply{maxLines=2}
        celestialHeader.addView(celestialTitle,LinearLayout.LayoutParams(0,-2,1f))
        celestialHeader.addView(t.button("×"){clearCelestialSelection()},LinearLayout.LayoutParams(t.dp(27),t.dp(25)))
        celestialCard.addView(celestialHeader)
        celestialInfo=t.text("",10f,t.white).apply{maxLines=3}
        celestialCard.addView(celestialInfo)
        val celestialActions=t.row()
        celestialFly=t.button("ЛЕТЕТЬ"){
            val body=currentBody()
            if(body!=null){
                releaseCameraControls()
                if(s.planetRoute.active&&s.planetRoute.target==body){s.cancelAutopilot();changed()}
                else if(s.startPlanetRoute(body))changed()
                else Toast.makeText(t.c,"Маршрут недоступен",Toast.LENGTH_SHORT).show()
                refreshCelestialCard()
            }
        }.apply{textSize=10f}
        celestialSave=t.button("☆"){selectedBodyId?.let{if(s.toggleBookmark(RouteBookmark.body(it,s.sector)))changed()};refreshCelestialCard()}.apply{textSize=17f}
        celestialActions.addView(celestialFly,LinearLayout.LayoutParams(0,t.dp(30),1f))
        celestialActions.addView(celestialSave,LinearLayout.LayoutParams(t.dp(34),t.dp(30)))
        celestialCard.addView(celestialActions)
        celestialResearch=t.goldButton("ИССЛЕДОВАТЬ"){
            val site=currentBody()?.let{s.researchSite(it)}
            if(site!=null){
                if(site.kind==ResearchKind.WORMHOLE&&s.research.complete(site)){
                    if(s.startWormhole(site)){releaseCameraControls();clearCelestialSelection();changed()}
                }else if(s.study(site)){changed();if(s.research.complete(site))Toast.makeText(t.c,"Получен "+site.kind.artifact+" · кристаллы "+s.homeCampaign.progress+"/"+HomeCampaign.REQUIRED,Toast.LENGTH_SHORT).show()}
            }
            refreshCelestialCard()
        }.apply{visibility=View.GONE;textSize=10f}
        celestialCard.addView(celestialResearch,LinearLayout.LayoutParams(-1,t.dp(30)))
        // A passive, frameless radar overlay; it never intercepts flight gestures.
        val radarAvailable=screenHeight-(18+compactHeight+8)-controlLayout.drawerReserve-12
        val radarHeight=radarAvailable.coerceIn(68,168)
        val radarWidth=(screenWidth*.205f).toInt().coerceIn(108,190)
        miniRadar=FlightMiniRadar(t,s)
        hudRoot.addView(miniRadar,FrameLayout.LayoutParams(t.dp(radarWidth),t.dp(radarHeight),Gravity.TOP or Gravity.RIGHT).apply{
            topMargin=panelTop;rightMargin=railWidth+t.dp(3)
        })
        hudRoot.addView(celestialCard,FrameLayout.LayoutParams(t.dp((screenWidth*.24f).toInt().coerceIn(145,220)),-2,Gravity.TOP or Gravity.RIGHT).apply{rightMargin=railWidth+t.dp(2);topMargin=panelTop})
        hudRoot.addView(scannerPanel,FrameLayout.LayoutParams(t.dp((screenWidth*.40f).toInt().coerceIn(238,400)),-2,Gravity.TOP or Gravity.RIGHT).apply{
            rightMargin=maxOf(railWidth+t.dp(2),t.dp(controlLayout.throttleWidth+controlLayout.edge+4))
            topMargin=panelTop
        })
        hudRoot.addView(tabs,FrameLayout.LayoutParams(railWidth,-2,Gravity.TOP or Gravity.LEFT).apply{topMargin=panelTop})
        hudRoot.addView(scannerTab,FrameLayout.LayoutParams(railWidth,t.dp((tabHeight*1.8f).toInt()),Gravity.TOP or Gravity.RIGHT).apply{topMargin=panelTop})
        hudRoot.addView(compass,FrameLayout.LayoutParams(t.dp(compassWidth),t.dp(30),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{topMargin=t.dp(18+compactHeight+4+25)})
        val reticle=FlightReticle(t)
        hudRoot.addView(reticle,FrameLayout.LayoutParams(t.dp(38),t.dp(38),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{topMargin=t.dp((t.c.resources.configuration.screenHeightDp*.285f).toInt())})
        reticle.isClickable=false
        glass.externalReticle=reticle
        dangerLabel=t.text("",if(shortScreen)11f else 13f,0xffff777b.toInt(),true).apply{
            gravity=Gravity.CENTER;maxLines=2;isClickable=false
            background=t.activePanel(0xf52b1016.toInt(),0xfff54b58.toInt())
            setPadding(t.dp(9),t.dp(3),t.dp(9),t.dp(3));visibility=View.GONE
        }
        hudRoot.addView(dangerLabel,FrameLayout.LayoutParams(-2,t.dp(38),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{
            topMargin=t.dp((t.c.resources.configuration.screenHeightDp*.285f).toInt())
        })
        miningStrip=t.row().apply{background=glassPanel();setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2));visibility=View.GONE}
        repeat(MiningFleet.COUNT){i->
            val cell=t.column().apply{background=FlightChrome(0xff08141e.toInt(),0xff3c6670.toInt(),t.dp(4).toFloat(),false);setPadding(t.dp(2),0,t.dp(2),0)}
            val label=t.text("D-0"+(i+1),8f,t.white,true).apply{maxLines=1}
            val bar=HudMeter(t,t.cyan,100)
            droneLabels.add(label);droneBars.add(bar)
            cell.addView(label);cell.addView(bar,LinearLayout.LayoutParams(-1,t.dp(3)))
            miningStrip.addView(cell,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        }
        hudRoot.addView(miningStrip,FrameLayout.LayoutParams(t.dp(controlLayout.miningWidth),t.dp(23),Gravity.BOTTOM or Gravity.LEFT).apply{
            leftMargin=t.dp(controlLayout.miningLeft);bottomMargin=t.dp(controlHeight+24)
        })
        // Non-modal centred invitation: the pilot may keep steering
        // outside this compact panel, accept or refuse with one tap.
        dockingPrompt=t.column().apply{
            background=glassPanel();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(5))
            gravity=Gravity.CENTER_HORIZONTAL;visibility=View.GONE
        }
        dockingPromptTitle=t.text("",if(shortScreen)10f else 12f,t.orange,true).apply{
            gravity=Gravity.CENTER;maxLines=1
        }
        dockingPrompt.addView(dockingPromptTitle,LinearLayout.LayoutParams(-1,-2))
        val dockingActions=t.row()
        val accept=t.goldButton("АВТОСТЫКОВКА"){
            val station=offeredStation
            if(s.canRedock){if(s.requestRedock()){releaseCameraControls();changed()}}
            else if(station!=null){
                val error=s.requestDock(station)
                if(error==null){releaseCameraControls();changed()}
                else Toast.makeText(t.c,error,Toast.LENGTH_SHORT).show()
            }
            refreshDockingPrompt()
        }.apply{contentDescription="Подтвердить автоматическую стыковку XL"}
        val decline=t.button("ОТКАЗАТЬСЯ"){
            if(s.canRedock){s.docking.resume();changed()}else offeredStation?.let{s.declineDockOffer(it)}
            refreshDockingPrompt()
        }.apply{contentDescription="Отказаться от стыковки и продолжить ручной полёт"}
        dockingAccept=accept;dockingDecline=decline
        dockingActions.addView(accept,LinearLayout.LayoutParams(0,t.dp(if(shortScreen)34 else 40),1f).apply{rightMargin=t.dp(3)})
        dockingActions.addView(decline,LinearLayout.LayoutParams(0,t.dp(if(shortScreen)34 else 40),1f))
        dockingPrompt.addView(dockingActions,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
        hudRoot.addView(dockingPrompt,FrameLayout.LayoutParams(t.dp(minOf(330,(screenWidth*.46f).toInt()).coerceAtLeast(240)),-2,Gravity.CENTER))
        refresh()
        TutorialCoach.attach(hudRoot,t,s,"Полёт"){
            // Stay below the compass, or below a visible combat reticle/
            // danger notification. Nothing in the flight layout is resized.
            maxOf(
                t.dp(18+compactHeight+4+25+30),
                compass.bottom,
                if(reticle.visibility==View.VISIBLE)reticle.bottom else 0,
                if(dangerLabel.visibility==View.VISIBLE)dangerLabel.bottom else 0
            )+t.dp(5)
        }
        return hudRoot
    }
    private fun placeCompass(){
        if(!::viewFrame.isInitialized)return
        val lp=compass.layoutParams as FrameLayout.LayoutParams
        // Place navigation scale at the lower window edge in cockpit,
        // retaining the top strip outside. Do not block the touch region.
        compass.visibility=if(s.external)View.VISIBLE else View.GONE
        val top=t.dp(18+compactHeight+4+25)
        if(lp.topMargin!=top){lp.topMargin=top;compass.layoutParams=lp}
    }
    private fun rebuildActions(){
        actions.removeAllViews()
        s.motion.releaseSteering()
        abilityButtons.clear()
        cardLabels.clear()
        while(battleControls.childCount>1)battleControls.removeViewAt(1)
        battleToggle=null;previousAutoState=null;fire=null;missileSelect=null;missileLaunch=null;actionStatus=null
        missileDots.clear();previousMissileStates=emptyList()
        run{
            val bottomRow=t.row().apply{gravity=Gravity.BOTTOM}
            val row=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
            fun control(label:String,glyph:String,color:Int,weight:Float,description:String=label,action:()->Unit){
                val button=combatIcon(hudButton(label,"",color,action),glyph.ifEmpty{"stop"}).apply{contentDescription=description;if(label=="СТОП")tutorial("stop")}
                row.addView(button,LinearLayout.LayoutParams(0,t.dp(controlHeight),weight).apply{setMargins(t.dp(2),0,t.dp(2),0)})
            }
            // Width-only reserves align the combat bar with the enlarged corner controls.
            bottomRow.addView(View(t.c),LinearLayout.LayoutParams(t.dp(controlLayout.leftReserve),1))
            control("СТОП","",orange,.85f){s.stopFlight();bigStick.cancelInput();thrustSlider.cancelInput();thrustSlider.setCommand(0);changed()}
            run{
                battleToggle=combatIcon(hudButton("АВТООГОНЬ","",green){
                    // Toggle immediately; a full HUD rebuild and world autosave
                    // on every tap can stall controls in a busy encounter.
                    s.combat.automatic=!s.combat.automatic
                    refreshAutoFireControl()
                },"play",green)
                battleToggle?.tutorial("auto-fire")
                row.addView(battleToggle,LinearLayout.LayoutParams(0,t.dp(controlHeight),1.05f))
                fire=combatIcon(hudButton("ОГОНЬ ▾","",0xffff7885.toInt()){},"crosshair")
                fire!!.setOnClickListener{showTurretPopup(fire!!)}
                fire!!.setOnLongClickListener{if(s.combat.action(s,0))changed() else android.widget.Toast.makeText(t.c,"Нет готового выстрела · проверьте дальность, назначения и наведение турелей",android.widget.Toast.LENGTH_SHORT).show();true}
                row.addView(fire,LinearLayout.LayoutParams(0,t.dp(controlHeight),.82f))
                missileSelect=combatIcon(hudButton("ТИП ▾","",t.cyan){},"rocket")
                missileSelect!!.setOnClickListener{
                    val items=MissileType.values().map{type->NeonPopup.Entry((if(type==s.selectedMissile)"● " else "")+type.label+" · "+s.missileTotal(type),"battle",s.missileTotal(type)>0){s.selectMissile(type);changed()}}.toMutableList()
                    items.add(NeonPopup.Entry(if(s.missileSalvo)"Залп до 4" else "Одиночный","gear"){s.missileSalvo=!s.missileSalvo;changed()})
                    items.add(NeonPopup.Entry(if(s.autoMissiles)"Автозапуск: ВКЛ" else "Автозапуск: ВЫКЛ","gear"){s.autoMissiles=!s.autoMissiles;changed()})
                    NeonPopup.show(t,missileSelect!!,"БОЕКОМПЛЕКТ",items,2)
                }
                row.addView(missileSelect,LinearLayout.LayoutParams(0,t.dp(controlHeight),.86f))
                missileLaunch=combatIcon(hudButton("ПУСК","",orange){s.combat.action(s,1);changed()},"salvo")
                val dots=t.row().apply{gravity=Gravity.CENTER}
                for(i in 0..7){
                    val dot=View(t.c)
                    dots.addView(dot,LinearLayout.LayoutParams(0,t.dp(5),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
                    missileDots.add(dot)
                }
                row.addView(missileLaunch,LinearLayout.LayoutParams(0,t.dp(controlHeight),.91f))
                actionStatus=null
                pendingDots=dots
                val abilities=combatIcon(hudButton("СИСТЕМЫ","",t.cyan){},"gear")
                abilities.setOnClickListener{showSystemsPopup(abilities)}
                row.addView(abilities,LinearLayout.LayoutParams(0,t.dp(controlHeight),.84f))
                retreatButton=combatIcon(hudButton("ОТХОД","",orange){if(s.canRetreat){releaseCameraControls();s.retreat();changed()}},"return")
                row.addView(retreatButton,LinearLayout.LayoutParams(0,t.dp(controlHeight),.8f))
            }
            val combat=t.column().apply{background=glassPanel();setPadding(t.dp(4),t.dp(2),t.dp(4),t.dp(3));gravity=Gravity.CENTER_HORIZONTAL}
            pendingDots?.let{combat.addView(it,LinearLayout.LayoutParams(t.dp(70),t.dp(5)).apply{bottomMargin=t.dp(1)})}
            // Equal cells and common baseline, separate from the sticks.
            for(i in 0 until row.childCount){val v=row.getChildAt(i);v.layoutParams=LinearLayout.LayoutParams(0,t.dp(controlHeight),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)}}
            combat.addView(row,LinearLayout.LayoutParams(-1,-2))
            val combatFrame=FrameLayout(t.c)
            val trayWidth=if(controlLayout.combatWidth==controlLayout.combatRegionWidth)-1 else t.dp(controlLayout.combatWidth)
            combatFrame.addView(combat,FrameLayout.LayoutParams(trayWidth,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
            bottomRow.addView(combatFrame,LinearLayout.LayoutParams(0,-2,1f))
            // Real speed/attitude stay immediately left of the taller throttle.
            bottomRow.addView(readout,LinearLayout.LayoutParams(t.dp(controlLayout.instrumentWidth),t.dp(controlLayout.instrumentHeight)).apply{
                leftMargin=t.dp(controlLayout.instrumentLeftGap);rightMargin=t.dp(controlLayout.instrumentRightGap)
            })
            bottomRow.addView(View(t.c),LinearLayout.LayoutParams(t.dp(controlLayout.throttleWidth),1))
            actions.addView(bottomRow)
        }
        controlsBuilt=true
    }
    private fun refreshMissileDots(){
        if(missileDots.size!=8)return
        val states=s.combat.missiles.states(s)
        if(states==previousMissileStates)return
        previousMissileStates=states
        states.forEachIndexed{i,state->
            val color=when(state){
                MissileBay.CellState.READY->0xff4de7aa.toInt()
                MissileBay.CellState.RELOADING->0xffffce57.toInt()
                MissileBay.CellState.EMPTY->0xffff626e.toInt()
            }
            missileDots[i].background=android.graphics.drawable.GradientDrawable().apply{
                shape=android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius=t.dp(3).toFloat();setColor(color)
            }
            missileDots[i].contentDescription="Шахта "+(i+1)+": "+when(state){
                MissileBay.CellState.READY->"заряжена"
                MissileBay.CellState.RELOADING->"перезарядка"
                MissileBay.CellState.EMPTY->"пуста"
            }
        }
    }
    private fun miningPopup(title:String,build:(android.app.Dialog,LinearLayout,LinearLayout)->Unit){
        val dialog=android.app.Dialog(t.c)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val root=t.column().apply{background=t.panel(0xff090f16.toInt(),t.orange);setPadding(t.dp(12),t.dp(8),t.dp(12),t.dp(8))}
        root.addView(t.text(title.uppercase(),14f,t.orange,true))
        val content=t.column()
        val scroll=android.widget.ScrollView(t.c).apply{addView(content);isFillViewport=false}
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        root.addView(footer,LinearLayout.LayoutParams(-1,t.dp(32)))
        build(dialog,content,footer)
        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        dialog.show()
        val dm=t.c.resources.displayMetrics
        dialog.window?.setLayout(minOf(t.dp(420),(dm.widthPixels*.76f).toInt()),minOf(t.dp(290),(dm.heightPixels*.86f).toInt()))
        dialog.window?.decorView?.systemUiVisibility=5894
    }
    private fun chooseMiningMode(){
        miningPopup("Режим добычи"){dialog,content,footer->
            MiningFleet.Mode.values().forEach{mode->
                val description=when(mode){
                    MiningFleet.Mode.ALL->"Смешанная добыча всех ресурсов"
                    MiningFleet.Mode.SELECTED->"Ручной выбор состава груза"
                    MiningFleet.Mode.AUTO->"По потребностям производства"
                }
                val row=t.column().apply{
                    background=if(s.mining.mode==mode)t.activePanel() else t.panel()
                    setPadding(t.dp(8),t.dp(4),t.dp(8),t.dp(4))
                    isClickable=true
                    setOnClickListener{
                        dialog.dismiss()
                        if(mode==MiningFleet.Mode.SELECTED)chooseMiningResources()
                        else{s.mining.mode=mode;changed();refreshMiningControls()}
                    }
                }
                row.addView(t.text((if(s.mining.mode==mode)"●  " else "○  ")+mode.label,12f,t.orange,true))
                row.addView(t.text(description,10f,t.muted))
                content.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(3)})
            }
            footer.addView(t.button("ЗАКРЫТЬ"){dialog.dismiss()},LinearLayout.LayoutParams(-1,-1))
        }
    }
    private fun chooseMiningResources(){
        val deposit=s.navigationContact?:return
        val ores=CargoItem.values().take(6).filter{deposit.remaining[it.ordinal]>0}
        if(ores.isEmpty())return
        val checked=ores.filter{it in s.mining.selected}.toMutableSet()
        miningPopup("Ресурсы · M-"+deposit.id){dialog,content,footer->
            val apply=t.button("ПРИМЕНИТЬ"){
                if(checked.isNotEmpty()){
                    s.mining.selected.clear();s.mining.selected.addAll(checked)
                    s.mining.mode=MiningFleet.Mode.SELECTED
                    dialog.dismiss();changed();refreshMiningControls()
                }
            }.apply{isEnabled=checked.isNotEmpty()}
            ores.forEach{ore->
                val row=t.row().apply{setPadding(t.dp(6),0,t.dp(6),0)}
                val mark=t.text("",14f,t.orange,true)
                fun refresh(){mark.text=if(ore in checked)"✓" else "□";row.background=if(ore in checked)t.activePanel() else t.panel();apply.isEnabled=checked.isNotEmpty()}
                row.addView(mark,LinearLayout.LayoutParams(t.dp(24),-2))
                row.addView(MaterialGlyph(t,ore),LinearLayout.LayoutParams(t.dp(26),t.dp(26)).apply{rightMargin=t.dp(6)})
                row.addView(t.text(ore.label,11f,t.white),LinearLayout.LayoutParams(0,-2,1f))
                row.addView(t.text(deposit.remaining[ore.ordinal].toString()+" т",11f,t.gold,true))
                row.setOnClickListener{if(!checked.add(ore))checked.remove(ore);refresh()}
                refresh()
                content.addView(row,LinearLayout.LayoutParams(-1,t.dp(30)).apply{topMargin=t.dp(2)})
            }
            footer.addView(t.button("ОТМЕНА"){dialog.dismiss()},LinearLayout.LayoutParams(0,-1,1f))
            footer.addView(apply,LinearLayout.LayoutParams(0,-1,1f))
        }
    }
    private fun refreshTargetOres(){
        val deposit=if(s.battle)null else s.navigationContact
        val hasOre=deposit!=null&&deposit.remaining.any{it>0}&&s.survey.resolution(s.sector)>0
        targetOreGrid.visibility=if(hasOre)View.VISIBLE else View.GONE
        val abbreviations=listOf("Fe","Ni","Co","Cu","Si","Aq")
        targetOreCells.forEachIndexed{i,(cell,label)->
            val n=deposit?.remaining?.getOrNull(i)?:0
            cell.visibility=if(hasOre&&n>0)View.VISIBLE else View.GONE
            if(hasOre&&n>0){
                val value=abbreviations[i]+" "+s.survey.quantityText(s.sector,deposit!!.id,n)+" т"
                if(label.text.toString()!=value)label.text=value
                cell.contentDescription=CargoItem.values()[i].label+" · "+value
            }
        }
        for(i in 0 until targetOreGrid.childCount){
            val row=targetOreGrid.getChildAt(i) as LinearLayout
            row.visibility=if((0 until row.childCount).any{row.getChildAt(it).visibility==View.VISIBLE})View.VISIBLE else View.GONE
        }
    }
    private fun refreshMiniRadar(){
        if(!::miniRadar.isInitialized)return
        val show=!scannerOpen&&(!::celestialCard.isInitialized||celestialCard.visibility!=View.VISIBLE)
        miniRadar.visibility=if(show)View.VISIBLE else View.GONE
        if(show)miniRadar.refresh()
    }
    private fun refreshMiningControls(){
        if(!::miningButton.isInitialized)return
        val visible=(navigationTab==0||navigationTab==2)&&!s.battle&&(s.navigationContact!=null||s.mining.active)
        miningButton.visibility=if(visible)View.VISIBLE else View.GONE
        miningModeButton.visibility=miningButton.visibility
        miningModeButton.text=s.mining.mode.label
        miningStatus.visibility=if(visible)View.VISIBLE else View.GONE
        val label=if(s.mining.active)"ОТОЗВАТЬ" else "ДОБЫВАТЬ"
        if(miningButton.text.toString()!=label)miningButton.text=label
        miningButton.isEnabled=s.mining.active||s.canLaunchDrones
        if(miningButton.isSelected!=miningButton.isEnabled){
            miningButton.isSelected=miningButton.isEnabled
            miningButton.background=controlPanel(if(miningButton.isEnabled)green else 0xff45606d.toInt(),miningButton.isEnabled)
            miningButton.setTextColor(if(miningButton.isEnabled)green else t.muted)
        }
        val info=if(s.mining.active)s.mining.status else if(s.canLaunchDrones)s.mining.integrity.available.toString()+" дронов · готовы к отправке" else (s.droneLaunchBlock(CargoItem.MINING_DRONE)?:"Вылет недоступен")
        miningStatus.setTextColor(if(s.canLaunchDrones||s.mining.active)green else t.muted)
        if(miningStatus.text.toString()!=info)miningStatus.text=info
    }
    fun refreshFlight(){
        navigationTabs.getOrNull(1)?.unread=s.storyCampaign.unread||s.dynamicContracts.hasUnread()
        refreshMissileDots()
        if(::manualCruiseButton.isInitialized){
            val active=s.manualCruise
            if(manualCruiseButton.isSelected!=active){
                manualCruiseButton.isSelected=active
                manualCruiseButton.background=controlPanel(if(active)green else 0xff56707d.toInt(),active)
                manualCruiseButton.setTextColor(if(active)green else t.white)
                manualCruiseButton.contentDescription=if(active)"Отключить ручной круиз" else "Включить ручной круиз ×8"
            }
            manualCruiseButton.isEnabled=active||s.canStartManualCruise
        }
        if(::dangerLabel.isInitialized){
            val danger=s.planetaryDanger
            val comet=s.cometDanger
            val collision=s.approachWarning?.takeIf{it.startsWith("СТОЛКНОВЕНИЕ")||it.startsWith("ТОРМОЖЕНИЕ")}
            val gravity=s.blackHoleField
            val ion=s.ionField
            val solar=s.solarStormAlert
            val defense=s.relicVisual?.defense
            val show=defense!=null||s.wormhole.active||s.relicDecoder.active||danger!=null||comet!=null||collision!=null||gravity!=null||ion!=null||solar!=null
            dangerLabel.visibility=if(show)View.VISIBLE else View.GONE
            dangerLabel.setTextColor(if(s.relicDecoder.active&&danger==null&&collision==null&&!s.wormhole.active)0xff43ed80.toInt() else 0xffff777b.toInt())
            glass.externalReticle?.visibility=if(!show&&s.battle&&s.external)View.VISIBLE else View.GONE
            if(s.wormhole.active){
                val msg=s.wormhole.status+"\n"+(s.wormhole.destination?.let{GalaxyCatalog.systems[it.systemId].name}?:"")
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(collision!=null&&(!s.cometStopped||!collision.contains("Комета"))){
                if(dangerLabel.text.toString()!=collision)dangerLabel.text=collision
            }else if(comet!=null){
                val msg=(if(s.cometOverride)"АСТРА · ОПАСНАЯ ЗОНА · ЗАЩИТА СНЯТА" else if(s.cometStopped)"АСТРА · ЗАЩИТНАЯ ОСТАНОВКА" else "АСТРА · ОПАСНОЕ СБЛИЖЕНИЕ")+"\n"+comet.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",comet.distance/1000.0)+(if(s.cometStopped)" · Повторная тяга опасна" else "")
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(danger!=null){
                val msg="ОПАСНОСТЬ · "+danger.body.name+"\nДо поверхности "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",danger.distance/1000.0)
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(s.relicDecoder.active){
                val msg=s.relicDecoder.phase+" · "+s.relicDecoder.percent+"%\nСохраняйте положение · СТОП: отмена"
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(defense!=null){
                val msg=(if(defense.attacking)"РЕЛИКВИЯ · ЛАЗЕРНАЯ ЗАЩИТА" else "РЕЛИКВИЯ · ОХЛАЖДЕНИЕ")+"\nПовтор исследования через "+kotlin.math.ceil(defense.remaining).toInt()+" с"
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(gravity!=null){
                val msg="ГРАВИТАЦИОННОЕ ПОЛЕ · "+(gravity.strength*100).toInt()+"%\nКруиз недоступен · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",gravity.distance/1000.0)
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(ion!=null){
                val headline=if(s.ionDischargeActive)"ИОННЫЙ РАЗРЯД" else "ИОННОЕ ПОЛЕ"
                val stress=if(ion.shieldStress>0f)" · щиты под нагрузкой" else " · помехи энергии"
                val msg=headline+" · "+(ion.strength*100).toInt()+"%"+stress+"\nКруиз недоступен · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",ion.distance/1000.0)
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }else if(solar!=null){
                val msg=if(solar.passing)"РАДИАЦИОННАЯ ВОЛНА · "+solar.star+"\n"+(if(s.shield>0)"ЩИТЫ ПОД НАГРУЗКОЙ" else "ЩИТЫ РАЗРЯЖЕНЫ")+" · "+(solar.intensity*100).toInt()+"%"
                    else "СОЛНЕЧНАЯ ВСПЫШКА · "+solar.star+"\nФронт через "+kotlin.math.ceil(solar.seconds).toInt()+" с"
                if(dangerLabel.text.toString()!=msg)dangerLabel.text=msg
            }
        }
        val q=s.pose
        if(::targetLocation.isInitialized){
            val location="Система "+s.sector+" · Координаты "+if(targetCoordinatesOpen)"▲" else "▾"
            if(targetLocation.text.toString()!=location)targetLocation.text=location
            targetLocation.contentDescription="Система "+s.sector+" · Координаты "+if(targetCoordinatesOpen)"скрыть" else "показать"
            if(targetCoordinatesOpen){
                val value="X "+q.x.toLong()+" м · Y "+q.y.toLong()+" м\nZ "+q.z.toLong()+" м"
                if(flight.text.toString()!=value)flight.text=value
            }
        }
        refreshMiniRadar()
        if(::readout.isInitialized)readout.update(s.speed,q.pitch,q.roll)
        if(compass.heading!=s.heading)compass.heading=s.heading
        val thrust=s.motion.thrust
        if(::thrustSlider.isInitialized)thrustSlider.setCommand(thrust)
    }
    private fun refreshDockingPrompt(){
        if(!::dockingPrompt.isInitialized)return
        if(s.canRedock){
            offeredStation=null
            dockingPromptTitle.text="Отстыковка на паузе · "+s.docking.stationName
            dockingAccept.text="СТЫКОВАТЬСЯ СНОВА";dockingDecline.text="ПРОДОЛЖИТЬ ВЫЛЕТ"
            dockingAccept.contentDescription="Вернуться в тот же док";dockingDecline.contentDescription="Продолжить отстыковку"
            dockingPrompt.visibility=View.VISIBLE;return
        }
        dockingAccept.text="АВТОСТЫКОВКА";dockingDecline.text="ОТКАЗАТЬСЯ"
        dockingAccept.contentDescription="Подтвердить автоматическую стыковку XL";dockingDecline.contentDescription="Отказаться от стыковки"
        val offer=s.dockingOffer()
        offeredStation=offer?.station
        if(offer==null){dockingPrompt.visibility=View.GONE;return}
        val label=s.currentSystem.stations[offer.station].name+" · "+offer.port.label+" XL"
        if(dockingPromptTitle.text.toString()!=label)dockingPromptTitle.text=label
        dockingPrompt.visibility=View.VISIBLE
    }
    private fun refreshAutoFireControl(){
        val button=battleToggle?:return
        val active=s.combat.automatic
        button.isEnabled=s.hp>0&&!s.wormhole.active&&!s.docking.locked
        if(previousAutoState!=active){
            previousAutoState=active
            button.text=if(active)"АВТООГОНЬ ✓" else "АВТООГОНЬ"
            button.contentDescription=if(active)"Отключить автоматический огонь" else "Включить автоматический огонь"
            button.background=if(active)controlPanel(green,true) else controlPanel(0xff56707d.toInt())
            button.setTextColor(if(active)green else t.white)
        }
    }
    fun refresh(){
        refreshDockingPrompt()
        meters[1].bar.maximum=s.maxArmor
        meters[2].bar.maximum=s.maxShield
        meters[3].bar.maximum=s.maxEnergy
        val values=listOf("Корпус" to s.hp,"Броня" to s.armor,"Щит" to s.shield,"Энергия" to s.energy)
        values.forEachIndexed{i,(name,v)->if(meters[i].value.text.toString()!=v.toString())meters[i].value.text=v.toString();meters[i].bar.value=v;meters[i].bar.contentDescription="$name: $v"}
        meters[2].bar.contentDescription="Щит: "+s.shield+" / "+s.maxShield+", "+(if(s.recovery.shieldDelayRemaining>0f)"ожидание "+kotlin.math.ceil(s.recovery.shieldDelayRemaining).toInt()+" с" else if(s.shield<s.maxShield)"восстановление" else "полный заряд")
        val rating=s.combatRating
        threatGroups=s.observedThreatGroups(rating)
        val alert=ThreatAnalyzer.combinedHostiles(rating,threatGroups)
        wallet.text="М7 ур. "+rating.level+"  │  КР "+s.credits+"  │  Трюм "+CargoHold.massText(s.cargoHold.massKg)
        // Identical viewport geometry in free flight and combat.
        refreshFlight()
        refreshNavigationTab()
        refreshScanner()
        refreshCelestialCard()
        refreshMiningControls()
        if(::miningStrip.isInitialized){
            miningStrip.visibility=if(s.mining.active&&!s.battle)View.VISIBLE else View.GONE
            if(s.mining.active)s.mining.statuses().forEach{d->
                val phase=when(d.phase){MiningFleet.Phase.DOCKED->"АНГАР";MiningFleet.Phase.OUTBOUND->"ВЫЛЕТ";MiningFleet.Phase.DRILL->"БУР";MiningFleet.Phase.RETURN->"ВОЗВРАТ"}
                val label="D-0"+(d.id+1)+" "+phase+" "+d.progress+"%"
                if(droneLabels[d.id].text.toString()!=label)droneLabels[d.id].text=label
                droneBars[d.id].value=d.progress
            }
        }
        val nextMode=if(s.external)1 else 0
        if(viewMode!=nextMode){viewMode=nextMode;previousEdges=emptySet();resetLook();releaseCameraControls()}
        glass.battle=s.battle
        glass.cockpit=!s.external
        if(::dangerLabel.isInitialized&&dangerLabel.visibility==View.VISIBLE)glass.externalReticle?.visibility=View.GONE
        placeCompass()
        val target=if(s.battle)s.targeting.selected else null
        val waypoint=if(!s.battle)s.navigationContact else null
        val bearing=if(waypoint!=null)s.navigationBearing() else null
        val celestial=if(!s.battle)s.planetRoute.target else null
        val targetText=if(!s.battle&&s.shipApproach.targetId!=null)shipRouteText() else if(celestial!=null)celestial.name+"\n"+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",AltairSystem.navigationDistance(celestial,s.pose)/1000.0)+"\n"+s.planetRoute.status else if(waypoint!=null&&bearing!=null){
            val turn=if(kotlin.math.abs(bearing.yaw)<3f)"↑" else if(bearing.yaw>0f)"→" else "←"
            val vertical=if(bearing.pitch>3f)" ↑" else if(bearing.pitch < -3f)" ↓" else ""
            "Астероид "+waypoint.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",bearing.distance/1000.0)+"\n"+turn+" "+kotlin.math.abs(bearing.yaw).toInt()+"°"+vertical+" "+kotlin.math.abs(bearing.pitch).toInt()+"°"+(if(waypoint.depleted)" · ИСТОЩЁН" else if(waypoint.readyForDrones(s.pose))" · ЗОНА ДОБЫЧИ" else "")
        }else if(target==null)"Цель не выбрана" else target.name+"\n"+(if(s.targeting.manualId!=null)"РУЧНОЙ" else "АВТО")+" • "+target.hp+"\n"+(s.targeting.distance(target).toInt())+" м"+(target.combatRating?.let{" · Ур. "+it.level}?:"")
        val navText=if(s.docking.locked)s.docking.stationName+"\n"+s.docking.port?.label+" · "+s.docking.status else if(!s.battle&&s.approachWarning!=null)targetText+"\n"+s.approachWarning else if(!s.battle&&s.shipApproach.targetId==null&&celestial==null&&waypoint!=null&&s.autopilot.status!="ВЫКЛ")targetText+"\n"+s.autopilot.status else targetText
        if(targetLabel.text.toString()!=navText)targetLabel.text=navText
        targetLabel.setTextColor(if(s.battle)0xffff777b.toInt() else if(s.approachWarning!=null)t.gold else t.orange)
        targetLabel.visibility=View.VISIBLE
        clearOreTarget.visibility=if(!s.battle&&s.navigationContact!=null)View.VISIBLE else View.GONE
        targetBar.visibility=if(s.battle&&target!=null)View.VISIBLE else View.GONE
        targetBar.max=target?.maxHp?:16500;targetBar.progress=target?.hp?:0
        autoTarget.visibility=View.VISIBLE
        if(s.battle){
            val label=if(s.targeting.manualId==null)"АВТОЦЕЛЬ ✓" else "АВТОЦЕЛЬ"
            if(autoTarget.text.toString()!=label){autoTarget.text=label;autoTarget.background=controlPanel(0xff56707d.toInt());autoTarget.setTextColor(t.white)}
            autoTarget.isEnabled=s.targeting.manualId!=null
            autoTarget.contentDescription="Автоматический выбор боевой цели"
        }else autoButton(autoTarget,"ЛЕТЕТЬ К ЦЕЛИ")
        hailButton.visibility=if(s.trafficContacts.any{it.id==glass.inspectedId&&s.canHail(it)})View.VISIBLE else View.GONE
        val airTarget=fighterTargetId()
        fighterAttackButton.visibility=if(airTarget!=null&&FighterWing.Kind.values().any{s.canCommandFighterAttack(it,airTarget)})View.VISIBLE else View.GONE
        pirateButton.visibility=if(s.pirateDemand)View.VISIBLE else View.GONE
        val debrisCount=s.visibleDebris().size
        salvageButton.visibility=if(debrisCount>0)View.VISIBLE else View.GONE
        salvageButton.text="ГРУЗ В КОСМОСЕ · "+debrisCount
        val wreckCount=s.visibleWrecks().size
        wreckButton.visibility=if(!s.battle&&wreckCount>0)View.VISIBLE else View.GONE
        wreckButton.text="ОБЛОМКИ · "+wreckCount
        refreshTargetOres()
        bigStick.visibility=View.VISIBLE
        bigStick.isEnabled=!s.wormhole.active&&!s.docking.locked;thrustSlider.isEnabled=!s.wormhole.active&&!s.docking.locked
        if(s.navigationContact==null)updateResourceMark(null)
        if(!s.battle)updateTargetMarks(marks.filter{it.nonHostile||s.hostileToPlayer(it.id)})
        else glass.selectedId=target?.id
        camera.text=if(s.external)"КАМЕРА ▾" else "МОСТИК ▾"
        camera.isEnabled=true
        val modeText=if(s.wormhole.active)s.wormhole.status else if(s.docking.locked)s.docking.status else if(s.retreatActive)s.retreatStatus else if(s.battle)"КОНТАКТ" else if(s.manualCruise)"РУЧНОЙ · КРУИЗ ×"+java.lang.String.format(java.util.Locale.ROOT,"%.1f",s.speed.toFloat()/s.flightProfile.forward.coerceAtLeast(1f)) else if(s.shipApproach.active)"АВТО · "+s.shipApproach.status else if(s.planetRoute.active)"АВТО · "+s.planetRoute.status else if(s.mining.active)"ДОБЫЧА · "+s.mining.airborne+"/"+MiningFleet.COUNT else if(s.autopilot.active)if(s.autopilot.phase==ResourceAutopilot.Phase.FAST)"КРУИЗ ×"+java.lang.String.format(java.util.Locale.ROOT,"%.1f",s.speed.toFloat()/s.flightProfile.forward.coerceAtLeast(1f)) else "АВТО · "+s.autopilot.phase.label else if(s.speed>s.flightProfile.forward*1.02f)"ВЫХОД ИЗ КРУИЗА" else if(s.autopilot.phase==ResourceAutopilot.Phase.ARRIVED)"ЗОНА ДОБЫЧИ" else "СВОБОДНЫЙ ПОЛЁТ"
        val alertActive=alert!=null&&!s.wormhole.active&&!s.docking.locked
        modeLabel.text=if(alertActive&&alert!=null){
            val warning="УГР. "+alert.rankText+" · "+alert.countText
            when(modeText){
                "СВОБОДНЫЙ ПОЛЁТ"->warning
                "КОНТАКТ"->"КОНТАКТ · "+warning
                else->modeText+" · УГР. "+alert.rankText
            }
        }else modeText
        modeLabel.setTextColor(if(alertActive&&alert!=null)alert.tier?.color?:t.gold else if(s.battle)0xfff97b85.toInt() else t.cyan)
        combo.text=if(s.battle) "КОМБО "+s.queue.size+"/3   •   Нажмите слот, чтобы убрать действие" else "НАВИГАЦИЯ  /  "+if(s.external)"Внешняя камера" else "Командный мостик"
        combo.visibility=View.GONE
        battleControls.visibility=View.GONE
        slotLabels.forEachIndexed{i,label->
            val ability=s.queue.getOrNull(i)
            label.text=(i+1).toString()+"  "+(ability?.let{Catalog.abilities[it]}?:"—")
            label.setTextColor(if(ability==null)t.muted else abilityColor(ability))
            label.background=if(ability==null)t.panel() else t.activePanel(0xff102637.toInt(),abilityColor(ability))
            label.contentDescription=if(ability==null)"Пустой слот "+(i+1) else "Удалить "+Catalog.abilities[ability]
        }
        if(!controlsBuilt){rebuildActions();refreshFlight()}
        thrustSlider.setCommand(s.motion.thrust)
        run{
            retreatButton?.isEnabled=s.canRetreat
            retreatButton?.let{b->
                val label=if(s.retreatActive)"ОТМЕНА" else "ОТХОД"
                if(b.text.toString()!=label){
                    b.text=label;b.background=controlPanel(if(s.retreatActive)orange else 0xff56707d.toInt(),s.retreatActive)
                    b.setTextColor(if(s.retreatActive)orange else t.white)
                }
                b.contentDescription=if(s.retreatActive)"Отменить аварийный отход · "+s.retreatStatus else "Аварийный отход от противников"
            }
            refreshAutoFireControl()
            fire?.text="ОГОНЬ ▾"
            s.combat.storyFocus=glass.inspectedId?.takeIf{s.hostileToPlayer(it)}
            fire?.isEnabled=true
            fire?.contentDescription="Настройка турелей S, M, L; удержание — ручной выстрел"
            missileLaunch?.isEnabled=s.combat.missileBlockReason(s)==null
            val ammo=s.missileTotal(s.selectedMissile)
            missileSelect?.text=s.selectedMissile.label.take(5).uppercase()+" ▾"
            missileSelect?.contentDescription="Тип ракеты: "+s.selectedMissile.label+", запас "+ammo
            missileLaunch?.text=(if(s.missileSalvo)"ЗАЛП " else "ПУСК ")+ammo
            missileLaunch?.contentDescription="Пуск ракет: "+ammo
            refreshMissileDots()
        }
    }
}




/** The HUD radar draws only strokes and marks onto the flight surface. It is
 * read-only: the existing scan, combat recognition and input rules are untouched. */
private class FlightMiniRadar(t:Theme,private val s:GameState):View(t.c){
    private data class Blip(val x:Float,val y:Float,val kind:MapRelation?,val selected:Boolean=false,val angle:Float=0f,val scout:Boolean=false,val off:Boolean=false,val cargo:Boolean=false,val wreck:Boolean=false,val symbol:TacticalSymbol?=null)
    private val ink=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val d=resources.displayMetrics.density
    private val cyan=0xff55d9ed.toInt()
    private val green=0xff48e4a0.toInt()
    private val red=0xffff777b.toInt()
    private val gray=0xffc0c9cf.toInt()
    private val amber=0xffffb64f.toInt()
    private var points=emptyList<Blip>()
    private var range=20_000.0
    private var nextRefresh=0L
    init{isClickable=false;isFocusable=false;setBackgroundColor(android.graphics.Color.TRANSPARENT)}
    fun refresh(){
        val now=android.os.SystemClock.elapsedRealtime()
        if(now<nextRefresh)return
        nextRefresh=now+100L
        val p=s.pose
        // The model's existing scientific scanner ranges are 20/35/50 km.
        // Contacts beyond passive identification remain unknown, even if detected here.
        range=s.crewScanRange.coerceAtLeast(1.0)
        val frame=ShipRadar.Frame(p,range)
        val next=mutableListOf<Blip>()
        fun add(dx:Double,dy:Double,dz:Double,relation:MapRelation?,selected:Boolean=false,angle:Float=0f,scout:Boolean=false,cargo:Boolean=false,wreck:Boolean=false,symbol:TacticalSymbol?=null){
            val visible=frame.project(dx,dy,dz)
            val point=visible?:if(scout)frame.edge(dx,dy,dz) else return
            next.add(Blip(point.x,point.y,relation,selected,angle,scout,visible==null,cargo,wreck,symbol))
        }
        for(track in TacticalContacts.ships(s)+TacticalContacts.deck(s)){
            val v=track.position
            val angle=if(track.relation==MapRelation.UNKNOWN)0f else frame.course(track.velocity,track.yaw,track.pitch)
            add(v.x-p.x,v.y-p.y,v.z-p.z,track.relation,track.selected,angle,symbol=track.symbol)
        }
        for(track in s.scoutTracks()){
            val v=track.position
            add(v.x-p.x,v.y-p.y,v.z-p.z,MapRelation.ALLIED,angle=frame.course(track.direction,0f,0f),scout=true,symbol=TacticalSymbol.SCOUT)
        }
        // Geological discovery remains controlled by the existing survey.
        for(deposit in s.survey.known(s.sector)){
            if(deposit.depleted)continue
            add(deposit.x-p.x,deposit.y-p.y,deposit.z-p.z,null,s.navigationContact?.id==deposit.id)
        }
        for(c in s.visibleDebris())add(c.position.x-p.x,c.position.y-p.y,c.position.z-p.z,null,cargo=true)
        for(c in s.visibleWrecks())add(c.position.x-p.x,c.position.y-p.y,c.position.z-p.z,null,wreck=true)
        points=next
        val description="Радар "+(range/1000).toInt()+" км · Союзники "+points.count{it.kind==MapRelation.ALLIED}+
            " · Враги "+points.count{it.kind==MapRelation.HOSTILE}+" · Нейтральные "+points.count{it.kind==MapRelation.NEUTRAL}+
            " · Неопознанные "+points.count{it.kind==MapRelation.UNKNOWN}
        if(contentDescription!=description)contentDescription=description
        invalidate()
    }
    override fun onDraw(canvas:android.graphics.Canvas){
        super.onDraw(canvas)
        val w=width.toFloat();val h=height.toFloat()
        val cx=w/2f;val cy=(h-10*d)/2f
        val radius=minOf(w/2f-5*d,(h-30*d)/2f)
        if(radius<8*d)return
        fun stroke(color:Int,width:Float=0.8f){ink.color=color;ink.style=android.graphics.Paint.Style.STROKE;ink.strokeWidth=width*d}
        fun fill(color:Int){ink.color=color;ink.style=android.graphics.Paint.Style.FILL}
        fun label(text:String,x:Float,y:Float,color:Int,size:Float=8.5f){
            fill(color);ink.textSize=size*d;ink.textAlign=android.graphics.Paint.Align.CENTER
            ink.setShadowLayer(1.5f*d,0f,0f,0xff000000.toInt())
            canvas.drawText(text,x,y,ink);ink.clearShadowLayer()
        }
        fun triangle(x:Float,y:Float,r:Float,color:Int){
            fill(color)
            val path=android.graphics.Path().apply{moveTo(x,y-r);lineTo(x+r*.8f,y+r*.65f);lineTo(x-r*.8f,y+r*.65f);close()}
            canvas.drawPath(path,ink)
        }
        fun diamond(x:Float,y:Float,r:Float,color:Int){
            stroke(color,1f)
            val path=android.graphics.Path().apply{moveTo(x,y-r);lineTo(x+r,y);lineTo(x,y+r);lineTo(x-r,y);close()}
            canvas.drawPath(path,ink)
        }
        stroke(0x8846a6c8.toInt())
        listOf(.25f,.5f,1f).forEach{canvas.drawCircle(cx,cy,radius*it,ink)}
        stroke(0x553caac7)
        canvas.drawLine(cx-radius,cy,cx+radius,cy,ink);canvas.drawLine(cx,cy-radius,cx,cy+radius,ink)
        val km=range/1000.0
        val kmText=java.lang.String.format(java.util.Locale.ROOT,"%.1f",km).removeSuffix(".0").replace('.',',')
        label(kmText+" км",cx,cy-radius-3*d,gray)
        if(radius>=38*d){
            for(part in listOf(.25f,.5f)){
                val ticks=java.lang.String.format(java.util.Locale.ROOT,"%.1f",km*part).removeSuffix(".0").replace('.',',')
                label(ticks,cx+radius*part,cy-2*d,gray,7f)
            }
        }
        for(b in points.sortedBy{it.selected}){
            val x=cx+b.x*radius;val y=cy+b.y*radius
            if(b.scout&&!b.off){
                canvas.save();val clip=android.graphics.Path().apply{addCircle(cx,cy,radius,android.graphics.Path.Direction.CW)};canvas.clipPath(clip)
                stroke(0x7048e4a0,0.7f);canvas.drawCircle(x,y,(ScoutRecon.RANGE_METRES/range*radius).toFloat(),ink);canvas.restore()
            }
            val symbol=b.symbol
            if(symbol!=null&&b.kind!=null){
                TacticalGlyph.draw(canvas,ink,symbol,x,y,4.2f*d*TacticalGlyph.sizeFactor(symbol),TacticalGlyph.colour(b.kind),b.angle)
            }else{
            canvas.save();canvas.rotate(b.angle,x,y)
            when(b.kind){
                MapRelation.ALLIED->triangle(x,y,3.8f*d,green)
                MapRelation.HOSTILE->triangle(x,y,3.8f*d,red)
                MapRelation.NEUTRAL->triangle(x,y,3.3f*d,gray)
                MapRelation.UNKNOWN->label("?",x,y+2.5f*d,gray,10f)
                null->if(b.wreck){stroke(gray,1f);canvas.drawLine(x-3*d,y-3*d,x+3*d,y+3*d,ink);canvas.drawLine(x-3*d,y+3*d,x+3*d,y-3*d,ink)}else if(b.cargo){stroke(amber,1.2f);canvas.drawRect(x-3*d,y-3*d,x+3*d,y+3*d,ink)}else diamond(x,y,3*d,if(b.selected)amber else 0x9944d6bf.toInt())
            }
            canvas.restore()
            }
            if(b.scout&&b.off){stroke(green);canvas.drawCircle(x,y,5*d,ink)}
            if(b.selected){stroke(amber,1.2f);canvas.drawCircle(x,y,5.8f*d,ink)}
        }
        TacticalGlyph.draw(canvas,ink,TacticalSymbol.PLAYER,cx,cy,5*d,cyan)
        label("М7",cx,cy+12*d,cyan,8.5f)
        val counts=listOf("Свои "+points.count{it.kind==MapRelation.ALLIED} to green,
            "Враги "+points.count{it.kind==MapRelation.HOSTILE} to red,
            "Н "+points.count{it.kind==MapRelation.NEUTRAL} to gray,
            "? "+points.count{it.kind==MapRelation.UNKNOWN} to gray)
        val slots=w/4
        counts.forEachIndexed{i,(text,color)->label(text,slots*(i+.5f),h-3*d,color,if(w/d>=150)8.5f else 7f)}
    }
}


