package com.astraquor.game.render

import com.astraquor.game.model.CelestialKind
import kotlin.math.*
import kotlin.random.Random

/** Persistent visual identity, separate from the catalog's positions and save IDs.
 * Every non-stellar body receives its own geology, palette and weather seed. */
internal object PlanetAppearance{
    enum class Landform(val water:Float,val scale:Float){
        OCEAN(.84f,2.3f),ARCHIPELAGO(.72f,5.4f),BALANCED(.56f,3.1f),
        CONTINENTAL(.34f,2.5f),DRY(.18f,3.7f)
    }
    data class Profile(val seed:Int,val kind:CelestialKind,val style:Int,val water:Float,
        val scale:Float,val faultScale:Float,val iceLatitude:Float,val cloudBias:Float,
        val wind:Float,val tilt:Float,val phase:Float,val atmosphere:Int){
        val cloudy get()=kind==CelestialKind.TERRESTRIAL
        val textureWidth get()=2048
        val cloudWidth get()=if(cloudy)1024 else 0
    }
    fun profile(systemId:Int,bodyIndex:Int,kind:CelestialKind):Profile{
        // Unique for the current 100-system catalog, and unrelated to RNG used
        // by navigation, ownership, anomalies, or the economy.
        val seed=0x504c4100+systemId*65536+bodyIndex*64+kind.ordinal
        val random=Random(seed)
        val variant=random.nextInt(5)
        // Keep the familiar starting habitable world broadly Earth-like.
        val style=if(systemId==0&&bodyIndex==2&&kind==CelestialKind.TERRESTRIAL)2 else variant
        val land=Landform.values()[style]
        val colours=intArrayOf(0x52a9ff,0x52c7d8,0x649fff,0x79b0ed,0xa5c5e9)
        return Profile(seed,kind,style,land.water+random.nextFloat()*.024f-.012f,
            land.scale*(.88f+random.nextFloat()*.24f),9f+style*5f+random.nextFloat()*6f,
            .64f+random.nextFloat()*.29f,(-.018f+style*.023f)+random.nextFloat()*.055f,
            (.55f+random.nextFloat()*.95f)*(if(random.nextBoolean())1f else -1f),
            -23f+random.nextFloat()*46f,random.nextFloat()*360f,colours[style])
    }
    /** Upgrade only the closest world; never allocate 2K for the whole system. */
    fun nearWidth(heapHeadroom:Long)=when{
        heapHeadroom>=80L*1024*1024->2048
        heapHeadroom>=48L*1024*1024->1536
        else->1024
    }
    fun cloudRotation(p:Profile,spin:Float,seconds:Double)=
        (((p.phase+seconds*(spin+p.wind))%360.0+360.0)%360.0).toFloat()
}

/** Original, seam-free spherical color/height maps. Cloud alpha is a separate,
 * independent texture. No GL calls are made here: safe on a single CPU worker. */
