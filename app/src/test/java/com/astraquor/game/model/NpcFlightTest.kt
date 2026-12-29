package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class NpcFlightTest {
    @Test fun noseTracksActualVelocityAtEveryBank() {
        val directions=listOf(TrafficPoint(1.0,0.0,0.0),TrafficPoint(-1.0,.5,0.0),
            TrafficPoint(.2,1.0,.4),TrafficPoint(0.0,-1.0,0.0),TrafficPoint(0.0,0.0,-1.0))
        for(v in directions) for(bank in listOf(-28f,0f,28f)){
            val q=FlightAttitude.rotation(-NpcFlight.yaw(v),NpcFlight.pitch(v),bank)
            val f=FlightAttitude.transformVector(q,Vector3(0f,0f,1f))
            assertTrue(TrafficPoint(f.x.toDouble(),f.y.toDouble(),f.z.toDouble()).dot(v.unit())>.9999)
        }
    }
    @Test fun turnIsBoundedAndBankLevels() {
        val f=TrafficPoint(0.0,0.0,1.0)
        val goal=TrafficPoint(1.0,.4,0.0)
        val v=NpcFlight.steer(f,0f,0f,goal,100.0,20.0,.1)
        assertEquals(100.0,v.length(),.0001)
        assertTrue(f.dot(v.unit())>=kotlin.math.cos(Math.toRadians(2.01)))
        val yaw=NpcFlight.yaw(v)
        val bank=NpcFlight.bank(0f,0f,yaw,NpcFlight.pitch(v),.1)
        assertTrue(bank<0f)
        var b=bank
        repeat(40){b=NpcFlight.bank(b,yaw,yaw,0f,.1)}
        assertTrue(abs(b)<.01f)
        assertTrue(NpcFlight.bank(0f,179f,-179f,0f,.1)<0f)
        assertTrue(NpcFlight.turnRate(TrafficHull(40,10.0,10.0),null)>NpcFlight.turnRate(TrafficHull(800,100.0,80.0),null))
    }
    @Test fun routeKeepsBowAlignedAndBanksOnlyInOpenSpace(){
        val a=TrafficPoint(0.0,0.0,0.0);val b=TrafficPoint(10000.0,0.0,20000.0)
        val d=TrafficPoint(0.0,0.0,1.0)
        fun port(id:Int,p:TrafficPoint)=TrafficPort(id,1,ShipSizeClass.M,p,d,p-d*2000.0,p+d*2000.0,100.0,100.0,250.0)
        val craft=TrafficCraft(1,"Test",true,0,TrafficHull(100,30.0,20.0),400.0,"Test",port(0,a),port(1,b))
        val route=SectorTraffic(listOf(craft),initialOffsets=false)
        var banked=false
        var t=.05
        while(t<route.cycleSeconds(1)-.05){
            val c=route.sample(1,t)
            val v=route.sample(1,t+.01).position-route.sample(1,t-.01).position
            if(c.phase==TrafficPhase.TRANSIT&&v.length()>.2){
                val f=NpcFlight.forward(c.yaw,c.pitch)
                assertTrue("Nose must follow transit path at "+t,f.dot(v.unit())>.98)
            }
            if(c.phase!=TrafficPhase.TRANSIT)assertEquals(0f,c.roll,.0001f)
            if(abs(c.roll)>1f)banked=true
            t+=.05
        }
        assertTrue(banked)
    }
}
