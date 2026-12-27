package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class TrainingRecoveryTest{
    @Test fun defeatedShipCanFightAgain(){
        val s=GameState()
        s.hp=0;s.armor=0;s.shield=0;s.energy=0
        s.credits=12345;s.kills=7;s.installed[1]=true;s.cargo[0]=330
        s.beginBattle()
        assertTrue(s.battle)
        assertEquals(24800,s.hp);assertEquals(42000,s.armor);assertEquals(31000,s.shield);assertEquals(12500,s.energy)
        assertEquals(12345,s.credits);assertEquals(7,s.kills);assertTrue(s.installed[1]);assertEquals(330,s.cargo[0])
        assertFalse(s.repairForTest())
        s.battle=false; // Test fixture: encounter has already ended.
        assertTrue(s.repairForTest())
    }
    @Test fun newGameRestoresDefaultsWithoutChangingSettings(){
        val s=GameState()
        s.sound=false;s.effects=false;s.volume=25;s.quality="Низкая"
        s.hp=0;s.credits=1;s.cargo[0]=999;s.stock[0]=2;s.installed[1]=true;s.upgrades[0]=3
        s.kills=9;s.claimed[0]=true;s.turretSlots[0]=null;s.turretStock[0]=4
        s.motion.thrust=100;repeat(20){s.advanceFlight(.1f)}
        s.newGame()
        assertFalse(s.battle);assertEquals(1248000,s.credits);assertEquals(24800,s.hp)
        assertEquals(240,s.cargo[0]);assertEquals(0,s.stock[0]);assertFalse(s.installed[1])
        assertEquals(0,s.upgrades[0]);assertEquals(0,s.kills);assertFalse(s.claimed[0])
        assertEquals(WeaponLayout.defaults,s.turretSlots);assertTrue(s.turretStock.all{it==0})
        assertEquals(FlightMotion.Pose(),s.pose)
        assertFalse(s.sound);assertFalse(s.effects);assertEquals(25,s.volume);assertEquals("Низкая",s.quality)
    }
    @Test fun savedPoseRestoresStopped(){
        val s=GameState()
        val p=FlightMotion.Pose(x=42.0,y=-17.0,z=500.0,speed=200,thrust=50)
        s.restoreFlight(p)
        assertEquals(42.0,s.pose.x,0.0);assertEquals(-17.0,s.pose.y,0.0);assertEquals(500.0,s.pose.z,0.0)
        assertEquals(0,s.speed);assertEquals(0,s.motion.thrust)
    }
}
