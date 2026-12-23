#!/bin/sh
# The player with what it needs around it, in build/web-test, for the tests in this folder.
set -e; cd "$(dirname "$0")/../.."
./gradlew -q :web:player:compileProductionExecutableKotlinWasmJsOptimize --console=plain
D=build/web-test; mkdir -p $D; cp web/player/build/compileSync/wasmJs/main/productionExecutable/optimized/player.* web/player/resources/* web/test/player.html $D/
[ -f $D/heads.bin ] || python3 web/player/heads.py sounds/packs $D
