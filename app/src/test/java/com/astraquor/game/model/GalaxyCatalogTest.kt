package com.astraquor.game.model

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.sqrt

class GalaxyCatalogTest{
    @Test fun stableCatalogAndOwnershipQuotas(){
        val all=GalaxyCatalog.systems
        assertEquals(100,all.size)
        assertEquals(100,all.map{it.name}.toSet().size)
        assertEquals((0..99).toList(),all.map{it.id})
        assertEquals(listOf("Альтаир-7","Сириус","Вега","Орион","Персей"),all.take(5).map{it.name})
        assertEquals(listOf(28,23,18,13,12,6),GalaxyOwner.values().map{o->all.count{it.initialOwner==o}})
        assertEquals(listOf(50,15,15,10,5,5),SystemType.values().map{type->all.count{it.type==type}})
        assertEquals(AltairSystem.bodies,all.first().bodies)
    }
    @Test fun allSystemsReachableButOnlyNeighbourJumpAllowed(){
        val home=GalaxyCatalog.systems.first().name
        for(system in GalaxyCatalog.systems){
            val route=GalaxyCatalog.route(home,system.name)
            assertTrue(route.isNotEmpty())
            assertEquals(home,route.first().name)
            assertEquals(system.name,route.last().name)
            assertTrue(route.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(a.name,b.name)})
            assertEquals(route.size==2,GalaxyCatalog.canJump(home,system.name))
        }
        assertFalse(GalaxyCatalog.canJump(home,home))
        assertFalse(GalaxyCatalog.canJump(home,"Несуществующая система"))
    }
    @Test fun generatedCelestialBodiesAreSeparated(){
        for(system in GalaxyCatalog.systems.drop(1)){
            assertEquals(if(system.type==SystemType.BINARY)2 else 1,system.objects.count{it.kind.stellar})
            assertTrue(system.objects.size>=3)
            for((i,a) in system.objects.withIndex()){
                assertTrue(a.body.centreDistance>a.body.radius+60_000.0)
                for(b in system.objects.drop(i+1)){
                    val dx=a.body.x-b.body.x;val dy=a.body.y-b.body.y;val dz=a.body.z-b.body.z
                    assertTrue("${system.name}: ${a.body.name} / ${b.body.name}",sqrt(dx*dx+dy*dy+dz*dz)>a.body.radius+b.body.radius+5000.0)
                }
            }
        }
    }
    @Test fun campaignOwnershipDoesNotChangePhysicalLayout(){
        val home=GalaxyCatalog.systems.first()
        val state=GalaxyOwnership()
        assertTrue(state.set(home.id,GalaxyOwner.PIRATE))
        val loaded=GalaxyOwnership();loaded.restore(state.encode())
        assertEquals(GalaxyOwner.PIRATE,loaded.owner(home.name))
        assertEquals(GalaxyOwner.TARGON,home.initialOwner)
        loaded.reset();assertEquals(GalaxyOwner.TARGON,loaded.owner(home.name))
    }
    @Test fun generatedPlanetsAreBookmarkableAndCollisionProtected(){
        val system=GalaxyCatalog.get("Сириус")
        val i=system.objects.indexOfFirst{!it.kind.stellar}
        val ref=RouteBookmark.body(i,system.name)
        assertTrue(ref.valid)
        assertEquals(system.objects[i].body,ref.body)
        assertFalse(RouteBookmark.body(0,system.name).valid)
        val b=system.objects[i].body
        val before=FlightMotion.Pose(x=b.x+b.radius+10000,y=b.y,z=b.z)
        val after=FlightMotion.Pose(x=b.x,y=b.y,z=b.z)
        assertEquals(b,CelestialApproach.firstIntersection(before,after,system.bodies)?.body)
    }
}
