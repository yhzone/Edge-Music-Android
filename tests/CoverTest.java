package zone.yby.edgemusic;

import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Synthetic fixtures only. The URL handler denies every unplanned protocol and origin. */
public final class CoverTest {
    private static int checks;
    private static final String CDN = "https://p2.music.126.net/a%2Bb.jpg";
    private static final String THIRD = "https://image.invalid/a?extra=%2B&param=8y8";
    private static void check(boolean value) { if (!value) throw new AssertionError("cover check " + (checks + 1)); checks++; }
    private static void eq(Object expected, Object actual) { check(expected.equals(actual)); }

    private static void mapping() throws Exception {
        String[] keys = {"cover", "coverImgUrl", "avatar", "picUrl", "img1v1Url"};
        JSONObject row = new JSONObject();
        row.put("album", new JSONObject().put("picUrl", THIRD));
        row.put("al", new JSONObject().put("cover", "file:///bad"));
        eq(THIRD, CoverSource.mapped(row, "songs"));
        row.put("al", new JSONObject().put("cover", CDN).put("picUrl", THIRD));
        eq(CDN, CoverSource.mapped(row, "songs"));
        for (int i = keys.length - 1; i >= 0; i--) {
            row.put(keys[i], " http://image.invalid/" + i + " ");
            eq("https://image.invalid/" + i, CoverSource.mapped(row, "songs"));
        }
        row.put("cover", JSONObject.NULL).put("coverImgUrl", "").put("avatar", 5);
        eq("https://image.invalid/3", CoverSource.mapped(row, "songs"));
        row.put("cover", "cover://4");
        eq("cover://4", CoverSource.mapped(row, "playlists"));
        eq("https://image.invalid/3", CoverSource.mapped(row, "songs"));
        eq("", CoverSource.address("cover://4", 160));
        for (String unsafe : new String[]{"file:///music/pic", "content://local/item", "android.resource://app/image", "/tmp/path"}) {
            Entry old = new Entry(); old.cover = unsafe;
            eq("", CoverSource.entry(old));
            eq("", CoverSource.mapped(new JSONObject().put("picUrl", unsafe), "songs"));
            old.provider = "local"; old.cover = ""; old.localPath = unsafe;
            eq(unsafe, CoverSource.entry(old)); eq(unsafe, CoverSource.address(unsafe, 480));
        }
        for (String bad : new String[]{null, "", "//example.invalid/foo", "data:,x", "http://aaa.invalid:80/test", "ftp://a.invalid",
                "https://", "https://user@a.invalid/a", "https://a.invalid:65536/", "https://example.invalid/a\nx", "https://example.invalid\\x"})
            eq("", CoverSource.address(bad, 160));
        eq(CDN + "?param=64y64", CoverSource.address(CDN, 5));
        eq(CDN + "?param=1600y1600", CoverSource.address(CDN, 2048));
        eq(CDN + "?v=%2B&param=480y480&x=1#target", CoverSource.address(CDN + "?v=%2B&PARAM=16y16&x=1#target", 480));
        eq(CDN + "&param=path?v=1&param=480y480", CoverSource.address(CDN + "&param=path?v=1", 480));
        eq(CDN, CoverSource.address(CDN, 0));
        eq(THIRD, CoverSource.address(THIRD, 800));
        for (String protectedKey : new String[]{"sign", "SIGNATURE", "token", "Expires", "auth_key", "x-amz-signature"}) {
            String signed = CDN + "?param=16y16&" + protectedKey + "=x%2F%2B&v=1&v=2#keep";
            eq(signed, CoverSource.address(signed, 800));
        }
        for (String host : new String[]{"music.126.net.invalid", "othermusic.126.net", "music.126.net:8443"}) {
            String plain = "https://" + host + "/p"; eq(plain, CoverSource.address(plain, 480));
        }
        eq(0, CoverSource.sample(0, 500, 160)); eq(0, CoverSource.sample(Integer.MAX_VALUE, Integer.MAX_VALUE, 160));
        eq(0, CoverSource.sample(6001, 4000, 480)); eq(1, CoverSource.sample(1400, 1400, 1200));
        eq(2, CoverSource.sample(1920, 1920, 800)); eq(8, CoverSource.sample(1920, 1920, 160));
        check(CoverSource.sample(6000, 4000, 1600) >= 2);
        check(CoverSource.sample(24000000, 1, 480) >= 2048);
    }

    private static final class Loader implements CoverRequests.Loader<Integer> {
        int reads, decodes;
        final List<String> urls = new ArrayList<>();
        int miss, invalid, exhausted;
        boolean fail;
        public byte[] read(String address) throws IOException {
            reads++;
            urls.add(address);
            if (fail) throw new IOException("synthetic");
            if (miss > 0) { miss--; return null; }
            return new byte[1];
        }
        public Integer decode(byte[] bytes, int side) {
            decodes++;
            if (side == exhausted) throw new OutOfMemoryError("synthetic");
            if (side == invalid) return null;
            return side;
        }
        public int bytes(Integer value) { return value; }
    }

