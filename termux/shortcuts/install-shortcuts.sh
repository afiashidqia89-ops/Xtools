#!/data/data/com.termux/files/usr/bin/bash
# ==============================================================
# Memasang shortcut 9router untuk Termux:Widget
# Menyalin 3 script dari repo ini ke ~/.shortcuts/tasks/
# Jalankan di Termux:
#   curl -fsSL "<url-repo>/termux/shortcuts/install-shortcuts.sh" -o is.sh \
#     && bash is.sh && rm is.sh
# ==============================================================
set -e
export PATH="/data/data/com.termux/files/usr/bin:$PATH"

BASE="https://raw.githubusercontent.com/afiashidqia89-ops/Xtools/main/termux/shortcuts"
DEST="$HOME/.shortcuts/tasks"

mkdir -p "$DEST"
command -v curl >/dev/null 2>&1 || pkg install -y curl
command -v pkill >/dev/null 2>&1 || pkg install -y procps

for f in 9router-mulai.sh 9router-berhenti.sh 9router-dashboard.sh; do
  curl -fsSL "$BASE/$f" -o "$DEST/$f"
  chmod +x "$DEST/$f"
  echo "OK: $DEST/$f"
done

echo
echo "SELESAI. Sekarang di layar utama Android:"
echo "  1. Tekan lama area kosong -> Widget -> Termux:Widget"
echo "  2. Seret widget 'Shortcuts' -> pilih '9router-mulai'"
echo "  3. Ulangi untuk '9router-berhenti' dan '9router-dashboard'"
echo
echo "Tekan ikonnya untuk menjalankan. Hasil muncul sebagai notifikasi."
