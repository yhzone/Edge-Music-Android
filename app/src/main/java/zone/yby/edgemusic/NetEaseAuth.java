package zone.yby.edgemusic;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure authentication boundary helpers. Never include credentials or response bodies in failures. */
public final class NetEaseAuth {
    private static final double MAX_SAFE_INTEGER = 9007199254740991d;
    private NetEaseAuth() { }

    public static final class Failure extends Exception {
        private static final long serialVersionUID = 1L;
        public final String code;
        public Failure(String code) {
            super(allowedCode(code) ? code : "INVALID_RESPONSE");
            this.code = allowedCode(code) ? code : "INVALID_RESPONSE";
        }
    }

    public static String sessionCookie(Map<String, List<String>> headers) {
        LinkedHashMap<String, String> jar = new LinkedHashMap<>();
        if (headers == null) return "";
        for (Map.Entry<String, List<String>> header : headers.entrySet()) {
            if (header.getKey() == null || !"set-cookie".equalsIgnoreCase(header.getKey()) || header.getValue() == null) continue;
            for (String line : header.getValue()) consume(line, jar, false);
        }
        return serialize(jar);
    }

    /** Accept a raw Cookie value or Set-Cookie-like text; reject control characters as a whole. */
    public static String normalizeCredential(String text) {
        LinkedHashMap<String, String> jar = new LinkedHashMap<>();
        if (text == null || !safeHeader(text)) return "";
        text = text.trim();
        if (text.regionMatches(true, 0, "Cookie:", 0, 7)) text = text.substring(7).trim();
        else if (text.regionMatches(true, 0, "Set-Cookie:", 0, 11)) text = text.substring(11).trim();
        if (!consume(text, jar, true)) return "";
        return serialize(jar);
    }

    private static boolean consume(String line, LinkedHashMap<String, String> jar, boolean rawCookie) {
        if (line == null || !safeHeader(line)) return false;
        LinkedHashMap<String, String> staged = new LinkedHashMap<>(jar);
        for (String field : fields(line)) {
            String[] segments = field.split(";", -1);
            String pendingName = null, pendingValue = null;
            boolean deleted = false;
            for (int i = 0; i < segments.length; i++) {
                String segment = segments[i].trim();
                int equals = segment.indexOf('=');
                if (equals < 0) continue;
                String name = segment.substring(0, equals).trim();
                String value = segment.substring(equals + 1).trim();
                if ((i == 0 || rawCookie) && sessionName(name)) {
                    if (!validValue(value)) return false;
                    if (pendingName != null) update(staged, pendingName, pendingValue, deleted);
                    pendingName = name;
                    pendingValue = value.startsWith("\"") ? value.substring(1, value.length() - 1) : value;
                    deleted = pendingValue.isEmpty();
                } else if (pendingName != null && "max-age".equalsIgnoreCase(name)) {
                    if (!value.matches("-?[0-9]+")) return false;
                    // Compare by sign/zero, without risking overflow on an untrusted decimal.
                    if (value.charAt(0) == '-' || value.matches("0+")) deleted = true;
                }
            }
            if (pendingName != null) update(staged, pendingName, pendingValue, deleted);
        }
        jar.clear(); jar.putAll(staged); return true;
    }

