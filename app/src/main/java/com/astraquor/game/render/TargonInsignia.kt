package com.astraquor.game.render

import kotlin.math.*
import com.astraquor.game.render.VektarInsignia.Point
import com.astraquor.game.render.VektarInsignia.Triangle

/** Vector adaptation of the gear emblem on the approved Targon portrait. */
object TargonInsignia {
    val triangles:List<Triangle> = buildList {
        fun p(a:Float,r:Float)=Point(sin(a)*r,-cos(a)*r)
        fun quad(a:Point,b:Point,c:Point,d:Point){add(Triangle(a,b,c));add(Triangle(a,c,d))}
        val tau=2f*PI.toFloat()
        for(i in 0 until 64){
            val a=i*tau/64;val b=(i+1)*tau/64
            quad(p(a,.37f),p(b,.37f),p(b,.23f),p(a,.23f))
            quad(p(a,.14f),p(b,.14f),p(b,.09f),p(a,.09f))
        }
        for(i in 0..7){
            val a=i*tau/8
            quad(p(a-.19f,.34f),p(a+.19f,.34f),p(a+.14f,.49f),p(a-.14f,.49f))
        }
        for(i in 0..3){
            val a=i*tau/4
            quad(p(a-.13f,.13f),p(a+.13f,.13f),p(a+.075f,.24f),p(a-.075f,.24f))
        }
    }
}
