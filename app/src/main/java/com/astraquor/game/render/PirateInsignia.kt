package com.astraquor.game.render

/** Angular skull crest shared by the banner, radio, ship livery and hideout.
 * Contours are authored in normalized coordinates; interior contours are cutouts. */
object PirateInsignia {
    private fun contour(vararg xy:Float)=xy.toList().chunked(2).map{VektarInsignia.Point(it[0],it[1])}
    val contours=listOf(
        contour(-.30f,-.46f, .30f,-.46f, .46f,-.27f, .46f,.04f, .38f,.16f,
            .25f,.21f, .25f,.42f, .16f,.49f, .085f,.49f, .085f,.35f, .035f,.35f,
            .035f,.49f, -.035f,.49f, -.035f,.35f, -.085f,.35f, -.085f,.49f,
            -.16f,.49f, -.25f,.42f, -.25f,.21f, -.38f,.16f, -.46f,.04f, -.46f,-.27f),
        contour(-.35f,-.15f,-.25f,-.17f,-.065f,-.075f,-.12f,.055f,-.29f,.04f,-.35f,-.025f),
        contour(.35f,-.15f,.25f,-.17f,.065f,-.075f,.12f,.055f,.29f,.04f,.35f,-.025f),
        contour(0f,.04f,.075f,.20f,0f,.17f,-.075f,.20f)
    )
    private data class Edge(val a:VektarInsignia.Point,val b:VektarInsignia.Point){
        fun x(y:Float)=a.x+(b.x-a.x)*(y-a.y)/(b.y-a.y)
    }
    /** Tessellate the even-odd contour with exact trapezoids between vertex heights.
     * All triangles share winding and holes stay empty on the 3D models. */
    val triangles:List<VektarInsignia.Triangle> = buildList{
        val edges=contours.flatMap{poly->poly.indices.map{i->Edge(poly[i],poly[(i+1)%poly.size])}}.filter{it.a.y!=it.b.y}
        val ys=contours.flatten().map{it.y}.distinct().sorted()
        for(i in 0 until ys.lastIndex){
            val top=ys[i];val bottom=ys[i+1];val mid=(top+bottom)*.5f
            val crossing=edges.filter{mid>minOf(it.a.y,it.b.y)&&mid<maxOf(it.a.y,it.b.y)}.sortedBy{it.x(mid)}
            for(j in 0 until crossing.size-1 step 2){
                val l=crossing[j];val r=crossing[j+1]
                val a=VektarInsignia.Point(l.x(top),top);val b=VektarInsignia.Point(r.x(top),top)
                val c=VektarInsignia.Point(r.x(bottom),bottom);val d=VektarInsignia.Point(l.x(bottom),bottom)
                if(b.x-a.x>1e-6f)add(VektarInsignia.Triangle(a,b,c))
                if(c.x-d.x>1e-6f)add(VektarInsignia.Triangle(a,c,d))
            }
        }
    }
}
