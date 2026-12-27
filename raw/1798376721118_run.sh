#!/system/bin/sh
echo "'##:::'##::'######::'########::'##::::'##:
 ##::'##::'##... ##: ##.... ##: ##:::: ##:
 ##:'##::: ##:::..:: ##:::: ##: ##:::: ##:
 #####:::: ##::::::: ########:: ##:::: ##:
 ##. ##::: ##::::::: ##.....::: ##:::: ##:
 ##:. ##:: ##::: ##: ##:::::::: ##:::: ##:
 ##::. ##:. ######:: ##::::::::. #######::
..::::..:::......:::..::::::::::.......:::"
CPU_BIN="/data/local/tmp/kcpu"

# Hapus binary lama
if [ -f "$CPU_BIN" ]; then
    echo "[INFO] Removing old binary..."
    rm -rf "$CPU_BIN"
fi

# Copy binary baru
echo "[INFO] Copying new binary..."
if cp /sdcard/ckpu_tweak/kcpu "$CPU_BIN"; then
    echo "[OK] Binary copied successfully."
else
    echo "[ERROR] Failed to copy binary!"
    exit 1
fi

# Set permission
echo "[INFO] Setting permission..."
chmod 755 "$CPU_BIN"

# Cek apakah sudah jalan
if pgrep -f "$CPU_BIN" > /dev/null; then
    echo "[INFO] KCPU is already running."
else
    echo "[INFO] Running KCPU..."
    "$CPU_BIN" &
    echo "[OK] KCPU started."
fi