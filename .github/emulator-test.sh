#!/usr/bin/env bash
# Runs on a rooted emulator image (target google_apis). First the instrumented tests, then everything in which the app's process has to die.
# Results, screenshots and the log end up in emulator-results/.
set -u
PKG=com.storescore.app
SERVICE=$PKG/.playback.PlaybackService
SESSION=/data/user_de/0/$PKG/files/session.json
OUT=emulator-results
FAILED=0
mkdir -p $OUT

say() { echo "== $*" | tee -a $OUT/results.txt; }
fail() { say "FAILED: $*"; FAILED=1; adb exec-out screencap -p > "$OUT/failed_$(date +%s).png"; }
sh_() { adb shell "$@" | tr -d '\r'; }
pid() { sh_ pidof $PKG | awk '{print $1}'; }
seed() { sh_ cat $SESSION | grep -o '"track":{"request":{[^}]*' | grep -o '"seed":-\?[0-9]*' | head -1; }
frames() { sh_ cat $SESSION | grep -o '"positionFrames":[0-9]*' | head -1 | cut -d: -f2; }
# The process that is running now has written audio.
sounds() { local p; p=$(pid); [ -n "$p" ] && adb logcat -d --pid="$p" -s StoreScore | grep -q "first audio written"; }
wait_sound() { for _ in $(seq "$1"); do sounds && return 0; sleep 1; done; return 1; }
root() { adb root > /dev/null; adb wait-for-device; sleep 2; }
allow() { sh_ appops set $PKG SCHEDULE_EXACT_ALARM allow; sh_ pm grant $PKG android.permission.POST_NOTIFICATIONS; }

root
adb logcat -G 16M; adb logcat -c
adb logcat > $OUT/logcat.txt & LOGCAT=$!
adb install -r -t app/build/outputs/apk/debug/app-debug.apk || exit 1
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk || exit 1
sh_ svc power stayon true; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard

# A fresh image is busy with itself for minutes and shows "not responding" windows over the app. That is not what is measured here.
sh_ settings put global hide_error_dialogs 1
settle() {
  local load
  for _ in $(seq 60); do load=$(sh_ cat /proc/loadavg | cut -d. -f1); [ "${load:-99}" -lt 3 ] && break; sleep 5; done
  say "settled: load $(sh_ cat /proc/loadavg)"
}
settle

instrument() { sh_ am instrument -w "$@" $PKG.test/androidx.test.runner.AndroidJUnitRunner; }
collect() { adb pull "/sdcard/Android/data/$PKG/files/Pictures/." $OUT/ > /dev/null 2>&1 || true; }

# One run per class, so that the start-up test meets a cold process.
for c in PlaybackOnDeviceTest ExportOnDeviceTest; do
  instrument -e class $PKG.$c | tee "$OUT/$c.txt"
  grep -q "^OK (" "$OUT/$c.txt" || fail "$c"
done
collect

# --- a killed process ---
allow
sh_ am start -n $PKG/.MainActivity > /dev/null; sleep 5; sh_ input keyevent KEYCODE_HOME
sh_ am start-foreground-service -a $PKG.PLAY_PRESET --es preset morning-cafe $SERVICE
if wait_sound 30; then sleep 20; else fail "music from outside the app"; fi

after_death() { # name, how
  local s f p t
  s=$(seed); f=$(frames); p=$(pid)
  t=$(date +%s)
  eval "$2"
  for _ in $(seq 60); do n=$(pid); [ -n "$n" ] && [ "$n" != "$p" ] && sounds && break; sleep 1; done
  if [ -z "$(pid)" ] || [ "$(pid)" = "$p" ] || ! sounds; then fail "$1: music did not come back within 60 s"; return; fi
  local away=$(( $(date +%s) - t ))
  sleep 7 # the next regular save
  local s2 f2; s2=$(seed); f2=$(frames)
  say "$1: back after $away s, track $s -> $s2, position $(( f / 44100 )) s -> $(( f2 / 44100 )) s"
  [ "$s" = "$s2" ] || fail "$1: another track"
  [ "$f2" -ge "$f" ] && [ "$f2" -le $(( f + 44100 * 25 )) ] || fail "$1: another position"
  sh_ dumpsys activity services $SERVICE | grep -q "isForeground=true" || fail "$1: not in the foreground"
}
after_death "kill -9" 'sh_ kill -9 $p'
sleep 15
after_death "crash" 'sh_ am crash $PKG'
sh_ input keyevent KEYCODE_HOME

