package zone.yby.edgemusic;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

public final class StreamRequestTest {
    static int checks;
    static void check(boolean value) { if (!value) throw new AssertionError("stream check " + (checks + 1)); checks++; }
    interface Call { void run() throws Exception; }
    static void rejects(String code, Call action) throws Exception {
        try { action.run(); throw new AssertionError("expected " + code); }
        catch (NetEaseAuth.Failure e) { check(code.equals(StreamRequest.reason(e))); }
    }
    static StreamRequest omsp(String owner, String level, String endpoint, String uid) {
        return new StreamRequest("omsp", "item&1", owner, level, "direct", "scope1", endpoint, "mock", uid, "scope2");
    }
    public static void main(String[] args) throws Exception {
        check(StreamRequest.RESOLVE_MS == 30000 && StreamRequest.PREPARE_MS == 20000);
        PlaybackDeadline timer = new PlaybackDeadline();
        int[] expired = {0};
        Runnable url = timer.arm(() -> expired[0]++);
        check(timer.pending() && timer.clear() == url);
        Runnable prepare = timer.arm(() -> expired[0]++);
        url.run(); check(timer.pending() && expired[0] == 0);
        check(timer.clear() == prepare && !timer.pending());
        prepare.run(); check(expired[0] == 0);
        Runnable old = timer.arm(() -> expired[0]++);
        Runnable latest = timer.arm(() -> expired[0]++);
        old.run(); check(timer.pending() && expired[0] == 0);
        latest.run(); latest.run(); check(!timer.pending() && expired[0] == 1);
        for (String route : new String[]{QrAttempt.BALANCED, QrAttempt.RAIN, QrAttempt.QQ, QrAttempt.WECHAT, "https://example.invalid/path?x=1"}) {
            for (String[] pair : new String[][]{{"standard","128000"},{"higher","192000"},{"exhigh","320000"},{"lossless","999000"},{"hires","999000"}}) {
                StreamRequest s = omsp("scope2", pair[0], route, "user+a");
                check(s.bitrate().equals(pair[1])); check(s.endpoint.equals(route) && s.credential.equals("mock"));
                check(s.serviceUid(() -> { throw new AssertionError(); }).equals("user+a"));
            }
            for (String uid : new String[]{"", "0", "  "}) {
                StreamRequest legacy = new StreamRequest("omsp", "id", "", "standard", "", "", route, "test", uid, "");
                check(legacy.serviceUid(() -> 234L).equals("234"));
                rejects("ACCOUNT", () -> legacy.serviceUid(() -> "0"));
                rejects("ACCOUNT", () -> legacy.serviceUid(() -> null));
            }
            check(!StreamRequest.connected(route, ""));
            rejects("SOURCE", () -> omsp("old", "exhigh", route, "user").validate());
            rejects("SOURCE", () -> omsp("", "exhigh", route, "user").validate());
        }
        rejects("ENDPOINT", () -> omsp("scope2", "exhigh", "", "u").validate());
        rejects("SOURCE", () -> new StreamRequest("other", "1", "", "", "", "", "", "", "", "").validate());
        rejects("MISSING_SESSION", () -> new StreamRequest("netease", "1", "", "", "", "", "", "t", "u", "").validate());
        rejects("ID", () -> new StreamRequest("netease", "2&x=1", "", "", "cookie", "", "", "t", "u", "").validate());
        StreamRequest direct = new StreamRequest("netease", "123", "scope", "higher", "direct", "scope", "https://example.invalid", "mock", "u", "");
        direct.validate(); check(direct.endpoint.isEmpty() && direct.uid.isEmpty() && direct.credential.equals("direct"));
        String safe = "https://cdn.example.invalid/file?sig=%2Fa%2BB&other=+&dup=1&dup=2";
        check(StreamRequest.mediaUrl(safe,false).equals(safe));
        check(StreamRequest.mediaUrl(safe.replace("https:","http:"),false).equals(safe));
        rejects("TRIAL", () -> StreamRequest.mediaUrl(safe,true));
        for (Object raw : new Object[]{null,"null", "", "   ",false, 123}) rejects("NO_URL", () -> StreamRequest.mediaUrl(raw,false));
        for (String raw : new String[]{"content://abc/1","file:///x", "https://", "http://test.invalid:81/x", "https://acct@test.invalid/a", "https://host.invalid/a b", "https://test.invalid/a\nb", "//example.invalid", "https://host.invalid:65536/x"})
            rejects("URL", () -> StreamRequest.mediaUrl(raw,false));
        check(StreamRequest.reason(new IOException("sensitive")).equals("NETWORK"));
        check(StreamRequest.reason(new SocketTimeoutException("sensitive")).equals("TIMEOUT"));
        check(StreamRequest.reason(new UnknownHostException("sensitive")).equals("DNS"));
        check(StreamRequest.reason(new InterruptedException("sensitive")).equals("CANCELLED"));
        check(StreamRequest.reason(new NetEaseAuth.Failure("INVALID_JSON")).equals("JSON"));
        check(StreamRequest.reason(new NetEaseAuth.Failure("INVALID_DETAIL")).equals("DETAIL"));
        check(StreamRequest.reason(new Exception("sensitive")).equals("RESPONSE"));
        System.out.println("StreamRequestTest: " + checks + " checks passed");
    }
}
