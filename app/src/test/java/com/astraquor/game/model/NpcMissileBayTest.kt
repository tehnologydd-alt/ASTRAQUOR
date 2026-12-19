package com.astraquor.game.model

import com.astraquor.game.render.RaceFleet
import com.astraquor.game.render.ShipScale
import org.junit.Assert.*
import org.junit.Test

class NpcMissileBayTest {
    @Test fun launchesFromInstalledCellAndConsumesFiniteIndependentAmmo(){
        val fitted=(0..3).flatMap{f->RaceFleet.ships(f).mapIndexed{i,s->Triple(f,i,s)}}
            .first{it.third.missileCells.isNotEmpty()}
        val ship=fitted.third
        val target=CombatTarget(77,"NPC",0f,0f,25f,faction=fitted.first,shipClass=fitted.second)
        val bay=NpcMissileBay()
        val pose=FlightMotion.Pose()
        var earliest:MissileBay.Projectile?=null
        var hit=false
        repeat(200){
            if(bay.advance(listOf(target),pose,.1f).isNotEmpty())hit=true
            if(earliest==null)earliest=bay.projectiles.firstOrNull()
        }
        val launch=earliest!!
        val scale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
        val cell=ship.missileCells.first()
        assertEquals(cell.x*scale,launch.x,.001f)
        assertEquals(25f+cell.z*scale,launch.z,.001f)
        assertTrue(launch.y>cell.y*scale)
        assertTrue(launch.dy>.99f)
        assertTrue(hit)
        assertTrue(bay.ammo(77)<ship.missileCells.size*2)
        bay.reset();assertTrue(bay.projectiles.isEmpty());assertEquals(0,bay.ammo(77))
    }
    @Test fun noLaunchWithoutInstalledCells(){
        val bay=NpcMissileBay()
        repeat(240){bay.advance(listOf(CombatTarget(1,"Drone",0f,0f,25f,faction=1)),FlightMotion.Pose(),.1f)}
        assertTrue(bay.projectiles.isEmpty());assertEquals(0,bay.ammo(1))
    }
}
