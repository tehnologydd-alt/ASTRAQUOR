package com.astraquor.game.render

/** Vector trace of the red winged insignia on the approved Vektar portrait.
 * Coordinates are normalized from the portrait crop; the same triangles are
 * used by hull decals and Android faction headers. */
object VektarInsignia {
    data class Point(val x:Float,val y:Float)
    data class Triangle(val a:Point,val b:Point,val c:Point)
    private fun point(x:Float,y:Float)=Point((x-265f)/470f,(y-220f)/470f)
    val triangles:List<Triangle> = buildList {
        fun strip(vararg coords:Float){
            val ps=coords.toList().chunked(2).map{point(it[0],it[1])}
            for(i in 0 until ps.size-2 step 2){
                add(Triangle(ps[i],ps[i+1],ps[i+2]))
                add(Triangle(ps[i+1],ps[i+3],ps[i+2]))
            }
        }
        // Outer diamond rim with a genuine open center; tapered central spear.
        strip(265f,43f,265f,79f,211f,99f,246f,110f,248f,160f,265f,139f,256f,307f,265f,233f,265f,396f,265f,350f)
        strip(265f,43f,265f,79f,319f,99f,284f,110f,282f,160f,265f,139f,274f,307f,265f,233f,265f,396f,265f,350f)
        // Mirrored broken wings, with openings separating the feathers.
        for(side in listOf(-1,1)){
            fun wing(vararg xy:Float){
                strip(*xy.mapIndexed{i,v->if(i%2==0)265f+side*v else v}.toFloatArray())
            }
            wing(231f,58f,190f,108f,153f,89f,145f,131f,55f,110f,48f,144f)
            wing(190f,108f,154f,118f,145f,155f,112f,160f,77f,187f,52f,199f,54f,255f,25f,327f,13f,365f,4f,391f)
            wing(144f,171f,111f,197f,95f,247f,78f,266f)
        }
    }.filter { t ->
        kotlin.math.abs((t.b.x-t.a.x)*(t.c.y-t.a.y)-(t.b.y-t.a.y)*(t.c.x-t.a.x))>0.000001f
    }
}
