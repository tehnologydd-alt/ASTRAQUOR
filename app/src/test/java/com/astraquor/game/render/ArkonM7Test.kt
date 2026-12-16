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
