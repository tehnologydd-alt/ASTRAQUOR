package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.astraquor.game.render.VektarInsignia

class VektarBadge(private val badgeColor:Int,private val faction:Int=0):Drawable(){
    private val triangles=when(faction){1->com.astraquor.game.render.SiranInsignia.triangles;2->com.astraquor.game.render.TargonInsignia.triangles;3->com.astraquor.game.render.EliorInsignia.triangles;else->VektarInsignia.triangles}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.FILL}
    init{paint.color=badgeColor}
    private val path=Path()
    override fun draw(canvas:Canvas){
        val b=bounds;val size=minOf(b.width(),b.height()).toFloat()
        val cx=b.exactCenterX();val cy=b.exactCenterY()
        if(faction==4){
            val k=size*.62f
            val shapes=arrayOf(floatArrayOf(0f,.72f,-.17f,-.08f,.17f,-.08f),
                floatArrayOf(-.22f,.07f,-.70f,-.24f,-.32f,-.15f),
                floatArrayOf(.22f,.07f,.70f,-.24f,.32f,-.15f),
                floatArrayOf(0f,-.18f,-.13f,-.38f,0f,-.60f),
                floatArrayOf(0f,-.18f,.13f,-.38f,0f,-.60f),
                floatArrayOf(-.27f,-.22f,-.61f,-.47f,-.22f,-.34f),
                floatArrayOf(.27f,-.22f,.61f,-.47f,.22f,-.34f))
            for(a in shapes){
                path.reset();path.moveTo(cx+a[0]*k,cy-a[1]*k)
                path.lineTo(cx+a[2]*k,cy-a[3]*k);path.lineTo(cx+a[4]*k,cy-a[5]*k);path.close()
                canvas.drawPath(path,paint)
            }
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
