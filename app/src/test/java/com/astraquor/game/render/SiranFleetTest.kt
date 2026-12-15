package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class SiranFleetTest {
    @Test fun fleetHasDistinctMeshesAndBlueEmitters(){
        val ships=SiranFleet.ships
        assertEquals(6,ships.size)
        assertEquals(listOf("Дрон","Разведчик","Фрегат","Крейсер","Носитель","Линкор"),ships.map{it.name})
        assertEquals(6,ships.map{it.faces.size}.distinct().size)
        assertEquals(listOf(1,2,2,4,4,6),ships.map{it.nozzles.size})
        ships.forEach{ship->
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIRAN_LIGHT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIRAN_ENGINE})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
        }
    }
    @Test fun ringShipsIncreaseInWidthAndHaveDifferentProfiles(){
        val ships=SiranFleet.ships
        val vertices=ships.map{ship->ship.faces.flatMap{listOf(it.a,it.b,it.c)}}
        val spans=vertices.map{v->v.maxOf{it.x}-v.minOf{it.x}}
        assertTrue(spans.zipWithNext().all{it.first<it.second})
        val heights=vertices.map{v->v.maxOf{it.y}-v.minOf{it.y}}
        assertTrue(heights[0]>heights[1])
        assertTrue(heights[5]>heights[4]&&heights[4]>heights[3])
        // Open front arc of the scout is not filled by structural geometry.
        assertFalse(vertices[1].any{ kotlin.math.abs(it.x)<.5f&&it.z>1.2f })
        assertTrue(vertices[2].any{ kotlin.math.abs(it.x)<.25f&&it.z>2f })
    }
    @Test fun capitalShipsHaveLitOuterRibsAndTallSpires(){
        for(i in 4..5){
            val ship=SiranFleet.ships[i]
            val outer=if(i==4)3.42f else 3.94f
            val lit=ship.faces.filter{it.surface==VektarFleet.Surface.SIRAN_LIGHT}
            assertTrue(lit.any{f->listOf(f.a,f.b,f.c).any{v->
                kotlin.math.sqrt(v.x*v.x+v.z*v.z)>outer&&v.y<0f
            }})
            assertTrue(lit.any{f->listOf(f.a,f.b,f.c).any{v->
                kotlin.math.abs(v.x)<.65f&&kotlin.math.abs(v.z)<.65f&&v.y>1.6f
            }})
        }
    }
    @Test fun insigniaAndExposedAftNozzlesOnEveryClass(){
        assertTrue(SiranInsignia.triangles.size>100)
        val radii=listOf(1.055f,1.87f,2.35f,2.82f,3.42f,3.94f)
        SiranFleet.ships.forEachIndexed{i,ship->
            val expected=SiranInsignia.triangles.size*(if(i==0)4 else 1)
            assertEquals("Complete insignia: ${ship.name}",expected,ship.faces.count{it.surface==VektarFleet.Surface.MARK})
            assertTrue(ship.nozzles.all{it.z<0f&&sqrtRadius(it.x,it.z)>radii[i]})
            // All nozzles have their own emissive core immediately forward of the anchor.
            val cores=ship.faces.filter{it.surface==VektarFleet.Surface.SIRAN_ENGINE}
            ship.nozzles.forEach{n->assertTrue(cores.any{f->
                listOf(f.a,f.b,f.c).any{v->kotlin.math.abs(v.x-n.x)<n.radius&&
                    kotlin.math.abs(v.y-n.y)<n.radius&&v.z>n.z&&v.z-n.z<n.radius}
            })}
        }
    }
    private fun sqrtRadius(x:Float,z:Float)=kotlin.math.sqrt(x*x+z*z)
    @Test fun heavyShipsHavePhysicalServiceDetails(){
        for(i in 1..5){
            val faces=SiranFleet.ships[i].faces
            assertTrue(faces.count{it.surface==VektarFleet.Surface.FASTENER}>40)
            assertTrue(faces.any{it.surface==VektarFleet.Surface.SIRAN_PANEL})
            assertTrue(faces.any{it.surface==VektarFleet.Surface.SIRAN_AMBER})
        }
        val drone=SiranFleet.ships[0]
        val marks=drone.faces.filter{it.surface==VektarFleet.Surface.MARK}
        assertTrue(marks.size>100)
        assertTrue(marks.all{f->listOf(f.a,f.b,f.c).all{it.z>0f&&it.len()<1.05f}})
    }
    @Test fun trialKeepsRaceOnRestart(){
        val trial=FleetTrial();trial.start(1);trial.next();trial.restart()
        assertEquals(1,trial.snapshot()!!.faction)
        assertEquals(0,trial.snapshot()!!.index)
        trial.stop();trial.start()
        assertEquals(0,trial.snapshot()!!.faction)
    }
}
