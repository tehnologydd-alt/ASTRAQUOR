package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class TargetNavigationTest{
    @Test fun directionsAndRear(){
        assertEquals(-1f,TargetNavigation.bearing(-5f,0f,1f).x,.001f)
        assertEquals(1f,TargetNavigation.bearing(5f,0f,-1f).x,.001f)
        assertEquals(-1f,TargetNavigation.bearing(0f,5f,1f).y,.001f)
        assertEquals(1f,TargetNavigation.bearing(0f,-5f,1f).y,.001f)
        val rear=TargetNavigation.bearing(0f,0f,-1f)
        assertTrue(rear.rear);assertEquals(1f,rear.y,.001f)
    }
    @Test fun edgeMarksAreInSafeAreaAndSelectable(){
        val left=TargetMark(1,0f,0f,0f,0f,10f,true,-1f,0f)
        val right=left.copy(id=2,dx=1f)
        val marks=TargetNavigation.layout(listOf(left,right),700f,260f,1f,30f,2)
        assertEquals(2,marks.size)
        assertEquals(2,marks.first().id)
        assertEquals(634f,marks.first().x,.001f)
        assertEquals(66f,marks.last().x,.001f)
        assertEquals(2,Targeting.hit(marks,634f,140f))
    }
    @Test fun overlappingDirectionsSeparate(){
        val a=TargetMark(1,0f,0f,0f,0f,10f,true,0f,-1f)
        val marks=TargetNavigation.layout(listOf(a,a.copy(id=2)),700f,260f,1f,30f,1)
        assertEquals(2,marks.size)
        assertTrue(kotlin.math.abs(marks[0].x-marks[1].x)>=119f)
        assertTrue(marks.all{it.edge})
    }
    @Test fun visibleTargetStaysAtProjectedPosition(){
        val a=TargetMark(1,350f,120f,20f,20f,10f)
        assertEquals(a,TargetNavigation.layout(listOf(a),700f,260f,1f,30f,1).single())
    }
}
