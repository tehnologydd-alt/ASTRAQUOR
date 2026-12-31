package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class JumpArrivalTest{
    @Test fun everySystemStartsAtSafeOuterBoundaryFacingInward(){
        for(system in GalaxyCatalog.systems){
            val origin=GalaxyCatalog.neighbours(system.name).first()
            val p=JumpArrival.pose(origin,system)
            assertEquals(JumpArrival.boundary(system),hypot(p.x,p.z),.001)
            assertTrue(system.bodies.all{it.distance(p)>=it.radius+it.approachClearance+JumpArrival.CLEARANCE-.01})
            assertTrue(system.objects.filter{it.rings}.all{it.body.distance(p)>=it.body.radius*3+JumpArrival.CLEARANCE-.01})
            val bow=FlightAttitude.transformVector(p.rotation(),Vector3(0f,0f,1f))
            assertTrue((bow.x*p.x+bow.z*p.z)/hypot(p.x,p.z)<-.999)
            assertEquals(0,p.speed)
        }
    }
}
