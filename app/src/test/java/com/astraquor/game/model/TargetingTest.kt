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
        t.select(2);assertTrue(t.damage(2,33000));assertNull(t.manualId)
        assertEquals(1,t.selected?.id);assertFalse(t.select(2))
    }
    @Test fun comboDamagesOnlySelected(){
        val s=GameState();s.beginBattle();s.combat.automatic=false;s.targeting.select(3)
        // Without the launcher module the legacy combo must not conjure a missile.
        s.queue.add(0);s.queue.add(1);s.executeCombo()
        assertEquals(31800,s.enemyHp)
        assertEquals(8,s.missileCells.count{it!=null})
        assertFalse(s.combat.missiles.busy)
        assertEquals(33000,s.targeting.targets.first{it.id==1}.hp)

        s.installed[1]=true
        s.queue.add(0);s.queue.add(1);s.executeCombo()
        assertEquals(30600,s.enemyHp)
        assertEquals(7,s.missileCells.count{it!=null})
        assertTrue(s.combat.missiles.busy)
        assertTrue(s.queue.isEmpty())
        // The missile damage is delayed and cannot follow the next selected target.
        assertTrue(s.targeting.select(1))
        repeat(140){s.combat.advance(s,.1f)}
        assertEquals(26400,s.targeting.targets.first{it.id==3}.hp)
        assertEquals(33000,s.targeting.targets.first{it.id==1}.hp)
        assertEquals(33000,s.targeting.targets.first{it.id==2}.hp)
        assertEquals(8,s.missileCells.count{it!=null})
        assertEquals(23,s.missileTotal(MissileType.STANDARD))

        assertTrue(s.targeting.select(3))
        s.targeting.damage(3,s.enemyHp-1000)
        s.queue.add(0);s.executeCombo()
        assertEquals(1,s.kills);assertEquals(33000,s.enemyHp);assertTrue(s.battle)
    }
    @Test fun projectedHit(){
        val a=TargetMark(1,100f,100f,20f,20f,10f)
        val b=TargetMark(2,300f,100f,20f,20f,20f)
        assertEquals(2,Targeting.hit(listOf(a,b),300f,105f))
        assertNull(Targeting.hit(listOf(a,b),200f,100f))
        assertEquals(1,Targeting.hit(listOf(a,b.copy(x=100f)),100f,100f))
    }
}
