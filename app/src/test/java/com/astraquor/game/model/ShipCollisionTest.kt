package com.astraquor.game.model

import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class ShipCollisionTest {
    private val hull=TrafficHull(100,30.0,20.0)
    private fun body(id:Int,x:Double,y:Double,z:Double,q:Quaternion=Quaternion())=
        ShipCollision.box(id,"ship "+id,hull,TrafficPoint(x,y,z),q)

    @Test fun cruiseSweepCannotTunnelThroughHull(){
        val a=body(0,0.0,0.0,-400.0)
        val b=body(7,0.0,0.0,0.0)
        val h=ShipCollision.firstHit(a,body(0,0.0,0.0,400.0),listOf(b),.1f)!!
        assertEquals(.375,h.fraction,1e-6)
        assertTrue(h.speed>7900)
        assertTrue(ShipCollision.damage(h.speed,a,b)>0)
        assertTrue(ShipCollision.damage(h.speed,b,a)>0)
    }

    @Test fun nearMissAndSeparatingLegacyOverlapAreNotBlocked(){
        val b=body(7,0.0,0.0,0.0)
        assertNull(ShipCollision.firstHit(body(0,32.0,0.0,-400.0),body(0,32.0,0.0,400.0),listOf(b),.1f))
        assertNull(ShipCollision.firstHit(body(0,0.0,0.0,-90.0),body(0,0.0,0.0,-110.0),listOf(b),.1f))
        assertNotNull(ShipCollision.firstHit(body(0,0.0,0.0,-90.0),body(0,0.0,0.0,-80.0),listOf(b),.1f))
    }

    @Test fun turningIntoAnotherHullIsBlocked(){
        val obstacle=body(7,45.0,0.0,0.0)
        assertNotNull(ShipCollision.firstHit(body(0,0.0,0.0,0.0),
            body(0,0.0,0.0,0.0,Quaternion().setFromAxis(Vector3.Y,90f)),listOf(obstacle),.1f))
    }

    @Test fun bothShieldsLosePointsAndContactDoesNotRepeatDamage(){
        val s=GameState()
        s.sector="Альтаир-7"
        s.advanceTraffic(.1f)
        val npc=s.trafficContacts.first{it.shieldPoints>0}
        val a=ShipCollision.player(s.pose);val b=ShipCollision.traffic(npc)
        val hit=ShipCollision.Hit(a,b,0.0,TrafficPoint(0.0,0.0,-1.0),180.0)
        val shield=s.shield
        s.onShipCollision(hit)
        val after=s.shield;val npcAfter=s.trafficContacts.first{it.id==npc.id}.shieldPoints
        assertTrue(after<shield);assertTrue(npcAfter<npc.shieldPoints)
        assertEquals(24800,s.hp)
        s.onShipCollision(hit.copy(moving=b,other=a))
        assertEquals(after,s.shield)
        assertEquals(npcAfter,s.trafficContacts.first{it.id==npc.id}.shieldPoints)
    }
}
