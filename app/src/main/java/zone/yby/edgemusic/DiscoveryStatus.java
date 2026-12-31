package zone.yby.edgemusic;

import java.util.List;

/** Core Discovery states collapsed into the app's single status line. */
final class DiscoveryStatus {
    private DiscoveryStatus() { }

    static boolean authFailure(Throwable failure) {
        String code = NetEaseAuth.safeCode(failure);
        return "MISSING_SESSION".equals(code) || code.startsWith("API_NEG_")
            || "API_401".equals(code) || "API_403".equals(code)
            || "HTTP_401".equals(code) || "HTTP_403".equals(code);
    }

    static String message(boolean authExpired, boolean anyData, List<String> failed) {
        if (authExpired) return "登录可能已过期，请重新登录";
        if (!anyData && failed != null && !failed.isEmpty()) {
            StringBuilder out = new StringBuilder("推荐加载失败：");
            for (int i = 0; i < failed.size(); i++) {
                if (i > 0) out.append('、');
                out.append(failed.get(i));
            }
            return out.toString();
        }
        return "推荐已更新";
    }
}
