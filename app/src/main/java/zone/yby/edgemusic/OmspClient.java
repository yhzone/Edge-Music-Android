package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** OMSP protocol adapter matching the endpoint and envelope contract in Core 3.5. */
public final class OmspClient {
    private final String endpoint;
    private final String token;
    private final String scope;

    public OmspClient(String endpoint, String token) {
        this(endpoint, token, "");
    }

    public OmspClient(String endpoint, String token, String scope) {
        this.scope = scope;
        this.endpoint = endpoint == null ? "" : endpoint;
        this.token = token == null ? "" : token;
    }

    public static boolean validEndpoint(String value) {
        return QrAttempt.validEndpoint(value);
    }

    private String request(String path, Map<String, String> fields, String method, String credential) throws Exception {
        if (!validEndpoint(endpoint)) throw new NetEaseAuth.Failure("INVALID_ENDPOINT");
        int q = endpoint.indexOf('?');
        String base = (q < 0 ? endpoint : endpoint.substring(0, q)).replaceAll("/+$", "");
        StringBuilder query = new StringBuilder(q < 0 ? "" : endpoint.substring(q + 1));
        if (fields != null) {
            for (Map.Entry<String, String> f : fields.entrySet()) {
                if (query.length() > 0) query.append('&');
                query.append(URLEncoder.encode(f.getKey(), "UTF-8")).append('=')
                    .append(URLEncoder.encode(f.getValue(), "UTF-8"));
            }
        }
        URL url = new URL(base + path + (query.length() > 0 ? "?" + query : ""));
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(8000);
            c.setReadTimeout(QrAttempt.readTimeout(endpoint, path));
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control", "no-store, no-cache");
            c.setRequestProperty("Client", "EdgeMusic-30005000");
            if (credential != null && !credential.isEmpty())
                c.setRequestProperty("Token", QrAttempt.text(credential, 65536, "INVALID_SESSION"));
            int code = c.getResponseCode();
            if (code != 200) throw new NetEaseAuth.Failure("HTTP_" + code);
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                char[] chunk = new char[4096]; int n;
                while ((n = r.read(chunk)) != -1) {
                    if (path.startsWith("/connect/") && out.length() + n > 1100000) throw new NetEaseAuth.Failure("INVALID_SIZE");
                    out.append(chunk, 0, n);
                }
            }
            JSONObject envelope;
            try {
                envelope = new JSONObject(out.toString());
            } catch (JSONException invalid) {
                throw new NetEaseAuth.Failure("INVALID_JSON");
            }
            Object data = envelope.opt("data"), raw = envelope.opt("code");
            if (!(raw instanceof Number) || ((Number)raw).doubleValue() != 0 || envelope.isNull("data")) {
                if ((raw instanceof Integer || raw instanceof Long) && ((Number)raw).longValue() != 0) {
                    long codeValue = ((Number)raw).longValue();
                    String failure = codeValue < 0
                        ? "API_NEG_" + Long.toString(codeValue).substring(1)
                        : "API_" + codeValue;
                    throw new NetEaseAuth.Failure(failure);
                }
                throw new NetEaseAuth.Failure("INVALID_ENVELOPE");
            }
            if (path.startsWith("/connect/") && !(data instanceof JSONObject)) throw new NetEaseAuth.Failure("INVALID_DATA");
            return data.toString();
        } finally { c.disconnect(); }
    }

    private String request(String path, Map<String, String> fields, String method) throws Exception {
        return request(path, fields, method, token);
    }

    private Map<String, String> fields(String... pairs) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return map;
    }

    public List<Entry> search(String keyword, String kind, int offset) throws Exception {
        String data = request("/search", fields("keywords", keyword, "limit", String.valueOf(30 + offset)), "GET");
        if (data.startsWith("[")) {
            return parseArray(new JSONArray(data), kind);
        }
        JSONObject object = new JSONObject(data);
        JSONArray rows = object.optJSONArray(kind);
        if (rows == null) rows = object.optJSONArray("songs");
        return parseArray(rows, kind);
    }

    public JSONObject status(String credential) throws Exception {
        return new JSONObject(request("/connect/status", null, "GET", credential));
    }

    public JSONObject qrKey() throws Exception {
        return new JSONObject(request("/connect/qr/key", null, "GET", ""));
    }

    public JSONObject qrCreate(String key) throws Exception {
        return new JSONObject(request("/connect/qr/create", fields("key", key), "GET", ""));
    }

    public JSONObject qrCheck(String key) throws Exception {
        return new JSONObject(request("/connect/qr/check", fields("key", key), "GET", ""));
    }

    public List<Entry> playlists(String uid) throws Exception {
        String data = request("/playlist/list", fields("uid", uid, "limit", "1000"), "GET");
        return parseArray(new JSONArray(data), "playlists");
    }

    public List<Entry> playlistTracks(String id) throws Exception {
        JSONObject d = new JSONObject(request("/playlist/detail", fields("id", id, "limit", "5000"), "GET"));
        JSONArray songs = d.optJSONArray("songs");
        if (songs == null) {
            JSONObject playlist = d.optJSONObject("playlist");
            if (playlist != null) songs = playlist.optJSONArray("songs");
        }
        return parseArray(songs, "songs");
    }

    public List<Entry> feed(String mode) throws Exception {
        if ("daily".equals(mode)) {
            JSONObject d = new JSONObject(request("/playlist/detail", fields("id", "daily_songs"), "GET"));
            JSONArray rows = d.optJSONArray("songs");
            return parseArray(rows, "songs");
        }
        String path = "mix".equals(mode) ? "/song/recommend" :
            "charts".equals(mode) ? "/playlist/toplist" : "/playlist/recommend";
        String data = request(path, fields("limit", "20"), "GET");
        if (data.startsWith("[")) return parseArray(new JSONArray(data), "mix".equals(mode) ? "songs" : "playlists");
        JSONObject object = new JSONObject(data);
        return parseArray(object.optJSONArray("songs"), "songs");
    }

    public List<Entry> albumTracks(String id) throws Exception {
        JSONObject d = new JSONObject(request("/album/detail", fields("id", id, "limit", "5000"), "GET"));
        return parseArray(d.optJSONArray("songs"), "songs");
    }

    public List<Entry> artistTracks(String id) throws Exception {
        JSONObject d = new JSONObject(request("/artist/detail", fields("id", id, "limit", "5000"), "GET"));
        JSONArray rows = d.optJSONArray("songs");
        if (rows == null) rows = d.optJSONArray("hotSongs");
        return parseArray(rows, "songs");
    }

    JSONObject detailRow(String id, String uid, String br) throws Exception {
        String data = request("/song/detail", fields("id", id, "uid", uid, "br", br), "GET");
        return detailRow(data, id);
    }

    /**
     * Accept the detail shapes observed behind OMSP: a row with meta, an array whose row matches
     * the requested id (or its first object), a {songs:[...]} wrapper, nested {data:...}, and meta
     * encoded as a JSON string. Invalid JSON and unsupported structures stay distinct failures.
     */
    static JSONObject detailRow(String data, String id) throws NetEaseAuth.Failure {
        Object current = parseJson(data);
        for (int depth = 0; depth < 8; depth++) {
            if (current instanceof JSONArray) {
                JSONObject row = selectDetail((JSONArray) current, id);
                if (row == null) throw new NetEaseAuth.Failure("INVALID_DETAIL");
                return normalizeDetail(row);
            }
            if (!(current instanceof JSONObject)) throw new NetEaseAuth.Failure("INVALID_DETAIL");
            JSONObject object = (JSONObject) current;
            if (object.has("meta")) return normalizeDetail(object);
            if (object.has("url") || object.has("freeTrialInfo")) return object;
            JSONArray songs = object.optJSONArray("songs");
            if (songs != null) {
                current = songs;
                continue;
            }
            if (object.has("data")) {
                Object nested = object.opt("data");
                if (nested instanceof JSONObject || nested instanceof JSONArray) {
                    current = nested;
                    continue;
                }
            }
            if (detailRowLike(object)) return object;
            throw new NetEaseAuth.Failure("INVALID_DETAIL");
        }
        throw new NetEaseAuth.Failure("INVALID_DETAIL");
    }

    private static JSONObject selectDetail(JSONArray rows, String id) {
        JSONObject first = null;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            if (first == null) first = row;
            if (id != null && !id.isEmpty() && id.equals(detailId(row))) return row;
        }
        return first;
    }

    private static String detailId(JSONObject row) {
        String outer = row.optString("id", "").trim();
        if (!outer.isEmpty()) return outer;
        Object meta = row.opt("meta");
        if (meta instanceof JSONObject) return ((JSONObject) meta).optString("id", "").trim();
        if (meta instanceof String) {
            try {
                Object parsed = parseJson((String) meta);
                if (parsed instanceof JSONObject) return ((JSONObject) parsed).optString("id", "").trim();
            } catch (NetEaseAuth.Failure ignored) { }
        }
        return "";
    }

    private static boolean detailRowLike(JSONObject object) {
        if (object.has("meta") || object.has("url") || object.has("freeTrialInfo")) return true;
        for (String key : new String[]{"id", "cover", "coverImgUrl", "avatar", "picUrl", "img1v1Url",
                "al", "album", "lyric", "br", "bitrate", "name", "title"}) {
            if (object.has(key)) return true;
        }
        return false;
    }

    private static JSONObject normalizeDetail(JSONObject row) throws NetEaseAuth.Failure {
        Object raw = row.opt("meta");
        if (raw == null || raw == JSONObject.NULL || raw instanceof JSONObject) return row;
        if (raw instanceof String) {
            Object parsed = parseJson((String) raw);
            if (!(parsed instanceof JSONObject)) throw new NetEaseAuth.Failure("INVALID_DETAIL");
            try {
                row.put("meta", parsed);
            } catch (JSONException impossible) {
                throw new NetEaseAuth.Failure("INVALID_DETAIL");
            }
            return row;
        }
        throw new NetEaseAuth.Failure("INVALID_DETAIL");
    }

    /** Strict JSON value parse: reject malformed text and the lenient bare-word strings JSONTokener accepts. */
    private static Object parseJson(String text) throws NetEaseAuth.Failure {
        if (text == null) throw new NetEaseAuth.Failure("INVALID_JSON");
        String trimmed = text.trim();
        if (trimmed.isEmpty()) throw new NetEaseAuth.Failure("INVALID_JSON");
        try {
            JSONTokener tokener = new JSONTokener(trimmed);
            Object value = tokener.nextValue();
            if (tokener.more()) throw new NetEaseAuth.Failure("INVALID_JSON");
            if (value instanceof String && !trimmed.startsWith("\"")) throw new NetEaseAuth.Failure("INVALID_JSON");
            return value;
        } catch (JSONException invalid) {
            throw new NetEaseAuth.Failure("INVALID_JSON");
        }
    }

    static String detailCover(JSONObject row, String id) {
        JSONObject meta = row.optJSONObject("meta");
        String outer = row.isNull("id") ? "" : row.optString("id", "").trim();
        String inner = meta == null || meta.isNull("id") ? "" : meta.optString("id", "").trim();
        if (id.isEmpty() || (!outer.isEmpty() && !outer.equals(id))) return "";
        String cover = outer.equals(id) ? CoverSource.mapped(row, "songs") : "";
        if (!cover.isEmpty()) return cover;
        if (inner.isEmpty() ? !outer.equals(id) : !inner.equals(id)) return "";
        return CoverSource.mapped(meta, "songs");
    }

    /** Artwork-only lookup: no bitrate or stream metadata is needed. */
    public String artwork(String id, String uid) throws Exception {
        String data = request("/song/detail", fields("id", id, "uid", uid), "GET");
        return detailCover(detailRow(data, id), id);
    }

    public void favorite(String id, boolean liked) throws Exception {
        String data = request("/song/like", fields("id", id, "like", String.valueOf(liked)), "PUT");
        JSONObject object = new JSONObject(data);
        if (!id.equals(object.optString("id")) || object.optBoolean("like") != liked) {
            throw new IllegalStateException("OMSP favorite confirmation");
        }
    }

    private List<Entry> parseArray(JSONArray rows, String kind) {
        List<Entry> out = new ArrayList<>();
        if (rows == null) return out;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject raw = rows.optJSONObject(i);
            if (raw == null) continue;
            String id = raw.optString("id", "").trim();
            String title = raw.optString("name", raw.optString("title", "")).trim();
            if (id.isEmpty() || title.isEmpty()) continue;
            Entry e = new Entry("omsp", scope, kind, id, title, "");
            e.cover = CoverSource.mapped(raw, kind);
            e.duration = raw.optLong("duration", raw.optLong("dt", 0));
            JSONArray artists = raw.optJSONArray("artists");
            if (artists == null) artists = raw.optJSONArray("ar");
            if (artists != null && artists.length() > 0) {
                StringBuilder names = new StringBuilder();
                for (int j = 0; j < artists.length(); j++) {
                    JSONObject a = artists.optJSONObject(j);
                    if (a == null) continue;
                    if (names.length() > 0) names.append(" / ");
                    names.append(a.optString("name", "").trim());
                    if (j == 0) e.artistId = a.optString("id", "");
                }
                e.artistNames = names.toString();
            }
            JSONObject album = raw.optJSONObject("album");
            if (album == null) album = raw.optJSONObject("al");
            if (album != null) {
                e.albumId = album.optString("id", "");
                e.albumName = album.optString("name", "");
            }
            e.subtitle = e.artistNames;
            if ("songs".equals(kind) && !e.albumName.isEmpty()) {
                e.subtitle = e.subtitle.isEmpty() ? e.albumName : e.subtitle + " · " + e.albumName;
            }
            out.add(e);
        }
        return out;
    }

}
