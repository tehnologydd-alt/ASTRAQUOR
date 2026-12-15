package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Shared mesh data for both OpenGL flight view and the interactive hangar preview.
 * +Z is the bow; -Z is the engine end. Distances are normalized for display,
 * not physical combat dimensions. */
object VektarFleet {
    enum class Surface(val rgb:Int,val emissive:Boolean=false){
        HULL(0x39414e), DARK(0x151a24), PLATE(0x707989), RED(0x8f1725),
        LIGHT(0xff233b,true), ENGINE(0xff6a4d,true), GLASS(0x222e40), MARK(0xffb3b8,true)
    }
    data class Face(val a:Vector3,val b:Vector3,val c:Vector3,val surface:Surface){
        fun normal()=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
    }
    data class Ship(val name:String,val lengthMeters:Int,val faces:List<Face>,val radius:Float)
    private data class Spec(val name:String,val length:Int,val width:Float,val depth:Float,val wing:Float,val engines:Int,val turrets:Int,val decks:Int)
    private val specs=listOf(
        Spec("Разведчик",18,1.42f,.36f,.78f,2,0,0),
        Spec("Истребитель",28,2.02f,.42f,1.16f,2,2,0),
        Spec("Перехватчик",46,1.66f,.48f,.92f,3,2,0),
        Spec("Корвет",120,2.28f,.68f,1.18f,3,3,1),
        Spec("Фрегат",280,2.60f,.86f,1.36f,4,5,2),
        Spec("Линкор",620,2.94f,1.04f,1.55f,6,7,3)
    )
    val ships:List<Ship> by lazy { specs.mapIndexed { i,s -> build(i,s) } }

