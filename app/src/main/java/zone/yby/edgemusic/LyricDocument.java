package zone.yby.edgemusic;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Strict, Android-free Sidecars.cleanLyrics/readWords JSON boundary. */
public final class LyricDocument {
    public static final int MAX_CHARS = 524288;
    private static final int MAX_DEPTH = 128;
    private static final String[] KEYS = {"normal", "wordforword", "wordTranslation",
            "wordTransliteration", "translation", "transliteration"};

    private LyricDocument() { }

    /** Keeps only existing string fields in Core's fixed order, including empty strings. */
    public static Map<String, String> clean(Map<String, ?> input) throws IOException {
        if (input == null) throw invalid();
        Map<String, String> result = new LinkedHashMap<>();
        for (String key : KEYS) {
            Object value = input.get(key);
            if (value instanceof String) result.put(key, (String) value);
        }
        if (stringify(result).length() > MAX_CHARS || LyricParser.build(model(result)).isEmpty()) throw invalid();
        return result;
    }

    /** Parses strict JSON, not JSONObject's permissive comments/single-quote dialect. */
    public static LyricParser.LyricText decode(String json) throws IOException {
        if (json == null || json.length() > MAX_CHARS) throw invalid();
        return model(clean(new Parser(json).root()));
    }

    public static String encode(Map<String, ?> input) throws IOException { return stringify(clean(input)); }

    /** Model fields exist by construction; non-null empty fields are consequently preserved. */
    public static String encode(LyricParser.LyricText input) throws IOException {
        if (input == null) throw invalid();
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(KEYS[0], input.normal); fields.put(KEYS[1], input.wordforword);
        fields.put(KEYS[2], input.wordTranslation); fields.put(KEYS[3], input.wordTransliteration);
        fields.put(KEYS[4], input.translation); fields.put(KEYS[5], input.transliteration);
        return encode(fields);
    }

    private static LyricParser.LyricText model(Map<String, String> fields) {
        LyricParser.LyricText result = new LyricParser.LyricText();
        if (fields.containsKey(KEYS[0])) result.normal = fields.get(KEYS[0]);
        if (fields.containsKey(KEYS[1])) result.wordforword = fields.get(KEYS[1]);
        if (fields.containsKey(KEYS[2])) result.wordTranslation = fields.get(KEYS[2]);
        if (fields.containsKey(KEYS[3])) result.wordTransliteration = fields.get(KEYS[3]);
        if (fields.containsKey(KEYS[4])) result.translation = fields.get(KEYS[4]);
        if (fields.containsKey(KEYS[5])) result.transliteration = fields.get(KEYS[5]);
        return result;
    }

    private static String stringify(Map<String, String> fields) {
        StringBuilder output = new StringBuilder("{");
        for (Map.Entry<String, String> field : fields.entrySet()) {
            if (output.length() > 1) output.append(',');
            quote(output, field.getKey()); output.append(':'); quote(output, field.getValue());
        }
        return output.append('}').toString();
    }

