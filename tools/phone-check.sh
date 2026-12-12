#!/usr/bin/env bash
# Installs the real release APK on an emulator, fills the phone with test files,
# then goes through every tab, deletes things, and checks nothing crashed.
# Screenshots and results go to phone-check/.
set -u
APK="$1"
PKG=com.hisokadrip.spacegoat
OUT=phone-check
mkdir -p "$OUT"
fails=0
log() { echo "== $*"; }
fail() { echo "FAIL: $*"; fails=$((fails+1)); }

shot() { adb exec-out screencap -p > "$OUT/$1.png"; log "screenshot $1"; }

# tap the first element whose text or description contains $1
tap() {
  for try in $(seq 1 ${TRIES:-5}); do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
    xy=$(python3 - "$1" "$OUT/ui.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want, path = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)
exact = want.startswith("=")
want = want.lstrip("=").lower()
for n in root.iter("node"):
    texts = [(n.get("text") or "").lower(), (n.get("content-desc") or "").lower()]
    if (want in texts) if exact else any(want in t for t in texts):
        a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
        print((a + c) // 2, (b + d) // 2)
        break
PY
)
    # PRE: wait after the screen dump before tapping (a dump briefly switches off other accessibility services)
    if [ -n "$xy" ]; then sleep "${PRE:-0}"; adb shell input tap $xy; log "tapped '$1' at $xy"; sleep 2; return 0; fi
    # not on screen yet: scroll the list up a bit and look again
    adb shell input swipe 160 450 160 250 300
    sleep 1
  done
  fail "couldn't find '$1' on screen"
  return 1
}

seen() { # waits up to $2 seconds for text $1
  for i in $(seq 1 "${2:-20}"); do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb shell cat /sdcard/ui.xml 2>/dev/null | grep -qi -- "$1" && return 0
    sleep 1
  done
  return 1
}

crashed() { adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime: Process: $PKG" >/dev/null; }

# root lets the test put a cache file and a data file inside another app, to check the helper clears them
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device

log "installing"
adb install -r "$APK" || { fail "install"; echo FAIL > "$OUT/result.txt"; exit 1; }
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow
adb shell appops set $PKG GET_USAGE_STATS allow
# turn on the SpaceGoat helper (what the user does in Accessibility settings)
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.clean.CleanerService
adb shell settings put secure accessibility_enabled 1

# an app for the helper to clean
T=""; L=""
for pair in com.google.android.deskclock:Clock com.android.deskclock:Clock com.google.android.calendar:Calendar com.android.calendar:Calendar com.google.android.contacts:Contacts com.android.contacts:Contacts; do
  p=${pair%%:*}
  if adb shell pm path "$p" >/dev/null 2>&1; then T=$p; L=${pair#*:}; break; fi
done
log "helper target: $T ($L)"
if [ -n "$T" ]; then
  adb shell "mkdir -p /data/data/$T/cache /data/data/$T/files && dd if=/dev/urandom of=/data/data/$T/cache/sg_cache.bin bs=1048576 count=3 2>/dev/null && echo hi > /data/data/$T/files/sg_marker && chown -R \$(stat -c %u:%g /data/data/$T) /data/data/$T/cache /data/data/$T/files && restorecon -R /data/data/$T"
  adb shell ls -l /data/data/$T/cache /data/data/$T/files
fi

log "test files"
adb shell 'mkdir -p /sdcard/Download /sdcard/DCIM/.thumbnails /sdcard/Movies/Trip /sdcard/EmptyOne/Inner'
adb shell 'dd if=/dev/urandom of=/sdcard/Movies/Trip/clip.mp4 bs=1048576 count=24 2>/dev/null'
adb shell 'cp /sdcard/Movies/Trip/clip.mp4 /sdcard/Download/clip-copy.mp4'
adb shell 'dd if=/dev/urandom of=/sdcard/Download/game.apk bs=1048576 count=6 2>/dev/null'
adb shell 'dd if=/dev/urandom of=/sdcard/DCIM/.thumbnails/t1.jpg bs=1024 count=300 2>/dev/null'
adb shell 'echo hello > /sdcard/Download/app.log'
adb shell 'mkdir -p /sdcard/BigTest; for i in $(seq 1 8000); do head -c 65536 /dev/urandom > /sdcard/BigTest/f$i.bin; done'
adb logcat -c

log "start"
adb shell am start -n $PKG/.MainActivity
sleep 6
shot 1-home
crashed && fail "crashed on start"

tap "Scan my phone"
seen "Scanned" 60 || fail "scan never finished"
sleep 2
shot 2-scanned

tap "Explore"; sleep 2; shot 3-explore
tap "Movies, folder"; sleep 2; shot 4-explore-movies
seen "Trip" 5 || fail "opening Movies didn't show Trip"
tap "Up one folder"; sleep 2

# Delete a big folder and press Stop half way: the bar must move and Stop must work.
tap "Tick BigTest"
tap "=Delete"; sleep 1
tap "=Delete"
sleep 0.3; shot 4b-deleting
adb shell input tap 266 409; log "pressed Stop"  # by position: the screen changes too fast for a uiautomator dump
sleep 2
shot 4c-stopped
seen "Stopped" 10 || fail "Stop didn't stop the delete"
left=$(adb shell 'ls /sdcard/BigTest 2>/dev/null | wc -l' | tr -d '\r ')
log "files left after Stop: $left of 8000"
{ [ -n "$left" ] && [ "$left" -gt 0 ] && [ "$left" -lt 8000 ]; } || fail "expected some files deleted and some left after Stop, got $left"
tap "=OK"

tap "Clean up"; sleep 2; shot 5-cleanup
seen "App installer files" 5 || fail "junk: installer files not found"
seen "Thumbnail cache" 5 || fail "junk: thumbnails not found"
tap "=Clean"
sleep 1; shot 6-cleanup-confirm
tap "=Delete"; sleep 4; shot 7-cleanup-done
seen "Freed" 15 || fail "clean up didn't finish"
tap "=OK"
adb shell ls /sdcard/Download/game.apk >/dev/null 2>&1 && fail "game.apk still there after clean up"
adb shell ls /sdcard/DCIM/.thumbnails >/dev/null 2>&1 && fail ".thumbnails still there after clean up"

tap "=Copies"; sleep 1
tap "Find duplicates"
seen "Tick all but oldest" 60 || fail "duplicates not found"
shot 8-duplicates
tap "Tick all but oldest"; sleep 1
tap "=Delete"; sleep 1
shot 9-duplicates-confirm
tap "=Delete"; sleep 4
seen "Freed" 15 || fail "duplicate delete didn't finish"
shot 10-duplicates-done
tap "=OK"
n=$(adb shell 'ls /sdcard/Movies/Trip/clip.mp4 /sdcard/Download/clip-copy.mp4 2>/dev/null' | wc -l)
[ "$n" = "1" ] || fail "expected exactly one copy of the clip left, found $n"

tap "Biggest"; sleep 2; shot 11-biggest
tap "Home"; sleep 2; shot 12-home-after
seen "Android system and other" 10 || fail "home: no storage breakdown"
tap "See apps"; sleep 4
shot 13-apps
seen "SpaceGoat" 20 || fail "apps list doesn't show SpaceGoat itself"
adb shell input keyevent KEYCODE_BACK; sleep 2

# Apps inside Explore, and the refresh button
tap "Explore"; sleep 2
adb shell input swipe 160 450 160 150 300; sleep 1
seen "Apps and app data" 10 || fail "explore: no Apps and app data row"
shot 14-explore-apps
tap "=Refresh"; sleep 1
seen "Phone storage" 30 || fail "explore broke after refresh"
tap "Apps and app data"; sleep 3
shot 15-apps-list
seen "Every app, biggest first" 10 || fail "apps list didn't open from explore"
adb shell input keyevent KEYCODE_BACK; sleep 2

# The helper clears another app's cache, then its data
if [ -n "$T" ]; then
  tap "=Biggest"; sleep 2
  tap "=Apps"; sleep 1
  tap "=Name"; sleep 2
  shot 16-biggest-apps
  TRIES=25 tap "$L, app"; sleep 2
  shot 17-app-sheet
  PRE=4 tap "Clear cache ("
  sleep 6; shot 18a-helper-working
  sleep 20   # no screen dumps here: uiautomator turns accessibility services off while it reads the screen
  seen "Cleared cache" 30 || fail "helper didn't finish clearing cache"
  shot 18-cache-cleared
  adb shell ls /data/data/$T/cache/sg_cache.bin >/dev/null 2>&1 && fail "cache file still there after helper"
  adb shell ls /data/data/$T/files/sg_marker >/dev/null 2>&1 || fail "clear cache wrongly removed app data"
  tap "=OK"
  TRIES=25 tap "$L, app"; sleep 2
  tap "Clear all data"; sleep 1
  shot 19-confirm-data
  PRE=4 tap "Yes, clear data"
  sleep 6; shot 19a-helper-working
  sleep 20
  seen "Cleared data" 30 || fail "helper didn't finish clearing data"
  shot 20-data-cleared
  adb shell ls /data/data/$T/files/sg_marker >/dev/null 2>&1 && fail "data file still there after helper"
  tap "=OK"
fi

# refresh on every tab
for t in "Clean up" "=Copies" "Home"; do
  tap "$t"; sleep 2
  seen "Refresh" 5 || fail "no refresh button on $t"
done
shot 21-home-end

if crashed; then
  fail "app crashed"
  adb logcat -d | grep -A 30 "FATAL EXCEPTION" > "$OUT/crash.txt"
fi
adb logcat -d > "$OUT/logcat.txt"

if [ $fails -eq 0 ]; then echo PASS > "$OUT/result.txt"; else echo "FAIL ($fails)" > "$OUT/result.txt"; fi
cat "$OUT/result.txt"
[ $fails -eq 0 ]
