package com.astraquor.game.ui
import android.graphics.*
import android.view.View
import com.astraquor.game.model.*
/** Small recognizable ore/component silhouette, no downloaded assets. */
class MaterialGlyph(t:Theme,private val item:CargoItem):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG);private val path=Path()
    override fun onDraw(c:Canvas){
        val z=kotlin.math.min(width,height)/32f;if(z<=0)return
        c.save();c.translate((width-32*z)/2,(height-32*z)/2);c.scale(z,z)
        val accent=when(item.group){CargoGroup.IRON->0xffb98258.toInt();CargoGroup.NICKEL->0xffb5c5d4.toInt();CargoGroup.COBALT->0xff658dce.toInt();CargoGroup.COPPER->0xffd58a43.toInt();CargoGroup.SILICON->0xff9ac7cb.toInt();CargoGroup.ASTRAQUOR->0xffbd86f5.toInt();CargoGroup.REFINED->0xffa3b6cc.toInt();CargoGroup.COMPONENTS->0xffe5ad63.toInt();CargoGroup.PRODUCTS->0xff6cd7b4.toInt()}
        fun poly(color:Int,vararg v:Float){path.reset();path.moveTo(v[0],v[1]);for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1]);path.close();p.style=Paint.Style.FILL;p.color=color;c.drawPath(path,p)}
        if(item.group.ordinal<6){
            poly(0xff263443.toInt(),3f,22f,8f,10f,17f,4f,26f,11f,30f,24f,18f,29f,7f,27f)
            poly(accent,8f,10f,17f,4f,21f,16f,11f,21f)
            poly(accent,21f,16f,26f,11f,30f,24f,18f,29f)
            poly(0xffe1e7ed.toInt(),8f,10f,17f,4f,14f,12f)
        }else{
            poly(0xff344353.toInt(),3f,10f,16f,3f,29f,10f,29f,23f,16f,30f,3f,23f)
            poly(accent,3f,10f,16f,3f,29f,10f,16f,17f)
            p.color=accent;p.strokeWidth=1.5f;c.drawLine(16f,17f,16f,30f,p)
        };c.restore()
    }
}
