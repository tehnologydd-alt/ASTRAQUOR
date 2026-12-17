package com.astraquor.game.ui

import android.graphics.Bitmap
import com.astraquor.game.model.CargoItem
import com.astraquor.game.render.*
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Cached true mesh thumbnails, generated offline from the exact flight geometry.
 * Depth-buffered render, transparent background, fixed front three-quarter view. */
object CraftIcons {
    private val cache=mutableMapOf<CargoItem,Bitmap>()
    fun item(c:DeckGallery.Craft)=when(c){
        DeckGallery.Craft.MINER->CargoItem.MINING_DRONE
        DeckGallery.Craft.SCOUT->CargoItem.PROBE
        DeckGallery.Craft.LIGHT->CargoItem.LIGHT_FIGHTER
        DeckGallery.Craft.HEAVY->CargoItem.HEAVY_FIGHTER
        DeckGallery.Craft.REPAIR->CargoItem.REPAIR_DRONE
    }
    @Synchronized fun get(item:CargoItem):Bitmap?{
        cache[item]?.let{return it}
        val ship=when(item){
            CargoItem.MINING_DRONE->DroneGeometry.mining
            CargoItem.PROBE->DroneGeometry.scout
            CargoItem.REPAIR_DRONE->DroneGeometry.repair
            CargoItem.LIGHT_FIGHTER->FighterGeometry.light
            CargoItem.HEAVY_FIGHTER->FighterGeometry.heavy
            else->return null
        }
        val n=256;val bg=0xff010203.toInt()
        val buffer=ShipDepthBuffer(n,n);buffer.clear(bg)
        val yaw=-.78f;val pitch=.65f
        val cy=cos(yaw);val sy=sin(yaw);val cp=cos(pitch);val sp=sin(pitch)
        fun rot(v:Vector3):Vector3{val x=v.x*cy+v.z*sy;val z=-v.x*sy+v.z*cy;return Vector3(x,v.y*cp-z*sp,v.y*sp+z*cp)}
        val pts=ship.faces.flatMap{listOf(rot(it.a),rot(it.b),rot(it.c))}
        val minX=pts.minOf{it.x};val maxX=pts.maxOf{it.x};val minY=pts.minOf{it.y};val maxY=pts.maxOf{it.y}
        val scale=n*.88f/max(maxX-minX,maxY-minY).coerceAtLeast(.01f)
        val light=Vector3(-.4f,.7f,.8f).nor()
        for(f in ship.faces){
            val s=f.surface
            val base=when(s){
                VektarFleet.Surface.PLATE->0x71767d
                VektarFleet.Surface.ARKON_GRAPHITE->0x41464c
                VektarFleet.Surface.ARKON_DARK->0x25292d
                VektarFleet.Surface.ARKON_ORANGE->0xe17b23
                VektarFleet.Surface.ARKON_GLASS->0x152536
                else->s.rgb
            }
            val normal=rot(f.normal());if(normal.z<0f)normal.scl(-1f)
            val intensity=if(s.emissive)1f else .70f+.62f*normal.dot(light).coerceAtLeast(0f)
            val spec=if(s.emissive)0f else normal.dot(Vector3(-.2f,.35f,1f).nor()).coerceAtLeast(0f).pow(22f)*(if(s==VektarFleet.Surface.ARKON_GLASS)85f else 22f)
            fun ch(shift:Int)=(((base ushr shift and 255)*intensity+spec).toInt()).coerceIn(0,255)
            val rgb=(ch(16) shl 16) or (ch(8) shl 8) or ch(0)
            fun v(p:Vector3):ShipDepthBuffer.Vertex{
                val q=rot(p);val uv=DroneMaterials.uv(p,f.normal())
                return ShipDepthBuffer.Vertex(n/2f+(q.x-(minX+maxX)/2f)*scale,n/2f-(q.y-(minY+maxY)/2f)*scale,q.z,uv.first,uv.second)
            }
            buffer.triangle(v(f.a),v(f.b),v(f.c),rgb,DroneMaterials.textured(s)&&s!=VektarFleet.Surface.ARKON_GLASS)
        }
        for(i in buffer.pixels.indices)if(buffer.pixels[i]==bg)buffer.pixels[i]=0
        return Bitmap.createBitmap(buffer.pixels,n,n,Bitmap.Config.ARGB_8888).also{cache[item]=it}
    }
}
