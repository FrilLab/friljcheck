# FrilJCheck

**Write Java. Catch errors early.**

A Java-first, framework-aware quality toolchain: deterministic formatting, linting, compiler checks and security analysis without requiring AI or changing your JVM, Gradle or Maven ecosystem.

**Status: 0.1.0-dev, initial vertical slice — not a complete formatter or security scanner.** Java 21 compiler APIs are used for real syntax/optional type analysis. The formatter currently normalizes safe whitespace, not every Java layout. The framework rules are targeted, contextual checks. A clean run is not proof of safety.

## Quick start

Requires Java 21+ with the `jdk.compiler` and `jdk.jartool` modules. Use a full JDK for older target releases. The initial implementation has no runtime third-party dependencies.

```sh
bash scripts/test.sh
java -jar build/friljcheck.jar --help
java -jar build/friljcheck.jar check /path/to/project
java -jar build/friljcheck.jar lint --compile /path/to/java-sources
java -jar build/friljcheck.jar audit --warnings-as-errors /path/to/project
java -jar build/friljcheck.jar format --write /path/to/project
java -jar build/friljcheck.jar check --output=json /path/to/project
```

CI also includes `bash scripts/test-spring.sh` (Maven and a Python 3 executable required) to resolve a historical Spring Boot 3.4.4 compatibility fixture and verify detections with its real classpath. The intentionally risky fixture is never executed as an application. This is not a recommended production dependency version.

Maven alternative: `mvn -B -ntp verify` builds the standalone JAR in `target/` and runs the executable test suite. No Gradle or Maven project scripts are executed by the scanner. For complete type analysis, explicitly pass all source files and the resolved project/dependency classpath:

```sh
java -jar build/friljcheck.jar check --compile --classpath="./deps/example.jar" src/main/java
```

The classpath uses the platform separator (`:` on macOS/Linux, `;` on Windows). Type analysis does not emit class files or execute annotation processors. Projects requiring generated types must provide them separately. Without `--compile`, the tool parses syntax and evaluates supported AST rules only.

## Commands

- `check`: syntax + supported rules + safe whitespace drift + selected properties checks.
- `lint`: Java AST rules, optionally type-aware.
- `audit`: selected source security rules and selected Spring password properties; dependency/CVE auditing is **not implemented**.
- `format`: read-only formatting check; `--write` opts into changes.
- `fix`: applies safe whitespace normalization only and reports remaining findings. No semantic or security fixes.
- `rules`: stable rule IDs and effective severity; `--output=json` for automation.

Exit codes: 0 (policy passes), 1 (policy violations), 2 (invalid invocation, I/O or tool failure). Context-sensitive warnings are nonblocking by default; use `--warnings-as-errors` for strict quality gates. Rules explicitly disabled by config are shown in reports. Formatting skips raw Unicode escape files rather than editing potentially ambiguous lexical content. Invalid Java files are not edited. Directory scanning skips common build/output directories and does not follow symbolic links.

## Configuration

Copy [friljcheck.example.toml](friljcheck.example.toml) to the working project root as `friljcheck.toml`. Or specify `--config=path`. Supported TOML subset: `[project]` with `java-release` and `warnings-as-errors`; `[rules]` with plain rule IDs and severity strings (`"error"`, `"warning"`, `"off"`). Unknown/duplicate options are rejected rather than silently ignored. Full TOML and hierarchical configuration are planned.

## Framework independence

Java syntax/core rules work with no framework. Spring rules require evidence from explicit fully qualified names/imports or resolved symbols and known configuration structure, and work without launching Spring. In syntax-only mode these are heuristic; aliases, dynamic registration, wildcard imports, inherited advice and complex call paths are not comprehensively modeled. Gradle/Maven plugins, other framework packs, dependency auditing, incremental caches and full formatting are on the roadmap.

See [architecture](docs/ARCHITECTURE.md), [rule catalog](docs/RULES.md), and [next-stage implementation prompt](docs/NEXT_PHASE_PROMPT.md).

## License

Apache-2.0.
