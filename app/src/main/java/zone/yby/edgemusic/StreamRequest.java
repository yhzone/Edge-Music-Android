package zone.yby.edgemusic;

import java.net.URI;

/** Immutable routing snapshot for one selection. The library scope is never a wire UID. */
final class StreamRequest {
    static final long RESOLVE_MS = 30000, PREPARE_MS = 20000;
    final String provider, id, level, uid, endpoint, credential, label;
    private final boolean currentOwner;

    StreamRequest(String provider, String id, String owner, String level, String directCookie, String directScope,
                  String endpoint, String token, String uid, String serviceScope) {
        this.provider = provider; this.id = id; this.level = level;
        boolean service = "omsp".equals(provider), direct = "netease".equals(provider);
        this.label = service ? "OMSP" : direct ? "NCM" : "LOCAL";
        this.endpoint = service ? endpoint : "";
        this.credential = service ? token : direct ? directCookie : "";
        this.uid = service ? uid : "";
        currentOwner = "local".equals(provider) || (service && serviceScope.equals(owner)) || (direct && directScope.equals(owner));
    }

    static boolean connected(String endpoint, String token) {
        return !token.isEmpty() && QrAttempt.validEndpoint(endpoint);
    }

    void validate() throws NetEaseAuth.Failure {
        if ("local".equals(provider)) return;
        if (!currentOwner) throw new NetEaseAuth.Failure("INVALID_SOURCE");
        if (credential.isEmpty()) throw new NetEaseAuth.Failure("MISSING_SESSION");
        if ("omsp".equals(provider) && !connected(endpoint, credential)) throw new NetEaseAuth.Failure("INVALID_ENDPOINT");
        if ("netease".equals(provider) && !id.matches("[1-9][0-9]{0,18}")) throw new NetEaseAuth.Failure("INVALID_ID");
        QrAttempt.text(id, 512, "INVALID_ID");
    }

    interface Identity { Object read() throws Exception; }
    String serviceUid(Identity lookup) throws Exception {
        validate();
        if (!"omsp".equals(provider)) throw new NetEaseAuth.Failure("INVALID_SOURCE");
        String value = QrAttempt.userId(uid.trim().isEmpty() || "0".equals(uid.trim()) ? lookup.read() : uid);
        if ("0".equals(value.trim()) || "null".equalsIgnoreCase(value.trim())) throw new NetEaseAuth.Failure("INVALID_ACCOUNT");
        return value;
    }

    String bitrate() {
        return "standard".equals(level) ? "128000" : "higher".equals(level) ? "192000" : "exhigh".equals(level) ? "320000" : "999000";
    }

    static String mediaUrl(Object raw, boolean trial) throws NetEaseAuth.Failure {
        if (trial) throw new NetEaseAuth.Failure("INVALID_TRIAL");
        if (!(raw instanceof String) || ((String)raw).trim().isEmpty() || "null".equals(raw))
            throw new NetEaseAuth.Failure("INVALID_NO_URL");
        String value = (String)raw;
        try {
            URI parsed = URI.create(value);
            if (parsed.getHost() != null && parsed.getRawUserInfo() == null && parsed.getRawFragment() == null
                    && parsed.getPort() != 0 && parsed.getPort() <= 65535 && value.indexOf('\\') < 0) {
                if ("https".equalsIgnoreCase(parsed.getScheme())) return value;
                // Android rejects cleartext. Keep signed paths/queries byte-for-byte, never downgrade TLS.
                if ("http".equalsIgnoreCase(parsed.getScheme()) && parsed.getPort() == -1) return "https" + value.substring(4);
            }
        } catch (IllegalArgumentException ignored) { }
        throw new NetEaseAuth.Failure("INVALID_URL");
    }

    static String reason(Exception e) {
        if (e instanceof InterruptedException) return "CANCELLED";
        if (e instanceof javax.net.ssl.SSLException) return "TLS";
        if (e instanceof java.net.UnknownHostException) return "DNS";
        String code = NetEaseAuth.safeCode(e);
        return code.startsWith("INVALID_") ? code.substring(8) : code;
    }
}
