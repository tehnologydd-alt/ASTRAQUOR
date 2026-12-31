package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class SettledWorldsTest{
    @Test fun onlyEstablishedFactionsLightCityNetworks(){
        assertTrue(GalaxyOwner.TARGON.hasSettledWorlds)
        assertTrue(GalaxyOwner.VEKTAR.hasSettledWorlds)
        assertTrue(GalaxyOwner.SIRAN.hasSettledWorlds)
        assertTrue(GalaxyOwner.ELIOR.hasSettledWorlds)
        assertFalse(GalaxyOwner.NEUTRAL.hasSettledWorlds)
        assertFalse(GalaxyOwner.PIRATE.hasSettledWorlds)
    }
}
