package com.astraquor.game.model

import kotlin.math.*

/** Cardinal axes steer heading or pitch. Diagonals combine both at equal
 * normalized strength; FlightMotion adds a bounded bank toward the turn. */
object FlightStickInput {
    data class Command(val yaw:Float=0f,val pitch:Float=0f,val roll:Float=0f)
    private const val DEAD_ZONE=.08f

    fun command(x:Float,y:Float):Command {
        if(!x.isFinite()||!y.isFinite())return Command()
        val radius=hypot(x,y)
        if(radius<=DEAD_ZONE)return Command()
        val linear=((radius.coerceAtMost(1f)-DEAD_ZONE)/(1f-DEAD_ZONE)).coerceIn(0f,1f)
        val magnitude=linear*linear*.65f
        val diagonal=magnitude*.70710677f
        // 0° is up, 90° right, 180° down, -90° left.
        val sector=((atan2(x,y)*4f/PI.toFloat()).roundToInt()+8)%8
        return when(sector){
            0->Command(pitch=magnitude)
            1->Command(yaw=diagonal,pitch=diagonal)
            2->Command(yaw=magnitude)
            3->Command(yaw=diagonal,pitch=-diagonal)
            4->Command(pitch=-magnitude)
            5->Command(yaw=-diagonal,pitch=-diagonal)
            6->Command(yaw=-magnitude)
            else->Command(yaw=-diagonal,pitch=diagonal)
        }
    }
}
