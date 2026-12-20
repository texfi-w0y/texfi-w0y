#!/usr/bin/env bash
# Расход w0y с выключенным экраном, пока играет музыка: как в дороге.
#
#   tools/energy_off.sh [секунд, по умолчанию 300]
#
# Батарейная статистика Android считается как без провода (battery unplug), иначе по USB
# она ничего не копит. Плюс время процессора по потокам. После — экран останется
# заблокированным: защищённую блокировку adb не снимает.
set -u
ADB=${ADB:-/home/mista/toolchain/android-sdk/platform-tools/adb}
PKG=${PKG:-com.texfi.w0y.bench}
WIN=${1:-300}

playing() { $ADB shell dumpsys media_session | grep -A12 "package=$PKG" | grep -q "state=PLAYING"; }
playing || { $ADB shell cmd media_session dispatch play; sleep 4; }
playing || { echo "!! не играет"; exit 1; }

P=$($ADB shell pidof $PKG)
snap() {
  $ADB shell "for t in /proc/$P/task/*; do echo \${t##*/} \$(cat \$t/stat | sed 's/.*) //' | awk '{print \$12+\$13}') \$(cat \$t/comm | tr ' ' _); done" | sort
}

$ADB shell dumpsys battery unplug
$ADB shell dumpsys batterystats --reset >/dev/null
$ADB shell input keyevent KEYCODE_SLEEP
sleep 3
a=$(mktemp); b=$(mktemp)
snap >"$a"
sleep "$WIN"
snap >"$b"
playing || echo "!! музыка остановилась во время замера"

echo "== процессор по потокам за ${WIN} с (мс)"
join "$a" "$b" | awk '{d=$4-$2; if (d>0) {print d*10, $3; s+=d*10}} END {print s, "ВСЕГО"}' | sort -rn | head -12
echo "== батарейная статистика (вместе со звуком системы, который идёт за счёт w0y)"
U=$($ADB shell dumpsys package $PKG | grep -m1 -oE "(userId|appId)=[0-9]+" | cut -d= -f2)
$ADB shell dumpsys batterystats | awk -v u="  u0a$((U - 10000)):" '$0==u {on=1; next} on && /^  u0a|^  [0-9]+:/ {on=0} on' \
  | grep -E "Wake lock|Wi-Fi network|Mobile network|Total cpu time:|Proc |CPU:" | head -20
$ADB shell dumpsys battery reset
rm -f "$a" "$b"
