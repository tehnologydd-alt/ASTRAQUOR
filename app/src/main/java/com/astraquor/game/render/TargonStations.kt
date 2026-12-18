package com.astraquor.game.render
import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import com.astraquor.game.render.VektarFleet.Surface
object TargonStations {
    private class Part(val surface:Surface,val faces:MutableList<VektarFleet.Face>){
        fun rect(a:Vector3,b:Vector3,c:Vector3,d:Vector3,n:Vector3){
            fun tri(a:Vector3,b:Vector3,c:Vector3){
                if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>1e-12f)faces.add(VektarFleet.Face(a,b,c,surface))
            }
            tri(a,b,c);tri(a,c,d)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            fun v(i:Int)=Vector3(x+(if(i and 1==0)-w/2 else w/2),y+(if(i and 2==0)-h/2 else h/2),z+(if(i and 4==0)-d/2 else d/2))
            for(q in listOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3)))rect(v(q[0]),v(q[1]),v(q[2]),v(q[3]),Vector3())
        }
    }
    val ships by lazy{(0..3).map{build(it)}}
    private fun build(kind:Int):VektarFleet.Ship{
        val faces=mutableListOf<VektarFleet.Face>()
        val hull=Part(Surface.TARGON_ARMOR,faces)
        val dark=Part(Surface.DARK,faces)
        val trim=Part(Surface.TARGON_OCHRE,faces)
        val light=Part(Surface.TARGON_LIGHT,faces)
        val glass=Part(Surface.SIRAN_LIGHT,faces)
        fun armored(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            val cut=min(w,h)*.24f
            val outline=listOf(
                -w/2+cut to -h/2, w/2-cut to -h/2,
                w/2 to -h/2+cut,w/2 to h/2-cut,
                w/2-cut to h/2,-w/2+cut to h/2,
                -w/2 to h/2-cut,-w/2 to -h/2+cut)
            fun v(i:Int,zz:Float,k:Float):Vector3{
                val q=outline[i%8];return Vector3(x+q.first*k,y+q.second*k,z+zz)
            }
            fun face(a:Vector3,b:Vector3,c:Vector3,d:Vector3){
                val n=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
                hull.rect(a,b,c,d,n)
            }
            for(i in 0..7){
                val j=(i+1)%8
                face(v(j,-d*.38f,1f),v(i,-d*.38f,1f),v(i,d*.38f,1f),v(j,d*.38f,1f))
                face(v(j,-d*.5f,.76f),v(i,-d*.5f,.76f),v(i,-d*.38f,1f),v(j,-d*.38f,1f))
                face(v(j,d*.38f,1f),v(i,d*.38f,1f),v(i,d*.5f,.76f),v(j,d*.5f,.76f))
                face(Vector3(x,y,z-d*.5f),v(j,-d*.5f,.76f),v(i,-d*.5f,.76f),Vector3(x,y,z-d*.5f))
                face(Vector3(x,y,z+d*.5f),v(i,d*.5f,.76f),v(j,d*.5f,.76f),Vector3(x,y,z+d*.5f))
            }
        }
        fun module(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            armored(x,y,z,w,h,d)
            for(side in listOf(-1f,1f)){
                for(i in 0..4){
                    val zz=z+d*((i+.5f)/5f-.5f)
                    hull.box(x,y+side*(h*.5f+.008f),zz,w*.64f,.025f,d*.175f)
                    dark.box(x+side*w*.49f,y,zz,.025f,h*.44f,d*.055f)
                    light.box(x+side*(w*.5f+.016f),y+h*.18f,zz,.018f,.028f,d*.10f)
                }
            }
        }
        fun dock(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            dark.box(x,y-h*.5f,z,w,.065f,d)
            dark.box(x,y+h*.5f,z,w,.065f,d)
            for(side in listOf(-1f,1f)){
                hull.box(x+side*w*.5f,y,z,.07f,h,d)
                for(i in 0..5)light.box(x+side*(w*.5f-.045f),y-h*.36f,z+d*(i/5f-.5f),.025f,.025f,.045f)
            }
            dark.box(x,y,z-d*.5f,w,h,.07f)
            trim.box(x,y+h*.5f,z+d*.5f,w,.085f,.06f)
            dark.box(x,y-h*.5f-.04f,z+d*.72f,w*1.18f,.09f,d*.48f)
            for(side in listOf(-1f,1f)){
                armored(x+side*w*.57f,y,z+d*.36f,.13f,h*1.25f,.30f)
                for(i in 0..5)light.box(x+side*w*.49f,y-h*.5f+.012f,z+d*(.51f+i*.065f),.035f,.012f,.025f)
            }
        }
        when(kind){
            0->{
                module(0f,0f,-.48f,1.18f,.30f,.38f)
                for(side in listOf(-1f,1f)){
                    module(side*.65f,0f,.12f,.28f,.28f,1.48f)
                    for(i in 0..3){
                        val z=-.35f+i*.32f
                        hull.box(side*.47f,.25f,z,.40f,.10f,.10f)
                        dark.box(side*.65f,.40f,z,.10f,.34f,.10f)
                        light.box(side*.45f,.30f,z,.035f,.035f,.07f)
                    }
                }
                dock(0f,0f,.24f,.76f,.44f,1.02f)
            }
            1->{
                module(0f,0f,0f,.72f,.38f,1.15f)
                for(side in listOf(-1f,1f)){
                    module(side*.54f,-.06f,0f,.34f,.28f,.95f)
                    for(i in -1..1){
                        val z=i*.30f
                        hull.box(side*.54f,.28f,z,.24f,.48f,.23f)
                        dark.box(side*.54f,.55f,z,.18f,.09f,.18f)
                        trim.box(side*.54f,.40f,z,.26f,.045f,.25f)
                        dark.box(side*.30f,.12f,z,.38f,.10f,.10f)
                    }
                }
                dock(0f,-.10f,.66f,.40f,.24f,.30f)
            }
            2->{
                module(0f,0f,0f,.58f,.30f,1.25f)
                for(side in listOf(-1f,1f)){
                    dark.box(side*.48f,0f,0f,.48f,.14f,1.12f)
                    for(i in -1..1){
                        module(side*.53f,.04f,i*.36f,.34f,.26f,.29f)
                        trim.box(side*.53f,.19f,i*.36f,.34f,.03f,.045f)
                    }
                    dock(side*.52f,-.20f,.30f,.34f,.20f,.52f)
                }
                module(0f,.26f,-.25f,.42f,.22f,.48f)
            }
            else->{
                module(0f,0f,0f,.82f,.42f,1.35f)
                for(side in listOf(-1f,1f)){
                    module(side*.53f,0f,0f,.36f,.34f,.88f)
                    for(i in -1..1){
                        val z=i*.30f
                        hull.box(side*.53f,.25f,z,.23f,.14f,.23f)
                        dark.box(side*.53f,.34f,z,.15f,.07f,.29f)
                        hull.box(side*.53f,.36f,z+.20f,.06f,.06f,.28f)
                    }
                }
                dock(0f,-.10f,.72f,.45f,.26f,.34f)
                hull.box(0f,.37f,-.36f,.38f,.26f,.38f)
            }
        }
        armored(0f,.28f,-.44f,.38f,.20f,.32f)
        for(side in listOf(-1f,1f)){
            armored(side*.46f,-.24f,-.24f,.20f,.30f,.38f)
            for(i in 0..5)dark.box(side*.46f,-.39f,-.38f+i*.052f,.15f,.035f,.022f)
        }
        for(i in -2..2)glass.box(i*.055f,.30f,-.287f,.038f,.042f,.015f)
        dark.box(0f,.48f,-.44f,.035f,.25f,.035f)
        light.box(0f,.62f,-.44f,.065f,.04f,.065f)

        val radius=faces.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())}
        val body=com.astraquor.game.model.AltairSystem.stations[kind]
        return VektarFleet.Ship(body.name,(body.radius*2).toInt(),faces,radius,emptyList())
    }
}
