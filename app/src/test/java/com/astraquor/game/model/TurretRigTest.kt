package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
class TurretRigTest{
    @Test fun separateMountsAndGeometry(){
        assertEquals(9,ArkonM7.flightHull.hardpoints.size)
        assertEquals(ArkonM7.ship.hardpoints,ArkonM7.flightHull.hardpoints)
        assertTrue(ArkonM7.flightHull.faces.size<ArkonM7.ship.faces.size)
        assertTrue(ArkonM7.turretHead.faces.isNotEmpty())
        assertTrue(ArkonM7.turretBarrels.faces.isNotEmpty())
    }
    @Test fun slewAndLockBeforeShot(){
        val r=TurretRig()
        val target=Vector3(28f,4f,0f)
        r.advance(5,target,.1f)
        assertFalse(r.alignedFor(5));assertTrue(r.shot(5).isEmpty())
        repeat(20){r.advance(5,target,.1f)}
        assertTrue(r.alignedFor(5));assertTrue(r.shot(6).isEmpty())
        val tips=r.shot(5)
        assertEquals(r.lastFired!!.mount.barrels,tips.size)
        assertTrue(tips.size>=2)
        assertNotEquals(tips[0],tips[1])
        assertTrue(r.shot(5)!=tips)
    }
    @Test fun depressionLimit(){
        val r=TurretRig()
        repeat(30){r.advance(1,Vector3(0f,-40f,0f),.1f)}
        assertFalse(r.alignedFor(1))
        assertTrue(r.snapshot.all{it.pitch>=TurretRig.MIN_PITCH})
        assertEquals(-2f,TurretRig.wrap(358f),.001f)
    }
}
