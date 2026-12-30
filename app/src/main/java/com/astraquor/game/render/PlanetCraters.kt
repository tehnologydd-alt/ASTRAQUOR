package com.astraquor.game.render

import kotlin.math.*
import kotlin.random.Random

/** Seam-free spherical impact basins. Stamp circular bowls, raised rims
 * and subdued ejecta at several scales without scanning every crater per pixel. */
internal object PlanetCraters{
    fun height(width:Int,height:Int,seed:Int,density:Float=1f,largeBasins:Boolean=false):FloatArray{
        val result=FloatArray(width*height)
        val rng=Random(seed)
        val tau=2.0*PI
        val cosLat=DoubleArray(height){cos((it+.5)*PI/height)}
        val sinLat=DoubleArray(height){sin((it+.5)*PI/height)}
        fun stamp(radius:Double,depth:Double){
            if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
            val latitude=acos(1.0-2.0*rng.nextDouble())
            val longitude=rng.nextDouble()*tau
            val c=cos(latitude);val s=sin(latitude)
            val outer=radius*1.32
            val minY=floor((latitude-outer)*height/PI).toInt().coerceIn(0,height-1)
            val maxY=ceil((latitude+outer)*height/PI).toInt().coerceIn(0,height-1)
            val centre=longitude/tau*width-.5
            val chord=sqrt(2.0*(1.0-cos(radius)))
            for(y in minY..maxY){
                val den=s*sinLat[y]
                val threshold=cos(outer)-c*cosLat[y]
                if(den<1e-12&&threshold>0.0)continue
                val ratio=if(den<1e-12)-1.0 else threshold/den
                if(ratio>1.0)continue
                val span=acos(ratio.coerceIn(-1.0,1.0))*width/tau
                val left=floor(centre-span).toInt()
                val right=min(left+width-1,ceil(centre+span).toInt())
                for(ix in left..right){
                    val x=(ix%width+width)%width
                    val lon=(ix+.5)*tau/width
                    val d=c*cosLat[y]+den*cos(lon-longitude)
                    val q=sqrt((2.0*(1.0-d)).coerceAtLeast(0.0))/chord
                    if(q>1.32)continue
                    val bowl=if(q<1.0)-depth*(1.0-q*q).pow(.85) else 0.0
                    val rim=depth*.40*exp(-((q-1.0)/.105).pow(2))
                    val ejecta=if(q>1.0)depth*.08*(1.32-q)/.32 else 0.0
                    result[y*width+x]=(result[y*width+x]+bowl+rim+ejecta).toFloat().coerceIn(-.42f,.20f)
                }
            }
        }
        if(largeBasins)repeat(2+(seed and 3)){stamp(rng.nextDouble(.19,.32),rng.nextDouble(.19,.31))}
        repeat((34*density).toInt()){stamp(rng.nextDouble(.045,.135),rng.nextDouble(.12,.23))}
        repeat((240*density).toInt()){stamp(rng.nextDouble(.012,.051),rng.nextDouble(.07,.15))}
        repeat((1550*density).toInt()){stamp(rng.nextDouble(.0028,.015),rng.nextDouble(.025,.075))}
        return result
    }
}
