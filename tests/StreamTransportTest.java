package zone.yby.edgemusic;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import static zone.yby.edgemusic.StreamRequestTest.*;

/** In-process fake transport only. No real sockets, user data, media requests or Android player. */
public final class StreamTransportTest {
    private static final ArrayDeque<String> replies = new ArrayDeque<>();
    private static final String ENDPOINT = "https://unit.invalid/qq/?x=1";
    private static final String GOOD = "{\"code\":0,\"data\":{\"meta\":{\"url\":\"http://cdn.invalid/mock?a=%2B\",\"freeTrialInfo\":null}}}";
    private static int count;
    private static final class Mock extends HttpURLConnection {
        String reply;
        Mock(URL url) { super(url); }
        public void connect() { throw new AssertionError("network disabled"); }
        public void disconnect() { }
        public boolean usingProxy() { return false; }
        public int getResponseCode() {
            check(!getInstanceFollowRedirects() && !getUseCaches());
            check(getConnectTimeout() > 0 && getReadTimeout() > 0);
            check("GET".equals(getRequestMethod()));
            if (url.getHost().equals("unit.invalid")) {
                check(getRequestProperty("Cookie") == null && "mock".equals(getRequestProperty("Token")));
                check("EdgeMusic-30005000".equals(getRequestProperty("Client")));
                check(url.getQuery().startsWith("x=1&") || url.getQuery().equals("x=1"));
                if (url.getPath().equals("/qq/song/detail")) {
                    String q = "&" + url.getQuery() + "&";
                    check(q.contains("&id=item%261&") && q.contains("&br=192000&") && q.contains("&uid=user%2Ba&"));
                    check(!q.contains("scope2") && !q.contains("mock"));
                } else check(url.getPath().equals("/qq/connect/status") || url.getPath().equals("/qq/search"));
            } else {
                check(url.getHost().equals("music.163.com"));
                check(getRequestProperty("Token") == null && getRequestProperty("Cookie").contains("stub=value"));
                check(url.getQuery().equals("ids=%5B123%5D&level=higher&encodeType=mp3"));
            }
            count++; reply = replies.removeFirst(); return reply.equals("denied") ? 403 : 200;
        }
        public Map<String,List<String>> getHeaderFields() { return Collections.emptyMap(); }
        public InputStream getInputStream() { return new ByteArrayInputStream(reply.getBytes(StandardCharsets.UTF_8)); }
    }
    public static void main(String[] args) throws Exception {
        URL.setURLStreamHandlerFactory(protocol -> new URLStreamHandler() {
            protected HttpURLConnection openConnection(URL url) {
                if (!"https".equals(protocol)) throw new AssertionError("unexpected protocol");
                return new Mock(url);
            }
        });
        replies.add("{\"code\":0,\"data\":{\"songs\":[{\"id\":\"item&1\",\"name\":\"synthetic\"}]}}");
        Entry row = new OmspClient(ENDPOINT,"mock","scope2").search("synthetic", "songs",0).get(0);
        check(row.owner.equals("scope2") && row.id.equals("item&1") && row.provider.equals("omsp"));
        StreamRequest request = omsp(row.owner,"higher",ENDPOINT,"user+a");
        replies.add(GOOD.replace("\"url\":", "\"br\":187650,\"url\":"));
        StreamResolver first = new StreamResolver(request);
        check(first.url.equals("https://cdn.invalid/mock?a=%2B")); check(first.bitrate == 187650);
        replies.add("{\"code\":0,\"data\":{\"id\":\"user+a\"}}");
        replies.add(GOOD.replace(":null",":false").replace("\"url\":", "\"bitrate\":256000,\"br\":128000,\"url\":"));
        StreamResolver refreshed = new StreamResolver(omsp(row.owner,"higher",ENDPOINT,"0"));
        check(refreshed.url.startsWith("https://")); check(refreshed.bitrate == 256000);
        check(count == 4);
        replies.add("denied"); rejects("HTTP_403", () -> new StreamResolver(request));
        replies.add("{\"code\":401}"); rejects("API_401", () -> new StreamResolver(request));
        replies.add("{\"code\":-1}"); rejects("API_NEG_1", () -> new StreamResolver(request));
        replies.add(GOOD.replace(":null",":{}")); rejects("TRIAL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":{\"url\":null}}}"); rejects("NO_URL", () -> new StreamResolver(request));
        StreamRequest direct = new StreamRequest("netease","123","scope1","higher","stub=value","scope1",ENDPOINT,"mock","u","scope2");
        replies.add("{\"code\":200,\"data\":[{\"code\":200,\"br\":128000,\"url\":\"https://cdn.invalid/mock\"}]}");
        StreamResolver second = new StreamResolver(direct);
        check(second.url.equals("https://cdn.invalid/mock")); check(second.bitrate == 128000);
        replies.add("{\"code\":200,\"data\":[{\"code\":403,\"url\":null}]}"); rejects("API_403", () -> new StreamResolver(direct));
        rejects("SOURCE", () -> new StreamResolver(omsp("old", "higher", ENDPOINT, "user+a")));
        check(count == 11 && replies.isEmpty());
        check(first.artwork.isEmpty() && second.artwork.isEmpty());
        String art = "https://image.invalid/art";
        for (String item : new String[]{
            "\"id\":\"item&1\",\"al\":{\"picUrl\":\"http://image.invalid/art\"},\"meta\":{",
            "\"id\":\"item&1\",\"meta\":{\"cover\":\"" + art + "\",",
            "\"meta\":{\"id\":\"item&1\",\"picUrl\":\"" + art + "\","}) {
            replies.add(GOOD.replace("\"meta\":{", item));
            StreamResolver got = new StreamResolver(request);
            check(got.artwork.equals(art) && got.url.equals(first.url));
        }
        for (String item : new String[]{"\"id\":\"other\",\"meta\":{\"id\":\"item&1\",", "\"meta\":{",
                "\"id\":\"item&1\",\"meta\":{\"id\":\"other\","}) {
            replies.add(GOOD.replace("\"meta\":{", item + "\"picUrl\":\"" + art + "\","));
            check(new StreamResolver(request).artwork.isEmpty());
        }
        for (boolean firstMiss : new boolean[]{true,false}) {
            ArtworkRecovery recovery = new ArtworkRecovery("stale", true);
            if (firstMiss) recovery.failed(); else recovery.detail(art);
            check(recovery.take(false).isEmpty());
            if (firstMiss) recovery.detail(art); else recovery.failed();
            check(recovery.take(true).isEmpty());
            check(recovery.take(false).equals(art) && recovery.take(false).isEmpty());
        }
        ArtworkRecovery missing = new ArtworkRecovery("", false);
        check(missing.take(false) == null && missing.take(false).isEmpty());
        check(count == 17 && replies.isEmpty());

        // Detail envelope variants: object meta, matching/first array rows, songs wrapper, nested data, string meta.
        replies.add("{\"code\":0,\"data\":[{\"id\":\"other\",\"meta\":{\"url\":\"https://cdn.invalid/other\",\"freeTrialInfo\":null}},{\"id\":\"item&1\",\"meta\":{\"url\":\"https://cdn.invalid/matched\",\"freeTrialInfo\":null}}]}");
        check(new StreamResolver(request).url.equals("https://cdn.invalid/matched"));
        replies.add("{\"code\":0,\"data\":[{\"id\":\"other\",\"meta\":{\"url\":\"https://cdn.invalid/first\",\"freeTrialInfo\":null}}]}");
        check(new StreamResolver(request).url.equals("https://cdn.invalid/first"));
        replies.add("{\"code\":0,\"data\":{\"songs\":[{\"id\":\"item&1\",\"meta\":{\"url\":\"https://cdn.invalid/songs\",\"freeTrialInfo\":null}}]}}");
        check(new StreamResolver(request).url.equals("https://cdn.invalid/songs"));
        replies.add("{\"code\":0,\"data\":{\"data\":{\"meta\":{\"url\":\"https://cdn.invalid/nested\",\"freeTrialInfo\":null}}}}");
        check(new StreamResolver(request).url.equals("https://cdn.invalid/nested"));
        replies.add("{\"code\":0,\"data\":{\"id\":\"item&1\",\"meta\":\"{\\\"url\\\":\\\"https://cdn.invalid/string\\\",\\\"freeTrialInfo\\\":null}\"}}");
        check(new StreamResolver(request).url.equals("https://cdn.invalid/string"));
        // Invalid JSON and unsupported structures stay explicit failures.
        replies.add("{not json");
        rejects("JSON", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":\"{bad\"}}");
        rejects("JSON", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":\"not json\"}}");
        rejects("JSON", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":\"[]\"}}");
        rejects("DETAIL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"foo\":\"bar\"}}");
        rejects("DETAIL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":[]}");
        rejects("DETAIL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":[1,2]}");
        rejects("DETAIL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":123}}");
        rejects("DETAIL", () -> new StreamResolver(request));
        // Trial and URL boundaries still apply through wrappers and string meta.
        replies.add("{\"code\":0,\"data\":{\"songs\":[{\"id\":\"item&1\",\"meta\":{\"url\":\"https://cdn.invalid/trial\",\"freeTrialInfo\":{\"start\":0}}}]}}");
        rejects("TRIAL", () -> new StreamResolver(request));
        replies.add("{\"code\":0,\"data\":{\"meta\":\"{\\\"url\\\":\\\"content://not-allowed\\\"}\"}}");
        rejects("URL", () -> new StreamResolver(request));
        check(count == 32 && replies.isEmpty());

        // String meta is normalized for artwork too.
        JSONObject parsed = OmspClient.detailRow("{\"songs\":[{\"id\":\"item&1\",\"meta\":\"{\\\"id\\\":\\\"item&1\\\",\\\"picUrl\\\":\\\"https://image.invalid/wrapped\\\"}\"}]}", "item&1");
        check(parsed.optJSONObject("meta") != null
            && OmspClient.detailCover(parsed, "item&1").equals("https://image.invalid/wrapped"));

        // Core MusicModel.changed: any queue item from the previous scope clears the whole transport.
        List<Entry> oldQueue = new ArrayList<>();
        check(!SessionScope.invalidatesQueue("omsp", "old-scope", oldQueue));
        check(!SessionScope.invalidatesQueue("omsp", "", oldQueue));
        oldQueue.add(new Entry("local", "", "songs", "local-1", "local", ""));
        check(!SessionScope.invalidatesQueue("omsp", "old-scope", oldQueue));
        oldQueue.add(new Entry("omsp", "other-scope", "songs", "omsp-1", "other", ""));
        check(!SessionScope.invalidatesQueue("omsp", "old-scope", oldQueue));
        oldQueue.add(new Entry("omsp", "old-scope", "songs", "omsp-2", "old", ""));
        check(SessionScope.invalidatesQueue("omsp", "old-scope", oldQueue));
        check(!SessionScope.invalidatesQueue("netease", "old-scope", oldQueue));
        check(!SessionScope.invalidatesQueue("omsp", "new-scope", oldQueue));
        // Legacy .10 queues used an empty owner; an empty previous scope still matches those entries.
        List<Entry> legacyQueue = new ArrayList<>();
        legacyQueue.add(new Entry("local", "", "songs", "legacy-local", "local", ""));
        check(!SessionScope.invalidatesQueue("omsp", "", legacyQueue));
        legacyQueue.add(new Entry("omsp", "", "songs", "legacy", "legacy", ""));
        check(SessionScope.invalidatesQueue("omsp", "", legacyQueue));
        check(SessionScope.invalidatesQueue("omsp", null, legacyQueue));
        check(!SessionScope.invalidatesQueue("omsp", "old-scope", legacyQueue));
        check(!SessionScope.invalidatesQueue("netease", "", legacyQueue));

        // Remote history/playlists keep only the current account scope; local and other providers survive.
        List<Entry> history = new ArrayList<>();
        history.add(new Entry("local", "device", "songs", "local-2", "local", ""));
        history.add(new Entry("omsp", "old-scope", "songs", "stale", "stale", ""));
        history.add(new Entry("omsp", "new-scope", "songs", "fresh", "fresh", ""));
        history.add(new Entry("netease", "old-direct", "songs", "ncm", "ncm", ""));
        List<Entry> removed = SessionScope.retainForScope(history, "omsp", "new-scope");
        check(removed.size() == 1 && removed.get(0).id.equals("stale") && history.size() == 3);
        check(history.get(0).provider.equals("local") && history.get(1).id.equals("fresh")
            && history.get(2).provider.equals("netease"));
        List<Entry> playlists = new ArrayList<>();
        playlists.add(new Entry("local", "device", "playlists", "hearts", "hearts", ""));
        playlists.add(new Entry("omsp", "old-scope", "playlists", "p1", "p1", ""));
        playlists.add(new Entry("netease", "old-direct", "playlists", "p2", "p2", ""));
        check(SessionScope.retainForScope(playlists, "omsp", null).size() == 1 && playlists.size() == 2);
        check(playlists.get(0).provider.equals("local") && playlists.get(1).provider.equals("netease"));

        // Core QueueStore.restore refuses the whole snapshot when any remote item lost its source scope.
        List<Entry> restorable = new ArrayList<>();
        restorable.add(new Entry("local", "", "songs", "l", "l", ""));
        restorable.add(new Entry("omsp", "scope-a", "songs", "a", "a", ""));
        check(SessionScope.queueRestorable(restorable, "scope-b", true, "scope-a", true));
        check(!SessionScope.queueRestorable(restorable, "scope-b", true, "scope-a", false));
        restorable.add(new Entry("netease", "scope-b", "songs", "b", "b", ""));
        check(SessionScope.queueRestorable(restorable, "scope-b", true, "scope-a", true));
        check(!SessionScope.queueRestorable(restorable, "scope-c", true, "scope-a", true));
        check(!SessionScope.queueRestorable(restorable, "scope-b", false, "scope-a", true));

        System.out.println("StreamTransportTest: " + checks + " checks passed; " + count + " synthetic responses, no sockets");
    }
}
