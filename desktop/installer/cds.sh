#!/usr/bin/env bash
# Архив классов (AppCDS): приложение открывается заметно быстрее, потому что JVM берёт классы готовыми.
#   installer/cds.sh <файл .cfg приложения> <запускаемый файл>
# Два прогона самого приложения: список классов (--train: окно, вкладки, выход) и запись архива.
# Архив проверяет jar по размеру и времени файла, поэтому время ставим ровным: zip хранит его с шагом в 2 с.
# Не вышло: приложение остаётся рабочим, просто без ускорения.
set -euo pipefail
CFG="$1"; BIN="$2"
APP="$(cd "$(dirname "$CFG")" && pwd)"
TMP="$(mktemp -d)"
# Пути для JVM: на Windows нужен вид C:/..., а не /c/...
native() { command -v cygpath >/dev/null && cygpath -m "$1" || echo "$1"; }
find "$APP" -name '*.jar' -exec touch -t 202601010000.00 {} +
# Архив от прошлого места не годится: пути в нём полные.
grep -v -e "-Xshare:" -e "SharedArchiveFile" "$CFG" > "$TMP/orig.cfg"
restore() { cp "$TMP/orig.cfg" "$CFG"; }
trap restore ERR
export W0Y_AO=null
mkdir -p "$TMP/data"
{ cat "$TMP/orig.cfg"; echo "java-options=-Dw0y.data=$(native "$TMP/data")"; echo "java-options=-Xshare:off"; echo "java-options=-XX:DumpLoadedClassList=$(native "$TMP/classes.lst")"; } > "$CFG"
"$BIN" --train || true
[ "$(wc -l < "$TMP/classes.lst")" -gt 5000 ]
{ grep -v UseSerialGC "$TMP/orig.cfg"; echo "java-options=-Xshare:dump"; echo "java-options=-XX:SharedClassListFile=$(native "$TMP/classes.lst")"; echo "java-options=-XX:SharedArchiveFile=$(native "$APP/w0y.jsa")"; } > "$CFG"
"$BIN" > "$TMP/dump.log" 2>&1 || true
[ -s "$APP/w0y.jsa" ] || { tail -20 "$TMP/dump.log"; false; }
{ cat "$TMP/orig.cfg"; echo 'java-options=-Xshare:auto'; echo 'java-options=-XX:SharedArchiveFile=$APPDIR/w0y.jsa'; } > "$CFG"
ls -la "$APP/w0y.jsa"
rm -rf "$TMP"
