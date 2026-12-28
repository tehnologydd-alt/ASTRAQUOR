package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.VektarFleet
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
    @Test fun independentRechargeAndTargetAssignment(){
        val r=TurretRig()
        val targets=listOf(TurretRig.Candidate(1,Vector3(0f,30f,35f),2000f),
            TurretRig.Candidate(2,Vector3(6f,30f,35f),2000f))
        repeat(25){r.advanceAssigned(targets,null,.1f)}
        assertEquals(1,r.snapshot[0].targetId)
        assertEquals(2,r.snapshot[1].targetId)
        assertNotNull(r.fireSlot(0,1,2000f,1250))
        assertNull(r.fireSlot(0,1,2000f,1250))
        assertNotNull(r.fireSlot(1,2,2000f,1250))
        assertTrue(r.cooldowns[0]>0f&&r.cooldowns[1]>0f)
        repeat(30){r.advanceAssigned(targets,2,.1f)}
        assertTrue(r.snapshot.all{it.targetId==2})
        assertEquals(0f,r.cooldowns[0],.0001f)
    }
    @Test fun automaticFallbackWhenFocusedTargetCannotBeEngaged(){
        val r=TurretRig()
        val near=TurretRig.Candidate(930001,Vector3(0f,5f,35f),2000f)
        val unreachable=TurretRig.Candidate(930000,Vector3(0f,5f,600f),60000f)
        val candidates=listOf(unreachable,near)
        // Manual focus deliberately remains strict.
        repeat(30){r.advanceAssigned(candidates,unreachable.id,.1f)}
        assertFalse(r.alignedFor(near.id))
        // Automatic fire prioritizes the focused target only where it can shoot.
        repeat(30){r.advanceAssigned(candidates,unreachable.id,.1f,allowFallback=true)}
        assertTrue(r.alignedFor(near.id))
        assertNotNull(r.fireAt(near.id,near.distance,10000))
        // Off remains off even with fallback enabled.
        MountClass.values().forEach{r.setRole(it,TurretRig.Role.OFF)}
        repeat(30){r.advanceAssigned(candidates,unreachable.id,.1f,allowFallback=true)}
        assertFalse(r.alignedFor(near.id))
        assertNull(r.fireAt(near.id,near.distance,10000))
    }
    @Test fun occludedMountSelectsAnotherContactIndependently(){
        val wall=listOf(
            VektarFleet.Face(Vector3(-1.5f,-3f,4f),Vector3(1.5f,-3f,4f),Vector3(1.5f,3f,4f),VektarFleet.Surface.HULL),
            VektarFleet.Face(Vector3(-1.5f,-3f,4f),Vector3(1.5f,3f,4f),Vector3(-1.5f,3f,4f),VektarFleet.Surface.HULL))
        val hull=VektarFleet.Ship("test",10,wall,10f,emptyList())
        val mounts=listOf(VektarFleet.Hardpoint("a",0f,0f,0f,.5f),
            VektarFleet.Hardpoint("b",8f,0f,0f,.5f))
        val r=TurretRig(mounts,hull)
        val primary=TurretRig.Candidate(1,Vector3(0f,.12f,30f),2000f)
        val alternate=TurretRig.Candidate(2,Vector3(-30f,.12f,0f),2000f)
        repeat(40){r.advanceAssigned(listOf(primary,alternate),primary.id,.1f,allowFallback=true)}
        assertEquals(alternate.id,r.snapshot[0].targetId)
        assertEquals(primary.id,r.snapshot[1].targetId)
        assertNotNull(r.fireSlot(0,alternate.id,alternate.distance,10000))
        assertNotNull(r.fireSlot(1,primary.id,primary.distance,10000))
        repeat(40){r.advanceAssigned(listOf(primary),primary.id,.1f,allowFallback=true)}
        assertNull(r.snapshot[0].targetId)
        assertNull(r.fireSlot(0,primary.id,primary.distance,10000))
    }
    @Test fun depressionLimit(){
        val r=TurretRig()
        repeat(30){r.advance(1,Vector3(0f,-40f,0f),.1f)}
        assertFalse(r.alignedFor(1))
        assertTrue(r.snapshot.all{it.pitch>=TurretRig.MIN_PITCH})
        assertEquals(-2f,TurretRig.wrap(358f),.001f)
    }
}
