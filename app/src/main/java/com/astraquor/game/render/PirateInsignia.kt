package com.astraquor.game.render

/** One skull emblem for the fleet, hideout, atlas and communications. */
object PirateInsignia {
    private val bitmap=listOf(
        "....#####....","..#########..",".###########.","#############",
        "#############","###...#...###","##....#....##","###...#...###",
        ".#####.#####.","..####.####..","...#######...","...#.#.#.#...",
        "...#######...")
    data class Rect(val x0:Float,val y0:Float,val x1:Float,val y1:Float)
    val rectangles:List<Rect> = buildList {
        for((y,row) in bitmap.withIndex()){
            var x=0
            while(x<row.length){
                if(row[x]!='#'){x++;continue}
                val start=x
                while(x<row.length&&row[x]=='#')x++
                add(Rect(start/13f-.5f,y/13f-.5f,x/13f-.5f,(y+1)/13f-.5f))
            }
        }
    }
    private fun point(x:Float,y:Float)=VektarInsignia.Point(x,y)
    val triangles=rectangles.flatMap{r->
        val a=point(r.x0,r.y0);val b=point(r.x1,r.y0)
        val c=point(r.x1,r.y1);val d=point(r.x0,r.y1)
        listOf(VektarInsignia.Triangle(a,b,c),VektarInsignia.Triangle(a,c,d))
    }
}
