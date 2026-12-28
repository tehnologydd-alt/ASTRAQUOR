package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShipFireClearanceTest {
    private val wall=listOf(
        VektarFleet.Face(Vector3(-1f,-1f,2f),Vector3(1f,-1f,2f),Vector3(1f,1f,2f),VektarFleet.Surface.HULL),
        VektarFleet.Face(Vector3(-1f,-1f,2f),Vector3(1f,1f,2f),Vector3(-1f,1f,2f),VektarFleet.Surface.HULL)
    )
    @Test fun hullBlocksFromEitherSide(){
        assertTrue(ShipFireClearance.segmentBlocked(wall,Vector3(0f,0f,0f),Vector3(0f,0f,10f)))
        assertTrue(ShipFireClearance.segmentBlocked(wall,Vector3(0f,0f,10f),Vector3(0f,0f,0f)))
    }
    @Test fun openLineAndObstacleBehindTargetAreClear(){
        assertFalse(ShipFireClearance.segmentBlocked(wall,Vector3(2f,0f,0f),Vector3(2f,0f,10f)))
        assertFalse(ShipFireClearance.segmentBlocked(wall,Vector3(),Vector3(0f,0f,1f)))
    }
    @Test fun neighboringArticulatedWeaponBlocksAllFamilies(){
        val types=com.astraquor.game.model.TurretType.values()
        for(type in types){
            val shooter=VektarFleet.Hardpoint("a",0f,0f,0f,1f,type)
            val neighbor=VektarFleet.Hardpoint("b",0f,0f,6f,1f,type)
            val body=VektarFleet.Ship("test",10,emptyList(),10f,emptyList())
            val aims=List(2){com.astraquor.game.model.TurretRig.Aim()}
            val tips=MilitaryArmament.muzzleLocal(shooter,0f,0f)
            assertFalse(ShipFireClearance.clear(body,0,listOf(shooter,neighbor),aims,Vector3(0f,0f,100f),tips))
            assertTrue(ShipFireClearance.clear(body,0,listOf(shooter,neighbor.copy(x=10f)),aims,Vector3(0f,0f,100f),tips))
        }
    }
}
