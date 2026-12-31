import zone.yby.edgemusic.NetEaseAuth;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Only invented credentials/response values. No requests, accounts, or protected musical material. */
public final class NetEaseAuthTest {
    private static int checks;
    private interface Checked { void run() throws Exception; }
    private static void equal(Object expected, Object actual) {
        checks++; if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static void fails(String code, Checked call) throws Exception {
        checks++;
        try { call.run(); throw new AssertionError("Expected failure: " + code); }
        catch (NetEaseAuth.Failure failure) { equal(code, failure.code); equal(code, failure.getMessage()); }
    }
    private static String headers(String... lines) {
        return NetEaseAuth.sessionCookie(Collections.singletonMap("Set-Cookie", Arrays.asList(lines)));
    }
    private static String outgoing(CookieManager manager, String url) throws IOException {
        Map<String, List<String>> fields = manager.get(URI.create(url), Collections.<String, List<String>>emptyMap());
        StringBuilder result = new StringBuilder();
        for (List<String> values : fields.values()) for (String value : values) result.append(value).append(';');
        return result.toString();
    }
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("condition failed"); }
    public static void main(String[] args) throws Exception {
        equal("", NetEaseAuth.sessionCookie(null)); equal("", NetEaseAuth.normalizeCredential(null));
        equal("", headers("NMTID=fixture-device; Path=/"));
        equal("MUSIC_U=fixture-session", headers("MUSIC_U=fixture-session; Path=/; HttpOnly; Secure; SameSite=Lax"));
        equal("MUSIC_U=fixture-session; __csrf=fixture-csrf; NMTID=fixture-device", headers(
            "__csrf=fixture-csrf; Path=/", "MUSIC_U=fixture-session; Path=/", "NMTID=fixture-device"));
        Map<String, List<String>> mixed = new LinkedHashMap<>();
        mixed.put(null, Arrays.asList("MUSIC_U=ignored")); mixed.put("SET-cookie", Arrays.asList("MUSIC_U=fixture-session"));
        mixed.put("unrelated", Arrays.asList("MUSIC_U=ignored")); mixed.put("Set-Cookie", null);
        equal("MUSIC_U=fixture-session", NetEaseAuth.sessionCookie(mixed));
        equal("", headers("music_u=wrong-case"));
        equal("MUSIC_U=fixture-new", headers("MUSIC_U=fixture-old", "MUSIC_U=fixture-new"));
        equal("", headers("MUSIC_U=fixture-old", "MUSIC_U=; Max-Age=0"));
        equal("", headers("MUSIC_U=fixture-old", "MUSIC_U=discarded; Max-Age=-20"));
        equal("", headers("MUSIC_U=fixture-old", "MUSIC_U=discarded; Max-Age=000"));
        equal("MUSIC_U=fixture-new", headers("MUSIC_U=; Max-Age=0", "MUSIC_U=fixture-new; Max-Age=9223372036854775807000"));
        equal("MUSIC_U=fixture-old", headers("MUSIC_U=fixture-old", "MUSIC_U=discarded; Max-Age=bad"));
        equal("MUSIC_U=fixture-session", headers("NMTID=n; Path=/, MUSIC_U=fixture-session; Path=/", "NMTID=; Max-Age=0"));
        equal("MUSIC_U=fixture-session; __csrf=fixture-csrf", headers(
            "MUSIC_U=fixture-session; Expires=Wed, 09 Jun 2038 10:18:14 GMT; Path=/, __csrf=fixture-csrf; Path=/"));
        equal("MUSIC_U=fixture=a==", headers("MUSIC_U=fixture=a==; Path=/"));
        equal("MUSIC_U=fixture-session", headers("MUSIC_U=\"fixture-session\""));
        equal("", headers("MUSIC_U=fixture-old", "MUSIC_U=\"\""));
        equal("", headers("unrelated=ignored; MUSIC_U=attribute-is-not-a-cookie"));
        equal("MUSIC_U=fixture-session; __csrf=fixture-csrf", NetEaseAuth.normalizeCredential(
            " MUSIC_U=fixture-session; Path=/; __csrf=fixture-csrf; HttpOnly; ignored=skip "));
        equal("MUSIC_U=fixture-new", NetEaseAuth.normalizeCredential("MUSIC_U=fixture-old; MUSIC_U=fixture-new"));
        equal("MUSIC_U=fixture-session", NetEaseAuth.normalizeCredential("Cookie: MUSIC_U=fixture-session"));
        equal("MUSIC_U=fixture-session", NetEaseAuth.normalizeCredential(" set-cookie: MUSIC_U=fixture-session; Path=/; Secure "));
        equal("", NetEaseAuth.normalizeCredential("Cookie: MUSIC_U=fixture-session\r\nInjected: fixture"));
        equal("MUSIC_U=fixture-session; __csrf=fixture-csrf", NetEaseAuth.normalizeCredential(
            "Set-Cookie: MUSIC_U=fixture-session; Expires=Wed, 09 Jun 2038 10:18:14 GMT, __csrf=fixture-csrf; Path=/"));
        equal("", NetEaseAuth.normalizeCredential("MUSIC_U=fixture-old; MUSIC_U=; Max-Age=0"));
        equal("", NetEaseAuth.normalizeCredential("MUSIC_U=fixture; __csrf=bad value"));
        equal("MUSIC_U=fixture-good", headers("MUSIC_U=fixture-good", "MUSIC_U=bad value"));
        for (char invalid : new char[]{'\r', '\n', '\t', '\0', 31, 127}) {
            equal("", NetEaseAuth.normalizeCredential("MUSIC_U=fixture" + invalid + "x"));
            equal("MUSIC_U=fixture-good", headers("MUSIC_U=fixture-good", "MUSIC_U=fixture" + invalid + "x"));
        }
        for (String invalid : new String[]{"bad value", "bad\\value", "bad,value", "\"unclosed", "nonascii甲", "\"bad value\""}) {
            equal("", headers("MUSIC_U=" + invalid)); equal("", NetEaseAuth.normalizeCredential("MUSIC_U=" + invalid));
        }
        equal("https://music.163.com/login?codekey=abc%26test", NetEaseAuth.qrUrl("abc&test"));
        equal("https://music.163.com/login?codekey=a%20b%2Bc%2F%3D%3F%23", NetEaseAuth.qrUrl("a b+c/=?#"));
        equal("https://music.163.com/login?codekey=AZaz09-._~", NetEaseAuth.qrUrl("AZaz09-._~"));
        equal("https://music.163.com/login?codekey=%E7%94%B2%F0%9F%98%80", NetEaseAuth.qrUrl("甲😀"));
        for (String invalid : new String[]{null, "", " ", "\t", "fixture\r\nsecret"}) fails("INVALID_KEY", () -> NetEaseAuth.qrUrl(invalid));
        fails("INVALID_KEY", () -> NetEaseAuth.qrUrl("\uD800"));
        fails("INVALID_KEY", () -> NetEaseAuth.qrUrl("\uDC00"));
        for (Object invalid : new Object[]{null, "3", 0, -1, 1.5, Double.NaN, Double.POSITIVE_INFINITY, 9007199254740992d, Long.MAX_VALUE})
            fails("INVALID_ACCOUNT", () -> NetEaseAuth.accountId(invalid));
        equal("1", NetEaseAuth.accountId(1)); equal("3", NetEaseAuth.accountId(3d));
        equal("9007199254740991", NetEaseAuth.accountId(9007199254740991L));
        fails("INVALID_ACCOUNT", () -> NetEaseAuth.accountId(new java.math.BigDecimal("9007199254740990.1")));
        equal("3", NetEaseAuth.accountId(new java.math.BigDecimal("3.0")));
        for (int code = 800; code <= 803; code++) equal(Integer.valueOf(code - 801), Integer.valueOf(NetEaseAuth.qrStatus(code)));
        for (Object invalid : new Object[]{null, "803", true, 802.5, Double.NaN, Double.NEGATIVE_INFINITY})
            fails("INVALID_STATUS", () -> NetEaseAuth.qrStatus(invalid));
        fails("API_200", () -> NetEaseAuth.qrStatus(200)); fails("API_301", () -> NetEaseAuth.qrStatus(301));
        fails("API_NEG_1", () -> NetEaseAuth.qrStatus(-1)); fails("API_804", () -> NetEaseAuth.qrStatus(804));
        fails("API_NEG_9223372036854775808", () -> NetEaseAuth.qrStatus(Long.MIN_VALUE));
        fails("INVALID_STATUS", () -> NetEaseAuth.qrStatus(new java.math.BigDecimal("802.00000000000000001")));
        fails("INVALID_STATUS", () -> NetEaseAuth.qrStatus(new java.math.BigInteger("9223372036854775808")));
        equal("TIMEOUT", NetEaseAuth.safeCode(new SocketTimeoutException("must-not-leak-fixture")));
        equal("NETWORK", NetEaseAuth.safeCode(new IOException("must-not-leak-fixture")));
        equal("INVALID_RESPONSE", NetEaseAuth.safeCode(new RuntimeException("must-not-leak-fixture")));
        equal("INVALID_RESPONSE", NetEaseAuth.safeCode(null));
        for (String allowed : new String[]{"HTTP_403", "API_301", "API_NEG_1", "MISSING_SESSION", "INVALID_KEY", "NETWORK", "TIMEOUT"})
            equal(allowed, NetEaseAuth.safeCode(new NetEaseAuth.Failure(allowed)));
        for (String unsafe : new String[]{null, "", "HTTP_999", "API_secret", "MUSIC_U=fixture", "INVALID_bad", "INVALID_X\nsecret"}) {
            NetEaseAuth.Failure failure = new NetEaseAuth.Failure(unsafe);
            equal("INVALID_RESPONSE", failure.code); equal("INVALID_RESPONSE", failure.getMessage());
        }
        CookieManager manager = NetEaseAuth.cookieManager("MUSIC_A=fixture-anon; MUSIC_U=fixture-old; MUSIC_U=fixture-new");
        String official = outgoing(manager, "https://music.163.com/api/login/qrcode/client/login");
        check(official.contains("MUSIC_A=fixture-anon")); check(official.contains("MUSIC_U=fixture-new"));
        check(!official.contains("fixture-old"));
        equal("", outgoing(manager, "https://foreign.invalid/")); equal("", outgoing(manager, "http://music.163.com/"));
        equal("", outgoing(manager, "https://child.music.163.com/"));
        equal("", outgoing(manager, "https://music.163.com:444/"));
        for (HttpCookie cookie : manager.getCookieStore().getCookies()) {
            equal(Integer.valueOf(0), Integer.valueOf(cookie.getVersion())); equal("/", cookie.getPath()); check(cookie.getSecure());
        }
        equal(Integer.valueOf(0), Integer.valueOf(NetEaseAuth.cookieManager("MUSIC_U=fixture\r\nOther=fixture").getCookieStore().getCookies().size()));
        equal(Integer.valueOf(0), Integer.valueOf(NetEaseAuth.cookieManager("MUSIC_A=fixture; bad name=fixture").getCookieStore().getCookies().size()));
        CookieManager issued = NetEaseAuth.cookieManager("");
        URI issueUri = URI.create("https://music.163.com/api/login/qrcode/unikey");
        issued.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("NMTID=fixture-issued; Path=/; Secure; HttpOnly")));
        check(outgoing(issued, "https://music.163.com/api/login/qrcode/client/login").contains("NMTID=fixture-issued"));
        equal("", outgoing(issued, "https://foreign.invalid/")); equal("", outgoing(issued, "http://music.163.com/"));
        equal("", outgoing(issued, "https://child.music.163.com/"));
        issued.put(URI.create("https://foreign.invalid/"), Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-foreign; Domain=music.163.com; Path=/; Secure")));
        check(!outgoing(issued, "https://music.163.com/").contains("fixture-foreign"));
        manager.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-authorized; Path=/; Secure; HttpOnly")));
        String authorized = outgoing(manager, "https://music.163.com/api/nuser/account/get");
        check(authorized.contains("MUSIC_U=fixture-authorized")); check(!authorized.contains("fixture-new"));
        check(authorized.indexOf("MUSIC_U=") == authorized.lastIndexOf("MUSIC_U="));
        manager.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-domain; Domain=.music.163.com; Path=/; Secure; HttpOnly")));
        String domainUpdated = outgoing(manager, "https://music.163.com/api/nuser/account/get");
        check(domainUpdated.contains("MUSIC_U=fixture-domain")); check(!domainUpdated.contains("fixture-authorized"));
        check(domainUpdated.indexOf("MUSIC_U=") == domainUpdated.lastIndexOf("MUSIC_U="));
        manager.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-host; Path=/; Secure; HttpOnly")));
        String hostUpdated = outgoing(manager, "https://music.163.com/api/nuser/account/get");
        check(hostUpdated.contains("MUSIC_U=fixture-host")); check(!hostUpdated.contains("fixture-domain"));
        check(hostUpdated.indexOf("MUSIC_U=") == hostUpdated.lastIndexOf("MUSIC_U="));
        manager.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=; Domain=.music.163.com; Path=/; Max-Age=0; Secure")));
        check(!outgoing(manager, "https://music.163.com/api/nuser/account/get").contains("MUSIC_U="));
        manager.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-evil; Domain=foreign.invalid; Path=/; Secure")));
        check(!outgoing(manager, "https://music.163.com/").contains("fixture-evil"));
        CookieManager fresh = NetEaseAuth.cookieManager("");
        check(!outgoing(fresh, "https://music.163.com/").contains("MUSIC_U="));
        fresh.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("NMTID=fixture-anon; Domain=.music.163.com; Path=/; Secure")));
        check(outgoing(fresh, "https://music.163.com/api/login/qrcode/client/login").contains("NMTID=fixture-anon"));
        fresh.put(issueUri, Collections.singletonMap("Set-Cookie", Arrays.asList("MUSIC_U=fixture-fresh; Domain=.music.163.com; Path=/; Secure")));
        String freshAuthorized = outgoing(fresh, "https://music.163.com/api/nuser/account/get");
        check(freshAuthorized.contains("MUSIC_U=fixture-fresh"));
        check(freshAuthorized.indexOf("MUSIC_U=") == freshAuthorized.lastIndexOf("MUSIC_U="));
        CookieManager other = NetEaseAuth.cookieManager("");
        equal(Integer.valueOf(0), Integer.valueOf(other.getCookieStore().getCookies().size()));
        System.out.println("NetEaseAuthTest: " + checks + " checks passed");
    }
}
