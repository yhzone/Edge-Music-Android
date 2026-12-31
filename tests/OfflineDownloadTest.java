package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Pure invented fixtures; no download, network, account, or device storage is touched. */
public final class OfflineDownloadTest {
    private static int checks;

    private static void equal(Object expected, Object actual) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(expected + " != " + actual);
        }
    }

    private static void check(boolean value) {
        checks++;
        if (!value) throw new AssertionError("check " + checks);
    }

    private static void deleteTree(Path root) throws IOException {
        if (root == null) return;
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            });
        }
    }

    private static Entry source(String provider, String owner, String id, String title) {
        Entry entry = new Entry(provider, owner, "songs", id, title, "示例歌手");
        entry.cover = "https://example.invalid/cover.jpg?signature=secret";
        entry.artistId = "artist-1";
        entry.albumId = "album-1";
        entry.albumName = "示例专辑";
        entry.artistNames = "示例歌手";
        entry.duration = 2345;
        return entry;
    }

    private static void localEntryRules() {
        Entry original = source("netease", "direct-scope", "123456", "示例标题");
        original.playable = false;
        Entry local = OfflineDownload.localEntry(42L, "file:///storage/emulated/0/a.mp3", original);
        equal("local", local.provider);
        equal("device", local.owner);
        equal("songs", local.kind);
        equal("download-42", local.id);
        equal("示例标题", local.title);
        equal("示例歌手", local.subtitle);
        equal("", local.cover);
        equal("file:///storage/emulated/0/a.mp3", local.localPath);
        equal("artist-1", local.artistId);
        equal("album-1", local.albumId);
        equal("示例专辑", local.albumName);
        equal("示例歌手", local.artistNames);
        equal(Long.valueOf(2345), Long.valueOf(local.duration));
        equal(Boolean.TRUE, Boolean.valueOf(local.playable));
        equal("[local,device,songs,download-42]", local.identity());
        equal("download-42", OfflineDownload.localId(42L));
        check(!local.identity().equals(original.identity()));

        Entry blank = OfflineDownload.localEntry(7L, null, null);
        equal("", blank.title);
        equal("", blank.subtitle);
        equal("", blank.localPath);
        equal("download-7", blank.id);
        equal("", blank.cover);
        check(!OfflineDownload.localId(42L).equals(OfflineDownload.localId(43L)));
    }

    private static void pendingRules() throws Exception {
        Map<Long, Entry> pending = new LinkedHashMap<>();
        Entry first = source("netease", "direct-scope", "123456", "示例标题");
        Entry second = source("omsp", "service-scope", "item-2", "第二首");
        OfflineDownload.putPending(pending, 9L, first);
        OfflineDownload.putPending(pending, 3L, second);
        first.title = "被修改";
        equal("示例标题", pending.get(9L).title);
        equal(Integer.valueOf(2), Integer.valueOf(pending.size()));

        JSONArray encoded = OfflineDownload.encodePending(pending);
        equal(Integer.valueOf(2), Integer.valueOf(encoded.length()));
        equal(Long.valueOf(3L), Long.valueOf(encoded.getJSONObject(0).getLong("downloadId")));
        equal(Long.valueOf(9L), Long.valueOf(encoded.getJSONObject(1).getLong("downloadId")));
        equal("第二首", encoded.getJSONObject(0).getJSONObject("track").getString("title"));

        Map<Long, Entry> decoded = OfflineDownload.decodePending(encoded.toString());
        equal(Integer.valueOf(2), Integer.valueOf(decoded.size()));
        equal("第二首", decoded.get(3L).title);
        equal("omsp", decoded.get(3L).provider);
        equal("示例标题", decoded.get(9L).title);
        equal("https://example.invalid/cover.jpg?signature=secret", decoded.get(9L).cover);
        equal("示例歌手", decoded.get(9L).subtitle);
        equal(Long.valueOf(2345), Long.valueOf(decoded.get(9L).duration));

        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending(null).size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending("").size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending("not json").size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending("[]").size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending("[null]").size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending(
            "[{\"downloadId\":-1,\"track\":{\"title\":\"x\"}}]").size()));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.decodePending(
            "[{\"downloadId\":1}]").size()));
        Map<Long, Entry> partial = OfflineDownload.decodePending(
            "[{\"downloadId\":5,\"track\":{\"title\":\"x\"}}]");
        equal("x", partial.get(5L).title);

        Entry removed = OfflineDownload.removePending(pending, 3L);
        equal("第二首", removed.title);
        check(!pending.containsKey(3L));
        equal(null, OfflineDownload.removePending(pending, 3L));
        equal(null, OfflineDownload.removePending(null, 3L));

        // Repeating a completion event with the same id maps to the same local identity.
        Map<String, Entry> localTracks = new HashMap<>();
        Entry imported = OfflineDownload.localEntry(9L, "file:///a.mp3", decoded.get(9L));
        localTracks.put(imported.id, imported);
        Entry repeated = OfflineDownload.localEntry(9L, "file:///b.mp3", decoded.get(9L));
        equal(imported.identity(), repeated.identity());
        if (!localTracks.containsKey(repeated.id)) localTracks.put(repeated.id, repeated);
        equal(Integer.valueOf(1), Integer.valueOf(localTracks.size()));
    }

    private static void lyricRules() throws Exception {
        Entry local = OfflineDownload.localEntry(42L, "file:///a.mp3", source("netease", "s", "1", "t"));
        String[] target = OfflineDownload.lyricTarget(local);
        equal(Integer.valueOf(4), Integer.valueOf(target.length));
        equal("local", target[0]);
        equal("device", target[1]);
        equal("songs", target[2]);
        equal("download-42", target[3]);
        for (String empty : OfflineDownload.lyricTarget(null)) equal("", empty);

        JSONObject netease = new JSONObject();
        netease.put("code", 200);
        netease.put("lrc", new JSONObject().put("lyric", "[00:01.000]normal"));
        netease.put("tlyric", new JSONObject().put("lyric", "[00:01.000]translation"));
        netease.put("yrc", new JSONObject().put("lyric", "[1000,500](0,100,0)word"));
        LyricParser.LyricText parsed = OfflineDownload.neteaseLyrics(netease);
        equal("[00:01.000]normal", parsed.normal);
        equal("[00:01.000]translation", parsed.translation);
        equal("[1000,500](0,100,0)word", parsed.wordforword);
        equal("", parsed.transliteration);
        check(OfflineDownload.hasLyrics(parsed));

        JSONObject omsp = new JSONObject();
        omsp.put("normal", "[00:01.000]omsp");
        omsp.put("wordforword", "[1000,500](0,100,0)word");
        omsp.put("translation", "[00:01.000]omsp translation");
        LyricParser.LyricText fields = OfflineDownload.omspLyrics(omsp);
        equal("[00:01.000]omsp", fields.normal);
        equal("[1000,500](0,100,0)word", fields.wordforword);
        equal("[00:01.000]omsp translation", fields.translation);
        check(OfflineDownload.hasLyrics(fields));
        check(!OfflineDownload.hasLyrics(new LyricParser.LyricText()));
        check(!OfflineDownload.hasLyrics(null));
        equal("", OfflineDownload.neteaseLyrics(null).normal);
        equal("", OfflineDownload.omspLyrics(null).normal);
        JSONObject bad = new JSONObject();
        bad.put("lrc", 5);
        bad.put("normal", new JSONArray());
        equal("", OfflineDownload.neteaseLyrics(bad).normal);
        equal("", OfflineDownload.omspLyrics(bad).normal);
        Map<String, Object> written = OfflineDownload.lyricFields(parsed);
        equal(Integer.valueOf(6), Integer.valueOf(written.size()));
        equal("[00:01.000]normal", written.get("normal"));
        equal(Integer.valueOf(0), Integer.valueOf(OfflineDownload.lyricFields(null).size()));

        Path root = Files.createTempDirectory("edgemusic-offline-lyrics-");
        try {
            LyricFiles files = new LyricFiles(root.toFile());
            files.writeWords(target[0], target[1], target[2], target[3], written);
            LyricParser.LyricText read = files.readWords(target[0], target[1], target[2], target[3]);
            equal("[00:01.000]normal", read.normal);
            equal("[00:01.000]translation", read.translation);
            equal("[1000,500](0,100,0)word", read.wordforword);
            equal("", read.transliteration);
            LyricParser.LyricText remote = files.readWords("netease", "s", "songs", "1");
            equal("", remote.normal);
        } finally {
            deleteTree(root);
        }
    }

    private static void coverRules() throws Exception {
        Path root = Files.createTempDirectory("edgemusic-offline-cover-");
        try {
            File filesDir = root.toFile();
            File cover = OfflineDownload.coverFile(filesDir, "download-42");
            equal(new File(new File(filesDir, "offline-covers"), "download-42.jpg").getPath(), cover.getPath());
            String uri = OfflineDownload.fileUri(cover);
            check(uri.startsWith("file:///"));
            check(CoverSource.local(uri));
            File weird = OfflineDownload.coverFile(filesDir, "a/b..c");
            equal("offline-covers", weird.getParentFile().getName());
            check(weird.getName().endsWith(".jpg"));
            check(!weird.getName().contains("/"));
            equal("", OfflineDownload.fileUri(null));
            equal(null, OfflineDownload.coverFile(null, "x"));
        } finally {
            deleteTree(root);
        }
    }

    public static void main(String[] args) throws Exception {
        localEntryRules();
        pendingRules();
        lyricRules();
        coverRules();
        System.out.println("OfflineDownloadTest: " + checks + " checks passed");
    }
}
