package com.astraquor.game.ui

import android.content.Context
import android.content.res.ColorStateList
import android.text.TextUtils
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.widget.*

class Theme(val c: Context) {
    val cyan=0xff54dfff.toInt()
    val muted=0xffa1c4d5.toInt()
    val gold=0xffffc873.toInt()
    val white=0xffe7f6ff.toInt()
    fun dp(x:Int)=(x*c.resources.displayMetrics.density+0.5f).toInt()
    fun panel(fill:Int=0xee061a2c.toInt(), edge:Int=0xff328ca9.toInt()):android.graphics.drawable.Drawable=TechPanel(fill,edge,dp(8).toFloat())
    fun goldButton(value:String,action:()->Unit)=button(value,action).apply{
        background=StateListDrawable().apply{
            addState(intArrayOf(-android.R.attr.state_enabled),panel(0xff2a2621.toInt(),0xff65523c.toInt()))
            addState(intArrayOf(android.R.attr.state_pressed),panel(0xffaa631e.toInt(),gold))
            addState(intArrayOf(),panel(0xff673710.toInt(),gold))
        }
        setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xffa59b8a.toInt(),0xffffedcc.toInt())))
    }
    fun text(value:String,size:Float=13f,color:Int=white,bold:Boolean=false)=TextView(c).apply {
        text=value; textSize=size; setTextColor(color); if(bold) setTypeface(Typeface.DEFAULT,Typeface.BOLD)
        setPadding(dp(4),dp(2),dp(4),dp(2))
    }
    fun button(value:String,action:()->Unit)=Button(c).apply {
        text=value; isAllCaps=false; textSize=12f; setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xff7891a0.toInt(),white))); minHeight=0; minimumHeight=0; minWidth=0; minimumWidth=0
        setPadding(dp(6),0,dp(6),0); stateListAnimator=null
        maxLines=2; ellipsize=TextUtils.TruncateAt.END
        background=StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed),panel(0xff23546a.toInt(),cyan))
            addState(intArrayOf(-android.R.attr.state_enabled),panel(0xff17232e.toInt(),0xff314654.toInt()))
            addState(intArrayOf(),panel(0xdd0a2436.toInt(),0xff4398b2.toInt()))
        }
        setOnClickListener { action() }
    }
    fun column()=LinearLayout(c).apply { orientation=LinearLayout.VERTICAL }
    fun row()=LinearLayout(c).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
    fun addButton(parent:LinearLayout,label:String,action:()->Unit) {
        parent.addView(button(label,action),LinearLayout.LayoutParams(if(parent.orientation==LinearLayout.HORIZONTAL) 0 else -1,dp(42),if(parent.orientation==LinearLayout.HORIZONTAL) 1f else 0f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) })
    }
    fun image(name:String)=ImageView(c).apply {
        scaleType=ImageView.ScaleType.FIT_CENTER
        c.assets.open("art/"+name+".jpg").use { setImageDrawable(android.graphics.drawable.Drawable.createFromStream(it,null)) }
        contentDescription="Концепт: "+name
    }
}
