package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.astraquor.game.model.CargoItem
import com.astraquor.game.model.GameState

/** Shared quantity selector for station trade and the resource catalogue.
 * Opening, editing and cancelling this dialog cannot transfer any cargo. */
object CargoTradeDialog{
    fun show(t:Theme,anchor:View,s:GameState,item:CargoItem,buy:Boolean,completed:(Int)->Unit){
        fun click(){s.soundEvent?.invoke("interface/ui_click.ogg")}
        val station=s.dockedStation
        val sector=s.sector
        fun limit()=if(s.sector!=sector||s.dockedStation!=station)0 else if(buy)s.maxCargoBuy(item) else s.maxCargoSell(item)
        fun price()=if(buy)s.cargoBuyUnit(item) else s.cargoSellUnit(item)
        if(limit()<=0)return
        val dialog=Dialog(t.c)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val frame=t.column().apply{
            background=t.activePanel(0xff091522.toInt(),t.orange)
            setPadding(t.dp(10),t.dp(7),t.dp(10),t.dp(8))
            isFocusableInTouchMode=true
        }
        val operation=if(buy)"КУПИТЬ" else "ПРОДАТЬ"
        frame.addView(t.text(operation+" · "+item.label,14f,t.orange,true))
        val available=t.text("",11f,t.muted);frame.addView(available)
        val resaleNotice=t.text("",11f,t.gold,true);resaleNotice.visibility=View.GONE;frame.addView(resaleNotice)
        val quantity=t.row()
        val entry=EditText(t.c).apply{
            inputType=InputType.TYPE_CLASS_NUMBER
            imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            filters=arrayOf(InputFilter.LengthFilter(10))
            setSingleLine(true);setSelectAllOnFocus(true)
            textSize=17f;setTextColor(t.white);setHintTextColor(t.muted)
            gravity=Gravity.CENTER;background=t.panel()
            setPadding(t.dp(5),0,t.dp(5),0)
            setText("1");contentDescription="Количество товара, "+item.unit
        }
        fun number()=entry.text.toString().toIntOrNull()
        fun choose(n:Int){entry.setText(n.coerceIn(0,limit()).toString());entry.setSelection(entry.text.length)}
        val minus=t.button("−"){click();choose((number()?:1)-1)}
        val plus=t.button("+"){click();choose(((number()?:0).toLong()+1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())}
        val maximum=t.button("МАКС"){click();choose(limit())}
        val rowHeight=t.dp(if(t.shortScreen)34 else 40)
        quantity.addView(minus,LinearLayout.LayoutParams(t.dp(36),rowHeight))
        quantity.addView(entry,LinearLayout.LayoutParams(0,rowHeight,1f))
        quantity.addView(plus,LinearLayout.LayoutParams(t.dp(36),rowHeight))
        quantity.addView(t.text(item.unit,12f,t.white,true),LinearLayout.LayoutParams(t.dp(36),-2))
        quantity.addView(maximum,LinearLayout.LayoutParams(t.dp(62),rowHeight))
        frame.addView(quantity,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(5)})
        val total=t.text("",14f,t.gold,true);frame.addView(total)
        val message=t.text("",10f,0xffff9c36.toInt());frame.addView(message)
        val buttons=t.row()
        lateinit var refresh:()->Unit
        val confirm=t.goldButton(operation){
            click()
            val n=number()
            if(n==null||n !in 1..limit()){
                refresh()
            }else if(if(buy)s.buyCargo(item,n) else s.sellCargo(item,n)){
                s.soundEvent?.invoke(if(buy)"operations/phrase_1.ogg" else "operations/phrase_2.ogg")
                dialog.dismiss();completed(n)
            }else{
                refresh();message.text="Условия сделки изменились. Проверьте количество."
            }
        }
        val cancel=t.button("ОТМЕНА"){click();dialog.dismiss()}
        buttons.addView(confirm,LinearLayout.LayoutParams(0,rowHeight,1f))
        buttons.addView(cancel,LinearLayout.LayoutParams(0,rowHeight,1f).apply{leftMargin=t.dp(4)})
        frame.addView(buttons)
        refresh={
            val max=limit()
            val n=number()
            val valid=n!=null&&n in 1..max
            val quote=price()
            available.text="Цена: "+quote+" КР / "+item.unit+"   ·   Доступно: "+max+" "+item.unit
            val discounted=!buy&&s.sector==sector&&s.dockedStation==station&&s.stationBuys(item)&&!s.stationRegularBuyer(item)
            resaleNotice.visibility=if(discounted)View.VISIBLE else View.GONE
            if(discounted){
                val regular=s.localStationMarket?.sellPrice(item)?:quote
                resaleNotice.text="Вне профиля станции · обратный выкуп по сниженной цене ("+quote+" вместо "+regular+" кр. / "+item.unit+")."
            }
            total.text=if(n!=null&&n>=0)"ИТОГО: "+(quote.toLong()*n)+" КР" else "ИТОГО: —"
            message.text=when{max<=0->"Сделка недоступна";n==null||n<=0->"Введите количество от 1";n>max->"Доступно не более "+max+" "+item.unit;else->""}
            confirm.isEnabled=valid
            minus.isEnabled=(n?:0)>1
            plus.isEnabled=(n?:0)<max
            maximum.isEnabled=max>0
        }
        entry.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){refresh()}
            override fun afterTextChanged(s:Editable?){}
        })
        refresh()
        val sc=ScrollView(t.c).apply{addView(frame);isFillViewport=false}
        dialog.setContentView(sc)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        dialog.window?.setLayout(minOf(t.dp(400),(viewport.width()-t.dp(24)).coerceAtLeast(t.dp(240))),WindowManager.LayoutParams.WRAP_CONTENT)
        frame.requestFocus()
        val updater=object:Runnable{override fun run(){if(dialog.isShowing){refresh();frame.postDelayed(this,500)}}}
        frame.postDelayed(updater,500)
        dialog.setOnDismissListener{frame.removeCallbacks(updater)}
    }
}
