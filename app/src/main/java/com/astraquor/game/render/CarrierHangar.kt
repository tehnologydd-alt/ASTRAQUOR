package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3

/** M7 side-bay dimensions in native M7 mesh units. +Z bow, +/-X exits.
 * Parking is a geometry/clearance plan, not yet a launch path or inventory. */
object CarrierHangar{
    const val INNER=1.44f
    const val OUTER=2.18f
    const val Z_MIN=-.235f
    const val Z_MAX=1.475f
    const val LOWER_FLOOR=-.535f
    const val UPPER_FLOOR=.0025f
    const val DECK_THICKNESS=.045f
    const val CEILING=.48f
    const val DECKS=2
    const val ROWS=3
    const val COLS=2
    const val CLEARANCE_METRES=1f
    data class Bounds(val min:Vector3,val max:Vector3){
        val size get()=max.cpy().sub(min)
        val center get()=min.cpy().add(max).scl(.5f)
    }
    data class Berth(val side:Int,val deck:Int,val column:Int,val row:Int,val x:Float,val y:Float,val z:Float)
    val width get()=(OUTER-INNER)/COLS
    val length get()=(Z_MAX-Z_MIN)/ROWS
    fun floor(deck:Int)=if(deck==0)LOWER_FLOOR else UPPER_FLOOR
    fun ceiling(deck:Int)=if(deck==0)UPPER_FLOOR-DECK_THICKNESS else CEILING
    fun clearanceHeight(deck:Int)=ceiling(deck)-floor(deck)
    val berths:List<Berth> = listOf(-1,1).flatMap{side->
        (0 until DECKS).flatMap{deck->
            (0 until COLS).flatMap{col->
                (0 until ROWS).map{row->
                    Berth(side,deck,col,row,side*(INNER+(col+.5f)*(OUTER-INNER)/COLS),
                        floor(deck),Z_MIN+(row+.5f)*(Z_MAX-Z_MIN)/ROWS)
                }
            }
        }
    }
    fun bounds(ship:VektarFleet.Ship):Bounds{
        val lo=Vector3(Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY)
        val hi=Vector3(Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY)
        for(face in ship.faces)for(v in listOf(face.a,face.b,face.c)){
            lo.set(minOf(lo.x,v.x),minOf(lo.y,v.y),minOf(lo.z,v.z))
            hi.set(maxOf(hi.x,v.x),maxOf(hi.y,v.y),maxOf(hi.z,v.z))
        }
        return Bounds(lo,hi)
    }
    fun physicalSize(ship:VektarFleet.Ship)=bounds(ship).size.scl(ship.lengthMeters/ship.longitudinalSpan)
    fun fits(ship:VektarFleet.Ship,deck:Int):Boolean{
        if(deck !in 0 until DECKS)return false
        val size=physicalSize(ship)
        val m=ShipScale.sceneMetresPerUnit
        return size.x+CLEARANCE_METRES<=width*m&&size.z+CLEARANCE_METRES<=length*m&&
            size.y+CLEARANCE_METRES<=clearanceHeight(deck)*m
    }
    fun capacity(ship:VektarFleet.Ship)=berths.count{fits(ship,it.deck)}
    fun parkingTransform(ship:VektarFleet.Ship,berth:Berth):Pair<Float,Vector3>{
        val factor=ShipScale.visualScale(ship)
        val bounds=bounds(ship)
        return factor to Vector3(berth.x-bounds.center.x*factor,
            berth.y+.006f-bounds.min.y*factor,berth.z-bounds.center.z*factor)
    }
}
