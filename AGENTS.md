# FrilJCheck engineering contract

## Mission

Java-first, framework-aware, deterministic code quality tooling. Core Java checks must never depend on Spring or require application code to start. Spring, Jakarta and other integrations must be optional, detected with evidence, and tested independently. No AI calls, telemetry or hosted services are required for ordinary local checks.

## Work autonomously within scope

- Inspect existing code, tests and documentation before proposing changes. Prefer focused changes and reuse mature open-source engines with license compliance instead of rebuilding their proven capabilities.
- Implement real working paths, not placeholders presented as features. Surface unsupported coverage and skipped analysis in machine-readable output.
- Preserve public CLI exit semantics: 0 = policy passes, 1 = policy violations, 2 = operational failure. Parse/compiler errors cannot be disabled through the rule catalog.
- Use compiler AST/type information. Never present regex-only pattern matching as comprehensive semantic or security analysis.
- Security rules must distinguish confirmed defects from contextual risks. Never silently disable rules, suppress a finding to make CI pass, or leak secret literals in diagnostics.
- Source edits require an explicit write command. Preserve comments, text blocks, encoding, file boundaries and behavior. No automatic security or architectural change without a defensible proof of equivalence.
- Do not run user build scripts, annotation processors, plugins or applications during default scanning. Dependency and external tool execution require explicit trust/consent and pinned provenance.
- Add positive, negative, false-positive and regression fixtures for every rule; test framework-free Java as well as supported Spring versions. Test real CLI exit codes and structured output, not just internals.
- Run `bash scripts/test.sh` and, where Maven is available, `mvn -B -ntp verify`. Build on Java 21 and test macOS, Linux and Windows in CI. Do not claim passing checks that were not run.
- Keep the core dependency footprint and startup time small. Benchmark cold/warm and changed-file workflows before making speed claims. Make cache invalidation sensitive to all relevant inputs.
- Document decisions, limitations, security boundaries, and migration notes. Never claim a clean report proves absence of bugs or vulnerabilities.
- Work on a dedicated branch; submit a tested PR and do not merge or release without the repository owner's instruction.
