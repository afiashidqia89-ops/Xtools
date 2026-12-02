package com.oprek.tab

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.View
import android.view.WindowManager

class OverlayService : Service() {

    companion object {
        const val ACTION_SHOW = "com.oprek.tab.SHOW"
        const val ACTION_STOP = "com.oprek.tab.STOP"
        private const val CH = "overlay_warna"
    }

    private var view: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        goForeground()
        val p = getSharedPreferences("ov", Context.MODE_PRIVATE)
        val color = Color.argb(
            p.getInt("a", 60), p.getInt("r", 255), p.getInt("g", 147), p.getInt("b", 41)
        )
        showOverlay(color)
        return START_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "Overlay warna", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CH)
            .setContentTitle("Overlay warna aktif")
            .setContentText("Buka Oprek Tab untuk mengubah atau mematikan")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun showOverlay(color: Int) {
        val existing = view
        if (existing != null) {
            existing.setBackgroundColor(color)
            return
        }
        val v = View(this)
        v.setBackgroundColor(color)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).addView(v, lp)
            view = v
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun removeOverlay() {
        val v = view
        if (v != null) {
            try {
                (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v)
            } catch (e: Exception) {
            }
        }
        view = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}
