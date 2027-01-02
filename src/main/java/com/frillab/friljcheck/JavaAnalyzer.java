package com.frillab.friljcheck;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

final class JavaAnalyzer {
    record Result(List<Finding> findings, Set<String> invalid, boolean typeAnalysisRan) {}

    static Result analyze(List<Source> sources, Config config, boolean compile, List<Path> classpath,
                          boolean runRules, boolean securityOnly) throws IOException {
        List<Finding> findings = new ArrayList<>();
        Set<String> invalid = new HashSet<>();
        if (sources.isEmpty()) return new Result(findings, invalid, false);
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("A Java compiler module (JDK 21+) is required");
        var collector = new DiagnosticCollector<JavaFileObject>();
        var byUri = new HashMap<java.net.URI, Source>();
        for (Source source : sources) byUri.put(source.toUri(), source);
        boolean analyzed = false;
        try (var fm = compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
            // Do not discover processors or source files from the working directory.
            fm.setLocationFromPaths(StandardLocation.CLASS_PATH, classpath);
            fm.setLocationFromPaths(StandardLocation.SOURCE_PATH, List.of());
            var args = new ArrayList<String>();
            if (config.release() == Runtime.version().feature()) {
                args.addAll(List.of("-source", Integer.toString(config.release()),
                        "-target", Integer.toString(config.release())));
            } else {
                args.addAll(List.of("--release", Integer.toString(config.release())));
            }
            args.addAll(List.of("-proc:none", "-implicit:none", "-Xlint:all"));
            JavacTask task = (JavacTask) compiler.getTask(new StringWriter(), fm, collector, args, null, sources);
            var parsed = new ArrayList<CompilationUnitTree>();
            task.parse().forEach(parsed::add);
            int parseCount = collector.getDiagnostics().size();
            boolean syntaxErrors = false;
            for (var diagnostic : collector.getDiagnostics()) {
                if (diagnostic.getKind() == Diagnostic.Kind.ERROR) syntaxErrors = true;
                addDiagnostic(diagnostic, "PARSE", byUri, findings, invalid);
            }
            if (compile && !syntaxErrors) {
                task.analyze(); // Does not generate class files, and -proc:none prevents processors.
                analyzed = true;
                var all = collector.getDiagnostics();
                for (int i = parseCount; i < all.size(); i++) {
                    addDiagnostic(all.get(i), "COMPILE", byUri, findings, new HashSet<>());
                }
            }
            if (runRules) {
                Trees trees = Trees.instance(task);
                for (var unit : parsed) {
                    Source source = byUri.get(unit.getSourceFile().toUri());
                    if (source == null || invalid.contains(source.display)) continue;
                    new AstRules(unit, source, trees, analyzed ? task.getTypes() : null,
                            analyzed ? task.getElements() : null, config, findings, securityOnly).scan(unit, null);
                }
            }
        }
        return new Result(findings, invalid, analyzed);
    }

    private static void addDiagnostic(Diagnostic<? extends JavaFileObject> d, String phase,
                                      HashMap<java.net.URI, Source> sources,
                                      List<Finding> findings, Set<String> invalid) {
        boolean error = d.getKind() == Diagnostic.Kind.ERROR;
        if (!error && d.getKind() != Diagnostic.Kind.WARNING && d.getKind() != Diagnostic.Kind.MANDATORY_WARNING) return;
        Source source = d.getSource() == null ? null : sources.get(d.getSource().toUri());
        String file = source == null ? "<project>" : source.display;
        if (error) invalid.add(file);
        findings.add(new Finding(phase, "compiler", error ? Rule.Severity.ERROR : Rule.Severity.WARNING,
                file, Math.max(0, d.getLineNumber()), Math.max(0, d.getColumnNumber()),
                d.getCode() + ": " + d.getMessage(Locale.ROOT),
                "Resolve the Java compiler diagnostic; for external types provide the complete classpath."));
    }
}
