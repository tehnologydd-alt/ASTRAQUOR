package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.widget.LinearLayout
import android.widget.ScrollView
import android.view.Window
import com.astraquor.game.model.StoryCampaign

object MissionUi {
    fun card(theme:Theme,title:String,status:String,actions:List<Pair<String,()->Unit>>,compact:Boolean=true):LinearLayout{
        val t=theme.forMenu()
        val block=t.column().apply{background=menuSurface(t);setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
        block.addView(t.text(title,if(compact)10f else 15f,t.orange,true))
        block.addView(t.text(status,if(compact)9.5f else 13f,t.white))
        val row=t.row()
        actions.forEach{(label,action)->row.addView(tabletButton(t,label,false,action).apply{textSize=if(compact)10f else 11f},LinearLayout.LayoutParams(0,t.compactHeight(if(compact)40 else 44,if(compact)36 else 40),1f).apply{setMargins(t.dp(1),t.dp(3),t.dp(1),0)})}
        if(actions.isNotEmpty())block.addView(row)
        return block
    }
    fun show(theme:Theme,title:String,subtitle:String,message:String,actions:List<Pair<String,()->Unit>> = emptyList(),close:String="Закрыть",mandatory:Boolean=false,onDismiss:(()->Unit)?=null,portraitAsset:String?=null,reuse:Dialog?=null,keepActions:Boolean=false,onClose:(()->Unit)?=null,reward:com.astraquor.game.model.DynamicContracts.Reward?=null,reputation:Int=0):Dialog{
        val t=theme.forMenu()
        val dialog=reuse?:Dialog(t.c).apply{requestWindowFeature(Window.FEATURE_NO_TITLE)}
        val root=t.column().apply{background=menuSurface(t,root=true);setPadding(t.dp(12),t.dp(10),t.dp(12),t.dp(10))}
        root.addView(t.text(title,17f,t.white,true))
        if(subtitle.isNotEmpty())root.addView(t.text(subtitle,13f,t.gold,true))
        val content=t.column()
        val asset=portraitAsset?:when(subtitle){
            "Командир конвоя"->"mission_portraits/representative_0.webp"
            "Командир охраны"->"mission_portraits/interceptor_1.webp"
            "Представитель фракции"->"mission_portraits/representative_1.webp"
            else->com.astraquor.game.model.CrewMember.values().firstOrNull{it.fullName.equals(subtitle,true)||it==com.astraquor.game.model.CrewMember.ASTRA&&subtitle.equals("АСТРА",true)}?.let{"crew/${it.name.lowercase()}.webp"}
        }
        val bitmap=asset?.let{runCatching{t.c.assets.open("art/"+it).use{stream->android.graphics.BitmapFactory.decodeStream(stream)}}.getOrNull()}
        val header=t.row()
        if(bitmap!=null)header.addView(android.widget.ImageView(t.c).apply{setImageBitmap(bitmap);scaleType=android.widget.ImageView.ScaleType.FIT_CENTER;contentDescription=subtitle},LinearLayout.LayoutParams(t.dp(100),t.dp(100)))
        header.addView(t.text(message,13f,t.white),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=t.dp(6)})
        content.addView(header)
        if(reward!=null){
            fun rewardRow(icon:android.view.View,label:String,amount:String){
                val row=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2));background=menuSurface(t)}
                row.addView(icon,LinearLayout.LayoutParams(t.dp(34),t.dp(32)))
                row.addView(t.text(label,12f,t.white),LinearLayout.LayoutParams(0,-2,1f))
                row.addView(t.text(amount,12f,0xff54cba3.toInt(),true))
                content.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(2)})
            }
            if(reward.credits>0)rewardRow(t.text("◈",20f,t.gold,true),"Кредиты","+"+reward.credits+" кр.")
            reward.materials.forEach{(item,n)->rewardRow(MaterialGlyph(t,item),item.label,"+"+n+" "+item.unit)}
            reward.missiles.forEach{(type,n)->
                val item=com.astraquor.game.model.CargoItem.values()[com.astraquor.game.model.CargoItem.MISSILE_LIGHT.ordinal+type.ordinal]
                rewardRow(MissileCardArt(t,type.ordinal),item.label,"+"+n+" шт.")
            }
            if(reputation>0)rewardRow(t.text("◆",18f,t.gold,true),"Репутация фракции","+"+reputation)
        }
        actions.forEach{(label,action)->content.addView(tabletButton(t,label){if(!keepActions)dialog.dismiss();action()},LinearLayout.LayoutParams(-1,t.compactHeight(44,40)).apply{topMargin=t.dp(4)})}
        val scroll=ScrollView(t.c).apply{addView(content);isFillViewport=false}
        // Measure the natural content height first; the scroll area receives only
        // the remaining space if a long dialogue exceeds the landscape viewport.
        root.addView(scroll,LinearLayout.LayoutParams(-1,-2))
        root.addView(t.goldButton(close){onClose?.invoke();dialog.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(44,40)).apply{topMargin=t.dp(6)})
        dialog.setContentView(root)
        dialog.setCancelable(!mandatory&&close!="Позже")
        dialog.setCanceledOnTouchOutside(!mandatory&&close!="Позже")
        if(onDismiss!=null)dialog.setOnDismissListener{onDismiss()}
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        if(!dialog.isShowing)dialog.show()
        val dm=t.c.resources.displayMetrics
        val compact=bitmap==null&&!mandatory&&actions.size<=1&&message.length<=240
        val width=minOf(t.dp(if(compact)345 else 440),(dm.widthPixels*.82f).toInt())
        val maximum=minOf(t.dp(310),(dm.heightPixels*.88f).toInt())
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(0,android.view.View.MeasureSpec.UNSPECIFIED))
        val height=root.measuredHeight.coerceIn(t.dp(72).coerceAtMost(maximum),maximum)
        scroll.layoutParams=LinearLayout.LayoutParams(-1,0,1f)
        dialog.window?.setLayout(width,height)
        root.requestLayout()
        if(close=="Позже")activeDialogue=java.lang.ref.WeakReference(dialog)
        return dialog
    }
    private var activeDialogue:java.lang.ref.WeakReference<Dialog>?=null
    val dialogueOpen get()=activeDialogue?.get()?.isShowing==true
    private val deferred=mutableSetOf<StoryCampaign.Node>()
    fun wasDeferred(node:StoryCampaign.Node)=node in deferred
    fun resetDeferred(){deferred.clear()}
    fun clearDeferred(nodes:Collection<StoryCampaign.Node>){deferred.removeAll(nodes.toSet())}
    /** Keep the same modal window throughout the conversation. Only the
     * player's explicit Later/OK button (or terminal follow-up) dismisses it. */
    fun dialogue(t:Theme,title:String,current:()->StoryCampaign.Node,
        portrait:(StoryCampaign.Node)->String?={null},terminal:(()->Unit)?=null,choose:(Int)->Boolean){
        if(dialogueOpen)return
        var window:Dialog?=null
        fun render(){
            val node=current()
            deferred.remove(node)
            val actions=node.choices.mapIndexed{i,c->c.text to {if(choose(i))render();Unit}}
                .toMutableList()
            if(node.choices.isEmpty()&&terminal!=null)actions.add("Продолжить" to {window?.dismiss();terminal();Unit})
            window=show(t,title,node.speaker,node.text,actions,
                if(node.choices.isEmpty()&&terminal==null)"ОК" else "Позже",
                mandatory=true,portraitAsset=portrait(node),reuse=window,keepActions=true,onClose={if(node.choices.isNotEmpty())deferred.add(node)})
            activeDialogue=java.lang.ref.WeakReference(window!!)
        }
        render()
    }
}
