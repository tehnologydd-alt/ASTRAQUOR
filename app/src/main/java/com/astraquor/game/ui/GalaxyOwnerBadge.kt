package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.astraquor.game.model.GalaxyOwner

/** Shares the same insignia used on faction cards and ship hulls. */
internal fun galaxyOwnerBadge(owner:GalaxyOwner):Drawable=when(owner){
    GalaxyOwner.VEKTAR->VektarBadge(owner.colour,0)
    GalaxyOwner.SIRAN->VektarBadge(owner.colour,1)
    GalaxyOwner.TARGON->VektarBadge(owner.colour,2)
    GalaxyOwner.ELIOR->VektarBadge(owner.colour,3)
    GalaxyOwner.PIRATE->VektarBadge(owner.colour,4)
    GalaxyOwner.NEUTRAL->NeutralSystemBadge(owner.colour)
}

private class NeutralSystemBadge(color:Int):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;style=Paint.Style.STROKE;strokeJoin=Paint.Join.ROUND}
    private val path=Path()
    override fun draw(c:Canvas){
        val r=minOf(bounds.width(),bounds.height())*.39f
        val x=bounds.exactCenterX();val y=bounds.exactCenterY()
        p.strokeWidth=(r*.25f).coerceAtLeast(1f)
        path.reset();path.moveTo(x,y-r);path.lineTo(x+r,y);path.lineTo(x,y+r);path.lineTo(x-r,y);path.close()
        c.drawPath(path,p);c.drawCircle(x,y,r*.21f,p)
    }
    override fun setAlpha(alpha:Int){p.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
