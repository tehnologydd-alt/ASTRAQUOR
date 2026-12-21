package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class VegaStationFlightTest {
    @Test fun stationsAreRealSectorObjectsWithStableNavigation(){
        val system=GalaxyCatalog.get(VegaStations.SECTOR)
        assertEquals(GalaxyOwner.VEKTAR,system.initialOwner)
        assertEquals(VegaStations.bodies,system.stations)
        assertEquals(4,system.stations.size)
        assertEquals(system.planets+system.researchBodies,system.bodies.dropLast(4))
        assertEquals(AltairSystem.stations,GalaxyCatalog.get("Альтаир-7").stations)
        for((index,body) in system.stations.withIndex()){
            val ref=RouteBookmark.body(system.bodies.indexOf(body),system.name)
            assertTrue(ref.valid)
            assertEquals(body,ref.body)
            assertTrue(AltairSystem.isStation(body))
            assertFalse(CelestialApproach.isPlanetEnvelope(body))
            assertEquals(500.0,CelestialApproach.clearance(body),0.0)
            val pose=VegaStations.inspectionPose(index)!!
            assertEquals(6500.0,body.surfaceDistance(pose),.01)
            assertTrue(PlanetRoute().canStart(body,pose,system.name))
            assertTrue(system.stations.filter{it!=body}.all{it.surfaceDistance(pose)>10_000.0})
        }
    }
    @Test fun allStationsProjectSeparateEmissiveSigns(){
        assertEquals(4,VektarStations.holograms.size)
        for((i,sign) in VektarStations.holograms.withIndex()){
            assertTrue(sign.faces.size>100)
            assertTrue(sign.faces.all{it.surface==VektarFleet.Surface.SIRAN_LIGHT})
            assertTrue(sign.faces.any{it.a.y>.6f||it.b.y>.6f||it.c.y>.6f})
            assertTrue(VektarStations.ships[i].faces.any{it.surface==VektarFleet.Surface.STATION_BEAM})
            assertTrue(VektarStations.projectorLayout(i).signY>VektarStations.projectorLayout(i).roof)
        }
    }
    @Test fun everyStationHologramUsesTheOriginalFactionInsignia(){
        for((signs,insignia) in listOf(VektarStations.holograms to VektarInsignia.triangles,
                TargonStations.holograms to TargonInsignia.triangles)){
            assertEquals(4,signs.size)
            fun v(p:VektarInsignia.Point)=Vector3(p.x*.50f,.35f-p.y*.50f,.010f)
            val expected=insignia.map{setOf(v(it.a),v(it.b),v(it.c))}
            for(sign in signs){
                val logo=sign.faces.filter{it.a.z==.010f&&it.b.z==.010f&&it.c.z==.010f}
                assertEquals(expected,logo.map{setOf(it.a,it.b,it.c)})
                assertTrue(logo.all{it.surface==VektarFleet.Surface.SIRAN_LIGHT&&it.normal().z>.99f})
            }
        }
    }
    @Test fun stationCollisionUsesTheRotatedSolidHull(){
        for((i,body) in VegaStations.bodies.withIndex()){
            val ship=VektarStations.ships[i]
            val face=ship.faces.filter{!it.surface.emissive}.maxByOrNull{
                it.b.cpy().sub(it.a).crs(it.c.cpy().sub(it.a)).len2()
            }!!
            val point=face.a.cpy().add(face.b).add(face.c).scl(1f/3f)
            val normal=face.normal()
            val scale=body.radius/ship.radius
            fun world(p:Vector3):FlightMotion.Pose{
                val q=p.cpy().rotate(Vector3.Y,i*37f)
                return FlightMotion.Pose(x=body.x+q.x*scale,y=body.y+q.y*scale,z=body.z+q.z*scale)
            }
            val from=world(point.cpy().mulAdd(normal,.35f))
            val to=world(point.cpy().mulAdd(normal,-.35f))
            assertEquals(body,CelestialApproach.firstIntersection(from,to,listOf(body))?.body)
        }
    }
}
