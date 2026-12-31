import zone.yby.edgemusic.OfficialLoginPolicy;

/** Synthetic URL-policy cases only; does not open WebView or perform a login. */
public final class OfficialLoginPolicyTest {
    private static int checks;
    private static void expect(boolean wanted, boolean got) {
        checks++;
        if (wanted != got) throw new AssertionError("check " + checks + ": expected " + wanted + ", got " + got);
    }
    private static void equal(String wanted, String got) {
        checks++;
        if (!wanted.equals(got)) throw new AssertionError("check " + checks + ": expected " + wanted + ", got " + got);
    }
    public static void main(String[] args) {
        String[] allowed = {"https://music.163.com/", "https://music.163.com/login?x=1",
            "https://st.music.163.com/", "https://reg.163.com/", "https://dl.reg.163.com/a",
            "https://id.163.com:443/"};
        for (String value : allowed) expect(true, OfficialLoginPolicy.isAllowedTopLevel(value));
        String[] denied = {"http://music.163.com/", "https://evil.music.163.com/", "https://163.com/",
            "https://music.163.com.evil.invalid/", "https://evil.invalid/music.163.com",
            "https://music.163.com:444/", "https://user@music.163.com/", "//music.163.com/",
            "javascript:alert(1)", "data:text/html,fixture", "file:///tmp/test", "intent://music.163.com/",
            "https://music.163.com:unknown/", "https://music.163.com/\n@evil.invalid/", "", null};
        for (String value : denied) expect(false, OfficialLoginPolicy.isAllowedTopLevel(value));
        String[] frameAllowed = {"https://163.com/", "https://a.b.163.com/x", "https://netease.com/",
            "https://login.netease.com/", "https://music.163.com/"};
        for (String value : frameAllowed) expect(true, OfficialLoginPolicy.isAllowedSubframe(value));
        String[] frameDenied = {"http://id.163.com/", "https://163.com.evil.invalid/", "https://evil.invalid/",
            "https://id.163.com:444/", "https://user@163.com/", "javascript:void(0)", null};
        for (String value : frameDenied) expect(false, OfficialLoginPolicy.isAllowedSubframe(value));
        String[] resourcesAllowed = {"https://cdn.invalid/a.js", "https://img.163.com/a.png", "https://music.163.com/"};
        for (String value : resourcesAllowed) expect(true, OfficialLoginPolicy.isAllowedResource(value));
        String[] resourcesDenied = {"http://music.163.com/", "file:///tmp/x", "content://x", "data:text/plain,x",
            "https://u@cdn.invalid/x", "https://cdn.invalid:444/x", "javascript:alert(0)", null};
        for (String value : resourcesDenied) expect(false, OfficialLoginPolicy.isAllowedResource(value));
        equal("music.163.com", OfficialLoginPolicy.safeHost("https://music.163.com/login?secret=fixture"));
        equal("evil.invalid", OfficialLoginPolicy.safeHost("https://evil.invalid/login?secret=fixture"));
        equal("未知站点", OfficialLoginPolicy.safeHost("javascript:secret"));
        equal("未知站点", OfficialLoginPolicy.safeHost("https://u@music.163.com/"));
        System.out.println("OfficialLoginPolicyTest: " + checks + " checks passed");
    }
}
