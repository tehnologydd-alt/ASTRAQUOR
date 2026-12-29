package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class TacticalContactsTest {
    @Test fun factionSpecificRolesAndCivilianOverrides(){
        assertEquals(TacticalRole.SCOUT,TacticalSymbol.ship(0,0,ShipSizeClass.S).role)
        assertEquals(TacticalRole.INTERCEPTOR,TacticalSymbol.ship(0,2,ShipSizeClass.M).role)
        assertEquals(TacticalRole.CARRIER,TacticalSymbol.ship(1,4,ShipSizeClass.XL).role)
        assertEquals(TacticalRole.CRUISER,TacticalSymbol.ship(2,4,ShipSizeClass.L).role)
        assertEquals(TacticalRole.CAPITAL,TacticalSymbol.ship(3,5,ShipSizeClass.XL).role)
        assertEquals(TacticalRole.TRANSPORT,TacticalSymbol.ship(1,4,ShipSizeClass.XL,civilian=true).role)
        assertEquals(TacticalRole.MINER,TacticalSymbol.ship(1,4,ShipSizeClass.M,civilian=true,mining=true).role)
    }
    @Test fun unrecognizedShipDoesNotRevealSizeOrRole(){
        val symbol=TacticalSymbol.ship(3,5,ShipSizeClass.XL,identified=false)
        assertEquals(TacticalRole.UNKNOWN,symbol.role)
        assertNull(symbol.size)
    }
    @Test fun sameRoleRetainsActualHullSize(){
        assertEquals(ShipSizeClass.L,TacticalSymbol.ship(0,3,ShipSizeClass.L).size)
        assertNotEquals(TacticalSymbol.MINER,TacticalSymbol.REPAIR)
    }
}
