package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class FighterWingTest{
    @Test fun targetOrdersAreIndependentAndRecallClearsOnlyItsClass(){
        val s=GameState()
        val light=FighterWing.Kind.LIGHT;val heavy=FighterWing.Kind.HEAVY
        assertTrue(s.toggleFighters(light,2));assertTrue(s.toggleFighters(heavy,2))
        s.beginBattle()
        val targets=s.targeting.targets.filter{s.targeting.distance(it)<=FighterWing.OPERATING_RADIUS}
        assertTrue(targets.size>=2)
        val a=targets[0].id;val b=targets[1].id
        assertTrue(s.commandFighterAttack(light,a))
        assertTrue(s.commandFighterAttack(heavy,b))
        assertEquals(a,s.fighters.orderedTarget(light))
        assertEquals(b,s.fighters.orderedTarget(heavy))
        assertFalse(s.commandFighterAttack(light,1000))
        assertTrue(s.commandFighterAttack(light,b))
        s.fighters.recall(light)
        assertNull(s.fighters.orderedTarget(light))
        assertEquals(b,s.fighters.orderedTarget(heavy))
        s.fighters.reset()
        assertNull(s.fighters.orderedTarget(heavy))
    }
    @Test fun playerAndPirateInsigniaNeverShareTheirId(){
        for(id in listOf(1000,1100,2000,2100,2200)){
            assertEquals(ContactInsignia.PLAYER,TargetMark(id,0f,0f,0f,0f,0f,allied=true,faction=4).insignia)
        }
        for(f in 0..3){
            assertEquals(ContactInsignia.PIRATE,ContactInsignia.forTraffic(f,true))
            assertEquals(f,ContactInsignia.forTraffic(f,false))
        }
        assertNotEquals(ContactInsignia.PLAYER,ContactInsignia.PIRATE)
    }
    @Test fun classRefitRequiresResearchAndConsumesFreeParts(){
        val s=GameState()
        val light=FighterWing.Kind.LIGHT;val heavy=FighterWing.Kind.HEAVY
        s.prologue.restore("COMPLETE:0")
        assertFalse(s.canUpgradeFighter(light))
        s.technology.grant(TechRequirement(TechTrack.AVIATION,2))
        assertFalse(s.canUpgradeFighter(light))
        val recipe=s.fighterUpgradeRecipe(light)
        for((item,n) in recipe)s.warehouse[item.ordinal]=n
        assertTrue(s.canUpgradeFighter(light))
        val baseRating=s.combatRating.firepower
        assertTrue(s.upgradeFighter(light))
        assertEquals(2,s.fighters.mark(light))
        assertEquals(1,s.fighters.mark(heavy))
        for((item,_) in recipe)assertEquals(0,s.warehouse[item.ordinal])
        assertEquals(935f,s.fighters.flightSpeed(light),.01f)
        assertEquals(231,s.fighters.weaponDamage(light,FighterWing.Weapon.KINETIC))
        assertEquals(920,s.fighters.protectedDamage(light,1000))
        assertTrue(s.combatRating.firepower>baseRating)
        assertFalse(s.canUpgradeFighter(light))
        assertTrue(s.toggleFighters(light,1))
        assertTrue(s.fighters.damageFighter(s,0,1000))
        assertEquals(light.maxHull-920,s.fighters.hull(light,0))
        s.fighters.reset()
        assertEquals(2,s.fighters.mark(light))
        s.fighters.freshRoster()
        assertEquals(1,s.fighters.mark(light))
    }
    @Test fun markThreeUnlocksThroughAviationResearch(){
        val lab=TechnologyLab()
        assertEquals(1,lab.level(TechTrack.AVIATION))
        lab.grant(TechRequirement(TechTrack.AVIATION,2))
        assertEquals(16,lab.cost(TechTrack.AVIATION))
        assertTrue(lab.observe("A1",6))
        assertFalse(lab.start(TechTrack.AVIATION))
        assertEquals(6,lab.data)
        assertTrue(lab.observe("A2",4))
        assertTrue(lab.observe("A3",4))
        assertTrue(lab.observe("S1",2))
        assertTrue(lab.start(TechTrack.AVIATION))
        assertEquals(0,lab.data)
        repeat(360){lab.advance(.25f)}
        assertEquals(3,lab.level(TechTrack.AVIATION))
        val copy=TechnologyLab()
        assertTrue(copy.restore(lab.encode()))
        assertEquals(3,copy.level(TechTrack.AVIATION))
    }
    @Test fun launchCountsAndIndependentClasses(){
        val s=GameState()
        assertFalse(s.toggleFighters(FighterWing.Kind.LIGHT,0))
        assertTrue(FighterWing.validLaunchCount(3,8))
        assertTrue(s.toggleFighters(FighterWing.Kind.LIGHT,4))
        assertTrue(s.toggleFighters(FighterWing.Kind.HEAVY,8))
        assertEquals(4,s.fighters.airborne(FighterWing.Kind.LIGHT))
        assertEquals(8,s.fighters.airborne(FighterWing.Kind.HEAVY))
        repeat(200){s.fighters.advance(s,.1f)}
        assertEquals(12,s.fighters.snapshots().map{it.flight.id}.toSet().size)
        s.fighters.recall(FighterWing.Kind.LIGHT)
        repeat(300){s.fighters.advance(s,.1f)}
        assertEquals(0,s.fighters.airborne(FighterWing.Kind.LIGHT))
        assertEquals(8,s.fighters.airborne(FighterWing.Kind.HEAVY))
    }
    @Test fun successiveLaunchesKeepDistinctGroupsAndAirframes(){
        val s=GameState();val k=FighterWing.Kind.LIGHT
        assertTrue(s.toggleFighters(k,2))
        repeat(200){s.fighters.advance(s,.1f)}
        val first=s.fighters.groups(k).single().id
        assertTrue(s.toggleFighters(k,4))
        assertEquals(listOf(2,4),s.fighters.groups(k).map{it.count})
        assertEquals(first,s.fighters.groups(k).first().id)
        assertFalse(s.toggleFighters(k,4))
        repeat(420){s.fighters.advance(s,.1f)}
        val flights=s.fighters.snapshots().map{it.flight}
        assertEquals(6,flights.map{it.id}.toSet().size)
        val a=flights.filter{it.id in 0..1}
        val b=flights.filter{it.id in 2..5}
        assertTrue(a.isNotEmpty()&&b.isNotEmpty())
        assertTrue(TrafficPoint((a.first().x-b.first().x).toDouble(),(a.first().y-b.first().y).toDouble(),(a.first().z-b.first().z).toDouble()).length()>2000)
        assertTrue(s.fighters.recallGroup(first))
        assertTrue(s.fighters.groups(k).first().returning)
        assertFalse(s.fighters.groups(k).last().returning)
        repeat(1600){s.fighters.advance(s,.1f)}
        assertEquals(4,s.fighters.airborne(k))
        assertEquals(4,s.fighters.available(k))
        assertTrue(s.toggleFighters(k,2))
        repeat(80){s.fighters.advance(s,.1f)}
        assertEquals(6,s.fighters.snapshots().map{it.flight.id}.toSet().size)
    }
    @Test fun deployedGroupsBlockInterstellarJump(){
        val s=GameState()
        val destination=GalaxyCatalog.systems.first{ s.canJumpTo(it.name) }.name
        assertTrue(s.toggleFighters(FighterWing.Kind.LIGHT,2))
        assertTrue(s.deckGroupActive)
        val sector=s.sector
        assertFalse(s.requestInterstellarJump(destination))
        assertEquals(sector,s.sector)
        assertNull(s.interstellarDestination)
        assertTrue(s.fighters.groups().all{it.returning})
        repeat(100){s.fighters.advance(s,.1f)}
        assertFalse(s.deckGroupActive)
        assertTrue(s.requestInterstellarJump(destination))
    }
    @Test fun manualFlightAndStopDoNotRecallEscort(){
        val s=GameState();val light=FighterWing.Kind.LIGHT
        assertTrue(s.toggleFighters(light,2))
        repeat(120){s.fighters.advance(s,.1f)}
        s.manualFlightInput()
        assertEquals(2,s.fighters.airborne(light))
        repeat(120){s.fighters.advance(s,.1f)}
        assertEquals(2,s.fighters.airborne(light))
        s.stopFlight()
        repeat(120){s.fighters.advance(s,.1f)}
        assertEquals(2,s.fighters.airborne(light))
    }
    @Test fun allyCannotBeSelectedAsEnemy(){
        val ally=TargetMark(1000,30f,30f,10f,10f,1f,allied=true)
        val enemy=TargetMark(1,30f,30f,10f,10f,2f)
        assertNull(Targeting.hit(listOf(ally),30f,30f))
        assertEquals(1,Targeting.hit(listOf(ally,enemy),30f,30f))
    }
    @Test fun hullDamageAndLossSurviveRecall(){
        val s=GameState();val k=FighterWing.Kind.LIGHT
        assertTrue(s.toggleFighters(k,2))
        assertTrue(s.fighters.damageFighter(s,0,300))
        assertEquals(k.maxHull-300,s.fighters.hull(k,0))
        assertTrue(s.fighters.damageFighter(s,0,k.maxHull))
        assertEquals(7,s.fighters.total(k))
        assertEquals(1,s.fighters.airborne(k))
        s.fighters.reset()
        assertEquals(7,s.fighters.available(k))
        assertTrue(s.fighters.consumeRosterChange())
    }
    @Test fun fighterRolesAndLegacyIntegrity(){
        val light=FighterWing.Kind.LIGHT;val heavy=FighterWing.Kind.HEAVY
        assertTrue(light.speed>heavy.speed)
        assertTrue(light.tracking>heavy.tracking)
        assertTrue(light.gunInterval<heavy.gunInterval)
        assertTrue(light.maxHull<heavy.maxHull)
        assertEquals(FighterWing.Weapon.KINETIC,light.gun)
        assertEquals(FighterWing.Weapon.LASER,heavy.gun)
        assertEquals(4,FighterWing.HEAVY_MISSILES)
        for(kind in FighterWing.Kind.values()){
            assertEquals(0,kind.restoredHull(0,true))
            assertEquals(kind.maxHull,kind.restoredHull(kind.legacyHull,true))
            assertEquals(kind.maxHull/2,kind.restoredHull(kind.legacyHull/2,true))
            assertEquals(600,kind.restoredHull(600,false))
        }
    }
    @Test fun missileExpiresAtActualRangeWithoutTarget(){
        val start=com.badlogic.gdx.math.Vector3()
        val flight=FighterMissileFlight(start,com.badlogic.gdx.math.Vector3.Z.cpy().scl(100f))
        var result=FighterMissileFlight.Result.FLYING
        repeat(100){if(result==FighterMissileFlight.Result.FLYING)result=flight.advance(null,.1f){_,_->true}}
        assertEquals(FighterMissileFlight.Result.EXPIRED,result)
        assertEquals(FighterWing.Weapon.MISSILE.range,flight.travelled,.01f)
        assertEquals(flight.travelled,flight.position.len(),.01f)
    }
    @Test fun missileCanHitAndCannotCrossObstruction(){
        val start=com.badlogic.gdx.math.Vector3()
        val target=com.badlogic.gdx.math.Vector3(0f,0f,100f)
        val hit=FighterMissileFlight(start,target)
        assertEquals(FighterMissileFlight.Result.HIT,hit.advance(target,.1f){_,_->true})
        assertEquals(100f,hit.travelled,.01f)
        val blocked=FighterMissileFlight(start,target)
        assertEquals(FighterMissileFlight.Result.EXPIRED,blocked.advance(target,.1f){_,_->false})
        assertEquals(0f,blocked.travelled,0f)
    }
    @Test fun launchedFightersCanBeTargetedButNotThoseInTheBay(){
        val s=GameState();val k=FighterWing.Kind.LIGHT
        assertTrue(s.toggleFighters(k,2))
        assertTrue(s.fighters.attackableTargets(s).isEmpty())
        repeat(160){s.fighters.advance(s,.1f)}
        val target=s.fighters.attackableTargets(s).first()
        assertEquals(k.maxHull,target.hp)
        assertTrue(s.fighters.damageDefender(s,target.id,100))
        assertEquals(k.maxHull-100,s.fighters.attackableTargets(s).first{it.id==target.id}.hp)
    }
    @Test fun fightersEngageBriefedStoryHostilesWithoutTraining(){
        val s=GameState()
        val p=s.pose
        s.huntCampaign.restore("true;refuse;;${s.sector};${p.x+3000.0},${p.y+1400.0},${p.z};0.0;;;true")
        val before=s.huntCampaign.contacts(s.sector)
        assertTrue(before.isNotEmpty())
        assertFalse(s.battle)
        assertTrue(s.toggleFighters(FighterWing.Kind.LIGHT,2))
        var fired=false
        repeat(400){
            s.fighters.advance(s,.1f)
            if(s.fighters.shots().any{it.weapon==FighterWing.Weapon.KINETIC})fired=true
        }
        assertTrue(fired)
        val after=s.huntCampaign.contacts(s.sector)
        assertTrue(after.size<before.size||after.any{a->
            val b=before.first{it.id==a.id}
            a.shieldPoints<b.shieldPoints||a.armorPoints<b.armorPoints||a.hullFraction<b.hullFraction
        })
        assertFalse(s.battle)
    }
    @Test fun fightersPursueMovingEnemies(){
        val s=GameState();assertTrue(s.toggleFighters(FighterWing.Kind.LIGHT,2))
        repeat(160){s.fighters.advance(s,.1f)}
        val a=s.fighters.snapshots().first().flight
        s.beginBattle()
        repeat(80){s.targeting.advance(s.pose,.1f);s.fighters.advance(s,.1f)}
        val b=s.fighters.snapshots().first().flight
        val dx=b.x-a.x;val dy=b.y-a.y;val dz=b.z-a.z
        assertTrue(dx*dx+dy*dy+dz*dz>10000f)
    }
    @Test fun patrolFliesAboutTenKilometresInAGroup(){
        val s=GameState()
        assertTrue(s.toggleFighters(FighterWing.Kind.LIGHT,4))
        repeat(380){s.fighters.advance(s,.1f)}
        val a=s.fighters.snapshots().map{it.flight}
        assertEquals(4,a.size)
        for(f in a){
            val radius=kotlin.math.sqrt(f.x*f.x+f.y*f.y+f.z*f.z)
            assertTrue("patrol radius: "+radius,radius in 8000f..11000f)
        }
        repeat(30){s.fighters.advance(s,.1f)}
        val b=s.fighters.snapshots().map{it.flight}
        for((first,last) in a.zip(b)){
            val moved=TrafficPoint((first.x-last.x).toDouble(),(first.y-last.y).toDouble(),(first.z-last.z).toDouble()).length()
            assertTrue(moved>500.0)
        }
    }
    @Test fun passWithdrawsAndReengagesInsteadOfOrbiting(){
        val run=FighterPass()
        val target=TrafficPoint(0.0,0.0,0.0)
        var p=TrafficPoint(0.0,0.0,-8000.0)
        var previous=true
        var departures=0
        var reentries=0
        var furthest=0.0
        repeat(1800){
            val leg=run.leg(p,target,850.0,4000.0)
            if(previous&&!leg.attacking)departures++
            if(!previous&&leg.attacking)reentries++
            previous=leg.attacking
            if(!leg.attacking)furthest=maxOf(furthest,p.distance(target))
            val d=leg.goal-p
            p+=d.unit()*minOf(d.length(),80.0)
        }
        assertTrue(departures>=2&&reentries>=2)
        assertTrue(furthest>3500.0)
    }
    @Test fun npcHeadingUsesActualCourse(){
        assertEquals(0f,NpcFlight.yaw(TrafficPoint(0.0,0.0,10.0)),.001f)
        assertEquals(90f,NpcFlight.yaw(TrafficPoint(10.0,0.0,0.0)),.001f)
        assertEquals(180f,NpcFlight.yaw(TrafficPoint(0.0,0.0,-10.0)),.001f)
        assertEquals(-90f,NpcFlight.yaw(TrafficPoint(-10.0,0.0,0.0)),.001f)
        assertEquals(45f,NpcFlight.pitch(TrafficPoint(0.0,10.0,10.0)),.001f)
        assertEquals(123f,NpcFlight.yaw(NpcFlight.ZERO,123f),.001f)
    }
    @Test fun enemyFighterPassKeepsSpeedAndTurnsBeyondFiveKilometres(){
        val run=FighterPass()
        val target=NpcFlight.ZERO
        var p=TrafficPoint(0.0,0.0,-8000.0)
        var v=NpcFlight.ZERO
        var attacking=true
        var reentries=0
        var furthest=0.0
        repeat(1800){
            val leg=run.leg(p,target,850.0,4000.0)
            if(!attacking&&leg.attacking)reentries++
            attacking=leg.attacking
            if(!attacking)furthest=maxOf(furthest,p.distance(target))
            val next=NpcFlight.velocity(v,leg.goal-p,850.0,32.0,.1)
            assertEquals(850.0,next.length(),.001)
            if(v.length()>1.0){
                val angle=kotlin.math.acos(v.unit().dot(next.unit()).coerceIn(-1.0,1.0))
                assertTrue(Math.toDegrees(angle)<=3.201)
            }
            v=next
            p+=v*.1
        }
        assertTrue(furthest>6500.0)
        assertTrue(reentries>=2)
    }
    @Test fun pairSlotsAndDistanceSound(){
        assertEquals(listOf(0,0,1,1,2), (0..4).map{fighterPairTarget(it,3)})
        assertTrue(fighterPatrolPoint(0.0,0).distance(fighterPatrolPoint(0.0,3))<800.0)
        assertTrue(fighterEngineGain(0f)>fighterEngineGain(2000f))
        assertTrue(fighterEngineGain(2000f)>fighterEngineGain(10000f))
        assertTrue(fighterEngineGain(10000f)>0f)
    }
}

