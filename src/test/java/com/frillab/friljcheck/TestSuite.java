package com.frillab.friljcheck;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public final class TestSuite {
    private static int tests;
    private record Run(int exit, String out, String err) {}

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("friljcheck-test-");
        try {
            formatting(root.resolve("format"));
            syntaxAndRules(root.resolve("syntax"));
            compiler(root.resolve("compile"));
            security(root.resolve("security"));
            spring(root.resolve("spring"));
            config(root.resolve("config"));
            scope(root.resolve("scope"));
            System.out.println("PASS: " + tests + " assertions");
        } finally {
            try (var files = Files.walk(root)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void formatting(Path root) throws IOException {
        String raw = "class X {  \n  String x = \" hi  \";  \n}";
        String formatted = "class X {\n  String x = \" hi  \";\n}\n";
        eq(formatted, SafeFormatter.normalize(raw), "trailing whitespace and final newline");
        eq(formatted, SafeFormatter.normalize(formatted), "idempotent");
        String comments = "class X {\n  // keep markup  \n  /** keep markup  */\n}\n";
        eq(comments, SafeFormatter.normalize(comments), "comment whitespace preserved");
        String text = "class X {\nString s = \"\"\"\n  hello  \n  \"\"\";  \n}\n";
        eq(text.replace(";  \n", ";\n"), SafeFormatter.normalize(text), "text block content untouched");
        String escaped = "class X { String s = \"\\u0020\"; }  ";
        eq(escaped, SafeFormatter.normalize(escaped), "unicode escape conservative skip");
        eq("class X {}\r\n", SafeFormatter.normalize("class X {}  \r\n"), "CRLF preserved");
        eq("class X {}\n", SafeFormatter.normalize("class X {}  "), "trailing spaces at EOF removed");

        Path file = put(root, "X.java", raw);
        Run check = run(root, "format", "--output=json");
        eq(1, check.exit, "format drift fails");
        contains(check.out, "\"ruleId\":\"FMT001\"", "format finding");
        contains(check.out, "\"line\":1,\"column\":10", "format location at first changed whitespace");
        eq(raw, Files.readString(file), "check does not edit");
        Run write = run(root, "format", "--write");
        eq(0, write.exit, "format write succeeds");
        eq(formatted, Files.readString(file), "format saved");
        eq(0, run(root, "format").exit, "formatted file passes");
        put(root, "Broken.java", "class Broken {  \n");
        Run broken = run(root, "format", "--write");
        eq(1, broken.exit, "invalid syntax fails");
        eq("class Broken {  \n", Files.readString(root.resolve("Broken.java")), "invalid source never edited");
    }

    private static void syntaxAndRules(Path root) throws IOException {
        put(root, "X.java", """
                class X {
                    void handle(String s) {
                        try { int x = 1; } catch (Exception e) {}
                        if (s == "value") ;
                        throw null;
                    }
                }
                """);
        Run result = run(root, "lint", "--output=json");
        eq(1, result.exit, "throw null fails");
        for (String id : new String[]{"JAVA001", "JAVA002", "JAVA003", "JAVA004"}) {
            contains(result.out, "\"ruleId\":\"" + id + "\"", id + " detected");
        }
        eq(result.out, run(root, "lint", "--output=json").out, "stable report");
        put(root, "Safe.java", """
                class Safe {
                    boolean valid(String s) {
                        return s != null && s.equals("value");
                    }
                    String literal = "throw null; if (true);";
                }
                """);
        Run safe = run(root, "lint", "Safe.java");
        eq(0, safe.exit, "safe Java accepted");
        absent(safe.out, "[JAVA", "strings and null comparisons ignored");
        put(root, "Invalid.java", "class Invalid { void m( { }");
        Run invalid = run(root, "lint", "Invalid.java");
        eq(1, invalid.exit, "parser error fails");
        contains(invalid.out, "[PARSE]", "parse diagnostic");
        eq(2, run(root, "unknown").exit, "unknown command fails");
    }

    private static void compiler(Path root) throws IOException {
        put(root, "Types.java", """
                class Types {
                    void f() {
                        new RuntimeException("discarded");
                        String a = "a";
                        String b = "b";
                        boolean c = a == b;
                    }
                }
                """);
        Run typed = run(root, "lint", "--compile");
        eq(0, typed.exit, "typed code compiles with warnings");
        contains(typed.out, "[JAVA005]", "discarded Throwable found");
        contains(typed.out, "[JAVA002]", "typed string equality found");
        contains(typed.out, "type analysis=attempted", "coverage disclosed");
        eq(1, run(root, "lint", "--compile", "--warnings-as-errors").exit, "warnings strict mode");
        put(root, "Wrong.java", "class Wrong { int x = \"bad\"; }\n");
        eq(0, run(root, "lint", "Wrong.java").exit, "parse-only does not claim type errors");
        Run wrong = run(root, "lint", "--compile", "Wrong.java");
        eq(1, wrong.exit, "compile check rejects type error");
        contains(wrong.out, "[COMPILE]", "compiler diagnostic");
        check(!Files.exists(root.resolve("Wrong.class")), "analysis never generates bytecode");
        eq(2, run(root, "lint", "--classpath=missing").exit, "invalid classpath rejected");
        put(root, "Missing.java", "import missing.External; class Missing { External x; }\n");
        eq(0, run(root, "lint", "Missing.java").exit, "external dependency in syntax-only mode");
        eq(1, run(root, "lint", "--compile", "Missing.java").exit, "missing dependency rejects complete compile check");
    }

    private static void security(Path root) throws IOException {
        put(root, "Crypto.java", """
                import java.security.MessageDigest;
                import javax.net.ssl.SSLContext;
                class Crypto {
                    String apiKey = "fixture-placeholder-value";
                    void bad() throws Exception {
                        MessageDigest.getInstance("MD5");
                        SSLContext.getInstance("TLSv1.1");
                    }
                    void good() throws Exception {
                        MessageDigest.getInstance("SHA-256");
                        SSLContext.getInstance("TLSv1.3");
                    }
                }
                """);
        put(root, "application.properties", """
                spring.datasource.password=fixture-property-value
                spring.security.user.password=${APP_SECRET}
                spring.mail.password=${MAIL_SECRET:fixture-fallback-value}
                """);
        Run audit = run(root, "audit", "--output=json");
        eq(0, audit.exit, "context-dependent security warnings are nonblocking by default");
        for (String id : new String[]{"SEC001", "SEC002", "SEC003"}) {
            contains(audit.out, "\"ruleId\":\"" + id + "\"", "security " + id);
        }
        absent(audit.out, "fixture-placeholder-value", "credential redaction");
        absent(audit.out, "fixture-property-value", "property redaction");
        absent(audit.out, "fixture-fallback-value", "fallback redaction");
        contains(audit.out, "\"file\":\"application.properties\",\"line\":3", "literal property fallback detected");
        absent(audit.out, "\"file\":\"application.properties\",\"line\":2", "external secret placeholder accepted");
        contains(audit.out, "\"dependencyAudit\":\"not-implemented\"", "coverage gap visible");
        eq(1, run(root, "audit", "--warnings-as-errors").exit, "security strict mode");
        put(root, "Unrelated.java", """
                class Unrelated {
                    static class MessageDigest { static void getInstance(String s) {} }
                    void call() { MessageDigest.getInstance("MD5"); }
                }
                """);
        Run unrelated = run(root, "audit", "--compile", "Unrelated.java");
        absent(unrelated.out, "[SEC001]", "same-named unrelated class is ignored");
    }

    private static void spring(Path root) throws IOException {
        put(root, "Spring.java", """
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
                import org.springframework.security.crypto.password.NoOpPasswordEncoder;
                import org.springframework.transaction.annotation.Transactional;
                class Spring {
                    void configure(HttpSecurity http) throws Exception {
                        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                            .csrf(AbstractHttpConfigurer::disable)
                            .headers(headers -> headers.disable());
                        NoOpPasswordEncoder.getInstance();
                    }
                    void call() { this.write(); }
                    @Transactional private void write() {}
                }
                """);
        Run result = run(root, "lint", "--output=json");
        for (String id : new String[]{"SPR001", "SPR002", "SPRSEC001", "SPRSEC002", "SPRSEC003", "SPRSEC004"}) {
            contains(result.out, "\"ruleId\":\"" + id + "\"", "spring " + id);
        }
        Run audit = run(root, "audit", "--output=json");
        absent(audit.out, "\"ruleId\":\"SPR001\"", "audit excludes transaction lint");
        put(root, "Unrelated.java", """
                class Unrelated {
                    static class HttpSecurity {}
                    void configure(HttpSecurity h) {
                        String text = "anyRequest().permitAll()";
                    }
                    @interface Transactional {}
                    @Transactional private void f() {}
                    void g() { f(); }
                }
                """);
        Run unrelated = run(root, "lint", "Unrelated.java");
        absent(unrelated.out, "[SPR", "no Spring rules for plain Java names");
        put(root, "SafeSpring.java", """
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                class SafeSpring {
                    void configure(HttpSecurity http) throws Exception {
                        http.authorizeHttpRequests(a -> a.requestMatchers("/public").permitAll().anyRequest().authenticated());
                    }
                }
                """);
        absent(run(root, "audit", "SafeSpring.java").out, "[SPRSEC001]", "explicit public endpoint is not blanket access");
    }

    private static void config(Path root) throws IOException {
        put(root, "X.java", "class X { void x() { throw null; } }\n");
        put(root, "friljcheck.toml", "[rules]\nJAVA003 = \"off\"\n");
        Run off = run(root, "lint", "--output=json");
        eq(0, off.exit, "explicit override");
        contains(off.out, "\"disabledRules\":[\"JAVA003\"]", "disabled rule visible");
        put(root, "friljcheck.toml", "[rules]\nJAVA999 = \"off\"\n");
        eq(2, run(root, "check").exit, "unknown rule fails closed");
        put(root, "friljcheck.toml", "[project]\nwarnings-as-errors = true\n[project]\njava-release = 21\n");
        eq(2, run(root, "check").exit, "duplicate section rejected");
        put(root, "friljcheck.toml", "[project]\njava-release = 999\n");
        eq(2, run(root, "check").exit, "unsupported Java release rejected");
    }

    private static void scope(Path root) throws IOException {
        put(root, "A.java", "class A {}\n");
        put(root, "target/Ignored.java", "not java");
        put(root, ".git/Ignored.java", "not java");
        Run scan = run(root, "check", "--output=json");
        eq(0, scan.exit, "build and git content skipped");
        contains(scan.out, "\"javaFiles\":1", "source count");
        put(root, "src/main/java/build/Visible.java", "not java");
        Run visible = run(root, "check");
        eq(1, visible.exit, "legitimate source package named build is scanned");
        contains(visible.out, "src/main/java/build/Visible.java", "source package not silently excluded");
        eq(2, run(root, "check", "missing").exit, "missing path is not a success");
        eq(0, run(root, "rules").exit, "rule catalogue");
        Path empty = root.resolve("empty");
        Files.createDirectories(empty);
        eq(2, run(root, "check", "empty").exit, "empty scan fails");
    }

    private static Path put(Path root, String name, String content) throws IOException {
        Path path = root.resolve(name);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
        return path;
    }

    private static Run run(Path root, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
        int exit = Main.run(args, root.toAbsolutePath().normalize(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Run(exit, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static void eq(Object expected, Object actual, String message) {
        check(expected.equals(actual), message + " expected=" + expected + " actual=" + actual);
    }
    private static void contains(String text, String expected, String message) {
        check(text.contains(expected), message + " missing " + expected + " in " + text);
    }
    private static void absent(String text, String expected, String message) {
        check(!text.contains(expected), message + " unexpected " + expected + " in " + text);
    }
    private static void check(boolean passed, String message) {
        tests++;
        if (!passed) throw new AssertionError(message);
    }
}
