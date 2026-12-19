#!/usr/bin/env bash
# Build Rental Timer, install it on the TV and switch on its accessibility service (only the lock-screen
# action, which puts the TV to standby) and the right to open its warning over other apps.
#
# Usage: TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh
#        TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh --uninstall
#
# SKIP_BUILD=1 installs the APK already built, for a computer with no JDK 17:
#        tools/docker-build.sh addons/rental-timer assembleRelease
#        SKIP_BUILD=1 TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh
#
# Try it without waiting (adb only): a 70 s session, the warning after 10 s:
#        TV_HOST=192.168.1.50 tools/tv.py 'am broadcast -n id.twintech.rentaltimer/.AlarmReceiver -a id.twintech.rentaltimer.TEST --ei seconds 70'
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
TOOLS="$HERE/../../tools"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
PY="$TOOLS/venv/bin/python"
[ -x "$PY" ] || PY="$TOOLS/venv/Scripts/python.exe"
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
PKG=id.twintech.rentaltimer
SVC=$PKG/$PKG.SleepService
APK="$HERE/app/build/outputs/apk/release/app-release.apk"
tv() { "$PY" -I "$TOOLS/tv.py" "$@"; }

if [ "${1:-}" = --uninstall ]; then
  # Take the service out of the enabled list, keeping any others, then remove the app.
  tv "s=\$(settings get secure enabled_accessibility_services); s=\$(echo \":\$s:\" | sed 's#:$SVC:#:#; s#^:##; s#:\$##'); if [ -z \"\$s\" ]; then settings delete secure enabled_accessibility_services; else settings put secure enabled_accessibility_services \$s; fi; pm uninstall $PKG"
  exit 0
fi

if [ "${SKIP_BUILD:-}" != 1 ]; then
  (cd "$HERE" && ./gradlew assembleRelease -q) || { echo "build failed (JDK 17 and Android SDK 34 needed; or use tools/docker-build.sh with SKIP_BUILD=1)" >&2; exit 1; }
elif [ ! -f "$APK" ]; then
  echo "ERROR: SKIP_BUILD=1 but there is no $APK; build it first (tools/docker-build.sh addons/rental-timer assembleRelease)." >&2
  exit 1
fi

"$PY" -I "$TOOLS/b64push.py" "$APK" /data/local/tmp/rentaltimer.apk >/dev/null
OUT="$(tv 'pm install -r /data/local/tmp/rentaltimer.apk; rm -f /data/local/tmp/rentaltimer.apk')"
echo "$OUT"
case "$OUT" in *Success*) ;; *) echo "ERROR: pm install failed" >&2; exit 1 ;; esac
# Add the service to the enabled list without switching off the ones already there.
tv "s=\$(settings get secure enabled_accessibility_services); case :\$s: in *:$SVC:*) ;; *) if [ -z \$s ] || [ \$s = null ]; then s=$SVC; else s=\$s:$SVC; fi; settings put secure enabled_accessibility_services \$s;; esac; settings put secure accessibility_enabled 1"
# Android 10 and later only let an app open its warning from the background when it may draw over other apps;
# Android 12 and later need the exact-alarm grant for the session to end on the minute.
tv "appops set $PKG SYSTEM_ALERT_WINDOW allow; appops set $PKG SCHEDULE_EXACT_ALARM allow 2>/dev/null; true"
# Some firmware refuses to bind an accessibility service while the app is not running unless it may
# auto-start; elsewhere the op does not exist. write-settings saves it before the next reboot.
tv "appops set $PKG AUTO_START allow 2>/dev/null; appops set $PKG APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; true" >/dev/null
echo "Installed. Press Home: the four timer tiles are on the row."
