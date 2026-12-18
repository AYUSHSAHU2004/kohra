package com.fogmode.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A small JDK-only parser for the timetable JSON resource format. */
final class JsonParser {
    private final String text;
    private int position;

    private JsonParser(String text) {
        this.text = text;
    }

    static Object parse(String text) {
        JsonParser parser = new JsonParser(text);
        Object value = parser.readValue();
        parser.skipWhitespace();
        if (parser.position != text.length()) {
            throw parser.error("Unexpected content after JSON value");
        }
        return value;
    }

    private Object readValue() {
        skipWhitespace();
        if (position >= text.length()) {
            throw error("Expected a JSON value");
        }

        return switch (text.charAt(position)) {
            case '{' -> readObject();
            case '[' -> readArray();
            case '"' -> readString();
            case 'n' -> readNull();
            default -> readNumber();
        };
    }

    private Map<String, Object> readObject() {
        expect('{');
        skipWhitespace();
        Map<String, Object> values = new LinkedHashMap<>();
        if (take('}')) {
            return values;
        }

        do {
            skipWhitespace();
            if (position >= text.length() || text.charAt(position) != '"') {
                throw error("Expected a quoted object key");
            }
            String key = readString();
            skipWhitespace();
            expect(':');
            if (values.putIfAbsent(key, readValue()) != null) {
                throw error("Duplicate object key: " + key);
            }
            skipWhitespace();
        } while (take(','));

        expect('}');
        return values;
    }

    private List<Object> readArray() {
        expect('[');
        skipWhitespace();
        List<Object> values = new ArrayList<>();
        if (take(']')) {
            return values;
        }

        do {
            values.add(readValue());
            skipWhitespace();
        } while (take(','));

        expect(']');
        return values;
    }

    private String readString() {
        expect('"');
        StringBuilder value = new StringBuilder();
        while (position < text.length()) {
            char current = text.charAt(position++);
            if (current == '"') {
                return value.toString();
            }
            if (current != '\\') {
                value.append(current);
                continue;
            }
            if (position >= text.length()) {
                throw error("Unfinished escape sequence");
            }
            char escaped = text.charAt(position++);
            switch (escaped) {
                case '"', '\\', '/' -> value.append(escaped);
                case 'b' -> value.append('\b');
                case 'f' -> value.append('\f');
                case 'n' -> value.append('\n');
                case 'r' -> value.append('\r');
                case 't' -> value.append('\t');
                case 'u' -> value.append(readUnicodeEscape());
                default -> throw error("Invalid escape sequence: \\" + escaped);
            }
        }
        throw error("Unterminated string");
    }

    private char readUnicodeEscape() {
        if (position + 4 > text.length()) {
            throw error("Incomplete Unicode escape");
        }
        String digits = text.substring(position, position + 4);
        position += 4;
        try {
            return (char) Integer.parseInt(digits, 16);
        } catch (NumberFormatException exception) {
            throw error("Invalid Unicode escape: " + digits);
        }
    }

    private Object readNull() {
        if (!text.startsWith("null", position)) {
            throw error("Invalid JSON value");
        }
        position += 4;
        return null;
    }

    private Integer readNumber() {
        int start = position;
        if (take('-')) {
            // A sign is allowed only when followed by digits.
        }
        while (position < text.length() && Character.isDigit(text.charAt(position))) {
            position++;
        }
        if (start == position || (text.charAt(start) == '-' && start + 1 == position)) {
            throw error("Expected an integer JSON value");
        }
        try {
            return Integer.valueOf(text.substring(start, position));
        } catch (NumberFormatException exception) {
            throw error("Integer is outside the supported range");
        }
    }

    private void skipWhitespace() {
        while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
            position++;
        }
    }

    private void expect(char expected) {
        if (!take(expected)) {
            throw error("Expected '" + expected + "'");
        }
    }

    private boolean take(char expected) {
        if (position < text.length() && text.charAt(position) == expected) {
            position++;
            return true;
        }
        return false;
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at character " + position);
    }
}
