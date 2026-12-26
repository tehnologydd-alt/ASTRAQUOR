package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class GameStateTest {
    @Test fun purchaseInstallRemove(){val s=GameState();val start=s.credits;assertTrue(s.buy(0));assertEquals(start-1000,s.credits);assertTrue(s.install(0));assertFalse(s.install(0));assertTrue(s.remove(0));assertEquals(1,s.stock[0])}
    @Test fun storageConservesResources(){val s=GameState();val total=s.cargo[0]+s.warehouse[0];assertTrue(s.transfer(0,true));assertTrue(s.transfer(0,false));assertEquals(total,s.cargo[0]+s.warehouse[0]);assertFalse(s.transfer(0,false))}
    @Test fun factionsAndThrottle(){assertEquals(4,Catalog.factions.size);assertTrue(Catalog.factions.all{it.classes.size==6});val s=GameState();s.throttle(1000);assertEquals(s.flightProfile.forward.toInt(),s.speed);s.throttle(-1000);assertEquals(0,s.speed)}
    @Test fun encounterKeepsFlightControlsCameraAndAutoPreference(){
        val s=GameState();s.external=true;s.combat.automatic=false;s.motion.thrust=45
        s.motion.yawInput=.4f;s.advanceFlight(.1f)
        val before=s.pose
        s.beginBattle()
        assertTrue(s.battle);assertTrue(s.external);assertFalse(s.combat.automatic)
        assertEquals(before,s.pose);assertEquals(45,s.motion.thrust);assertEquals(.4f,s.motion.yawInput,.001f)
        s.retreat()
        assertFalse(s.battle);assertTrue(s.external);assertEquals(before,s.pose)
        assertEquals(45,s.motion.thrust);assertFalse(s.combat.automatic)
    }
    @Test fun combo(){val s=GameState();s.battle=true;s.queue.add(0);s.executeCombo();assertEquals(31800,s.enemyHp);assertTrue(s.queue.isEmpty())}
}
