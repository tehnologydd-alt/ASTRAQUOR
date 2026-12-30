package com.astraquor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import kotlin.math.abs

/** Main-thread audio controller. Missing assets never interrupt gameplay. */
class AudioManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("astraquor.audio", Context.MODE_PRIVATE)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attributes).build()
    private val sounds = mutableMapOf<String, Int>()
    private val ready = mutableSetOf<Int>()
    private val pending = mutableMapOf<Int, () -> Unit>()
    private val failedAt=mutableMapOf<String,Long>()
    private var lastAudioError=""
    private fun reportFailure(path:String,error:String){
        val now=SystemClock.elapsedRealtime()
        if(now-(failedAt[path]?:-10000L)<5000L)return
        failedAt[path]=now
        lastAudioError=path.substringAfterLast('/')+": "+error.take(120)
        android.util.Log.w("ASTRAQUOR-Audio",lastAudioError)
    }
    private fun canRetry(path:String)=SystemClock.elapsedRealtime()-(failedAt[path]?:-10000L)>=5000L
    fun savedEnabled(fallback:Boolean)=prefs.getBoolean("sound.enabled",fallback)
    private val transient = mutableSetOf<MediaPlayer>()
    private fun stopTransient(){transient.toList().forEach{it.release()};transient.clear()}
    private val lastPlayed = mutableMapOf<String, Long>()
    private val tracks = listOf("audio/music/infinite_space.ogg")
    private var music: MediaPlayer? = null
    private var track = 0
    private var battleMusic = false
    private val musicPath get()=if(battleMusic) "audio/music/battle.ogg" else tracks[0]
    fun updateBattleMusic(battle:Boolean){
        if(battleMusic==battle)return
        battleMusic=battle
        handler.removeCallbacks(nextTrack)
        music?.release();music=null
        startMusic()
    }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val nextTrack = Runnable { startMusic() }
    private val energyLoops = mutableMapOf<String, MediaPlayer>()
    private fun energyLoop(path: String, gain: Float, key:String=path) {
        if (gain <= 0f) { energyLoops.remove(key)?.release(); return }
        val existing = energyLoops[key]
        if (existing != null) {
            try{existing.setVolume(gain,gain);if(!existing.isPlaying)existing.start();return}
            catch(e:Exception){energyLoops.remove(key)?.release();reportFailure(path,e.message?:e.javaClass.simpleName)}
        }
        if(!canRetry(path))return
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attributes)
            context.assets.openFd(path).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            player.isLooping = true
            player.prepare()
            player.setVolume(gain, gain)
            player.start()
            energyLoops[key] = player
        } catch (e: Exception) { player.release();reportFailure(path,e.message?:e.javaClass.simpleName) }
    }
    private var stationPlayer: MediaPlayer? = null
    private var stationNext: MediaPlayer? = null
    private var stationGain = 0f
    private var stationTick = 0L
    private fun stationSource(): MediaPlayer? {
        val p = MediaPlayer()
        return try {
            p.setAudioAttributes(attributes)
            context.assets.openFd("audio/engines/m7_thrust_loop.ogg").use { p.setDataSource(it.fileDescriptor,it.startOffset,it.length) }
            p.prepare()
            p.setVolume(0f,0f)
            p
        } catch (_: Exception) { p.release(); null }
    }
    private fun stopStationMotion() {
        stationPlayer?.release(); stationNext?.release()
        stationPlayer=null; stationNext=null; stationGain=0f; stationTick=0L
    }
    fun updateStationMotion(moving:Boolean,cockpit:Boolean){
        if(!active||!enabled||released){stopStationMotion();return}
        val target=if(moving&&!effectMuted("dock")) volume("environment")*effectVolume("dock")*(if(cockpit)0.65f else 1f) else 0f
        val now=SystemClock.elapsedRealtime()
        val dt=if(stationTick==0L) 0.016f else ((now-stationTick)/1000f).coerceIn(0f,0.1f)
        stationTick=now
        stationGain+=(target-stationGain)*(dt/0.25f).coerceIn(0f,1f)
        if(target==0f&&stationGain<0.005f){stopStationMotion();return}
        try {
            val p=stationPlayer ?: (stationSource()?.also { stationPlayer=it;it.start() } ?: return)
            val overlap=(p.duration/4).coerceIn(1,350)
            val remaining=p.duration-p.currentPosition
            if(remaining<=overlap&&stationNext==null&&target>0f){
                stationNext=stationSource()?.also{it.start()}
            }
            val next=stationNext
            if(next!=null){
                val mix=(1f-remaining.toFloat()/overlap).coerceIn(0f,1f)
                p.setVolume(stationGain*(1f-mix),stationGain*(1f-mix))
                next.setVolume(stationGain*mix,stationGain*mix)
                if(!p.isPlaying||remaining<=10){p.release();stationPlayer=next;stationNext=null;next.setVolume(stationGain,stationGain)}
            }else{
                p.setVolume(stationGain,stationGain)
                if(!p.isPlaying){p.seekTo(0);p.start()}
            }
        }catch(_:Exception){stopStationMotion()}
    }
    fun updateStationAmbience(open:Boolean){
        val path="audio/operations/station_ambience_loop.ogg"
        energyLoop(path,if(open&&active&&enabled&&!released)pathVolume(path,"environment") else 0f)
    }
    fun updateAnomalyAmbience(blackHole:Boolean,wormhole:Boolean,relic:Boolean){
        listOf("audio/anomalies/black_hole_near.ogg" to blackHole,"audio/anomalies/wormhole_ambient.ogg" to wormhole,"audio/anomalies/relic_idle.ogg" to relic).forEach{(path,on)->energyLoop(path,if(on&&active&&enabled&&!released)(pathVolume(path,"anomalies")*(if(path=="audio/anomalies/black_hole_near.ogg") 2f else 1f)).coerceIn(0f,1f) else 0f)}
    }
    fun updateIonAmbience(inside:Boolean){
        val path="audio/anomalies/ion_storm_ambient.ogg"
        energyLoop(path,if(inside&&active&&enabled&&!released)pathVolume(path,"anomalies") else 0f)
    }
    fun updateDroneAudio(mining:Boolean,repair:Boolean,scout:Boolean,drilling:Boolean=false,welding:Boolean=false){
        val paths=listOf("audio/operations/mining_drone_loop.ogg" to mining,"audio/operations/mining_drone_loop_layer.ogg" to drilling,"audio/operations/scout_drone_loop.ogg" to scout,"audio/operations/repair_weld_loop.ogg" to welding)
        paths.forEach{(path,on)->
            val gain=if(path=="audio/operations/mining_drone_loop_layer.ogg"||path=="audio/operations/repair_weld_loop.ogg")1f else 0.35f
            energyLoop(path,if(on&&active&&enabled&&!released)(pathVolume(path,"drones")*gain).coerceIn(0f,1f) else 0f)
        }
        // Repair craft use the same flight sample as miners, but a separate mixer channel.
        energyLoop("audio/operations/mining_drone_loop.ogg",if(repair&&active&&enabled&&!released&&!effectMuted("repair"))volume("drones")*effectVolume("repair")*.35f else 0f,"repair-flight")
    }
    fun updateFighterAudio(distances:List<Float>){
        // One continuous mixed flight channel, weighted by all airborne craft.
        val gain=if(active&&enabled&&!released&&!effectMuted("fighter")){
            val power=distances.sumOf{val v=com.astraquor.game.model.fighterEngineGain(it);(v*v).toDouble()}
            (kotlin.math.sqrt(power).toFloat()*.52f).coerceAtMost(1f)*volume("drones")*effectVolume("fighter")
        }else 0f
        energyLoop("audio/operations/fighter_launch.ogg",gain,"fighter-flight")
    }
    fun stopEnergy() {
        stopStationMotion()
        energyLoops.values.forEach { it.release() }
        energyLoops.clear()
    }
    fun updateEnergy(load: Float, shield: Float, cockpit: Boolean, alive: Boolean, stationary: Boolean = false) {
        if (!active || released || !enabled || !alive) { stopEnergy(); return }
        val view = if (cockpit) 1f else 0.35f
        energyLoop("audio/engines/reactor_loop.ogg", pathVolume("audio/engines/reactor_loop.ogg","engines") * view * (0.08f + 0.20f * load.coerceIn(0f, 1f)))
        energyLoop("audio/combat/shield_field_loop.ogg", pathVolume("audio/combat/shield_field_loop.ogg","energy") * (if(stationary) (if(cockpit) 0.85f else 0.75f) else view * 0.12f) * shield.coerceIn(0f, 1f))
    }
    private var engineStream = 0
    private var enginePath = ""
    fun stopEngine() {
        if (engineStream != 0) pool.stop(engineStream)
        engineStream = 0
        enginePath = ""
        energyLoops.remove("engine-fallback")?.release()
    }
    fun updateEngine(thrust: Int, speed: Int, cockpit: Boolean) {
        if (!active || released || !enabled) return
        val power = (kotlin.math.abs(thrust) / 100f).coerceIn(0f, 1f)
        val path = if(power>0.05f) "audio/engines/m7_thrust_loop.ogg" else "audio/engines/m7_idle_loop.ogg"
        if (enginePath != path) { stopEngine(); enginePath = path }
        val id = sounds[path] ?: try {
            context.assets.openFd(path).use { pool.load(it, 1) }.also { sounds[path] = it }
        } catch (e: Exception) { reportFailure(path,e.message?:e.javaClass.simpleName);sounds[path] = 0; 0 }
        val gain = pathVolume(path,"engines") * (0.18f + 0.62f * power) * if (cockpit) 0.65f else 1f
        if(id==0){energyLoop(path,gain,"engine-fallback");return}
        if (id !in ready) return
        val rate = (0.85f + power * 0.45f + kotlin.math.abs(speed).coerceAtMost(1000) / 10000f).coerceIn(0.5f, 2f)
        if (engineStream == 0) {
            engineStream = pool.play(id, gain, gain, 10, -1, rate)
            if(engineStream==0)energyLoop(path,gain,"engine-fallback")
            else energyLoops.remove("engine-fallback")?.release()
        }
        else { pool.setVolume(engineStream, gain, gain); pool.setRate(engineStream, rate) }
    }
    private var active = false
    private var released = false
    init { pool.setOnLoadCompleteListener { _, id, status ->
        if(status==0)ready.add(id)
        else {
            sounds.entries.firstOrNull{it.value==id}?.let{entry->
                reportFailure(entry.key,"SoundPool: "+status);entry.setValue(0)
            }
        }
        pending.remove(id)?.invoke()
    } }
    data class Effect(val id:String,val category:String,val title:String,val paths:List<String>)
    val categoryLabels = linkedMapOf("weapons" to "Вооружение", "combat" to "Боевые эффекты", "engines" to "Двигатели", "hyperspace" to "Гиперпространство", "energy" to "Энергосистемы", "drones" to "Дроны и авиация", "environment" to "Станции и логистика", "anomalies" to "Аномалии", "interface" to "Интерфейс и кабина", "alerts" to "Предупреждения", "music" to "Музыка")
    val categories = categoryLabels.keys.toList()
    val effects = listOf(
        Effect("laser", "weapons", "Лазерные пушки", listOf("audio/weapons/laser_s.ogg", "audio/weapons/laser_m.ogg", "audio/weapons/laser_l.ogg")),
        Effect("plasma", "weapons", "Плазменные пушки", listOf("audio/weapons/plasma_s.ogg", "audio/weapons/plasma_m.ogg", "audio/weapons/plasma_l.ogg")),
        Effect("pulse", "weapons", "Импульсные пушки", listOf("audio/weapons/pulse_s.ogg", "audio/weapons/pulse_m.ogg", "audio/weapons/pulse_l.ogg")),
        Effect("kinetic", "weapons", "Кинетические пушки", listOf("audio/weapons/kinetic_s.ogg", "audio/weapons/kinetic_m.ogg", "audio/weapons/kinetic_l.ogg")),
        Effect("missile", "weapons", "Запуск ракет", listOf("audio/combat/missile_light.ogg", "audio/combat/missile_heavy.ogg")),
        Effect("salvo", "weapons", "Ракетный залп", listOf("audio/combat/missile_salvo.ogg")),
        Effect("shield_light", "combat", "Лёгкое попадание в щит", listOf("audio/combat/shield_hit_light.ogg")),
        Effect("shield_heavy", "combat", "Тяжёлое попадание в щит", listOf("audio/combat/shield_hit_heavy.ogg")),
        Effect("shield_break", "combat", "Разрушение щита", listOf("audio/combat/shield_break.ogg")),
        Effect("hull", "combat", "Попадание в корпус", listOf("audio/combat/hull_hit_light.ogg", "audio/combat/hull_hit_heavy.ogg")),
        Effect("collision", "combat", "Столкновение", listOf("audio/combat/collision.ogg")),
        Effect("explosion_s", "combat", "Малый взрыв", listOf("audio/combat/explosion_small.ogg")),
        Effect("explosion_m", "combat", "Средний взрыв", listOf("audio/combat/explosion_medium.ogg")),
        Effect("explosion_l", "combat", "Взрыв крупного корабля", listOf("audio/combat/explosion_large.ogg", "audio/combat/explosion_xl.ogg")),
        Effect("m7", "engines", "Главный корабль M7", listOf("audio/engines/m7_idle_loop.ogg", "audio/engines/m7_thrust_loop.ogg")),
        Effect("npc", "engines", "Двигатели NPC", listOf("audio/engines/elior_idle_loop.ogg", "audio/engines/elior_thrust_loop.ogg", "audio/engines/siran_idle_loop.ogg", "audio/engines/siran_thrust_loop.ogg", "audio/engines/targon_idle_loop.ogg", "audio/engines/targon_thrust_loop.ogg", "audio/engines/vektar_idle_loop.ogg", "audio/engines/vektar_thrust_loop.ogg")),
        Effect("acceleration", "engines", "Ускорение", listOf("audio/engines/acceleration.ogg", "audio/engines/engine_start.ogg")),
        Effect("braking", "engines", "Торможение", listOf("audio/engines/braking.ogg", "audio/engines/engine_stop.ogg")),
        Effect("cruise", "engines", "Круиз", listOf("audio/engines/cruise_enter.ogg", "audio/engines/cruise_loop.ogg", "audio/engines/cruise_exit.ogg")),
        Effect("jump", "engines", "Прыжок", listOf("audio/engines/sector_jump.ogg", "audio/engines/wormhole_transit.ogg", "audio/engines/horizon_charge.ogg")),
        Effect("jump_exit", "hyperspace", "Выход из гиперпространства", listOf("audio/engines/hyperspace_exit.ogg")),
        Effect("reactor", "energy", "Реактор", listOf("audio/engines/reactor_loop.ogg")),
        Effect("field", "energy", "Силовое поле", listOf("audio/combat/shield_field_loop.ogg")),
        Effect("mining", "drones", "Добывающие дроны", listOf("audio/operations/mining_drone_loop.ogg")),
        Effect("repair", "drones", "Ремонтные дроны · полёт", listOf("audio/operations/mining_drone_loop.ogg")),
        Effect("scout", "drones", "Разведчики", listOf("audio/operations/scout_drone_loop.ogg")),
        Effect("fighter", "drones", "Палубные истребители", listOf("audio/operations/fighter_launch.ogg", "audio/operations/fighter_launch_alt.ogg", "audio/operations/fighter_landing.ogg")),
        Effect("launch", "drones", "Запуск из ангара", listOf("audio/operations/drone_launch.ogg")),
        Effect("return", "drones", "Возвращение", listOf("audio/operations/drone_return.ogg")),
        Effect("drill", "drones", "Добывающий лазер", listOf("audio/operations/mining_drone_loop_layer.ogg", "audio/operations/rock_fracture.ogg", "audio/operations/ore_collection.ogg")),
        Effect("weld", "drones", "Ремонтный лазер", listOf("audio/operations/repair_weld_loop.ogg")),
        Effect("trade_buy", "environment", "Покупка товара", listOf("audio/operations/phrase_1.ogg")),
        Effect("trade_sell", "environment", "Продажа товара", listOf("audio/operations/phrase_2.ogg")),
        Effect("station", "environment", "Фон станции", listOf("audio/operations/station_ambience_loop.ogg")),
        Effect("dock", "environment", "Подлёт к станции / отлёт от станции", listOf("audio/operations/docking_approach.ogg")),
        Effect("undock", "environment", "Расстыковка", listOf("audio/operations/dock_release.ogg")),
        Effect("hangar", "environment", "Стыковка", listOf("audio/operations/hangar_open.ogg", "audio/operations/hangar_close.ogg", "audio/operations/dock_clamp.ogg")),
        Effect("cargo", "environment", "Грузы", listOf("audio/operations/cargo_transfer.ogg")),
        Effect("blackhole", "anomalies", "Чёрные дыры", listOf("audio/anomalies/black_hole_distant.ogg", "audio/anomalies/black_hole_near.ogg", "audio/anomalies/gravity_distortion.ogg", "audio/anomalies/deep_space_ambience.ogg")),
        Effect("wormhole", "anomalies", "Червоточины", listOf("audio/anomalies/wormhole_activation.ogg", "audio/anomalies/wormhole_ambient.ogg", "audio/anomalies/wormhole_exit.ogg")),
        Effect("ion", "anomalies", "Ионные облака", listOf("audio/anomalies/ion_discharge.ogg", "audio/anomalies/ion_shield_interference.ogg", "audio/anomalies/ion_storm_ambient.ogg")),
        Effect("crystal", "anomalies", "Получение кристалла", listOf("audio/anomalies/crystal_recovered.ogg")),
        Effect("relic", "anomalies", "Артефакты", listOf("audio/anomalies/relic_defense_charge.ogg", "audio/anomalies/relic_defense_pulse.ogg", "audio/anomalies/relic_idle.ogg", "audio/anomalies/relic_scan.ogg")),
        Effect("menu", "interface", "Кнопки и меню", listOf("audio/interface/ui_click.ogg", "audio/interface/menu_close.ogg", "audio/interface/ui_confirm.ogg", "audio/interface/ui_cancel.ogg", "audio/interface/ui_error.ogg")),
        Effect("radar", "interface", "Радар", listOf("audio/interface/radar_ping.ogg")),
        Effect("enemy_radar", "interface", "Обнаружение противников", listOf("audio/interface/enemy_radar.ogg")),
        Effect("scanner", "interface", "Сканер", listOf("audio/interface/scanner_active.ogg", "audio/interface/scanner_complete.ogg")),
        Effect("target", "interface", "Выбор цели", listOf("audio/interface/target_acquired.ogg")),
        Effect("hull_alert", "alerts", "Повреждение корпуса", listOf("audio/interface/hull_critical.ogg")),
        Effect("shield_alert", "alerts", "Низкий заряд щита", listOf("audio/interface/shield_low.ogg")),
        Effect("energy_alert", "alerts", "Недостаток энергии", listOf("audio/interface/energy_low.ogg")),
        Effect("attack_alert", "alerts", "Ракетная атака", listOf("audio/interface/missile_warning.ogg", "audio/interface/incoming_attack.ogg")),
        Effect("notification", "alerts", "Опасные уведомления", listOf("audio/interface/notification.ogg")),
        Effect("ordinary_notice", "alerts", "Обычные уведомления", listOf("audio/interface/menu_open.ogg")),
        Effect("music", "music", "Музыка космоса", listOf("audio/music/infinite_space.ogg")),
        Effect("battle_music", "music", "Боевая музыка", listOf("audio/music/battle.ogg"))
    )
    private val byPath = effects.flatMap { e -> e.paths.map { it to e } }.distinctBy{it.first}.toMap()
    private val defaultEffects=mapOf("laser" to .59f,"plasma" to .59f,"pulse" to .59f,"kinetic" to .59f,"shield_light" to .08f,"shield_heavy" to .08f,"shield_break" to .08f,"hull" to .08f,"collision" to .37f,"explosion_s" to .08f,"explosion_m" to .13f,"explosion_l" to .21f,"reactor" to .42f,"mining" to .27f,"repair" to .27f,"scout" to .76f,"fighter" to .75f,"weld" to .8f,"dock" to .24f,"cargo" to .29f,"blackhole" to .34f,"wormhole" to .31f,"ion" to .25f,"relic" to .14f,"scanner" to .2f,"notification" to .24f)
    private val defaultMuted=setOf("launch","return","target","cockpit")
    private val defaultLinked=setOf("laser","plasma","pulse","kinetic","shield_light","shield_heavy","shield_break","hull","m7","npc","acceleration","braking","cruise","jump")
    fun effectVolume(id:String)=prefs.getFloat("effect."+id,defaultEffects[id]?:1f).coerceIn(0f,1f)
    fun effectLinked(id:String)=prefs.getBoolean("effect.link."+id,id in defaultLinked)
    fun setEffectLinked(id:String,value:Boolean){prefs.edit().putBoolean("effect.link."+id,value).apply()}
    fun effectMuted(id:String)=prefs.getBoolean("effect.mute."+id,id in defaultMuted)
    fun setEffectMuted(id:String,value:Boolean){prefs.edit().putBoolean("effect.mute."+id,value).apply();refreshMusicVolume()}
    fun setEffectVolume(id:String,value:Float){
        val effect=effects.firstOrNull{it.id==id}?:return
        val edit=prefs.edit().putFloat("effect."+id,value.coerceIn(0f,1f))
        if(effectLinked(id))effects.filter{it.category==effect.category&&effectLinked(it.id)}.forEach{edit.putFloat("effect."+it.id,value.coerceIn(0f,1f))}
        edit.apply()
        refreshMusicVolume()
    }
    private var hyperspaceDuckUntil=0L
    private fun musicGain(path:String)=pathVolume(path,"music")*
        (if(SystemClock.elapsedRealtime()<hyperspaceDuckUntil).35f else 1f)
    private fun refreshMusicVolume(){
        val gain=musicGain(musicPath)
        music?.setVolume(gain,gain)
    }
    fun playHyperspaceExit(){
        val path="audio/engines/hyperspace_exit.ogg"
        val gain=pathVolume(path,"hyperspace")
        if(gain<=0f||!active||released||!enabled)return
        if(playMedia(path,gain,0L)){
            hyperspaceDuckUntil=SystemClock.elapsedRealtime()+3400L
            refreshMusicVolume()
            handler.postDelayed({refreshMusicVolume()},3450L)
        }
    }
    private fun pathVolume(path:String,category:String):Float {
        val e=byPath[path]?:return volume(category)
        return if(effectMuted(e.id))0f else volume(e.category)*effectVolume(e.id)
    }
    fun exportProfile():String {
        val root=org.json.JSONObject().put("master",masterVolume())
        val cats=org.json.JSONObject()
        categories.forEach{cats.put(it,categoryVolume(it))}
        val fx=org.json.JSONObject()
        effects.forEach{fx.put(it.id,org.json.JSONObject().put("volume",effectVolume(it.id)).put("muted",effectMuted(it.id)).put("linked",effectLinked(it.id)))}
        return root.put("categories",cats).put("effects",fx).toString(2)
    }
    private var previewPlayer:MediaPlayer?=null
    private var previewPath=""
    private val stopPreviewTask=Runnable{stopPreview()}
    fun stopPreview(){
        handler.removeCallbacks(stopPreviewTask)
        previewPlayer?.release();previewPlayer=null;previewPath=""
        refreshMusicVolume()
    }
    fun preview(path:String,effectId:String?=null){
        if(!active||released||!enabled)return
        val effect=effects.firstOrNull{it.id==effectId}
        val gain=if(effect!=null){if(effectMuted(effect.id))0f else volume(effect.category)*effectVolume(effect.id)}else pathVolume(path,byPath[path]?.category?:"interface")
        if(previewPath==path&&previewPlayer?.isPlaying==true){
            previewPlayer?.setVolume(gain,gain)
        }else{
            stopPreview()
            val player=MediaPlayer()
            try{
                player.setAudioAttributes(attributes)
                context.assets.openFd(path).use{player.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
                player.isLooping=path.contains("_loop")||path.contains("ambient")
                player.prepare()
                player.setVolume(gain,gain)
                player.setOnCompletionListener{if(previewPlayer===it)stopPreview()}
                previewPlayer=player;previewPath=path
                music?.setVolume(0.08f*volume("music"),0.08f*volume("music"))
                player.start()
            }catch(_:Exception){player.release();previewPlayer=null;previewPath=""}
        }
        handler.removeCallbacks(stopPreviewTask);handler.postDelayed(stopPreviewTask,5000L)
    }
    fun masterVolume(): Float = prefs.getFloat("master", 1f).coerceIn(0f, 1f)
    fun categoryVolume(category: String): Float =
        prefs.getFloat(category, when(category){"music"->.04f;"engines"->.11f;"hyperspace"->.92f;"energy","anomalies"->1f;else->.75f}).coerceIn(0f, 1f)
    private var enabled = true
    fun setEnabled(value: Boolean) {
        if(!prefs.contains("sound.enabled")||savedEnabled(!value)!=value)prefs.edit().putBoolean("sound.enabled",value).apply()
        if(enabled==value)return
        enabled = value
        if(!value){
            handler.removeCallbacks(nextTrack)
            stopTransient();pending.clear();stopPreview();stopEnergy();stopEngine();pool.autoPause()
            music?.release();music=null
        }else if(active&&!released){
            pool.autoResume();startMusic()
        }
    }
    /** Explicit user action; leaves every category and individual effect intact. */
    fun restartAndTest():String{
        setEnabled(true)
        if(masterVolume()==0f)setMasterVolume(1f)
        handler.removeCallbacks(nextTrack)
        stopPreview();stopTransient();pending.clear();stopEnergy();stopEngine()
        lastPlayed.clear();failedAt.clear();lastAudioError=""
        sounds.entries.removeAll{it.value==0}
        music?.release();music=null
        if(!released){active=true;pool.autoResume();startMusic()}
        val ok=playMedia("audio/interface/ui_click.ogg",.65f*masterVolume(),0L)
        val device=context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val media=device.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        val max=device.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return "Медиагромкость: "+(media*100/max)+"% · "+if(ok)"Тестовый звук запущен" else "Ошибка: "+lastAudioError
    }
    private fun playMedia(path:String,gain:Float,durationMs:Long):Boolean{
        if(!active||!enabled||released||gain<=0f||(transient.size>=8&&path!="audio/engines/hyperspace_exit.ogg"))return false
        val player=MediaPlayer()
        return try{
            player.setAudioAttributes(attributes)
            context.assets.openFd(path).use{player.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
            player.prepare();player.setVolume(gain,gain)
            transient.add(player)
            player.setOnCompletionListener{if(transient.remove(it))it.release()}
            player.setOnErrorListener{p,what,extra->
                reportFailure(path,"MediaPlayer: "+what+"/"+extra);if(transient.remove(p))p.release();true
            }
            player.start()
            if(durationMs>0L)handler.postDelayed({if(transient.remove(player))player.release()},durationMs)
            true
        }catch(e:Exception){transient.remove(player);player.release();reportFailure(path,e.message?:e.javaClass.simpleName);false}
    }
    fun volume(category: String): Float = if (enabled) masterVolume() * categoryVolume(category) else 0f
    fun isLinked(category: String): Boolean = prefs.getBoolean("linked." + category, false)
    fun setLinked(category: String, linked: Boolean) {
        if (category in categories) prefs.edit().putBoolean("linked." + category, linked).apply()
    }
    fun setMasterVolume(value: Float) {
        prefs.edit().putFloat("master", value.coerceIn(0f, 1f)).apply()
        refreshMusicVolume()
    }
    fun setVolume(category: String, value: Float) {
        if (category !in categories) return
        val v = value.coerceIn(0f, 1f)
        val editor = prefs.edit().putFloat(category, v)
        if (isLinked(category)) categories.filter { isLinked(it) }.forEach { editor.putFloat(it, v) }
        editor.apply()
        refreshMusicVolume()
    }
    fun playNotice(){play("audio/interface/menu_open.ogg","alerts",raw=true,effectOverride="ordinary_notice")}
    fun prepareEffect(path:String){
        if(released||sounds.containsKey(path))return
        try{context.assets.openFd(path).use{pool.load(it,1)}.also{sounds[path]=it}}
        catch(e:Exception){reportFailure(path,e.message?:e.javaClass.simpleName);sounds[path]=0}
    }
    fun play(requestedPath: String, category: String, distance: Float = 0f, pan: Float = 0f, cockpit: Boolean = false, durationMs: Long = 0L, raw:Boolean=false,effectOverride:String?=null) {
        val path = if(!raw&&requestedPath in setOf("audio/interface/menu_open.ogg","audio/interface/menu_close.ogg","audio/interface/ui_click.ogg","audio/interface/ui_confirm.ogg","audio/interface/ui_cancel.ogg")) "audio/interface/ui_click.ogg" else requestedPath
        if (!active || released || !enabled) return
        fun baseGain()=if(effectOverride!=null){if(effectMuted(effectOverride))0f else volume(category)*effectVolume(effectOverride)}else pathVolume(path,category)
        val now = SystemClock.elapsedRealtime()
        val eventKey=effectOverride?:path
        if (now - (lastPlayed[eventKey] ?: -1000L) < 70L) return
        if(durationMs>0L || path=="audio/interface/enemy_radar.ogg" || path.startsWith("audio/anomalies/") || path.startsWith("audio/interface/scanner_active") || path.startsWith("audio/interface/notification") || path.startsWith("audio/operations/phrase_") || path.startsWith("audio/operations/dock") || path.startsWith("audio/operations/hangar")){
            val gain=baseGain()/(1f+(distance.coerceAtLeast(0f)/1500f).let{it*it})*(if(cockpit)0.55f else 1f)
            if(playMedia(path,gain,durationMs))lastPlayed[eventKey]=now
            return
        }
        val id = sounds[path] ?: run {
            try { context.assets.openFd(path).use { pool.load(it, 1) }.also { sounds[path] = it } }
            catch (e: Exception) { reportFailure(path,e.message?:e.javaClass.simpleName);sounds[path] = 0; 0 }
        }
        if (id>0 && id !in ready) { pending[id]={play(path,category,distance,pan,cockpit,durationMs,raw,effectOverride)};return }
        val gain = baseGain() / (1f + (distance.coerceAtLeast(0f) / 1500f).let { it * it }) * if (cockpit) 0.55f else 1f
        val p = pan.coerceIn(-1f, 1f)
        if(gain<=0f)return
        if(id==0){playMedia(path,gain,durationMs)}else pool.play(id, gain * (1f - p.coerceAtLeast(0f)), gain * (1f - (-p).coerceAtLeast(0f)), 1, 0, 1f)
        lastPlayed[eventKey]=now
    }
    private fun startMusic() {
        if (!active || released || !enabled || music != null) return
        repeat(tracks.size) {
            val path = musicPath
            track = (track + 1) % tracks.size
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(attributes)
                context.assets.openFd(path).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                player.prepare()
                player.setVolume(musicGain(path),musicGain(path))
                player.isLooping = battleMusic
                player.setOnCompletionListener { finished ->
                    if (music === finished) { music = null; finished.release(); if (active&&enabled) handler.postDelayed(nextTrack, 2500L) }
                }
                player.setOnErrorListener{failed,what,extra->
                    reportFailure(path,"MediaPlayer: "+what+"/"+extra)
                    if(music===failed){music=null;failed.release();if(active&&enabled){handler.removeCallbacks(nextTrack);handler.postDelayed(nextTrack,5000L)}}
                    true
                }
                music = player
                player.start()
                return
            } catch (e: Exception) { music = null;player.release();reportFailure(path,e.message?:e.javaClass.simpleName) }
        }
        if(active&&enabled){handler.removeCallbacks(nextTrack);handler.postDelayed(nextTrack,5000L)}
    }
    fun resume() {
        if (released) return
        active = true
        if(!enabled)return
        pool.autoResume()
        if (music == null) startMusic() else try{music?.start()}catch(_:IllegalStateException){music?.release();music=null;startMusic()}
    }
    fun pause() {
        if (released) return
        active = false
        handler.removeCallbacks(nextTrack)
        stopPreview()
        stopTransient();pending.clear()
        stopEnergy()
        stopEngine()
        pool.autoPause()
        try{music?.pause()}catch(_:IllegalStateException){music?.release();music=null}
    }
    fun release() {
        if (released) return
        active = false
        released = true
        handler.removeCallbacks(nextTrack)
        stopPreview()
        stopTransient();pending.clear()
        music?.release(); music = null
        stopEnergy()
        pool.release()
    }
}

