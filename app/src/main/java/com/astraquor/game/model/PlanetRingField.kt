package com.astraquor.game.model

import kotlin.math.*

/** The same tilted ring plane is used by distant bands, local geometry and collision.
 * Coordinates are absolute sector metres. Only a small, deterministic patch exists
 * near the observer; no global array of millions of ring particles. */
internal object PlanetRingField {
    const val TILT_Z=22f
    const val TILT_X=18f
    const val CELL=1100.0
    const val RANGE=7200.0
    const val MAX_ROCKS=192
    data class Band(val inner:Double,val outer:Double,val density:Double)
    val bands=listOf(Band(19.0/15,23.0/15,.96),Band(24.0/15,29.0/15,.74),Band(30.0/15,34.0/15,.54))
    // Dust remains continuous between the denser rocky belts.
    const val DUST_INNER=1.21
    const val DUST_OUTER=2.34
    private fun fade(a:Double,b:Double,x:Double):Double{
        val t=((x-a)/(b-a)).coerceIn(0.0,1.0)
        return t*t*(3-2*t)
    }
    fun dustDensity(ratio:Double):Double{
        if(ratio<=DUST_INNER||ratio>=DUST_OUTER)return 0.0
        val envelope=fade(DUST_INNER,1.29,ratio)*(1.0-fade(2.24,DUST_OUTER,ratio))
        val main=bands.sumOf{b->b.density*fade(b.inner-.055,b.inner+.055,ratio)*(1.0-fade(b.outer-.055,b.outer+.055,ratio))}
        return (envelope*(.15+.73*main)*(.92+.08*sin(ratio*87))).coerceIn(0.0,1.0)
    }
    private val cx=cos(Math.toRadians(TILT_X.toDouble()));private val sx=sin(Math.toRadians(TILT_X.toDouble()))
    private val cz=cos(Math.toRadians(TILT_Z.toDouble()));private val sz=sin(Math.toRadians(TILT_Z.toDouble()))
    fun toWorld(p:TrafficPoint):TrafficPoint {
        val y=cx*p.y-sx*p.z;val z=sx*p.y+cx*p.z
        return TrafficPoint(cz*p.x-sz*y,sz*p.x+cz*y,z)
    }
    fun toPlane(p:TrafficPoint):TrafficPoint {
        val x=cz*p.x+sz*p.y;val y=-sz*p.x+cz*p.y
        return TrafficPoint(x,cx*y+sx*p.z,-sx*y+cx*p.z)
    }
    fun band(ratio:Double)=bands.firstOrNull{ratio>=it.inner&&ratio<=it.outer}
    data class Rock(val id:Int,val centre:TrafficPoint,val radius:Double,val variant:Int,val angle:Float)
    private data class Key(val system:Int,val planet:Int,val x:Int,val z:Int)
    private fun noise(x:Int,z:Int,seed:Int):Double {
        var h=x*73856093 xor z*19349663 xor seed*83492791
        h=(h xor (h ushr 13))*1274126177
        return ((h xor (h ushr 16)).toLong() and 0xffffffffL)/4294967296.0
    }
    private fun patch(system:Int,index:Int,body:AltairSystem.Body,px:Int,pz:Int):List<Rock>{
        val origin=TrafficPoint(body.x,body.y,body.z)
        val seed=system*1999+index*97+741
        val reach=ceil(RANGE/CELL).toInt()
        val midX=(px+.5)*CELL;val midZ=(pz+.5)*CELL
        val entries=ArrayList<Pair<Double,Rock>>()
        for(ix in px-reach..px+reach)for(iz in pz-reach..pz+reach){
            for(slot in 0..1){
                val s=seed+slot*1237
                val x=(ix+.12+.76*noise(ix,iz,s+1))*CELL
                val z=(iz+.12+.76*noise(ix,iz,s+2))*CELL
                val d=hypot(x-midX,z-midZ)
                if(d>RANGE)continue
                val b=band(hypot(x,z)/body.radius)?:continue
                if(noise(ix,iz,s+3)>b.density)continue
                // A thin but three-dimensional sheet. Smaller particles
                // are common; the sparse large chunks are actual obstacles.
                val y=(noise(ix,iz,s+4)-.5)*780.0
                val radius=14.0+noise(ix,iz,s+5).pow(2.6)*100.0
                val id=-1_000_000-(noise(ix,iz,s+6)*900_000_000).toInt()
                val rock=Rock(id,origin+toWorld(TrafficPoint(x,y,z)),radius,
                    (noise(ix,iz,s+7)*4).toInt().coerceIn(0,3),(noise(ix,iz,s+8)*360).toFloat())
                entries.add(d to rock)
            }
        }
        return entries.sortedBy{it.first}.take(MAX_ROCKS).map{it.second}
    }
    /** Independent small caches for simulation and GL: no shared mutable state. */
    class Local {
        private var key:Key?=null
        private var rocks:List<Rock> = emptyList()
        fun sample(system:GalaxySystem,position:TrafficPoint):List<Rock>{
            var nearest:Key?=null
            var nearestBody:AltairSystem.Body?=null
            var score=Double.POSITIVE_INFINITY
            for((i,obj) in system.objects.withIndex()){
                if(!obj.rings)continue
                val body=obj.body
                val p=toPlane(position-TrafficPoint(body.x,body.y,body.z))
                val r=hypot(p.x,p.z)
                val gap=bands.minOf{b->maxOf(b.inner*body.radius-r,r-b.outer*body.radius,0.0)}
                val dist=hypot(gap,p.y)
                if(dist>RANGE||dist>=score)continue
                score=dist;nearest=Key(system.id,i,floor(p.x/CELL).toInt(),floor(p.z/CELL).toInt());nearestBody=body
            }
            if(nearest!=key){
                key=nearest
                rocks=if(nearest!=null&&nearestBody!=null)
                    patch(nearest.system,nearest.planet,nearestBody,nearest.x,nearest.z) else emptyList()
            }
            return rocks
        }
        fun clear(){key=null;rocks=emptyList()}
    }
}
