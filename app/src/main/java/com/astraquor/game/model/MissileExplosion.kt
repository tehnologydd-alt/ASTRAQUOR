package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3

/** Cosmetic detonation at the exact end of a missile's world-space flight.
 * Carries no damage, collision or inventory effects. */
data class MissileExplosion(val missileId:Int,val type:MissileType,
    val x:Float,val y:Float,val z:Float,val age:Float=0f){
    val progress get()=(age/DURATION).coerceIn(0f,1f)
    companion object{
        const val DURATION=1.1f
        fun at(id:Int,type:MissileType,position:Vector3)=MissileExplosion(id,type,position.x,position.y,position.z)
    }
}