# --- stopped by a person: nothing may start it again ---
sh_ am start-foreground-service -a $PKG.STOP $SERVICE; sleep 6
p=$(pid); [ -n "$p" ] && sh_ kill -9 "$p"; sleep 20
if sounds; then fail "stopped music came back"; else say "stopped music stays stopped after a kill"; fi

# --- the phone is switched off and on ---
instrument -e class $PKG.OpenAllDay | tee $OUT/OpenAllDay.txt
allow
sh_ am start -n $PKG/.MainActivity > /dev/null; sleep 3
sh_ am start-foreground-service -a $PKG.PLAY_TODAY $SERVICE
wait_sound 30 || fail "today's program"
sleep 8
# Android writes permissions like the one for exact alarms to disk only now and then; a phone in use has long done so.
sh_ cmd appops write-settings; sync_=$(sh_ cmd appops get $PKG SCHEDULE_EXACT_ALARM); say "before the restart: $sync_"
kill $LOGCAT; adb reboot; sleep 5; adb wait-for-device
for _ in $(seq 180); do [ "$(sh_ getprop sys.boot_completed)" = 1 ] && break; sleep 1; done
root
adb logcat -G 16M; adb logcat > $OUT/logcat_after_boot.txt & LOGCAT=$!
t=$(date +%s)
if wait_sound 120; then say "restart of the phone: music within $(( $(date +%s) - t )) s of the end of booting"; else fail "restart of the phone"; fi
sleep 25; say "after the restart: output ran dry $(adb logcat -d -s StoreScore | grep -c "ran dry") times"
say "after the restart: $(sh_ cmd appops get $PKG SCHEDULE_EXACT_ALARM)"
sh_ dumpsys alarm | grep -A4 "$PKG" > $OUT/alarms.txt
sh_ dumpsys media_session > $OUT/media_session.txt
sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard; sh_ cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > $OUT/after_boot.png

# --- the shrunk release build: does it play, and can it still read what it saved? ---
adb uninstall $PKG > /dev/null; adb logcat -c
if adb install app/build/outputs/apk/release/app-release.apk; then
  allow; settle; sh_ cmd statusbar collapse
  # The promise of two seconds, in the hardest case: a cold app, tapped as soon as its first screen can be seen.
  sh_ am start -W -n $PKG/.MainActivity | grep TotalTime; sleep 1
  adb exec-out screencap -p > $OUT/release_first_screen.png
  sh_ input tap 201 853
  if wait_sound 30; then
    ms=$(adb logcat -d -v epoch -s StoreScore | tr -d '\r' | awk '/command play/ && !a {a=$1} /first audio written/ && a && !b {b=$1} END {if (b) printf "%d", (b-a)*1000}')
    say "release build, first tap in a cold app: sound after ${ms:-?} ms"
    [ "${ms:-9999}" -lt 2000 ] || fail "release build: two seconds"
  else fail "release build: no music after the first tap"; fi
  sleep 3; adb exec-out screencap -p > $OUT/release_after_tap.png
  # A gap in the first seconds is what a customer hears. Reported, not judged, until a few runs show what an emulator can do.
  sleep 12; say "release build, first 15 s: output ran dry $(adb logcat -d -s StoreScore | grep -c "ran dry") times"
  sh_ am start-foreground-service -a $PKG.PLAY_PRESET --es preset morning-cafe $SERVICE
  if wait_sound 30; then sleep 20; adb exec-out screencap -p > $OUT/release_player.png; after_death "release build, kill -9" 'sh_ kill -9 $p'; else fail "release build: no music"; fi
else fail "release build: not installed"; fi

kill $LOGCAT
cat $OUT/results.txt
exit $FAILED
