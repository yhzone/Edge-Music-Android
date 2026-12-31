package zone.yby.edgemusic;

import java.util.Arrays;
import java.util.Collections;

public final class DiscoveryStatusTest {
    private static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        if (!DiscoveryStatus.authFailure(new NetEaseAuth.Failure("API_NEG_1"))) throw new AssertionError();
        if (!DiscoveryStatus.authFailure(new NetEaseAuth.Failure("HTTP_401"))) throw new AssertionError();
        if (DiscoveryStatus.authFailure(new NetEaseAuth.Failure("HTTP_500"))) throw new AssertionError();
        eq("登录可能已过期，请重新登录", DiscoveryStatus.message(true, false, Arrays.asList("A")));
        eq("推荐已更新", DiscoveryStatus.message(false, true, Arrays.asList("A")));
        eq("推荐加载失败：A、B", DiscoveryStatus.message(false, false, Arrays.asList("A", "B")));
        eq("推荐已更新", DiscoveryStatus.message(false, false, Collections.<String>emptyList()));
        System.out.println("DiscoveryStatusTest: auth failure and partial-feed status passed");
    }
}
