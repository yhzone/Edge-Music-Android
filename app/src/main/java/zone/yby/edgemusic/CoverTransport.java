package zone.yby.edgemusic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieHandler;
import java.net.HttpURLConnection;
import java.net.URL;

/** Artwork requests have no service client or account context. Do not log signed URLs. */
final class CoverTransport {
    static final int MAX_REMOTE = 4 * 1024 * 1024;
    static final int MAX_LOCAL = 8 * 1024 * 1024;

    private CoverTransport() { }

    static byte[] fetch(String address) throws IOException {
        String url = CoverSource.remote(address);
        for (int hop = 0; !url.isEmpty() && hop <= 3; hop++) {
            // App sessions use private cookie managers. Never inherit a future ambient cookie jar.
            if (CookieHandler.getDefault() != null) return null;
            URL current = new URL(url);
            HttpURLConnection c = (HttpURLConnection)current.openConnection();
            try {
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout(5000);
                c.setReadTimeout(7000);
                c.setRequestProperty("Accept", "image/*");
                c.setRequestProperty("User-Agent", "EdgeMusic/3.5");
                int status = c.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String next = c.getHeaderField("Location");
                    if (next == null || next.isEmpty()) return null;
                    URL redirected = new URL(current, next);
                    if (!"https".equalsIgnoreCase(redirected.getProtocol())) return null;
                    url = CoverSource.remote(redirected.toExternalForm());
                    continue;
                }
                if (status != 200 || c.getContentLength() > MAX_REMOTE) return null;
                String type = c.getContentType();
                if (type != null && !type.regionMatches(true, 0, "image/", 0, 6)
                        && !type.regionMatches(true, 0, "application/octet-stream", 0, 24)) return null;
                try (InputStream in = c.getInputStream()) { return read(in, MAX_REMOTE); }
            } finally { c.disconnect(); }
        }
        return null;
    }

    static byte[] read(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int count;
        while ((count = in.read(buffer)) != -1) {
            if (count > limit - out.size()) throw new IOException("cover size");
            out.write(buffer, 0, count);
        }
        return out.size() == 0 ? null : out.toByteArray();
    }
}
