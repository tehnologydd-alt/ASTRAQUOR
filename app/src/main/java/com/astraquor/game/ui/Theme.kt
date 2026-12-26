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

class Theme(val c: Context, private val menuStyle:Boolean=false) {
    fun forMenu()=if(menuStyle)this else Theme(c,true)
    private fun rounded(fill:Int,edge:Int,selected:Boolean=false):GradientDrawable=GradientDrawable(GradientDrawable.Orientation.TL_BR,
        if(selected)intArrayOf(0xff483020.toInt(),0xff261d19.toInt()) else intArrayOf(fill,0xff101a25.toInt())).apply{
        cornerRadius=dp(5).toFloat();setStroke(dp(1),edge)
    }
    private val menuEdge=0xff304453.toInt()
    private val menuSelectedEdge=0xffb7834f.toInt()
    private val menuFill=0xff172737.toInt()
    // ASTRAQUOR approved permanent UI palette. System/faction colours remain semantic.
    val orange=0xffff8a18.toInt()
    val cyan=orange // Legacy UI accent identifier, not a faction/shield colour.
    val shield=0xff54dfff.toInt()
    val muted=0xffb7b5b2.toInt()
    val gold=0xffffbd68.toInt()
    val white=0xfff2efeb.toInt()
    private fun neutral(fill:Int):Int{
        val r=Color.red(fill);val g=Color.green(fill);val b=Color.blue(fill)
        return if(b>r+8&&b>g&&b<110)Color.argb(Color.alpha(fill),9+g/6,14+g/5,20+g/4) else fill
    }
    fun dp(x:Int)=(x*c.resources.displayMetrics.density+0.5f).toInt()
    val shortScreen get()=c.resources.configuration.screenHeightDp<420
    fun compactHeight(normal:Int,small:Int)=dp(if(shortScreen)small else normal)
    fun panel(fill:Int=0xf008101a.toInt(), edge:Int=0xffb46d30.toInt()):android.graphics.drawable.Drawable=if(menuStyle)rounded(if(fill==0xf008101a.toInt())menuFill else fill,if(edge==0xffb46d30.toInt())menuEdge else edge) else NeonPlate(neutral(fill),edge,dp(7).toFloat(),false)
    fun activePanel(fill:Int=0xff321a0a.toInt(),edge:Int=orange):android.graphics.drawable.Drawable=if(menuStyle)rounded(fill,if(edge==orange)menuSelectedEdge else edge,Color.red(fill)>Color.blue(fill)+24) else NeonPlate(neutral(fill),edge,dp(7).toFloat(),true)
    fun colorButton(value:String,color:Int,action:()->Unit)=button(value,action).apply{
        background=buttonSurface(color)
    }
    fun buttonSurface(color:Int=cyan,selected:Boolean=false)=StateListDrawable().apply{
        if(menuStyle){
            addState(intArrayOf(-android.R.attr.state_enabled),rounded(0xff151b24.toInt(),0xff31424d.toInt()))
            addState(intArrayOf(android.R.attr.state_pressed),rounded(menuFill,menuSelectedEdge,true))
            addState(intArrayOf(),rounded(menuFill,if(selected)menuSelectedEdge else menuEdge,selected))
        }else{
        addState(intArrayOf(-android.R.attr.state_enabled),panel(0xff18181c.toInt(),0xff55504c.toInt()))
        addState(intArrayOf(android.R.attr.state_pressed),activePanel(0xff5b2b10.toInt(),color))
        addState(intArrayOf(),if(selected)activePanel(0xff422008.toInt(),color) else panel(0xfa0a141f.toInt(),color))
        }
    }
    fun navGlyph(name:String)=when(name){
        "Главное меню","Титульный экран"->"menu";"Ангар","Корабль"->"hangar";"Модули","Улучшения","Настройки"->"gear"
        "Экипаж","Фракции","Дроны"->"fleet";"Магазин"->"cart";"Инвентарь","Склад","Грузовой трюм"->"box"
        "Задания","Журнал","Бортовой ИИ","Производство"->"tasks";"Карта","Карта сектора"->"pin";"Сканер"->"radar";"Вооружение","Бой","Полигон"->"battle";"Полёт"->"up";else->""
    }
    fun iconButton(value:String,glyph:String,action:()->Unit)=button(value,action).apply{
        if(glyph.isNotEmpty()){
            val icon=HudGlyph(glyph,cyan,dp(15));icon.setBounds(0,0,dp(15),dp(15))
            setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=dp(3)
        }
    }
    fun goldButton(value:String,action:()->Unit)=button(value,action).apply{
        background=buttonSurface(orange,true)
        setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xffa59b8a.toInt(),0xffffedcc.toInt())))
    }
    fun text(value:String,size:Float=13f,color:Int=white,bold:Boolean=false)=TextView(c).apply {
        text=value; textSize=size; setTextColor(color); if(bold) setTypeface(Typeface.DEFAULT,Typeface.BOLD)
        setPadding(dp(3),dp(1),dp(3),dp(1));includeFontPadding=false
    }
    fun button(value:String,action:()->Unit)=Button(c).apply {
        text=value; isAllCaps=false; textSize=11.5f; includeFontPadding=false; setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xff7891a0.toInt(),white))); minHeight=0; minimumHeight=0; minWidth=0; minimumWidth=0
        setPadding(dp(6),0,dp(6),0); stateListAnimator=null
        maxLines=2; ellipsize=TextUtils.TruncateAt.END
        background=buttonSurface()
        setOnClickListener { action() }
    }
    fun column()=LinearLayout(c).apply { orientation=LinearLayout.VERTICAL }
    fun row()=LinearLayout(c).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
    fun addButton(parent:LinearLayout,label:String,action:()->Unit) {
        parent.addView(button(label,action),LinearLayout.LayoutParams(if(parent.orientation==LinearLayout.HORIZONTAL) 0 else -1,dp(36),if(parent.orientation==LinearLayout.HORIZONTAL) 1f else 0f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) })
    }
    fun image(name:String)=ImageView(c).apply {
        scaleType=ImageView.ScaleType.FIT_CENTER
        c.assets.open("art/"+name+".jpg").use { setImageDrawable(android.graphics.drawable.Drawable.createFromStream(it,null)) }
        contentDescription="Концепт: "+name
    }
}