    private class Mesh {
        val faces=mutableListOf<Face>()
        private fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
        fun triangle(a:Vector3,b:Vector3,c:Vector3,s:Surface){
            if(b.cpy().sub(a).crs(c.cpy().sub(a)).len2()>0.00000001f)faces.add(Face(a,b,c,s))
        }
        private fun polygon(points:List<Vector3>,center:Vector3,s:Surface){
            if(points.size<3)return
            val n=points[1].cpy().sub(points[0]).crs(points[2].cpy().sub(points[0]))
            val faceCenter=Vector3()
            points.forEach{faceCenter.add(it)};faceCenter.scl(1f/points.size)
            val p=if(n.dot(faceCenter.sub(center))>=0f)points else points.reversed()
            for(i in 1 until p.lastIndex)triangle(p[0],p[i],p[i+1],s)
        }
        /** Beveled octagonal cross sections along the longitudinal axis. */
        fun loft(x:Float,y:Float,zs:FloatArray,widths:FloatArray,heights:FloatArray,top:Surface,side:Surface,bottom:Surface){
            val rings=zs.indices.map{i->
                val w=widths[i]/2;val h=heights[i]/2
                listOf(v(x-w*.72f,y+h,zs[i]),v(x+w*.72f,y+h,zs[i]),v(x+w,y+h*.45f,zs[i]),v(x+w,y-h*.45f,zs[i]),
                    v(x+w*.72f,y-h,zs[i]),v(x-w*.72f,y-h,zs[i]),v(x-w,y-h*.45f,zs[i]),v(x-w,y+h*.45f,zs[i]))
            }
            val center=v(x,y,(zs.first()+zs.last())/2)
            polygon(rings.first(),center,side);polygon(rings.last(),center,side)
            for(i in 0 until rings.lastIndex){
                for(j in 0..7){
                    val k=(j+1)%8
                    val surface=when(j){0->top;4->bottom;else->side}
                    polygon(listOf(rings[i][j],rings[i][k],rings[i+1][k],rings[i+1][j]),center,surface)
                }
            }
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float,s:Surface){
            loft(x,y,floatArrayOf(z-l/2,z+l/2),floatArrayOf(w,w),floatArrayOf(h,h),s,s,s)
        }
        fun wing(sign:Int,y:Float,span:Float,rootZ:Float,tipZ:Float,thick:Float){
            val a=v(sign*.28f,y,rootZ+.92f);val b=v(sign*span,y,tipZ);val c=v(sign*.48f,y,rootZ-.54f)
            val d=a.cpy().add(0f,-thick,0f);val e=b.cpy().add(0f,-thick,0f);val f=c.cpy().add(0f,-thick,0f)
            val center=a.cpy().add(b).add(c).add(d).add(e).add(f).scl(1f/6)
            polygon(listOf(a,b,c),center,Surface.PLATE);polygon(listOf(d,e,f),center,Surface.DARK)
            polygon(listOf(a,d,e,b),center,Surface.HULL);polygon(listOf(b,e,f,c),center,Surface.RED);polygon(listOf(c,f,d,a),center,Surface.HULL)
            val inset=a.cpy().lerp(b,.18f).lerp(c,.16f).add(0f,.012f,0f)
            val edge=b.cpy().lerp(a,.14f).lerp(c,.07f).add(0f,.012f,0f)
            val inner=c.cpy().lerp(a,.25f).lerp(b,.10f).add(0f,.012f,0f)
            polygon(listOf(inset,edge,inner),center,Surface.RED)
        }
        /** A convex angular armor plate with separate top and bottom vertices.
         * The points define the actual planform, not a scaled copy of one wing. */
        fun armor(points:List<Vector3>,thickness:Float,top:Surface,edge:Surface=Surface.HULL){
            val low=points.map{it.cpy().add(0f,-thickness,0f)}
            val center=Vector3()
            points.forEach{center.add(it)};center.scl(1f/points.size).sub(0f,thickness/2,0f)
            polygon(points,center,top);polygon(low,center,Surface.DARK)
            for(i in points.indices){
                val j=(i+1)%points.size
                polygon(listOf(points[i],low[i],low[j],points[j]),center,edge)
            }
        }
        fun plate(side:Int,y:Float,thickness:Float,top:Surface,vararg xz:Float){
            require(xz.size>=6&&xz.size%2==0)
            armor(xz.indices.filter{it%2==0}.map{v(side*xz[it],y,xz[it+1])},thickness,top)
        }
        /** A luminous strip attached to a real plate, not a floating line. */
        fun strip(x1:Float,z1:Float,x2:Float,z2:Float,y:Float,width:Float){
            val dx=x2-x1;val dz=z2-z1;val l=sqrt(dx*dx+dz*dz)
            val nx=-dz/l*width/2;val nz=dx/l*width/2
            armor(listOf(v(x1+nx,y,z1+nz),v(x2+nx,y,z2+nz),v(x2-nx,y,z2-nz),v(x1-nx,y,z1-nz)),.013f,Surface.LIGHT,Surface.RED)
        }
        fun engine(x:Float,y:Float,z:Float,r:Float){
            loft(x,y,floatArrayOf(z-.34f,z+.30f),floatArrayOf(r*2,r*2.3f),floatArrayOf(r*2,r*2.3f),Surface.HULL,Surface.DARK,Surface.HULL)
            // Recessed-looking nozzle and bright core, with distinct dark outer sleeve.
            loft(x,y,floatArrayOf(z-.39f,z-.33f),floatArrayOf(r*1.55f,r*1.55f),floatArrayOf(r*1.55f,r*1.55f),Surface.DARK,Surface.DARK,Surface.DARK)
            loft(x,y,floatArrayOf(z-.41f,z-.39f),floatArrayOf(r*1.12f,r*1.12f),floatArrayOf(r*1.12f,r*1.12f),Surface.ENGINE,Surface.LIGHT,Surface.ENGINE)
        }
        fun turret(x:Float,y:Float,z:Float,size:Float){
            box(x,y,z,size,size*.28f,size*.78f,Surface.DARK)
            box(x,y+size*.16f,z,size*.76f,size*.24f,size*.62f,Surface.PLATE)
            for(side in listOf(-1,1)){
                box(x+side*size*.19f,y+size*.19f,z+size*.55f,size*.13f,size*.12f,size*.84f,Surface.HULL)
                box(x+side*size*.19f,y+size*.19f,z+size*.97f,size*.16f,size*.15f,size*.10f,Surface.RED)
            }
        }
        fun emblem(y:Float,z:Float,scale:Float){
            // Nested open triangular Vektar insignia, on the horizontal armor plate.
            fun segment(x1:Float,z1:Float,x2:Float,z2:Float,thick:Float){
                val dx=x2-x1;val dz=z2-z1;val len=sqrt(dx*dx+dz*dz)
                val nx=-dz/len*thick;val nz=dx/len*thick
                val a=v(x1+nx,y,z1+nz+z);val b=v(x2+nx,y,z2+nz+z)
                val c=v(x2-nx,y,z2-nz+z);val d=v(x1-nx,y,z1-nz+z)
                polygon(listOf(a,b,c,d),v(0f,y-.1f,z),Surface.MARK)
            }
            for(k in listOf(1f,.48f)){
                val r=scale*k;val w=scale*.055f
                segment(0f,r,-r*.84f,-r*.53f,w);segment(-r*.84f,-r*.53f,r*.84f,-r*.53f,w);segment(r*.84f,-r*.53f,0f,r,w)
            }
        }
    }
    /** Three individually constructed silhouettes, traced qualitatively from
     * the approved red fleet sheet (front three ships). The sheet gives a
     * three-quarter view, so unseen surfaces are interpreted, not measured. */
    private fun buildLight(index:Int,s:Spec):Ship{
        val m=Mesh()
        when(index){
            0->{
                // Compact narrow arrow, small rear fins, exposed paired drives.
                m.loft(0f,0f,floatArrayOf(-1.85f,-1.45f,-.65f,.28f,1.58f,2.30f),
                    floatArrayOf(.67f,1.18f,1.26f,.91f,.28f,.028f),
                    floatArrayOf(.36f,.48f,.45f,.31f,.13f,.025f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                m.loft(0f,.15f,floatArrayOf(-1.48f,-.62f,.15f,1.60f,2.20f),
                    floatArrayOf(.48f,.62f,.46f,.14f,.025f),floatArrayOf(.17f,.27f,.17f,.045f,.02f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.30f,floatArrayOf(-.92f,-.65f,-.18f,.30f),
                    floatArrayOf(.19f,.37f,.30f,.07f),floatArrayOf(.09f,.19f,.13f,.035f),
                    Surface.GLASS,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.105f,.13f,Surface.PLATE,.22f,.20f,.61f,-.30f,.86f,-1.32f,.48f,-1.68f,.20f,-.90f)
                    m.plate(side,.119f,.035f,Surface.RED,.30f,-.12f,.58f,-.45f,.74f,-1.22f,.44f,-1.14f)
                    m.loft(side*.40f,-.055f,floatArrayOf(-1.96f,-1.42f,-.64f,.16f),
                        floatArrayOf(.27f,.38f,.31f,.06f),floatArrayOf(.28f,.35f,.25f,.08f),Surface.HULL,Surface.DARK,Surface.DARK)
                    m.engine(side*.40f,-.055f,-1.96f,.14f)
                    m.strip(side*.38f,-.46f,side*.13f,.94f,.244f,.027f)
                    m.box(side*.27f,.30f,-1.02f,.12f,.08f,.34f,Surface.DARK)
                    m.box(side*.27f,.346f,-.94f,.07f,.02f,.12f,Surface.LIGHT)
                }
                m.box(0f,.45f,-.75f,.065f,.07f,.26f,Surface.PLATE)
                m.emblem(.285f,.40f,.12f)
            }
            1->{
                // Distinct swept fighter: narrow spear nose, a broad segmented
                // shoulder, sharply trailing wing tips and chunky gun pods.
                m.loft(0f,0f,floatArrayOf(-1.75f,-1.20f,-.44f,.45f,1.60f,2.48f),
                    floatArrayOf(.90f,1.49f,1.32f,.68f,.25f,.025f),
                    floatArrayOf(.42f,.58f,.61f,.36f,.14f,.028f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    // Outer wing tips reach farther aft than the fuselage, with
                    // a recessed inner trailing edge visible in top view.
                    m.plate(side,.17f,.20f,Surface.PLATE,.25f,.70f,.88f,.05f,1.62f,-1.86f,1.06f,-1.52f,.57f,-.83f)
                    m.plate(side,.188f,.047f,Surface.RED,.40f,.31f,.86f,-.20f,1.42f,-1.57f,1.02f,-1.27f)
                    m.plate(side,.08f,.15f,Surface.DARK,.60f,-.22f,.91f,-.42f,1.22f,-1.45f,.77f,-.96f)
                    m.loft(side*.69f,.08f,floatArrayOf(-1.55f,-1.18f,-.40f,.49f),
                        floatArrayOf(.36f,.46f,.40f,.10f),floatArrayOf(.39f,.48f,.35f,.14f),
                        Surface.HULL,Surface.DARK,Surface.DARK)
                    m.engine(side*.64f,.025f,-1.76f,.21f)
                    m.turret(side*.62f,.32f,-.25f,.31f)
                    m.strip(side*.92f,-1.18f,side*.60f,-.39f,.22f,.043f)
                    m.box(side*.46f,.33f,-1.08f,.16f,.055f,.28f,Surface.LIGHT)
                    // A second beveled armor slab on each root.
                    m.loft(side*.42f,.26f,floatArrayOf(-1.20f,-.58f,.33f,.80f),
                        floatArrayOf(.27f,.32f,.19f,.045f),floatArrayOf(.16f,.20f,.13f,.025f),
                        Surface.RED,Surface.HULL,Surface.DARK)
                }
                m.loft(0f,.26f,floatArrayOf(-1.05f,-.55f,.06f,.78f,2.32f),
                    floatArrayOf(.47f,.72f,.55f,.28f,.03f),floatArrayOf(.20f,.27f,.20f,.08f,.02f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.40f,floatArrayOf(-.76f,-.35f,.10f,.64f),
                    floatArrayOf(.25f,.52f,.39f,.06f),floatArrayOf(.11f,.25f,.19f,.045f),Surface.GLASS,Surface.HULL,Surface.DARK)
                m.emblem(.305f,.90f,.105f)
            }
            else->{
                // Interceptor: continuous long armored delta, broad shoulders
                // near the rear and separate elongated engine nacelles.
                m.loft(0f,0f,floatArrayOf(-2.34f,-1.88f,-1.20f,-.35f,.70f,1.85f,3.00f),
                    floatArrayOf(1.08f,1.66f,2.04f,1.69f,1.09f,.49f,.028f),
                    floatArrayOf(.43f,.61f,.64f,.53f,.38f,.17f,.028f),
                    Surface.PLATE,Surface.HULL,Surface.DARK)
                for(side in listOf(-1,1)){
                    m.plate(side,.14f,.23f,Surface.PLATE,.06f,2.66f,.66f,.88f,1.31f,-.86f,1.16f,-1.95f,.51f,-2.13f)
                    m.plate(side,.154f,.04f,Surface.RED,.18f,2.03f,.75f,.26f,1.15f,-.91f,.93f,-1.59f,.46f,-1.23f)
                    m.plate(side,-.06f,.19f,Surface.DARK,.48f,.25f,1.12f,-.88f,.94f,-2.19f,.52f,-1.90f)
                    m.loft(side*.72f,.075f,floatArrayOf(-2.58f,-2.10f,-1.28f,-.55f,.36f),
                        floatArrayOf(.43f,.56f,.62f,.44f,.08f),floatArrayOf(.44f,.54f,.58f,.42f,.10f),
                        Surface.RED,Surface.DARK,Surface.HULL)
                    m.engine(side*.72f,.075f,-2.55f,.235f)
                    m.loft(side*.47f,.31f,floatArrayOf(-1.65f,-1.10f,-.30f,.48f,1.42f),
                        floatArrayOf(.24f,.32f,.25f,.16f,.035f),floatArrayOf(.18f,.24f,.17f,.10f,.025f),
                        Surface.HULL,Surface.DARK,Surface.DARK)
                    m.strip(side*.86f,-1.16f,side*.49f,.22f,.158f,.04f)
                    for(j in 0..2)m.box(side*.65f,.42f,-1.28f+j*.22f,.085f,.028f,.09f,Surface.LIGHT)
                    m.turret(side*.33f,.43f,-.74f,.31f)
                }
                m.engine(0f,-.04f,-2.36f,.19f)
                m.loft(0f,.23f,floatArrayOf(-1.92f,-1.18f,-.27f,.84f,2.85f),
                    floatArrayOf(.35f,.74f,.61f,.32f,.03f),floatArrayOf(.25f,.40f,.29f,.12f,.025f),
                    Surface.RED,Surface.DARK,Surface.HULL)
                m.loft(0f,.48f,floatArrayOf(-1.22f,-.81f,-.12f,.48f),
                    floatArrayOf(.21f,.46f,.36f,.055f),floatArrayOf(.12f,.25f,.18f,.035f),
                    Surface.GLASS,Surface.HULL,Surface.DARK)
                m.emblem(.295f,1.08f,.13f)
            }
        }
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.length,m.faces.toList(),radius)
    }

    private fun build(index:Int,s:Spec):Ship{
        if(index<3)return buildLight(index,s)
        val m=Mesh();val w=s.width;val d=s.depth;val length=if(index==2)5.4f else 4.6f+index*.18f
        val tail=-length/2;val nose=length/2
        m.loft(0f,0f,floatArrayOf(tail,tail+.42f,-.50f,.72f,nose-.28f,nose),
            floatArrayOf(w*.62f,w,w*.94f,w*.66f,.18f,.035f),floatArrayOf(d*.64f,d,d,d*.72f,.10f,.035f),Surface.PLATE,Surface.HULL,Surface.DARK)
        for(sign in listOf(-1,1)){
            m.wing(sign,d*.31f,s.wing,-.54f,tail+.16f,d*.28f)
            // Long red armor strip and dark side-mounted machinery.
            m.loft(sign*w*.29f,d*.09f,floatArrayOf(tail+.12f,-.6f,.58f,nose-.52f),
                floatArrayOf(w*.18f,w*.22f,w*.13f,.035f),floatArrayOf(d*.55f,d*.46f,d*.27f,.035f),Surface.RED,Surface.DARK,Surface.HULL)
            for(j in 0..index+1){
                val z=tail+.64f+j*(length*.47f/(index+2))
                val taper=if(z>-.5f).78f else 1f
                m.box(sign*w*.33f*taper,d*.48f,z,w*.09f,.055f,.16f,Surface.LIGHT)
            }
        }
        // Central faceted armor spine and dark canopy.
        m.loft(0f,d*.42f,floatArrayOf(tail+.28f,-.45f,.80f,nose-.25f),
            floatArrayOf(w*.38f,w*.40f,w*.24f,.055f),floatArrayOf(d*.40f,d*.55f,d*.25f,.05f),Surface.RED,Surface.DARK,Surface.HULL)
        m.loft(0f,d*.76f,floatArrayOf(-.28f,.08f,.74f,1.10f),
            floatArrayOf(w*.20f,w*.25f,w*.16f,.06f),floatArrayOf(d*.28f,d*.42f,d*.25f,.05f),Surface.GLASS,Surface.HULL,Surface.DARK)
        for(deck in 0 until s.decks){
            val y=d*.78f+deck*.18f;val z=tail+.78f-deck*.11f
            m.box(0f,y,z,w*(.38f-deck*.065f),.22f,1.00f-deck*.19f,Surface.HULL)
            m.box(0f,y+.15f,z+.14f,w*(.23f-deck*.035f),.08f,.40f,Surface.GLASS)
            if(index>=4)m.box(w*.09f,y+.30f,z,.045f,.32f,.045f,Surface.PLATE)
        }
        for(j in 0 until s.engines){
            val x=if(s.engines==1)0f else (j-(s.engines-1)/2f)*(w*.64f/(s.engines-1))
            m.engine(x,-d*.05f,tail-.10f, min(.25f,w*.25f/s.engines))
        }
        for(j in 0 until s.turrets){
            val pair=j/2;val side=if(j%2==0)-1 else 1
            val x=if(j==s.turrets-1&&s.turrets%2==1)0f else side*w*.26f
            val z= -.22f-pair*.47f
            m.turret(x,d*.53f,z,.24f+index*.045f)
        }
        if(index<=2){
            for(sign in listOf(-1,1))m.box(sign*w*.24f,.02f,.82f,.07f,.07f,.54f,Surface.DARK)
        }
        m.emblem(d*.63f,1.23f,w*.10f)
        val radius=m.faces.maxOf{max(it.a.len(),max(it.b.len(),it.c.len()))}
        return Ship(s.name,s.length,m.faces.toList(),radius)
    }
}
