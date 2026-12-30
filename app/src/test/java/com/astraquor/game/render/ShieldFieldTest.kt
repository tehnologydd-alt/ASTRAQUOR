package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class ShieldFieldTest {
    @Test fun fieldShowsWeakeningAndDisappearsAfterBreak(){
        val s=ShieldField.State()
        assertEquals(0f,s.update(100,100,.05f).alpha,.001f)
        val weak=s.update(30,100,.05f).alpha
        val critical=s.update(5,100,.05f).alpha
        assertTrue(weak>0f);assertTrue(critical>weak)
        assertTrue(s.update(0,100,.05f).alpha>0f)
        repeat(12){s.update(0,100,.05f)}
        assertEquals(0f,s.update(0,100,.05f).alpha,.001f)
        assertTrue(s.update(10,100,.05f).alpha>0f)
        assertEquals(0f,s.update(100,100,.05f).alpha,.001f)
    }
    @Test fun healthyShieldGlowsDuringRadiationAndSettles(){
        val state=ShieldField.State()
        val lit=state.update(100,100,.1f,radiation=.8f)
        assertTrue(lit.alpha>.1f)
        assertTrue(lit.stress>.1f)
        repeat(50){state.update(100,100,.1f)}
        assertTrue(state.update(100,100,.1f).alpha<.01f)
    }
    @Test fun currentsTravelAcrossTheShell(){
        val state=ShieldField.State()
        val low=state.update(8,100,.05f)
        assertTrue(low.stress>.7f)
        val p=Vector3(1f,0f,0f)
        val q=Vector3(0f,0f,1f)
        val atP=ShieldField.sample(p,low)
        assertNotEquals(atP,ShieldField.sample(q,low))
        repeat(8){state.update(8,100,.05f)}
        val later=state.update(8,100,.05f)
        assertNotEquals(atP,ShieldField.sample(p,later))
        for(d in ShieldField.directions){
            val sample=ShieldField.sample(d,later)
            assertTrue(sample.coverage in 0f..1f)
            assertTrue(sample.current in 0f..1f)
        }
        val collapse=state.update(0,100,.05f)
        assertTrue(collapse.breaking);assertTrue(collapse.alpha>0f)
        repeat(12){state.update(0,100,.05f)}
        assertFalse(state.update(0,100,.05f).breaking)
    }
    @Test fun loadingEmptyShieldDoesNotPlayCollapse(){
        val s=ShieldField.State()
        assertEquals(0f,s.update(0,100,.05f,true).alpha,.001f)
    }
}
