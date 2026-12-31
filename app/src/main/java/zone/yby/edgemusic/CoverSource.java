package zone.yby.edgemusic;

import org.json.JSONObject;
import java.net.URI;
import java.util.regex.Pattern;

/** Mapping.mapItems, Catalog.cover and the HTTPS boundary used by SessionArtwork. */
final class CoverSource {
    private static final String[] FIELDS = {"cover", "coverImgUrl", "avatar", "picUrl", "img1v1Url"};
    private static final Pattern SIGNED = Pattern.compile("[?&](?:signature|sign|token|auth_key|expires|sig|x-amz-signature|x-goog-signature)=", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARAM = Pattern.compile("([?&])param=[^&]*", Pattern.CASE_INSENSITIVE);

    private CoverSource() { }

    static String mapped(JSONObject row, String kind) {
        if (row == null) return "";
        for (String field : FIELDS) {
            Object value = row.opt(field);
            if (!(value instanceof String)) continue;
            String text = ((String)value).trim();
            if ("playlists".equals(kind) && text.matches("cover://[0-9]+")) return text;
            String url = remote(text);
            if (!url.isEmpty()) return url;
        }
        String nested = albumCover(row.optJSONObject("al"));
        return nested.isEmpty() ? albumCover(row.optJSONObject("album")) : nested;
    }

    private static String albumCover(JSONObject album) {
        if (album == null) return "";
        String first = remote(album.optString("cover", "").trim());
        return !first.isEmpty() ? first : remote(album.optString("picUrl", "").trim());
    }

    static String entry(Entry entry) {
        if (entry == null) return "";
        String text = entry.cover == null ? "" : entry.cover;
        // Revalidate old queue/history records before letting the content resolver see them.
        if (!"local".equals(entry.provider)) return remote(text);
        if (text.isEmpty() && entry.localPath != null) text = entry.localPath;
        return local(text) ? text : remote(text);
    }

    static boolean local(String text) {
        return text != null && (text.startsWith("content://") || text.startsWith("file:///")
                || text.startsWith("android.resource://") || (text.startsWith("/") && !text.startsWith("//")));
    }

    static String remote(String text) {
        if (text == null || text.isEmpty() || text.length() > 16384 || text.indexOf('\\') >= 0) return "";
        try {
            URI uri = URI.create(text);
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getPort() == 0 || uri.getPort() > 65535) return "";
            if ("https".equalsIgnoreCase(uri.getScheme())) return "https" + text.substring(5);
            if ("http".equalsIgnoreCase(uri.getScheme()) && uri.getPort() == -1) return "https" + text.substring(4);
        } catch (IllegalArgumentException ignored) { }
        return "";
    }

    static int side(int pixels) { return Math.max(64, Math.min(1600, pixels)); }

    static String address(String url, int pixels) {
        if (local(url)) return url;
        String https = remote(url);
        if (https.isEmpty() || pixels <= 0) return https;
        URI uri = URI.create(https);
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        if (uri.getPort() != -1 || !(host.equals("music.126.net") || host.endsWith(".music.126.net"))
                || uri.getRawPath().isEmpty()) return https;
        int hash = https.indexOf('#');
        String base = hash == -1 ? https : https.substring(0, hash);
        String tail = hash == -1 ? "" : https.substring(hash);
        if (SIGNED.matcher(base).find()) return https;
        String param = "param=" + side(pixels) + "y" + side(pixels);
        // An ampersand in the path is not a query delimiter. Only mutate the query.
        int query = base.indexOf('?');
        if (query < 0) return base + "?" + param + tail;
        java.util.regex.Matcher match = PARAM.matcher(base.substring(query));
        return (match.find() ? base.substring(0, query) + match.replaceFirst("$1" + param) : base + "&" + param) + tail;
    }

    // Sample only when the shorter side still fills the crop. Also cap pathological panoramas.
    static int sample(int width, int height, int pixels) {
        if (width <= 0 || height <= 0 || (long)width * height > 24000000L) return 0;
        int sample = 1, target = side(pixels);
        while (Math.min(width, height) / (2 * sample) >= target
                || (long)width * height > 5000000L * sample * sample
                || Math.max(width, height) / sample > 8192) sample *= 2;
        return sample;
    }
}
