#!/bin/sh
# Puts the engine of this repository, compiled for JavaScript, beside the skill. To be run whenever the composer or the recordings have changed.
set -e; cd "$(dirname "$0")/../.."
STORESCORE_VERSION_NAME=${STORESCORE_VERSION_NAME:-$(sed -n "s/^RELEASE = '\(.*\)'$/\1/p" site/build.py)} ./gradlew -q :web:player:compileProductionExecutableKotlinWasmJsOptimize :web:ui:heads -Pkotlin.daemon.jvmargs=-Xmx6g --console=plain
from=web/player/build/compileSync/wasmJs/main/productionExecutable/optimized
cp $from/player.mjs $from/player.uninstantiated.mjs $from/player.wasm web/ui/build/generated/heads/heads.bin skills/storescore/engine/