    /** ECMAScript well-formed JSON.stringify uses short controls and escapes lone surrogates. */
    private static void quote(StringBuilder output, String value) {
        final char[] hex = "0123456789abcdef".toCharArray();
        output.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': output.append("\\\""); break;
                case '\\': output.append("\\\\"); break;
                case '\b': output.append("\\b"); break;
                case '\t': output.append("\\t"); break;
                case '\n': output.append("\\n"); break;
                case '\f': output.append("\\f"); break;
                case '\r': output.append("\\r"); break;
                default:
                    boolean paired = Character.isHighSurrogate(c) && i + 1 < value.length()
                            && Character.isLowSurrogate(value.charAt(i + 1))
                            || Character.isLowSurrogate(c) && i > 0 && Character.isHighSurrogate(value.charAt(i - 1));
                    if (c < 0x20 || Character.isSurrogate(c) && !paired) {
                        output.append("\\u").append(hex[(c >>> 12) & 15]).append(hex[(c >>> 8) & 15])
                                .append(hex[(c >>> 4) & 15]).append(hex[c & 15]);
                    } else output.append(c);
            }
        }
        output.append('"');
    }

    private static IOException invalid() { return new IOException("lyrics_document"); }

    private static final class Parser {
        private final String input;
        private int at;
        Parser(String input) { this.input = input; }

        Map<String, Object> root() throws IOException {
            space(); require('{');
            Map<String, Object> fields = new LinkedHashMap<>();
            space();
            if (!take('}')) {
                do {
                    space(); String key = string(); space(); require(':'); space();
                    if (peek('"')) {
                        String value = string(); if (known(key)) fields.put(key, value);
                    } else {
                        value(1); if (known(key)) fields.remove(key);
                    }
                    space();
                    if (take('}')) break;
                    require(',');
                } while (true);
            }
            space(); if (at != input.length()) throw invalid();
            return fields;
        }

        private static boolean known(String key) {
            for (String expected : KEYS) if (expected.equals(key)) return true;
            return false;
        }

        /** Safety difference from native JSON.parse: reject more than 128 nested containers. */
        private void value(int parents) throws IOException {
            space();
            if (peek('"')) { string(); return; }
            if (peek('{') || peek('[')) {
                if (parents >= MAX_DEPTH) throw invalid();
                boolean object = take('{'); if (!object) require('[');
                char close = object ? '}' : ']'; space();
                if (take(close)) return;
                do {
                    if (object) { space(); string(); space(); require(':'); }
                    value(parents + 1); space();
                    if (take(close)) return;
                    require(',');
                } while (true);
            }
            if (peek('t')) { literal("true"); return; }
            if (peek('f')) { literal("false"); return; }
            if (peek('n')) { literal("null"); return; }
            number();
        }

        private void number() throws IOException {
            take('-');
            if (take('0')) {
                if (digit()) throw invalid();
            } else {
                if (at >= input.length() || input.charAt(at) < '1' || input.charAt(at) > '9') throw invalid();
                while (digit()) at++;
            }
            if (take('.')) { if (!digit()) throw invalid(); while (digit()) at++; }
            if (take('e') || take('E')) {
                if (!take('+')) take('-');
                if (!digit()) throw invalid(); while (digit()) at++;
            }
            // Deliberately do not convert: JSON numbers such as 1e999 are legal but not strings.
        }

        private boolean digit() { return at < input.length() && input.charAt(at) >= '0' && input.charAt(at) <= '9'; }
        private void literal(String text) throws IOException {
            if (!input.startsWith(text, at)) throw invalid(); at += text.length();
        }
        private String string() throws IOException {
            require('"'); StringBuilder output = new StringBuilder();
            while (at < input.length()) {
                char c = input.charAt(at++);
                if (c == '"') return output.toString();
                if (c < 0x20) throw invalid();
                if (c != '\\') { output.append(c); continue; }
                if (at >= input.length()) throw invalid();
                char escape = input.charAt(at++);
                switch (escape) {
                    case '"': case '\\': case '/': output.append(escape); break;
                    case 'b': output.append('\b'); break;
                    case 'f': output.append('\f'); break;
                    case 'n': output.append('\n'); break;
                    case 'r': output.append('\r'); break;
                    case 't': output.append('\t'); break;
                    case 'u':
                        if (input.length() - at < 4) throw invalid();
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            char h = input.charAt(at++);
                            int nibble = h >= '0' && h <= '9' ? h - '0' : h >= 'a' && h <= 'f' ? h - 'a' + 10
                                    : h >= 'A' && h <= 'F' ? h - 'A' + 10 : -1;
                            if (nibble < 0) throw invalid(); code = code * 16 + nibble;
                        }
                        output.append((char) code); break;
                    default: throw invalid();
                }
            }
            throw invalid();
        }
        private void space() {
            while (at < input.length()) {
                char c = input.charAt(at);
                if (c != ' ' && c != '\t' && c != '\n' && c != '\r') break;
                at++;
            }
        }
        private boolean peek(char c) { return at < input.length() && input.charAt(at) == c; }
        private boolean take(char c) { if (!peek(c)) return false; at++; return true; }
        private void require(char c) throws IOException { if (!take(c)) throw invalid(); }
    }
}
