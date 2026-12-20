package com.example.digest;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** JSON decoder for REST response envelopes; no runtime dependencies. */
final class Json {
    private final String input;
    private int pos;

    private Json(String input) { this.input = input; }

    static Object decode(String input) throws IOException {
        Json parser = new Json(input);
        Object result = parser.value();
        parser.space();
        if (parser.pos != input.length()) throw parser.invalid();
        return result;
    }

    private IOException invalid() { return new IOException("Invalid JSON response at offset " + pos); }
    private void space() {
        while (pos < input.length() && " \t\r\n".indexOf(input.charAt(pos)) >= 0) pos++;
    }
    private boolean take(char c) {
        space();
        if (pos < input.length() && input.charAt(pos) == c) { pos++; return true; }
        return false;
    }
    private void require(char c) throws IOException { if (!take(c)) throw invalid(); }

    private Object value() throws IOException {
        space();
        if (pos == input.length()) throw invalid();
        char c = input.charAt(pos);
        if (c == '"') return string();
        if (c == '{') {
            pos++;
            Map<String, Object> map = new LinkedHashMap<>();
            if (take('}')) return map;
            do {
                space();
                String key = string();
                require(':');
                map.put(key, value());
            } while (take(','));
            require('}');
            return map;
        }
        if (c == '[') {
            pos++;
            ArrayList<Object> list = new ArrayList<>();
            if (take(']')) return list;
            do { list.add(value()); } while (take(','));
            require(']');
            return list;
        }
        if (input.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
        if (input.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (input.startsWith("null", pos)) { pos += 4; return null; }
        int start = pos;
        if (c == '-') pos++;
        if (pos >= input.length()) throw invalid();
        if (input.charAt(pos) == '0') pos++;
        else {
            if (input.charAt(pos) < '1' || input.charAt(pos) > '9') throw invalid();
            digits();
        }
        if (pos < input.length() && input.charAt(pos) == '.') {
            pos++;
            int fraction = pos;
            digits();
            if (pos == fraction) throw invalid();
        }
        if (pos < input.length() && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
            pos++;
            if (pos < input.length() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) pos++;
            int exponent = pos;
            digits();
            if (pos == exponent) throw invalid();
        }
        try { return new java.math.BigDecimal(input.substring(start, pos)); }
        catch (NumberFormatException e) { throw invalid(); }
    }

    private void digits() {
        while (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') pos++;
    }

    private String string() throws IOException {
        if (pos >= input.length() || input.charAt(pos++) != '"') throw invalid();
        StringBuilder out = new StringBuilder();
        while (pos < input.length()) {
            char c = input.charAt(pos++);
            if (c == '"') return out.toString();
            if (c < 0x20) throw invalid();
            if (c == '\\') {
                if (pos == input.length()) throw invalid();
                c = input.charAt(pos++);
                switch (c) {
                    case '"': case '\\': case '/': out.append(c); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            if (pos == input.length()) throw invalid();
                            int digit = Character.digit(input.charAt(pos++), 16);
                            if (digit < 0) throw invalid();
                            code = code * 16 + digit;
                        }
                        out.append((char) code);
                        break;
                    default: throw invalid();
                }
            } else out.append(c);
        }
        throw invalid();
    }
}
