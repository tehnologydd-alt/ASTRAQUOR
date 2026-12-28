package com.astraquor.game.render

import com.astraquor.game.model.FlightAttitude
import com.astraquor.game.model.FlightMotion
import org.junit.Assert.*
import org.junit.Test

class FlightPoseSmoothingTest {
    @Test fun hullFollowsWithoutJumping(){
        val start=FlightMotion.Pose()
        val q=FlightAttitude.rotation(30f,0f,0f)
        val end=start.copy(qx=q.x,qy=q.y,qz=q.z,qw=q.w,heading=30)
        val middle=FlightPoseSmoothing.approach(start,end,.016f)
        val heading=FlightAttitude.angles(middle.rotation()).heading
        assertTrue(heading>0f&&heading<30f)
        val teleport=end.copy(x=100000.0)
        assertEquals(teleport,FlightPoseSmoothing.approach(middle,teleport,.016f))
    }
}
