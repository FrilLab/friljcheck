package com.frillab.friljcheck;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class Main {
    static final String VERSION = "0.1.0-dev";
    private Main() {}

    public static void main(String[] args) {
        System.exit(run(args, Path.of("").toAbsolutePath().normalize(), System.out, System.err));
    }

    static int run(String[] args, Path root, PrintStream out, PrintStream err) {
        try {
            return execute(args, root, out);
        } catch (IOException | RuntimeException e) {
            err.println("friljcheck: " + e.getMessage());
            return 2;
        }
    }

    private static int execute(String[] args, Path root, PrintStream out) throws IOException {
        if (args.length == 0 || args[0].equals("--help") || args[0].equals("help")) {
            out.println("""
                    FrilJCheck — Java-first, framework-aware quality checks
                    Usage: friljcheck <check|lint|audit|format|fix|rules> [options] [paths...]
                      --output=json          machine-readable output (default: text)
                      --compile              analyze Java types without annotation processing
                      --classpath=<paths>    explicit dependency classpath (requires --compile)
                      --config=<path>        strict configuration file
                      --warnings-as-errors   fail on warnings as well as errors
                      --write                apply safe whitespace normalization (format only)
                      --version              print version
                    check = syntax + rules + safe formatting drift + supported properties
                    audit = source security rules only; no dependency vulnerability database yet
                    fix = safe whitespace changes only; no automatic semantic/security edits
                    Exit: 0 = checks passed, 1 = findings failed policy, 2 = tool/input failure
                    """);
            return 0;
        }
        if (args[0].equals("--version") && args.length == 1) {
            out.println("friljcheck " + VERSION);
            return 0;
        }
        String command = args[0];
        if (!Set.of("check", "lint", "audit", "format", "fix", "rules").contains(command)) {
            throw new IllegalArgumentException("Unknown command: " + command);
        }
        boolean json = false, compile = false, strict = false, write = command.equals("fix");
        boolean explicitConfig = false;
        Path configPath = root.resolve("friljcheck.toml");
        List<Path> roots = new ArrayList<>();
        List<Path> classpath = new ArrayList<>();
        boolean pathsOnly = false;
        for (int i = 1; i < args.length; i++) {
            String arg = args[i];
            if (!pathsOnly && arg.equals("--")) { pathsOnly = true; continue; }
            if (!pathsOnly && arg.startsWith("--")) {
                if (arg.equals("--output=json")) json = true;
                else if (arg.equals("--output=text")) json = false;
                else if (arg.equals("--compile")) compile = true;
                else if (arg.equals("--warnings-as-errors")) strict = true;
                else if (arg.equals("--write") && command.equals("format")) write = true;
                else if (arg.startsWith("--config=") && arg.length() > 9) {
                    configPath = root.resolve(arg.substring(9)); explicitConfig = true;
                } else if (arg.startsWith("--classpath=") && arg.length() > 12) {
                    for (String part : arg.substring(12).split(Pattern.quote(File.pathSeparator), -1)) {
                        if (part.isEmpty()) throw new IllegalArgumentException("Empty classpath element is not allowed");
                        Path path = root.resolve(part).normalize();
                        if (!Files.exists(path)) throw new IllegalArgumentException("Classpath entry not found: " + part);
                        classpath.add(path);
                    }
                } else throw new IllegalArgumentException("Unknown or incompatible option: " + arg);
            } else {
                if (!pathsOnly && arg.startsWith("-")) throw new IllegalArgumentException("Unknown option: " + arg);
                roots.add(root.resolve(arg));
            }
        }
        if (!compile && !classpath.isEmpty()) throw new IllegalArgumentException("--classpath requires --compile");
        if (compile && command.equals("format")) throw new IllegalArgumentException("format does not perform type analysis");
        Config config = Config.read(configPath, explicitConfig);
        if (command.equals("rules")) {
            if (compile || !roots.isEmpty() || write || strict) throw new IllegalArgumentException("rules only accepts --output and --config");
            printRules(out, config, json);
            return 0;
        }
        if (roots.isEmpty()) roots.add(root);
        boolean format = Set.of("format", "fix", "check").contains(command);
        boolean rules = !command.equals("format");
        boolean audit = command.equals("audit");
        boolean javaOnly = command.equals("format") || command.equals("lint");
        List<Path> paths = ProjectFiles.discover(roots, javaOnly);
        if (paths.isEmpty()) throw new IOException("No supported source files found");
        List<Source> sources = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        int properties = 0;
        for (Path path : paths) {
            String name = ProjectFiles.display(root, path);
            String contents = ProjectFiles.read(path);
            if (path.getFileName().toString().endsWith(".java")) sources.add(new Source(path, name, contents));
            else if (rules) {
                properties++;
                PropertyRules.inspect(name, contents, config, findings);
            }
        }
        var result = JavaAnalyzer.analyze(sources, config, compile, classpath, rules, audit);
        findings.addAll(result.findings());
        int updated = 0;
        if (format) {
            for (Source source : sources) {
                if (result.invalid().contains(source.display) || result.invalid().contains("<project>")) continue;
                if (source.text.contains("\\u")) {
                    addFormat(findings, config, Rule.FORMAT_SKIPPED, source,
                            "Unicode escape found; conservative formatter skipped this file.", source.text.indexOf("\\u"));
                    continue;
                }
                String normalized = SafeFormatter.normalize(source.text);
                if (!normalized.equals(source.text) && config.severity(Rule.FORMAT) != Rule.Severity.OFF) {
                    if (write) {
                        writeAtomically(source, normalized);
                        updated++;
                    } else addFormat(findings, config, Rule.FORMAT, source,
                            "Source does not match the safe whitespace policy.", firstDifference(source.text, normalized));
                }
            }
        }
        findings.sort(Finding.ORDER);
        boolean warningsFail = strict || config.warningsAsErrors();
        long errors = findings.stream().filter(d -> d.severity() == Rule.Severity.ERROR).count();
        long warnings = findings.stream().filter(d -> d.severity() == Rule.Severity.WARNING).count();
        int exit = errors > 0 || (warningsFail && warnings > 0) ? 1 : 0;
        String typeMode = result.typeAnalysisRan() ? "attempted" : compile ? "skipped" : "not-requested";
        String formatter = format ? "safe-whitespace-only" : "not-requested";
        List<String> disabled = java.util.Arrays.stream(Rule.values())
                .filter(r -> config.severity(r) == Rule.Severity.OFF).map(r -> r.id).toList();
        if (json) {
            out.println("{\"schemaVersion\":1,\"toolVersion\":" + Json.quote(VERSION)
                    + ",\"command\":" + Json.quote(command)
                    + ",\"policy\":{\"warningsAsErrors\":" + warningsFail + ",\"disabledRules\":["
                    + disabled.stream().map(Json::quote).collect(java.util.stream.Collectors.joining(",")) + "]}"
                    + ",\"coverage\":{\"javaFiles\":" + sources.size()
                    + ",\"propertiesFiles\":" + properties + ",\"typeAnalysis\":" + Json.quote(typeMode)
                    + ",\"formatter\":" + Json.quote(formatter)
                    + ",\"dependencyAudit\":\"not-implemented\",\"securityCoverage\":"
                    + Json.quote(rules ? "selected-rules-only" : "not-requested") + "},"
                    + "\"summary\":{\"errors\":" + errors + ",\"warnings\":" + warnings
                    + ",\"filesUpdated\":" + updated + ",\"exitCode\":" + exit + "},\"diagnostics\":[");
            for (int i = 0; i < findings.size(); i++) {
                if (i > 0) out.println(",");
                Finding d = findings.get(i);
                out.print("{\"ruleId\":" + Json.quote(d.rule()) + ",\"category\":" + Json.quote(d.category())
                        + ",\"severity\":" + Json.quote(d.severity().name().toLowerCase(Locale.ROOT))
                        + ",\"file\":" + Json.quote(d.file()) + ",\"line\":" + d.line() + ",\"column\":" + d.column()
                        + ",\"message\":" + Json.quote(d.message()) + ",\"recommendation\":" + Json.quote(d.recommendation()) + "}");
            }
            out.println("]}");
        } else {
            for (Finding d : findings) {
                out.printf("%s:%d:%d: %s [%s] %s%n  %s%n", d.file(), d.line(), d.column(),
                        d.severity().name().toLowerCase(Locale.ROOT), d.rule(), d.message(), d.recommendation());
            }
            out.printf("%d Java, %d properties; %d error(s), %d warning(s), %d formatted; exit %d%n",
                    sources.size(), properties, errors, warnings, updated, exit);
            out.printf("Coverage: type analysis=%s, formatter=%s; dependency audit not implemented.%n", typeMode, formatter);
            if (!disabled.isEmpty()) out.println("Disabled rules: " + String.join(", ", disabled));
            if (rules) out.println("Security coverage is limited to selected rules; a clean run does not prove safety.");
        }
        return exit;
    }

    private static int firstDifference(String before, String after) {
        int limit = Math.min(before.length(), after.length());
        int index = 0;
        while (index < limit && before.charAt(index) == after.charAt(index)) index++;
        return index;
    }

    private static void addFormat(List<Finding> findings, Config config, Rule rule, Source source, String message, int offset) {
        Rule.Severity severity = config.severity(rule);
        long line = 1;
        long column = 1;
        for (int i = 0; i < offset; i++) {
            char ch = source.text.charAt(i);
            if (ch == '\r' || ch == '\n') {
                if (ch != '\n' || i == 0 || source.text.charAt(i - 1) != '\r') line++;
                column = 1;
            } else column++;
        }
        if (severity != Rule.Severity.OFF) findings.add(new Finding(rule.id, rule.category, severity,
                source.display, line, column, message, "Review the source or apply friljcheck format --write."));
    }

    private static void writeAtomically(Source source, String updated) throws IOException {
        Path path = source.path;
        if (Files.isSymbolicLink(path) || !ProjectFiles.read(path).equals(source.text)) {
            throw new IOException("File changed during analysis: " + path);
        }
        Path temp = Files.createTempFile(path.getParent(), ".friljcheck-", ".tmp");
        try {
            // Preserve permissions/attributes when supported; use same-directory atomic replace.
            Files.copy(path, temp, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            Files.writeString(temp, updated);
            if (Files.isSymbolicLink(path) || !ProjectFiles.read(path).equals(source.text)) {
                throw new IOException("File changed during formatting: " + path);
            }
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void printRules(PrintStream out, Config config, boolean json) {
        if (json) out.println("[");
        for (int i = 0; i < Rule.values().length; i++) {
            Rule rule = Rule.values()[i];
            String severity = config.severity(rule).name().toLowerCase(Locale.ROOT);
            if (json) {
                out.println("{\"id\":" + Json.quote(rule.id) + ",\"category\":" + Json.quote(rule.category)
                        + ",\"severity\":" + Json.quote(severity) + ",\"title\":" + Json.quote(rule.title)
                        + "}" + (i + 1 < Rule.values().length ? "," : ""));
            } else out.printf("%-10s %-10s %-8s %s%n", rule.id, rule.category, severity, rule.title);
        }
        if (json) out.println("]");
    }
}
