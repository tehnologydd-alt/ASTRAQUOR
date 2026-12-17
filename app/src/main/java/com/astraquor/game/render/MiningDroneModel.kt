package com.astraquor.game.render
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.Model
object MiningDroneModel{
    fun create(grain:Texture):Model=DroneMaterials.create(DroneGeometry.mining,grain)
}
