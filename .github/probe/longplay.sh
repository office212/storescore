#!/usr/bin/env bash
# Passing check: what the app holds in memory while nobody touches it, every two minutes. $1 = the apk, $2 = minutes.
set -u
PKG=com.storescore.app
SERVICE=$PKG/.playback.PlaybackService
OUT=emulator-results; mkdir -p $OUT
sh_() { adb shell "$@" | tr -d '\r'; }
say() { echo "== $*" | tee -a $OUT/results.txt; }
adb root > /dev/null; adb wait-for-device; sleep 2
adb logcat -G 16M; adb logcat -c; adb logcat > $OUT/logcat.txt & LOGCAT=$!
adb install -r -t "$1" || exit 1
sh_ settings put global hide_error_dialogs 1; sh_ svc power stayon true
sh_ appops set $PKG SCHEDULE_EXACT_ALARM allow; sh_ pm grant $PKG android.permission.POST_NOTIFICATIONS
for _ in $(seq 60); do l=$(sh_ cat /proc/loadavg | cut -d. -f1); [ "${l:-99}" -lt 3 ] && break; sleep 5; done
say "heap: growth limit $(sh_ getprop dalvik.vm.heapgrowthlimit), size $(sh_ getprop dalvik.vm.heapsize); $(sh_ grep MemTotal /proc/meminfo)"
sh_ am start -n $PKG/.MainActivity > /dev/null; sleep 5; sh_ input keyevent KEYCODE_HOME
sh_ am start-foreground-service -a $PKG.PLAY_PRESET --es preset morning-cafe $SERVICE; sleep 30
t0=$(date +%s)
while [ $(( ($(date +%s) - t0) / 60 )) -lt "$2" ]; do
  p=$(sh_ pidof $PKG | awk '{print $1}')
  # The signal makes the runtime sweep, so that only what is held counts.
  [ -n "$p" ] && sh_ kill -10 $p; sleep 4
  m=$(sh_ dumpsys meminfo $PKG)
  d=$(echo "$m" | awk '/Dalvik Heap/ {print "size " int($(NF-2)/1024) " used " int($(NF-1)/1024)}'); n=$(echo "$m" | awk '/Native Heap/ {print int($(NF-1)/1024); exit}'); a=$(echo "$m" | awk '/TOTAL PSS|^ *TOTAL / {print; exit}' | grep -o '[0-9]\+' | head -1)
  s=$(sh_ cat /data/user_de/0/$PKG/files/session.json); f=$(echo "$s" | grep -o '"positionFrames":[0-9]*' | head -1 | cut -d: -f2); seed=$(echo "$s" | grep -o '"seed":-\?[0-9]*' | head -1)
  say "$(( ($(date +%s) - t0) / 60 )) min: pid ${p:-none}, Java heap MB $d, native $n, whole $(( ${a:-0} / 1024 )); $seed at $(( ${f:-0} / 44100 )) s; ran dry $(grep -c 'ran dry' $OUT/logcat.txt), out of memory $(grep -c 'OutOfMemoryError' $OUT/logcat.txt), could not be made $(grep -c 'music could not be made' $OUT/logcat.txt), first audio $(grep -c 'first audio written' $OUT/logcat.txt)"
  sleep 116
done
kill $LOGCAT
grep -n 'OutOfMemoryError\|could not be made\|FATAL EXCEPTION\|ran dry' $OUT/logcat.txt | head -40 | tee $OUT/faults.txt
exit 0
