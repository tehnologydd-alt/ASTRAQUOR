package com.astraquor.game.render

import com.astraquor.game.model.Targeting
import org.junit.Assert.*
import org.junit.Test

class ShipScaleTest{
    @Test fun everyHullHasItsCatalogueLength(){
        val ships=(0..3).flatMap{RaceFleet.ships(it)}+ArkonM7.flightHull
        assertEquals(25,ships.size)
        for(ship in ships){
            val length=ship.longitudinalSpan*ShipScale.visualScale(ship)*ShipScale.sceneMetresPerUnit
            assertEquals(ship.name,ship.lengthMeters.toFloat(),length,.01f)
            assertTrue(ShipScale.visualScale(ship)>0f)
        }
        assertEquals(1f,ShipScale.visualScale(ArkonM7.flightHull),.0001f)
        val scout=VektarFleet.ships[0]
        val ratio=scout.longitudinalSpan*ShipScale.visualScale(scout)/ArkonM7.flightHull.longitudinalSpan
        assertEquals(18f/950f,ratio,.00001f)
    }
    @Test fun physicsAndCameraUseSameMetres(){
        assertEquals(1f,ShipScale.worldToScene*ShipScale.sceneToWorld,.00001f)
        val metres=1336.0
        assertEquals(metres.toFloat(),ShipScale.fromMetres(metres)*ShipScale.worldToScene*ShipScale.sceneMetresPerUnit,.001f)
        val t=Targeting();t.begin()
        assertTrue(t.targets.all{ShipScale.ship(it.faction,it.shipClass).lengthMeters==18})
    }
}
