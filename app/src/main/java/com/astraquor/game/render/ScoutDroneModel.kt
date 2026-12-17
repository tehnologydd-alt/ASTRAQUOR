package com.astraquor.game.render
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.Model
object ScoutDroneModel{
    fun create(metal:Texture,armor:Texture):Model=VektarModel.create(DroneGeometry.scout,metal,arkonArt=armor)
}
