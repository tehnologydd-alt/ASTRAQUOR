package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class SiriusStationFlightTest {
    @Test fun stationsAreRealSectorObjectsWithStableNavigation(){
        val system=GalaxyCatalog.get(SiriusStations.SECTOR)
        assertEquals(GalaxyOwner.SIRAN,system.initialOwner)
        assertEquals(SiriusStations.bodies,system.stations)
        assertEquals(4,system.stations.size)
        assertEquals(system.planets+system.researchBodies,system.bodies.dropLast(4))
        for((i,body) in system.stations.withIndex()){
            val ref=RouteBookmark.body(system.bodies.indexOf(body),system.name)
            assertTrue(ref.valid)
            assertEquals(body,ref.body)
            assertTrue(AltairSystem.isStation(body))
            assertFalse(CelestialApproach.isPlanetEnvelope(body))
            assertEquals(500.0,CelestialApproach.clearance(body),0.0)
            val pose=SiriusStations.inspectionPose(i)!!
            assertEquals(6500.0,body.surfaceDistance(pose),.01)
            assertTrue(PlanetRoute().canStart(body,pose,system.name))
            assertTrue(system.stations.filter{it!=body}.all{it.surfaceDistance(pose)>10000.0})
        }
    }
    @Test fun eachSiranStationHasDistinctRoundedHullAndCertifiedPorts(){
        val models=SiranStations.ships
        assertEquals(4,models.size)
        assertEquals(4,models.map{it.faces.size}.toSet().size)
        val samples=listOf(TrafficHull(28,20.0,8.0),TrafficHull(140,50.0,25.0),TrafficHull(380,130.0,70.0),TrafficHull(620,220.0,120.0))
        for((i,ship) in models.withIndex()){
            assertTrue(ship.name.contains("Сиранов"))
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.CS_HULL})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.CS_PLATE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIRAN_LIGHT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.STATION_BEAM})
            assertTrue(ship.faces.none{it.surface==VektarFleet.Surface.CV_RED||it.surface==VektarFleet.Surface.STATION_YELLOW})
            assertTrue(SiranStations.preview(i).faces.size<ship.faces.size)
            val ports=SiranStations.ports(i)
            for(size in ShipSizeClass.values()){
                assertEquals(if(size.internal&&i<2)1 else 2,ports.count{it.size==size})
            }
            for(port in ports){
                assertTrue(port.accepts(samples[port.size.ordinal]))
                if(port.size.internal)assertTrue(port.approach.distance(port.departure)>port.length)
            }
        }
    }
    @Test fun projectorUsesCanonicalFactionEmblem(){
        fun p(p:VektarInsignia.Point)=Vector3(p.x*.50f,.35f-p.y*.50f,.010f)
        val expected=SiranInsignia.triangles.map{setOf(p(it.a),p(it.b),p(it.c))}
        for((i,sign) in SiranStations.holograms.withIndex()){
            val logo=sign.faces.filter{it.a.z==.010f&&it.b.z==.010f&&it.c.z==.010f}
            assertEquals(expected,logo.map{setOf(it.a,it.b,it.c)})
            assertTrue(logo.all{it.surface==VektarFleet.Surface.SIRAN_LIGHT&&it.normal().z>.99f})
            assertTrue(SiranStations.projectorLayout(i).signY>SiranStations.projectorLayout(i).roof)
        }
    }
    @Test fun stationCollisionUsesTheRotatedSolidHull(){
        for((i,body) in SiriusStations.bodies.withIndex()){
            val ship=SiranStations.ships[i]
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
