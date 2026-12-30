# FrilJCheck — autonomous implementation prompt (next phases)

Repository: https://github.com/FrilLab/friljcheck

Act as a senior compiler/tooling and application-security engineer. Continue from latest main after reviewing AGENTS.md, ARCHITECTURE.md, RULES.md, README, existing tests and recent PRs. Work on a dedicated branch. Implement independently, make reasonable decisions, document them, and do not ask for routine choices. Ask only for material blockers or permission for destructive actions, external cost, release or merge.

## Mission and invariants

Build a Biome-grade **Java-first, framework-aware** toolchain for developers and AI agents. It must deterministically format and discover preventable errors/security risks locally without AI, telemetry or external services. Respect Maven Central, existing JDKs, Gradle and Maven. Never make Spring a runtime dependency of the core. Spring/security checks activate only on evidence. Do not treat missing analysis, skipped checks or stale advisories as success. A passing result is not a proof of correctness/security.

Reuse proven OSS rather than reinvent it. Review upstream source, license, contribution policy and dependencies. Consider upstream contributions when a gap is already in an existing project's scope. Never include unlicensed code. Avoid gratuitous frameworks and runtime dependencies.

## P0 — first stable formatter and rule foundation

- Establish real full Java formatter backend, evaluating Robusta and google-java-format with representative Java 8/17/21/25 fixtures (support only syntax actually tested). Backend configuration and version are pinned. Preserve semantic equivalence, comments, text blocks, Unicode and line endings. Idempotence and compile equivalence tests; never edit invalid source without explicit safe policy.
- Build stable, schema-versioned JSON and SARIF 2.1.0 diagnostic reports including rule ID, location/range, severity, confidence, evidence, why, recommendation, and fix applicability. Report skipped/incomplete analysis, disabled rules, enabled packs, tool/backend versions and classpath completeness.
- Establish rule SPI and small semantic model from compiler APIs. Implement negative and false-positive tests before promoting warning rules to errors. No regex-only security proof. Provide safe fix preview and atomic edits, dry-run by default where appropriate.
- Add real TOML parser/config validation, presets (default/recommended, strict, framework packs), explicit justified suppression and baseline adoption. Do not allow compiler errors to be hidden. Fail closed on unknown configuration or unavailable explicitly requested engines.

## P1 — performance and build compatibility

- Benchmarks: cold/warm, no-op, one changed file, 100/1000/10000 file projects, single vs multi-module, wall time/memory, cache hit correctness; compare existing tools on same hardware and corpus. Do not claim speed until measured.
- Incremental cache keyed by source content, effective settings, rule and backend versions, Java release and classpath/dependency fingerprints; atomic writes, bounded storage, corruption recovery and race-safe invalidation.
- Evaluate Rust native CLI with persistent JVM worker protocol (length-framed or JSON-lines, version negotiation, cancellation, timeouts, bounded output). Preserve existing Java CLI and fail closed if worker unavailable. Implement only if benchmark and maintenance cost justify it.
- Add Gradle and Maven build adapters/plugins that reuse actual resolved dependency graphs/source sets and compile classpath. Project build execution only explicit, document trust boundaries, avoid code execution in the default standalone scanner. Ensure ordinary compile/check/verify fails when configured rule policy fails. Publish artifacts only after owner approval.
- Build plugin integration test fixtures for plain Java + Spring Boot with controlled dependencies, multi-module, generated sources, Java toolchains, offline and missing classpath. No Maven/Gradle replacement.

## P2 — correctness, security, architecture

- Type/dataflow rules for nullness (evaluate JSpecify/NullAway), resource management, ignored errors, exception flows, unsafe casts, concurrency and race-adjacent code patterns; maintain high precision and clearly separate definite errors from review warnings.
- Spring Core/Boot/JPA/Security optional packs: constructor injection, transaction/async proxy behavior, Bean cycles where statically determinable, config consistency, SQL/JPA query construction, data access layer boundaries.
- Security checks: authentication/authorization configuration and explicit public routes, multiple filter chains/match ordering, CSRF context, CORS, sensitive management endpoints, session/cookie settings, password encoding, TLS/certificate verification, crypto misuse, secrets redaction, unsafe input/data flows (SQL/path/command/SSRF/XSS), insecure deserialization, logging redaction. Treat business authorization, deployment settings, and runtime context as unknown where necessary. Use controlled non-exploit fixtures and authoritative official docs/CWE. No blindly disabling or enabling security features. Do not perform automatic security changes without safe equivalence and explicit opt-in.
- Dependency audit: use actual resolved direct/transitive Maven coordinates and version ranges, OSV or vetted advisory database, report database age, affected path, remediation range and incomplete resolution; separate offline scan from opt-in refresh. Never report package-name-only CVE match as verified. Verify checksums and lock versions without reinventing dependency resolution.
- Architectural rules via bytecode/type/package graphs: circular deps, domain boundaries, layering policies, public APIs, optional framework conventions. Default Java core must not impose a particular architecture.
- Add framework packs independently (Jakarta EE, Quarkus, Micronaut, Hibernate) only with verified fixtures. Add security regression fixtures, false-positive calibration, adversarial source syntax, fuzz tests and parser no-crash tests.

## P3 — agent and developer experience

- LSP and editor support, fast changed-file/check mode, safe edits with diff and explanation, concise stable diagnostic output. Optional rule packs and policy version pinning. Agent-friendly output must remain useful for humans without AI.
- Distribution via standalone JAR and verified native binaries as appropriate; Gradle/Maven plugin artifacts, signed/checksummed releases, reproducible build where feasible, dependency/license/SBOM inventory, documentation and migration guide.
- Maintain Linux/macOS/Windows Java 21+ CI; fast per-PR tests, heavier compatibility/fuzz/benchmarks scheduled on changed revisions, no unnecessary duplicate CI. Release only with owner approval and real gates.

## Required acceptance criteria

Every implementation has positive, negative, context/false-positive, and end-to-end tests. Measure real test outcomes and record limitations. No implementation that merely prints a placeholder or hides diagnostics to achieve green CI. Validate JSON schema, deterministic exit codes, file-edit atomicity, invalid/unsupported syntax, malformed config, classpath missing, rule suppression, clean non-Spring project, and real Spring fixtures. Re-run verification after changes. Create focused PR(s), describe actual commands and results, include remaining blockers. Do not claim that all bugs or vulnerabilities can be caught. Do not merge, release, or add external service costs without owner instruction.
