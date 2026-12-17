package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AsteroidModelTest{
    @Test fun variedFracturedShapesStayWithinCollisionRadius(){
        for(id in 0 until 12){
            val values=(0 until 240).map{i->
                val y=1f-2f*(i+.5f)/240
                val r=sqrt(1-y*y);val a=i*2.3999632f
                val d=Vector3(r*cos(a),y,r*sin(a))
                val v=AsteroidModel.radial(d,id)
                assertTrue(v.isFinite()&&v in .29f..1f)
                assertEquals(v,AsteroidModel.radial(d,id),0f)
                v
            }
            assertTrue("Rock "+id+" must not be nearly spherical",values.maxOrNull()!!-values.minOrNull()!!>.22f)
        }
    }
    @Test fun differentDepositsHaveDifferentSilhouettes(){
        val d=Vector3(.4f,.7f,.5f).nor()
        val values=(0 until 12).map{AsteroidModel.radial(d,it)}
        assertTrue(values.toSet().size>6)
    }
}
