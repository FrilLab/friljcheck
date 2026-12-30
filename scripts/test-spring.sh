#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/build.sh
mvn -B -ntp -f fixtures/spring/pom.xml org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath "-Dmdep.outputFile=$PWD/build/spring-classpath.txt"
classpath="$(cat build/spring-classpath.txt)"
# No Spring application or user build executes; the resolved jars are inputs to javac analysis.
java -jar build/friljcheck.jar lint --compile "--classpath=$classpath" --output=json fixtures/spring/src/main/java > build/spring-report.json
python3 - <<'PY'
import json
with open("build/spring-report.json", encoding="utf-8") as f:
    report = json.load(f)
assert report["coverage"]["typeAnalysis"] == "attempted", report
assert report["summary"]["errors"] == 0, report
ids = {x["ruleId"] for x in report["diagnostics"] if x["file"].endswith("/SuspiciousConfig.java")}
assert {"SPR001", "SPR002", "SPRSEC001", "SPRSEC002", "SPRSEC003", "SPRSEC004"} <= ids, report
assert not [x for x in report["diagnostics"] if x["file"].endswith("/ReviewedConfig.java") and x["ruleId"].startswith("SPR")], report
print("PASS: Spring Security and transaction rules with resolved Spring Boot 3.4.4 classpath")
PY
