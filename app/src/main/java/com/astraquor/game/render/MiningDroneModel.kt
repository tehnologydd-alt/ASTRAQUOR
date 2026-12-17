package com.astraquor.game.render
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.Model
object MiningDroneModel{
    fun create(metal:Texture,armor:Texture):Model=VektarModel.create(DroneGeometry.mining,metal,arkonArt=armor)
}
