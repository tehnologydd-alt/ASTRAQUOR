package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Independent optical horizon. With a pitched ship, rotating the ship-local
 * up vector into the orbit camera introduces an unwanted screen roll.
 * World-up is projected onto the actual viewing plane instead. Near a pole,
 * where that projection is undefined, transport the previous up vector
 * continuously and restore the level horizon at a bounded angular rate. */
class CameraHorizon {
    private val previousDirection=Vector3()
    private val previousUp=Vector3()
    private val desired=Vector3()
    private val transported=Vector3()
    private val cross=Vector3()
    private val axis=Vector3()
    private val tangent=Vector3()
    private var ready=false
    private var recovering=false
    fun reset(){ready=false;recovering=false}

    fun update(direction:Vector3,dt:Float,out:Vector3):Vector3{
        // SpaceScene supplies a unit optical axis from a normalized quaternion.
        val horizontal=sqrt(direction.x*direction.x+direction.z*direction.z)
        desired.set(0f,1f,0f).mulAdd(direction,-direction.y)
        if(horizontal>.0001f)desired.nor()
        if(!ready){
            if(horizontal>.0001f)out.set(desired)
            else out.set(0f,0f,1f).mulAdd(direction,-direction.z).nor()
            recovering=horizontal<.20f
            ready=true
        }else{
            transported.set(previousUp)
            // Shortest-arc parallel transport with instance-local scratch only.
            // libGDX Quaternion.transform uses shared temporaries, and Vector3.rotate
            // uses a shared matrix; the simulation can overwrite either mid-frame.
            val alignment=previousDirection.dot(direction).coerceIn(-1f,1f)
            if(alignment>-.9999f){
                axis.set(previousDirection).crs(direction)
                cross.set(axis).crs(transported)
                tangent.set(axis).crs(cross)
                transported.add(cross).mulAdd(tangent,1f/(1f+alignment))
            }
            transported.mulAdd(direction,-transported.dot(direction))
            if(transported.len2()<.000001f)transported.set(if(horizontal>.0001f)desired else Vector3.Z)
            transported.nor()
            // Also detect a frame that jumped across the pole between samples.
            if(horizontal<.20f||transported.dot(desired)<0f)recovering=true
            if(!recovering)out.set(desired)
            else{
                out.set(transported)
                if(horizontal>.30f){
                    val sin=direction.dot(cross.set(transported).crs(desired))
                    val cos=transported.dot(desired).coerceIn(-1f,1f)
                    val error=atan2(sin,cos)*57.2957795f
                    val limit=90f*dt.coerceIn(0f,.1f)
                    if(abs(error)<=limit){out.set(desired);recovering=false}
                    else{
                        // Rodrigues rotation about the optical axis, without shared matrices.
                        val step=error.coerceIn(-limit,limit)*PI.toFloat()/180f
                        val c=cos(step)
                        val s=sin(step)
                        cross.set(direction).crs(out)
                        val along=direction.dot(out)*(1f-c)
                        out.scl(c).mulAdd(cross,s).mulAdd(direction,along).nor()
                    }
                }
            }
        }
        previousDirection.set(direction)
        previousUp.set(out)
        return out
    }
}
