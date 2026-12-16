package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class EliorFleetTest {
    @Test fun sixCurvedShipsWithVioletEnginesAndWhiteMarks(){
        val ships=EliorFleet.ships
        assertEquals(com.astraquor.game.model.Catalog.factions[3].classes,ships.map{it.name})
        assertTrue(ships.zipWithNext().all{it.first.radius<it.second.radius&&it.first.lengthMeters<it.second.lengthMeters})
        for(ship in ships){
            assertEquals(2,ship.nozzles.size)
            assertTrue(ship.nozzles.all{it.z<0f&&it.radius>0f})
            assertTrue(ship.faces.count{it.surface==VektarFleet.Surface.MARK}>100)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_LIGHT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
            assertTrue(ship.faces.count{it.surface==VektarFleet.Surface.ELIOR_HULL}>1000)
        }
    }
    @Test fun heavyShipsHaveBilateralFieldNodesAndLayeredShells(){
        EliorFleet.ships.drop(2).forEach{ship->
            for(side in listOf(-1,1)){
                assertTrue(ship.faces.count{f->f.surface==VektarFleet.Surface.ELIOR_LIGHT&&
                    f.normal().x*side>.98f&&f.a.x*side>0f&&f.b.x*side>0f&&f.c.x*side>0f}>80)
            }
            assertTrue(ship.faces.count{it.surface==VektarFleet.Surface.ELIOR_PLATE}>1000)
        }
        // Triangle count is a tessellation detail, not a measure of the
        // silhouette. Verify the actual raised bilateral capital-ship armor.
        val ships=EliorFleet.ships
        for((index,height) in listOf(4 to 1.76f,5 to 2.18f)){
            val threshold=height*(if(index==4).76f else .85f)
            for(side in listOf(-1,1)){
                val raised=ships[index].faces.count{f->
                    f.surface==VektarFleet.Surface.ELIOR_PLATE&&
                        listOf(f.a,f.b,f.c).all{v->v.y>threshold&&v.x*side>0f}
                }
                assertTrue("Raised dorsal armor: "+ships[index].name+" side "+side,raised>24)
            }
        }
        assertTrue(ships.last().faces.size>ships.first().faces.size)
    }
    @Test fun silhouettesHaveDistinctProportionsAndSweptCrescents(){
        val ships=EliorFleet.ships
        val extents=ships.map{ship->
            val v=ship.faces.flatMap{listOf(it.a,it.b,it.c)}
            val width=v.maxOf{it.x}-v.minOf{it.x}
            val length=v.maxOf{it.z}-v.minOf{it.z}
            val height=v.maxOf{it.y}-v.minOf{it.y}
            Triple(width/length,height/length,v.minOf{it.y})
        }
        assertTrue(extents[1].first>extents[0].first)
        assertTrue(extents[5].second>extents[2].second)
        assertTrue(ships.drop(2).all{ship->ship.faces.any{f->
            f.surface==VektarFleet.Surface.ELIOR_DARK&&f.a.y<-.2f&&f.a.z<0f
        }})
    }
    @Test fun longerCapitalHullsAndEquipmentSockets(){
        val lengths=floatArrayOf(7.9f*1.10f,9.9f*1.12f,12f*1.14f)
        EliorFleet.ships.drop(3).forEachIndexed{i,ship->
            val maxZ=ship.faces.maxOf{maxOf(it.a.z,it.b.z,it.c.z)}
            assertTrue(maxZ>lengths[i]*.55f)
        }
        EliorFleet.ships.forEach{ship->
            assertTrue("Weapon sockets: "+ship.name,ship.hardpoints.size>=2)
            assertEquals(ship.hardpoints.size,ship.hardpoints.map{it.id}.distinct().size)
            assertTrue(ship.hardpoints.all{it.radius>0f&&it.y.isFinite()})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_MOUNT})
            assertTrue("Cooling grilles: "+ship.name,ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_VENT})
        }
        assertEquals(1024*1024,EliorArmor.pixels.size)
        assertTrue(EliorArmor.pixels.any{it ushr 24<80})
        assertTrue(EliorArmor.pixels.any{it ushr 24>190})
        assertFalse(EliorArmor.applies(VektarFleet.Surface.MARK))
    }
    @Test fun fourthRaceSelectedInTrial(){
        assertSame(EliorFleet.ships,RaceFleet.ships(3))
        val trial=FleetTrial();trial.start(3);trial.next();trial.restart()
        assertEquals(3,trial.snapshot()!!.faction)
        assertEquals(0,trial.snapshot()!!.index)
    }
}