internal object PlanetMaps{
    data class Tile(val width:Int,val height:Int,val rgba:ByteArray)
    data class Maps(val surface:Tile,val clouds:Tile?)
    private class Noise(private val seed:Int){
        private fun hash(x:Int,y:Int,z:Int):Float{
            var h=x*73856093 xor y*19349663 xor z*83492791 xor seed
            h=(h xor (h ushr 13))*1274126177
            return ((h xor (h ushr 16)) and 65535)/32767.5f-1f
        }
        fun value(x:Float,y:Float,z:Float):Float{
            val ix=floor(x).toInt();val iy=floor(y).toInt();val iz=floor(z).toInt()
            val a=smooth(x-ix);val b=smooth(y-iy);val c=smooth(z-iz)
            val k0=mix(mix(hash(ix,iy,iz),hash(ix+1,iy,iz),a),mix(hash(ix,iy+1,iz),hash(ix+1,iy+1,iz),a),b)
            val k1=mix(mix(hash(ix,iy,iz+1),hash(ix+1,iy,iz+1),a),mix(hash(ix,iy+1,iz+1),hash(ix+1,iy+1,iz+1),a),b)
            return mix(k0,k1,c)
        }
        fun fbm(x:Float,y:Float,z:Float,octaves:Int=5):Float{
            var f=1f;var a=.55f;var n=0f
            repeat(octaves){n+=value(x*f,y*f,z*f)*a;f*=2.03f;a*=.48f}
            return n
        }
    }
    private fun smooth(x:Float)=x*x*(3f-2f*x)
    private fun band(a:Float,b:Float,x:Float)=smooth(((x-a)/(b-a)).coerceIn(0f,1f))
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    private fun byte(x:Float)=(x.coerceIn(0f,1f)*255f+.5f).toInt()
    private fun rgb(r:Float,g:Float,b:Float)=(byte(r) shl 16) or (byte(g) shl 8) or byte(b)
    private fun blend(a:Int,b:Int,t:Float):Int{
        val k=t.coerceIn(0f,1f)
        fun component(shift:Int)=mix(((a ushr shift) and 255).toFloat(),((b ushr shift) and 255).toFloat(),k).toInt()
        return (component(16) shl 16) or (component(8) shl 8) or component(0)
    }
    private fun shade(c:Int,k:Float)=rgb(((c ushr 16) and 255)/255f*k,((c ushr 8) and 255)/255f*k,(c and 255)/255f*k)
    private val oceanShades=intArrayOf(0x10346d,0x064454,0x0b285d,0x1c3c68,0x24536b)
    private val shelfShades=intArrayOf(0x267d98,0x39a4a1,0x287e92,0x3b849b,0x5a9190)
    private val forestShades=intArrayOf(0x467446,0x376a49,0x4c7746,0x69783f,0x677948)
    private val dryShades=intArrayOf(0xaca181,0xb6a584,0xa28e68,0xc6a477,0xc2a06a)
    private val volcanicRock=intArrayOf(0x28282b,0x4a3832,0x363236,0x262329,0x514b40)
    private val volcanicFire=intArrayOf(0xff6a12,0xffb128,0xe94013,0xfd341c,0xffd05a)
    private val iceShades=intArrayOf(0xadcfe5,0xe3e7ea,0x82a9c6,0xd5e0f0,0xbbd7d5)
    private val iceFault=intArrayOf(0x345878,0x687c8c,0x21475e,0x51638e,0x376f79)
    private val gasDark=intArrayOf(0x885443,0x516a82,0x8c7361,0x526e60,0x584f72)
    private val gasLight=intArrayOf(0xf0d6ad,0xbfddf2,0xf4e8ce,0xc8e2bf,0xd6cbdf)
    private val oreShades=intArrayOf(0x9d6851,0x657989,0xc5b28a,0x684f43,0xc5c2af)
    private val rockShades=intArrayOf(0x90877d,0x787e88,0xb5a28c,0x8e6f61,0xb0b4b5)

