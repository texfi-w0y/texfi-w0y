#!/usr/bin/env bash
# Расход w0y на подключённом телефоне: время процессора процесса (мс за минуту)
# и сколько кадров нарисовано за окно. Процессор — главный потребитель, который
# зависит от приложения; кадры на неподвижном экране — пустая трата.
#
#   tools/energy.sh [секунд на сценарий, по умолчанию 60]
#
# Перед запуском: сборка bench установлена, в очереди есть трек, экран разблокирован.
# Координаты — под Pixel 9a (1080x2424) и вид almost.
set -u
ADB=${ADB:-/home/mista/toolchain/android-sdk/platform-tools/adb}
PKG=${PKG:-com.texfi.w0y.bench}
ACT=$PKG/com.texfi.w0y.MainActivity
WIN=${1:-60}
PLAY_X=828; PLAY_Y=2030      # Play/пауза в мини-плеере
TITLE_X=320; TITLE_Y=2030    # название в мини-плеере, открывает плеер

ticks() {  # utime+stime всех процессов пакета, в тиках по 10 мс
  local sum=0
  for pid in $($ADB shell pidof $PKG); do
    local t; t=$($ADB shell cat /proc/$pid/stat | awk '{print $14+$15}')
    sum=$((sum + t))
  done
  echo $sum
}
frames() { $ADB shell dumpsys gfxinfo $PKG | awk -F: '/Total frames rendered/{gsub(/ /,"",$2); print $2; exit}'; }
playing() { $ADB shell dumpsys media_session | grep -A12 "package=$PKG" | grep -q "state=PLAYING"; }

measure() {
  local label=$1
  $ADB shell dumpsys gfxinfo $PKG reset >/dev/null
  local t0; t0=$(ticks)
  sleep "$WIN"
  local t1 f; t1=$(ticks); f=$(frames)
  printf '%-28s cpu=%5d мс/мин  кадров=%s\n' "$label" $(( (t1 - t0) * 10 * 60 / WIN )) "${f:-?}"
}
ensure_play() { playing || { $ADB shell cmd media_session dispatch play; sleep 3; }; playing || echo "!! не играет"; }
ensure_pause() { playing && { $ADB shell cmd media_session dispatch pause; sleep 2; }; playing && echo "!! не на паузе"; }
front() { $ADB shell input keyevent KEYCODE_WAKEUP; $ADB shell am start -n $ACT >/dev/null 2>&1; sleep 3; }

# Экран выключаем только в конце: защищённую блокировку adb не снимет.
front
ensure_play
measure "играет, главная"
$ADB shell input tap $TITLE_X $TITLE_Y; sleep 3
measure "играет, плеер"
$ADB shell input keyevent KEYCODE_BACK; sleep 2
$ADB shell input keyevent KEYCODE_HOME; sleep 3
measure "играет, в фоне"
ensure_pause
measure "пауза, в фоне"
front
measure "пауза, главная"
# OFF=0 — без выключения экрана: после него телефон надо разблокировать руками.
[ "${OFF:-1}" = 1 ] || { ensure_pause; exit 0; }
$ADB shell input keyevent KEYCODE_SLEEP; sleep 5
measure "пауза, экран выключен"
ensure_play
measure "играет, экран выключен"
ensure_pause
