#!/data/data/com.termux/files/usr/bin/bash
# ==============================================================
# Shortcut layar utama (Termux:Widget): MULAI 9router
# Tanpa aplikasi 9Router Mobile. Letakkan di ~/.shortcuts/tasks/
# Log server: /sdcard/9router/9router.log
# ==============================================================
set -u
export PATH="/data/data/com.termux/files/usr/bin:$PATH"

LOG="/sdcard/9router/9router.log"
[ -w /sdcard ] 2>/dev/null || LOG="$HOME/.9router/9router.log"
mkdir -p "$(dirname "$LOG")"

command -v curl >/dev/null 2>&1 || pkg install -y curl >/dev/null 2>&1 || true

alive() {
  code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 \
    http://127.0.0.1:20128/ 2>/dev/null)"
  [ -n "$code" ] && [ "$code" != "000" ]
}

if alive; then
  echo "9router SUDAH BERJALAN - dashboard: http://127.0.0.1:20128/dashboard"
  exit 0
fi

if ! command -v 9router >/dev/null 2>&1; then
  echo "9router belum terpasang. Jalankan dulu di Termux:"
  echo "  npm install -g --allow-scripts=9router 9router"
  exit 1
fi

command -v termux-wake-lock >/dev/null 2>&1 && termux-wake-lock

# --tray: mode latar belakang resmi 9router (tetap hidup saat sesi ditutup)
nohup 9router --tray --skip-update >>"$LOG" 2>&1 &
disown 2>/dev/null || true
sleep 4

if alive; then
  echo "9router DIMULAI - dashboard: http://127.0.0.1:20128/dashboard"
else
  echo "Server belum merespon (mungkin masih booting, tunggu 30-90 detik)."
  echo "Cek log:  tail -30 \"$LOG\""
fi
