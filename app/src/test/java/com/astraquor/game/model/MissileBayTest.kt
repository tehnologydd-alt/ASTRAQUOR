package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import org.junit.Assert.*
import org.junit.Test
class MissileBayTest{
    @Test fun eightCellsAndOpeningSequence(){
        assertEquals(8,ArkonM7.launchCells.size)
        val s=GameState();s.beginBattle();s.combat.automatic=false
        val bay=MissileBay()
        assertTrue(bay.request(1));assertFalse(bay.request(2))
        repeat(2){bay.advance(s,.1f)}
        assertTrue(bay.lids[0] in 1f..94f);assertTrue(bay.projectiles.isEmpty())
        repeat(3){bay.advance(s,.1f)}
        assertEquals(95f,bay.lids[0],.01f);assertEquals(1,bay.projectiles.size)
        repeat(10){bay.advance(s,.1f)}
        assertFalse(bay.busy);assertTrue(bay.lids.all{it==0f})
        assertTrue(bay.request(2));bay.advance(s,.1f)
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
    @Test fun closedPreviewAndMovingHull(){
        assertTrue(ArkonM7.launchLid.faces.isNotEmpty())
        assertTrue(ArkonM7.missile.faces.isNotEmpty())
        assertTrue(ArkonM7.ship.faces.size>ArkonM7.flightHull.faces.size)
    }
}
