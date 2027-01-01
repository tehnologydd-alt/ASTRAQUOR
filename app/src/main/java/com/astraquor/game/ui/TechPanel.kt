package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.min

/** Angular, graduated instrument glass, based on the approved visual reference. */
class TechPanel(private val base:Int,private val edge:Int,private val cut:Float):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape=Path()
    private var opacity=255
    override fun draw(c:Canvas){
        val b=bounds;val l=b.left+.5f;val t=b.top+.5f;val r=b.right-.5f;val d=b.bottom-.5f
        if(r<=l||d<=t)return
        val k=min(cut,min((r-l)/4,(d-t)/4))
        shape.reset();shape.moveTo(l+k,t);shape.lineTo(r-k,t);shape.lineTo(r,t+k);shape.lineTo(r,d-k);shape.lineTo(r-k,d);shape.lineTo(l+k,d);shape.lineTo(l,d-k);shape.lineTo(l,t+k);shape.close()
        val light=Color.argb(Color.alpha(base),min(255,Color.red(base)+13),min(255,Color.green(base)+22),min(255,Color.blue(base)+27))
        p.style=Paint.Style.FILL;p.shader=LinearGradient(l,t,r,d,light,base,Shader.TileMode.CLAMP);p.alpha=opacity
        c.drawPath(shape,p);p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=1.25f;p.color=edge;p.alpha=opacity;c.drawPath(shape,p)
        p.strokeWidth=2.5f
        val span=min((r-l)/4,cut*4)
        c.drawLine(l+k+2,t,r.coerceAtMost(l+k+2+span),t,p);c.drawLine(r-k-2-span,d,r-k-2,d,p)
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}

