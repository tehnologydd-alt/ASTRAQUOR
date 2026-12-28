package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AsteroidModelTest{
    @Test fun matteMaterialsHaveOnlyLocalizedMineralHighlights(){
        for(mineral in 0 until 6){
            assertEquals(0f,AsteroidModel.mineralGloss(mineral,true,1f),0f)
            assertTrue(AsteroidModel.mineralGloss(mineral,false,.5f)<.005f)
            assertTrue(AsteroidModel.mineralGloss(mineral,false,1f) in .04f.. .08f)
            assertTrue(AsteroidModel.mineralGloss(mineral,false,.75f)<AsteroidModel.mineralGloss(mineral,false,1f))
        }
        assertEquals(1f,AsteroidModel.reliefLighting(0f,0f),0f)
        assertTrue(AsteroidModel.reliefLighting(1f,-1f)<=1.28f)
        assertTrue(AsteroidModel.reliefLighting(-1f,1f)>=.62f)
    }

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
    @Test fun nearbySurfacePointsDoNotFormSpikes(){
        for(id in 0 until 12)for(i in 0 until 120){
            val y=1f-2f*(i+.5f)/120
            val r=sqrt(1-y*y);val angle=i*2.3999632f
            val d=Vector3(r*cos(angle),y,r*sin(angle))
            val tangent=Vector3(0f,1f,0f).crs(d).nor()
            val neighbour=d.cpy().mulAdd(tangent,.025f).nor()
            assertTrue(abs(AsteroidModel.radial(d,id)-AsteroidModel.radial(neighbour,id))<.06f)
        }
    }
    @Test fun differentDepositsHaveDifferentSilhouettes(){
        val d=Vector3(.4f,.7f,.5f).nor()
        val values=(0 until 12).map{AsteroidModel.radial(d,it)}
        assertTrue(values.toSet().size>6)
    }
}
