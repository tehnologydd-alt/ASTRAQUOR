package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class FlightControlScaleTest{
    @Test fun signedVerticalInput(){
        assertEquals(100,FlightControlScale.command(10f,10f,210f))
        assertEquals(-100,FlightControlScale.command(210f,10f,210f))
        assertEquals(0,FlightControlScale.command(110f,10f,210f))
        assertEquals(0,FlightControlScale.command(112f,10f,210f))
        assertEquals(-50,FlightControlScale.command(160f,10f,210f))
        assertEquals(100,FlightControlScale.command(-100f,10f,210f))
        assertEquals(-100,FlightControlScale.command(300f,10f,210f))
    }
    @Test fun inverseAndInvalidBounds(){
        assertEquals(60f,FlightControlScale.position(50,10f,210f),.001f)
        assertEquals(0,FlightControlScale.command(Float.NaN,10f,210f))
        assertEquals(0,FlightControlScale.command(50f,10f,10f))
    }
}
