package com.ninerouter.mobile

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.net.Inet4Address
import java.net.NetworkInterface

class MainActivity : AppCompatActivity() {

    // --- Tampilan ---
    private lateinit var tvStatus: TextView
    private lateinit var viewDashboard: View
    private lateinit var viewLog: View
    private lateinit var viewGuide: View
    private lateinit var webview: WebView
    private lateinit var tvWebError: TextView
    private lateinit var tvLanIp: TextView
    private lateinit var tvLog: TextView
    private lateinit var scrollLog: ScrollView
    private lateinit var cbAutoscroll: CheckBox

    // --- Status UI ---
    private var startingUntil = 0L
    private var currentTab = TAB_DASHBOARD
    private var webviewLoadedOnce = false
    private var lastRunning = false

    private val uiHandler = Handler(Looper.getMainLooper())

    private val logPoller = object : Runnable {
        override fun run() {
            refreshLog()
            uiHandler.postDelayed(this, 1500)
        }
    }

    private val storagePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // Coba tulis ulang script setelah pengguna memberi izin
            RouterFiles.writeScript(this)
            updateStatusUi()
        }

    private val runtimePermsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            RouterFiles.writeScript(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupTabs()
        setupDashboard()
        setupLogTab()
        setupGuideTab()

        // Pemantau status in-app
        StatusMonitor.addListener { _ -> updateStatusUi() }
        StatusMonitor.start()

        // Notifikasi status di status bar
        ContextCompat.startForegroundService(
            this,
            Intent(this, MonitorService::class.java)
        )

        requestNeededPermissions()
        RouterFiles.writeScript(this)
        if (!RouterFiles.hasStorageAccess()) {
            Toast.makeText(this, R.string.toast_storage_missing, Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        uiHandler.post(logPoller)
        updateStatusUi()
    }

    override fun onPause() {
        uiHandler.removeCallbacks(logPoller)
        super.onPause()
    }

    override fun onDestroy() {
        webview.apply {
            loadUrl("about:blank")
            destroy()
        }
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (currentTab == TAB_DASHBOARD && webview.canGoBack()) {
            webview.goBack()
        } else {
            super.onBackPressed()
        }
    }

    // ------------------------------------------------------------------
    // Inisialisasi tampilan
    // ------------------------------------------------------------------

    private fun bindViews() {
        tvStatus = findViewById(R.id.tv_status)
        viewDashboard = findViewById(R.id.view_dashboard)
        viewLog = findViewById(R.id.view_log)
        viewGuide = findViewById(R.id.view_guide)
        webview = findViewById(R.id.webview)
        tvWebError = findViewById(R.id.tv_web_error)
        tvLanIp = findViewById(R.id.tv_lan_ip)
        tvLog = findViewById(R.id.tv_log)
        scrollLog = findViewById(R.id.scroll_log)
        cbAutoscroll = findViewById(R.id.cb_autoscroll)
    }

    private fun setupTabs() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setOnItemSelectedListener { item ->
            currentTab = when (item.itemId) {
                R.id.nav_log -> TAB_LOG
                R.id.nav_guide -> TAB_GUIDE
                else -> TAB_DASHBOARD
            }
            viewDashboard.visibility = if (currentTab == TAB_DASHBOARD) View.VISIBLE else View.GONE
            viewLog.visibility = if (currentTab == TAB_LOG) View.VISIBLE else View.GONE
            viewGuide.visibility = if (currentTab == TAB_GUIDE) View.VISIBLE else View.GONE
            if (currentTab == TAB_DASHBOARD && StatusMonitor.isRunning &&
                (!webviewLoadedOnce || !lastRunning)
            ) {
                loadDashboard()
            }
            true
        }
    }

    private fun setupDashboard() {
        val btnStart = findViewById<MaterialButton>(R.id.btn_start)
        val btnStop = findViewById<MaterialButton>(R.id.btn_stop)
        val btnCopyLocal = findViewById<MaterialButton>(R.id.btn_copy_local)
        val btnCopyLan = findViewById<MaterialButton>(R.id.btn_copy_lan)
        val btnRefresh = findViewById<ImageButton>(R.id.btn_refresh)

        btnStart.setOnClickListener {
            if (StatusMonitor.isRunning) {
                Toast.makeText(this, R.string.status_running, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startRouter()
        }

        btnStop.setOnClickListener {
            if (!StatusMonitor.isRunning) {
                Toast.makeText(this, R.string.status_stopped, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            stopRouter()
        }

        btnCopyLocal.setOnClickListener {
            copyToClipboard(getString(R.string.toast_endpoint_copied), StatusMonitor.API_ENDPOINT)
        }

        btnCopyLan.setOnClickListener {
            val ip = lanIpAddress()
            if (ip == null) {
                Toast.makeText(this, R.string.toast_no_lan_ip, Toast.LENGTH_SHORT).show()
            } else {
                copyToClipboard(
                    getString(R.string.toast_endpoint_copied),
                    "http://$ip:20128/v1"
                )
            }
        }

        btnRefresh.setOnClickListener {
            if (StatusMonitor.isRunning) {
                loadDashboard()
            } else {
                updateStatusUi()
            }
        }

        tvLanIp.text = lanIpAddress()?.let { "LAN: http://$it:20128/v1" }
            ?: getString(R.string.toast_no_lan_ip)

        setupWebView()
    }

    private fun setupWebView() {
        webview.settings.javaScriptEnabled = true
        webview.settings.domStorageEnabled = true
        webview.webChromeClient = WebChromeClient()
        webview.webViewClient = object : WebViewClient() {
            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame && !StatusMonitor.isRunning) {
                    tvWebError.visibility = View.VISIBLE
                }
            }
        }
        tvWebError.visibility = View.VISIBLE
    }

    private fun loadDashboard() {
        tvWebError.visibility = View.GONE
        webview.loadUrl(StatusMonitor.BASE_URL + "/dashboard")
        webviewLoadedOnce = true
    }

    private fun setupLogTab() {
        findViewById<MaterialButton>(R.id.btn_clear_log).setOnClickListener {
            if (RouterFiles.clearLog()) {
                Toast.makeText(this, R.string.log_cleared, Toast.LENGTH_SHORT).show()
                refreshLog()
            }
        }
        findViewById<MaterialButton>(R.id.btn_share_log).setOnClickListener {
            val text = RouterFiles.readTail() ?: getString(R.string.log_empty)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.log_shared_title))
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(send, getString(R.string.btn_share_log)))
        }
    }

    private fun setupGuideTab() {
        findViewById<MaterialButton>(R.id.btn_open_fdroid).setOnClickListener {
            openUrl("https://f-droid.org/packages/com.termux/")
        }
        findViewById<MaterialButton>(R.id.btn_open_github).setOnClickListener {
            openUrl("https://github.com/termux/termux-app/releases")
        }
        findViewById<MaterialButton>(R.id.btn_copy_cmd_storage).setOnClickListener {
            copyToClipboard(
                getString(R.string.toast_cmd_copied),
                getString(R.string.guide_cmd_storage)
            )
        }
        findViewById<MaterialButton>(R.id.btn_copy_cmd_external).setOnClickListener {
            copyToClipboard(
                getString(R.string.toast_cmd_copied),
                getString(R.string.guide_cmd_external)
            )
        }
    }

    // ------------------------------------------------------------------
    // Aksi utama: mulai / berhenti
    // ------------------------------------------------------------------

    private fun startRouter() {
        if (!RouterFiles.hasStorageAccess()) {
            requestNeededPermissions()
            Toast.makeText(this, R.string.toast_storage_missing, Toast.LENGTH_LONG).show()
            return
        }
        // Pastikan script terbaru tertulis sebelum dikirim ke Termux
        RouterFiles.writeScript(this)

        if (!TermuxBridge.isInstalled(this)) {
            showNoTermuxDialog()
            return
        }

        startingUntil = System.currentTimeMillis() + 120_000
        updateStatusUi()
        try {
            TermuxBridge.sendStart(this)
            Toast.makeText(this, R.string.toast_start_sent, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            startingUntil = 0L
            updateStatusUi()
            Toast.makeText(this, R.string.toast_termux_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun stopRouter() {
        if (!TermuxBridge.isInstalled(this)) {
            showNoTermuxDialog()
            return
        }
        startingUntil = 0L
        try {
            TermuxBridge.sendStop(this)
            Toast.makeText(this, R.string.toast_stop_sent, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.toast_termux_error, Toast.LENGTH_LONG).show()
        }
        updateStatusUi()
    }

    private fun showNoTermuxDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_no_termux_title)
            .setMessage(R.string.dialog_no_termux_msg)
            .setPositiveButton(R.string.dialog_btn_fdroid) { _, _ ->
                openUrl("https://f-droid.org/packages/com.termux/")
            }
            .setNeutralButton(R.string.dialog_btn_github) { _, _ ->
                openUrl("https://github.com/termux/termux-app/releases")
            }
            .setNegativeButton(R.string.dialog_btn_later, null)
            .show()
    }

    // ------------------------------------------------------------------
    // Status & UI
    // ------------------------------------------------------------------

    private fun updateStatusUi() {
        val running = StatusMonitor.isRunning
        val starting = !running && System.currentTimeMillis() < startingUntil

        val (bg, fg, text) = when {
            running -> Triple(
                ContextCompat.getColor(this, R.color.status_running_bg),
                ContextCompat.getColor(this, R.color.status_running_fg),
                getString(R.string.status_running)
            )
            starting -> Triple(
                ContextCompat.getColor(this, R.color.status_starting_bg),
                ContextCompat.getColor(this, R.color.status_starting_fg),
                getString(R.string.status_starting)
            )
            else -> Triple(
                ContextCompat.getColor(this, R.color.status_stopped_bg),
                ContextCompat.getColor(this, R.color.status_stopped_fg),
                getString(R.string.status_stopped)
            )
        }

        tvStatus.backgroundTintList = android.content.res.ColorStateList.valueOf(bg)
        tvStatus.setTextColor(fg)
        tvStatus.text = text

        findViewById<MaterialButton>(R.id.btn_start).isEnabled = !running
        findViewById<MaterialButton>(R.id.btn_stop).isEnabled = running

        // Muat dashboard saat pertama kali berjalan, atau saat server baru
        // saja berubah berhenti -> berjalan (halaman yang keburu dimuat saat
        // server belum siap bisa macet di "Loading...").
        if (running && currentTab == TAB_DASHBOARD && (!webviewLoadedOnce || !lastRunning)) {
            loadDashboard()
        }
        if (!running && currentTab == TAB_DASHBOARD) {
            tvWebError.visibility = View.VISIBLE
        }
        lastRunning = running
    }

    private fun refreshLog() {
        val content = RouterFiles.readTail()
        tvLog.text = content ?: getString(R.string.log_hint)
        if (cbAutoscroll.isChecked) {
            scrollLog.post { scrollLog.fullScroll(View.FOCUS_DOWN) }
        }
    }

    // ------------------------------------------------------------------
    // Izin
    // ------------------------------------------------------------------

    private fun requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    val intent = Intent(
                        Settings_ACTION_MANAGE_APP_ALL_FILES,
                        Uri.parse("package:$packageName")
                    )
                    storagePermissionLauncher.launch(intent)
                } catch (_: Exception) {
                    try {
                        storagePermissionLauncher.launch(
                            Intent(Settings_ACTION_MANAGE_ALL_FILES)
                        )
                    } catch (_: Exception) {
                        // Tidak ada layar pengaturan yang cocok
                    }
                }
            }
        } else {
            val needed = arrayOf(
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ).filter {
                ContextCompat.checkSelfPermission(this, it) !=
                    PackageManager.PERMISSION_GRANTED
            }
            if (needed.isNotEmpty()) {
                runtimePermsLauncher.launch(needed.toTypedArray())
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                runtimePermsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    // ------------------------------------------------------------------
    // Util
    // ------------------------------------------------------------------

    private fun copyToClipboard(toastMessage: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("9Router", text))
        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
    }

    private fun lanIpAddress(): String? = try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        var found: String? = null
        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            val addresses = ni.inetAddresses
            while (addresses.hasMoreElements()) {
                val addr = addresses.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    found = addr.hostAddress
                }
            }
        }
        found
    } catch (_: Exception) {
        null
    }

    companion object {
        private const val TAB_DASHBOARD = 0
        private const val TAB_LOG = 1
        private const val TAB_GUIDE = 2

        private const val Settings_ACTION_MANAGE_APP_ALL_FILES =
            "android.settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION"
        private const val Settings_ACTION_MANAGE_ALL_FILES =
            "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION"
    }
}
