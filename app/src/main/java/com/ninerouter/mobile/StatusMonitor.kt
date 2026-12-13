package com.ninerouter.mobile

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pemantau status server 9router lewat HTTP probe ke localhost:20128.
 * Dipakai bersama oleh MainActivity (UI) dan MonitorService (notifikasi).
 */
object StatusMonitor {

    /** Alamat dasar server 9router di dalam perangkat. */
    const val BASE_URL = "http://127.0.0.1:20128"

    /** Endpoint API OpenAI-compatible yang disediakan 9router. */
    const val API_ENDPOINT = "$BASE_URL/v1"

    private const val PROBE_URL = "$BASE_URL/"

    private val handler = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<(Boolean) -> Unit>()
    private var thread: Thread? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    /** Tambahkan listener yang dipanggil di main thread saat status berubah. */
    fun addListener(listener: (Boolean) -> Unit) {
        listeners.add(listener)
    }

    /** Mulai loop pemantauan (tidak melakukan apa-apa bila sudah berjalan). */
    @Synchronized
    fun start() {
        if (thread?.isAlive == true) return
        thread = Thread {
            while (!Thread.currentThread().isInterrupted) {
                val up = probe()
                if (up != isRunning) {
                    isRunning = up
                    handler.post {
                        listeners.forEach { it(up) }
                    }
                }
                try {
                    Thread.sleep(2500)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    /** Hentikan loop pemantauan. */
    @Synchronized
    fun stop() {
        thread?.interrupt()
        thread = null
    }

    /**
     * Satu kali probe HTTP ke server. Mengembalikan true bila server
     * merespon (kode apa pun > 0 dianggap hidup).
     */
    fun probe(): Boolean {
        return try {
            val conn = URL(PROBE_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 1500
            conn.readTimeout = 1500
            conn.requestMethod = "GET"
            val code = conn.responseCode
            conn.disconnect()
            code > 0
        } catch (_: Exception) {
            false
        }
    }
}
