package com.frillab.friljcheck;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class ProjectFiles {
    private static final Set<String> EXCLUDED = Set.of(".git", ".gradle", ".idea", ".mvn",
            "node_modules", ".friljcheck");
    private static final Set<String> BUILD_OUTPUT = Set.of("build", "target", "out", "generated");
    private static final long MAX_BYTES = 4L * 1024 * 1024;

    static List<Path> discover(List<Path> roots, boolean javaOnly) throws IOException {
        TreeSet<Path> paths = new TreeSet<>();
        for (Path raw : roots) {
            Path root = raw.toAbsolutePath().normalize();
            if (Files.isSymbolicLink(root)) throw new IOException("Refusing symbolic-link input: " + raw);
            if (Files.isRegularFile(root)) {
                if (!supported(root, javaOnly)) throw new IOException("Unsupported input file: " + raw);
                paths.add(root);
            } else if (Files.isDirectory(root)) {
                Files.walkFileTree(root, new SimpleFileVisitor<>() {
                    @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        if (dir.equals(root)) return FileVisitResult.CONTINUE;
                        String name = dir.getFileName().toString();
                        return EXCLUDED.contains(name) || (BUILD_OUTPUT.contains(name) && !insideSourceTree(dir))
                                ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                    }
                    @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        if (attrs.isRegularFile() && supported(file, javaOnly)) paths.add(file);
                        return FileVisitResult.CONTINUE;
                    }
                });
            } else throw new IOException("Input does not exist or is not a regular file/directory: " + raw);
        }
        return new ArrayList<>(paths);
    }

    private static boolean insideSourceTree(Path directory) {
        // A legitimate Java package can be named build/target/generated.
        for (Path component : directory.getParent()) {
            if (component.toString().equals("src")) return true;
        }
        return false;
    }

    private static boolean supported(Path file, boolean javaOnly) {
        String name = file.getFileName().toString();
        return name.endsWith(".java") || (!javaOnly && name.endsWith(".properties"));
    }

    static String read(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) throw new IOException("Refusing symbolic link: " + path);
        if (Files.size(path) > MAX_BYTES) throw new IOException("Source exceeds 4 MiB limit: " + path);
        return Files.readString(path);
    }

    static String display(Path root, Path file) {
        try {
            return root.relativize(file).toString().replace(java.io.File.separatorChar, '/');
        } catch (IllegalArgumentException ignored) {
            return file.toString().replace(java.io.File.separatorChar, '/');
        }
    }
}