    private class Surface(private val p:PlanetAppearance.Profile){
        val noise=Noise(p.seed)
        private val vents=if(p.kind==CelestialKind.VOLCANIC)PlanetGeology.sites(p.seed) else emptyList()
        private val stormRandom=Random(p.seed xor 0x53544f52)
        private val stormY=stormRandom.nextFloat()*.8f-.4f
        private val stormLon=stormRandom.nextFloat()*2f*PI.toFloat()
        private val stormR=sqrt(1f-stormY*stormY)
        private val stormCos=cos(stormLon);private val stormSin=sin(stormLon)
        private val stormX=stormCos*stormR
        private val stormZ=stormSin*stormR
        // Actual sampled quantile, rather than a guess at noise distribution.
        // This gives oceanic and dry worlds reliably different land coverage.
        val sea=if(p.cloudy){
            val values=FloatArray(1536){i->
                val y=1f-2f*(i+.5f)/1536f
                val r=sqrt(1f-y*y)
                val a=i*2.3999632f
                continent(cos(a)*r,y,sin(a)*r)
            }
            values.sort()
            values[(p.water*values.size).toInt().coerceIn(0,values.lastIndex)]
        }else 0f
        fun continent(x:Float,y:Float,z:Float):Float{
            val f=p.scale
            val warp=noise.value(x*2.1f+17f,y*2.1f,z*2.1f)
            val main=noise.fbm(x*f+warp*.8f+12f,y*f+warp*.5f,z*f-warp*.7f)
            return main+noise.value(x*29f+9f,y*29f,z*29f)*.027f
        }
        fun pixel(x:Float,y:Float,z:Float,crater:Float):Int{
            val n=if(p.cloudy)continent(x,y,z) else noise.fbm(x*p.scale+12f,y*p.scale,z*p.scale)
            val detail=noise.value(x*70f,y*70f,z*70f)
            val grain=noise.value(x*148f+7f,y*148f,z*148f)
            val k=p.style
            var elevation=.5f
            val colour=when(p.kind){
                CelestialKind.TERRESTRIAL->{
                    val coast=n-sea
                    val shelf=blend(oceanShades[k],shelfShades[k],band(-.14f,-.006f,coast))
                    val moisture=noise.fbm(x*5f+40f,y*5f,z*5f,3)-abs(y)*.19f+(if(k==4)-.23f else if(k==0).14f else .06f)
                    val dunes=noise.value(x*21f+detail*1.7f,y*21f,z*21f)
                    val climate=band(-.24f,.14f,moisture)
                    var land=blend(dryShades[k],forestShades[k],climate)
                    land=shade(land,1f+detail*.15f+grain*.040f+dunes*(1f-climate)*.09f)
                    val sand=band(.32f,.64f,abs(y))*band(.40f,.72f,1f-climate)
                    land=blend(land,shade(dryShades[k],1.14f+dunes*.12f),sand*.55f)
                    val shore=blend(0xa99c78,land,band(.008f,.050f,coast))
                    val folded=1f-abs(noise.value(x*10f+n*2f,y*12f,z*10f-n*2f))
                    val mountain=PlanetRelief.mountain(coast.coerceAtLeast(0f),folded*folded)*band(0f,.05f,coast)
                    elevation=PlanetRelief.terrestrial(coast,mountain)
                    val ridge=1f-abs(noise.value(x*42f+13f,y*42f,z*42f))
                    val highlands=blend(0x777a71,0xc3b8a6,ridge)
                    val mountainSnow=band(.48f,.83f,mountain+abs(y)*.46f)*band(.065f,.19f,coast)
                    val ground=blend(blend(shelf,shore,band(-.006f,.010f,coast)),highlands,mountain*.66f)
                    val snow=band(p.iceLatitude-.035f,p.iceLatitude+.025f,abs(y)-n*.15f+detail*.015f)
                    blend(ground,0xe3ecf1,max(snow,mountainSnow*.83f))
                }
                CelestialKind.VOLCANIC->{
                    val ridge=abs(noise.value(x*p.faultScale+n*3.4f+detail*.22f,y*p.faultScale+n*.8f,z*p.faultScale-detail*.22f))
                    val distance=ridge*(if(k==2)1.60f else if(k==0).70f else 1f)
                    val core=PlanetRelief.channelCore(distance)
                    val trough=PlanetRelief.channelTrough(distance)
                    val basin=if(k==0||k==4)band(.14f,.33f,n)*band(-.45f,.15f,detail) else 0f
                    var vent=0f
                    var cone=0f
                    for(i in vents.indices){
                        val v=vents[i]
                        val d=(1f-(x*v.x+y*v.y+z*v.z)).coerceAtLeast(0f)
                        vent=max(vent,1f-band(.00012f,.0007f,d))
                        cone=max(cone,band(.00012f,.00065f,d)*(1f-band(.001f,.009f,d)))
                    }
                    val lava=max(max(core*(.58f+n).coerceIn(0f,1f),basin*.85f),vent*.95f)
                    elevation=PlanetRelief.volcanic(n,crater,trough,core)-basin*.055f+cone*.14f-vent*.03f
                    val basalt=blend(volcanicRock[k],0x58453b,band(.04f,.36f,n)*(if(k==1||k==4).48f else .23f))
                    val rock=shade(blend(basalt,0x282021,cone*.38f),(1f+n*.45f+detail*.23f+grain*.055f+crater*.7f-trough*.22f).coerceAtLeast(.2f))
                    blend(rock,volcanicFire[k],lava)
                }
                CelestialKind.GAS->{
                    val warp=noise.fbm(x*7f,y*13f,z*7f,4)
                    val bands=17f+k*9f
                    val v=(.5f+.30f*sin(y*bands+warp*(4f+k))+.15f*sin(y*(bands*2.73f)+warp*8f)+.065f*sin(y*bands*8.3f+warp*17f)+detail*.055f).coerceIn(0f,1f)
                    elevation=PlanetRelief.GAS_HEIGHT
                    val base=blend(gasDark[k],gasLight[k],v)
                    // A distinct rotating-storm-shaped vortex in the gas bands.
                    val along=x*stormX+y*stormY+z*stormZ
                    val east=x*(-stormSin)+z*stormCos
                    val north=y*stormR-(x*stormCos+z*stormSin)*stormY
                    val distance=sqrt(east*east*.55f+north*north*2.2f)
                    if(along>.93f&&distance<.20f){
                        val spiral=.5f+.5f*sin(distance*92f+atan2(north,east)*2f+warp*4f)
                        val eye=blend(gasDark[k],gasLight[k],spiral)
                        blend(base,eye,(1f-band(.12f,.20f,distance))*.72f)
                    }else base
                }
                CelestialKind.ICE->{
                    val ridge=abs(noise.value(x*p.faultScale+n*3f,y*p.faultScale,z*p.faultScale))
                    val distance=ridge*(if(k==1)1.7f else if(k==2).65f else 1f)
                    val core=PlanetRelief.channelCore(distance)
                    val trough=PlanetRelief.channelTrough(distance)
                    elevation=PlanetRelief.ice(n,trough,core)
                    val glacier=band(-.22f,.18f,n+noise.value(x*12f+4f,y*18f,z*12f)*.18f)
                    val iceBase=blend(iceShades[k],if(k==0||k==2)0x4d8cac else 0xc4c9ce,glacier*.40f)
                    val frost=shade(iceBase,1f+n*.18f+detail*.09f+grain*.035f-trough*.10f)
                    val plates=if(k==3||k==4)blend(frost,0x7c8c96,band(-.30f,-.10f,-n)*.30f) else frost
                    blend(plates,iceFault[k],trough*.24f+core*.46f)
                }
                else->{
                    val strata=noise.value(x*(15f+k*3f),y*(15f+k*3f),z*(15f+k*3f))
                    if(p.kind==CelestialKind.ROCK){
                        val fault=abs(noise.value(x*p.faultScale+n*3f,y*p.faultScale+n*2f,z*p.faultScale-n*3f))
                        val canyon=PlanetRelief.channelTrough(fault)*(if(k==0||k==3)1f else .48f)
                        val fold=1f-abs(noise.value(x*12f+strata*1.4f,y*12f,z*12f))
                        val mountain=band(.05f,.38f,n)*fold*fold
                        val mineral=band(-.18f,.25f,strata+n*.54f)
                        val ore=oreShades[k]
                        elevation=PlanetRelief.airless(n,crater)+mountain*.18f-canyon*.16f
                        val ground=blend(rockShades[k],ore,mineral*.58f)
                        shade(ground,1f+n*.42f+strata*.13f+detail*.11f+grain*.035f+crater*.85f+mountain*.22f-canyon*.32f)
                    }else{
                        elevation=PlanetRelief.airless(n,crater)
                        shade(rockShades[k],1f+n*.40f+strata*.07f+detail*.08f+grain*.025f+crater*.70f)
                    }
                }
            }
            return (colour shl 8) or byte(elevation.coerceIn(.03f,.97f))
        }
        fun cloud(x:Float,y:Float,z:Float):Int{
            val w=noise.value(x*3.2f+73f,y*3.2f,z*3.2f)
            val jet=sin(y*(9f+p.style*2.5f)+w*2f)*(.8f+p.style*.21f)
            val scale=6.8f+p.style*.8f
            val flow=noise.fbm(x*scale+w*2.4f+jet+91f,y*(scale+2f)+w*1.2f,z*scale-w*2.0f-jet,5)
            val filaments=noise.value(x*38f+72f+w*2f,y*46f,z*38f-w*3f)*.075f
            val bands=(1f-abs(y))*.028f+.041f*cos(y*(15f+p.style*2f)+w*4f)
            val density=band(p.cloudBias-.045f,p.cloudBias+.21f,flow+filaments+bands)
            val c=mix(.68f,1f,density)
            return (rgb(c,c,minOf(1f,c+.025f)) shl 8) or byte(density*.85f)
        }
    }

