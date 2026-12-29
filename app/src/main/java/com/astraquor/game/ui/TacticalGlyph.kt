package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.astraquor.game.model.*

/** Contour symbols, bow points upward before course rotation. The same renderer
 * is used at every map scale, with diplomatic colour independent of hull role. */
internal object TacticalGlyph {
    fun colour(relation:MapRelation)=when(relation){
        MapRelation.ALLIED->0xff48e4a0.toInt()
        MapRelation.HOSTILE->0xffff777b.toInt()
        MapRelation.NEUTRAL->0xffc0c9cf.toInt()
        MapRelation.UNKNOWN->0xffa1a9b2.toInt()
    }
    fun sizeFactor(symbol:TacticalSymbol)=when(symbol.size){ShipSizeClass.S->.88f;ShipSizeClass.M->1f;ShipSizeClass.L->1.15f;ShipSizeClass.XL->1.3f;null->1f}
    fun draw(c:Canvas,p:Paint,symbol:TacticalSymbol,x:Float,y:Float,r:Float,color:Int,course:Float=0f){
        if(r<=0f)return
        val savedColor=p.color;val savedStyle=p.style;val savedWidth=p.strokeWidth;val savedSize=p.textSize;val savedAlign=p.textAlign
        c.save();c.translate(x,y)
        if(symbol.role!=TacticalRole.UNKNOWN)c.rotate(course)
        c.scale(r,r)
        p.color=color;p.style=Paint.Style.STROKE;p.strokeWidth=.22f
        fun poly(vararg xy:Float){val path=Path();path.moveTo(xy[0],xy[1]);var i=2;while(i<xy.size){path.lineTo(xy[i],xy[i+1]);i+=2};path.close();c.drawPath(path,p)}
        fun line(a:Float,b:Float,d:Float,e:Float){c.drawLine(a,b,d,e,p)}
        when(symbol.role){
            TacticalRole.PLAYER->{poly(0f,-1.1f,.85f,.85f,0f,.48f,-.85f,.85f);line(0f,-.55f,0f,.13f)}
            TacticalRole.SCOUT->{poly(0f,-1f,.48f,.15f,0f,.86f,-.48f,.15f);line(-.7f,.55f,.7f,.55f)}
            TacticalRole.FIGHTER->poly(0f,-1f,.85f,.82f,0f,.42f,-.85f,.82f)
            TacticalRole.INTERCEPTOR->{poly(0f,-1f,1f,.65f,.36f,.48f,0f,.92f,-.36f,.48f,-1f,.65f);line(0f,-.55f,0f,.28f)}
            TacticalRole.ESCORT->{poly(0f,-1f,.72f,-.28f,.72f,.85f,-.72f,.85f,-.72f,-.28f);line(-.72f,.33f,.72f,.33f)}
            TacticalRole.CRUISER->{poly(0f,-1f,.92f,-.18f,.9f,.8f,-.9f,.8f,-.92f,-.18f);line(-.9f,.1f,.9f,.1f);line(0f,.1f,0f,.8f)}
            TacticalRole.CAPITAL->{poly(0f,-1f,.9f,-.48f,1f,.65f,.55f,.9f,-.55f,.9f,-1f,.65f,-.9f,-.48f);line(-.9f,-.12f,.9f,-.12f);line(-.9f,.42f,.9f,.42f)}
            TacticalRole.CARRIER->{poly(0f,-1f,.9f,-.45f,.9f,.9f,-.9f,.9f,-.9f,-.45f);c.drawRect(-.42f,-.2f,.42f,.65f,p)}
            TacticalRole.TRANSPORT->{poly(0f,-1f,.74f,-.6f,.74f,.85f,-.74f,.85f,-.74f,-.6f);line(-.74f,-.06f,.74f,-.06f);line(-.74f,.42f,.74f,.42f)}
            TacticalRole.MINER->{poly(0f,-1f,.95f,-.1f,.55f,.85f,-.55f,.85f,-.95f,-.1f);line(0f,-.65f,0f,.25f);line(-.4f,-.05f,.4f,-.05f)}
            TacticalRole.DRONE->{poly(0f,-1f,.86f,0f,0f,.86f,-.86f,0f);c.drawCircle(0f,0f,.24f,p)}
            TacticalRole.REPAIR->{poly(0f,-1f,.78f,0f,0f,.78f,-.78f,0f);line(-.4f,0f,.4f,0f);line(0f,-.4f,0f,.4f)}
            TacticalRole.UNKNOWN->{c.drawCircle(0f,0f,.95f,p);p.style=Paint.Style.FILL;p.textSize=1.65f;p.textAlign=Paint.Align.CENTER;c.drawText("?",0f,-(p.ascent()+p.descent())*.5f,p)}
        }
        c.restore();p.color=savedColor;p.style=savedStyle;p.strokeWidth=savedWidth;p.textSize=savedSize;p.textAlign=savedAlign
    }
}
