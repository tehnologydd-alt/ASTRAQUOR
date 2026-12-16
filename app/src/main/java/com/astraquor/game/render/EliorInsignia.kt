package com.astraquor.game.render
import kotlin.math.*
import com.astraquor.game.render.VektarInsignia.Point
import com.astraquor.game.render.VektarInsignia.Triangle

/** Three elongated leaf-shaped outlines adapted from the approved portrait. */
object EliorInsignia {
    val triangles:List<Triangle> = buildList {
        for(side in -1..1){
            fun edge(t:Float,inner:Boolean,sign:Int):Point{
                val spread=sin(PI.toFloat()*t)
                val center=side*.30f*t*t
                val width=(if(side==0).115f else .083f)*spread*(if(inner).54f else 1f)
                return Point(center+sign*width,.47f-t*(if(side==0).96f else .77f))
            }
            for(sign in listOf(-1,1))for(i in 0 until 24){
                val a=i/24f;val b=(i+1)/24f
                val p=edge(a,false,sign);val q=edge(b,false,sign)
                val r=edge(b,true,sign);val s=edge(a,true,sign)
                if(i>0)add(Triangle(p,q,s))
                if(i<23)add(Triangle(q,r,s))
            }
        }
    }
}
