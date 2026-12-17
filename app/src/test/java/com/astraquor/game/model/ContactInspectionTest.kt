package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class ContactInspectionTest{
    @Test fun inspectsEitherSideButNotHiddenContacts(){
        val ally=TargetMark(2000,40f,40f,8f,8f,2f,allied=true,faction=4,hullFraction=.5f)
        val enemy=TargetMark(1,90f,40f,8f,8f,3f)
        val edge=TargetMark(2,40f,40f,20f,20f,1f,edge=true)
        val marks=listOf(ally,enemy,edge)
        assertEquals(ally,Targeting.inspect(marks,40f,40f))
        assertEquals(enemy,Targeting.inspect(marks,90f,40f))
        assertNull(Targeting.inspect(marks,0f,0f))
        assertNull(Targeting.hit(listOf(ally),40f,40f))
    }
    @Test fun tapPaddingHelpsSmallFrames(){
        val a=TargetMark(2000,40f,40f,5f,5f,2f,allied=true)
        assertEquals(a,Targeting.inspect(listOf(a),49f,40f,5f))
        assertNull(Targeting.inspect(listOf(a),49f,40f))
    }
}
