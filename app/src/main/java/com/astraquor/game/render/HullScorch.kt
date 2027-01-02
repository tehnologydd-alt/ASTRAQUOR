package com.astraquor.game.render

import com.astraquor.game.model.HullDamage
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.math.Vector3
import java.nio.ByteOrder
import kotlin.math.*

/** Ship-local paint volume, packed into a 2D texture for GLES2. There are no
 * decal triangles, depth bias, or extra vertices. Only the original hull
 * fragments sample this mask; it cannot alter the hull silhouette. */
internal object HullScorch {
    const val XY=64
    const val Z=144
    const val COLS=8
    const val WIDTH=XY*COLS
    const val HEIGHT=XY*(Z/COLS)
    const val STEP=.125f
    fun radius(s:HullDamage.Spot)=(.18f+.010f*sqrt(s.points.toFloat())).coerceIn(.19f,.63f)
    fun index(x:Int,y:Int,z:Int)=((z/COLS)*XY+y)*WIDTH+(z%COLS)*XY+x
    private fun smooth(a:Float,b:Float,x:Float):Float{
        val t=((x-a)/(b-a)).coerceIn(0f,1f)
        return t*t*(3f-2f*t)
    }
    fun paint(spots:List<HullDamage.Spot>,pixels:IntArray){
        require(pixels.size==WIDTH*HEIGHT)
        pixels.fill(0)
        for(s in spots){
            val n=Vector3(s.nx,s.ny,s.nz).nor()
            val u=n.cpy().crs(if(abs(n.y)<.9f)Vector3.Y else Vector3.X).nor()
            val v=n.cpy().crs(u).nor()
            val r=radius(s)
            val stretch=1.08f+(s.id%5)*.055f
            val depth=max(.19f,r*.55f)
            val extent=r*1.55f+STEP
            val strength=(.58f+s.points/1000f).coerceAtMost(.98f)
            fun lo(p:Float,half:Float,limit:Int)=floor((p-extent+half)/STEP).toInt().coerceIn(0,limit-1)
            fun hi(p:Float,half:Float,limit:Int)=ceil((p+extent+half)/STEP).toInt().coerceIn(0,limit-1)
            for(z in lo(s.z,9f,Z)..hi(s.z,9f,Z))
                for(y in lo(s.y,4f,XY)..hi(s.y,4f,XY))
                    for(x in lo(s.x,4f,XY)..hi(s.x,4f,XY)){
                        val dx=(x+.5f)*STEP-4f-s.x
                        val dy=(y+.5f)*STEP-4f-s.y
                        val dz=(z+.5f)*STEP-9f-s.z
                        val d=abs(dx*n.x+dy*n.y+dz*n.z)
                        if(d>=depth)continue
                        val tx=(dx*u.x+dy*u.y+dz*u.z)/stretch
                        val ty=(dx*v.x+dy*v.y+dz*v.z)*stretch
                        val angle=atan2(ty,tx)
                        val edge=.86f+.10f*sin(angle*7f+s.id*.93f)+.06f*cos(angle*11f-s.id)
                        val radial=sqrt(tx*tx+ty*ty)/(r*edge)
                        val falloff=1f-smooth(depth*.46f,depth,d)
                        val soot=(1f-smooth(.48f,1f,radial))*falloff*strength
                        val core=(1f-smooth(.15f,.65f,radial))*falloff*strength
                        if(soot<=0f)continue
                        val i=index(x,y,z)
                        val old=pixels[i]
                        val red=max(old ushr 24,(soot*255f).roundToInt())
                        val green=max((old ushr 16) and 255,(core*255f).roundToInt())
                        pixels[i]=(red shl 24) or (green shl 16) or 255
                    }
        }
    }
}

/** One small GPU texture for the M7, updated only when its saved damage changes. */
internal class HullScorchTexture {
    private val pixels=IntArray(HullScorch.WIDTH*HullScorch.HEIGHT)
    private val pixmap=Pixmap(HullScorch.WIDTH,HullScorch.HEIGHT,Pixmap.Format.RGBA8888)
    private var previous:List<HullDamage.Spot>?=null
    private var texture:Texture?=null
    fun update(spots:List<HullDamage.Spot>):Texture?{
        if(spots.isEmpty()){
            previous=null
            return null
        }
        if(previous!=spots||texture==null){
            HullScorch.paint(spots,pixels)
            pixmap.pixels.duplicate().order(ByteOrder.BIG_ENDIAN).asIntBuffer().put(pixels)
            val existing=texture
            if(existing==null){
                texture=Texture(pixmap).apply{
                    setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
                    setWrap(Texture.TextureWrap.ClampToEdge,Texture.TextureWrap.ClampToEdge)
                }
            }else existing.draw(pixmap,0,0)
            previous=spots.toList()
        }
        return texture
    }
    fun dispose(){texture?.dispose();pixmap.dispose()}
}
