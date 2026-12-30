# Initial local verification

Environment: Linux executor, OpenJDK 21.0.13.1 compiler and jar modules (invoked through java), no Rust toolchain and no Maven executable installed.

- `bash scripts/test.sh`: PASS, 72 assertions, compilation using `-Xlint:all -Werror`; executable JAR version check.
- Self-analysis of the 11 main Java source files: `java -jar build/friljcheck.jar check --compile --output=json src/main/java` returned 0, with 0 errors and 3 contextual FMT002 warnings for raw Unicode escape sequences.
- JSON report checked by Python's standard JSON parser. Additional regression checks cover exact format-drift position, plain secret placeholder versus nonempty fallback, secret redaction, and a real source package named build.
- Synthetic local benchmark: 100 trivial Java classes, three separate JVM invocations per mode, parsing/linting 0.521/0.533/0.816 seconds; with type attribution 1.040/0.982/0.865 seconds. These are elapsed wall times on one executor, not a head-to-head benchmark or a scalability claim. Run `python3 scripts/benchmark.py --files 100 --runs 3` after building to reproduce the workload.
- CI is configured for Linux/macOS/Windows and Maven packaging plus real Spring Boot 3.4.4 classpath fixture on Linux. Maven and the dependency-resolved Spring fixture could not be run locally; consult CI for actual results.
- Current formatter is conservative whitespace normalization only. Full code formatting, dependency auditing, incremental cache and comprehensive security/dataflow analysis are not implemented. Rules expose contextual warnings and analysis coverage rather than claiming that a project is safe.

