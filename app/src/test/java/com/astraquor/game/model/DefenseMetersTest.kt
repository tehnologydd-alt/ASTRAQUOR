package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class DefenseMetersTest {
    @Test fun armorAndHullShareOneCapacity(){
        assertEquals(1f,DefenseMeters.hullArmor(100f,100,50,50),.001f)
        assertEquals(2f/3f,DefenseMeters.hullArmor(100f,100,0,50),.001f)
        assertEquals(.5f,DefenseMeters.hullArmor(50f,100,0,0),.001f)
        assertEquals(0f,DefenseMeters.hullArmor(-1f,100,-1,50),.001f)
    }
    @Test fun absentShieldDiffersFromDepletedShield(){
        assertNull(DefenseMeters.shield(0,0))
        assertEquals(0f,DefenseMeters.shield(0,100)!!,.001f)
        assertEquals(.5f,DefenseMeters.shield(50,100)!!,.001f)
    }
}
