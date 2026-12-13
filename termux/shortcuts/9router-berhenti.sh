#!/data/data/com.termux/files/usr/bin/bash
# ==============================================================
# Shortcut layar utama (Termux:Widget): BERHENTI 9router
# Tanpa aplikasi 9Router Mobile. Letakkan di ~/.shortcuts/tasks/
# ==============================================================
set -u
export PATH="/data/data/com.termux/files/usr/bin:$PATH"

command -v curl >/dev/null 2>&1 || pkg install -y curl >/dev/null 2>&1 || true

alive() {
  code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 \
    http://127.0.0.1:20128/ 2>/dev/null)"
  [ -n "$code" ] && [ "$code" != "000" ]
}

if ! alive; then
  echo "9router memang tidak sedang berjalan"
  command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock
  exit 0
fi

# Matikan proses server (pola sama dengan 9r-helper.sh)
pkill -f 'usr/bin/9router' 2>/dev/null || true
pkill -f 'node .*9router' 2>/dev/null || true
sleep 1
if alive; then
  pkill -9 -f 'usr/bin/9router' 2>/dev/null || true
  pkill -9 -f 'node .*9router' 2>/dev/null || true
  sleep 1
fi

command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock

if alive; then
  echo "Server masih merespon - tekan shortcut BERHENTI sekali lagi"
else
  echo "9router DIHENTIKAN"
fi
