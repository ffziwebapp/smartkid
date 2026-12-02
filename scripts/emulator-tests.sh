#!/usr/bin/env bash
# Uji SMARTKID di emulator Android (dijalankan oleh GitHub Actions).
# 1) Instrumented test: alur UI lengkap + notifikasi & tombol aksinya.
# 2) Uji sistem: notifikasi saat aplikasi DITUTUP, saat HEMAT BATERAI + DOZE, dan setelah RESTART.
set -u
API="${1:-unknown}"
OUT="emulator-results"
mkdir -p "$OUT"
REPORT="$OUT/hasil-api$API.txt"
PKG=com.smartkid.app.debug
APK=app/build/outputs/apk/debug/app-debug.apk
FAILS=0

log() { echo "[$(date -u +%H:%M:%S)] $*" | tee -a "$REPORT"; }
result() { # nama, status
  if [ "$2" = "PASS" ]; then log "✅ PASS  $1"; else log "❌ FAIL  $1"; FAILS=$((FAILS + 1)); fi
}

log "=== SMARTKID uji emulator API $API ==="
adb shell getprop ro.build.version.release | xargs -I{} echo "Android {}" | tee -a "$REPORT"
adb shell settings put global window_animation_scale 0 || true

# ---------------------------------------------------------------- 1. Instrumented
log "--- Instrumented test (UI + notifikasi + tombol aksi) ---"
if ./gradlew --no-daemon connectedDebugAndroidTest > "$OUT/connected-api$API.log" 2>&1; then
  result "Instrumented test (UiSmokeTest, NotificationFlowTest)" PASS
else
  result "Instrumented test (UiSmokeTest, NotificationFlowTest)" FAIL
  grep -E "FAILED|AssertionError|Exception|Timeout" "$OUT/connected-api$API.log" | head -40 | tee -a "$REPORT"
fi
cp -r app/build/outputs/androidTest-results "$OUT/androidTest-results-api$API" 2>/dev/null || true

# ---------------------------------------------------------------- 2. Uji sistem
log "--- Uji sistem (aplikasi ditutup / hemat baterai / restart) ---"
adb install -r "$APK" >> "$REPORT" 2>&1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null || true
# Seperti pemakaian nyata: aplikasi dibuka sekali setelah dipasang, lalu ditinggal ke layar utama.
adb shell am start -W -n "$PKG/com.smartkid.app.MainActivity" >> "$REPORT" 2>&1
sleep 5
adb shell input keyevent 3
sleep 2
log "   standby bucket: $(adb shell am get-standby-bucket $PKG 2>/dev/null | tr -d '\r')"

seed() { # judul, menit
  adb shell am broadcast --include-stopped-packages -n "$PKG/com.smartkid.app.DebugHookReceiver" \
    -a com.smartkid.app.debug.SEED --ei minutes "$2" --es title "$1" >> "$REPORT" 2>&1
  sleep 4
}
has_notif() { adb shell dumpsys notification --noredact 2>/dev/null | grep -q "$1"; }
app_check() { adb shell am broadcast -n "$PKG/com.smartkid.app.DebugHookReceiver" -a com.smartkid.app.debug.CHECK 2>/dev/null | grep -o 'ACTIVE\[[^]]*\]'; }
diag() { # judul
  log "   [diagnosis] alarm SMARTKID terpasang: $(adb shell dumpsys alarm | grep -c "$PKG")"
  log "   [diagnosis] dumpsys notification baris paket: $(adb shell dumpsys notification --noredact | grep -c "$PKG")"
  adb shell dumpsys notification --noredact | grep -A3 "android.title" | grep -i "uji" | head -5 >> "$REPORT" 2>&1
  log "   [diagnosis] notifikasi aktif menurut aplikasi: $(app_check)"
  adb logcat -d -s SmartKidReceiver:I SmartKidAlarm:I SMARTKID_TEST:I AndroidRuntime:E | tail -25 >> "$REPORT" 2>&1
}
wait_notif() { # judul, batas detik
  local t=0
  while [ $t -lt "$2" ]; do
    if has_notif "$1"; then log "   notifikasi '$1' muncul setelah ${t}s menunggu"; return 0; fi
    sleep 5; t=$((t + 5))
  done
  return 1
}
kill_app() {
  adb shell am kill $PKG
  sleep 2
  if adb shell pidof $PKG > /dev/null 2>&1; then log "   (proses aplikasi masih hidup)"; else log "   proses aplikasi sudah tidak berjalan"; fi
}

