#!/bin/bash
# Runs a command and looks into Safari when it says nothing for a long time. Usage: watch.sh <seconds> <command>...
limit=$1; shift; "$@" > out.log 2>&1 & P=$!
while kill -0 $P 2> /dev/null; do
  sleep 5; age=$(( $(date +%s) - $(stat -f %m out.log) )); [ $age -gt $limit ] || continue
  cat out.log; echo "NOTHING FOR $age SECONDS"; screencapture -x pictures/hang.png || true; ps -Ao pid,%cpu,etime,command | grep -i "webkit\|safari" | grep -v grep | cut -c1-180
  for pid in $(pgrep -f 'com.apple.WebKit.WebContent|com.apple.WebKit.GPU|Safari.app/Contents/MacOS/Safari$|safaridriver'); do
    echo "=== $pid $(ps -o command= -p $pid | cut -c1-120)"; sudo sample $pid 2 -mayDie 2> /dev/null | sed -n '/Call graph/,/Total number in stack/p' | cut -c1-230 | head -220
  done
  kill $P; exit 1
done
cat out.log; wait $P
