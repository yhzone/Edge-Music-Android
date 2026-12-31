import zone.yby.edgemusic.LyricDocument;
import zone.yby.edgemusic.LyricParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Only invented tokens are used. No network, audio, or copyrighted lyric fixtures. */
public final class LyricDocumentTest {
    private static int checks;
    private static final String VALID = "[00:00]token";
    private static final String[] KEYS = {"normal", "wordforword", "wordTranslation", "wordTransliteration", "translation", "transliteration"};
    private interface Action { void run() throws IOException; }
    private static void equal(Object expected, Object actual) {
        checks++; if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static void reject(Action action) throws IOException {
        checks++;
        try { action.run(); throw new AssertionError("accepted invalid document"); } catch (IOException expected) { }
    }
    private static Map<String, Object> fields() {
        Map<String, Object> result = new LinkedHashMap<>(); result.put("normal", VALID); return result;
    }
    private static String repeated(char c, int count) {
        char[] chars = new char[count]; Arrays.fill(chars, c); return new String(chars);
    }
    private static List<String> values(LyricParser.LyricText text) {
        return Arrays.asList(text.normal, text.wordforword, text.wordTranslation, text.wordTransliteration, text.translation, text.transliteration);
    }
    public static void main(String[] arguments) throws Exception {
        if (arguments.length > 0) { dump(); return; }
        Map<String, Object> source = fields();
        source.put("wordforword", "[0,300](0,300,0)token"); source.put("wordTranslation", "[00:00]字甲");
        source.put("wordTransliteration", "[00:00]zi"); source.put("translation", ""); source.put("transliteration", "[00:00]to");
        String encoded = LyricDocument.encode(source);
        equal(new ArrayList<>(Arrays.asList(KEYS)), new ArrayList<>(LyricDocument.clean(source).keySet()));
        equal(Arrays.asList(VALID, "[0,300](0,300,0)token", "[00:00]字甲", "[00:00]zi", "", "[00:00]to"), values(LyricDocument.decode(encoded)));
        equal(encoded, LyricDocument.encode(LyricDocument.clean(source)));
        for (String key : KEYS) {
            Map<String, Object> only = new LinkedHashMap<>(); only.put(key, VALID);
            if (key.equals("normal") || key.equals("wordforword")) equal(VALID, LyricDocument.clean(only).get(key));
            else reject(() -> LyricDocument.encode(only));
        }
        for (Object nonString : new Object[]{null, Boolean.TRUE, 1, Collections.emptyList(), Collections.emptyMap()}) {
            Map<String, Object> map = fields(); map.put("translation", nonString); map.put("unknown", nonString);
            equal("{\"normal\":\"[00:00]token\"}", LyricDocument.encode(map));
        }
        for (String invalid : invalidJson()) reject(() -> LyricDocument.decode(invalid));
        equal(VALID, LyricDocument.decode("{\"normal\":\"bad\",\"normal\":\"[00:00]token\"}").normal);
        reject(() -> LyricDocument.decode("{\"normal\":\"[00:00]token\",\"normal\":null}"));
        equal("", LyricDocument.decode("{\"normal\":\"[00:00]token\",\"translation\":\"text\",\"translation\":0}").translation);
        equal(VALID, LyricDocument.decode(" { \"normal\" : \"[00:00]token\", \"x\": [1e999, -0, 1.2e-3, true, false, null, {}, []] }\n").normal);
        equal(VALID, LyricDocument.decode("{\"nor\\u006dal\":\"[00:00]token\"}").normal);
        String controls = "\"\\/\b\t\n\f\r\u0000\u001f\u2028\u2029";
        source = fields(); source.put("translation", controls);
        equal(controls, LyricDocument.decode(LyricDocument.encode(source)).translation);
        equal(true, LyricDocument.encode(source).contains("\\b\\t\\n\\f\\r\\u0000\\u001f"));
        for (String surrogate : new String[]{"\ud800", "\udc00", "\ud800x\udc00", "\ud83d\ude00", "\ud800\ud83d\ude00\udc00"}) {
            Map<String, Object> map = fields(); map.put("translation", surrogate);
            equal(surrogate, LyricDocument.decode(LyricDocument.encode(map)).translation);
        }
        source = fields(); source.put("translation", "\ud800");
        equal(true, LyricDocument.encode(source).contains("\\ud800"));
        source.put("translation", "\ud83d\ude00"); equal(true, LyricDocument.encode(source).contains("\ud83d\ude00"));
        equal("\ud800", LyricDocument.decode("{\"normal\":\"[00:00]token\",\"translation\":\"\\ud800\"}").translation);
        equal("\ud800", LyricDocument.decode("{\"normal\":\"[00:00]token\",\"translation\":\"\ud800\"}").translation);
        Map<String, Object> edge = fields();
        int overhead = LyricDocument.encode(edge).length();
        edge.put("normal", VALID + repeated('中', LyricDocument.MAX_CHARS - overhead));
        String maximum = LyricDocument.encode(edge);
        equal(Integer.valueOf(LyricDocument.MAX_CHARS), Integer.valueOf(maximum.length()));
        equal(true, maximum.getBytes(StandardCharsets.UTF_8).length > LyricDocument.MAX_CHARS);
        equal(edge.get("normal"), LyricDocument.decode(maximum).normal);
        edge.put("normal", edge.get("normal") + "x"); reject(() -> LyricDocument.encode(edge));
        reject(() -> LyricDocument.decode(maximum + " "));
        Map<String, Object> escapeEdge = fields();
        int room = LyricDocument.MAX_CHARS - LyricDocument.encode(escapeEdge).length();
        escapeEdge.put("normal", VALID + repeated('\n', room / 2));
        equal(true, LyricDocument.encode(escapeEdge).length() <= LyricDocument.MAX_CHARS);
        escapeEdge.put("normal", escapeEdge.get("normal") + "\n"); reject(() -> LyricDocument.encode(escapeEdge));
        String deepPrefix = "{\"normal\":\"[00:00]token\",\"unknown\":";
        equal(VALID, LyricDocument.decode(deepPrefix + repeated('[', 127) + "0" + repeated(']', 127) + "}").normal);
        reject(() -> LyricDocument.decode(deepPrefix + repeated('[', 128) + "0" + repeated(']', 128) + "}"));
        reject(() -> LyricDocument.clean(null)); reject(() -> LyricDocument.decode(null));
        reject(() -> LyricDocument.encode((LyricParser.LyricText) null));
        LyricParser.LyricText model = new LyricParser.LyricText(); model.normal = VALID;
        equal(6, LyricDocument.clean(toMap(model)).size());
        equal(values(model), values(LyricDocument.decode(LyricDocument.encode(model))));
        System.out.println("LyricDocumentTest: " + checks + " assertions passed");
    }

    private static Map<String, Object> toMap(LyricParser.LyricText text) {
        Map<String, Object> map = new LinkedHashMap<>(); List<String> entries = values(text);
        for (int i = 0; i < KEYS.length; i++) map.put(KEYS[i], entries.get(i)); return map;
    }
    private static List<String> invalidJson() {
        return Arrays.asList("", " ", "null", "true", "[]", "[{}]", "\uFEFF{\"normal\":\"[00:00]token\"}",
            "{}", "{\"normal\":\"\"}", "{\"normal\":\"not timed\"}", "{\"normal\":\"[00:00]作词：token\"}",
            "{\"translation\":\"[00:00]only translated\"}", "{normal:\"[00:00]token\"}", "{'normal':'[00:00]token'}",
            "{/*x*/\"normal\":\"[00:00]token\"}", "{\"normal\":\"[00:00]token\",}",
            "{\"normal\":\"[00:00]token\"}x", "{\"normal\":\"[00:00]token\"}//comment", "{\"normal\":\"[00:00]token\",\"x\":[0,]}",
            "{\"normal\":\"[00:00]token\",\"x\":01}", "{\"normal\":\"[00:00]token\",\"x\":+1}",
            "{\"normal\":\"[00:00]token\",\"x\":.1}", "{\"normal\":\"[00:00]token\",\"x\":1.}",
            "{\"normal\":\"[00:00]token\",\"x\":1e}", "{\"normal\":\"[00:00]token\",\"x\":-}",
            "{\"normal\":\"[00:00]token\",\"x\":NaN}", "{\"normal\":\"[00:00]token\",\"x\":Infinity}",
            "{\"normal\":\"[00:00]token\",\"x\":True}", "{\"normal\":\"[00:00]token\",\"x\":undefined}",
            "{\"normal\":\"[00:00]token\",\"x\":\"\\x00\"}", "{\"normal\":\"[00:00]token\",\"x\":\"\\u00xz\"}",
            "{\"normal\":\"[00:00]token\",\"x\":\"\\u123\"}", "{\"normal\":\"[00:00]token\",\"x\":\"raw\nnewline\"}",
            "{\"normal\":\"[00:00]token\",\"x\":\"\u0000\"}", "{\"normal\":\"[00:00]token\",\"x\":\"unterminated}",
            "{\"normal\":\"[00:00]token\",\"x\":tru}", "{\"normal\":\"[00:00]token\",\"x\":falsefalse}",
            "{\"normal\":\"[00:00]token\",\"x\":{\"a\" 1}}", "{\"normal\":\"[00:00]token\",\"x\":[,0]}",
            "{\"normal\":\"[00:00]token\"\u00a0}");
    }

    private static void dump() {
        List<String> inputs = new ArrayList<>(invalidJson());
        inputs.add("{\"normal\":\"[00:00]token\",\"x\":[1e999,{},[true,false,null]],\"translation\":\"\\ud800\"}");
        for (int i = 0; i < 100; i++) inputs.add("{\"normal\":\"[00:00]token-" + i + "\",\"translation\":\"[00:00]aux-" + i + "\"}");
        inputs.add("{\"normal\":\"[00:00]token\",\"normal\":null}");
        inputs.add("{\"normal\":0,\"normal\":\"[00:00]token\"}");
        StringBuilder result = new StringBuilder("[");
        for (String input : inputs) {
            if (result.length() > 1) result.append(',');
            result.append("{\"op\":\"decode\",\"input\":"); quote(result, input); result.append(",\"actual\":");
            try { list(result, values(LyricDocument.decode(input))); } catch (IOException expected) { result.append("null"); }
            result.append('}');
        }
        for (String extra : new String[]{"", "\"\\/\b\t\n\f\r\u0000\u001f", "\ud800", "\udc00", "\ud83d\ude00", "\u2028\u2029", "甲乙"}) {
            Map<String, Object> map = fields(); map.put("translation", extra); map.put("unknown", false);
            result.append(",{\"op\":\"encode\",\"input\":{\"normal\":"); quote(result, VALID);
            result.append(",\"translation\":"); quote(result, extra); result.append(",\"unknown\":false},\"actual\":");
            try { quote(result, LyricDocument.encode(map)); } catch (IOException expected) { result.append("null"); }
            result.append('}');
        }
        System.out.println(result.append(']'));
    }
    private static void list(StringBuilder out, List<String> values) {
        out.append('['); for (int i = 0; i < values.size(); i++) { if (i > 0) out.append(','); quote(out, values.get(i)); } out.append(']');
    }
    private static void quote(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 32 || Character.isSurrogate(c)) out.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c));
            else out.append(c);
        }
        out.append('"');
    }
}
