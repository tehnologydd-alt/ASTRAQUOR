package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class DroneGeometryTest {
    @Test fun bothMeshesHaveDistinctDetailAndTwoEngines(){
        for(m in listOf(DroneGeometry.mining,DroneGeometry.scout)){
            assertTrue(m.faces.size>900)
            assertEquals(2,m.nozzles.size)
            assertTrue(m.nozzles[0].x*m.nozzles[1].x<0)
            assertTrue(m.faces.any{it.surface==VektarFleet.Surface.ARKON_ORANGE})
            assertTrue(m.faces.any{it.surface==VektarFleet.Surface.MARK})
            assertTrue(m.faces.all{it.normal().len2()>.99f})
        }
    }
    @Test fun drillsAndScoutNoseHaveDifferentSilhouettes(){
        val m=DroneGeometry.mining.faces.flatMap{listOf(it.a,it.b,it.c)}
        val s=DroneGeometry.scout.faces.flatMap{listOf(it.a,it.b,it.c)}
        assertTrue(m.any{it.x>3f&&it.z>7f})
        assertTrue(m.any{it.x< -3f&&it.z>7f})
        assertTrue(s.filter{it.z>4.7f}.all{kotlin.math.abs(it.x)<.8f})
    }
}
