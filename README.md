# 9Router Mobile

Aplikasi Android (Kotlin native) untuk menjalankan **[9Router](https://github.com/decolua/9router)** — AI gateway/proxy lokal (dashboard `http://localhost:20128`) — langsung di perangkat Android.

Aplikasi ini bekerja melalui **engine Termux**: 9Router Mobile mengirim perintah ke Termux (intent `RUN_COMMAND`), Termux memasang Node.js + paket `9router`, menjalankan servernya di latar belakang, dan aplikasi menampilkan **dashboard 9router di WebView**, **log live**, **notifikasi status**, serta tombol **salin endpoint** siap pakai.

```
┌────────────────────┐  RUN_COMMAND   ┌──────────┐  npm i -g 9router  ┌───────────────┐
│  9Router Mobile    │ ─────────────► │  Termux  │ ─────────────────► │ node 9router  │
│  (APK)             │                │          │                    │ (background)  │
└─────────┬──────────┘                └────┬─────┘                    └──────┬────────┘
          │  WebView dashboard             │ termux-wake-lock                │ :20128
          ▼                                ▼                                 ▼
   http://127.0.0.1:20128/dashboard   + log → /sdcard/9router/9router.log → API /v1
```

## Fitur

| Fitur | Keterangan |
| --- | --- |
| MULAI / BERHENTI | Satu tombol; install Node.js + 9router otomatis (idempoten) lalu jalankan server |
| Dashboard WebView | Menampilkan dashboard 9router (`/dashboard`) di dalam aplikasi |
| Log live | Viewer `/sdcard/9router/9router.log` dengan auto-scroll, bersihkan, dan bagikan |
| Notifikasi status | Foreground service memantau port 20128 dan menampilkan status di status bar |
| Salin endpoint | Salin cepat `http://127.0.0.1:20128/v1` (lokal) dan `http://<IP-LAN>:20128/v1` |
| Panduan di dalam app | Tab Panduan berisi langkah + tombol salin perintah setup Termux |

## Persyaratan

- Android 8.0 (API 26) atau lebih baru
- **Termux** versi F-Droid atau GitHub — *jangan* versi Play Store (kedaluwarsa, tanpa `RUN_COMMAND` terbaru)
- Penyimpanan kosong ± 500 MB–1 GB (Node.js + dependensi 9router)
- Koneksi internet untuk `npm install` pertama kali

## Instalasi pertama kali

1. **Pasang APK 9Router Mobile** (build lewat GitHub Actions — lihat di bawah — atau Android Studio).
2. **Pasang Termux** dari [F-Droid](https://f-droid.org/packages/com.termux/) atau [GitHub releases](https://github.com/termux/termux-app/releases).
3. Buka **Termux**, jalankan:
   ```
   termux-setup-storage
   ```
   → pilih **Izinkan** saat dialog muncul.
4. Masih di Termux, jalankan (satu baris):
   ```
   mkdir -p ~/.termux && printf 'allow-external-apps=true\n' >> ~/.termux/termux.properties && termux-reload-settings
   ```
   Ini membuat Termux mengizinkan 9Router Mobile mengirim perintah (`allow-external-apps`).
5. Buka **9Router Mobile → tab Dashboard → tekan MULAI 9ROUTER**.
   - Pertama kali: memasang Node.js LTS + `npm install -g 9router` (beberapa menit).
   - Pantau progres di **tab Log**; ketika status menjadi **BERJALAN**, dashboard muncul otomatis.
6. (Disarankan) **Pengaturan → Aplikasi → Termux → Baterai → Tanpa batasan**, dan jangan swipe-close Termux agar server tetap hidup.

## Menggunakan endpoint

Setelah server berjalan, pakai di tool AI apa pun yang mendukung API OpenAI-compatible:

| Pengaturan | Nilai |
| --- | --- |
| Endpoint / Base URL | `http://127.0.0.1:20128/v1` |
| API Key | Salin dari dashboard 9router |
| Contoh model | `kr/claude-sonnet-4.5` (lihat daftar model di dashboard) |

Endpoint LAN (`http://<IP-Wi-Fi>:20128/v1`) hanya berlaku bila server mengikat `0.0.0.0`; secara bawaan 9router mengikat localhost saja.

## Build via GitHub Actions

### APK debug (otomatis tiap push)

1. Push repositori ini ke GitHub.
2. Buka tab **Actions** → workflow *Build APK (Debug)* → tunggu selesai.
3. Unduh artifact **9Router-Mobile-debug-apk**.

### APK release signed (saat push tag `v*`)

```bash
git tag v1.0.0
git push origin v1.0.0
```

Workflow *Release APK* akan membangun dan membuat GitHub Release berisi APK bertanda tangan.

#### (Opsional) Menyiapkan keystore untuk release

Bila tidak ada keystore, APK release otomatis ditandatangani kunci debug (tetap bisa dipasang untuk uji). Untuk rilis resmi:

```bash
# 1. Buat keystore (sekali saja, simpan baik-baik!)
keytool -genkeypair -v -keystore keystore.jks \
  -alias 9router -keyalg RSA -keysize 2048 -validity 10000

# 2. Ubah ke base64
base64 -w0 keystore.jks > keystore.b64        # Linux
base64 -i keystore.jks -o keystore.b64        # macOS

# 3. Simpan 4 secret di GitHub: Settings → Secrets and variables → Actions
#    KEYSTORE_BASE64   : isi file keystore.b64
#    KEYSTORE_PASSWORD : password keystore
#    KEY_ALIAS         : 9router
#    KEY_PASSWORD      : password key
```

> File `keystore.jks` sudah masuk `.gitignore` — jangan pernah commit keystore asli.

## Build lokal

```bash
# Dengan Android Studio: buka folder ini sebagai proyek, lalu Run ▶

# Atau lewat terminal:
./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # APK release
```

Versi toolchain: JDK 17 · Gradle 8.7 · AGP 8.4.2 · Kotlin 1.9.24 · compileSdk 34 · minSdk 26.

## Struktur proyek

```
9Router-Mobile/
├── .github/workflows/
│   ├── android-debug.yml          # Build APK debug tiap push
│   └── android-release.yml        # APK release + GitHub Release saat tag v*
├── app/
│   ├── build.gradle.kts           # Konfigurasi modul + signing release via env
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/9r-helper.sh    # Script pembantu (disalin app ke /sdcard/9router)
│       ├── java/com/ninerouter/mobile/
│       │   ├── MainActivity.kt    # 3 tab: Dashboard / Log / Panduan
│       │   ├── TermuxBridge.kt    # Intent RUN_COMMAND ke Termux
│       │   ├── StatusMonitor.kt   # Probe HTTP localhost:20128
│       │   ├── MonitorService.kt  # Notifikasi status (foreground service)
│       │   └── RouterFiles.kt     # Script + log di /sdcard/9router
│       └── res/                   # Layout, strings (Indonesia), ikon, tema
├── gradle/wrapper/                # Gradle wrapper
├── termux/
│   ├── 9r-helper.sh               # Script pembantu manual (install/start/stop/status)
│   └── shortcuts/                 # Shortcut layar utama via Termux:Widget
└── README.md
```

## Pemakaian manual lewat Termux (tanpa app)

Script `termux/9r-helper.sh` bisa dipakai langsung:

```bash
cp termux/9r-helper.sh ~ && chmod +x ~/9r-helper.sh
~/9r-helper.sh install    # pasang node + 9router
~/9r-helper.sh start      # jalankan server (background)
~/9r-helper.sh status     # cek status
~/9r-helper.sh stop       # hentikan
```

## Shortcut di layar utama (tanpa aplikasi)

9router dapat dijalankan/dihentikan langsung dari **ikon di layar utama** memakai **Termux:Widget** — tanpa membuka aplikasi 9Router Mobile maupun Termux.

1. Pasang **Termux:Widget** dari sumber yang **sama** dengan Termux Anda (tanda tangan APK harus cocok):
   - F-Droid: <https://f-droid.org/packages/com.termux.widget/>
   - GitHub: <https://github.com/termux/termux-widget/releases>
2. Di Termux, jalankan satu baris berikut untuk memasang 3 script shortcut dari repo ini ke `~/.shortcuts/tasks/`:

   ```bash
   curl -fsSL "https://raw.githubusercontent.com/afiashidqia89-ops/Xtools/main/termux/shortcuts/install-shortcuts.sh" -o is.sh && bash is.sh && rm is.sh
   ```

3. Di layar utama: tekan lama area kosong → **Widget** → **Termux:Widget** → seret widget **Shortcuts** → pilih **9router-mulai**. Ulangi untuk **9router-berhenti** dan **9router-dashboard**.
4. Tekan ikonnya — script jalan di latar belakang dan hasilnya muncul sebagai notifikasi singkat (tanpa jendela terminal).

| Shortcut | Fungsi |
| --- | --- |
| `9router-mulai` | Wake-lock + `9router --tray --skip-update` di latar belakang (tetap hidup terus) |
| `9router-berhenti` | Matikan proses server + lepaskan wake-lock |
| `9router-dashboard` | Buka `http://127.0.0.1:20128/dashboard` di browser |

Agar server benar-benar hidup terus: **Pengaturan → Aplikasi → Termux → Baterai → Tanpa batasan**, dan jangan swipe-close Termux. Untuk menyala otomatis saat HP dihidupkan, pasang **Termux:Boot** lalu salin script yang sama ke `~/.termux/boot/`.

## Troubleshooting

| Gejala | Penyebab & solusi |
| --- | --- |
| Tombol MULAI tidak bereaksi | Izin `allow-external-apps=true` belum aktif di Termux (langkah 4 panduan). Cek juga Termux benar-benar terpasang. |
| Log menulis `mkdir: cannot create directory` | `termux-setup-storage` belum dijalankan di Termux, atau izin "Semua file" belum diberikan ke 9Router Mobile. |
| Status lama BERHENTI padahal tombol sudah ditekan | Pertama kali memang lama (unduh Node.js + dependensi). Pantau tab Log. Cek Termux tidak dimatikan sistem (matikan optimasi baterai). |
| Server mati sendiri | Termux di-swipe/dimatikan oleh sistem. Aktifkan `termux-wake-lock` (otomatis saat start), matikan optimasi baterai Termux. |
| `EADDRINUSE` / port dipakai | Jalankan `~/9r-helper.sh stop` di Termux lalu MULAI lagi. |
| Dashboard putih/error di WebView | Server masih booting. Tekan tombol muat ulang setelah status BERJALAN. |
| Endpoint LAN tidak bisa diakses dari PC | Normal — 9router bawaan mengikat localhost. Pakai endpoint lokal di perangkat. |

## Catatan keamanan

- Server 9router dan API key hanya hidup di perangkat Anda; API key disimpan oleh 9router sendiri (dashboard), aplikasi ini tidak menyimpan kredensial apa pun.
- Izin **All files access** dipakai hanya untuk folder `/sdcard/9router` (script + log).
- Jangan membuka port 20128 ke internet publik tanpa proteksi.

## Lisensi

MIT — lihat [LICENSE](LICENSE). 9Router sendiri adalah proyek terpisah milik [decolua/9router](https://github.com/decolua/9router).