    private static void requests() {
        Loader mock = new Loader();
        ArrayDeque<Runnable> small = new ArrayDeque<>(), large = new ArrayDeque<>(), main = new ArrayDeque<>();
        CoverRequests<Integer> requests = new CoverRequests<>(mock, 1000, small::add, large::add, main::add);
        List<Integer> results = new ArrayList<>();
        requests.request(THIRD, 160, results::add); requests.request(THIRD, 160, results::add);
        requests.request(THIRD, 800, results::add);
        check(small.size() == 1 && large.size() == 1); large.remove().run(); small.remove().run();
        check(results.isEmpty() && mock.reads == 1 && mock.decodes == 2);
        while (!main.isEmpty()) main.remove().run();
        eq(Arrays.asList(160, 160, 800), results);
        requests.request(THIRD, 800, results::add); check(results.size() == 3 && large.isEmpty()); main.remove().run();
        requests.request(CDN, 480, results::add); large.remove().run(); main.remove().run();
        requests.request(THIRD, 160, results::add); check(small.size() == 1); // evicted
        mock.fail = true; small.remove().run(); main.remove().run(); check(results.get(5) == null);
        mock.fail = false; requests.request(THIRD, 160, results::add); small.remove().run(); main.remove().run();
        eq(160, results.get(6)); requests.request("cover://1", 160, results::add); main.remove().run(); check(results.get(7) == null);
        CoverRequests.Bindings<Object> bindings = new CoverRequests.Bindings<>();
        Object row = new Object(); WeakReference<Object> first = bindings.bind(row);
        WeakReference<Object> second = bindings.bind(row); check(first.get() == null && second.get() == row);
        WeakReference<Object> third = bindings.bind(row); check(first.get() == null && second.get() == null && third.get() == row);
    }

    private static void fallback() {
        Loader mock = new Loader();
        ArrayDeque<Runnable> small = new ArrayDeque<>(), large = new ArrayDeque<>(), main = new ArrayDeque<>();
        CoverRequests<Integer> requests = new CoverRequests<>(mock, 4096, small::add, large::add, main::add);
        List<Integer> results = new ArrayList<>();
        String url = CDN + "?k=%2B&param=64y64&key=1#cover";
        String player = CDN + "?k=%2B&param=800y800&key=1#cover";
        String session = player.replace("800y800", "480y480");
        String thumb = player.replace("800y800", "160y160");

        // 800 cannot decode; 480 is already in flight and fails. Promote the queued
        // thumbnail without duplicating its transfer or dropping late player requests.
        mock.invalid = 800;
        requests.request(url, 160, results::add);
        requests.request(url, 480, results::add);
        requests.request(url, 800, results::add);
        check(small.size() == 1 && large.size() == 2);
        large.removeLast().run(); check(large.size() == 1 && main.isEmpty());
        mock.miss = 1;
        large.remove().run(); check(large.size() == 1 && main.isEmpty());
        requests.request(url, 800, results::add);
        large.remove().run(); small.remove().run();
        check(results.isEmpty() && large.isEmpty() && small.isEmpty());
        while (!main.isEmpty()) main.remove().run();
        eq(Arrays.asList(player, session, thumb), mock.urls);
        eq(Arrays.asList(160, 160, 160, 160), results);

        // An inexact, density-adjusted thumbnail remains a valid fallback. No fresh
        // 480 request, no fake 800 cache entry, and a later full-size request can win.
        results.clear(); mock.urls.clear();
        requests.request(url, 213, results::add); small.remove().run(); main.remove().run();
        requests.request(url, 800, results::add); large.remove().run(); main.remove().run();
        eq(Arrays.asList(213, 213), results); check(large.isEmpty());
        mock.invalid = 0;
        requests.request(url, 800, results::add); large.remove().run(); main.remove().run();
        eq(Arrays.asList(213, 213, 800), results);
        requests.request(url, 800, results::add); check(results.size() == 3); main.remove().run();
        eq(Arrays.asList(player.replace("800y800", "213y213"), player, player), mock.urls);

        // Different query values must not cross-hit. A totally failed chain is bounded.
        results.clear(); mock.urls.clear(); mock.miss = 3;
        requests.request(url.replace("key=1", "key=2"), 800, results::add);
        for (int i = 0; i < 3; i++) large.remove().run();
        check(large.isEmpty() && small.isEmpty() && results.isEmpty());
        main.remove().run(); check(main.isEmpty() && results.size() == 1 && results.get(0) == null);
        eq(3, mock.urls.size());
        mock.miss = 1;
        requests.request(url.replace("key=1", "key=2"), 800, results::add);
        large.remove().run(); large.remove().run(); main.remove().run();
        eq(480, results.get(1)); check(large.isEmpty());

        // No synthesized URL for signed, third-party, explicit-port or local sources.
        for (String exact : new String[]{CDN + "?param=8y8&token=foo", THIRD, "https://music.126.net:8443/a", "content://local/art"}) {
            results.clear(); mock.urls.clear(); mock.miss = 1;
            requests.request(exact, 800, results::add); large.remove().run(); main.remove().run();
            eq(Arrays.asList(exact), mock.urls); check(results.get(0) == null && large.isEmpty() && small.isEmpty());
            requests.request(exact, 192, results::add); small.remove().run(); main.remove().run();
            mock.fail = true;
            requests.request(exact, 800, results::add); large.remove().run(); main.remove().run();
            eq(192, results.get(2)); mock.fail = false;
        }
        for (boolean noMemory : new boolean[]{false, true}) {
            results.clear(); mock.urls.clear(); mock.fail = !noMemory; mock.exhausted = 800;
            requests.request(CDN, 800, results::add); large.remove().run(); main.remove().run();
            check(mock.urls.size() == 1 && results.get(0) == null && large.isEmpty() && small.isEmpty());
        }
    }

