package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure rules for turning a completed DownloadManager task into a local offline song. */
public final class OfflineDownload {
    public static final String LOCAL_PROVIDER = "local";
    public static final String LOCAL_OWNER = "device";
    public static final String LOCAL_KIND = "songs";
    public static final String PENDING_KEY = "offlinePending";
    public static final String COVER_DIRECTORY = "offline-covers";

    private OfflineDownload() { }

    /** A stable local id makes repeated completion events and reconciliation idempotent. */
    public static String localId(long downloadId) { return "download-" + downloadId; }

    public static Entry localEntry(long downloadId, String localPath, Entry source) {
        String title = source == null || source.title == null ? "" : source.title;
        String subtitle = source == null || source.subtitle == null ? "" : source.subtitle;
        Entry local = new Entry(LOCAL_PROVIDER, LOCAL_OWNER, LOCAL_KIND, localId(downloadId), title, subtitle);
        if (source != null) {
            local.artistId = source.artistId == null ? "" : source.artistId;
            local.albumId = source.albumId == null ? "" : source.albumId;
            local.albumName = source.albumName == null ? "" : source.albumName;
            local.artistNames = source.artistNames == null ? "" : source.artistNames;
            local.duration = source.duration;
        }
        local.playable = true;
        local.localPath = localPath == null ? "" : localPath;
        // A remote cover URL must never leak into a local row; a private file is set later.
        local.cover = "";
        return local;
    }

    /** LyricFiles reads and writes the tuple of the local entry, never the remote source. */
    public static String[] lyricTarget(Entry local) {
        if (local == null) return new String[]{"", "", "", ""};
        return new String[]{local.provider, local.owner, local.kind, local.id};
    }

    public static void putPending(Map<Long, Entry> pending, long downloadId, Entry source) {
        if (pending == null || source == null || downloadId < 0) return;
        pending.put(downloadId, Entry.fromJson(source.toJson()));
    }

    public static Entry removePending(Map<Long, Entry> pending, long downloadId) {
        return pending == null ? null : pending.remove(downloadId);
    }

    public static JSONArray encodePending(Map<Long, Entry> pending) {
        JSONArray array = new JSONArray();
        if (pending == null || pending.isEmpty()) return array;
        List<Long> ids = new ArrayList<>();
        for (Map.Entry<Long, Entry> item : pending.entrySet()) {
            if (item.getKey() != null && item.getValue() != null) ids.add(item.getKey());
        }
        Collections.sort(ids);
        for (Long id : ids) {
            Entry source = pending.get(id);
            try {
                JSONObject row = new JSONObject();
                row.put("downloadId", id.longValue());
                row.put("track", source.toJson());
                array.put(row);
            } catch (Exception ignored) { }
        }
        return array;
    }

    public static Map<Long, Entry> decodePending(String json) {
        Map<Long, Entry> pending = new LinkedHashMap<>();
        if (json == null || json.isEmpty()) return pending;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                if (row == null) continue;
                long id = row.optLong("downloadId", -1);
                JSONObject track = row.optJSONObject("track");
                if (id < 0 || track == null) continue;
                pending.put(id, Entry.fromJson(track));
            }
        } catch (Exception ignored) { }
        return pending;
    }

    public static File coverFile(File filesDir, String localId) {
        if (filesDir == null) return null;
        return new File(new File(filesDir, COVER_DIRECTORY), safeName(localId) + ".jpg");
    }

    public static String fileUri(File file) {
        if (file == null) return "";
        String path = file.getAbsolutePath();
        return path.startsWith("/") ? "file://" + path : "file:///" + path;
    }

    private static String safeName(String value) {
        if (value == null || value.isEmpty()) return "cover";
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.') result.append(c);
            else result.append('_');
        }
        return result.toString();
    }

    /** Keep only strings, matching the six-field boundary used by the rest of the app. */
    public static Map<String, Object> lyricMap(JSONObject object) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (object == null) return values;
        java.util.Iterator<String> keys = object.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = object.opt(key);
            if (value instanceof String) values.put(key, value);
            else if (value instanceof JSONObject) {
                Map<String, Object> nested = new LinkedHashMap<>();
                Object text = ((JSONObject) value).opt("lyric");
                if (text instanceof String) nested.put("lyric", text);
                values.put(key, nested);
            }
        }
        return values;
    }

    public static LyricParser.LyricText neteaseLyrics(JSONObject response) {
        return LyricSources.netease(lyricMap(response));
    }

    public static LyricParser.LyricText omspLyrics(JSONObject lyric) {
        return LyricSources.fields(lyricMap(lyric));
    }

    public static boolean hasLyrics(LyricParser.LyricText text) {
        return text != null && (!text.normal.isEmpty() || !text.wordforword.isEmpty()
            || !text.wordTranslation.isEmpty() || !text.wordTransliteration.isEmpty()
            || !text.translation.isEmpty() || !text.transliteration.isEmpty());
    }

    public static Map<String, Object> lyricFields(LyricParser.LyricText text) {
        Map<String, Object> fields = new LinkedHashMap<>();
        if (text == null) return fields;
        fields.put("normal", text.normal == null ? "" : text.normal);
        fields.put("wordforword", text.wordforword == null ? "" : text.wordforword);
        fields.put("wordTranslation", text.wordTranslation == null ? "" : text.wordTranslation);
        fields.put("wordTransliteration", text.wordTransliteration == null ? "" : text.wordTransliteration);
        fields.put("translation", text.translation == null ? "" : text.translation);
        fields.put("transliteration", text.transliteration == null ? "" : text.transliteration);
        return fields;
    }
}
