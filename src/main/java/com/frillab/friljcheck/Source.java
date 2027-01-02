package com.frillab.friljcheck;

import java.nio.file.Path;
import javax.tools.SimpleJavaFileObject;

final class Source extends SimpleJavaFileObject {
    final Path path;
    final String display;
    final String text;

    Source(Path path, String display, String text) {
        super(path.toUri(), Kind.SOURCE);
        this.path = path;
        this.display = display;
        this.text = text;
    }

    @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return text;
    }
}
