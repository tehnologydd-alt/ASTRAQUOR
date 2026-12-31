package com.astraquor.game.render

import com.astraquor.game.model.TurretType
import org.junit.Assert.*
import org.junit.Test

class ArkonExpeditionTest{
    @Test fun paintIsRestrictedToHull(){
        val faces=ArkonM7.flightHull.faces
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_EXP_SIDE})
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_EXP_IVORY})
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_EXP_HANGAR_LAMP})
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_EXP_ROOF})
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_NOZZLE_METAL})
        assertTrue(faces.any{it.surface==VektarFleet.Surface.ARKON_EXHAUST_RING})
        for(type in TurretType.values()){
            assertFalse((ArkonM7.head(type).faces+ArkonM7.guns(type).faces).any{it.surface.name.startsWith("ARKON_EXP_")})
        }
        assertFalse(ArkonM7.launchLid.faces.any{it.surface.name.startsWith("ARKON_EXP_")})
    }
    @Test fun largeStencilsAreOnExteriorArmor(){
        for(surface in listOf(VektarFleet.Surface.ARKON_EXP_HAB,VektarFleet.Surface.ARKON_EXP_ENG,VektarFleet.Surface.ARKON_EXP_ROOF,VektarFleet.Surface.ARKON_EXP_STRIPE)){
            val faces=ArkonM7.flightHull.faces.filter{it.surface==surface}
            assertTrue(faces.any{it.a.x>0f})
            assertTrue(faces.any{it.a.x<0f})
            for(f in faces)for(v in listOf(f.a,f.b,f.c)){
                val uv=ArkonExpedition.uv(surface,v.x,v.y,v.z)
                assertTrue(uv.u in 0f..1f)
                assertTrue(uv.v in .5f..1f)
            }
        }
    }
    @Test fun atlasContainsDifferentSideBeaconsAndLitUnlitWindows(){
        fun sample(x:Float,y:Float,z:Float):Int{
            val uv=ArkonExpedition.uv(x,y,z)
            return ArkonExpedition.sample(uv.u,uv.v)
        }
        assertEquals(0,sample(1f,-.06f,4.10f) ushr 24)
        assertEquals(255,sample(1f,-.06f,4.30f) ushr 24)
        val right=sample(1f,-.085f,5.82f)
        val left=sample(-1f,-.085f,5.82f)
        assertEquals(40,right ushr 24);assertEquals(40,left ushr 24)
        assertNotEquals(right,left)
    }
}
