package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.astraquor.game.render.VektarInsignia

class VektarBadge(private val badgeColor:Int,private val faction:Int=0):Drawable(){
    private val triangles=when(faction){1->com.astraquor.game.render.SiranInsignia.triangles;2->com.astraquor.game.render.TargonInsignia.triangles;3->com.astraquor.game.render.EliorInsignia.triangles;4->com.astraquor.game.render.PirateInsignia.triangles;else->VektarInsignia.triangles}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.FILL}
    init{paint.color=badgeColor}
    private val path=Path()
    override fun draw(canvas:Canvas){
        val b=bounds;val size=minOf(b.width(),b.height()).toFloat()
        val cx=b.exactCenterX();val cy=b.exactCenterY()
        if(faction==com.astraquor.game.model.ContactInsignia.PLAYER){
            for(poly in com.astraquor.game.render.ArkonInsignia.polygons){
                path.reset();path.moveTo(cx+poly[0]*size*.86f,cy-poly[1]*size*.86f)
                for(i in 2 until poly.size step 2)path.lineTo(cx+poly[i]*size*.86f,cy-poly[i+1]*size*.86f)
                path.close();canvas.drawPath(path,paint)
            }
            return
        }
        if(faction==4){
            path.reset();path.fillType=Path.FillType.EVEN_ODD
            for(poly in com.astraquor.game.render.PirateInsignia.contours){
                val first=poly.first();path.moveTo(cx+first.x*size,cy+first.y*size)
                for(p in poly.drop(1))path.lineTo(cx+p.x*size,cy+p.y*size)
                path.close()
            }
            canvas.drawPath(path,paint)
            return
        }
        path.reset()
        for(t in triangles){
            path.moveTo(cx+t.a.x*size,cy+t.a.y*size)
            path.lineTo(cx+t.b.x*size,cy+t.b.y*size)
            path.lineTo(cx+t.c.x*size,cy+t.c.y*size);path.close()
        }
        // Render triangles individually to avoid cancellation on mirrored wings.
        for(t in triangles){
            path.reset();path.moveTo(cx+t.a.x*size,cy+t.a.y*size)
            path.lineTo(cx+t.b.x*size,cy+t.b.y*size)
            path.lineTo(cx+t.c.x*size,cy+t.c.y*size);path.close()
            canvas.drawPath(path,paint)
        }
    }
    override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){paint.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
