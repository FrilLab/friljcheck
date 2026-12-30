#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
java_bin="${FRILJCHECK_JAVA:-java}"
rm -rf build/classes
mkdir -p build/classes
sources=()
while IFS= read -r source; do sources+=("$source"); done < <(find src/main/java -type f -name '*.java' | LC_ALL=C sort)
"$java_bin" -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -Xlint:all -Werror -d build/classes "${sources[@]}"
"$java_bin" -m jdk.jartool/sun.tools.jar.Main --create --file build/friljcheck.jar --main-class com.frillab.friljcheck.Main -C build/classes .
