# Architecture and scope

## Product contract

FrilJCheck is a Java developer tool, not a JVM, new language, build system, or Spring-only linter. It preserves Maven Central and existing Gradle/Maven projects. It must work without network or AI for local checks. CI and agents must receive stable diagnostics with honest coverage details. A passing check means configured implemented checks passed, not absence of defects.

## Current vertical slice (0.1.0-dev)

```text
                   CLI (Main)
           config / command / exit policy
                       |
       ProjectFiles -> source snapshots
                       |
    +------------------+---------------------+
    |                  |                     |
 SafeFormatter    JavaAnalyzer           PropertyRules
 conservative     javac parser           limited property checks
 edit or drift    optional attribution
                       |
                   AstRules
           core / security / Spring rules
                       |
                 Finding -> text / JSON v1
```

- `ProjectFiles`: deterministic discovery, UTF-8 reads, 4 MiB per-source bound, common generated/build directories outside source trees and symbolic links excluded.
- `JavaAnalyzer`: JDK compiler APIs (`JavacTask`, `Trees`); parse syntax, optionally attribute types with an explicit classpath. Does not emit bytes or run annotation processors. Compiler diagnostics always remain active. No user build script execution. The separate CI Spring fixture resolves pinned jars explicitly for compatibility testing; it does not start Spring.
- `AstRules`: AST-based rule visitor, exact imported/fully qualified framework evidence, optional resolved symbols, contextual warnings.
- `PropertyRules`: narrowly recognizes selected single-line Spring password property assignments without emitting secret values. Not a general properties/YAML parser.
- `SafeFormatter`: conservative lexical whitespace normalization; comments, strings and text blocks preserved. Explicit writes only, atomic replacement with source snapshot recheck. Not a complete pretty-printer.
- `Config`: deliberately small validated TOML subset; strict rule overrides; no externally executed configuration.
- `Finding`: stable rule/category/severity/file/line/column/message/recommendation; JSON v1, sorted and deterministic; policy and analysis coverage are visible. Operational errors return 2 and stderr.
- `scripts/`: zero external dependency local compiler/module build and tests; Maven packaging also configured.

### Technology decision

Initial implementation is Java 21 to bootstrap and test real AST and symbol checks using existing JDK APIs. This environment provided the compiler module but no native Rust compiler. Do **not** simulate type analysis in Rust or use regex instead of the compiler. Long-term Rust native CLI is optional and should be introduced as an independently benchmarked frontend for traversal, scheduling, caching and format/lint orchestration; keep typed Java analysis in a persistent JDK worker. Until benchmarks establish a real improvement, preserve unified Java CLI compatibility.

## Future modules and boundaries

1. **Diagnostic contract and rule SPI**: immutable source snapshot, model version, rule catalog, confidence and fix applicability, source ranges, stable sorting, explicit suppression with justification, SARIF 2.1.0 report alongside JSON. Rule providers receive narrowly scoped context; no arbitrary runtime plugin loading by default.
2. **Formatter**: evaluate Robusta and google-java-format, adopt a license-compatible full backend rather than rebuilding grammar/layout prematurely. Pin backend versions; assert idempotence, syntax/token invariants, text block contents, comments and Unicode escape safety. Distinguish drift from edits.
3. **Native driver**: optional Rust CLI/daemon, bounded concurrency, local content-addressed cache (source bytes, effective config, analyzer/backend version, release, classpath hashes). Benchmark cold/warm, changed files and projects. No speed marketing before measurement.
4. **Semantic rules**: add Error Prone/NullAway integration or verified compiler hooks and custom pattern rules; optional dataflow and call graph. Explicit classpath completeness. Track analysis uncertainty.
5. **Build adapters**: Gradle/Maven wrappers and plugins extract resolved classpath, compiler flags, modules, source sets, generated sources and dependency metadata using existing project tools. Explicit user-triggered adapter only; default scanner is read-only/offline and does not execute code.
6. **Framework packs**: Spring Core, Boot, Security, JPA and JDBC first with versioned fixtures; add Jakarta, Quarkus, Micronaut and Hibernate independently. No mandatory Spring dependency. Analyze security configuration in context, including multiple chains and profiles, and classify uncertain behavior as review required.
7. **Supply chain**: resolved dependency graph and applicable advisory ranges (e.g. OSV), transitive graph and lock/checksum validation. Offline snapshot age displayed, online refresh explicit; no automatic dependency upgrade or untrusted code execution.
8. **Quality gate**: high-precision defects fail; contextual findings warn by default; opt-in strict policy. No automatic risky security changes. Add regression suites, baseline support for adoption, suppression rationale and drift checks.
9. **Editor/agent interfaces**: LSP, stable JSON reports, optional deterministic agent integration, concise output for changed files. No models or telemetry required.

## Threat model and known limitations

Analysis is not complete: no whole-program taint analysis, runtime DI, reflection, profiles, authorization intent, multi-chain security model, dependency graph, CVE database, secrets entropy scan, YAML, bytecode analysis or integration tests of applications. Current security rules are heuristic where semantic attribution is not available; imported simple names may be shadowed. Even with complete source and classpath, environment and business authorization cannot be proven by static analysis. Compiler diagnostics may contain source-derived identifiers; do not treat reports as safe to upload without review. Coverage reports explicitly distinguish type analysis and unsupported dependency audit. No claim of a secure application from exit 0.

References for future rule authors:
- https://docs.oracle.com/en/java/javase/21/docs/api/jdk.compiler/com/sun/source/util/JavacTask.html
- https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html
- https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html
- https://google.github.io/osv-scanner/
- https://github.com/robusta-rs/robusta
- https://github.com/google/google-java-format
- https://errorprone.info/
