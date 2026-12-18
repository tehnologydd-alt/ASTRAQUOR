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
        fun beam(a:Vector3,b:Vector3,w:Float){
            val axis=b.cpy().sub(a).nor()
            val u=axis.cpy().crs(if(abs(axis.y)>.9f)Vector3.X else Vector3.Y).nor().scl(w/2)
            val v=axis.cpy().crs(u).nor().scl(w/2)
            fun ring(p:Vector3)=listOf(p.cpy().add(u).add(v),p.cpy().sub(u).add(v),p.cpy().sub(u).sub(v),p.cpy().add(u).sub(v))
            val x=ring(a);val y=ring(b)
            for(i in 0..3){val j=(i+1)%4;hull.rect(x[i],x[j],y[j],y[i],Vector3())}
            hull.rect(x[3],x[2],x[1],x[0],Vector3());hull.rect(y[0],y[1],y[2],y[3],Vector3())
        }
        fun tank(x:Float,y:Float,z:Float,r:Float,h:Float){
            for(i in 0..15){
                fun v(j:Int,yy:Float,k:Float):Vector3{val a=j*PI.toFloat()/8;return Vector3(x+cos(a)*r*k,yy,z+sin(a)*r*k)}
                val j=i+1
                hull.rect(v(i,y-h*.4f,1f),v(i,y+h*.4f,1f),v(j,y+h*.4f,1f),v(j,y-h*.4f,1f),Vector3())
                hull.rect(v(i,y+h*.4f,1f),v(i,y+h*.5f,.65f),v(j,y+h*.5f,.65f),v(j,y+h*.4f,1f),Vector3())
                hull.rect(v(i,y-h*.5f,.65f),v(i,y-h*.4f,1f),v(j,y-h*.4f,1f),v(j,y-h*.5f,.65f),Vector3())
                hull.rect(Vector3(x,y+h*.5f,z),v(j,y+h*.5f,.65f),v(i,y+h*.5f,.65f),Vector3(x,y+h*.5f,z),Vector3())
                hull.rect(Vector3(x,y-h*.5f,z),v(i,y-h*.5f,.65f),v(j,y-h*.5f,.65f),Vector3(x,y-h*.5f,z),Vector3())
            }
        }
        when(kind){
            0->{
                module(0f,0f,-.78f,1.65f,.48f,.45f)
                for(side in listOf(-1f,1f)){
                    module(side*.78f,-.28f,.10f,.30f,.38f,1.85f)
                    for(i in 0..3){
                        val z=-.65f+i*.49f
                        beam(Vector3(side*.78f,-.1f,z),Vector3(side*.78f,.65f,z),.095f)
                        beam(Vector3(side*.78f,.65f,z),Vector3(side*.30f,.65f,z),.08f)
                        beam(Vector3(side*.78f,-.1f,z),Vector3(side*.78f,.65f,z+.35f),.045f)
                        light.box(side*.30f,.59f,z,.08f,.05f,.09f)
                    }
                    beam(Vector3(side*.78f,.65f,-.75f),Vector3(side*.78f,.65f,.90f),.10f)
                }
                for(z in listOf(-.55f,.15f,.85f))beam(Vector3(-.78f,.65f,z),Vector3(.78f,.65f,z),.08f)
                dark.box(0f,-.48f,.20f,1.25f,.08f,1.70f)
            }
            1->{
                module(0f,-.30f,0f,1.15f,.42f,1.60f)
                for(side in listOf(-1f,1f))for(i in -1..1){
                    val z=i*.48f
                    tank(side*.49f,.23f,z,.19f,.76f)
                    trim.box(side*.49f,.12f,z,.39f,.055f,.39f)
                    beam(Vector3(side*.49f,.58f,z),Vector3(0f,.58f,z),.07f)
                }
                module(0f,.27f,0f,.27f,.38f,1.45f)
                dock(0f,-.30f,.85f,.48f,.28f,.42f)
            }
            2->{
                module(0f,0f,0f,.48f,.55f,1.35f)
                for(side in listOf(-1f,1f)){
                    module(side*.72f,-.12f,0f,.85f,.30f,1.38f)
                    for(i in -1..1){
                        module(side*.72f,.15f,i*.42f,.64f,.22f,.34f)
                        dock(side*.72f,-.13f,i*.42f+.19f,.48f,.22f,.20f)
                    }
                    beam(Vector3(0f,.32f,-.55f),Vector3(side*1.10f,.32f,-.55f),.08f)
                }
                armored(0f,.40f,-.30f,.38f,.28f,.50f)
            }
            else->{
                armored(0f,0f,0f,1.48f,.65f,1.50f)
                armored(0f,.38f,-.15f,.95f,.35f,1.05f)
                armored(0f,.65f,-.30f,.45f,.30f,.50f)
                for(side in listOf(-1f,1f))for(z in listOf(-.55f,.55f)){
                    armored(side*.73f,.06f,z,.50f,.48f,.48f)
                    tank(side*.73f,.36f,z,.17f,.18f)
                    armored(side*.73f,.49f,z,.25f,.16f,.30f)
                    for(dx in listOf(-.07f,.07f))hull.box(side*.73f+dx,.50f,z+.23f,.055f,.055f,.38f)
                }
                dock(0f,-.12f,.85f,.52f,.30f,.40f)
            }
        }
        for(i in -3..3)glass.box(i*.045f,.10f,-.77f,.025f,.035f,.018f)
        val radius=faces.maxOf{maxOf(it.a.len(),it.b.len(),it.c.len())}
        val body=com.astraquor.game.model.AltairSystem.stations[kind]
        return VektarFleet.Ship(body.name,(body.radius*2).toInt(),faces,radius,emptyList())
    }
}
