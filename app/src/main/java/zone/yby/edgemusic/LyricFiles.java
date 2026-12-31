package zone.yby.edgemusic;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Sidecars.readLrc/readWords adapted to app-private URI-associated lyric attachments. */
public final class LyricFiles {
    public static final int MAX_BYTES = 524288;
    private final File directory;

    public LyricFiles(File filesDirectory) { directory = new File(filesDirectory, "attached-lyrics-v1"); }

    public static String readLrc(InputStream stream) throws IOException {
        String text = legacyLrc(stream);
        // LRC has both the original byte limit and Core cleanLyrics' serialized UTF-16 limit.
        LyricDocument.encode(java.util.Collections.singletonMap("normal", text));
        return text;
    }

    private static String legacyLrc(InputStream stream) throws IOException {
        String decoded = readUtf8(stream, MAX_BYTES);
        if (decoded.isEmpty()) throw new IOException("lyrics_empty");
        String text = decoded.startsWith("\uFEFF") ? decoded.substring(1) : decoded;
        LyricParser.LyricText input = new LyricParser.LyricText(); input.normal = text;
        if (LyricParser.build(input).isEmpty()) throw new IOException("lyrics_invalid");
        return text;
    }

    private static String readUtf8(InputStream stream, int maximumBytes) throws IOException {
        if (stream == null) throw new IOException("lyrics_read");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = stream.read(buffer)) != -1) {
            if (count == 0) { // A defensive fallback for nonconforming stream implementations.
                int one = stream.read();
                if (one < 0) break;
                if (bytes.size() >= maximumBytes) throw new IOException("lyrics_size");
                bytes.write(one);
            } else {
                if (count > maximumBytes - bytes.size()) throw new IOException("lyrics_size");
                bytes.write(buffer, 0, count);
            }
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        } catch (CharacterCodingException e) { throw new IOException("lyrics_encoding", e); }
    }

    public synchronized String read(String provider, String owner, String kind, String id) throws IOException {
        return readWords(provider, owner, kind, id).normal;
    }

    public synchronized LyricParser.LyricText readWords(String provider, String owner, String kind, String id) throws IOException {
        File document = target(provider, owner, kind, id, ".lyrics");
        if (document.exists()) {
            // Existing empty means no words, like Core readWords. Corruption must not silently
            // revive a stale .5 attachment, including when a newer attachment was cleared.
            try (InputStream stream = new FileInputStream(document)) {
                String json = readUtf8(stream, LyricDocument.MAX_CHARS * 3);
                return json.isEmpty() ? new LyricParser.LyricText() : LyricDocument.decode(json);
            }
        }
        File legacy = target(provider, owner, kind, id, ".lrc");
        LyricParser.LyricText result = new LyricParser.LyricText();
        if (legacy.exists()) {
            // Preserve .5's accepted files without rewriting/deleting them; fresh writes use
            // the stricter Core JSON boundary. This is compatibility, not automatic migration.
            try (InputStream stream = new FileInputStream(legacy)) { result.normal = legacyLrc(stream); }
        }
        return result;
    }

    public synchronized void write(String provider, String owner, String kind, String id, String text) throws IOException {
        if (text == null) throw new IOException("lyrics_invalid");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        final String normal;
        try (InputStream stream = new java.io.ByteArrayInputStream(bytes)) { normal = readLrc(stream); }
        // Attaching LRC replaces the entire edition; old translated/word fields do not survive.
        writeWords(provider, owner, kind, id, java.util.Collections.singletonMap("normal", normal));
    }

    public synchronized void writeWords(String provider, String owner, String kind, String id,
                                       java.util.Map<String, ?> words) throws IOException {
        byte[] bytes = LyricDocument.encode(words).getBytes(StandardCharsets.UTF_8);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("lyrics_directory");
        File target = target(provider, owner, kind, id, ".lyrics");
        File temporary = File.createTempFile("lyrics-", ".tmp", directory);
        try {
            try (FileOutputStream stream = new FileOutputStream(temporary)) {
                stream.write(bytes); stream.getFD().sync();
            }
            // Same-filesystem rename replaces the old good file without a delete gap on Android/Linux.
            if (!temporary.renameTo(target)) throw new IOException("lyrics_write");
        } finally {
            if (temporary.exists() && !temporary.delete()) temporary.deleteOnExit();
        }
    }

    private File target(String provider, String owner, String kind, String id, String extension) {
        // Length-prefix the full tuple: unlike bracket/comma concatenation, arbitrary IDs cannot collide.
        StringBuilder key = new StringBuilder();
        for (String part : new String[]{provider, owner, kind, id}) {
            String value = part == null ? "" : part;
            key.append(value.length()).append(':').append(value);
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder name = new StringBuilder();
            for (byte b : hash) name.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            return new File(directory, name + extension);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
