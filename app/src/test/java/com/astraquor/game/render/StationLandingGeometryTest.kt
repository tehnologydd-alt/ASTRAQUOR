package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class StationLandingGeometryTest {
    @Test fun allFactionsHaveIndependentWhiteGuidesAndPermanentSigns(){
        val fleets=listOf(TargonStations.ships,VektarStations.ships,SiranStations.ships,EliorStations.ships)
        for(fleet in fleets)for((kind,ship) in fleet.withIndex()){
            val hangars=StationPortLayout.hangars(kind,-1f).size*2
            val expected=(1..hangars).flatMap{listOf(StationGuide(true,it),StationGuide(true,it,true))}+
                (1..4).map{StationGuide(false,it)}
            val guides=ship.faces.mapNotNull{it.stationGuide}.toSet()
            assertEquals(expected.toSet(),guides)
            assertTrue(ship.faces.filter{it.stationGuide!=null}.all{it.surface==VektarFleet.Surface.MARK})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.MARK&&it.stationGuide==null})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.STATION_ENTRY&&it.stationGuide==null})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.STATION_EXIT&&it.stationGuide==null})
            // Eight lanterns now span 3 times the previous .52-unit length.
            // Only the external approach strip is sampled (internal floor lights excluded).
            val h=StationPortLayout.hangars(kind,-1f).first()
            val lip=h.z+h.depth*.5f+.018f
            val outer=ship.faces.filter{it.stationGuide==StationGuide(true,1)}.flatMap{listOf(it.a,it.b,it.c)}
                .filter{it.z>lip}
            val positions=outer.map{it.z}.distinct().sorted()
            assertTrue(positions.isNotEmpty())
            assertEquals(lip+8*.195f+.035f*.5f,positions.last(),.002f)
            val last=positions.last()
            assertTrue(positions.any{abs(it-(last-.195f))<.002f})
            assertFalse(positions.any{abs(it-(last-.065f))<.002f})
            // External docks extend three times farther too, outside the old physical envelope.
            val dock=StationPortLayout.piers(kind,-1f).first()
            val target=-(1.1f+dock.length+.145f)
            val minX=ship.faces.filter{it.stationGuide==StationGuide(false,1)}.flatMap{listOf(it.a,it.b,it.c)}.minOf{it.x}
            assertEquals(target-8*.225f-.038f*.5f,minX,.002f)
        }
    }
    @Test fun eliorOvalPreservesClearanceAndHasNoSolidEndCaps(){
        for((kind,body) in OrionStations.bodies.withIndex()){
            val ship=EliorStations.ships[kind]
            val scale=body.radius/ship.radius
            for(side in listOf(-1f,1f))for(h in StationPortLayout.hangars(kind,side)){
                val oval=StationPortLayout.eliorOval(h.width,h.height)
                val dx=h.width*.5f/oval.innerX;val dy=h.height*.5f/oval.innerY
                assertTrue(dx*dx+dy*dy<1f)
                fun world(x:Float,y:Float,z:Float):FlightMotion.Pose{
                    val p=Vector3(x,y,z).rotate(Vector3.Y,kind*37f)
                    return FlightMotion.Pose(x=body.x+p.x*scale,y=body.y+p.y*scale,z=body.z+p.z*scale)
                }
                // Sample the central route and the four corners of the
                // usable passage. An opaque end cap or intrusive wall fails.
                for(x in listOf(-.40f,0f,.40f))for(y in listOf(-.37f,0f,.37f)){
                    val from=world(h.x+h.width*x,h.y+h.height*y,h.z+h.depth*.5f+.025f)
                    val to=world(h.x+h.width*x,h.y+h.height*y,h.z-h.depth*.5f-.025f)
                    val hit=CelestialApproach.firstIntersection(from,to,listOf(body))
                    assertNull("Station $kind passage at (${h.x+h.width*x}, ${h.y+h.height*y}) obstructed at fraction ${hit?.fraction}",hit)
                }
            }
        }
    }
}
