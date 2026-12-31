package zone.yby.edgemusic;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.CookieManager;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Minimal Android transport for the NetEase web APIs used by EdgeMusic. */
public final class NetEaseClient {
    public static final String BASE = "https://music.163.com";
    private final CookieManager cookies;
    private final String scope;
    private String responseSessionCookie = "";
    public NetEaseClient(String cookie) { this(cookie, ""); }
    public NetEaseClient(String cookie, String scope) {
        this.scope = scope;
        cookies = NetEaseAuth.cookieManager(cookie);
    }

    private String request(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        URI uri = URI.create(address);
        try {
            c.setConnectTimeout(12000);
            c.setReadTimeout(18000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) EdgeMusic/3.5.0");
            c.setRequestProperty("Referer", "https://music.163.com/");
            c.setRequestProperty("Accept", "application/json");
            String context = cookieHeader(address);
            if (!context.isEmpty()) c.setRequestProperty("Cookie", context);
            int code = c.getResponseCode();
            responseSessionCookie = NetEaseAuth.sessionCookie(c.getHeaderFields());
            cookies.put(uri, c.getHeaderFields());
            if (code >= 300 && code < 400) throw new NetEaseAuth.Failure("HTTP_" + code);
            InputStream stream = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (stream == null) throw new NetEaseAuth.Failure("HTTP_" + code);
            StringBuilder out = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) out.append(line);
            }
            if (code >= 400) throw new NetEaseAuth.Failure("HTTP_" + code);
            return out.toString();
        } finally { c.disconnect(); }
    }

    private static String joinCookies(List<String> values) {
        StringBuilder result = new StringBuilder();
        if (values == null) return "";
        for (String value : values) {
            if (value == null || value.isEmpty()) continue;
            if (result.length() > 0) result.append("; ");
            result.append(value);
        }
        return result.toString();
    }

    private String cookieHeader(String address) throws java.io.IOException {
        return joinCookies(cookies.get(URI.create(address), java.util.Collections.emptyMap()).get("Cookie"));
    }

    private static NetEaseAuth.Failure apiFailure(int code) {
        return new NetEaseAuth.Failure(code < 0 ? "API_NEG_" + -(long) code : "API_" + code);
    }

    private String enc(String value) {
        try { return URLEncoder.encode(value, "UTF-8"); } catch (Exception e) { return value; }
    }

    public List<Entry> search(String keyword, String kind, int offset) throws Exception {
        int type = "songs".equals(kind) ? 1 : "albums".equals(kind) ? 10 : "artists".equals(kind) ? 100 : 1000;
        String body = request(BASE + "/api/search/get/web?csrf_token=&s=" + enc(keyword) +
            "&type=" + type + "&offset=" + offset + "&limit=30");
        JSONObject result = new JSONObject(body).optJSONObject("result");
        if (result == null) return new ArrayList<>();
        JSONArray rows = "songs".equals(kind) ? result.optJSONArray("songs") :
            "albums".equals(kind) ? result.optJSONArray("albums") :
            "artists".equals(kind) ? result.optJSONArray("artists") : result.optJSONArray("playlists");
        return parseRows(rows, kind);
    }

    private List<Entry> parseRows(JSONArray rows, String kind) {
        List<Entry> list = new ArrayList<>();
        if (rows == null) return list;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject raw = rows.optJSONObject(i);
            if (raw == null) continue;
            Entry e = new Entry("netease", scope, kind, raw.optString("id", ""), raw.optString("name", ""), "");
            e.cover = CoverSource.mapped(raw, kind);
            e.duration = raw.optLong("dt", raw.optLong("duration", 0));
            JSONObject album = raw.optJSONObject("al");
            if (album == null) album = raw.optJSONObject("album");
            if (album != null) {
                e.albumId = album.optString("id", "");
                e.albumName = album.optString("name", "");
            }
            JSONArray artists = raw.optJSONArray("ar");
            if (artists == null) artists = raw.optJSONArray("artists");
            StringBuilder names = new StringBuilder();
            if (artists != null) {
                for (int j = 0; j < artists.length(); j++) {
                    JSONObject a = artists.optJSONObject(j);
                    if (a == null) continue;
                    if (names.length() > 0) names.append(" / ");
                    names.append(a.optString("name", ""));
                    if (j == 0) e.artistId = a.optString("id", "");
                }
            }
            e.artistNames = names.toString();
            e.subtitle = e.artistNames;
            if ("songs".equals(kind) && !e.albumName.isEmpty()) {
                e.subtitle = e.subtitle.isEmpty() ? e.albumName : e.subtitle + " · " + e.albumName;
            }
            JSONObject privilege = raw.optJSONObject("privilege");
            if (privilege != null) {
                e.playable = privilege.optBoolean("playable", true) &&
                    privilege.optInt("st", 0) >= 0 && privilege.optInt("pl", 1) != 0;
            }
            list.add(e);
        }
        return list;
    }

    public List<Entry> playlists() throws Exception {
        String body = request(BASE + "/api/user/playlist?uid=0&limit=1000");
        return parseRows(new JSONObject(body).optJSONArray("playlist"), "playlists");
    }

    public List<Entry> playlists(long uid) throws Exception {
        String body = request(BASE + "/api/user/playlist?uid=" + uid + "&limit=1000");
        return parseRows(new JSONObject(body).optJSONArray("playlist"), "playlists");
    }

    public List<Entry> playlistTracks(String playlistId) throws Exception {
        String body = request(BASE + "/api/v6/playlist/detail?id=" + enc(playlistId));
        JSONObject playlist = new JSONObject(body).optJSONObject("playlist");
        if (playlist == null) return new ArrayList<>();
        List<Entry> inline = parseRows(playlist.optJSONArray("tracks"), "songs");
        List<String> order = new ArrayList<>();
        JSONArray trackIds = playlist.optJSONArray("trackIds");
        if (trackIds != null) for (int i = 0; i < trackIds.length(); i++) {
            JSONObject ref = trackIds.optJSONObject(i);
            if (ref == null) continue;
            String id = ref.optString("id", "").trim();
            if (!id.isEmpty()) order.add(id);
        }
        Set<String> inlineIds = new HashSet<>();
        for (Entry row : inline) inlineIds.add(row.id);
        Set<String> requested = new HashSet<>();
        List<String> missing = new ArrayList<>();
        for (String id : order) if (!inlineIds.contains(id) && requested.add(id)) missing.add(id);
        for (Entry row : inline) {
            if ((row.cover == null || row.cover.isEmpty()) && requested.add(row.id)) missing.add(row.id);
        }
        List<Entry> details = missing.isEmpty() ? new ArrayList<>() : songDetails(missing);
        return PlaylistRows.merge(inline, order, details);
    }

    public List<Entry> recommendations() throws Exception {
        String body = request(BASE + "/api/recommend/songs?afresh=0");
        JSONObject data = new JSONObject(body).optJSONObject("data");
        return parseRows(data == null ? null : data.optJSONArray("dailySongs"), "songs");
    }

    public String accountUid() throws Exception {
        String body = request(BASE + "/api/nuser/account/get");
        JSONObject result = new JSONObject(body);
        if (result.opt("code") instanceof Number && result.optInt("code") != 200)
            throw apiFailure(result.optInt("code"));
        JSONObject profile = result.optJSONObject("profile");
        if (profile == null) throw new NetEaseAuth.Failure("INVALID_PROFILE");
        QrAttempt.text(profile.opt("nickname"), 256, "INVALID_PROFILE");
        return NetEaseAuth.accountId(profile.opt("userId"));
    }

    public List<Entry> albumTracks(String id) throws Exception {
        String body = request(BASE + "/api/v1/album/" + enc(id));
        return parseRows(new JSONObject(body).optJSONArray("songs"), "songs");
    }

    public List<Entry> artistTracks(String id) throws Exception {
        String body = request(BASE + "/api/v1/artist/" + enc(id));
        return parseRows(new JSONObject(body).optJSONArray("hotSongs"), "songs");
    }

    public List<Entry> newSongs() throws Exception {
        String body = request(BASE + "/api/personalized/newsong?limit=20");
        JSONArray rows = new JSONObject(body).optJSONArray("result");
        List<Entry> out = new ArrayList<>();
        if (rows != null) for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            JSONObject song = row.optJSONObject("song");
            if (song != null) {
                for (Entry entry : parseRows(new JSONArray().put(song), "songs")) {
                    if (entry.cover.isEmpty()) entry.cover = CoverSource.mapped(row, "songs");
                    out.add(entry);
                }
            }
        }
        return out;
    }

    public List<Entry> personalPicks() throws Exception {
        String body = request(BASE + "/api/personalized/playlist?limit=20");
        return parseRows(new JSONObject(body).optJSONArray("result"), "playlists");
    }

    public List<Entry> charts() throws Exception {
        String body = request(BASE + "/api/toplist");
        return parseRows(new JSONObject(body).optJSONArray("list"), "playlists");
    }

    public String artwork(String id) throws Exception {
        if (id == null || !id.matches("[1-9][0-9]{0,18}")) return "";
        for (Entry row : songDetails(java.util.Collections.singletonList(id))) {
            if (id.equals(row.id)) return row.cover;
        }
        return "";
    }

    private int playbackBitrate;
    public int playbackBitrate() { return playbackBitrate; }

    public String playbackUrl(String id, String level) throws Exception {
        playbackBitrate = 0;
        if (!id.matches("[1-9][0-9]{0,18}")) throw new NetEaseAuth.Failure("INVALID_ID");
        String body = request(BASE + "/api/song/enhance/player/url/v1?ids=" + enc("[" + id + "]") + "&level=" +
            enc(level) + "&encodeType=mp3");
        JSONObject response = new JSONObject(body);
        if (response.has("code") && response.optInt("code") != 200) throw apiFailure(response.optInt("code"));
        JSONArray data = response.optJSONArray("data");
        JSONObject row = data == null ? null : data.optJSONObject(0);
        if (row == null) throw new NetEaseAuth.Failure("INVALID_NO_URL");
        if (row.has("code") && row.optInt("code") != 200) throw apiFailure(row.optInt("code"));
        String url = StreamRequest.mediaUrl(row.opt("url"), !row.isNull("freeTrialInfo") && !Boolean.FALSE.equals(row.opt("freeTrialInfo")));
        double br = row.optDouble("br", 0);
        if (br > 0 && br <= Integer.MAX_VALUE && br == Math.floor(br)) playbackBitrate = (int)br;
        return url;
    }

    public JSONObject lyrics(String id) throws Exception {
        // lyricNew response includes all six tracks used by Core's Libraries.words.
        // The public transport remains unverified against an authenticated live endpoint.
        String body = request(BASE + "/api/song/lyric/v1?id=" + enc(id) +
            "&cp=false&lv=0&kv=0&tv=0&rv=0&yv=0&ytv=0&yrv=0");
        return new JSONObject(body);
    }

    public JSONObject like(String id, boolean liked) throws Exception {
        return new JSONObject(request(BASE + "/api/song/like?id=" + enc(id) + "&like=" + (liked ? "true" : "false")));
    }

    public JSONObject qrKey() throws Exception {
        JSONObject result = new JSONObject(request(BASE + "/api/login/qrcode/unikey?type=1"));
        if (result.opt("code") instanceof Number && result.optInt("code") != 200)
            throw apiFailure(result.optInt("code"));
        Object key = result.opt("unikey");
        if (!(key instanceof String)) throw new NetEaseAuth.Failure("INVALID_KEY");
        NetEaseAuth.qrUrl((String) key); // Same validation and URL encoding as the renderer.
        return result;
    }

    public JSONObject qrCheck(String key) throws Exception {
        JSONObject result = new JSONObject(request(BASE + "/api/login/qrcode/client/login?key=" + enc(key) + "&type=1"));
        int status = NetEaseAuth.qrStatus(result.opt("code"));
        // Consume the credential from this poll, not a second request which may lose Set-Cookie.
        if (status == 2) {
            // Authentication still requires a fresh MUSIC_U in this successful poll.
            // Include the issue-time NMTID, without treating an old jar alone as authorization.
            String session = responseSessionCookie.isEmpty() ? ""
                : NetEaseAuth.normalizeCredential(cookieHeader(BASE + "/api/nuser/account/get") + "; " + responseSessionCookie);
            result.put("_sessionCookie", session);
        }
        return result;
    }

    public String qrCookie(String key) throws Exception {
        return qrCheck(key).optString("_sessionCookie", "");
    }

    public JSONObject playlistCreate(String name) throws Exception {
        return new JSONObject(request(BASE + "/api/playlist/create?name=" + enc(name)));
    }

    public JSONObject playlistTracksUpdate(String playlistId, String op, String trackId) throws Exception {
        return new JSONObject(request(BASE + "/api/playlist/tracks?op=" + enc(op) + "&pid=" + enc(playlistId) +
            "&tracks=" + enc(trackId)));
    }

    public JSONObject playlistDelete(String playlistId) throws Exception {
        return new JSONObject(request(BASE + "/api/playlist/delete?id=" + enc(playlistId)));
    }

    public JSONObject playlistRename(String playlistId, String name) throws Exception {
        return new JSONObject(request(BASE + "/api/playlist/update/name?id=" + enc(playlistId) + "&name=" + enc(name)));
    }

    public List<Entry> likedList(String uid) throws Exception {
        String body = request(BASE + "/api/song/like/get?uid=" + enc(uid));
        JSONArray ids = new JSONObject(body).optJSONArray("ids");
        List<Entry> rows = new ArrayList<>();
        if (ids != null) for (int i = 0; i < ids.length(); i++) rows.add(new Entry("netease", uid, "songs", ids.optString(i), "", ""));
        return rows;
    }

    public List<Entry> songDetails(List<String> ids) throws Exception {
        List<Entry> out = new ArrayList<>();
        for (int start = 0; start < ids.size(); start += 200) {
            JSONArray chunk = new JSONArray();
            for (int i = start; i < Math.min(ids.size(), start + 200); i++) chunk.put(ids.get(i));
            String body = request(BASE + "/api/song/detail?ids=" + enc(chunk.toString()));
            out.addAll(parseRows(new JSONObject(body).optJSONArray("songs"), "songs"));
        }
        return out;
    }
}
