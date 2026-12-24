#!/bin/sh
# The page for the tests in this folder, in web/ui/build/site. Without "full" the screens are left as large as the compiler made them, which saves minutes.
# The compiler sees engine and screens at once, for which the three gigabytes of the other modules are too few.
cd "$(dirname "$0")/../.."; [ "$1" = full ] || set -- -Pfast "$@"; [ "$1" = full ] && shift
exec ./gradlew -q :web:ui:site -Pkotlin.daemon.jvmargs=-Xmx6g "$@" --console=plain
