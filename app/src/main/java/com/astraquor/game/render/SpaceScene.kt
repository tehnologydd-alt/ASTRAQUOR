package com.astraquor.game.render

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.Matrix4
import kotlin.math.max

// Reference-art stage for interface validation. Real 3D scene follows UI approval.
class SpaceScene : ApplicationAdapter() {
    @Volatile var mode = 0
    private lateinit var batch: SpriteBatch
    private lateinit var textures: List<Texture>
    override fun create() {
        batch=SpriteBatch()
        textures=listOf("flight","ship","battle").map { Texture(Gdx.files.internal("art/"+it+".jpg")).apply { setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear) } }
    }
    override fun render() {
        val w=Gdx.graphics.width.toFloat(); val h=Gdx.graphics.height.toFloat()
        Gdx.gl.glClearColor(0.02f,0.05f,0.09f,1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        val t=textures[mode.coerceIn(0,2)]
        val scale=max(w/t.width,h/t.height)
        val tw=t.width*scale; val th=t.height*scale
        batch.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        batch.begin(); batch.draw(t,(w-tw)/2,(h-th)/2,tw,th); batch.end()
    }
    override fun dispose() { textures.forEach { it.dispose() }; batch.dispose() }
}
