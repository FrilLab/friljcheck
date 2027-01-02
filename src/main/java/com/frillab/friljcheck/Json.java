package com.frillab.friljcheck;

final class Json {
    private Json() {}

    static String quote(String input) {
        StringBuilder result = new StringBuilder(input.length() + 2).append('"');
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            switch (ch) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (ch < 32 || Character.isSurrogate(ch)) {
                        result.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) ch));
                    } else result.append(ch);
                }
            }
        }
        return result.append('"').toString();
    }
}
