#!/data/data/com.termux/files/usr/bin/bash
# ==============================================================
# Shortcut layar utama (Termux:Widget): buka dashboard 9router
# Tanpa aplikasi 9Router Mobile. Letakkan di ~/.shortcuts/tasks/
# ==============================================================
set -u
export PATH="/data/data/com.termux/files/usr/bin:$PATH"

if command -v termux-open-url >/dev/null 2>&1; then
  termux-open-url "http://127.0.0.1:20128/dashboard"
elif command -v xdg-open >/dev/null 2>&1; then
  xdg-open "http://127.0.0.1:20128/dashboard"
else
  echo "Gagal membuka browser. Buka manual:"
  echo "  http://127.0.0.1:20128/dashboard"
fi
