package com.ninerouter.mobile

import android.content.Context
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.RandomAccessFile

/**
 * Pengelolaan file bersama antara app dan Termux:
 *  - /sdcard/9router/9r-helper.sh : script pembantu yang dijalankan Termux
 *  - /sdcard/9router/9router.log  : log output server 9router
 */
object RouterFiles {

    const val SCRIPT_NAME = "9r-helper.sh"
    const val LOG_NAME = "9router.log"

    /** Direktori bersama di penyimpanan eksternal. */
    fun baseDir(): File = File(Environment.getExternalStorageDirectory(), "9router")

    fun scriptFile(): File = File(baseDir(), SCRIPT_NAME)

    fun logFile(): File = File(baseDir(), LOG_NAME)

    /** Pastikan direktori bersama ada. */
    fun ensureBase(): Boolean = try {
        if (!baseDir().exists()) baseDir().mkdirs()
        true
    } catch (_: Exception) {
        false
    }

    /** Cek apakah app punya akses penuh ke penyimpanan eksternal. */
    fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            try {
                ensureBase() && baseDir().canWrite()
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Salin script pembantu dari assets ke direktori bersama agar bisa
     * dibaca (lalu dieksekusi) oleh Termux.
     */
    fun writeScript(context: Context): Boolean = try {
        ensureBase()
        val bytes = context.assets.open(SCRIPT_NAME).use { it.readBytes() }
        scriptFile().writeBytes(bytes)
        scriptFile().setExecutable(true)
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Baca potongan terakhir file log (maksimum [maxChars] karakter)
     * agar penggunaan memori tetap kecil walau log membesar.
     */
    fun readTail(maxChars: Int = 60_000): String? = try {
        val f = logFile()
        if (!f.exists()) {
            null
        } else {
            val len = f.length()
            val start = if (len > maxChars) len - maxChars else 0L
            val raf = RandomAccessFile(f, "r")
            raf.seek(start)
            val size = (len - start).toInt()
            val buf = ByteArray(size)
            raf.readFully(buf)
            raf.close()
            String(buf, Charsets.UTF_8)
        }
    } catch (_: Exception) {
        null
    }

    /** Kosongkan file log. */
    fun clearLog(): Boolean = try {
        logFile().writeText("")
        true
    } catch (_: Exception) {
        false
    }
}
