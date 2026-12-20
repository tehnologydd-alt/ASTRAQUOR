package com.astraquor.game.render

import com.astraquor.game.model.SkyProfile
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import kotlin.math.*

/** Seamless spherical noise. Create one small panorama per visited system,
 * then release it on departure; no 100-texture atlas is retained in memory. */
internal object SectorBackdrop{
    private fun hash(x:Int,y:Int,z:Int):Float{
        var h=x*73856093 xor y*19349663 xor z*83492791
        h=(h xor (h ushr 13))*1274126177
        return ((h xor (h ushr 16)) and 65535)/65535f
    }
    private fun value(x:Float,y:Float,z:Float):Float{
        val ix=floor(x).toInt();val iy=floor(y).toInt();val iz=floor(z).toInt()
        fun smooth(v:Float)=v*v*(3f-2f*v)
        val a=smooth(x-ix);val b=smooth(y-iy);val c=smooth(z-iz)
        fun mix(p:Float,q:Float,t:Float)=p+(q-p)*t
        fun layer(k:Int)=mix(mix(hash(ix,iy,k),hash(ix+1,iy,k),a),mix(hash(ix,iy+1,k),hash(ix+1,iy+1,k),a),b)
        return mix(layer(iz),layer(iz+1),c)
    }
    private fun fbm(x:Float,y:Float,z:Float):Float{
        var n=0f;var scale=1f;var weight=.54f
        repeat(4){n+=(value(x*scale,y*scale,z*scale)-.5f)*weight;scale*=2.07f;weight*=.53f}
        return n
    }
    private fun ramp(lo:Float,hi:Float,x:Float):Float{
        val k=((x-lo)/(hi-lo)).coerceIn(0f,1f);return k*k*(3f-2f*k)
    }
    fun create(p:SkyProfile):Texture{
        val image=Pixmap(1024,512,Pixmap.Format.RGBA8888)
        image.setBlending(Pixmap.Blending.None)
        val az=p.galaxyAzimuth*PI.toFloat()/180f;val el=p.galaxyElevation*PI.toFloat()/180f
        val tilt=p.galaxyTilt*PI.toFloat()/180f
        val cx=cos(az)*cos(el);val cy=sin(el);val cz=sin(az)*cos(el)
        val ex=-sin(az);val ez=cos(az)
        val ux=-cos(az)*sin(el);val uy=cos(el);val uz=-sin(az)*sin(el)
        val primary=p.style.primary;val secondary=p.style.secondary
        val s=p.cloudOffset
        val longitudeCos=FloatArray(image.width){cos((it+.5f)/image.width*2f*PI.toFloat())}
        val longitudeSin=FloatArray(image.width){sin((it+.5f)/image.width*2f*PI.toFloat())}
        val ct=cos(tilt);val st=sin(tilt)
        for(j in 0 until image.height){
            val lat=(j+.5f)/image.height*PI.toFloat();val y=cos(lat);val ring=sin(lat)
            for(i in 0 until image.width){
                val x=longitudeCos[i]*ring;val z=longitudeSin[i]*ring
                val broad=fbm(x*2.7f+s,y*2.7f+4f,z*2.7f)
                val warp=fbm(x*5f,y*5f+s,z*5f+7f)
                val cloud=fbm(x*8f+s+broad*2f,y*8f+warp*3f,z*8f+11f)
                val band=exp(-abs(y+.32f*x*z+broad*.9f)*3.7f)
                val structure=ramp(-.18f,.28f,broad+cloud*.58f)
                val lanes=ramp(-.16f,.12f,cloud+warp*.25f)
                val glow=band*structure*(.28f+.72f*lanes)*p.density
                val filament=ramp(.10f,.32f,cloud+warp*.38f)*band*p.density*.37f
                val colourMix=ramp(-.22f,.20f,warp+broad*.3f)
                var r=.0035f+glow*(primary.r*colourMix+secondary.r*(1f-colourMix))+filament*primary.r
                var g=.0048f+glow*(primary.g*colourMix+secondary.g*(1f-colourMix))+filament*primary.g
                var b=.009f+glow*(primary.b*colourMix+secondary.b*(1f-colourMix))+filament*primary.b
                // Distant galaxies and a stylised lens-like anomaly are part
                // of the sky backdrop, not selectable bodies or collision hazards.
                if((p.galaxy||p.anomaly)&&x*cx+y*cy+z*cz>.84f){
                    val tx=x*ex+z*ez;val ty=x*ux+y*uy+z*uz
                    val gx=tx*ct-ty*st;val gy=tx*st+ty*ct
                    if(p.anomaly){
                        val d=sqrt(gx*gx+gy*gy)
                        val a=atan2(gy,gx)
                        val ringLight=exp(-((d-.107f)/.025f).pow(2))*(.35f+.65f*(.5f+.5f*sin(a*3f+d*62f)))
                        val outer=exp(-((d-.18f)/.052f).pow(2))*(.45f+.55f*sin(a+d*23f).pow(2))
                        val shadow=ramp(.043f,.074f,d)
                        r=r*shadow+(ringLight*.28f+outer*.044f)*(.65f+primary.r)
                        g=g*shadow+(ringLight*.18f+outer*.032f)*(.65f+primary.g)
                        b=b*shadow+(ringLight*.38f+outer*.07f)*(.65f+primary.b)
                    }else{
                        val dx=gx/.15f;val dy=gy/.060f
                        val d=sqrt(dx*dx+dy*dy);val a=atan2(dy,dx)
                        val spiral=(.5f+.5f*cos(a*2f-d*8f+warp*4f)).pow(3)
                        val disk=exp(-d*3.3f)*(.24f+spiral*.76f)*(1f-ramp(.65f,1.3f,d))
                        val core=exp(-d*d*40f)
                        r+=disk*.38f+core*.42f;g+=disk*.34f+core*.34f;b+=disk*.52f+core*.23f
                    }
                }
                image.drawPixel(i,j,Color.rgba8888(r.coerceIn(0f,1f),g.coerceIn(0f,1f),b.coerceIn(0f,1f),1f))
            }
        }
        val t=Texture(image,true);image.dispose()
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
        t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge)
        return t
    }
    /** Shared photosphere map, tinted separately for each stellar class. */
    fun photosphere():Texture{
        val image=Pixmap(512,256,Pixmap.Format.RGBA8888)
        for(j in 0 until image.height){
            val lat=(j+.5f)/image.height*PI.toFloat();val y=cos(lat);val h=sin(lat)
            for(i in 0 until image.width){
                val lon=(i+.5f)/image.width*2f*PI.toFloat();val x=cos(lon)*h;val z=sin(lon)*h
                val granules=value(x*76f,y*76f,z*76f)
                val medium=fbm(x*14f+6f,y*14f,z*14f)
                val active=fbm(x*4f,y*4f+11f,z*4f)
                val spots=ramp(.11f,.25f,-active+medium*.2f)*.32f
                val v=(.81f+medium*.42f+granules*.19f-spots).coerceIn(.37f,1f)
                image.drawPixel(i,j,Color.rgba8888(v,v*.98f,v*.95f,1f))
            }
        }
        val t=Texture(image,true);image.dispose()
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
        t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge)
        return t
    }
}
