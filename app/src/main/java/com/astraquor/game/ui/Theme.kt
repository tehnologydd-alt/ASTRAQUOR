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
    fun panel(fill:Int=0xee061a2c.toInt(), edge:Int=0xff328ca9.toInt()):android.graphics.drawable.Drawable=NeonPlate(fill,edge,dp(7).toFloat(),false)
    fun activePanel(fill:Int=0xff174052.toInt(),edge:Int=cyan):android.graphics.drawable.Drawable=NeonPlate(fill,edge,dp(7).toFloat(),true)
    fun colorButton(value:String,color:Int,action:()->Unit)=button(value,action).apply{
        background=buttonSurface(color)
    }
    fun buttonSurface(color:Int=cyan,selected:Boolean=false)=StateListDrawable().apply{
        addState(intArrayOf(-android.R.attr.state_enabled),panel(0xff17232e.toInt(),0xff405764.toInt()))
        addState(intArrayOf(android.R.attr.state_pressed),activePanel(0xff29435a.toInt(),color))
        addState(intArrayOf(),activePanel(if(selected)0xff174052.toInt() else 0xf008192a.toInt(),color))
    }
    fun navGlyph(name:String)=when(name){
        "Главное меню"->"menu";"Ангар"->"hangar";"Модули","Улучшения","Настройки"->"gear"
        "Экипаж","Фракции"->"fleet";"Магазин"->"cart";"Инвентарь","Склад"->"box"
        "Задания","Журнал"->"tasks";"Карта"->"pin";else->""
    }
    fun iconButton(value:String,glyph:String,action:()->Unit)=button(value,action).apply{
        if(glyph.isNotEmpty()){
            val icon=HudGlyph(glyph,cyan,dp(15));icon.setBounds(0,0,dp(15),dp(15))
            setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=dp(3)
        }
    }
    fun goldButton(value:String,action:()->Unit)=button(value,action).apply{
        background=buttonSurface(gold)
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
        background=buttonSurface()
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
