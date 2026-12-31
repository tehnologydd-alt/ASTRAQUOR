package com.astraquor.game.render

import com.astraquor.game.model.BattleDirector
import com.astraquor.game.model.CombatTarget
import com.astraquor.game.model.TrafficContact
import com.astraquor.game.model.FlightMotion
import com.astraquor.game.model.WeaponFamily
import com.astraquor.game.model.MissileBay
import com.astraquor.game.model.MissileExplosion
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.glutils.ImmediateModeRenderer20
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Cosmetic, depth-tested additive triangles. No line-width dependency on GLES.
 * The same world-space events feed both cameras; never changes collision/damage. */
class CombatVisuals{
    private val mesh=ImmediateModeRenderer20(32768,false,true,0)
    private lateinit var cam:PerspectiveCamera
    private var count=0
    private val right=Vector3()
    private val up=Vector3()
    // Immediate renderer copies coordinates synchronously; scratch never escapes.
    private val diskA=Vector3();private val diskB=Vector3()
    private val ringA=Vector3();private val ringB=Vector3();private val ringC=Vector3();private val ringD=Vector3()
    private val streakSide=Vector3();private val streakView=Vector3()
    private val streakAL=Vector3();private val streakAR=Vector3();private val streakBL=Vector3();private val streakBR=Vector3()
    private val smokeA=Vector3();private val smokeB=Vector3();private val smokeC=Vector3();private val smokeD=Vector3()
    private val white=0xfff5dc
    private fun vertex(v:Vector3,rgb:Int,a:Float){
        mesh.color(((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,a.coerceIn(0f,1f))
        mesh.vertex(v.x,v.y,v.z);count++
    }
    private fun tri(a:Vector3,b:Vector3,c:Vector3,rgb:Int,aa:Float,ab:Float=aa,ac:Float=aa){
        if(count+3>30000){mesh.end();mesh.begin(cam.combined,GL20.GL_TRIANGLES);count=0}
        vertex(a,rgb,aa);vertex(b,rgb,ab);vertex(c,rgb,ac)
    }
    private fun px(v:Vector3):Float{
        val d=((v.x-cam.position.x)*cam.direction.x+(v.y-cam.position.y)*cam.direction.y+(v.z-cam.position.z)*cam.direction.z).coerceAtLeast(.1f)
        return (2f*d*tan(cam.fieldOfView*PI.toFloat()/360f)/cam.viewportHeight.coerceAtLeast(1f)).coerceIn(.002f,.35f)
    }
    private fun disk(c:Vector3,r:Float,rgb:Int,alpha:Float,steps:Int=16){
        if(alpha<=.002f)return
        val segments=when{r/px(c)<5f->min(steps,6);r/px(c)<14f->min(steps,10);else->steps}
        for(i in 0 until segments){
            fun point(k:Int,out:Vector3):Vector3{
                val t=2f*PI.toFloat()*k/segments
                return out.set(c).mulAdd(right,r*cos(t)).mulAdd(up,r*sin(t))
            }
            tri(c,point(i,diskA),point(i+1,diskB),rgb,alpha,0f,0f)
        }
    }
    private fun ring(c:Vector3,r:Float,width:Float,rgb:Int,a:Float){
        if(a<=.002f)return
        val segments=when{r/px(c)<6f->8;r/px(c)<16f->12;else->20}
        for(i in 0 until segments){
            fun point(k:Int,rad:Float,out:Vector3):Vector3{
                val t=2f*PI.toFloat()*k/segments
                return out.set(c).mulAdd(right,rad*cos(t)).mulAdd(up,rad*sin(t))
            }
            val inner=(r-width).coerceAtLeast(0f)
            val p=point(i,inner,ringA);val q=point(i+1,inner,ringB)
            val s=point(i+1,r,ringC);val t=point(i,r,ringD)
            tri(p,q,s,rgb,a,a,0f);tri(p,s,t,rgb,a,0f,0f)
        }
    }
    private fun streak(a:Vector3,b:Vector3,r:Float,rgb:Int,alpha:Float,tailAlpha:Float=alpha){
        val d=streakSide.set(b).sub(a)
        if(d.len2()<.000001f)return
        val side=d.crs(streakView.set(cam.position).sub(a))
        if(side.len2()<.000001f)side.set(right)
        side.nor().scl(r)
        val al=streakAL.set(a).add(side);val ar=streakAR.set(a).sub(side)
        val bl=streakBL.set(b).add(side);val br=streakBR.set(b).sub(side)
        tri(a,al,bl,rgb,tailAlpha,0f,0f);tri(a,bl,b,rgb,tailAlpha,0f,alpha)
        tri(a,b,br,rgb,tailAlpha,alpha,0f);tri(a,br,ar,rgb,tailAlpha,0f,0f)
    }
    private fun flash(c:Vector3,size:Float,rgb:Int,a:Float){
        disk(c,size,rgb,a*.58f)
        disk(c,size*.48f,white,a)
        for(i in 0 until 4){
            val t=i*PI.toFloat()/2f+.24f
            val dir=right.cpy().scl(cos(t)).mulAdd(up,sin(t))
            streak(c,c.cpy().mulAdd(dir,size*1.35f),size*.075f,rgb,a*.42f,a*.7f)
        }
    }
    private fun hullContactNormal(s:com.astraquor.game.model.HullDamage.Spot)=
        if(s.turret>=0)Vector3(0f,1f,0f) else Vector3(s.nx,s.ny,s.nz)
    private fun hullContactPoint(s:com.astraquor.game.model.HullDamage.Spot):Vector3{
        val mount=ArkonM7.flightHull.hardpoints.getOrNull(s.turret)
        return if(mount!=null)Vector3(mount.x,mount.y+com.astraquor.game.model.TurretRig.PIVOT+mount.radius*.68f,mount.z)
            else Vector3(s.x,s.y,s.z).mulAdd(hullContactNormal(s),.024f)
    }
    /** Irregular alpha cloud with two soft concentric gradients. */
    private fun smokePuff(c:Vector3,r:Float,rgb:Int,a:Float,seed:Float){
        if(a<=.002f)return
        val segments=if(r/px(c)<10f)6 else 12
        fun rim(i:Int,scale:Float,out:Vector3):Vector3{
            val k=i%segments
            val angle=k*2f*PI.toFloat()/segments
            val wobble=.84f+.13f*sin(k*2.41f+seed)+.09f*cos(k*4.11f-seed)
            return out.set(c).mulAdd(right,r*scale*wobble*cos(angle)).mulAdd(up,r*scale*wobble*sin(angle))
        }
        for(i in 0 until segments){
            val v=rim(i,.49f,smokeA);val w=rim(i+1,.49f,smokeB)
            val x=rim(i,1f,smokeC);val y=rim(i+1,1f,smokeD)
            tri(c,v,w,rgb,a,a*.56f,a*.56f)
            tri(v,x,y,rgb,a*.56f,0f,0f)
            tri(v,y,w,rgb,a*.56f,0f,a*.56f)
        }
    }
    private fun weaponContact(c:Vector3,size:Float,t:Float,family:WeaponFamily,id:Int){
        val fade=1f-t;val rgb=family.color
        when(family){
            WeaponFamily.KINETIC->{
                flash(c,size*(.6f+t*.7f),0xffae34,(1f-t*1.5f).coerceAtLeast(0f))
                for(i in 0 until 10){
                    val a=i*2.399963f+id*.71f
                    val dir=right.cpy().scl(cos(a)).mulAdd(up,sin(a))
                    val d=size*(.45f+2.7f*t)*(1f+(i%4)*.25f)
                    streak(c.cpy().mulAdd(dir,d*.63f),c.cpy().mulAdd(dir,d),max(px(c)*.55f,.009f),if(i%3==0)white else 0xffb349,fade,0f)
                }
            }
            WeaponFamily.IMPULSE->{
                disk(c,size*(1f+t),rgb,fade*.8f);disk(c,size*.36f,0xeafaff,fade)
                ring(c,size*(.6f+t*1.8f),size*.13f,rgb,fade*.8f)
                for(i in 0 until 6){
                    val angle=i*1.047198f+id*.5f
                    val d=right.cpy().scl(cos(angle)).mulAdd(up,sin(angle))
                    val mid=c.cpy().mulAdd(d,size*(.5f+t)).mulAdd(up,size*.17f)
                    val end=mid.cpy().mulAdd(d,size*.5f).mulAdd(up,-size*.32f)
                    streak(c,mid,size*.055f,rgb,fade);streak(mid,end,size*.05f,0xc9f8ff,fade*.7f)
                }
            }
            WeaponFamily.PLASMA->{
                disk(c,size*(1.1f+t*2.2f),0x8d32ff,fade*.7f)
                disk(c,size*(.7f+t*.75f),rgb,fade*.92f)
                disk(c,size*.42f,0xffe2ff,fade)
                for(i in 0 until 5){
                    val a=i*1.256637f+id*.31f
                    val p=c.cpy().mulAdd(right,cos(a)*size*t*1.8f).mulAdd(up,sin(a)*size*t*1.8f)
                    disk(p,size*(.4f+t*.45f),0xc77aff,fade*.48f,10)
                }
            }
            WeaponFamily.LASER->{
                disk(c,size*(.75f+t*.45f),0xff283e,fade*.62f)
                disk(c,size*.25f,0xffedea,(1f-t*.75f))
                ring(c,size*(.42f+t*.55f),size*.07f,rgb,fade*.5f)
            }
        }
    }
    /** Multi-stage, size-dependent ship destruction. All particles are
     * reconstructed from a stable event seed and absolute elapsed time. */
    private val explosionVertices=Array(6){Vector3()}
    private val explosionHead=Vector3()
    private val explosionTail=Vector3()
    private val explosionCloud=Vector3()
    fun drawShipExplosions(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,events:List<com.astraquor.game.model.ShipExplosion>){
        cam=camera;right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val unit=ShipScale.sceneMetresPerUnit
        val inverse=pose.rotation().conjugate()
        fun position(f:com.astraquor.game.model.ShipExplosion):Vector3{
            val v=Vector3(((f.x-pose.x)/unit).toFloat(),((f.y-pose.y)/unit).toFloat(),((f.z-pose.z)/unit).toFloat())
            if(local)inverse.transform(v)
            return v
        }
        fun direction(i:Int,seed:Int):Vector3{
            val a=i*2.399963f+seed*.713f
            val y=sin(i*1.721f+seed*.337f)*.94f
            val r=sqrt((1f-y*y).coerceAtLeast(0f))
            return Vector3(cos(a)*r,y,sin(a)*r)
        }
        fun axis(f:com.astraquor.game.model.ShipExplosion):Vector3{
            val v=Vector3.Z.cpy().rotate(Vector3.X,-f.pitch).rotate(Vector3.Y,f.yaw)
            if(local)inverse.transform(v)
            return v
        }
        fun center(f:com.astraquor.game.model.ShipExplosion,c:Vector3,r:Float,i:Int):Vector3=
            c.cpy().mulAdd(axis(f),if(i==0)0f else ((i.toFloat()/(f.bursts-1))-.5f)*r*1.7f)
                .mulAdd(direction(i,f.id),if(i==0)0f else r*.24f)
        fun energySphere(c:Vector3,r:Float,alpha:Float,seed:Int){
            // True world-space shell: translucent front/back facets and animated meridians.
            val bands=9;val slices=24
            fun vertexAt(j:Int,i:Int,out:Vector3):Vector3{
                val lat=-PI.toFloat()/2f+PI.toFloat()*j/bands
                val az=2f*PI.toFloat()*i/slices
                return out.set(c).add(r*cos(lat)*cos(az),r*sin(lat),r*cos(lat)*sin(az))
            }
            for(j in 0 until bands)for(i in 0 until slices){
                val a=vertexAt(j,i,explosionVertices[0]);val b=vertexAt(j,i+1,explosionVertices[1]);val d=vertexAt(j+1,i,explosionVertices[2]);val e=vertexAt(j+1,i+1,explosionVertices[3])
                val pulse=.55f+.45f*sin(i*.8f+j*1.9f+seed*.7f)
                val opacity=alpha*(.035f+.055f*pulse)
                tri(a,b,e,0x64bfff,opacity);tri(a,e,d,0x9addff,opacity)
            }
            ring(c,r,r*.065f,0xc5f3ff,alpha*.85f)
            disk(c,r*1.12f,0x68aaff,alpha*.22f,32)
        }
        fun shockDisk(c:Vector3,normal:Vector3,r:Float,alpha:Float){
            val u=Vector3.X.cpy()
            if(abs(normal.dot(u))>.9f)u.set(Vector3.Z)
            u.mulAdd(normal,-u.dot(normal)).nor()
            val v=normal.cpy().crs(u).nor()
            fun at(i:Int,rad:Float,out:Vector3):Vector3{
                val angle=2f*PI.toFloat()*i/64
                return out.set(c).mulAdd(u,cos(angle)*rad).mulAdd(v,sin(angle)*rad)
            }
            for(i in 0 until 64){
                val a=at(i,r*.70f,explosionVertices[0]);val b=at(i+1,r*.70f,explosionVertices[1])
                val m=at(i,r*.92f,explosionVertices[2]);val n=at(i+1,r*.92f,explosionVertices[3])
                val x=at(i,r,explosionVertices[4]);val y=at(i+1,r,explosionVertices[5])
                tri(a,b,n,0x44aaff,0f,0f,alpha*.52f);tri(a,n,m,0x44aaff,0f,alpha*.52f,alpha*.52f)
                tri(m,n,y,0xffedc3,alpha,alpha,0f);tri(m,y,x,0xffedc3,alpha,0f,0f)
            }
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        try{
            for(pass in 0..1){
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,if(pass==0)GL20.GL_ONE_MINUS_SRC_ALPHA else GL20.GL_ONE)
                count=0;mesh.begin(cam.combined,GL20.GL_TRIANGLES)
                for(f in events){
                    val c=position(f)
                    val visual=if(f.combat!=null)ShipScale.combatMagnification(c.len()*unit,c.cpy().sub(cam.position).dot(cam.direction)*unit,f.lengthMetres,cam.fieldOfView) else 1f
                    val r=max(f.lengthMetres/unit*.55f*visual,px(c)*5f)
                    if(!cam.frustum.sphereInFrustum(c,if(f.energyBurst)max(r*8f,f.waveRadius/unit*visual) else r*5f))continue
                    if(f.energyBurst){
                        if(pass==0)continue
                        if(f.age<f.collapseTime){
                            val charge=(f.age/f.chargeTime).coerceIn(0f,1f)
                            val collapse=((f.age-f.chargeTime)/(f.collapseTime-f.chargeTime)).coerceIn(0f,1f)
                            val radius=r*(.55f+charge*1.15f)*(1f-collapse*collapse*.94f)
                            energySphere(c,radius,(.26f+charge*.7f).coerceAtMost(1f),f.id+(f.age*12).toInt())
                            disk(c,radius*.65f,0xe4f8ff,charge*.32f+collapse*.6f)
                        }else{
                            val p=((f.age-f.collapseTime)/(f.duration-f.collapseTime)).coerceIn(0f,1f)
                            val fade=1f-p
                            val normal=Vector3.Y.cpy().rotate(Vector3.X,-f.pitch).rotate(Vector3.Y,f.yaw)
                            if(local)inverse.transform(normal)
                            // Disk is in the destroyed hull's plane, not tied to camera.
                            val wave=max(r*1.25f,f.waveRadius/unit*visual)*( .16f+.84f*(1f-(1f-p)*(1f-p)))
                            shockDisk(c,normal,wave,fade*fade)
                            flash(c,r*(.8f+p*1.6f),0xffb76a,(1f-p*4f).coerceAtLeast(0f))
                            for(i in 0 until f.fragments){
                                val dir=direction(i,f.id+17);val distance=r*(.12f+p*(2f+i%5))
                                val head=explosionHead.set(c).mulAdd(dir,distance);val tail=explosionTail.set(c).mulAdd(dir,(distance-r*.14f).coerceAtLeast(0f))
                                streak(tail,head,max(px(head)*.5f,r*.006f),0xffbb67,fade*fade,0f)
                            }
                        }
                        continue
                    }
                    val t=(f.age/f.duration).coerceIn(0f,1f)
                    for(i in 0 until f.bursts){
                        val delay=if(i==0)0f else i*.44f/f.bursts
                        val p=(t-delay)/(1f-delay)
                        if(p<0f||p>=1f)continue
                        val v=center(f,c,r,i)
                        val scale=if(i==0)1f else .36f+(i%3)*.09f
                        val rad=r*scale
                        val fade=1f-p
                        if(pass==0){
                            for(j in 0 until 5){
                                val d=direction(j+i*7,f.id)
                                val cloud=explosionCloud.set(v).mulAdd(d,rad*(.55f+p*1.55f))
                                smokePuff(cloud,rad*(.42f+p*.75f),if(j%2==0)0x38343b else 0x63514a,fade*.39f*(p*8f).coerceIn(0f,1f),j+i*.71f)
                            }
                        }else{
                            val hot=(1f-p*3.5f).coerceAtLeast(0f)
                            disk(v,rad*(.75f+p*1.6f),0xff501b,fade*fade*.62f)
                            disk(v,rad*(.58f+p*.55f),0xffa43b,fade*.68f)
                            disk(v,rad*.46f,0xfff1c9,hot)
                            ring(v,rad*(.42f+2.8f*p),rad*.10f,0xffbd70,fade*fade*.72f)
                        }
                    }
                    if(pass==1){
                        for(i in 0 until f.fragments){
                            val d=direction(i,f.id+31)
                            val length=r*(.33f+t*(1.6f+(i%9)*.31f))
                            val head=explosionHead.set(c).mulAdd(d,length)
                            val tail=explosionTail.set(c).mulAdd(d,(length-r*(.07f+.075f*(i%4))).coerceAtLeast(0f))
                            streak(tail,head,max(px(head)*.65f,r*.008f),if(i%5==0)0xfff0d4 else 0xff8a37,(1f-t)*(1f-t),0f)
                        }
                    }
                }
                mesh.end()
            }
        }finally{Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)}
    }
    fun drawShieldField(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,rgb:Int,visual:ShieldField.Visual){
        if(visual.alpha<=.001f)return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val rotation=pose.rotation()
        fun surface(d:Vector3,offset:Float=0f)=ShieldField.point(d).scl(visual.scale+offset).also{if(!local)rotation.transform(it)}
        fun facing(d:Vector3,p:Vector3):Float{
            val normal=Vector3(d.x/ShieldField.X,d.y/ShieldField.Y,d.z/ShieldField.Z).nor()
            if(!local)rotation.transform(normal)
            val dot=normal.dot(camera.position.cpy().sub(p).nor())
            return if(local)-dot else dot
        }
        fun pale(color:Int,whiteMix:Float):Int{
            fun channel(shift:Int):Int{
                val c=(color shr shift) and 255
                return (c+(255-c)*whiteMix).toInt().coerceIn(0,255)
            }
            return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
        val points=Array(ShieldField.directions.size){i->surface(ShieldField.directions[i])}
        val sides=FloatArray(points.size)
        val alpha=FloatArray(points.size)
        val current=FloatArray(points.size)
        val visibility=if(local).58f else 1f
        for(i in points.indices){
            val d=ShieldField.directions[i]
            val dot=facing(d,points[i])
            sides[i]=dot
            val rim=1f-abs(dot).coerceIn(0f,1f)
            val sample=ShieldField.sample(d,visual)
            alpha[i]=visual.alpha*sample.coverage*(.26f+.74f*rim*rim)*visibility
            current[i]=visual.alpha*sample.current*(.62f+.38f*rim)*visibility
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND);Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        mesh.begin(camera.combined,GL20.GL_TRIANGLES)
        try{
            fun shell(color:Int,opacity:FloatArray){
                fun face(a:Int,b:Int,c:Int){
                    if(sides[a]+sides[b]+sides[c]>0f)tri(points[a],points[b],points[c],color,opacity[a],opacity[b],opacity[c])
                }
                for(row in 0 until ShieldField.ROWS)for(col in 0 until ShieldField.COLS){
                    val a=row*(ShieldField.COLS+1)+col
                    val b=a+ShieldField.COLS+1
                    face(a,b,a+1);face(a+1,b,b+1)
                }
            }
            // Transparent field with moving patches. Additive crests reveal
            // interference without covering the hull with a flat opaque tint.
            shell(rgb,alpha)
            mesh.end();count=0
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
            mesh.begin(camera.combined,GL20.GL_TRIANGLES)
            shell(pale(rgb,.33f),current)
            // Short-lived crawling discharges stay ON the curved envelope.
            // Their positions and brightness vary continuously in hull space.
            val stress=visual.stress
            if(stress>.12f){
                val arcCount=(2+stress*7f).toInt()
                val core=pale(rgb,.73f)
                for(j in 0 until arcCount){
                    val seed=j*2.399963f
                    val clock=visual.time*(.72f+(j%3)*.14f)+j*.347f
                    val generation=floor(clock)
                    val phase=clock-generation
                    val envelope=sin(PI.toFloat()*phase).coerceAtLeast(0f).pow(2)
                    val strength=visual.alpha*stress*envelope*(if(local).6f else 1f)
                    if(strength<.012f)continue
                    val lon=seed+generation*1.931f+phase*.42f
                    val lat=PI.toFloat()*.5f+1.16f*sin(seed*1.7f+generation*2.15f)
                    val span=.52f+stress*.57f
                    val sign=if(j%2==0)1f else -1f
                    fun direction(k:Int):Vector3{
                        val u=k/16f
                        val jag=sin(k*2.71f+seed+generation*.93f)*.069f+
                            sin(k*5.23f-seed)*.029f
                        val y=(lat+sign*(u-.5f)*span+jag).coerceIn(.06f,PI.toFloat()-.06f)
                        val x=lon+(u-.5f)*span*(.8f+.42f*sin(seed))+sin(u*6.4f+seed)*.14f+jag*.82f
                        return Vector3(sin(y)*cos(x),cos(y),sin(y)*sin(x))
                    }
                    var last=direction(0);var lastP=surface(last,.003f)
                    for(k in 1..16){
                        val d=direction(k);val p=surface(d,.003f)
                        if(facing(last,lastP)+facing(d,p)>0f){
                            val fade=sin(PI.toFloat()*(k-.5f)/16f).coerceAtLeast(0f)
                            val glow=strength*fade
                            val width=max(.012f,px(p)*.8f)
                            streak(lastP,p,width*2.6f,rgb,glow*.56f)
                            streak(lastP,p,width*.75f,core,(glow*1.8f).coerceAtMost(.92f))
                        }
                        last=d;lastP=p
                    }
                }
            }
        }finally{mesh.end();Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)}
    }
    private val pulseTargets=HashMap<Int,CombatTarget>()
    private val pulseTraffic=HashMap<Int,TrafficContact>()
    private val pulseContact=Vector3()
    private val pulseDelta=Vector3()
    private val pulseMid=Vector3()
    private val pulseHead=Vector3()
    private val pulseTail=Vector3()
    private val pulseFragmentDirection=Vector3()
    fun draw(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,targets:List<CombatTarget>,
        pulses:List<BattleDirector.Pulse>,impacts:List<BattleDirector.Impact>,traffic:List<TrafficContact> = emptyList(),shieldRgb:Int=0x54c9ff){
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val q=pose.rotation()
        val inv=pose.rotation().conjugate()
        fun world(x:Float,y:Float,z:Float):Vector3{
            val v=Vector3(x-ShipScale.fromMetres(pose.x),y-ShipScale.fromMetres(pose.y),z-ShipScale.fromMetres(pose.z)).scl(ShipScale.worldToScene)
            if(local)inv.transform(v)
            return v
        }
        fun player(v:Vector3):Vector3{if(!local)q.transform(v);return v}
        fun contact(v:Vector3):Vector3{
            // Approximate visible front of the distant magnified NPC; depth-tested.
            val toCam=pulseContact.set(cam.position).sub(v)
            if(toCam.len2()>.001f)v.mulAdd(toCam.nor(),px(v)*14f)
            return v
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            val targetById=pulseTargets;targetById.clear()
            val trafficById=pulseTraffic;trafficById.clear()
            if(pulses.isNotEmpty()){
                for(target in targets)targetById[target.id]=target
                for(contact in traffic)trafficById[contact.id]=contact
            }
            for(p in pulses){
                val enemy=targetById[p.targetId]
                val npc=trafficById[p.targetId]
                val enemyCenter=if(p.fixedTarget!=null)world(p.fixedTarget.x,p.fixedTarget.y,p.fixedTarget.z) else if(enemy!=null)world(enemy.x,enemy.y,enemy.z) else if(npc!=null)
                    world(ShipScale.fromMetres(npc.position.x),ShipScale.fromMetres(npc.position.y),ShipScale.fromMetres(npc.position.z)) else continue
                val type=p.type?:continue
                val source=p.source
                val sourceEnemy=source?.let{src->targetById[src.id]}
                val sourceNpc=source?.let{src->trafficById[src.id]}
                val sourceCenter=when{
                    sourceEnemy!=null->Vector3(sourceEnemy.x,sourceEnemy.y,sourceEnemy.z)
                    sourceNpc!=null->Vector3(ShipScale.fromMetres(sourceNpc.position.x),ShipScale.fromMetres(sourceNpc.position.y),ShipScale.fromMetres(sourceNpc.position.z))
                    else->null
                }
                val sourceScene=sourceCenter?.let{world(it.x,it.y,it.z)}
                // The source, not the victim, owns the muzzle and any visual magnification.
                val mag=if(sourceEnemy!=null&&sourceScene!=null)ShipScale.combatMagnification(
                    sourceScene.len()*ShipScale.sceneMetresPerUnit,
                    pulseDelta.set(sourceScene).sub(cam.position).dot(cam.direction)*ShipScale.sceneMetresPerUnit,
                    ShipScale.ship(sourceEnemy.faction,sourceEnemy.shipClass).lengthMeters.toFloat(),cam.fieldOfView)else 1f
                val hit=p.hullContact
                val shield=p.shieldContact
                val end=if(p.incoming&&hit!=null)player(hullContactPoint(hit))
                else if(p.incoming&&shield!=null)player(Vector3(shield.x,shield.y,shield.z))
                else if(p.incoming){
                    // Fallback for legacy effects without a recorded contact.
                    val d=(sourceScene?:enemyCenter).cpy()
                    if(!local)inv.transform(d)
                    if(d.len2()<.0001f)d.set(0f,0f,1f) else d.nor()
                    val r=1f/sqrt(d.x*d.x/(2.35f*2.35f)+d.y*d.y/(1.55f*1.55f)+d.z*d.z/(7.5f*7.5f))
                    player(d.scl(r))
                }else if(p.fixedTarget!=null)enemyCenter else contact(enemyCenter.cpy())
                val family=type.family
                val t=p.progress.coerceIn(0f,1f)
                val tier=1f+type.mount.ordinal*.27f
                for(m in p.muzzles){
                    val start=if(source!=null&&sourceCenter!=null&&type.family==WeaponFamily.LASER){
                        // Reattach a sustained beam to the firing ship as it moves and turns.
                        val yaw=sourceEnemy?.yaw?:sourceNpc?.yaw?:source.yaw
                        val pitch=sourceEnemy?.pitch?:sourceNpc?.pitch?:source.pitch
                        val roll=sourceEnemy?.roll?:sourceNpc?.roll?:source.roll
                        val muzzle=Vector3(m.x-source.origin.x,m.y-source.origin.y,m.z-source.origin.z)
                            .rotate(Vector3.Y,-source.yaw).rotate(Vector3.X,source.pitch).rotate(Vector3.Z,-source.roll)
                            .scl(mag).rotate(Vector3.Z,roll).rotate(Vector3.X,-pitch).rotate(Vector3.Y,yaw).add(sourceCenter)
                        world(muzzle.x,muzzle.y,muzzle.z)
                    }else world(m.x,m.y,m.z)
                    // Bound the whole trace: beams crossing the image remain visible,
                    // but a wholly off-screen firefight consumes no particle geometry.
                    if(!cam.frustum.sphereInFrustum(pulseMid.set(start).lerp(end,.5f),start.dst(end)*.5f+3f))continue
                    val v=pulseHead.set(start).lerp(end,t)
                    val u=px(v)
                    val rgb=family.color
                    val muzzle=(1f-t/.34f).coerceIn(0f,1f)
                    when(family){
                        WeaponFamily.KINETIC->{
                            val tail=pulseTail.set(start).lerp(end,(t-.14f).coerceAtLeast(0f))
                            val width=max(.028f,u*2.0f)*tier
                            streak(tail,v,width*2.4f,0xff8a20,.34f,0f)
                            streak(tail,v,width,0xffc447,.9f,.12f)
                            streak(pulseMid.set(tail).lerp(v,.52f),v,width*.45f,white,.98f,.20f)
                            disk(v,width*1.9f,0xffa62a,.75f);disk(v,width*.72f,white,1f)
                            if(muzzle>0f)flash(start,max(.23f,px(start)*10f)*tier,rgb,muzzle)
                        }
                        WeaponFamily.IMPULSE->{
                            val tail=pulseTail.set(start).lerp(end,(t-.10f).coerceAtLeast(0f))
                            val width=max(.045f,u*2.4f)*tier
                            streak(tail,v,width*2.1f,0x158dff,.32f,0f)
                            streak(tail,v,width,rgb,.85f,.05f)
                            streak(pulseMid.set(tail).lerp(v,.38f),v,width*.37f,0xe9fbff,.95f,.2f)
                            disk(v,width*1.7f,rgb,.65f);disk(v,width*.55f,0xe9fbff,.95f)
                            if(muzzle>0f)disk(start,max(.17f,px(start)*7f)*tier,rgb,muzzle*.7f)
                        }
                        WeaponFamily.PLASMA->{
                            val size=max(.12f,u*5.2f)*tier*(1f+.08f*sin(t*28f))
                            streak(pulseTail.set(start).lerp(end,(t-.09f).coerceAtLeast(0f)),v,size*.75f,rgb,.48f,0f)
                            disk(v,size*1.65f,0x8730ff,.36f)
                            disk(v,size,rgb,.82f);disk(v,size*.57f,0xe6a2ff,.85f)
                            disk(v,size*.23f,0xffebff,1f)
                            ring(v,size*.91f,size*.22f,0xf0a3ff,.52f)
                            if(muzzle>0f)disk(start,max(.2f,px(start)*8f)*tier,rgb,muzzle*.75f)
                        }
                        WeaponFamily.LASER->{
                            val w=max(.028f,px(end)*1.4f)*tier
                            val a=(1f-.35f*t)
                            streak(start,end,w*3.1f,rgb,.22f*a)
                            streak(start,end,w*1.35f,rgb,.76f*a)
                            streak(start,end,w*.38f,0xffdfe7,.94f*a)
                            disk(start,max(.12f,px(start)*5f)*tier,rgb,.65f*a)
                            disk(end,w*4.0f,rgb,.8f*a);disk(end,w*1.1f,0xffdfe7,.9f*a)
                        }
                    }
                }
            }
            for(h in impacts){
                val t=h.progress.coerceIn(0f,1f);val fade=1f-t
                val tier=1f+h.tier*.3f
                val rgb=h.family.color
                val normal=Vector3(h.x,h.y,h.z)
                if(h.player&&normal.len2()<.0001f)normal.set(0f,0f,1f)
                if(h.player)normal.nor()
                fun shell(d:Vector3,shield:Boolean)=player(if(shield)ShieldField.point(d) else d.cpy().scl(2.35f,1.55f,7.5f))
                val damaged=h.hullContact
                val c=if(h.player&&damaged!=null)player(hullContactPoint(damaged))
                    else if(h.player)shell(normal,h.layer==BattleDirector.HitLayer.SHIELD) else contact(world(h.x,h.y,h.z))
                val size=max(.14f,px(c)*9f)*tier
                if(!h.player&&!cam.frustum.sphereInFrustum(c,size*8f))continue
                if(h.layer==BattleDirector.HitLayer.SHIELD&&h.player){
                    val axis=if(abs(normal.y)<.92f)Vector3.Y else Vector3.X
                    val tangent=normal.cpy().crs(axis).nor()
                    val bitangent=normal.cpy().crs(tangent).nor()
                    val radius=.07f+.66f*t
                    fun point(k:Int,r:Float):Vector3{
                        val angle=2f*PI.toFloat()*k/24
                        val d=normal.cpy().scl(cos(r)).mulAdd(tangent,sin(r)*cos(angle)).mulAdd(bitangent,sin(r)*sin(angle))
                        return shell(d,true)
                    }
                    for(i in 0 until 24){
                        val a=point(i,radius);val b=point(i+1,radius)
                        val d=point(i,(radius-.055f).coerceAtLeast(0f));val e=point(i+1,(radius-.055f).coerceAtLeast(0f))
                        tri(a,b,e,shieldRgb,fade*.7f,fade*.7f,0f);tri(a,e,d,shieldRgb,fade*.7f,0f,0f)
                    }
                    disk(c,size*(1.1f+t),shieldRgb,fade*.75f)
                    disk(c,size*.38f,0xe6fdff,fade)
                    weaponContact(c,size*.7f,t,h.family,h.id)
                }else if(h.player&&damaged!=null){
                    // A brief hot core, expanding colored glow and irregular
                    // three-dimensional fragments from the exact damaged patch.
                    val n=hullContactNormal(damaged)
                    val axis=if(abs(n.y)<.9f)Vector3.Y else Vector3.X
                    val t1=n.cpy().crs(axis).nor()
                    val t2=n.cpy().crs(t1).nor()
                    val p=hullContactPoint(damaged)
                    val r=size.coerceIn(.16f,.58f)
                    val core=(1f-t*3.7f).coerceAtLeast(0f)
                    weaponContact(c,r,t,h.family,h.id)
                    val sparkColor=when(h.family){
                        WeaponFamily.KINETIC->0xff9c43
                        WeaponFamily.IMPULSE->0x52caff
                        WeaponFamily.PLASMA->0xde82ff
                        WeaponFamily.LASER->0xff514f
                    }
                    val fragments=when(h.family){WeaponFamily.KINETIC->14;WeaponFamily.IMPULSE->7;WeaponFamily.PLASMA->5;WeaponFamily.LASER->4}
                    disk(c,r*.19f,0xffedcf,core)
                    for(i in 0 until fragments){
                        val a=i*2.399963f+h.id*.79f
                        val outward=.38f+.17f*(i%4)
                        val dir=pulseFragmentDirection.set(n).scl(outward).mulAdd(t1,cos(a)).mulAdd(t2,sin(a)).nor()
                        val dist=r*(.65f+(if(h.family==WeaponFamily.KINETIC)4f else 2f)*t)*(.58f+(i%5)*.20f)
                        val head=player(pulseHead.set(p).mulAdd(dir,dist))
                        val tail=player(pulseTail.set(p).mulAdd(dir,(dist-r*(.24f+.18f*(i%3))).coerceAtLeast(0f)))
                        val energy=fade*fade*(.65f+.10f*(i%4))
                        streak(tail,head,max(.009f,px(head)*.55f),if(i%4==0)0xfff2d4 else sparkColor,energy,0f)
                    }
                }else{
                    weaponContact(c,size,t,h.family,h.id)
                }
                h.missileType?.let{missile->
                    val r=size*missile.visualScale*2.1f
                    val heat=if(h.layer==BattleDirector.HitLayer.SHIELD)rgb else 0xff9c32
                    disk(c,r*(.65f+2.4f*t),heat,fade*.60f)
                    disk(c,r*.45f,white,(1f-t*4f).coerceAtLeast(0f))
                    ring(c,r*(.35f+3f*t),r*.13f,heat,fade*.78f)
                }
            }
        }finally{
            mesh.end();Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)
        }
    }
    /** Scorch decals are surface-aligned; smoke is a bounded, expanding
     * grey particle cloud; electrical sparks are a separate additive pass. */
    fun drawHullDamage(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,
        spots:List<com.astraquor.game.model.HullDamage.Spot>,
        loadout:List<com.astraquor.game.model.TurretType?>,clock:Float){
        if(spots.isEmpty())return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val attitude=pose.rotation()
        fun scene(v:Vector3):Vector3{if(!local)attitude.transform(v);return v}
        fun center(s:com.astraquor.game.model.HullDamage.Spot)=Vector3(s.x,s.y,s.z)
        fun normal(s:com.astraquor.game.model.HullDamage.Spot)=Vector3(s.nx,s.ny,s.nz)
        fun source(s:com.astraquor.game.model.HullDamage.Spot):Pair<Vector3,Vector3>{
            val m=ArkonM7.flightHull.hardpoints.getOrNull(s.turret)
            return if(m!=null&&loadout.getOrNull(s.turret)!=null)
                Vector3(m.x,m.y+com.astraquor.game.model.TurretRig.PIVOT+m.radius*.72f,m.z) to Vector3(0f,1f,0f)
            else center(s) to normal(s)
        }
        fun size(s:com.astraquor.game.model.HullDamage.Spot)=
            (.18f+.010f*sqrt(s.points.toFloat())).coerceIn(.19f,.63f)
        val leaking=spots.sortedByDescending{it.points+if(it.turret>=0)250 else 0}.take(7)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            for(s in spots){
                val n=normal(s)
                val tangent=n.cpy().crs(if(abs(n.y)<.9f)Vector3.Y else Vector3.X).nor()
                val bitangent=n.cpy().crs(tangent).nor()
                val p=center(s).mulAdd(n,.012f)
                val radius=size(s)
                val strength=(.58f+s.points/1000f).coerceAtMost(.98f)
                val stretch=1.08f+(s.id%5)*.055f
                // Distinct charred center, brown heat discoloration, irregular soot edge.
                fun rim(i:Int,scale:Float):Vector3{
                    val k=i%16
                    val a=k*2f*PI.toFloat()/16f
                    val r=radius*scale*(.79f+.17f*sin(k*4.37f+s.id*.93f)+.09f*cos(k*2.21f-s.id))
                    return scene(p.cpy().mulAdd(tangent,r*cos(a)*stretch).mulAdd(bitangent,r*sin(a)/stretch))
                }
                val c=scene(p.cpy())
                for(i in 0 until 16){
                    val a=rim(i,.46f);val b=rim(i+1,.46f)
                    val m=rim(i,.72f);val q=rim(i+1,.72f)
                    val d=rim(i,1f);val e=rim(i+1,1f)
                    tri(c,a,b,0x08090a,strength,strength*.92f,strength*.92f)
                    tri(a,m,q,0x241914,strength*.84f,strength*.35f,strength*.35f)
                    tri(a,q,b,0x241914,strength*.84f,strength*.35f,strength*.84f)
                    tri(m,d,e,0x40332b,strength*.37f,0f,0f)
                    tri(m,e,q,0x40332b,strength*.37f,0f,strength*.37f)
                }
            }
            // The vent releases irregular overlapping clouds, not a repeating
            // vertical column. Spread outward from each damaged surface and
            // leave a longer aft (or forward when reversing) trail as M7 moves.
            data class Puff(val p:Vector3,val radius:Float,val alpha:Float,val seed:Float,val rgb:Int)
            val puffs=ArrayList<Puff>(leaking.size*7)
            val trail=(pose.speed/280f).coerceIn(-2.2f,2.2f)
            for(s in leaking){
                val (origin,n)=source(s)
                val intensity=(.17f+s.points/2300f).coerceIn(.17f,.63f)
                val tangent=n.cpy().crs(if(abs(n.y)<.9f)Vector3.Y else Vector3.X).nor()
                val bitangent=n.cpy().crs(tangent).nor()
                for(i in 0 until 7){
                    val rate=.26f+.026f*((s.id+i*3)%7)
                    val phase=clock*rate+i/7f+s.id*.137f
                    val t=phase-floor(phase)
                    val seed=s.id*1.91f+i*2.399963f+floor(phase)*1.73f
                    val fade=(t/.14f).coerceIn(0f,1f)*(1f-t).pow(1.25f)
                    val spread=.30f+.13f*(i%4)
                    val drift=tangent.cpy().scl(cos(seed)*spread).mulAdd(bitangent,sin(seed)*spread)
                    val c=scene(origin.cpy().mulAdd(n,.045f+t*(.95f+.28f*(i%4)))
                        .mulAdd(drift,t*t).add(0f,0f,-trail*t*t))
                    val r=size(s)*(.50f+t*(1.15f+.22f*(i%3)))
                    val tone=if(i%3==0)0x504c49 else if(i%3==1)0x67676a else 0x36383b
                    puffs.add(Puff(c,r,intensity*fade,seed,tone))
                }
            }
            // Alpha-composite the entire plume field from far to near.
            for(p in puffs.sortedByDescending{it.p.dst2(cam.position)}){
                smokePuff(p.p,p.radius,p.rgb,p.alpha,p.seed)
                val lobe=p.p.cpy().mulAdd(right,p.radius*.29f*cos(p.seed)).mulAdd(up,p.radius*.22f*sin(p.seed))
                disk(lobe,p.radius*.58f,0x77777a,p.alpha*.30f,12)
            }
        }finally{mesh.end()}
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        count=0;mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            for(s in leaking){
                if(s.turret<0&&s.points<240)continue
                val (origin,n)=source(s)
                val p=origin.cpy().mulAdd(n,.055f)
                val cycle=clock*(.66f+.075f*(s.id%5))+s.id*.311f
                val phase=cycle-floor(cycle)
                val pulse=.15f+.023f*(s.id%4)
                if(phase>pulse||(floor(cycle).toInt()+s.id)%5==0)continue
                val t=phase/pulse
                val fade=(1f-t).pow(1.4f)
                val c=scene(p.cpy())
                disk(c,size(s)*.43f,0xffaa43,fade*.9f)
                disk(c,size(s)*.14f,0xfff6d2,fade)
                for(i in 0 until (4+s.id%4)){
                    val a=s.id*.81f+i*2.399963f+floor(cycle)*1.31f
                    val dir=n.cpy().mulAdd(Vector3(cos(a),sin(a),cos(a*1.7f)),.85f).nor()
                    val reach=(.35f+i*.08f)*t
                    val head=scene(p.cpy().mulAdd(dir,reach))
                    val tail=scene(p.cpy().mulAdd(dir,(reach-.18f).coerceAtLeast(0f)))
                    streak(tail,head,max(.013f,px(head)*.48f),if(i%3==0)white else 0xffba55,fade,0f)
                }
            }
        }finally{
            mesh.end();Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)
        }
    }

    /** Cosmetic missile launch clouds and curved exhaust. Drawn in two blend passes. */
    fun drawFleetTrial(camera:PerspectiveCamera,transform:com.badlogic.gdx.math.Matrix4,
        traces:List<FleetWeaponTrial.Trace>){
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        try{
            mesh.begin(cam.combined,GL20.GL_TRIANGLES)
            for(trace in traces){
                val a=trace.from.cpy().mul(transform);val b=trace.to.cpy().mul(transform)
                val rgb=when(trace.type.family){
                    WeaponFamily.LASER->0xff455e
                    WeaponFamily.IMPULSE->0x65d5ff
                    WeaponFamily.KINETIC->0xffc45b
                    WeaponFamily.PLASMA->0xb66aff
                }
                val width=px(a)*2.5f
                val fade=(1f-trace.phase).coerceIn(0f,1f)
                flash(a,width*4f,rgb,fade)
                if(trace.type.family==WeaponFamily.LASER){
                    streak(a,b,width,rgb,fade,fade)
                }else{
                    val head=a.cpy().lerp(b,trace.phase)
                    val tail=a.cpy().lerp(b,(trace.phase-.22f).coerceAtLeast(0f))
                    streak(tail,head,width,rgb,1f,.2f)
                    disk(head,width*1.4f,rgb,fade)
                }
            }
            mesh.end()
        }finally{
            Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)
            Gdx.gl.glEnable(GL20.GL_CULL_FACE)
        }
    }
    fun drawIndustrialBeams(camera:PerspectiveCamera,beams:List<Pair<Vector3,Vector3>>,clock:Float){
        if(beams.isEmpty())return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        try{
            mesh.begin(cam.combined,GL20.GL_TRIANGLES)
            for((i,beam) in beams.withIndex()){
                val (a,b)=beam
                val width=max(px(a)*1.5f,2f/ShipScale.sceneMetresPerUnit)
                val flicker=.8f+.2f*sin(clock*23f+i)
                streak(a,b,width*2f,0xff982a,.4f*flicker)
                streak(a,b,width*.44f,0xffe0a3,.95f)
                disk(a,width*2.2f,0xffb34c,.75f)
                flash(b,width*3f,0xffb34c,flicker)
                for(k in 0 until 5){
                    val t=(clock*2f+k*.2f+i*.13f)%1f
                    val d=right.cpy().scl(cos(k*2.4f)).mulAdd(up,sin(k*2.4f))
                    val end=b.cpy().mulAdd(d,width*12f*t)
                    streak(b.cpy().lerp(end,.70f),end,width*.3f,0xffce78,1f-t,0f)
                }
            }
            mesh.end()
        }finally{
            Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glEnable(GL20.GL_CULL_FACE)
        }
    }
    private val cargoSource=Vector3()
    private val cargoReceiver=Vector3()
    private val cargoHead=Vector3()
    private val cargoTail=Vector3()
    private val cargoParticle=Vector3()
    /** A scanned crate collapses into a blue-white pulse, then streams into
     * the receiver on M7. Uses the existing additive triangle batch. */
    fun drawCargoTeleports(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,sector:Int,
        events:List<com.astraquor.game.model.CargoDebris.Teleport>){
        if(events.isEmpty())return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val unit=ShipScale.sceneMetresPerUnit
        val rotation=pose.rotation()
        val inverse=if(local)pose.rotation().conjugate() else null
        // Receiver is above the dorsal hull; it follows the current ship pose.
        cargoReceiver.set(0f,ArkonM7.flightHull.radius*.62f,0f)
        if(!local)rotateResearchVector(cargoReceiver,rotation)
        val cyan=0x38bfff;val violet=0x9a6dff;val ice=0xe0fbff
        var arrival=0f
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        try{
            mesh.begin(cam.combined,GL20.GL_TRIANGLES)
            for(f in events){
                if(f.sector!=sector)continue
                val age=f.age
                cargoSource.set(((f.position.x-pose.x)/unit).toFloat(),((f.position.y-pose.y)/unit).toFloat(),((f.position.z-pose.z)/unit).toFloat())
                rotateResearchVector(cargoSource,inverse)
                val size=max(34f/unit,px(cargoSource)*16f)
                if(age<.48f){
                    val charge=(age/.48f).coerceIn(0f,1f)
                    val fade=1f-charge
                    ring(cargoSource,size*(1.70f-1.20f*charge),size*.095f,cyan,fade)
                    ring(cargoSource,size*(1.15f-.80f*charge),size*.07f,violet,fade*.82f)
                    disk(cargoSource,size*(.55f+.40f*charge),cyan,sin(charge*PI.toFloat())*.75f)
                    for(k in 0 until 8){
                        val angle=k*PI.toFloat()/4f+charge*3f+f.id*.37f
                        cargoParticle.set(cargoSource).mulAdd(right,cos(angle)*size*fade).mulAdd(up,sin(angle)*size*fade)
                        disk(cargoParticle,max(px(cargoParticle)*2.5f,size*.12f),ice,fade*.90f,8)
                    }
                    if(age>.16f)disk(cargoSource,size*.47f,ice,(1f-kotlin.math.abs(age-.29f)/.19f).coerceIn(0f,1f))
                }
                val progress=((age-.22f)/.83f).coerceIn(0f,1f)
                if(age>=.22f&&age<1.08f){
                    fun path(t:Float,out:Vector3):Vector3{
                        val u=t.coerceIn(0f,1f)
                        return out.set(cargoSource).lerp(cargoReceiver,u)
                            .mulAdd(up,sin(u*PI.toFloat())*min(cargoSource.dst(cargoReceiver)*.035f,80f/unit))
                    }
                    val width=max(px(path(progress,cargoHead))*2.4f,3f/unit)
                    val opacity=(1f-progress*.48f).coerceIn(0f,1f)
                    for(k in 0 until 6){
                        val head=progress-k*.036f
                        if(head<=0f)continue
                        path(head,cargoHead);path(head-.045f,cargoTail)
                        val fade=opacity*(1f-k/6f)
                        streak(cargoTail,cargoHead,width*(1.8f-k*.16f),violet,fade*.65f,0f)
                        streak(cargoTail,cargoHead,width*.65f,cyan,fade,0f)
                    }
                    path(progress,cargoHead)
                    disk(cargoHead,width*3.5f,cyan,opacity)
                    disk(cargoHead,width*1.6f,ice,opacity)
                }
                val pulse=(1f-kotlin.math.abs(age-1.08f)/.36f).coerceIn(0f,1f)
                if(age>.88f)arrival=max(arrival,pulse)
            }
            if(arrival>.002f){
                val r=max(ArkonM7.flightHull.radius*.28f,px(cargoReceiver)*18f)
                ring(cargoReceiver,r*(1.7f-arrival*.5f),r*.10f,cyan,arrival*.9f)
                disk(cargoReceiver,r*1.2f,violet,arrival*.55f)
                flash(cargoReceiver,r,cyan,arrival*.85f)
            }
            mesh.end()
        }finally{
            Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glEnable(GL20.GL_CULL_FACE)
        }
    }
    private val missileFxCenter=Vector3()
    private val missileFxDirection=Vector3()
    private val missileFxTail=Vector3()
    private val missileFxA=Vector3()
    private val missileFxB=Vector3()
    fun drawMissiles(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,
        launches:List<MissileBay.LaunchFx>,flights:List<MissileBay.Projectile>,explosions:List<MissileExplosion> = emptyList()){
        cam=camera
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val rotation=pose.rotation();val inverse=pose.rotation().conjugate()
        fun world(x:Float,y:Float,z:Float,out:Vector3=missileFxCenter):Vector3{
            val v=out.set(x-ShipScale.fromMetres(pose.x),y-ShipScale.fromMetres(pose.y),z-ShipScale.fromMetres(pose.z)).scl(ShipScale.worldToScene)
            if(local)inverse.transform(v)
            return v
        }
        fun ship(v:Vector3):Vector3{if(!local)rotation.transform(v);return v}
        fun launchPoint(f:MissileBay.LaunchFx):Vector3{
            val c=ArkonM7.launchCells[f.cell]
            return ship(missileFxCenter.set(c.x,c.y+.20f,c.z))
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        try{
            // Soft, non-additive grey vapour. Deterministic animation, no per-frame randomness.
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
            count=0;mesh.begin(cam.combined,GL20.GL_TRIANGLES)
            for(f in launches){
                val t=(f.age-.20f).coerceIn(0f,1.2f)
                val envelope=(t/.12f).coerceIn(0f,1f)*(1f-t/1.2f).coerceIn(0f,1f)
                val c=launchPoint(f)
                val vertical=ship(missileFxDirection.set(0f,1f,0f))
                for(i in 0 until 12){
                    val age=t-i*.038f
                    if(age<=0f)continue
                    val angle=i*2.399963f+f.cell*.71f
                    val spread=.12f+age*.48f
                    val p=missileFxA.set(c).mulAdd(vertical,.16f+age*1.85f)
                        .mulAdd(right,cos(angle)*spread).mulAdd(up,sin(angle)*spread*.38f)
                    val radius=.16f+age*.58f
                    disk(p,radius,if(i%3==0)0xd8e2e9 else 0x9faab7,envelope*.43f,12)
                    disk(p,radius*.63f,0xc5ced8,envelope*.20f,12)
                }
            }
            for(f in flights){
                val n=f.trail.size
                for(i in 0 until n step 2){
                    val p=f.trail[i];val t=((f.age-p.age)/.85f).coerceIn(0f,1f)
                    val c=world(p.x,p.y,p.z)
                    val r=max(.09f+.19f*t,px(c)*1.7f)*f.type.visualScale
                    disk(c,r,0xa2abb5,(1f-t)*.24f,10)
                }
            }
            mesh.end()
            // Hot exhaust and ignition bloom. The model nose is never a glowing projectile.
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
            count=0;mesh.begin(cam.combined,GL20.GL_TRIANGLES)
            for(f in launches){
                val a=(1f-abs(f.age-.45f)/.17f).coerceIn(0f,1f)
                if(a>0f){
                    val c=launchPoint(f)
                    flash(c,max(.29f,px(c)*8f)*f.type.visualScale,0xffa53a,a)
                }
            }
            for(f in flights){
                val c=world(f.x,f.y,f.z)
                val dir=missileFxDirection.set(f.dx,f.dy,f.dz)
                if(local)inverse.transform(dir)
                dir.nor()
                val tail=missileFxTail.set(c).mulAdd(dir,-.34f*f.type.visualScale)
                val width=max(.075f*f.type.visualScale,px(tail)*1.8f)
                val rgb=f.type.color
                // Continuous curved ribbon over the actual recent flight path.
                for(i in 1 until f.trail.size){
                    val a=f.trail[i-1];val b=f.trail[i]
                    val fadeA=(1f-(f.age-a.age)/.85f).coerceIn(0f,1f)
                    val fadeB=(1f-(f.age-b.age)/.85f).coerceIn(0f,1f)
                    val va=world(a.x,a.y,a.z,missileFxA);val vb=world(b.x,b.y,b.z,missileFxB)
                    streak(va,vb,width*(.65f+.55f*fadeB),rgb,fadeB*.43f,fadeA*.43f)
                }
                val last=f.trail.lastOrNull()?.let{world(it.x,it.y,it.z,missileFxA)}
                if(last!=null)streak(last,tail,width*.85f,rgb,.68f,.45f)
                val flameLength=(.75f+min(f.age,.35f)*2.4f)*f.type.visualScale
                val end=missileFxB.set(tail).mulAdd(dir,-flameLength)
                streak(end,tail,width*2.1f,rgb,.62f,0f)
                streak(missileFxA.set(end).lerp(tail,.45f),tail,width*.85f,0xffe3ad,.96f,0f)
                disk(tail,width*1.2f,rgb,.84f,12)
                disk(tail,width*.46f,0xfff6da,1f,12)
            }
            // Missile self-destruction: one short white-hot flash followed by a
            // hot expanding cloud and fading, freely flying sparks in vacuum.
            for(e in explosions){
                val c=world(e.x,e.y,e.z)
                val t=e.progress
                val fade=1f-t
                val size=max(12f/ShipScale.sceneMetresPerUnit,px(c)*5f)*e.type.visualScale
                val hot=(1f-t/.35f).coerceIn(0f,1f)
                val cloud=size*(.65f+2.4f*t)
                disk(c,cloud,e.type.color,fade*fade*.75f,20)
                disk(c,cloud*.57f,0xff7828,fade*fade*.78f,16)
                if(hot>0f)flash(c,size*(.8f+1.5f*t),0xffbe58,hot)
                ring(c,cloud,size*.18f,e.type.color,fade*fade*.34f)
                for(i in 0 until 12){
                    val vertical=1f-2f*(i+.5f)/12f
                    val radial=sqrt((1f-vertical*vertical).coerceAtLeast(0f))
                    val angle=i*2.399963f+(e.missileId%31)*.19f
                    val direction=missileFxDirection.set(cos(angle)*radial,vertical,sin(angle)*radial)
                    if(local)inverse.transform(direction)
                    val reach=size*(1.4f+(3f+i%4)*t)
                    val head=missileFxA.set(c).mulAdd(direction,reach)
                    val tail=missileFxB.set(c).mulAdd(direction,(reach-size*(.35f+.70f*fade)).coerceAtLeast(0f))
                    streak(tail,head,size*.055f,if(i%3==0)e.type.color else 0xffb04b,fade*fade*.86f,0f)
                    disk(head,max(size*.08f,px(head)),0xffe7b5,fade*fade*.8f,8)
                }
            }
            mesh.end()
        }finally{
            Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)
        }
    }
    /** Mining-only visual effects, in the same carrier-local coordinates as the drone path. */
    fun drawMining(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,drones:List<com.astraquor.game.model.MiningDroneSnapshot>,rock:com.astraquor.game.model.AsteroidSnapshot?,clock:Float){
        if(drones.isEmpty())return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val attitude=pose.rotation();val unit=ShipScale.sceneMetresPerUnit
        fun localToScene(v:Vector3):Vector3{v.scl(1f/unit);if(!local)attitude.transform(v);return v}
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            for(d in drones){
                val c=localToScene(Vector3(d.x,d.y,d.z))
                val dir=Vector3(d.dx,d.dy,d.dz).nor()
                if(!local)attitude.transform(dir)
                val pixel=px(c)
                if(d.drilling){
                    val tip=c.cpy().mulAdd(dir,7f/unit)
                    val impact=if(rock!=null){
                        val center=Vector3((rock.x-pose.x).toFloat(),(rock.y-pose.y).toFloat(),(rock.z-pose.z).toFloat())
                        val worldDrone=attitude.transform(Vector3(d.x,d.y,d.z))
                        val normal=worldDrone.sub(center).nor()
                        val rockLocal=normal.cpy().rotate(Vector3.Y,-rock.id*37f).rotate(Vector3.X,-rock.id*19f)
                        val surface=center.mulAdd(normal,rock.radiusMetres*AsteroidModel.radial(rockLocal,rock.id)+2f)
                        if(local)pose.rotation().conjugate().transform(surface)
                        surface.scl(1f/unit)
                    }else c.cpy().mulAdd(dir,35f/unit)
                    val glow=max(2f/unit,pixel*1.5f)
                    val flicker=.65f+.35f*sin(clock*31f+d.id)
                    streak(tip,impact,glow*.75f,0xff8a24,.55f*flicker)
                    streak(tip,impact,glow*.24f,0xffe4a0,.95f)
                    flash(impact,glow*2.1f,0xff9f36,.8f)
                    for(k in 0 until 11){
                        val t=(clock*2.8f+k*.137f+d.id*.21f)%1f
                        val angle=k*2.39996f
                        val v=right.cpy().scl(cos(angle)).mulAdd(up,sin(angle)).mulAdd(dir,-.45f).nor()
                        val end=impact.cpy().mulAdd(v,(3+24*t)/unit)
                        val start=end.cpy().mulAdd(v,-(2+6*t)/unit)
                        streak(start,end,max(pixel*.5f,.4f/unit),0xffbc52,1-t,0f)
                    }
                }else{
                    val tail=c.cpy().mulAdd(dir,-4.5f/unit)
                    val power=if(d.launching)1.5f else 1f
                    val length=(25f+7f*sin(clock*14f+d.id))*power/unit
                    val end=tail.cpy().mulAdd(dir,-length)
                    val glow=max(1.1f/unit,pixel*.8f)
                    streak(end,tail,glow*2.2f,0x169fff,.55f,0f)
                    streak(end.cpy().lerp(tail,.42f),tail,glow*.85f,0xa8efff,.9f,0f)
                    disk(tail,glow*2f,0x32d8ff,.8f,12)
                    if(d.launching)ring(tail,glow*(2.5f+(clock*3f%1f)*2),glow*.35f,0x44caff,.45f)
                }
            }
            mesh.end()
        }finally{Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)}
    }
    /** World-space welding beams and contact sparks; depth test prevents see-through hull FX.
     * Minimum screen-space footprint preserves readability of small service craft. */
    fun drawRepairCrew(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,
        crew:List<com.astraquor.game.model.RepairDrone.Snapshot>,clock:Float){
        if(crew.isEmpty())return
        cam=camera;count=0
        right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val unit=ShipScale.sceneMetresPerUnit
        val attitude=pose.rotation()
        fun scene(v:Vector3):Vector3{v.scl(1f/unit);if(!local)attitude.transform(v);return v}
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            for(snapshot in crew){
                val d=snapshot.flight
                val center=Vector3(d.x,d.y,d.z)
                val dir=Vector3(d.dx,d.dy,d.dz).nor()
                val rotation=com.badlogic.gdx.math.Quaternion().setFromCross(Vector3.Z,dir)
                val nozzle=DroneGeometry.repair.nozzles.single()
                val cp=scene(center.cpy())
                val depth=cp.cpy().sub(cam.position).dot(cam.direction)*unit
                val mag=ShipScale.droneMagnification(center.len(),depth,DroneGeometry.repair.lengthMeters.toFloat(),cam.fieldOfView,d.drilling,d.launching)
                val tail=scene(rotation.transform(Vector3(nozzle.x,nozzle.y,nozzle.z).scl(mag)).add(center))
                val forward=dir.cpy();if(!local)attitude.transform(forward)
                val pix=px(tail)
                val radius=max(.65f/unit,pix*1.25f)
                val length=(if(d.drilling)5f else 20f+4f*sin(clock*13f+d.id))*1f/unit
                val end=tail.cpy().mulAdd(forward,-length)
                streak(end,tail,radius*2.5f,0x159dff,.72f,0f)
                streak(end.cpy().lerp(tail,.42f),tail,radius*.85f,0xbbf4ff,.98f,0f)
                disk(tail,radius*2.7f,0x30caff,.9f)
                disk(tail,radius*.83f,0xe1faff,1f)
                if(!d.drilling)continue
                val physicalHit=Vector3(snapshot.impactX,snapshot.impactY,snapshot.impactZ)
                // Never render a carrier-to-target link: only a short working tool beam.
                if(center.dst2(physicalHit)>45f*45f)continue
                val tip=scene(rotation.transform(com.astraquor.game.model.RepairDrone.toolOffset().scl(mag)).add(center))
                val hit=scene(physicalHit)
                if(tip.dst2(hit)>(45f/unit)*(45f/unit))continue
                val outward=forward.cpy().scl(-1f)
                val pixel=max(px(tip),px(hit))
                val core=max(.12f/unit,pixel*.65f)
                val flicker=.76f+.24f*sin(clock*53f+d.id*2.3f)
                // Three overlapping beam layers, from actual tool aperture to plating.
                streak(tip,hit,core*3.8f,0x178dff,.42f*flicker)
                streak(tip,hit,core*1.65f,0x43dcff,.90f*flicker)
                streak(tip,hit,core*.65f,0xeaffff,1f)
                disk(tip,core*2f,0x80e8ff,.95f)
                // Lift the visual contact a fraction of a metre outside the solid surface.
                val impact=hit.cpy().mulAdd(outward,.45f/unit)
                val flashSize=max(2.6f/unit,pixel*4.6f)
                flash(impact,flashSize,0xffbc55,.92f*flicker)
                disk(impact,flashSize*.45f,0xe7faff,.98f)
                val tangent=outward.cpy().crs(Vector3.Y).nor()
                if(tangent.len2()<.01f)tangent.set(right)
                val binormal=outward.cpy().crs(tangent).nor()
                // Bright short-lived hot metal particles travel away from the hull.
                for(k in 0 until 22){
                    val t=(clock*(2.1f+(k%3)*.32f)+k*.137f+d.id*.19f)%1f
                    val angle=k*2.399963f+d.id*.71f
                    val spread=tangent.cpy().scl(cos(angle)).mulAdd(binormal,sin(angle))
                    val velocity=spread.scl(.48f+.12f*(k%4)).mulAdd(outward,.42f+.13f*(k%3)).nor()
                    val reach=max(8f/unit,pixel*9f)*(1f+(k%5)*.19f)
                    val head=impact.cpy().mulAdd(velocity,reach*t)
                    val tailSpark=head.cpy().mulAdd(velocity,-min(reach*t,max(.8f/unit,pixel*2.5f)))
                    val color=if(k%4==0)0xfff4c9 else if(k%3==0)0xff7a24 else 0xffbc54
                    streak(tailSpark,head,max(.075f/unit,pixel*.45f),color,(1f-t)*.95f,0f)
                }
            }
            mesh.end()
        }finally{Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)}
    }
    /** Allied fighter tracers, laser pulses, flying missile trails and engine blooms.
     * Purely visual; only the simulation determines hit and damage. */
    fun drawFighterWing(camera:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,
        craft:List<com.astraquor.game.model.FighterWing.Snapshot>,shots:List<com.astraquor.game.model.FighterWing.Shot>,clock:Float){
        cam=camera;count=0;right.set(cam.direction).crs(cam.up).nor();up.set(cam.up).nor()
        val unit=ShipScale.sceneMetresPerUnit;val attitude=pose.rotation()
        fun scene(v:Vector3):Vector3{val p=v.cpy().scl(1f/unit);if(!local)attitude.transform(p);return p}
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND);Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        mesh.begin(cam.combined,GL20.GL_TRIANGLES)
        try{
            for(f in craft){
                val d=f.flight;val center=Vector3(d.x,d.y,d.z)
                val forward=Vector3(d.dx,d.dy,d.dz).nor()
                val q=f.rotation()
                val ship=if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)FighterGeometry.light else FighterGeometry.heavy
                val dir=forward.cpy();if(!local)attitude.transform(dir)
                val cp=scene(center)
                val depth=cp.cpy().sub(cam.position).dot(cam.direction)*unit
                val mag=ShipScale.combatMagnification(center.len(),depth,ship.lengthMeters.toFloat(),cam.fieldOfView)
                for(n in ship.nozzles){
                    val tail=scene(q.transform(Vector3(n.x,n.y,n.z).scl(mag)).add(center))
                    val w=max(n.radius*mag/unit,px(tail)*.8f)
                    val end=tail.cpy().mulAdd(dir,-(if(d.launching)24f else 11f+2f*sin(clock*14f+d.id))/unit)
                    streak(end,tail,w*2.3f,0x159dff,.66f,0f)
                    streak(end.cpy().lerp(tail,.48f),tail,w*.74f,0xcaf5ff,.96f,0f)
                    disk(tail,w*1.8f,0x38cfff,.83f)
                }
            }
            for(s in shots){
                val a=scene(s.start);val b=scene(s.end);val t=s.progress
                val color=when(s.weapon){
                    com.astraquor.game.model.FighterWing.Weapon.KINETIC->0xffbd42
                    com.astraquor.game.model.FighterWing.Weapon.LASER->0xff304c
                    com.astraquor.game.model.FighterWing.Weapon.MISSILE->0xff9234
                }
                if(s.impact){
                    // Shift toward camera slightly to remain visible at the contact surface.
                    val hit=b.cpy().mulAdd(cam.position.cpy().sub(b).nor(),max(px(b)*6f,.06f))
                    val size=max(px(hit)*5f,3f/unit)*(if(s.weapon==com.astraquor.game.model.FighterWing.Weapon.MISSILE)2.1f else 1f)
                    flash(hit,size*(1f+t),color,1f-t)
                    ring(hit,size*(.4f+t*1.5f),size*.16f,color,(1f-t)*.65f)
                    continue
                }
                val p=a.cpy().lerp(b,t);val w=max(px(p)*.85f,.16f/unit)
                when(s.weapon){
                    com.astraquor.game.model.FighterWing.Weapon.KINETIC->{
                        for(k in 0..2){
                            val u=t-k*.065f;if(u<0f)continue
                            val end=a.cpy().lerp(b,u);val tail=a.cpy().lerp(b,(u-.045f).coerceAtLeast(0f))
                            streak(tail,end,w*2.3f,0xff8020,.4f,0f)
                            streak(tail,end,w,0xffd464,.95f,0f);disk(end,w,white,.92f)
                        }
                        if(t<.2f)flash(a,max(px(a)*3.5f,1f/unit),color,1f-t/.2f)
                    }
                    com.astraquor.game.model.FighterWing.Weapon.LASER->{
                        streak(a,b,w*3f,color,.25f);streak(a,b,w*1.35f,color,.8f);streak(a,b,w*.45f,0xffe5e9,1f)
                        disk(a,w*2.5f,color,.82f)
                    }
                    com.astraquor.game.model.FighterWing.Weapon.MISSILE->{
                        val tail=a.cpy().lerp(b,(t-.13f).coerceAtLeast(0f))
                        streak(tail,p,w*2.4f,0xff6320,.6f,0f)
                        streak(tail.cpy().lerp(p,.52f),p,w*.8f,0xffe0a0,.95f,0f)
                        disk(p,w*1.5f,0xffdca1,.98f)
                        if(t<.13f)flash(a,max(px(a)*4f,2f/unit),color,1f-t/.13f)
                    }
                }
            }
        }finally{mesh.end();Gdx.gl.glDepthMask(true);Gdx.gl.glDisable(GL20.GL_BLEND)}
    }
    fun dispose(){mesh.dispose()}
}