    /** A comma starts a new cookie only when followed by a token and '=', not Expires' date. */
    private static List<String> fields(String text) {
        List<String> result = new ArrayList<>();
        int start = 0; boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '"') quoted = !quoted;
            if (ch != ',' || quoted) continue;
            int next = i + 1;
            while (next < text.length() && text.charAt(next) == ' ') next++;
            int name = next;
            while (next < text.length() && token(text.charAt(next))) next++;
            if (next > name && next < text.length() && text.charAt(next) == '=') {
                result.add(text.substring(start, i)); start = i + 1;
            }
        }
        result.add(text.substring(start)); return result;
    }

    private static boolean token(char ch) {
        return ch >= '0' && ch <= '9' || ch >= 'A' && ch <= 'Z' || ch >= 'a' && ch <= 'z'
            || "!#$%&'*+-.^_`|~".indexOf(ch) >= 0;
    }
    private static boolean safeHeader(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < 32 || ch == 127) return false;
        }
        return true;
    }
    private static boolean validValue(String value) {
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) value = value.substring(1, value.length() - 1);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (!(ch == 0x21 || ch >= 0x23 && ch <= 0x2b || ch >= 0x2d && ch <= 0x3a
                    || ch >= 0x3c && ch <= 0x5b || ch >= 0x5d && ch <= 0x7e)) return false;
        }
        return true;
    }
    private static boolean sessionName(String name) { return "MUSIC_U".equals(name) || "__csrf".equals(name) || "NMTID".equals(name); }
    private static void update(Map<String, String> jar, String name, String value, boolean deleted) {
        if (deleted) jar.remove(name); else jar.put(name, value);
    }
    private static String serialize(Map<String, String> jar) {
        if (!jar.containsKey("MUSIC_U")) return "";
        StringBuilder result = new StringBuilder();
        for (String name : new String[]{"MUSIC_U", "__csrf", "NMTID"}) {
            if (!jar.containsKey(name)) continue;
            if (result.length() > 0) result.append("; ");
            result.append(name).append('=').append(jar.get(name));
        }
        return result.toString();
    }

    /** Per-attempt HTTP context, never the process-wide CookieHandler or a session whitelist. */
    public static CookieManager cookieManager(String initial) {
        // HttpCookie has no hostOnly flag, and some Java implementations send a host-domain
        // cookie to subdomains. Auth endpoints here are one origin: gate it explicitly rather
        // than weakening that boundary or installing a global CookieHandler.
        CookieManager manager = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER) {
            @Override public Map<String, List<String>> get(URI uri, Map<String, List<String>> requestHeaders) throws IOException {
                return officialOrigin(uri) ? super.get(uri, requestHeaders) : java.util.Collections.<String, List<String>>emptyMap();
            }
            @Override public void put(URI uri, Map<String, List<String>> responseHeaders) throws IOException {
                if (officialOrigin(uri)) super.put(uri, officialCookies(uri, responseHeaders));
            }
        };
        if (initial == null || !safeHeader(initial)) return manager;
        initial = initial.trim();
        if (initial.regionMatches(true, 0, "Cookie:", 0, 7)) initial = initial.substring(7).trim();
        LinkedHashMap<String, HttpCookie> staged = new LinkedHashMap<>();
        for (String segment : initial.split(";", -1)) {
            segment = segment.trim();
            if (segment.isEmpty()) continue;
            int equals = segment.indexOf('=');
            if (equals <= 0) return manager;
            String name = segment.substring(0, equals).trim();
            String value = segment.substring(equals + 1).trim();
            for (int i = 0; i < name.length(); i++) if (!token(name.charAt(i))) return manager;
            if (name.isEmpty() || !validValue(value)) return manager;
            if (value.startsWith("\"")) value = value.substring(1, value.length() - 1);
            try {
                HttpCookie cookie = new HttpCookie(name, value);
                cookie.setVersion(0); cookie.setPath("/"); cookie.setSecure(true);
                cookie.setDomain("music.163.com");
                staged.put(name, cookie);
            } catch (IllegalArgumentException failure) { return manager; }
        }
        URI official = URI.create("https://music.163.com/");
        for (HttpCookie cookie : staged.values()) manager.getCookieStore().add(official, cookie);
        return manager;
    }

    private static boolean officialOrigin(URI uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) && "music.163.com".equalsIgnoreCase(uri.getHost())
            && (uri.getPort() == -1 || uri.getPort() == 443) && uri.getRawUserInfo() == null;
    }

    /** Narrow an accepted server domain to this sole origin, preserving all other attributes. */
    private static Map<String, List<String>> officialCookies(URI uri, Map<String, List<String>> headers) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        if (headers == null) return result;
        for (Map.Entry<String, List<String>> header : headers.entrySet()) {
            String name = header.getKey();
            if (name == null || !("set-cookie".equalsIgnoreCase(name) || "set-cookie2".equalsIgnoreCase(name)) || header.getValue() == null) continue;
            List<String> accepted = new ArrayList<>();
            for (String line : header.getValue()) {
                if (line == null || !safeHeader(line)) continue;
                for (String field : fields(line)) {
                    try {
                        List<HttpCookie> parsed = HttpCookie.parse(field);
                        if (parsed.size() != 1) continue;
                        HttpCookie cookie = parsed.get(0);
                        if (cookie.getDomain() != null && !CookiePolicy.ACCEPT_ORIGINAL_SERVER.shouldAccept(uri, cookie)) continue;
                        // Without narrowing, .music.163.com and music.163.com become two entries
                        // in CookieStore, so an authorized response can leave the old seed active.
                        accepted.add(field.replaceAll("(?i);\\s*domain\\s*=\\s*[^;]*", "") + "; Domain=music.163.com");
                    } catch (IllegalArgumentException failure) { /* Ignore an invalid header, not the entire attempt. */ }
                }
            }
            if (!accepted.isEmpty()) result.put(name, accepted);
        }
        return result;
    }

    public static String qrUrl(String key) throws Failure {
        if (key == null || key.isEmpty() || !safeHeader(key) || key.trim().isEmpty()) throw new Failure("INVALID_KEY");
        for (int i = 0; i < key.length(); i++) {
            char ch = key.charAt(i);
            if (Character.isHighSurrogate(ch)) {
                if (++i >= key.length() || !Character.isLowSurrogate(key.charAt(i))) throw new Failure("INVALID_KEY");
            } else if (Character.isLowSurrogate(ch)) throw new Failure("INVALID_KEY");
        }
        StringBuilder encoded = new StringBuilder();
        for (byte b : key.getBytes(StandardCharsets.UTF_8)) {
            int ch = b & 255;
            if (ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z' || ch >= '0' && ch <= '9'
                    || ch == '-' || ch == '.' || ch == '_' || ch == '~') encoded.append((char) ch);
            else encoded.append('%').append("0123456789ABCDEF".charAt(ch >>> 4)).append("0123456789ABCDEF".charAt(ch & 15));
        }
        return "https://music.163.com/login?codekey=" + encoded;
    }

    public static String accountId(Object userId) throws Failure {
        if (!(userId instanceof Number)) throw new Failure("INVALID_ACCOUNT");
        BigInteger value = integer((Number) userId, "INVALID_ACCOUNT");
        if (value.signum() <= 0 || value.compareTo(BigInteger.valueOf((long) MAX_SAFE_INTEGER)) > 0) throw new Failure("INVALID_ACCOUNT");
        return value.toString();
    }

    public static int qrStatus(Object code) throws Failure {
        if (!(code instanceof Number)) throw new Failure("INVALID_STATUS");
        BigInteger value = integer((Number) code, "INVALID_STATUS");
        if (value.bitLength() > 63) throw new Failure("INVALID_STATUS");
        long status = value.longValue();
        if (status >= 800 && status <= 803) return (int) status - 801;
        throw new Failure(value.signum() < 0 ? "API_NEG_" + value.negate() : "API_" + value);
    }

    private static BigInteger integer(Number number, String code) throws Failure {
        try {
            if (number instanceof BigInteger) return (BigInteger) number;
            if (number instanceof BigDecimal) return ((BigDecimal) number).toBigIntegerExact();
            if (number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte)
                return BigInteger.valueOf(number.longValue());
            double value = number.doubleValue();
            if (!Double.isFinite(value)) throw new Failure(code);
            return BigDecimal.valueOf(value).toBigIntegerExact();
        } catch (ArithmeticException failure) { throw new Failure(code); }
    }

    public static String safeCode(Throwable failure) {
        if (failure instanceof Failure) return ((Failure) failure).code;
        if (failure instanceof SocketTimeoutException) return "TIMEOUT";
        if (failure instanceof IOException) return "NETWORK";
        return "INVALID_RESPONSE";
    }
    private static boolean allowedCode(String code) {
        return code != null && code.matches("(?:HTTP_[1-5][0-9]{2}|API_(?:NEG_)?[0-9]{1,19}|MISSING_SESSION|INVALID_[A-Z][A-Z0-9_]{0,47}|NETWORK|TIMEOUT)");
    }
}
