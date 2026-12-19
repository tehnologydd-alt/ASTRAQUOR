package com.astraquor.game.ui

import org.junit.Assert.*
import org.junit.Test

class FlightHudLayoutTest{
    @Test fun screenshotProportions(){
        val l=FlightHudLayout.fit(976,440)
        assertTrue(l.stickSize in 165..180)
        assertTrue(l.throttleHeight in 195..205)
        assertEquals(36,l.combatButtonHeight)
        assertTrue(l.combatRegionWidth in 550..610)
        assertTrue(l.combatWidth in 410..435)
        assertEquals(l.screenWidth-l.edge-l.throttleWidth-l.instrumentRightGap-l.instrumentWidth-l.instrumentLeftGap,l.combatRegionLeft+l.combatRegionWidth)
        assertTrue(l.stickLeft+l.stickSize<l.combatLeft)
    }
    @Test fun compactLandscapeStillFitsAllThreeRegions(){
        for((w,h) in listOf(568 to 320,640 to 360,800 to 400,1280 to 720)){
            val l=FlightHudLayout.fit(w,h)
            assertTrue(l.stickSize>h*.22)
            assertTrue(l.throttleHeight>h*.31||h>700)
            assertTrue(l.combatRegionWidth>=w*.43)
            assertTrue(l.combatWidth<=l.combatRegionWidth)
            assertTrue(l.combatWidth>=minOf(340,l.combatRegionWidth))
            assertTrue(l.stickLeft+l.stickSize<=l.combatLeft)
            assertTrue(l.miningLeft>=l.combatLeft)
            assertTrue(l.miningLeft+l.miningWidth<=l.combatLeft+l.combatWidth)
            assertTrue(l.throttleHeight>l.instrumentHeight)
        }
    }
}
