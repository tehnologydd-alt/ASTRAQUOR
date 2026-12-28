package com.astraquor.game.render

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
    @Test fun loadingEmptyShieldDoesNotPlayCollapse(){
        val s=ShieldField.State()
        assertEquals(0f,s.update(0,100,.05f,true).alpha,.001f)
    }
}
