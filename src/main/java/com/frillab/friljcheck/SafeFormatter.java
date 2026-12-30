package com.frillab.friljcheck;

/**
 * Conservative source-preserving whitespace pass. Not a full Java pretty printer.
 * Stops normalizing if Unicode escapes could alter lexical boundaries.
 */
final class SafeFormatter {
    private enum State { CODE, STRING, CHARACTER, TEXT, LINE_COMMENT, BLOCK_COMMENT }
    private SafeFormatter() {}

    static String normalize(String input) {
        // Java translates Unicode escapes before tokenization. Bail out instead of guessing.
        if (input.contains("\\u")) return input;
        State state = State.CODE;
        StringBuilder out = new StringBuilder(input.length() + 1);
        int pending = 0;
        boolean escaped = false;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            char next = i + 1 < input.length() ? input.charAt(i + 1) : 0;
            if (state == State.CODE && (ch == ' ' || ch == '\t')) {
                pending++;
                continue;
            }
            if (pending > 0) {
                if (ch != '\r' && ch != '\n') out.append(input, i - pending, i);
                pending = 0;
            }

            if (state == State.CODE) {
                if (input.startsWith("\"\"\"", i)) {
                    out.append("\"\"\"");
                    i += 2;
                    state = State.TEXT;
                    escaped = false;
                    continue;
                }
                if (ch == '/' && next == '/') state = State.LINE_COMMENT;
                else if (ch == '/' && next == '*') {
                    out.append("/*");
                    i++;
                    state = State.BLOCK_COMMENT;
                    continue;
                }
                else if (ch == '"') { state = State.STRING; escaped = false; }
                else if (ch == '\'') { state = State.CHARACTER; escaped = false; }
            } else if (state == State.LINE_COMMENT) {
                if (ch == '\r' || ch == '\n') state = State.CODE;
            } else if (state == State.BLOCK_COMMENT) {
                if (ch == '*' && next == '/') {
                    out.append("*/");
                    i++;
                    state = State.CODE;
                    continue;
                }
            } else if (state == State.TEXT) {
                if (!escaped && input.startsWith("\"\"\"", i)) {
                    out.append("\"\"\"");
                    i += 2;
                    state = State.CODE;
                    continue;
                }
                escaped = !escaped && ch == '\\';
            } else {
                if (!escaped && ((state == State.STRING && ch == '"')
                        || (state == State.CHARACTER && ch == '\''))) state = State.CODE;
                escaped = !escaped && ch == '\\';
            }
            out.append(ch);
        }
        if (state != State.CODE && state != State.LINE_COMMENT) return input;
        if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n' && out.charAt(out.length() - 1) != '\r') {
            out.append(input.contains("\r\n") ? "\r\n" : "\n");
        }
        return out.toString();
    }
}