    private static int hits;
    private static final ArrayDeque<String> replies = new ArrayDeque<>();
    private static final class Mock extends HttpURLConnection {
        String body;
        Mock(URL url) { super(url); }
        public void connect() { throw new AssertionError("network disabled"); }
        public void disconnect() { }
        public boolean usingProxy() { return false; }
        public int getResponseCode() {
            hits++;
            check(!getInstanceFollowRedirects() && !getUseCaches());
            String host = url.getHost();
            if (host.equals("music.163.com") || host.equals("service.invalid")) {
                if (host.equals("service.invalid")) {
                    eq("/song/detail", url.getPath()); check(!url.getQuery().contains("br=") && url.getQuery().contains("uid=user"));
                }
                body = replies.remove(); return 200;
            }
            check(host.equals("image.invalid") || host.equals("cdn.invalid"));
            eq(5000, getConnectTimeout()); eq(7000, getReadTimeout());
            for (String key : new String[]{"Cookie", "Token", "Referer", "Authorization", "Client"}) check(getRequestProperty(key) == null);
            body = replies.remove(); return body.startsWith("redirect:") ? 302 : 200;
        }
        public String getHeaderField(String key) { return key.equals("Location") ? body.substring(9) : null; }
        public String getContentType() { return body.equals("text") ? "text/html" : "image/jpeg"; }
        public int getContentLength() { return body.equals("large") ? CoverTransport.MAX_REMOTE + 1 : -1; }
        public InputStream getInputStream() { return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)); }
    }

    private static void transport() throws Exception {
        URL.setURLStreamHandlerFactory(protocol -> new URLStreamHandler() {
            protected HttpURLConnection openConnection(URL u) {
                if (!protocol.equals("https")) throw new AssertionError("cleartext or unexpected protocol");
                return new Mock(u);
            }
        });
        replies.add("redirect:https://cdn.invalid/art"); replies.add("synthetic");
        eq("synthetic", new String(CoverTransport.fetch(THIRD), StandardCharsets.UTF_8));
        for (String response : new String[]{"redirect:http://image.invalid/clear", "redirect:https://user@image.invalid/", "large", "text"}) {
            replies.add(response); check(CoverTransport.fetch(THIRD) == null);
        }
        check(hits == 6 && replies.isEmpty());
        CookieHandler previous = CookieHandler.getDefault();
        try {
            CookieHandler.setDefault(new CookieManager()); check(CoverTransport.fetch(THIRD) == null && hits == 6);
        } finally { CookieHandler.setDefault(previous); }
        check(CoverTransport.read(new ByteArrayInputStream(new byte[10]), 10).length == 10);
        try { CoverTransport.read(new ByteArrayInputStream(new byte[11]), 10); throw new AssertionError("unbounded"); }
        catch (IOException expected) { checks++; }
        OmspClient service = new OmspClient("https://service.invalid", "mock");
        replies.add("{\"code\":0,\"data\":{\"id\":\"song\",\"cover\":\"http://image.invalid/art\"}}");
        eq("https://image.invalid/art", service.artwork("song", "user"));
        replies.add("{\"code\":0,\"data\":{\"id\":\"other\",\"cover\":\"https://image.invalid/art\"}}");
        eq("", service.artwork("song", "user"));
        NetEaseClient direct = new NetEaseClient("stub=value");
        replies.add("{\"songs\":[{\"id\":12,\"al\":{\"picUrl\":\"http://image.invalid/art\"}}]}");
        eq("https://image.invalid/art", direct.artwork("12"));
        eq(0, direct.playbackBitrate());
        replies.add("{\"code\":200,\"data\":[{\"url\":\"https://image.invalid/fixture\",\"br\":320000}]}");
        direct.playbackUrl("12", "exhigh"); eq(320000, direct.playbackBitrate());
        replies.add("{\"code\":403}");
        try { direct.playbackUrl("12", "exhigh"); throw new AssertionError("unexpected success"); }
        catch (NetEaseAuth.Failure expected) { eq(0, direct.playbackBitrate()); }
        check(hits == 11 && replies.isEmpty());
    }

    public static void main(String[] args) throws Exception {
        mapping(); requests(); fallback(); transport();
        System.out.println("CoverTest: " + checks + " checks passed; synthetic transport, no sockets");
    }
}
