package com.oprek.tab

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private lateinit var statusTv: TextView
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val ov = IntArray(4)
    private val ovSeeks = arrayOfNulls<SeekBar>(4)

    // ---------- util ----------
    private fun px(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun report(ok: Boolean, name: String) =
        toast(if (ok) "✓ $name" else "✗ $name — izin belum diberikan / ditolak sistem")

    private fun hasSecure() =
        checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private fun getV(scope: Char, k: String): String? = try {
        when (scope) {
            'g' -> Settings.Global.getString(contentResolver, k)
            's' -> Settings.Secure.getString(contentResolver, k)
            else -> Settings.System.getString(contentResolver, k)
        }
    } catch (e: Exception) {
        null
    }

    private fun putV(scope: Char, k: String, v: String): Boolean = try {
        when (scope) {
            'g' -> Settings.Global.putString(contentResolver, k, v)
            's' -> Settings.Secure.putString(contentResolver, k, v)
            else -> Settings.System.putString(contentResolver, k, v)
        }
    } catch (e: Exception) {
        false
    }

    private fun copy(s: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("cmd", s))
        toast("Disalin ke clipboard")
    }

    // ---------- UI helpers ----------
    private fun text(s: String, sp: Float = 14f, bold: Boolean = false, color: Int = 0xFF1D2939.toInt()): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = sp
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun card(title: String, note: String? = null): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(px(16), px(14), px(16), px(14))
        val bg = GradientDrawable()
        bg.setColor(Color.WHITE)
        bg.cornerRadius = px(16).toFloat()
        c.background = bg
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = px(12)
        root.addView(c, lp)
        c.addView(text(title, 18f, true, 0xFF1565C0.toInt()))
        if (note != null) c.addView(text(note, 12f, false, 0xFF667085.toInt()))
        return c
    }

    private fun btnRow(parent: LinearLayout, vararg items: Pair<String, () -> Unit>) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for ((label, action) in items) {
            val b = Button(this)
            b.text = label
            b.isAllCaps = false
            b.setOnClickListener { action() }
            row.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        parent.addView(row)
    }

    private fun swRow(
        parent: LinearLayout, title: String, desc: String,
        get: () -> Boolean, set: (Boolean) -> Boolean
    ) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, px(6), 0, px(6))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(text(title, 15f, true))
        col.addView(text(desc, 12f, false, 0xFF667085.toInt()))
        val sw = Switch(this)
        sw.isChecked = get()
        var busy = false
        sw.setOnCheckedChangeListener { _, checked ->
            if (!busy) {
                val ok = set(checked)
                report(ok, title)
                if (!ok) {
                    busy = true
                    sw.isChecked = !checked
                    busy = false
                }
            }
        }
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(sw)
        parent.addView(row)
    }

    private fun keySwitch(
        parent: LinearLayout, title: String, desc: String,
        scope: Char, key: String, on: String = "1", off: String = "0"
    ) = swRow(parent, title, desc,
        { getV(scope, key) == on },
        { putV(scope, key, if (it) on else off) })

    private fun seek(
        parent: LinearLayout, label: String, max: Int, init: Int,
        fmt: (Int) -> String, onChange: (Int) -> Unit
    ): SeekBar {
        val tv = text("$label: ${fmt(init)}", 14f)
        tv.setPadding(0, px(8), 0, 0)
        parent.addView(tv)
        val sb = SeekBar(this)
        sb.max = max
        sb.progress = init
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                tv.text = "$label: ${fmt(p)}"
                if (fromUser) onChange(p)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(sb)
        return sb
    }

    private fun cmdRow(parent: LinearLayout, label: String, cmd: String) {
        val l = text(label, 12f, false, 0xFF667085.toInt())
        l.setPadding(0, px(8), 0, px(2))
        parent.addView(l)
        val t = text(cmd, 12f, false, 0xFF0B5394.toInt())
        t.typeface = Typeface.MONOSPACE
        t.setPadding(px(10), px(8), px(10), px(8))
        val bg = GradientDrawable()
        bg.setColor(0xFFEAF2FB.toInt())
        bg.cornerRadius = px(8).toFloat()
        t.background = bg
        t.setOnClickListener { copy(cmd) }
        parent.addView(t)
    }

    // ---------- lifecycle ----------
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val sv = ScrollView(this)
        sv.setBackgroundColor(0xFFF1F4F8.toInt())
        val wrap = LinearLayout(this)
        wrap.gravity = Gravity.CENTER_HORIZONTAL
        wrap.setPadding(px(12), px(16), px(12), px(40))
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val w = minOf(resources.displayMetrics.widthPixels - px(24), px(760))
        wrap.addView(root, LinearLayout.LayoutParams(w, WRAP))
        sv.addView(wrap)
        setContentView(sv)

        val p = getSharedPreferences("ov", MODE_PRIVATE)
        ov[0] = p.getInt("r", 255)
        ov[1] = p.getInt("g", 147)
        ov[2] = p.getInt("b", 41)
        ov[3] = p.getInt("a", 60)

        build()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val s = hasSecure()
        val w = Settings.System.canWrite(this)
        val o = Settings.canDrawOverlays(this)
        fun m(b: Boolean) = if (b) "✓" else "✗"
        statusTv.text = "WRITE_SECURE_SETTINGS (via ADB): ${m(s)}\n" +
            "Ubah setting sistem (WRITE_SETTINGS): ${m(w)}\n" +
            "Tampil di atas app lain (overlay warna): ${m(o)}\n" +
            "DPI aktif: ${resources.displayMetrics.densityDpi}   |   Android ${Build.VERSION.RELEASE}"
    }

    // ---------- sections ----------
    private fun build() {
        root.addView(text("Oprek Tab", 26f, true, 0xFF0D2B52.toInt()))
        root.addView(text("Tools setting untuk Redmi Pad 10.6 — tanpa root", 13f, false, 0xFF667085.toInt()))

        // izin
        val c0 = card("Izin & status", "Jalankan perintah ADB ini sekali dari PC (tap untuk menyalin):")
        statusTv = text("", 13f)
        statusTv.setPadding(0, px(8), 0, px(4))
        c0.addView(statusTv)
        cmdRow(c0, "Izin utama", "adb shell pm grant com.oprek.tab android.permission.WRITE_SECURE_SETTINGS")
        btnRow(c0,
            "Izin ubah setting" to {
                startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
            },
            "Izin overlay" to {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            },
            "Segarkan" to { refreshStatus() }
        )

        // tampilan
        val c1 = card("Tampilan", "Ukuran font, refresh rate, DPI. Layar Redmi Pad 10.6 mendukung hingga 90Hz.")
        val fontNow = (getV('y', "font_scale")?.toFloatOrNull() ?: 1.0f)
        val fontSeek = seek(c1, "Skala font", 13, ((fontNow - 0.85f) / 0.05f).toInt().coerceIn(0, 13),
            { "%.2fx".format(0.85f + it * 0.05f) }, { })
        btnRow(c1,
            "Terapkan font" to {
                val v = 0.85f + fontSeek.progress * 0.05f
                report(putV('y', "font_scale", v.toString()), "Skala font ${"%.2f".format(v)}x")
            },
            "Reset font" to {
                fontSeek.progress = 3
                report(putV('y', "font_scale", "1.0"), "Font normal")
            }
        )
        c1.addView(text("Refresh rate", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        btnRow(c1,
            "Paksa 90Hz" to { setRefresh(90f, 90f) },
            "Otomatis" to { setRefresh(60f, 90f) },
            "Hemat 60Hz" to { setRefresh(60f, 60f) }
        )
        c1.addView(text("DPI / resolusi (kecil = lebih lega, besar = lebih besar)", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        c1.addView(text("Android hanya mengizinkan ini lewat shell ADB. Isi nilai lalu salin perintahnya.", 12f, false, 0xFF667085.toInt()))
        val dpiEt = EditText(this)
        dpiEt.inputType = InputType.TYPE_CLASS_NUMBER
        dpiEt.setText(resources.displayMetrics.densityDpi.toString())
        c1.addView(dpiEt)
        btnRow(c1,
            "Salin perintah DPI" to { copy("adb shell wm density ${dpiEt.text}") },
            "Salin reset DPI" to { copy("adb shell wm density reset") },
            "Salin reset ukuran" to { copy("adb shell wm size reset") }
        )

        // performa
        val c2 = card("Performa", "Sebagian perubahan baru terasa setelah buka ulang app / restart tab.")
        c2.addView(text("Skala animasi (jendela, transisi, animator)", 14f, true))
        btnRow(c2,
            "1x" to { setAnim("1.0") },
            "0.5x" to { setAnim("0.5") },
            "0.3x" to { setAnim("0.3") },
            "Mati" to { setAnim("0") }
        )
        c2.addView(text("Batas proses cache di background", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        c2.addView(text("Kecil = RAM lebih lega, app lebih sering reload. HyperOS bisa menimpa nilai ini.", 12f, false, 0xFF667085.toInt()))
        btnRow(c2,
            "Hemat (8)" to { setProc("max_cached_processes=8", "Batas proses 8") },
            "Seimbang (16)" to { setProc("max_cached_processes=16", "Batas proses 16") },
            "Banyak (48)" to { setProc("max_cached_processes=48", "Batas proses 48") },
            "Standar" to { setProc("", "Batas proses standar") }
        )
        keySwitch(c2, "Matikan blur sistem", "Mengurangi beban GPU (Android 12+)", 'g', "window_blurs_disabled")
        keySwitch(c2, "Matikan pembatas phantom process", "Cegah app background dimatikan sistem (Android 12–13)",
            'g', "settings_enable_monitor_phantom_procs", on = "false", off = "true")

        // multitasking
        val c3 = card("Multitasking & rotasi", "Perubahan jendela bebas/split biasanya perlu restart.")
        keySwitch(c3, "Paksa semua app bisa di-resize", "Agar app non-resizable bisa split screen", 'g', "force_resizable_activities")
        keySwitch(c3, "Dukungan freeform window", "Jendela melayang / berukuran bebas", 'g', "enable_freeform_support")
        keySwitch(c3, "Manajemen jendela freeform", "Pelengkap freeform", 'g', "freeform_window_management")
        keySwitch(c3, "Saran rotasi", "Tombol rotasi muncul saat tab diputar", 's', "show_rotation_suggestions")
        c3.addView(text("Rotasi layar", 14f, true).also { it.setPadding(0, px(10), 0, 0) })
        btnRow(c3,
            "Kunci landscape" to {
                val ok = putV('y', "accelerometer_rotation", "0") && putV('y', "user_rotation", "1")
                report(ok, "Kunci landscape")
            },
            "Kunci potret" to {
                val ok = putV('y', "accelerometer_rotation", "0") && putV('y', "user_rotation", "0")
                report(ok, "Kunci potret")
            },
            "Otomatis" to { report(putV('y', "accelerometer_rotation", "1"), "Rotasi otomatis") }
        )

        // mendalam
        val c4 = card("Setting lebih mendalam")
        keySwitch(c4, "Tetap menyala saat dicas", "Layar tidak mati saat charger terpasang", 'g', "stay_on_while_plugged_in", on = "3", off = "0")
        keySwitch(c4, "Tampilkan sentuhan", "Titik di layar saat disentuh", 'y', "show_touches")
        keySwitch(c4, "Lokasi pointer", "Koordinat sentuhan di atas layar", 'y', "pointer_location")
        keySwitch(c4, "Tutup activity saat ditinggal", "Hemat RAM, tapi app sering reload", 'g', "always_finish_activities")
        c4.addView(text("Waktu layar mati", 14f, true).also { it.setPadding(0, px(10), 0, 0) })
        btnRow(c4,
            "30 dtk" to { report(putV('y', "screen_off_timeout", "30000"), "Layar mati 30 dtk") },
            "2 mnt" to { report(putV('y', "screen_off_timeout", "120000"), "Layar mati 2 mnt") },
            "10 mnt" to { report(putV('y', "screen_off_timeout", "600000"), "Layar mati 10 mnt") },
            "30 mnt" to { report(putV('y', "screen_off_timeout", "1800000"), "Layar mati 30 mnt") }
        )
        c4.addView(text("Perintah ADB tambahan (tap untuk salin)", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        cmdRow(c4, "Optimasi ulang semua app (lebih lancar, butuh beberapa menit)", "adb shell cmd package compile -m speed-profile -a")
        cmdRow(c4, "Lihat DPI & ukuran layar asli", "adb shell wm density; adb shell wm size")
        cmdRow(c4, "Cek app yang memakan RAM", "adb shell dumpsys meminfo")

        // sensitivitas
        val c4b = card("Sensitivitas layar", "Respons sentuhan dan pointer. Sebagian bergantung ROM, jadi perhatikan tanda ✓/✗.")
        swRow(c4b, "Sensitivitas sentuh tinggi", "Cocok untuk pelindung layar tebal atau tangan basah/berkeringat",
            { getV('s', "high_touch_sensitivity_enable") == "1" || getV('y', "high_touch_sensitivity_enable") == "1" },
            { on ->
                val v = if (on) "1" else "0"
                val a = putV('s', "high_touch_sensitivity_enable", v)
                val b = putV('y', "high_touch_sensitivity_enable", v)
                a || b
            })
        val ptr = getV('y', "pointer_speed")?.toFloatOrNull() ?: 0f
        seek(c4b, "Kecepatan pointer (mouse/trackpad)", 14, (ptr + 7f).toInt().coerceIn(0, 14),
            { "${it - 7}" }, { v -> putV('y', "pointer_speed", (v - 7).toString()) })
        c4b.addView(text("Tahan lama (long press)", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        btnRow(c4b,
            "Cepat" to { report(putV('s', "long_press_timeout", "250"), "Long press 250 ms") },
            "Standar" to { report(putV('s', "long_press_timeout", "400"), "Long press 400 ms") },
            "Lambat" to { report(putV('s', "long_press_timeout", "700"), "Long press 700 ms") },
            "Sangat lambat" to { report(putV('s', "long_press_timeout", "1000"), "Long press 1000 ms") }
        )
        c4b.addView(text("Ketuk ganda / multi-tap", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        btnRow(c4b,
            "Cepat" to { report(putV('s', "multi_press_timeout", "200"), "Multi-tap 200 ms") },
            "Standar" to { report(putV('s', "multi_press_timeout", "300"), "Multi-tap 300 ms") },
            "Lambat" to { report(putV('s', "multi_press_timeout", "500"), "Multi-tap 500 ms") }
        )

        // warna
        val c5 = card("Warna tampilan", "Overlay warna kustom (bisa dipilih bebas) + filter warna bawaan sistem.")
        swRow(c5, "Aktifkan overlay warna", "Lapisan warna di atas semua app, tidak menghalangi sentuhan",
            { getSharedPreferences("ov", MODE_PRIVATE).getBoolean("on", false) }, { ovSet(it) })
        val names = arrayOf("Merah", "Hijau", "Biru", "Kekuatan")
        val maxes = intArrayOf(255, 255, 255, 200)
        for (i in 0..3) {
            ovSeeks[i] = seek(c5, names[i], maxes[i], ov[i], { it.toString() }, { v -> ov[i] = v; ovPush() })
        }
        c5.addView(text("Contoh warna", 14f, true).also { it.setPadding(0, px(10), 0, 0) })
        btnRow(c5,
            "Hangat" to { preset(255, 147, 41, 60) },
            "Sepia" to { preset(112, 66, 20, 70) },
            "Hijau mata" to { preset(120, 200, 120, 45) }
        )
        btnRow(c5,
            "Biru dingin" to { preset(80, 140, 255, 40) },
            "Merah malam" to { preset(255, 0, 0, 90) },
            "Redup" to { preset(0, 0, 0, 100) }
        )
        c5.addView(text("Filter warna sistem", 14f, true).also { it.setPadding(0, px(12), 0, 0) })
        keySwitch(c5, "Balik warna", "Inversi warna sistem", 's', "accessibility_display_inversion_enabled")
        swRow(c5, "Hitam-putih", "Mode grayscale sistem, hemat mata di malam hari",
            { getV('s', "accessibility_display_daltonizer_enabled") == "1" && getV('s', "accessibility_display_daltonizer") == "0" },
            { on ->
                if (on) putV('s', "accessibility_display_daltonizer", "0") && putV('s', "accessibility_display_daltonizer_enabled", "1")
                else putV('s', "accessibility_display_daltonizer_enabled", "0")
            })
        swRow(c5, "Ekstra redup", "Kecerahan di bawah batas minimum",
            { getV('s', "reduce_bright_colors_activated") == "1" },
            { on ->
                if (on) putV('s', "reduce_bright_colors_level", "60") && putV('s', "reduce_bright_colors_activated", "1")
                else putV('s', "reduce_bright_colors_activated", "0")
            })
        keySwitch(c5, "Teks kontras tinggi", "Teks lebih tegas", 's', "high_text_contrast_enabled")
    }

    // ---------- actions ----------
    private fun setRefresh(min: Float, peak: Float) {
        val a = putV('y', "min_refresh_rate", min.toString())
        val b = putV('y', "peak_refresh_rate", peak.toString())
        putV('y', "user_refresh_rate", peak.toInt().toString())
        report(a && b, "Refresh rate ${peak.toInt()}Hz")
    }

    private fun setAnim(v: String) {
        val keys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
        val ok = keys.map { putV('g', it, v) }.all { it }
        report(ok, "Animasi ${v}x")
    }

    private fun setProc(v: String, label: String) = report(putV('g', "activity_manager_constants", v), label)

    private fun ovPrefs() = getSharedPreferences("ov", MODE_PRIVATE)

    private fun ovPush() {
        ovPrefs().edit().putInt("r", ov[0]).putInt("g", ov[1]).putInt("b", ov[2]).putInt("a", ov[3]).apply()
        if (!ovPrefs().getBoolean("on", false)) return
        val i = Intent(this, OverlayService::class.java)
        i.action = OverlayService.ACTION_SHOW
        startForegroundService(i)
    }

    private fun ovSet(on: Boolean): Boolean {
        if (on) {
            if (!Settings.canDrawOverlays(this)) {
                toast("Beri izin overlay dulu, lalu aktifkan lagi")
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return false
            }
            ovPrefs().edit().putBoolean("on", true).apply()
            ovPush()
        } else {
            ovPrefs().edit().putBoolean("on", false).apply()
            val i = Intent(this, OverlayService::class.java)
            i.action = OverlayService.ACTION_STOP
            startService(i)
        }
        return true
    }

    private fun preset(r: Int, g: Int, b: Int, a: Int) {
        ov[0] = r; ov[1] = g; ov[2] = b; ov[3] = a
        for (i in 0..3) ovSeeks[i]?.progress = ov[i]
        ovPush()
    }
}
