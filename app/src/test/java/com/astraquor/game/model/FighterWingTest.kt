package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class FighterWingTest{
    @Test fun launchCountsAndIndependentClasses(){
        val s=GameState()
        assertFalse(s.toggleFighters(FighterWing.Kind.LIGHT,3))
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
        assertEquals(900,s.fighters.hull(k,0))
        assertTrue(s.fighters.damageFighter(s,0,1000))
        assertEquals(7,s.fighters.total(k))
        assertEquals(1,s.fighters.airborne(k))
        s.fighters.reset()
        assertEquals(7,s.fighters.available(k))
        assertTrue(s.fighters.consumeRosterChange())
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
}
