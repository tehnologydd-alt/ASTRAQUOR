package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import org.junit.Assert.*
import org.junit.Test
class MissileBayTest{
    @Test fun eightCellsAndOpeningSequence(){
        assertEquals(8,ArkonM7.launchCells.size)
        val s=GameState();s.beginBattle();s.combat.automatic=false
        val bay=MissileBay();s.installed[1]=true
        assertEquals(1,bay.request(s,1));assertEquals(0,bay.request(s,2))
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
        assertTrue(s.combat.action(s,1));assertEquals(16500,s.enemyHp)
        s.targeting.select(2)
        repeat(70){s.combat.advance(s,.1f)}
        assertEquals(14400,s.targeting.targets.first{it.id==1}.hp)
        assertEquals(16500,s.targeting.targets.first{it.id==2}.hp)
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
        assertEquals(4,s.combat.missiles.projectiles.size)
        assertTrue(s.combat.missiles.projectiles.all{it.type==MissileType.EMP})
        s.retreat();assertTrue(s.repairForTest())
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
        assertTrue(s.combat.action(s,1))
        assertEquals(9,s.missileTotal(MissileType.HEAVY))
        repeat(16){s.combat.advance(s,.1f)}
        assertEquals(8,s.missileCells.count{it==MissileType.HEAVY})
        assertEquals(1,s.missileStock[MissileType.HEAVY.ordinal])
        assertFalse(s.combat.action(s,1))
        assertEquals("Перезарядка пусковой системы",s.combat.lastAction)
        assertTrue(s.selectMissile(MissileType.STANDARD))
        assertEquals(8,s.missileCells.count{it==MissileType.STANDARD})
        assertEquals(9,s.missileTotal(MissileType.HEAVY))
    }
    @Test fun closedPreviewAndMovingHull(){
        assertTrue(ArkonM7.launchLid.faces.isNotEmpty())
        assertTrue(ArkonM7.missile.faces.isNotEmpty())
        assertTrue(ArkonM7.ship.faces.size>ArkonM7.flightHull.faces.size)
    }
}
