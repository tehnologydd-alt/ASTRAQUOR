package com.astraquor.game.render

import com.astraquor.game.model.FlightAttitude
import com.astraquor.game.model.FlightMotion
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class FlightPoseTimelineTest {
    private fun pose(x:Double=0.0,heading:Float=0f):FlightMotion.Pose{
        val q=FlightAttitude.rotation(heading,0f,0f)
        return FlightMotion.Pose(qx=q.x,qy=q.y,qz=q.z,qw=q.w,x=x,heading=heading.toInt())
    }
    @Test fun irregularTicksRemainTimeLinear(){
        val timeline=FlightPoseTimeline()
        timeline.push("A",pose(0.0),0L)
        timeline.push("A",pose(4.0),40_000_000L)
        timeline.push("A",pose(11.0),110_000_000L)
        assertEquals(5.5,timeline.sample("A",155_000_000L)!!.x,.001)
        assertEquals(7.5,timeline.sample("A",175_000_000L)!!.x,.001)
        assertEquals(11.0,timeline.sample("A",400_000_000L)!!.x,.001)
    }
    @Test fun headingWrapTakesShortestArc(){
        val timeline=FlightPoseTimeline()
        timeline.push("A",pose(heading=170f),0L)
        timeline.push("A",pose(heading=-170f),100_000_000L)
        val heading=FlightAttitude.angles(timeline.sample("A",150_000_000L)!!.rotation()).heading
        assertTrue(abs(abs(heading)-180f)<.1f)
    }
    @Test fun sectorChangesAndTeleportsDoNotBlend(){
        val timeline=FlightPoseTimeline()
        timeline.push("A",pose(),0L)
        timeline.push("A",pose(30_000.0),50_000_000L)
        assertEquals(30_000.0,timeline.sample("A",60_000_000L)!!.x,.001)
        timeline.push("B",pose(5.0),70_000_000L)
        assertNull(timeline.sample("A",80_000_000L))
        assertEquals(5.0,timeline.sample("B",80_000_000L)!!.x,.001)
        timeline.push("B",pose(30.0),600_000_000L)
        assertEquals(30.0,timeline.sample("B",610_000_000L)!!.x,.001)
    }
}