# Pengaturan yang dianjurkan aplikasi: SMARTKID dikecualikan dari optimasi baterai
# (sama dengan menekan "Atur optimasi baterai" -> Izinkan di layar Pengaturan pengingat).
adb shell dumpsys deviceidle whitelist +$PKG >> "$REPORT" 2>&1
log "   optimasi baterai: SMARTKID dikecualikan (whitelist)"

state_diag() {
  log "   [kondisi] bucket=$(adb shell am get-standby-bucket $PKG 2>/dev/null | tr -d '\r') low_power=$(adb shell settings get global low_power | tr -d '\r') deep=$(adb shell dumpsys deviceidle get deep | tr -d '\r')"
}
alarm_diag() {
  adb shell dumpsys alarm | grep -iE -B1 -A4 "smartkid" | grep -iE "RTC|when|pending|defer|smartkid|battery" | head -20 >> "$REPORT" 2>&1
}

# A. Aplikasi ditutup
log "A. Notifikasi saat aplikasi ditutup"
seed UJI_TUTUP 2
kill_app
state_diag
if wait_notif UJI_TUTUP 200; then result "Notifikasi muncul saat aplikasi ditutup" PASS; else state_diag; alarm_diag; diag; result "Notifikasi muncul saat aplikasi ditutup" FAIL; fi

# B. Restart HP (alarm hilang saat reboot, harus dipasang ulang oleh BOOT_COMPLETED)
log "B. Notifikasi setelah HP restart (aplikasi tidak dibuka)"
seed UJI_REBOOT 6
BOOT_START=$(date +%s)
adb reboot
adb wait-for-device
for i in $(seq 1 120); do
  if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
  sleep 3
done
log "   boot selesai dalam $(( $(date +%s) - BOOT_START ))s"
adb shell input keyevent 82 || true
sleep 20
state_diag
if wait_notif UJI_REBOOT 480; then result "Notifikasi muncul setelah restart" PASS; else state_diag; alarm_diag; diag; result "Notifikasi muncul setelah restart" FAIL; fi

battery_saver_on() {
  adb shell dumpsys battery unplug
  adb shell settings put global low_power 1
  adb shell cmd power set-mode 1 > /dev/null 2>&1 || true
}
battery_saver_off() {
  adb shell dumpsys deviceidle unforce >> "$REPORT" 2>&1
  adb shell cmd power set-mode 0 > /dev/null 2>&1 || true
  adb shell settings put global low_power 0
  adb shell dumpsys battery reset
  adb shell input keyevent 224 || true
}

# C. Hemat baterai + Doze (dengan pengaturan yang dianjurkan)
log "C. Notifikasi saat mode hemat baterai + Doze (SMARTKID tidak dibatasi baterai)"
battery_saver_on
seed UJI_HEMAT 2
kill_app
adb shell dumpsys deviceidle enable >> "$REPORT" 2>&1
adb shell input keyevent 223 || true
adb shell dumpsys deviceidle force-idle >> "$REPORT" 2>&1
state_diag
if wait_notif UJI_HEMAT 200; then result "Notifikasi muncul saat hemat baterai + Doze" PASS; else state_diag; alarm_diag; diag; result "Notifikasi muncul saat hemat baterai + Doze" FAIL; fi
battery_saver_off

# D. Informasi saja: hemat baterai TANPA pengecualian optimasi baterai (pengaturan bawaan HP)
log "D. [INFO] Hemat baterai + Doze TANPA pengecualian optimasi baterai"
adb shell dumpsys deviceidle whitelist -$PKG >> "$REPORT" 2>&1
battery_saver_on
seed UJI_TANPAWL 2
kill_app
adb shell input keyevent 223 || true
adb shell dumpsys deviceidle force-idle >> "$REPORT" 2>&1
if wait_notif UJI_TANPAWL 200; then log "ℹ️  INFO  tanpa pengecualian baterai: notifikasi TETAP muncul"; else log "ℹ️  INFO  tanpa pengecualian baterai: notifikasi DITAHAN sistem (karena itu aplikasi memandu pengguna mengatur baterai)"; fi
battery_saver_off
adb shell dumpsys deviceidle whitelist +$PKG >> "$REPORT" 2>&1
adb logcat -d -s SmartKidReceiver:I SmartKidAlarm:I SMARTKID_TEST:I | tail -20 >> "$REPORT" 2>&1

# ---------------------------------------------------------------- Ringkasan
log "--- Crash log ---"
adb logcat -d -b crash | tail -50 >> "$REPORT" 2>&1 || true
log "=== Selesai: $FAILS kegagalan ==="
[ $FAILS -eq 0 ]
