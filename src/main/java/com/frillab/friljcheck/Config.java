package com.frillab.friljcheck;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

record Config(int release, boolean warningsAsErrors, Map<Rule, Rule.Severity> overrides) {
    private static final Pattern RULE = Pattern.compile("([A-Z]+[0-9]+)\\s*=\\s*\"(error|warning|off)\"");

    static Config defaults() {
        return new Config(21, false, Map.of());
    }

    Rule.Severity severity(Rule rule) {
        return overrides.getOrDefault(rule, rule.severity);
    }

    static Config read(Path path, boolean required) throws IOException {
        if (!required && Files.notExists(path)) return defaults();
        int release = 21;
        boolean warnings = false;
        EnumMap<Rule, Rule.Severity> overrides = new EnumMap<>(Rule.class);
        Set<String> seen = new HashSet<>();
        Set<String> sections = new HashSet<>();
        String section = "";
        int number = 0;
        for (String raw : Files.readAllLines(path)) {
            number++;
            // The supported configuration subset contains no escaped or multiline strings.
            String line = raw.split("#", 2)[0].strip();
            if (line.isEmpty()) continue;
            try {
                if (line.equals("[project]") || line.equals("[rules]")) {
                    section = line;
                    if (!sections.add(section)) throw new IllegalArgumentException("Duplicate section");
                    continue;
                }
                var rule = RULE.matcher(line);
                if (section.equals("[rules]") && rule.matches()) {
                    Rule key = Rule.byId(rule.group(1));
                    if (!seen.add(key.id)) throw new IllegalArgumentException("Duplicate rule");
                    overrides.put(key, Rule.Severity.valueOf(rule.group(2).toUpperCase(java.util.Locale.ROOT)));
                } else if (section.equals("[project]") && line.matches("java-release\\s*=\\s*[0-9]+")) {
                    if (!seen.add("java-release")) throw new IllegalArgumentException("Duplicate key");
                    release = Integer.parseInt(line.split("=", 2)[1].strip());
                } else if (section.equals("[project]") && line.matches("warnings-as-errors\\s*=\\s*(true|false)")) {
                    if (!seen.add("warnings-as-errors")) throw new IllegalArgumentException("Duplicate key");
                    warnings = Boolean.parseBoolean(line.split("=", 2)[1].strip());
                } else throw new IllegalArgumentException("Unknown or unsupported configuration");
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(path + ":" + number + ": " + e.getMessage(), e);
            }
        }
        if (release < 8 || release > Runtime.version().feature()) {
            throw new IllegalArgumentException("java-release must be between 8 and the running JDK version");
        }
        return new Config(release, warnings, Map.copyOf(overrides));
    }
}