    fun measuredWater(p:PlanetAppearance.Profile):Float{
        require(p.cloudy)
        val surface=Surface(p)
        var ocean=0
        repeat(3072){i->
            val y=1f-2f*(i+.5f)/3072f;val r=sqrt(1f-y*y);val a=i*2.3999632f+.4f
            if(surface.continent(cos(a)*r,y,sin(a)*r)<surface.sea)ocean++
        }
        return ocean/3072f
    }
    fun generate(p:PlanetAppearance.Profile,width:Int=p.textureWidth,cloudWidth:Int=p.cloudWidth):Maps{
        val surface=Surface(p)
        val craters=if(p.kind==CelestialKind.VOLCANIC||p.kind==CelestialKind.MOON||p.kind==CelestialKind.ROCK)
            PlanetCraters.height(width,width/2,p.seed xor 0x434154,
                if(p.kind==CelestialKind.VOLCANIC).35f+p.style*.12f else .55f+p.style*.22f,p.kind==CelestialKind.ROCK) else null
        val terrain=tile(width){x,y,z,ix->surface.pixel(x,y,z,craters?.get(ix)?:0f)}
        val cloud=if(p.cloudy&&cloudWidth>0)tile(cloudWidth){x,y,z,_->surface.cloud(x,y,z)} else null
        return Maps(terrain,cloud)
    }
    private inline fun tile(width:Int,pixel:(Float,Float,Float,Int)->Int):Tile{
        require(width>=2&&width%2==0)
        val height=width/2
        val bytes=ByteArray(width*height*4)
        val cosLon=FloatArray(width){cos((it+.5f)/width*2f*PI.toFloat())}
        val sinLon=FloatArray(width){sin((it+.5f)/width*2f*PI.toFloat())}
        for(row in 0 until height){
            if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
            val angle=(row+.5f)/height*PI.toFloat()
            val ny=cos(angle);val ring=sin(angle)
            for(col in 0 until width){
                val i=row*width+col
                val colour=pixel(cosLon[col]*ring,ny,sinLon[col]*ring,i)
                val offset=i*4
                bytes[offset]=(colour ushr 24).toByte();bytes[offset+1]=(colour ushr 16).toByte()
                bytes[offset+2]=(colour ushr 8).toByte();bytes[offset+3]=colour.toByte()
            }
        }
        return Tile(width,height,bytes)
    }
}
