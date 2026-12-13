package com.ninerouter.mobile

import android.content.Context
import android.content.Intent

/**
 * Jembatan ke Termux menggunakan intent RUN_COMMAND
 * (https://github.com/termux/termux-app — butuh allow-external-apps=true).
 */
object TermuxBridge {

    const val TERMUX_PACKAGE = "com.termux"

    private const val RUN_COMMAND_SERVICE = "com.termux.app.RunCommandService"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val EXTRA_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"

    private const val TERMUX_HOME = "/data/data/com.termux/files/home"
    private const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"

    /** Apakah Termux terpasang di perangkat. */
    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Kirim perintah MULAI: salin script pembantu ke home Termux,
     * install Node.js + 9router bila perlu (idempoten), lalu jalankan server.
     */
    fun sendStart(context: Context) {
        val sd = "/sdcard/9router"
        val helper = "$TERMUX_HOME/${RouterFiles.SCRIPT_NAME}"
        val cmd =
            "cp -f $sd/${RouterFiles.SCRIPT_NAME} $helper && " +
                "chmod +x $helper && " +
                "bash $helper install >> $sd/${RouterFiles.LOG_NAME} 2>&1 && " +
                "bash $helper start >> $sd/${RouterFiles.LOG_NAME} 2>&1"
        runCommand(context, arrayOf("-c", cmd))
    }

    /** Kirim perintah BERHENTI: matikan proses server 9router. */
    fun sendStop(context: Context) {
        val sd = "/sdcard/9router"
        val helper = "$TERMUX_HOME/${RouterFiles.SCRIPT_NAME}"
        val cmd = "bash $helper stop >> $sd/${RouterFiles.LOG_NAME} 2>&1"
        runCommand(context, arrayOf("-c", cmd))
    }

    private fun runCommand(context: Context, args: Array<String>) {
        val intent = Intent().apply {
            setClassName(TERMUX_PACKAGE, RUN_COMMAND_SERVICE)
            action = ACTION_RUN_COMMAND
            putExtra(EXTRA_PATH, TERMUX_BASH)
            putExtra(EXTRA_ARGUMENTS, args)
            putExtra(EXTRA_BACKGROUND, true)
        }
        context.startService(intent)
    }
}
