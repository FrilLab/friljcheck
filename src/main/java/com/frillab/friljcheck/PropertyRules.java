package com.frillab.friljcheck;

import java.util.List;
import java.util.regex.Pattern;

final class PropertyRules {
    private static final Pattern CREDENTIAL = Pattern.compile(
            "^\\s*(spring\\.(?:security\\.user|datasource|mail)\\.password)\\s*[:=]\\s*(.*)$");

    private static boolean hasLiteralCredential(String value) {
        if (value.isEmpty() || value.startsWith("$(")) return false;
        if (!value.startsWith("${")) return true;
        // A basic Spring environment placeholder with a nonempty literal fallback
        // can still embed a credential. Nested placeholders are not modeled.
        if (!value.endsWith("}")) return false;
        int colon = value.indexOf(':');
        if (colon < 0) return false;
        String fallback = value.substring(colon + 1, value.length() - 1).strip();
        return !fallback.isEmpty() && !fallback.contains("${");
    }

    static void inspect(String file, String contents, Config config, List<Finding> findings) {
        Rule rule = Rule.POSSIBLE_SECRET;
        Rule.Severity severity = config.severity(rule);
        if (severity == Rule.Severity.OFF) return;
        String[] lines = contents.split("\\R", -1);
        boolean continued = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean fromPrevious = continued;
            int slash = 0;
            for (int end = line.length() - 1; end >= 0 && line.charAt(end) == '\\'; end--) slash++;
            continued = slash % 2 == 1;
            if (fromPrevious || continued) continue; // Multi-line/escaped forms are not modeled yet.
            var match = CREDENTIAL.matcher(line);
            if (match.matches()) {
                String value = match.group(2).strip();
                if (hasLiteralCredential(value)) {
                    findings.add(new Finding(rule.id, rule.category, severity, file, i + 1L,
                            match.start(2) + 1L, "A Spring password property contains a literal value.",
                            "Use an external secret provider or environment placeholder; do not commit real credentials."));
                }
            }
        }
    }
}
