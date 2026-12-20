package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

/** Visual parameters are derived from the immutable system ID; never from
 * ownership, frame rate, save order or a new random seed on each visit. */
enum class NebulaStyle(val title:String,val primary:SkyRgb,val secondary:SkyRgb){
    ORIGINAL("Альтаирская",SkyRgb(.15f,.04f,.12f),SkyRgb(.05f,.04f,.16f)),
    CYAN("Голубая",SkyRgb(.055f,.25f,.38f),SkyRgb(.025f,.085f,.22f)),
    CRIMSON("Красная",SkyRgb(.42f,.075f,.055f),SkyRgb(.20f,.035f,.11f)),
    VIOLET("Фиолетовая",SkyRgb(.23f,.085f,.43f),SkyRgb(.09f,.045f,.23f)),
    AMBER("Янтарная",SkyRgb(.40f,.23f,.065f),SkyRgb(.19f,.07f,.035f)),
    EMERALD("Бирюзовая",SkyRgb(.055f,.27f,.21f),SkyRgb(.035f,.13f,.26f)),
    DARK("Тёмная",SkyRgb(.085f,.10f,.14f),SkyRgb(.035f,.044f,.07f))
}
data class SkyRgb(val r:Float,val g:Float,val b:Float)
data class SkyProfile(val seed:Int,val style:NebulaStyle,val starCount:Int,val density:Float,
    val yaw:Float,val pitch:Float,val roll:Float,val cloudOffset:Float,
    val galaxy:Boolean,val galaxyAzimuth:Float,val galaxyElevation:Float,val galaxyTilt:Float,
    val anomaly:Boolean)
data class BackgroundStar(val x:Float,val y:Float,val z:Float,val colour:SkyRgb,val radius:Float)
data class SolarRay(val x:Float,val y:Float,val z:Float,val colour:SkyRgb,val strength:Float)
data class SolarField(val rays:List<SolarRay>,val ambient:SkyRgb)

object GalaxyEnvironment{
    fun profile(system:GalaxySystem):SkyProfile{
        if(system.id==0)return SkyProfile(109,NebulaStyle.ORIGINAL,1300,.5f,0f,0f,0f,0f,false,0f,0f,0f,false)
        val seed=0x47534b59 xor (system.id*100003)
        val r=Random(seed)
        val themes=listOf(NebulaStyle.CYAN,NebulaStyle.CRIMSON,NebulaStyle.VIOLET,NebulaStyle.AMBER,NebulaStyle.EMERALD,NebulaStyle.DARK)
        val style=when(system.type){
            SystemType.RED_DWARF->if(system.id%2==0)NebulaStyle.CRIMSON else NebulaStyle.DARK
            SystemType.BLUE_GIANT->if(system.id%2==0)NebulaStyle.CYAN else NebulaStyle.VIOLET
            SystemType.ANOMALOUS->if(system.id%2==0)NebulaStyle.VIOLET else NebulaStyle.EMERALD
            else->themes[r.nextInt(themes.size)]
        }
        val density=if(style==NebulaStyle.DARK)r.nextDouble(.16,.39).toFloat() else r.nextDouble(.50,1.0).toFloat()
        return SkyProfile(seed,style,if(style==NebulaStyle.DARK)r.nextInt(460,850) else r.nextInt(850,1901),density,
            r.nextFloat()*360f,r.nextFloat()*160f-80f,r.nextFloat()*360f,r.nextFloat()*24f,
            system.id%3==0,r.nextFloat()*360f,r.nextFloat()*100f-50f,r.nextFloat()*360f,system.type==SystemType.ANOMALOUS)
    }
    fun stars(profile:SkyProfile):List<BackgroundStar>{
        val r=Random(profile.seed xor 0x5a17)
        val pc=profile.style.primary
        return List(profile.starCount){i->
            val az=r.nextDouble(0.0,2*PI)
            val y=if(i%5==0&&profile.style!=NebulaStyle.DARK)r.nextDouble(-.12,.12) else r.nextDouble(-1.0,1.0)
            val h=sqrt(1-y*y);val radius=r.nextDouble(110.0,135.0)
            val intensity=if(i%13==0)r.nextDouble(.68,.98).toFloat() else r.nextDouble(.29,.67).toFloat()
            val colour=when(r.nextInt(7)){
                0->SkyRgb(intensity,.81f*intensity,.64f*intensity)
                1,2->SkyRgb(.55f*intensity,.76f*intensity,intensity)
                3->SkyRgb(intensity*(.8f+.15f*pc.r),intensity*(.8f+.15f*pc.g),intensity*(.8f+.15f*pc.b))
                else->SkyRgb(intensity,.95f*intensity,.89f*intensity)
            }
            BackgroundStar((cos(az)*h*radius).toFloat(),(y*radius).toFloat(),(sin(az)*h*radius).toFloat(),colour,
                if(i%13==0)r.nextDouble(1.15,1.85).toFloat() else r.nextDouble(.45,.90).toFloat())
        }
    }
    /** Star colours preserve readable armour and UI. Strength is bounded for
     * gameplay lighting; the game is not an astronomical radiation model. */
    fun colour(kind:CelestialKind):SkyRgb=when(kind){
        CelestialKind.RED_STAR->SkyRgb(1f,.59f,.43f)
        CelestialKind.BLUE_STAR->SkyRgb(.57f,.78f,1f)
        CelestialKind.WHITE_STAR->SkyRgb(.89f,.95f,1f)
        else->SkyRgb(1f,.88f,.67f)
    }
    fun sunlight(system:GalaxySystem,x:Double,y:Double,z:Double,sky:SkyProfile=profile(system)):SolarField{
        val rays=system.objects.filter{it.kind.stellar}.map{obj->
            val b=obj.body;val dx=b.x-x;val dy=b.y-y;val dz=b.z-z
            val d=sqrt(dx*dx+dy*dy+dz*dz).coerceAtLeast(1.0)
            val apparent=(b.radius/d)/.075
            val intensity=(.58+apparent*.70).coerceIn(.65,1.50).toFloat()
            val direction=if(d<=1.0)SolarRay(0f,1f,0f,colour(obj.kind),intensity) else
                SolarRay((dx/d).toFloat(),(dy/d).toFloat(),(dz/d).toFloat(),colour(obj.kind),intensity)
            direction
        }.sortedByDescending{it.strength}.take(2)
        val tint=sky.style.primary
        return SolarField(rays,SkyRgb(.76f+tint.r*.36f,.78f+tint.g*.35f,.82f+tint.b*.30f))
    }
}
