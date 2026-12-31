package com.astraquor.game.render
import kotlin.math.*

/** A camera-only angular offset, in degrees. Positive is pilot's right. */
object ViewLook {
    const val LIMIT=52f
    const val HEAD_PITCH_LIMIT=5f
    fun headPitch(value:Float)=if(value.isFinite())value.coerceIn(-HEAD_PITCH_LIMIT,HEAD_PITCH_LIMIT) else 0f
    fun headTiltDrag(pitch:Float,dy:Float,height:Float)=if(height>0f)headPitch(pitch-dy/height*20f) else headPitch(pitch)
    fun approachHeadPitch(current:Float,target:Float,dt:Float):Float{
        val goal=headPitch(target)
        return if(abs(goal-current)<.04f)goal else headPitch(current+(goal-current)*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
    fun clamp(yaw:Float)=if(yaw.isFinite())yaw.coerceIn(-LIMIT,LIMIT) else 0f
    fun drag(yaw:Float,deltaX:Float,width:Float)=
        if(width>0f)clamp(yaw+deltaX/width*(LIMIT*2f)) else clamp(yaw)
    // Standard overview: low aft chase, matching the player-approved reference.
    const val CHASE_ELEVATION=10f
    const val MIN_ELEVATION=-50f
    const val MAX_ELEVATION=50f
    fun wrap(yaw:Float):Float=if(yaw.isFinite())((yaw%360f+540f)%360f)-180f else 0f
    fun elevation(value:Float)=if(value.isFinite())value.coerceIn(MIN_ELEVATION,MAX_ELEVATION) else CHASE_ELEVATION
    fun orbitDrag(yaw:Float,dx:Float,width:Float)=if(width>0f)wrap(yaw-dx/width*360f) else wrap(yaw)
    fun tiltDrag(pitch:Float,dy:Float,height:Float)=if(height>0f)elevation(pitch-dy/height*100f) else elevation(pitch)
    fun orbitStep(yaw:Float,axis:Float,dt:Float)=wrap(yaw+axis.coerceIn(-1f,1f)*120f*dt.coerceIn(0f,.1f))
    fun tiltStep(pitch:Float,axis:Float,dt:Float)=elevation(pitch+axis.coerceIn(-1f,1f)*40f*dt.coerceIn(0f,.1f))
    fun approachOrbit(current:Float,target:Float,dt:Float):Float{
        val delta=wrap(target-current)
        return if(abs(delta)<.04f)wrap(target) else wrap(current+delta*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
    fun approachElevation(current:Float,target:Float,dt:Float):Float{
        val goal=elevation(target)
        return if(abs(goal-current)<.04f)goal else elevation(current+(goal-current)*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
    fun orbitOffset(out:com.badlogic.gdx.math.Vector3,distance:Float,yaw:Float,pitch:Float):com.badlogic.gdx.math.Vector3{
        val angle=wrap(yaw)*PI.toFloat()/180f;val elev=elevation(pitch)*PI.toFloat()/180f
        val horizontal=distance*cos(elev)
        return out.set(horizontal*sin(angle),distance*sin(elev),-horizontal*cos(angle))
    }
    fun orbitDirection(out:com.badlogic.gdx.math.Vector3,yaw:Float,pitch:Float,framing:Float=CHASE_FRAMING):com.badlogic.gdx.math.Vector3{
        val angle=wrap(yaw)*PI.toFloat()/180f
        val depression=(elevation(pitch)-framing)*PI.toFloat()/180f
        return out.set(-sin(angle)*cos(depression),-sin(depression),cos(angle)*cos(depression))
    }
    /** Separate chase heading from hull orientation. During a turn the camera
     * leaves a visible angular lead for the bow and stern to swing about the
     * ship's center; it follows smoothly once the hull leads by 18 degrees.
     * After steering is released the chase returns behind the actual bow. */
    const val CHASE_TURN_LEAD=18f
    fun approachFollowHeading(current:Float,target:Float,dt:Float,turning:Boolean):Float{
        val delta=wrap(target-current)
        val error=if(turning)sign(delta)*(abs(delta)-CHASE_TURN_LEAD).coerceAtLeast(0f) else delta
        if(!turning&&abs(error)<.04f)return wrap(target)
        val rate=if(turning)2.2f else 3.5f
        val step=dt.coerceIn(0f,.1f)
        return wrap(current+(error*(1f-exp(-rate*step))).coerceIn(-90f*step,90f*step))
    }
    /** Chase follows bow heading and elevation, but stays independent of hull bank. */
    fun followFrame(heading:Float,pitch:Float)=
        com.astraquor.game.model.FlightAttitude.rotation(heading,pitch.coerceIn(-90f,90f),0f)
    /** The same trailing behavior in elevation, without azimuth wrapping. */
    fun approachFollowPitch(current:Float,target:Float,dt:Float,pitching:Boolean=false):Float{
        val goal=target.coerceIn(-90f,90f)
        val delta=goal-current
        val error=if(pitching)sign(delta)*(abs(delta)-CHASE_TURN_LEAD).coerceAtLeast(0f) else delta
        if(!pitching&&abs(error)<.04f)return goal
        val rate=if(pitching)2.2f else 3.5f
        return (current+error*(1f-exp(-rate*dt.coerceIn(0f,.1f)))).coerceIn(-90f,90f)
    }
    /** Magnification changes focal length, not the camera-to-ship distance. */
    fun opticalFov(base:Float,zoom:Float):Float{
        val factor=if(zoom.isFinite())zoom.coerceIn(.45f,1.65f) else 1f
        return (2.0*atan(tan(base*Math.PI/360.0)/factor)*180.0/Math.PI).toFloat()
    }
    /** Frame the hull below screen centre along the actual optical up axis,
     * independent of orbit angle, ship attitude and focal length. The default
     * hull pivot sits at 73% of the screen height (top to bottom). */
    fun frameBelowCentre(direction:com.badlogic.gdx.math.Vector3,up:com.badlogic.gdx.math.Vector3,
                         fov:Float,zoom:Float,closeCombat:Boolean){
        // Leave room for a magnified hull and combat controls.
        val zoomMargin=((zoom-1f)/.65f).coerceIn(0f,1f)*.16f
        val offset=if(closeCombat).30f-zoomMargin*.5f else .46f-zoomMargin
        val angle=atan(tan(fov*PI.toFloat()/360f)*offset)
        val c=cos(angle);val s=sin(angle)
        val dx=direction.x;val dy=direction.y;val dz=direction.z
        direction.scl(c).mulAdd(up,s)
        up.set(up.x*c-dx*s,up.y*c-dy*s,up.z*c-dz*s)
    }
    // Aim above the hull by 9 degrees to leave clear space ahead.
    const val CHASE_FRAMING=9f
    /** Ship-local chase camera: +Z is bow, -Z is stern. */
    fun aftOffset(out:com.badlogic.gdx.math.Vector3,distance:Float,yaw:Float):com.badlogic.gdx.math.Vector3{
        val angle=clamp(yaw)*PI.toFloat()/180f
        val elevation=CHASE_ELEVATION*PI.toFloat()/180f
        val horizontal=distance*cos(elevation)
        return out.set(horizontal*sin(angle),distance*sin(elevation),-horizontal*cos(angle))
    }
    /** Tilt the optical axis upward relative to the line toward the hull.
     * This changes framing, not the default orbital elevation. */
    fun chaseDirection(out:com.badlogic.gdx.math.Vector3,yaw:Float):com.badlogic.gdx.math.Vector3{
        val angle=clamp(yaw)*PI.toFloat()/180f
        val depression=(CHASE_ELEVATION-CHASE_FRAMING)*PI.toFloat()/180f
        return out.set(-sin(angle)*cos(depression),-sin(depression),cos(angle)*cos(depression))
    }
    fun approach(current:Float,target:Float,dt:Float):Float {
        val goal=clamp(target)
        return if(abs(goal-current)<.04f)goal else clamp(current+(goal-current)*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
}

