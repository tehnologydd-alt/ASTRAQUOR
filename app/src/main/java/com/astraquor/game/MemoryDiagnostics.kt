package com.astraquor.game

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.SystemClock
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MemoryDiagnostics(context: Context) {
    data class SkySnapshot(val sectorTextures: Int, val sharedTextures: Int, val models: Int,
        val pending: Int, val generating: Boolean, val estimatedSectorTextureBytes: Long)
    data class WarmSnapshot(val entries:Int,val bytes:Long,val budget:Long,val systems:Int,val pending:Int,val running:Boolean)
    data class SceneSnapshot(val models:Int,val trafficInstances:Int,val asteroidModels:Int,
        val asteroidInstances:Int,val weaponTypes:Int,val weaponInstances:Int,val warmedMeshes:Int)
    data class NeighbourSnapshot(val sector:String,val total:Int,val last:String,val fresh:Int,val syncMs:Double)
    data class FrameSnapshot(val fps:Int,val frameMs:Double,val renderMs:Double,val prepareMs:Double,val sceneMs:Double,val compositeMs:Double,val peakMs:Double,val slowFrames:Int,val frames:Int,val sector:String)
    data class JumpSnapshot(val from:String,val to:String,val startedNs:Long,val simulationMs:Double,val firstFrameMs:Double?=null,val renderStages:Map<String,Double> = emptyMap())
    companion object {
        @Volatile var active=false
            private set
        @Volatile var jumpSnapshot:JumpSnapshot?=null
        @Volatile var frameSnapshot:FrameSnapshot?=null
        @Volatile var neighbourSnapshot: NeighbourSnapshot? = null
        @Volatile var sceneSnapshot: SceneSnapshot? = null
        @Volatile var warmSnapshot: WarmSnapshot? = null
        @Volatile var skySnapshot: SkySnapshot? = null
    }
    private val app = context.applicationContext
    private val directory = File(app.filesDir, "memory-diagnostics")
    private var session = 0L
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private val lock = Any()
    @Volatile private var snapshot = World("", 0, 0, 0, false)
    private var part = 0
    private var peak = 0L
    private var task:java.util.concurrent.ScheduledFuture<*>?=null
    @Volatile var recording=false
        private set
    private data class World(val sector: String, val npc: Int, val asteroids: Int, val missiles: Int, val battle: Boolean)

    fun world(sector: String, npc: Int, asteroids: Int, missiles: Int, battle: Boolean) {
        snapshot = World(sector, npc, asteroids, missiles, battle)
    }

    @Synchronized fun start() {
        if(recording||executor.isShutdown)return
        synchronized(lock){
            session=System.currentTimeMillis();part=0;peak=0L
            jumpSnapshot=null;frameSnapshot=null;neighbourSnapshot=null
            sceneSnapshot=null;warmSnapshot=null;skySnapshot=null
            recording=true;active=true
        }
        task=executor.scheduleWithFixedDelay({
            try { if(recording)sample() } catch (e: Exception) {
                android.util.Log.w("MemoryDiagnostics", "Sample failed", e)
            }
        }, 0, 2, TimeUnit.SECONDS)
    }
    @Synchronized fun stop(){
        recording=false;active=false
        task?.cancel(false);task=null
        synchronized(lock){jumpSnapshot=null;frameSnapshot=null;neighbourSnapshot=null;sceneSnapshot=null;warmSnapshot=null;skySnapshot=null}
    }

    private fun sample() = synchronized(lock) {
        if(!recording)return@synchronized
        if (!directory.isDirectory && !directory.mkdirs()) return@synchronized
        val runtime = Runtime.getRuntime()
        val used = runtime.totalMemory() - runtime.freeMemory()
        peak = maxOf(peak, used)
        val world = snapshot
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = Debug.MemoryInfo()
        Debug.getMemoryInfo(memory)
        val json = JSONObject().apply {
            put("timestamp_ms", System.currentTimeMillis())
            put("elapsed_ms", SystemClock.elapsedRealtime())
            put("session", session)
            put("java_used_bytes", used)
            put("java_committed_bytes", runtime.totalMemory())
            put("java_max_bytes", runtime.maxMemory())
            put("java_peak_sampled_bytes", peak)
            put("native_allocated_bytes", Debug.getNativeHeapAllocatedSize())
            put("process_pss_kib", memory.totalPss)
            put("memory_class_mib", am.memoryClass)
            put("large_memory_class_mib", am.largeMemoryClass)
            put("sector", world.sector)
            put("traffic_contacts", world.npc)
            put("asteroid_snapshots", world.asteroids)
            put("missile_snapshots", world.missiles)
            put("battle", world.battle)
            jumpSnapshot?.let {
                put("jump_from",it.from);put("jump_to",it.to);put("jump_started_ns",it.startedNs)
                put("jump_simulation_ms",it.simulationMs);put("jump_first_frame_ms",it.firstFrameMs?:JSONObject.NULL)
                put("jump_render_stages_ms",JSONObject(it.renderStages))
            }
            frameSnapshot?.let {
                put("frame_sector",it.sector);put("fps",it.fps);put("frame_ms",it.frameMs)
                put("render_ms",it.renderMs);put("prepare_ms",it.prepareMs)
                put("scene_ms",it.sceneMs);put("composite_ms",it.compositeMs)
                put("frame_peak_ms",it.peakMs);put("frames_over_33ms",it.slowFrames);put("frame_sample_count",it.frames)
            }
            neighbourSnapshot?.let {
                put("neighbour_sector",it.sector)
                put("neighbour_total",it.total)
                put("neighbour_last_sync",it.last)
                put("neighbour_fresh_economy_clocks",it.fresh)
                put("neighbour_sync_ms",it.syncMs)
            }
            sceneSnapshot?.let {
                put("scene_shared_models",it.models)
                put("scene_traffic_instances",it.trafficInstances)
                put("scene_asteroid_models",it.asteroidModels)
                put("scene_asteroid_instances",it.asteroidInstances)
                put("scene_weapon_model_types",it.weaponTypes)
                put("scene_weapon_instances",it.weaponInstances)
                put("scene_warmed_meshes",it.warmedMeshes)
            }
            warmSnapshot?.let {
                put("warm_map_entries",it.entries)
                put("warm_map_bytes",it.bytes)
                put("warm_budget_bytes",it.budget)
                put("warm_systems_with_cached_maps",it.systems)
                put("warm_pending",it.pending)
                put("warm_running",it.running)
            }
            skySnapshot?.let {
                put("sky_sector_textures", it.sectorTextures)
                put("sky_shared_texture_entries", it.sharedTextures)
                put("sky_models", it.models)
                put("sky_pending_planets", it.pending)
                put("sky_generation_active", it.generating)
                put("sky_sector_texture_estimated_bytes", it.estimatedSectorTextureBytes)
            }
            put("gc_count", Debug.getRuntimeStat("art.gc.gc-count") ?: JSONObject.NULL)
            put("gc_time_ms", Debug.getRuntimeStat("art.gc.gc-time") ?: JSONObject.NULL)
        }
        var file = File(directory, "memory_${session}_${part}.jsonl")
        if (file.length() >= 2L * 1024 * 1024) {
            part++
            file = File(directory, "memory_${session}_${part}.jsonl")
        }
        file.appendText(json.toString() + "\n", Charsets.UTF_8)
        val files = directory.listFiles()?.filter { it.name.startsWith("memory_") && it.extension == "jsonl" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        files.drop(8).forEach { it.delete() }
    }

    fun saveArchive():String {
        val name="ASTRAQUOR_diagnostics_"+System.currentTimeMillis()+".zip"
        val camera=com.astraquor.game.render.CameraDiagnostics.snapshot()
        val header=JSONObject().apply{
            put("type","metadata");put("device",android.os.Build.MODEL)
            put("android",android.os.Build.VERSION.RELEASE)
            put("version",app.packageManager.getPackageInfo(app.packageName,0).versionName)
            put("export_timestamp_ms",System.currentTimeMillis())
        }.toString()
        val path=DiagnosticFiles.save(app,name,"application/zip"){output->
            java.util.zip.ZipOutputStream(output).use{zip->
                zip.putNextEntry(java.util.zip.ZipEntry("metadata.json"))
                zip.write(header.toByteArray(Charsets.UTF_8));zip.closeEntry()
                synchronized(lock){
                    directory.listFiles()?.filter{it.name.startsWith("memory_")&&it.extension=="jsonl"}
                        ?.sortedBy{it.name}?.forEach{file->
                            zip.putNextEntry(java.util.zip.ZipEntry("memory/"+file.name))
                            file.inputStream().use{it.copyTo(zip)};zip.closeEntry()
                        }
                }
                if(camera.isNotEmpty()){
                    zip.putNextEntry(java.util.zip.ZipEntry("camera/camera.jsonl"))
                    zip.write((header+"\n").toByteArray(Charsets.UTF_8))
                    camera.forEach{zip.write(it.toByteArray(Charsets.UTF_8));zip.write(10)}
                    zip.closeEntry()
                }
            }
        }
        return "$path/$name"
    }

    fun saveReports(): Int = synchronized(lock) {
        val files = directory.listFiles()?.filter { it.name.startsWith("memory_") && it.extension == "jsonl" }
            ?: emptyList()
        files.forEach { file ->
            DiagnosticFiles.save(app, file.name, "application/x-ndjson") { output ->
                file.inputStream().use { it.copyTo(output) }
            }
        }
        files.size
    }

    fun clearReports():Int=synchronized(lock){
        directory.listFiles()?.count{it.name.startsWith("memory_")&&it.extension=="jsonl"&&it.delete()}?:0
    }
    fun close() { stop();executor.shutdownNow() }
}
