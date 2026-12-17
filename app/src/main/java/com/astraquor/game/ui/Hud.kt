package com.astraquor.game.ui

import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.ViewLook

class Hud(private val t:Theme, private val s:GameState, private val open:(String)->Unit, private val changed:()->Unit, private val lookChanged:(Float,Float,Boolean)->Unit={_,_,_->}) {
    private data class Meter(val value:TextView,val bar:HudMeter)
    private val meters=mutableListOf<Meter>()
    private lateinit var wallet:TextView
    private lateinit var flight:TextView
    private lateinit var combo:TextView
    private lateinit var modeLabel:TextView
    private lateinit var battleControls:LinearLayout
    private lateinit var actions:LinearLayout
    private lateinit var slots:LinearLayout
    private val slotLabels=mutableListOf<TextView>()
    private lateinit var camera:Button
    private lateinit var nav:LinearLayout
    private lateinit var navScroll:ScrollView
    private lateinit var compass:FlightCompass
    private lateinit var viewFrame:FrameLayout
    private lateinit var hudRoot:FrameLayout
    private lateinit var bigStick:FlightStick
    private lateinit var autoTarget:Button
    private val sideTools=mutableListOf<View>()
    private var battleToggle:Button?=null
    private var fire:Button?=null
    private var missileSelect:Button?=null
    private var missileLaunch:Button?=null
    private val missileDots=mutableListOf<View>()
    private var previousMissileStates:List<MissileBay.CellState> = emptyList()
    private var actionStatus:TextView?=null
    private var marks:List<TargetMark> = emptyList()
    private var previousEdges:Set<Int> = emptySet()
    fun updateTargetMarks(value:List<TargetMark>){
        if(!::glass.isInitialized)return
        val liveIds=if(s.battle)s.targeting.targets.filter{it.hp>0}.map{it.id}.toSet() else emptySet()
        marks=if(s.battle)value.filter{it.id in liveIds} else emptyList()
        if(!s.battle)previousEdges=emptySet()
        val origin=IntArray(2);val rootOrigin=IntArray(2)
        glass.getLocationInWindow(origin);hudRoot.getLocationInWindow(rootOrigin)
        val projected=marks.map{m->
            m.copy(x=m.x*hudRoot.width-origin[0]+rootOrigin[0],
                y=m.y*hudRoot.height-origin[1]+rootOrigin[1],
                radiusX=m.radiusX*hudRoot.width,radiusY=m.radiusY*hudRoot.height)
        }
        glass.selectedId=if(s.battle)s.targeting.selected?.id else null
        val next=TargetNavigation.layout(projected,glass.width.toFloat(),glass.height.toFloat(),t.c.resources.displayMetrics.density,if(s.external)t.dp(30).toFloat() else 0f,glass.selectedId,previousEdges)
        previousEdges=next.filter{it.edge}.map{it.id}.toSet()
        if(glass.targetMarks!=next)glass.targetMarks=next
        glass.manualTarget=s.targeting.manualId!=null
    }
    private var lookYaw=0f
    private var lookElevation=ViewLook.CHASE_ELEVATION
    private var cameraPreset=1 // 0 rear, 1 free orbit, 2 close combat
    private var viewMode=-1
    private var cameraX=0f
    private var cameraY=0f
    private lateinit var cameraStick:FlightStick
    private lateinit var angleScale:CameraAngleScale
    private lateinit var cameraStatus:TextView
    private lateinit var cameraPanel:LinearLayout
    private lateinit var resetCamera:Button
    private val cameraModes=mutableListOf<Button>()
    private var previousCameraSelection=-2
    private var previousAutoState:Boolean?=null
    private fun publishLook(){
        lookChanged(lookYaw,lookElevation,cameraPreset==2&&s.external)
        if(::glass.isInitialized)glass.lookYaw=lookYaw
        if(::angleScale.isInitialized)angleScale.angle=lookElevation
        if(::cameraStatus.isInitialized){
            val text="КАМЕРА 360° · "+((lookYaw.toInt()%360+360)%360)+"° / "+lookElevation.toInt()+"°"
            if(cameraStatus.text.toString()!=text)cameraStatus.text=text
        }
    }
    private fun resetLook(){lookYaw=0f;lookElevation=ViewLook.CHASE_ELEVATION;publishLook()}
    private fun refreshCameraModes(){
        val selection=if(s.external)cameraPreset else -1
        if(previousCameraSelection!=selection){
            previousCameraSelection=selection
            cameraModes.forEachIndexed{i,b->b.background=t.buttonSurface(t.orange,i==selection)}
        }
        cameraPanel.visibility=if(s.external)View.VISIBLE else View.GONE
        angleScale.visibility=if(s.external)View.VISIBLE else View.GONE
        cameraStick.visibility=if(s.external)View.VISIBLE else View.INVISIBLE
        resetCamera.isEnabled=true
    }
    private fun selectCamera(preset:Int){
        if(preset==3){s.external=false}
        else{s.external=true;cameraPreset=preset}
        viewMode=if(s.external)1 else 0
        previousEdges=emptySet();resetLook();refreshCameraModes();changed()
    }
    fun releaseCameraControls(){
        cameraX=0f;cameraY=0f
        if(::cameraStick.isInitialized)cameraStick.cancelInput()
        if(::bigStick.isInitialized)bigStick.cancelInput()
    }
    fun advanceCamera(dt:Float){
        if(!s.external||(cameraX==0f&&cameraY==0f))return
        if(cameraPreset==0){cameraPreset=1;refreshCameraModes()}
        lookYaw=ViewLook.orbitStep(lookYaw,cameraX,dt)
        lookElevation=ViewLook.tiltStep(lookElevation,cameraY,dt)
        publishLook()
    }
    private var thrustBar:SeekBar?=null
    private var thrustLabel:TextView?=null
    private var rollBar:SeekBar?=null
    private lateinit var speedBar:ProgressBar
    private lateinit var targetBar:ProgressBar
    private lateinit var targetLabel:TextView
    private val shortScreen get()=t.c.resources.configuration.screenHeightDp<420
    private val compactHeight get()=if(shortScreen)30 else 36
    private val controlHeight get()=if(shortScreen)37 else 44
    private val blue=0xff399cff.toInt()
    private val green=0xff48e4a0.toInt()
    private val orange=0xffff9c36.toInt()
    private val violet=0xffb58cff.toInt()
    private fun glassPanel()=NeonPlate(0xe8141519.toInt(),t.orange,t.dp(7).toFloat(),false)
    private fun hudButton(label:String,glyph:String,color:Int=t.cyan,action:()->Unit)=t.button(label,action).apply{
        textSize=if(shortScreen)10f else 11f
        setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD)
        setPadding(t.dp(2),0,t.dp(2),0)
        background=android.graphics.drawable.StateListDrawable().apply{
            addState(intArrayOf(-android.R.attr.state_enabled),NeonPlate(0xdd15232e.toInt(),0xff405764.toInt(),t.dp(7).toFloat(),false))
            addState(intArrayOf(android.R.attr.state_pressed),NeonPlate(0xff29435a.toInt(),color,t.dp(7).toFloat(),true))
            addState(intArrayOf(),NeonPlate(0xf008192a.toInt(),color,t.dp(7).toFloat(),true))
        }
        if(glyph.isNotEmpty()){
            val icon=HudGlyph(glyph,color,t.dp(16));icon.setBounds(0,0,t.dp(16),t.dp(16))
            setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=t.dp(3)
        }
    }
    private fun combatIcon(button:Button,glyph:String,color:Int=t.white):Button{
        val size=t.dp(if(shortScreen)12 else 16)
        val icon=HudGlyph(glyph,color,size).apply{setBounds(0,0,size,size)}
        button.setCompoundDrawables(null,icon,null,null)
        button.compoundDrawablePadding=0
        button.gravity=Gravity.CENTER
        button.setPadding(t.dp(1),t.dp(2),t.dp(1),t.dp(1))
        button.maxLines=1
        button.textSize=if(shortScreen)9f else 10f
        return button
    }
    private fun sideButton(parent:LinearLayout,label:String,glyph:String,color:Int=t.cyan,action:()->Unit):Button{
        val button=hudButton(label,glyph,color,action)
        parent.addView(button,LinearLayout.LayoutParams(-1,t.dp(compactHeight)).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
        return button
    }
    private var controlsBuilt=false
    private var retreatButton:Button?=null
    private val abilityButtons=mutableListOf<View>()
    private val cardLabels=mutableListOf<TextView>()
    private fun abilityColor(i:Int)=when(i){
        0,1->0xffff7885.toInt()
        2->t.cyan
        3->green
        4->violet
        5->blue
        else->orange
    }
    private lateinit var glass:TacticalGlass
    private lateinit var launch:Button
    private lateinit var clear:Button
    private fun meter(parent:LinearLayout,name:String,color:Int,max:Int,glyph:String){
        val cell=t.column().apply{setPadding(t.dp(5),0,t.dp(5),0)}
        val line=t.row()
        val icon=ImageView(t.c).apply{setImageDrawable(HudGlyph(glyph,color,t.dp(14)));contentDescription=null}
        line.addView(icon,LinearLayout.LayoutParams(t.dp(14),t.dp(14)))
        val label=t.text(name,10f,t.white,true).apply{setPadding(t.dp(3),0,t.dp(2),0);maxLines=1}
        line.addView(label,LinearLayout.LayoutParams(0,-2,1f))
        val value=t.text("",11f,color,true).apply{setPadding(0,0,0,0);maxLines=1}
        line.addView(value)
        cell.addView(line,LinearLayout.LayoutParams(-1,-2))
        val bar=HudMeter(t,color,max)
        cell.addView(bar,LinearLayout.LayoutParams(-1,t.dp(5)).apply{topMargin=t.dp(3)})
        parent.addView(cell,LinearLayout.LayoutParams(0,-2,1f));meters.add(Meter(value,bar))
    }
    fun build():View {
        hudRoot=FrameLayout(t.c)
        val root=t.column().apply { setPadding(t.dp(4),t.dp(4),t.dp(4),t.dp(4)) }
        val top=t.row().apply { background=glassPanel();setPadding(t.dp(2),0,t.dp(2),0) }
        val menu=hudButton("☰",""){}.apply{contentDescription="Выпадающее меню"}
        menu.setOnClickListener{
            val names=listOf("Главное меню","Ангар","Модули","Вооружение","Фракции","Магазин","Задания","Инвентарь","Грузовой трюм","Бортовой ИИ","Карта","Сканер","Настройки")
            val items=names.map{n->NeonPopup.Entry(if(n=="Главное меню")"Командный центр" else n,t.navGlyph(n)){open(n)}}.toMutableList()
            if(!s.battle)items.add(NeonPopup.Entry("Учебная атака","battle"){s.beginBattle();changed()})
            NeonPopup.show(t,menu,"КОМАНДНОЕ МЕНЮ",items,2)
        }
        top.addView(menu,LinearLayout.LayoutParams(t.dp(40),t.dp(compactHeight)))
        meter(top,"Корпус",green,24800,"pulse")
        meter(top,"Броня",t.gold,s.maxArmor,"armor")
        meter(top,"Щит",t.shield,s.maxShield,"shield")
        meter(top,"Энергия",violet,s.maxEnergy,"bolt")
        camera=hudButton("КАМЕРА ▾","eye"){}
        camera.setOnClickListener{
            NeonPopup.show(t,camera,"РЕЖИМ КАМЕРЫ",listOf(
                NeonPopup.Entry("Вид сзади","eye"){selectCamera(0)},
                NeonPopup.Entry("Свободная 360°","radar"){selectCamera(1)},
                NeonPopup.Entry("Боевой вид","battle"){selectCamera(2)},
                NeonPopup.Entry("Мостик","hangar"){selectCamera(3)}
            ),2)
        }
        top.addView(camera,LinearLayout.LayoutParams(t.dp(if(shortScreen)90 else 102),t.dp(compactHeight)))
        root.addView(top)
        val mid=t.row().apply { gravity=Gravity.TOP }
        nav=t.column().apply { background=glassPanel();setPadding(t.dp(2),t.dp(2),t.dp(2),t.dp(2)) }
        listOf("Ангар" to "hangar","Модули" to "gear","Фракции" to "fleet","Магазин" to "cart","Задания" to "tasks").forEach { (name,glyph)->sideButton(nav,name,glyph){open(name)} }
        navScroll=ScrollView(t.c).apply{isFillViewport=false;addView(nav);isVerticalScrollBarEnabled=false}
        mid.addView(navScroll,LinearLayout.LayoutParams(t.dp(if(shortScreen)88 else 100),-1).apply{topMargin=t.dp(5)})
        val center=t.column().apply{gravity=Gravity.CENTER_HORIZONTAL}
        wallet=t.text("",11f,t.gold,true).apply{background=t.panel();gravity=Gravity.CENTER}
        val centerHeader=t.row().apply{gravity=Gravity.CENTER}
        modeLabel=t.text("",11f,t.cyan,true).apply{background=t.panel();gravity=Gravity.CENTER}
        centerHeader.addView(modeLabel,LinearLayout.LayoutParams(-2,-2).apply{rightMargin=t.dp(4)})
        centerHeader.addView(wallet,LinearLayout.LayoutParams(-2,-2))
        center.addView(centerHeader,LinearLayout.LayoutParams(-1,-2))
        compass=FlightCompass(t)
        glass=TacticalGlass(t)
        viewFrame=FrameLayout(t.c)
        viewFrame.addView(glass,FrameLayout.LayoutParams(-1,-1))
        viewFrame.addView(compass,FrameLayout.LayoutParams(-1,t.dp(30),Gravity.TOP))
        angleScale=CameraAngleScale(t)
        viewFrame.addView(angleScale,FrameLayout.LayoutParams(t.dp(if(shortScreen)43 else 52),t.dp(if(shortScreen)105 else 132),Gravity.TOP or Gravity.LEFT).apply{topMargin=t.dp(37)})
        viewFrame.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->placeCompass()}
        center.addView(viewFrame,LinearLayout.LayoutParams(-1,0,1f))
        var downX=0f;var downY=0f;var lastX=0f;var lastY=0f;var moved=false
        glass.setOnTouchListener{v,event->
            when(event.actionMasked){
                android.view.MotionEvent.ACTION_DOWN->{
                    downX=event.x;downY=event.y;lastX=event.x;lastY=event.y;moved=false
                    v.parent.requestDisallowInterceptTouchEvent(true);true
                }
                android.view.MotionEvent.ACTION_MOVE->{
                    if(kotlin.math.abs(event.x-downX)>t.dp(5)||kotlin.math.abs(event.y-downY)>t.dp(5))moved=true
                    if(moved){
                        if(s.external){
                            if(cameraPreset==0){cameraPreset=1;refreshCameraModes()}
                            lookYaw=ViewLook.orbitDrag(lookYaw,event.x-lastX,v.width.toFloat())
                            lookElevation=ViewLook.tiltDrag(lookElevation,event.y-lastY,v.height.toFloat())
                        }else lookYaw=ViewLook.drag(lookYaw,event.x-lastX,v.width.toFloat())
                        publishLook()
                    }
                    lastX=event.x;lastY=event.y;true
                }
                android.view.MotionEvent.ACTION_UP->{
                    if(!moved){
                        val hit=if(s.battle)Targeting.hit(glass.targetMarks,event.x,event.y) else null
                        if(hit!=null&&s.targeting.select(hit)){changed()}
                        else if(!s.external)resetLook() // Preserve the bridge's tap-to-center behavior.
                        v.performClick()
                    }
                    v.parent.requestDisallowInterceptTouchEvent(false);true
                }
                android.view.MotionEvent.ACTION_CANCEL->{
                    v.parent.requestDisallowInterceptTouchEvent(false);true
                }
                else->true
            }
        }
        glass.contentDescription="Обзор: проведите пальцем; в бою коснитесь цели для захвата"
        mid.addView(center,LinearLayout.LayoutParams(0,-1,1f))
        val info=t.column().apply { setPadding(t.dp(2),t.dp(2),t.dp(2),t.dp(2)) }
        val targetPanel=t.column().apply{background=glassPanel();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
        targetPanel.addView(t.text("НАВИГАЦИЯ / ЦЕЛЬ",10f,t.orange,true))
        flight=t.text("",10f,t.white,true); targetPanel.addView(flight)
        speedBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=s.flightProfile.forward.toInt();progressTintList=android.content.res.ColorStateList.valueOf(t.cyan)
        }
        targetPanel.addView(speedBar,LinearLayout.LayoutParams(-1,t.dp(4)))
        targetLabel=t.text("Цель",11f,0xffff777b.toInt(),true)
        targetPanel.addView(targetLabel)
        targetBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=16500;progressTintList=android.content.res.ColorStateList.valueOf(0xffff777b.toInt())
        }
        targetPanel.addView(targetBar,LinearLayout.LayoutParams(-1,t.dp(5)))
        autoTarget=sideButton(targetPanel,"АВТОЦЕЛЬ","radar"){s.targeting.auto();changed()}
        info.addView(targetPanel)
        cameraPanel=t.column().apply{background=glassPanel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        cameraStatus=t.text("КАМЕРА 360°",10f,t.orange,true)
        cameraPanel.addView(cameraStatus)
        val presets=t.row()
        listOf("Сзади","Обзор","Бой").forEachIndexed{i,label->
            val b=t.button(label){selectCamera(i)}.apply{textSize=10f;setPadding(0,0,0,0);maxLines=1}
            cameraModes.add(b);presets.addView(b,LinearLayout.LayoutParams(0,t.dp(27),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        }
        cameraPanel.addView(presets)
        info.addView(cameraPanel,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
        sideTools.add(sideButton(info,"Карта","pin"){open("Карта")})
        sideTools.add(sideButton(info,"Сканер","radar"){open("Сканер")})
        sideTools.add(sideButton(info,"Добыча","mine"){android.widget.Toast.makeText(t.c,"Добывающие дроны ещё не подключены",android.widget.Toast.LENGTH_SHORT).show()})
        val infoScroll=ScrollView(t.c).apply{addView(info);isVerticalScrollBarEnabled=false}
        mid.addView(infoScroll,LinearLayout.LayoutParams(t.dp(if(shortScreen)142 else 170),-1).apply{topMargin=t.dp(5)})
        root.addView(mid,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=t.column().apply { setPadding(t.dp(2),0,t.dp(2),t.dp(2)) }
        combo=t.text("",11f,t.gold,true).apply{setPadding(t.dp(5),0,t.dp(5),0)}; bottom.addView(combo)
        slots=t.row()
        repeat(3){i->
            val label=t.text((i+1).toString()+"  —",11f,t.muted,true).apply{
                gravity=Gravity.CENTER;background=t.panel()
                setOnClickListener{if(i<s.queue.size){s.queue.removeAt(i);changed()}}
            }
            slotLabels.add(label)
            slots.addView(label,LinearLayout.LayoutParams(0,t.dp(36),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        }
        battleControls=t.row()
        battleControls.addView(slots,LinearLayout.LayoutParams(0,-2,3f))
        bottom.addView(battleControls)
        actions=t.column(); bottom.addView(actions)
        root.addView(bottom)
        hudRoot.addView(root,FrameLayout.LayoutParams(-1,-1))
        bigStick=FlightStick(t){x,y->s.motion.yawInput=x;s.motion.pitchInput=y}
        cameraStick=FlightStick(t){x,y->cameraX=x;cameraY=y}.apply{contentDescription="Камера: круговой обзор и угол возвышения"}
        resetCamera=t.button("СБРОС ВИДА"){resetLook()}.apply{textSize=9f;setPadding(0,0,0,0)}
        refresh()
        return hudRoot
    }
    private fun placeCompass(){
        if(!::viewFrame.isInitialized)return
        val lp=compass.layoutParams as FrameLayout.LayoutParams
        // Place navigation scale at the lower window edge in cockpit,
        // retaining the top strip outside. Do not block the touch region.
        compass.visibility=if(s.external)View.VISIBLE else View.GONE
        val top=0
        if(lp.topMargin!=top){lp.topMargin=top;compass.layoutParams=lp}
    }
    private fun rebuildActions(){
        actions.removeAllViews()
        thrustBar=null;thrustLabel=null;rollBar=null;s.motion.releaseSteering()
        abilityButtons.clear()
        cardLabels.clear()
        while(battleControls.childCount>1)battleControls.removeViewAt(1)
        battleToggle=null;fire=null;missileSelect=null;missileLaunch=null;actionStatus=null
        missileDots.clear();previousMissileStates=emptyList()
        run{
            val bottomRow=t.row().apply{gravity=Gravity.BOTTOM}
            val left=t.row().apply{background=glassPanel();gravity=Gravity.CENTER_VERTICAL}
            val row=t.row().apply{gravity=Gravity.BOTTOM}
            fun control(label:String,glyph:String,color:Int,weight:Float,description:String=label,action:()->Unit){
                val button=combatIcon(hudButton(label,"",color,action),glyph.ifEmpty{"stop"}).apply{contentDescription=description}
                row.addView(button,LinearLayout.LayoutParams(0,t.dp(controlHeight),weight).apply{setMargins(t.dp(2),0,t.dp(2),0)})
            }
            val height=t.dp(if(shortScreen)82 else 105)
            val width=t.c.resources.configuration.screenWidthDp
            val stick=t.dp(if(width<760)64 else if(shortScreen)82 else 105)
            left.addView(bigStick,LinearLayout.LayoutParams(stick,stick))
            val movement=t.column().apply{gravity=Gravity.CENTER;setPadding(t.dp(2),0,t.dp(2),0)}
            movement.addView(t.text("ДВИЖЕНИЕ",9f,t.orange,true).apply{gravity=Gravity.CENTER})
            val rollBox=t.column().apply{gravity=Gravity.CENTER}
            rollBox.addView(t.text("◀  КРЕН  ▶",10f,t.cyan,true).apply{gravity=Gravity.CENTER;setPadding(0,0,0,0);includeFontPadding=false;maxLines=1})
            rollBar=SeekBar(t.c).apply{
                max=200;progress=100;contentDescription="Крен влево и вправо"
                progressTintList=android.content.res.ColorStateList.valueOf(blue)
                thumbTintList=android.content.res.ColorStateList.valueOf(t.cyan)
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(bar:SeekBar,p:Int,user:Boolean){if(user)s.motion.rollInput=(p-100)/100f}
                    override fun onStartTrackingTouch(bar:SeekBar){}
                    override fun onStopTrackingTouch(bar:SeekBar){s.motion.rollInput=0f;bar.progress=100}
                })
            }
            rollBox.addView(rollBar!!,LinearLayout.LayoutParams(-1,t.dp(if(shortScreen)20 else 26)))
            val throttleBox=t.column().apply{gravity=Gravity.CENTER}
            thrustLabel=t.text("ТЯГА  0%",10f,t.cyan,true).apply{gravity=Gravity.CENTER;setPadding(0,0,0,0);includeFontPadding=false;maxLines=1}
            throttleBox.addView(thrustLabel)
            thrustBar=SeekBar(t.c).apply{
                max=200;progress=s.motion.thrust+100;contentDescription="Тяга: назад, ноль, вперёд"
                progressTintList=android.content.res.ColorStateList.valueOf(green)
                thumbTintList=android.content.res.ColorStateList.valueOf(t.cyan)
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(bar:SeekBar,p:Int,user:Boolean){
                        if(user){s.motion.thrust=if(kotlin.math.abs(p-100)<=3)0 else p-100;refreshFlight()}
                    }
                    override fun onStartTrackingTouch(bar:SeekBar){}
                    override fun onStopTrackingTouch(bar:SeekBar){bar.progress=s.motion.thrust+100}
                })
            }
            throttleBox.addView(thrustBar!!,LinearLayout.LayoutParams(-1,t.dp(if(shortScreen)20 else 26)))
            movement.addView(throttleBox);movement.addView(rollBox)
            left.addView(movement,LinearLayout.LayoutParams(t.dp(if(width<760)65 else 90),-2))
            bottomRow.addView(left,LinearLayout.LayoutParams(-2,height).apply{rightMargin=t.dp(2)})
            control("СТОП","",orange,.85f){s.stopFlight();thrustBar?.progress=100;rollBar?.progress=100;changed()}
            run{
                battleToggle=combatIcon(hudButton("АВТОБОЙ","",green){s.combat.automatic=!s.combat.automatic;changed()},"play",green)
                row.addView(battleToggle,LinearLayout.LayoutParams(0,t.dp(controlHeight),1.05f))
                fire=combatIcon(hudButton("ОГОНЬ","",0xffff7885.toInt()){s.combat.action(s,0);changed()},"crosshair")
                row.addView(fire,LinearLayout.LayoutParams(0,t.dp(controlHeight),.82f))
                missileSelect=combatIcon(hudButton("ТИП ▾","",t.cyan){},"rocket")
                missileSelect!!.setOnClickListener{
                    val items=MissileType.values().map{type->NeonPopup.Entry((if(type==s.selectedMissile)"● " else "")+type.label+" · "+s.missileTotal(type),"battle",s.missileTotal(type)>0){s.selectMissile(type);changed()}}.toMutableList()
                    items.add(NeonPopup.Entry(if(s.missileSalvo)"Залп до 4" else "Одиночный","gear"){s.missileSalvo=!s.missileSalvo;changed()})
                    items.add(NeonPopup.Entry(if(s.autoMissiles)"Автозапуск: ВКЛ" else "Автозапуск: ВЫКЛ","gear"){s.autoMissiles=!s.autoMissiles;changed()})
                    NeonPopup.show(t,missileSelect!!,"БОЕКОМПЛЕКТ",items,2)
                }
                row.addView(missileSelect,LinearLayout.LayoutParams(0,t.dp(controlHeight),.86f))
                missileLaunch=combatIcon(hudButton("ПУСК","",orange){s.combat.action(s,1);changed()},"salvo")
                val launchBox=t.column().apply{gravity=Gravity.CENTER}
                val dots=t.row().apply{gravity=Gravity.CENTER}
                for(i in 0..7){
                    val dot=View(t.c)
                    dots.addView(dot,LinearLayout.LayoutParams(0,t.dp(5),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
                    missileDots.add(dot)
                }
                launchBox.addView(dots,LinearLayout.LayoutParams(-1,t.dp(7)))
                launchBox.addView(missileLaunch,LinearLayout.LayoutParams(-1,t.dp(controlHeight)))
                row.addView(launchBox,LinearLayout.LayoutParams(0,t.dp(controlHeight+7),.91f))
                val abilities=combatIcon(hudButton("СИСТЕМЫ","",t.cyan){},"gear")
                abilities.setOnClickListener{
                    val items=EnergyPriority.values().map{priority->NeonPopup.Entry((if(s.energyPriority==priority)"● " else "")+priority.label,"bolt"){s.energyPriority=priority;changed()}}.toMutableList()
                    listOf(3,4,5).forEach{i->items.add(NeonPopup.Entry(Catalog.abilities[i],"gear"){s.combat.action(s,i);changed()})}
                    NeonPopup.show(t,abilities,"СИСТЕМЫ · ПРИОРИТЕТ ЭНЕРГИИ",items,2)
                }
                row.addView(abilities,LinearLayout.LayoutParams(0,t.dp(controlHeight),.84f))
                retreatButton=combatIcon(hudButton("ОТХОД","",orange){if(s.battle){s.retreat();changed()}},"return")
                row.addView(retreatButton,LinearLayout.LayoutParams(0,t.dp(controlHeight),.8f))
            }
            val combat=t.column().apply{background=NeonPlate(0xf00a131e.toInt(),orange,t.dp(8).toFloat(),true);setPadding(t.dp(2),t.dp(3),t.dp(2),t.dp(3))}
            combat.addView(row,LinearLayout.LayoutParams(-1,-2))
            bottomRow.addView(combat,LinearLayout.LayoutParams(0,-2,1f).apply{bottomMargin=t.dp(1)})
            val right=t.row().apply{background=glassPanel();gravity=Gravity.CENTER_VERTICAL}
            val camControls=t.column().apply{gravity=Gravity.CENTER;setPadding(t.dp(2),0,t.dp(2),0)}
            camControls.addView(t.text("ОБЗОР 360°",9f,t.orange,true).apply{gravity=Gravity.CENTER})
            camControls.addView(resetCamera,LinearLayout.LayoutParams(-1,t.dp(28)))
            right.addView(camControls,LinearLayout.LayoutParams(t.dp(if(width<760)62 else 84),-2))
            right.addView(cameraStick,LinearLayout.LayoutParams(stick,stick))
            bottomRow.addView(right,LinearLayout.LayoutParams(-2,height).apply{leftMargin=t.dp(2)})
            actions.addView(bottomRow)
        }
        controlsBuilt=true
    }
    private fun refreshMissileDots(){
        if(missileDots.size!=8)return
        val states=s.combat.missiles.states(s)
        if(states==previousMissileStates)return
        previousMissileStates=states
        states.forEachIndexed{i,state->
            val color=when(state){
                MissileBay.CellState.READY->0xff4de7aa.toInt()
                MissileBay.CellState.RELOADING->0xffffce57.toInt()
                MissileBay.CellState.EMPTY->0xffff626e.toInt()
            }
            missileDots[i].background=android.graphics.drawable.GradientDrawable().apply{
                shape=android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius=t.dp(3).toFloat();setColor(color)
            }
            missileDots[i].contentDescription="Шахта "+(i+1)+": "+when(state){
                MissileBay.CellState.READY->"заряжена"
                MissileBay.CellState.RELOADING->"перезарядка"
                MissileBay.CellState.EMPTY->"пуста"
            }
        }
    }
    fun refreshFlight(){
        refreshMissileDots()
        val q=s.pose
        val value=s.sector+"\nСкорость "+s.speed+" м/с · курс "+s.heading+"°\nТангаж "+q.pitch+"° · крен "+q.roll+"°\nX "+q.x.toLong()+" · Y "+q.y.toLong()+"\nZ "+q.z.toLong()+" м"
        if(flight.text.toString()!=value)flight.text=value
        speedBar.max=s.flightProfile.forward.toInt()
        speedBar.progress=kotlin.math.abs(s.speed)
        if(compass.heading!=s.heading)compass.heading=s.heading
        val thrust=s.motion.thrust
        val label="ТЯГА "+(if(thrust>0)"+" else "")+thrust+"%"
        if(thrustLabel?.text?.toString()!=label)thrustLabel?.text=label
    }
    fun refresh(){
        meters[1].bar.maximum=s.maxArmor
        meters[2].bar.maximum=s.maxShield
        meters[3].bar.maximum=s.maxEnergy
        val values=listOf("Корпус" to s.hp,"Броня" to s.armor,"Щит" to s.shield,"Энергия" to s.energy)
        values.forEachIndexed{i,(name,v)->if(meters[i].value.text.toString()!=v.toString())meters[i].value.text=v.toString();meters[i].bar.value=v;meters[i].bar.contentDescription="$name: $v"}
        meters[2].bar.contentDescription="Щит: "+s.shield+" / "+s.maxShield+", "+(if(s.recovery.shieldDelayRemaining>0f)"ожидание "+kotlin.math.ceil(s.recovery.shieldDelayRemaining).toInt()+" с" else if(s.shield<s.maxShield)"восстановление" else "полный заряд")
        wallet.text="КР "+s.credits+"  •  Трюм "+CargoHold.massText(s.cargoHold.massKg)
        // Identical viewport geometry in free flight and combat.
        navScroll.visibility=View.GONE
        sideTools.forEach{it.visibility=View.GONE}
        refreshFlight()
        val nextMode=if(s.external)1 else 0
        if(viewMode!=nextMode){viewMode=nextMode;previousEdges=emptySet();resetLook();releaseCameraControls()}
        glass.battle=s.battle
        glass.cockpit=!s.external
        placeCompass()
        val target=if(s.battle)s.targeting.selected else null
        val waypoint=if(!s.battle)s.navigationContact else null
        val bearing=if(waypoint!=null)s.navigationBearing() else null
        val targetText=if(waypoint!=null&&bearing!=null){
            val turn=if(kotlin.math.abs(bearing.yaw)<3f)"↑" else if(bearing.yaw>0f)"→" else "←"
            val vertical=if(bearing.pitch>3f)" ↑" else if(bearing.pitch < -3f)" ↓" else ""
            waypoint.name+"\n"+turn+" "+kotlin.math.abs(bearing.yaw).toInt()+"°"+vertical+" "+kotlin.math.abs(bearing.pitch).toInt()+"°\n"+bearing.distance.toInt()+" м"+(if(waypoint.depleted)" · ИСТОЩЁН" else if(waypoint.readyForDrones(s.pose))" · ЗОНА ДОБЫЧИ" else "")
        }else if(target==null)"Цель: —\nНет контактов\n—" else target.name+"\n"+(if(s.targeting.manualId!=null)"РУЧНОЙ" else "АВТО")+" • "+target.hp+"\n"+(s.targeting.distance(target).toInt())+" м"
        val navText=if(!s.battle&&s.approachWarning!=null)targetText+"\n"+s.approachWarning else targetText
        if(targetLabel.text.toString()!=navText)targetLabel.text=navText
        targetLabel.setTextColor(if(s.battle)0xffff777b.toInt() else if(s.approachWarning!=null)t.gold else t.orange)
        targetLabel.visibility=View.VISIBLE
        targetBar.visibility=if(s.battle&&target!=null)View.VISIBLE else View.GONE
        targetBar.max=target?.maxHp?:16500;targetBar.progress=target?.hp?:0
        autoTarget.visibility=if(s.battle)View.VISIBLE else View.GONE
        autoTarget.isEnabled=s.battle&&s.targeting.manualId!=null
        bigStick.visibility=View.VISIBLE
        if(!s.battle)updateTargetMarks(emptyList())
        else glass.selectedId=target?.id
        camera.text=if(s.external)"КАМЕРА ▾" else "МОСТИК ▾"
        camera.isEnabled=true
        modeLabel.text=if(s.battle)"КОНТАКТ" else "СВОБОДНЫЙ ПОЛЁТ"
        modeLabel.setTextColor(if(s.battle)0xfff97b85.toInt() else t.cyan)
        combo.text=if(s.battle) "КОМБО "+s.queue.size+"/3   •   Нажмите слот, чтобы убрать действие" else "НАВИГАЦИЯ  /  "+if(s.external)"Внешняя камера" else "Командный мостик"
        combo.visibility=View.GONE
        battleControls.visibility=View.GONE
        slotLabels.forEachIndexed{i,label->
            val ability=s.queue.getOrNull(i)
            label.text=(i+1).toString()+"  "+(ability?.let{Catalog.abilities[it]}?:"—")
            label.setTextColor(if(ability==null)t.muted else abilityColor(ability))
            label.background=if(ability==null)t.panel() else t.activePanel(0xff102637.toInt(),abilityColor(ability))
            label.contentDescription=if(ability==null)"Пустой слот "+(i+1) else "Удалить "+Catalog.abilities[ability]
        }
        if(!controlsBuilt){rebuildActions();refreshFlight()}
        refreshCameraModes()
        thrustBar?.progress=s.motion.thrust+100
        if(s.motion.rollInput==0f)rollBar?.progress=100
        run{
            retreatButton?.isEnabled=s.battle
            battleToggle?.text=if(s.combat.automatic)"АВТО ✓" else "АВТО"
            if(previousAutoState!=s.combat.automatic){
                previousAutoState=s.combat.automatic
                battleToggle?.background=t.buttonSurface(if(s.combat.automatic)green else t.orange,s.combat.automatic)
                battleToggle?.setTextColor(if(s.combat.automatic)green else t.white)
            }
            val aligned=target?.let{s.combat.turrets.alignedFor(it.id)}==true
            fire?.text=if(!s.battle||aligned)"ОГОНЬ" else "НАВОД."
            fire?.isEnabled=s.battle&&aligned&&s.combat.canFire(s)
            missileLaunch?.isEnabled=s.battle&&s.combat.missileBlockReason(s)==null
            val ammo=s.missileTotal(s.selectedMissile)
            missileSelect?.text=s.selectedMissile.label.take(5).uppercase()+" ▾"
            missileSelect?.contentDescription="Тип ракеты: "+s.selectedMissile.label+", запас "+ammo
            missileLaunch?.text=(if(s.missileSalvo)"ЗАЛП " else "ПУСК ")+ammo
            missileLaunch?.contentDescription="Пуск ракет: "+ammo
            refreshMissileDots()
        }
    }
}
