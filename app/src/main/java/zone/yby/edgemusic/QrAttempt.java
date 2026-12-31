package zone.yby.edgemusic;

import java.net.URI;
import java.util.Locale;

/** One main-thread attempt. Endpoint and challenge cannot be retargeted by editing a form. */
public final class QrAttempt {
    public static final String BALANCED = "https://music.dev.yby.zone/";
    public static final String RAIN = "https://hx0elbtf.cn-nb1.rainapp.top/";
    public static final String QQ = "https://qm.dev.yby.zone/qq/";
    public static final String WECHAT = "https://qm.dev.yby.zone/wechat/";
    public static final long POLL_MS = 3000, TTL_MS = 180000;
    public enum Phase { LOADING, WAITING, POLLING, CONFIRM, RETRY, VERIFYING, SAVING, CONNECTED, EXPIRED, FAILED, CANCELLED }
    public final String endpoint; // Empty only for the direct, non-OMSP provider.
    private Phase state = Phase.LOADING;
    private long issuedAt;
    public QrAttempt(String endpoint) {
        if (endpoint == null || (!endpoint.isEmpty() && !validEndpoint(endpoint))) throw new IllegalArgumentException("endpoint");
        this.endpoint = endpoint;
    }
    public boolean direct() { return endpoint.isEmpty(); }
    public static int readTimeout(String endpoint, String path) {
        // The WeChat check can hold the connection open longer than a normal API read.
        return (WECHAT.equals(endpoint) || (WECHAT.substring(0, WECHAT.length()-1)).equals(endpoint))
            && "/connect/qr/check".equals(path) ? 35000 : 15000;
    }
    public Phase phase() { return state; }
    public static boolean validEndpoint(String value) {
        if (value == null || value.isEmpty() || value.length() > 4096 || value.indexOf('\\') >= 0) return false;
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getRawUserInfo() == null
                && uri.getRawFragment() == null && uri.getPort() != 0 && uri.getPort() <= 65535;
        } catch (IllegalArgumentException bad) { return false; }
    }
    public boolean issued(long now) {
        if (state != Phase.LOADING) return false;
        issuedAt = now; state = Phase.WAITING; return true;
    }
    public boolean waiting() { return state == Phase.WAITING || state == Phase.CONFIRM || state == Phase.RETRY; }
    /** Polling keeps the same challenge on screen, including during a long WeChat check. */
    public boolean canCapture(boolean hasImage) { return hasImage && (waiting() || state == Phase.POLLING); }
    public boolean expire(long now) {
        if ((!waiting() && state != Phase.POLLING) || now - issuedAt < TTL_MS) return false;
        state = Phase.EXPIRED; return true;
    }
    public boolean poll(long now) {
        if (!waiting() || expire(now)) return false;
        state = Phase.POLLING; return true;
    }
    public boolean result(int status, long now) {
        if (state != Phase.POLLING || expire(now)) return false;
        switch (status) {
            case -1: state = Phase.EXPIRED; break;
            case 0: state = Phase.WAITING; break;
            case 1: state = Phase.CONFIRM; break;
            case 2: state = Phase.VERIFYING; break;
            default: state = Phase.FAILED;
        }
        return true;
    }
    public boolean retry(String code, long now) {
        if (state != Phase.POLLING || expire(now)) return false;
        if ("NETWORK".equals(code) || "TIMEOUT".equals(code) || (code != null && code.matches("HTTP_5[0-9]{2}"))) {
            state = Phase.RETRY; return true;
        }
        state = Phase.FAILED; return false;
    }
    public boolean manual() {
        if (state != Phase.LOADING || direct()) return false;
        state = Phase.VERIFYING; return true;
    }
    public boolean verified() {
        if (state != Phase.VERIFYING) return false;
        state = Phase.SAVING; return true;
    }
    public boolean saved(boolean ok) {
        if (state != Phase.SAVING) return false;
        state = ok ? Phase.CONNECTED : Phase.FAILED; return true;
    }
    public boolean finished() {
        return state == Phase.EXPIRED || state == Phase.FAILED || state == Phase.CONNECTED || state == Phase.CANCELLED;
    }
    public void fail() { if (!finished()) state = Phase.FAILED; }
    public void cancel() { if (!finished()) state = Phase.CANCELLED; }

    public static int status(Object raw) throws NetEaseAuth.Failure {
        for (int i = -1; i <= 2; i++) {
            if (raw instanceof Number && ((Number)raw).doubleValue() == i) return i;
            if (Integer.toString(i).equals(raw)) return i;
        }
        if ("8821".equals(raw) || (raw instanceof Number && ((Number)raw).doubleValue() == 8821)) throw new NetEaseAuth.Failure("API_8821");
        throw new NetEaseAuth.Failure("INVALID_STATUS");
    }
    public static String text(Object raw, int limit, String error) throws NetEaseAuth.Failure {
        if (!(raw instanceof String)) throw new NetEaseAuth.Failure(error);
        String value = (String)raw;
        if (value.length() > limit || value.trim().isEmpty()) throw new NetEaseAuth.Failure(error);
        for (int i = 0; i < value.length(); i++) if (Character.isISOControl(value.charAt(i))) throw new NetEaseAuth.Failure(error);
        return value;
    }
    public static String userId(Object raw) throws NetEaseAuth.Failure {
        if (raw instanceof Number) return NetEaseAuth.accountId(raw);
        return text(raw, 256, "INVALID_ACCOUNT");
    }
    // Some services place raw base64 image bytes in qrurl as well as a proper data URI
    // in qrimg. Never generate another QR containing that base64 string.
    public static String payload(Object rawLink, Object rawPicture) throws NetEaseAuth.Failure {
        String link = rawLink instanceof String ? (String)rawLink : "";
        String picture = rawPicture instanceof String ? (String)rawPicture : "";
        boolean embedded = link.regionMatches(true, 0, "data:", 0, 5);
        boolean imageBytes = link.startsWith("iVBORw0KGgo") || link.startsWith("/9j/") || link.startsWith("UklGR")
            || (!link.isEmpty() && picture.startsWith("data:image/") && picture.substring(picture.indexOf(',') + 1).equals(link));
        if (!embedded && !imageBytes && link.length() <= 2800 && !link.trim().isEmpty())
            return text(link, 2800, "INVALID_QR");
        if (picture.isEmpty() && embedded) picture = link;
        if (picture.length() > 524288) throw new NetEaseAuth.Failure("INVALID_QR");
        int comma = picture.indexOf(',');
        if (comma < 1 || comma > 32 || !picture.substring(0, comma).toLowerCase(Locale.ROOT).matches("data:image/(png|jpe?g|webp);base64")
                || !picture.substring(comma + 1).matches("[A-Za-z0-9+/]++={0,2}")) throw new NetEaseAuth.Failure("INVALID_QR");
        return "data:" + picture.substring(5);
    }
}
