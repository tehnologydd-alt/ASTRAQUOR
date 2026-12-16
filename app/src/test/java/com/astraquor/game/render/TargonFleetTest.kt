package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class TargonFleetTest {
    @Test fun sixIndustrialClassesWithCompleteMarksAndAftEngines(){
        val ships=TargonFleet.ships
        assertEquals(listOf("Штурмовик","Канонерка","Эсминец","Корвет","Крейсер","Линкор"),ships.map{it.name})
        assertEquals(listOf(2,2,3,2,2,2),ships.map{it.nozzles.size})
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
    @Test fun heavyDrivesGrowWithHullAndDoNotOverlap(){
        val ships=TargonFleet.ships
        for(i in 3..5){
            val ship=ships[i]
            val a=ship.nozzles[0];val b=ship.nozzles[1]
            assertTrue(a.radius>ships[2].nozzles.maxOf{it.radius}*1.5f)
            assertTrue(b.x-a.x>a.radius+b.radius)
            assertEquals(a.radius,b.radius,1e-6f)
            assertEquals(a.z,b.z,1e-6f)
        }
        assertTrue(ships[5].nozzles[0].radius>ships[4].nozzles[0].radius)
        assertTrue(ships[4].nozzles[0].radius>ships[3].nozzles[0].radius)
    }
    @Test fun industrialMaterialAndRecessedBow(){
        val tile=TargonArmor.pixels
        assertEquals(1024*1024,tile.size)
        assertTrue(tile.any{it ushr 24<70})
        assertTrue(tile.any{it ushr 24>180})
        assertTrue(tile.any{(it and 255)>235&&(it ushr 24)<180})
        assertEquals(TargonArmor.sample(.2f,.7f),TargonArmor.sample(.2f,.7f))
        assertTrue(TargonArmor.applies(VektarFleet.Surface.TARGON_OCHRE))
        assertFalse(TargonArmor.applies(VektarFleet.Surface.MARK))
        val lengths=listOf(3.4f,4.4f,5.9f,7.0f,8.8f,10.8f)
        TargonFleet.ships.forEachIndexed{i,ship->
            val bow=ship.faces.filter{it.a.z>lengths[i]*.44f&&it.b.z>lengths[i]*.44f&&it.c.z>lengths[i]*.44f}
            assertTrue(bow.any{it.surface==VektarFleet.Surface.DARK})
            assertTrue(bow.any{it.surface==VektarFleet.Surface.TARGON_LIGHT})
        }
    }
    @Test fun armorShouldersAndBridgeHaveRealSlopingFaces(){
        for(ship in TargonFleet.ships){
            val sloping=ship.faces.filter{f->
                (f.surface==VektarFleet.Surface.NOZZLE_RIM||f.surface==VektarFleet.Surface.TARGON_ARMOR)&&
                kotlin.math.abs(f.normal().x)>.20f&&kotlin.math.abs(f.normal().y)>.20f
            }
            assertTrue("Faceted shoulders: "+ship.name,sloping.size>40)
            val glass=ship.faces.filter{it.surface==VektarFleet.Surface.GLASS}
            assertTrue("Panoramic sloped glazing: "+ship.name,
                glass.any{kotlin.math.abs(it.normal().y)>.15f&&kotlin.math.abs(it.normal().z)>.40f})
            assertTrue(glass.size>=12)
        }
    }
    @Test fun fullSternBulkheadAndSideRadiators(){
        val lengths=listOf(3.4f,4.4f,5.9f,7.0f,8.8f,10.8f)
        val widths=listOf(1.45f*.94f,1.92f,2.18f*1.05f,2.75f*1.07f,3.32f*1.13f,4.18f*1.14f)
        TargonFleet.ships.forEachIndexed{i,ship->
            val rear=-lengths[i]*.50f
            val cap=rear+lengths[i]*.25f*.53f
            val faces=ship.faces.filter{f->
                f.surface==VektarFleet.Surface.DARK&&listOf(f.a,f.b,f.c).all{kotlin.math.abs(it.z-cap)<1e-5f}
            }
            assertEquals("Eight solid bulkhead sectors: "+ship.name,8,faces.size)
            assertTrue(faces.all{it.normal().z<-.99f})
            val points=faces.flatMap{listOf(it.a,it.b,it.c)}
            assertEquals(widths[i],points.maxOf{it.x}-points.minOf{it.x},1e-4f)
            for(side in listOf(-1,1)){
                val fins=ship.faces.filter{f->f.surface==VektarFleet.Surface.NOZZLE_RIM&&
                    listOf(f.a,f.b,f.c).all{v->v.x*side>widths[i]*.5f&&v.z<rear+lengths[i]*.22f}}
                assertTrue("External cooling fins: "+ship.name,fins.size>=36)
            }
            val inclined=ship.faces.filter{f->f.surface==VektarFleet.Surface.TARGON_ARMOR&&
                kotlin.math.abs(f.normal().x)>.55f&&kotlin.math.abs(f.normal().y)>.45f}
            assertTrue("Broad angled armor: "+ship.name,inclined.size>30)
        }
    }
    @Test fun rearArmorFillsGapsWithoutCoveringNozzles(){
        val lengths=listOf(3.4f,4.4f,5.9f,7.0f,8.8f,10.8f)
        TargonFleet.ships.forEachIndexed{i,ship->
            val z=-lengths[i]*.50f+.010f
            val panel=ship.faces.filter{f->f.surface==VektarFleet.Surface.TARGON_ARMOR&&
                listOf(f.a,f.b,f.c).all{kotlin.math.abs(it.z-z)<1e-5f}}
            assertTrue("Closed outer stern: "+ship.name,panel.size>=12)
            assertTrue(panel.all{it.normal().z<-.99f})
            fun covered(x:Float,y:Float):Boolean=panel.any{f->
                fun edge(a:com.badlogic.gdx.math.Vector3,b:com.badlogic.gdx.math.Vector3)=
                    (b.x-a.x)*(y-a.y)-(b.y-a.y)*(x-a.x)
                val a=edge(f.a,f.b);val b=edge(f.b,f.c);val c=edge(f.c,f.a)
                (a>=-1e-7f&&b>=-1e-7f&&c>=-1e-7f)||(a<=1e-7f&&b<=1e-7f&&c<=1e-7f)
            }
            val points=panel.flatMap{listOf(it.a,it.b,it.c)}
            val top=points.maxOf{it.y};val bottom=points.minOf{it.y}
            val cy=ship.nozzles.first().y
            assertTrue(covered(0f,top-(top-bottom)*.025f))
            assertTrue(covered(0f,bottom+(top-bottom)*.025f))
            ship.nozzles.zipWithNext().forEach{(a,b)->assertTrue(covered((a.x+b.x)/2,cy))}
            ship.nozzles.forEach{n->assertFalse("Exhaust open: "+ship.name,covered(n.x,n.y))}
        }
    }
    @Test fun trialRetainsTargonSelection(){
        val t=FleetTrial();t.start(2);t.next();t.restart()
        assertEquals(2,t.snapshot()!!.faction)
        assertEquals(0,t.snapshot()!!.index)
        assertSame(TargonFleet.ships,RaceFleet.ships(2))
        assertTrue(RaceFleet.supported(3))
        assertFalse(RaceFleet.supported(4))
    }
}
