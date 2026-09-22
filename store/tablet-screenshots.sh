#!/bin/bash
# Tablet screenshots for Play: runs the demo seeder flows on the emulator at a tablet size.
# Needs the local API with MobileDemoSeeder and the debug app installed.
# Usage: store/tablet-screenshots.sh <WxH> <density> <en|es> <outdir>
#   7-inch:  store/tablet-screenshots.sh 1080x1920 280 en store/screenshots/tablet-7/en
#   10-inch: store/tablet-screenshots.sh 1440x2560 280 en store/screenshots/tablet-10/en
# Afterwards: adb shell wm size reset; adb shell wm density reset
set -u
A=/opt/homebrew/share/android-commandlinetools/platform-tools/adb
SIZE=$1; DENSITY=$2; LANG_=$3; OUT=$4
mkdir -p "$OUT"

dump() { $A shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; $A shell cat /sdcard/u.xml; }
wait_for() { # grep pattern, up to ~40 tries
  for _ in $(seq 1 40); do dump > /tmp/facts-u.xml; grep -q "$1" /tmp/facts-u.xml && return 0; done
  echo "timeout esperando: $1" >&2; return 1
}
center_of() { # exact text → "x y" (first match, from the last dump)
  tr '>' '\n' < /tmp/facts-u.xml | grep "text=\"$1" | head -1 | grep -o 'bounds="[^"]*"' \
    | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
tap_text() { wait_for "text=\"$1" && $A shell input tap $(center_of "$1"); }
nth_edit() { # center of the n-th EditText in the last dump
  tr '>' '\n' < /tmp/facts-u.xml | grep 'class="android.widget.EditText"' | sed -n "${1}p" | grep -o 'bounds="[^"]*"' \
    | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
shot() { $A shell screencap -p /sdcard/s.png; $A pull /sdcard/s.png "$OUT/$1.png" >/dev/null; echo "  $1"; }
login() { $A shell am force-stop software.facts.app
  $A shell am start -n software.facts.app/.MainActivity --es facts_email "$1" --es facts_password password --ei facts_tab "$2" >/dev/null; }
settle() { for _ in 1 2 3 4; do dump >/dev/null; done; }

# Tablet screen and a clean status bar.
$A shell wm size "$SIZE"; $A shell wm density "$DENSITY"
$A shell settings put global sysui_demo_allowed 1
$A shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
$A shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 >/dev/null
$A shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
$A shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
$A shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
if [ "$LANG_" = es ]; then $A shell cmd locale set-app-locales software.facts.app --locales es-419; else $A shell cmd locale set-app-locales software.facts.app --locales en-US; fi

if [ "$LANG_" = es ]; then T_TODAY="Hoy"; T_REPORT="Reportar las donaciones de hoy"; T_NEW="Nuevo reporte"; T_TOTAL="Total del programa"; T_MAP="Mapa en vivo"; T_ON_MAP="en el mapa"; T_MANAGE="Gestión"; T_MEMBERS="Miembros"; T_SCHOL="Becas y pagos"; T_GROSS="Pago bruto"
else T_TODAY="Today"; T_REPORT="Report today"; T_NEW="New report"; T_TOTAL="Program total"; T_MAP="Live map"; T_ON_MAP="on the map"; T_MANAGE="Manage"; T_MEMBERS="Members"; T_SCHOL="Scholarships &amp; pay"; T_GROSS="Gross pay"; fi

# Student
login student@demo.test 0
wait_for "text=\"$T_REPORT" && settle && shot 1-today
tap_text "$T_REPORT" && wait_for "text=\"$T_NEW\"" && settle
$A shell input tap $(nth_edit 1); $A shell input text 186
dump > /tmp/facts-u.xml; $A shell input tap $(nth_edit 6); $A shell input text 75
$A shell input keyevent KEYCODE_BACK   # hide the keyboard, keep the form
settle && shot 2-report

# Director
login director@demo.test 0
wait_for "text=\"$T_TOTAL\"" && settle && shot 3-dashboard
tap_text "$T_MAP" && wait_for "$T_ON_MAP" && settle && settle && shot 4-livemap
tap_text "$T_MANAGE" && wait_for "text=\"$T_MEMBERS\"" && settle && shot 5-manage
tap_text "$T_SCHOL" && wait_for "text=\"$T_GROSS\"" && settle && shot 6-scholarships
