package com.astraquor.game.render

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Matrix4
import kotlin.math.max

class SpaceScene:ApplicationAdapter(){
    @Volatile var mode=0
    @Volatile var faction=0
    @Volatile var shipClass=0
    @Volatile var heading=0
    @Volatile var speed=0
    @Volatile var effects=true
    private lateinit var batch:SpriteBatch
    private lateinit var textures:List<Texture>
    private lateinit var modelBatch:ModelBatch
    private var metalTexture:Texture?=null
    private var exhaustModel:Model?=null
    private var exhausts=emptyList<ModelInstance>()
    private lateinit var camera:PerspectiveCamera
    private lateinit var environment:Environment
    private lateinit var stars:ShapeRenderer
    private val starData=FloatArray(300).also{a->val r=kotlin.random.Random(41);for(i in a.indices)a[i]=r.nextFloat()}
    private val models=mutableMapOf<Int,Model>()
    private var current:ModelInstance?=null
    private var currentIndex=-1
    private var angle=0f
    private var enginePhase=0f
    override fun create(){
        batch=SpriteBatch()
        textures=listOf("flight","ship","battle").map{Texture(Gdx.files.internal("art/"+it+".jpg")).apply{setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)}}
        modelBatch=ModelBatch()
        camera=PerspectiveCamera(46f,Gdx.graphics.width.toFloat(),Gdx.graphics.height.toFloat()).apply{near=.1f;far=80f}
        environment=Environment().apply{
            set(ColorAttribute(ColorAttribute.AmbientLight,.46f,.46f,.50f,1f))
            add(DirectionalLight().set(.95f,.95f,1f,-.5f,-1f,-.6f))
            add(DirectionalLight().set(.42f,.18f,.20f,.8f,.1f,.65f))
        }
        stars=ShapeRenderer()
    }
    private fun renderVektar(w:Float,h:Float){
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        stars.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        stars.begin(ShapeRenderer.ShapeType.Filled)
        for(i in 0 until 100){
            val intensity=.25f+starData[i*3+2]*.58f
            stars.setColor(intensity,intensity,intensity*.95f+.04f,1f)
            stars.circle(starData[i*3]*w,starData[i*3+1]*h,if(i%12==0)1.7f else .75f,6)
        }
        stars.end()
        val index=shipClass.coerceIn(0,VektarFleet.ships.lastIndex)
        if(currentIndex!=index){
            val metal=metalTexture?:VektarModel.createMetalTexture().also{metalTexture=it}
            val model=models.getOrPut(index){VektarModel.create(VektarFleet.ships[index],metal)}
            current=ModelInstance(model);currentIndex=index
            exhausts=emptyList()
        }
        val ship=VektarFleet.ships[index]
        val dt=Gdx.graphics.deltaTime.coerceIn(0f,.05f)
        angle=(angle+dt*5f)%360f
        enginePhase=(enginePhase+dt*(3f+speed.coerceIn(0,900)/180f))%(2f*kotlin.math.PI.toFloat())
        val output=VektarEngineLight.output(speed,enginePhase,effects)
        current?.materials?.forEach{material->
            if(material.id=="ENGINE"){
                val diffuse=material.get(ColorAttribute.Diffuse) as? ColorAttribute
                val emissive=material.get(ColorAttribute.Emissive) as? ColorAttribute
                diffuse?.color?.set(output,.24f*output,.12f*output,1f)
                emissive?.color?.set(output,.37f*output,.21f*output,1f)
            }
        }
        camera.viewportWidth=w;camera.viewportHeight=h
        val distance=ship.radius*2.7f
        camera.position.set(distance*.62f,distance*.42f,distance*.76f)
        camera.lookAt(0f,0f,0f);camera.up.set(0f,1f,0f);camera.update()
        current?.transform?.idt()?.rotate(0f,1f,0f,angle+heading)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        modelBatch.begin(camera)
        current?.let{modelBatch.render(it,environment)}
        modelBatch.end()
        if(effects){
            val shipTransform=current?.transform
            if(shipTransform!=null){
                if(exhausts.size!=ship.nozzles.size){
                    val fx=exhaustModel?:VektarExhaust.create().also{exhaustModel=it}
                    exhausts=ship.nozzles.map{ModelInstance(fx)}
                }
                val length=VektarExhaust.length(speed,enginePhase)*ship.radius*.35f
                modelBatch.begin(camera)
                ship.nozzles.forEachIndexed{i,n->
                    val plume=exhausts[i]
                    plume.transform.set(shipTransform).translate(n.x,n.y,n.z)
                        .scale(n.radius,n.radius,length)
                    modelBatch.render(plume)
                }
                modelBatch.end()
            }
        }
    }
    override fun render(){
        val w=Gdx.graphics.width.toFloat();val h=Gdx.graphics.height.toFloat()
        if(w<=0||h<=0)return
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(.015f,.025f,.055f,1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        if(mode==1&&faction==0){renderVektar(w,h);return}
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        val t=textures[mode.coerceIn(0,2)]
        val scale=max(w/t.width,h/t.height)
        val tw=t.width*scale;val th=t.height*scale
        batch.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        batch.begin();batch.draw(t,(w-tw)/2,(h-th)/2,tw,th);batch.end()
    }
    override fun dispose(){
        models.values.forEach{it.dispose()};models.clear()
        metalTexture?.dispose();metalTexture=null
        exhausts=emptyList();exhaustModel?.dispose();exhaustModel=null
        textures.forEach{it.dispose()};batch.dispose();modelBatch.dispose();stars.dispose()
    }
}
