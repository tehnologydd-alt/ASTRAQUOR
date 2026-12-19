package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class VektarFleetTest {
    private data class Bounds(val span:Float,val length:Float,val tail:Float)
    private fun bounds(ship:VektarFleet.Ship):Bounds{
        val vertices=ship.faces.flatMap{listOf(it.a,it.b,it.c)}
        return Bounds(vertices.maxOf{it.x}-vertices.minOf{it.x},
            vertices.maxOf{it.z}-vertices.minOf{it.z},vertices.minOf{it.z})
    }
    @Test fun lightShipsHaveDistinctProportions(){
        val (scout,fighter,interceptor)=VektarFleet.ships.take(3).map{bounds(it)}
        assertTrue(scout.span/scout.length<.40f)
        assertTrue(fighter.span/fighter.length>.60f)
        assertTrue(interceptor.length>fighter.length*1.15f)
        assertTrue(interceptor.span/interceptor.length in .38f..0.54f)
        assertTrue(interceptor.tail<fighter.tail-.4f)
    }
    @Test fun capitalShipsProgressInMassAndDetail(){
        val ships=VektarFleet.ships.drop(3)
        val sizes=ships.map{bounds(it)}
        assertTrue(sizes.zipWithNext().all{it.first.span<it.second.span&&it.first.length<it.second.length})
        val heights=ships.map{ship->ship.faces.flatMap{listOf(it.a,it.b,it.c)}.maxOf{it.y}}
        assertTrue(heights.zipWithNext().all{it.first<it.second})
        val counts=ships.map{ship->ship.faces.count{it.surface==VektarFleet.Surface.ENGINE}}
        assertTrue(counts.zipWithNext().all{it.first<it.second})
        assertTrue(ships.zipWithNext().all{it.first.faces.size<it.second.faces.size})
    }
    @Test fun wingedInsigniaIsSharedByAllShips(){
        assertTrue(VektarInsignia.triangles.size>12)
        VektarFleet.ships.forEach{ship->
            val mark=ship.faces.filter{it.surface==VektarFleet.Surface.MARK}
            assertTrue(mark.size>20)
            val vertices=mark.flatMap{listOf(it.a,it.b,it.c)}
            assertTrue(vertices.minOf{it.x}<0f&&vertices.maxOf{it.x}>0f)
        }
    }
    @Test fun whiteHullMarkAndPanelJoints(){
        assertEquals(0xffffff,VektarFleet.Surface.MARK.rgb)
        assertEquals(0xffff656c.toInt(),com.astraquor.game.model.Catalog.factions.first().color)
        VektarFleet.ships.forEach{ship->
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SEAM})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.PLATE_ALT})
        }
    }
    @Test fun engineLightTracksThrustAndRespectsEffects(){
        assertTrue(VektarEngineLight.output(900,0f,true)>VektarEngineLight.output(0,0f,true))
        assertTrue(VektarEngineLight.output(400,1.57f,true)>VektarEngineLight.output(400,-1.57f,true))
        assertEquals(.65f,VektarEngineLight.output(900,0f,false),.0001f)
        for(speed in listOf(-1,0,450,900,2000))for(phase in listOf(-1.57f,0f,1.57f))
            assertTrue(VektarEngineLight.output(speed,phase,true) in 0f..1f)
    }
    @Test fun nozzleAnchorsAndServiceDetails(){
        val expected=listOf(2,2,3,3,4,6)
        VektarFleet.ships.forEachIndexed{i,ship->
            assertEquals(expected[i],ship.nozzles.size)
            assertTrue(ship.nozzles.all{it.z<0f&&it.radius>0f&&it.x.isFinite()&&it.y.isFinite()})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.HATCH})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.VENT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.FASTENER})
        }
        assertTrue(VektarExhaust.length(900,0f)>VektarExhaust.length(0,0f))
        assertTrue(VektarExhaust.length(0,0f)>0f)
    }
    @Test fun allShipsHaveChamferedLitArmorAndEngineCollars(){
        VektarFleet.ships.forEach{ship->
            val side=ship.faces.filter{it.surface==VektarFleet.Surface.SIDE_LIGHT}
            assertTrue(side.isNotEmpty())
            assertTrue(side.any{it.a.x>0f}&&side.any{it.a.x<0f})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.EDGE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIDE_DARK})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.NOZZLE_BAND})
        }
        assertTrue(VektarExhaust.width(900)>VektarExhaust.width(0))
    }
    @Test fun edgeArmorHasMultipleInclinations(){
        VektarFleet.ships.forEach{ship->
            val edge=ship.faces.filter{it.surface==VektarFleet.Surface.EDGE}
            assertTrue(edge.any{it.normal().y>.10f})
            assertTrue(edge.any{kotlin.math.abs(it.normal().x)>.20f})
        }
    }
    @Test fun sixDistinctMeshClasses(){
        val ships=VektarFleet.ships
        assertEquals(6,ships.size)
        assertEquals(6,ships.map{it.name}.distinct().size)
        assertEquals(6,ships.map{it.faces.size}.distinct().size)
        assertTrue(ships.zipWithNext().all{it.first.lengthMeters<it.second.lengthMeters})
        ships.forEach{ship->
            // The original hull budget remains unchanged. The approved
            // articulated turret meshes are accounted for separately.
            val hull=MilitaryArmament.hull(ship)
            assertTrue("${ship.name}: hull triangles=${hull.faces.size}",hull.faces.size in 100..12000)
            val weaponFaces=ship.hardpoints.sumOf{m->
                m.type?.let{ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size}?:0
            }
            assertEquals(weaponFaces,ship.faces.size-hull.faces.size)
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.RED})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.MARK})
        }
    }
}

