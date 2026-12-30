#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/build.sh
java_bin="${FRILJCHECK_JAVA:-java}"
rm -rf build/test-classes
mkdir -p build/test-classes
sources=()
while IFS= read -r source; do sources+=("$source"); done < <(find src/test/java -type f -name '*.java' | LC_ALL=C sort)
"$java_bin" -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -Xlint:all -Werror -cp build/classes -d build/test-classes "${sources[@]}"
sep=:
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) sep=';';; esac
"$java_bin" -cp "build/classes${sep}build/test-classes" com.frillab.friljcheck.TestSuite
"$java_bin" -jar build/friljcheck.jar --version
