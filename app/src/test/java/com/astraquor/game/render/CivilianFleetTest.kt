package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class CivilianFleetTest{
    @Test fun completeDistinctCivilianCatalog(){
        val all=(0..3).flatMap{CivilianFleet.ships(it)}
        assertEquals(24,all.size)
        assertEquals(24,all.map{it.name}.distinct().size)
        assertEquals(24,all.map{it.faces}.distinct().size)
        for(r in 0..3){
            val ships=CivilianFleet.ships(r)
            assertEquals(6,ships.size)
            assertTrue(ships.take(4).zipWithNext().all{(a,b)->a.lengthMeters<b.lengthMeters})
            for((index,ship) in ships.withIndex()){
                assertEquals(listOf(0,2,6,4,2,6)[index],ship.hardpoints.size)
                assertEquals(ship.hardpoints.size,CivilianFleet.weapons(index).size)
                assertEquals(if(index==4)2 else 0,ship.miningHeads.size)
                assertEquals(if(index==5)4 else 0,ship.miningHangar?.berths?.size?:0)
                assertTrue(ship.miningHeads.all{h->ship.miningHeads.any{it.x==-h.x&&it.y==h.y&&it.z==h.z}})
                assertEquals(ship.hardpoints.size,ship.hardpoints.map{it.id}.distinct().size)
                assertTrue(ship.hardpoints.all{it.radius>0f&&it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()})
                val weaponFaces=CivilianFleet.weapons(index).sumOf{type->
                    ArkonM7.head(type).faces.size+ArkonM7.guns(type).faces.size
                }
                val hullFaces=ship.faces.size-weaponFaces
                assertTrue("${ship.name}: hull triangles=$hullFaces, weapon triangles=$weaponFaces",
                    hullFaces in 100..20000)
                assertTrue(ship.nozzles.size>=2)
                assertTrue(ship.radius.isFinite()&&ship.radius>0f)
                assertTrue(ship.longitudinalSpan>0f)
                assertTrue(ship.faces.all{it.normal().len2()>.9f})
            }
        }
    }
    @Test fun heavyMinersHaveFourRealClearHangarLanes(){
        val drone=DroneGeometry.mining
        val dimensions=CarrierHangar.physicalSize(drone)
        for(r in 0..3){
            val ship=CivilianFleet.ships(r)[CivilianFleet.MINER_T3]
            val bay=ship.miningHangar!!
            val scale=ship.lengthMeters/ship.longitudinalSpan
            assertTrue(ship.miningHeads.isEmpty())
            assertEquals(4,bay.berths.size)
            // All four factions place the entire bay beneath the centre of
            // the hull, never forward of the ship's centreline section.
            assertEquals(0f,(bay.rearZ+bay.mouthZ)*.5f,.001f)
            assertTrue(bay.rearZ<0f&&bay.mouthZ>0f)
            assertTrue(bay.mouthZ<bay.bowZ*.30f)
            assertTrue(bay.ceiling<-.8f)
            assertTrue((bay.ceiling-bay.floor)*scale>dimensions.y+1f)
            for((i,berth) in bay.berths.withIndex()){
                assertTrue((bay.halfWidth-kotlin.math.abs(berth.x))*scale>dimensions.x*.5f+.5f)
                assertTrue((berth.y-bay.floor)*scale>dimensions.y*.5f)
                assertTrue((bay.ceiling-berth.y)*scale>dimensions.y*.5f)
                assertTrue((berth.z-bay.rearZ)*scale>dimensions.z*.5f)
                assertTrue((bay.mouthZ-berth.z)*scale>dimensions.z*.5f)
                if(i>0)assertTrue((berth.x-bay.berths[i-1].x)*scale>dimensions.x+1f)
                // Swept cross-section of each lane through the entrance and
                // under the nose, all the way to the safe outside turn point.
                val exit=bay.departurePoint(i,1f/scale)
                assertEquals(berth.x,exit.x,.001f)
                assertEquals(berth.y,exit.y,.001f)
                assertTrue(exit.z>bay.bowZ+dimensions.z*.5f/scale)
                val hull=CivilianFleet.hull(ship,5).faces
                for(dx in listOf(-dimensions.x*.5f/scale,0f,dimensions.x*.5f/scale))
                    for(dy in listOf(-dimensions.y*.5f/scale,0f,dimensions.y*.5f/scale))
                        for(f in hull){
                            val bx=f.b.x-f.a.x;val by=f.b.y-f.a.y
                            val cx=f.c.x-f.a.x;val cy=f.c.y-f.a.y
                            val d=bx*cy-by*cx
                            if(kotlin.math.abs(d)<1e-8f)continue
                            val u=((berth.x+dx-f.a.x)*cy-(berth.y+dy-f.a.y)*cx)/d
                            val v=(bx*(berth.y+dy-f.a.y)-by*(berth.x+dx-f.a.x))/d
                            if(u<0f||v<0f||u+v>1f)continue
                            val z=f.a.z+u*(f.b.z-f.a.z)+v*(f.c.z-f.a.z)
                            assertFalse("${ship.name}: obstructed bay lane $i at $z",
                                z>berth.z-dimensions.z*.5f/scale+.001f&&z<=exit.z+dimensions.z*.5f/scale)
                        }
            }
            assertTrue(CivilianFleet.preview(ship).faces.size>ship.faces.size)
        }
    }
    @Test fun markedTransportsUseTwoCenterlineMounts(){
        val expectedZ=listOf(
            listOf(.00f,-.24f),listOf(.02f,-.25f),
            listOf(.065f,-.19f),listOf(.025f,-.22f))
        for(r in 0..3){
            val mounts=CivilianFleet.ships(r)[1].hardpoints
            assertEquals(2,mounts.size)
            for(i in mounts.indices){
                assertEquals("faction $r transport x",0f,mounts[i].x,.001f)
                assertEquals("faction $r transport z",expectedZ[r][i]*5.8f,mounts[i].z,.001f)
                assertEquals(.13f,mounts[i].radius,.001f)
            }
        }
    }
    @Test fun markedFreightersUseCargoTopsOrSiranSpine(){
        for(r in listOf(0,2,3)){
            val mounts=CivilianFleet.ships(r)[2].hardpoints
            val width=1.53f*when(r){0->.72f;2->.87f;else->.68f}
            val aft=when(r){0->-.30f;2->-.28f;else->-.27f}
            val pitch=when(r){0->.52f;2->.60f;else->.53f}/3f
            assertEquals(6,mounts.size)
            for(i in mounts.indices){
                val j=when(i/2){0->2;1->0;else->1}
                assertEquals(width*(if(i%2==0)-1f else 1f),mounts[i].x,.001f)
                assertEquals(8f*(aft+j*pitch),mounts[i].z,.001f)
                assertEquals(if(i<4).13f else .19f,mounts[i].radius,.001f)
            }
        }
        val siran=CivilianFleet.ships(1)[2].hardpoints
        assertEquals(6,siran.size)
        assertEquals(-1.53f*.48f,siran[0].x,.001f)
        assertEquals(1.53f*.48f,siran[1].x,.001f)
        assertEquals(8f*.22f,siran[0].z,.001f)
        assertEquals(siran[0].z,siran[1].z,.001f)
        for((i,z) in listOf(-.32f,-.45f,.04f,-.135f).withIndex()){
            assertEquals(0f,siran[i+2].x,.001f)
            assertEquals(8f*z,siran[i+2].z,.001f)
        }
        // The aft ring stands higher than the hull on either side.
        assertTrue(siran[2].y>siran[3].y)
        assertTrue(siran[2].y>siran[5].y)
    }
    @Test fun civilianPairsRemainMirroredAndRowsSeparated(){
        for(r in 0..3)for(c in 0..5){
            val ship=CivilianFleet.ships(r)[c]
            val mounts=ship.hardpoints
            val types=CivilianFleet.weapons(c)
            for((i,m) in mounts.withIndex())if(kotlin.math.abs(m.x)>.0001f){
                assertEquals("Mirror mounts: ${ship.name} ${m.id}",1,
                    mounts.indices.count{j->i!=j&&kotlin.math.abs(mounts[j].x+m.x)<.0001f&&
                        kotlin.math.abs(mounts[j].z-m.z)<.0001f&&types[j]==types[i]})
            }
            val rows=mounts.map{it.z}.distinct().sorted()
            assertTrue("Separated rows: ${ship.name}",rows.zipWithNext().all{(a,b)->b-a>=ship.longitudinalSpan*.099f})
        }
    }
    @Test fun movedMountsSitOnOriginalGeometry(){
        for(r in 0..3)for(c in listOf(1,2,4,5)){
            val ship=CivilianFleet.ships(r)[c]
            val weaponFaces=CivilianFleet.weapons(c).sumOf{
                ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size
            }
            val hull=ship.faces.dropLast(weaponFaces).filter{!it.surface.emissive}
            for(m in ship.hardpoints){
                val heights=hull.mapNotNull{f->
                    val bx=f.b.x-f.a.x;val bz=f.b.z-f.a.z
                    val cx=f.c.x-f.a.x;val cz=f.c.z-f.a.z
                    val d=bx*cz-bz*cx
                    if(kotlin.math.abs(d)<1e-9f)null else{
                        val u=((m.x-f.a.x)*cz-(m.z-f.a.z)*cx)/d
                        val v=(bx*(m.z-f.a.z)-bz*(m.x-f.a.x))/d
                        if(u<-.0001f||v<-.0001f||u+v>1.0001f)null
                        else f.a.y+u*(f.b.y-f.a.y)+v*(f.c.y-f.a.y)
                    }
                }
                assertTrue("${ship.name} ${m.id}: no supporting surface",heights.isNotEmpty())
                assertEquals("${ship.name} ${m.id}",heights.maxOrNull()!!,m.y,.001f)
            }
        }
    }
    @Test fun integratedCabinIsPartOfBowSurface(){
        for(r in listOf(0,1,3))for((c,ship) in CivilianFleet.ships(r).take(4).withIndex()){
            val surface=if(r==3)VektarFleet.Surface.ELIOR_GLASS else VektarFleet.Surface.GLASS
            val glass=ship.faces.filter{it.surface==surface}
            assertTrue(glass.size>=4)
            val h=floatArrayOf(.48f,.63f,.77f,.92f)[c]
            val l=floatArrayOf(3.8f,5.8f,8.0f,10.5f)[c]
            val metal=ship.faces.filter{it.surface!=surface}.flatMap{listOf(it.a,it.b,it.c)}.toHashSet()
            val vertices=glass.flatMap{listOf(it.a,it.b,it.c)}
            assertTrue(vertices.all{it.y in 0f..h&&it.z>l*.20f&&it.z<l*.48f})
            assertTrue(vertices.distinct().count{it in metal}>=4)
        }
    }
    @Test fun civilianTexturesAreIsolatedAndDeterministic(){
        for(r in 0..3)for(ship in CivilianFleet.ships(r)){
            val surfaces=ship.faces.map{it.surface}
            assertTrue(surfaces.any{CivilianArmor.applies(it)})
            assertTrue(surfaces.filter{CivilianArmor.applies(it)}.all{CivilianArmor.style(it)==r+1})
        }
        val v=CivilianArmor.pixels(false);val s=CivilianArmor.pixels(true)
        assertEquals(CivilianArmor.SIZE*CivilianArmor.SIZE,v.size)
        assertFalse(v.contentEquals(s))
        assertTrue(v.all{(it and 255)>=140})
        assertTrue(s.all{(it and 255)>=140})
        val tiles=(1..4).map{CivilianArmor.pixels(it)}
        for(i in tiles.indices)for(j in i+1 until tiles.size)assertFalse(tiles[i].contentEquals(tiles[j]))
        for(i in 1..4){
            assertTrue(CivilianArmor.pixels(i).all{(it and 255)>=140})
            val period=1.1f/.38f
            val a=CivilianArmor.sample(.13f,.29f,i) and 255
            val b=CivilianArmor.sample(.13f+period,.29f,i) and 255
            assertTrue(kotlin.math.abs(a-b)<=1)
        }
    }
    @Test fun siranAtlasRetainsOriginalNearestSampling(){
        val tile=CivilianArmor.pixels(2)
        for(i in 0..127){
            val u=i*.031f-.73f;val v=i*.017f
            val x=kotlin.math.floor(u*CivilianArmor.SIZE*(.38f/1.1f)).toInt() and (CivilianArmor.SIZE-1)
            val y=kotlin.math.floor(v*CivilianArmor.SIZE*(.38f/1.1f)).toInt() and (CivilianArmor.SIZE-1)
            assertEquals(tile[y*CivilianArmor.SIZE+x],CivilianArmor.sample(u,v,2))
        }
    }
    @Test fun originalCatalogueDimensionsPreserved(){
        val lengths=listOf(listOf(38,125,340,680),listOf(42,140,380,740),listOf(48,155,440,820),listOf(35,110,310,650))
        for(r in 0..3)assertEquals(lengths[r],CivilianFleet.ships(r).take(4).map{it.lengthMeters})
    }
    @Test fun trialPreservesCivilianModeAndEndsAfterSix(){
        val trial=FleetTrial()
        trial.start(3,true)
        assertTrue(trial.snapshot()!!.civilian)
        repeat(5){trial.next()}
        assertEquals(5,trial.snapshot()!!.index)
        assertFalse(trial.snapshot()!!.finished)
        trial.next()
        assertTrue(trial.snapshot()!!.finished)
        trial.restart()
        assertEquals(0,trial.snapshot()!!.index)
        assertTrue(trial.snapshot()!!.civilian)
        trial.start(0)
        assertFalse(trial.snapshot()!!.civilian)
        repeat(5){trial.next()}
        assertEquals(5,trial.snapshot()!!.index)
    }
}
