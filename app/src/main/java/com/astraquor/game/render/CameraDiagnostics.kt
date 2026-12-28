package com.astraquor.game.render

/** Bounded in-memory camera trace. No disk I/O on the render thread. */
object CameraDiagnostics {
    @Volatile var enabled = false
    private const val LIMIT = 20 * 1024 * 1024
    private val rows = java.util.ArrayDeque<String>()
    private var bytes = 0

    @Synchronized fun record(line: String) {
        if (!enabled) return
        val size = line.toByteArray(Charsets.UTF_8).size + 1
        if (size > LIMIT) return
        while (bytes + size > LIMIT && rows.isNotEmpty()) {
            bytes -= rows.removeFirst().toByteArray(Charsets.UTF_8).size + 1
        }
        rows.addLast(line)
        bytes += size
    }

    fun mark() {
        record(org.json.JSONObject().put("type","manual_mark").put("timeNs",System.nanoTime()).toString())
    }

    @Synchronized fun clear() {
        rows.clear()
        bytes = 0
    }

    @Synchronized fun snapshot(): List<String> = rows.toList()
}
