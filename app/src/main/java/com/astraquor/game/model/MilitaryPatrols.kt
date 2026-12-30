package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.StationPortLayout
import kotlin.math.*

/** Finite patrol assignments, separate from local defenders and freighters.
 * Each sortie uses a real berth at its own base, adjacent jumps, and a visible
 * flight in every visited system. Foreign ports and territory are never claimed. */
internal class MilitaryPatrols(
    private val syncMarket:(String)->StationEconomy?,
    private val portFree:(String,TrafficPort)->Boolean,
    private val navigation:TerritoryNavigation=TerritoryNavigation(),
    private val warContacts:(String)->List<TrafficContact> = {emptyList()}
){
    companion object{
        const val FIRST_ID=80000
        private const val MAX_HOPS=4
        private const val RETRY=3.0
        private const val INITIAL_DELAY=75.0
        private const val SERVICE_LIMIT=90.0
        private const val RAID_LIMIT=300.0
        private const val MUSTER_LIMIT=180.0
    }
    private enum class Phase{IDLE,DEPART,JUMP,PATROL,WAIT_HOME,ARRIVE,HOME_SERVICE,BASE_SERVICE,LOST}
    private class Ship(val home:GalaxySystem,val model:Int,val hull:TrafficHull,val health:NpcMaintenance){
        val id get()=FIRST_ID+home.id
        val faction get()=health.fit.key.faction
        val name get()="Межсистемный патруль-"+(home.id+1).toString().padStart(3,'0')
        var phase=Phase.IDLE
        var clock=0.0
        var sorties=0
        var route:List<GalaxySystem> = emptyList()
        var step=0
        var port:TrafficPort?=null
        var path:SectorTraffic?=null
        var jointJump:JointJump?=null
        var withdrawing=false
        var escapePoint:TrafficPoint?=null
        var raidPosition:TrafficPoint?=null
        val attackPass=FighterPass()
        var attackTarget:Int?=null
        var raidVelocity=TrafficPoint(0.0,0.0,0.0)
        var raidYaw:Float?=null;var raidPitch=0f;var raidRoll=0f
        fun clear(){
            phase=if(health.alive)Phase.IDLE else Phase.LOST
            route=emptyList();step=0;port=null;path=null;clock=0.0;jointJump=null;withdrawing=false;escapePoint=null;raidPosition=null;raidVelocity=TrafficPoint(0.0,0.0,0.0);raidYaw=null;raidPitch=0f;raidRoll=0f
        }
    }
    private val ships=linkedMapOf<Int,Ship>()
    private val hulls=mutableMapOf<Pair<Int,Int>,TrafficHull>()
    private val ports=mutableMapOf<Int,List<TrafficPort>>()
    private val routeCache=mutableMapOf<Int,List<List<GalaxySystem>>>()
    private val homes by lazy{
        GalaxyCatalog.systems.filter{s->s.stationFaction!=null&&s.stations.isNotEmpty()&&
            (s.id<=3||GalaxyCatalog.neighbours(s.name).any{it.initialOwner!=s.initialOwner})}
    }
    private var cursor=0
    private var dispatchIn=INITIAL_DELAY
    private var tacticalIn=0.0
    private var tacticalOrders=emptyMap<Int,SquadOrder>()
    private fun ports(s:GalaxySystem)=ports.getOrPut(s.id){if(s.id==0)StationPortLayout.allPorts else FactionTraffic.ports(s.name)}
    private fun hull(faction:Int,model:Int)=hulls.getOrPut(faction to model){AltairTraffic.hull(AltairTraffic.ship(false,model,faction))}
    private fun newShip(home:GalaxySystem,savedModel:Int?=null):Ship?{
        val faction=home.stationFaction?:return null
        val preferred=when(home.id%6){
            0->listOf(0,1,2,3,4,5)
            1->listOf(1,2,0,3,4,5)
            2->listOf(2,3,1,0,4,5)
            3->listOf(3,2,1,0,4,5)
            4->listOf(4,3,2,1,0,5)
            else->listOf(5,4,3,2,1,0)
        }
        val models=if(savedModel==null)preferred else listOf(savedModel).filter{it in 0..5}
        val model=models.firstOrNull{i->ports(home).any{it.accepts(hull(faction,i))}}?:return null
        return Ship(home,model,hull(faction,model),NpcMaintenance(NpcShipyard.commission(FIRST_ID+home.id,FleetHullKey(faction,false,model))))
    }
    internal fun routes(home:GalaxySystem):List<List<GalaxySystem>>{
        val faction=home.stationFaction?:return emptyList()
        return routeCache.getOrPut(home.id){
            navigation.paths(home,faction,false,MAX_HOPS)
                .sortedWith(compareBy<List<GalaxySystem>>{if(it.last().stationFaction!=faction)0 else 1}
                    .thenBy{it.size}.thenBy{it.last().id})
        }
    }
    private fun makePath(s:Ship,port:TrafficPort):SectorTraffic{
        val station=s.home.stations[port.station]
        val out=TrafficPoint(station.x,0.0,station.z).unit()
        val waypoint=TrafficPoint(station.x,station.y,station.z)+out*24_000.0+
            TrafficPoint(-out.z,0.0,out.x)*((s.home.id%13-6)*900.0)
        val craft=TrafficCraft(s.id,s.name,false,s.model,s.hull,s.health.fit.cruiseSpeed.toDouble(),
            "Межсистемный патруль",port,port,s.health.fit,patrol=waypoint)
        return SectorTraffic(listOf(craft),initialOffsets=false,laneBase=34+s.home.id%7,
            cruiseAltitude=s.home.stations.maxOf{it.y+it.radius}+4500.0)
    }
    private fun system(s:Ship):GalaxySystem?=when(s.phase){
        Phase.DEPART,Phase.WAIT_HOME,Phase.ARRIVE,Phase.HOME_SERVICE,Phase.BASE_SERVICE->s.home
        Phase.PATROL->s.route[s.step]
        else->null
    }
    fun blockedPorts(name:String):Set<Triple<Int,Boolean,Int>> = ships.values.mapNotNull{s->
        if(s.home.name==name&&s.phase in listOf(Phase.DEPART,Phase.ARRIVE,Phase.HOME_SERVICE,Phase.BASE_SERVICE))s.port?.key else null
    }.toSet()
    private fun free(s:Ship,p:TrafficPort)=p.key !in blockedPorts(s.home.name)&&portFree(s.home.name,p)
    private fun findPort(s:Ship)=ports(s.home).filter{it.accepts(s.hull)}
        .sortedBy{when(s.home.stationKind(it.station)){StationKind.BASE->0;StationKind.SHIPYARD->1;else->2}}
        .firstOrNull{free(s,it)}
    internal fun mobilisationLimit(faction:Int):Int{
        val relation=when{
            (0..3).any{it!=faction&&navigation.diplomacy.relation(faction,it)==FactionRelation.WAR}->FactionRelation.WAR
            (0..3).any{it!=faction&&navigation.diplomacy.relation(faction,it)==FactionRelation.TENSION}->FactionRelation.TENSION
            else->FactionRelation.NEUTRAL
        }
        return FleetBalance.patrolLimit(homes.count{it.stationFaction==faction},relation)
    }
    /** Defend inhabited faction systems only when a real hostile patrol
     * is currently present. Existing local hulls and en-route reinforcements
     * reduce demand, preventing an endless pile-up at one frontier. */
    private fun defenceNeeds():Map<Int,Double>{
        val threatened=ships.values.filter{it.phase==Phase.PATROL&&it.health.alive&&!it.withdrawing}
            .mapNotNull{s->s.route[s.step].takeIf{system->
                system.stationFaction?.let{owner->owner!=s.faction&&
                    navigation.diplomacy.relation(owner,s.faction)==FactionRelation.WAR}==true
            }}.distinctBy{it.id}
        val needs=mutableMapOf<Int,Double>()
        for(system in threatened){
            val owner=system.stationFaction?:continue
            val committed=ships.values.filter{it.faction==owner&&it.health.alive&&!it.withdrawing&&
                it.route.isNotEmpty()&&it.step<it.route.lastIndex/2&&
                it.route[it.route.lastIndex/2]==system&&it.phase in listOf(Phase.DEPART,Phase.JUMP,Phase.PATROL)}
                .sumOf{(1+it.health.fit.size.ordinal*1.25)*it.health.hullFraction}
            val known=warContacts(system.name)
            val snapshot=(known+contacts(system.name)).distinctBy{it.id}
            val score=StrategicDefense.need(owner,snapshot,navigation.diplomacy,committed)
            if(score>0.0)needs[system.id]=score
        }
        return needs
    }
    private fun defensiveRoute(home:GalaxySystem,needs:Map<Int,Double>):List<GalaxySystem>?=
        routes(home).filter{it.last().stationFaction==home.stationFaction&&it.last().id in needs}
            .maxWithOrNull(compareBy<List<GalaxySystem>>{StrategicDefense.priority(needs[it.last().id]?:0.0,it.size-1)}
                .thenByDescending{it.size}.thenByDescending{it.last().id})

    internal fun dispatch(home:GalaxySystem):Boolean=dispatch(home,defenceNeeds())
    private fun dispatch(home:GalaxySystem,needs:Map<Int,Double>):Boolean{
        val faction=home.stationFaction?:return false
        if(home !in homes||!navigation.ownStation(faction,home))return false
        val s=ships[home.id]?:newShip(home)?:return false
        if(s.phase!=Phase.IDLE||!s.health.alive)return false
        // A damaged reserve must repair at a real berth before another sortie.
        // This is independent of the fleet mobilisation quota.
        if(!CombatManeuvers.ready(s.health)){
            val market=syncMarket(home.name)?:return false
            val berth=ports(home).filter{it.accepts(s.hull)&&free(s,it)&&market.quantity(it.station,CargoItem.ARMOR_PANEL)>0}
                .maxByOrNull{market.quantity(it.station,CargoItem.ARMOR_PANEL)}?:return false
            s.port=berth;s.path=makePath(s,berth);s.phase=Phase.BASE_SERVICE;s.clock=0.0
            ships[home.id]=s
            return false
        }
        if(ships.values.count{it.faction==faction&&it.health.alive&&it.phase !in listOf(Phase.IDLE,Phase.BASE_SERVICE)}>=mobilisationLimit(faction))return false
        val choices=routes(home)
        val defence=if(needs.isNotEmpty())defensiveRoute(home,needs) else null
        // Do not send a reserve away from its own threatened base merely
        // to start an unrelated offensive operation.
        if(home.id in needs)return false
        val foreign=choices.filter{it.last().stationFaction!=s.faction}
        val hostile=foreign.filter{r->r.last().stationFaction?.let{navigation.diplomacy.relation(s.faction,it)==FactionRelation.WAR}==true}
        val tense=foreign.filter{r->r.last().stationFaction?.let{navigation.diplomacy.relation(s.faction,it)==FactionRelation.TENSION}==true}
        val objectiveCounts=ships.values.filter{it.faction==faction&&it.health.alive&&!it.withdrawing&&it.route.isNotEmpty()&&
            it.phase in listOf(Phase.DEPART,Phase.JUMP,Phase.PATROL)&&it.step<=it.route.lastIndex/2}
            .groupingBy{it.route[it.route.lastIndex/2].id}.eachCount()
        val fighting=ships.values.filter{it.faction==faction&&it.health.alive&&!it.withdrawing&&
            it.phase==Phase.PATROL&&it.step<=it.route.lastIndex/2&&order(it)?.target!=null}
            .map{it.route[it.route.lastIndex/2].id}.toSet()
        val shared=hostile.filter{(objectiveCounts[it.last().id]?:0) in 1 until SquadTactics.MAX_MEMBERS}
            .sortedWith(compareByDescending<List<GalaxySystem>>{it.last().id in fighting}.thenByDescending{objectiveCounts[it.last().id]?:0}.thenBy{it.size}.thenBy{it.last().id})
        val fresh=hostile.filter{(objectiveCounts[it.last().id]?:0)==0}
        val available=if(defence!=null)listOf(defence) else
            (shared.ifEmpty{fresh.ifEmpty{hostile.ifEmpty{tense.ifEmpty{foreign.ifEmpty{choices}}}}}).take(8)
        if(available.isEmpty()||syncMarket(home.name)==null)return false
        val p=findPort(s)?:return false
        val outbound=if(defence!=null||shared.isNotEmpty())available.first() else available[s.sorties%available.size]
        s.route=outbound+outbound.asReversed().drop(1)
        s.step=0;s.port=p;s.path=makePath(s,p);s.clock=0.0;s.phase=Phase.DEPART
        ships[home.id]=s
        return true
    }
    private fun patrolEnds(s:Ship):Pair<TrafficPoint,TrafficPoint>{
        val sector=s.route[s.step]
        // Stay well inside the system's empty central flight volume,
        // well above local station traffic. No fictional foreign dock.
        val angle=(s.home.id*2.399963+sector.id*.77+s.step*.49)
        val radial=TrafficPoint(cos(angle),0.0,sin(angle))
        val altitude=maxOf(9000.0,sector.stations.maxOfOrNull{it.y+it.radius+4500.0}?:0.0)+
            24_000.0+(s.home.id%11)*1300.0
        val start=radial*12_000.0+TrafficPoint(0.0,altitude,0.0)
        val end=start+TrafficPoint(-radial.z,0.0,radial.x)*14_000.0
        return start to end
    }
    private fun patrolDuration(s:Ship)=maxOf(70.0,14_000.0/s.health.fit.cruiseSpeed)
    private fun campaignEntry(s:Ship,report:TrafficContact?=null):TrafficPoint{
        val sector=s.route[s.step]
        val base=report?.position?:TrafficPoint(0.0,maxOf(9000.0,sector.stations.maxOfOrNull{it.y+it.radius+4500.0}?:0.0)+15_000.0,0.0)
        val slot=s.home.id
        return base+TrafficPoint((slot%9-4)*1450.0,9000.0+(slot/9)*1100.0,(slot%5-2)*1100.0)
    }
    private fun atWar(faction:Int)=(0..3).any{it!=faction&&navigation.diplomacy.relation(faction,it)==FactionRelation.WAR}
    private fun order(s:Ship):SquadOrder?{
        if(s.phase!=Phase.PATROL||s.withdrawing||s.jointJump!=null||!atWar(s.faction))return null
        return tacticalOrders[s.id]?.takeIf{it.sector==s.route[s.step].name&&
            (it.targetFaction==null||navigation.diplomacy.relation(s.faction,it.targetFaction)==FactionRelation.WAR)}
    }
    private fun rebuildSquads(){
        val result=linkedMapOf<Int,SquadOrder>()
        // Only existing mobile patrols with the same campaign destination
        // and current system can form a squad. No switching home ports.
        val sectors=ships.values.filter{it.phase==Phase.PATROL&&it.health.alive&&!it.withdrawing&&it.jointJump==null&&atWar(it.faction)}
            .groupBy{it.route[it.step].name}
        for((name,inSector) in sectors){
            val visible=warContacts(name)
            val groups=inSector.groupBy{Triple(it.faction,it.route[it.route.lastIndex/2].id,
                if(it.step>it.route.lastIndex/2)it.route[it.step+1].id else -1)}
            for((key,group) in groups){
                val enemies=if(key.third>=0)emptyList() else visible.filter{it.faction!=key.first&&navigation.diplomacy.relation(key.first,it.faction)==FactionRelation.WAR}
                val assigned=SquadTactics.plan(name,group.mapNotNull{contact(it)}.filterNot(CombatManeuvers::mustWithdraw),enemies)
                for(ship in group){
                    val plan=assigned[ship.id]?:continue
                    val foe=enemies.firstOrNull{it.id==plan.target}
                    val maneuver=if(foe!=null)CombatManeuvers.maneuver(contact(ship)!!,foe,plan) else plan
                    // Wait at a deterministic rendezvous point when no
                    // contact has been reported at the objective. Followers
                    // approach the real leader, not a generated formation.
                    result[ship.id]=if(plan.targetFaction==null&&plan.leaderId==ship.id&&ship.step==ship.route.lastIndex/2)
                        plan.copy(waypoint=campaignEntry(ship)) else maneuver
                }
            }
        }
        tacticalOrders=result
    }
    private fun tacticalLimit(s:Ship,order:SquadOrder)=if(order.target!=null)RAID_LIMIT else
        if(order.targetFaction!=null||s.step==s.route.lastIndex/2)MUSTER_LIMIT else patrolDuration(s)

    private fun jumpKey(s:Ship):SquadJumps.Key{
        val jump=s.jointJump!!
        return SquadJumps.Key(s.faction,s.route[s.step].name,s.route[s.step+1].name,jump.leaderId)
    }

    private fun prepareJointJumps(dt:Double){
        // Checking clocks first avoids allocating contact snapshots or
        // testing adjacent links on every rendering frame.
        if(tacticalOrders.isEmpty()||ships.values.none{s->val plan=order(s)
                plan!=null&&plan.size>1&&s.health.alive&&s.clock+dt>=tacticalLimit(s,plan)})return
        val candidates=ships.values.mapNotNull{s->
            val tactical=order(s)?:return@mapNotNull null
            if(tactical.size<2||!s.health.alive)return@mapNotNull null
            val c=contact(s)?:return@mapNotNull null
            SquadJumps.Candidate(c,s.route[s.step].name,s.route[s.step+1].name,
                tactical.squadId,tactical.leaderId,s.clock+dt>=tacticalLimit(s,tactical))
        }
        for((id,jump) in SquadJumps.prepare(candidates)){
            val s=ships.getValue(id-FIRST_ID)
            val c=contact(s)!!
            setRaidFlight(s,c)
            s.jointJump=jump;s.clock=0.0
        }
    }

    private fun releaseJointJumps(){
        val assembling=ships.values.filter{it.phase==Phase.PATROL&&it.health.alive&&it.jointJump!=null}
        // A critically wounded member may have been hit by a collision this
        // frame. Its next tick starts withdrawal rather than a group jump.
        for(s in assembling){
            val c=contact(s)!!
            if(CombatManeuvers.mustWithdraw(c))beginWithdrawal(s,c)
        }
        val groups=assembling.filter{it.jointJump!=null}.groupBy(::jumpKey)
        for(group in groups.values){
            val release=SquadJumps.release(group.map{
                SquadJumps.Waiting(it.id,it.raidPosition!!,it.jointJump!!,it.clock)
            })?:continue
            // Commit every member after all ship movement for this frame.
            // No ship can accrue jump time before the rest of the same cohort.
            for(s in group){
                if(s.id !in release.together)s.jointJump=null
                clearRaid(s);s.phase=Phase.JUMP;s.clock=0.0
            }
        }
    }
    private fun enemyTargets(s:Ship):List<TrafficContact>{
        if(s.phase!=Phase.PATROL||!atWar(s.faction))return emptyList()
        return warContacts(s.route[s.step].name).filter{c->c.id!=s.id&&!c.civilian&&c.hullFraction>0f&&
            c.phase==TrafficPhase.TRANSIT&&c.faction!=s.faction&&navigation.diplomacy.relation(s.faction,c.faction)==FactionRelation.WAR}
    }
    private fun beginWithdrawal(s:Ship,before:TrafficContact){
        // Reverse only already traversed hops, never grant a shortcut.
        if(s.step<s.route.lastIndex/2){
            val travelled=s.route.take(s.step+1)
            s.route=travelled+travelled.asReversed().drop(1)
        }
        s.withdrawing=true;s.jointJump=null;s.clock=0.0;s.raidPosition=before.position
        s.escapePoint=CombatManeuvers.escape(before,enemyTargets(s).minByOrNull{it.position.distance(before.position)})
    }
    internal fun patrolSectors()=ships.values.filter{it.phase==Phase.PATROL}.map{it.route[it.step].name}.toSet()
    private fun clearRaid(s:Ship){s.attackPass.reset();s.attackTarget=null;s.escapePoint=null;s.raidPosition=null;s.raidVelocity=TrafficPoint(0.0,0.0,0.0);s.raidYaw=null;s.raidPitch=0f;s.raidRoll=0f}
    private fun setRaidFlight(s:Ship,c:TrafficContact){
        s.raidPosition=c.position;s.raidVelocity=c.velocity
        s.raidYaw=c.yaw;s.raidPitch=c.pitch;s.raidRoll=c.roll
    }
    private fun contact(s:Ship,time:Double=s.clock):TrafficContact?{
        val h=s.health
        val base=if(s.phase==Phase.PATROL){
            val (a,b)=patrolEnds(s)
            val duration=patrolDuration(s)
            val delta=b-a
            val raid=s.raidPosition
            val velocity=if(raid!=null)s.raidVelocity else delta*(1.0/duration)
            val heading=if(velocity.length()>.001)velocity else delta
            TrafficContact(s.id,s.name,false,s.model,s.hull,raid?:a.lerp(b,(time/duration).coerceIn(0.0,1.0)),
                if(raid!=null)s.raidYaw?:NpcFlight.yaw(heading) else NpcFlight.yaw(heading),if(raid!=null&&s.raidYaw!=null)s.raidPitch else NpcFlight.pitch(heading),TrafficPhase.TRANSIT,-1,"",
                (if(raid==null)"Межсистемный патруль · " else "Боевой рейд · ")+s.home.name,loadout=h.fit,velocity=velocity,roll=if(raid!=null)s.raidRoll else 0f)
        }else{
            val p=s.path?:return null
            val waiting=s.phase==Phase.WAIT_HOME
            val t=when(s.phase){
                Phase.WAIT_HOME->p.waypointSeconds(s.id)
                Phase.HOME_SERVICE,Phase.BASE_SERVICE->0.0
                else->time.coerceIn(0.0,p.cycleSeconds(s.id))
            }
            val c=p.sample(s.id,t)
            val prev=p.sample(s.id,(t-.1).coerceAtLeast(0.0))
            c.copy(phase=if(waiting)TrafficPhase.TRANSIT else c.phase,waiting=waiting,
                operation=if(s.phase==Phase.DEPART)"Патруль · "+s.route[1].name else "Возврат · "+s.home.name,
                velocity=if(waiting||s.phase in listOf(Phase.HOME_SERVICE,Phase.BASE_SERVICE))TrafficPoint(0.0,0.0,0.0) else (c.position-prev.position)*10.0)
        }
        val tactical=order(s)
        val joint=s.jointJump?.takeIf{s.phase==Phase.PATROL}
        val defending=s.route.isNotEmpty()&&s.step<=s.route.lastIndex/2&&
            s.route[s.route.lastIndex/2].stationFaction==s.faction&&atWar(s.faction)
        val operation=if(joint!=null)"Сбор к прыжку · "+s.route[s.step+1].name else if(s.phase==Phase.BASE_SERVICE)"Резерв · ремонт" else if(s.withdrawing)"Отступление · "+s.home.name else if(tactical!=null&&tactical.size>1)
            "Эскадра "+(tactical.squadId-FIRST_ID+1)+" · "+(if(tactical.leaderId==s.id)"Командир" else tactical.role.label)
            else if(defending)"Своя территория · "+s.route[s.route.lastIndex/2].name else base.operation
        return base.copy(loadout=h.fit,hullFraction=h.hullFraction,armorPoints=h.armor,shieldPoints=h.shield,
            repairState=h.state,upgrades=h.upgrades,platesNeeded=h.platesNeeded,repairedPoints=h.repairedPoints,
            operation=operation,squadId=joint?.leaderId?:tactical?.squadId,squadSize=if(joint!=null)
                ships.values.count{it.phase==Phase.PATROL&&it.jointJump!=null&&jumpKey(it)==jumpKey(s)}
                else tactical?.size?:0,squadRole=if(joint!=null)SquadRole.of(s.model).label else tactical?.role?.label?:"",
            tacticalTarget=tactical?.target,squadLeader=(joint?.leaderId?:tactical?.leaderId)==s.id,withdrawing=s.withdrawing,
            jumpDestination=if(joint!=null)s.route[s.step+1].name else "",missileMask=h.missileMask)
    }
    fun contacts(name:String)=ships.values.mapNotNull{s->if(s.health.alive&&system(s)?.name==name)contact(s) else null}
    fun owns(id:Int)=id-FIRST_ID in ships
    fun launchMissile(name:String,id:Int,cell:Int):MissileType?{
        val s=ships[id-FIRST_ID]?:return null
        if(s.phase!=Phase.PATROL||system(s)?.name!=name)return null
        return s.health.launchMissile(cell)
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int=ships[id-FIRST_ID]?.health?.drainShield(amount)?:0
    fun damage(id:Int,amount:Int):Boolean{
        val s=ships[id-FIRST_ID]?:return false
        if(!s.health.damage(amount))return false
        s.clear();return true
    }
    internal fun collectFleet(counts:Array<FleetCensus>){
        for(s in ships.values)counts[s.faction].record(s.health,patrol=true,
            active=s.phase !in listOf(Phase.IDLE,Phase.BASE_SERVICE,Phase.LOST),
            available=!s.withdrawing&&s.phase!=Phase.BASE_SERVICE&&
                (s.phase!=Phase.IDLE||CombatManeuvers.ready(s.health)))
    }
    fun lostSlots(home:Int):List<FleetLoss>{
        val s=ships[home]?:return emptyList()
        return if(s.phase==Phase.LOST)listOf(FleetLoss(home,s.id,s.health.fit.key)) else emptyList()
    }
    fun deployReplacement(loss:FleetLoss):Boolean{
        if(loss !in lostSlots(loss.home))return false
        val before=ships.getValue(loss.home)
        val after=newShip(before.home,before.model)?:return false
        after.sorties=before.sorties
        ships[loss.home]=after
        return true
    }
    private fun advanceShip(s:Ship,dt:Double,active:String,obstacles:()->List<ShipCollision.Body>,impact:((ShipCollision.Hit)->Unit)?){
        if(!s.health.alive)return
        s.health.recover(dt)
        when(s.phase){
            Phase.IDLE,Phase.LOST->return
            Phase.JUMP->{
                s.clock+=dt
                if(s.clock+1e-8>=InterstellarLogistics.JUMP_SECONDS){
                    val joint=s.jointJump;s.jointJump=null
                    val source=s.route[s.step]
                    s.step++;s.phase=if(s.step==s.route.lastIndex)Phase.WAIT_HOME else Phase.PATROL
                    s.clock=if(s.phase==Phase.WAIT_HOME)RETRY else 0.0
                    clearRaid(s)
                    if(s.phase==Phase.PATROL){
                        // Arrival from a real jump can begin outside the
                        // hostile patrol's sensor envelope, not at its hull.
                        val target=if(joint==null)enemyTargets(s).minByOrNull{it.position.length()} else null
                        if(joint!=null){
                            s.raidPosition=SquadJumps.arrival(joint,source,s.route[s.step])
                        }else if(s.withdrawing){
                            s.raidPosition=patrolEnds(s).first
                            s.escapePoint=CombatManeuvers.escape(contact(s)!!,target)
                        }else if(target!=null||atWar(s.faction)&&s.step<=s.route.lastIndex/2)s.raidPosition=campaignEntry(s,target)
                    }
                }
            }
            Phase.WAIT_HOME->{
                s.clock=(s.clock+dt).coerceAtMost(RETRY)
                if(s.clock>=RETRY){
                    s.clock=0.0
                    if(syncMarket(s.home.name)==null)return
                    val previous=s.port?:return
                    val p=ports(s.home).firstOrNull{it.station==previous.station&&it.accepts(s.hull)&&free(s,it)}
                        ?:findPort(s)?:return
                    s.port=p;s.path=makePath(s,p);s.phase=Phase.ARRIVE;s.clock=s.path!!.waypointSeconds(s.id)
                }
            }
            Phase.PATROL->{
                val before=contact(s)!!
                if(!s.withdrawing&&CombatManeuvers.mustWithdraw(before))beginWithdrawal(s,before)
                if(s.withdrawing){
                    val goal=s.escapePoint?:CombatManeuvers.escape(before,null).also{s.escapePoint=it}
                    val delta=goal-before.position
                    val move=NpcFlight.arrival(before.velocity,before.yaw,before.pitch,delta,s.health.fit.cruiseSpeed.toDouble(),NpcFlight.turnRate(s.hull,s.health.fit),dt)*dt
                    val next=before.withFlightVelocity(move*(1.0/dt),dt).copy(position=before.position+move)
                    val hit=if(system(s)?.name==active&&impact!=null&&move.length()>.001)
                        ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(next),obstacles(),dt.toFloat()) else null
                    if(hit!=null){impact?.invoke(hit);if(!s.health.alive)return;setRaidFlight(s,before.withFlightVelocity(NpcFlight.ZERO,dt))}
                    else{setRaidFlight(s,next)}
                    s.clock+=dt
                    if(s.clock>=CombatManeuvers.ESCAPE_LIMIT||
                        (s.clock>=CombatManeuvers.ESCAPE_SECONDS&&s.raidPosition!!.distance(goal)<15.0)){
                        clearRaid(s);s.phase=Phase.JUMP;s.clock=0.0
                    }
                    return
                }
                val jump=s.jointJump
                if(jump!=null){
                    val delta=jump.rally-before.position
                    val move=NpcFlight.arrival(before.velocity,before.yaw,before.pitch,delta,s.health.fit.cruiseSpeed.toDouble(),NpcFlight.turnRate(s.hull,s.health.fit),dt)*dt
                    val after=before.withFlightVelocity(move*(1.0/dt),dt).copy(position=before.position+move)
                    val hit=if(system(s)?.name==active&&impact!=null&&move.length()>.001)
                        ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat()) else null
                    if(hit!=null){impact?.invoke(hit);if(!s.health.alive)return;setRaidFlight(s,before.withFlightVelocity(NpcFlight.ZERO,dt))}
                    else{setRaidFlight(s,after)}
                    s.clock=(s.clock+dt).coerceAtMost(SquadJumps.GATHER_LIMIT)
                    return // release is evaluated only once all ships have moved
                }
                val tactical=order(s)
                if(tactical!=null){
                    val enemy=if(s.model<=1&&tactical.target!=null)enemyTargets(s).firstOrNull{it.id==tactical.target} else null
                    val flightOrder=if(enemy!=null){
                        if(s.attackTarget!=enemy.id){s.attackTarget=enemy.id;s.attackPass.reset()}
                        val safe=maxOf(850.0,enemy.hull.length*.5+s.hull.length*.5+450.0)
                        val leg=s.attackPass.leg(before.position,enemy.position,safe,4000.0,s.id)
                        tactical.copy(waypoint=leg.goal,speed=s.health.fit.cruiseSpeed.toDouble())
                    }else tactical
                    val delta=flightOrder.waypoint-before.position
                    val speed=if(enemy!=null)flightOrder.speed else if(delta.length()<=15.0)0.0 else minOf(flightOrder.speed,delta.length()/dt)
                    val course=NpcFlight.steer(before.velocity,before.yaw,before.pitch,delta,speed,NpcFlight.turnRate(s.hull,s.health.fit),dt)
                    val position=before.position+course*dt
                    val move=position-before.position
                    val after=before.withFlightVelocity(course,dt).copy(position=position)
                    val hit=if(system(s)?.name==active&&impact!=null&&move.length()>.001)
                        ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat()) else null
                    if(hit!=null){impact?.invoke(hit);if(!s.health.alive)return;setRaidFlight(s,before.withFlightVelocity(NpcFlight.ZERO,dt))}
                    else{setRaidFlight(s,after)}
                    s.clock+=dt
                    val limit=tacticalLimit(s,tactical)
                    if(s.clock>=limit){clearRaid(s);s.phase=Phase.JUMP;s.clock=0.0}
                    return
                }
                val target=enemyTargets(s).minByOrNull{it.position.distance(before.position)}
                if(target!=null||s.raidPosition!=null){
                    val current=before.position
                    val passGoal=if(s.model<=1&&target!=null){
                        if(s.attackTarget!=target.id){s.attackTarget=target.id;s.attackPass.reset()}
                        s.attackPass.leg(current,target.position,maxOf(850.0,target.hull.length*.5+s.hull.length*.5+450.0),4000.0,s.id).goal
                    }else null
                    val delta=(passGoal?:target?.position)?.minus(current)
                    val distance=delta?.length()?:0.0
                    val gap=if(passGoal!=null)0.0 else 1700.0
                    val move=if(delta!=null&&distance>gap){
                        val speed=if(passGoal!=null)s.health.fit.cruiseSpeed.toDouble() else minOf((distance-gap)/dt,s.health.fit.cruiseSpeed.toDouble())
                        NpcFlight.steer(before.velocity,before.yaw,before.pitch,delta,speed,NpcFlight.turnRate(s.hull,s.health.fit),dt)*dt
                    }else NpcFlight.ZERO
                    val after=before.withFlightVelocity(move*(1.0/dt),dt).copy(position=current+move)
                    if(system(s)?.name==active&&impact!=null&&move.length()>.001){
                        val hit=ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat())
                        if(hit!=null){impact(hit);if(!s.health.alive)return;setRaidFlight(s,before.withFlightVelocity(NpcFlight.ZERO,dt))}
                        else{setRaidFlight(s,after)}
                    }else{setRaidFlight(s,after)}
                    s.clock+=dt
                    if(s.clock>=RAID_LIMIT||(target==null&&s.clock>=patrolDuration(s))){
                        clearRaid(s);s.phase=Phase.JUMP;s.clock=0.0
                    }
                }else{
                    val next=minOf(patrolDuration(s),s.clock+dt)
                    val after=contact(s,next)!!
                    if(system(s)?.name==active&&impact!=null&&before.position!=after.position){
                        val hit=ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat())
                        if(hit!=null){impact(hit);return}
                    }
                    s.clock=next
                    if(next>=patrolDuration(s)){s.phase=Phase.JUMP;s.clock=0.0}
                }
            }
            Phase.HOME_SERVICE,Phase.BASE_SERVICE->{
                val market=syncMarket(s.home.name)
                s.clock+=dt
                if(market!=null)s.health.rearm(s.port!!.station,market)
                val holding=market!=null&&s.health.damaged&&s.health.service(s.port!!.station,dt,market)
                if(!holding||s.clock>=SERVICE_LIMIT){
                    s.health.leave()
                    if(s.phase==Phase.HOME_SERVICE)s.sorties=(s.sorties+1)%1_000_000
                    s.clear()
                }
            }
            else->{
                val limit=when(s.phase){
                    Phase.DEPART->s.path!!.waypointSeconds(s.id)
                    else->s.path!!.cycleSeconds(s.id)
                }
                val next=minOf(limit,s.clock+dt)
                if(system(s)?.name==active&&impact!=null){
                    val before=contact(s)!!;val after=contact(s,next)!!
                    if(before.position!=after.position){
                        val hit=ShipCollision.firstHit(ShipCollision.traffic(before),ShipCollision.traffic(after),obstacles(),dt.toFloat())
                        if(hit!=null){impact(hit);return}
                    }
                }
                s.clock=next
                if(next>=limit){
                    when(s.phase){
                        Phase.DEPART->{syncMarket(s.home.name);s.phase=Phase.JUMP;s.clock=0.0}
                        Phase.ARRIVE->{s.phase=Phase.HOME_SERVICE;s.clock=0.0}
                        else->Unit
                    }
                }
            }
        }
    }
    fun advance(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},impact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0)return
        advanceMissions(dt,active,obstacles,impact)
        dispatchIn-=dt
        if(dispatchIn<=0.0&&homes.isNotEmpty()){
            val home=homes[cursor];cursor=(cursor+1)%homes.size;dispatchIn=3.0
            val needs=defenceNeeds()
            val priority=if(needs.isEmpty())emptyList() else homes.asSequence().filter{base->
                base.id !in needs&&(ships[base.id]?.let{it.phase==Phase.IDLE&&CombatManeuvers.ready(it.health)}?:true)
            }.mapNotNull{base->defensiveRoute(base,needs)?.let{base to StrategicDefense.priority(needs[it.last().id]?:0.0,it.size-1)}}
                .sortedWith(compareByDescending<Pair<GalaxySystem,Double>>{it.second}
                    .thenBy{(homes.indexOf(it.first)-cursor+homes.size)%homes.size}).take(3).toList()
            if(priority.none{dispatch(it.first,needs)})dispatch(home,needs)
        }
    }
    internal fun advanceMissions(dt:Double,active:String,obstacles:()->List<ShipCollision.Body> = {emptyList()},impact:((ShipCollision.Hit)->Unit)?=null){
        if(!dt.isFinite()||dt<=0)return
        tacticalIn-=dt
        if(tacticalIn<=0.0){rebuildSquads();tacticalIn=1.0}
        prepareJointJumps(dt)
        for(s in ships.values)advanceShip(s,dt,active,obstacles,impact)
        releaseJointJumps()
    }
    fun reset(){ships.clear();cursor=0;dispatchIn=INITIAL_DELAY;tacticalIn=0.0;tacticalOrders=emptyMap()}
    fun encode()="4|"+cursor+"|"+dispatchIn+"|"+ships.values.sortedBy{it.home.id}.joinToString(";"){s->
        listOf(s.home.id,s.model,s.phase.name,s.clock,s.sorties,s.health.encode(),s.route.joinToString(","){it.id.toString()},
            s.step,s.port?.station?:-1,s.port?.number?:-1,s.raidPosition?.let{listOf(it.x,it.y,it.z).joinToString(",")}?: "",
            listOf(s.raidVelocity.x,s.raidVelocity.y,s.raidVelocity.z).joinToString(","),
            if(s.withdrawing)1 else 0,s.escapePoint?.let{listOf(it.x,it.y,it.z).joinToString(",")}?: "",
            s.jointJump?.leaderId?:-1,s.jointJump?.slot?:-1,
            s.jointJump?.rally?.let{listOf(it.x,it.y,it.z).joinToString(",")}?: "",
            s.jointJump?.offset?.let{listOf(it.x,it.y,it.z).joinToString(",")}?: "").joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val f=value.split('|',limit=4)
        if(f.size!=4||f[0] !in listOf("1","2","3","4"))return false
        val legacy=f[0]=="1"
        val jointFormat=f[0]=="4"
        val latest=f[0] in listOf("3","4")
        val c=f[1].toIntOrNull()?.takeIf{it in homes.indices}?:return false
        val timer=f[2].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..INITIAL_DELAY}?:return false
        val result=linkedMapOf<Int,Ship>()
        val reserved=mutableSetOf<Pair<Int,Triple<Int,Boolean,Int>>>()
        val jumpSlots=mutableSetOf<Pair<SquadJumps.Key,Int>>()
        val jumpClocks=mutableMapOf<SquadJumps.Key,Pair<Phase,Double>>()
        val jumpCentres=mutableMapOf<SquadJumps.Key,TrafficPoint>()
        for(line in f[3].split(';').filter{it.isNotEmpty()}){
            val r=line.split(':');if(r.size!=(if(legacy)10 else if(jointFormat)18 else if(latest)14 else 12))return false
            val home=r[0].toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?.takeIf{it in homes}?:return false
            if(home.id in result)return false
            val model=r[1].toIntOrNull()?:return false
            val s=newShip(home,model)?:return false
            s.phase=Phase.values().firstOrNull{it.name==r[2]}?:return false
            s.clock=r[3].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}?:return false
            s.sorties=r[4].toIntOrNull()?.takeIf{it in 0 until 1_000_000}?:return false
            if(!s.health.restore(r[5])||(s.phase==Phase.LOST)==s.health.alive)return false
            s.step=r[7].toIntOrNull()?:return false
            fun point(encoded:String):TrafficPoint?{
                val xyz=encoded.split(',').map{it.toDoubleOrNull()?.takeIf{n->n.isFinite()&&kotlin.math.abs(n)<=20_000_000.0}?:return null}
                if(xyz.size!=3)return null
                return TrafficPoint(xyz[0],xyz[1],xyz[2])
            }
            if(!legacy){
                if(r[10].isNotEmpty())s.raidPosition=point(r[10])?:return false
                s.raidVelocity=point(r[11])?:return false
                if(s.raidPosition!=null&&s.phase!=Phase.PATROL)return false
            }
            if(latest){
                if(r[12] !in listOf("0","1"))return false
                s.withdrawing=r[12]=="1"
                if(r[13].isNotEmpty())s.escapePoint=point(r[13])?:return false
                if(s.escapePoint!=null&&(!s.withdrawing||s.phase!=Phase.PATROL||s.raidPosition==null))return false
                if(s.withdrawing&&(s.phase in listOf(Phase.IDLE,Phase.LOST,Phase.DEPART,Phase.BASE_SERVICE)||
                    (s.phase==Phase.PATROL&&s.escapePoint==null)))return false
            }else if(s.phase==Phase.BASE_SERVICE)return false
            if(jointFormat){
                val leader=r[14].toIntOrNull()?:return false
                val slot=r[15].toIntOrNull()?:return false
                if(leader==-1){
                    if(slot!=-1||r[16].isNotEmpty()||r[17].isNotEmpty())return false
                }else{
                    if(s.withdrawing||s.phase !in listOf(Phase.PATROL,Phase.JUMP)||
                        slot !in 0 until SquadTactics.MAX_MEMBERS)return false
                    if(homes.none{FIRST_ID+it.id==leader&&it.stationFaction==s.faction})return false
                    val rally=point(r[16])?:return false
                    val offset=point(r[17])?:return false
                    if(offset.length()>20000.0||s.phase==Phase.PATROL&&s.raidPosition==null)return false
                    s.jointJump=JointJump(leader,slot,rally,offset)
                }
            }
            if(s.phase in listOf(Phase.IDLE,Phase.LOST)){
                if(s.clock!=0.0||r[6].isNotEmpty()||s.step!=0||r[8]!="-1"||r[9]!="-1")return false
            }else if(s.phase==Phase.BASE_SERVICE){
                if(s.clock>SERVICE_LIMIT||r[6].isNotEmpty()||s.step!=0)return false
                s.port=ports(home).firstOrNull{it.station==r[8].toIntOrNull()&&it.number==r[9].toIntOrNull()&&it.accepts(s.hull)}?:return false
                s.path=makePath(s,s.port!!)
                if(!reserved.add(home.id to s.port!!.key))return false
            }else{
                val route=r[6].split(',').map{n->n.toIntOrNull()?.let{GalaxyCatalog.systems.getOrNull(it)}?:return false}
                if(route.size !in 3..(MAX_HOPS*2+1)||route.size%2==0||route.first()!=home||
                    route!=route.asReversed()||route.take(route.size/2+1).distinct().size!=route.size/2+1||
                    !route.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(a.name,b.name)})return false
                if(s.withdrawing&&s.step<route.lastIndex/2)return false
                s.route=route
                s.port=ports(home).firstOrNull{it.station==r[8].toIntOrNull()&&it.number==r[9].toIntOrNull()&&it.accepts(s.hull)}?:return false
                s.path=makePath(s,s.port!!)
                val valid=when(s.phase){
                    Phase.DEPART->s.step==0&&s.clock<=s.path!!.waypointSeconds(s.id)
                    Phase.JUMP->s.step in 0 until route.lastIndex&&s.clock<=InterstellarLogistics.JUMP_SECONDS
                    Phase.PATROL->s.step in 1 until route.lastIndex&&s.clock<=(if(s.jointJump!=null)SquadJumps.GATHER_LIMIT else if(s.withdrawing)CombatManeuvers.ESCAPE_LIMIT else if(s.raidPosition!=null)maxOf(RAID_LIMIT,patrolDuration(s)) else patrolDuration(s))
                    Phase.WAIT_HOME->s.step==route.lastIndex&&s.clock<=RETRY
                    Phase.ARRIVE->s.step==route.lastIndex&&s.clock in s.path!!.waypointSeconds(s.id)..s.path!!.cycleSeconds(s.id)
                    Phase.HOME_SERVICE->s.step==route.lastIndex&&s.clock<=SERVICE_LIMIT
                    else->false
                }
                if(!valid)return false
                s.jointJump?.let{jump->
                    if(s.step==0)return false
                    val key=jumpKey(s)
                    if(!jumpSlots.add(key to jump.slot))return false
                    val centre=jump.rally-jump.offset
                    val previousCentre=jumpCentres[key]
                    if(previousCentre!=null&&previousCentre.distance(centre)>1e-5)return false
                    jumpCentres[key]=centre
                    val previousClock=jumpClocks[key]
                    if(previousClock!=null&&(previousClock.first!=s.phase||abs(previousClock.second-s.clock)>1e-5))return false
                    jumpClocks[key]=s.phase to s.clock
                }
                if(s.phase in listOf(Phase.DEPART,Phase.ARRIVE,Phase.HOME_SERVICE)&&!reserved.add(home.id to s.port!!.key))return false
            }
            result[home.id]=s
        }
        ships.clear();ships.putAll(result);cursor=c;dispatchIn=timer;tacticalIn=0.0;tacticalOrders=emptyMap()
        return true
    }
}

