import zone.yby.edgemusic.OfficialPageLoad;

/** Deterministic timeout, retry, generation and explicit-adoption state checks. */
public final class OfficialPageLoadTest {
    private static int checks;
    private static void expect(boolean wanted, boolean actual) {
        checks++;
        if (wanted != actual) throw new AssertionError("check " + checks + ": expected " + wanted + ", got " + actual);
    }
    private static void equal(Object wanted, Object actual) {
        checks++;
        if (!wanted.equals(actual)) throw new AssertionError("check " + checks + ": " + wanted + " != " + actual);
    }
    public static void main(String[] args) {
        OfficialPageLoad load = new OfficialPageLoad();
        expect(false, load.canAdopt());
        long first = load.begin(1000);
        equal(OfficialPageLoad.State.LOADING, load.state());
        expect(false, load.canAdopt());
        expect(false, load.timeout(first, 20999));
        expect(false, load.timeout(first, 21000 - 1));
        expect(true, load.timeout(first, 21000));
        equal("NCM_WEB_LOAD_TIMEOUT", load.code());
        expect(false, load.canAdopt());
        expect(false, load.finished(first)); // late finish cannot clear timeout
        equal(-1L, load.navigation(first, 22000));
        expect(false, load.committed(first));
        equal("NCM_WEB_LOAD_TIMEOUT", load.code());

        long retry = load.retry(30000);
        expect(retry > first, true);
        expect(false, load.finished(first)); // an old navigation cannot mark the retry ready
        expect(false, load.timeout(retry, 49999));
        expect(false, load.committed(retry));
        expect(false, load.canAdopt());
        expect(true, load.finished(retry));
        expect(true, load.canAdopt());
        equal("NCM_WEB_LOAD_READY", load.code());

        long failed = load.begin(60000);
        expect(true, load.fail(failed, "NCM_WEB_HTTP_503"));
        expect(false, load.canAdopt());
        expect(false, load.finished(failed));
        equal("NCM_WEB_HTTP_503", load.code());

        long renderer = load.rendererGone();
        equal(OfficialPageLoad.State.RENDERER_GONE, load.state());
        equal("NCM_WEB_RENDERER_GONE", load.code());
        expect(false, load.canAdopt());
        expect(false, load.finished(failed)); // renderer and prior callbacks are stale
        long reopened = load.retry(90000);
        expect(reopened > renderer, true);
        expect(false, load.canAdopt()); // retry never implies success
        expect(true, load.fail(reopened, "Cookie=MUSIC_U=secret")); // transition is valid; arbitrary text is replaced
        equal("NCM_WEB_LOAD_ERROR", load.code());
        expect(false, load.canAdopt());
        long finalLoad = load.retry(95000);
        expect(false, load.canAdopt()); // retry never implies success
        expect(false, load.finished(finalLoad));
        equal("NCM_WEB_LOAD_WAIT_COMMIT", load.code());
        expect(false, load.canAdopt());
        expect(false, load.committed(first));
        expect(true, load.committed(finalLoad));
        expect(true, load.canAdopt());
        expect(true, load.fail(finalLoad, "NCM_WEB_LOAD_TLS")); // security errors can arrive after finish
        expect(false, load.canAdopt());
        expect(false, load.finished(finalLoad));
        equal("NCM_WEB_LOAD_TLS", load.code());
        expect(false, load.fail(retry, "NCM_WEB_HTTP_500")); // stale errors cannot rewrite the current result
        long blank = load.retry(120000);
        expect(false, load.finished(blank));
        expect(true, load.timeout(blank, 140000));
        equal("NCM_WEB_LOAD_NO_COMMIT", load.code());
        expect(false, load.committed(blank));
        expect(false, load.canAdopt());
        long redirect = load.retry(150000);
        expect(false, load.committed(redirect));
        equal(redirect, load.navigation(redirect, 168000));
        expect(false, load.finished(redirect)); // cannot reuse the previous page's commit
        expect(true, load.timeout(redirect, 170000)); // redirect does not restart deadline
        long ok = load.retry(180000);
        expect(false, load.finished(ok));
        expect(true, load.committed(ok));
        long next = load.navigation(ok, 181000);
        expect(true, next > ok);
        expect(false, load.canAdopt());
        expect(false, load.fail(ok, "NCM_WEB_LOAD_TLS"));
        expect(false, load.finished(next));
        expect(true, load.committed(next));
        System.out.println("OfficialPageLoadTest: " + checks + " checks passed");
    }
}
