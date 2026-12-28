package com.astraquor.game.render

import com.astraquor.game.model.FlightMotion
import org.junit.Assert.*
import org.junit.Test

class FlightDustTest {
    @Test fun dustParallaxFollowsActualTranslationAndStops(){
        val dust=FlightDust(count=12)
        val start=FlightMotion.Pose()
        dust.advance(start,.05f,500f)
        dust.advance(start.copy(z=.05,speed=1),.05f,500f)
        assertTrue("Visible amplified drift at one metre per second",dust.drift.z<-.05f)
        assertEquals(0f,dust.drift.x,.0001f)
        val reverse=start.copy(z=-.05,speed=-2)
        repeat(12){i->dust.advance(reverse.copy(z=-.05-i*.1),.05f,500f)}
        assertTrue(dust.drift.z>0f)
        val stop=reverse.copy(z=-1.15,speed=0)
        dust.advance(stop,.05f,500f)
        val positions=dust.points.map{it.cpy()}
        dust.advance(stop.copy(heading=90,qy=.70710677f,qw=.70710677f),.05f,500f)
        assertEquals(0f,dust.drift.len(),.0001f)
        assertEquals(positions,dust.points.toList())
    }
    @Test fun teleportResetsDustWithoutLongStreak(){
        val dust=FlightDust(count=12)
        dust.advance(FlightMotion.Pose(),.05f,500f)
        dust.advance(FlightMotion.Pose(z=100000.0,speed=10),.05f,500f)
        assertEquals(0f,dust.drift.len(),.0001f)
        assertTrue(dust.points.all{it.x in -18f..18f&&it.y in -18f..18f&&it.z in -18f..18f})
    }
}
