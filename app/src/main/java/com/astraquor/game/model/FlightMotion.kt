package com.astraquor.game.model
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Local-axis controls; quaternion avoids Euler gimbal lock. Positions in metres.
 * Flight-assist model: commanded signed axial speed, not orbital simulation. */
class FlightMotion {
    var profile=FlightProfile.LEGACY
    private var yawRate=0f;private var pitchRate=0f;private var rollRate=0f
    private var courseTurn=false
    data class Pose(val qx:Float=0f,val qy:Float=0f,val qz:Float=0f,val qw:Float=1f,
        val x:Double=0.0,val y:Double=0.0,val z:Double=0.0,val heading:Int=0,
        val pitch:Int=0,val roll:Int=0,val speed:Int=0,val thrust:Int=0){
        fun rotation()=Quaternion(qx,qy,qz,qw)
    }
    private val q=Quaternion()
    private val delta=Quaternion()
    private val forward=Vector3()
    private var lastHeading=0f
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
        lastHeading=FlightAttitude.wrap(p.heading.toFloat())
        x=p.x;y=p.y;z=p.z;velocity=0f;thrust=0;braking=false
        releaseSteering();yawRate=0f;pitchRate=0f;rollRate=0f;courseTurn=false
        return pose()
    }
    /** Adopt a speed-limited station-controlled pose without carrying
     * residual steering or velocity into free flight after docking. */
    fun stationPose(p:Pose):Pose{
        restoreStopped(p)
        velocity=p.speed.toFloat()
        return pose()
    }
    fun advance(seconds:Float,autoLevel:Boolean=false,speedLimit:Float=Float.POSITIVE_INFINITY):Pose{
        val dt=seconds.coerceIn(0f,.10f)
        fun axis(v:Float)=if(v.isFinite())v.coerceIn(-1f,1f) else 0f
        fun approach(current:Float,target:Float):Float{
            val step=profile.angularAcceleration*dt
            return current+(target-current).coerceIn(-step,step)
        }
        val yaw=axis(yawInput);val pitch=axis(pitchInput);val roll=axis(rollInput)
        // Manual yaw and pitch can be combined. The same small bank follows
        // the horizontal input; explicit roll and route controls keep their
        // original local-axis behavior.
        val coordinated=autoLevel&&roll==0f&&(yaw!=0f||(courseTurn&&
            (abs(yawRate)>.001f||abs(rollRate)>.001f||abs(attitude().roll)>.15f)))
        courseTurn=coordinated
        yawRate=approach(yawRate,yaw*profile.yaw)
        pitchRate=approach(pitchRate,pitch*profile.pitch)
        val desiredRollRate=if(coordinated){
            val error=FlightAttitude.wrap(FlightAttitude.manualBank(yaw)-attitude().roll)
            (error*2.4f).coerceIn(-profile.roll,profile.roll)
        }else roll*profile.roll
        rollRate=approach(rollRate,desiredRollRate)
        if(coordinated){
            // This changes only the hull quaternion around its central origin:
            // bow and stern sweep opposite directions. No camera coordinate
            // is involved. Roll is around the hull's longitudinal axis.
            q.mulLeft(delta.setFromAxis(0f,1f,0f,-yawRate*dt))
        }else q.mul(delta.setFromAxis(0f,1f,0f,-yawRate*dt))
        q.mul(delta.setFromAxis(1f,0f,0f,-pitchRate*dt))
        q.mul(delta.setFromAxis(0f,0f,1f,rollRate*dt)).nor()
        // Respect active steering and finish rotational braking first.
        // Route controllers own all three axes while an autopilot is active.
        if(autoLevel&&dt>0f&&yaw==0f&&pitch==0f&&roll==0f&&maxOf(abs(yawRate),abs(pitchRate),abs(rollRate))<.001f){
            val current=attitude()
            val level=FlightAttitude.level(current,profile,dt)
            // Rotate around the hull's own forward axis: correcting bank
            // must never redirect the nose, even when pointing vertically.
            val bankCorrection=FlightAttitude.wrap(level.roll-current.roll)
            if(bankCorrection!=0f)
                q.mul(delta.setFromAxis(0f,0f,1f,bankCorrection)).nor()
        }
        val requested=thrust/100f*(if(thrust>=0)profile.forward else profile.reverse)
        val limit=speedLimit.coerceAtLeast(0f)
        val target=requested.coerceIn(-limit,limit)
        val step=(if(braking||abs(velocity)>limit)profile.braking else profile.acceleration)*dt
        velocity+=(target-velocity).coerceIn(-step,step)
        if(abs(velocity)<.01f&&target==0f){velocity=0f;braking=false}
        forward.set(0f,0f,1f);FlightAttitude.transformVector(q,forward)
        x+=forward.x*velocity*dt;y+=forward.y*velocity*dt;z+=forward.z*velocity*dt
        return pose()
    }
    /** Apply environmental drift before the swept collision test, preserving commanded thrust and orientation. */
    internal fun displace(dx:Double,dy:Double,dz:Double):Pose{x+=dx;y+=dy;z+=dz;return pose()}
    private fun attitude():FlightAttitude.Angles{
        val result=FlightAttitude.angles(q,lastHeading)
        lastHeading=result.heading
        return result
    }
    fun pose():Pose{
        val a=attitude()
        val heading=(a.heading.roundToInt()%360+360)%360
        return Pose(q.x,q.y,q.z,q.w,x,y,z,heading,a.pitch.roundToInt(),a.roll.roundToInt(),velocity.roundToInt(),thrust)
    }
}
