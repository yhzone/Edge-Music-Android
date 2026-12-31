package zone.yby.edgemusic;

/** Pure lifecycle state for one explicitly user-operated official-page load. */
public final class OfficialPageLoad {
    public static final long TIMEOUT_MS = 20000L;
    public enum State { LOADING, READY, FAILED, RENDERER_GONE }
    private long generation;
    private long startedAt;
    private boolean committed, finished;
    private State state = State.FAILED;
    private String code = "NCM_WEB_LOAD_IDLE";

    public synchronized long begin(long nowMs) {
        generation++;
        startedAt = nowMs;
        committed = false; finished = false;
        state = State.LOADING;
        code = "NCM_WEB_LOAD_LOADING";
        return generation;
    }

    public synchronized long retry(long nowMs) { return begin(nowMs); }

    /** Redirects share the original deadline. Only an explicit retry can revive a failure. */
    public synchronized long navigation(long token, long nowMs) {
        if (token != generation || state == State.FAILED || state == State.RENDERER_GONE) return -1;
        if (state == State.READY) return begin(nowMs);
        committed = false; finished = false; code = "NCM_WEB_LOAD_LOADING";
        return generation;
    }

    public synchronized boolean committed(long token) {
        if (token != generation || state != State.LOADING) return false;
        committed = true;
        return update();
    }

    public synchronized boolean finished(long token) {
        if (token != generation || state != State.LOADING) return false;
        finished = true;
        return update();
    }

    private boolean update() {
        // Neither native callback can establish that the user actually sees a login form.
        if (!finished || !committed) {
            code = finished ? "NCM_WEB_LOAD_WAIT_COMMIT" : "NCM_WEB_LOAD_LOADING";
            return false;
        }
        state = State.READY;
        code = "NCM_WEB_LOAD_READY";
        return true;
    }

    public synchronized boolean fail(long token, String failureCode) {
        if (token != generation || state == State.FAILED || state == State.RENDERER_GONE) return false;
        state = State.FAILED;
        code = validCode(failureCode) ? failureCode : "NCM_WEB_LOAD_ERROR";
        return true;
    }

    public synchronized boolean timeout(long token, long nowMs) {
        if (token != generation || state != State.LOADING || nowMs - startedAt < TIMEOUT_MS) return false;
        state = State.FAILED;
        code = finished ? "NCM_WEB_LOAD_NO_COMMIT" : "NCM_WEB_LOAD_TIMEOUT";
        return true;
    }

    public synchronized long rendererGone() {
        generation++;
        state = State.RENDERER_GONE;
        code = "NCM_WEB_RENDERER_GONE";
        return generation;
    }

    public synchronized boolean canAdopt() { return state == State.READY; }
    public synchronized State state() { return state; }
    public synchronized String code() { return code; }
    public synchronized long generation() { return generation; }

    private static boolean validCode(String value) {
        return value != null && value.matches("NCM_WEB_(?:LOAD_[A-Z0-9_]+|HTTP_[1-5][0-9]{2}|RENDERER_GONE)");
    }
}
