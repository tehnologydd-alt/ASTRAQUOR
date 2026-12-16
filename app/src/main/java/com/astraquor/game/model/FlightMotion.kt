package com.astraquor.game.model
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Local-axis controls; quaternion avoids Euler gimbal lock. Positions in metres.
 * Flight-assist model: commanded signed axial speed, not orbital simulation. */
class FlightMotion {
    data class Pose(val qx:Float=0f,val qy:Float=0f,val qz:Float=0f,val qw:Float=1f,
        val x:Double=0.0,val y:Double=0.0,val z:Double=0.0,val heading:Int=0,
        val pitch:Int=0,val roll:Int=0,val speed:Int=0,val thrust:Int=0){
        fun rotation()=Quaternion(qx,qy,qz,qw)
    }
    private val q=Quaternion()
    private val delta=Quaternion()
    private val forward=Vector3()
    private val up=Vector3()
    private var x=0.0;private var y=0.0;private var z=0.0
    private var velocity=0f
    var yawInput=0f;var pitchInput=0f;var rollInput=0f
    var thrust=0
        set(value){field=value.coerceIn(-100,100);if(field!=0)braking=false}
    private var braking=false
    fun releaseSteering(){yawInput=0f;pitchInput=0f;rollInput=0f}
    fun stop(){thrust=0;braking=true;releaseSteering()}
    /** Restore position and orientation with the engines safely stopped. */
    fun restoreStopped(p:Pose):Pose{
        q.set(p.qx,p.qy,p.qz,p.qw).nor()
        x=p.x;y=p.y;z=p.z;velocity=0f;thrust=0;braking=false
        releaseSteering()
        return pose()
    }
    fun advance(seconds:Float):Pose{
        val dt=seconds.coerceIn(0f,.10f)
        fun axis(v:Float)=if(v.isFinite())v.coerceIn(-1f,1f) else 0f
        q.mul(delta.setFromAxis(0f,1f,0f,-axis(yawInput)*32f*dt))
        q.mul(delta.setFromAxis(1f,0f,0f,-axis(pitchInput)*26f*dt))
        q.mul(delta.setFromAxis(0f,0f,1f,axis(rollInput)*35f*dt)).nor()
        val target=if(thrust>=0)thrust*9f else thrust*3f
        val step=(if(braking)1800f else 220f)*dt
        velocity+=(target-velocity).coerceIn(-step,step)
        if(abs(velocity)<.01f&&target==0f){velocity=0f;braking=false}
        forward.set(0f,0f,1f);q.transform(forward)
        x+=forward.x*velocity*dt;y+=forward.y*velocity*dt;z+=forward.z*velocity*dt
        return pose()
    }
    fun pose():Pose{
        forward.set(0f,0f,1f);q.transform(forward)
        up.set(0f,1f,0f);q.transform(up)
        val heading=((atan2(-forward.x,forward.z)*180f/PI.toFloat()).roundToInt()%360+360)%360
        val pitch=(asin(forward.y.coerceIn(-1f,1f))*180f/PI.toFloat()).roundToInt()
        val right=Vector3(0f,1f,0f).crs(forward)
        val roll=if(right.len2()<.00001f)0 else {
            right.nor()
            val levelUp=forward.cpy().crs(right).nor()
            (atan2(-up.dot(right),up.dot(levelUp))*180f/PI.toFloat()).roundToInt()
        }
        return Pose(q.x,q.y,q.z,q.w,x,y,z,heading,pitch,roll,velocity.roundToInt(),thrust)
    }
}