/** Radar instrument and aiming reference, not a source of simulated enemies. */
class TacticalGlass(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var targetMarks:List<com.astraquor.game.model.TargetMark> = emptyList()
        set(value){field=value;invalidate()}
    var resourceMark:com.astraquor.game.model.TargetMark?=null
        set(value){if(field!=value){field=value;invalidate()}}
    var celestialMark:com.astraquor.game.model.TargetMark?=null
        set(value){if(field!=value){field=value;invalidate()}}
    var inspectedMark:com.astraquor.game.model.TargetMark?=null
        set(value){if(field!=value){field=value;invalidate()}}
    var inspectedId:Int?=null
        set(value){if(field!=value){field=value;inspectedMark=null;invalidate()}}
    private val contactBadges=Array(6){VektarBadge(0xffe7edf2.toInt(),it)}
    var selectedId:Int?=null
        set(value){field=value;invalidate()}
    var manualTarget=false
        set(value){field=value;invalidate()}
    var battle=false
        set(value){field=value;refreshReticle();invalidate()}
    var externalReticle:View?=null
        set(value){field=value;refreshReticle()}
    var cockpit=true
        set(value){field=value;refreshReticle();invalidate()}
    private fun refreshReticle(){externalReticle?.visibility=if(battle&&!cockpit)View.VISIBLE else View.GONE}
    var lookYaw=0f
        set(value){field=value;invalidate()}
    override fun performClick():Boolean{super.performClick();return true}
    private fun distanceLabel(m:com.astraquor.game.model.TargetMark):String=
        if(m.metres<1000)m.metres.toString()+" м" else java.lang.String.format(java.util.Locale.ROOT,"%.1f км",m.metres/1000f)
    private fun drawDirection(c:Canvas,m:com.astraquor.game.model.TargetMark,chosen:Boolean){
        val x=m.x;val y=m.y
        val color=if(m.neutral)0xff59cfe9.toInt() else if(m.allied)0xff45ed82.toInt() else if(chosen)0xffffbd59.toInt() else 0xffff6979.toInt()
        val size=t.dp(10).toFloat()
        val angle=kotlin.math.atan2(m.dy,m.dx)*180f/kotlin.math.PI.toFloat()+90f
        c.save();c.translate(x,y-t.dp(9));c.rotate(angle)
        p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND
        val arrow=Path().apply{moveTo(-size*.65f,size*.35f);lineTo(0f,-size*.45f);lineTo(size*.65f,size*.35f)}
        p.strokeWidth=t.dp(5).toFloat();p.color=0x55000000;c.drawPath(arrow,p)
        p.strokeWidth=t.dp(if(chosen)2 else 1).toFloat();p.color=color;c.drawPath(arrow,p)
        if(chosen){c.translate(0f,size*.58f);c.drawPath(arrow,p)}
        c.restore()
        val half=t.dp(62).toFloat()
        val rect=RectF(x-half,y+t.dp(3),x+half,y+t.dp(29))
        p.style=Paint.Style.FILL;p.color=0xe9091927.toInt();c.drawRoundRect(rect,t.dp(4).toFloat(),t.dp(4).toFloat(),p)
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=color;c.drawRoundRect(rect,t.dp(4).toFloat(),t.dp(4).toFloat(),p)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(10).toFloat()
        c.drawText((if(chosen)"◆ " else "")+m.name,x,y+t.dp(13),p)
        p.color=0xffd4e6ee.toInt();p.textSize=t.dp(9).toFloat()
        c.drawText((if(m.rear)"СЗАДИ • " else "")+distanceLabel(m),x,y+t.dp(24),p)
        p.strokeCap=Paint.Cap.BUTT;p.strokeJoin=Paint.Join.MITER
    }
    private fun drawWaypoint(c:Canvas,m:com.astraquor.game.model.TargetMark,celestial:Boolean=false){
        val x=m.x;val y=m.y;val color=if(celestial)t.orange else 0xff36e1d3.toInt()
        val r=t.dp(8).toFloat()
        p.color=color;p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat()
        val symbol=Path()
        if(m.edge){
            c.save();c.translate(x,y-t.dp(8))
            c.rotate(kotlin.math.atan2(m.dy,m.dx)*180f/kotlin.math.PI.toFloat()+90f)
            symbol.moveTo(-r,r*.4f);symbol.lineTo(0f,-r);symbol.lineTo(r,r*.4f)
            c.drawPath(symbol,p);c.restore()
        }else{
            symbol.moveTo(x,y-r);symbol.lineTo(x+r,y);symbol.lineTo(x,y+r);symbol.lineTo(x-r,y);symbol.close()
            c.drawPath(symbol,p)
            p.style=Paint.Style.FILL;c.drawCircle(x,y,t.dp(1).toFloat(),p)
        }
        val baseline=y+t.dp(if(m.edge)9 else 22)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(10).toFloat()
        val title="◇ "+m.name+" · "+distanceLabel(m)
        val hint=if(m.edge&&m.rear)"СЗАДИ" else if(celestial)"НАВИГАЦИЯ" else "МЕСТОРОЖДЕНИЕ"
        val half=maxOf(p.measureText(title)/2,t.dp(39).toFloat())+t.dp(4)
        val rect=RectF(x-half,baseline-t.dp(11),x+half,baseline+t.dp(12))
        p.color=0xe007151c.toInt();c.drawRoundRect(rect,t.dp(3).toFloat(),t.dp(3).toFloat(),p)
        p.color=color;p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();c.drawRoundRect(rect,t.dp(3).toFloat(),t.dp(3).toFloat(),p)
        p.style=Paint.Style.FILL;c.drawText(title,x,baseline,p)
        p.color=0xffb5d8db.toInt();p.textSize=t.dp(8).toFloat();c.drawText(hint,x,baseline+t.dp(10),p)
    }
    private fun drawCompactTarget(c:Canvas,m:com.astraquor.game.model.TargetMark,chosen:Boolean){
        val x=m.x;val y=m.y;val r=min(m.radiusX,m.radiusY).coerceIn(t.dp(7).toFloat(),t.dp(16).toFloat())
        val k=r*.40f
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(if(chosen)2 else 1).toFloat();p.color=if(m.neutral)0xff59cfe9.toInt() else if(m.allied)0xff45ed82.toInt() else if(chosen)0xffffb64d.toInt() else 0xfff97b85.toInt()
        for(sx in listOf(-1f,1f))for(sy in listOf(-1f,1f)){
            c.drawLine(x+sx*r,y+sy*r,x+sx*(r-k),y+sy*r,p)
            c.drawLine(x+sx*r,y+sy*r,x+sx*r,y+sy*(r-k),p)
        }
        val half=maxOf(r,t.dp(10).toFloat());val top=y+r+t.dp(3)
        if(m.neutral&&m.hullFraction>=.999f&&(m.shieldFraction?:1f)>=.999f)return
        val fraction=m.hullFraction.coerceIn(0f,1f)
        p.style=Paint.Style.FILL;p.color=0xcc10221c.toInt()
        c.drawRect(x-half,top,x+half,top+t.dp(3),p)
        p.color=0xff45ed82.toInt()
        c.drawRect(x-half,top,x-half+2*half*fraction,top+t.dp(3),p)
        m.shieldFraction?.let{shield->
            val sy=top+t.dp(4)
            p.color=0xcc102b39.toInt();c.drawRect(x-half,sy,x+half,sy+t.dp(3),p)
            p.color=0xff48cfff.toInt();c.drawRect(x-half,sy,x-half+2*half*shield.coerceIn(0f,1f),sy+t.dp(3),p)
        }
        p.color=0xff45ed82.toInt()
        if(fraction<.25f||chosen){p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(8).toFloat();c.drawText(m.name,x,y-r-t.dp(3),p)}
    }
    /** One small, live card; no permanent labels or touch interception. */
    private fun drawContactCard(c:Canvas,m:com.astraquor.game.model.TargetMark){
        val margin=t.dp(4).toFloat()
        val cw=t.dp(124).toFloat().coerceAtMost(width-2*margin)
        val group=m.groupThreat
        val ch=t.dp((if(m.neutral)41 else if(m.combatLevel!=null)45 else 34)+(if(group!=null)11 else 0)+(if(!m.neutral&&m.shieldFraction!=null)5 else 0)).toFloat()
        if(cw<t.dp(100)||height<ch+2*margin)return
        val r=min(m.radiusX,m.radiusY).coerceIn(t.dp(7).toFloat(),t.dp(16).toFloat())
        val gap=t.dp(5).toFloat()
        val right=m.x+r+gap
        val left=if(right+cw<=width-margin)right else m.x-r-gap-cw
        val x=left.coerceIn(margin,width-margin-cw)
        val safeTop=if(height>ch+t.dp(115))t.dp(48).toFloat() else margin
        val safeBottom=(height-ch-t.dp(55)).coerceAtLeast(safeTop)
        val y=(m.y-ch*.5f).coerceIn(safeTop,safeBottom)
        val rect=RectF(x,y,x+cw,y+ch)
        val color=if(m.neutral)0xff59cfe9.toInt() else if(m.allied)0xff45ed82.toInt() else 0xfff97b85.toInt()
        p.style=Paint.Style.FILL;p.color=0xe50a1420.toInt()
        c.drawRoundRect(rect,t.dp(3).toFloat(),t.dp(3).toFloat(),p)
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=color
        c.drawRoundRect(rect,t.dp(3).toFloat(),t.dp(3).toFloat(),p)
        contactBadges.getOrNull(m.insignia)?.let{badge->
            badge.setBounds((x+t.dp(4)).toInt(),(y+t.dp(4)).toInt(),(x+t.dp(23)).toInt(),(y+t.dp(23)).toInt())
            badge.draw(c)
        }
        val tx=x+t.dp(27);val maxWidth=cw-t.dp(32)
        fun line(value:String,baseline:Float,col:Int,bold:Boolean=false){
            p.style=Paint.Style.FILL;p.textAlign=Paint.Align.LEFT;p.textSize=t.dp(9).toFloat()
            p.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            p.color=col
            val safe=if(p.measureText(value)<=maxWidth)value else value.take(p.breakText(value,true,(maxWidth-p.measureText("…")).coerceAtLeast(0f),null))+"…"
            c.drawText(safe,tx,baseline,p)
        }
        val hp=m.hullFraction.coerceIn(0f,1f)
        line(m.name,y+t.dp(11),color,true)
        if(m.neutral){
            line(distanceLabel(m)+" · "+(hp*100f).toInt()+"%",y+t.dp(22),0xffe9f2f7.toInt())
            line((m.combatLevel?.let{"Ур. $it · "}?:"")+m.unitName,y+t.dp(33),0xffe9f2f7.toInt())
            group?.let{line(it.compactText,y+t.dp(44),color,true)}
            p.typeface=Typeface.DEFAULT;p.textAlign=Paint.Align.CENTER
            return
        }
        line(distanceLabel(m)+" · "+(hp*100f).toInt()+"%",y+t.dp(22),0xffe9f2f7.toInt())
        var lastLine=22
        m.combatLevel?.let{lastLine+=11;line("Боевой ур. $it",y+t.dp(lastLine),color,true)}
        group?.let{lastLine+=11;line(it.compactText,y+t.dp(lastLine),it.tier?.color?:color,true)}
        val bx=x+t.dp(4);val by=y+t.dp(lastLine+6);val bw=cw-t.dp(8)
        p.style=Paint.Style.FILL;p.color=0xff263742.toInt();c.drawRect(bx,by,bx+bw,by+t.dp(3),p)
        p.color=0xff45ed82.toInt()
        c.drawRect(bx,by,bx+bw*hp,by+t.dp(3),p)
        m.shieldFraction?.let{shield->
            val sy=by+t.dp(4)
            p.color=0xff263742.toInt();c.drawRect(bx,sy,bx+bw,sy+t.dp(3),p)
            p.color=0xff48cfff.toInt();c.drawRect(bx,sy,bx+bw*shield.coerceIn(0f,1f),sy+t.dp(3),p)
        }
        p.typeface=Typeface.DEFAULT;p.textAlign=Paint.Align.CENTER
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat();if(w<2||h<2)return
        resourceMark?.let{drawWaypoint(c,it)}
        celestialMark?.let{drawWaypoint(c,it,true)}
        // No duplicate floating radar: the bridge console carries the
        // navigation display. Only the battle aim remains on the window.
        if(targetMarks.isNotEmpty()){
            for(m in targetMarks){
                if(m.x !in 0f..w||m.y !in 0f..h)continue
                val chosen=!m.nonHostile&&m.id==selectedId
                if(m.edge){
                    if(chosen){
                        val r=t.dp(6).toFloat()
                        c.save();c.translate(m.x,m.y);c.rotate(kotlin.math.atan2(m.dy,m.dx)*180f/kotlin.math.PI.toFloat()+90f)
                        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(2).toFloat();p.color=0xffffb64d.toInt()
                        c.drawLine(-r,r*.5f,0f,-r,p);c.drawLine(0f,-r,r,r*.5f,p);c.restore()
                    }
                    continue
                }
                drawCompactTarget(c,m,chosen)
            }
        }
        inspectedMark?.takeIf{it.id==inspectedId}?.let{drawContactCard(c,it)}
        if(!cockpit)return // External view already shows orbit angles in the camera panel.
        p.style=Paint.Style.FILL
        p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(10).toFloat()
        p.color=0xcc9fd4e4.toInt()
        val yaw=lookYaw.toInt()
        val label=if(yaw==0)"ОБЗОР  0°" else "ОБЗОР  "+kotlin.math.abs(yaw)+"°  "+if(yaw<0)"◀" else "▶"
        c.drawText(label,w/2,h-t.dp(5),p)
    }
}
