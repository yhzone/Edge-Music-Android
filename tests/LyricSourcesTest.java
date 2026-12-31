import zone.yby.edgemusic.LyricFiles;
import zone.yby.edgemusic.LyricParser;
import zone.yby.edgemusic.LyricSources;
import zone.yby.edgemusic.LyricPlaybackSample;
import zone.yby.edgemusic.LyricDocument;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;

/** All fixtures are invented text, not fetched or transcribed lyrics. */
public final class LyricSourcesTest {
    private static int checks;
    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static String read(String input) throws IOException {
        return LyricFiles.readLrc(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
    }
    private static void rejected(byte[] input) {
        checks++;
        try { LyricFiles.readLrc(new ByteArrayInputStream(input)); throw new AssertionError("accepted invalid text"); }
        catch (IOException expected) { /* bounded, invalid or malformed */ }
    }
    private interface IoAction { void run() throws IOException; }
    private static void rejects(IoAction action) {
        checks++;
        try { action.run(); throw new AssertionError("expected IOException"); }
        catch (IOException expected) { /* validation or atomic file failure */ }
    }
    private static String fill(String prefix, char value, int length) {
        StringBuilder result = new StringBuilder(prefix);
        while (result.length() < length) result.append(value);
        return result.toString();
    }
    private static Path sidecar(Path root, String extension, String... tuple) throws Exception {
        // Independent fixture calculation, not production private-path reflection.
        StringBuilder identity = new StringBuilder();
        for (String part : tuple) {
            String text = part == null ? "" : part;
            identity.append(text.length()).append(':').append(text);
        }
        StringBuilder hex = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(identity.toString().getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format(Locale.ROOT, "%02x", value & 255));
        }
        return root.resolve("attached-lyrics-v1").resolve(hex.toString() + extension);
    }
    private static void noTemporaryFiles(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            equal(Long.valueOf(0), Long.valueOf(paths.filter(p -> p.toString().endsWith(".tmp")).count()));
        }
    }
    public static void main(String[] arguments) throws Exception {
        String[] keys = {"normal", "wordforword", "translation", "wordTranslation", "wordTransliteration", "transliteration"};
        String[] wire = {"lrc", "yrc", "tlyric", "ytlrc", "yromalrc", "romalrc"};
        Map<String, Object> source = new HashMap<>(), ncm = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            source.put(keys[i], "token-" + i);
            ncm.put(wire[i], Collections.singletonMap("lyric", "token-" + i));
        }
        for (LyricParser.LyricText parsed : new LyricParser.LyricText[]{LyricSources.fields(source), LyricSources.netease(ncm)}) {
            equal("token-0", parsed.normal); equal("token-1", parsed.wordforword);
            equal("token-2", parsed.translation); equal("token-3", parsed.wordTranslation);
            equal("token-4", parsed.wordTransliteration); equal("token-5", parsed.transliteration);
        }
        equal("", LyricSources.fields(null).normal); equal("", LyricSources.netease(null).normal);
        for (Object malformed : new Object[]{null, 12, true, Collections.emptyList(), Collections.singletonMap("ignored", "token")}) {
            source.put("normal", malformed); ncm.put("lrc", malformed);
            equal("", LyricSources.fields(source).normal); equal("", LyricSources.netease(ncm).normal);
            ncm.put("lrc", Collections.singletonMap("lyric", malformed));
            equal("", LyricSources.netease(ncm).normal);
        }
        equal("[00:00.000]token", read("\uFEFF[00:00.000]token"));
        equal(Long.valueOf(10000), Long.valueOf(LyricPlaybackSample.position(9750, 10000, "ended")));
        equal(Long.valueOf(9750), Long.valueOf(LyricPlaybackSample.position(9750, 10000, "playing")));
        equal(Long.valueOf(100), Long.valueOf(LyricPlaybackSample.position(100, 10000, "paused")));
        equal(Long.valueOf(9750), Long.valueOf(LyricPlaybackSample.position(9750, 0, "ended")));
        equal(Long.valueOf(0), Long.valueOf(LyricPlaybackSample.position(-1, 0, null)));
        LyricParser.LyricText terminal = new LyricParser.LyricText();
        terminal.normal = "[00:09.900]<00:09.900>token<00:10.000>";
        java.util.List<LyricParser.Line> terminalLines = LyricParser.build(terminal);
        equal(Integer.valueOf(-1), Integer.valueOf(LyricParser.lineAt(terminalLines,
            LyricPlaybackSample.position(9750, 10000, "ended"))));
        equal("token", LyricParser.heldCue(terminalLines,
            LyricPlaybackSample.position(9750, 10000, "ended")).text);
        equal("[00:01.000]甲乙\r\n", read("[00:01.000]甲乙\r\n"));
        rejected(new byte[0]); rejected("unclocked token".getBytes(StandardCharsets.UTF_8));
        rejected("[00:00]作词：token".getBytes(StandardCharsets.UTF_8)); rejected(new byte[]{(byte)0xc3, 0x28});
        int wrapperChars = LyricDocument.encode(Collections.singletonMap("normal", "[00:00]t")).length() - "[00:00]t".length();
        String maximum = fill("[00:00]t", 'x', LyricDocument.MAX_CHARS - wrapperChars);
        equal(Integer.valueOf(LyricDocument.MAX_CHARS), Integer.valueOf(LyricDocument.encode(Collections.singletonMap("normal", maximum)).length()));
        equal(maximum, read(maximum));
        rejected((maximum + "x").getBytes(StandardCharsets.UTF_8));
        String legacyMaximum = fill("[00:00]t", 'x', LyricFiles.MAX_BYTES);
        rejected(legacyMaximum.getBytes(StandardCharsets.UTF_8));
        rejected((legacyMaximum + "x").getBytes(StandardCharsets.UTF_8));
        String escapedOversize = fill("[00:00]t", '\\', LyricDocument.MAX_CHARS / 2 + 16);
        rejected(escapedOversize.getBytes(StandardCharsets.UTF_8));
        rejects(() -> LyricFiles.readLrc(null));
        final boolean[] streamClosed = {false};
        ByteArrayInputStream callerStream = new ByteArrayInputStream("[00:00]stream-token".getBytes(StandardCharsets.UTF_8)) {
            @Override public void close() throws IOException { streamClosed[0] = true; super.close(); }
        };
        equal("[00:00]stream-token", LyricFiles.readLrc(callerStream));
        equal(Boolean.FALSE, Boolean.valueOf(streamClosed[0]));
        final boolean[] invalidClosed = {false};
        ByteArrayInputStream invalidCallerStream = new ByteArrayInputStream("bad".getBytes(StandardCharsets.UTF_8)) {
            @Override public void close() throws IOException { invalidClosed[0] = true; super.close(); }
        };
        rejects(() -> LyricFiles.readLrc(invalidCallerStream));
        equal(Boolean.FALSE, Boolean.valueOf(invalidClosed[0]));
        // Nonconforming streams returning zero for a bulk read must still be bounded.
        ByteArrayInputStream zeroRead = new ByteArrayInputStream("[00:00]zero-token".getBytes(StandardCharsets.UTF_8)) {
            @Override public synchronized int read(byte[] bytes, int off, int len) { return 0; }
        };
        equal("[00:00]zero-token", LyricFiles.readLrc(zeroRead));
        Path directory = Files.createTempDirectory("edgemusic-lyric-files-test-").toRealPath();
        try {
            LyricFiles files = new LyricFiles(directory.toFile());
            equal("", files.read("local", "owner", "songs", "../untrusted"));
            equal("", files.readWords("local", "owner", "songs", "../untrusted").normal);
            equal(Boolean.FALSE, Boolean.valueOf(Files.exists(directory.resolve("attached-lyrics-v1"))));
            files.write("local", "owner", "songs", "../untrusted", "[00:00]token-a");
            equal("[00:00]token-a", files.read("local", "owner", "songs", "../untrusted"));
            equal("", files.read("local", "other", "songs", "../untrusted"));
            files.write("local", "owner", "songs", "../untrusted", "[00:01]token-b");
            equal("[00:01]token-b", files.read("local", "owner", "songs", "../untrusted"));
            files.write("a,b", "c", "songs", "id", "[00:00]tuple-a");
            files.write("a", "b,c", "songs", "id", "[00:00]tuple-b");
            equal("[00:00]tuple-a", files.read("a,b", "c", "songs", "id"));
            equal("[00:00]tuple-b", files.read("a", "b,c", "songs", "id"));
            try { files.write("local", "owner", "songs", "../untrusted", "bad"); throw new AssertionError("bad write"); }
            catch (IOException expected) { checks++; }
            equal("[00:01]token-b", files.read("local", "owner", "songs", "../untrusted"));
            noTemporaryFiles(directory);

            Path legacy = sidecar(directory, ".lrc", "local", "device", "songs", "fixture/legacy");
            Path json = sidecar(directory, ".lyrics", "local", "device", "songs", "fixture/legacy");
            byte[] legacyBytes = "\uFEFF[00:00]legacy-token".getBytes(StandardCharsets.UTF_8);
            Files.write(legacy, legacyBytes);
            equal("[00:00]legacy-token", files.readWords("local", "device", "songs", "fixture/legacy").normal);
            equal(Boolean.FALSE, Boolean.valueOf(Files.exists(json)));
            equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(legacyBytes, Files.readAllBytes(legacy))));

            Map<String, Object> six = new HashMap<>();
            six.put("normal", "[00:00]primary-token");
            six.put("wordforword", "[0,1000](0,500,0)primary-(500,500,0)token");
            six.put("translation", "[00:00]translation-token");
            six.put("wordTranslation", "[00:00]word-translation-token");
            six.put("wordTransliteration", "[00:00]word-phonetic-token");
            six.put("transliteration", "[00:00]phonetic-token");
            six.put("unknown", "must-not-persist");
            files.writeWords("local", "device", "songs", "fixture/legacy", six);
            LyricParser.LyricText restored = files.readWords("local", "device", "songs", "fixture/legacy");
            equal(six.get("normal"), restored.normal); equal(six.get("wordforword"), restored.wordforword);
            equal(six.get("translation"), restored.translation); equal(six.get("wordTranslation"), restored.wordTranslation);
            equal(six.get("wordTransliteration"), restored.wordTransliteration); equal(six.get("transliteration"), restored.transliteration);
            equal(LyricDocument.encode(six), new String(Files.readAllBytes(json), StandardCharsets.UTF_8));
            equal(Boolean.FALSE, Boolean.valueOf(new String(Files.readAllBytes(json), StandardCharsets.UTF_8).contains("unknown")));
            equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(legacyBytes, Files.readAllBytes(legacy))));
            equal("[00:00]primary-token", files.read("local", "device", "songs", "fixture/legacy"));

            // A manual LRC attachment replaces the whole document, including old auxiliaries.
            files.write("local", "device", "songs", "fixture/legacy", "[00:02]replacement-token");
            restored = files.readWords("local", "device", "songs", "fixture/legacy");
            equal("[00:02]replacement-token", restored.normal); equal("", restored.wordforword);
            equal("", restored.translation); equal("", restored.wordTranslation);
            equal("", restored.wordTransliteration); equal("", restored.transliteration);
            equal("{\"normal\":\"[00:02]replacement-token\"}", new String(Files.readAllBytes(json), StandardCharsets.UTF_8));
            equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(legacyBytes, Files.readAllBytes(legacy))));
            byte[] good = Files.readAllBytes(json);
            rejects(() -> files.write("local", "device", "songs", "fixture/legacy", null));
            rejects(() -> files.write("local", "device", "songs", "fixture/legacy", legacyMaximum));
            rejects(() -> files.write("local", "device", "songs", "fixture/legacy", escapedOversize));
            rejects(() -> files.writeWords("local", "device", "songs", "fixture/legacy", null));
            rejects(() -> files.writeWords("local", "device", "songs", "fixture/legacy", Collections.singletonMap("normal", "not timed")));
            equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(good, Files.readAllBytes(json))));
            noTemporaryFiles(directory);

            // New storage takes precedence even when empty/corrupt: never hide damage via legacy.
            Files.write(json, new byte[0]);
            restored = files.readWords("local", "device", "songs", "fixture/legacy");
            equal("", restored.normal); equal("", restored.wordforword); equal("", restored.translation);
            equal("", restored.wordTranslation); equal("", restored.wordTransliteration); equal("", restored.transliteration);
            equal("", files.read("local", "device", "songs", "fixture/legacy"));
            String goodJson = "{\"normal\":\"[00:00]json-token\"}";
            Files.write(json, fill(goodJson, ' ', LyricDocument.MAX_CHARS).getBytes(StandardCharsets.UTF_8));
            equal("[00:00]json-token", files.readWords("local", "device", "songs", "fixture/legacy").normal);
            for (byte[] corrupt : new byte[][]{
                    "{broken".getBytes(StandardCharsets.UTF_8),
                    "{}".getBytes(StandardCharsets.UTF_8),
                    "{\"normal\":12}".getBytes(StandardCharsets.UTF_8),
                    "{\"normal\":\"not timed\"}".getBytes(StandardCharsets.UTF_8),
                    "{\"normal\":\"[00:00]作词：fixture\"}".getBytes(StandardCharsets.UTF_8),
                    ("\uFEFF" + goodJson).getBytes(StandardCharsets.UTF_8),
                    new byte[]{(byte) 0xc3, 0x28},
                    fill(goodJson, ' ', LyricDocument.MAX_CHARS + 1).getBytes(StandardCharsets.UTF_8),
                    new byte[LyricDocument.MAX_CHARS * 3 + 1]}) {
                Files.write(json, corrupt);
                rejects(() -> files.readWords("local", "device", "songs", "fixture/legacy"));
                equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(corrupt, Files.readAllBytes(json))));
                equal(Boolean.TRUE, Boolean.valueOf(java.util.Arrays.equals(legacyBytes, Files.readAllBytes(legacy))));
            }
            String canonicalOversizeJson = "{\"normal\":\"" + maximum + "x\"}";
            Files.write(json, canonicalOversizeJson.getBytes(StandardCharsets.UTF_8));
            rejects(() -> files.readWords("local", "device", "songs", "fixture/legacy"));

            // UTF-16 JSON limits differ from LRC's byte limit; this JSON is >512KiB UTF-8.
            String multibyte = fill("[00:00]", '界', 180000);
            String multiJson = LyricDocument.encode(Collections.singletonMap("normal", multibyte));
            equal(Boolean.TRUE, Boolean.valueOf(multiJson.length() < LyricDocument.MAX_CHARS));
            equal(Boolean.TRUE, Boolean.valueOf(multiJson.getBytes(StandardCharsets.UTF_8).length > LyricFiles.MAX_BYTES));
            Files.write(json, multiJson.getBytes(StandardCharsets.UTF_8));
            equal(multibyte, files.readWords("local", "device", "songs", "fixture/legacy").normal);
            files.writeWords("local", "device", "songs", "fixture/legacy", Collections.singletonMap("normal", multibyte));
            equal(multibyte, files.readWords("local", "device", "songs", "fixture/legacy").normal);
            rejects(() -> files.write("local", "device", "songs", "fixture/legacy", multibyte));
            equal(multibyte, files.readWords("local", "device", "songs", "fixture/legacy").normal);

            // Preserve .5's previously accepted raw-LRC maximum when no JSON exists.
            Path oldMaximum = sidecar(directory, ".lrc", "local", "device", "songs", "old-maximum");
            Path newMaximum = sidecar(directory, ".lyrics", "local", "device", "songs", "old-maximum");
            Files.write(oldMaximum, legacyMaximum.getBytes(StandardCharsets.UTF_8));
            equal(legacyMaximum, files.readWords("local", "device", "songs", "old-maximum").normal);
            equal(Boolean.FALSE, Boolean.valueOf(Files.exists(newMaximum)));
            equal(Integer.valueOf(LyricFiles.MAX_BYTES), Integer.valueOf(Files.readAllBytes(oldMaximum).length));
            Path oldMalformed = sidecar(directory, ".lrc", "local", "device", "songs", "old-malformed");
            Files.write(oldMalformed, new byte[]{(byte) 0xc3, 0x28});
            rejects(() -> files.readWords("local", "device", "songs", "old-malformed"));

            // A directory occupying the final path forces rename failure after temp creation.
            Path collision = sidecar(directory, ".lyrics", "local", "device", "songs", "rename-collision");
            Files.createDirectory(collision); Files.write(collision.resolve("owned-marker"), new byte[]{42});
            Path collisionLegacy = sidecar(directory, ".lrc", "local", "device", "songs", "rename-collision");
            Files.write(collisionLegacy, "[00:00]collision-legacy".getBytes(StandardCharsets.UTF_8));
            rejects(() -> files.write("local", "device", "songs", "rename-collision", "[00:00]not-published"));
            equal(Integer.valueOf(42), Integer.valueOf(Files.readAllBytes(collision.resolve("owned-marker"))[0]));
            equal("[00:00]collision-legacy", new String(Files.readAllBytes(collisionLegacy), StandardCharsets.UTF_8));
            noTemporaryFiles(directory);
            files.write("local", "device", "songs", "exact-maximum", maximum);
            equal(maximum, files.readWords("local", "device", "songs", "exact-maximum").normal);
            equal(Integer.valueOf(LyricDocument.MAX_CHARS), Integer.valueOf(new String(Files.readAllBytes(
                sidecar(directory, ".lyrics", "local", "device", "songs", "exact-maximum")), StandardCharsets.UTF_8).length()));
            Path blockedRoot = directory.resolve("blocked-root"); Files.createDirectory(blockedRoot);
            Files.write(blockedRoot.resolve("attached-lyrics-v1"), new byte[]{7});
            LyricFiles blocked = new LyricFiles(blockedRoot.toFile());
            rejects(() -> blocked.write("local", "device", "songs", "id", "[00:00]token"));
            equal(Integer.valueOf(7), Integer.valueOf(Files.readAllBytes(blockedRoot.resolve("attached-lyrics-v1"))[0]));
            noTemporaryFiles(directory);
        } finally {
            // Only remove the real, newly created test directory; never follow a caller-supplied path.
            if (!directory.getFileName().toString().startsWith("edgemusic-lyric-files-test-")) throw new AssertionError("unsafe cleanup");
            try (Stream<Path> paths = Files.walk(directory)) {
                Path[] owned = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
                for (Path path : owned) {
                    if (!path.toAbsolutePath().normalize().startsWith(directory)) throw new AssertionError("outside test directory");
                    Files.delete(path);
                }
            }
        }
        System.out.println("LyricSourcesTest: " + checks + " checks passed");
    }
}
