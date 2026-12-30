package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class PlanetWeatherTest{
    @Test fun profilesAreStableAndBarrenWorldsStayDry(){
        for(s in GalaxyCatalog.systems)for((i,b) in s.objects.withIndex()){
            val p=PlanetWeather.profile(s.id,i,b.kind)
            assertEquals(p,PlanetWeather.profile(s.id,i,b.kind))
            if(b.kind.stellar||b.kind==CelestialKind.MOON||b.kind==CelestialKind.ROCK){
                assertEquals(0f,p.storm,0f);assertEquals(0f,p.aurora,0f)
            }
            if(p.aurora>0f)assertTrue(p.magnetic>0f&&p.atmosphere>0f)
        }
    }
    @Test fun lightningIsIntermittent(){
        val p=PlanetWeather.profile(0,2,CelestialKind.TERRESTRIAL)
        var flash=false;var quiet=false
        for(i in 0..1600){
            val cells=PlanetWeather.cells(p,i*.05)
            flash=flash||cells.any{it.flash>.1f};quiet=quiet||cells.all{it.flash==0f}
        }
        assertTrue(flash&&quiet)
    }
}
