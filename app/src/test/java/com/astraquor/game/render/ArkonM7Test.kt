package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class ArkonM7Test{
    @Test fun independentFlagshipGeometry(){
        val s=ArkonM7.ship
        assertEquals("АРКОН-М7",s.name)
        assertEquals(950,s.lengthMeters)
        assertEquals(3,s.nozzles.size)
        assertEquals(9,s.hardpoints.size)
        assertEquals(9,s.hardpoints.map{it.id}.distinct().size)
        assertTrue(s.nozzles.all{it.z<0&&it.radius>0})
        assertTrue(s.faces.all{it.normal().len2()>.9f})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.MARK})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_BLUE})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_AMBER})
        for(i in 0..3){assertEquals(6,RaceFleet.ships(i).size);assertTrue(RaceFleet.ships(i).none{it===s})}
    }
    @Test fun profileMatchesMidshipDominantPlan(){
        val p=ArkonM7.profile
        assertTrue(p.zipWithNext().all{(a,b)->a.z<b.z})
        val broad=p.maxByOrNull{it.width}!!
        assertEquals(-1.92f,broad.z,.001f)
        assertTrue(broad.width>p.first().width*3)
        assertTrue(broad.width>p.last().width*5)
        assertTrue(p.all{it.top>it.bottom})
        val s=ArkonM7.ship
        val v=s.faces.flatMap{listOf(it.a,it.b,it.c)}
        val span=v.maxOf{it.z}-v.minOf{it.z}
        val width=v.maxOf{it.x}-v.minOf{it.x}
        assertTrue(width/span in .29f.. .37f)
        assertTrue(v.maxOf{it.y}>2.2f)
        assertTrue(s.nozzles.first().radius>s.nozzles[1].radius)
        assertTrue(s.nozzles.first().z<s.nozzles[1].z)
        assertTrue(s.faces.count{it.surface==VektarFleet.Surface.ARKON_WHITE}>300)
    }
    @Test fun exhaustAperturesAndMarkingsAreNotCovered(){
        val s=ArkonM7.ship
        // Ray intersection in the projected triangle. Check from the stern
        // for all three actual engine cores, not just the presence of a material.
        fun hit(a:Float,b:Float,ax:Float,ay:Float,bx:Float,by:Float,cx:Float,cy:Float):Pair<Float,Float>?{
            val dx=bx-ax;val dy=by-ay;val ex=cx-ax;val ey=cy-ay
            val d=dx*ey-dy*ex
            if(kotlin.math.abs(d)<1e-9f)return null
            val u=((a-ax)*ey-(b-ay)*ex)/d
            val v=(dx*(b-ay)-dy*(a-ax))/d
            return if(u>=-.00001f&&v>=-.00001f&&u+v<=1.00001f)u to v else null
        }
        for(nozzle in s.nozzles){
            for(ox in listOf(-.12f,0f,.12f))for(oy in listOf(-.12f,0f,.12f)){
                val x=nozzle.x+ox*nozzle.radius;val y=nozzle.y+oy*nozzle.radius
                val nearest=s.faces.mapNotNull{f->
                    val h=hit(x,y,f.a.x,f.a.y,f.b.x,f.b.y,f.c.x,f.c.y)?:return@mapNotNull null
                    (f.a.z+h.first*(f.b.z-f.a.z)+h.second*(f.c.z-f.a.z)) to f.surface
                }.minByOrNull{it.first}
                assertEquals(VektarFleet.Surface.ARKON_ENGINE,nearest?.second)
            }
        }
        val marks=s.faces.filter{it.surface==VektarFleet.Surface.MARK}
        assertTrue(marks.isNotEmpty())
        for(mark in marks){
            val y=(mark.a.y+mark.b.y+mark.c.y)/3f
            val z=(mark.a.z+mark.b.z+mark.c.z)/3f
            val side=if(mark.a.x>0f)1f else -1f
            val nearest=s.faces.mapNotNull{f->
                val h=hit(y,z,f.a.y,f.a.z,f.b.y,f.b.z,f.c.y,f.c.z)?:return@mapNotNull null
                side*(f.a.x+h.first*(f.b.x-f.a.x)+h.second*(f.c.x-f.a.x)) to f.surface
            }.maxByOrNull{it.first}
            assertEquals(VektarFleet.Surface.MARK,nearest?.second)
        }
        for(surface in listOf(VektarFleet.Surface.ARKON_NOZZLE_METAL,VektarFleet.Surface.ARKON_NOZZLE_RIM,
            VektarFleet.Surface.ARKON_NOZZLE_LINER,VektarFleet.Surface.ARKON_BADGE_BACK)){
            assertFalse(ArkonArmor.applies(surface))
            assertTrue(s.faces.any{it.surface==surface})
        }
    }
    @Test fun importedExhaustCollarsAndForwardConnectors(){
        val old=ArkonM7.importedLayout
        val outlets=listOf(VektarFleet.Nozzle(0f,-.48f,-5.20f,.44f*.77f),
            VektarFleet.Nozzle(-1.03f,-.24f,-4.60f,.33f*.77f),
            VektarFleet.Nozzle(1.03f,-.24f,-4.60f,.33f*.77f))
        try{
            ArkonM7.importedLayout=ArkonM7.ImportedLayout(ArkonM7.flightHull.hardpoints,outlets)
            val assembly=ArkonM7.importedEngineAssembly()
            assertEquals(3,assembly.nozzles.size)
            for(i in outlets.indices){
                val n=outlets[i];val result=assembly.nozzles[i]
                assertEquals(n.x,result.x,.0001f);assertEquals(n.y,result.y,.0001f)
                assertEquals(n.z,result.z,.0001f);assertEquals(n.radius,result.radius,.0001f)
                val r=n.radius/.77f
                val vertices=assembly.faces.flatMap{listOf(it.a,it.b,it.c)}
                    .filter{kotlin.math.abs(it.x-n.x)<1.16f*r}
                assertTrue(vertices.isNotEmpty())
                val length=if(kotlin.math.abs(n.x)<.1f)3.70f else 3.10f
                val endZ=n.z+.016f+length
                assertTrue(vertices.all{it.z>=n.z-.0001f&&it.z<=endZ+.0001f})
                // Connector enters the hull with a uniform 10% upward grade.
                assertTrue(vertices.any{
                    kotlin.math.abs(it.x-n.x)<.0001f&&
                    kotlin.math.abs(it.y-(n.y+length*.10f))<.0001f&&
                    kotlin.math.abs(it.z-endZ)<.0001f
                })
            }
        }finally{ArkonM7.importedLayout=old}
    }
    @Test fun dedicatedArmor(){
        assertEquals(1024*1024,ArkonArmor.pixels.size)
        assertTrue(ArkonArmor.pixels.any{it ushr 24<70})
        assertTrue(ArkonArmor.pixels.any{it ushr 24>190})
        assertFalse(ArkonArmor.applies(VektarFleet.Surface.MARK))
        assertFalse(ArkonArmor.applies(VektarFleet.Surface.ARKON_BLUE))
        assertFalse(ArkonArmor.applies(VektarFleet.Surface.ELIOR_HULL))
        assertTrue(ArkonArmor.pixels.any{p->((p ushr 16)and 255)>240&&(p ushr 24) in 140..165})
        assertTrue(ArkonArmor.pixels.any{p->((p ushr 16)and 255)<50&&(p ushr 24)<70})
        assertEquals(ArkonArmor.pixels[0],ArkonArmor.sample(0f,0f))
    }
}
