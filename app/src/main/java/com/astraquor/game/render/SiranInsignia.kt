package com.astraquor.game.render

import kotlin.math.*
import com.astraquor.game.render.VektarInsignia.Point
import com.astraquor.game.render.VektarInsignia.Triangle

/** Manual vector trace of the approved Siran portrait insignia.
 * The outer circle has two polar gaps; the central spear and ticks are separate. */
object SiranInsignia {
    val triangles:List<Triangle> = buildList {
        fun p(x:Float,y:Float)=Point(x,y)
        fun polygon(vararg points:Point){
            for(i in 1 until points.lastIndex)add(Triangle(points[0],points[i],points[i+1]))
        }
        for(side in listOf(-1,1)){
            for(i in 0 until 36){
                val a=.20f+(PI.toFloat()-.40f)*i/36
                val b=.20f+(PI.toFloat()-.40f)*(i+1)/36
                fun arc(t:Float,r:Float)=p(side*sin(t)*r,-cos(t)*r)
                polygon(arc(a,.375f),arc(b,.375f),arc(b,.312f),arc(a,.312f))
            }
            polygon(p(side*.19f,-.014f),p(side*.29f,-.014f),p(side*.29f,.014f),p(side*.19f,.014f))
            polygon(p(side*.36f,-.014f),p(side*.45f,-.014f),p(side*.45f,.014f),p(side*.36f,.014f))
        }
        polygon(p(0f,-.49f),p(.058f,-.17f),p(0f,-.21f),p(-.058f,-.17f))
        polygon(p(0f,.49f),p(-.053f,.19f),p(0f,.12f),p(.053f,.19f))
        polygon(p(-.016f,-.19f),p(.016f,-.19f),p(.016f,.20f),p(-.016f,.20f))
        polygon(p(0f,-.13f),p(.075f,-.045f),p(.083f,.025f),p(0f,.13f),p(-.083f,.025f),p(-.075f,-.045f))
    }
}
