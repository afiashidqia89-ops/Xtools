# Oprek Tab (Redmi Pad 10.6)

## Build lewat GitHub
1. Buat repo baru, upload semua isi folder ini (termasuk folder `.github`).
2. Tab **Actions** -> workflow **Build APK** jalan otomatis (atau Run workflow).
3. Selesai -> buka run -> **Artifacts** -> unduh `OprekTab-debug-apk`, ekstrak, install `app-debug.apk`.

## Izin (sekali saja)
Aktifkan USB debugging di tab, sambungkan ke PC, lalu:

    adb shell pm grant com.oprek.tab android.permission.WRITE_SECURE_SETTINGS

Di dalam app, beri juga izin "Ubah setting sistem" dan "Overlay" lewat tombol di kartu pertama.
