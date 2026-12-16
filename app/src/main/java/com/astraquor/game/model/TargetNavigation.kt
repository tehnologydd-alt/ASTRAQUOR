package com.astraquor.game.model

import kotlin.math.*

/** Camera-space bearing and safe-area HUD positioning. Screen Y grows down. */
object TargetNavigation {
    data class Bearing(val x:Float,val y:Float,val rear:Boolean)
    fun bearing(right:Float,up:Float,forward:Float):Bearing{
        val length=hypot(right,up)
        val rear=forward<=0f
        // Directly behind: indicate aft with a downward chevron.
        if(length<.0001f)return Bearing(0f,if(rear)1f else -1f,rear)
        return Bearing(right/length,-up/length,rear)
    }
    fun layout(marks:List<TargetMark>,width:Float,height:Float,unit:Float,top:Float,selected:Int?,previousEdges:Set<Int> = emptySet()):List<TargetMark>{
        if(width<unit*120||height<unit*95)return emptyList()
        val left=unit*66;val right=width-left
        val upper=top+unit*24;val lower=height-unit*40
        if(lower<=upper)return emptyList()
        val cx=(left+right)/2;val cy=(upper+lower)/2
        val result=mutableListOf<TargetMark>()
        for(m in marks.sortedBy{it.id}){
            // A target already represented by a chevron must enter the safe area
            // by an additional margin before switching back to a frame.
            val margin=if(m.id in previousEdges)unit*12 else 0f
            if(!m.edge&&m.x in (left+margin)..(right-margin)&&m.y in (upper+margin)..(lower-margin)){
                result.add(m);continue
            }
            val dx=if(m.edge)m.dx else m.x-cx
            val dy=if(m.edge)m.dy else m.y-cy
            val norm=hypot(dx,dy)
            val ux=if(norm>.0001f)dx/norm else 0f
            val uy=if(norm>.0001f)dy/norm else 1f
            val scale=min(if(abs(ux)>.0001f)(right-left)/2/abs(ux) else Float.POSITIVE_INFINITY,
                if(abs(uy)>.0001f)(lower-upper)/2/abs(uy) else Float.POSITIVE_INFINITY)
            val x=(cx+ux*scale).coerceIn(left,right)
            val y=(cy+uy*scale).coerceIn(upper,lower)
            // If two bearings coincide, spread the labels along the same edge.
            var px=x;var py=y
            val verticalEdge=abs(x-left)<1f||abs(x-right)<1f
            for(step in 0..8){
                val offset=if(step==0)0f else ((step+1)/2)*unit*(if(verticalEdge)43f else 125f)*(if(step%2==1)1 else -1)
                px=if(verticalEdge)x else (x+offset).coerceIn(left,right)
                py=if(verticalEdge)(y+offset).coerceIn(upper,lower) else y
                if(result.none{abs(it.x-px)<unit*119f&&abs(it.y-py)<unit*40f})break
            }
            result.add(m.copy(x=px,y=py,radiusX=unit*62,radiusY=unit*23,edge=true,dx=ux,dy=uy))
        }
        return result
    }
}
