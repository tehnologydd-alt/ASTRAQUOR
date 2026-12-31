package com.astraquor.game.render

import com.astraquor.game.model.CelestialKind
import org.junit.Assert.*
import org.junit.Test

class PlanetGeologyTest{
    @Test fun volcanicActivityIsLocalAndIntermittent(){
        val seed=PlanetAppearance.profile(0,1,CelestialKind.VOLCANIC).seed
        val start=PlanetGeology.previewStart(seed,false)
        val active=PlanetGeology.activity(seed,CelestialKind.VOLCANIC,.5f,start+8)!!
        assertTrue(active.strength>.8f)
        assertFalse(active.dust)
        assertTrue(active.site in PlanetGeology.sites(seed))
        assertNull(PlanetGeology.activity(seed,CelestialKind.VOLCANIC,.5f,start+40))
    }
    @Test fun dustRequiresAtmosphere(){
        val seed=PlanetAppearance.profile(0,3,CelestialKind.ROCK).seed
        val time=PlanetGeology.previewStart(seed,true)+10
        assertNull(PlanetGeology.activity(seed,CelestialKind.ROCK,0f,time))
        assertTrue(PlanetGeology.activity(seed,CelestialKind.ROCK,.3f,time)!!.dust)
        assertNull(PlanetGeology.activity(seed,CelestialKind.MOON,.3f,time))
    }
}
