package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class EngineTypeTest{
    @Test fun differentEnginesChangeActualFlight(){
        val s=GameState();s.motion.thrust=100;repeat(100){s.advanceFlight(.1f)}
        assertEquals(600,s.speed)
        assertTrue(s.buyEngine(EngineType.CRUISE));assertTrue(s.equipEngine(EngineType.CRUISE))
        repeat(100){s.advanceFlight(.1f)};assertEquals(880,s.speed)
        s.stopFlight();repeat(30){s.advanceFlight(.1f)};assertEquals(0,s.speed)
        s.motion.thrust=-100;repeat(30){s.advanceFlight(.1f)};assertEquals(-180,s.speed)
    }
    @Test fun maneuveringAndUpgrade(){
        val a=GameState();val b=GameState()
        assertTrue(b.buyEngine(EngineType.MANEUVER));assertTrue(b.equipEngine(EngineType.MANEUVER))
        a.motion.yawInput=1f;b.motion.yawInput=1f
        repeat(20){a.advanceFlight(.1f);b.advanceFlight(.1f)}
        assertTrue(b.heading>a.heading)
        val old=b.flightProfile.yaw;assertTrue(b.upgradeEngine());assertTrue(b.flightProfile.yaw>old)
        b.beginBattle();assertFalse(b.equipEngine(EngineType.BASIC));assertFalse(b.upgradeEngine())
        b.battle=false; // Test fixture: encounter has already ended.
        assertTrue(b.equipEngine(EngineType.BASIC));assertEquals(1,b.engineStock[EngineType.MANEUVER.ordinal])
    }
    @Test fun heavyExhaustIsOrangeNotYellow(){
        val rgb=EngineType.HEAVY.exhaustRgb
        assertEquals(255,(rgb shr 16) and 255)
        assertTrue(((rgb shr 8) and 255) in 55..115)
        assertTrue((rgb and 255)<25)
    }
    @Test fun largerNpcShipsAreSlower(){
        val light=FleetMobility.forLength(80);val heavy=FleetMobility.forLength(950)
        assertTrue(light.speed>heavy.speed);assertTrue(light.turn>heavy.turn);assertTrue(light.orbit>heavy.orbit)
    }
}
