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
}
