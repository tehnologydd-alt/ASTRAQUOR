package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class TargetingTest{
    @Test fun nearestManualAndAuto(){
        val t=Targeting()
        assertEquals(1,t.selected?.id)
        assertTrue(t.select(3));assertEquals(3,t.selected?.id)
        assertFalse(t.select(99));assertEquals(3,t.selected?.id)
        t.auto();assertEquals(1,t.selected?.id)
        t.select(2);assertTrue(t.damage(2,16500));assertNull(t.manualId)
        assertEquals(1,t.selected?.id);assertFalse(t.select(2))
    }
    @Test fun comboDamagesOnlySelected(){
        val s=GameState();s.beginBattle();s.targeting.select(3)
        s.queue.add(0);s.queue.add(1);s.executeCombo()
        assertEquals(13200,s.enemyHp)
        assertEquals(16500,s.targeting.targets.first{it.id==1}.hp)
        s.targeting.damage(3,13000);s.queue.add(0);s.queue.add(1);s.executeCombo()
        assertEquals(1,s.kills);assertEquals(16500,s.enemyHp);assertTrue(s.battle)
    }
    @Test fun projectedHit(){
        val a=TargetMark(1,100f,100f,20f,20f,10f)
        val b=TargetMark(2,300f,100f,20f,20f,20f)
        assertEquals(2,Targeting.hit(listOf(a,b),300f,105f))
        assertNull(Targeting.hit(listOf(a,b),200f,100f))
        assertEquals(1,Targeting.hit(listOf(a,b.copy(x=100f)),100f,100f))
    }
}
