package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class TargonFleetTest {
    @Test fun sixIndustrialClassesWithCompleteMarksAndAftEngines(){
        val ships=TargonFleet.ships
        assertEquals(listOf("Штурмовик","Канонерка","Эсминец","Корвет","Крейсер","Линкор"),ships.map{it.name})
        assertEquals(listOf(2,2,3,4,4,6),ships.map{it.nozzles.size})
        assertTrue(ships.zipWithNext().all{it.first.lengthMeters<it.second.lengthMeters&&it.first.radius<it.second.radius})
        ships.forEach{ship->
            assertEquals(TargonInsignia.triangles.size,ship.faces.count{it.surface==VektarFleet.Surface.MARK})
            assertTrue(ship.nozzles.all{it.z<0f&&it.radius>0f})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.TARGON_ENGINE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.TARGON_OCHRE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.FASTENER})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE||it.surface==VektarFleet.Surface.SIRAN_ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
        }
    }
    @Test fun enginesAreIntegratedIntoArmoredStern(){
        val lengths=listOf(3.4f,4.4f,5.9f,7.0f,8.8f,10.8f)
        TargonFleet.ships.forEachIndexed{i,ship->
            val rear=-lengths[i]*.50f
            val vertices=ship.faces.flatMap{listOf(it.a,it.b,it.c)}
            assertTrue("No projecting nacelles: "+ship.name,vertices.minOf{it.z}>=rear-.001f)
            assertTrue(ship.nozzles.all{kotlin.math.abs(it.z-rear)<.02f})
            val cores=ship.faces.filter{it.surface==VektarFleet.Surface.TARGON_ENGINE}
            ship.nozzles.forEach{n->
                assertTrue(cores.any{f->listOf(f.a,f.b,f.c).any{v->
                    kotlin.math.abs(v.x-n.x)<n.radius&&kotlin.math.abs(v.y-n.y)<n.radius&&v.z>n.z
                }})
            }
        }
    }
    @Test fun industrialMaterialAndRecessedBow(){
        val tile=TargonArmor.pixels
        assertEquals(512*512,tile.size)
        assertTrue(tile.any{it ushr 24<70})
        assertTrue(tile.any{it ushr 24>180})
        assertTrue(TargonArmor.applies(VektarFleet.Surface.TARGON_OCHRE))
        assertFalse(TargonArmor.applies(VektarFleet.Surface.MARK))
        val lengths=listOf(3.4f,4.4f,5.9f,7.0f,8.8f,10.8f)
        TargonFleet.ships.forEachIndexed{i,ship->
            val bow=ship.faces.filter{it.a.z>lengths[i]*.44f&&it.b.z>lengths[i]*.44f&&it.c.z>lengths[i]*.44f}
            assertTrue(bow.any{it.surface==VektarFleet.Surface.DARK})
            assertTrue(bow.any{it.surface==VektarFleet.Surface.TARGON_LIGHT})
        }
    }
    @Test fun trialRetainsTargonSelection(){
        val t=FleetTrial();t.start(2);t.next();t.restart()
        assertEquals(2,t.snapshot()!!.faction)
        assertEquals(0,t.snapshot()!!.index)
        assertSame(TargonFleet.ships,RaceFleet.ships(2))
        assertFalse(RaceFleet.supported(3))
    }
}
