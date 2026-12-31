package zone.yby.edgemusic;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Navigation boundary for the explicitly user-operated NetEase official sign-in WebView. */
public final class OfficialLoginPolicy {
    private static final Set<String> TOP_LEVEL = new HashSet<>(Arrays.asList(
        "music.163.com", "st.music.163.com", "reg.163.com", "dl.reg.163.com", "id.163.com"));

    private OfficialLoginPolicy() { }

    public static boolean isAllowedTopLevel(String address) {
        URI uri = parse(address);
        return uri != null && officialOrigin(uri) && TOP_LEVEL.contains(uri.getHost().toLowerCase(Locale.ROOT));
    }

    /** Conservative frame/navigation allowlist; this is not an unrestricted web browser. */
    public static boolean isAllowedSubframe(String address) {
        URI uri = parse(address);
        if (uri == null || !officialOrigin(uri)) return false;
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return host.equals("163.com") || host.endsWith(".163.com")
            || host.equals("netease.com") || host.endsWith(".netease.com");
    }

    /** Network resources must use authenticated TLS and cannot embed URL user information. */
    public static boolean isAllowedResource(String address) {
        URI uri = parse(address);
        return uri != null && "https".equalsIgnoreCase(uri.getScheme())
            && uri.getRawUserInfo() == null && validPort(uri);
    }

    public static String safeHost(String address) {
        URI uri = parse(address);
        if (uri == null || uri.getHost() == null) return "未知站点";
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return host.length() <= 253 && host.matches("[a-z0-9.-]+") ? host : "未知站点";
    }

    private static boolean officialOrigin(URI uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
            && uri.getRawUserInfo() == null && validPort(uri);
    }

    private static boolean validPort(URI uri) { return uri.getPort() == -1 || uri.getPort() == 443; }

    private static URI parse(String address) {
        if (address == null || address.length() > 8192) return null;
        try {
            URI uri = new URI(address);
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getRawUserInfo() != null) return null;
            return uri;
        } catch (URISyntaxException failure) { return null; }
    }
}
