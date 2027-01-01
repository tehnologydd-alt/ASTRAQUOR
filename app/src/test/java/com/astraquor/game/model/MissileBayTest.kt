package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import org.junit.Assert.*
import org.junit.Test
class MissileBayTest{
    @Test fun rangeExhaustionCreatesOneWorldSpaceExplosionWithoutDamage(){
        val s=GameState();s.installed[1]=true;s.beginBattle();s.combat.automatic=false
        var sounds=0;s.missileExplosionAudio={sounds++}
        val bay=s.combat.missiles
        assertEquals(1,bay.request(s,1))
        repeat(5){assertTrue(bay.advance(s,.1f).isEmpty())}
        val first=bay.projectiles.single()
        s.targeting.begin(FlightMotion.Pose(z=50000.0))
        var last=first
        repeat(180){
            if(bay.projectiles.isNotEmpty())last=bay.projectiles.single()
            assertTrue(bay.advance(s,.1f).isEmpty())
        }
        assertTrue(bay.projectiles.isEmpty())
        val fx=s.missileExplosions.single()
        assertEquals(first.id,fx.missileId);assertEquals(first.type,fx.type)
        assertEquals(1,sounds)
        val dx=fx.x-last.x;val dy=fx.y-last.y;val dz=fx.z-last.z
        val finalStep=kotlin.math.sqrt(dx*dx+dy*dy+dz*dz)*com.astraquor.game.render.ShipScale.WORLD_METRES
        assertTrue(finalStep>0f&&finalStep<=first.type.speedMetres*.1f+.1f)
        assertEquals(0f,fx.age,0f)
        s.advanceMissileExplosions(.1f)
        assertTrue(s.missileExplosions.single().progress>0f)
        repeat(12){s.advanceMissileExplosions(.1f)}
        assertTrue(s.missileExplosions.isEmpty())
    }
    @Test fun selectedTypeDeterminesLaunchRange(){
        val s=GameState();s.installed[1]=true;s.beginBattle();s.combat.automatic=false
        s.restoreFlight(s.pose.copy(z=-6000.0))
        s.targeting.advance(s.pose,.1f)
        assertTrue(s.targeting.distance(s.targeting.selected!!)>MissileType.LIGHT.rangeMetres)
        assertTrue(s.targeting.distance(s.targeting.selected!!)<MissileType.STANDARD.rangeMetres)
        assertNull(s.combat.missileBlockReason(s))
        assertTrue(s.buyMissile(MissileType.LIGHT,8))
        assertTrue(s.selectMissile(MissileType.LIGHT))
        assertEquals("Цель вне дальности",s.combat.missileBlockReason(s))
        assertFalse(s.combat.action(s,1))
        assertTrue(s.selectMissile(MissileType.STANDARD))
        assertNull(s.combat.missileBlockReason(s))
    }
    @Test fun eightCellsAndOpeningSequence(){
        assertEquals(8,ArkonM7.launchCells.size)
        val s=GameState();s.beginBattle();s.combat.automatic=false
        val bay=MissileBay();s.installed[1]=true
        assertEquals(1,bay.request(s,1))
        repeat(2){bay.advance(s,.1f)}
        assertTrue(bay.lids[0] in 1f..94f);assertTrue(bay.projectiles.isEmpty())
        repeat(3){bay.advance(s,.1f)}
        assertEquals(95f,bay.lids[0],.01f);assertEquals(1,bay.projectiles.size)
        repeat(10){bay.advance(s,.1f)}
        assertFalse(bay.busy);assertTrue(bay.lids.all{it==0f})
        assertEquals(1,bay.request(s,2));bay.advance(s,.1f)
        assertTrue(bay.lids[1]>0f);assertEquals(0f,bay.lids[0],.001f)
    }
    @Test fun damageDelayedAndLockedToOriginalTarget(){
        val s=GameState();s.beginBattle();s.combat.automatic=false;s.installed[1]=true
        assertTrue(s.combat.action(s,1));assertEquals(33000,s.enemyHp)
        s.targeting.select(2)
        repeat(140){s.combat.advance(s,.1f)}
        assertEquals(28800,s.targeting.targets.first{it.id==1}.hp)
        assertEquals(33000,s.targeting.targets.first{it.id==2}.hp)
    }
    @Test fun purchaseLoadingSalvoAndNoFreeReload(){
        val s=GameState();val credits=s.credits
        assertTrue(s.buyMissile(MissileType.EMP,4))
        assertEquals(credits-MissileType.EMP.price*4,s.credits)
        for(i in 0..3)assertTrue(s.loadMissile(i,MissileType.EMP))
        assertEquals(0,s.missileStock[MissileType.EMP.ordinal])
        s.installed[1]=true;s.selectedMissile=MissileType.EMP;s.missileSalvo=true
        s.beginBattle();s.combat.automatic=false
        assertTrue(s.combat.action(s,1))
        assertEquals(8,s.missileCells.count{it==null})
        assertFalse(s.loadMissile(0,MissileType.STANDARD))
        repeat(5){s.combat.advance(s,.1f)}
        assertEquals(1,s.combat.missiles.projectiles.size)
        repeat(4){s.combat.advance(s,.1f)}
        assertEquals(4,s.combat.missiles.projectiles.size)
        assertTrue(s.combat.missiles.projectiles.all{it.type==MissileType.EMP})
        s.battle=false; // Test fixture: encounter has already ended.
        assertTrue(s.repairForTest())
        assertEquals(8,s.missileCells.count{it==null})
        s.selectedMissile=MissileType.STANDARD
        assertEquals(8,s.refillMissiles())
    }
    @Test fun selectAndReloadDuringBattleWithoutBuyingMore(){
        val s=GameState();s.installed[1]=true
        assertTrue(s.buyMissile(MissileType.HEAVY,8))
        assertTrue(s.buyMissile(MissileType.HEAVY,2))
        s.beginBattle();s.combat.automatic=false
        assertTrue(s.selectMissile(MissileType.HEAVY))
        assertEquals(8,s.missileCells.count{it==MissileType.HEAVY})
        assertEquals(24,s.missileTotal(MissileType.STANDARD))
        assertEquals(8,s.combat.missiles.states(s).count{it==MissileBay.CellState.RELOADING})
        repeat(7){s.combat.advance(s,.1f)}
        assertTrue(s.combat.action(s,1))
        assertEquals(9,s.missileTotal(MissileType.HEAVY))
        repeat(16){s.combat.advance(s,.1f)}
        assertEquals(8,s.missileCells.count{it==MissileType.HEAVY})
        assertEquals(1,s.missileStock[MissileType.HEAVY.ordinal])
        assertTrue(s.combat.action(s,1))
        repeat(16){s.combat.advance(s,.1f)}
        assertTrue(s.selectMissile(MissileType.STANDARD))
        assertEquals(8,s.missileCells.count{it==MissileType.STANDARD})
        assertEquals(8,s.missileTotal(MissileType.HEAVY))
    }
    @Test fun sixSingleLaunchesWithoutReserveOrGlobalCooldown(){
        val s=GameState();s.installed[1]=true;s.missileStock.fill(0)
        for(i in s.missileCells.indices)s.missileCells[i]=if(i<6)MissileType.STANDARD else null
        s.beginBattle();s.combat.automatic=false
        val bay=s.combat.missiles
        repeat(6){i->
            assertTrue(s.combat.action(s,1))
            assertEquals(5-i,bay.readyCount(s))
            assertEquals(5-i,s.missileTotal(MissileType.STANDARD))
        }
        assertFalse(s.combat.action(s,1))
        assertEquals(6,bay.states(s).count{it==MissileBay.CellState.RELOADING})
        repeat(6){s.combat.advance(s,.1f)}
        assertEquals(6,bay.projectiles.size)
        repeat(12){s.combat.advance(s,.1f)}
        assertEquals(8,bay.states(s).count{it==MissileBay.CellState.EMPTY})
        assertEquals(0,s.missileTotal(MissileType.STANDARD))
    }
    @Test fun reloadStartsOnLaunchAndOtherCellsStayReady(){
        val s=GameState();s.installed[1]=true;s.beginBattle();s.combat.automatic=false
        val bay=s.combat.missiles
        assertTrue(s.combat.action(s,1))
        assertEquals(7,bay.readyCount(s))
        repeat(5){s.combat.advance(s,.1f)}
        assertEquals(8,s.missileCells.count{it==MissileType.STANDARD})
        assertEquals(1,bay.states(s).count{it==MissileBay.CellState.RELOADING})
        assertTrue(s.combat.action(s,1))
        assertEquals(6,bay.readyCount(s))
        assertEquals(22,s.missileTotal(MissileType.STANDARD))
    }
    @Test fun launchVisualPrecedesProjectileAndTrailIsBounded(){
        val s=GameState();s.installed[1]=true;s.beginBattle();s.combat.automatic=false
        val bay=s.combat.missiles
        assertTrue(s.combat.action(s,1))
        repeat(3){s.combat.advance(s,.1f)}
        assertEquals(1,bay.launchFx.size)
        assertTrue(bay.projectiles.isEmpty())
        repeat(3){s.combat.advance(s,.1f)}
        assertEquals(1,bay.projectiles.size)
        val flight=bay.projectiles.single()
        assertTrue(flight.trail.isNotEmpty())
        assertTrue(flight.trail.size<=24)
        assertTrue(flight.trail.all{it.age<=flight.age})
    }
    @Test fun uninstalledLauncherIsLockedAndCanBeInstalled(){
        val s=GameState();s.installed[1]=false;s.beginBattle();s.combat.automatic=false
        val b=s.combat.missiles
        val total=s.missileTotal(s.selectedMissile)
        assertEquals(0,b.readyCount(s));assertTrue(b.states(s).all{it==MissileBay.CellState.EMPTY})
        assertEquals(0,b.request(s,1));assertTrue(b.lids.all{it==0f})
        s.stock[1]=1;assertTrue(s.install(1))
        assertTrue(b.readyCount(s)>0);assertEquals(1,b.request(s,1))
        b.advance(s,.1f);assertTrue(b.lids.any{it>0f})
        assertTrue(s.remove(1))
        assertEquals(total,s.missileTotal(s.selectedMissile))
        assertEquals(0,b.readyCount(s));assertTrue(b.lids.all{it==0f})
        assertTrue(ArkonM7.launchBlank.faces.isNotEmpty())
        assertNotEquals(ArkonM7.preview(s.turretSlots,false).faces.size,ArkonM7.preview(s.turretSlots,true).faces.size)
    }
    @Test fun closedPreviewAndMovingHull(){
        assertTrue(ArkonM7.launchLid.faces.isNotEmpty())
        assertTrue(ArkonM7.missile.faces.isNotEmpty())
        assertTrue(ArkonM7.ship.faces.size>ArkonM7.flightHull.faces.size)
    }
}
