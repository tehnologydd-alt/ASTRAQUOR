package com.astraquor.game.model
import com.astraquor.game.render.ViewLook
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
class CameraOrbitTest{
    @Test fun fullRotationAndShortestArc(){
        assertEquals(-170f,ViewLook.wrap(190f),.001f)
        assertEquals(170f,ViewLook.wrap(-190f),.001f)
        val next=ViewLook.approachOrbit(179f,-179f,.03f)
        assertTrue(kotlin.math.abs(ViewLook.wrap(next-179f))<2f)
        assertTrue(ViewLook.wrap(next-179f)>0)
        var yaw=0f
        repeat(30){yaw=ViewLook.orbitStep(yaw,1f,.1f)}
        assertEquals(0f,yaw,.001f)
    }
    @Test fun elevationAndOffset(){
        assertEquals(50f,ViewLook.elevation(90f),0f)
        assertEquals(-50f,ViewLook.elevation(-90f),0f)
        assertEquals(-10f,ViewLook.elevation(-10f),0f)
        assertTrue(ViewLook.orbitOffset(Vector3(),10f,0f,-50f).y<0f)
        assertEquals(35f,ViewLook.elevation(Float.NaN),0f)
        val stern=ViewLook.orbitOffset(Vector3(),10f,0f,35f)
        val bow=ViewLook.orbitOffset(Vector3(),10f,180f,35f)
        assertTrue(stern.z<0f);assertTrue(bow.z>0f)
        assertEquals(10f,bow.len(),.001f)
        assertEquals(10f,stern.len(),.001f)
        assertTrue(ViewLook.orbitOffset(Vector3(),10f,0f,50f).y>stern.y)
    }
}
