package com.frillab.friljcheck;

enum Rule {
    FORMAT("FMT001", "format", Severity.ERROR, "Safe whitespace normalization differs"),
    FORMAT_SKIPPED("FMT002", "format", Severity.WARNING, "Whitespace normalization skipped"),
    EMPTY_CATCH("JAVA001", "lint", Severity.WARNING, "Empty catch block"),
    STRING_REFERENCE("JAVA002", "lint", Severity.WARNING, "String reference equality"),
    THROW_NULL("JAVA003", "lint", Severity.ERROR, "Throwing null always throws NullPointerException"),
    EMPTY_IF("JAVA004", "lint", Severity.WARNING, "Empty statement after if"),
    DISCARDED_THROWABLE("JAVA005", "lint", Severity.WARNING, "Created throwable is discarded"),
    WEAK_DIGEST("SEC001", "security", Severity.WARNING, "Legacy cryptographic digest"),
    LEGACY_TLS("SEC002", "security", Severity.WARNING, "Legacy TLS/SSL protocol"),
    POSSIBLE_SECRET("SEC003", "security", Severity.WARNING, "Possible hardcoded credential"),
    TRANSACTION_SELF("SPR001", "spring", Severity.WARNING, "Transactional self-invocation"),
    TRANSACTION_PRIVATE("SPR002", "spring", Severity.WARNING, "Private transactional method"),
    PERMIT_ALL("SPRSEC001", "security", Severity.WARNING, "Broad request authorization"),
    DISABLED_CSRF("SPRSEC002", "security", Severity.WARNING, "CSRF protection disabled"),
    DISABLED_HEADERS("SPRSEC003", "security", Severity.WARNING, "Security headers disabled"),
    NOOP_PASSWORD("SPRSEC004", "security", Severity.WARNING, "No-op password encoder");

    enum Severity { ERROR, WARNING, OFF }

    final String id;
    final String category;
    final Severity severity;
    final String title;

    Rule(String id, String category, Severity severity, String title) {
        this.id = id;
        this.category = category;
        this.severity = severity;
        this.title = title;
    }

    static Rule byId(String id) {
        for (Rule rule : values()) {
            if (rule.id.equals(id)) return rule;
        }
        throw new IllegalArgumentException("Unknown rule ID: " + id);
    }
}
