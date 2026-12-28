package com.astraquor.game.render

/** Bounded trace with a ten-second pre-trigger and five-second post-trigger window. */
object CameraDiagnostics {
    @Volatile var enabled = false
    private const val LIMIT = 20 * 1024 * 1024
    private data class Row(val time:Long,val text:String,val size:Int)
    private val rows = java.util.ArrayDeque<Row>()
    private var bytes = 0
    private var until = 0L
    private var frozen = false
    private var previous:org.json.JSONObject? = null

    @Synchronized fun record(line:String) {
        if(!enabled || frozen)return
        val now=System.nanoTime()
        if(until!=0L && now>until){frozen=true;enabled=false;return}
        val obj=try{org.json.JSONObject(line)}catch(e:Exception){return}
        val old=previous
        if(obj.has("direction")){
            if(old!=null && old.optString("mode")==obj.optString("mode") && old.optString("sector")==obj.optString("sector")){
                fun dot(key:String):Double {
                    val a=old.getJSONArray(key);val b=obj.getJSONArray(key)
                    return (0..2).sumOf{a.getDouble(it)*b.getDouble(it)}
                }
                if(until==0L && (dot("direction")<0.94 || dot("up")<0.94)){
                    trigger(now,"automatic_jump")
                }
            }
            previous=obj
        }
        if(until==0L)while(rows.isNotEmpty() && now-rows.peekFirst()!!.time>10_000_000_000L)removeFirst()
        append(now,line)
    }
    private fun removeFirst(){bytes-=rows.removeFirst().size}
    private fun append(now:Long,line:String){
        val size=line.toByteArray(Charsets.UTF_8).size+1
        if(size>LIMIT)return
        while(bytes+size>LIMIT && rows.isNotEmpty())removeFirst()
        rows.addLast(Row(now,line,size));bytes+=size
    }
    private fun trigger(now:Long,type:String){
        if(until!=0L || frozen)return
        while(rows.isNotEmpty() && now-rows.peekFirst()!!.time>10_000_000_000L)removeFirst()
        until=now+5_000_000_000L
        append(now,org.json.JSONObject().put("type",type).put("timeNs",now).toString())
    }
    @Synchronized fun mark(){if(enabled)trigger(System.nanoTime(),"manual_mark")}
    @Synchronized fun clear(){rows.clear();bytes=0;until=0L;frozen=false;previous=null}
    @Synchronized fun snapshot():List<String> = rows.map{it.text}
}
