package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.astraquor.game.render.VektarInsignia

class VektarBadge(private val badgeColor:Int):Drawable(){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.FILL}
    init{paint.color=badgeColor}
    private val path=Path()
    override fun draw(canvas:Canvas){
        val b=bounds;val size=minOf(b.width(),b.height()).toFloat()
        val cx=b.exactCenterX();val cy=b.exactCenterY()
        path.reset()
        for(t in VektarInsignia.triangles){
            path.moveTo(cx+t.a.x*size,cy+t.a.y*size)
            path.lineTo(cx+t.b.x*size,cy+t.b.y*size)
            path.lineTo(cx+t.c.x*size,cy+t.c.y*size);path.close()
        }
        // Render triangles individually to avoid cancellation on mirrored wings.
        for(t in VektarInsignia.triangles){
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
