#!/data/data/com.termux/files/usr/bin/bash
# ==============================================================
# 9r-helper.sh - pembantu 9Router untuk Android (Termux)
# Dipasang otomatis oleh aplikasi 9Router Mobile ke /sdcard/9router/
# dan dijalankan dari home Termux.
#
# Pemakaian:
#   ./9r-helper.sh install   -> pasang Node.js + 9router (idempoten)
#   ./9r-helper.sh start     -> jalankan server 9router (latar belakang)
#   ./9r-helper.sh stop      -> hentikan server
#   ./9r-helper.sh status    -> cek apakah port 20128 hidup
#
# Log server: /sdcard/9router/9router.log
# ==============================================================
set -u

DIR="/sdcard/9router"
LOG="$DIR/9router.log"
PIDFILE="$DIR/9router.pid"
TAG="[9router]"

# Fallback bila penyimpanan eksternal belum bisa ditulis
if ! mkdir -p "$DIR" 2>/dev/null; then
  DIR="$HOME/.9router"
  LOG="$DIR/9router.log"
  PIDFILE="$DIR/9router.pid"
  mkdir -p "$DIR"
fi

log() { echo "$TAG $*"; }

probe() {
  curl -s -o /dev/null -w '%{http_code}' --max-time 4 \
    http://127.0.0.1:20128/ 2>/dev/null
}

is_running() {
  local code
  code="$(probe)"
  [ -n "$code" ] && [ "$code" != "000" ]
}

cmd_install() {
  log "Memeriksa Node.js ..."
  if command -v node >/dev/null 2>&1 && node -v >/dev/null 2>&1; then
    log "Node $(node -v) siap"
  else
    # Node belum ada ATAU rusak (mis. "cannot locate symbol" karena libc++ lama).
    # Perbarui seluruh paket Termux dulu agar pustaka cocok dengan Node terbaru.
    log "Memperbarui seluruh paket Termux (bisa 5-15 menit) ..."
    pkg update -y >>"$LOG" 2>&1 || true
    DEBIAN_FRONTEND=noninteractive pkg upgrade -y \
      -o Dpkg::Options::="--force-confold" >>"$LOG" 2>&1 || true
    log "Memasang Node.js LTS (bisa beberapa menit) ..."
    if command -v node >/dev/null 2>&1; then
      # node ada tapi rusak -> pasang ulang paketnya
      pkg reinstall -y nodejs-lts >>"$LOG" 2>&1 \
        || { log "ERROR: gagal memasang ulang Node.js - lihat detail di log bawah"; exit 1; }
    else
      pkg install -y nodejs-lts >>"$LOG" 2>&1 \
        || { log "ERROR: gagal memasang Node.js - lihat detail di log bawah"; exit 1; }
    fi
    node -v >/dev/null 2>&1 \
      || { log "ERROR: Node terpasang tetapi tidak bisa dijalankan. Coba: termux-change-repo lalu pkg reinstall -y nodejs-lts"; exit 1; }
    log "Node $(node -v) siap"
  fi
  log "Memasang / memperbarui paket 9router via npm ..."
  # npm baru (2026) memblokir skrip postinstall secara default; izinkan
  # khusus untuk 9router (postinstall menyiapkan runtime sqlite). Bila
  # npm lama tidak mengenal flag ini, lanjut tanpa flag.
  npm install -g --allow-scripts=9router 9router >>"$LOG" 2>&1 \
    || npm install -g 9router >>"$LOG" 2>&1 \
    || { log "ERROR: gagal memasang 9router - lihat detail di log bawah"; exit 1; }
  log "INSTALL_SELESAI"
}

cmd_start() {
  if is_running; then
    log "Server sudah berjalan di http://127.0.0.1:20128"
    exit 0
  fi
  if ! command -v 9router >/dev/null 2>&1; then
    log "9router belum terpasang - menjalankan install dulu ..."
    cmd_install
  fi
  command -v termux-wake-lock >/dev/null 2>&1 && termux-wake-lock
  # --tray: mode latar belakang resmi 9router (abaikan SIGHUP, tanpa menu
  # interaktif). Tanpa ini, launcher membuka menu TUI dan mati saat sesi
  # Termux ditutup, sehingga ikut mematikan server.
  log "Menjalankan 9router di latar belakang (mode tray) ..."
  nohup 9router --tray --skip-update >>"$LOG" 2>&1 &
  echo $! > "$PIDFILE"
  disown 2>/dev/null || true
  sleep 3
  if is_running; then
    log "START_OK - dashboard: http://127.0.0.1:20128/dashboard (API: /v1)"
  else
    log "Server belum merespon (masih booting). Tunggu 30-90 detik lalu cek lagi."
  fi
}

cmd_stop() {
  if [ -f "$PIDFILE" ]; then
    kill "$(cat "$PIDFILE")" 2>/dev/null || true
    rm -f "$PIDFILE"
  fi
  pkill -f 'usr/bin/9router' 2>/dev/null || true
  pkill -f 'node .*9router' 2>/dev/null || true
  command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock
  sleep 1
  if is_running; then
    log "Server masih merespon - coba jalankan stop sekali lagi."
  else
    log "STOP_OK"
  fi
}

cmd_status() {
  if is_running; then
    log "STATUS: BERJALAN"
  else
    log "STATUS: BERHENTI"
  fi
}

case "${1:-}" in
  install) cmd_install ;;
  start)   cmd_start ;;
  stop)    cmd_stop ;;
  status)  cmd_status ;;
  *)
    echo "Pemakaian: $0 {install|start|stop|status}"
    exit 1
    ;;
esac
